package com.rentech.app.ui.komponen

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import com.rentech.app.ui.theme.Error
import com.rentech.app.ui.theme.Surface
import com.rentech.app.ui.theme.Teks
import com.rentech.app.ui.theme.TextPrimary
import com.rentech.app.ui.theme.TextSecondary

/** Tanya dulu sebelum tindakan yang tidak bisa diurungkan. */
@Composable
fun DialogKonfirmasi(judul: String, isi: String, teksYa: String, onYa: () -> Unit, onTutup: () -> Unit) {
    AlertDialog(
        onDismissRequest = onTutup,
        containerColor = Surface,
        title = { Text(judul, style = Teks.Judul, color = TextPrimary) },
        text = { Text(isi, style = Teks.Isi, color = TextSecondary) },
        confirmButton = { TextButton(onClick = { onTutup(); onYa() }) { Text(teksYa, style = Teks.IsiTebal, color = Error) } },
        dismissButton = { TextButton(onClick = onTutup) { Text("Kembali", style = Teks.IsiTebal, color = TextPrimary) } },
    )
}
