package com.rentech.server.daftartunggu

import com.rentech.server.Gagal
import com.rentech.server.db.DaftarTunggu
import io.ktor.http.HttpStatusCode
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.post
import kotlinx.serialization.Serializable
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.upsert

@Serializable
data class DaftarTungguMasuk(val nama: String, val email: String, val kota: String, val peran: String, val kabari: Boolean = true)

/** Satu baris daftar tunggu untuk dasbor admin. */
data class PesertaDto(val nama: String, val email: String, val kota: String, val peran: String, val kabari: Boolean, val dibuat: String)

/** Semua peserta, yang terbaru dulu. */
fun daftarPeserta(): List<PesertaDto> = transaction {
    DaftarTunggu.selectAll().orderBy(DaftarTunggu.id, SortOrder.DESC).map {
        PesertaDto(
            it[DaftarTunggu.nama], it[DaftarTunggu.email], it[DaftarTunggu.kota], it[DaftarTunggu.peran],
            it[DaftarTunggu.kabari], it[DaftarTunggu.dibuat].toString(),
        )
    }
}

/** Publik, tanpa masuk: layar daftar tunggu dibuka sebelum orang punya akun. */
fun Route.rutDaftarTunggu() {
    post("/daftar-tunggu") {
        val d = call.receive<DaftarTungguMasuk>()
        val email = d.email.trim().lowercase()
        if (d.nama.isBlank() || !email.contains('@') || d.kota.isBlank()) throw Gagal(HttpStatusCode.BadRequest, "Lengkapi nama, email, dan kota")
        if (d.nama.length > 100 || email.length > 200 || d.kota.length > 100) throw Gagal(HttpStatusCode.BadRequest, "Isian terlalu panjang")
        if (d.peran !in setOf("penyewa", "pemilik")) throw Gagal(HttpStatusCode.BadRequest, "Peran tidak dikenal")
        transaction {
            DaftarTunggu.upsert(DaftarTunggu.email, onUpdateExclude = listOf(DaftarTunggu.dibuat)) {
                it[nama] = d.nama.trim()
                it[DaftarTunggu.email] = email
                it[kota] = d.kota.trim()
                it[peran] = d.peran
                it[kabari] = d.kabari
            }
        }
        call.respond(HttpStatusCode.Created)
    }
}
