package com.rentech.server.akun

import com.rentech.server.aturPengguna
import com.rentech.server.buatBarang
import com.rentech.server.idPengguna
import com.rentech.server.kirimVerifikasi
import com.rentech.server.nilaiDb
import com.rentech.server.pesananBaru
import com.rentech.server.akunBaru
import com.rentech.server.akunTerverifikasi
import com.rentech.server.foto.JPEG_KECIL
import com.rentech.server.keJson
import com.rentech.server.postJson
import com.rentech.server.ujiAplikasi
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.delete
import io.ktor.client.request.forms.formData
import io.ktor.client.request.forms.submitFormWithBinaryData
import io.ktor.client.request.get
import io.ktor.client.request.patch
import io.ktor.client.request.put
import io.ktor.client.statement.bodyAsText
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class PengaturanAkunTest {
    private suspend fun HttpClient.ubah(token: String, vararg isi: Pair<String, Any?>) = patch("/akun/saya") {
        bearerAuth(token); contentType(ContentType.Application.Json); setBody(keJson(mapOf(*isi)))
    }

    private suspend fun HttpClient.unggah(token: String, foto: ByteArray) = submitFormWithBinaryData("/akun/saya/foto", formData {
        append("foto", foto, Headers.build { append(HttpHeaders.ContentDisposition, "filename=f.jpg") })
    }) { bearerAuth(token) }

    private suspend fun HttpClient.saya(token: String) = get("/akun/saya") { bearerAuth(token) }

    @Test
    fun `nama dan nomor hp bisa diubah tanpa mengubah peran`() = ujiAplikasi { klien ->
        val t = klien.akunBaru("a@uji.test")
        assertEquals(HttpStatusCode.OK, klien.ubah(t, "nama" to " Rani Siregar ", "noHp" to "0812-3456-7890").status)
        val s = klien.saya(t).body<PenggunaDto>()
        assertEquals("Rani Siregar", s.nama)
        assertEquals("081234567890", s.noHp)
        assertEquals("penyewa", s.peranAktif)
    }

    @Test
    fun `nama kosong dan nomor hp ngawur ditolak`() = ujiAplikasi { klien ->
        val t = klien.akunBaru("a@uji.test")
        assertEquals(HttpStatusCode.BadRequest, klien.ubah(t, "nama" to " ").status)
        assertEquals(HttpStatusCode.BadRequest, klien.ubah(t, "noHp" to "123").status)
    }

    @Test
    fun `nama terkunci setelah terverifikasi tapi nomor hp tetap bisa`() = ujiAplikasi { klien ->
        val t = klien.akunTerverifikasi("a@uji.test")
        assertEquals(HttpStatusCode.Conflict, klien.ubah(t, "nama" to "Orang Lain").status)
        // Aplikasi mengirim nama yang sama bersama nomor HP baru.
        assertEquals(HttpStatusCode.OK, klien.ubah(t, "nama" to "Uji", "noHp" to "+6281234567890").status)
    }

    @Test
    fun `foto profil dipasang, diganti, lalu dihapus`() = ujiAplikasi { klien ->
        val t = klien.akunBaru("a@uji.test")
        assertEquals(HttpStatusCode.UnsupportedMediaType, klien.unggah(t, "bukan gambar".toByteArray()).status)
        val pertama = assertNotNull(klien.unggah(t, JPEG_KECIL).body<PenggunaDto>().foto)
        assertEquals(HttpStatusCode.OK, klien.get(pertama).status)
        val kedua = assertNotNull(klien.unggah(t, JPEG_KECIL).body<PenggunaDto>().foto)
        assertEquals(HttpStatusCode.NotFound, klien.get(pertama).status)
        assertNull(klien.delete("/akun/saya/foto") { bearerAuth(t) }.body<PenggunaDto>().foto)
        assertEquals(HttpStatusCode.NotFound, klien.get(kedua).status)
    }

    @Test
    fun `ganti sandi butuh sandi lama dan mematikan token lama`() = ujiAplikasi { klien ->
        val t = klien.akunBaru("a@uji.test")
        assertEquals(HttpStatusCode.BadRequest, klien.postJson("/akun/ganti-sandi", t, mapOf("lama" to "salah", "baru" to "barubaru1")).status)
        assertEquals(HttpStatusCode.BadRequest, klien.postJson("/akun/ganti-sandi", t, mapOf("lama" to "rahasia123", "baru" to "pendek")).status)
        assertEquals(HttpStatusCode.Unauthorized, klien.postJson("/akun/ganti-sandi", null, mapOf("lama" to "rahasia123", "baru" to "barubaru1")).status)
        // Waktu token dihitung per detik.
        Thread.sleep(1100)
        val baru = klien.postJson("/akun/ganti-sandi", t, mapOf("lama" to "rahasia123", "baru" to "barubaru1"))
        assertEquals(HttpStatusCode.OK, baru.status)
        assertEquals(HttpStatusCode.OK, klien.saya(baru.body<TokenKeluar>().token).status)
        assertEquals(HttpStatusCode.Unauthorized, klien.saya(t).status)
        assertEquals(HttpStatusCode.OK, klien.postJson("/akun/masuk", null, mapOf("email" to "a@uji.test", "sandi" to "barubaru1")).status)
    }

    private suspend fun HttpClient.rekening(token: String, bank: String, nomor: String, nama: String) = put("/akun/saya/rekening") {
        bearerAuth(token); contentType(ContentType.Application.Json); setBody(RekeningDto(bank, nomor, nama))
    }

    @Test
    fun `rekening tersimpan dan hanya terlihat oleh pemiliknya`() = ujiAplikasi { klien ->
        val t = klien.akunTerverifikasi("a@uji.test")
        assertEquals(HttpStatusCode.BadRequest, klien.rekening(t, "BCA", "12", "Uji").status)
        assertEquals(RekeningDto("BCA", "1234567890", "Uji"), klien.rekening(t, "BCA", "1234 567 890", "Uji").body<PenggunaDto>().rekening)
        assertFalse(klien.get("/pemilik/${idPengguna("a@uji.test")}").bodyAsText().contains("1234567890"))
    }

    @Test
    fun `hapus akun menghapus data pribadi dan token`() = ujiAplikasi { klien ->
        val t = klien.akunBaru("a@uji.test")
        klien.kirimVerifikasi(t, JPEG_KECIL, JPEG_KECIL)
        assertEquals(HttpStatusCode.BadRequest, klien.postJson("/akun/hapus", t, mapOf("sandi" to "salah")).status)
        assertEquals(HttpStatusCode.OK, klien.postJson("/akun/hapus", t, mapOf("sandi" to "rahasia123")).status)
        assertEquals(HttpStatusCode.Unauthorized, klien.saya(t).status)
        assertEquals("0", nilaiDb("select count(*) from verifikasi"))
        assertEquals("0", nilaiDb("select count(*) from pengguna where email = 'a@uji.test' or nama = 'Uji'"))
        // Email yang sama boleh mendaftar lagi.
        klien.akunBaru("a@uji.test")
    }

    @Test
    fun `akun dengan sewa berjalan tidak bisa dihapus`() = ujiAplikasi { klien ->
        val pemilik = klien.akunTerverifikasi("p@uji.test")
        val penyewa = klien.akunTerverifikasi("s@uji.test")
        val barang = buatBarang("p@uji.test", "Kamera", 100_000, 0)
        assertEquals(HttpStatusCode.Created, klien.postJson("/pesanan", penyewa, pesananBaru(barang, "2026-12-12", "2026-12-15")).status)
        assertEquals(HttpStatusCode.Conflict, klien.postJson("/akun/hapus", pemilik, mapOf("sandi" to "rahasia123")).status)
        assertEquals(HttpStatusCode.Conflict, klien.postJson("/akun/hapus", penyewa, mapOf("sandi" to "rahasia123")).status)
    }

    @Test
    fun `akun diblokir langsung keluar dan tidak bisa masuk`() = ujiAplikasi { klien ->
        val t = klien.akunBaru("a@uji.test")
        aturPengguna("a@uji.test", "diblokir", true)
        assertEquals(HttpStatusCode.Unauthorized, klien.saya(t).status)
        assertEquals(HttpStatusCode.Forbidden, klien.postJson("/akun/masuk", null, mapOf("email" to "a@uji.test", "sandi" to "rahasia123")).status)
    }
}
