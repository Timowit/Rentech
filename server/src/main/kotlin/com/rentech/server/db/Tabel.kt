package com.rentech.server.db

import org.jetbrains.exposed.v1.core.ReferenceOption
import org.jetbrains.exposed.v1.core.dao.id.IntIdTable
import org.jetbrains.exposed.v1.javatime.date
import org.jetbrains.exposed.v1.javatime.timestampWithTimeZone

// Cerminan V1__skema_awal.sql. Skema diatur Flyway, bukan Exposed.

object Pengguna : IntIdTable("pengguna") {
    val nama = text("nama")
    val email = text("email")
    val noHp = text("no_hp")
    val sandiHash = text("sandi_hash")
    val foto = text("foto").nullable()
    val peranAktif = text("peran_aktif").default("penyewa")
    val admin = bool("admin").default(false)
    val statusVerifikasi = text("status_verifikasi").default("belum")
    val emailTerverifikasi = bool("email_terverifikasi").default(true)
    val sandiDiubah = timestampWithTimeZone("sandi_diubah").nullable()
    val bank = text("bank").nullable()
    val noRekening = text("no_rekening").nullable()
    val namaRekening = text("nama_rekening").nullable()
    val diblokir = bool("diblokir").default(false)
    val dihapusPada = timestampWithTimeZone("dihapus_pada").nullable()
    val dibuat = timestampWithTimeZone("dibuat").databaseGenerated()
}

object KodeOtp : IntIdTable("kode_otp") {
    val pengguna = reference("pengguna_id", Pengguna, onDelete = ReferenceOption.CASCADE)
    val tujuan = text("tujuan")
    val kodeHash = text("kode_hash")
    val kedaluwarsa = timestampWithTimeZone("kedaluwarsa")
    val percobaan = integer("percobaan").default(0)
    val dipakai = bool("dipakai").default(false)
    val dibuat = timestampWithTimeZone("dibuat").databaseGenerated()
}

object Verifikasi : IntIdTable("verifikasi") {
    val pengguna = reference("pengguna_id", Pengguna, onDelete = ReferenceOption.CASCADE)
    val fotoKtp = text("foto_ktp")
    val fotoSwafoto = text("foto_swafoto")
    val nik = text("nik")
    val status = text("status").default("diperiksa")
    val alasan = array<String>("alasan").default(emptyList())
    val diperiksaOleh = optReference("diperiksa_oleh", Pengguna)
    val diperiksaPada = timestampWithTimeZone("diperiksa_pada").nullable()
    val dibuat = timestampWithTimeZone("dibuat").databaseGenerated()
}

object Kategori : IntIdTable("kategori") {
    val nama = text("nama")
    val urutan = integer("urutan")
}

object Barang : IntIdTable("barang") {
    val pemilik = reference("pemilik_id", Pengguna)
    val kategori = reference("kategori_id", Kategori)
    val nama = text("nama")
    val hargaPerHari = long("harga_per_hari")
    val deposit = long("deposit")
    val kelengkapan = text("kelengkapan").default("")
    val kondisi = text("kondisi").default("Baik")
    val lokasi = text("lokasi").default("Medan Baru")
    val lat = double("lat").default(3.5735)
    val lon = double("lon").default(98.6563)
    val tersedia = bool("tersedia").default(true)
    val ditutup = bool("ditutup").default(false)
    val dibuat = timestampWithTimeZone("dibuat").databaseGenerated()
}

object FotoBarang : IntIdTable("foto_barang") {
    val barang = reference("barang_id", Barang, onDelete = ReferenceOption.CASCADE)
    val path = text("path")
    val urutan = integer("urutan").default(0)
}

object Pesanan : IntIdTable("pesanan") {
    val barang = reference("barang_id", Barang)
    val penyewa = reference("penyewa_id", Pengguna)
    val mulai = date("mulai")
    val selesai = date("selesai")
    val diantar = bool("diantar").default(false)
    val slot = integer("slot").default(0)
    val metode = text("metode")
    val kodeUnik = short("kode_unik").nullable()
    val biayaSewa = long("biaya_sewa")
    val biayaLayanan = long("biaya_layanan")
    val biayaAntar = long("biaya_antar")
    val deposit = long("deposit")
    val total = long("total")
    val status = text("status").default("menunggu_pemilik")
    val statusDana = text("status_dana").default("belum")
    val buktiTransfer = text("bukti_transfer").nullable()
    val alasanBukti = text("alasan_bukti").nullable()
    val diterimaPenyewaPada = timestampWithTimeZone("diterima_penyewa_pada").nullable()
    val statusDeposit = text("status_deposit").default("ditahan")
    val potonganDeposit = long("potongan_deposit").default(0)
    val laporanKerusakan = text("laporan_kerusakan").nullable()
    val fotoSerah = array<String>("foto_serah").default(emptyList())
    val fotoKembali = array<String>("foto_kembali").default(emptyList())
    val dikembalikanPada = timestampWithTimeZone("dikembalikan_pada").nullable()
    val diingatkan = bool("diingatkan").default(false)
    val dibuat = timestampWithTimeZone("dibuat").databaseGenerated()
}

object Ulasan : IntIdTable("ulasan") {
    val pesanan = reference("pesanan_id", Pesanan)
    val dari = reference("dari_id", Pengguna)
    val untuk = reference("untuk_id", Pengguna)
    val bintang = short("bintang")
    val isi = text("isi").default("")
    val dibuat = timestampWithTimeZone("dibuat").databaseGenerated()
}

object Pesan : IntIdTable("pesan") {
    val barang = reference("barang_id", Barang)
    val pesanan = optReference("pesanan_id", Pesanan)
    val pengirim = reference("pengirim_id", Pengguna)
    val penerima = reference("penerima_id", Pengguna)
    val teks = text("teks")
    val lat = double("lat").nullable()
    val lon = double("lon").nullable()
    val dibaca = bool("dibaca").default(false)
    val dibuat = timestampWithTimeZone("dibuat").databaseGenerated()
}

object TiketBantuan : IntIdTable("tiket_bantuan") {
    val pengguna = reference("pengguna_id", Pengguna)
    val topik = text("topik")
    val status = text("status").default("terbuka")
    val dibuat = timestampWithTimeZone("dibuat").databaseGenerated()
}

object PesanBantuan : IntIdTable("pesan_bantuan") {
    val tiket = reference("tiket_id", TiketBantuan, onDelete = ReferenceOption.CASCADE)
    val dariAdmin = bool("dari_admin")
    val teks = text("teks")
    val dibuat = timestampWithTimeZone("dibuat").databaseGenerated()
}

object Notifikasi : IntIdTable("notifikasi") {
    val pengguna = reference("pengguna_id", Pengguna, onDelete = ReferenceOption.CASCADE)
    val jenis = text("jenis")
    val judul = text("judul")
    val isi = text("isi")
    val tujuan = text("tujuan").default("tidak")
    val dibaca = bool("dibaca").default(false)
    val dibuat = timestampWithTimeZone("dibuat").databaseGenerated()
}

object DaftarTunggu : IntIdTable("daftar_tunggu") {
    val nama = text("nama")
    val email = text("email")
    val kota = text("kota")
    val peran = text("peran")
    val kabari = bool("kabari").default(true)
    val dibuat = timestampWithTimeZone("dibuat").databaseGenerated()
}

object Pencairan : IntIdTable("pencairan") {
    val pesanan = reference("pesanan_id", Pesanan)
    val jenis = text("jenis")
    val pengguna = reference("pengguna_id", Pengguna)
    val jumlah = long("jumlah")
    val admin = optReference("admin_id", Pengguna)
    val dibuat = timestampWithTimeZone("dibuat").databaseGenerated()
}
