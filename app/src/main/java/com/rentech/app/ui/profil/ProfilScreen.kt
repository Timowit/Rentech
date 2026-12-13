package com.rentech.app.ui.profil

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.rentech.app.R
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.Color
import com.rentech.app.data.Akun
import com.rentech.app.data.RentechApi
import com.rentech.app.data.pratinjauAkun
import com.rentech.app.ui.komponen.AvatarUrl
import com.rentech.app.ui.komponen.KontenMuat
import com.rentech.app.ui.komponen.Muat
import com.rentech.app.ui.komponen.PesanGalat
import com.rentech.app.ui.komponen.muatContoh
import com.rentech.app.ui.komponen.rememberAksi
import com.rentech.app.ui.theme.ErrorContainer
import com.rentech.app.ui.theme.SurfaceVariant
import com.rentech.app.ui.theme.Warning
import com.rentech.app.ui.theme.WarningContainer
import kotlinx.coroutines.launch
import com.rentech.app.ui.komponen.Ikon
import com.rentech.app.ui.komponen.NavigasiBawah
import com.rentech.app.ui.komponen.Pemisah
import com.rentech.app.ui.komponen.Segmen
import com.rentech.app.ui.komponen.TabPemilik
import com.rentech.app.ui.komponen.TabPenyewa
import com.rentech.app.ui.komponen.WadahIkon
import com.rentech.app.ui.komponen.kartu
import com.rentech.app.ui.onboarding.Peran
import com.rentech.app.ui.theme.Background
import com.rentech.app.ui.theme.Error
import com.rentech.app.ui.theme.Primary
import com.rentech.app.ui.theme.PrimaryContainer
import com.rentech.app.ui.theme.RentechTheme
import com.rentech.app.ui.theme.Success
import com.rentech.app.ui.theme.SuccessContainer
import com.rentech.app.ui.theme.Teks
import com.rentech.app.ui.theme.TextPrimary
import com.rentech.app.ui.theme.TextSecondary
import com.rentech.app.ui.theme.TextTertiary

/** G01. Profil dari server. Ganti peran disimpan ke akun, jadi aplikasi yang dibuka lagi tetap di peran itu. */
@Composable
fun ProfilScreen(
    akun: Muat<Akun>,
    peran: Peran,
    onGantiPeran: (Akun) -> Unit,
    onRiwayat: () -> Unit,
    onPesan: () -> Unit,
    onTersimpan: () -> Unit,
    onVerifikasi: () -> Unit,
    onBantuan: () -> Unit,
    onPengaturan: () -> Unit,
    onKeluar: () -> Unit,
    onPilihTab: (Int) -> Unit,
) {
    val aksi = rememberAksi()
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize().background(Background)) {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .padding(PaddingValues(start = 21.dp, end = 21.dp, top = 34.dp, bottom = 21.dp)),
            verticalArrangement = Arrangement.spacedBy(21.dp),
        ) {
            KontenMuat(akun) { a ->
                Column(verticalArrangement = Arrangement.spacedBy(21.dp)) {
                    Column(
                        Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(13.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        AvatarUrl(a.foto, a.nama, 89.dp, Modifier.clickable(onClick = onPengaturan))
                        Text(a.nama, style = Teks.Judul, color = TextPrimary)
                        Text(a.email, style = Teks.Keterangan, color = TextSecondary)
                        LencanaVerifikasi(a.statusVerifikasi)
                    }

                    Column(
                        Modifier.fillMaxWidth().kartu().padding(21.dp),
                        verticalArrangement = Arrangement.spacedBy(13.dp),
                    ) {
                        Text("Peran aktif", style = Teks.IsiTebal, color = TextPrimary)
                        Segmen(
                            pilihan = listOf("Penyewa", "Pemilik"),
                            terpilih = peran.ordinal,
                            onPilih = { i ->
                                val baru = if (i == 1) "pemilik" else "penyewa"
                                if (baru != a.peranAktif) aksi.jalankan({ RentechApi.gantiPeran(baru) }, onGantiPeran)
                            },
                        )
                        Text(
                            if (aksi.sibuk) "Memindahkan peran…" else "Satu akun, dua peran. Pindah peran mengubah beranda dan menu bawah.",
                            style = Teks.Keterangan,
                            color = TextSecondary,
                        )
                        PesanGalat(aksi.galat)
                    }

                    Column(Modifier.fillMaxWidth().kartu().padding(horizontal = 21.dp, vertical = 5.dp)) {
                        if (!a.terverifikasi && a.statusVerifikasi != "diperiksa") {
                            BarisMenu(R.drawable.ikon_badge, "Verifikasi identitas", onVerifikasi)
                            Pemisah()
                        }
                        BarisMenu(R.drawable.ikon_chat, "Pesan", onPesan)
                        Pemisah()
                        BarisMenu(R.drawable.ikon_history, "Riwayat sewa", onRiwayat)
                        Pemisah()
                        BarisMenu(R.drawable.ikon_favorite, "Barang tersimpan", onTersimpan)
                        Pemisah()
                        BarisMenu(R.drawable.ikon_settings, "Pengaturan", onPengaturan)
                        Pemisah()
                        BarisMenu(R.drawable.ikon_help, "Bantuan", onBantuan)
                    }
                }
            }

            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(13.dp))
                    .clickable {
                        scope.launch {
                            RentechApi.keluar()
                            onKeluar()
                        }
                    }
                    .padding(vertical = 13.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Ikon(R.drawable.ikon_logout, Error, ukuran = 20.dp)
                Text("Keluar", style = Teks.IsiTebal, color = Error)
            }
        }
        NavigasiBawah(
            tab = if (peran == Peran.Pemilik) TabPemilik else TabPenyewa,
            terpilih = 3,
            onPilih = onPilihTab,
        )
    }
}

@Composable
private fun LencanaVerifikasi(status: String) {
    val (ikon, warna, latar, teks) = when (status) {
        "terverifikasi" -> Empat(R.drawable.ikon_verified_fill, Success, SuccessContainer, "Identitas terverifikasi")
        "diperiksa" -> Empat(R.drawable.ikon_schedule, Warning, WarningContainer, "Identitas sedang diperiksa")
        "ditolak" -> Empat(R.drawable.ikon_info, Error, ErrorContainer, "Verifikasi belum berhasil")
        else -> Empat(R.drawable.ikon_info, TextSecondary, SurfaceVariant, "Identitas belum diverifikasi")
    }
    Row(
        Modifier
            .clip(RoundedCornerShape(13.dp))
            .background(latar)
            .padding(start = 10.dp, end = 12.dp, top = 5.dp, bottom = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Ikon(ikon, warna, ukuran = 16.dp)
        Text(teks, style = Teks.Label, color = warna)
    }
}

private data class Empat(@DrawableRes val ikon: Int, val warna: Color, val latar: Color, val teks: String)

@Composable
internal fun BarisMenu(@DrawableRes ikon: Int, label: String, onClick: () -> Unit, keterangan: String? = null) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 13.dp),
        horizontalArrangement = Arrangement.spacedBy(13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        WadahIkon(ikon, Primary, PrimaryContainer, ukuran = 40.dp, ukuranIkon = 20.dp, radius = 13.dp)
        Column(Modifier.weight(1f)) {
            Text(label, style = Teks.IsiTebal, color = TextPrimary)
            if (keterangan != null) Text(keterangan, style = Teks.Keterangan, color = TextTertiary)
        }
        Ikon(R.drawable.ikon_chevron_right, TextTertiary, ukuran = 20.dp)
    }
}

@Preview(heightDp = 917, widthDp = 412)
@Composable
private fun ProfilPreview() {
    RentechTheme { ProfilScreen(muatContoh(pratinjauAkun), Peran.Penyewa, {}, {}, {}, {}, {}, {}, {}, {}, {}) }
}
