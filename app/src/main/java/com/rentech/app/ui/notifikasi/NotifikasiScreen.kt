package com.rentech.app.ui.notifikasi

import androidx.annotation.DrawableRes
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.rentech.app.R
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.rentech.app.data.Notifikasi
import com.rentech.app.data.RentechApi
import com.rentech.app.ui.komponen.KontenMuat
import com.rentech.app.ui.komponen.Muat
import com.rentech.app.ui.komponen.muatContoh
import com.rentech.app.ui.sewa.tanggalPendek
import com.rentech.app.ui.theme.Error
import com.rentech.app.ui.theme.ErrorContainer
import java.time.Duration
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.launch
import com.rentech.app.ui.komponen.BilahAtas
import com.rentech.app.ui.komponen.Pemisah
import com.rentech.app.ui.komponen.WadahIkon
import com.rentech.app.ui.komponen.kartu
import com.rentech.app.ui.theme.Background
import com.rentech.app.ui.theme.Primary
import com.rentech.app.ui.theme.PrimaryContainer
import com.rentech.app.ui.theme.RentechTheme
import com.rentech.app.ui.theme.Success
import com.rentech.app.ui.theme.SuccessContainer
import com.rentech.app.ui.theme.Teks
import com.rentech.app.ui.theme.TextPrimary
import com.rentech.app.ui.theme.TextSecondary
import com.rentech.app.ui.theme.TextTertiary
import com.rentech.app.ui.theme.Warning
import com.rentech.app.ui.theme.WarningContainer

/** Layar yang dibuka saat notifikasi diketuk. */
enum class TujuanNotifikasi { SewaSaya, Permintaan, Chat, Ulasan, Tidak }

private enum class Jenis(@DrawableRes val ikon: Int, val warna: Color, val latar: Color) {
    Diterima(R.drawable.ikon_check_circle_fill, Success, SuccessContainer),
    Dana(R.drawable.ikon_account_balance_wallet, Primary, PrimaryContainer),
    Pesan(R.drawable.ikon_chat, Primary, PrimaryContainer),
    Pengingat(R.drawable.ikon_schedule, Warning, WarningContainer),
    Ulasan(R.drawable.ikon_star_fill, Warning, WarningContainer),
    Terverifikasi(R.drawable.ikon_verified_user_fill, Success, SuccessContainer),
    Ditolak(R.drawable.ikon_info, Error, ErrorContainer),
}

/** Nilai `jenis` dan `tujuan` dari server, misalnya "dana" dan "sewa_saya". */
private fun jenis(n: Notifikasi) = Jenis.entries.firstOrNull { it.name.equals(n.jenis, ignoreCase = true) } ?: Jenis.Pesan

private fun tujuan(n: Notifikasi) = when (n.tujuan) {
    "sewa_saya" -> TujuanNotifikasi.SewaSaya
    "permintaan" -> TujuanNotifikasi.Permintaan
    "chat" -> TujuanNotifikasi.Chat
    "ulasan" -> TujuanNotifikasi.Ulasan
    else -> TujuanNotifikasi.Tidak
}

private val formatJam = DateTimeFormatter.ofPattern("HH.mm")

/** "Baru saja", "10 menit lalu", "2 jam lalu", atau tanggal untuk yang lebih lama. */
private fun waktuRelatif(n: Notifikasi): String {
    val dibuat = n.dibuat.atZoneSameInstant(ZoneId.systemDefault())
    val menit = Duration.between(dibuat, ZonedDateTime.now()).toMinutes()
    return when {
        menit < 1 -> "Baru saja"
        menit < 60 -> "$menit menit lalu"
        n.hariIni -> "${menit / 60} jam lalu"
        else -> "${tanggalPendek(dibuat.toLocalDate())} · ${dibuat.format(formatJam)}"
    }
}

/** G03 notifikasi. Diambil dari server; mengetuk satu notifikasi menandainya dibaca. */
@Composable
fun NotifikasiScreen(daftar: Muat<List<Notifikasi>>, onKembali: () -> Unit, onBuka: (TujuanNotifikasi) -> Unit) {
    val scope = rememberCoroutineScope()
    // Ditandai dibaca di HP dulu supaya titik biru langsung hilang; server menyusul.
    val dibacaLokal = remember { mutableStateListOf<Int>() }
    var semuaDibaca by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(Background)) {
        BilahAtas("Notifikasi", onKembali)
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(start = 21.dp, end = 21.dp, top = 8.dp, bottom = 34.dp),
            verticalArrangement = Arrangement.spacedBy(13.dp),
        ) {
            KontenMuat(
                daftar,
                kosong = { it.isEmpty() },
                judulKosong = "Belum ada notifikasi",
                isiKosong = "Kabar soal pesanan dan verifikasi akan muncul di sini.",
            ) { semua ->
                fun baru(n: Notifikasi) = !n.dibaca && !semuaDibaca && n.id !in dibacaLokal
                Column(verticalArrangement = Arrangement.spacedBy(13.dp)) {
                    listOf(true, false).forEach { hariIni ->
                        val isi = semua.filter { it.hariIni == hariIni }
                        if (isi.isEmpty()) return@forEach
                        Row(
                            Modifier.fillMaxWidth().padding(top = if (hariIni) 0.dp else 21.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(if (hariIni) "Hari ini" else "Sebelumnya", style = Teks.IsiTebal, color = TextPrimary)
                            if (hariIni && semua.any(::baru)) {
                                Text(
                                    "Tandai semua dibaca",
                                    style = Teks.IsiTebal,
                                    color = Primary,
                                    modifier = Modifier.clickable {
                                        semuaDibaca = true
                                        scope.launch { runCatching { RentechApi.tandaiSemuaDibaca() } }
                                    },
                                )
                            }
                        }
                        Column(Modifier.fillMaxWidth().kartu().padding(horizontal = 21.dp)) {
                            isi.forEachIndexed { i, n ->
                                if (i > 0) Pemisah()
                                BarisNotifikasi(n, baru = baru(n)) {
                                    if (baru(n)) {
                                        dibacaLokal.add(n.id)
                                        scope.launch { runCatching { RentechApi.tandaiDibaca(n.id) } }
                                    }
                                    onBuka(tujuan(n))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BarisNotifikasi(n: Notifikasi, baru: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 21.dp),
        horizontalArrangement = Arrangement.spacedBy(13.dp),
    ) {
        val j = jenis(n)
        WadahIkon(j.ikon, j.warna, j.latar, ukuran = 40.dp, ukuranIkon = 20.dp, radius = 12.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(n.judul, style = Teks.IsiTebal, color = TextPrimary)
            Text(n.isi, style = Teks.Label.copy(fontWeight = Teks.Isi.fontWeight), color = TextSecondary)
            Text(waktuRelatif(n), style = Teks.Keterangan, color = TextTertiary)
        }
        Box(Modifier.size(8.dp), contentAlignment = Alignment.Center) {
            if (baru) Box(Modifier.size(8.dp).clip(CircleShape).background(Primary))
        }
    }
}

@Preview(heightDp = 917, widthDp = 412)
@Composable
private fun NotifikasiPreview() {
    val contoh = Notifikasi(1, "diterima", "Pemilik menerima pesananmu", "Kamera mirrorless · 12 – 15 Des", "2026-11-29T09:00:00+07:00", true, "sewa_saya", false)
    RentechTheme { NotifikasiScreen(muatContoh(listOf(contoh)), {}, {}) }
}
