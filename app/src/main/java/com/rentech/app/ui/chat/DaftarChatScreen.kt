package com.rentech.app.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.rentech.app.data.Percakapan
import com.rentech.app.data.pratinjauBarang
import com.rentech.app.data.pratinjauPemilik
import com.rentech.app.ui.komponen.AvatarUrl
import com.rentech.app.ui.komponen.BilahAtas
import com.rentech.app.ui.komponen.KontenMuat
import com.rentech.app.ui.komponen.Lencana
import com.rentech.app.ui.komponen.Muat
import com.rentech.app.ui.komponen.Pemisah
import com.rentech.app.ui.komponen.kartu
import com.rentech.app.ui.komponen.muatContoh
import com.rentech.app.ui.sewa.tanggalPendek
import com.rentech.app.ui.theme.Background
import com.rentech.app.ui.theme.OnPrimary
import com.rentech.app.ui.theme.Primary
import com.rentech.app.ui.theme.RentechTheme
import com.rentech.app.ui.theme.Teks
import com.rentech.app.ui.theme.TextPrimary
import com.rentech.app.ui.theme.TextSecondary
import com.rentech.app.ui.theme.TextTertiary
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val formatJam = DateTimeFormatter.ofPattern("HH.mm")

/** "09.24" untuk hari ini, atau tanggal untuk yang lebih lama. */
private fun waktuSingkat(iso: String): String {
    val w = OffsetDateTime.parse(iso).atZoneSameInstant(ZoneId.systemDefault())
    return if (w.toLocalDate() == LocalDate.now()) w.format(formatJam) else tanggalPendek(w.toLocalDate())
}

/** Semua percakapan, sebagai penyewa maupun pemilik. Dari sini pemilik membalas pertanyaan sebelum ada pesanan. */
@Composable
fun DaftarChatScreen(daftar: Muat<List<Percakapan>>, onKembali: () -> Unit, onBuka: (Percakapan) -> Unit) {
    Column(Modifier.fillMaxSize().background(Background)) {
        BilahAtas("Pesan", onKembali)
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(start = 21.dp, end = 21.dp, top = 8.dp, bottom = 34.dp),
        ) {
            KontenMuat(
                daftar,
                kosong = { it.isEmpty() },
                judulKosong = "Belum ada percakapan",
                isiKosong = "Buka profil pemilik dari halaman barang untuk mulai bertanya.",
            ) { semua ->
                Column(Modifier.fillMaxWidth().kartu().padding(horizontal = 21.dp)) {
                    semua.forEachIndexed { i, p ->
                        if (i > 0) Pemisah()
                        BarisPercakapan(p) { onBuka(p) }
                    }
                }
            }
        }
    }
}

@Composable
private fun BarisPercakapan(p: Percakapan, onClick: () -> Unit) {
    val baru = p.belumDibaca > 0
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AvatarUrl(p.lawan.foto, p.lawan.nama, 44.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(p.lawan.nama, style = Teks.IsiTebal, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(p.barang.nama, style = Teks.Keterangan, color = TextTertiary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                if (p.keluar) "Kamu: ${p.pesanTerakhir}" else p.pesanTerakhir,
                style = if (baru) Teks.IsiTebal else Teks.Isi,
                color = if (baru) TextPrimary else TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(waktuSingkat(p.waktu), style = Teks.Keterangan, color = TextTertiary)
            if (baru) Lencana("${p.belumDibaca}", OnPrimary, Primary)
        }
    }
}

@Preview(heightDp = 600, widthDp = 412)
@Composable
private fun DaftarChatPreview() {
    val contoh = Percakapan(pratinjauBarang[0], pratinjauPemilik, "Bisa, jam 10 ya.", "2026-12-12T09:00:00+07:00", false, 2)
    RentechTheme { DaftarChatScreen(muatContoh(listOf(contoh)), {}, {}) }
}
