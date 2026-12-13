package com.rentech.server.admin

import com.rentech.server.Gagal
import com.rentech.server.Konfigurasi
import com.rentech.server.akun.cocokSandi
import com.rentech.server.bantuan.BantuanLayanan
import com.rentech.server.daftartunggu.daftarPeserta
import com.rentech.server.db.Pengguna
import com.rentech.server.foto.Penyimpanan
import com.rentech.server.foto.tipeKonten
import com.rentech.server.notifikasi.NotifikasiLayanan
import com.rentech.server.pesanan.PencairanLayanan
import com.rentech.server.pesanan.PesananLayanan
import com.rentech.server.verifikasi.VerifikasiLayanan
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.encodeURLParameter
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.install
import io.ktor.server.html.respondHtml
import io.ktor.server.http.content.staticResources
import io.ktor.server.plugins.forwardedheaders.XForwardedHeaders
import io.ktor.server.request.receiveParameters
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.response.respondFile
import io.ktor.server.response.respondRedirect
import io.ktor.server.response.respondText
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import io.ktor.server.routing.routing
import kotlinx.html.div
import kotlinx.html.stream.createHTML
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

/** Layanan yang dipakai dasbor. Semua logika bisnis tetap di kelas …Layanan milik server. */
class LayananAdmin(
    val verifikasi: VerifikasiLayanan,
    val pesanan: PesananLayanan,
    val bantuan: BantuanLayanan,
    val penyimpanan: Penyimpanan,
    val pencairan: PencairanLayanan,
    val notifikasi: NotifikasiLayanan,
)

/** Pasang dasbor admin di /admin. Dipanggil sekali dari Aplikasi.modul. */
fun Application.rutAdmin(k: Konfigurasi, l: LayananAdmin) {
    // Railway meneruskan permintaan HTTPS sebagai HTTP; plugin ini membaca scheme aslinya untuk cookie Secure.
    install(XForwardedHeaders)
    val sesi = SesiAdmin(k)
    routing {
        route("/admin") {
            staticResources("/aset", "admin")

            get { call.respondRedirect("/admin/ringkasan") }

            get("/masuk") {
                if (sesi.adminId(call) != null) return@get call.respondRedirect("/admin/ringkasan")
                call.respondHtml { halamanMasuk(galat = null, email = "") }
            }

            post("/masuk") {
                val p = call.receiveParameters()
                val email = p["email"].orEmpty().trim().lowercase()
                val adminId = cekAdmin(email, p["sandi"].orEmpty())
                if (adminId == null) {
                    // Pesan yang sama untuk email salah, sandi salah, atau bukan admin: tidak membocorkan siapa adminnya.
                    call.respondHtml(HttpStatusCode.Unauthorized) { halamanMasuk("Email atau kata sandi salah, atau akun ini bukan admin.", email) }
                    return@post
                }
                sesi.buka(call, adminId)
                call.respondRedirect("/admin/ringkasan")
            }

            post("/keluar") {
                sesi.tutup(call)
                call.respondRedirect("/admin/masuk")
            }

            get("/ringkasan") {
                call.wajibAdmin(sesi) ?: return@get
                halaman(l, Menu.Ringkasan) { isiRingkasan(ringkasanAdmin(), antreanAdmin(l)) }
            }

            // ---- Pesanan, pencairan, pengguna, barang ----
            get("/pesanan") {
                call.wajibAdmin(sesi) ?: return@get
                val status = call.request.queryParameters["status"].orEmpty().takeIf { it in LABEL_STATUS }.orEmpty()
                halaman(l, Menu.Pesanan) { isiPesanan(l.pesanan.semuaUntukAdmin(status), status) }
            }
            post("/pesanan/{id}/batal") {
                val admin = call.wajibAdmin(sesi) ?: return@post
                val alasan = call.receiveParameters()["alasan"].orEmpty()
                call.aksi(Menu.Pesanan, "Pesanan dibatalkan. Penyewa dan pemilik sudah dikabari.") {
                    l.pesanan.batalkanOlehAdmin(call.idWajib(), admin, alasan)
                }
            }
            get("/pencairan") {
                call.wajibAdmin(sesi) ?: return@get
                halaman(l, Menu.Pencairan) { isiPencairan(l.pencairan.antrean()) }
            }
            post("/pencairan/{id}/{jenis}") {
                val admin = call.wajibAdmin(sesi) ?: return@post
                call.aksi(Menu.Pencairan, "Transfer dicatat. Penerima sudah dikabari.") {
                    l.pencairan.catat(call.idWajib(), call.parameters["jenis"].orEmpty(), admin)
                }
            }
            post("/pencairan/{id}/{jenis}/minta-rekening") {
                val admin = call.wajibAdmin(sesi) ?: return@post
                call.aksi(Menu.Pencairan, "Pengguna diminta mengisi rekening.") {
                    l.pencairan.mintaRekening(call.idWajib(), call.parameters["jenis"].orEmpty(), admin)
                }
            }
            get("/pengguna") {
                call.wajibAdmin(sesi) ?: return@get
                val cari = call.request.queryParameters["q"].orEmpty()
                halaman(l, Menu.Pengguna) { isiPengguna(penggunaUntukAdmin(cari), cari) }
            }
            post("/pengguna/{id}/blokir") {
                val admin = call.wajibAdmin(sesi) ?: return@post
                call.aksi(Menu.Pengguna, "Akun diblokir.") { aturBlokir(call.idWajib(), admin, blokir = true) }
            }
            post("/pengguna/{id}/buka") {
                val admin = call.wajibAdmin(sesi) ?: return@post
                call.aksi(Menu.Pengguna, "Blokir dibuka.") { aturBlokir(call.idWajib(), admin, blokir = false) }
            }
            get("/barang") {
                call.wajibAdmin(sesi) ?: return@get
                val cari = call.request.queryParameters["q"].orEmpty()
                halaman(l, Menu.Barang) { isiBarang(barangUntukAdmin(cari), cari) }
            }
            post("/barang/{id}/tutup") {
                val admin = call.wajibAdmin(sesi) ?: return@post
                call.aksi(Menu.Barang, "Barang ditutup. Pemilik sudah dikabari.") { aturTutup(call.idWajib(), admin, tutup = true, l.notifikasi) }
            }
            post("/barang/{id}/buka") {
                val admin = call.wajibAdmin(sesi) ?: return@post
                call.aksi(Menu.Barang, "Barang dibuka lagi.") { aturTutup(call.idWajib(), admin, tutup = false, l.notifikasi) }
            }

            // ---- Verifikasi identitas ----
            get("/verifikasi") {
                call.wajibAdmin(sesi) ?: return@get
                halaman(l, Menu.Verifikasi) { isiVerifikasi(l.verifikasi.antrean()) }
            }
            post("/verifikasi/{id}/terima") {
                val admin = call.wajibAdmin(sesi) ?: return@post
                call.aksi(Menu.Verifikasi, "Verifikasi diterima. Pengguna sudah dikabari.") {
                    l.verifikasi.terima(call.idWajib(), admin)
                }
            }
            post("/verifikasi/{id}/tolak") {
                val admin = call.wajibAdmin(sesi) ?: return@post
                val p = call.receiveParameters()
                val alasan = p.getAll("alasan").orEmpty() + listOfNotNull(p["lainnya"])
                call.aksi(Menu.Verifikasi, "Verifikasi ditolak. Pengguna bisa mengirim ulang dokumennya.") {
                    l.verifikasi.tolak(call.idWajib(), admin, alasan)
                }
            }

            // ---- Bukti transfer ----
            get("/bukti") {
                call.wajibAdmin(sesi) ?: return@get
                halaman(l, Menu.Bukti) { isiBukti(l.pesanan.antreanBukti()) }
            }
            post("/bukti/{id}/sesuai") {
                val admin = call.wajibAdmin(sesi) ?: return@post
                call.aksi(Menu.Bukti, "Bukti sesuai. Dana ditahan Rentech sampai barang diterima.") {
                    l.pesanan.periksaBukti(call.idWajib(), admin, sesuai = true, alasan = null)
                }
            }
            post("/bukti/{id}/tidak-sesuai") {
                val admin = call.wajibAdmin(sesi) ?: return@post
                val alasan = call.receiveParameters()["alasan"]
                call.aksi(Menu.Bukti, "Penyewa diminta mengirim ulang bukti transfer.") {
                    l.pesanan.periksaBukti(call.idWajib(), admin, sesuai = false, alasan = alasan)
                }
            }

            // ---- Laporan kerusakan ----
            get("/kerusakan") {
                call.wajibAdmin(sesi) ?: return@get
                halaman(l, Menu.Kerusakan) { isiKerusakan(l.pesanan.antreanKerusakan()) }
            }
            post("/kerusakan/{id}/putuskan") {
                val admin = call.wajibAdmin(sesi) ?: return@post
                val potongan = call.receiveParameters()["potongan"]?.trim()?.toLongOrNull()
                call.aksi(Menu.Kerusakan, "Keputusan terkirim ke penyewa dan pemilik.") {
                    l.pesanan.putuskanKerusakan(call.idWajib(), admin, potongan ?: throw Gagal(HttpStatusCode.BadRequest, "Isi potongan deposit"))
                }
            }

            // ---- Daftar tunggu ----
            get("/daftar-tunggu") {
                call.wajibAdmin(sesi) ?: return@get
                halaman(l, Menu.DaftarTunggu) { isiDaftarTunggu(daftarPeserta()) }
            }

            // ---- Hubungi tim ----
            get("/bantuan") {
                call.wajibAdmin(sesi) ?: return@get
                halaman(l, Menu.Bantuan) { isiDaftarBantuan(l.bantuan.daftarTerbuka()) }
            }
            get("/bantuan/{id}") {
                call.wajibAdmin(sesi) ?: return@get
                val id = call.idWajib()
                val tiket = l.bantuan.daftarTerbuka().firstOrNull { it.id == id }
                    ?: return@get call.respond(HttpStatusCode.NotFound)
                halaman(l, Menu.Bantuan) { isiTiket(tiket, l.bantuan.isiUntukAdmin(id)) }
            }
            /** Potongan HTML berisi gelembung chat. admin.js memanggilnya tiap 5 detik. */
            get("/bantuan/{id}/pesan") {
                call.wajibAdmin(sesi) ?: return@get
                val pesan = l.bantuan.isiUntukAdmin(call.idWajib())
                call.respondText(createHTML().div { gelembung(pesan) }, ContentType.Text.Html)
            }
            post("/bantuan/{id}") {
                val admin = call.wajibAdmin(sesi) ?: return@post
                val id = call.idWajib()
                val teks = call.receiveParameters()["teks"].orEmpty()
                call.aksi(Menu.Bantuan, "Balasan terkirim.", tujuan = "/admin/bantuan/$id") {
                    l.bantuan.balas(id, admin, teks)
                }
            }

            // ---- Foto privat: KTP, swafoto, bukti transfer, foto kondisi barang ----
            get("/foto/{path...}") {
                call.wajibAdmin(sesi) ?: return@get
                val path = call.parameters.getAll("path").orEmpty().joinToString("/")
                val file = path.takeIf { it.startsWith("privat/") && ".." !in it }?.let { l.penyimpanan.baca(it) }
                    ?: return@get call.respond(HttpStatusCode.NotFound)
                // Jangan disimpan di cache bersama atau cache browser: ini dokumen pribadi.
                call.response.header("Cache-Control", "private, no-store")
                call.response.header("Content-Type", tipeKonten(path))
                call.respondFile(file.toFile())
            }
        }
    }
}

/** Id admin, atau null kalau email/sandi salah atau akunnya bukan admin. */
private fun cekAdmin(email: String, sandi: String): Int? = transaction {
    Pengguna.select(Pengguna.id, Pengguna.sandiHash, Pengguna.admin).where { Pengguna.email eq email }.firstOrNull()
}?.takeIf { it[Pengguna.admin] && cocokSandi(sandi, it[Pengguna.sandiHash]) }?.get(Pengguna.id)?.value

/** Id admin dari sesi. Kalau tidak ada, arahkan ke halaman masuk dan kembalikan null. */
private suspend fun ApplicationCall.wajibAdmin(sesi: SesiAdmin): Int? {
    val id = sesi.adminId(this)
    if (id == null) respondRedirect("/admin/masuk")
    return id
}

private fun ApplicationCall.idWajib(): Int =
    parameters["id"]?.toIntOrNull() ?: throw Gagal(HttpStatusCode.NotFound, "Data tidak ditemukan")

/** Jalankan aksi admin lalu kembali ke halaman asal dengan pesan berhasil atau galat. */
private suspend fun ApplicationCall.aksi(menu: Menu, berhasil: String, tujuan: String = menu.alamat, blok: () -> Unit) {
    val hasil = runCatching(blok)
    val galat = hasil.exceptionOrNull()
    if (galat != null && galat !is Gagal) throw galat
    val kabar = if (galat == null) "info=${berhasil.encodeURLParameter()}" else "galat=${(galat.message ?: "Gagal").encodeURLParameter()}"
    respondRedirect("$tujuan?$kabar")
}

/** Jumlah pekerjaan yang menunggu di tiap menu. */
private fun antreanAdmin(l: LayananAdmin): Map<Menu, Int> = mapOf(
    Menu.Verifikasi to l.verifikasi.antrean().size,
    Menu.Bukti to l.pesanan.antreanBukti().size,
    Menu.Pencairan to l.pencairan.antrean().size,
    Menu.Kerusakan to l.pesanan.antreanKerusakan().size,
    Menu.Bantuan to l.bantuan.daftarTerbuka().size,
)

/** Halaman lengkap dengan menu dan jumlah antrean di tiap menu. */
private suspend fun io.ktor.server.routing.RoutingContext.halaman(
    l: LayananAdmin,
    menu: Menu,
    isi: kotlinx.html.FlowContent.() -> Unit,
) {
    val jumlah = antreanAdmin(l)
    val q = call.request.queryParameters
    call.respondHtml { kerangka(menu, jumlah, Kabar(q["info"], q["galat"]), isi) }
}
