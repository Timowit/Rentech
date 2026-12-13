package com.rentech.server.admin

import com.rentech.server.Gagal
import com.rentech.server.ZONA_WIB
import com.rentech.server.akun.pastikanAdmin
import com.rentech.server.barang.BarangDto
import com.rentech.server.barang.daftarBarang
import com.rentech.server.db.Barang
import com.rentech.server.db.Pengguna
import com.rentech.server.db.Pesanan
import com.rentech.server.notifikasi.NotifikasiLayanan
import io.ktor.http.HttpStatusCode
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.like
import org.jetbrains.exposed.v1.core.lowerCase
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update
import java.time.LocalDate

/** Batas baris di halaman daftar. Sisanya dicari lewat kolom cari. */
const val BATAS_DAFTAR = 200

data class RingkasanDto(
    val pengguna: Int,
    val terverifikasi: Int,
    val barangTampil: Int,
    val pesananBulanIni: Int,
    val sewaBerjalan: Int,
    /** Biaya sewa dan antar dari sewa yang barangnya sudah diserahkan bulan ini. */
    val nilaiSewaBulanIni: Long,
    /** Biaya layanan milik Rentech dari sewa yang sama. */
    val layananBulanIni: Long,
    val danaDitahan: Long,
)

data class PenggunaAdminDto(
    val id: Int, val nama: String, val email: String, val noHp: String, val peran: String, val status: String,
    val admin: Boolean, val diblokir: Boolean, val barang: Int, val pesanan: Int, val dibuat: String,
)

private val SUDAH_DISERAHKAN = setOf("berjalan", "sengketa", "selesai")

fun ringkasanAdmin(hariIni: LocalDate = LocalDate.now(ZONA_WIB)): RingkasanDto = transaction {
    val pengguna = Pengguna.selectAll().where { (Pengguna.admin eq false) and (Pengguna.dihapusPada eq null) }.toList()
    val pesanan = Pesanan.selectAll().toList()
    val awalBulan = hariIni.withDayOfMonth(1)
    val bulanIni = pesanan.filter { it[Pesanan.dibuat].atZoneSameInstant(ZONA_WIB).toLocalDate() >= awalBulan }
    val diserahkan = pesanan.filter {
        it[Pesanan.status] in SUDAH_DISERAHKAN && it[Pesanan.mulai] >= awalBulan && it[Pesanan.mulai] < awalBulan.plusMonths(1)
    }
    RingkasanDto(
        pengguna = pengguna.size,
        terverifikasi = pengguna.count { it[Pengguna.statusVerifikasi] == "terverifikasi" },
        barangTampil = daftarBarang(Op.TRUE).size,
        pesananBulanIni = bulanIni.size,
        sewaBerjalan = pesanan.count { it[Pesanan.status] == "berjalan" },
        nilaiSewaBulanIni = diserahkan.sumOf { it[Pesanan.biayaSewa] + it[Pesanan.biayaAntar] },
        layananBulanIni = diserahkan.sumOf { it[Pesanan.biayaLayanan] },
        danaDitahan = pesanan.filter { it[Pesanan.statusDana] == "ditahan" }.sumOf { it[Pesanan.total] },
    )
}

private fun pola(cari: String) = "%${cari.trim().lowercase().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")}%"

fun penggunaUntukAdmin(cari: String): List<PenggunaAdminDto> = transaction {
    val barang = Barang.selectAll().groupingBy { it[Barang.pemilik].value }.eachCount()
    val pesanan = Pesanan.selectAll().groupingBy { it[Pesanan.penyewa].value }.eachCount()
    val filter: Op<Boolean> = if (cari.isBlank()) Op.TRUE
        else (Pengguna.nama.lowerCase() like pola(cari)) or (Pengguna.email.lowerCase() like pola(cari)) or (Pengguna.noHp like pola(cari))
    Pengguna.selectAll().where { filter and (Pengguna.dihapusPada eq null) }
        .orderBy(Pengguna.id, SortOrder.DESC).limit(BATAS_DAFTAR)
        .map {
            val id = it[Pengguna.id].value
            PenggunaAdminDto(
                id, it[Pengguna.nama], it[Pengguna.email], it[Pengguna.noHp], it[Pengguna.peranAktif], it[Pengguna.statusVerifikasi],
                it[Pengguna.admin], it[Pengguna.diblokir], barang[id] ?: 0, pesanan[id] ?: 0, it[Pengguna.dibuat].toString(),
            )
        }
}

fun barangUntukAdmin(cari: String): List<BarangDto> = transaction {
    val filter: Op<Boolean> = if (cari.isBlank()) Op.TRUE
        else (Barang.nama.lowerCase() like pola(cari)) or (Pengguna.nama.lowerCase() like pola(cari))
    daftarBarang(filter, semua = true).asReversed().take(BATAS_DAFTAR)
}

/** Blokir: langsung keluar dari aplikasi, tidak bisa masuk, dan barangnya hilang dari pencarian. */
fun aturBlokir(penggunaId: Int, adminId: Int, blokir: Boolean) {
    pastikanAdmin(adminId)
    val berubah = transaction {
        Pengguna.update({ (Pengguna.id eq penggunaId) and (Pengguna.admin eq false) and (Pengguna.dihapusPada eq null) }) { it[diblokir] = blokir }
    }
    if (berubah == 0) throw Gagal(HttpStatusCode.Conflict, "Akun ini tidak bisa diblokir")
}

/** Tutup barang dari pencarian, misalnya setelah dilaporkan. Pemilik tidak bisa membukanya sendiri. */
fun aturTutup(barangId: Int, adminId: Int, tutup: Boolean, notifikasi: NotifikasiLayanan) {
    pastikanAdmin(adminId)
    transaction {
        val b = Barang.selectAll().where { Barang.id eq barangId }.firstOrNull() ?: throw Gagal(HttpStatusCode.NotFound, "Barang tidak ditemukan")
        if (b[Barang.ditutup] == tutup) return@transaction
        Barang.update({ Barang.id eq barangId }) { it[ditutup] = tutup }
        notifikasi.kirim(
            b[Barang.pemilik].value, "pesan",
            if (tutup) "Barang ditutup tim Rentech" else "Barang dibuka lagi",
            if (tutup) "${b[Barang.nama]} tidak tampil di pencarian. Hubungi tim Rentech kalau ada pertanyaan." else "${b[Barang.nama]} sudah bisa disewa lagi.",
        )
    }
}
