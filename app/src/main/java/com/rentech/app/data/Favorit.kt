package com.rentech.app.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first

private val Context.favoritTersimpan by preferencesDataStore(name = "favorit")
private val KUNCI_ID = stringSetPreferencesKey("id")

/** Barang yang disimpan dengan tombol hati. Tersimpan di HP ini saja. */
object Favorit {
    private lateinit var context: Context

    var id by mutableStateOf(emptySet<Int>())
        private set

    suspend fun pasang(context: Context) {
        this.context = context.applicationContext
        id = this.context.favoritTersimpan.data.first()[KUNCI_ID].orEmpty().mapNotNull(String::toIntOrNull).toSet()
    }

    suspend fun ganti(barangId: Int) {
        id = if (barangId in id) id - barangId else id + barangId
        val baru = id.map(Int::toString).toSet()
        context.favoritTersimpan.edit { it[KUNCI_ID] = baru }
    }
}
