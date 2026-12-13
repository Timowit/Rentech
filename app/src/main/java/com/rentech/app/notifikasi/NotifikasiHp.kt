package com.rentech.app.notifikasi

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.rentech.app.MainActivity
import com.rentech.app.R
import com.rentech.app.data.GagalApi
import com.rentech.app.data.Notifikasi
import com.rentech.app.data.PengaturanNotifikasi
import com.rentech.app.data.RentechApi
import com.rentech.app.data.Sesi
import com.rentech.app.data.yangPerluDikabarkan
import java.util.concurrent.TimeUnit

private const val KANAL_PESANAN = "pesanan"
private const val KANAL_CHAT = "chat"
private const val EKSTRA_BUKA = "buka_notifikasi"
private const val MAKS_SEKALI = 5

/**
 * Notifikasi di bilah status HP. Aplikasi bertanya ke server sekitar tiap 15 menit (batas tercepat Android
 * untuk pekerjaan berkala), jadi kabar bisa terlambat sedikit. Yang seketika butuh Firebase Cloud Messaging.
 */
object NotifikasiHp {
    /** Notifikasi HP baru saja diketuk: navigasi membuka daftar notifikasi lalu mematikannya lagi. */
    var perluDibuka by mutableStateOf(false)

    /** Titik merah di ikon lonceng. */
    var adaBaru by mutableStateOf(false)
        private set

    fun terimaIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(EKSTRA_BUKA, false) != true) return
        intent.removeExtra(EKSTRA_BUKA)
        perluDibuka = true
    }

    fun jadwalkan(context: Context) {
        val manajer = context.getSystemService(NotificationManager::class.java)
        manajer.createNotificationChannel(NotificationChannel(KANAL_PESANAN, "Pesanan dan pembayaran", NotificationManager.IMPORTANCE_HIGH))
        manajer.createNotificationChannel(NotificationChannel(KANAL_CHAT, "Pesan chat", NotificationManager.IMPORTANCE_HIGH))
        val kerja = PeriodicWorkRequestBuilder<CekNotifikasiWorker>(15, TimeUnit.MINUTES)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork("cek_notifikasi", ExistingPeriodicWorkPolicy.KEEP, kerja)
    }

    /** Perbarui titik merah. Gagal jaringan diabaikan: titiknya hanya tidak berubah. */
    suspend fun segarkan() {
        if (Sesi.token == null) return
        try {
            adaBaru = RentechApi.notifikasi().any { !it.dibaca }
        } catch (_: GagalApi) {
        }
    }

    /** Daftar dibuka di aplikasi, jadi tidak perlu dikabarkan lagi lewat bilah status. */
    suspend fun sudahDilihat(semua: List<Notifikasi>) {
        semua.maxOfOrNull { it.id }?.let { PengaturanNotifikasi.simpanTerakhir(it) }
    }

    @SuppressLint("MissingPermission") // areNotificationsEnabled juga false kalau izin Android 13 belum diberikan.
    fun tampilkan(context: Context, daftar: List<Notifikasi>) {
        val manajer = NotificationManagerCompat.from(context)
        if (!manajer.areNotificationsEnabled()) return
        val buka = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).putExtra(EKSTRA_BUKA, true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        daftar.takeLast(MAKS_SEKALI).forEach { n ->
            val isi = NotificationCompat.Builder(context, if (n.tujuan == "chat") KANAL_CHAT else KANAL_PESANAN)
                .setSmallIcon(R.drawable.ikon_notifications)
                .setColor(context.getColor(R.color.rentech_biru))
                .setContentTitle(n.judul)
                .setContentText(n.isi)
                .setStyle(NotificationCompat.BigTextStyle().bigText(n.isi))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setContentIntent(buka)
                .setAutoCancel(true)
                .build()
            manajer.notify(n.id, isi)
        }
    }
}

/** Dijalankan Android di belakang layar, juga saat aplikasi tertutup. */
class CekNotifikasiWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        // Proses bisa dibuka khusus untuk pekerjaan ini, jadi penyimpanan dipasang di sini juga.
        if (Sesi.token == null) Sesi.pasang(applicationContext)
        PengaturanNotifikasi.pasang(applicationContext)
        if (Sesi.token == null) return Result.success()
        val semua = try {
            RentechApi.notifikasi()
        } catch (_: GagalApi) {
            return Result.success() // dicoba lagi di jadwal berikutnya
        }
        val baru = yangPerluDikabarkan(semua, PengaturanNotifikasi.terakhir(), PengaturanNotifikasi.pesanan, PengaturanNotifikasi.chat)
        PengaturanNotifikasi.simpanTerakhir(semua.maxOfOrNull { it.id } ?: 0)
        NotifikasiHp.tampilkan(applicationContext, baru)
        return Result.success()
    }
}
