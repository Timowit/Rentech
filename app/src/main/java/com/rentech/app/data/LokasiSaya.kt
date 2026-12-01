package com.rentech.app.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import java.util.Locale
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** Kecamatan dari GET /lokasi. Titiknya pusat kecamatan, bukan alamat pemilik. */
@Serializable
data class Kecamatan(val nama: String, val lat: Double, val lon: Double)

private val Context.lokasiTersimpan by preferencesDataStore(name = "lokasi")
private val KUNCI_NAMA = stringPreferencesKey("nama")
private val KUNCI_LAT = doublePreferencesKey("lat")
private val KUNCI_LON = doublePreferencesKey("lon")

/**
 * Lokasi penyewa untuk menghitung jarak barang. Dipilih dari daftar kecamatan atau dari GPS,
 * lalu disimpan supaya tetap dipakai saat aplikasi dibuka lagi. Bawaan: Medan Baru.
 */
object LokasiSaya {
    private lateinit var context: Context

    /** Nama yang tampil di beranda, misalnya "Medan Baru". */
    var nama by mutableStateOf("Medan Baru")
        private set
    var lat by mutableStateOf(3.5735)
        private set
    var lon by mutableStateOf(98.6563)
        private set

    suspend fun pasang(context: Context) {
        this.context = context.applicationContext
        val p = this.context.lokasiTersimpan.data.first()
        p[KUNCI_NAMA]?.let { nama = it }
        p[KUNCI_LAT]?.let { lat = it }
        p[KUNCI_LON]?.let { lon = it }
    }

    suspend fun pilih(k: Kecamatan) = simpan(k.nama, k.lat, k.lon)

    /** Titik dari GPS. Namanya kecamatan terdekat dari [daftar]. */
    suspend fun pakaiTitik(lat: Double, lon: Double, daftar: List<Kecamatan>) {
        val terdekat = daftar.minByOrNull { jarakKm(lat, lon, it.lat, it.lon) }
        simpan(terdekat?.nama ?: "Lokasi saya", lat, lon)
    }

    private suspend fun simpan(namaBaru: String, latBaru: Double, lonBaru: Double) {
        nama = namaBaru; lat = latBaru; lon = lonBaru
        context.lokasiTersimpan.edit {
            it[KUNCI_NAMA] = namaBaru
            it[KUNCI_LAT] = latBaru
            it[KUNCI_LON] = lonBaru
        }
    }

    /** Jarak dari lokasi saya ke sebuah titik, dalam km. */
    fun jarakKe(latTujuan: Double, lonTujuan: Double): Double = jarakKm(lat, lon, latTujuan, lonTujuan)
}

/** Jarak garis lurus dua titik di bumi (haversine), dalam km. */
fun jarakKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val r = 6371.0
    val dLat = Math.toRadians(lat2 - lat1)
    val dLon = Math.toRadians(lon2 - lon1)
    val a = sin(dLat / 2).pow(2) + cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
    return 2 * r * asin(sqrt(a))
}

/** 1.234 → "1,2 km", 0.3 → "< 1 km". */
fun teksJarak(km: Double): String =
    if (km < 1) "< 1 km" else String.format(Locale("id", "ID"), "%.1f km", km)
