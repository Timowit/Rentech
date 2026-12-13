package com.rentech.app.ui.jelajah

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.rentech.app.R
import com.rentech.app.data.Barang
import com.rentech.app.data.ProfilPemilik
import com.rentech.app.data.Ulasan
import com.rentech.app.data.teksRating
import com.rentech.app.ui.sewa.tanggalPendek
import java.time.LocalDate
import com.rentech.app.data.pratinjauBarang
import com.rentech.app.data.pratinjauPemilik
import com.rentech.app.ui.komponen.AvatarUrl
import com.rentech.app.ui.komponen.Kosong
import com.rentech.app.ui.komponen.KontenMuat
import com.rentech.app.ui.komponen.Muat
import com.rentech.app.ui.komponen.muatContoh
import androidx.compose.foundation.layout.Spacer
import com.rentech.app.ui.komponen.GayaTombol
import com.rentech.app.ui.komponen.Ikon
import com.rentech.app.ui.komponen.Lencana
import com.rentech.app.ui.komponen.Tombol
import com.rentech.app.ui.komponen.kartu
import com.rentech.app.ui.sewa.KerangkaSewa
import com.rentech.app.ui.theme.RentechTheme
import com.rentech.app.ui.theme.Success
import com.rentech.app.ui.theme.SuccessContainer
import com.rentech.app.ui.theme.Teks
import com.rentech.app.ui.theme.TextPrimary
import com.rentech.app.ui.theme.TextSecondary
import com.rentech.app.ui.theme.TextTertiary
import com.rentech.app.ui.theme.Warning

@Composable
fun ProfilPemilikScreen(
    profil: Muat<ProfilPemilik>,
    onKembali: () -> Unit,
    onBarang: (Barang) -> Unit,
    onKirimPesan: () -> Unit,
) {
    KerangkaSewa(
        judul = "Profil pemilik",
        onKembali = onKembali,
        aksi = {
            Tombol("Kirim pesan ke pemilik", onClick = onKirimPesan, modifier = Modifier.fillMaxWidth(), gaya = GayaTombol.Garis)
        },
    ) {
        KontenMuat(profil) { (pemilik, barang, rating, ulasan) ->
            Column(verticalArrangement = Arrangement.spacedBy(21.dp)) {
                Column(
                    Modifier.fillMaxWidth().kartu().padding(21.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    AvatarUrl(pemilik.foto, pemilik.nama, 89.dp)
                    Text(pemilik.nama, style = Teks.Judul, color = TextPrimary)
                    if (pemilik.terverifikasi) Lencana("Identitas terverifikasi", Success, SuccessContainer)
                    if (rating != null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                            Ikon(R.drawable.ikon_star_fill, Warning, ukuran = 16.dp)
                            Text("${teksRating(rating)} · ${ulasan.size} ulasan", style = Teks.IsiTebal, color = TextPrimary)
                        }
                    }
                    barang.firstOrNull()?.lokasi?.takeIf { it.isNotBlank() }?.let { lokasi ->
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                            Ikon(R.drawable.ikon_location_on, TextTertiary, ukuran = 16.dp)
                            Text(lokasi, style = Teks.Keterangan, color = TextTertiary)
                        }
                    }
                }

                if (pemilik.terverifikasi) {
                    Column(Modifier.fillMaxWidth().kartu().padding(start = 21.dp, end = 21.dp, top = 18.dp, bottom = 8.dp)) {
                        Text("Yang sudah diverifikasi", style = Teks.IsiTebal, color = TextPrimary)
                        BarisVerifikasi(R.drawable.ikon_badge, "KTP dan swafoto")
                        BarisVerifikasi(R.drawable.ikon_mail, "Email")
                        BarisVerifikasi(R.drawable.ikon_smartphone, "Nomor HP")
                    }
                }

                Text("Barang yang disewakan", style = Teks.Judul, color = TextPrimary)
                if (barang.isEmpty()) {
                    Kosong("Belum ada barang", "Pemilik ini belum memasang barang.")
                }
                barang.chunked(2).forEach { baris ->
                    Row(horizontalArrangement = Arrangement.spacedBy(13.dp)) {
                        baris.forEach { b -> KartuBarang(b, onClick = { onBarang(b) }, modifier = Modifier.weight(1f)) }
                        if (baris.size == 1) Spacer(Modifier.weight(1f))
                    }
                }

                Text("Ulasan penyewa", style = Teks.Judul, color = TextPrimary)
                if (ulasan.isEmpty()) Text("Belum ada ulasan.", style = Teks.Isi, color = TextSecondary)
                ulasan.forEach { KartuUlasan(it) }
            }
        }
    }
}

@Composable
internal fun KartuUlasan(u: Ulasan) {
    Column(Modifier.fillMaxWidth().kartu().padding(21.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(u.dari, style = Teks.IsiTebal, color = TextPrimary, modifier = Modifier.weight(1f))
            repeat(u.bintang) { Ikon(R.drawable.ikon_star_fill, Warning, ukuran = 16.dp) }
        }
        if (u.isi.isNotBlank()) Text(u.isi, style = Teks.Isi, color = TextSecondary)
        Text("${u.barang} · ${tanggalPendek(LocalDate.parse(u.tanggal))}", style = Teks.Keterangan, color = TextTertiary)
    }
}

@Composable
private fun BarisVerifikasi(@DrawableRes ikon: Int, label: String) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Ikon(ikon, TextSecondary, ukuran = 20.dp)
        Text(label, style = Teks.Isi, color = TextPrimary, modifier = Modifier.weight(1f))
        Ikon(R.drawable.ikon_check_circle_fill, Success, ukuran = 20.dp)
    }
}

@Preview(heightDp = 1097, widthDp = 412)
@Composable
private fun ProfilPemilikPreview() {
    RentechTheme { ProfilPemilikScreen(muatContoh(ProfilPemilik(pratinjauPemilik, pratinjauBarang)), {}, {}, {}) }
}
