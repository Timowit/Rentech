package com.rentech.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

/** Sisi terpanjang foto yang dikirim ke server. Cukup tajam untuk KTP, jauh di bawah batas 5 MB. */
private const val SISI_MAKS = 1600

/**
 * Foto dari galeri atau kamera → JPEG kecil yang diterima server.
 * Format apa pun (HEIC, WebP, PNG) diubah ke JPEG, dan foto besar diperkecil.
 */
suspend fun bacaFotoUntukUnggah(context: Context, uri: Uri): ByteArray = withContext(Dispatchers.IO) {
    val bitmap = try {
        if (Build.VERSION.SDK_INT >= 28) {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
                val (w, h) = info.size.width to info.size.height
                val skala = minOf(1f, SISI_MAKS.toFloat() / maxOf(w, h))
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.setTargetSize((w * skala).toInt().coerceAtLeast(1), (h * skala).toInt().coerceAtLeast(1))
            }
        } else {
            context.contentResolver.openInputStream(uri).use { BitmapFactory.decodeStream(it) }
                ?.let { kecilkan(it) }
        }
    } catch (e: Exception) {
        null
    } ?: throw GagalApi("Foto tidak bisa dibaca. Coba pilih foto lain.")

    ByteArrayOutputStream().use { keluar ->
        bitmap.compress(Bitmap.CompressFormat.JPEG, 85, keluar)
        keluar.toByteArray()
    }
}

private fun kecilkan(b: Bitmap): Bitmap {
    val skala = minOf(1f, SISI_MAKS.toFloat() / maxOf(b.width, b.height))
    if (skala >= 1f) return b
    return Bitmap.createScaledBitmap(b, (b.width * skala).toInt(), (b.height * skala).toInt(), true)
}
