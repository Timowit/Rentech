package com.rentech.server

import com.rentech.server.barang.BarangDto
import com.rentech.server.barang.ProfilPemilikDto
import com.rentech.server.foto.JPEG_KECIL
import com.rentech.server.pesanan.PesananDto
import com.rentech.server.sosial.PercakapanDto
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.forms.formData
import io.ktor.client.request.forms.submitFormWithBinaryData
import io.ktor.client.request.get
import io.ktor.client.request.patch
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Pembatalan, kelola barang, daftar chat, ulasan dua arah, dan notifikasi pemilik. */
class AlurLengkapTest {
    private data class Siap(val pemilik: String, val penyewa: String, val barang: Int)

    private suspend fun HttpClient.siapkan() = Siap(
        akunTerverifikasi("p@uji.test"), akunTerverifikasi("s@uji.test"), buatBarang("p@uji.test", "Kamera", 100_000, 500_000),
    )

    private suspend fun HttpClient.ubah(id: Int, token: String, isi: Map<String, Any?>) = patch("/barang/$id") {
        bearerAuth(token); contentType(ContentType.Application.Json); setBody(keJson(isi))
    }

    private suspend fun HttpClient.pesan(s: Siap, metode: String = "tunai") =
        postJson("/pesanan", s.penyewa, pesananBaru(s.barang, "2026-12-12", "2026-12-15", metode)).body<PesananDto>()

    private fun judulNotifikasi(email: String) = nilaiDb("select string_agg(judul, '|' order by id) from notifikasi where pengguna_id = ${idPengguna(email)}").orEmpty()

    @Test
    fun `tanggal yang sudah lewat ditolak`() = ujiAplikasi { klien ->
        val s = klien.siapkan()
        assertEquals(HttpStatusCode.BadRequest, klien.postJson("/pesanan", s.penyewa, pesananBaru(s.barang, "2026-10-30", "2026-11-03")).status)
        assertEquals(HttpStatusCode.Created, klien.postJson("/pesanan", s.penyewa, pesananBaru(s.barang, "2026-11-01", "2026-11-03")).status)
    }

    @Test
    fun `batal membuka tanggal lagi dan mengabari pemilik`() = ujiAplikasi { klien ->
        val s = klien.siapkan()
        val p = klien.pesan(s)
        assertEquals(HttpStatusCode.NotFound, klien.postJson("/pesanan/${p.id}/batal", s.pemilik, emptyMap()).status)
        assertEquals("dibatalkan", klien.postJson("/pesanan/${p.id}/batal", s.penyewa, emptyMap()).body<PesananDto>().status)
        assertEquals(HttpStatusCode.Conflict, klien.postJson("/pesanan/${p.id}/batal", s.penyewa, emptyMap()).status)
        assertEquals("Permintaan sewa baru|Penyewa membatalkan pesanan", judulNotifikasi("p@uji.test"))
        assertEquals("menunggu_pemilik", klien.pesan(s).status)
    }

    @Test
    fun `setelah bukti transfer dikirim tidak bisa dibatalkan sendiri`() = ujiAplikasi { klien ->
        val s = klien.siapkan()
        val p = klien.pesan(s, "transfer")
        klien.submitFormWithBinaryData("/pesanan/${p.id}/bukti", formData {
            append("bukti", JPEG_KECIL, Headers.build { append(HttpHeaders.ContentDisposition, "filename=b.jpg") })
        }) { bearerAuth(s.penyewa) }
        assertEquals(HttpStatusCode.Conflict, klien.postJson("/pesanan/${p.id}/batal", s.penyewa, emptyMap()).status)
    }

    @Test
    fun `barang berjalan tidak bisa dibatalkan`() = ujiAplikasi { klien ->
        val s = klien.siapkan()
        val p = klien.pesan(s)
        klien.postJson("/pesanan/${p.id}/terima", s.pemilik, emptyMap())
        klien.postJson("/pesanan/${p.id}/diterima", s.penyewa, emptyMap())
        assertEquals(HttpStatusCode.Conflict, klien.postJson("/pesanan/${p.id}/batal", s.penyewa, emptyMap()).status)
    }

    @Test
    fun `pemilik mengubah dan menyembunyikan barang`() = ujiAplikasi { klien ->
        val s = klien.siapkan()
        val p = klien.pesan(s)
        assertEquals(HttpStatusCode.Forbidden, klien.ubah(s.barang, s.penyewa, mapOf("hargaPerHari" to 1)).status)
        assertEquals(HttpStatusCode.BadRequest, klien.ubah(s.barang, s.pemilik, mapOf("hargaPerHari" to 0)).status)
        assertEquals(HttpStatusCode.BadRequest, klien.ubah(s.barang, s.pemilik, mapOf("lokasi" to "Kemang")).status)
        val baru = klien.ubah(s.barang, s.pemilik, mapOf("hargaPerHari" to 150_000, "lokasi" to "Medan Johor", "tersedia" to false)).body<BarangDto>()
        assertEquals(Triple(150_000L, "Medan Johor", false), Triple(baru.hargaPerHari, baru.lokasi, baru.tersedia))
        assertEquals("Kamera", baru.nama)

        assertTrue(klien.get("/barang").body<List<BarangDto>>().isEmpty())
        assertEquals(HttpStatusCode.NotFound, klien.postJson("/pesanan", s.penyewa, pesananBaru(s.barang, "2026-12-20", "2026-12-22")).status)
        assertEquals(1, klien.get("/barang-saya") { bearerAuth(s.pemilik) }.body<List<BarangDto>>().size)
        // Pesanan dan chat yang sudah ada tetap jalan, dengan biaya lama.
        assertEquals(p.total, klien.get("/pesanan/saya") { bearerAuth(s.penyewa) }.body<List<PesananDto>>().single().total)
        assertEquals(HttpStatusCode.Created, klien.postJson("/percakapan/${s.barang}", s.penyewa, mapOf("teks" to "Halo")).status)
    }

    @Test
    fun `pemilik melihat dan membalas chat walau belum ada pesanan`() = ujiAplikasi { klien ->
        val s = klien.siapkan()
        klien.postJson("/percakapan/${s.barang}", s.penyewa, mapOf("teks" to "Masih ada?"))
        klien.postJson("/percakapan/${s.barang}", s.penyewa, mapOf("teks" to "Halo?"))
        assertEquals("Pesan baru dari Uji", judulNotifikasi("p@uji.test"))
        val c = klien.get("/percakapan") { bearerAuth(s.pemilik) }.body<List<PercakapanDto>>().single()
        assertEquals(Triple("Halo?", 2, false), Triple(c.pesanTerakhir, c.belumDibaca, c.keluar))
        assertEquals(idPengguna("s@uji.test"), c.lawan.id)
        klien.get("/percakapan/${s.barang}?dengan=${c.lawan.id}") { bearerAuth(s.pemilik) }
        assertEquals(0, klien.get("/percakapan") { bearerAuth(s.pemilik) }.body<List<PercakapanDto>>().single().belumDibaca)
        assertTrue(klien.get("/percakapan") { bearerAuth(klien.akunTerverifikasi("x@uji.test")) }.body<List<PercakapanDto>>().isEmpty())
    }

    @Test
    fun `ulasan dua arah tampil di tempat yang benar`() = ujiAplikasi { klien ->
        val s = klien.siapkan()
        val p = klien.pesan(s)
        klien.postJson("/pesanan/${p.id}/terima", s.pemilik, emptyMap())
        klien.postJson("/pesanan/${p.id}/diterima", s.penyewa, emptyMap())
        assertEquals(HttpStatusCode.Conflict, klien.postJson("/pesanan/${p.id}/ulasan", s.pemilik, mapOf("bintang" to 4, "isi" to "")).status)
        klien.submitFormWithBinaryData("/pesanan/${p.id}/kembali", formData { append("kondisi", "baik") }) { bearerAuth(s.pemilik) }
        assertEquals(HttpStatusCode.Created, klien.postJson("/pesanan/${p.id}/ulasan", s.penyewa, mapOf("bintang" to 5, "isi" to "Mulus")).status)
        assertEquals(HttpStatusCode.Created, klien.postJson("/pesanan/${p.id}/ulasan", s.pemilik, mapOf("bintang" to 3, "isi" to "Agak telat")).status)
        assertEquals(HttpStatusCode.NotFound, klien.postJson("/pesanan/${p.id}/ulasan", klien.akunTerverifikasi("x@uji.test"), mapOf("bintang" to 1, "isi" to "")).status)

        val profil = klien.get("/pemilik/${idPengguna("p@uji.test")}").body<ProfilPemilikDto>()
        assertEquals(5.0, profil.rating)
        assertEquals(listOf("Mulus"), profil.ulasan.map { it.isi })
        val akhir = klien.get("/pesanan/masuk") { bearerAuth(s.pemilik) }.body<List<PesananDto>>().single()
        assertEquals(Triple(true, true, 3.0), Triple(akhir.diulasPenyewa, akhir.diulasPemilik, akhir.ratingPenyewa))
    }
}
