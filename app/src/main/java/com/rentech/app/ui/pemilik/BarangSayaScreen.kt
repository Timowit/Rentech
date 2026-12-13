package com.rentech.app.ui.pemilik

import com.rentech.app.ui.theme.ErrorContainer
import com.rentech.app.ui.theme.Error
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.rentech.app.data.Barang
import com.rentech.app.data.RentechApi
import com.rentech.app.data.pratinjauBarang
import com.rentech.app.data.rupiah
import com.rentech.app.ui.komponen.GayaTombol
import com.rentech.app.ui.komponen.KontenMuat
import com.rentech.app.ui.komponen.Kosong
import com.rentech.app.ui.komponen.Lencana
import com.rentech.app.ui.komponen.Muat
import com.rentech.app.ui.komponen.NavigasiBawah
import com.rentech.app.ui.komponen.PesanGalat
import com.rentech.app.ui.komponen.TabPemilik
import com.rentech.app.ui.komponen.Tombol
import com.rentech.app.ui.komponen.kartu
import com.rentech.app.ui.komponen.muatContoh
import com.rentech.app.ui.komponen.rememberAksi
import com.rentech.app.ui.theme.Background
import com.rentech.app.ui.theme.RentechTheme
import com.rentech.app.ui.theme.Success
import com.rentech.app.ui.theme.SuccessContainer
import com.rentech.app.ui.theme.SurfaceVariant
import com.rentech.app.ui.theme.Teks
import com.rentech.app.ui.theme.TextPrimary
import com.rentech.app.ui.theme.TextSecondary

/** Tab Barang di mode pemilik: ubah, sembunyikan, atau tambah barang. */
@Composable
fun BarangSayaScreen(barang: Muat<List<Barang>>, onTambah: () -> Unit, onUbah: (Barang) -> Unit, onPilihTab: (Int) -> Unit) {
    Column(Modifier.fillMaxSize().background(Background)) {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .padding(21.dp),
            verticalArrangement = Arrangement.spacedBy(21.dp),
        ) {
            Text("Barang", style = Teks.Display, color = TextPrimary)
            KontenMuat(barang) { semua ->
                Column(verticalArrangement = Arrangement.spacedBy(21.dp)) {
                    if (semua.isEmpty()) Kosong("Belum ada barang", "Tambahkan barang pertamamu untuk mulai menyewakan.")
                    semua.forEach { b -> KartuKelola(b, onUbah = { onUbah(b) }, onBerubah = barang::ulang) }
                    Tombol("Tambah barang", onClick = onTambah, modifier = Modifier.fillMaxWidth())
                }
            }
        }
        NavigasiBawah(TabPemilik, terpilih = 1, onPilih = onPilihTab)
    }
}

@Composable
private fun KartuKelola(b: Barang, onUbah: () -> Unit, onBerubah: () -> Unit) {
    val aksi = rememberAksi()
    Column(Modifier.fillMaxWidth().kartu().padding(21.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(13.dp), verticalAlignment = Alignment.CenterVertically) {
            FotoBarang(b.foto, 66.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(b.nama, style = Teks.IsiTebal, color = TextPrimary)
                Text("${rupiah(b.hargaPerHari)}/hari · deposit ${rupiah(b.deposit)}", style = Teks.Keterangan, color = TextSecondary)
                if (b.ditutup) Lencana("Ditutup tim Rentech", Error, ErrorContainer)
                else if (b.tersedia) Lencana("Tampil di pencarian", Success, SuccessContainer)
                else Lencana("Disembunyikan", TextSecondary, SurfaceVariant)
            }
        }
        PesanGalat(aksi.galat)
        Row(horizontalArrangement = Arrangement.spacedBy(13.dp)) {
            Tombol("Ubah", onClick = onUbah, gaya = GayaTombol.Garis, tinggi = 44.dp)
            Tombol(
                if (b.tersedia) "Sembunyikan" else "Tampilkan lagi",
                onClick = { aksi.jalankan({ RentechApi.aturTersedia(b.id, !b.tersedia) }) { onBerubah() } },
                gaya = GayaTombol.Lembut,
                tinggi = 44.dp,
                aktif = !aksi.sibuk,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Preview(heightDp = 917, widthDp = 412)
@Composable
private fun BarangSayaPreview() {
    RentechTheme { BarangSayaScreen(muatContoh(listOf(pratinjauBarang[0], pratinjauBarang[1].copy(tersedia = false))), {}, {}, {}) }
}
