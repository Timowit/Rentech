package com.rentech.app.ui.sewasaya

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.rentech.app.R
import com.rentech.app.data.Pesanan
import com.rentech.app.data.RentechApi
import com.rentech.app.ui.komponen.DialogKonfirmasi
import com.rentech.app.ui.komponen.PesanGalat
import com.rentech.app.ui.komponen.rememberAksi
import com.rentech.app.data.pratinjauPesanan
import com.rentech.app.data.rupiah
import com.rentech.app.ui.komponen.FotoKotak
import com.rentech.app.ui.komponen.Kosong
import com.rentech.app.ui.komponen.KontenMuat
import com.rentech.app.ui.komponen.Muat
import com.rentech.app.ui.komponen.muatContoh
import com.rentech.app.ui.sewa.tanggalLengkap
import com.rentech.app.ui.komponen.GayaTombol
import com.rentech.app.ui.komponen.Ikon
import com.rentech.app.ui.komponen.Lencana
import com.rentech.app.ui.komponen.NavigasiBawah
import com.rentech.app.ui.komponen.Pemisah
import com.rentech.app.ui.komponen.Segmen
import com.rentech.app.ui.komponen.TabPenyewa
import com.rentech.app.ui.komponen.Tombol
import com.rentech.app.ui.komponen.TombolBulat
import com.rentech.app.ui.komponen.kartu
import com.rentech.app.ui.sewa.tanggalPendek
import com.rentech.app.ui.theme.Background
import com.rentech.app.ui.theme.OnPrimary
import com.rentech.app.ui.theme.OnPrimaryContainer
import com.rentech.app.ui.theme.Outline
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
import com.rentech.app.ui.theme.Warning
import com.rentech.app.ui.theme.WarningContainer

private enum class Langkah { Selesai, Sekarang, Nanti }

private data class Tahap(val judul: String, val keterangan: String, val selesai: Boolean)

@Composable
fun SewaSayaScreen(
    pesanan: Muat<List<Pesanan>>,
    onKirimBukti: (Pesanan) -> Unit,
    onKonfirmasi: (Pesanan) -> Unit,
    onChat: (Pesanan) -> Unit,
    onUlas: (Pesanan) -> Unit,
    onSewaLagi: (Pesanan) -> Unit,
    onPilihTab: (Int) -> Unit,
) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize().background(Background)) {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .padding(21.dp),
            verticalArrangement = Arrangement.spacedBy(21.dp),
        ) {
            Text("Sewa saya", style = Teks.Display, color = TextPrimary)
            Segmen(listOf("Aktif", "Riwayat"), terpilih = tab, onPilih = { tab = it })
            KontenMuat(pesanan) { semua ->
                val (aktif, riwayat) = semua.partition { it.aktif }
                Column(verticalArrangement = Arrangement.spacedBy(21.dp)) {
                    if (tab == 0) {
                        if (aktif.isEmpty()) Kosong("Belum ada sewa aktif", "Pesanan yang sedang berjalan akan muncul di sini.")
                        aktif.forEach { KartuSewaAktif(it, onKirimBukti, onKonfirmasi, onChat, onUlas, onBerubah = pesanan::ulang) }
                    } else {
                        if (riwayat.isEmpty()) Kosong("Belum ada riwayat sewa")
                        riwayat.forEach { KartuRiwayat(it, onUlas, onSewaLagi) }
                    }
                }
            }
        }
        NavigasiBawah(TabPenyewa, terpilih = 2, onPilih = onPilihTab)
    }
}

/** Urutan tahap sewa, dihitung dari status pesanan di server. */
private fun tahapan(p: Pesanan): List<Tahap> = buildList {
    add(Tahap("Pesanan dikirim", tanggalPendek(p.tanggalMulai) + " – " + tanggalPendek(p.tanggalSelesai), true))
    if (!p.tunai) {
        add(
            when (p.statusDana) {
                "belum" -> Tahap("Kirim bukti transfer", p.alasanBukti ?: "Belum dikirim", false)
                "menunggu_cek" -> Tahap("Bukti transfer diperiksa", "Sedang diperiksa tim Rentech", false)
                else -> Tahap("Dana ditahan Rentech", rupiah(p.total), true)
            }
        )
    }
    val diterimaPemilik = p.status in setOf("diterima_pemilik", "berjalan", "sengketa", "selesai")
    add(Tahap("Pemilik menerima pesanan", if (diterimaPemilik) "Diterima" else "Menunggu pemilik", diterimaPemilik))
    val berjalan = p.status in setOf("berjalan", "sengketa", "selesai")
    add(Tahap("Konfirmasi barang diterima", if (berjalan) "Sudah kamu konfirmasi" else "Setelah barang kamu cek", berjalan))
    val kembali = p.status in setOf("sengketa", "selesai")
    add(Tahap("Barang dikembalikan", if (kembali) "Diterima pemilik" else "Paling lambat ${tanggalPendek(p.tanggalSelesai)}", kembali))
    add(tahapDeposit(p))
}

/** Tahap deposit sesuai keputusan pemilik atau tim Rentech. */
private fun tahapDeposit(p: Pesanan): Tahap = when {
    p.status == "sengketa" -> Tahap("Deposit diperiksa tim Rentech", "Pemilik melaporkan: ${p.laporanKerusakan.orEmpty()}", false)
    p.statusDeposit == "dikembalikan" ->
        Tahap("Deposit dikembalikan", rupiah(p.deposit) + if (p.tunai) " · tunai dari pemilik" else " · ke rekeningmu", true)
    p.statusDeposit == "dipotong" ->
        Tahap("Deposit dikembalikan sebagian", "Dipotong ${rupiah(p.potonganDeposit)} untuk kerusakan", true)
    else -> Tahap("Deposit dikembalikan", if (p.tunai) "Langsung dari pemilik" else "Setelah barang dicek pemilik", false)
}

@Composable
private fun KartuSewaAktif(
    p: Pesanan,
    onKirimBukti: (Pesanan) -> Unit,
    onKonfirmasi: (Pesanan) -> Unit,
    onChat: (Pesanan) -> Unit,
    onUlas: (Pesanan) -> Unit,
    onBerubah: () -> Unit,
) {
    val tahap = tahapan(p)
    val sekarang = tahap.indexOfFirst { !it.selesai }
    Column(
        Modifier.fillMaxWidth().kartu().padding(21.dp),
        verticalArrangement = Arrangement.spacedBy(21.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(13.dp), verticalAlignment = Alignment.CenterVertically) {
            FotoKotak(p.barang.foto, 66.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(p.barang.nama, style = Teks.IsiTebal, color = TextPrimary)
                Text("${tanggalLengkap(p.tanggalMulai)} – ${tanggalLengkap(p.tanggalSelesai)}", style = Teks.Keterangan, color = TextSecondary)
                if (p.status == "sengketa") Lencana("Diperiksa tim", Warning, WarningContainer)
                else if (p.tunai) Lencana("Bayar tunai", Warning, WarningContainer)
                else if (p.statusDana in setOf("ditahan", "diteruskan")) Lencana("Dana ditahan", OnPrimaryContainer, PrimaryContainer)
                else Lencana("Transfer", OnPrimaryContainer, PrimaryContainer)
            }
        }
        Pemisah()
        Column {
            tahap.forEachIndexed { i, t ->
                val langkah = when {
                    t.selesai -> Langkah.Selesai
                    i == sekarang -> Langkah.Sekarang
                    else -> Langkah.Nanti
                }
                BarisTahap(t, langkah, terakhir = i == tahap.lastIndex)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(13.dp)) {
            TombolBulat(R.drawable.ikon_chat, { onChat(p) }, ukuran = 55.dp, ukuranIkon = 22.dp, bentukBulat = false)
            when {
                !p.tunai && p.statusDana == "belum" ->
                    Tombol("Kirim bukti transfer", onClick = { onKirimBukti(p) }, modifier = Modifier.weight(1f))
                // Barang baru boleh dikonfirmasi setelah dana ditahan Rentech (server juga menolaknya).
                !p.tunai && p.statusDana == "menunggu_cek" ->
                    Tombol("Bukti sedang diperiksa", onClick = {}, modifier = Modifier.weight(1f), aktif = false)
                p.status == "diterima_pemilik" ->
                    Tombol("Konfirmasi diterima", onClick = { onKonfirmasi(p) }, modifier = Modifier.weight(1f))
                p.status in setOf("berjalan", "sengketa") && p.diulasPenyewa ->
                    Tombol("Ulasan terkirim", onClick = {}, modifier = Modifier.weight(1f), aktif = false)
                p.status in setOf("berjalan", "sengketa") ->
                    Tombol("Beri ulasan", onClick = { onUlas(p) }, modifier = Modifier.weight(1f), gaya = GayaTombol.Lembut)
                else ->
                    Tombol("Menunggu pemilik", onClick = {}, modifier = Modifier.weight(1f), aktif = false)
            }
        }
        if (p.bisaDibatalkan) TombolBatal(p, onBerubah)
    }
}

@Composable
private fun TombolBatal(p: Pesanan, onBerubah: () -> Unit) {
    val aksi = rememberAksi()
    var tanya by remember { mutableStateOf(false) }
    if (tanya) {
        DialogKonfirmasi(
            judul = "Batalkan pesanan?",
            isi = "Pesanan ${p.barang.nama} dibatalkan dan tanggalnya bisa dipesan orang lain.",
            teksYa = "Batalkan pesanan",
            onYa = { aksi.jalankan({ RentechApi.batalkanPesanan(p.id) }) { onBerubah() } },
            onTutup = { tanya = false },
        )
    }
    PesanGalat(aksi.galat)
    Tombol(
        if (aksi.sibuk) "Membatalkan…" else "Batalkan pesanan",
        onClick = { tanya = true },
        gaya = GayaTombol.Garis,
        tinggi = 44.dp,
        aktif = !aksi.sibuk,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun BarisTahap(t: Tahap, langkah: Langkah, terakhir: Boolean) {
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(13.dp)) {
        Column(Modifier.width(24.dp).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(
                        when (langkah) {
                            Langkah.Selesai -> Success
                            Langkah.Sekarang -> Primary
                            Langkah.Nanti -> SurfaceVariant
                        }
                    ),
                contentAlignment = Alignment.Center,
            ) {
                when (langkah) {
                    Langkah.Selesai -> Ikon(R.drawable.ikon_check, OnPrimary, ukuran = 16.dp)
                    Langkah.Sekarang -> Box(Modifier.size(8.dp).clip(CircleShape).background(OnPrimary))
                    Langkah.Nanti -> {}
                }
            }
            if (!terakhir) {
                Box(
                    Modifier
                        .width(2.dp)
                        .weight(1f)
                        .background(if (langkah == Langkah.Selesai) Success else Outline)
                )
            }
        }
        Column(Modifier.weight(1f).padding(bottom = 13.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            val nanti = langkah == Langkah.Nanti
            Text(t.judul, style = if (nanti) Teks.Isi else Teks.IsiTebal, color = if (nanti) TextTertiary else TextPrimary)
            Text(
                t.keterangan,
                style = Teks.Keterangan,
                color = if (langkah == Langkah.Sekarang) Primary else TextTertiary,
            )
        }
    }
}

@Composable
private fun KartuRiwayat(p: Pesanan, onUlas: (Pesanan) -> Unit, onSewaLagi: (Pesanan) -> Unit) {
    Column(
        Modifier.fillMaxWidth().kartu().padding(21.dp),
        verticalArrangement = Arrangement.spacedBy(13.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(13.dp), verticalAlignment = Alignment.CenterVertically) {
            FotoKotak(p.barang.foto, 66.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(p.barang.nama, style = Teks.IsiTebal, color = TextPrimary)
                Text("${tanggalLengkap(p.tanggalMulai)} – ${tanggalLengkap(p.tanggalSelesai)}", style = Teks.Keterangan, color = TextSecondary)
                when (p.status) {
                    "selesai" -> Lencana("Sewa selesai", Success, SuccessContainer)
                    "ditolak_pemilik" -> Lencana("Ditolak pemilik", Warning, WarningContainer)
                    else -> Lencana("Dibatalkan", Warning, WarningContainer)
                }
            }
        }
        if (p.status == "selesai") {
            val deposit = tahapDeposit(p)
            if (p.deposit > 0) Text("${deposit.judul} · ${deposit.keterangan}", style = Teks.Keterangan, color = TextSecondary)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(13.dp)) {
            if (p.status == "selesai" && !p.diulasPenyewa) {
                Tombol("Beri ulasan", onClick = { onUlas(p) }, modifier = Modifier.weight(1f), gaya = GayaTombol.Lembut, tinggi = 44.dp)
            }
            Tombol("Sewa lagi", onClick = { onSewaLagi(p) }, modifier = Modifier.weight(1f), gaya = GayaTombol.Garis, tinggi = 44.dp)
        }
    }
}

@Preview(heightDp = 917, widthDp = 412)
@Composable
private fun SewaSayaPreview() {
    RentechTheme { SewaSayaScreen(muatContoh(listOf(pratinjauPesanan)), {}, {}, {}, {}, {}, {}) }
}
