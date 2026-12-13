package com.rentech.app.ui.profil

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.rentech.app.R
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.rememberCoroutineScope
import com.rentech.app.data.RentechApi
import com.rentech.app.ui.komponen.PesanGalat
import com.rentech.app.ui.komponen.pesanGagal
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.rentech.app.ui.chat.KolomPesan
import com.rentech.app.ui.chat.Pesan
import com.rentech.app.ui.komponen.Chip
import com.rentech.app.ui.komponen.Ikon
import com.rentech.app.ui.komponen.KotakInfo
import com.rentech.app.ui.komponen.TombolBulat
import com.rentech.app.ui.komponen.WadahIkon
import com.rentech.app.ui.komponen.kartu
import com.rentech.app.ui.theme.Background
import com.rentech.app.ui.theme.OnPrimary
import com.rentech.app.ui.theme.Outline
import com.rentech.app.ui.theme.Primary
import com.rentech.app.ui.theme.PrimaryContainer
import com.rentech.app.ui.theme.RentechTheme
import com.rentech.app.ui.theme.Surface
import com.rentech.app.ui.theme.SurfaceVariant
import com.rentech.app.ui.theme.Teks
import com.rentech.app.ui.theme.TextPrimary
import com.rentech.app.ui.theme.TextSecondary
import com.rentech.app.ui.theme.TextTertiary

/** Topik bantuan beserta balasan pertama dari tim. Jawaban mengikuti alur di README. */
enum class TopikBantuan(val label: String, val balasan: String) {
    Pembayaran(
        "Pembayaran dan dana",
        "Dana transfer ditahan Rentech sampai kamu mengonfirmasi barang diterima. Ceritakan pesanan mana yang bermasalah ya.",
    ),
    Verifikasi(
        "Verifikasi identitas",
        "Terima kasih, kami cek dulu ya. Kamu bisa kirim ulang foto KTP lewat tombol di bawah. Pastikan semua tulisan terbaca dan tidak ada pantulan cahaya.",
    ),
    BarangRusak(
        "Barang rusak atau tidak sesuai",
        "Maaf atas kendalanya. Kirim foto kondisi barang sekarang, nanti kami bandingkan dengan foto saat serah terima.",
    ),
    Deposit(
        "Pengembalian deposit",
        "Deposit kembali penuh setelah barang dikembalikan dalam kondisi baik. Sebutkan pesananmu supaya kami cek statusnya.",
    ),
    Laporan(
        "Laporkan barang atau pengguna",
        "Terima kasih sudah melapor. Tim kami memeriksa laporan ini. Tambahkan detail atau alasannya kalau ada.",
    ),
    Lainnya("Lainnya", "Silakan ceritakan kendalamu, kami bantu sebisanya."),
}

private const val SAPAAN = "Halo! Ceritakan kendalamu. Pilih topik supaya kami bisa langsung membantu."

/** Jeda mengambil balasan baru dari tim selama layar terbuka. */
private const val JEDA_MUAT_MS = 5_000L

/**
 * G04. Percakapan dengan tim Rentech lewat tiket bantuan di server. Admin membalas dari dasbor.
 * [topikAwal] dan [pesanAwal] mengisi topik dan kolom pesan bila layar dibuka dari masalah tertentu,
 * misalnya verifikasi identitas yang ditolak. Tiket baru dibuat saat pengguna memilih topik atau mengirim pesan.
 */
@Composable
fun HubungiTimScreen(
    onKembali: () -> Unit,
    onKirimUlangKtp: () -> Unit,
    topikAwal: TopikBantuan? = null,
    pesanAwal: String? = null,
) {
    var topik by rememberSaveable { mutableStateOf(topikAwal) }
    var draf by rememberSaveable { mutableStateOf(pesanAwal.orEmpty()) }
    var tiketId by rememberSaveable { mutableStateOf<Int?>(null) }
    val pesan = remember { mutableStateListOf<Pesan>() }
    var galat by remember { mutableStateOf<String?>(null) }
    var sibuk by remember { mutableStateOf(false) }
    val daftar = rememberLazyListState()
    val scope = rememberCoroutineScope()

    fun tambahkan(baru: List<Pesan>) {
        pesan.addAll(baru.filter { b -> pesan.none { it.id == b.id } })
    }

    /** Jalankan [kerja] ke server; pesan gagal tampil di bawah percakapan. */
    fun kirimKeServer(kerja: suspend () -> Unit) {
        if (sibuk) return
        sibuk = true
        scope.launch {
            try {
                kerja()
                galat = null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                galat = pesanGagal(e)
            } finally {
                sibuk = false
            }
        }
    }

    fun bukaTiket(t: TopikBantuan, teks: String?) = kirimKeServer {
        val tiket = RentechApi.bukaTiket(t.name, teks)
        topik = t
        tiketId = tiket.id
        tambahkan(tiket.pesan)
        draf = ""
    }

    fun kirim() {
        val bersih = draf.trim()
        if (bersih.isEmpty()) return
        val id = tiketId
        if (id == null) {
            bukaTiket(topik ?: TopikBantuan.Lainnya, bersih)
        } else {
            kirimKeServer {
                RentechApi.kirimKeTim(id, bersih)
                draf = ""
                tambahkan(RentechApi.pesanTiket(id, pesan.lastOrNull()?.id ?: 0))
            }
        }
    }

    // Selama tiket terbuka, ambil balasan tim tiap 5 detik. Layar ditutup = berhenti.
    LaunchedEffect(tiketId) {
        val id = tiketId ?: return@LaunchedEffect
        while (true) {
            try {
                tambahkan(RentechApi.pesanTiket(id, pesan.lastOrNull()?.id ?: 0))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                galat = pesanGagal(e)
            }
            delay(JEDA_MUAT_MS)
        }
    }

    LaunchedEffect(pesan.size) {
        if (pesan.isNotEmpty()) daftar.animateScrollToItem(daftar.layoutInfo.totalItemsCount - 1)
    }

    Column(Modifier.fillMaxSize().background(Background).imePadding()) {
        BilahTim(onKembali)
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            state = daftar,
            contentPadding = PaddingValues(start = 21.dp, end = 21.dp, top = 8.dp, bottom = 21.dp),
            verticalArrangement = Arrangement.spacedBy(13.dp),
        ) {
            item { PenandaHari() }
            item { Gelembung(Pesan(SAPAAN, "", keluar = false)) }
            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TopikBantuan.entries.forEach { t ->
                        Chip(
                            t.label,
                            terpilih = topik == t,
                            // Satu percakapan satu topik. Setelah tiket dibuka, topik tidak bisa diganti.
                            onClick = { if (tiketId == null) bukaTiket(t, draf.trim().takeIf { it.isNotEmpty() }) },
                            padding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        )
                    }
                }
            }
            items(pesan, key = { it.id }) { Gelembung(it) }
            if (tiketId != null && topik == TopikBantuan.Verifikasi) item { KartuKirimUlang(onKirimUlangKtp) }
            galat?.let { item { PesanGalat(it) } }
            item {
                KotakInfo(
                    R.drawable.ikon_lock,
                    "Tim Rentech tidak pernah meminta kata sandi atau kode OTP kamu.",
                    warna = TextSecondary,
                    latar = SurfaceVariant,
                    ukuranIkon = 16.dp,
                    radius = 13.dp,
                )
            }
        }
        KolomPesan(draf, onUbah = { draf = it }, onKirim = ::kirim, petunjuk = "Ceritakan kendalamu…")
    }
}

@Composable
private fun BilahTim(onKembali: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 21.dp, vertical = 13.dp),
        horizontalArrangement = Arrangement.spacedBy(13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TombolBulat(R.drawable.ikon_arrow_back, onKembali, ukuranIkon = 22.dp)
        WadahIkon(R.drawable.ikon_support_agent, Primary, PrimaryContainer, ukuran = 40.dp, ukuranIkon = 22.dp, radius = 12.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("Tim Rentech", style = Teks.IsiTebal, color = TextPrimary)
            Text("Balasan tim muncul di sini", style = Teks.Keterangan, color = TextSecondary)
        }
    }
}

@Composable
private fun PenandaHari() {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Text(
            "Hari ini",
            style = Teks.Label,
            color = TextSecondary,
            modifier = Modifier
                .clip(RoundedCornerShape(13.dp))
                .background(SurfaceVariant)
                .padding(horizontal = 10.dp, vertical = 5.dp),
        )
    }
}

@Composable
private fun Gelembung(p: Pesan) {
    val bentuk = RoundedCornerShape(
        topStart = 18.dp,
        topEnd = 18.dp,
        bottomStart = if (p.keluar) 18.dp else 6.dp,
        bottomEnd = if (p.keluar) 6.dp else 18.dp,
    )
    Box(Modifier.fillMaxWidth(), contentAlignment = if (p.keluar) Alignment.CenterEnd else Alignment.CenterStart) {
        Column(
            Modifier
                .widthIn(max = 290.dp)
                .clip(bentuk)
                .background(if (p.keluar) Primary else Surface)
                .then(if (p.keluar) Modifier else Modifier.border(1.dp, Outline, bentuk))
                .padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
            horizontalAlignment = Alignment.End,
        ) {
            Text(p.teks, style = Teks.Isi, color = if (p.keluar) OnPrimary else TextPrimary)
            if (p.waktu.isNotEmpty()) {
                Text(p.waktu, style = Teks.Keterangan, color = if (p.keluar) OnPrimary.copy(alpha = 0.72f) else TextTertiary)
            }
        }
    }
}

@Composable
private fun KartuKirimUlang(onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .kartu(radius = 18.dp, garis = Primary, tebalGaris = 1.5.dp)
            .clickable(onClick = onClick)
            .padding(13.dp),
        horizontalArrangement = Arrangement.spacedBy(13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        WadahIkon(R.drawable.ikon_badge, Primary, PrimaryContainer, ukuran = 40.dp, ukuranIkon = 22.dp, radius = 12.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("Kirim ulang foto KTP", style = Teks.IsiTebal, color = TextPrimary)
            Text("Buka langkah verifikasi identitas", style = Teks.Keterangan, color = TextSecondary)
        }
        Ikon(R.drawable.ikon_chevron_right, Primary, ukuran = 20.dp)
    }
}

@Preview(heightDp = 917, widthDp = 412)
@Composable
private fun HubungiTimPreview() {
    RentechTheme {
        HubungiTimScreen(
            onKembali = {},
            onKirimUlangKtp = {},
            topikAwal = TopikBantuan.Verifikasi,
            pesanAwal = "Verifikasi identitas saya ditolak, katanya foto KTP buram.",
        )
    }
}
