package com.rentech.server.pesanan

import com.rentech.server.Gagal
import com.rentech.server.akun.pastikanAdmin
import com.rentech.server.db.Barang
import com.rentech.server.db.Pencairan
import com.rentech.server.db.Pengguna
import com.rentech.server.db.Pesanan
import com.rentech.server.notifikasi.NotifikasiLayanan
import com.rentech.server.rupiah
import io.ktor.http.HttpStatusCode
import org.jetbrains.exposed.v1.core.JoinType
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

enum class JenisPencairan(val label: String) {
    sewa("Uang sewa untuk pemilik"),
    potongan("Potongan deposit untuk pemilik"),
    deposit("Deposit kembali ke penyewa"),
    refund("Pengembalian dana pesanan batal"),
}

/** Uang yang dipegang Rentech dan harus ditransfer ke pengguna. [bank] null = rekening belum diisi. */
data class KewajibanDto(
    val pesananId: Int,
    val jenis: JenisPencairan,
    val penggunaId: Int,
    val nama: String,
    val barang: String,
    val jumlah: Long,
    val bank: String?,
    val noRekening: String?,
    val namaRekening: String?,
)

/**
 * Daftar transfer yang harus dilakukan tim Rentech. Dihitung dari pesanan transfer, dikurangi yang sudah dicatat
 * di tabel pencairan. Pesanan tunai tidak lewat Rentech, jadi tidak pernah muncul.
 */
class PencairanLayanan(private val notifikasi: NotifikasiLayanan) {

    fun antrean(): List<KewajibanDto> = transaction {
        val sudah = Pencairan.selectAll().map { it[Pencairan.pesanan].value to it[Pencairan.jenis] }.toSet()
        data class Utang(val pesanan: Int, val jenis: JenisPencairan, val untuk: Int, val barang: String, val jumlah: Long)

        val utang = Pesanan.join(Barang, JoinType.INNER, Pesanan.barang, Barang.id).selectAll()
            .where { (Pesanan.metode eq "transfer") and (Pesanan.statusDana inList listOf("ditahan", "diteruskan")) }
            .orderBy(Pesanan.id, SortOrder.ASC)
            .flatMap { p ->
                val id = p[Pesanan.id].value
                val pemilik = p[Barang.pemilik].value
                val penyewa = p[Pesanan.penyewa].value
                val potongan = if (p[Pesanan.statusDeposit] == "dipotong") p[Pesanan.potonganDeposit] else 0
                val batal = p[Pesanan.status] in setOf("ditolak_pemilik", "dibatalkan")
                buildList {
                    fun tambah(jenis: JenisPencairan, untuk: Int, jumlah: Long) {
                        if (jumlah > 0 && (id to jenis.name) !in sudah) add(Utang(id, jenis, untuk, p[Barang.nama], jumlah))
                    }
                    if (p[Pesanan.statusDana] == "diteruskan") tambah(JenisPencairan.sewa, pemilik, p[Pesanan.biayaSewa] + p[Pesanan.biayaAntar])
                    if (p[Pesanan.status] == "selesai") {
                        tambah(JenisPencairan.potongan, pemilik, potongan)
                        tambah(JenisPencairan.deposit, penyewa, p[Pesanan.deposit] - potongan)
                    }
                    if (batal) tambah(JenisPencairan.refund, penyewa, p[Pesanan.total])
                }
            }
        val orang = Pengguna.selectAll().where { Pengguna.id inList utang.map { it.untuk }.distinct() }.associateBy { it[Pengguna.id].value }
        utang.map { u ->
            val o = orang.getValue(u.untuk)
            KewajibanDto(
                u.pesanan, u.jenis, u.untuk, o[Pengguna.nama], u.barang, u.jumlah,
                o[Pengguna.bank], o[Pengguna.noRekening], o[Pengguna.namaRekening],
            )
        }
    }

    /** Admin sudah mentransfer dari rekening Rentech. Dicatat sekali saja, lalu penerimanya dikabari. */
    fun catat(pesananId: Int, jenis: String, adminId: Int) {
        pastikanAdmin(adminId)
        transaction {
            val u = cari(pesananId, jenis)
            if (u.bank == null) throw Gagal(HttpStatusCode.Conflict, "${u.nama} belum mengisi rekening")
            Pencairan.insert {
                it[pesanan] = pesananId; it[Pencairan.jenis] = jenis; it[pengguna] = u.penggunaId; it[jumlah] = u.jumlah; it[admin] = adminId
            }
            notifikasi.kirim(
                u.penggunaId, "dana", "Rentech mentransfer ${rupiah(u.jumlah)}",
                "${u.jenis.label.substringBefore(" untuk").substringBefore(" ke ")} · ${u.barang}. Dikirim ke ${u.bank} berakhiran ${u.noRekening.orEmpty().takeLast(4)}.",
            )
        }
    }

    fun mintaRekening(pesananId: Int, jenis: String, adminId: Int) {
        pastikanAdmin(adminId)
        val u = cari(pesananId, jenis)
        notifikasi.kirim(
            u.penggunaId, "dana", "Isi rekening pencairan",
            "Ada ${rupiah(u.jumlah)} untukmu. Isi rekening di Profil, Pengaturan, lalu Rekening pencairan.",
        )
    }

    private fun cari(pesananId: Int, jenis: String) = antrean().firstOrNull { it.pesananId == pesananId && it.jenis.name == jenis }
        ?: throw Gagal(HttpStatusCode.Conflict, "Pencairan ini sudah dicatat")
}
