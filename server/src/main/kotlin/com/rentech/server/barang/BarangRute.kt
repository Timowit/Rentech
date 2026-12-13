package com.rentech.server.barang

import com.rentech.server.Gagal
import com.rentech.server.ZONA_WIB
import com.rentech.server.akun.penggunaId
import com.rentech.server.db.Barang
import com.rentech.server.db.FotoBarang
import com.rentech.server.db.Kategori
import com.rentech.server.db.Pengguna
import com.rentech.server.db.Pesanan
import com.rentech.server.db.Ulasan
import com.rentech.server.foto.BATAS_JUMLAH_FILE
import com.rentech.server.foto.Penyimpanan
import com.rentech.server.foto.fotoBerurutan
import com.rentech.server.foto.terimaMultipart
import com.rentech.server.pesanan.STATUS_MEMBLOKIR
import io.ktor.http.HttpStatusCode
import io.ktor.server.auth.authenticate
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.application.ApplicationCall
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.patch
import io.ktor.server.routing.post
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
import org.jetbrains.exposed.v1.core.lowerCase
import org.jetbrains.exposed.v1.core.like
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.insertAndGetId
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update
import java.time.LocalDate

@Serializable
data class PenggunaRingkasDto(val id: Int, val nama: String, val foto: String?, val terverifikasi: Boolean)

@Serializable
data class BarangDto(
    val id: Int,
    val nama: String,
    val kategori: String,
    val foto: List<String>,
    val hargaPerHari: Long,
    val deposit: Long,
    val kelengkapan: String,
    /** Salah satu [KONDISI_BARANG]. */
    val kondisi: String,
    /** Kecamatan pemilik. [lat]/[lon] adalah titik tengah kecamatan itu, bukan alamat pemilik. */
    val lokasi: String,
    val lat: Double,
    val lon: Double,
    val pemilik: PenggunaRingkasDto,
    /** false = disembunyikan pemilik: tidak muncul di pencarian dan tidak bisa dipesan. */
    val tersedia: Boolean,
    /** true = ditutup tim Rentech. Tidak muncul di pencarian walau [tersedia]. */
    val ditutup: Boolean,
    /** Sedang dipesan atau disewa orang hari ini. Tanggal lain masih bisa dipesan. */
    val dipakaiHariIni: Boolean,
    /** Rata-rata bintang dari penyewa barang ini, null kalau belum ada ulasan. */
    val rating: Double?,
    val jumlahUlasan: Int,
)

/** Sama dengan pilihanKondisi di aplikasi dan check di V4__kondisi_barang.sql. */
val KONDISI_BARANG = listOf("Baru", "Sangat baik", "Baik")

@Serializable
data class UlasanDto(val dari: String, val bintang: Int, val isi: String, val tanggal: String, val barang: String)

/** [rating] = rata-rata bintang dari penyewa, null kalau belum ada ulasan. [ulasan] terbaru dulu. */
@Serializable
data class ProfilPemilikDto(val pemilik: PenggunaRingkasDto, val barang: List<BarangDto>, val rating: Double?, val ulasan: List<UlasanDto>)

/** Isian PATCH /barang/{id}. Kolom yang tidak dikirim tidak berubah. */
@Serializable
data class UbahBarang(
    val nama: String? = null,
    val hargaPerHari: Long? = null,
    val deposit: Long? = null,
    val kelengkapan: String? = null,
    val kondisi: String? = null,
    val lokasi: String? = null,
    val tersedia: Boolean? = null,
)

fun urlFoto(path: String?) = path?.let { "/foto/$it" }

fun ringkas(r: ResultRow) = PenggunaRingkasDto(
    id = r[Pengguna.id].value,
    nama = r[Pengguna.nama],
    foto = urlFoto(r[Pengguna.foto]),
    terverifikasi = r[Pengguna.statusVerifikasi] == "terverifikasi",
)

/** Barang beserta kategori, pemilik, dan fotonya, sesuai filter. Barang yang disembunyikan hanya ikut kalau [semua]. Harus dipanggil di dalam transaksi. */
fun daftarBarang(filter: Op<Boolean>, semua: Boolean = false): List<BarangDto> {
    val baris = Barang
        .join(Kategori, JoinType.INNER, Barang.kategori, Kategori.id)
        .join(Pengguna, JoinType.INNER, Barang.pemilik, Pengguna.id)
        .selectAll().where { if (semua) filter else filter and (Barang.tersedia eq true) and (Barang.ditutup eq false) and (Pengguna.diblokir eq false) }
        .orderBy(Barang.id, SortOrder.ASC)
        .toList()
    val ids = baris.map { it[Barang.id].value }
    val foto = if (ids.isEmpty()) emptyMap() else FotoBarang.selectAll()
        .where { FotoBarang.barang inList ids }
        .orderBy(FotoBarang.urutan, SortOrder.ASC)
        .groupBy({ it[FotoBarang.barang].value }, { urlFoto(it[FotoBarang.path])!! })
    val hariIni = LocalDate.now(ZONA_WIB)
    val dipakai = if (ids.isEmpty()) emptySet() else Pesanan.select(Pesanan.barang)
        .where { (Pesanan.barang inList ids) and (Pesanan.status inList STATUS_MEMBLOKIR) and (Pesanan.mulai lessEq hariIni) and (Pesanan.selesai greaterEq hariIni) }
        .map { it[Pesanan.barang].value }.toSet()
    // Hanya ulasan dari penyewa; ulasan pemilik tentang penyewa tidak dihitung.
    val bintang = if (ids.isEmpty()) emptyMap() else Ulasan.join(Pesanan, JoinType.INNER, Ulasan.pesanan, Pesanan.id)
        .select(Pesanan.barang, Pesanan.penyewa, Ulasan.dari, Ulasan.bintang)
        .where { Pesanan.barang inList ids }
        .filter { it[Ulasan.dari] == it[Pesanan.penyewa] }
        .groupBy({ it[Pesanan.barang].value }, { it[Ulasan.bintang].toInt() })
    return baris.map {
        val id = it[Barang.id].value
        BarangDto(
            id = id,
            nama = it[Barang.nama],
            kategori = it[Kategori.nama],
            foto = foto[id].orEmpty(),
            hargaPerHari = it[Barang.hargaPerHari],
            deposit = it[Barang.deposit],
            kelengkapan = it[Barang.kelengkapan],
            kondisi = it[Barang.kondisi],
            lokasi = it[Barang.lokasi],
            lat = it[Barang.lat],
            lon = it[Barang.lon],
            pemilik = ringkas(it),
            tersedia = it[Barang.tersedia],
            ditutup = it[Barang.ditutup],
            dipakaiHariIni = id in dipakai,
            rating = bintang[id]?.average(),
            jumlahUlasan = bintang[id]?.size ?: 0,
        )
    }
}

/** [semua] = true untuk barang yang sudah terkait pesanan atau chat, yang tetap perlu tampil walau disembunyikan. */
fun barangAtau404(id: Int, semua: Boolean = false): BarangDto = transaction { daftarBarang(Barang.id eq id, semua).firstOrNull() }
    ?: throw Gagal(HttpStatusCode.NotFound, "Barang tidak ditemukan")

/** Pastikan pengguna sudah lolos verifikasi identitas sebelum bertransaksi. */
fun pastikanTerverifikasi(penggunaId: Int) {
    val status = transaction {
        Pengguna.select(Pengguna.statusVerifikasi).where { Pengguna.id eq penggunaId }.firstOrNull()?.get(Pengguna.statusVerifikasi)
    }
    if (status != "terverifikasi") throw Gagal(HttpStatusCode.Forbidden, "Verifikasi identitas dulu sebelum bertransaksi")
}

/** Id barang dari alamat, setelah dipastikan miliknya pengguna yang masuk. */
private fun ApplicationCall.barangSayaId(): Int {
    val saya = penggunaId()
    val id = parameters["id"]?.toIntOrNull() ?: throw Gagal(HttpStatusCode.NotFound, "Barang tidak ditemukan")
    if (barangAtau404(id, semua = true).pemilik.id != saya) throw Gagal(HttpStatusCode.Forbidden, "Hanya pemilik yang bisa mengubah barang ini")
    return id
}

fun Route.rutBarang(penyimpanan: Penyimpanan) {
    get("/kategori") {
        call.respond(transaction { Kategori.selectAll().orderBy(Kategori.urutan to SortOrder.ASC, Kategori.id to SortOrder.ASC).map { it[Kategori.nama] } })
    }

    get("/barang") {
        val q = call.request.queryParameters["q"]?.trim().orEmpty()
        val kategori = call.request.queryParameters["kategori"]?.trim().orEmpty()
        val hargaMaks = call.request.queryParameters["hargaMaks"]?.toLongOrNull()
        val hasil = transaction {
            var f: Op<Boolean> = Op.TRUE
            if (q.isNotEmpty()) f = f and (Barang.nama.lowerCase() like "%${q.lowercase().replace("%", "\\%").replace("_", "\\_")}%")
            if (kategori.isNotEmpty()) f = f and (Kategori.nama eq kategori)
            if (hargaMaks != null) f = f and (Barang.hargaPerHari lessEq hargaMaks)
            daftarBarang(f)
        }
        call.respond(hasil)
    }

    get("/barang/{id}") {
        val id = call.parameters["id"]?.toIntOrNull() ?: throw Gagal(HttpStatusCode.NotFound, "Barang tidak ditemukan")
        call.respond(barangAtau404(id))
    }

    get("/barang/{id}/tanggal-terpakai") {
        val id = call.parameters["id"]?.toIntOrNull() ?: throw Gagal(HttpStatusCode.NotFound, "Barang tidak ditemukan")
        val hariIni = LocalDate.now()
        val tanggal = transaction {
            Pesanan.select(Pesanan.mulai, Pesanan.selesai)
                .where { (Pesanan.barang eq id) and (Pesanan.status inList STATUS_MEMBLOKIR) and (Pesanan.selesai greaterEq hariIni) }
                .flatMap { r -> generateSequence(r[Pesanan.mulai]) { it.plusDays(1) }.takeWhile { !it.isAfter(r[Pesanan.selesai]) }.toList() }
                .distinct().sorted().map { it.toString() }
        }
        call.respond(tanggal)
    }

    get("/barang/{id}/ulasan") {
        val id = call.parameters["id"]?.toIntOrNull() ?: throw Gagal(HttpStatusCode.NotFound, "Barang tidak ditemukan")
        call.respond(transaction { ulasanPenyewa(Barang.id eq id) })
    }

    get("/pemilik/{id}") {
        val id = call.parameters["id"]?.toIntOrNull() ?: throw Gagal(HttpStatusCode.NotFound, "Pemilik tidak ditemukan")
        val profil = transaction {
            val p = Pengguna.selectAll().where { Pengguna.id eq id }.firstOrNull() ?: throw Gagal(HttpStatusCode.NotFound, "Pemilik tidak ditemukan")
            val ulasan = ulasanPenyewa(Barang.pemilik eq id)
            ProfilPemilikDto(
                ringkas(p), daftarBarang(Barang.pemilik eq id),
                rating = ulasan.takeIf { it.isNotEmpty() }?.map { it.bintang }?.average(),
                ulasan = ulasan,
            )
        }
        call.respond(profil)
    }

    authenticate("app") {
        /** Semua barang milik akun ini, termasuk yang disembunyikan. */
        get("/barang-saya") {
            val id = call.penggunaId()
            call.respond(transaction { daftarBarang(Barang.pemilik eq id, semua = true) })
        }

        patch("/barang/{id}") {
            val id = call.barangSayaId()
            ubahBarang(id, call.receive<UbahBarang>())
            call.respond(barangAtau404(id, semua = true))
        }

        /** Tambah foto barang (foto0, foto1, …), maksimal [BATAS_JUMLAH_FILE] foto per barang. */
        post("/barang/{id}/foto") {
            val id = call.barangSayaId()
            val masuk = call.terimaMultipart().fotoBerurutan()
            if (masuk.isEmpty()) throw Gagal(HttpStatusCode.BadRequest, "Pilih foto dulu")
            val urutanLama = transaction { FotoBarang.select(FotoBarang.urutan).where { FotoBarang.barang eq id }.map { it[FotoBarang.urutan] } }
            if (urutanLama.size + masuk.size > BATAS_JUMLAH_FILE) throw Gagal(HttpStatusCode.BadRequest, "Maksimal $BATAS_JUMLAH_FILE foto per barang")
            val path = masuk.map { penyimpanan.simpan(it, privat = false) }
            val awal = (urutanLama.maxOrNull() ?: -1) + 1
            transaction { path.forEachIndexed { i, p -> FotoBarang.insert { it[barang] = id; it[FotoBarang.path] = p; it[urutan] = awal + i } } }
            call.respond(barangAtau404(id, semua = true))
        }

        /** Hapus satu foto, misalnya ?foto=/foto/publik/x.jpg. Foto terakhir tidak bisa dihapus. */
        delete("/barang/{id}/foto") {
            val id = call.barangSayaId()
            val path = call.request.queryParameters["foto"].orEmpty().removePrefix("/foto/")
            transaction {
                val milik = FotoBarang.select(FotoBarang.path).where { FotoBarang.barang eq id }.map { it[FotoBarang.path] }
                if (path !in milik) throw Gagal(HttpStatusCode.NotFound, "Foto tidak ditemukan")
                if (milik.size == 1) throw Gagal(HttpStatusCode.Conflict, "Barang harus punya minimal satu foto")
                FotoBarang.deleteWhere { (FotoBarang.barang eq id) and (FotoBarang.path eq path) }
            }
            penyimpanan.hapus(path)
            call.respond(barangAtau404(id, semua = true))
        }

        post("/barang") {
            val id = call.penggunaId()
            pastikanTerverifikasi(id)
            val m = call.terimaMultipart()
            val nama = m.teksWajib("nama").trim()
            val kategori = m.teksWajib("kategori").trim()
            val harga = m.teksWajib("hargaPerHari").toLongOrNull()?.takeIf { it > 0 } ?: throw Gagal(HttpStatusCode.BadRequest, "Harga per hari tidak valid")
            val deposit = m.teks["deposit"]?.toLongOrNull()?.takeIf { it >= 0 } ?: 0
            // Kecamatan dipilih pemilik di aplikasi dari GET /lokasi. Kosong = lokasi bawaan.
            val lokasi = m.teks["lokasi"]?.takeIf { it.isNotBlank() }
                ?.let { kecamatan(it) ?: throw Gagal(HttpStatusCode.BadRequest, "Pilih kecamatan dari daftar") }
                ?: kecamatan(LOKASI_BAWAAN)!!
            val kondisi = m.teks["kondisi"]?.trim()?.takeIf { it.isNotEmpty() }?.let { k ->
                KONDISI_BARANG.firstOrNull { it.equals(k, ignoreCase = true) } ?: throw Gagal(HttpStatusCode.BadRequest, "Kondisi barang tidak dikenal")
            } ?: "Baik"
            val fotoMasuk = m.fotoBerurutan()
            if (fotoMasuk.isEmpty()) throw Gagal(HttpStatusCode.BadRequest, "Tambahkan minimal satu foto barang")
            val path = fotoMasuk.map { penyimpanan.simpan(it, privat = false) }
            val barangId = transaction {
                val kategoriId = Kategori.select(Kategori.id).where { Kategori.nama eq kategori }.firstOrNull()?.get(Kategori.id)
                    ?: Kategori.insertAndGetId { it[Kategori.nama] = kategori; it[urutan] = 99 }
                val baru = Barang.insertAndGetId {
                    it[pemilik] = id
                    it[Barang.kategori] = kategoriId
                    it[Barang.nama] = nama
                    it[hargaPerHari] = harga
                    it[Barang.deposit] = deposit
                    it[kelengkapan] = m.teks["kelengkapan"].orEmpty().trim()
                    it[Barang.kondisi] = kondisi
                    it[Barang.lokasi] = lokasi.nama
                    it[lat] = lokasi.lat
                    it[lon] = lokasi.lon
                }.value
                path.forEachIndexed { i, p -> FotoBarang.insert { it[barang] = baru; it[FotoBarang.path] = p; it[urutan] = i } }
                baru
            }
            call.respond(HttpStatusCode.Created, barangAtau404(barangId))
        }
    }
}

/** Ulasan dari penyewa untuk barang yang cocok dengan [filter], terbaru dulu. Harus dipanggil di dalam transaksi. */
private fun ulasanPenyewa(filter: Op<Boolean>): List<UlasanDto> = Ulasan
    .join(Pesanan, JoinType.INNER, Ulasan.pesanan, Pesanan.id)
    .join(Barang, JoinType.INNER, Pesanan.barang, Barang.id)
    .join(Pengguna, JoinType.INNER, Ulasan.dari, Pengguna.id)
    .selectAll().where { filter }
    .orderBy(Ulasan.id, SortOrder.DESC)
    .filter { it[Ulasan.dari] == it[Pesanan.penyewa] }
    .map {
        UlasanDto(
            dari = it[Pengguna.nama],
            bintang = it[Ulasan.bintang].toInt(),
            isi = it[Ulasan.isi],
            tanggal = it[Ulasan.dibuat].atZoneSameInstant(ZONA_WIB).toLocalDate().toString(),
            barang = it[Barang.nama],
        )
    }

private fun ubahBarang(id: Int, u: UbahBarang) {
    fun salah(pesan: String): Nothing = throw Gagal(HttpStatusCode.BadRequest, pesan)
    val namaBaru = u.nama?.trim()
    if (namaBaru != null && namaBaru.isEmpty()) salah("Nama barang tidak boleh kosong")
    if (u.hargaPerHari != null && u.hargaPerHari <= 0) salah("Harga per hari tidak valid")
    if (u.deposit != null && u.deposit < 0) salah("Deposit tidak valid")
    if (u.kondisi != null && u.kondisi !in KONDISI_BARANG) salah("Kondisi barang tidak dikenal")
    val kecamatanBaru = u.lokasi?.let { kecamatan(it) ?: salah("Pilih kecamatan dari daftar") }
    if (u == UbahBarang()) return
    // Harga dan deposit pesanan yang sudah ada tidak ikut berubah: nilainya disalin ke pesanan saat dibuat.
    transaction {
        Barang.update({ Barang.id eq id }) {
            if (namaBaru != null) it[nama] = namaBaru
            if (u.hargaPerHari != null) it[hargaPerHari] = u.hargaPerHari
            if (u.deposit != null) it[deposit] = u.deposit
            if (u.kelengkapan != null) it[kelengkapan] = u.kelengkapan.trim()
            if (u.kondisi != null) it[kondisi] = u.kondisi
            if (kecamatanBaru != null) { it[lokasi] = kecamatanBaru.nama; it[lat] = kecamatanBaru.lat; it[lon] = kecamatanBaru.lon }
            if (u.tersedia != null) it[tersedia] = u.tersedia
        }
    }
}
