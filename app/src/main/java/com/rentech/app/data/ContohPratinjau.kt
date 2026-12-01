package com.rentech.app.data

/*
 * Data contoh KHUSUS untuk @Preview di Android Studio.
 * Layar sungguhan tidak boleh memakai isi file ini: datanya selalu dari server lewat RentechApi.
 */

val pratinjauPemilik = Pengguna(2, "Pemilik contoh", terverifikasi = true)
val pratinjauPenyewa = Pengguna(3, "Penyewa contoh", terverifikasi = true)

val pratinjauBarang = listOf(
    Barang(1, "Kamera mirrorless full-frame", "Kamera", hargaPerHari = 350_000, deposit = 2_000_000, 
        kelengkapan = "Lensa kit, baterai dua, kartu memori 64 GB", lokasi = "Medan Baru", lat = 3.5735, lon = 98.6563, pemilik = pratinjauPemilik),
    Barang(3, "Proyektor portabel", "Proyektor", hargaPerHari = 120_000, deposit = 1_000_000, 
        kelengkapan = "Kabel HDMI, remote, dan tripod mini", lokasi = "Medan Selayang", lat = 3.5541, lon = 98.6413, pemilik = pratinjauPemilik),
)

val pratinjauPesanan = Pesanan(
    id = 1, barang = pratinjauBarang[0], penyewa = pratinjauPenyewa,
    mulai = "2026-12-12", selesai = "2026-12-15", hari = 3, diantar = false, slot = 0,
    metode = "transfer", kodeUnik = 123, biayaSewa = 1_050_000, biayaLayanan = 25_000, biayaAntar = 0,
    deposit = 2_000_000, total = 3_075_123, status = "menunggu_pemilik", statusDana = "ditahan",
)

val pratinjauAkun = Akun(3, "Penyewa contoh", "penyewa@rentech.test", "0812 0000 0000", null, "penyewa", "terverifikasi")
