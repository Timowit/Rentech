package com.rentech.server

import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import io.ktor.http.ContentType
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import com.rentech.server.admin.LayananAdmin
import com.rentech.server.admin.rutAdmin
import com.rentech.server.akun.LayananKode
import com.rentech.server.akun.PengirimPesan
import com.rentech.server.akun.pasangAuth
import com.rentech.server.akun.pengirimDariKonfigurasi
import com.rentech.server.akun.rutAkun
import com.rentech.server.db.buatDataSource
import com.rentech.server.foto.Penyimpanan
import com.rentech.server.foto.rutFoto
import com.rentech.server.bantuan.BantuanLayanan
import com.rentech.server.bantuan.rutBantuan
import com.rentech.server.barang.rutBarang
import com.rentech.server.daftartunggu.rutDaftarTunggu
import com.rentech.server.barang.rutLokasi
import com.rentech.server.notifikasi.rutNotifikasi
import com.rentech.server.sosial.rutPesan
import com.rentech.server.sosial.rutUlasan
import com.rentech.server.notifikasi.NotifikasiLayanan
import com.rentech.server.pesanan.PencairanLayanan
import com.rentech.server.pesanan.PesananLayanan
import com.rentech.server.pesanan.rutPendapatan
import com.rentech.server.pesanan.rutPesanan
import com.rentech.server.seed.jalankanSeed
import com.rentech.server.verifikasi.VerifikasiLayanan
import com.rentech.server.verifikasi.rutVerifikasi
import com.rentech.server.db.migrasi
import org.jetbrains.exposed.v1.jdbc.Database
import java.time.LocalDate
import java.time.ZonedDateTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.sql.DataSource

/** Kegagalan yang boleh dilihat klien: status HTTP beserta pesan berbahasa Indonesia. */
class Gagal(val status: HttpStatusCode, pesan: String) : RuntimeException(pesan)

@Serializable
data class PesanGagal(val pesan: String)

val jsonRentech = Json { ignoreUnknownKeys = true; encodeDefaults = true }

/** Plugin dasar dan health check. Tidak butuh database. */
fun Application.modulDasar() {
    install(ContentNegotiation) { json(jsonRentech) }
    install(StatusPages) {
        exception<Gagal> { call, e -> call.respond(e.status, PesanGagal(e.message ?: "")) }
        exception<io.ktor.server.plugins.BadRequestException> { call, _ ->
            call.respond(HttpStatusCode.BadRequest, PesanGagal("Permintaan tidak lengkap"))
        }
    }
    routing {
        get("/sehat") { call.respondText("""{"status":"ok"}""", ContentType.Application.Json) }
    }
}

/** Seluruh server: modul dasar ditambah semua rute yang memakai database. */
fun Application.modul(
    k: Konfigurasi,
    db: DataSource,
    pengirim: PengirimPesan? = pengirimDariKonfigurasi(k),
    hariIni: () -> LocalDate = { LocalDate.now(ZONA_WIB) },
) {
    Database.connect(db)
    modulDasar()
    pasangAuth(k)
    val penyimpanan = Penyimpanan(k.fotoDir)
    val notifikasi = NotifikasiLayanan()
    val verifikasi = VerifikasiLayanan(penyimpanan, notifikasi)
    val pesanan = PesananLayanan(penyimpanan, notifikasi, hariIni)
    val bantuan = BantuanLayanan()
    val pencairan = PencairanLayanan(notifikasi)
    routing {
        rutAkun(k, LayananKode(k, pengirim), penyimpanan, pencairan)
        rutFoto(penyimpanan)
        rutVerifikasi(verifikasi)
        rutBarang(penyimpanan)
        rutLokasi()
        rutPesanan(pesanan)
        rutPendapatan()
        rutUlasan()
        rutPesan(notifikasi)
        rutNotifikasi()
        rutBantuan(bantuan)
        rutDaftarTunggu()
    }
    rutAdmin(k, LayananAdmin(verifikasi, pesanan, bantuan, penyimpanan, pencairan, notifikasi))
}

/** Cek pengingat pengembalian tiap jam selama server hidup. Kegagalan sekali jalan tidak menghentikannya. */
private fun Application.pasangPengingat(penyimpanan: Penyimpanan) {
    val pesanan = PesananLayanan(penyimpanan, NotifikasiLayanan())
    launch(Dispatchers.IO) {
        while (isActive) {
            // Jangan membangunkan orang: hanya antara pukul 07.00 dan 20.59 WIB.
            if (ZonedDateTime.now(ZONA_WIB).hour in 7..20) {
                runCatching { pesanan.ingatkanPengembalian() }
                    .onFailure { org.slf4j.LoggerFactory.getLogger("Rentech").warn("Pengingat pengembalian gagal", it) }
            }
            delay(60 * 60 * 1000L)
        }
    }
}

fun main() {
    val k = Konfigurasi.dariEnv()
    if (!k.otpDev && (k.brevoApiKey == null || k.emailPengirim == null)) {
        org.slf4j.LoggerFactory.getLogger("Rentech").warn("OTP_DEV mati dan BREVO_API_KEY/EMAIL_PENGIRIM kosong: kode OTP tidak bisa dikirim.")
    }
    val port = System.getenv("PORT")?.toIntOrNull() ?: 8080
    val db = buatDataSource(k)
    migrasi(db)
    jalankanSeed(db, k, Penyimpanan(k.fotoDir))
    embeddedServer(Netty, port = port, host = "0.0.0.0") {
        modul(k, db)
        pasangPengingat(Penyimpanan(k.fotoDir))
    }.start(wait = true)
}
