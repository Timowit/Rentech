package com.rentech.app.ui.komponen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.rentech.app.R
import com.rentech.app.data.GagalApi
import com.rentech.app.ui.theme.ErrorContainer
import com.rentech.app.ui.theme.Error
import com.rentech.app.ui.theme.Primary
import com.rentech.app.ui.theme.PrimaryContainer
import com.rentech.app.ui.theme.OnPrimaryContainer
import com.rentech.app.ui.theme.SurfaceVariant
import com.rentech.app.ui.theme.Teks
import com.rentech.app.ui.theme.TextPrimary
import com.rentech.app.ui.theme.TextSecondary
import com.rentech.app.ui.theme.TextTertiary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/*
 * Satu pola untuk semua layar yang mengambil data dari server:
 *
 *   val muat = rememberMuat { RentechApi.pesananSaya() }
 *   KontenMuat(muat) { daftar -> … tampilkan daftar … }
 *
 * dan satu pola untuk tombol yang mengirim sesuatu ke server:
 *
 *   val aksi = rememberAksi()
 *   Tombol("Kirim", onClick = { aksi.jalankan({ RentechApi.kirim… }) { hasil -> lanjut() } }, aktif = !aksi.sibuk)
 *   PesanGalat(aksi.galat)
 */

sealed interface Hasil<out T> {
    data object Memuat : Hasil<Nothing>
    data class Gagal(val pesan: String) : Hasil<Nothing>
    data class Berhasil<T>(val data: T) : Hasil<T>
}

/** Pesan yang aman ditampilkan dari exception apa pun. */
fun pesanGagal(e: Throwable): String =
    (e as? GagalApi)?.message ?: "Terjadi kendala. Coba lagi sebentar lagi."

@Stable
class Muat<T> internal constructor() {
    var hasil by mutableStateOf<Hasil<T>>(Hasil.Memuat)
        internal set
    internal var putaran by mutableIntStateOf(0)

    /** Ambil ulang data, misalnya setelah tombol Coba lagi atau setelah mengubah sesuatu. */
    fun ulang() { putaran++ }

    /** Data terakhir yang berhasil dimuat, atau null. */
    val data: T? get() = (hasil as? Hasil.Berhasil<T>)?.data
}

/** Muat yang sudah berisi data. Khusus @Preview. */
fun <T> muatContoh(data: T): Muat<T> = Muat<T>().apply { hasil = Hasil.Berhasil(data) }

/** Muat data dari server saat layar dibuka, dan muat ulang saat salah satu [kunci] berubah. */
@Composable
fun <T> rememberMuat(vararg kunci: Any?, ambil: suspend () -> T): Muat<T> {
    val muat = remember(*kunci) { Muat<T>() }
    LaunchedEffect(muat, muat.putaran) {
        // Saat memuat ulang, data lama tetap tampil (tidak berkedip jadi layar kosong).
        if (muat.data == null) muat.hasil = Hasil.Memuat
        muat.hasil = try {
            Hasil.Berhasil(ambil())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Hasil.Gagal(pesanGagal(e))
        }
    }
    return muat
}

/**
 * Tampilkan isi sesuai keadaan: lingkaran memuat, pesan gagal dengan tombol Coba lagi,
 * pesan kosong (kalau [kosong] diisi dan datanya memang kosong), atau [isi].
 */
@Composable
fun <T> KontenMuat(
    muat: Muat<T>,
    modifier: Modifier = Modifier,
    kosong: ((T) -> Boolean)? = null,
    judulKosong: String = "Belum ada apa-apa di sini",
    isiKosong: String = "",
    isi: @Composable (T) -> Unit,
) {
    when (val h = muat.hasil) {
        Hasil.Memuat -> SedangMemuat(modifier)
        is Hasil.Gagal -> GagalMemuat(h.pesan, onCobaLagi = muat::ulang, modifier = modifier)
        is Hasil.Berhasil -> if (kosong?.invoke(h.data) == true) {
            Kosong(judulKosong, isiKosong, modifier)
        } else {
            isi(h.data)
        }
    }
}

@Composable
fun SedangMemuat(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().padding(vertical = 55.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = Primary, strokeWidth = 3.dp, modifier = Modifier.size(34.dp))
    }
}

@Composable
fun GagalMemuat(pesan: String, onCobaLagi: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().padding(21.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(13.dp),
    ) {
        WadahIkon(R.drawable.ikon_info, Error, ErrorContainer, ukuran = 55.dp, ukuranIkon = 26.dp, radius = 21.dp)
        Text("Gagal memuat", style = Teks.Judul, color = TextPrimary)
        Text(pesan, style = Teks.Isi, color = TextSecondary, textAlign = TextAlign.Center)
        Tombol("Coba lagi", onClick = onCobaLagi, gaya = GayaTombol.Lembut, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
fun Kosong(judul: String, isi: String = "", modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = 21.dp, vertical = 34.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        WadahIkon(R.drawable.ikon_inventory_2, OnPrimaryContainer, PrimaryContainer, ukuran = 55.dp, ukuranIkon = 26.dp, radius = 21.dp)
        Text(judul, style = Teks.IsiTebal, color = TextPrimary, textAlign = TextAlign.Center)
        if (isi.isNotEmpty()) Text(isi, style = Teks.Keterangan, color = TextTertiary, textAlign = TextAlign.Center)
    }
}

// ---------- Aksi (kirim ke server dari tombol) ----------

@Stable
class Aksi internal constructor(private val scope: CoroutineScope) {
    var sibuk by mutableStateOf(false)
        private set
    var galat by mutableStateOf<String?>(null)
        private set

    /** Jalankan [kerja]. Tombol ganda diabaikan selama [sibuk]. Kalau gagal, pesannya ada di [galat]. */
    fun <T> jalankan(kerja: suspend () -> T, berhasil: (T) -> Unit = {}) {
        if (sibuk) return
        sibuk = true
        galat = null
        scope.launch {
            try {
                berhasil(kerja())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                galat = pesanGagal(e)
            } finally {
                sibuk = false
            }
        }
    }

    fun tampilkanGalat(pesan: String?) { galat = pesan }
}

@Composable
fun rememberAksi(): Aksi {
    val scope = rememberCoroutineScope()
    return remember { Aksi(scope) }
}

/** Pesan merah kecil di bawah formulir. Tidak tampil kalau [pesan] null. */
@Composable
fun PesanGalat(pesan: String?, modifier: Modifier = Modifier) {
    if (pesan == null) return
    Text(
        pesan,
        style = Teks.Label,
        color = Error,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(13.dp))
            .background(ErrorContainer)
            .padding(horizontal = 13.dp, vertical = 10.dp),
    )
}

// ---------- Foto dari server ----------

/**
 * Foto dari URL server (atau id drawable di @Preview). Sebelum foto termuat, atau kalau barang belum
 * punya foto, yang tampil latar abu-abu muda.
 */
@Composable
fun FotoUrl(foto: Any?, modifier: Modifier = Modifier, contentScale: ContentScale = ContentScale.Crop) {
    Box(modifier.background(SurfaceVariant)) {
        if (foto != null) {
            AsyncImage(model = foto, contentDescription = null, contentScale = contentScale, modifier = Modifier.fillMaxSize())
        }
    }
}

/** Avatar bulat. Tanpa foto, tampil huruf pertama nama. */
@Composable
fun AvatarUrl(foto: Any?, nama: String, ukuran: Dp, modifier: Modifier = Modifier) {
    Box(
        modifier.size(ukuran).clip(CircleShape).background(PrimaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Text(nama.trim().take(1).uppercase(), style = if (ukuran >= 66.dp) Teks.Display else Teks.IsiTebal, color = OnPrimaryContainer)
        if (foto != null) {
            AsyncImage(model = foto, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
    }
}

/** Foto barang persegi bersudut 13 dp, misalnya di kartu pesanan. */
@Composable
fun FotoKotak(foto: Any?, ukuran: Dp, modifier: Modifier = Modifier) {
    FotoUrl(foto, modifier.size(ukuran).clip(RoundedCornerShape(13.dp)))
}

/**
 * Layar penuh yang menunggu data: selama memuat atau gagal, tampil tombol kembali dan [KontenMuat].
 * Setelah data ada, [isi] menggambar layar seperti biasa.
 */
@Composable
fun <T> LayarMuat(muat: Muat<T>, onKembali: () -> Unit, isi: @Composable (T) -> Unit) {
    val data = muat.data
    if (data != null) {
        isi(data)
        return
    }
    Column(
        Modifier
            .fillMaxSize()
            .background(com.rentech.app.ui.theme.Background)
            .statusBarsPadding()
            .padding(21.dp),
    ) {
        TombolBulat(R.drawable.ikon_arrow_back, onKembali, ukuranIkon = 22.dp)
        KontenMuat(muat) {}
    }
}
