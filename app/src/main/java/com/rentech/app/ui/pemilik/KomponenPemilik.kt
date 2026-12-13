package com.rentech.app.ui.pemilik

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rentech.app.R
import com.rentech.app.data.Barang
import com.rentech.app.data.Pengguna
import com.rentech.app.data.RentechApi
import com.rentech.app.data.teksRating
import com.rentech.app.ui.komponen.GayaTombol
import com.rentech.app.ui.komponen.PesanGalat
import com.rentech.app.ui.komponen.Tombol
import com.rentech.app.ui.komponen.rememberAksi
import com.rentech.app.data.Pesanan
import com.rentech.app.ui.komponen.AvatarUrl
import com.rentech.app.ui.komponen.FotoKotak
import com.rentech.app.ui.komponen.Ikon
import com.rentech.app.ui.sewa.tanggalLengkap
import com.rentech.app.ui.sewa.tanggalPendek
import com.rentech.app.ui.theme.Primary
import com.rentech.app.ui.theme.Teks
import com.rentech.app.ui.theme.TextPrimary
import com.rentech.app.ui.theme.TextSecondary
import com.rentech.app.ui.theme.Warning

/** Rentang sewa singkat, misalnya "12 Des – 15 Des · 3 hari". */
fun rentangSingkat(p: Pesanan) = "${tanggalPendek(p.tanggalMulai)} – ${tanggalPendek(p.tanggalSelesai)} · ${p.hari} hari"

/** Rentang sewa lengkap, misalnya "Sab, 12 Des 2026 – Sel, 15 Des 2026 · 3 hari". */
fun rentangPanjang(p: Pesanan) = "${tanggalLengkap(p.tanggalMulai)} – ${tanggalLengkap(p.tanggalSelesai)} · ${p.hari} hari"

/** Foto barang persegi. [foto] berupa URL server, atau id drawable di @Preview. */
@Composable
fun FotoBarang(foto: Any?, ukuran: Dp, modifier: Modifier = Modifier) {
    FotoKotak(foto, ukuran, modifier)
}

/** Nama penyewa dengan avatar; lencana centang hanya kalau identitasnya sudah diverifikasi. */
@Composable
fun BarisPenyewa(penyewa: Pengguna, ukuranAvatar: Dp, modifier: Modifier = Modifier, rating: Double? = null) {
    Row(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AvatarUrl(penyewa.foto, penyewa.nama, ukuranAvatar)
        Column(Modifier.weight(1f, fill = false)) {
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    penyewa.nama, style = Teks.Label, color = TextPrimary, maxLines = 2,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
                )
                if (penyewa.terverifikasi) Ikon(R.drawable.ikon_verified_fill, Primary, ukuran = 16.dp)
            }
            if (rating != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Ikon(R.drawable.ikon_star_fill, Warning, ukuran = 14.dp)
                    Text(teksRating(rating), style = Teks.Keterangan, color = TextSecondary, maxLines = 1)
                }
            }
        }
    }
}

@Composable
fun RingkasBarang(foto: Any?, nama: String, keterangan: String) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FotoBarang(foto, 55.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(nama, style = Teks.IsiTebal, color = TextPrimary)
            Text(keterangan, style = Teks.Keterangan, color = TextSecondary)
        }
    }
}

/** Data layar pemilik: barang miliknya dan pesanan yang masuk untuk barang itu. */
data class DataPemilik(val barang: List<Barang>, val pesanan: List<Pesanan>) {
    val baru: List<Pesanan> get() = pesanan.filter { it.status == "menunggu_pemilik" }
    val berjalan: List<Pesanan> get() = pesanan.filter { it.status in setOf("diterima_pemilik", "berjalan", "sengketa") }
    val selesai: List<Pesanan> get() = pesanan.filter { it.status in setOf("selesai", "ditolak_pemilik", "dibatalkan") }

    /** Pesanan terdekat untuk barang ini: yang sedang berjalan, atau yang berikutnya. */
    fun sewaAktif(b: Barang): Pesanan? = berjalan.filter { it.barang.id == b.id }.minByOrNull { it.tanggalMulai }
}

/** Tombol Tolak dan Terima untuk pesanan baru. Setelah berhasil, [onBerubah] memuat ulang data. */
@Composable
fun TombolKeputusan(p: Pesanan, onBerubah: () -> Unit) {
    val aksi = rememberAksi()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PesanGalat(aksi.galat)
        Row(horizontalArrangement = Arrangement.spacedBy(13.dp)) {
            Tombol(
                "Tolak",
                onClick = { aksi.jalankan({ RentechApi.tolakPesanan(p.id) }) { onBerubah() } },
                gaya = GayaTombol.Garis,
                tinggi = 44.dp,
                aktif = !aksi.sibuk,
            )
            Tombol(
                if (aksi.sibuk) "Memproses…" else "Terima",
                onClick = { aksi.jalankan({ RentechApi.terimaPesanan(p.id) }) { onBerubah() } },
                tinggi = 44.dp,
                aktif = !aksi.sibuk,
            )
        }
    }
}
