package com.rentech.app.navigasi

import com.rentech.app.ui.profil.SyaratScreen
import com.rentech.app.ui.profil.HapusAkunScreen
import com.rentech.app.ui.profil.RekeningScreen
import com.rentech.app.ui.profil.GantiSandiScreen
import com.rentech.app.ui.profil.UbahProfilScreen
import com.rentech.app.ui.profil.PengaturanScreen
import com.rentech.app.notifikasi.NotifikasiHp
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import androidx.navigation.compose.rememberNavController
import com.rentech.app.ui.chat.ChatPemilikScreen
import com.rentech.app.ui.chat.DaftarChatScreen
import com.rentech.app.ui.jelajah.BarangTersimpanScreen
import com.rentech.app.ui.pemilik.BarangSayaScreen
import com.rentech.app.ui.pemilik.UbahBarangScreen
import com.rentech.app.data.GagalApi
import com.rentech.app.ui.login.AturUlangSandiScreen
import com.rentech.app.ui.login.DaftarScreen
import com.rentech.app.ui.login.LupaSandiScreen
import com.rentech.app.ui.login.MasukScreen
import com.rentech.app.ui.login.OtpScreen
import com.rentech.app.ui.notifikasi.NotifikasiScreen
import com.rentech.app.ui.notifikasi.TujuanNotifikasi
import com.rentech.app.ui.pemilik.BerandaPemilikScreen
import com.rentech.app.ui.pemilik.HargaKetersediaanScreen
import com.rentech.app.ui.pemilik.PendapatanScreen
import com.rentech.app.ui.pemilik.PengembalianScreen
import com.rentech.app.ui.pemilik.PermintaanScreen
import androidx.compose.runtime.LaunchedEffect
import android.net.Uri
import com.rentech.app.data.Akun
import com.rentech.app.data.Barang
import com.rentech.app.ui.pemilik.DataPemilik
import com.rentech.app.ui.pemilik.DraftBarang
import com.rentech.app.data.Sesi
import com.rentech.app.ui.komponen.Hasil
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import com.rentech.app.data.Pengguna
import com.rentech.app.data.Pesanan
import com.rentech.app.data.RentechApi
import com.rentech.app.ui.komponen.LayarMuat
import com.rentech.app.ui.komponen.rememberMuat
import com.rentech.app.ui.sewa.tanggalLengkap
import com.rentech.app.ui.jelajah.BerandaScreen
import com.rentech.app.ui.jelajah.DaftarTungguScreen
import com.rentech.app.ui.jelajah.DetailBarangScreen
import com.rentech.app.ui.jelajah.PerlindunganScreen
import com.rentech.app.ui.jelajah.ProfilPemilikScreen
import com.rentech.app.ui.jelajah.HasilPencarianScreen
import com.rentech.app.ui.jelajah.PencarianScreen
import com.rentech.app.ui.pemilik.TambahBarangScreen
import com.rentech.app.ui.profil.BantuanScreen
import com.rentech.app.ui.profil.HubungiTimScreen
import com.rentech.app.ui.profil.TopikBantuan
import com.rentech.app.ui.sewa.DraftSewa
import com.rentech.app.ui.sewa.MenungguKonfirmasiScreen
import com.rentech.app.ui.sewa.MetodePembayaranScreen
import com.rentech.app.ui.sewa.PilihTanggalScreen
import com.rentech.app.ui.sewa.RingkasanSewaScreen
import com.rentech.app.ui.sewa.SerahTerimaScreen
import com.rentech.app.ui.sewa.TransferScreen
import com.rentech.app.ui.sewasaya.KonfirmasiTerimaScreen
import com.rentech.app.ui.sewasaya.SewaSayaScreen
import com.rentech.app.ui.sewasaya.UlasanScreen
import com.rentech.app.ui.profil.ProfilScreen
import com.rentech.app.ui.onboarding.OnboardingScreen
import com.rentech.app.ui.onboarding.Peran
import com.rentech.app.ui.onboarding.SplashScreen
import com.rentech.app.ui.verifikasi.VerifikasiDiperiksaScreen
import com.rentech.app.ui.verifikasi.VerifikasiDitolakScreen
import com.rentech.app.ui.verifikasi.VerifikasiIdentitasScreen

object Rute {
    const val SPLASH = "splash"
    const val ONBOARDING = "onboarding"
    const val MASUK = "masuk"
    const val DAFTAR = "daftar"
    const val OTP = "otp?email={email}&catatan={catatan}"

    fun otp(email: String, catatan: String) = "otp?email=${Uri.encode(email)}&catatan=${Uri.encode(catatan)}"
    const val LUPA_SANDI = "lupa_sandi"
    const val ATUR_ULANG_SANDI = "atur_ulang_sandi?email={email}&catatan={catatan}"

    fun aturUlangSandi(email: String, catatan: String) = "atur_ulang_sandi?email=${Uri.encode(email)}&catatan=${Uri.encode(catatan)}"
    const val VERIFIKASI_IDENTITAS = "verifikasi_identitas"
    const val VERIFIKASI_DIPERIKSA = "verifikasi_diperiksa"
    const val VERIFIKASI_DITOLAK = "verifikasi_ditolak"
    const val BERANDA = "beranda"
    const val PENCARIAN = "pencarian?q={q}"
    const val HASIL = "hasil?q={q}&filter={filter}"

    const val DETAIL = "barang/{id}"
    const val PERLINDUNGAN = "perlindungan"
    const val DAFTAR_TUNGGU = "daftar_tunggu"
    const val SEWA_TANGGAL = "sewa_tanggal"
    const val SEWA_SERAH = "sewa_serah_terima"
    const val SEWA_RINGKASAN = "sewa_ringkasan"
    const val SEWA_METODE = "sewa_metode"
    const val SEWA_TRANSFER = "sewa_transfer?alur={alur}"

    /** [alur] = true kalau dibuka langsung dari alur sewa, false kalau dari Sewa saya. */
    fun sewaTransfer(alur: Boolean) = "sewa_transfer?alur=$alur"
    const val SEWA_MENUNGGU = "sewa_menunggu"
    const val SEWA_SAYA = "sewa_saya"
    const val KONFIRMASI_TERIMA = "konfirmasi_terima"
    const val ULASAN = "ulasan"
    const val ULASAN_PENYEWA = "ulasan_penyewa"
    const val DAFTAR_CHAT = "daftar_chat"
    const val TERSIMPAN = "tersimpan"
    const val BARANG_SAYA = "barang_saya"
    const val UBAH_BARANG = "ubah_barang"
    const val CHAT = "chat"
    const val PROFIL_PEMILIK = "pemilik/{id}"

    fun profilPemilik(penggunaId: Int) = "pemilik/$penggunaId"

    fun detail(id: Int) = "barang/$id"
    fun pencarian(q: String = "") = "pencarian?q=${Uri.encode(q)}"
    fun hasil(q: String, bukaFilter: Boolean = false) = "hasil?q=${Uri.encode(q)}&filter=$bukaFilter"
    const val BERANDA_PEMILIK = "beranda_pemilik"
    const val TAMBAH_BARANG = "tambah_barang"
    const val HARGA_BARANG = "harga_barang"
    const val PERMINTAAN = "permintaan"
    const val PENGEMBALIAN = "pengembalian"
    const val PENDAPATAN = "pendapatan"
    const val PROFIL = "profil"
    const val BANTUAN = "bantuan"
    const val NOTIFIKASI = "notifikasi"
    const val HUBUNGI_TIM = "hubungi_tim?verifikasi={verifikasi}&laporan={laporan}"
    const val PENGATURAN = "pengaturan"
    const val UBAH_PROFIL = "ubah_profil"
    const val GANTI_SANDI = "ganti_sandi"
    const val REKENING = "rekening"
    const val HAPUS_AKUN = "hapus_akun"
    const val SYARAT = "syarat"

    /** Buka Hubungi tim dengan topik laporan dan pesan yang sudah terisi. */
    fun laporkan(b: Barang) = "hubungi_tim?laporan=${Uri.encode("Barang: ${b.nama} (nomor ${b.id}), pemilik ${b.pemilik.nama}. Alasan: ")}"

    fun hubungiTim(verifikasiDitolak: Boolean = false) = "hubungi_tim?verifikasi=$verifikasiDitolak"
}

/** Yang perlu diketahui layar chat: barang yang dibicarakan, lawan bicara, dan keterangan pesanan. */
private data class KonteksChat(
    val barang: Barang,
    val lawan: Pengguna,
    val keterangan: String,
    val danaDitahan: Boolean?,
    /** Id penyewa kalau yang membuka chat adalah pemilik. */
    val dengan: Int? = null,
)

/** Keterangan pesanan di kartu chat, misalnya "Sab, 12 Des 2026 – Sel, 15 Des 2026". */
private fun keteranganPesanan(p: Pesanan) = "${tanggalLengkap(p.tanggalMulai)} – ${tanggalLengkap(p.tanggalSelesai)}"

private fun danaDitahan(p: Pesanan): Boolean = !p.tunai

@Composable
fun RentechNavHost() {
    val nav = rememberNavController()
    var peran by rememberSaveable { mutableStateOf(Peran.Penyewa) }
    val draft = remember { DraftSewa() }

    // Data yang dibawa dari satu layar ke layar berikutnya. Kalau hilang (misalnya aplikasi dimatikan sistem),
    // layar tujuan kembali ke layar sebelumnya.
    var barangDilihat by remember { mutableStateOf<Barang?>(null) }
    var pesananTerpilih by remember { mutableStateOf<Pesanan?>(null) }
    var barangDiubah by remember { mutableStateOf<Barang?>(null) }
    var konteksChat by remember { mutableStateOf<KonteksChat?>(null) }

    fun bukaChat(k: KonteksChat) {
        konteksChat = k
        nav.navigate(Rute.CHAT)
    }

    // Akun yang sedang masuk. null = belum masuk atau belum dimuat.
    var akun by remember { mutableStateOf<Akun?>(null) }
    val scope = rememberCoroutineScope()

    /** Setelah masuk atau OTP: buka layar sesuai status verifikasi dan peran akun. */
    fun lanjutkan(a: Akun) {
        akun = a
        peran = if (a.peranAktif == "pemilik") Peran.Pemilik else Peran.Penyewa
        when (a.statusVerifikasi) {
            "belum" -> nav.navigate(Rute.VERIFIKASI_IDENTITAS) { popUpTo(0) { inclusive = true } }
            "ditolak" -> nav.navigate(Rute.VERIFIKASI_DITOLAK) { popUpTo(0) { inclusive = true } }
            else -> nav.mulaiSebagai(peran)
        }
    }

    val draftBarang = remember { DraftBarang() }

    /** Barang milik akun ini dan pesanan yang masuk untuknya. */
    suspend fun muatDataPemilik(): DataPemilik {
        return DataPemilik(RentechApi.barangSaya(), RentechApi.pesananMasuk())
    }

    /** Buka daftar pesanan sebagai [tujuan]. Kalau akun sedang di peran lain, perannya dipindahkan dulu. */
    fun bukaPesanan(tujuan: Peran) {
        scope.launch {
            if (peran != tujuan) {
                try {
                    akun = RentechApi.gantiPeran(if (tujuan == Peran.Pemilik) "pemilik" else "penyewa")
                } catch (e: GagalApi) {
                    return@launch
                }
                peran = tujuan
                nav.mulaiSebagai(tujuan)
            }
            if (tujuan == Peran.Pemilik) nav.bukaTabPemilik(2) else nav.bukaTabPenyewa(2)
        }
    }

    // Token ditolak server (kedaluwarsa atau dicabut): kembali ke layar Masuk.
    LaunchedEffect(Unit) {
        Sesi.keluarPaksa.collect {
            akun = null
            nav.navigate(Rute.MASUK) { popUpTo(0) { inclusive = true } }
        }
    }

    // Notifikasi HP diketuk: tunggu sampai beranda terbuka (token sudah dicek), lalu buka daftar notifikasi.
    val layar by nav.currentBackStackEntryAsState()
    LaunchedEffect(NotifikasiHp.perluDibuka, layar) {
        val rute = layar?.destination?.route ?: return@LaunchedEffect
        if (NotifikasiHp.perluDibuka && Sesi.token != null && rute != Rute.SPLASH) {
            NotifikasiHp.perluDibuka = false
            if (rute != Rute.NOTIFIKASI) nav.navigate(Rute.NOTIFIKASI)
        }
    }

    NavHost(navController = nav, startDestination = Rute.SPLASH) {
        composable(Rute.SPLASH) {
            // Sambil animasi berjalan, cek apakah token tersimpan masih berlaku.
            val cek = rememberMuat { if (Sesi.token == null) null else RentechApi.saya() }
            var animasiSelesai by remember { mutableStateOf(false) }
            SplashScreen(onSelesai = { animasiSelesai = true })
            LaunchedEffect(animasiSelesai, cek.hasil) {
                if (!animasiSelesai) return@LaunchedEffect
                when (val h = cek.hasil) {
                    Hasil.Memuat -> {}
                    is Hasil.Berhasil -> h.data?.let(::lanjutkan)
                        ?: nav.navigate(Rute.ONBOARDING) { popUpTo(Rute.SPLASH) { inclusive = true } }
                    // Server tidak terjangkau tapi token ada: buka beranda; layarnya menampilkan Coba lagi.
                    is Hasil.Gagal -> if (Sesi.token != null) nav.mulaiSebagai(peran)
                        else nav.navigate(Rute.MASUK) { popUpTo(Rute.SPLASH) { inclusive = true } }
                }
            }
        }
        composable(Rute.ONBOARDING) {
            OnboardingScreen(onSelesai = { dipilih ->
                peran = dipilih
                nav.navigate(Rute.MASUK) { popUpTo(Rute.ONBOARDING) { inclusive = true } }
            })
        }
        composable(Rute.MASUK) {
            MasukScreen(
                onMasuk = ::lanjutkan,
                onPerluOtp = { email, catatan -> nav.navigate(Rute.otp(email, catatan)) },
                onLupaSandi = { nav.navigate(Rute.LUPA_SANDI) },
                onDaftar = { nav.navigate(Rute.DAFTAR) },
            )
        }
        composable(Rute.DAFTAR) {
            DaftarScreen(
                onKembali = { nav.popBackStack() },
                onBuatAkun = { email, catatan -> nav.navigate(Rute.otp(email, catatan)) },
                onMasuk = { nav.popBackStack(Rute.MASUK, inclusive = false) },
                onSyarat = { nav.navigate(Rute.SYARAT) },
            )
        }
        composable(
            Rute.OTP,
            arguments = listOf(
                navArgument("email") { type = NavType.StringType; defaultValue = "" },
                navArgument("catatan") { type = NavType.StringType; defaultValue = "" },
            ),
        ) { entri ->
            OtpScreen(
                email = entri.arguments?.getString("email").orEmpty(),
                catatanAwal = entri.arguments?.getString("catatan").orEmpty(),
                onKembali = { nav.popBackStack() },
                onVerifikasi = { a ->
                    // Peran yang dipilih di onboarding disimpan ke akun baru.
                    if (peran == Peran.Pemilik && a.peranAktif != "pemilik") {
                        scope.launch { lanjutkan(runCatching { RentechApi.gantiPeran("pemilik") }.getOrDefault(a)) }
                    } else {
                        lanjutkan(a)
                    }
                },
                onGantiNomor = { nav.popBackStack() },
            )
        }
        composable(Rute.LUPA_SANDI) {
            LupaSandiScreen(
                onKembali = { nav.popBackStack() },
                onKodeDikirim = { email, catatan -> nav.navigate(Rute.aturUlangSandi(email, catatan)) },
            )
        }
        composable(
            Rute.ATUR_ULANG_SANDI,
            arguments = listOf(
                navArgument("email") { type = NavType.StringType; defaultValue = "" },
                navArgument("catatan") { type = NavType.StringType; defaultValue = "" },
            ),
        ) { entri ->
            AturUlangSandiScreen(
                email = entri.arguments?.getString("email").orEmpty(),
                catatanAwal = entri.arguments?.getString("catatan").orEmpty(),
                onKembali = { nav.popBackStack() },
                onSimpan = { nav.popBackStack(Rute.MASUK, inclusive = false) },
            )
        }
        composable(Rute.VERIFIKASI_IDENTITAS) {
            VerifikasiIdentitasScreen(
                onKembali = { nav.popBackStack() },
                onKirim = {
                    nav.navigate(Rute.VERIFIKASI_DIPERIKSA) {
                        popUpTo(Rute.MASUK) { inclusive = true }
                    }
                },
            )
        }
        composable(Rute.VERIFIKASI_DIPERIKSA) {
            VerifikasiDiperiksaScreen(onJelajahi = { nav.mulaiSebagai(peran) })
        }
        composable(Rute.VERIFIKASI_DITOLAK) {
            VerifikasiDitolakScreen(
                alasan = akun?.alasanDitolak.orEmpty(),
                onKirimUlang = { nav.navigate(Rute.VERIFIKASI_IDENTITAS) },
                onHubungiTim = { nav.navigate(Rute.hubungiTim(verifikasiDitolak = true)) },
            )
        }
        composable(Rute.BERANDA) {
            val barang = rememberMuat { RentechApi.cariBarang() }
            BerandaScreen(
                barang = barang,
                onCari = { nav.navigate(Rute.pencarian()) },
                onFilter = { nav.navigate(Rute.hasil("", bukaFilter = true)) },
                onCaraKerja = { nav.navigate(Rute.PERLINDUNGAN) },
                onKategori = { nav.navigate(Rute.hasil(it)) },
                onBarang = { nav.navigate(Rute.detail(it.id)) },
                onLihatSemua = { nav.navigate(Rute.hasil("")) },
                onNotifikasi = { nav.navigate(Rute.NOTIFIKASI) },
                onPilihTab = { nav.bukaTabPenyewa(it) },
            )
        }
        composable(
            Rute.PENCARIAN,
            arguments = listOf(navArgument("q") { type = NavType.StringType; defaultValue = "" }),
        ) { entri ->
            val kategori = rememberMuat { RentechApi.kategori() }
            PencarianScreen(
                kueriAwal = entri.arguments?.getString("q").orEmpty(),
                kategori = kategori.data.orEmpty(),
                onKembali = { nav.popBackStack() },
                onCari = { nav.navigate(Rute.hasil(it)) },
                onKategori = { nav.navigate(Rute.hasil(it)) },
            )
        }
        composable(
            Rute.HASIL,
            arguments = listOf(
                navArgument("q") { type = NavType.StringType; defaultValue = "" },
                navArgument("filter") { type = NavType.BoolType; defaultValue = false },
            ),
        ) { entri ->
            val kueri = entri.arguments?.getString("q").orEmpty()
            // Semua barang diambil sekali, lalu disaring di HP (nama, kategori, harga, jarak).
            val semua = rememberMuat { RentechApi.cariBarang() }
            HasilPencarianScreen(
                kueri = kueri,
                semua = semua,
                bukaFilter = entri.arguments?.getBoolean("filter") ?: false,
                onKembali = { nav.popBackStack() },
                onUbahKueri = {
                    nav.popBackStack()
                    nav.navigate(Rute.pencarian(kueri)) { launchSingleTop = true }
                },
                onBarang = { nav.navigate(Rute.detail(it.id)) },
            )
        }
        composable(Rute.DETAIL, arguments = listOf(navArgument("id") { type = NavType.IntType })) { entri ->
            val id = entri.arguments?.getInt("id") ?: 0
            val muat = rememberMuat(id) { RentechApi.barang(id) }
            // Gagal memuat ulasan tidak menghalangi halaman barang.
            val ulasan = rememberMuat(id) { RentechApi.ulasanBarang(id) }
            LayarMuat(muat, onKembali = { nav.popBackStack() }) { barang ->
                DetailBarangScreen(
                    ulasan = ulasan.data.orEmpty(),
                    onLaporkan = { nav.navigate(Rute.laporkan(barang)) },
                    barang = barang,
                    onKembali = { nav.popBackStack() },
                    onPemilik = {
                        barangDilihat = barang
                        nav.navigate(Rute.profilPemilik(barang.pemilik.id))
                    },
                    onPerlindungan = { nav.navigate(Rute.PERLINDUNGAN) },
                    onSewa = {
                        draft.mulaiUntuk(barang)
                        nav.navigate(Rute.SEWA_TANGGAL)
                    },
                )
            }
        }
        composable(Rute.PROFIL_PEMILIK, arguments = listOf(navArgument("id") { type = NavType.IntType })) { entri ->
            val id = entri.arguments?.getInt("id") ?: 0
            val profil = rememberMuat(id) { RentechApi.profilPemilik(id) }
            ProfilPemilikScreen(
                profil = profil,
                onKembali = { nav.popBackStack() },
                onBarang = { nav.navigate(Rute.detail(it.id)) },
                onKirimPesan = {
                    // Chat selalu tentang satu barang: barang yang tadi dilihat, atau barang pertama pemilik ini.
                    val barang = barangDilihat?.takeIf { it.pemilik.id == id } ?: profil.data?.barang?.firstOrNull()
                    if (barang != null) {
                        bukaChat(KonteksChat(barang, barang.pemilik, "${barang.lokasi} · ${barang.jarak}".trim(' ', '·'), danaDitahan = null))
                    }
                },
            )
        }
        composable(Rute.SEWA_TANGGAL) {
            // Tanggal yang sudah dipesan orang lain. Kalau gagal dimuat, server tetap menolak tanggal bentrok (409).
            LaunchedEffect(draft.barangId) {
                draft.terpakai = runCatching { RentechApi.tanggalTerpakai(draft.barangId) }.getOrDefault(emptySet())
            }
            PilihTanggalScreen(draft, onKembali = { nav.popBackStack() }, onLanjut = { nav.navigate(Rute.SEWA_SERAH) })
        }
        composable(Rute.SEWA_SERAH) {
            SerahTerimaScreen(draft, onKembali = { nav.popBackStack() }, onLanjut = { nav.navigate(Rute.SEWA_RINGKASAN) })
        }
        composable(Rute.SEWA_RINGKASAN) {
            RingkasanSewaScreen(draft, onKembali = { nav.popBackStack() }, onBayar = { nav.navigate(Rute.SEWA_METODE) })
        }
        composable(Rute.SEWA_METODE) {
            MetodePembayaranScreen(
                draft,
                onKembali = { nav.popBackStack() },
                onPesananDibuat = { pesanan ->
                    pesananTerpilih = pesanan
                    if (pesanan.tunai) {
                        nav.selesaikanSewa()
                    } else {
                        // Pesanan sudah ada di server: halaman alur sewa dibuang supaya tidak bisa memesan dua kali.
                        nav.navigate(Rute.sewaTransfer(alur = true)) { popUpTo(Rute.BERANDA) }
                    }
                },
            )
        }
        composable(
            Rute.SEWA_TRANSFER,
            arguments = listOf(navArgument("alur") { type = NavType.BoolType; defaultValue = true }),
        ) { entri ->
            val dariAlur = entri.arguments?.getBoolean("alur") ?: true
            val pesanan = pesananTerpilih ?: return@composable KembaliOtomatis(nav)
            TransferScreen(
                pesanan,
                onKembali = { nav.popBackStack() },
                onTerkirim = { if (dariAlur) nav.selesaikanSewa() else nav.popBackStack() },
            )
        }
        composable(Rute.SEWA_MENUNGGU) {
            MenungguKonfirmasiScreen(
                draft,
                onLihatPesanan = { nav.bukaTabPenyewa(2) },
                onBeranda = { nav.bukaTabPenyewa(0) },
            )
        }
        composable(Rute.SEWA_SAYA) {
            val pesanan = rememberMuat { RentechApi.pesananSaya() }
            SewaSayaScreen(
                pesanan = pesanan,
                onKirimBukti = {
                    pesananTerpilih = it
                    nav.navigate(Rute.sewaTransfer(alur = false))
                },
                onKonfirmasi = {
                    pesananTerpilih = it
                    nav.navigate(Rute.KONFIRMASI_TERIMA)
                },
                onChat = { bukaChat(KonteksChat(it.barang, it.barang.pemilik, keteranganPesanan(it), danaDitahan(it))) },
                onUlas = {
                    pesananTerpilih = it
                    nav.navigate(Rute.ULASAN)
                },
                onSewaLagi = { nav.navigate(Rute.detail(it.barang.id)) },
                onPilihTab = { nav.bukaTabPenyewa(it) },
            )
        }
        composable(Rute.CHAT) {
            val k = konteksChat ?: return@composable KembaliOtomatis(nav)
            ChatPemilikScreen(
                barang = k.barang,
                lawan = k.lawan,
                keterangan = k.keterangan,
                danaDitahan = k.danaDitahan,
                dengan = k.dengan,
                onKembali = { nav.popBackStack() },
            )
        }
        composable(Rute.KONFIRMASI_TERIMA) {
            val pesanan = pesananTerpilih ?: return@composable KembaliOtomatis(nav)
            KonfirmasiTerimaScreen(pesanan, onKembali = { nav.popBackStack() }, onSelesai = { nav.popBackStack() })
        }
        composable(Rute.ULASAN) {
            val pesanan = pesananTerpilih ?: return@composable KembaliOtomatis(nav)
            UlasanScreen(pesanan, onKembali = { nav.popBackStack() }, onTerkirim = { nav.popBackStack() })
        }
        composable(Rute.ULASAN_PENYEWA) {
            val pesanan = pesananTerpilih ?: return@composable KembaliOtomatis(nav)
            UlasanScreen(pesanan, onKembali = { nav.popBackStack() }, onTerkirim = { nav.popBackStack() }, untukPenyewa = true)
        }
        composable(Rute.DAFTAR_CHAT) {
            val daftar = rememberMuat { RentechApi.daftarPercakapan() }
            DaftarChatScreen(
                daftar = daftar,
                onKembali = { nav.popBackStack() },
                onBuka = { p ->
                    // Lawan bukan pemilik barang = saya pemiliknya, jadi server perlu tahu penyewa mana yang dibalas.
                    val dengan = p.lawan.id.takeIf { it != p.barang.pemilik.id }
                    bukaChat(KonteksChat(p.barang, p.lawan, p.barang.lokasi, danaDitahan = null, dengan = dengan))
                },
            )
        }
        composable(Rute.TERSIMPAN) {
            val semua = rememberMuat { RentechApi.cariBarang() }
            BarangTersimpanScreen(semua, onKembali = { nav.popBackStack() }, onBarang = { nav.navigate(Rute.detail(it.id)) })
        }
        composable(Rute.BARANG_SAYA) {
            val barang = rememberMuat { RentechApi.barangSaya() }
            BarangSayaScreen(
                barang = barang,
                onTambah = { nav.navigate(Rute.TAMBAH_BARANG) },
                onUbah = {
                    barangDiubah = it
                    nav.navigate(Rute.UBAH_BARANG)
                },
                onPilihTab = { nav.bukaTabPemilik(it) },
            )
        }
        composable(Rute.UBAH_BARANG) {
            val barang = barangDiubah ?: return@composable KembaliOtomatis(nav)
            UbahBarangScreen(barang, onKembali = { nav.popBackStack() }, onTersimpan = { nav.popBackStack() }, onFotoBerubah = { barangDiubah = it })
        }
        composable(Rute.PERLINDUNGAN) {
            PerlindunganScreen(
                onKembali = { nav.popBackStack() },
                onDaftarTunggu = { nav.navigate(Rute.DAFTAR_TUNGGU) },
            )
        }
        composable(Rute.DAFTAR_TUNGGU) { DaftarTungguScreen() }
        composable(Rute.BERANDA_PEMILIK) {
            val data = rememberMuat { muatDataPemilik() }
            BerandaPemilikScreen(
                data = data,
                onTambahBarang = { nav.navigate(Rute.TAMBAH_BARANG) },
                onLihatPermintaan = { nav.bukaTabPemilik(2) },
                onNotifikasi = { nav.navigate(Rute.NOTIFIKASI) },
                onPendapatan = { nav.navigate(Rute.PENDAPATAN) },
                onPilihTab = { nav.bukaTabPemilik(it) },
            )
        }
        composable(Rute.PENDAPATAN) {
            val data = rememberMuat { RentechApi.pendapatan() }
            PendapatanScreen(data, onKembali = { nav.popBackStack() }, onRekening = { nav.navigate(Rute.REKENING) })
        }
        composable(Rute.TAMBAH_BARANG) {
            val kategori = rememberMuat { RentechApi.kategori() }
            TambahBarangScreen(
                draft = draftBarang,
                kategori = kategori.data.orEmpty(),
                onKembali = { nav.popBackStack() },
                onLanjut = { nav.navigate(Rute.HARGA_BARANG) },
            )
        }
        composable(Rute.HARGA_BARANG) {
            HargaKetersediaanScreen(
                draft = draftBarang,
                onKembali = { nav.popBackStack() },
                // Kembali ke layar asal (Beranda atau tab Barang), yang memuat ulang datanya.
                onTerbit = { nav.popBackStack(Rute.TAMBAH_BARANG, inclusive = true) },
            )
        }
        composable(Rute.PERMINTAAN) {
            val data = rememberMuat { muatDataPemilik() }
            PermintaanScreen(
                data = data,
                onChat = { p ->
                    bukaChat(KonteksChat(p.barang, p.penyewa, keteranganPesanan(p), danaDitahan(p), dengan = p.penyewa.id))
                },
                onBarangKembali = { p ->
                    pesananTerpilih = p
                    nav.navigate(Rute.PENGEMBALIAN)
                },
                onUlas = { p ->
                    pesananTerpilih = p
                    nav.navigate(Rute.ULASAN_PENYEWA)
                },
                onPilihTab = { nav.bukaTabPemilik(it) },
            )
        }
        composable(Rute.PENGEMBALIAN) {
            val pesanan = pesananTerpilih ?: return@composable KembaliOtomatis(nav)
            // Kembali ke daftar permintaan, yang memuat ulang datanya. Jangan lewat bukaTabPemilik: tab itu memulihkan layar ini lagi.
            PengembalianScreen(pesanan, onKembali = { nav.popBackStack() }, onSelesai = { nav.popBackStack() })
        }
        composable(Rute.PROFIL) {
            val dataAkun = rememberMuat { RentechApi.saya().also { akun = it } }
            ProfilScreen(
                akun = dataAkun,
                peran = peran,
                onGantiPeran = { a ->
                    akun = a
                    peran = if (a.peranAktif == "pemilik") Peran.Pemilik else Peran.Penyewa
                    nav.mulaiSebagai(peran)
                },
                onRiwayat = { nav.navigate(Rute.SEWA_SAYA) },
                onPesan = { nav.navigate(Rute.DAFTAR_CHAT) },
                onTersimpan = { nav.navigate(Rute.TERSIMPAN) },
                onVerifikasi = { nav.navigate(Rute.VERIFIKASI_IDENTITAS) },
                onBantuan = { nav.navigate(Rute.BANTUAN) },
                onPengaturan = { nav.navigate(Rute.PENGATURAN) },
                onKeluar = {
                    akun = null
                    nav.navigate(Rute.MASUK) { popUpTo(0) { inclusive = true } }
                },
                onPilihTab = { if (peran == Peran.Pemilik) nav.bukaTabPemilik(it) else nav.bukaTabPenyewa(it) },
            )
        }
        composable(Rute.PENGATURAN) {
            val dataAkun = rememberMuat { RentechApi.saya().also { akun = it } }
            PengaturanScreen(
                akun = dataAkun,
                onKembali = { nav.popBackStack() },
                onUbahProfil = { nav.navigate(Rute.UBAH_PROFIL) },
                onGantiSandi = { nav.navigate(Rute.GANTI_SANDI) },
                onRekening = { nav.navigate(Rute.REKENING) },
                onSyarat = { nav.navigate(Rute.SYARAT) },
                onHapusAkun = { nav.navigate(Rute.HAPUS_AKUN) },
            )
        }
        composable(Rute.UBAH_PROFIL) {
            val a = akun ?: return@composable KembaliOtomatis(nav)
            UbahProfilScreen(a, onKembali = { nav.popBackStack() }, onFotoBerubah = { akun = it }, onTersimpan = { akun = it; nav.popBackStack() })
        }
        composable(Rute.GANTI_SANDI) { GantiSandiScreen(onKembali = { nav.popBackStack() }) }
        composable(Rute.REKENING) {
            val dataAkun = rememberMuat { RentechApi.saya().also { akun = it } }
            LayarMuat(dataAkun, onKembali = { nav.popBackStack() }) { a ->
                RekeningScreen(a.rekening, onKembali = { nav.popBackStack() }, onTersimpan = { akun = it; nav.popBackStack() })
            }
        }
        composable(Rute.HAPUS_AKUN) {
            HapusAkunScreen(
                onKembali = { nav.popBackStack() },
                onTerhapus = {
                    akun = null
                    nav.navigate(Rute.MASUK) { popUpTo(0) { inclusive = true } }
                },
            )
        }
        composable(Rute.SYARAT) { SyaratScreen(onKembali = { nav.popBackStack() }) }
        composable(Rute.NOTIFIKASI) {

            val daftar = rememberMuat { RentechApi.notifikasi().also { NotifikasiHp.sudahDilihat(it) } }
            NotifikasiScreen(
                daftar = daftar,
                onKembali = { nav.popBackStack() },
                onBuka = { tujuan ->
                    when (tujuan) {
                        // Ulasan diberikan dari kartu pesanan.
                        TujuanNotifikasi.SewaSaya, TujuanNotifikasi.Ulasan -> bukaPesanan(Peran.Penyewa)
                        TujuanNotifikasi.Permintaan -> bukaPesanan(Peran.Pemilik)
                        TujuanNotifikasi.Chat -> nav.navigate(Rute.DAFTAR_CHAT)
                        TujuanNotifikasi.Tidak -> {}
                    }
                },
            )
        }
        composable(
            Rute.HUBUNGI_TIM,
            arguments = listOf(
                navArgument("verifikasi") { type = NavType.BoolType; defaultValue = false },
                navArgument("laporan") { type = NavType.StringType; defaultValue = "" },
            ),
        ) { entri ->
            val verifikasiDitolak = entri.arguments?.getBoolean("verifikasi") ?: false
            val laporan = entri.arguments?.getString("laporan").orEmpty()
            HubungiTimScreen(
                onKembali = { nav.popBackStack() },
                onKirimUlangKtp = { nav.navigate(Rute.VERIFIKASI_IDENTITAS) },
                topikAwal = if (verifikasiDitolak) TopikBantuan.Verifikasi else if (laporan.isNotEmpty()) TopikBantuan.Laporan else null,
                pesanAwal = if (verifikasiDitolak) "Verifikasi identitas saya ditolak." else laporan.ifEmpty { null },
            )
        }
        composable(Rute.BANTUAN) {
            BantuanScreen(
                onKembali = { nav.popBackStack() },
                onMulaiPercakapan = { nav.navigate(Rute.hubungiTim()) },
                onPilihTab = { if (it == 3) nav.popBackStack() else nav.bukaTabPenyewa(it) },
            )
        }
    }
}

/** Layar dibuka tanpa data yang dibutuhkannya (misalnya setelah aplikasi dimatikan sistem): kembali saja. */
@Composable
private fun KembaliOtomatis(nav: NavHostController) {
    LaunchedEffect(Unit) { nav.popBackStack() }
}

/** Buka beranda sesuai peran dan buang riwayat sebelumnya (masuk, verifikasi, atau peran lama). */
private fun NavHostController.mulaiSebagai(peran: Peran) {
    val beranda = if (peran == Peran.Pemilik) Rute.BERANDA_PEMILIK else Rute.BERANDA
    navigate(beranda) { popUpTo(0) { inclusive = true } }
}

/** Pesanan terkirim: halaman alur sewa dibuang supaya tombol kembali tidak membuka pembayaran lagi. */
private fun NavHostController.selesaikanSewa() {
    navigate(Rute.SEWA_MENUNGGU) { popUpTo(Rute.BERANDA) }
}

/** Pindah antar tab di navigasi bawah mode penyewa tanpa menumpuk riwayat. */
private fun NavHostController.bukaTabPenyewa(indeks: Int) {
    val tujuan = when (indeks) {
        0 -> Rute.BERANDA
        1 -> Rute.pencarian()
        2 -> Rute.SEWA_SAYA
        3 -> Rute.PROFIL
        else -> return
    }
    navigate(tujuan) {
        popUpTo(Rute.BERANDA) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/** Pindah antar tab di navigasi bawah mode pemilik tanpa menumpuk riwayat. */
private fun NavHostController.bukaTabPemilik(indeks: Int) {
    val tujuan = when (indeks) {
        0 -> Rute.BERANDA_PEMILIK
        1 -> Rute.BARANG_SAYA
        2 -> Rute.PERMINTAAN
        3 -> Rute.PROFIL
        else -> return
    }
    navigate(tujuan) {
        popUpTo(Rute.BERANDA_PEMILIK) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
