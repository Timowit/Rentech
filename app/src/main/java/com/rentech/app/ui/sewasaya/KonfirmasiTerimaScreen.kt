package com.rentech.app.ui.sewasaya

import androidx.compose.ui.platform.LocalContext
import com.rentech.app.data.bacaFotoUntukUnggah
import com.rentech.app.ui.komponen.DeretFoto
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.rentech.app.R
import com.rentech.app.data.Pesanan
import com.rentech.app.data.RentechApi
import com.rentech.app.data.pratinjauPesanan
import com.rentech.app.ui.komponen.FotoUrl
import com.rentech.app.ui.komponen.PesanGalat
import com.rentech.app.ui.komponen.rememberAksi
import com.rentech.app.ui.sewa.tanggalLengkap
import com.rentech.app.ui.komponen.Ikon
import com.rentech.app.ui.komponen.KotakCentang
import com.rentech.app.ui.komponen.Tombol
import com.rentech.app.ui.komponen.kartu
import com.rentech.app.ui.sewa.DraftSewa
import com.rentech.app.ui.sewa.KartuBarangSewa
import com.rentech.app.ui.sewa.KerangkaSewa
import com.rentech.app.ui.sewa.rentangLengkap
import com.rentech.app.ui.theme.OnPrimary
import com.rentech.app.ui.theme.Primary
import com.rentech.app.ui.theme.PrimaryContainer
import com.rentech.app.ui.theme.RentechTheme
import com.rentech.app.ui.theme.Success
import com.rentech.app.ui.theme.SuccessContainer
import com.rentech.app.ui.theme.Teks
import com.rentech.app.ui.theme.TextPrimary
import com.rentech.app.ui.theme.TextSecondary

/** Sama dengan batas file per unggahan di server. */
const val MAKS_FOTO_KONDISI = 6

/** D02. Penyewa mengecek barang lalu mengonfirmasi. Server mengubah sewa jadi berjalan dan meneruskan dana ke pemilik. */
@Composable
fun KonfirmasiTerimaScreen(pesanan: Pesanan, onKembali: () -> Unit, onSelesai: () -> Unit) {
    val b = pesanan.barang
    val periksa = buildList {
        add("Kondisi fisik sesuai foto di aplikasi")
        if (b.kelengkapan.isNotBlank()) add("Kelengkapan sesuai (${b.kelengkapan.replaceFirstChar { it.lowercase() }})")
        add("Menyala dan berfungsi normal saat diuji")
    }
    val tercentang = remember { mutableStateListOf(*Array(periksa.size) { false }) }
    val fotoKondisi = remember { mutableStateListOf<String>() }
    val context = LocalContext.current
    val aksi = rememberAksi()

    KerangkaSewa(
        judul = "Serah terima barang",
        onKembali = onKembali,
        aksi = {
            PesanGalat(aksi.galat)
            Tombol(
                if (aksi.sibuk) "Mengirim…" else "Konfirmasi diterima",
                onClick = {
                    aksi.jalankan({
                        val foto = fotoKondisi.map { bacaFotoUntukUnggah(context, Uri.parse(it)) }
                        RentechApi.konfirmasiDiterima(pesanan.id, foto)
                    }) { onSelesai() }
                },
                modifier = Modifier.fillMaxWidth(),
                aktif = tercentang.all { it } && !aksi.sibuk,
            )
        },
    ) {
        KartuBarangSewa(b) {
            Text("${tanggalLengkap(pesanan.tanggalMulai)} – ${tanggalLengkap(pesanan.tanggalSelesai)}", style = Teks.Keterangan, color = TextSecondary)
        }
        Text(
            if (pesanan.tunai) "Cek barang sebelum menerima, lalu bayar tunai ke pemilik."
            else "Cek barang sebelum menerima. Dana diteruskan ke pemilik setelah kamu mengonfirmasi.",
            style = Teks.Isi,
            color = TextSecondary,
        )
        Column(Modifier.fillMaxWidth().kartu().padding(horizontal = 21.dp, vertical = 13.dp)) {
            Text("Periksa kondisi", style = Teks.IsiTebal, color = TextPrimary)
            periksa.forEachIndexed { i, teks ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { tercentang[i] = !tercentang[i] }
                        .padding(top = 13.dp),
                    horizontalArrangement = Arrangement.spacedBy(13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    KotakCentang(tercentang[i], ukuran = 24.dp, radius = 7.dp)
                    Text(
                        teks,
                        style = Teks.Isi,
                        color = if (tercentang[i]) TextPrimary else TextSecondary,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Bandingkan dengan foto di aplikasi", style = Teks.Label, color = TextPrimary)
            FotoBukti(b.foto, "Foto dari pemilik", Modifier.fillMaxWidth())
        }
        DeretFoto(
            "Foto kondisi saat diterima",
            fotoKondisi,
            maks = MAKS_FOTO_KONDISI,
            keterangan = "Disarankan. Foto ini hanya dilihat tim Rentech kalau ada laporan kerusakan.",
        )
    }
}

@Composable
private fun FotoBukti(foto: Any?, label: String, modifier: Modifier) {
    Box(modifier.height(178.dp).clip(RoundedCornerShape(18.dp))) {
        FotoUrl(foto, Modifier.fillMaxSize())
        Row(
            Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .background(Color(0x8C121726))
                .padding(horizontal = 10.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Ikon(R.drawable.ikon_check_circle_fill, OnPrimary, ukuran = 14.dp)
            Text(label, style = Teks.Keterangan, color = OnPrimary)
        }
    }
}

@Preview(heightDp = 917, widthDp = 412)
@Composable
private fun KonfirmasiTerimaPreview() {
    RentechTheme { KonfirmasiTerimaScreen(pratinjauPesanan, {}, {}) }
}
