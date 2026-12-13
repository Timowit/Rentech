package com.rentech.server.admin

import com.rentech.server.ZONA_WIB
import com.rentech.server.bantuan.TiketRingkasDto
import com.rentech.server.daftartunggu.PesertaDto
import com.rentech.server.pesanan.BuktiAntreanDto
import com.rentech.server.pesanan.KerusakanAntreanDto
import com.rentech.server.rupiah
import com.rentech.server.sosial.PesanDto
import com.rentech.server.verifikasi.ALASAN_BAKU
import com.rentech.server.verifikasi.VerifikasiAntreanDto
import kotlinx.html.*
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/*
 * Semua HTML dasbor ada di sini. Teks yang berasal dari pengguna selalu lewat +"..." atau atribut kotlinx.html,
 * yang otomatis di-escape, jadi aman dari HTML sisipan.
 */

/** Menu samping. Angka lencana diambil dari antrean sungguhan. */
enum class Menu(val judul: String, val alamat: String) {
    Ringkasan("Ringkasan", "/admin/ringkasan"),
    Verifikasi("Verifikasi identitas", "/admin/verifikasi"),
    Bukti("Bukti transfer", "/admin/bukti"),
    Pencairan("Pencairan", "/admin/pencairan"),
    Kerusakan("Laporan kerusakan", "/admin/kerusakan"),
    Bantuan("Hubungi tim", "/admin/bantuan"),
    Pesanan("Pesanan", "/admin/pesanan"),
    Pengguna("Pengguna", "/admin/pengguna"),
    Barang("Barang", "/admin/barang"),
    DaftarTunggu("Daftar tunggu", "/admin/daftar-tunggu"),
}

/** Pesan setelah aksi (pola Post/Redirect/Get). */
data class Kabar(val info: String?, val galat: String?)

private val FORMAT_WAKTU = DateTimeFormatter.ofPattern("d MMM yyyy · HH.mm", Locale.forLanguageTag("id"))
private val FORMAT_TANGGAL = DateTimeFormatter.ofPattern("EEE, d MMM yyyy", Locale.forLanguageTag("id"))

internal fun waktu(iso: String) = runCatching { OffsetDateTime.parse(iso).atZoneSameInstant(ZONA_WIB).format(FORMAT_WAKTU) }.getOrDefault(iso)
internal fun tanggal(iso: String) = runCatching { LocalDate.parse(iso).format(FORMAT_TANGGAL) }.getOrDefault(iso)

private fun HEAD.kepala(judul: String) {
    meta(charset = "utf-8")
    meta(name = "viewport", content = "width=device-width, initial-scale=1")
    meta(name = "robots", content = "noindex")
    title("$judul · Admin Rentech")
    link(rel = "icon", href = "/admin/aset/logo.svg", type = "image/svg+xml")
    link(rel = "preconnect", href = "https://fonts.googleapis.com")
    link(rel = "stylesheet", href = "https://fonts.googleapis.com/css2?family=Inter:wght@500;600;700&family=Roboto:wght@400;500&display=swap")
    link(rel = "stylesheet", href = "/admin/aset/admin.css")
    script(src = "/admin/aset/admin.js") { defer = true }
}

private fun FlowContent.logo() {
    img(src = "/admin/aset/logo.svg", alt = "") { width = "34"; height = "34" }
}

/** Kerangka halaman setelah masuk: menu samping, kabar, lalu isi. */
fun HTML.kerangka(aktif: Menu, jumlah: Map<Menu, Int>, kabar: Kabar, isi: FlowContent.() -> Unit) {
    head { kepala(aktif.judul) }
    body {
        div("kerangka") {
            nav("samping") {
                a(href = "/admin", classes = "merek") { logo(); span { +"Rentech" }; small { +"Admin" } }
                ul {
                    Menu.entries.forEach { m ->
                        li {
                            a(href = m.alamat, classes = if (m == aktif) "aktif" else null) {
                                if (m == aktif) attributes["aria-current"] = "page"
                                span { +m.judul }
                                val n = jumlah[m] ?: 0
                                if (n > 0) span("lencana") { +"$n" }
                            }
                        }
                    }
                }
                form(action = "/admin/keluar", method = FormMethod.post, classes = "keluar") {
                    button(type = ButtonType.submit, classes = "tombol teks") { +"Keluar" }
                }
            }
            main("isi") {
                kabar.info?.let { div("kabar sukses") { attributes["role"] = "status"; +it } }
                kabar.galat?.let { div("kabar galat") { attributes["role"] = "alert"; +it } }
                isi()
            }
        }
        dialog("pembesar") {
            id = "pembesar"
            img(alt = "") { id = "pembesar-foto" }
            p { id = "pembesar-judul" }
            button(type = ButtonType.button, classes = "tombol") { attributes["data-tutup"] = ""; +"Tutup" }
        }
    }
}

fun HTML.halamanMasuk(galat: String?, email: String) {
    head { kepala("Masuk") }
    body("halaman-masuk") {
        main("kartu masuk") {
            div("merek besar") { logo(); span { +"Rentech" }; small { +"Admin" } }
            h1 { +"Masuk ke dasbor" }
            p("redup") { +"Khusus tim Rentech untuk memeriksa identitas, bukti transfer, dan pesan bantuan." }
            galat?.let { div("kabar galat") { attributes["role"] = "alert"; +it } }
            form(action = "/admin/masuk", method = FormMethod.post) {
                label {
                    +"Email"
                    input(type = InputType.email, name = "email") { required = true; value = email; attributes["autocomplete"] = "username" }
                }
                label {
                    +"Kata sandi"
                    input(type = InputType.password, name = "sandi") { required = true; attributes["autocomplete"] = "current-password" }
                }
                button(type = ButtonType.submit, classes = "tombol utama penuh") { +"Masuk" }
            }
        }
    }
}

internal fun FlowContent.judulHalaman(judul: String, keterangan: String) {
    header("judul-halaman") {
        h1 { +judul }
        p("redup") { +keterangan }
    }
}

internal fun FlowContent.kosong(judul: String, keterangan: String) {
    div("kosong") {
        p("kosong-judul") { +judul }
        p("redup") { +keterangan }
    }
}

/** Foto privat yang bisa diklik untuk diperbesar. Tanpa JavaScript, tautannya membuka foto di tab baru. */
private fun FlowContent.fotoPrivat(path: String, judul: String) {
    figure("foto") {
        a(href = "/admin/foto/$path", target = "_blank") {
            attributes["data-perbesar"] = judul
            img(src = "/admin/foto/$path", alt = judul) { attributes["loading"] = "lazy" }
        }
        figcaption { +judul; span("redup") { +" · klik untuk perbesar" } }
    }
}

private fun FlowContent.data(label: String, nilai: String, kelas: String? = null) {
    div("data") {
        span("data-label") { +label }
        span(listOfNotNull("data-nilai", kelas).joinToString(" ")) { +nilai }
    }
}

fun FlowContent.isiVerifikasi(antrean: List<VerifikasiAntreanDto>) {
    judulHalaman("Verifikasi identitas", "Cocokkan wajah di swafoto dengan foto KTP, lalu pastikan NIK dan nama terbaca jelas.")
    if (antrean.isEmpty()) {
        kosong("Antrean kosong", "Semua dokumen sudah diperiksa. Kiriman baru akan muncul di sini.")
        return
    }
    antrean.forEach { v ->
        article("kartu") {
            id = "verifikasi-${v.id}"
            header("kartu-kepala") {
                h2 { +v.nama }
                span("redup") { +"Dikirim ${waktu(v.dikirim)}" }
            }
            div("rincian") {
                data("NIK", v.nik, "angka")
                data("Email", v.email)
                data("Nomor HP", v.noHp)
            }
            div("berdampingan") {
                fotoPrivat(v.fotoKtp, "Foto KTP · ${v.nama}")
                fotoPrivat(v.fotoSwafoto, "Swafoto · ${v.nama}")
            }
            div("aksi") {
                form(action = "/admin/verifikasi/${v.id}/terima", method = FormMethod.post) {
                    button(type = ButtonType.submit, classes = "tombol utama") { +"Terima" }
                }
                details("tolak") {
                    summary("tombol bahaya-garis") { +"Tolak…" }
                    form(action = "/admin/verifikasi/${v.id}/tolak", method = FormMethod.post, classes = "form-tolak") {
                        fieldSet {
                            legend { +"Alasan penolakan (pilih minimal satu)" }
                            ALASAN_BAKU.forEach { a ->
                                label("centang") {
                                    input(type = InputType.checkBox, name = "alasan") { value = a }
                                    span { +a }
                                }
                            }
                            label {
                                +"Alasan lain"
                                textArea(rows = "2") { name = "lainnya"; placeholder = "Opsional. Ditampilkan ke pengguna." }
                            }
                        }
                        button(type = ButtonType.submit, classes = "tombol bahaya") { attributes["data-butuh-alasan"] = ""; +"Tolak verifikasi" }
                    }
                }
            }
        }
    }
}

/** "Rp2.775.123" dengan tiga angka terakhir (kode unik) ditonjolkan. */
private fun FlowContent.totalDenganKode(total: Long, kodeUnik: Int?) {
    val teks = rupiah(total)
    p("total") {
        if (kodeUnik != null && teks.length > 3) {
            +teks.dropLast(3)
            mark { attributes["title"] = "Kode unik"; +teks.takeLast(3) }
        } else {
            +teks
        }
    }
}

fun FlowContent.isiBukti(antrean: List<BuktiAntreanDto>) {
    judulHalaman("Bukti transfer", "Pastikan nominal di bukti sama persis dengan total, termasuk tiga angka kode unik.")
    if (antrean.isEmpty()) {
        kosong("Tidak ada bukti menunggu", "Bukti transfer baru dari penyewa akan muncul di sini.")
        return
    }
    antrean.forEach { (p, foto) ->
        article("kartu") {
            id = "bukti-${p.id}"
            header("kartu-kepala") {
                h2 { +p.barang.nama }
                span("redup") { +"Pesanan #${p.id} · ${p.penyewa.nama}" }
            }
            div("berdampingan") {
                div("tagihan") {
                    p("redup") { +"Total yang harus ditransfer" }
                    totalDenganKode(p.total, p.kodeUnik)
                    div("rincian") {
                        data("Tanggal", "${tanggal(p.mulai)} – ${tanggal(p.selesai)} (${p.hari} hari)")
                        data("Sewa", rupiah(p.biayaSewa))
                        data("Biaya layanan", rupiah(p.biayaLayanan))
                        if (p.biayaAntar > 0) data("Antar", rupiah(p.biayaAntar))
                        data("Deposit", rupiah(p.deposit))
                        p.kodeUnik?.let { data("Kode unik", "$it", "angka") }
                    }
                }
                fotoPrivat(foto, "Bukti transfer · pesanan #${p.id}")
            }
            div("aksi") {
                form(action = "/admin/bukti/${p.id}/sesuai", method = FormMethod.post) {
                    button(type = ButtonType.submit, classes = "tombol utama") { +"Sesuai, tahan dana" }
                }
                details("tolak") {
                    summary("tombol bahaya-garis") { +"Tidak sesuai…" }
                    form(action = "/admin/bukti/${p.id}/tidak-sesuai", method = FormMethod.post, classes = "form-tolak") {
                        label {
                            +"Alasan (dikirim ke penyewa)"
                            textArea(rows = "2") { name = "alasan"; required = true; placeholder = "Contoh: nominal kurang Rp123, kode unik tidak ikut ditransfer" }
                        }
                        button(type = ButtonType.submit, classes = "tombol bahaya") { +"Minta kirim ulang" }
                    }
                }
            }
        }
    }
}

fun FlowContent.isiKerusakan(antrean: List<KerusakanAntreanDto>) {
    judulHalaman(
        "Laporan kerusakan",
        "Bandingkan foto saat barang diterima penyewa dengan foto saat kembali, lalu putuskan potongan deposit.",
    )
    if (antrean.isEmpty()) {
        kosong("Tidak ada laporan", "Laporan kerusakan dari pemilik akan muncul di sini.")
        return
    }
    antrean.forEach { k ->
        val p = k.pesanan
        article("kartu") {
            id = "kerusakan-${p.id}"
            header("kartu-kepala") {
                h2 { +p.barang.nama }
                span("redup") { +"Pesanan #${p.id} · pemilik ${k.pemilik} · penyewa ${p.penyewa.nama}" }
            }
            div("rincian") {
                data("Tanggal sewa", "${tanggal(p.mulai)} – ${tanggal(p.selesai)} (${p.hari} hari)")
                data("Pembayaran", if (p.metode == "tunai") "Tunai, deposit dipegang pemilik" else "Transfer, deposit ditahan Rentech")
                data("Deposit", rupiah(p.deposit))
                data("Usulan potongan pemilik", rupiah(p.potonganDeposit))
            }
            p("laporan") { strong { +"Laporan pemilik: " }; +(p.laporanKerusakan ?: "-") }
            div("berdampingan") {
                div {
                    h3 { +"Saat diterima penyewa" }
                    if (k.fotoSerah.isEmpty()) p("redup") { +"Penyewa tidak mengirim foto saat menerima barang." }
                    k.fotoSerah.forEachIndexed { i, f -> fotoPrivat(f, "Diterima penyewa ${i + 1} · pesanan #${p.id}") }
                }
                div {
                    h3 { +"Saat kembali ke pemilik" }
                    k.fotoKembali.forEachIndexed { i, f -> fotoPrivat(f, "Kembali ke pemilik ${i + 1} · pesanan #${p.id}") }
                }
            }
            div("aksi") {
                form(action = "/admin/kerusakan/${p.id}/putuskan", method = FormMethod.post) {
                    input(type = InputType.hidden, name = "potongan") { value = "0" }
                    button(type = ButtonType.submit, classes = "tombol tonal") { +"Tolak laporan, kembalikan deposit utuh" }
                }
                form(action = "/admin/kerusakan/${p.id}/putuskan", method = FormMethod.post, classes = "form-potong") {
                    label {
                        +"Potongan deposit (Rp)"
                        input(type = InputType.number, name = "potongan") {
                            required = true
                            min = "1"; max = "${p.deposit}"
                            value = "${p.potonganDeposit}"
                        }
                    }
                    button(type = ButtonType.submit, classes = "tombol bahaya") { +"Potong deposit" }
                }
            }
        }
    }
}

fun FlowContent.isiDaftarTunggu(peserta: List<PesertaDto>) {
    val pemilik = peserta.count { it.peran == "pemilik" }
    judulHalaman(
        "Daftar tunggu",
        "${peserta.size} orang mendaftar: ${peserta.size - pemilik} ingin menyewa, $pemilik ingin menyewakan.",
    )
    if (peserta.isEmpty()) {
        kosong("Belum ada pendaftar", "Pendaftar dari layar Rentech segera hadir akan muncul di sini.")
        return
    }
    table("tabel") {
        thead { tr { listOf("Nama", "Email", "Kota", "Ingin", "Dikabari", "Mendaftar").forEach { th { +it } } } }
        tbody {
            peserta.forEach { p ->
                tr {
                    td { +p.nama }
                    td { +p.email }
                    td { +p.kota }
                    td { +(if (p.peran == "pemilik") "Menyewakan" else "Menyewa") }
                    td { +(if (p.kabari) "Ya" else "Tidak") }
                    td { +waktu(p.dibuat) }
                }
            }
        }
    }
}

fun FlowContent.isiDaftarBantuan(tiket: List<TiketRingkasDto>) {
    judulHalaman("Hubungi tim", "Percakapan terbuka dari layar Hubungi tim di aplikasi.")
    if (tiket.isEmpty()) {
        kosong("Belum ada percakapan", "Pesan baru dari pengguna akan muncul di sini.")
        return
    }
    ul("daftar-tiket") {
        tiket.forEach { t ->
            li {
                a(href = "/admin/bantuan/${t.id}", classes = "kartu tiket") {
                    div("tiket-atas") {
                        strong { +t.nama }
                        span("redup") { +t.waktu }
                    }
                    span("chip") { +t.topik }
                    p("cuplikan") { +t.pesanTerakhir }
                }
            }
        }
    }
}

fun FlowContent.isiTiket(t: TiketRingkasDto, pesan: List<PesanDto>) {
    a(href = "/admin/bantuan", classes = "kembali") { +"← Semua percakapan" }
    judulHalaman(t.nama, "${t.topik} · ${t.email}")
    div("kartu percakapan") {
        div("pesan") {
            id = "pesan"
            attributes["data-muat"] = "/admin/bantuan/${t.id}/pesan"
            attributes["aria-live"] = "polite"
            gelembung(pesan)
        }
        form(action = "/admin/bantuan/${t.id}", method = FormMethod.post, classes = "balas") {
            label("tersembunyi") { htmlFor = "teks"; +"Balasan" }
            textArea(rows = "2") { id = "teks"; name = "teks"; required = true; placeholder = "Tulis balasan sebagai tim Rentech" }
            button(type = ButtonType.submit, classes = "tombol utama") { +"Kirim" }
        }
    }
}

/** Gelembung chat. Dipakai di halaman tiket dan di potongan polling. keluar = dari admin. */
fun FlowContent.gelembung(pesan: List<PesanDto>) {
    pesan.forEach { m ->
        div(if (m.keluar) "gelembung keluar" else "gelembung") {
            p { +m.teks }
            span("jam") { +"${if (m.keluar) "Tim Rentech · " else ""}${m.waktu}" }
        }
    }
}
