package com.rentech.app.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first

private val Context.notifikasiTersimpan by preferencesDataStore(name = "notifikasi")
private val KUNCI_PESANAN = booleanPreferencesKey("pesanan")
private val KUNCI_CHAT = booleanPreferencesKey("chat")
private val KUNCI_TERAKHIR = intPreferencesKey("terakhir")
private val KUNCI_IZIN = booleanPreferencesKey("izin_ditanya")

/** Pilihan notifikasi HP dan id notifikasi terakhir yang sudah dikabarkan. Tersimpan di HP ini saja. */
object PengaturanNotifikasi {
    private lateinit var context: Context

    /** Pesanan, pembayaran, pengingat, dan verifikasi. */
    var pesanan by mutableStateOf(true)
        private set
    var chat by mutableStateOf(true)
        private set

    suspend fun pasang(context: Context) {
        this.context = context.applicationContext
        val p = this.context.notifikasiTersimpan.data.first()
        pesanan = p[KUNCI_PESANAN] ?: true
        chat = p[KUNCI_CHAT] ?: true
    }

    suspend fun aturPesanan(nyala: Boolean) { pesanan = nyala; context.notifikasiTersimpan.edit { it[KUNCI_PESANAN] = nyala } }

    suspend fun aturChat(nyala: Boolean) { chat = nyala; context.notifikasiTersimpan.edit { it[KUNCI_CHAT] = nyala } }

    /** null = belum pernah dicek di HP ini. */
    suspend fun terakhir(): Int? = context.notifikasiTersimpan.data.first()[KUNCI_TERAKHIR]

    suspend fun simpanTerakhir(id: Int) {
        context.notifikasiTersimpan.edit { it[KUNCI_TERAKHIR] = maxOf(id, it[KUNCI_TERAKHIR] ?: 0) }
    }

    /** true hanya sekali: izin notifikasi Android 13 ditanya satu kali saja. */
    suspend fun perluTanyaIzin(): Boolean {
        if (context.notifikasiTersimpan.data.first()[KUNCI_IZIN] == true) return false
        context.notifikasiTersimpan.edit { it[KUNCI_IZIN] = true }
        return true
    }
}

/**
 * Notifikasi yang perlu muncul di bilah status: belum dibaca, lebih baru dari [terakhir], dan jenisnya dinyalakan.
 * [terakhir] null (pertama kali dicek) = tidak ada, supaya notifikasi lama tidak muncul sekaligus.
 */
fun yangPerluDikabarkan(semua: List<Notifikasi>, terakhir: Int?, pesanan: Boolean, chat: Boolean): List<Notifikasi> =
    if (terakhir == null) emptyList()
    else semua.filter { !it.dibaca && it.id > terakhir && (if (it.tujuan == "chat") chat else pesanan) }.sortedBy { it.id }
