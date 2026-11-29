package com.rentech.app.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.first

private val Context.penyimpanan by preferencesDataStore(name = "sesi")
private val KUNCI_TOKEN = stringPreferencesKey("token")

/**
 * Token masuk (JWT dari server). Disimpan di DataStore supaya aplikasi yang dibuka lagi tetap masuk.
 * Dipasang sekali dari MainActivity lewat [Sesi.pasang].
 */
object Sesi {
    private lateinit var context: Context

    /** Token yang sedang dipakai. null = belum masuk. */
    @Volatile var token: String? = null
        private set

    private val _keluarPaksa = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** Berbunyi saat server menolak token (401), misalnya token kedaluwarsa. Navigasi lalu membuka layar Masuk. */
    val keluarPaksa: SharedFlow<Unit> = _keluarPaksa

    suspend fun pasang(context: Context) {
        this.context = context.applicationContext
        token = this.context.penyimpanan.data.first()[KUNCI_TOKEN]
    }

    suspend fun simpan(tokenBaru: String) {
        token = tokenBaru
        context.penyimpanan.edit { it[KUNCI_TOKEN] = tokenBaru }
    }

    suspend fun hapus() {
        token = null
        context.penyimpanan.edit { it.remove(KUNCI_TOKEN) }
    }

    internal suspend fun tokenDitolak() {
        hapus()
        _keluarPaksa.tryEmit(Unit)
    }
}
