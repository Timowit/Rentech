package com.rentech.server.pesanan

import com.rentech.server.Gagal
import com.rentech.server.UjiDb
import com.rentech.server.akunBaru
import com.rentech.server.akunTerverifikasi
import com.rentech.server.aturPengguna
import com.rentech.server.buatBarang
import com.rentech.server.foto.JPEG_KECIL
import com.rentech.server.foto.Penyimpanan
import com.rentech.server.idPengguna
import com.rentech.server.nilaiDb
import com.rentech.server.notifikasi.NotifikasiLayanan
import com.rentech.server.pesananBaru
import com.rentech.server.postJson
import com.rentech.server.ujiAplikasi
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.forms.formData
import io.ktor.client.request.forms.submitFormWithBinaryData
import io.ktor.client.statement.HttpResponse
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class PengembalianTest {
    private val k = UjiDb.konfigurasi()
    private val layanan = PesananLayanan(Penyimpanan(k.fotoDir), NotifikasiLayanan())

    /** Pesanan tunai yang sudah diterima pemilik dan dikonfirmasi diterima penyewa. Mengembalikan (pemilik, penyewa, id). */
    private suspend fun HttpClient.sewaBerjalan(): Triple<String, String, Int> {
        val pemilik = akunTerverifikasi("p@uji.test")
        val penyewa = akunTerverifikasi("s@uji.test")
        val barang = buatBarang("p@uji.test", "Kamera mirrorless full-frame", 350_000, 2_000_000)
        val p = postJson("/pesanan", penyewa, pesananBaru(barang, "2026-12-12", "2026-12-15")).body<PesananDto>()
        postJson("/pesanan/${p.id}/terima", pemilik, emptyMap())
        val r = submitFormWithBinaryData("/pesanan/${p.id}/diterima", formData {
            append("foto0", JPEG_KECIL, Headers.build { append(HttpHeaders.ContentDisposition, "filename=a.jpg") })
        }) { bearerAuth(penyewa) }
        assertEquals(HttpStatusCode.OK, r.status)
        return Triple(pemilik, penyewa, p.id)
    }

    private suspend fun HttpClient.kembalikan(
        token: String, id: Int, kondisi: String, catatan: String? = null, potongan: Long? = null, foto: Int = 0,
    ): HttpResponse = submitFormWithBinaryData("/pesanan/$id/kembali", formData {
        append("kondisi", kondisi)
        catatan?.let { append("catatan", it) }
        potongan?.let { append("potongan", it.toString()) }
        repeat(foto) { i -> append("foto$i", JPEG_KECIL, Headers.build { append(HttpHeaders.ContentDisposition, "filename=k$i.jpg") }) }
    }) { bearerAuth(token) }

    @Test
    fun `foto saat diterima disimpan privat`() = ujiAplikasi(k) { klien ->
        klien.sewaBerjalan()
        assertEquals("berjalan", nilaiDb("select status from pesanan"))
        assertTrue(nilaiDb("select foto_serah[1] from pesanan")!!.startsWith("privat/"))
        assertEquals("ditahan", nilaiDb("select status_deposit from pesanan"))
    }

    @Test
    fun `barang kembali baik, sewa selesai dan deposit dikembalikan`() = ujiAplikasi(k) { klien ->
        val (pemilik, _, id) = klien.sewaBerjalan()
        val p = klien.kembalikan(pemilik, id, "baik").body<PesananDto>()
        assertEquals("selesai", p.status)
        assertEquals("dikembalikan", p.statusDeposit)
        assertEquals(
            "Pemilik mengembalikan deposit Rp2.000.000 secara tunai.",
            nilaiDb("select isi from notifikasi where judul = 'Sewa selesai, deposit dikembalikan'"),
        )
    }

    @Test
    fun `hanya pemilik yang bisa mengonfirmasi pengembalian`() = ujiAplikasi(k) { klien ->
        val (_, penyewa, id) = klien.sewaBerjalan()
        assertEquals(HttpStatusCode.Forbidden, klien.kembalikan(penyewa, id, "baik").status)
        assertEquals("berjalan", nilaiDb("select status from pesanan"))
    }

    @Test
    fun `pengembalian sebelum barang diterima ditolak`() = ujiAplikasi(k) { klien ->
        val pemilik = klien.akunTerverifikasi("p@uji.test")
        val penyewa = klien.akunTerverifikasi("s@uji.test")
        val barang = buatBarang("p@uji.test", "Kamera", 350_000, 2_000_000)
        val p = klien.postJson("/pesanan", penyewa, pesananBaru(barang, "2026-12-12", "2026-12-15")).body<PesananDto>()
        klien.postJson("/pesanan/${p.id}/terima", pemilik, emptyMap())
        assertEquals(HttpStatusCode.Conflict, klien.kembalikan(pemilik, p.id, "baik").status)
    }

    @Test
    fun `laporan kerusakan butuh catatan, foto, dan potongan yang wajar`() = ujiAplikasi(k) { klien ->
        val (pemilik, _, id) = klien.sewaBerjalan()
        assertEquals(HttpStatusCode.BadRequest, klien.kembalikan(pemilik, id, "rusak", potongan = 500_000, foto = 1).status)
        assertEquals(HttpStatusCode.BadRequest, klien.kembalikan(pemilik, id, "rusak", "Lensa tergores", 500_000, foto = 0).status)
        assertEquals(HttpStatusCode.BadRequest, klien.kembalikan(pemilik, id, "rusak", "Lensa tergores", 2_000_001, foto = 1).status)
        assertEquals(HttpStatusCode.BadRequest, klien.kembalikan(pemilik, id, "hilang").status)
        assertEquals("berjalan", nilaiDb("select status from pesanan"))
    }

    @Test
    fun `kerusakan jadi sengketa lalu admin memotong deposit`() = ujiAplikasi(k) { klien ->
        val (pemilik, _, id) = klien.sewaBerjalan()
        val p = klien.kembalikan(pemilik, id, "rusak", "Lensa tergores", 500_000, foto = 2).body<PesananDto>()
        assertEquals("sengketa", p.status)
        assertEquals(500_000, p.potonganDeposit)
        assertEquals("Lensa tergores", p.laporanKerusakan)
        assertEquals("2", nilaiDb("select cardinality(foto_kembali) from pesanan"))
        assertEquals("1", nilaiDb("select count(*) from notifikasi where judul = 'Pemilik melaporkan kerusakan'"))
        assertEquals(listOf(id), layanan.antreanKerusakan().map { it.pesanan.id })

        klien.akunBaru("admin@uji.test"); aturPengguna("admin@uji.test", "admin", true)
        layanan.putuskanKerusakan(id, idPengguna("admin@uji.test"), 300_000)
        assertEquals("selesai", nilaiDb("select status from pesanan"))
        assertEquals("dipotong", nilaiDb("select status_deposit from pesanan"))
        assertEquals("300000", nilaiDb("select potongan_deposit from pesanan"))
        assertEquals("2", nilaiDb("select count(*) from notifikasi where judul = 'Laporan kerusakan sudah diputuskan'"))
        assertTrue(layanan.antreanKerusakan().isEmpty())
    }

    @Test
    fun `admin menolak laporan, deposit kembali utuh`() = ujiAplikasi(k) { klien ->
        val (pemilik, _, id) = klien.sewaBerjalan()
        klien.kembalikan(pemilik, id, "rusak", "Lensa tergores", 500_000, foto = 1)
        klien.akunBaru("admin@uji.test"); aturPengguna("admin@uji.test", "admin", true)
        layanan.putuskanKerusakan(id, idPengguna("admin@uji.test"), 0)
        assertEquals("dikembalikan", nilaiDb("select status_deposit from pesanan"))
        assertEquals("0", nilaiDb("select potongan_deposit from pesanan"))
    }

    @Test
    fun `keputusan kerusakan hanya oleh admin dan dalam batas deposit`() = ujiAplikasi(k) { klien ->
        val (pemilik, _, id) = klien.sewaBerjalan()
        klien.kembalikan(pemilik, id, "rusak", "Lensa tergores", 500_000, foto = 1)
        assertEquals(HttpStatusCode.Forbidden, assertFailsWith<Gagal> { layanan.putuskanKerusakan(id, idPengguna("p@uji.test"), 0) }.status)
        klien.akunBaru("admin@uji.test"); aturPengguna("admin@uji.test", "admin", true)
        assertEquals(
            HttpStatusCode.BadRequest,
            assertFailsWith<Gagal> { layanan.putuskanKerusakan(id, idPengguna("admin@uji.test"), 2_000_001) }.status,
        )
        assertEquals("sengketa", nilaiDb("select status from pesanan"))
    }
}
