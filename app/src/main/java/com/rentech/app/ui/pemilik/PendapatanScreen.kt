package com.rentech.app.ui.pemilik

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.rentech.app.R
import com.rentech.app.data.BarisPendapatan
import com.rentech.app.data.Pendapatan
import com.rentech.app.data.rupiah
import com.rentech.app.ui.komponen.BilahAtas
import com.rentech.app.ui.komponen.KerangkaLayar
import com.rentech.app.ui.komponen.Kosong
import com.rentech.app.ui.komponen.KontenMuat
import com.rentech.app.ui.komponen.KotakInfo
import com.rentech.app.ui.komponen.Lencana
import com.rentech.app.ui.komponen.Muat
import com.rentech.app.ui.komponen.TautanTeks
import com.rentech.app.ui.komponen.kartu
import com.rentech.app.ui.komponen.muatContoh
import com.rentech.app.ui.sewa.tanggalPendek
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
import java.time.LocalDate

/** Pendapatan pemilik dari server: yang sudah diterima, yang masih ditahan, dan rincian per sewa. */
@Composable
fun PendapatanScreen(data: Muat<Pendapatan>, onKembali: () -> Unit, onHubungiTim: () -> Unit) {
    KerangkaLayar(bilahAtas = { BilahAtas("Pendapatan", onKembali) }, jarakIsi = 21.dp) {
        KontenMuat(data) { d ->
            Column(verticalArrangement = Arrangement.spacedBy(21.dp)) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(21.dp))
                        .background(Primary)
                        .padding(21.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Text("Sudah kamu terima", style = Teks.Keterangan, color = OnPrimary)
                    Text(rupiah(d.diterima), style = Teks.Display, color = OnPrimary)
                    Text("Bulan ini ${rupiah(d.bulanIni)}", style = Teks.Isi, color = OnPrimary)
                }
                Row(
                    Modifier.fillMaxWidth().kartu(radius = 18.dp).padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("Ditahan Rentech", style = Teks.IsiTebal, color = TextPrimary)
                        Text("Diteruskan setelah penyewa menerima barang", style = Teks.Keterangan, color = TextSecondary)
                    }
                    Text(rupiah(d.ditahan), style = Teks.JudulBilah, color = TextPrimary)
                }
                KotakInfo(
                    R.drawable.ikon_account_balance_wallet,
                    "Biaya layanan milik Rentech dan deposit milik penyewa, kecuali dipotong untuk kerusakan. " +
                        "Pencairan transfer ke rekeningmu diatur tim Rentech.",
                    warna = OnPrimaryContainer,
                    latar = PrimaryContainer,
                )
                TautanTeks("Atur rekening pencairan lewat Hubungi tim", onClick = onHubungiTim)

                Text("Rincian sewa", style = Teks.Judul, color = TextPrimary)
                if (d.rincian.isEmpty()) Kosong("Belum ada pendapatan", "Sewa yang sudah dibayar akan muncul di sini.")
                d.rincian.forEach { BarisRincian(it) }
            }
        }
    }
}

@Composable
private fun BarisRincian(b: BarisPendapatan) {
    Column(
        Modifier.fillMaxWidth().kartu(radius = 18.dp).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(b.barang, style = Teks.IsiTebal, color = TextPrimary, modifier = Modifier.weight(1f))
            Text(rupiah(b.jumlah), style = Teks.IsiTebal, color = TextPrimary)
        }
        Text(
            "${b.penyewa} · ${tanggalPendek(LocalDate.parse(b.mulai))} – ${tanggalPendek(LocalDate.parse(b.selesai))}",
            style = Teks.Keterangan,
            color = TextSecondary,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (b.status == "diterima") Lencana("Diterima", Success, SuccessContainer)
            else Lencana("Ditahan", TextSecondary, SurfaceVariant)
            Text(b.keterangan, style = Teks.Keterangan, color = TextTertiary, modifier = Modifier.weight(1f))
        }
    }
}

@Preview(heightDp = 917, widthDp = 412)
@Composable
private fun PendapatanPreview() {
    val contoh = Pendapatan(
        diterima = 1_050_000, ditahan = 425_000, bulanIni = 1_050_000,
        rincian = listOf(
            BarisPendapatan(2, "Drone lipat 4K", "Penyewa contoh", "2026-12-20", "2026-12-22", 425_000, "ditahan", "Ditahan Rentech sampai barang diterima penyewa"),
            BarisPendapatan(1, "Kamera mirrorless", "Penyewa contoh", "2026-12-12", "2026-12-15", 1_050_000, "diterima", "Tunai saat serah terima"),
        ),
    )
    RentechTheme { PendapatanScreen(muatContoh(contoh), {}, {}) }
}
