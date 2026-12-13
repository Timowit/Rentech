package com.rentech.app.ui.komponen

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.rentech.app.R
import com.rentech.app.data.PengaturanNotifikasi
import com.rentech.app.data.Sesi
import com.rentech.app.notifikasi.NotifikasiHp
import com.rentech.app.ui.theme.Error
import com.rentech.app.ui.theme.Surface

/** Lonceng di beranda. Titik merah = ada notifikasi yang belum dibaca. Izin Android 13 ditanya sekali di sini. */
@Composable
fun TombolNotifikasi(onClick: () -> Unit) {
    val izin = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) {
        if (Sesi.token == null) return@LaunchedEffect
        NotifikasiHp.segarkan()
        if (Build.VERSION.SDK_INT >= 33 && PengaturanNotifikasi.perluTanyaIzin()) izin.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
    Box {
        TombolBulat(R.drawable.ikon_notifications, onClick = onClick)
        if (NotifikasiHp.adaBaru) {
            Box(Modifier.align(Alignment.TopEnd).size(12.dp).clip(CircleShape).background(Error).border(2.dp, Surface, CircleShape))
        }
    }
}
