package com.rentech.server.akun

import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import com.rentech.server.Gagal
import com.rentech.server.Konfigurasi
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationCall
import io.ktor.server.auth.authentication
import io.ktor.server.auth.jwt.JWTPrincipal
import io.ktor.server.auth.jwt.jwt
import io.ktor.server.auth.principal
import com.rentech.server.db.Pengguna
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import java.time.Duration
import java.util.Date

private const val PENERBIT = "rentech"
private val MASA_BERLAKU = Duration.ofDays(30)

fun buatToken(k: Konfigurasi, penggunaId: Int): String = JWT.create()
    .withIssuer(PENERBIT)
    .withClaim("id", penggunaId)
    .withIssuedAt(Date())
    .withExpiresAt(Date(System.currentTimeMillis() + MASA_BERLAKU.toMillis()))
    .sign(Algorithm.HMAC256(k.jwtSecret))

/** Pasang autentikasi "app" (JWT di header Authorization) untuk aplikasi Android. */
fun Application.pasangAuth(k: Konfigurasi) {
    authentication {
        jwt("app") {
            verifier(JWT.require(Algorithm.HMAC256(k.jwtSecret)).withIssuer(PENERBIT).build())
            validate { kred ->
                val id = kred.payload.getClaim("id").asInt() ?: return@validate null
                // Token yang dibuat sebelum kata sandi terakhir diubah ditolak.
                // Akun yang diblokir atau dihapus langsung keluar, walau tokennya belum kedaluwarsa.
                val akun = transaction {
                    Pengguna.select(Pengguna.sandiDiubah, Pengguna.diblokir, Pengguna.dihapusPada).where { Pengguna.id eq id }.firstOrNull()
                }
                if (akun != null && (akun[Pengguna.diblokir] || akun[Pengguna.dihapusPada] != null)) return@validate null
                val diubah = akun?.get(Pengguna.sandiDiubah)
                val dibuat = kred.payload.issuedAt?.toInstant()?.epochSecond ?: 0
                if (diubah != null && dibuat < diubah.toEpochSecond()) null else JWTPrincipal(kred.payload)
            }
        }
    }
}

/** Id pengguna dari token. Hanya dipanggil di dalam authenticate("app"). */
fun ApplicationCall.penggunaId(): Int =
    principal<JWTPrincipal>()?.payload?.getClaim("id")?.asInt()
        ?: throw Gagal(HttpStatusCode.Unauthorized, "Silakan masuk dulu")
