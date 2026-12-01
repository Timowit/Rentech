package com.rentech.server.akun

import com.rentech.server.UjiDb
import com.rentech.server.nilaiDb
import com.rentech.server.postJson
import com.rentech.server.ujiAplikasi
import io.ktor.client.call.body
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.http.HttpStatusCode
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** OTP sungguhan (OTP_DEV mati) dengan pengirim palsu yang mencatat email. */
class OtpTest {
    private val k = UjiDb.konfigurasi(otpDev = false)
    private val terkirim = mutableListOf<Pair<String, String>>()
    private val pengirim = PengirimPesan { email, _, teks -> terkirim += email to teks }

    private fun kodeTerakhir() = Regex("\\d{6}").find(terkirim.last().second)!!.value

    private val akun = mapOf("nama" to "A", "email" to "a@uji.test", "noHp" to "081234567890", "sandi" to "rahasia123")

    @Test
    fun `daftar mengirim kode acak ke email lalu kode itu membuka akun`() = ujiAplikasi(k, pengirim) { klien ->
        val r = klien.postJson("/akun/daftar", null, akun)
        assertEquals(HttpStatusCode.Created, r.status)
        val keluar = r.body<KirimKodeKeluar>()
        assertEquals("a•••@uji.test", keluar.tujuan)
        assertFalse(keluar.dev)
        assertEquals("a@uji.test", terkirim.single().first)
        assertEquals(HttpStatusCode.Unauthorized, klien.postJson("/akun/otp", null, mapOf("email" to "a@uji.test", "kode" to KODE_OTP_DEV)).status)
        val ok = klien.postJson("/akun/otp", null, mapOf("email" to "a@uji.test", "kode" to kodeTerakhir()))
        assertEquals(HttpStatusCode.OK, ok.status)
        assertEquals("t", nilaiDb("select email_terverifikasi from pengguna"))
        // Kode sekali pakai.
        assertEquals(HttpStatusCode.Unauthorized, klien.postJson("/akun/otp", null, mapOf("email" to "a@uji.test", "kode" to kodeTerakhir())).status)
    }

    @Test
    fun `masuk sebelum email terverifikasi ditolak 428`() = ujiAplikasi(k, pengirim) { klien ->
        klien.postJson("/akun/daftar", null, akun)
        val r = klien.postJson("/akun/masuk", null, mapOf("email" to "a@uji.test", "sandi" to "rahasia123"))
        assertEquals(428, r.status.value)
    }

    @Test
    fun `lima kali salah membuat kode tidak berlaku`() = ujiAplikasi(k, pengirim) { klien ->
        klien.postJson("/akun/daftar", null, akun)
        val benar = kodeTerakhir()
        val salah = if (benar == "000000") "111111" else "000000"
        repeat(5) { klien.postJson("/akun/otp", null, mapOf("email" to "a@uji.test", "kode" to salah)) }
        assertEquals(HttpStatusCode.Unauthorized, klien.postJson("/akun/otp", null, mapOf("email" to "a@uji.test", "kode" to benar)).status)
    }

    @Test
    fun `kirim ulang dibatasi lalu kode lama tidak berlaku`() = ujiAplikasi(k, pengirim) { klien ->
        klien.postJson("/akun/daftar", null, akun)
        assertEquals(HttpStatusCode.TooManyRequests, klien.postJson("/akun/otp/kirim", null, mapOf("email" to "a@uji.test")).status)
        val lama = kodeTerakhir()
        UjiDb.ds.connection.use { it.createStatement().execute("update kode_otp set dibuat = now() - interval '1 minute'") }
        assertEquals(HttpStatusCode.OK, klien.postJson("/akun/otp/kirim", null, mapOf("email" to "a@uji.test")).status)
        assertEquals(2, terkirim.size)
        if (lama != kodeTerakhir()) {
            assertEquals(HttpStatusCode.Unauthorized, klien.postJson("/akun/otp", null, mapOf("email" to "a@uji.test", "kode" to lama)).status)
        }
        assertEquals(HttpStatusCode.OK, klien.postJson("/akun/otp", null, mapOf("email" to "a@uji.test", "kode" to kodeTerakhir())).status)
    }

    @Test
    fun `daftar ulang email yang belum terverifikasi memperbarui data`() = ujiAplikasi(k, pengirim) { klien ->
        klien.postJson("/akun/daftar", null, akun)
        UjiDb.ds.connection.use { it.createStatement().execute("update kode_otp set dibuat = now() - interval '1 minute'") }
        assertEquals(HttpStatusCode.Created, klien.postJson("/akun/daftar", null, akun + ("noHp" to "089900001111")).status)
        assertEquals("a@uji.test", terkirim.last().first)
        assertEquals("089900001111", nilaiDb("select no_hp from pengguna"))
        assertEquals("1", nilaiDb("select count(*) from pengguna"))
    }

    @Test
    fun `pengiriman gagal tetap membuat akun dan bisa dikirim ulang segera`() = ujiAplikasi(
        k, { _, _, _ -> throw com.rentech.server.Gagal(HttpStatusCode.BadGateway, "Email mati") },
    ) { klien ->
        val r = klien.postJson("/akun/daftar", null, akun)
        assertEquals(HttpStatusCode.Created, r.status)
        assertFalse(r.body<KirimKodeKeluar>().terkirim)
        // Kode yang gagal dikirim dihapus, jadi kirim ulang tidak terkena jeda 45 detik.
        assertEquals("0", nilaiDb("select count(*) from kode_otp"))
        assertEquals(HttpStatusCode.BadGateway, klien.postJson("/akun/otp/kirim", null, mapOf("email" to "a@uji.test")).status)
    }

    @Test
    fun `lupa sandi lalu atur sandi baru, token lama berhenti berlaku`() = ujiAplikasi(k, pengirim) { klien ->
        klien.postJson("/akun/daftar", null, akun)
        klien.postJson("/akun/otp", null, mapOf("email" to "a@uji.test", "kode" to kodeTerakhir()))
        val tokenLama = klien.postJson("/akun/masuk", null, mapOf("email" to "a@uji.test", "sandi" to "rahasia123"))
            .body<JsonObject>()["token"]!!.jsonPrimitive.content
        // Token lama dibuat di detik sebelumnya supaya perbandingan per detik pasti.
        UjiDb.ds.connection.use { it.createStatement().execute("update kode_otp set dibuat = now() - interval '1 minute'") }
        Thread.sleep(1100)

        assertEquals(HttpStatusCode.Accepted, klien.postJson("/akun/lupa-sandi", null, mapOf("email" to "a@uji.test")).status)
        assertTrue("kata sandi baru" in terkirim.last().second)
        val kode = kodeTerakhir()
        assertEquals(
            HttpStatusCode.BadRequest,
            klien.postJson("/akun/atur-sandi", null, mapOf("email" to "a@uji.test", "kode" to kode, "sandi" to "pendek")).status,
        )
        assertEquals(
            HttpStatusCode.OK,
            klien.postJson("/akun/atur-sandi", null, mapOf("email" to "a@uji.test", "kode" to kode, "sandi" to "sandibaru123")).status,
        )
        assertEquals(HttpStatusCode.Unauthorized, klien.get("/akun/saya") { bearerAuth(tokenLama) }.status)
        assertEquals(HttpStatusCode.Unauthorized, klien.postJson("/akun/masuk", null, mapOf("email" to "a@uji.test", "sandi" to "rahasia123")).status)
        val baru = klien.postJson("/akun/masuk", null, mapOf("email" to "a@uji.test", "sandi" to "sandibaru123"))
        assertEquals(HttpStatusCode.OK, baru.status)
        val token = baru.body<JsonObject>()["token"]!!.jsonPrimitive.content
        assertEquals(HttpStatusCode.OK, klien.get("/akun/saya") { bearerAuth(token) }.status)
    }

    @Test
    fun `lupa sandi email tak terdaftar menjawab sama tanpa mengirim`() = ujiAplikasi(k, pengirim) { klien ->
        assertEquals(HttpStatusCode.Accepted, klien.postJson("/akun/lupa-sandi", null, mapOf("email" to "x@uji.test")).status)
        assertTrue(terkirim.isEmpty())
    }

    @Test
    fun `email disamarkan`() {
        assertEquals("an•••@gmail.com", samarkanEmail("andi.pratama@gmail.com"))
        assertEquals("a•••@x.id", samarkanEmail("a@x.id"))
        assertEquals("email akunmu", samarkanEmail("rusak"))
    }

    @Test
    fun `tanpa pengirim dan tanpa otp dev, daftar tetap 201 tapi kode tidak terkirim`() = ujiAplikasi(k, null) { klien ->
        val r = klien.postJson("/akun/daftar", null, akun)
        assertEquals(HttpStatusCode.Created, r.status)
        assertFalse(r.body<KirimKodeKeluar>().terkirim)
    }
}
