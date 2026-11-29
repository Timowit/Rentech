package com.rentech.app.data

import com.rentech.app.BuildConfig
import com.rentech.app.ui.jelajah.FilterCari
import com.rentech.app.ui.jelajah.jarakKm
import com.rentech.app.ui.jelajah.saringBarang
import com.rentech.app.ui.sewa.DraftSewa
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class LogikaAplikasiTest {

    private val kamera = pratinjauBarang[0]
    private val proyektor = pratinjauBarang[1]

    @Test
    fun `path foto dari server jadi url lengkap`() {
        assertEquals(BuildConfig.API_URL + "/foto/publik/a.webp", urlFoto("/foto/publik/a.webp"))
        assertEquals("https://contoh.test/a.jpg", urlFoto("https://contoh.test/a.jpg"))
        assertNull(urlFoto(null))
    }

    @Test
    fun `barang tanpa keterangan jarak tidak hilang dari hasil`() {
        val baru = kamera.copy(id = 9, jarak = "")
        assertEquals(0f, jarakKm(baru))
        assertEquals(listOf(baru), saringBarang(listOf(baru), "", FilterCari()))
    }

    @Test
    fun `kueri cocok dengan nama atau kategori`() {
        val semua = listOf(kamera, proyektor)
        assertEquals(listOf(proyektor), saringBarang(semua, "proyektor", FilterCari()))
        assertEquals(listOf(kamera), saringBarang(semua, "Kamera", FilterCari()))
    }

    @Test
    fun `rentang tanggal tidak boleh melewati tanggal yang sudah dipesan`() {
        val d = DraftSewa(kamera)
        d.terpakai = setOf(LocalDate.of(2026, 12, 14))
        d.pilihTanggal(LocalDate.of(2026, 12, 12))
        d.pilihTanggal(LocalDate.of(2026, 12, 16))
        // Ketukan kedua melewati tanggal 14, jadi dianggap tanggal mulai baru.
        assertEquals(LocalDate.of(2026, 12, 16), d.mulai)
        assertNull(d.selesai)
    }

    @Test
    fun `mulai sewa barang lain mengosongkan pilihan lama`() {
        val d = DraftSewa(kamera)
        d.pilihTanggal(LocalDate.of(2026, 12, 12))
        d.tunai = true
        d.mulaiUntuk(proyektor)
        assertEquals(proyektor.id, d.barangId)
        assertNull(d.mulai)
        assertEquals(false, d.tunai)
    }

    @Test
    fun `total draft sama dengan rumus server`() {
        val d = DraftSewa(kamera)
        d.pilihTanggal(LocalDate.of(2026, 12, 12))
        d.pilihTanggal(LocalDate.of(2026, 12, 15))
        d.diantar = true
        assertEquals(3 * 350_000L + 25_000 + 25_000 + 2_000_000, d.total)
    }
}
