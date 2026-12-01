package com.rentech.app.ui.pemilik

import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.rentech.app.R
import com.rentech.app.data.Pesanan
import com.rentech.app.data.RentechApi
import com.rentech.app.data.bacaFotoUntukUnggah
import com.rentech.app.data.pratinjauPesanan
import com.rentech.app.data.rupiah
import com.rentech.app.ui.komponen.BilahAtas
import com.rentech.app.ui.komponen.DeretFoto
import com.rentech.app.ui.komponen.KerangkaLayar
import com.rentech.app.ui.komponen.KolomIsian
import com.rentech.app.ui.komponen.KotakInfo
import com.rentech.app.ui.komponen.PesanGalat
import com.rentech.app.ui.komponen.Segmen
import com.rentech.app.ui.komponen.Tombol
import com.rentech.app.ui.komponen.kartu
import com.rentech.app.ui.komponen.rememberAksi
import com.rentech.app.ui.sewasaya.MAKS_FOTO_KONDISI
import com.rentech.app.ui.theme.ErrorContainer
import com.rentech.app.ui.theme.Error
import com.rentech.app.ui.theme.OnPrimaryContainer
import com.rentech.app.ui.theme.PrimaryContainer
import com.rentech.app.ui.theme.RentechTheme
import com.rentech.app.ui.theme.Teks
import com.rentech.app.ui.theme.TextPrimary
import com.rentech.app.ui.theme.TextSecondary

/**
 * Pemilik menerima barang kembali dari penyewa.
 * Kondisi baik: sewa selesai dan deposit dikembalikan. Ada kerusakan: laporan dengan foto dan usulan potongan,
 * lalu tim Rentech membandingkannya dengan foto saat barang diterima penyewa.
 */
@Composable
fun PengembalianScreen(pesanan: Pesanan, onKembali: () -> Unit, onSelesai: () -> Unit) {
    val context = LocalContext.current
    var pilihan by rememberSaveable { mutableIntStateOf(0) }
    val rusak = pilihan == 1
    val foto = remember { mutableStateListOf<String>() }
    var catatan by rememberSaveable { mutableStateOf("") }
    var potongan by rememberSaveable { mutableStateOf("") }
    val potonganAngka = potongan.toLongOrNull()
    val potonganWajar = potonganAngka != null && potonganAngka in 1..pesanan.deposit
    val aksi = rememberAksi()
    val bisaRusak = pesanan.deposit > 0

    KerangkaLayar(
        bilahAtas = { BilahAtas("Barang kembali", onKembali) },
        jarakIsi = 21.dp,
        bawah = {
            PesanGalat(aksi.galat)
            Tombol(
                when {
                    aksi.sibuk -> "Mengirim…"
                    rusak -> "Kirim laporan kerusakan"
                    else -> "Konfirmasi barang kembali"
                },
                onClick = {
                    aksi.jalankan({
                        if (rusak) {
                            val berkas = foto.map { bacaFotoUntukUnggah(context, Uri.parse(it)) }
                            RentechApi.terimaKembali(pesanan.id, baik = false, catatan.trim(), potonganAngka ?: 0, berkas)
                        } else {
                            RentechApi.terimaKembali(pesanan.id, baik = true)
                        }
                    }) { onSelesai() }
                },
                aktif = !aksi.sibuk && (!rusak || (foto.isNotEmpty() && catatan.isNotBlank() && potonganWajar)),
                modifier = Modifier.fillMaxWidth(),
            )
        },
    ) {
        Column(
            Modifier.fillMaxWidth().kartu().padding(21.dp),
            verticalArrangement = Arrangement.spacedBy(13.dp),
        ) {
            BarisPenyewa(pesanan.penyewa, 32.dp)
            RingkasBarang(pesanan.barang.foto, pesanan.barang.nama, rentangPanjang(pesanan))
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Bagaimana kondisi barangnya?", style = Teks.Judul, color = TextPrimary)
            Text("Cek fisik, kelengkapan, dan fungsi barang sebelum mengonfirmasi.", style = Teks.Isi, color = TextSecondary)
        }
        if (bisaRusak) {
            Segmen(listOf("Kondisi baik", "Ada kerusakan"), terpilih = pilihan, onPilih = { pilihan = it })
        }

        if (!rusak) {
            KotakInfo(
                R.drawable.ikon_account_balance_wallet,
                when {
                    pesanan.deposit == 0L -> "Sewa ini tanpa deposit. Setelah dikonfirmasi, sewa selesai."
                    pesanan.tunai -> "Kembalikan deposit ${rupiah(pesanan.deposit)} secara tunai ke penyewa sekarang."
                    else -> "Rentech mengembalikan deposit ${rupiah(pesanan.deposit)} ke penyewa setelah kamu mengonfirmasi."
                },
                warna = OnPrimaryContainer,
                latar = PrimaryContainer,
            )
        } else {
            DeretFoto(
                "Foto kerusakan",
                foto,
                maks = MAKS_FOTO_KONDISI,
                keterangan = "Wajib. Foto bagian yang rusak dengan jelas.",
            )
            KolomIsian("Apa yang rusak?", catatan, { catatan = it.take(500) }, "Contoh: lensa tergores di sisi kiri")
            KolomIsian(
                "Usulan potongan deposit (Rp)",
                potongan,
                { potongan = it.filter(Char::isDigit).take(9) },
                "0",
                keterangan = when {
                    potonganAngka == null -> "Maksimal ${rupiah(pesanan.deposit)}"
                    potonganWajar -> rupiah(potonganAngka)
                    else -> "Potongan harus antara Rp1 dan ${rupiah(pesanan.deposit)}"
                },
                jenisKeyboard = KeyboardType.Number,
            )
            KotakInfo(
                R.drawable.ikon_shield,
                "Tim Rentech membandingkan laporanmu dengan foto saat barang diterima penyewa, lalu memutuskan potongan deposit.",
                warna = Error,
                latar = ErrorContainer,
            )
        }
    }
}

@Preview(heightDp = 917, widthDp = 412)
@Composable
private fun PengembalianPreview() {
    RentechTheme { PengembalianScreen(pratinjauPesanan.copy(status = "berjalan"), {}, {}) }
}
