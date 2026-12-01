package com.rentech.app.ui.komponen

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.rentech.app.R
import com.rentech.app.ui.theme.OnPrimary
import com.rentech.app.ui.theme.Outline
import com.rentech.app.ui.theme.Primary
import com.rentech.app.ui.theme.PrimaryContainer
import com.rentech.app.ui.theme.Surface
import com.rentech.app.ui.theme.Teks
import com.rentech.app.ui.theme.TextPrimary
import com.rentech.app.ui.theme.TextTertiary

/**
 * Deret foto kondisi barang dari galeri, misalnya saat serah terima atau saat barang kembali.
 * [foto] berisi Uri dalam bentuk teks. Ketuk foto untuk menghapusnya.
 */
@Composable
fun DeretFoto(judul: String, foto: SnapshotStateList<String>, maks: Int, keterangan: String? = null) {
    val pilih = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(maks)) { uri: List<Uri> ->
        uri.forEach { if (foto.size < maks) foto.add(it.toString()) }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(judul, style = Teks.Label, color = TextPrimary)
            Text("${foto.size}/$maks", style = Teks.Keterangan, color = TextTertiary)
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(13.dp)) {
            foto.forEachIndexed { i, uri ->
                Box(Modifier.size(89.dp).clip(RoundedCornerShape(16.dp)).clickable { foto.removeAt(i) }) {
                    FotoUrl(uri, Modifier.fillMaxSize())
                    Box(
                        Modifier.align(Alignment.TopEnd).padding(6.dp).size(22.dp).clip(CircleShape).background(Color(0x8C121726)),
                        contentAlignment = Alignment.Center,
                    ) { Ikon(R.drawable.ikon_close, OnPrimary, ukuran = 13.dp) }
                }
            }
            if (foto.size < maks) {
                val bentuk = RoundedCornerShape(16.dp)
                Box(
                    Modifier
                        .size(89.dp)
                        .clip(bentuk)
                        .background(if (foto.isEmpty()) PrimaryContainer else Surface)
                        .border(1.5.dp, if (foto.isEmpty()) Primary else Outline, bentuk)
                        .clickable { pilih.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    contentAlignment = Alignment.Center,
                ) { Ikon(R.drawable.ikon_add_a_photo, if (foto.isEmpty()) Primary else TextTertiary) }
            }
        }
        keterangan?.let { Text(it, style = Teks.Keterangan, color = TextTertiary) }
    }
}
