package com.rentech.server.daftartunggu

import com.rentech.server.nilaiDb
import com.rentech.server.postJson
import com.rentech.server.ujiAplikasi
import io.ktor.http.HttpStatusCode
import kotlin.test.Test
import kotlin.test.assertEquals

class DaftarTungguTest {
    private val isian = mapOf("nama" to "Rina", "email" to "Rina@Uji.test", "kota" to "Medan", "peran" to "penyewa", "kabari" to true)

    @Test
    fun `daftar tunggu tersimpan dan email yang sama memperbarui baris`() = ujiAplikasi { klien ->
        assertEquals(HttpStatusCode.Created, klien.postJson("/daftar-tunggu", null, isian).status)
        assertEquals(HttpStatusCode.Created, klien.postJson("/daftar-tunggu", null, isian + ("peran" to "pemilik")).status)
        assertEquals("1", nilaiDb("select count(*) from daftar_tunggu"))
        assertEquals("pemilik", nilaiDb("select peran from daftar_tunggu where email = 'rina@uji.test'"))
        assertEquals(1, daftarPeserta().size)
    }

    @Test
    fun `isian tidak lengkap atau peran asing ditolak`() = ujiAplikasi { klien ->
        assertEquals(HttpStatusCode.BadRequest, klien.postJson("/daftar-tunggu", null, isian + ("kota" to " ")).status)
        assertEquals(HttpStatusCode.BadRequest, klien.postJson("/daftar-tunggu", null, isian + ("peran" to "admin")).status)
        assertEquals("0", nilaiDb("select count(*) from daftar_tunggu"))
    }
}
