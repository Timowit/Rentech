package com.rentech.app.data

import com.rentech.app.BuildConfig
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.OffsetDateTime
import java.util.Locale

/*
 * Bentuk data yang dikirim server. Nama kolom sama dengan JSON server (lihat kelas …Dto di server),
 * jadi kalau server menambah kolom, aplikasi tidak rusak (ignoreUnknownKeys).
 */

/** "/foto/publik/x.webp" dari server → URL lengkap untuk Coil. */
fun urlFoto(path: String?): String? = path?.let { if (it.startsWith("http")) it else BuildConfig.API_URL + it }

@Serializable
data class Pengguna(
    val id: Int,
    val nama: String,
    @SerialName("foto") val pathFoto: String? = null,
    val terverifikasi: Boolean = false,
) {
    val foto: String? get() = urlFoto(pathFoto)
}

@Serializable
data class Barang(
    val id: Int,
    val nama: String,
    val kategori: String,
    @SerialName("foto") val pathFoto: List<String> = emptyList(),
    val hargaPerHari: Long,
    val deposit: Long,
    val kelengkapan: String = "",
    /** "Baru", "Sangat baik", atau "Baik". */
    val kondisi: String = "Baik",
    /** Kecamatan pemilik. [lat]/[lon] adalah titik tengah kecamatan, bukan alamat pemilik. */
    val lokasi: String = "",
    val lat: Double = 0.0,
    val lon: Double = 0.0,
    val pemilik: Pengguna,
    /** false = disembunyikan pemiliknya dari pencarian. */
    val tersedia: Boolean = true,
    /** true = ditutup tim Rentech: tidak tampil di pencarian walau [tersedia]. */
    val ditutup: Boolean = false,
    /** Sedang dipesan atau disewa orang hari ini. */
    val dipakaiHariIni: Boolean = false,
    /** Rata-rata bintang dari penyewa barang ini, null kalau belum ada ulasan. */
    val rating: Double? = null,
    val jumlahUlasan: Int = 0,
) {
    /** Foto utama, atau null kalau barang belum punya foto. */
    val foto: String? get() = urlFoto(pathFoto.firstOrNull())

    val semuaFoto: List<String> get() = pathFoto.mapNotNull(::urlFoto)

    /** Jarak dari [LokasiSaya] dalam km. Ikut berubah saat pengguna mengganti lokasi. */
    val jarakKm: Double get() = LokasiSaya.jarakKe(lat, lon)

    /** Misalnya "1,2 km". */
    val jarak: String get() = teksJarak(jarakKm)
}

@Serializable
data class ProfilPemilik(
    val pemilik: Pengguna,
    val barang: List<Barang>,
    /** Rata-rata bintang dari penyewa, null kalau belum ada ulasan. */
    val rating: Double? = null,
    val ulasan: List<Ulasan> = emptyList(),
)

@Serializable
data class Ulasan(val dari: String, val bintang: Int, val isi: String, val tanggal: String, val barang: String)

/** Satu baris di daftar chat (GET /percakapan). */
@Serializable
data class Percakapan(
    val barang: Barang,
    val lawan: Pengguna,
    val pesanTerakhir: String,
    val waktu: String,
    val keluar: Boolean,
    val belumDibaca: Int,
)

/** Tujuan uang sewa, deposit, dan pengembalian dana. */
@Serializable
data class Rekening(val bank: String, val nomor: String, val atasNama: String)

/** Akun yang sedang masuk (GET /akun/saya). */
@Serializable
data class Akun(
    val id: Int,
    val nama: String,
    val email: String,
    val noHp: String,
    @SerialName("foto") val pathFoto: String? = null,
    val peranAktif: String,
    val statusVerifikasi: String,
    val alasanDitolak: List<String> = emptyList(),
    /** null = belum diisi. */
    val rekening: Rekening? = null,
) {
    val foto: String? get() = urlFoto(pathFoto)
    val terverifikasi: Boolean get() = statusVerifikasi == "terverifikasi"
}

@Serializable
data class Pesanan(
    val id: Int,
    val barang: Barang,
    val penyewa: Pengguna,
    val mulai: String,
    val selesai: String,
    val hari: Long,
    val diantar: Boolean,
    val slot: Int,
    val metode: String,
    val kodeUnik: Int? = null,
    val biayaSewa: Long,
    val biayaLayanan: Long,
    val biayaAntar: Long,
    val deposit: Long,
    val total: Long,
    /** menunggu_pemilik, diterima_pemilik, ditolak_pemilik, berjalan, sengketa, selesai, dibatalkan */
    val status: String,
    /** belum, menunggu_cek, ditahan, diteruskan, tunai */
    val statusDana: String,
    val alasanBukti: String? = null,
    /** ditahan, dikembalikan, dipotong */
    val statusDeposit: String = "ditahan",
    /** Usulan pemilik saat sengketa, atau potongan final setelah diputuskan tim Rentech. */
    val potonganDeposit: Long = 0,
    val laporanKerusakan: String? = null,
    val diulasPenyewa: Boolean = false,
    val diulasPemilik: Boolean = false,
    /** Rata-rata bintang penyewa dari para pemilik, null kalau belum ada. */
    val ratingPenyewa: Double? = null,
) {
    val tanggalMulai: LocalDate get() = LocalDate.parse(mulai)
    val tanggalSelesai: LocalDate get() = LocalDate.parse(selesai)
    val tunai: Boolean get() = metode == "tunai"

    /** Masih berjalan: belum ditolak, dibatalkan, atau selesai. Sengketa masih menunggu keputusan tim. */
    val aktif: Boolean get() = status in setOf("menunggu_pemilik", "diterima_pemilik", "berjalan", "sengketa")

    /** Sama dengan syarat di server: barang belum diterima dan bukti transfer belum dikirim. */
    val bisaDibatalkan: Boolean get() = status in setOf("menunggu_pemilik", "diterima_pemilik") && statusDana in setOf("belum", "tunai")
}

@Serializable
data class Notifikasi(
    val id: Int,
    val jenis: String,
    val judul: String,
    val isi: String,
    val waktu: String,
    val hariIni: Boolean,
    val tujuan: String,
    val dibaca: Boolean,
) {
    val dibuat: OffsetDateTime get() = OffsetDateTime.parse(waktu)
}

/** Satu pesan di chat atau Hubungi tim. keluar = dikirim oleh saya. [lat]/[lon] = lokasi yang dibagikan. */
@Serializable
data class Pesan(
    val teks: String,
    val waktu: String,
    val keluar: Boolean,
    val id: Int = 0,
    val lat: Double? = null,
    val lon: Double? = null,
)

@Serializable
data class Tiket(val id: Int, val topik: String, val status: String, val pesan: List<Pesan>)

/** GET /pendapatan: pendapatan pemilik dan rinciannya per sewa. */
@Serializable
data class Pendapatan(val diterima: Long, val ditahan: Long, val bulanIni: Long, val rincian: List<BarisPendapatan>)

/** [status]: "diterima" atau "ditahan". */
@Serializable
data class BarisPendapatan(
    val pesananId: Int,
    val barang: String,
    val penyewa: String,
    val mulai: String,
    val selesai: String,
    val jumlah: Long,
    val status: String,
    val keterangan: String,
)

/** 4.5 → "4,5". */
fun teksRating(nilai: Double): String = String.format(Locale("id", "ID"), "%.1f", nilai)

/** 350000 → "Rp350.000". */
fun rupiah(nilai: Long): String = "Rp" + String.format(Locale.US, "%,d", nilai).replace(',', '.')
