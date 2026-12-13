package com.rentech.app.data

import com.rentech.app.BuildConfig
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.forms.MultiPartFormDataContent
import io.ktor.client.request.forms.formData
import io.ktor.client.request.parameter
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.LocalDate

/** Kegagalan yang pesannya boleh langsung ditampilkan ke pengguna. */
class GagalApi(pesan: String, val status: Int = 0) : Exception(pesan)

private const val PESAN_JARINGAN = "Tidak bisa terhubung ke server. Periksa internet kamu, lalu coba lagi."

@Serializable private data class PesanGagal(val pesan: String)
@Serializable private data class Token(val token: String)

/** Status HTTP dari server saat email akun belum diverifikasi: aplikasi membuka layar OTP. */
const val STATUS_PERLU_OTP = 428

/** Hasil meminta kode verifikasi. [tujuan] email yang disamarkan; [dev] = kode uji coba 123456, tidak dikirim. */
@Serializable
data class KirimKode(val tujuan: String = "", val dev: Boolean = false, val terkirim: Boolean = true) {
    /** Catatan di bawah judul layar kode. */
    val catatan: String
        get() = when {
            dev -> "Selama uji coba, email belum dikirim. Pakai kode 123456."
            !terkirim -> "Kode belum terkirim. Ketuk Kirim ulang kode sebentar lagi."
            else -> "Kode dikirim ke $tujuan. Cek juga folder Spam."
        }
}

/**
 * Satu-satunya pintu ke server Rentech. Layar tidak membuat permintaan HTTP sendiri.
 * Setiap fungsi melempar [GagalApi] dengan pesan berbahasa Indonesia kalau gagal.
 */
object RentechApi {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private val klien = HttpClient(OkHttp) {
        expectSuccess = false
        install(ContentNegotiation) { json(json) }
        install(HttpTimeout) { requestTimeoutMillis = 30_000 }
        defaultRequest { url(BuildConfig.API_URL + "/") }
    }

    /** Kirim permintaan dengan token, ubah error jadi [GagalApi], lalu baca isi JSON-nya. */
    private suspend inline fun <reified T> minta(metode: HttpMethod, alamat: String, noinline isi: HttpRequestBuilder.() -> Unit = {}): T {
        val r = kirim(metode, alamat, isi)
        return if (T::class == Unit::class) Unit as T else r.body()
    }

    private suspend fun kirim(metode: HttpMethod, alamat: String, isi: HttpRequestBuilder.() -> Unit): HttpResponse {
        val r = try {
            klien.request(alamat) {
                method = metode
                Sesi.token?.let { bearerAuth(it) }
                isi()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw GagalApi(PESAN_JARINGAN)
        }
        if (r.status.isSuccess()) return r
        if (r.status == HttpStatusCode.Unauthorized && Sesi.token != null) Sesi.tokenDitolak()
        val pesan = runCatching { r.body<PesanGagal>().pesan }.getOrNull()?.takeIf { it.isNotBlank() }
            ?: "Terjadi kendala di server (${r.status.value}). Coba lagi sebentar lagi."
        throw GagalApi(pesan, r.status.value)
    }

    private fun HttpRequestBuilder.jsonBody(isi: Any) {
        contentType(ContentType.Application.Json)
        setBody(isi)
    }

    /** Isi multipart: kolom teks dan foto JPEG. */
    private fun HttpRequestBuilder.formulir(teks: Map<String, String>, foto: Map<String, ByteArray>) {
        setBody(MultiPartFormDataContent(formData {
            teks.forEach { (k, v) -> append(k, v) }
            foto.forEach { (k, v) ->
                append(k, v, Headers.build {
                    append(HttpHeaders.ContentType, "image/jpeg")
                    append(HttpHeaders.ContentDisposition, "filename=\"$k.jpg\"")
                })
            }
        }))
    }

    // ---------- Akun ----------

    @Serializable private data class MasukMasuk(val email: String, val sandi: String)
    @Serializable private data class DaftarMasuk(val nama: String, val email: String, val noHp: String, val sandi: String)
    @Serializable private data class OtpMasuk(val email: String, val kode: String)
    @Serializable private data class EmailMasuk(val email: String)
    @Serializable private data class AturSandiMasuk(val email: String, val kode: String, val sandi: String)
    @Serializable private data class UbahSaya(val peranAktif: String)

    suspend fun masuk(email: String, sandi: String): Akun {
        val t: Token = minta(HttpMethod.Post, "akun/masuk") { jsonBody(MasukMasuk(email.trim(), sandi)) }
        Sesi.simpan(t.token)
        return saya()
    }

    /** Daftar akun baru. Server langsung mengirim kode verifikasi ke email. */
    suspend fun daftar(nama: String, email: String, noHp: String, sandi: String): KirimKode =
        minta(HttpMethod.Post, "akun/daftar") { jsonBody(DaftarMasuk(nama.trim(), email.trim(), noHp.trim(), sandi)) }

    suspend fun kirimUlangOtp(email: String): KirimKode =
        minta(HttpMethod.Post, "akun/otp/kirim") { jsonBody(EmailMasuk(email.trim())) }

    /** Kirim kode untuk membuat kata sandi baru ke email akun. */
    suspend fun lupaSandi(email: String): KirimKode =
        minta(HttpMethod.Post, "akun/lupa-sandi") { jsonBody(EmailMasuk(email.trim())) }

    /** Kata sandi baru dengan kode dari email. Token di perangkat lain berhenti berlaku. */
    suspend fun aturSandi(email: String, kode: String, sandi: String) {
        minta<Unit>(HttpMethod.Post, "akun/atur-sandi") { jsonBody(AturSandiMasuk(email.trim(), kode, sandi)) }
    }

    /** Selama uji coba (OTP_DEV di server), kode OTP selalu 123456. */
    suspend fun verifikasiOtp(email: String, kode: String): Akun {
        val t: Token = minta(HttpMethod.Post, "akun/otp") { jsonBody(OtpMasuk(email.trim(), kode)) }
        Sesi.simpan(t.token)
        return saya()
    }

    suspend fun saya(): Akun = minta(HttpMethod.Get, "akun/saya")

    suspend fun gantiPeran(peran: String): Akun = minta(HttpMethod.Patch, "akun/saya") { jsonBody(UbahSaya(peran)) }

    @Serializable private data class UbahProfil(val nama: String, val noHp: String)
    @Serializable private data class GantiSandiMasuk(val lama: String, val baru: String)
    @Serializable private data class HapusAkunMasuk(val sandi: String)

    suspend fun ubahProfil(nama: String, noHp: String): Akun =
        minta(HttpMethod.Patch, "akun/saya") { jsonBody(UbahProfil(nama.trim(), noHp.trim())) }

    suspend fun gantiFotoProfil(foto: ByteArray): Akun =
        minta(HttpMethod.Post, "akun/saya/foto") { formulir(emptyMap(), mapOf("foto" to foto)) }

    suspend fun hapusFotoProfil(): Akun = minta(HttpMethod.Delete, "akun/saya/foto")

    suspend fun simpanRekening(r: Rekening): Akun = minta(HttpMethod.Put, "akun/saya/rekening") { jsonBody(r) }

    /** Perangkat lain keluar dari akun; HP ini menerima token baru. */
    suspend fun gantiSandi(lama: String, baru: String) {
        val t: Token = minta(HttpMethod.Post, "akun/ganti-sandi") { jsonBody(GantiSandiMasuk(lama, baru)) }
        Sesi.simpan(t.token)
    }

    suspend fun hapusAkun(sandi: String) {
        minta<Unit>(HttpMethod.Post, "akun/hapus") { jsonBody(HapusAkunMasuk(sandi)) }
        Sesi.hapus()
    }

    suspend fun keluar() = Sesi.hapus()

    suspend fun kirimVerifikasi(nik: String, ktp: ByteArray, swafoto: ByteArray) {
        minta<Unit>(HttpMethod.Post, "verifikasi") { formulir(mapOf("nik" to nik), mapOf("ktp" to ktp, "swafoto" to swafoto)) }
    }

    // ---------- Barang ----------

    suspend fun kategori(): List<String> = minta(HttpMethod.Get, "kategori")

    suspend fun cariBarang(kueri: String = "", kategori: String = "", hargaMaks: Long? = null): List<Barang> =
        minta(HttpMethod.Get, "barang") {
            if (kueri.isNotBlank()) parameter("q", kueri.trim())
            if (kategori.isNotBlank()) parameter("kategori", kategori)
            hargaMaks?.let { parameter("hargaMaks", it) }
        }

    suspend fun barang(id: Int): Barang = minta(HttpMethod.Get, "barang/$id")

    /** Kecamatan Medan beserta titik tengahnya. Dimuat sekali lalu disimpan. */
    suspend fun lokasi(): List<Kecamatan> = daftarKecamatan ?: minta<List<Kecamatan>>(HttpMethod.Get, "lokasi").also { daftarKecamatan = it }

    @Volatile private var daftarKecamatan: List<Kecamatan>? = null

    /** Tanggal yang sudah dipesan orang lain, untuk kalender sewa. */
    suspend fun tanggalTerpakai(barangId: Int): Set<LocalDate> =
        minta<List<String>>(HttpMethod.Get, "barang/$barangId/tanggal-terpakai").map(LocalDate::parse).toSet()

    suspend fun profilPemilik(penggunaId: Int): ProfilPemilik = minta(HttpMethod.Get, "pemilik/$penggunaId")

    suspend fun tambahBarang(
        nama: String,
        kategori: String,
        hargaPerHari: Long,
        deposit: Long,
        kelengkapan: String,
        kondisi: String,
        lokasi: String,
        foto: List<ByteArray>,
    ): Barang = minta(HttpMethod.Post, "barang") {
        formulir(
            mapOf(
                "nama" to nama, "kategori" to kategori, "hargaPerHari" to hargaPerHari.toString(),
                "deposit" to deposit.toString(), "kelengkapan" to kelengkapan, "kondisi" to kondisi, "lokasi" to lokasi,
            ),
            // foto0, foto1, … supaya urutannya terjaga di server.
            foto.mapIndexed { i, f -> "foto$i" to f }.toMap(),
        )
    }

    /** Semua barang saya, termasuk yang disembunyikan. */
    suspend fun barangSaya(): List<Barang> = minta(HttpMethod.Get, "barang-saya")

    @Serializable
    private data class UbahBarang(
        val nama: String, val hargaPerHari: Long, val deposit: Long, val kelengkapan: String, val kondisi: String, val lokasi: String,
    )
    @Serializable private data class UbahTersedia(val tersedia: Boolean)

    suspend fun ubahBarang(id: Int, nama: String, hargaPerHari: Long, deposit: Long, kelengkapan: String, kondisi: String, lokasi: String): Barang =
        minta(HttpMethod.Patch, "barang/$id") { jsonBody(UbahBarang(nama, hargaPerHari, deposit, kelengkapan, kondisi, lokasi)) }

    suspend fun tambahFotoBarang(id: Int, foto: List<ByteArray>): Barang =
        minta(HttpMethod.Post, "barang/$id/foto") { formulir(emptyMap(), foto.mapIndexed { i, f -> "foto$i" to f }.toMap()) }

    /** [path] = salah satu isi [Barang.pathFoto]. */
    suspend fun hapusFotoBarang(id: Int, path: String): Barang =
        minta(HttpMethod.Delete, "barang/$id/foto") { parameter("foto", path) }

    /** Ulasan dari penyewa barang ini, terbaru dulu. */
    suspend fun ulasanBarang(id: Int): List<Ulasan> = minta(HttpMethod.Get, "barang/$id/ulasan")

    /** Sembunyikan barang dari pencarian, atau tampilkan lagi. */
    suspend fun aturTersedia(id: Int, tersedia: Boolean): Barang =
        minta(HttpMethod.Patch, "barang/$id") { jsonBody(UbahTersedia(tersedia)) }

    // ---------- Pesanan ----------

    @Serializable
    private data class PesananMasuk(
        val barangId: Int, val mulai: String, val selesai: String, val diantar: Boolean, val slot: Int, val metode: String,
    )

    suspend fun buatPesanan(barangId: Int, mulai: LocalDate, selesai: LocalDate, diantar: Boolean, slot: Int, tunai: Boolean): Pesanan =
        minta(HttpMethod.Post, "pesanan") {
            jsonBody(PesananMasuk(barangId, mulai.toString(), selesai.toString(), diantar, slot, if (tunai) "tunai" else "transfer"))
        }

    /** Pesanan saya sebagai penyewa, terbaru dulu. */
    suspend fun pesananSaya(): List<Pesanan> = minta(HttpMethod.Get, "pesanan/saya")

    /** Pesanan untuk barang milik saya, terbaru dulu. */
    suspend fun pesananMasuk(): List<Pesanan> = minta(HttpMethod.Get, "pesanan/masuk")

    suspend fun terimaPesanan(id: Int): Pesanan = minta(HttpMethod.Post, "pesanan/$id/terima")

    suspend fun tolakPesanan(id: Int): Pesanan = minta(HttpMethod.Post, "pesanan/$id/tolak")

    /** Penyewa membatalkan sebelum barang diterima dan sebelum bukti transfer dikirim. */
    suspend fun batalkanPesanan(id: Int): Pesanan = minta(HttpMethod.Post, "pesanan/$id/batal")

    suspend fun kirimBukti(pesananId: Int, foto: ByteArray): Pesanan =
        minta(HttpMethod.Post, "pesanan/$pesananId/bukti") { formulir(emptyMap(), mapOf("bukti" to foto)) }

    /** [foto] = foto kondisi saat barang diterima (boleh kosong), disimpan privat sebagai bukti kalau ada sengketa. */
    suspend fun konfirmasiDiterima(pesananId: Int, foto: List<ByteArray> = emptyList()): Pesanan =
        minta(HttpMethod.Post, "pesanan/$pesananId/diterima") {
            if (foto.isNotEmpty()) formulir(emptyMap(), foto.mapIndexed { i, f -> "foto$i" to f }.toMap())
        }

    /**
     * Pemilik menerima barang kembali. [baik] = true: sewa selesai, deposit dikembalikan.
     * false: laporan kerusakan dengan [catatan], [potongan] usulan, dan [foto]; tim Rentech yang memutuskan.
     */
    suspend fun terimaKembali(pesananId: Int, baik: Boolean, catatan: String = "", potongan: Long = 0, foto: List<ByteArray> = emptyList()): Pesanan =
        minta(HttpMethod.Post, "pesanan/$pesananId/kembali") {
            formulir(
                mapOf("kondisi" to if (baik) "baik" else "rusak", "catatan" to catatan, "potongan" to potongan.toString()),
                foto.mapIndexed { i, f -> "foto$i" to f }.toMap(),
            )
        }

    /** Pendapatan saya sebagai pemilik. */
    suspend fun pendapatan(): Pendapatan = minta(HttpMethod.Get, "pendapatan")

    @Serializable private data class UlasanMasuk(val bintang: Int, val isi: String)

    suspend fun kirimUlasan(pesananId: Int, bintang: Int, isi: String) {
        minta<Unit>(HttpMethod.Post, "pesanan/$pesananId/ulasan") { jsonBody(UlasanMasuk(bintang, isi)) }
    }

    // ---------- Chat dengan pemilik ----------

    @Serializable private data class TeksMasuk(val teks: String, val lat: Double? = null, val lon: Double? = null)

    /** Semua percakapan saya, terbaru dulu. */
    suspend fun daftarPercakapan(): List<Percakapan> = minta(HttpMethod.Get, "percakapan")

    /** Pesan setelah id [setelah]. Pemilik wajib mengisi [dengan] (id penyewa); penyewa tidak perlu. */
    suspend fun percakapan(barangId: Int, dengan: Int? = null, setelah: Int = 0): List<Pesan> =
        minta(HttpMethod.Get, "percakapan/$barangId") {
            dengan?.let { parameter("dengan", it) }
            parameter("setelah", setelah)
        }

    suspend fun kirimPesan(barangId: Int, teks: String, dengan: Int? = null) {
        minta<Unit>(HttpMethod.Post, "percakapan/$barangId") {
            dengan?.let { parameter("dengan", it) }
            jsonBody(TeksMasuk(teks))
        }
    }

    /** Bagikan titik lokasi (misalnya tempat serah terima) di chat barang. */
    suspend fun bagikanLokasi(barangId: Int, lat: Double, lon: Double, dengan: Int? = null) {
        minta<Unit>(HttpMethod.Post, "percakapan/$barangId") {
            dengan?.let { parameter("dengan", it) }
            jsonBody(TeksMasuk("Lokasi serah terima", lat, lon))
        }
    }

    // ---------- Notifikasi ----------

    suspend fun notifikasi(): List<Notifikasi> = minta(HttpMethod.Get, "notifikasi")

    suspend fun tandaiSemuaDibaca() = minta<Unit>(HttpMethod.Post, "notifikasi/dibaca-semua")

    suspend fun tandaiDibaca(id: Int) = minta<Unit>(HttpMethod.Post, "notifikasi/$id/dibaca")

    // ---------- Daftar tunggu ----------

    @Serializable private data class DaftarTungguMasuk(val nama: String, val email: String, val kota: String, val peran: String, val kabari: Boolean)

    /** Tanpa masuk. Mendaftar lagi dengan email yang sama memperbarui isian. */
    suspend fun gabungDaftarTunggu(nama: String, email: String, kota: String, pemilik: Boolean, kabari: Boolean) {
        minta<Unit>(HttpMethod.Post, "daftar-tunggu") {
            jsonBody(DaftarTungguMasuk(nama.trim(), email.trim(), kota.trim(), if (pemilik) "pemilik" else "penyewa", kabari))
        }
    }

    // ---------- Hubungi tim ----------

    @Serializable private data class TiketMasuk(val topik: String, val teks: String?)

    /** [topik] = nama enum TopikBantuan, misalnya "Verifikasi". */
    suspend fun bukaTiket(topik: String, teks: String?): Tiket =
        minta(HttpMethod.Post, "bantuan") { jsonBody(TiketMasuk(topik, teks)) }

    suspend fun pesanTiket(tiketId: Int, setelah: Int): List<Pesan> =
        minta(HttpMethod.Get, "bantuan/$tiketId") { parameter("setelah", setelah) }

    suspend fun kirimKeTim(tiketId: Int, teks: String) {
        minta<Unit>(HttpMethod.Post, "bantuan/$tiketId") { jsonBody(TeksMasuk(teks)) }
    }
}
