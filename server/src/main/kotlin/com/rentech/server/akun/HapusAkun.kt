package com.rentech.server.akun

import com.rentech.server.Gagal
import com.rentech.server.db.Barang
import com.rentech.server.db.KodeOtp
import com.rentech.server.db.Notifikasi
import com.rentech.server.db.Pengguna
import com.rentech.server.db.Pesanan
import com.rentech.server.db.Verifikasi
import com.rentech.server.foto.Penyimpanan
import com.rentech.server.pesanan.PencairanLayanan
import com.rentech.server.pesanan.STATUS_MEMBLOKIR
import io.ktor.http.HttpStatusCode
import org.jetbrains.exposed.v1.core.JoinType
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update
import java.time.OffsetDateTime
import java.util.UUID

/**
 * Hapus data pribadi sebuah akun: nama, email, nomor HP, rekening, foto, KTP, dan notifikasi.
 * Baris akunnya tetap ada tanpa identitas, karena pesanan dan ulasan lama juga milik lawan transaksinya.
 * Ditolak selama masih ada sewa berjalan atau uang yang belum ditransfer.
 */
fun hapusAkun(id: Int, sandi: String, pencairan: PencairanLayanan, penyimpanan: Penyimpanan) {
    val akun = transaction { Pengguna.selectAll().where { Pengguna.id eq id }.single() }
    if (!cocokSandi(sandi, akun[Pengguna.sandiHash])) throw Gagal(HttpStatusCode.BadRequest, "Kata sandi salah")
    if (akun[Pengguna.admin]) throw Gagal(HttpStatusCode.Conflict, "Akun admin tidak bisa dihapus dari aplikasi")
    if (pencairan.antrean().any { it.penggunaId == id }) {
        throw Gagal(HttpStatusCode.Conflict, "Masih ada uang yang belum ditransfer ke kamu. Tunggu sampai selesai, baru hapus akun.")
    }
    val file = transaction {
        val masihAda = Pesanan.join(Barang, JoinType.INNER, Pesanan.barang, Barang.id).select(Pesanan.id)
            .where { ((Pesanan.penyewa eq id) or (Barang.pemilik eq id)) and (Pesanan.status inList STATUS_MEMBLOKIR + "sengketa") }.any()
        val buktiDicek = Pesanan.select(Pesanan.id).where { (Pesanan.penyewa eq id) and (Pesanan.statusDana eq "menunggu_cek") }.any()
        if (buktiDicek) throw Gagal(HttpStatusCode.Conflict, "Bukti transfermu masih diperiksa tim Rentech. Tunggu sampai selesai.")
        if (masihAda) throw Gagal(HttpStatusCode.Conflict, "Masih ada sewa yang berjalan. Selesaikan atau batalkan dulu.")

        val dokumen = Verifikasi.selectAll().where { Verifikasi.pengguna eq id }.flatMap { listOf(it[Verifikasi.fotoKtp], it[Verifikasi.fotoSwafoto]) }
        Verifikasi.deleteWhere { pengguna eq id }
        Notifikasi.deleteWhere { pengguna eq id }
        KodeOtp.deleteWhere { pengguna eq id }
        Barang.update({ Barang.pemilik eq id }) { it[tersedia] = false }
        Pengguna.update({ Pengguna.id eq id }) {
            it[nama] = "Pengguna dihapus"
            it[email] = "dihapus-$id@rentech.invalid"
            it[noHp] = "-"
            it[sandiHash] = hashSandi(UUID.randomUUID().toString())
            it[foto] = null
            it[bank] = null
            it[noRekening] = null
            it[namaRekening] = null
            it[statusVerifikasi] = "belum"
            it[dihapusPada] = OffsetDateTime.now()
        }
        dokumen + listOfNotNull(akun[Pengguna.foto])
    }
    file.forEach(penyimpanan::hapus)
}
