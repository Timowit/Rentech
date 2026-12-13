package com.rentech.server

import com.rentech.server.barang.BarangDto
import com.rentech.server.barang.UlasanDto
import com.rentech.server.foto.JPEG_KECIL
import com.rentech.server.foto.Penyimpanan
import com.rentech.server.notifikasi.NotifikasiLayanan
import com.rentech.server.pesanan.JenisPencairan
import com.rentech.server.pesanan.PencairanLayanan
import com.rentech.server.pesanan.PesananDto
import com.rentech.server.pesanan.PesananLayanan
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.delete
import io.ktor.client.request.forms.formData
import io.ktor.client.request.forms.submitFormWithBinaryData
import io.ktor.client.request.get
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import java.nio.file.Files
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** Pencairan dana, pembatalan oleh admin, pengingat, foto, dan rating barang. */
class PencairanTest {
    private val notifikasi = NotifikasiLayanan()
    private val pencairan = PencairanLayanan(notifikasi)
    private fun layanan(hariIni: String = "2026-11-01") =
        PesananLayanan(Penyimpanan(Files.createTempDirectory("uji")), notifikasi) { LocalDate.parse(hariIni) }

    private data class Siap(val pemilik: String, val penyewa: String, val barang: Int, val admin: Int)

    private suspend fun HttpClient.siapkan(): Siap {
        akunBaru("admin@uji.test"); aturPengguna("admin@uji.test", "admin", true)
        return Siap(
            akunTerverifikasi("p@uji.test"), akunTerverifikasi("s@uji.test"),
            buatBarang("p@uji.test", "Kamera", 100_000, 500_000), idPengguna("admin@uji.test"),
        )
    }

    private suspend fun HttpClient.sudahDibayar(s: Siap): PesananDto {
        val p = postJson("/pesanan", s.penyewa, pesananBaru(s.barang, "2026-12-12", "2026-12-15", "transfer")).body<PesananDto>()
        submitFormWithBinaryData("/pesanan/${p.id}/bukti", formData {
            append("bukti", JPEG_KECIL, Headers.build { append(HttpHeaders.ContentDisposition, "filename=b.jpg") })
        }) { bearerAuth(s.penyewa) }
        layanan().periksaBukti(p.id, s.admin, sesuai = true, alasan = null)
        return p
    }

    @Test
    fun `uang sewa lalu deposit masuk antrean dan hanya dicatat sekali`() = ujiAplikasi { klien ->
        val s = klien.siapkan()
        val p = klien.sudahDibayar(s)
        assertTrue(pencairan.antrean().isEmpty())
        klien.postJson("/pesanan/${p.id}/terima", s.pemilik, emptyMap())
        klien.postJson("/pesanan/${p.id}/diterima", s.penyewa, emptyMap())

        val sewa = pencairan.antrean().single()
        assertEquals(JenisPencairan.sewa, sewa.jenis)
        assertEquals(300_000, sewa.jumlah)
        assertFailsWith<Gagal> { pencairan.catat(p.id, "sewa", s.admin) } // rekening belum diisi
        aturPengguna("p@uji.test", "bank", "BCA"); aturPengguna("p@uji.test", "no_rekening", "1234567890"); aturPengguna("p@uji.test", "nama_rekening", "P")
        pencairan.catat(p.id, "sewa", s.admin)
        assertFailsWith<Gagal> { pencairan.catat(p.id, "sewa", s.admin) }
        assertTrue(pencairan.antrean().isEmpty())

        klien.submitFormWithBinaryData("/pesanan/${p.id}/kembali", formData { append("kondisi", "baik") }) { bearerAuth(s.pemilik) }
        val deposit = pencairan.antrean().single()
        assertEquals(JenisPencairan.deposit, deposit.jenis)
        assertEquals(idPengguna("s@uji.test"), deposit.penggunaId)
        assertEquals(500_000, deposit.jumlah)
    }

    @Test
    fun `admin membatalkan pesanan yang sudah dibayar lalu dana dikembalikan penuh`() = ujiAplikasi { klien ->
        val s = klien.siapkan()
        val p = klien.sudahDibayar(s)
        assertFailsWith<Gagal> { layanan().batalkanOlehAdmin(p.id, s.admin, " ") }
        assertFailsWith<Gagal> { layanan().batalkanOlehAdmin(p.id, idPengguna("s@uji.test"), "bukan admin") }
        layanan().batalkanOlehAdmin(p.id, s.admin, "Barang rusak")
        val refund = pencairan.antrean().single()
        assertEquals(JenisPencairan.refund, refund.jenis)
        assertEquals(p.total, refund.jumlah)
        assertFailsWith<Gagal> { layanan().batalkanOlehAdmin(p.id, s.admin, "lagi") }
    }

    @Test
    fun `pengingat dikirim sekali sehari sebelum pengembalian`() = ujiAplikasi { klien ->
        val s = klien.siapkan()
        val p = klien.postJson("/pesanan", s.penyewa, pesananBaru(s.barang, "2026-12-12", "2026-12-15")).body<PesananDto>()
        klien.postJson("/pesanan/${p.id}/terima", s.pemilik, emptyMap())
        klien.postJson("/pesanan/${p.id}/diterima", s.penyewa, emptyMap())
        fun jumlah() = nilaiDb("select count(*) from notifikasi where jenis = 'pengingat'")
        layanan("2026-12-13").ingatkanPengembalian()
        assertEquals("0", jumlah())
        layanan("2026-12-14").ingatkanPengembalian()
        layanan("2026-12-15").ingatkanPengembalian()
        assertEquals("1", jumlah())
    }

    @Test
    fun `foto barang ditambah dan dihapus tapi tidak boleh habis`() = ujiAplikasi { klien ->
        val s = klien.siapkan()
        suspend fun unggah(token: String, n: Int) = klien.submitFormWithBinaryData("/barang/${s.barang}/foto", formData {
            repeat(n) { append("foto$it", JPEG_KECIL, Headers.build { append(HttpHeaders.ContentDisposition, "filename=$it.jpg") }) }
        }) { bearerAuth(token) }
        suspend fun hapus(foto: String) = klien.delete("/barang/${s.barang}/foto") { bearerAuth(s.pemilik); url.parameters.append("foto", foto) }

        assertEquals(HttpStatusCode.Forbidden, unggah(s.penyewa, 1).status)
        val foto = unggah(s.pemilik, 2).body<BarangDto>().foto
        assertEquals(2, foto.size)
        assertEquals(HttpStatusCode.BadRequest, unggah(s.pemilik, 5).status)
        assertEquals(listOf(foto[1]), hapus(foto[0]).body<BarangDto>().foto)
        assertEquals(HttpStatusCode.NotFound, klien.get(foto[0]).status)
        assertEquals(HttpStatusCode.Conflict, hapus(foto[1]).status)
        assertEquals(HttpStatusCode.NotFound, hapus("/foto/privat/x.jpg").status)
    }

    @Test
    fun `rating barang hanya dari penyewa`() = ujiAplikasi { klien ->
        val s = klien.siapkan()
        val p = klien.postJson("/pesanan", s.penyewa, pesananBaru(s.barang, "2026-12-12", "2026-12-15")).body<PesananDto>()
        klien.postJson("/pesanan/${p.id}/terima", s.pemilik, emptyMap())
        klien.postJson("/pesanan/${p.id}/diterima", s.penyewa, emptyMap())
        klien.submitFormWithBinaryData("/pesanan/${p.id}/kembali", formData { append("kondisi", "baik") }) { bearerAuth(s.pemilik) }
        klien.postJson("/pesanan/${p.id}/ulasan", s.penyewa, mapOf("bintang" to 4, "isi" to "Bagus"))
        klien.postJson("/pesanan/${p.id}/ulasan", s.pemilik, mapOf("bintang" to 1, "isi" to "Telat"))
        val b = klien.get("/barang/${s.barang}").body<BarangDto>()
        assertEquals(4.0, b.rating)
        assertEquals(1, b.jumlahUlasan)
        assertEquals(listOf("Bagus"), klien.get("/barang/${s.barang}/ulasan").body<List<UlasanDto>>().map { it.isi })
    }

    @Test
    fun `barang yang ditutup admin hilang dan tidak bisa dibuka pemilik`() = ujiAplikasi { klien ->
        val s = klien.siapkan()
        com.rentech.server.admin.aturTutup(s.barang, s.admin, tutup = true, notifikasi)
        assertEquals(HttpStatusCode.NotFound, klien.get("/barang/${s.barang}").status)
        assertEquals(HttpStatusCode.NotFound, klien.postJson("/pesanan", s.penyewa, pesananBaru(s.barang, "2026-12-12", "2026-12-15")).status)
        assertTrue(klien.get("/barang-saya") { bearerAuth(s.pemilik) }.body<List<BarangDto>>().single().ditutup)
    }
}
