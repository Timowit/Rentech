package com.rentech.server.admin

import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import com.rentech.server.Konfigurasi
import com.rentech.server.db.Pengguna
import io.ktor.http.Cookie
import io.ktor.server.application.ApplicationCall
import io.ktor.server.plugins.origin
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import java.time.Duration
import java.util.Date

/**
 * Sesi dasbor admin disimpan di cookie berisi JWT.
 *
 * Bedanya dengan token aplikasi:
 * - klaimnya `admin_id`, bukan `id`, jadi token aplikasi tidak lolos di sini dan cookie ini tidak lolos di aplikasi;
 * - penerbitnya `rentech-admin`;
 * - berlaku 12 jam saja.
 */
const val COOKIE_ADMIN = "rentech_admin"
private const val PENERBIT_ADMIN = "rentech-admin"
private const val KLAIM = "admin_id"
private val MASA_SESI = Duration.ofHours(12)

class SesiAdmin(private val k: Konfigurasi) {
    private val algoritma = Algorithm.HMAC256(k.jwtSecret)
    private val pemeriksa = JWT.require(algoritma).withIssuer(PENERBIT_ADMIN).withClaimPresence(KLAIM).build()

    fun buka(call: ApplicationCall, adminId: Int) {
        val token = JWT.create()
            .withIssuer(PENERBIT_ADMIN)
            .withClaim(KLAIM, adminId)
            .withExpiresAt(Date(System.currentTimeMillis() + MASA_SESI.toMillis()))
            .sign(algoritma)
        call.response.cookies.append(cookie(call, token, MASA_SESI.seconds.toInt()))
    }

    fun tutup(call: ApplicationCall) {
        call.response.cookies.append(cookie(call, "", 0))
    }

    /** Id admin dari cookie, atau null kalau cookie tidak sah atau orangnya bukan admin lagi. */
    fun adminId(call: ApplicationCall): Int? {
        val token = call.request.cookies[COOKIE_ADMIN]?.takeIf { it.isNotEmpty() } ?: return null
        val id = runCatching { pemeriksa.verify(token).getClaim(KLAIM).asInt() }.getOrNull() ?: return null
        // Diperiksa ulang tiap permintaan: admin yang dicabut langsung kehilangan akses.
        val masihAdmin = transaction {
            Pengguna.select(Pengguna.admin).where { Pengguna.id eq id }.firstOrNull()?.get(Pengguna.admin)
        }
        return id.takeIf { masihAdmin == true }
    }

    private fun cookie(call: ApplicationCall, nilai: String, umurDetik: Int) = Cookie(
        name = COOKIE_ADMIN,
        value = nilai,
        maxAge = umurDetik,
        path = "/admin",
        httpOnly = true,
        // Railway melayani HTTPS di depan server; scheme asli dibaca dari X-Forwarded-Proto.
        secure = call.request.origin.scheme == "https",
        // Strict: browser tidak mengirim cookie ini dari situs lain, jadi formulir dari luar tidak bisa memicu aksi admin.
        extensions = mapOf("SameSite" to "Strict"),
    )
}
