package com.rentech.app.ui.pemilik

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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.rentech.app.data.Pesanan
import com.rentech.app.data.pratinjauBarang
import com.rentech.app.data.pratinjauPesanan
import com.rentech.app.data.rupiah
import com.rentech.app.ui.komponen.GayaTombol
import com.rentech.app.ui.komponen.Kosong
import com.rentech.app.ui.komponen.KontenMuat
import com.rentech.app.ui.komponen.Muat
import com.rentech.app.ui.komponen.muatContoh
import com.rentech.app.ui.komponen.Tombol
import com.rentech.app.ui.theme.Success
import com.rentech.app.ui.theme.SuccessContainer
import com.rentech.app.ui.theme.SurfaceVariant
import com.rentech.app.ui.komponen.Lencana
import com.rentech.app.ui.komponen.NavigasiBawah
import com.rentech.app.ui.komponen.Pemisah
import com.rentech.app.ui.komponen.Segmen
import com.rentech.app.ui.komponen.TabPemilik
import com.rentech.app.ui.komponen.Tombol
import com.rentech.app.ui.komponen.kartu
import com.rentech.app.ui.theme.Background
import com.rentech.app.ui.theme.OnPrimaryContainer
import com.rentech.app.ui.theme.PrimaryContainer
import com.rentech.app.ui.theme.RentechTheme
import com.rentech.app.ui.theme.Teks
import com.rentech.app.ui.theme.TextPrimary
import com.rentech.app.ui.theme.TextSecondary
import com.rentech.app.ui.theme.TextTertiary
import com.rentech.app.ui.theme.Warning
import com.rentech.app.ui.theme.WarningContainer

private val tabPermintaan = listOf("Baru", "Berjalan", "Selesai")

/** E02. Pesanan masuk dari server, dikelompokkan Baru, Berjalan, Selesai. */
@Composable
fun PermintaanScreen(
    data: Muat<DataPemilik>,
    onChat: (Pesanan) -> Unit,
    onBarangKembali: (Pesanan) -> Unit,
    onUlas: (Pesanan) -> Unit,
    onPilihTab: (Int) -> Unit,
) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val d = data.data

    Column(Modifier.fillMaxSize().background(Background)) {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .padding(21.dp),
            verticalArrangement = Arrangement.spacedBy(21.dp),
        ) {
            Text("Permintaan", style = Teks.Display, color = TextPrimary)
            Segmen(
                pilihan = tabPermintaan,
                terpilih = tab,
                onPilih = { tab = it },
                jumlah = listOf(d?.baru?.size?.takeIf { it > 0 }, d?.berjalan?.size?.takeIf { it > 0 }, null),
            )
            KontenMuat(data) { isi ->
                val daftar = when (tab) {
                    0 -> isi.baru
                    1 -> isi.berjalan
                    else -> isi.selesai
                }
                Column(verticalArrangement = Arrangement.spacedBy(21.dp)) {
                    if (daftar.isEmpty()) {
                        Kosong(
                            when (tab) {
                                0 -> "Belum ada permintaan baru"
                                1 -> "Belum ada sewa yang berjalan"
                                else -> "Sewa yang selesai akan muncul di sini"
                            }
                        )
                    }
                    daftar.forEach { p ->
                        KartuPermintaan(
                            p, onBerubah = data::ulang, onChat = { onChat(p) },
                            onBarangKembali = { onBarangKembali(p) }, onUlas = { onUlas(p) },
                        )
                    }
                }
            }
        }
        NavigasiBawah(TabPemilik, terpilih = 2, onPilih = onPilihTab)
    }
}

@Composable
private fun KartuPermintaan(p: Pesanan, onBerubah: () -> Unit, onChat: () -> Unit, onBarangKembali: () -> Unit, onUlas: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .kartu()
            .padding(21.dp),
        verticalArrangement = Arrangement.spacedBy(13.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            BarisPenyewa(p.penyewa, 32.dp, Modifier.weight(1f), p.ratingPenyewa)
            when (p.status) {
                "menunggu_pemilik" -> Lencana("Baru", OnPrimaryContainer, PrimaryContainer)
                "diterima_pemilik" -> Lencana("Serah terima", Warning, WarningContainer)
                "berjalan" -> Lencana("Berjalan", OnPrimaryContainer, PrimaryContainer)
                "sengketa" -> Lencana("Diperiksa tim", Warning, WarningContainer)
                "selesai" -> Lencana("Selesai", Success, SuccessContainer)
                "ditolak_pemilik" -> Lencana("Kamu tolak", TextSecondary, SurfaceVariant)
                else -> Lencana("Dibatalkan", TextSecondary, SurfaceVariant)
            }
        }
        Pemisah()
        RingkasBarang(p.barang.foto, p.barang.nama, rentangPanjang(p))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Biaya sewa", style = Teks.Isi, color = TextSecondary)
            Text(rupiah(p.biayaSewa), style = Teks.IsiTebal, color = TextPrimary)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Pembayaran", style = Teks.Isi, color = TextSecondary)
            Text(
                when {
                    p.tunai -> "Tunai saat serah terima"
                    p.statusDana in setOf("ditahan", "diteruskan") -> "Transfer, dana ditahan Rentech"
                    else -> "Transfer, menunggu bukti"
                },
                style = Teks.Isi,
                color = TextPrimary,
            )
        }
        if (p.status == "sengketa") {
            Text(
                "Laporanmu: ${p.laporanKerusakan.orEmpty()}. Usulan potongan ${rupiah(p.potonganDeposit)}, menunggu keputusan tim Rentech.",
                style = Teks.Keterangan,
                color = TextSecondary,
            )
        }
        if (p.status == "selesai" && p.statusDeposit == "dipotong") {
            Text("Kamu menerima ${rupiah(p.potonganDeposit)} dari deposit untuk kerusakan.", style = Teks.Keterangan, color = TextSecondary)
        }
        when (p.status) {
            "menunggu_pemilik" -> TombolKeputusan(p, onBerubah)
            "berjalan" -> Row(horizontalArrangement = Arrangement.spacedBy(13.dp)) {
                Tombol("Chat", onClick = onChat, gaya = GayaTombol.Garis, tinggi = 44.dp)
                Tombol("Barang sudah kembali", onClick = onBarangKembali, tinggi = 44.dp, modifier = Modifier.weight(1f))
            }
            "selesai" -> if (!p.diulasPemilik) {
                Tombol("Ulas penyewa", onClick = onUlas, gaya = GayaTombol.Lembut, tinggi = 44.dp, modifier = Modifier.fillMaxWidth())
            }
            "diterima_pemilik", "sengketa" ->
                Tombol("Chat penyewa", onClick = onChat, gaya = GayaTombol.Lembut, tinggi = 44.dp, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Preview(heightDp = 917, widthDp = 412)
@Composable
private fun PermintaanPreview() {
    RentechTheme { PermintaanScreen(muatContoh(DataPemilik(pratinjauBarang, listOf(pratinjauPesanan))), {}, {}, {}, {}) }
}
