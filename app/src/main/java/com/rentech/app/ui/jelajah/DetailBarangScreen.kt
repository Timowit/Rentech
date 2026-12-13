package com.rentech.app.ui.jelajah

import com.rentech.app.ui.theme.WarningContainer
import com.rentech.app.ui.theme.Warning
import com.rentech.app.ui.komponen.TautanTeks
import com.rentech.app.data.Ulasan
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.platform.LocalContext
import android.content.Intent
import android.content.Context
import com.rentech.app.ui.theme.SurfaceVariant
import com.rentech.app.ui.komponen.PetaOsm
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.rentech.app.R
import kotlinx.coroutines.launch
import com.rentech.app.data.Barang
import com.rentech.app.data.Favorit
import com.rentech.app.data.pratinjauBarang
import com.rentech.app.data.rupiah
import com.rentech.app.data.teksRating
import com.rentech.app.ui.komponen.BilahAksi
import com.rentech.app.ui.komponen.HargaPerHari
import com.rentech.app.ui.komponen.Ikon
import com.rentech.app.ui.komponen.Lencana
import com.rentech.app.ui.komponen.Tombol
import com.rentech.app.ui.komponen.TombolBulat
import com.rentech.app.ui.komponen.WadahIkon
import com.rentech.app.ui.komponen.kartu
import com.rentech.app.ui.komponen.AvatarUrl
import com.rentech.app.ui.komponen.FotoUrl
import com.rentech.app.ui.theme.Background
import com.rentech.app.ui.theme.Error
import com.rentech.app.ui.theme.OnPrimary
import com.rentech.app.ui.theme.OnPrimaryContainer
import com.rentech.app.ui.theme.Outline
import com.rentech.app.ui.theme.Primary
import com.rentech.app.ui.theme.PrimaryContainer
import com.rentech.app.ui.theme.RentechTheme
import com.rentech.app.ui.theme.Success
import com.rentech.app.ui.theme.SuccessContainer
import com.rentech.app.ui.theme.Teks
import com.rentech.app.ui.theme.TextPrimary
import com.rentech.app.ui.theme.TextSecondary
import com.rentech.app.ui.theme.TextTertiary

@Composable
fun DetailBarangScreen(
    barang: Barang,
    onKembali: () -> Unit,
    onPemilik: () -> Unit,
    onPerlindungan: () -> Unit,
    onSewa: () -> Unit,
    onLaporkan: () -> Unit,
    ulasan: List<Ulasan> = emptyList(),
) {
    val context = LocalContext.current
    val disimpan = barang.id in Favorit.id
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize().background(Background)) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Box(Modifier.fillMaxWidth().height(330.dp)) {
                val foto = barang.semuaFoto
                val halaman = rememberPagerState { foto.size.coerceAtLeast(1) }
                HorizontalPager(halaman, Modifier.fillMaxSize()) { i -> FotoUrl(foto.getOrNull(i), Modifier.fillMaxSize()) }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(21.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TombolBulat(R.drawable.ikon_arrow_back, onKembali, ukuranIkon = 22.dp, bergaris = false)
                    Spacer(Modifier.weight(1f))
                    TombolBulat(R.drawable.ikon_share, { bagikan(context, barang) }, ukuranIkon = 22.dp, bergaris = false)
                    TombolBulat(
                        R.drawable.ikon_favorite,
                        onClick = { scope.launch { Favorit.ganti(barang.id) } },
                        ukuranIkon = 22.dp,
                        bergaris = false,
                        warnaIkon = if (disimpan) Error else TextPrimary,
                    )
                }
                if (foto.size > 1) Text(
                    "${halaman.currentPage + 1} / ${foto.size}",
                    style = Teks.Label,
                    color = OnPrimary,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(21.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(Color(0x99121726))
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                )
            }
            Column(
                Modifier.padding(21.dp),
                verticalArrangement = Arrangement.spacedBy(21.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Lencana(barang.kategori, OnPrimaryContainer, PrimaryContainer)
                        if (barang.dipakaiHariIni) Lencana("Sedang disewa", Warning, WarningContainer)
                        else Lencana("Tersedia", Success, SuccessContainer)
                        Lencana("Kondisi ${barang.kondisi.lowercase()}", TextSecondary, SurfaceVariant)
                    }
                    Text(barang.nama, style = Teks.Judul, color = TextPrimary)
                    barang.rating?.let { n ->
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                            Ikon(R.drawable.ikon_star_fill, Warning, ukuran = 16.dp)
                            Text("${teksRating(n)} · ${barang.jumlahUlasan} ulasan", style = Teks.IsiTebal, color = TextPrimary)
                        }
                    }
                    if (barang.dipakaiHariIni) Text("Hari ini sedang dipakai orang lain. Tanggal lain masih bisa kamu pilih.", style = Teks.Keterangan, color = TextSecondary)
                    Text(barang.kelengkapan, style = Teks.Isi, color = TextSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                        Ikon(R.drawable.ikon_location_on, TextTertiary, ukuran = 16.dp)
                        Text("${barang.lokasi} · ${barang.jarak}", style = Teks.Keterangan, color = TextTertiary)
                    }
                }

                Row(
                    Modifier.fillMaxWidth().kartu().padding(horizontal = 21.dp, vertical = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("Harga sewa", style = Teks.Keterangan, color = TextTertiary)
                        HargaPerHari(rupiah(barang.hargaPerHari), gaya = Teks.Judul, gayaSatuan = Teks.Isi)
                    }
                    Box(Modifier.width(1.dp).height(44.dp).background(Outline))
                    Column(Modifier.padding(start = 21.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("Deposit", style = Teks.Keterangan, color = TextTertiary)
                        Text(rupiah(barang.deposit), style = Teks.IsiTebal, color = TextPrimary)
                    }
                }

                Row(
                    Modifier
                        .fillMaxWidth()
                        .kartu()
                        .clickable(onClick = onPemilik)
                        .padding(horizontal = 21.dp, vertical = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AvatarUrl(barang.pemilik.foto, barang.pemilik.nama, 48.dp)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(barang.pemilik.nama, style = Teks.IsiTebal, color = TextPrimary)
                            if (barang.pemilik.terverifikasi) Ikon(R.drawable.ikon_verified_fill, Primary, ukuran = 16.dp)
                        }
                        Text(
                            if (barang.pemilik.terverifikasi) "Pemilik terverifikasi · identitas sudah diperiksa tim Rentech" else "Lihat profil pemilik",
                            style = Teks.Keterangan,
                            color = TextSecondary,
                        )
                    }
                    Ikon(R.drawable.ikon_chevron_right, TextTertiary, ukuran = 20.dp)
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Lokasi barang", style = Teks.JudulBilah, color = TextPrimary)
                    PetaOsm(
                        barang.lat, barang.lon,
                        Modifier.fillMaxWidth().height(178.dp),
                        radiusMeter = 1_200.0,
                        label = barang.lokasi,
                    )
                    Text(
                        "Sekitar ${barang.lokasi}, ${barang.jarak} dari lokasimu. Titik serah terima dibagikan pemilik lewat chat.",
                        style = Teks.Keterangan,
                        color = TextSecondary,
                    )
                }

                Column(
                    Modifier
                        .fillMaxWidth()
                        .kartu()
                        .clickable(onClick = onPerlindungan)
                        .padding(21.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Ikon(R.drawable.ikon_verified_user_fill, Primary, ukuran = 22.dp)
                        Text("Perlindungan Rentech", style = Teks.JudulBilah, color = TextPrimary)
                    }
                    BarisPerlindungan(R.drawable.ikon_lock, "Dana ditahan", "Pembayaranmu disimpan sampai barang kamu terima.")
                    BarisPerlindungan(
                        R.drawable.ikon_account_balance_wallet,
                        "Deposit dikembalikan",
                        "Deposit dikembalikan setelah barang kembali sesuai kondisi.",
                    )
                    BarisPerlindungan(
                        R.drawable.ikon_shield,
                        "Perlindungan kerusakan",
                        "Kerusakan selama sewa ditangani sesuai ketentuan yang tertera.",
                    )
                    BarisPerlindungan(
                        R.drawable.ikon_rate_review,
                        "Ulasan dua arah",
                        "Penyewa dan pemilik saling menilai setelah sewa selesai.",
                    )
                }

                if (ulasan.isNotEmpty()) {
                    Text("Ulasan penyewa", style = Teks.JudulBilah, color = TextPrimary)
                    ulasan.take(5).forEach { KartuUlasan(it) }
                }
                TautanTeks("Laporkan barang ini", onClick = onLaporkan)
            }
        }
        BilahAksi {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(13.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Mulai dari", style = Teks.Keterangan, color = TextTertiary)
                    HargaPerHari(rupiah(barang.hargaPerHari), gaya = Teks.JudulBilah, warna = TextPrimary)
                }
                Tombol("Sewa sekarang", onClick = onSewa, modifier = Modifier.width(200.dp))
            }
        }
    }
}

/** Buka pilihan aplikasi untuk mengirim info barang, misalnya WhatsApp. */
private fun bagikan(context: Context, b: Barang) {
    val kirim = Intent(Intent.ACTION_SEND).setType("text/plain")
        .putExtra(Intent.EXTRA_TEXT, "${b.nama} disewakan ${rupiah(b.hargaPerHari)} per hari di ${b.lokasi}. Cari \"${b.nama}\" di aplikasi Rentech.")
    context.startActivity(Intent.createChooser(kirim, "Bagikan barang"))
}

@Composable
private fun BarisPerlindungan(@DrawableRes ikon: Int, judul: String, isi: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(13.dp)) {
        WadahIkon(ikon, Primary, PrimaryContainer, ukuran = 40.dp, ukuranIkon = 20.dp, radius = 13.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(judul, style = Teks.IsiTebal, color = TextPrimary)
            Text(isi, style = Teks.Keterangan, color = TextSecondary)
        }
    }
}

@Preview(heightDp = 1189, widthDp = 412)
@Composable
private fun DetailPreview() {
    RentechTheme { DetailBarangScreen(pratinjauBarang.first(), {}, {}, {}, {}, {}) }
}
