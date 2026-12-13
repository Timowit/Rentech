package com.rentech.app.ui.jelajah

import com.rentech.app.ui.theme.Warning
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rentech.app.R
import kotlinx.coroutines.launch
import com.rentech.app.data.Barang
import com.rentech.app.data.Favorit
import com.rentech.app.data.rupiah
import com.rentech.app.data.teksRating
import com.rentech.app.ui.komponen.FotoUrl
import com.rentech.app.ui.komponen.HargaPerHari
import com.rentech.app.ui.komponen.Ikon
import com.rentech.app.ui.komponen.TombolBulat
import com.rentech.app.ui.komponen.kartu
import com.rentech.app.ui.theme.Error
import com.rentech.app.ui.theme.Success
import com.rentech.app.ui.theme.Teks
import com.rentech.app.ui.theme.TextPrimary
import com.rentech.app.ui.theme.TextTertiary

/** Kartu barang di beranda dan hasil pencarian. */
@Composable
fun KartuBarang(barang: Barang, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val disimpan = barang.id in Favorit.id
    val scope = rememberCoroutineScope()
    Column(modifier.kartu().clickable(onClick = onClick)) {
        Box(Modifier.fillMaxWidth().height(110.dp)) {
            FotoUrl(barang.foto, Modifier.fillMaxWidth().height(110.dp))
            Box(Modifier.align(Alignment.TopEnd).padding(8.dp)) {
                TombolBulat(
                    ikon = R.drawable.ikon_favorite,
                    onClick = { scope.launch { Favorit.ganti(barang.id) } },
                    ukuran = 34.dp,
                    ukuranIkon = 18.dp,
                    bergaris = false,
                    warnaIkon = if (disimpan) Error else TextPrimary,
                )
            }
        }
        Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(
                barang.nama,
                style = Teks.IsiTebal,
                color = TextPrimary,
                minLines = 2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            HargaPerHari(rupiah(barang.hargaPerHari))
            Row(
                Modifier.padding(top = 3.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (barang.pemilik.terverifikasi) {
                    Ikon(R.drawable.ikon_verified_fill, Success, ukuran = 14.dp)
                    Text(
                        "Terverifikasi", style = Teks.Keterangan, color = Success, maxLines = 1,
                        overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
                    )
                    Text("·", style = Teks.Keterangan, color = TextTertiary)
                }
                barang.rating?.let { n ->
                    Ikon(R.drawable.ikon_star_fill, Warning, ukuran = 14.dp)
                    Text(teksRating(n), style = Teks.Keterangan, color = TextPrimary, maxLines = 1)
                    Text("·", style = Teks.Keterangan, color = TextTertiary)
                }
                Text(barang.jarak, style = Teks.Keterangan, color = TextTertiary, maxLines = 1)
            }
        }
    }
}
