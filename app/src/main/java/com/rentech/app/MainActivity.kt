package com.rentech.app

import com.rentech.app.notifikasi.NotifikasiHp
import com.rentech.app.data.PengaturanNotifikasi
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.rentech.app.data.Favorit
import com.rentech.app.data.LokasiSaya
import com.rentech.app.data.Sesi
import com.rentech.app.navigasi.RentechNavHost
import kotlinx.coroutines.runBlocking
import com.rentech.app.ui.theme.RentechTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Baca token tersimpan sekali saat aplikasi dibuka (file kecil, selesai dalam hitungan milidetik).
        runBlocking {
            Sesi.pasang(this@MainActivity)
            LokasiSaya.pasang(this@MainActivity)
            Favorit.pasang(this@MainActivity)
            PengaturanNotifikasi.pasang(this@MainActivity)
        }
        NotifikasiHp.jadwalkan(this)
        NotifikasiHp.terimaIntent(intent)
        enableEdgeToEdge()
        setContent {
            RentechTheme {
                RentechNavHost()
            }
        }
    }

    /** Notifikasi diketuk saat aplikasi sudah terbuka (launchMode singleTop). */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        NotifikasiHp.terimaIntent(intent)
    }
}
