package com.rentech.app.ui.pemilik

import androidx.compose.runtime.remember
import com.rentech.app.data.LokasiSaya
import com.rentech.app.ui.komponen.PilihKecamatanSheet
import com.rentech.app.ui.komponen.TombolLokasi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.rentech.app.R
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import com.rentech.app.data.RentechApi
import com.rentech.app.data.bacaFotoUntukUnggah
import com.rentech.app.data.rupiah
import com.rentech.app.ui.komponen.FotoUrl
import com.rentech.app.ui.komponen.PesanGalat
import com.rentech.app.ui.komponen.rememberAksi
import com.rentech.app.ui.komponen.BilahAksi
import com.rentech.app.ui.komponen.BilahAtas
import com.rentech.app.ui.komponen.Chip
import com.rentech.app.ui.komponen.Ikon
import com.rentech.app.ui.komponen.IndikatorLangkah
import com.rentech.app.ui.komponen.KolomIsian
import com.rentech.app.ui.komponen.Pemisah
import com.rentech.app.ui.komponen.Tombol
import com.rentech.app.ui.komponen.kartu
import com.rentech.app.ui.theme.Background
import com.rentech.app.ui.theme.OnPrimary
import com.rentech.app.ui.theme.OnPrimaryContainer
import com.rentech.app.ui.theme.Outline
import com.rentech.app.ui.theme.Primary
import com.rentech.app.ui.theme.PrimaryContainer
import com.rentech.app.ui.theme.RentechTheme
import com.rentech.app.ui.theme.Surface
import com.rentech.app.ui.theme.Teks
import com.rentech.app.ui.theme.TextPrimary
import com.rentech.app.ui.theme.TextSecondary
import com.rentech.app.ui.theme.TextTertiary

private val pilihanKondisi = listOf("Baru", "Sangat baik", "Baik")
private const val BATAS_DESKRIPSI = 500

/** Sama dengan BATAS_JUMLAH_FILE di server. */
private const val MAKS_FOTO = 6

/** Isian "Tambah barang" yang dibawa dari langkah 1 (foto dan info) ke langkah 2 (harga). */
@Stable
class DraftBarang {
    /** Uri foto dari galeri. Foto pertama jadi sampul. */
    val foto = mutableStateListOf<String>()
    var nama by mutableStateOf("")
    var kategori by mutableStateOf("")
    var kondisi by mutableIntStateOf(1)
    var deskripsi by mutableStateOf("")
    var harga by mutableStateOf("")
    var deposit by mutableStateOf("")

    /** Kecamatan tempat barang bisa diambil. Bawaan: lokasi yang dipilih di beranda. */
    var lokasi by mutableStateOf(LokasiSaya.nama)

    val langkah1Lengkap: Boolean get() = foto.isNotEmpty() && nama.isNotBlank() && kategori.isNotBlank()
    val hargaAngka: Long? get() = harga.toLongOrNull()?.takeIf { it > 0 }

    /** Kondisi ditulis di depan kelengkapan, misalnya "Kondisi sangat baik. Baterai dua, tas." */
    val kelengkapan: String
        get() = listOf("Kondisi ${pilihanKondisi[kondisi].lowercase()}", deskripsi.trim())
            .filter { it.isNotEmpty() }.joinToString(". ")

    fun kosongkan() {
        foto.clear(); nama = ""; kategori = ""; kondisi = 1; deskripsi = ""; harga = ""; deposit = ""; lokasi = LokasiSaya.nama
    }
}

/** Kerangka dua langkah "Tambah barang": bilah atas, isi bergulir, dan bilah aksi di bawah. */
@Composable
private fun KerangkaTambahBarang(
    judul: String,
    langkah: Int,
    onKembali: () -> Unit,
    aksi: @Composable () -> Unit,
    isi: @Composable () -> Unit,
) {
    Column(Modifier.fillMaxSize().background(Background).imePadding()) {
        BilahAtas(judul, onKembali)
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(PaddingValues(start = 21.dp, end = 21.dp, top = 8.dp, bottom = 21.dp)),
            verticalArrangement = Arrangement.spacedBy(34.dp),
        ) {
            IndikatorLangkah(langkah = langkah, total = 2)
            isi()
        }
        BilahAksi { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { aksi() } }
    }
}

/** E03 langkah 1. [kategori] diambil dari server, jadi pemilik memilih dari daftar yang sama dengan pencarian. */
@Composable
fun TambahBarangScreen(draft: DraftBarang, kategori: List<String>, onKembali: () -> Unit, onLanjut: () -> Unit) {
    val pilihFoto = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(MAKS_FOTO),
    ) { uri: List<Uri> ->
        uri.forEach { if (draft.foto.size < MAKS_FOTO) draft.foto.add(it.toString()) }
    }
    var pilihLokasi by remember { mutableStateOf(false) }
    if (pilihLokasi) {
        PilihKecamatanSheet(
            judul = "Lokasi barang",
            terpilih = draft.lokasi,
            onTutup = { pilihLokasi = false },
            onPilih = { draft.lokasi = it.nama; pilihLokasi = false },
        )
    }

    KerangkaTambahBarang(
        "Tambah barang", 1, onKembali,
        aksi = {
            Tombol("Lanjut ke harga", onClick = onLanjut, aktif = draft.langkah1Lengkap, modifier = Modifier.fillMaxWidth())
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Ceritakan barangmu", style = Teks.Judul, color = TextPrimary)
            Text(
                "Foto yang jelas dan deskripsi jujur membantu penyewa memutuskan.",
                style = Teks.Isi,
                color = TextSecondary,
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Foto barang", style = Teks.Label, color = TextPrimary)
                Text("${draft.foto.size}/$MAKS_FOTO", style = Teks.Keterangan, color = TextTertiary)
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(13.dp)) {
                draft.foto.forEachIndexed { i, uri ->
                    Box(
                        Modifier
                            .size(114.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { draft.foto.removeAt(i) },
                    ) {
                        FotoUrl(uri, Modifier.fillMaxSize())
                        if (i == 0) {
                            Text(
                                "Sampul",
                                style = Teks.Keterangan,
                                color = OnPrimary,
                                modifier = Modifier
                                    .padding(8.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Primary)
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                        Box(
                            Modifier.align(Alignment.TopEnd).padding(8.dp).size(24.dp).clip(CircleShape).background(Color(0x8C121726)),
                            contentAlignment = Alignment.Center,
                        ) { Ikon(R.drawable.ikon_close, OnPrimary, ukuran = 14.dp) }
                    }
                }
                if (draft.foto.size < MAKS_FOTO) {
                    SlotFoto(utama = draft.foto.isEmpty()) {
                        pilihFoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }
                }
            }
            if (draft.foto.isNotEmpty()) Text("Ketuk foto untuk menghapus.", style = Teks.Keterangan, color = TextTertiary)
        }

        Column(verticalArrangement = Arrangement.spacedBy(21.dp)) {
            KolomIsian("Nama barang", draft.nama, { draft.nama = it }, "Contoh: Drone lipat 4K")

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Kategori", style = Teks.Label, color = TextPrimary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    kategori.forEach { k ->
                        Chip(
                            k,
                            terpilih = k == draft.kategori,
                            onClick = { draft.kategori = k },
                            padding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Kondisi", style = Teks.Label, color = TextPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    pilihanKondisi.forEachIndexed { i, label ->
                        Chip(
                            label,
                            terpilih = i == draft.kondisi,
                            onClick = { draft.kondisi = i },
                            padding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Lokasi barang", style = Teks.Label, color = TextPrimary)
                TombolLokasi(draft.lokasi, onClick = { pilihLokasi = true }, tinggi = 44.dp)
                Text(
                    "Penyewa hanya melihat kecamatannya. Alamat lengkap kamu bagikan lewat chat.",
                    style = Teks.Keterangan,
                    color = TextTertiary,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Kelengkapan dan catatan", style = Teks.Label, color = TextPrimary)
                BasicTextField(
                    value = draft.deskripsi,
                    onValueChange = { draft.deskripsi = it.take(BATAS_DESKRIPSI) },
                    textStyle = Teks.Isi.copy(color = TextPrimary),
                    cursorBrush = SolidColor(Primary),
                    decorationBox = { kolom ->
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(110.dp)
                                .kartu(radius = 18.dp)
                                .padding(horizontal = 18.dp, vertical = 16.dp),
                        ) {
                            if (draft.deskripsi.isEmpty()) {
                                Text(
                                    "Isi kelengkapan, kondisi, dan hal yang perlu diketahui penyewa.",
                                    style = Teks.Isi,
                                    color = TextTertiary,
                                )
                            }
                            kolom()
                        }
                    },
                )
                Text(
                    "${draft.deskripsi.length}/$BATAS_DESKRIPSI",
                    style = Teks.Keterangan,
                    color = TextTertiary,
                    modifier = Modifier.align(Alignment.End),
                )
            }
        }
    }
}

@Composable
private fun SlotFoto(utama: Boolean, onClick: () -> Unit) {
    val bentuk = RoundedCornerShape(18.dp)
    Column(
        Modifier
            .size(114.dp)
            .clip(bentuk)
            .background(if (utama) PrimaryContainer else Surface)
            .border(1.5.dp, if (utama) Primary else Outline, bentuk)
            .clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Ikon(R.drawable.ikon_add_a_photo, if (utama) Primary else TextTertiary)
        if (utama) Text("Tambah foto", style = Teks.Label, color = Primary)
    }
}

/** E03 langkah 2. Foto diperkecil di HP, lalu barang dikirim ke server dan langsung terbit. */
@Composable
fun HargaKetersediaanScreen(draft: DraftBarang, onKembali: () -> Unit, onTerbit: () -> Unit) {
    val context = LocalContext.current
    val aksi = rememberAksi()
    val harga = draft.hargaAngka

    KerangkaTambahBarang(
        "Harga dan deposit", 2, onKembali,
        aksi = {
            PesanGalat(aksi.galat)
            Tombol(
                if (aksi.sibuk) "Menerbitkan…" else "Terbitkan barang",
                onClick = {
                    aksi.jalankan({
                        val foto = draft.foto.map { bacaFotoUntukUnggah(context, Uri.parse(it)) }
                        RentechApi.tambahBarang(
                            draft.nama, draft.kategori, harga ?: 0, draft.deposit.toLongOrNull() ?: 0,
                            draft.kelengkapan, draft.lokasi, foto,
                        )
                    }) {
                        draft.kosongkan()
                        onTerbit()
                    }
                },
                aktif = harga != null && !aksi.sibuk,
                modifier = Modifier.fillMaxWidth(),
            )
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Atur harga dan deposit", style = Teks.Judul, color = TextPrimary)
            Text("Penyewa melihat harga ini di halaman barang.", style = Teks.Isi, color = TextSecondary)
        }

        Column(
            Modifier.fillMaxWidth().kartu().padding(21.dp),
            verticalArrangement = Arrangement.spacedBy(21.dp),
        ) {
            KolomIsian(
                "Harga per hari (Rp)", draft.harga, { draft.harga = it.filter(Char::isDigit).take(9) }, "200000",
                keterangan = harga?.let { "${rupiah(it)}/hari" },
                jenisKeyboard = KeyboardType.Number,
            )
            Pemisah()
            KolomIsian(
                "Deposit (Rp)", draft.deposit, { draft.deposit = it.filter(Char::isDigit).take(9) }, "0",
                keterangan = draft.deposit.toLongOrNull()?.let(::rupiah) ?: "Boleh dikosongkan",
                jenisKeyboard = KeyboardType.Number,
            )
        }

        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(21.dp))
                .background(PrimaryContainer)
                .padding(18.dp),
            horizontalArrangement = Arrangement.spacedBy(13.dp),
        ) {
            Ikon(R.drawable.ikon_account_balance_wallet, Primary, ukuran = 22.dp)
            Text(
                "Deposit dikembalikan kepada penyewa setelah barang kembali sesuai kondisi.",
                style = Teks.Isi,
                color = OnPrimaryContainer,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Preview(heightDp = 986, widthDp = 412)
@Composable
private fun TambahBarangPreview() {
    RentechTheme { TambahBarangScreen(DraftBarang(), listOf("Kamera", "Drone", "Proyektor"), {}, {}) }
}

@Preview(heightDp = 917, widthDp = 412)
@Composable
private fun HargaPreview() {
    RentechTheme { HargaKetersediaanScreen(DraftBarang().apply { harga = "200000" }, {}, {}) }
}
