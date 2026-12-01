package com.rentech.server.pesanan

import com.rentech.server.akun.penggunaId
import com.rentech.server.db.Barang
import com.rentech.server.db.Pengguna
import com.rentech.server.db.Pesanan
import io.ktor.server.auth.authenticate
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import kotlinx.serialization.Serializable
import org.jetbrains.exposed.v1.core.JoinType
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import java.time.LocalDate

/** Satu sewa di rincian pendapatan. [status]: "diterima" (sudah jadi hak pemilik) atau "ditahan" (menunggu serah terima). */
@Serializable
data class BarisPendapatanDto(
    val pesananId: Int,
    val barang: String,
    val penyewa: String,
    val mulai: String,
    val selesai: String,
    val jumlah: Long,
    val status: String,
    val keterangan: String,
)

@Serializable
data class PendapatanDto(
    /** Biaya sewa, antar, dan potongan deposit yang sudah jadi hak pemilik. */
    val diterima: Long,
    /** Transfer yang sudah ditahan Rentech tapi barangnya belum diserahkan. */
    val ditahan: Long,
    /** Bagian [diterima] dari sewa yang mulai bulan ini. */
    val bulanIni: Long,
    val rincian: List<BarisPendapatanDto>,
)

/**
 * Pendapatan pemilik dihitung dari pesanannya. Pemilik mendapat biaya sewa dan biaya antar;
 * biaya layanan milik Rentech, deposit milik penyewa kecuali dipotong untuk kerusakan.
 */
fun pendapatanPemilik(pemilikId: Int, hariIni: LocalDate = LocalDate.now()): PendapatanDto {
    val baris = transaction {
        Pesanan
            .join(Barang, JoinType.INNER, Pesanan.barang, Barang.id)
            .join(Pengguna, JoinType.INNER, Pesanan.penyewa, Pengguna.id)
            .selectAll()
            .where { (Barang.pemilik eq pemilikId) and (Pesanan.status inList listOf("diterima_pemilik", "berjalan", "sengketa", "selesai")) }
            .orderBy(Pesanan.mulai, SortOrder.DESC)
            .mapNotNull { r ->
                val tunai = r[Pesanan.metode] == "tunai"
                val status = r[Pesanan.status]
                val sudahDiserahkan = status in setOf("berjalan", "sengketa", "selesai")
                val potongan = if (r[Pesanan.statusDeposit] == "dipotong") r[Pesanan.potonganDeposit] else 0
                val jumlah = r[Pesanan.biayaSewa] + r[Pesanan.biayaAntar] + potongan
                val (keadaan, keterangan) = when {
                    sudahDiserahkan && tunai -> "diterima" to "Tunai saat serah terima"
                    sudahDiserahkan -> "diterima" to "Diteruskan Rentech setelah barang diterima"
                    !tunai && r[Pesanan.statusDana] == "ditahan" -> "ditahan" to "Ditahan Rentech sampai barang diterima penyewa"
                    else -> return@mapNotNull null // belum dibayar
                }
                BarisPendapatanDto(
                    pesananId = r[Pesanan.id].value,
                    barang = r[Barang.nama],
                    penyewa = r[Pengguna.nama],
                    mulai = r[Pesanan.mulai].toString(),
                    selesai = r[Pesanan.selesai].toString(),
                    jumlah = jumlah,
                    status = keadaan,
                    keterangan = if (potongan > 0) "$keterangan, termasuk potongan deposit" else keterangan,
                )
            }
    }
    val diterima = baris.filter { it.status == "diterima" }
    val bulanIni = diterima.filter { LocalDate.parse(it.mulai).let { m -> m.year == hariIni.year && m.month == hariIni.month } }
    return PendapatanDto(
        diterima = diterima.sumOf { it.jumlah },
        ditahan = baris.filter { it.status == "ditahan" }.sumOf { it.jumlah },
        bulanIni = bulanIni.sumOf { it.jumlah },
        rincian = baris,
    )
}

fun Route.rutPendapatan() = authenticate("app") {
    get("/pendapatan") { call.respond(pendapatanPemilik(call.penggunaId())) }
}
