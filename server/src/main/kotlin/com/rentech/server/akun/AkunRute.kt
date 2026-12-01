package com.rentech.server.akun

import at.favre.lib.crypto.bcrypt.BCrypt
import com.rentech.server.Gagal
import com.rentech.server.Konfigurasi
import com.rentech.server.db.Pengguna
import com.rentech.server.db.Verifikasi
import io.ktor.http.HttpStatusCode
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.patch
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import io.ktor.server.auth.authenticate
import kotlinx.serialization.Serializable
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.insertAndGetId
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update

private const val BIAYA_BCRYPT = 12

@Serializable data class DaftarMasuk(val nama: String, val email: String, val noHp: String, val sandi: String)
@Serializable data class OtpMasuk(val email: String, val kode: String)
@Serializable data class EmailMasuk(val email: String)
@Serializable data class AturSandiMasuk(val email: String, val kode: String, val sandi: String)
@Serializable data class MasukMasuk(val email: String, val sandi: String)
@Serializable data class UbahSaya(val peranAktif: String? = null)
@Serializable data class IdKeluar(val id: Int)
@Serializable data class TokenKeluar(val token: String)

@Serializable
data class PenggunaDto(
    val id: Int,
    val nama: String,
    val email: String,
    val noHp: String,
    val foto: String?,
    val peranAktif: String,
    val statusVerifikasi: String,
    val alasanDitolak: List<String>,
)

fun hashSandi(sandi: String): String = BCrypt.withDefaults().hashToString(BIAYA_BCRYPT, sandi.toCharArray())
fun cocokSandi(sandi: String, hash: String): Boolean = BCrypt.verifyer().verify(sandi.toCharArray(), hash).verified

/** Status 428 khusus untuk "nomor HP belum diverifikasi": aplikasi lalu membuka layar OTP. */
val HP_BELUM_TERVERIFIKASI = HttpStatusCode(428, "Precondition Required")

private fun idDariEmail(email: String): Pair<Int, String>? =
    Pengguna.select(Pengguna.id, Pengguna.sandiHash).where { Pengguna.email eq email.trim().lowercase() }
        .firstOrNull()?.let { it[Pengguna.id].value to it[Pengguna.sandiHash] }

fun penggunaDto(id: Int): PenggunaDto = transaction {
    val p = Pengguna.selectAll().where { Pengguna.id eq id }.firstOrNull()
        ?: throw Gagal(HttpStatusCode.Unauthorized, "Akun tidak ditemukan")
    val alasan = if (p[Pengguna.statusVerifikasi] == "ditolak") {
        Verifikasi.select(Verifikasi.alasan)
            .where { (Verifikasi.pengguna eq id) and (Verifikasi.status eq "ditolak") }
            .orderBy(Verifikasi.id, SortOrder.DESC).firstOrNull()?.get(Verifikasi.alasan).orEmpty()
    } else emptyList()
    PenggunaDto(
        id = id,
        nama = p[Pengguna.nama],
        email = p[Pengguna.email],
        noHp = p[Pengguna.noHp],
        foto = p[Pengguna.foto]?.let { "/foto/$it" },
        peranAktif = p[Pengguna.peranAktif],
        statusVerifikasi = p[Pengguna.statusVerifikasi],
        alasanDitolak = alasan,
    )
}

fun Route.rutAkun(k: Konfigurasi, kode: LayananKode) = route("/akun") {
    /**
     * Daftar lalu kirim kode verifikasi ke nomor HP. Email yang sudah terdaftar tapi nomornya belum
     * diverifikasi boleh didaftarkan ulang (misalnya salah ketik nomor HP).
     */
    post("/daftar") {
        val d = call.receive<DaftarMasuk>()
        val email = d.email.trim().lowercase()
        if (d.nama.isBlank() || !email.contains('@') || d.noHp.isBlank()) throw Gagal(HttpStatusCode.BadRequest, "Lengkapi nama, email, dan nomor HP")
        if (d.sandi.length < 8) throw Gagal(HttpStatusCode.BadRequest, "Kata sandi minimal 8 karakter")
        val id = transaction {
            val ada = Pengguna.select(Pengguna.id, Pengguna.hpTerverifikasi).where { Pengguna.email eq email }.firstOrNull()
            if (ada != null && ada[Pengguna.hpTerverifikasi]) throw Gagal(HttpStatusCode.Conflict, "Email sudah terdaftar")
            if (ada != null) {
                Pengguna.update({ Pengguna.id eq ada[Pengguna.id] }) {
                    it[nama] = d.nama.trim(); it[noHp] = d.noHp.trim(); it[sandiHash] = hashSandi(d.sandi)
                }
                ada[Pengguna.id].value
            } else {
                Pengguna.insertAndGetId {
                    it[nama] = d.nama.trim()
                    it[Pengguna.email] = email
                    it[noHp] = d.noHp.trim()
                    it[sandiHash] = hashSandi(d.sandi)
                    it[hpTerverifikasi] = false
                }.value
            }
        }
        // Akun tetap dibuat walau kode gagal terkirim; layar OTP menyediakan "Kirim ulang kode".
        val kirim = runCatching { kode.kirim(id, "daftar") }.getOrElse { e ->
            if (e !is Gagal) throw e
            KirimKodeKeluar(samarkanHp(d.noHp), dev = k.otpDev, terkirim = false)
        }
        call.respond(HttpStatusCode.Created, kirim)
    }

    /** Kirim ulang kode verifikasi nomor HP. */
    post("/otp/kirim") {
        val email = call.receive<EmailMasuk>().email
        val akun = transaction {
            Pengguna.select(Pengguna.id, Pengguna.hpTerverifikasi).where { Pengguna.email eq email.trim().lowercase() }.firstOrNull()
        } ?: throw Gagal(HttpStatusCode.NotFound, "Akun tidak ditemukan")
        if (akun[Pengguna.hpTerverifikasi]) throw Gagal(HttpStatusCode.Conflict, "Nomor HP sudah terverifikasi. Silakan masuk.")
        call.respond(kode.kirim(akun[Pengguna.id].value, "daftar"))
    }

    post("/otp") {
        val o = call.receive<OtpMasuk>()
        val id = transaction { idDariEmail(o.email)?.first } ?: throw Gagal(HttpStatusCode.Unauthorized, "Kode OTP salah")
        kode.periksa(id, "daftar", o.kode)
        transaction { Pengguna.update({ Pengguna.id eq id }) { it[hpTerverifikasi] = true } }
        call.respond(TokenKeluar(buatToken(k, id)))
    }

    post("/masuk") {
        val m = call.receive<MasukMasuk>()
        val akun = transaction { idDariEmail(m.email) }
        if (akun == null || !cocokSandi(m.sandi, akun.second)) throw Gagal(HttpStatusCode.Unauthorized, "Email atau kata sandi salah")
        val hpOk = transaction { Pengguna.select(Pengguna.hpTerverifikasi).where { Pengguna.id eq akun.first }.single()[Pengguna.hpTerverifikasi] }
        if (!hpOk) {
            // Kirim kode baru sekalian, supaya layar OTP yang dibuka aplikasi langsung bisa dipakai.
            // Pesannya ditampilkan aplikasi di layar OTP.
            val hasil = runCatching { kode.kirim(akun.first, "daftar") }.getOrNull()
            throw Gagal(
                HP_BELUM_TERVERIFIKASI,
                when {
                    k.otpDev -> "Verifikasi nomor HP dulu. Selama uji coba, pakai kode $KODE_OTP_DEV."
                    hasil != null -> "Verifikasi nomor HP dulu. Kode dikirim lewat WhatsApp ke ${hasil.tujuan}."
                    else -> "Verifikasi nomor HP dulu. Ketuk Kirim ulang kode untuk menerima kode baru."
                },
            )
        }
        call.respond(TokenKeluar(buatToken(k, akun.first)))
    }

    /**
     * Lupa kata sandi: kirim kode ke WhatsApp nomor HP akun. Jawabannya sama untuk email yang terdaftar
     * maupun tidak, supaya daftar email pengguna tidak bisa ditebak dari sini.
     */
    post("/lupa-sandi") {
        val email = call.receive<EmailMasuk>().email.trim().lowercase()
        val id = transaction { idDariEmail(email)?.first }
        if (id != null) {
            try {
                kode.kirim(id, "sandi")
            } catch (e: Gagal) {
                // Terlalu sering meminta: kode sebelumnya masih bisa dipakai. Gagal kirim tetap dilaporkan.
                if (e.status != HttpStatusCode.TooManyRequests) throw e
            }
        }
        call.respond(HttpStatusCode.Accepted, KirimKodeKeluar("nomor HP akunmu", dev = k.otpDev))
    }

    /** Kata sandi baru dengan kode dari WhatsApp. Semua token lama berhenti berlaku. */
    post("/atur-sandi") {
        val a = call.receive<AturSandiMasuk>()
        if (a.sandi.length < 8) throw Gagal(HttpStatusCode.BadRequest, "Kata sandi minimal 8 karakter")
        val id = transaction { idDariEmail(a.email)?.first } ?: throw Gagal(HttpStatusCode.Unauthorized, "Kode OTP salah")
        kode.periksa(id, "sandi", a.kode)
        transaction {
            Pengguna.update({ Pengguna.id eq id }) {
                it[sandiHash] = hashSandi(a.sandi)
                it[sandiDiubah] = java.time.OffsetDateTime.now()
                // Kode sampai ke WhatsApp nomor ini, jadi nomornya terbukti milik pengguna.
                it[hpTerverifikasi] = true
            }
        }
        call.respond(HttpStatusCode.OK)
    }

    authenticate("app") {
        get("/saya") { call.respond(penggunaDto(call.penggunaId())) }

        patch("/saya") {
            val id = call.penggunaId()
            // Hanya peranAktif yang bisa diubah. Kolom admin tidak pernah dibaca dari permintaan.
            val u = call.receive<UbahSaya>()
            u.peranAktif?.let { peran ->
                if (peran !in setOf("penyewa", "pemilik")) throw Gagal(HttpStatusCode.BadRequest, "Peran tidak dikenal")
                transaction { Pengguna.update({ Pengguna.id eq id }) { it[peranAktif] = peran } }
            }
            call.respond(penggunaDto(id))
        }
    }
}
