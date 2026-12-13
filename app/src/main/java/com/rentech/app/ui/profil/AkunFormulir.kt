package com.rentech.app.ui.profil

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.rentech.app.data.Akun
import com.rentech.app.data.Rekening
import com.rentech.app.data.RentechApi
import com.rentech.app.ui.komponen.BilahAtas
import com.rentech.app.ui.komponen.DialogKonfirmasi
import com.rentech.app.ui.komponen.GayaTombol
import com.rentech.app.ui.komponen.KerangkaLayar
import com.rentech.app.ui.komponen.KolomIsian
import com.rentech.app.ui.komponen.PesanGalat
import com.rentech.app.ui.komponen.Tombol
import com.rentech.app.ui.komponen.kartu
import com.rentech.app.ui.komponen.rememberAksi
import com.rentech.app.ui.login.SyaratSandi
import com.rentech.app.ui.theme.RentechTheme
import com.rentech.app.ui.theme.Success
import com.rentech.app.ui.theme.Teks
import com.rentech.app.ui.theme.TextPrimary
import com.rentech.app.ui.theme.TextSecondary

@Composable
fun GantiSandiScreen(onKembali: () -> Unit) {
    // Tidak disimpan di rememberSaveable supaya kata sandi tidak tertulis di penyimpanan sistem.
    var lama by remember { mutableStateOf("") }
    var baru by remember { mutableStateOf("") }
    var ulangi by remember { mutableStateOf("") }
    var berhasil by rememberSaveable { mutableStateOf(false) }
    val aksi = rememberAksi()
    val cukupPanjang = baru.length >= 8
    val hurufDanAngka = baru.any(Char::isLetter) && baru.any(Char::isDigit)
    val sama = baru.isNotEmpty() && baru == ulangi

    KerangkaLayar(
        bilahAtas = { BilahAtas("Ganti kata sandi", onKembali) },
        jarakIsi = 21.dp,
        bawah = {
            PesanGalat(aksi.galat)
            if (berhasil) {
                Tombol("Selesai", onClick = onKembali, modifier = Modifier.fillMaxWidth())
            } else {
                Tombol(
                    if (aksi.sibuk) "Menyimpan…" else "Simpan kata sandi",
                    onClick = { aksi.jalankan({ RentechApi.gantiSandi(lama, baru) }) { berhasil = true } },
                    aktif = lama.isNotEmpty() && cukupPanjang && hurufDanAngka && sama && !aksi.sibuk,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
    ) {
        if (berhasil) {
            Text("Kata sandi sudah diganti", style = Teks.Judul, color = Success)
            Text("HP lain yang memakai akun ini sudah keluar. Pakai kata sandi baru untuk masuk lagi.", style = Teks.Isi, color = TextSecondary)
        } else {
            KolomIsian("Kata sandi lama", lama, { lama = it }, "Kata sandi sekarang", sandi = true, keterangan = "Lupa? Keluar dulu, lalu pilih Lupa kata sandi di layar Masuk.")
            KolomIsian("Kata sandi baru", baru, { baru = it }, "Minimal 8 karakter", sandi = true)
            KolomIsian("Ulangi kata sandi baru", ulangi, { ulangi = it }, "Ketik sekali lagi", sandi = true)
            Column(
                Modifier.fillMaxWidth().kartu(radius = 18.dp).padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SyaratSandi("Minimal 8 karakter", cukupPanjang)
                SyaratSandi("Mengandung huruf dan angka", hurufDanAngka)
                SyaratSandi("Kedua kata sandi sama", sama)
            }
        }
    }
}

@Composable
fun RekeningScreen(awal: Rekening?, onKembali: () -> Unit, onTersimpan: (Akun) -> Unit) {
    var bank by rememberSaveable { mutableStateOf(awal?.bank.orEmpty()) }
    var nomor by rememberSaveable { mutableStateOf(awal?.nomor.orEmpty()) }
    var atasNama by rememberSaveable { mutableStateOf(awal?.atasNama.orEmpty()) }
    val aksi = rememberAksi()
    KerangkaLayar(
        bilahAtas = { BilahAtas("Rekening pencairan", onKembali) },
        jarakIsi = 21.dp,
        bawah = {
            PesanGalat(aksi.galat)
            Tombol(
                if (aksi.sibuk) "Menyimpan…" else "Simpan rekening",
                onClick = { aksi.jalankan({ RentechApi.simpanRekening(Rekening(bank, nomor, atasNama)) }, onTersimpan) },
                aktif = bank.isNotBlank() && nomor.length >= 6 && atasNama.isNotBlank() && !aksi.sibuk,
                modifier = Modifier.fillMaxWidth(),
            )
        },
    ) {
        Text(
            "Rentech mengirim uang sewa, deposit, dan pengembalian dana ke sini. Periksa nomornya baik-baik sebelum disimpan.",
            style = Teks.Isi, color = TextSecondary,
        )
        KolomIsian("Bank atau dompet digital", bank, { bank = it.take(40) }, "Contoh: BCA, BRI, DANA")
        KolomIsian("Nomor rekening", nomor, { nomor = it.filter(Char::isDigit).take(20) }, "Hanya angka", jenisKeyboard = KeyboardType.Number)
        KolomIsian("Atas nama", atasNama, { atasNama = it.take(60) }, "Sesuai buku tabungan atau akun")
    }
}

@Composable
fun HapusAkunScreen(onKembali: () -> Unit, onTerhapus: () -> Unit) {
    var sandi by remember { mutableStateOf("") }
    var tanya by remember { mutableStateOf(false) }
    val aksi = rememberAksi()
    if (tanya) {
        DialogKonfirmasi(
            judul = "Hapus akun selamanya?",
            isi = "Akun dan data pribadimu dihapus dan tidak bisa dikembalikan.",
            teksYa = "Hapus akun",
            onYa = { aksi.jalankan({ RentechApi.hapusAkun(sandi) }) { onTerhapus() } },
            onTutup = { tanya = false },
        )
    }
    KerangkaLayar(
        bilahAtas = { BilahAtas("Hapus akun", onKembali) },
        jarakIsi = 21.dp,
        bawah = {
            PesanGalat(aksi.galat)
            Tombol(
                if (aksi.sibuk) "Menghapus…" else "Hapus akun",
                onClick = { tanya = true },
                gaya = GayaTombol.Garis,
                aktif = sandi.isNotEmpty() && !aksi.sibuk,
                modifier = Modifier.fillMaxWidth(),
            )
        },
    ) {
        Text("Yang terjadi kalau akun dihapus", style = Teks.Judul, color = TextPrimary)
        Text(
            "Nama, email, nomor HP, rekening, foto profil, dan foto KTP dihapus. Barangmu tidak tampil lagi.\n\n" +
                "Riwayat sewa, chat, dan ulasan tetap ada untuk orang yang bertransaksi denganmu, tanpa namamu.\n\n" +
                "Akun belum bisa dihapus selama masih ada sewa berjalan atau uang yang belum ditransfer ke kamu.",
            style = Teks.Isi, color = TextSecondary,
        )
        KolomIsian("Kata sandi", sandi, { sandi = it }, "Untuk memastikan ini kamu", sandi = true)
    }
}

private val isiSyarat = listOf(
    "Siapa yang boleh menyewa" to
        "Penyewa dan pemilik harus memakai identitas asli dan lolos verifikasi KTP sebelum bertransaksi. Satu orang memakai satu akun.",
    "Pembayaran" to
        "Transfer ditahan Rentech dan menjadi hak pemilik setelah penyewa mengonfirmasi barang diterima. Pembayaran tunai dilakukan langsung antara penyewa dan pemilik. Rentech mengenakan biaya layanan yang tertera di ringkasan sewa.",
    "Deposit dan kerusakan" to
        "Deposit kembali setelah barang dikembalikan dalam kondisi baik. Kalau pemilik melaporkan kerusakan, tim Rentech memeriksa foto dan memutuskan potongannya, paling banyak sebesar deposit.",
    "Pembatalan" to
        "Penyewa bisa membatalkan sendiri sebelum mengirim bukti transfer. Setelah itu, hubungi tim Rentech lewat Bantuan.",
    "Yang dilarang" to
        "Memasang barang curian, palsu, atau bukan milik sendiri; memakai identitas orang lain; dan meminta pembayaran transfer di luar aplikasi. Barang atau akun yang melanggar bisa ditutup.",
    "Data yang kami simpan" to
        "Nama, email, nomor HP, rekening pencairan, foto KTP dan swafoto, pesanan, chat, ulasan, dan foto barang. Lokasi HP hanya dipakai untuk menghitung jarak dan tidak dikirim, kecuali kamu membagikannya di chat.",
    "Siapa yang bisa melihatnya" to
        "Pengguna lain melihat nama, foto profil, status verifikasi, barang, dan ulasanmu. Foto KTP, swafoto, bukti transfer, dan rekening hanya bisa dilihat tim Rentech.",
    "Menghapus data" to
        "Kamu bisa menghapus akun kapan saja di Profil, Pengaturan, lalu Hapus akun.",
)

@Composable
fun SyaratScreen(onKembali: () -> Unit) {
    KerangkaLayar(bilahAtas = { BilahAtas("Syarat dan privasi", onKembali) }, jarakIsi = 21.dp) {
        isiSyarat.forEach { (judul, isi) ->
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(judul, style = Teks.IsiTebal, color = TextPrimary)
                Text(isi, style = Teks.Isi, color = TextSecondary)
            }
        }
    }
}

@Preview(heightDp = 917, widthDp = 412)
@Composable
private fun RekeningPreview() {
    RentechTheme { RekeningScreen(Rekening("BCA", "1234567890", "Penyewa contoh"), {}, {}) }
}
