package com.rentech.server.sosial

import com.rentech.server.Gagal
import com.rentech.server.akun.penggunaId
import com.rentech.server.barang.BarangDto
import com.rentech.server.barang.PenggunaRingkasDto
import com.rentech.server.barang.barangAtau404
import com.rentech.server.barang.ringkas
import com.rentech.server.db.Pengguna
import com.rentech.server.db.Pesan
import com.rentech.server.jam
import com.rentech.server.notifikasi.NotifikasiLayanan
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.auth.authenticate
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import kotlinx.serialization.Serializable
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greater
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update

/** Sama bentuknya dengan Pesan di Model.kt aplikasi, ditambah id untuk polling. [lat]/[lon] = lokasi yang dibagikan. */
@Serializable data class PesanDto(
    val id: Int,
    val teks: String,
    val waktu: String,
    val keluar: Boolean,
    val lat: Double? = null,
    val lon: Double? = null,
)

/** [lat] dan [lon] diisi berdua untuk berbagi lokasi serah terima. */
@Serializable data class TeksMasuk(val teks: String, val lat: Double? = null, val lon: Double? = null)

/**
 * Lawan bicara dalam percakapan sebuah barang.
 * Penyewa selalu bicara dengan pemilik. Pemilik memilih penyewa lewat ?dengan=.
 */
private fun ApplicationCall.lawan(barangId: Int, saya: Int): Int {
    val pemilik = barangAtau404(barangId, semua = true).pemilik.id
    if (saya != pemilik) return pemilik
    return request.queryParameters["dengan"]?.toIntOrNull()
        ?: throw Gagal(HttpStatusCode.BadRequest, "Pilih penyewa yang diajak bicara")
}

/** Satu baris di daftar chat. */
@Serializable data class PercakapanDto(
    val barang: BarangDto,
    val lawan: PenggunaRingkasDto,
    val pesanTerakhir: String,
    val waktu: String,
    val keluar: Boolean,
    val belumDibaca: Int,
)

fun Route.rutPesan(notifikasi: NotifikasiLayanan) = authenticate("app") {
    /** Semua percakapan akun ini, sebagai penyewa maupun pemilik, yang terbaru dulu. */
    get("/percakapan") {
        val saya = call.penggunaId()
        call.respond(transaction {
            Pesan.selectAll().where { (Pesan.pengirim eq saya) or (Pesan.penerima eq saya) }
                .orderBy(Pesan.id, SortOrder.DESC)
                .groupBy { it[Pesan.barang].value to (if (it[Pesan.pengirim].value == saya) it[Pesan.penerima] else it[Pesan.pengirim]).value }
                .map { (kunci, pesan) ->
                    val (barangId, lawanId) = kunci
                    val terakhir = pesan.first()
                    PercakapanDto(
                        barang = barangAtau404(barangId, semua = true),
                        lawan = ringkas(Pengguna.selectAll().where { Pengguna.id eq lawanId }.single()),
                        pesanTerakhir = terakhir[Pesan.teks],
                        waktu = terakhir[Pesan.dibuat].toString(),
                        keluar = terakhir[Pesan.pengirim].value == saya,
                        belumDibaca = pesan.count { it[Pesan.penerima].value == saya && !it[Pesan.dibaca] },
                    )
                }
        })
    }

    get("/percakapan/{barangId}") {
        val barangId = call.parameters["barangId"]?.toIntOrNull() ?: throw Gagal(HttpStatusCode.NotFound, "Barang tidak ditemukan")
        val saya = call.penggunaId()
        val lawan = call.lawan(barangId, saya)
        val setelah = call.request.queryParameters["setelah"]?.toIntOrNull() ?: 0
        val pesan = transaction {
            val antara = ((Pesan.pengirim eq saya) and (Pesan.penerima eq lawan)) or ((Pesan.pengirim eq lawan) and (Pesan.penerima eq saya))
            val hasil = Pesan.selectAll().where { (Pesan.barang eq barangId) and antara and (Pesan.id greater setelah) }
                .orderBy(Pesan.id, SortOrder.ASC)
                .map {
                    PesanDto(
                        it[Pesan.id].value, it[Pesan.teks], jam(it[Pesan.dibuat]),
                        keluar = it[Pesan.pengirim].value == saya, lat = it[Pesan.lat], lon = it[Pesan.lon],
                    )
                }
            Pesan.update({ (Pesan.barang eq barangId) and (Pesan.pengirim eq lawan) and (Pesan.penerima eq saya) }) { it[dibaca] = true }
            hasil
        }
        call.respond(pesan)
    }

    post("/percakapan/{barangId}") {
        val barangId = call.parameters["barangId"]?.toIntOrNull() ?: throw Gagal(HttpStatusCode.NotFound, "Barang tidak ditemukan")
        val saya = call.penggunaId()
        val lawan = call.lawan(barangId, saya)
        val masuk = call.receive<TeksMasuk>()
        if ((masuk.lat == null) != (masuk.lon == null)) throw Gagal(HttpStatusCode.BadRequest, "Lokasi tidak lengkap")
        if (masuk.lat != null && (masuk.lat !in -90.0..90.0 || masuk.lon!! !in -180.0..180.0)) {
            throw Gagal(HttpStatusCode.BadRequest, "Lokasi tidak valid")
        }
        val teks = masuk.teks.trim().ifEmpty { if (masuk.lat != null) "Lokasi dibagikan" else "" }
        if (teks.isEmpty()) throw Gagal(HttpStatusCode.BadRequest, "Pesan masih kosong")
        transaction {
            // Satu notifikasi untuk rentetan pesan: yang berikutnya baru dikabari setelah pesan sebelumnya dibaca.
            val masihAdaYangBaru = Pesan.selectAll()
                .where { (Pesan.barang eq barangId) and (Pesan.pengirim eq saya) and (Pesan.penerima eq lawan) and (Pesan.dibaca eq false) }.any()
            if (!masihAdaYangBaru) {
                val nama = Pengguna.selectAll().where { Pengguna.id eq saya }.single()[Pengguna.nama]
                notifikasi.kirim(lawan, "pesan", "Pesan baru dari $nama", teks.take(120), "chat")
            }
            Pesan.insert {
                it[barang] = barangId
                it[pengirim] = saya
                it[penerima] = lawan
                it[Pesan.teks] = teks
                it[lat] = masuk.lat
                it[lon] = masuk.lon
            }
        }
        call.respond(HttpStatusCode.Created)
    }
}
