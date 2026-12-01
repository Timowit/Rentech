package com.rentech.server.pesanan

import com.rentech.server.UjiDb
import com.rentech.server.akunBaru
import com.rentech.server.akunTerverifikasi
import com.rentech.server.aturPengguna
import com.rentech.server.buatBarang
import com.rentech.server.foto.JPEG_KECIL
import com.rentech.server.foto.Penyimpanan
import com.rentech.server.idPengguna
import com.rentech.server.notifikasi.NotifikasiLayanan
import com.rentech.server.pesananBaru
import com.rentech.server.postJson
import com.rentech.server.ujiAplikasi
import io.ktor.client.call.body
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.forms.formData
import io.ktor.client.request.forms.submitFormWithBinaryData
import io.ktor.client.request.get
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import kotlin.test.Test
import kotlin.test.assertEquals

class PendapatanTest {
    private val k = UjiDb.konfigurasi()
    private val layanan = PesananLayanan(Penyimpanan(k.fotoDir), NotifikasiLayanan())

    @Test
    fun `pendapatan menghitung sewa yang dibayar, bukan biaya layanan atau deposit`() = ujiAplikasi(k) { klien ->
        val pemilik = klien.akunTerverifikasi("p@uji.test")
        val penyewa = klien.akunTerverifikasi("s@uji.test")
        klien.akunBaru("admin@uji.test"); aturPengguna("admin@uji.test", "admin", true)
        val kamera = buatBarang("p@uji.test", "Kamera", 350_000, 2_000_000)
        val drone = buatBarang("p@uji.test", "Drone", 200_000, 3_000_000)
        val lensa = buatBarang("p@uji.test", "Lensa", 100_000, 0)

        // Tunai, sudah diserahkan: 3 hari × 350.000 = 1.050.000 diterima.
        val a = klien.postJson("/pesanan", penyewa, pesananBaru(kamera, "2026-12-12", "2026-12-15")).body<PesananDto>()
        klien.postJson("/pesanan/${a.id}/terima", pemilik, emptyMap())
        klien.postJson("/pesanan/${a.id}/diterima", penyewa, emptyMap())

        // Transfer diantar, dana ditahan, belum diserahkan: 2 × 200.000 + 25.000 antar = 425.000 ditahan.
        val b = klien.postJson("/pesanan", penyewa, pesananBaru(drone, "2026-12-20", "2026-12-22", metode = "transfer", diantar = true)).body<PesananDto>()
        klien.submitFormWithBinaryData("/pesanan/${b.id}/bukti", formData {
            append("bukti", JPEG_KECIL, Headers.build { append(HttpHeaders.ContentDisposition, "filename=b.jpg") })
        }) { bearerAuth(penyewa) }
        layanan.periksaBukti(b.id, idPengguna("admin@uji.test"), sesuai = true, alasan = null)
        klien.postJson("/pesanan/${b.id}/terima", pemilik, emptyMap())

        // Masih menunggu pemilik: tidak dihitung.
        klien.postJson("/pesanan", penyewa, pesananBaru(lensa, "2026-12-12", "2026-12-13"))

        val r = klien.get("/pendapatan") { bearerAuth(pemilik) }
        assertEquals(HttpStatusCode.OK, r.status)
        val d = r.body<PendapatanDto>()
        assertEquals(1_050_000, d.diterima)
        assertEquals(425_000, d.ditahan)
        assertEquals(listOf(b.id, a.id), d.rincian.map { it.pesananId })

        // Penyewa tidak punya barang: pendapatannya nol.
        assertEquals(0, klien.get("/pendapatan") { bearerAuth(penyewa) }.body<PendapatanDto>().diterima)
    }

    @Test
    fun `potongan deposit untuk kerusakan masuk pendapatan`() = ujiAplikasi(k) { klien ->
        val pemilik = klien.akunTerverifikasi("p@uji.test")
        val penyewa = klien.akunTerverifikasi("s@uji.test")
        klien.akunBaru("admin@uji.test"); aturPengguna("admin@uji.test", "admin", true)
        val kamera = buatBarang("p@uji.test", "Kamera", 350_000, 2_000_000)
        val a = klien.postJson("/pesanan", penyewa, pesananBaru(kamera, "2026-12-12", "2026-12-13")).body<PesananDto>()
        klien.postJson("/pesanan/${a.id}/terima", pemilik, emptyMap())
        klien.postJson("/pesanan/${a.id}/diterima", penyewa, emptyMap())
        layanan.terimaKembali(a.id, idPengguna("p@uji.test"), Pengembalian(false, "Lensa tergores", 300_000, listOf(JPEG_KECIL)))
        layanan.putuskanKerusakan(a.id, idPengguna("admin@uji.test"), 200_000)
        assertEquals(550_000, pendapatanPemilik(idPengguna("p@uji.test")).diterima)
    }
}
