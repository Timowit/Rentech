package com.rentech.app.ui.jelajah

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.rentech.app.data.Barang
import com.rentech.app.data.Favorit
import com.rentech.app.ui.komponen.BilahAtas
import com.rentech.app.ui.komponen.KontenMuat
import com.rentech.app.ui.komponen.Kosong
import com.rentech.app.ui.komponen.Muat
import com.rentech.app.ui.theme.Background

/** Barang yang ditandai dengan tombol hati. Barang yang sudah disembunyikan pemiliknya tidak ikut tampil. */
@Composable
fun BarangTersimpanScreen(semua: Muat<List<Barang>>, onKembali: () -> Unit, onBarang: (Barang) -> Unit) {
    Column(Modifier.fillMaxSize().background(Background)) {
        BilahAtas("Barang tersimpan", onKembali)
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(start = 21.dp, end = 21.dp, top = 8.dp, bottom = 34.dp),
        ) {
            KontenMuat(semua) { barang ->
                val tersimpan = barang.filter { it.id in Favorit.id }
                Column(verticalArrangement = Arrangement.spacedBy(13.dp)) {
                    if (tersimpan.isEmpty()) Kosong("Belum ada barang tersimpan", "Ketuk tanda hati di barang yang kamu suka.")
                    tersimpan.chunked(2).forEach { baris ->
                        Row(horizontalArrangement = Arrangement.spacedBy(13.dp)) {
                            baris.forEach { b -> KartuBarang(b, onClick = { onBarang(b) }, modifier = Modifier.weight(1f)) }
                            if (baris.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}
