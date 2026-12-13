package com.rentech.app.ui.pemilik

import com.rentech.app.ui.komponen.TombolNotifikasi
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.rentech.app.R
import com.rentech.app.data.Barang
import com.rentech.app.data.Pesanan
import com.rentech.app.data.pratinjauBarang
import com.rentech.app.data.pratinjauPesanan
import com.rentech.app.data.rupiah
import com.rentech.app.ui.komponen.Kosong
import com.rentech.app.ui.komponen.KontenMuat
import com.rentech.app.ui.komponen.Muat
import com.rentech.app.ui.komponen.muatContoh
import com.rentech.app.ui.sewa.tanggalPendek
import com.rentech.app.ui.komponen.GayaTombol
import com.rentech.app.ui.komponen.Ikon
import com.rentech.app.ui.komponen.Lencana
import com.rentech.app.ui.komponen.NavigasiBawah
import com.rentech.app.ui.komponen.TabPemilik
import com.rentech.app.ui.komponen.TautanTeks
import com.rentech.app.ui.komponen.Tombol
import com.rentech.app.ui.komponen.kartu
import com.rentech.app.ui.theme.Background
import com.rentech.app.ui.theme.OnPrimary
import com.rentech.app.ui.theme.OnPrimaryContainer
import com.rentech.app.ui.theme.Primary
import com.rentech.app.ui.theme.PrimaryContainer
import com.rentech.app.ui.theme.RentechTheme
import com.rentech.app.ui.theme.Success
import com.rentech.app.ui.theme.SuccessContainer
import com.rentech.app.ui.theme.SurfaceVariant
import com.rentech.app.ui.theme.Teks
import com.rentech.app.ui.theme.TextPrimary
import com.rentech.app.ui.theme.TextSecondary
import com.rentech.app.ui.theme.TextTertiary
import com.rentech.app.ui.theme.Warning
import com.rentech.app.ui.theme.WarningContainer

/** E01. Ringkasan pemilik dari server: barang miliknya dan pesanan yang perlu dibalas. */
@Composable
fun BerandaPemilikScreen(
    data: Muat<DataPemilik>,
    onTambahBarang: () -> Unit,
    onLihatPermintaan: () -> Unit,
    onNotifikasi: () -> Unit,
    onPendapatan: () -> Unit,
    onPilihTab: (Int) -> Unit,
) {
    Column(Modifier.fillMaxSize().background(Background)) {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .padding(21.dp),
            verticalArrangement = Arrangement.spacedBy(34.dp),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(painterResource(R.drawable.logo_rentech), contentDescription = "Rentech", Modifier.width(97.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Lencana("Mode pemilik", OnPrimaryContainer, PrimaryContainer)
                    TombolNotifikasi(onNotifikasi)
                }
            }

            Text("Sewakan barangmu", style = Teks.Display, color = TextPrimary)

            KontenMuat(data) { d ->
                Column(verticalArrangement = Arrangement.spacedBy(34.dp)) {
                    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(13.dp)) {
                        KotakAngka("${d.barang.count { it.tersedia }}", "Barang aktif", Modifier.weight(1f).fillMaxHeight())
                        KotakAngka("${d.berjalan.size}", "Sewa berjalan", Modifier.weight(1f).fillMaxHeight())
                        KotakAngka(
                            "${d.baru.size}", "Permintaan baru", Modifier.weight(1f).fillMaxHeight(),
                            sorot = true, onClick = onLihatPermintaan,
                        )
                    }

                    Row(
                        Modifier.fillMaxWidth().kartu(radius = 18.dp).clickable(onClick = onPendapatan).padding(18.dp),
                        horizontalArrangement = Arrangement.spacedBy(13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Ikon(R.drawable.ikon_account_balance_wallet, Primary, ukuran = 22.dp)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("Pendapatan", style = Teks.IsiTebal, color = TextPrimary)
                            Text("Lihat yang sudah diterima dan yang masih ditahan", style = Teks.Keterangan, color = TextSecondary)
                        }
                        Ikon(R.drawable.ikon_chevron_right, TextTertiary, ukuran = 20.dp)
                    }

                    if (d.baru.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(13.dp)) {
                            JudulBagian("Perlu dibalas", "Lihat semua", onLihatPermintaan)
                            d.baru.forEach { p -> KartuPerluDibalas(p, onBerubah = data::ulang) }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(13.dp)) {
                        Text("Barang kamu", style = Teks.Judul, color = TextPrimary)
                        if (d.barang.isEmpty()) Kosong("Belum ada barang", "Tambahkan barang pertamamu untuk mulai menyewakan.")
                        d.barang.forEach { KartuBarangSaya(it, d.sewaAktif(it)) }
                        Tombol("Tambah barang", onClick = onTambahBarang, gaya = GayaTombol.Lembut, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }
        NavigasiBawah(TabPemilik, terpilih = 0, onPilih = onPilihTab)
    }
}

@Composable
private fun KotakAngka(
    angka: String,
    label: String,
    modifier: Modifier = Modifier,
    sorot: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val bentuk = RoundedCornerShape(18.dp)
    var m = if (sorot) modifier.clip(bentuk).background(Primary) else modifier.kartu(radius = 18.dp)
    if (onClick != null) m = m.clickable(onClick = onClick)
    Column(m.padding(13.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(angka, style = Teks.Judul, color = if (sorot) OnPrimary else TextPrimary)
        Text(label, style = Teks.Keterangan, color = if (sorot) OnPrimary else TextSecondary)
    }
}

@Composable
private fun JudulBagian(judul: String, aksi: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(judul, style = Teks.Judul, color = TextPrimary)
        TautanTeks(aksi, onClick = onClick)
    }
}

@Composable
private fun KartuPerluDibalas(p: Pesanan, onBerubah: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .kartu()
            .padding(21.dp),
        verticalArrangement = Arrangement.spacedBy(13.dp),
    ) {
        RingkasBarang(p.barang.foto, p.barang.nama, rentangSingkat(p))
        Row(verticalAlignment = Alignment.CenterVertically) {
            BarisPenyewa(p.penyewa, 28.dp, Modifier.weight(1f), p.ratingPenyewa)
            Text(rupiah(p.biayaSewa), style = Teks.IsiTebal, color = TextPrimary)
        }
        TombolKeputusan(p, onBerubah)
    }
}

@Composable
private fun KartuBarangSaya(b: Barang, sewa: Pesanan?) {
    Row(
        Modifier
            .fillMaxWidth()
            .kartu()
            .padding(start = 13.dp, top = 13.dp, bottom = 13.dp, end = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FotoBarang(b.foto, 66.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(b.nama, style = Teks.IsiTebal, color = TextPrimary)
            Text("${rupiah(b.hargaPerHari)}/hari", style = Teks.Keterangan, color = TextSecondary)
            if (sewa != null) {
                val teks = if (sewa.status == "diterima_pemilik") "Dipesan mulai ${tanggalPendek(sewa.tanggalMulai)}"
                else "Disewa sampai ${tanggalPendek(sewa.tanggalSelesai)}"
                Lencana(teks, Warning, WarningContainer)
            } else if (!b.tersedia) {
                Lencana("Disembunyikan", TextSecondary, SurfaceVariant)
            } else {
                Lencana("Tersedia", Success, SuccessContainer)
            }
        }
    }
}

@Preview(heightDp = 1035, widthDp = 412)
@Composable
private fun BerandaPemilikPreview() {
    RentechTheme { BerandaPemilikScreen(muatContoh(DataPemilik(pratinjauBarang, listOf(pratinjauPesanan))), {}, {}, {}, {}, {}) }
}
