package com.rentech.server.admin

import com.rentech.server.UjiDb
import com.rentech.server.akunBaru
import com.rentech.server.akunTerverifikasi
import com.rentech.server.aturPengguna
import com.rentech.server.buatBarang
import com.rentech.server.foto.JPEG_KECIL
import com.rentech.server.kirimVerifikasi
import com.rentech.server.modul
import com.rentech.server.nilaiDb
import com.rentech.server.pesananBaru
import com.rentech.server.postJson
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.cookies.HttpCookies
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.cookie
import io.ktor.client.request.forms.formData
import io.ktor.client.request.forms.submitForm
import io.ktor.client.request.forms.submitFormWithBinaryData
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.parameters
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.int
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import com.rentech.server.jsonRentech
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

private const val ADMIN = "admin@uji.test"
private const val SANDI = "sandi-admin-uji"

/**
 * Dua klien: `api` untuk aplikasi (JSON + token), `browser` untuk dasbor (menyimpan cookie, tidak mengikuti redirect).
 */
private fun ujiDasbor(blok: suspend ApplicationTestBuilder.(api: HttpClient, browser: HttpClient) -> Unit) = testApplication {
    UjiDb.bersihkan()
    val k = UjiDb.konfigurasi()
    application { modul(k, UjiDb.ds, hariIni = { java.time.LocalDate.of(2026, 11, 1) }) }
    val api = createClient { install(ContentNegotiation) { json(jsonRentech) } }
    val browser = createClient {
        install(HttpCookies)
        followRedirects = false
    }
    api.akunBaru(ADMIN)
    aturPengguna(ADMIN, "admin", true)
    aturPengguna(ADMIN, "sandi_hash", com.rentech.server.akun.hashSandi(SANDI))
    blok(api, browser)
}

private suspend fun HttpClient.masuk(email: String = ADMIN, sandi: String = SANDI): HttpResponse =
    submitForm("/admin/masuk", parameters { append("email", email); append("sandi", sandi) })

private fun HttpResponse.lokasi() = headers[HttpHeaders.Location].orEmpty()

class AdminTest {

    @Test
    fun `tanpa sesi diarahkan ke halaman masuk`() = ujiDasbor { _, browser ->
        val r = browser.get("/admin/verifikasi")
        assertEquals(HttpStatusCode.Found, r.status)
        assertTrue(r.lokasi().startsWith("/admin/masuk"))
        assertEquals(HttpStatusCode.OK, browser.get("/admin/masuk").status)
    }

    @Test
    fun `pengguna biasa tidak bisa masuk dasbor`() = ujiDasbor { api, browser ->
        api.akunBaru("biasa@uji.test")
        val r = browser.masuk("biasa@uji.test", "rahasia123")
        assertEquals(HttpStatusCode.Unauthorized, r.status)
        assertTrue(r.headers.getAll(HttpHeaders.SetCookie).orEmpty().none { it.startsWith("rentech_admin=") && it.length > "rentech_admin=;".length })
        assertEquals(HttpStatusCode.Found, browser.get("/admin/verifikasi").status)
    }

    @Test
    fun `sandi salah ditolak`() = ujiDasbor { _, browser ->
        assertEquals(HttpStatusCode.Unauthorized, browser.masuk(sandi = "salah").status)
    }

    @Test
    fun `admin masuk dengan cookie httponly dan samesite strict`() = ujiDasbor { _, browser ->
        val r = browser.masuk()
        assertEquals(HttpStatusCode.Found, r.status)
        val cookie = r.headers.getAll(HttpHeaders.SetCookie).orEmpty().first { it.startsWith("rentech_admin=") }
        assertTrue(cookie.contains("HttpOnly", ignoreCase = true))
        assertTrue(cookie.contains("SameSite=Strict", ignoreCase = true))
        assertEquals(HttpStatusCode.OK, browser.get("/admin/verifikasi").status)
    }

    @Test
    fun `token aplikasi tidak berlaku sebagai cookie admin`() = ujiDasbor { api, browser ->
        val tokenApp = api.postJson("/akun/masuk", null, mapOf("email" to ADMIN, "sandi" to SANDI))
            .body<JsonObject>()["token"]!!.jsonPrimitive.content
        val r = browser.get("/admin/verifikasi") { cookie("rentech_admin", tokenApp) }
        assertEquals(HttpStatusCode.Found, r.status)
    }

    @Test
    fun `cookie lama tidak berlaku setelah status admin dicabut`() = ujiDasbor { _, browser ->
        browser.masuk()
        aturPengguna(ADMIN, "admin", false)
        assertEquals(HttpStatusCode.Found, browser.get("/admin/verifikasi").status)
    }

    @Test
    fun `foto privat hanya untuk admin dan path di luar privat 404`() = ujiDasbor { api, browser ->
        val token = api.akunBaru("a@uji.test")
        api.kirimVerifikasi(token, JPEG_KECIL, JPEG_KECIL)
        val path = nilaiDb("select foto_ktp from verifikasi")!!
        assertEquals(HttpStatusCode.Found, browser.get("/admin/foto/$path").status)
        assertEquals(HttpStatusCode.NotFound, api.get("/foto/$path").status)
        browser.masuk()
        assertEquals(HttpStatusCode.OK, browser.get("/admin/foto/$path").status)
        assertEquals(HttpStatusCode.NotFound, browser.get("/admin/foto/privat/../publik/x.jpg").status)
        assertEquals(HttpStatusCode.NotFound, browser.get("/admin/foto/publik/x.jpg").status)
    }

    @Test
    fun `antrean verifikasi menampilkan data dan foto berdampingan`() = ujiDasbor { api, browser ->
        val token = api.akunBaru("a@uji.test", nama = "Rani Uji")
        api.kirimVerifikasi(token, JPEG_KECIL, JPEG_KECIL, nik = "3171000000000009")
        browser.masuk()
        val html = browser.get("/admin/verifikasi").bodyAsText()
        assertTrue("Rani Uji" in html)
        assertTrue("3171000000000009" in html)
        assertTrue(html.contains("/admin/foto/" + nilaiDb("select foto_ktp from verifikasi")))
        assertTrue(html.contains("/admin/foto/" + nilaiDb("select foto_swafoto from verifikasi")))
    }

    @Test
    fun `tolak tanpa alasan gagal, dengan alasan berhasil`() = ujiDasbor { api, browser ->
        val token = api.akunBaru("a@uji.test")
        api.kirimVerifikasi(token, JPEG_KECIL, JPEG_KECIL)
        val id = nilaiDb("select id from verifikasi")!!
        browser.masuk()

        val gagal = browser.submitForm("/admin/verifikasi/$id/tolak", parameters { })
        assertEquals(HttpStatusCode.Found, gagal.status)
        assertTrue(gagal.lokasi().contains("galat="))
        assertEquals("diperiksa", nilaiDb("select status from verifikasi"))

        val ok = browser.submitForm("/admin/verifikasi/$id/tolak", parameters {
            append("alasan", "Foto KTP buram, nomor NIK tidak terbaca")
            append("lainnya", "Pantulan lampu di foto")
        })
        assertTrue(ok.lokasi().contains("info="))
        assertEquals("ditolak", nilaiDb("select status from verifikasi"))
        assertEquals("{\"Foto KTP buram, nomor NIK tidak terbaca\",\"Pantulan lampu di foto\"}", nilaiDb("select alasan from verifikasi"))
    }

    @Test
    fun `terima verifikasi`() = ujiDasbor { api, browser ->
        val token = api.akunBaru("a@uji.test")
        api.kirimVerifikasi(token, JPEG_KECIL, JPEG_KECIL)
        browser.masuk()
        browser.submitForm("/admin/verifikasi/${nilaiDb("select id from verifikasi")}/terima", parameters { })
        assertEquals("terverifikasi", nilaiDb("select status_verifikasi from pengguna where email = 'a@uji.test'"))
    }

    @Test
    fun `aksi tanpa sesi tidak mengubah apa pun`() = ujiDasbor { api, browser ->
        val token = api.akunBaru("a@uji.test")
        api.kirimVerifikasi(token, JPEG_KECIL, JPEG_KECIL)
        val r = browser.submitForm("/admin/verifikasi/${nilaiDb("select id from verifikasi")}/terima", parameters { })
        assertEquals(HttpStatusCode.Found, r.status)
        assertTrue(r.lokasi().startsWith("/admin/masuk"))
        assertEquals("diperiksa", nilaiDb("select status from verifikasi"))
    }

    @Test
    fun `bukti transfer tampil dengan total lalu bisa ditandai sesuai`() = ujiDasbor { api, browser ->
        api.akunTerverifikasi("p@uji.test")
        val penyewa = api.akunTerverifikasi("s@uji.test")
        val barang = buatBarang("p@uji.test", "Kamera mirrorless full-frame", 350_000, 2_000_000)
        val pesanan = api.postJson("/pesanan", penyewa, pesananBaru(barang, "2026-12-01", "2026-12-03", metode = "transfer"))
            .body<JsonObject>()["id"]!!.jsonPrimitive.int
        api.submitFormWithBinaryData("/pesanan/$pesanan/bukti", formData {
            append("bukti", JPEG_KECIL, Headers.build { append(HttpHeaders.ContentDisposition, "filename=bukti.jpg") })
        }) { bearerAuth(penyewa) }

        browser.masuk()
        val html = browser.get("/admin/bukti").bodyAsText()
        assertTrue("Kamera mirrorless full-frame" in html)
        val kode = nilaiDb("select kode_unik from pesanan")!!
        assertTrue(kode in html)
        assertTrue(html.contains("/admin/foto/" + nilaiDb("select bukti_transfer from pesanan")))

        browser.submitForm("/admin/bukti/$pesanan/sesuai", parameters { })
        assertEquals("ditahan", nilaiDb("select status_dana from pesanan"))
    }

    @Test
    fun `laporan kerusakan tampil dengan foto lalu deposit bisa dipotong`() = ujiDasbor { api, browser ->
        val pemilik = api.akunTerverifikasi("p@uji.test")
        val penyewa = api.akunTerverifikasi("s@uji.test")
        val barang = buatBarang("p@uji.test", "Kamera mirrorless full-frame", 350_000, 2_000_000)
        val pesanan = api.postJson("/pesanan", penyewa, pesananBaru(barang, "2026-12-01", "2026-12-03"))
            .body<JsonObject>()["id"]!!.jsonPrimitive.int
        api.postJson("/pesanan/$pesanan/terima", pemilik, emptyMap())
        api.postJson("/pesanan/$pesanan/diterima", penyewa, emptyMap())
        api.submitFormWithBinaryData("/pesanan/$pesanan/kembali", formData {
            append("kondisi", "rusak"); append("catatan", "Lensa tergores"); append("potongan", "400000")
            append("foto0", JPEG_KECIL, Headers.build { append(HttpHeaders.ContentDisposition, "filename=k.jpg") })
        }) { bearerAuth(pemilik) }

        browser.masuk()
        val html = browser.get("/admin/kerusakan").bodyAsText()
        assertTrue("Lensa tergores" in html)
        assertTrue(html.contains("/admin/foto/" + nilaiDb("select foto_kembali[1] from pesanan")))

        assertTrue(browser.submitForm("/admin/kerusakan/$pesanan/putuskan", parameters { append("potongan", "abc") }).lokasi().contains("galat="))
        browser.submitForm("/admin/kerusakan/$pesanan/putuskan", parameters { append("potongan", "400000") })
        assertEquals("dipotong", nilaiDb("select status_deposit from pesanan"))
    }

    @Test
    fun `daftar tunggu tampil di dasbor`() = ujiDasbor { api, browser ->
        api.postJson("/daftar-tunggu", null, mapOf("nama" to "Rina", "email" to "rina@uji.test", "kota" to "Medan", "peran" to "pemilik"))
        browser.masuk()
        val html = browser.get("/admin/daftar-tunggu").bodyAsText()
        assertTrue("rina@uji.test" in html)
        assertTrue("1 orang mendaftar" in html)
    }

    @Test
    fun `bukti tidak sesuai butuh alasan`() = ujiDasbor { api, browser ->
        api.akunTerverifikasi("p@uji.test")
        val penyewa = api.akunTerverifikasi("s@uji.test")
        val barang = buatBarang("p@uji.test", "Proyektor", 150_000, 500_000)
        val pesanan = api.postJson("/pesanan", penyewa, pesananBaru(barang, "2026-12-01", "2026-12-02", metode = "transfer"))
            .body<JsonObject>()["id"]!!.jsonPrimitive.int
        api.submitFormWithBinaryData("/pesanan/$pesanan/bukti", formData {
            append("bukti", JPEG_KECIL, Headers.build { append(HttpHeaders.ContentDisposition, "filename=bukti.jpg") })
        }) { bearerAuth(penyewa) }
        browser.masuk()

        assertTrue(browser.submitForm("/admin/bukti/$pesanan/tidak-sesuai", parameters { }).lokasi().contains("galat="))
        assertEquals("menunggu_cek", nilaiDb("select status_dana from pesanan"))
        browser.submitForm("/admin/bukti/$pesanan/tidak-sesuai", parameters { append("alasan", "Nominal kurang Rp1.000") })
        assertEquals("belum", nilaiDb("select status_dana from pesanan"))
    }

    @Test
    fun `balas hubungi tim dan pesan muncul di potongan polling`() = ujiDasbor { api, browser ->
        val token = api.akunBaru("a@uji.test", nama = "Rani Uji")
        val tiket = api.postJson("/bantuan", token, mapOf("topik" to "Deposit", "teks" to "Deposit saya belum kembali"))
            .body<JsonObject>()["id"]!!.jsonPrimitive.int
        browser.masuk()
        val daftar = browser.get("/admin/bantuan").bodyAsText()
        assertTrue("Rani Uji" in daftar && "Pengembalian deposit" in daftar)
        assertTrue("Deposit saya belum kembali" in browser.get("/admin/bantuan/$tiket").bodyAsText())

        browser.submitForm("/admin/bantuan/$tiket", parameters { append("teks", "Sudah kami cek, <b>besok</b> kembali") })
        val potongan = browser.get("/admin/bantuan/$tiket/pesan").bodyAsText()
        assertTrue("&lt;b&gt;besok&lt;/b&gt;" in potongan, "teks pengguna harus di-escape")
        assertNotNull(nilaiDb("select id from pesan_bantuan where dari_admin and teks like 'Sudah kami cek%'"))
    }

    @Test
    fun `keluar menghapus sesi`() = ujiDasbor { _, browser ->
        browser.masuk()
        browser.submitForm("/admin/keluar", parameters { })
        assertEquals(HttpStatusCode.Found, browser.get("/admin/verifikasi").status)
    }

    @Test
    fun `menu menghitung antrean sungguhan`() = ujiDasbor { api, browser ->
        browser.masuk()
        assertFalse(browser.get("/admin/verifikasi").bodyAsText().contains("class=\"lencana\""))
        api.kirimVerifikasi(api.akunBaru("a@uji.test"), JPEG_KECIL, JPEG_KECIL)
        api.kirimVerifikasi(api.akunBaru("b@uji.test"), JPEG_KECIL, JPEG_KECIL)
        assertTrue(browser.get("/admin/verifikasi").bodyAsText().contains("<span class=\"lencana\">2</span>"))
    }

    @Test
    fun `halaman ringkasan dan daftar hanya untuk admin`() = ujiDasbor { api, browser ->
        val halaman = listOf("ringkasan", "pesanan", "pesanan?status=selesai", "pencairan", "pengguna", "pengguna?q=BIASA", "barang", "barang?q=kam")
        halaman.forEach { assertEquals(HttpStatusCode.Found, browser.get("/admin/$it").status, it) }
        api.akunBaru("biasa@uji.test", nama = "<b>Biasa</b>")
        com.rentech.server.buatBarang("biasa@uji.test", "Kamera uji", 100_000, 0)
        val id = com.rentech.server.idPengguna("biasa@uji.test")
        assertEquals(HttpStatusCode.Found, browser.post("/admin/pengguna/$id/blokir").status)
        assertEquals("f", com.rentech.server.nilaiDb("select diblokir from pengguna where id = $id"))

        browser.masuk()
        halaman.forEach { assertEquals(HttpStatusCode.OK, browser.get("/admin/$it").status, it) }
        val html = browser.get("/admin/pengguna?q=BIASA").bodyAsText()
        assertTrue(html.contains("&lt;b&gt;Biasa") && !html.contains("<b>Biasa"))
        browser.post("/admin/pengguna/$id/blokir")
        assertEquals("t", com.rentech.server.nilaiDb("select diblokir from pengguna where id = $id"))
        val adminId = com.rentech.server.idPengguna(ADMIN)
        assertTrue(browser.post("/admin/pengguna/$adminId/blokir").lokasi().contains("galat="))
    }
}
