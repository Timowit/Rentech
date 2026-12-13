package com.rentech.server.pesanan

import com.rentech.server.Gagal
import com.rentech.server.akun.penggunaId
import com.rentech.server.foto.fotoBerurutan
import com.rentech.server.foto.terimaMultipart
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.auth.authenticate
import io.ktor.server.request.isMultipart
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route

private fun ApplicationCall.idPesanan() = parameters["id"]?.toIntOrNull() ?: throw Gagal(HttpStatusCode.NotFound, "Pesanan tidak ditemukan")

fun Route.rutPesanan(layanan: PesananLayanan) = authenticate("app") {
    route("/pesanan") {
        post {
            call.respond(HttpStatusCode.Created, layanan.buat(call.penggunaId(), call.receive<PesananMasuk>()))
        }
        get("/saya") { call.respond(layanan.milikPenyewa(call.penggunaId())) }
        get("/masuk") { call.respond(layanan.masukUntukPemilik(call.penggunaId())) }
        post("/{id}/terima") { call.respond(layanan.terima(call.idPesanan(), call.penggunaId())) }
        post("/{id}/tolak") { call.respond(layanan.tolak(call.idPesanan(), call.penggunaId())) }
        post("/{id}/batal") { call.respond(layanan.batalkan(call.idPesanan(), call.penggunaId())) }
        post("/{id}/bukti") {
            val id = call.idPesanan()
            val penyewa = call.penggunaId()
            call.respond(layanan.kirimBukti(id, penyewa, call.terimaMultipart().fileWajib("bukti")))
        }
        post("/{id}/diterima") {
            val id = call.idPesanan()
            val penyewa = call.penggunaId()
            // Foto kondisi saat diterima boleh dikirim (multipart foto0, foto1, …) atau dilewati (tanpa isi).
            val foto = if (call.request.isMultipart()) call.terimaMultipart().fotoBerurutan() else emptyList()
            call.respond(layanan.konfirmasiDiterima(id, penyewa, foto))
        }
        post("/{id}/kembali") {
            val id = call.idPesanan()
            val pemilik = call.penggunaId()
            val m = call.terimaMultipart()
            val baik = when (m.teksWajib("kondisi")) {
                "baik" -> true
                "rusak" -> false
                else -> throw Gagal(HttpStatusCode.BadRequest, "Kondisi harus baik atau rusak")
            }
            val potongan = m.teks["potongan"]?.toLongOrNull() ?: 0
            call.respond(layanan.terimaKembali(id, pemilik, Pengembalian(baik, m.teks["catatan"], potongan, m.fotoBerurutan())))
        }
    }
}
