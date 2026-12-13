package com.rentech.server.admin

import com.rentech.server.barang.BarangDto
import com.rentech.server.pesanan.KewajibanDto
import com.rentech.server.pesanan.PesananDto
import com.rentech.server.rupiah
import kotlinx.html.*

/* Halaman ringkasan, pesanan, pencairan, pengguna, dan barang. Kerangka dan komponen bersama ada di AdminHalaman.kt. */

/** Nilai status di database → teks untuk admin. Urutannya dipakai untuk pilihan filter. */
val LABEL_STATUS = linkedMapOf(
    "menunggu_pemilik" to "Menunggu pemilik",
    "diterima_pemilik" to "Diterima pemilik",
    "berjalan" to "Berjalan",
    "sengketa" to "Sengketa",
    "selesai" to "Selesai",
    "ditolak_pemilik" to "Ditolak pemilik",
    "dibatalkan" to "Dibatalkan",
)

private val LABEL_DANA = mapOf(
    "belum" to "Belum dibayar",
    "menunggu_cek" to "Bukti perlu dicek",
    "ditahan" to "Ditahan Rentech",
    "diteruskan" to "Hak pemilik",
    "tunai" to "Tunai",
)

private val LABEL_VERIFIKASI = mapOf(
    "belum" to "Belum", "diperiksa" to "Menunggu dicek", "terverifikasi" to "Terverifikasi", "ditolak" to "Ditolak",
)

private fun FlowContent.angka(label: String, nilai: String, keterangan: String? = null) {
    div("kartu angka-kartu") {
        span("data-label") { +label }
        p("angka-besar") { +nilai }
        keterangan?.let { span("redup") { +it } }
    }
}

private fun FlowContent.tabel(vararg kepala: String, isi: TBODY.() -> Unit) {
    div("tabel-gulir") {
        table("tabel") {
            thead { tr { kepala.forEach { th { +it } } } }
            tbody { isi() }
        }
    }
}

private fun FlowContent.kolomCari(alamat: String, nilai: String, petunjuk: String) {
    form(action = alamat, method = FormMethod.get, classes = "cari") {
        input(type = InputType.search, name = "q") { value = nilai; placeholder = petunjuk; attributes["aria-label"] = petunjuk }
        button(type = ButtonType.submit, classes = "tombol kecil") { +"Cari" }
    }
}

private fun FlowContent.tombolAksi(alamat: String, teks: String, kelas: String = "") {
    form(action = alamat, method = FormMethod.post) {
        button(type = ButtonType.submit, classes = "tombol kecil $kelas".trim()) { +teks }
    }
}

fun FlowContent.isiRingkasan(r: RingkasanDto, tugas: Map<Menu, Int>) {
    judulHalaman("Ringkasan", "Keadaan Rentech hari ini dan pekerjaan yang menunggu tim.")
    val menunggu = tugas.filterValues { it > 0 }
    if (menunggu.isEmpty()) {
        kosong("Tidak ada yang perlu dikerjakan", "Dokumen, bukti transfer, dan pencairan baru akan muncul di sini.")
    } else {
        div("kartu") {
            h2 { +"Perlu dikerjakan" }
            ul("tugas") {
                menunggu.forEach { (m, n) -> li { a(href = m.alamat) { span { +m.judul }; span("lencana") { +"$n" } } } }
            }
        }
    }
    div("angka-grid") {
        angka("Pengguna", "${r.pengguna}", "${r.terverifikasi} terverifikasi")
        angka("Barang tampil", "${r.barangTampil}")
        angka("Pesanan dibuat bulan ini", "${r.pesananBulanIni}")
        angka("Sewa berjalan", "${r.sewaBerjalan}")
        angka("Nilai sewa bulan ini", rupiah(r.nilaiSewaBulanIni), "Hak pemilik")
        angka("Biaya layanan bulan ini", rupiah(r.layananBulanIni), "Pendapatan Rentech")
        angka("Dana sedang ditahan", rupiah(r.danaDitahan), "Transfer yang barangnya belum diserahkan")
    }
}

fun FlowContent.isiPesanan(daftar: List<PesananDto>, status: String) {
    judulHalaman("Pesanan", "Semua pesanan, terbaru dulu. Pesanan bisa dibatalkan selama barang belum diserahkan.")
    nav("saringan") {
        attributes["aria-label"] = "Saring menurut status"
        (listOf("" to "Semua") + LABEL_STATUS.toList()).forEach { (nilai, label) ->
            a(href = if (nilai.isEmpty()) "/admin/pesanan" else "/admin/pesanan?status=$nilai", classes = if (nilai == status) "aktif" else null) { +label }
        }
    }
    if (daftar.isEmpty()) return kosong("Tidak ada pesanan", "Belum ada pesanan dengan status ini.")
    tabel("Pesanan", "Barang", "Penyewa dan pemilik", "Tanggal", "Total", "Status", "") {
        daftar.take(BATAS_DAFTAR).forEach { p ->
            tr {
                td("angka") { +"#${p.id}" }
                td { +p.barang.nama }
                td { +p.penyewa.nama; br; span("redup") { +"dari ${p.barang.pemilik.nama}" } }
                td { +tanggal(p.mulai); br; span("redup") { +"sampai ${tanggal(p.selesai)}" } }
                td("angka") { +rupiah(p.total) }
                td { span("chip") { +(LABEL_STATUS[p.status] ?: p.status) }; br; span("redup") { +(LABEL_DANA[p.statusDana] ?: p.statusDana) } }
                td {
                    if (p.status in setOf("menunggu_pemilik", "diterima_pemilik")) details {
                        summary("tombol kecil bahaya-garis") { +"Batalkan…" }
                        form(action = "/admin/pesanan/${p.id}/batal", method = FormMethod.post, classes = "form-batal") {
                            label {
                                +"Alasan (dikirim ke penyewa dan pemilik)"
                                textArea(rows = "2") { name = "alasan"; required = true }
                            }
                            button(type = ButtonType.submit, classes = "tombol kecil bahaya") { +"Batalkan pesanan" }
                        }
                    }
                }
            }
        }
    }
}

fun FlowContent.isiPencairan(antrean: List<KewajibanDto>) {
    judulHalaman("Pencairan", "Transfer dulu dari rekening Rentech, baru tandai di sini. Penerima langsung dikabari.")
    if (antrean.isEmpty()) return kosong("Tidak ada yang perlu ditransfer", "Uang sewa, deposit, dan pengembalian dana akan muncul di sini.")
    p("redup") { +"${antrean.size} transfer, total ${rupiah(antrean.sumOf { it.jumlah })}" }
    tabel("Pesanan", "Untuk", "Keterangan", "Rekening", "Jumlah", "") {
        antrean.forEach { k ->
            val alamat = "/admin/pencairan/${k.pesananId}/${k.jenis.name}"
            tr {
                td("angka") { +"#${k.pesananId}" }
                td { strong { +k.nama } }
                td { +k.jenis.label; br; span("redup") { +k.barang } }
                td {
                    if (k.bank == null) span("redup") { +"Belum diisi" }
                    else { +"${k.bank} "; span("angka") { +k.noRekening.orEmpty() }; br; span("redup") { +"a.n. ${k.namaRekening.orEmpty()}" } }
                }
                td("angka") { strong { +rupiah(k.jumlah) } }
                td {
                    if (k.bank == null) tombolAksi("$alamat/minta-rekening", "Minta isi rekening")
                    else tombolAksi(alamat, "Sudah ditransfer", "utama")
                }
            }
        }
    }
}

fun FlowContent.isiPengguna(daftar: List<PenggunaAdminDto>, cari: String) {
    judulHalaman("Pengguna", "Akun yang diblokir langsung keluar dari aplikasi dan barangnya tidak tampil.")
    kolomCari("/admin/pengguna", cari, "Cari nama, email, atau nomor HP")
    if (daftar.isEmpty()) return kosong("Pengguna tidak ditemukan", "Coba kata lain.")
    tabel("Nama", "Kontak", "Verifikasi", "Barang", "Menyewa", "Mendaftar", "") {
        daftar.forEach { u ->
            tr {
                td { strong { +u.nama }; br; span("redup") { +(if (u.admin) "Admin" else if (u.peran == "pemilik") "Mode pemilik" else "Mode penyewa") } }
                td { +u.email; br; span("redup") { +u.noHp } }
                td { span("chip") { +(LABEL_VERIFIKASI[u.status] ?: u.status) } }
                td("angka") { +"${u.barang}" }
                td("angka") { +"${u.pesanan}" }
                td { +waktu(u.dibuat) }
                td {
                    if (!u.admin) {
                        if (u.diblokir) tombolAksi("/admin/pengguna/${u.id}/buka", "Buka blokir")
                        else tombolAksi("/admin/pengguna/${u.id}/blokir", "Blokir", "bahaya-garis")
                    }
                }
            }
        }
    }
}

fun FlowContent.isiBarang(daftar: List<BarangDto>, cari: String) {
    judulHalaman("Barang", "Tutup barang yang melanggar aturan. Pemilik dikabari dan tidak bisa membukanya sendiri.")
    kolomCari("/admin/barang", cari, "Cari nama barang atau pemilik")
    if (daftar.isEmpty()) return kosong("Barang tidak ditemukan", "Coba kata lain.")
    tabel("", "Barang", "Pemilik", "Harga per hari", "Deposit", "Keadaan", "") {
        daftar.forEach { b ->
            tr {
                td { b.foto.firstOrNull()?.let { img(src = it, alt = "", classes = "foto-mini") { attributes["loading"] = "lazy" } } }
                td { strong { +b.nama }; br; span("redup") { +"${b.kategori} · ${b.lokasi}" } }
                td { +b.pemilik.nama }
                td("angka") { +rupiah(b.hargaPerHari) }
                td("angka") { +rupiah(b.deposit) }
                td { span("chip") { +(if (b.ditutup) "Ditutup tim" else if (!b.tersedia) "Disembunyikan pemilik" else if (b.dipakaiHariIni) "Sedang disewa" else "Tampil") } }
                td {
                    if (b.ditutup) tombolAksi("/admin/barang/${b.id}/buka", "Buka lagi")
                    else tombolAksi("/admin/barang/${b.id}/tutup", "Tutup", "bahaya-garis")
                }
            }
        }
    }
}
