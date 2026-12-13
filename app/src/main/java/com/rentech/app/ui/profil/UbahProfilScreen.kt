package com.rentech.app.ui.profil

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.rentech.app.data.Akun
import com.rentech.app.data.RentechApi
import com.rentech.app.data.bacaFotoUntukUnggah
import com.rentech.app.data.pratinjauAkun
import com.rentech.app.ui.komponen.AvatarUrl
import com.rentech.app.ui.komponen.BilahAtas
import com.rentech.app.ui.komponen.KerangkaLayar
import com.rentech.app.ui.komponen.KolomIsian
import com.rentech.app.ui.komponen.PesanGalat
import com.rentech.app.ui.komponen.TautanTeks
import com.rentech.app.ui.komponen.Tombol
import com.rentech.app.ui.komponen.rememberAksi
import com.rentech.app.ui.theme.RentechTheme
import com.rentech.app.ui.theme.Teks
import com.rentech.app.ui.theme.TextPrimary
import com.rentech.app.ui.theme.TextTertiary

/** Foto langsung tersimpan begitu dipilih. Nama dan nomor HP disimpan lewat tombol. */
@Composable
fun UbahProfilScreen(akun: Akun, onKembali: () -> Unit, onFotoBerubah: (Akun) -> Unit, onTersimpan: (Akun) -> Unit) {
    var nama by rememberSaveable { mutableStateOf(akun.nama) }
    var hp by rememberSaveable { mutableStateOf(akun.noHp) }
    val aksi = rememberAksi()
    val aksiFoto = rememberAksi()
    val context = LocalContext.current
    // Sama dengan server: nama yang sudah dicocokkan dengan KTP tidak bisa diganti sendiri.
    val namaTerkunci = akun.statusVerifikasi in setOf("diperiksa", "terverifikasi")
    val pilih = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) aksiFoto.jalankan({ RentechApi.gantiFotoProfil(bacaFotoUntukUnggah(context, uri)) }, onFotoBerubah)
    }

    KerangkaLayar(
        bilahAtas = { BilahAtas("Ubah profil", onKembali) },
        jarakIsi = 21.dp,
        bawah = {
            PesanGalat(aksi.galat)
            Tombol(
                if (aksi.sibuk) "Menyimpan…" else "Simpan",
                onClick = { aksi.jalankan({ RentechApi.ubahProfil(nama, hp) }, onTersimpan) },
                aktif = nama.isNotBlank() && hp.isNotBlank() && (nama.trim() != akun.nama || hp.trim() != akun.noHp) && !aksi.sibuk,
                modifier = Modifier.fillMaxWidth(),
            )
        },
    ) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(13.dp)) {
            AvatarUrl(akun.foto, akun.nama, 110.dp)
            if (aksiFoto.sibuk) {
                Text("Menyimpan foto…", style = Teks.Isi, color = TextTertiary)
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(21.dp)) {
                    TautanTeks(
                        if (akun.foto == null) "Pasang foto" else "Ganti foto",
                        onClick = { pilih.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    )
                    if (akun.foto != null) TautanTeks("Hapus foto", onClick = { aksiFoto.jalankan({ RentechApi.hapusFotoProfil() }, onFotoBerubah) })
                }
            }
            PesanGalat(aksiFoto.galat)
        }
        if (namaTerkunci) {
            Tetap("Nama lengkap", akun.nama, "Sudah dicocokkan dengan KTP. Hubungi tim Rentech lewat Bantuan untuk mengubahnya.")
        } else {
            KolomIsian("Nama lengkap", nama, { nama = it.take(60) }, "Sesuai KTP", keterangan = "Nama dicocokkan saat verifikasi identitas")
        }
        KolomIsian("Nomor HP", hp, { hp = it.take(20) }, "08xx xxxx xxxx", jenisKeyboard = KeyboardType.Phone)
        Tetap("Email", akun.email, "Dipakai untuk masuk, jadi tidak bisa diganti.")
    }
}

@Composable
private fun Tetap(label: String, nilai: String, keterangan: String) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(label, style = Teks.Label, color = TextPrimary)
        Text(nilai, style = Teks.Isi, color = TextPrimary)
        Text(keterangan, style = Teks.Keterangan, color = TextTertiary)
    }
}

@Preview(heightDp = 917, widthDp = 412)
@Composable
private fun UbahProfilPreview() {
    RentechTheme { UbahProfilScreen(pratinjauAkun, {}, {}, {}) }
}
