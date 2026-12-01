package com.rentech.server.akun

import com.rentech.server.Gagal
import com.rentech.server.Konfigurasi
import com.rentech.server.db.KodeOtp
import com.rentech.server.db.Pengguna
import com.rentech.server.jsonRentech
import io.ktor.http.HttpStatusCode
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonPrimitive
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insertAndGetId
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update
import org.slf4j.LoggerFactory
import java.net.URI
import java.net.URLEncoder
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.security.SecureRandom
import java.time.Duration
import java.time.OffsetDateTime
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/** Kode tetap selama OTP_DEV=true. Tidak pernah dikirim ke mana pun. */
const val KODE_OTP_DEV = "123456"

private val MASA_KODE = Duration.ofMinutes(10)
private val JEDA_KIRIM_ULANG = Duration.ofSeconds(45)
private const val MAKS_PERCOBAAN = 5

/** Hasil meminta kode. [tujuan] nomor HP yang disamarkan, [dev] = kode uji coba (123456), tidak dikirim. */
@Serializable
data class KirimKodeKeluar(val tujuan: String, val dev: Boolean, val terkirim: Boolean = true)

/** Pengirim pesan ke nomor HP. Di tes diganti pengirim palsu yang mencatat pesan. */
fun interface PengirimPesan {
    fun kirim(noHp: String, teks: String)
}

/**
 * Kirim lewat WhatsApp memakai API Fonnte (https://fonnte.com).
 * Nomor diawali 0 diubah Fonnte ke 62 lewat countryCode.
 */
class PengirimFonnte(private val token: String) : PengirimPesan {
    private val http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build()

    override fun kirim(noHp: String, teks: String) {
        fun enc(s: String) = URLEncoder.encode(s, Charsets.UTF_8)
        val badan = "target=${enc(noHp)}&message=${enc(teks)}&countryCode=62"
        val minta = HttpRequest.newBuilder(URI("https://api.fonnte.com/send"))
            .timeout(Duration.ofSeconds(15))
            .header("Authorization", token)
            .header("Content-Type", "application/x-www-form-urlencoded")
            .POST(HttpRequest.BodyPublishers.ofString(badan))
            .build()
        val hasil = runCatching { http.send(minta, HttpResponse.BodyHandlers.ofString()) }.getOrElse {
            log.warn("Fonnte tidak terjangkau: {}", it.message)
            throw Gagal(HttpStatusCode.BadGateway, "Kode belum bisa dikirim. Coba lagi sebentar lagi.")
        }
        val ok = runCatching { jsonRentech.parseToJsonElement(hasil.body()) as JsonObject }.getOrNull()
            ?.get("status")?.jsonPrimitive?.booleanOrNull == true
        if (hasil.statusCode() !in 200..299 || !ok) {
            log.warn("Fonnte menolak pengiriman ({}): {}", hasil.statusCode(), hasil.body().take(200))
            throw Gagal(HttpStatusCode.BadGateway, "Kode belum bisa dikirim ke nomor ini. Periksa nomor HP atau coba lagi.")
        }
    }

    private companion object {
        val log = LoggerFactory.getLogger(PengirimFonnte::class.java)
    }
}

/** Pengirim sesuai konfigurasi: Fonnte kalau tokennya ada, selain itu tidak ada. */
fun pengirimDariKonfigurasi(k: Konfigurasi): PengirimPesan? = k.fonnteToken?.let(::PengirimFonnte)

/** "081234567890" → "0812•••7890". */
fun samarkanHp(noHp: String): String {
    val d = noHp.filter(Char::isDigit)
    return if (d.length < 8) "nomor HP akunmu" else d.take(4) + "•••" + d.takeLast(4)
}

/** Membuat, mengirim, dan memeriksa kode verifikasi 6 digit. */
class LayananKode(private val k: Konfigurasi, private val pengirim: PengirimPesan?) {
    private val acak = SecureRandom()

    private fun hash(penggunaId: Int, kode: String): String {
        val mac = Mac.getInstance("HmacSHA256").apply { init(SecretKeySpec(k.jwtSecret.toByteArray(), "HmacSHA256")) }
        return mac.doFinal("$penggunaId:$kode".toByteArray()).joinToString("") { "%02x".format(it) }
    }

    /**
     * Buat kode baru untuk [tujuan] ("daftar" atau "sandi") dan kirim ke nomor HP pengguna.
     * Kode lama untuk tujuan yang sama otomatis tidak berlaku. Minta ulang dibatasi sekali tiap 45 detik.
     */
    fun kirim(penggunaId: Int, tujuan: String): KirimKodeKeluar {
        val noHp = transaction {
            Pengguna.select(Pengguna.noHp).where { Pengguna.id eq penggunaId }.single()[Pengguna.noHp]
        }
        val kode = if (k.otpDev) KODE_OTP_DEV else (0 until 6).joinToString("") { acak.nextInt(10).toString() }
        val idKode = transaction {
            val terakhir = KodeOtp.select(KodeOtp.dibuat)
                .where { (KodeOtp.pengguna eq penggunaId) and (KodeOtp.tujuan eq tujuan) }
                .orderBy(KodeOtp.id, SortOrder.DESC).firstOrNull()?.get(KodeOtp.dibuat)
            if (terakhir != null && terakhir.plus(JEDA_KIRIM_ULANG).isAfter(OffsetDateTime.now())) {
                throw Gagal(HttpStatusCode.TooManyRequests, "Tunggu sebentar sebelum meminta kode baru")
            }
            KodeOtp.update({ (KodeOtp.pengguna eq penggunaId) and (KodeOtp.tujuan eq tujuan) }) { it[dipakai] = true }
            KodeOtp.insertAndGetId {
                it[pengguna] = penggunaId
                it[KodeOtp.tujuan] = tujuan
                it[kodeHash] = hash(penggunaId, kode)
                it[kedaluwarsa] = OffsetDateTime.now().plus(MASA_KODE)
            }
        }
        if (k.otpDev) return KirimKodeKeluar(samarkanHp(noHp), dev = true)
        val p = pengirim ?: run {
            transaction { KodeOtp.deleteWhere { KodeOtp.id eq idKode } }
            throw Gagal(HttpStatusCode.ServiceUnavailable, "Pengiriman kode belum diatur. Hubungi tim Rentech.")
        }
        val isi = when (tujuan) {
            "sandi" -> "Kode untuk membuat kata sandi baru Rentech: $kode\nBerlaku 10 menit. Abaikan pesan ini kalau kamu tidak memintanya."
            else -> "Kode verifikasi Rentech: $kode\nBerlaku 10 menit. Jangan berikan kode ini kepada siapa pun."
        }
        try {
            p.kirim(noHp, isi)
        } catch (e: Exception) {
            // Kode yang gagal dikirim dihapus supaya pengguna bisa langsung mencoba lagi.
            transaction { KodeOtp.deleteWhere { KodeOtp.id eq idKode } }
            throw e
        }
        return KirimKodeKeluar(samarkanHp(noHp), dev = false)
    }

    /** Cocokkan kode terbaru. Benar: kode dipakai habis. Salah: percobaan bertambah, maksimal 5 kali. */
    fun periksa(penggunaId: Int, tujuan: String, kode: String) {
        val salah = Gagal(HttpStatusCode.Unauthorized, "Kode OTP salah")
        val benar = transaction {
            val r = KodeOtp.selectAll()
                .where { (KodeOtp.pengguna eq penggunaId) and (KodeOtp.tujuan eq tujuan) and (KodeOtp.dipakai eq false) }
                .orderBy(KodeOtp.id, SortOrder.DESC).firstOrNull() ?: return@transaction null
            val id = r[KodeOtp.id]
            when {
                r[KodeOtp.kedaluwarsa].isBefore(OffsetDateTime.now()) -> throw Gagal(HttpStatusCode.Unauthorized, "Kode sudah kedaluwarsa. Minta kode baru.")
                r[KodeOtp.percobaan] >= MAKS_PERCOBAAN -> throw Gagal(HttpStatusCode.Unauthorized, "Terlalu banyak percobaan. Minta kode baru.")
                r[KodeOtp.kodeHash] == hash(penggunaId, kode.trim()) -> {
                    KodeOtp.update({ KodeOtp.id eq id }) { it[dipakai] = true }
                    true
                }
                else -> {
                    KodeOtp.update({ KodeOtp.id eq id }) { it[percobaan] = r[KodeOtp.percobaan] + 1 }
                    false
                }
            }
        }
        if (benar != true) throw salah
    }
}
