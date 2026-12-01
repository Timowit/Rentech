package com.rentech.server.barang

import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import kotlinx.serialization.Serializable

/** Satu kecamatan beserta titik tengah perkiraannya. */
@Serializable
data class KecamatanDto(val nama: String, val lat: Double, val lon: Double)

/**
 * 21 kecamatan Kota Medan, tempat uji coba Rentech. Titiknya adalah perkiraan pusat kecamatan,
 * bukan alamat pemilik, jadi lokasi rumah pemilik tidak pernah dibagikan.
 * Sama dengan V3__koordinat_barang.sql.
 */
val KECAMATAN_MEDAN = listOf(
    KecamatanDto("Medan Amplas", 3.5458, 98.7106),
    KecamatanDto("Medan Area", 3.5799, 98.6964),
    KecamatanDto("Medan Barat", 3.6064, 98.6729),
    KecamatanDto("Medan Baru", 3.5735, 98.6563),
    KecamatanDto("Medan Belawan", 3.7755, 98.6850),
    KecamatanDto("Medan Deli", 3.6615, 98.6833),
    KecamatanDto("Medan Denai", 3.5694, 98.7139),
    KecamatanDto("Medan Helvetia", 3.6080, 98.6343),
    KecamatanDto("Medan Johor", 3.5297, 98.6705),
    KecamatanDto("Medan Kota", 3.5788, 98.6880),
    KecamatanDto("Medan Labuhan", 3.7183, 98.6773),
    KecamatanDto("Medan Maimun", 3.5806, 98.6799),
    KecamatanDto("Medan Marelan", 3.7230, 98.6533),
    KecamatanDto("Medan Perjuangan", 3.6050, 98.7067),
    KecamatanDto("Medan Petisah", 3.5902, 98.6656),
    KecamatanDto("Medan Polonia", 3.5633, 98.6676),
    KecamatanDto("Medan Selayang", 3.5541, 98.6413),
    KecamatanDto("Medan Sunggal", 3.5845, 98.6236),
    KecamatanDto("Medan Tembung", 3.5985, 98.7271),
    KecamatanDto("Medan Timur", 3.6026, 98.6935),
    KecamatanDto("Medan Tuntungan", 3.5048, 98.6170),
)

const val LOKASI_BAWAAN = "Medan Baru"

/** Kecamatan dengan nama itu (tanpa membedakan huruf besar), atau null. */
fun kecamatan(nama: String): KecamatanDto? = KECAMATAN_MEDAN.firstOrNull { it.nama.equals(nama.trim(), ignoreCase = true) }

fun Route.rutLokasi() {
    get("/lokasi") { call.respond(KECAMATAN_MEDAN) }
}
