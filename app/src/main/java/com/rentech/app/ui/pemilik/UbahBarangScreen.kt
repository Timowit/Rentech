package com.rentech.app.ui.pemilik

import com.rentech.app.ui.theme.Primary
import com.rentech.app.ui.komponen.kartu
import com.rentech.app.ui.komponen.TombolBulat
import com.rentech.app.ui.komponen.Ikon
import com.rentech.app.ui.komponen.FotoKotak
import com.rentech.app.ui.komponen.DialogKonfirmasi
import com.rentech.app.data.urlFoto
import com.rentech.app.data.bacaFotoUntukUnggah
import com.rentech.app.R
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Alignment
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.clickable
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.compose.rememberLauncherForActivityResult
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
fun UbahBarangScreen(barang: Barang, onKembali: () -> Unit, onTersimpan: () -> Unit, onFotoBerubah: (Barang) -> Unit) {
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
        FotoBarangBisaDiubah(barang, onFotoBerubah)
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

/** Foto yang sudah tayang. Tambah dan hapus langsung tersimpan, tidak menunggu tombol Simpan. */
@Composable
private fun FotoBarangBisaDiubah(barang: Barang, onBerubah: (Barang) -> Unit) {
    val aksi = rememberAksi()
    val context = LocalContext.current
    var dihapus by remember { mutableStateOf<String?>(null) }
    val pilih = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(MAKS_FOTO)) { uri ->
        val muat = uri.take(MAKS_FOTO - barang.pathFoto.size)
        if (muat.isNotEmpty()) aksi.jalankan({ RentechApi.tambahFotoBarang(barang.id, muat.map { bacaFotoUntukUnggah(context, it) }) }, onBerubah)
    }
    dihapus?.let { path ->
        DialogKonfirmasi(
            judul = "Hapus foto ini?",
            isi = "Foto langsung hilang dari halaman barang.",
            teksYa = "Hapus foto",
            onYa = { aksi.jalankan({ RentechApi.hapusFotoBarang(barang.id, path) }, onBerubah) },
            onTutup = { dihapus = null },
        )
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Foto barang", style = Teks.Label, color = TextPrimary)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            barang.pathFoto.forEach { path ->
                Box {
                    FotoKotak(urlFoto(path), 89.dp)
                    if (barang.pathFoto.size > 1) {
                        TombolBulat(
                            R.drawable.ikon_close, { if (!aksi.sibuk) dihapus = path },
                            Modifier.align(Alignment.TopEnd).padding(5.dp), ukuran = 28.dp, ukuranIkon = 16.dp, bergaris = false,
                        )
                    }
                }
            }
            if (barang.pathFoto.size < MAKS_FOTO) {
                Box(
                    Modifier.size(89.dp).kartu(radius = 13.dp).clickable(enabled = !aksi.sibuk) {
                        pilih.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    contentAlignment = Alignment.Center,
                ) {
                    if (aksi.sibuk) CircularProgressIndicator(Modifier.size(24.dp), color = Primary, strokeWidth = 2.dp)
                    else Ikon(R.drawable.ikon_add_a_photo, Primary, ukuran = 24.dp)
                }
            }
        }
        PesanGalat(aksi.galat)
        Text("Foto pertama jadi sampul. Maksimal $MAKS_FOTO foto.", style = Teks.Keterangan, color = TextTertiary)
    }
}

@Preview(heightDp = 917, widthDp = 412)
@Composable
private fun UbahBarangPreview() {
    RentechTheme { UbahBarangScreen(pratinjauBarang[0], {}, {}, {}) }
}
