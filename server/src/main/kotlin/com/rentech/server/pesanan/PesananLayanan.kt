package com.rentech.server.pesanan

import com.rentech.server.Gagal
import com.rentech.server.ZONA_WIB
import com.rentech.server.akun.pastikanAdmin
import com.rentech.server.barang.BarangDto
import com.rentech.server.barang.PenggunaRingkasDto
import com.rentech.server.barang.barangAtau404
import com.rentech.server.barang.pastikanTerverifikasi
import com.rentech.server.barang.ringkas
import com.rentech.server.db.Barang
import com.rentech.server.db.Pengguna
import com.rentech.server.db.Pesanan
import com.rentech.server.db.Ulasan
import com.rentech.server.foto.Penyimpanan
import com.rentech.server.notifikasi.NotifikasiLayanan
import com.rentech.server.rupiah
import io.ktor.http.HttpStatusCode
import kotlinx.serialization.Serializable
import org.jetbrains.exposed.v1.core.JoinType
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greaterEq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.lessEq
import org.jetbrains.exposed.v1.jdbc.insertAndGetId
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update
import java.sql.Connection
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.temporal.ChronoUnit

// Sama dengan DraftSewa.kt di aplikasi.
const val BIAYA_LAYANAN = 25_000L
const val BIAYA_ANTAR = 25_000L

/** Pesanan dengan status ini memakai tanggal barang. */
val STATUS_MEMBLOKIR = listOf("menunggu_pemilik", "diterima_pemilik", "berjalan")

private val BISA_DIBATALKAN = listOf("menunggu_pemilik", "diterima_pemilik")
private val DANA_BELUM_MASUK = listOf("belum", "tunai")

@Serializable
data class PesananMasuk(
    val barangId: Int,
    val mulai: String,
    val selesai: String,
    val diantar: Boolean = false,
    val slot: Int = 0,
    val metode: String,
)

@Serializable
data class PesananDto(
    val id: Int,
    val barang: BarangDto,
    val penyewa: PenggunaRingkasDto,
    val mulai: String,
    val selesai: String,
    val hari: Long,
    val diantar: Boolean,
    val slot: Int,
    val metode: String,
    val kodeUnik: Int?,
    val biayaSewa: Long,
    val biayaLayanan: Long,
    val biayaAntar: Long,
    val deposit: Long,
    val total: Long,
    val status: String,
    val statusDana: String,
    val alasanBukti: String?,
    /** ditahan, dikembalikan, dipotong */
    val statusDeposit: String,
    /** Usulan pemilik saat sengketa, atau potongan final setelah diputuskan tim Rentech. */
    val potonganDeposit: Long,
    val laporanKerusakan: String?,
    val diulasPenyewa: Boolean,
    val diulasPemilik: Boolean,
    /** Rata-rata bintang penyewa dari para pemilik, null kalau belum ada. */
    val ratingPenyewa: Double?,
)

/** Pesanan beserta path privat foto bukti transfernya, khusus dasbor admin. */
data class BuktiAntreanDto(val pesanan: PesananDto, val fotoBukti: String)

/** Laporan kerusakan untuk dasbor admin: foto saat diterima penyewa dan saat kembali ke pemilik. */
data class KerusakanAntreanDto(val pesanan: PesananDto, val pemilik: String, val fotoSerah: List<String>, val fotoKembali: List<String>)

/** Isian pemilik saat barang kembali. */
data class Pengembalian(val baik: Boolean, val catatan: String?, val potongan: Long, val foto: List<ByteArray>)

class PesananLayanan(
    private val penyimpanan: Penyimpanan,
    private val notifikasi: NotifikasiLayanan,
    /** Diganti di tes supaya tanggal contoh tidak kedaluwarsa. */
    private val hariIni: () -> LocalDate = { LocalDate.now(ZONA_WIB) },
) {

    fun buat(penyewaId: Int, m: PesananMasuk): PesananDto {
        pastikanTerverifikasi(penyewaId)
        val mulai = tanggal(m.mulai)
        val selesai = tanggal(m.selesai)
        if (!selesai.isAfter(mulai)) throw Gagal(HttpStatusCode.BadRequest, "Tanggal selesai harus setelah tanggal mulai")
        if (mulai.isBefore(hariIni())) throw Gagal(HttpStatusCode.BadRequest, "Tanggal mulai sudah lewat")
        if (m.metode !in setOf("transfer", "tunai")) throw Gagal(HttpStatusCode.BadRequest, "Metode pembayaran tidak dikenal")
        if (m.slot !in 0..2) throw Gagal(HttpStatusCode.BadRequest, "Slot waktu tidak dikenal")
        val barang = barangAtau404(m.barangId)
        if (barang.pemilik.id == penyewaId) throw Gagal(HttpStatusCode.BadRequest, "Kamu tidak bisa menyewa barangmu sendiri")

        val hari = ChronoUnit.DAYS.between(mulai, selesai)
        val biayaSewa = hari * barang.hargaPerHari
        val biayaAntar = if (m.diantar) BIAYA_ANTAR else 0
        val kodeUnik = if (m.metode == "transfer") (100..999).random() else null
        val total = biayaSewa + BIAYA_LAYANAN + biayaAntar + barang.deposit + (kodeUnik ?: 0)

        // Serializable: dua pesanan bersamaan untuk tanggal yang sama tidak bisa sama-sama lolos.
        val id = transaction(transactionIsolation = Connection.TRANSACTION_SERIALIZABLE) {
            val bentrok = Pesanan.select(Pesanan.id).where {
                (Pesanan.barang eq m.barangId) and (Pesanan.status inList STATUS_MEMBLOKIR) and
                    (Pesanan.mulai lessEq selesai) and (Pesanan.selesai greaterEq mulai)
            }.any()
            if (bentrok) throw Gagal(HttpStatusCode.Conflict, "Tanggal itu sudah dipesan orang lain")
            Pesanan.insertAndGetId {
                it[Pesanan.barang] = m.barangId
                it[penyewa] = penyewaId
                it[Pesanan.mulai] = mulai
                it[Pesanan.selesai] = selesai
                it[diantar] = m.diantar
                it[slot] = m.slot
                it[metode] = m.metode
                it[Pesanan.kodeUnik] = kodeUnik?.toShort()
                it[Pesanan.biayaSewa] = biayaSewa
                it[biayaLayanan] = BIAYA_LAYANAN
                it[Pesanan.biayaAntar] = biayaAntar
                it[deposit] = barang.deposit
                it[Pesanan.total] = total
                it[statusDana] = if (m.metode == "tunai") "tunai" else "belum"
            }.value
        }
        notifikasi.kirim(barang.pemilik.id, "pesan", "Permintaan sewa baru", "${barang.nama} · ${rentang(mulai, selesai)}", "permintaan")
        return satu(id)
    }

    fun milikPenyewa(penyewaId: Int) = daftar(Pesanan.penyewa eq penyewaId)

    fun masukUntukPemilik(pemilikId: Int) = daftar(Barang.pemilik eq pemilikId)

    fun terima(pesananId: Int, pemilikId: Int) = putuskanPemilik(pesananId, pemilikId, "diterima_pemilik")

    fun tolak(pesananId: Int, pemilikId: Int) = putuskanPemilik(pesananId, pemilikId, "ditolak_pemilik")

    /**
     * Penyewa membatalkan sebelum barang diterima. Kalau bukti transfer sudah dikirim, uangnya mungkin sudah masuk,
     * jadi pembatalan dan pengembalian dana diurus tim Rentech lewat Bantuan.
     */
    fun batalkan(pesananId: Int, penyewaId: Int): PesananDto {
        transaction {
            val p = baris(pesananId)
            if (p[Pesanan.penyewa].value != penyewaId) throw Gagal(HttpStatusCode.NotFound, "Pesanan tidak ditemukan")
            if (p[Pesanan.statusDana] !in DANA_BELUM_MASUK) {
                throw Gagal(HttpStatusCode.Conflict, "Bukti transfer sudah dikirim. Hubungi tim Rentech lewat Bantuan untuk membatalkan.")
            }
            // Syarat diulang di update supaya aman kalau pemilik atau admin mengubah pesanan pada saat bersamaan.
            val berubah = Pesanan.update({
                (Pesanan.id eq pesananId) and (Pesanan.status inList BISA_DIBATALKAN) and (Pesanan.statusDana inList DANA_BELUM_MASUK)
            }) { it[status] = "dibatalkan" }
            if (berubah == 0) throw Gagal(HttpStatusCode.Conflict, "Pesanan ini sudah tidak bisa dibatalkan")
            notifikasi.kirim(pemilikBarang(p), "pesan", "Penyewa membatalkan pesanan", "${namaBarang(p)} · ${rentang(p)}", "permintaan")
        }
        return satu(pesananId)
    }

    /**
     * Dipakai dasbor admin: batalkan pesanan yang barangnya belum diserahkan, termasuk yang sudah dibayar.
     * Dana yang sudah ditahan lalu muncul di menu Pencairan sebagai pengembalian dana.
     */
    fun batalkanOlehAdmin(pesananId: Int, adminId: Int, alasan: String) {
        pastikanAdmin(adminId)
        val teks = alasan.trim().ifEmpty { throw Gagal(HttpStatusCode.BadRequest, "Tulis alasan pembatalan") }
        transaction {
            val p = baris(pesananId)
            val berubah = Pesanan.update({ (Pesanan.id eq pesananId) and (Pesanan.status inList BISA_DIBATALKAN) }) { it[status] = "dibatalkan" }
            if (berubah == 0) throw Gagal(HttpStatusCode.Conflict, "Pesanan ini sudah tidak bisa dibatalkan")
            val isi = "${namaBarang(p)} · ${rentang(p)}. Alasan: $teks"
            val dana = if (p[Pesanan.statusDana] == "ditahan") " Danamu dikembalikan ke rekening di Pengaturan." else ""
            notifikasi.kirim(p[Pesanan.penyewa].value, "pesan", "Pesanan dibatalkan tim Rentech", isi + dana, "sewa_saya")
            notifikasi.kirim(pemilikBarang(p), "pesan", "Pesanan dibatalkan tim Rentech", isi, "permintaan")
        }
    }

    /** Ingatkan penyewa sehari sebelum dan pada hari pengembalian, sekali per pesanan. Dipanggil berkala dari main. */
    fun ingatkanPengembalian() {
        val hari = hariIni()
        transaction {
            Pesanan.selectAll().where { (Pesanan.status eq "berjalan") and (Pesanan.diingatkan eq false) and (Pesanan.selesai lessEq hari.plusDays(1)) }
                .forEach { p ->
                    val kapan = when {
                        p[Pesanan.selesai] == hari.plusDays(1) -> "dikembalikan besok"
                        p[Pesanan.selesai] == hari -> "dikembalikan hari ini"
                        else -> "sudah lewat tanggal pengembalian"
                    }
                    Pesanan.update({ Pesanan.id eq p[Pesanan.id] }) { it[diingatkan] = true }
                    notifikasi.kirim(p[Pesanan.penyewa].value, "pengingat", "Waktunya mengembalikan barang", "${namaBarang(p)} $kapan.", "sewa_saya")
                }
        }
    }

    /** Dipakai dasbor admin: pesanan terbaru dulu. [status] kosong = semua. */
    fun semuaUntukAdmin(status: String): List<PesananDto> = daftar(if (status.isEmpty()) Op.TRUE else Pesanan.status eq status)

    fun kirimBukti(pesananId: Int, penyewaId: Int, bukti: ByteArray): PesananDto {
        val p = baris(pesananId)
        if (p[Pesanan.penyewa].value != penyewaId) throw Gagal(HttpStatusCode.NotFound, "Pesanan tidak ditemukan")
        if (p[Pesanan.metode] != "transfer") throw Gagal(HttpStatusCode.BadRequest, "Pesanan ini dibayar tunai")
        if (p[Pesanan.statusDana] != "belum") throw Gagal(HttpStatusCode.Conflict, "Bukti transfer sudah dikirim")
        if (p[Pesanan.status] !in STATUS_MEMBLOKIR) throw Gagal(HttpStatusCode.Conflict, "Pesanan ini sudah tidak aktif")
        val path = penyimpanan.simpan(bukti, privat = true)
        transaction {
            Pesanan.update({ Pesanan.id eq pesananId }) {
                it[buktiTransfer] = path
                it[statusDana] = "menunggu_cek"
                it[alasanBukti] = null
            }
        }
        return satu(pesananId)
    }

    /** Dipakai dasbor admin: pesanan yang bukti transfernya menunggu diperiksa, yang paling lama dulu. */
    fun antreanBukti(): List<BuktiAntreanDto> {
        val path = transaction {
            Pesanan.select(Pesanan.id, Pesanan.buktiTransfer).where { Pesanan.statusDana eq "menunggu_cek" }
                .associate { it[Pesanan.id].value to it[Pesanan.buktiTransfer] }
        }
        return daftar(Pesanan.statusDana eq "menunggu_cek").reversed()
            .mapNotNull { p -> path[p.id]?.let { BuktiAntreanDto(p, it) } }
    }

    /** Dipakai dasbor admin. Sesuai: dana ditahan. Tidak sesuai: penyewa diminta mengirim ulang. */
    fun periksaBukti(pesananId: Int, adminId: Int, sesuai: Boolean, alasan: String?) {
        pastikanAdmin(adminId)
        transaction {
            val p = baris(pesananId)
            if (p[Pesanan.statusDana] != "menunggu_cek") throw Gagal(HttpStatusCode.Conflict, "Bukti transfer tidak sedang menunggu pemeriksaan")
            val penyewaId = p[Pesanan.penyewa].value
            if (sesuai) {
                Pesanan.update({ Pesanan.id eq pesananId }) { it[statusDana] = "ditahan"; it[alasanBukti] = null }
                notifikasi.kirim(
                    penyewaId, "dana", "Bukti transfer sudah diperiksa",
                    "${rupiah(p[Pesanan.total])} ditahan Rentech sampai barang kamu terima.", "sewa_saya",
                )
                if (p[Pesanan.status] in STATUS_MEMBLOKIR) {
                    notifikasi.kirim(pemilikBarang(p), "dana", "Dana sewa sudah ditahan Rentech", "${namaBarang(p)} · ${rentang(p)}", "permintaan")
                }
            } else {
                val teks = alasan?.trim()?.takeIf { it.isNotEmpty() } ?: throw Gagal(HttpStatusCode.BadRequest, "Tulis alasan bukti tidak sesuai")
                Pesanan.update({ Pesanan.id eq pesananId }) { it[statusDana] = "belum"; it[alasanBukti] = teks }
                notifikasi.kirim(penyewaId, "dana", "Bukti transfer perlu dikirim ulang", teks, "sewa_saya")
            }
        }
    }

    /**
     * Penyewa mengonfirmasi barang sudah diterima: sewa berjalan, biaya sewa yang ditahan diteruskan ke pemilik.
     * Deposit tetap ditahan sampai barang kembali. [foto] = foto kondisi saat diterima (boleh kosong).
     */
    fun konfirmasiDiterima(pesananId: Int, penyewaId: Int, foto: List<ByteArray> = emptyList()): PesananDto {
        // Cek pesanan sebelum menyimpan foto, supaya permintaan yang pasti ditolak tidak meninggalkan file.
        baris(pesananId).let { if (it[Pesanan.penyewa].value != penyewaId) throw Gagal(HttpStatusCode.NotFound, "Pesanan tidak ditemukan") }
        val path = foto.map { penyimpanan.simpan(it, privat = true) }
        transaction {
            val p = baris(pesananId)
            if (p[Pesanan.penyewa].value != penyewaId) throw Gagal(HttpStatusCode.NotFound, "Pesanan tidak ditemukan")
            if (p[Pesanan.status] != "diterima_pemilik") throw Gagal(HttpStatusCode.Conflict, "Pesanan belum diterima pemilik")
            // Transfer: dana harus sudah ditahan Rentech (bukti dicek admin) sebelum barang diserahkan.
            if (p[Pesanan.statusDana] in setOf("belum", "menunggu_cek")) {
                throw Gagal(HttpStatusCode.Conflict, "Bukti transfer belum diperiksa tim Rentech")
            }
            Pesanan.update({ Pesanan.id eq pesananId }) {
                it[status] = "berjalan"
                it[diterimaPenyewaPada] = OffsetDateTime.now()
                it[fotoSerah] = path
                if (p[Pesanan.statusDana] == "ditahan") it[statusDana] = "diteruskan"
            }
            notifikasi.kirim(pemilikBarang(p), "diterima", "Penyewa sudah menerima barang", "${namaBarang(p)} · ${rentang(p)}", "permintaan")
        }
        return satu(pesananId)
    }

    /**
     * Pemilik menerima barang kembali.
     * Baik: sewa selesai dan deposit dikembalikan.
     * Rusak: sewa jadi sengketa dengan laporan, foto, dan usulan potongan; tim Rentech yang memutuskan.
     */
    fun terimaKembali(pesananId: Int, pemilikId: Int, k: Pengembalian): PesananDto {
        val awal = baris(pesananId)
        if (pemilikBarang(awal) != pemilikId) throw Gagal(HttpStatusCode.Forbidden, "Hanya pemilik barang yang bisa mengonfirmasi pengembalian")
        if (awal[Pesanan.status] != "berjalan") throw Gagal(HttpStatusCode.Conflict, "Barang belum diterima penyewa atau sewa sudah selesai")
        val catatan = k.catatan?.trim().orEmpty()
        if (!k.baik) {
            if (catatan.isEmpty()) throw Gagal(HttpStatusCode.BadRequest, "Jelaskan kerusakan yang ditemukan")
            if (k.foto.isEmpty()) throw Gagal(HttpStatusCode.BadRequest, "Tambahkan foto kerusakan")
            if (k.potongan <= 0 || k.potongan > awal[Pesanan.deposit]) {
                throw Gagal(HttpStatusCode.BadRequest, "Potongan deposit harus antara Rp1 dan ${rupiah(awal[Pesanan.deposit])}")
            }
        }
        val path = k.foto.map { penyimpanan.simpan(it, privat = true) }
        transaction {
            val p = baris(pesananId)
            if (p[Pesanan.status] != "berjalan") throw Gagal(HttpStatusCode.Conflict, "Barang belum diterima penyewa atau sewa sudah selesai")
            val namaBarang = namaBarang(p)
            Pesanan.update({ Pesanan.id eq pesananId }) {
                it[fotoKembali] = path
                it[dikembalikanPada] = OffsetDateTime.now()
                if (k.baik) {
                    it[status] = "selesai"
                    it[statusDeposit] = "dikembalikan"
                } else {
                    it[status] = "sengketa"
                    it[laporanKerusakan] = catatan
                    it[potonganDeposit] = k.potongan
                }
            }
            val penyewa = p[Pesanan.penyewa].value
            if (k.baik) {
                notifikasi.kirim(penyewa, "dana", "Sewa selesai, deposit dikembalikan", teksDepositKembali(p, p[Pesanan.deposit]), "sewa_saya")
            } else {
                notifikasi.kirim(
                    penyewa, "pesan", "Pemilik melaporkan kerusakan",
                    "$namaBarang: $catatan. Tim Rentech memeriksa laporan ini sebelum deposit diputuskan.", "sewa_saya",
                )
            }
        }
        return satu(pesananId)
    }

    /** Dipakai dasbor admin: laporan kerusakan yang belum diputuskan, yang paling lama dulu. */
    fun antreanKerusakan(): List<KerusakanAntreanDto> {
        val foto = transaction {
            Pesanan.join(Barang, JoinType.INNER, Pesanan.barang, Barang.id)
                .join(Pengguna, JoinType.INNER, Barang.pemilik, Pengguna.id)
                .select(Pesanan.id, Pesanan.fotoSerah, Pesanan.fotoKembali, Pengguna.nama)
                .where { Pesanan.status eq "sengketa" }
                .associate { it[Pesanan.id].value to Triple(it[Pengguna.nama], it[Pesanan.fotoSerah], it[Pesanan.fotoKembali]) }
        }
        return daftar(Pesanan.status eq "sengketa").reversed()
            .mapNotNull { p -> foto[p.id]?.let { (pemilik, serah, kembali) -> KerusakanAntreanDto(p, pemilik, serah, kembali) } }
    }

    /** Dipakai dasbor admin: potongan deposit final (0 = deposit kembali utuh). Sewa jadi selesai. */
    fun putuskanKerusakan(pesananId: Int, adminId: Int, potongan: Long) {
        pastikanAdmin(adminId)
        transaction {
            val p = baris(pesananId)
            if (p[Pesanan.status] != "sengketa") throw Gagal(HttpStatusCode.Conflict, "Pesanan ini tidak sedang menunggu keputusan kerusakan")
            val deposit = p[Pesanan.deposit]
            if (potongan < 0 || potongan > deposit) throw Gagal(HttpStatusCode.BadRequest, "Potongan harus antara Rp0 dan ${rupiah(deposit)}")
            Pesanan.update({ Pesanan.id eq pesananId }) {
                it[status] = "selesai"
                it[potonganDeposit] = potongan
                it[statusDeposit] = if (potongan == 0L) "dikembalikan" else "dipotong"
            }
            val namaBarang = namaBarang(p)
            val kembali = deposit - potongan
            val teksPenyewa = if (potongan == 0L) teksDepositKembali(p, deposit)
                else "Deposit dipotong ${rupiah(potongan)} untuk kerusakan $namaBarang. ${teksDepositKembali(p, kembali)}"
            notifikasi.kirim(p[Pesanan.penyewa].value, "dana", "Laporan kerusakan sudah diputuskan", teksPenyewa, "sewa_saya")
            notifikasi.kirim(
                pemilikBarang(p), "dana", "Laporan kerusakan sudah diputuskan",
                if (potongan == 0L) "Tim Rentech tidak memotong deposit untuk $namaBarang."
                else "Kamu menerima ${rupiah(potongan)} dari deposit penyewa untuk kerusakan $namaBarang.",
                "tidak",
            )
        }
    }

    private fun teksDepositKembali(p: ResultRow, jumlah: Long): String = when {
        jumlah == 0L -> "Tidak ada deposit yang perlu dikembalikan."
        p[Pesanan.metode] == "tunai" -> "Pemilik mengembalikan deposit ${rupiah(jumlah)} secara tunai."
        else -> "Rentech mengembalikan deposit ${rupiah(jumlah)} ke rekeningmu dalam 1×24 jam kerja."
    }

    private fun pemilikBarang(p: ResultRow): Int = transaction {
        Barang.select(Barang.pemilik).where { Barang.id eq p[Pesanan.barang] }.single()[Barang.pemilik].value
    }

    private fun namaBarang(p: ResultRow): String = transaction {
        Barang.select(Barang.nama).where { Barang.id eq p[Pesanan.barang] }.single()[Barang.nama]
    }

    fun satu(id: Int): PesananDto = daftar(Pesanan.id eq id).firstOrNull() ?: throw Gagal(HttpStatusCode.NotFound, "Pesanan tidak ditemukan")

    private fun putuskanPemilik(pesananId: Int, pemilikId: Int, hasil: String): PesananDto {
        transaction {
            val p = baris(pesananId)
            val pemilik = Barang.select(Barang.pemilik).where { Barang.id eq p[Pesanan.barang] }.single()[Barang.pemilik].value
            if (pemilik != pemilikId) throw Gagal(HttpStatusCode.Forbidden, "Hanya pemilik barang yang bisa memutuskan")
            if (p[Pesanan.status] != "menunggu_pemilik") throw Gagal(HttpStatusCode.Conflict, "Pesanan ini sudah diputuskan")
            Pesanan.update({ Pesanan.id eq pesananId }) { it[status] = hasil }
            val namaBarang = Barang.select(Barang.nama).where { Barang.id eq p[Pesanan.barang] }.single()[Barang.nama]
            if (hasil == "diterima_pemilik") {
                notifikasi.kirim(p[Pesanan.penyewa].value, "diterima", "Pemilik menerima pesananmu", "$namaBarang · ${rentang(p)}", "sewa_saya")
            } else {
                notifikasi.kirim(p[Pesanan.penyewa].value, "pesan", "Pemilik belum bisa menerima pesananmu", "$namaBarang · ${rentang(p)}", "sewa_saya")
            }
        }
        return satu(pesananId)
    }


    private fun baris(id: Int): ResultRow = transaction { Pesanan.selectAll().where { Pesanan.id eq id }.firstOrNull() }
        ?: throw Gagal(HttpStatusCode.NotFound, "Pesanan tidak ditemukan")

    private fun daftar(filter: Op<Boolean>): List<PesananDto> = transaction {
        Pesanan
            .join(Barang, JoinType.INNER, Pesanan.barang, Barang.id)
            .join(Pengguna, JoinType.INNER, Pesanan.penyewa, Pengguna.id)
            .selectAll().where { filter }
            .orderBy(Pesanan.id, SortOrder.DESC)
            .map { r ->
                val barang = barangAtau404(r[Pesanan.barang].value, semua = true)
                val penulisUlasan = Ulasan.select(Ulasan.dari).where { Ulasan.pesanan eq r[Pesanan.id] }.map { it[Ulasan.dari].value }
                PesananDto(
                    id = r[Pesanan.id].value,
                    barang = barang,
                    penyewa = ringkas(r),
                    mulai = r[Pesanan.mulai].toString(),
                    selesai = r[Pesanan.selesai].toString(),
                    hari = ChronoUnit.DAYS.between(r[Pesanan.mulai], r[Pesanan.selesai]),
                    diantar = r[Pesanan.diantar],
                    slot = r[Pesanan.slot],
                    metode = r[Pesanan.metode],
                    kodeUnik = r[Pesanan.kodeUnik]?.toInt(),
                    biayaSewa = r[Pesanan.biayaSewa],
                    biayaLayanan = r[Pesanan.biayaLayanan],
                    biayaAntar = r[Pesanan.biayaAntar],
                    deposit = r[Pesanan.deposit],
                    total = r[Pesanan.total],
                    status = r[Pesanan.status],
                    statusDana = r[Pesanan.statusDana],
                    alasanBukti = r[Pesanan.alasanBukti],
                    statusDeposit = r[Pesanan.statusDeposit],
                    potonganDeposit = r[Pesanan.potonganDeposit],
                    laporanKerusakan = r[Pesanan.laporanKerusakan],
                    diulasPenyewa = r[Pesanan.penyewa].value in penulisUlasan,
                    diulasPemilik = barang.pemilik.id in penulisUlasan,
                    ratingPenyewa = ratingPenyewa(r[Pesanan.penyewa].value),
                )
            }
    }
}

/** Hanya ulasan yang ia terima sebagai penyewa. Harus dipanggil di dalam transaksi. */
private fun ratingPenyewa(id: Int): Double? = Ulasan.join(Pesanan, JoinType.INNER, Ulasan.pesanan, Pesanan.id)
    .select(Ulasan.bintang).where { (Ulasan.untuk eq id) and (Pesanan.penyewa eq id) }
    .map { it[Ulasan.bintang].toInt() }.takeIf { it.isNotEmpty() }?.average()

private fun tanggal(s: String): LocalDate =
    runCatching { LocalDate.parse(s) }.getOrElse { throw Gagal(HttpStatusCode.BadRequest, "Format tanggal harus YYYY-MM-DD") }

private val HARI = listOf("Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min")
private val BULAN = listOf("Jan", "Feb", "Mar", "Apr", "Mei", "Jun", "Jul", "Agu", "Sep", "Okt", "Nov", "Des")

/** "Sab, 12 – Sel, 15 Des 2026", sama dengan rentangLengkap() di aplikasi. */
fun rentang(mulai: LocalDate, selesai: LocalDate): String {
    fun h(t: LocalDate) = HARI[t.dayOfWeek.value - 1]
    val bulanMulai = if (mulai.month != selesai.month) " ${BULAN[mulai.monthValue - 1]}" else ""
    return "${h(mulai)}, ${mulai.dayOfMonth}$bulanMulai – ${h(selesai)}, ${selesai.dayOfMonth} ${BULAN[selesai.monthValue - 1]} ${selesai.year}"
}

private fun rentang(p: ResultRow) = rentang(p[Pesanan.mulai], p[Pesanan.selesai])
