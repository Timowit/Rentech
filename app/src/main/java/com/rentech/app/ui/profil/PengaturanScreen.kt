package com.rentech.app.ui.profil

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.rentech.app.BuildConfig
import com.rentech.app.R
import com.rentech.app.data.Akun
import com.rentech.app.data.PengaturanNotifikasi
import com.rentech.app.data.pratinjauAkun
import com.rentech.app.ui.komponen.AvatarUrl
import com.rentech.app.ui.komponen.BilahAtas
import com.rentech.app.ui.komponen.Ikon
import com.rentech.app.ui.komponen.KerangkaLayar
import com.rentech.app.ui.komponen.KontenMuat
import com.rentech.app.ui.komponen.Muat
import com.rentech.app.ui.komponen.Pemisah
import com.rentech.app.ui.komponen.TautanTeks
import com.rentech.app.ui.komponen.kartu
import com.rentech.app.ui.komponen.muatContoh
import com.rentech.app.ui.theme.OnPrimary
import com.rentech.app.ui.theme.Outline
import com.rentech.app.ui.theme.Primary
import com.rentech.app.ui.theme.RentechTheme
import com.rentech.app.ui.theme.SurfaceVariant
import com.rentech.app.ui.theme.Teks
import com.rentech.app.ui.theme.TextPrimary
import com.rentech.app.ui.theme.TextSecondary
import com.rentech.app.ui.theme.TextTertiary
import kotlinx.coroutines.launch

/** Pengaturan akun, notifikasi HP, dan info aplikasi. */
@Composable
fun PengaturanScreen(
    akun: Muat<Akun>,
    onKembali: () -> Unit,
    onUbahProfil: () -> Unit,
    onGantiSandi: () -> Unit,
    onRekening: () -> Unit,
    onSyarat: () -> Unit,
    onHapusAkun: () -> Unit,
) {
    KerangkaLayar(bilahAtas = { BilahAtas("Pengaturan", onKembali) }, jarakIsi = 21.dp) {
        KontenMuat(akun) { a ->
            Column(verticalArrangement = Arrangement.spacedBy(21.dp)) {
                Row(
                    Modifier.fillMaxWidth().kartu().clickable(onClick = onUbahProfil).padding(21.dp),
                    horizontalArrangement = Arrangement.spacedBy(13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AvatarUrl(a.foto, a.nama, 55.dp)
                    Column(Modifier.weight(1f)) {
                        Text(a.nama, style = Teks.IsiTebal, color = TextPrimary)
                        Text(a.email, style = Teks.Keterangan, color = TextSecondary)
                        Text(a.noHp, style = Teks.Keterangan, color = TextSecondary)
                    }
                    Ikon(R.drawable.ikon_chevron_right, TextTertiary, ukuran = 20.dp)
                }
                Bagian("Akun") {
                    BarisMenu(R.drawable.ikon_person, "Ubah profil", onUbahProfil, "Foto, nama, dan nomor HP")
                    Pemisah()
                    BarisMenu(R.drawable.ikon_lock, "Ganti kata sandi", onGantiSandi)
                    Pemisah()
                    BarisMenu(
                        R.drawable.ikon_account_balance_wallet, "Rekening pencairan", onRekening,
                        a.rekening?.let { "${it.bank} berakhiran ${it.nomor.takeLast(4)}" } ?: "Belum diisi",
                    )
                }
            }
        }
        BagianNotifikasi()
        Bagian("Lainnya") {
            BarisMenu(R.drawable.ikon_shield, "Syarat dan privasi", onSyarat)
            Pemisah()
            BarisMenu(R.drawable.ikon_close, "Hapus akun", onHapusAkun)
        }
        Text("Rentech versi ${BuildConfig.VERSION_NAME}", style = Teks.Keterangan, color = TextTertiary)
    }
}

@Composable
private fun Bagian(judul: String, isi: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(judul, style = Teks.IsiTebal, color = TextPrimary)
        Column(Modifier.fillMaxWidth().kartu().padding(horizontal = 21.dp, vertical = 5.dp)) { isi() }
    }
}

@Composable
private fun BagianNotifikasi() {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var diizinkan by remember { mutableStateOf(NotificationManagerCompat.from(context).areNotificationsEnabled()) }
    // Dicek ulang setelah kembali dari pengaturan HP.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { diizinkan = NotificationManagerCompat.from(context).areNotificationsEnabled() }

    Bagian("Notifikasi HP") {
        BarisSakelar(
            "Pesanan dan pembayaran", "Permintaan sewa, dana, pengingat, dan verifikasi",
            PengaturanNotifikasi.pesanan && diizinkan, diizinkan,
        ) { scope.launch { PengaturanNotifikasi.aturPesanan(it) } }
        Pemisah()
        BarisSakelar("Pesan chat", "Pesan baru dari pemilik atau penyewa", PengaturanNotifikasi.chat && diizinkan, diizinkan) {
            scope.launch { PengaturanNotifikasi.aturChat(it) }
        }
        if (!diizinkan) {
            Pemisah()
            Column(Modifier.padding(vertical = 13.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("Notifikasi Rentech dimatikan di HP ini.", style = Teks.Keterangan, color = TextSecondary)
                TautanTeks("Buka pengaturan HP", onClick = {
                    context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
                })
            }
        }
    }
}

@Composable
private fun BarisSakelar(judul: String, keterangan: String, nyala: Boolean, aktif: Boolean, onUbah: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 13.dp),
        horizontalArrangement = Arrangement.spacedBy(13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(judul, style = Teks.IsiTebal, color = TextPrimary)
            Text(keterangan, style = Teks.Keterangan, color = TextTertiary)
        }
        Switch(
            checked = nyala, onCheckedChange = onUbah, enabled = aktif,
            colors = SwitchDefaults.colors(
                checkedThumbColor = OnPrimary, checkedTrackColor = Primary,
                uncheckedThumbColor = TextTertiary, uncheckedTrackColor = SurfaceVariant, uncheckedBorderColor = Outline,
            ),
        )
    }
}

@Preview(heightDp = 1100, widthDp = 412)
@Composable
private fun PengaturanPreview() {
    RentechTheme { PengaturanScreen(muatContoh(pratinjauAkun), {}, {}, {}, {}, {}, {}) }
}
