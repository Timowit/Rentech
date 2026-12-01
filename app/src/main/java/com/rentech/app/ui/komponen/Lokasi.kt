package com.rentech.app.ui.komponen

import android.Manifest
import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.rentech.app.BuildConfig
import com.rentech.app.R
import com.rentech.app.data.Kecamatan
import com.rentech.app.data.LokasiSaya
import com.rentech.app.data.RentechApi
import com.rentech.app.ui.theme.Outline
import com.rentech.app.ui.theme.Primary
import com.rentech.app.ui.theme.PrimaryContainer
import com.rentech.app.ui.theme.Surface
import com.rentech.app.ui.theme.SurfaceVariant
import com.rentech.app.ui.theme.Teks
import com.rentech.app.ui.theme.TextPrimary
import com.rentech.app.ui.theme.TextSecondary
import com.rentech.app.ui.theme.TextTertiary
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.tan

/*
 * Lokasi dan peta. Peta memakai tile OpenStreetMap langsung (tanpa SDK peta), dengan atribusi
 * dan User-Agent sesuai kebijakan tile OSM. Peta hanya untuk dilihat; ketuk untuk membuka aplikasi peta.
 */

private const val UKURAN_TILE_PX = 256
private val UKURAN_TILE = 128.dp
private const val AGEN = "Rentech/${BuildConfig.VERSION_NAME} (Android; ${BuildConfig.APPLICATION_ID})"

/**
 * Peta OSM statis berpusat di [lat]/[lon] dengan penanda di tengah.
 * [radiusMeter] diisi untuk lokasi perkiraan: lingkaran ganti penanda, supaya titik pastinya tidak terkesan.
 */
@Composable
fun PetaOsm(
    lat: Double,
    lon: Double,
    modifier: Modifier = Modifier,
    zoom: Int = 14,
    radiusMeter: Double? = null,
    label: String = "",
) {
    val context = LocalContext.current
    val n = 2.0.pow(zoom)
    val latR = Math.toRadians(lat)
    val pusatX = (lon + 180) / 360 * n
    val pusatY = (1 - ln(tan(latR) + 1 / cos(latR)) / PI) / 2 * n

    BoxWithConstraints(
        modifier
            .clip(RoundedCornerShape(18.dp))
            .background(SurfaceVariant)
            .clipToBounds()
            .clickable { bukaDiPeta(context, lat, lon, label) },
    ) {
        val lebarTile = maxWidth / UKURAN_TILE
        val tinggiTile = maxHeight / UKURAN_TILE
        val kiri = pusatX - lebarTile / 2
        val atas = pusatY - tinggiTile / 2
        for (tx in floor(kiri).toInt()..floor(kiri + lebarTile).toInt()) {
            for (ty in floor(atas).toInt()..floor(atas + tinggiTile).toInt()) {
                if (ty < 0 || ty >= n) continue
                val x = ((tx % n.toInt()) + n.toInt()) % n.toInt()
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data("https://tile.openstreetmap.org/$zoom/$x/$ty.png")
                        .addHeader("User-Agent", AGEN)
                        .crossfade(true)
                        .build(),
                    contentDescription = null,
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier
                        .offset(UKURAN_TILE * (tx - kiri).toFloat(), UKURAN_TILE * (ty - atas).toFloat())
                        .size(UKURAN_TILE),
                )
            }
        }
        if (radiusMeter != null) {
            // Meter per piksel tile di garis lintang ini.
            val meterPerPx = 156_543.03392 * cos(latR) / n
            val radiusDp = UKURAN_TILE * (radiusMeter / meterPerPx / UKURAN_TILE_PX).toFloat()
            Canvas(Modifier.fillMaxSize()) {
                val r = radiusDp.toPx()
                drawCircle(Primary.copy(alpha = 0.16f), r)
                drawCircle(Primary, r, style = Stroke(2.dp.toPx()))
            }
        } else {
            Ikon(
                R.drawable.ikon_location_on, Primary,
                Modifier.align(Alignment.Center).offset(y = (-14).dp),
                ukuran = 32.dp,
            )
        }
        Text(
            "© OpenStreetMap",
            style = Teks.Keterangan,
            color = TextSecondary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .background(Surface.copy(alpha = 0.85f))
                .padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}

/** Buka titik ini di aplikasi peta yang terpasang. Diam saja kalau tidak ada aplikasi peta. */
fun bukaDiPeta(context: Context, lat: Double, lon: Double, label: String = "") {
    val q = if (label.isBlank()) "$lat,$lon" else "$lat,$lon(${Uri.encode(label)})"
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("geo:$lat,$lon?q=$q")))
    } catch (_: ActivityNotFoundException) {
    }
}

/**
 * Minta izin lokasi bila perlu, lalu ambil posisi sekarang sekali.
 * [onHasil] menerima null kalau izin ditolak atau lokasi tidak tersedia (GPS mati).
 */
@Composable
fun rememberAmbilLokasi(onHasil: (Location?) -> Unit): () -> Unit {
    val context = LocalContext.current
    val hasilTerbaru by rememberUpdatedState(onHasil)
    val izin = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { hasil ->
        if (hasil.values.any { it }) ambilPosisi(context) { hasilTerbaru(it) } else hasilTerbaru(null)
    }
    return {
        val boleh = listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            .any { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }
        if (boleh) ambilPosisi(context) { hasilTerbaru(it) }
        else izin.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
    }
}

@SuppressLint("MissingPermission")
private fun ambilPosisi(context: Context, onHasil: (Location?) -> Unit) {
    val lm = context.getSystemService(LocationManager::class.java)
    val penyedia = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
        .filter { runCatching { lm.isProviderEnabled(it) }.getOrDefault(false) }
    if (penyedia.isEmpty()) return onHasil(null)
    val terakhir = penyedia.mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }.maxByOrNull { it.time }
    // Posisi terakhir yang masih segar (≤ 2 menit) langsung dipakai; selain itu minta posisi baru.
    if (terakhir != null && System.currentTimeMillis() - terakhir.time < 120_000) return onHasil(terakhir)
    val pilihan = if (LocationManager.NETWORK_PROVIDER in penyedia) LocationManager.NETWORK_PROVIDER else penyedia.first()
    try {
        LocationManagerCompat.getCurrentLocation(
            lm, pilihan, null as android.os.CancellationSignal?, ContextCompat.getMainExecutor(context),
        ) { lokasi: Location? -> onHasil(lokasi ?: terakhir) }
    } catch (_: Exception) {
        onHasil(terakhir)
    }
}

/**
 * Pilih kecamatan dari daftar server. [denganGps] menampilkan "Pakai lokasi saat ini" yang
 * menyimpan titik GPS ke [LokasiSaya] (khusus lokasi penyewa).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PilihKecamatanSheet(
    judul: String,
    terpilih: String,
    onTutup: () -> Unit,
    onPilih: (Kecamatan) -> Unit,
    denganGps: Boolean = false,
) {
    val daftar = rememberMuat { RentechApi.lokasi() }
    val scope = rememberCoroutineScope()
    var galatGps by remember { mutableStateOf<String?>(null) }
    var mencari by remember { mutableStateOf(false) }
    val ambilLokasi = rememberAmbilLokasi { lokasi ->
        mencari = false
        val semua = daftar.data
        if (lokasi == null || semua == null) {
            galatGps = "Lokasi tidak bisa dibaca. Nyalakan GPS dan izinkan akses lokasi, atau pilih kecamatan."
        } else {
            scope.launch {
                LokasiSaya.pakaiTitik(lokasi.latitude, lokasi.longitude, semua)
                onTutup()
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onTutup,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RectangleShape,
        containerColor = Surface,
        scrimColor = Color(0x730A0D12),
        dragHandle = {
            Box(Modifier.padding(top = 13.dp).size(34.dp, 5.dp).clip(RoundedCornerShape(3.dp)).background(Outline))
        },
    ) {
        Column(
            Modifier.navigationBarsPadding().padding(start = 21.dp, end = 21.dp, top = 21.dp, bottom = 13.dp),
            verticalArrangement = Arrangement.spacedBy(13.dp),
        ) {
            Text(judul, style = Teks.Judul, color = TextPrimary)
            Text("Rentech sedang diuji coba di Kota Medan.", style = Teks.Isi, color = TextSecondary)
            if (denganGps) {
                BarisLokasi(
                    ikon = R.drawable.ikon_my_location,
                    teks = if (mencari) "Mencari lokasimu…" else "Pakai lokasi saat ini",
                    aktif = false,
                    warnaTeks = Primary,
                ) {
                    galatGps = null
                    mencari = true
                    ambilLokasi()
                }
                galatGps?.let { PesanGalat(it) }
            }
            KontenMuat(daftar) { semua ->
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    items(semua, key = { it.nama }) { k ->
                        BarisLokasi(R.drawable.ikon_location_on, k.nama, aktif = k.nama == terpilih) { onPilih(k) }
                    }
                }
            }
        }
    }
}

@Composable
private fun BarisLokasi(ikon: Int, teks: String, aktif: Boolean, warnaTeks: Color = TextPrimary, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(13.dp))
            .background(if (aktif) PrimaryContainer else Surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 13.dp),
        horizontalArrangement = Arrangement.spacedBy(13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Ikon(ikon, if (aktif) Primary else TextTertiary, ukuran = 20.dp)
        Text(teks, style = if (aktif) Teks.IsiTebal else Teks.Isi, color = warnaTeks, modifier = Modifier.weight(1f))
        if (aktif) Ikon(R.drawable.ikon_check, Primary, ukuran = 18.dp)
    }
}

/** Tombol lokasi kecil, misalnya "Medan Baru ▾" di beranda. */
@Composable
fun TombolLokasi(nama: String, onClick: () -> Unit, modifier: Modifier = Modifier, tinggi: Dp = 36.dp) {
    Row(
        modifier
            .heightIn(min = tinggi)
            .kartu()
            .clickable(onClick = onClick)
            .padding(start = 10.dp, end = 13.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Ikon(R.drawable.ikon_location_on, Primary, ukuran = 16.dp)
        Text(nama, style = Teks.Label, color = TextPrimary)
        Ikon(R.drawable.ikon_keyboard_arrow_down, TextTertiary, ukuran = 16.dp)
    }
}
