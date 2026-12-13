package com.rentech.server.akun

import at.favre.lib.crypto.bcrypt.BCrypt
import com.rentech.server.Gagal
import com.rentech.server.Konfigurasi
import com.rentech.server.db.Pengguna
import com.rentech.server.db.Verifikasi
import com.rentech.server.foto.Penyimpanan
import com.rentech.server.foto.terimaMultipart
import com.rentech.server.pesanan.PencairanLayanan
import io.ktor.http.HttpStatusCode
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.patch
import io.ktor.server.routing.post
import io.ktor.server.routing.put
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
@Serializable data class UbahSaya(val peranAktif: String? = null, val nama: String? = null, val noHp: String? = null)
@Serializable data class GantiSandiMasuk(val lama: String, val baru: String)
@Serializable data class HapusAkunMasuk(val sandi: String)
/** Rekening bank atau dompet digital tempat Rentech mengirim uang ke pengguna ini. */
@Serializable data class RekeningDto(val bank: String, val nomor: String, val atasNama: String)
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
    /** null = belum diisi. Hanya dikirim ke pemilik akunnya sendiri. */
    val rekening: RekeningDto?,
)

fun hashSandi(sandi: String): String = BCrypt.withDefaults().hashToString(BIAYA_BCRYPT, sandi.toCharArray())
fun cocokSandi(sandi: String, hash: String): Boolean = BCrypt.verifyer().verify(sandi.toCharArray(), hash).verified

/** Status 428 khusus untuk "email belum diverifikasi": aplikasi lalu membuka layar OTP. */
val EMAIL_BELUM_TERVERIFIKASI = HttpStatusCode(428, "Precondition Required")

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
        rekening = p[Pengguna.bank]?.let { RekeningDto(it, p[Pengguna.noRekening].orEmpty(), p[Pengguna.namaRekening].orEmpty()) },
    )
}

fun Route.rutAkun(k: Konfigurasi, kode: LayananKode, penyimpanan: Penyimpanan, pencairan: PencairanLayanan) = route("/akun") {
    /**
     * Daftar lalu kirim kode verifikasi ke email. Email yang sudah terdaftar tapi belum
     * diverifikasi boleh didaftarkan ulang (misalnya lupa kata sandi sebelum sempat verifikasi).
     */
    post("/daftar") {
        val d = call.receive<DaftarMasuk>()
        val email = d.email.trim().lowercase()
        if (d.nama.isBlank() || !email.contains('@') || d.noHp.isBlank()) throw Gagal(HttpStatusCode.BadRequest, "Lengkapi nama, email, dan nomor HP")
        if (d.sandi.length < 8) throw Gagal(HttpStatusCode.BadRequest, "Kata sandi minimal 8 karakter")
        val id = transaction {
            val ada = Pengguna.select(Pengguna.id, Pengguna.emailTerverifikasi).where { Pengguna.email eq email }.firstOrNull()
            if (ada != null && ada[Pengguna.emailTerverifikasi]) throw Gagal(HttpStatusCode.Conflict, "Email sudah terdaftar")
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
                    it[emailTerverifikasi] = false
                }.value
            }
        }
        // Akun tetap dibuat walau kode gagal terkirim; layar OTP menyediakan "Kirim ulang kode".
        val kirim = runCatching { kode.kirim(id, "daftar") }.getOrElse { e ->
            if (e !is Gagal) throw e
            KirimKodeKeluar(samarkanEmail(email), dev = k.otpDev, terkirim = false)
        }
        call.respond(HttpStatusCode.Created, kirim)
    }

    /** Kirim ulang kode verifikasi email. */
    post("/otp/kirim") {
        val email = call.receive<EmailMasuk>().email
        val akun = transaction {
            Pengguna.select(Pengguna.id, Pengguna.emailTerverifikasi).where { Pengguna.email eq email.trim().lowercase() }.firstOrNull()
        } ?: throw Gagal(HttpStatusCode.NotFound, "Akun tidak ditemukan")
        if (akun[Pengguna.emailTerverifikasi]) throw Gagal(HttpStatusCode.Conflict, "Email sudah terverifikasi. Silakan masuk.")
        call.respond(kode.kirim(akun[Pengguna.id].value, "daftar"))
    }

    post("/otp") {
        val o = call.receive<OtpMasuk>()
        val id = transaction { idDariEmail(o.email)?.first } ?: throw Gagal(HttpStatusCode.Unauthorized, "Kode OTP salah")
        kode.periksa(id, "daftar", o.kode)
        transaction { Pengguna.update({ Pengguna.id eq id }) { it[emailTerverifikasi] = true } }
        call.respond(TokenKeluar(buatToken(k, id)))
    }

    post("/masuk") {
        val m = call.receive<MasukMasuk>()
        val akun = transaction { idDariEmail(m.email) }
        if (akun == null || !cocokSandi(m.sandi, akun.second)) throw Gagal(HttpStatusCode.Unauthorized, "Email atau kata sandi salah")
        val diblokir = transaction { Pengguna.select(Pengguna.diblokir).where { Pengguna.id eq akun.first }.single()[Pengguna.diblokir] }
        if (diblokir) throw Gagal(HttpStatusCode.Forbidden, "Akun ini diblokir tim Rentech karena melanggar aturan.")
        val emailOk = transaction { Pengguna.select(Pengguna.emailTerverifikasi).where { Pengguna.id eq akun.first }.single()[Pengguna.emailTerverifikasi] }
        if (!emailOk) {
            // Kirim kode baru sekalian, supaya layar OTP yang dibuka aplikasi langsung bisa dipakai.
            // Pesannya ditampilkan aplikasi di layar OTP.
            val hasil = runCatching { kode.kirim(akun.first, "daftar") }.getOrNull()
            throw Gagal(
                EMAIL_BELUM_TERVERIFIKASI,
                when {
                    k.otpDev -> "Verifikasi email dulu. Selama uji coba, pakai kode $KODE_OTP_DEV."
                    hasil != null -> "Verifikasi email dulu. Kode dikirim ke ${hasil.tujuan}."
                    else -> "Verifikasi email dulu. Ketuk Kirim ulang kode untuk menerima kode baru."
                },
            )
        }
        call.respond(TokenKeluar(buatToken(k, akun.first)))
    }

    /**
     * Lupa kata sandi: kirim kode ke email akun. Jawabannya sama untuk email yang terdaftar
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
        call.respond(HttpStatusCode.Accepted, KirimKodeKeluar("email akunmu", dev = k.otpDev))
    }

    /** Kata sandi baru dengan kode dari email. Semua token lama berhenti berlaku. */
    post("/atur-sandi") {
        val a = call.receive<AturSandiMasuk>()
        if (a.sandi.length < 8) throw Gagal(HttpStatusCode.BadRequest, "Kata sandi minimal 8 karakter")
        val id = transaction { idDariEmail(a.email)?.first } ?: throw Gagal(HttpStatusCode.Unauthorized, "Kode OTP salah")
        kode.periksa(id, "sandi", a.kode)
        transaction {
            Pengguna.update({ Pengguna.id eq id }) {
                it[sandiHash] = hashSandi(a.sandi)
                it[sandiDiubah] = java.time.OffsetDateTime.now()
                // Kode sampai ke email ini, jadi emailnya terbukti milik pengguna.
                it[emailTerverifikasi] = true
            }
        }
        call.respond(HttpStatusCode.OK)
    }

    authenticate("app") {
        get("/saya") { call.respond(penggunaDto(call.penggunaId())) }

        patch("/saya") {
            val id = call.penggunaId()
            // Hanya peran, nama, dan nomor HP yang bisa diubah. Kolom admin tidak pernah dibaca dari permintaan.
            val u = call.receive<UbahSaya>()
            if (u.peranAktif != null && u.peranAktif !in setOf("penyewa", "pemilik")) throw Gagal(HttpStatusCode.BadRequest, "Peran tidak dikenal")
            val namaBaru = u.nama?.trim()
            if (namaBaru != null && namaBaru.length !in 2..60) throw Gagal(HttpStatusCode.BadRequest, "Nama harus 2 sampai 60 huruf")
            val hpBaru = u.noHp?.filter { it.isDigit() || it == '+' }
            if (hpBaru != null && !POLA_HP.matches(hpBaru)) throw Gagal(HttpStatusCode.BadRequest, "Nomor HP tidak valid. Contoh: 081234567890")
            transaction {
                val lama = Pengguna.select(Pengguna.nama, Pengguna.statusVerifikasi).where { Pengguna.id eq id }.single()
                // Nama sudah dicocokkan dengan KTP, jadi tidak boleh diganti diam-diam setelahnya.
                if (namaBaru != null && namaBaru != lama[Pengguna.nama] && lama[Pengguna.statusVerifikasi] in setOf("diperiksa", "terverifikasi")) {
                    throw Gagal(HttpStatusCode.Conflict, "Nama sudah dicocokkan dengan KTP. Hubungi tim Rentech untuk mengubahnya.")
                }
                if (u.peranAktif != null || namaBaru != null || hpBaru != null) {
                    Pengguna.update({ Pengguna.id eq id }) {
                        u.peranAktif?.let { p -> it[peranAktif] = p }
                        namaBaru?.let { n -> it[nama] = n }
                        hpBaru?.let { h -> it[noHp] = h }
                    }
                }
            }
            call.respond(penggunaDto(id))
        }

        /** Pasang atau ganti foto profil (multipart, kolom "foto"). Foto lama dihapus dari penyimpanan. */
        post("/saya/foto") {
            val id = call.penggunaId()
            val path = penyimpanan.simpan(call.terimaMultipart().fileWajib("foto"), privat = false)
            gantiFoto(id, path)?.let(penyimpanan::hapus)
            call.respond(penggunaDto(id))
        }

        delete("/saya/foto") {
            val id = call.penggunaId()
            gantiFoto(id, null)?.let(penyimpanan::hapus)
            call.respond(penggunaDto(id))
        }

        put("/saya/rekening") {
            val id = call.penggunaId()
            val m = call.receive<RekeningDto>()
            val nomor = m.nomor.filter { it.isDigit() }
            if (m.bank.trim().length !in 2..40) throw Gagal(HttpStatusCode.BadRequest, "Isi nama bank atau dompet digital")
            if (nomor.length !in 6..20) throw Gagal(HttpStatusCode.BadRequest, "Nomor rekening tidak valid")
            if (m.atasNama.trim().length !in 2..60) throw Gagal(HttpStatusCode.BadRequest, "Isi nama pemilik rekening")
            transaction {
                Pengguna.update({ Pengguna.id eq id }) { it[bank] = m.bank.trim(); it[noRekening] = nomor; it[namaRekening] = m.atasNama.trim() }
            }
            call.respond(penggunaDto(id))
        }

        /** Hapus akun sendiri. Data pribadi dihapus; riwayat sewa tetap ada untuk lawan transaksinya. */
        post("/hapus") {
            hapusAkun(call.penggunaId(), call.receive<HapusAkunMasuk>().sandi, pencairan, penyimpanan)
            call.respond(HttpStatusCode.OK)
        }

        /**
         * Ganti kata sandi dengan kata sandi lama. Token lain berhenti berlaku, jadi HP ini menerima token baru.
         * Sandi lama yang salah dijawab 400, bukan 401: 401 membuat aplikasi keluar dari akun.
         */
        post("/ganti-sandi") {
            val id = call.penggunaId()
            val g = call.receive<GantiSandiMasuk>()
            if (g.baru.length < 8) throw Gagal(HttpStatusCode.BadRequest, "Kata sandi minimal 8 karakter")
            val hash = transaction { Pengguna.select(Pengguna.sandiHash).where { Pengguna.id eq id }.single()[Pengguna.sandiHash] }
            if (!cocokSandi(g.lama, hash)) throw Gagal(HttpStatusCode.BadRequest, "Kata sandi lama salah")
            if (g.lama == g.baru) throw Gagal(HttpStatusCode.BadRequest, "Kata sandi baru harus berbeda dari yang lama")
            transaction {
                Pengguna.update({ Pengguna.id eq id }) {
                    it[sandiHash] = hashSandi(g.baru)
                    it[sandiDiubah] = java.time.OffsetDateTime.now()
                }
            }
            call.respond(TokenKeluar(buatToken(k, id)))
        }
    }
}

private val POLA_HP = Regex("""(\+62|62|0)8\d{7,12}""")

/** Simpan path foto baru (null = tanpa foto) dan kembalikan path lama. */
private fun gantiFoto(id: Int, baru: String?): String? = transaction {
    val lama = Pengguna.select(Pengguna.foto).where { Pengguna.id eq id }.single()[Pengguna.foto]
    Pengguna.update({ Pengguna.id eq id }) { it[foto] = baru }
    lama
}
