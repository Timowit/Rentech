package com.rentech.app.ui.pemilik

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.rentech.app.data.Barang
import com.rentech.app.data.RentechApi
import com.rentech.app.data.pratinjauBarang
import com.rentech.app.data.rupiah
import com.rentech.app.ui.komponen.BilahAtas
import com.rentech.app.ui.komponen.Chip
import com.rentech.app.ui.komponen.KerangkaLayar
import com.rentech.app.ui.komponen.KolomIsian
import com.rentech.app.ui.komponen.PesanGalat
import com.rentech.app.ui.komponen.PilihKecamatanSheet
import com.rentech.app.ui.komponen.Tombol
import com.rentech.app.ui.komponen.TombolLokasi
import com.rentech.app.ui.komponen.rememberAksi
import com.rentech.app.ui.theme.RentechTheme
import com.rentech.app.ui.theme.Teks
import com.rentech.app.ui.theme.TextPrimary
import com.rentech.app.ui.theme.TextTertiary

/** Ubah keterangan dan harga barang. Pesanan yang sudah ada tetap memakai harga lama. */
@Composable
fun UbahBarangScreen(barang: Barang, onKembali: () -> Unit, onTersimpan: () -> Unit) {
    var nama by rememberSaveable { mutableStateOf(barang.nama) }
    var harga by rememberSaveable { mutableStateOf(barang.hargaPerHari.toString()) }
    var deposit by rememberSaveable { mutableStateOf(barang.deposit.toString()) }
    var kelengkapan by rememberSaveable { mutableStateOf(barang.kelengkapan) }
    var kondisi by rememberSaveable { mutableStateOf(barang.kondisi) }
    var lokasi by rememberSaveable { mutableStateOf(barang.lokasi) }
    var pilihLokasi by remember { mutableStateOf(false) }
    val aksi = rememberAksi()
    val hargaAngka = harga.toLongOrNull()?.takeIf { it > 0 }

    if (pilihLokasi) {
        PilihKecamatanSheet(
            judul = "Lokasi barang",
            terpilih = lokasi,
            onTutup = { pilihLokasi = false },
            onPilih = { lokasi = it.nama; pilihLokasi = false },
        )
    }

    KerangkaLayar(
        bilahAtas = { BilahAtas("Ubah barang", onKembali) },
        jarakIsi = 21.dp,
        bawah = {
            PesanGalat(aksi.galat)
            Tombol(
                if (aksi.sibuk) "Menyimpan…" else "Simpan perubahan",
                onClick = {
                    aksi.jalankan({
                        RentechApi.ubahBarang(
                            barang.id, nama.trim(), hargaAngka ?: 0, deposit.toLongOrNull() ?: 0, kelengkapan.trim(), kondisi, lokasi,
                        )
                    }) { onTersimpan() }
                },
                aktif = nama.isNotBlank() && hargaAngka != null && !aksi.sibuk,
                modifier = Modifier.fillMaxWidth(),
            )
        },
    ) {
        KolomIsian("Nama barang", nama, { nama = it }, "Contoh: Drone lipat 4K")
        KolomIsian(
            "Harga per hari (Rp)", harga, { harga = it.filter(Char::isDigit).take(9) }, "200000",
            keterangan = hargaAngka?.let { "${rupiah(it)}/hari" },
            jenisKeyboard = KeyboardType.Number,
        )
        KolomIsian(
            "Deposit (Rp)", deposit, { deposit = it.filter(Char::isDigit).take(9) }, "0",
            keterangan = deposit.toLongOrNull()?.let(::rupiah) ?: "Boleh dikosongkan",
            jenisKeyboard = KeyboardType.Number,
        )
        KolomIsian("Kelengkapan dan catatan", kelengkapan, { kelengkapan = it.take(500) }, "Contoh: Remote, tiga baterai, dan tas")
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Kondisi", style = Teks.Label, color = TextPrimary)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pilihanKondisi.forEach { k -> Chip(k, terpilih = k == kondisi, onClick = { kondisi = k }) }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Lokasi barang", style = Teks.Label, color = TextPrimary)
            TombolLokasi(lokasi, onClick = { pilihLokasi = true }, tinggi = 44.dp)
        }
        Text("Pesanan yang sudah dibuat tetap memakai harga dan deposit lama.", style = Teks.Keterangan, color = TextTertiary)
    }
}

@Preview(heightDp = 917, widthDp = 412)
@Composable
private fun UbahBarangPreview() {
    RentechTheme { UbahBarangScreen(pratinjauBarang[0], {}, {}) }
}
