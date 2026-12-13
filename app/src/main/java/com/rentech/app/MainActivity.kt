package com.rentech.app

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
        }
        enableEdgeToEdge()
        setContent {
            RentechTheme {
                RentechNavHost()
            }
        }
    }
}
