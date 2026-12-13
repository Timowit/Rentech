package com.rentech.app.data

import com.rentech.app.BuildConfig
import com.rentech.app.ui.jelajah.FilterCari
import com.rentech.app.ui.jelajah.pilihanJarak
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
    fun `jarak dihitung dari lokasi saya ke titik kecamatan barang`() {
        // Medan Baru ke Medan Johor kira-kira 5 km garis lurus.
        val km = jarakKm(3.5735, 98.6563, 3.5297, 98.6705)
        assertEquals(5.1, km, 0.2)
        assertEquals("< 1 km", teksJarak(0.4))
        assertEquals("5,1 km", teksJarak(5.12))
    }

    @Test
    fun `filter jarak dan kondisi menyaring barang`() {
        // Lokasi bawaan Medan Baru: kamera di Medan Baru (0 km), proyektor di Medan Selayang (~2,7 km).
        val semua = listOf(kamera, proyektor.copy(kondisi = "Sangat baik"))
        assertEquals(listOf(kamera), saringBarang(semua, "", FilterCari(jarak = pilihanJarak.indexOfFirst { it.first == "≤ 2 km" })))
        assertEquals(listOf(semua[1]), saringBarang(semua, "", FilterCari(kondisi = setOf("Sangat baik"))))
        assertEquals(semua, saringBarang(semua, "", FilterCari()))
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

    @Test
    fun `notifikasi HP hanya untuk yang baru, belum dibaca, dan dinyalakan`() {
        fun n(id: Int, tujuan: String = "sewa_saya", dibaca: Boolean = false) =
            Notifikasi(id, "pesan", "Judul", "Isi", "2026-12-13T09:00:00+07:00", true, tujuan, dibaca)
        val semua = listOf(n(5, "chat"), n(4), n(3, dibaca = true), n(2))
        fun id(terakhir: Int?, pesanan: Boolean = true, chat: Boolean = true) = yangPerluDikabarkan(semua, terakhir, pesanan, chat).map { it.id }
        assertEquals(emptyList<Int>(), id(null))
        assertEquals(listOf(4, 5), id(2))
        assertEquals(listOf(4), id(2, chat = false))
        assertEquals(listOf(5), id(2, pesanan = false))
        assertEquals(emptyList<Int>(), id(5))
    }
}
