# Aplikasi Android Memakai Data Server: Rencana Implementasi (Bagian 3 dari 3)

**Spec:** `docs/superpowers/specs/2026-11-24-server-admin-database-design.md` (bagian "Aplikasi Android")
**Server:** `https://server-production-1c5b1a19.up.railway.app`

## Brief PM

**Masalah.** Semua layar masih menampilkan data yang ditulis di kode (`contohBarang`, `contohPermintaan`, `contohNotifikasi`, dan lain-lain). Akibatnya:
- Akun yang dibuat di aplikasi tidak tersimpan.
- Pesanan tidak sampai ke pemilik.
- Dasbor admin (Bagian 2) tidak pernah menerima KTP atau bukti transfer dari aplikasi.

**Hasil yang dibutuhkan.**
1. **Masuk dan daftar** memakai server. Token disimpan, jadi aplikasi yang dibuka lagi langsung masuk.
2. **Barang** (beranda, cari, detail, profil pemilik) diambil dari server, dengan foto dari URL.
3. **Alur sewa** membuat pesanan sungguhan:
   - Tanggal yang sudah dipesan orang diambil dari server.
   - Bukti transfer diunggah dari galeri.
   - Kode unik dibuat oleh server.
4. **Sewa saya, Permintaan masuk, dan Beranda pemilik** menampilkan pesanan sungguhan. Pemilik bisa menerima atau menolak pesanan.
5. **Verifikasi identitas** mengunggah KTP dan swafoto. Statusnya (diperiksa atau ditolak beserta alasan) dibaca dari server.
6. **Tambah barang** mengunggah foto dan menerbitkan barang.
7. **Chat, Hubungi tim, Notifikasi, dan Ulasan** memakai server. Chat dan Hubungi tim mengambil pesan baru tiap 5 detik.
8. Setiap layar yang memuat data punya keadaan **memuat**, **gagal (Coba lagi)**, dan **kosong**.

**Bukan tujuan.**
- Lupa sandi (A08–A09): server belum punya pengirim email, jadi alurnya tetap seperti sekarang.
- Daftar tunggu (B07).
- Peta dan jarak sungguhan.

**Gagal walau jalan.**
- Ada alamat server lain atau rahasia di dalam APK selain URL publik.
- Composable mengambil data sendiri dari `contoh…`. Data contoh hanya boleh dipakai di `@Preview`.
- Layar macet tanpa pesan saat internet mati.
- Angka atau ulasan karangan muncul di layar.

## Aturan supaya tidak bentrok
- Pembagian layar mengikuti Figma ("Tugas · …"):
  - **Timowit**: B, C, D, G02, G03, dan lapisan `data/`.
  - **marifw11**: A, E, F, G01, G04.
- Commit dipisah per pemilik. Jalankan `git pakai-timo` atau `git pakai-kawan`, lalu cek dengan `git siapa`.
- Semua akses server ada di satu file, `data/RentechApi.kt`. Layar tidak memanggil HTTP sendiri.
- Pola memuat cukup satu: `rememberMuat { api.… }` + `KontenMuat(...)` di `ui/komponen/Muat.kt`. Tidak ada pola kedua.
  - Ini lebih sederhana daripada ViewModel per layar, dan cukup untuk aplikasi ini.
  - Kekurangannya, data dimuat ulang saat layar diputar.

## Rancangan
- **HTTP**: Ktor client (OkHttp) dan kotlinx.serialization, pustaka yang sama dengan server.
- **URL server**: `BuildConfig.API_URL`. Bisa diganti lewat `local.properties` (`rentech.api=http://10.0.2.2:8080`) untuk server lokal.
- **Token**: JWT disimpan di DataStore (`data/Sesi.kt`). Respons 401 menghapus token dan membawa pengguna ke layar Masuk.
- **Foto**: Coil, ditampilkan lewat komponen `FotoUrl`.
- **Model**: `Barang`, `Pesanan`, `Notifikasi`, dan `Pesan` di `data/Model.kt`. Data contoh untuk preview ada di `data/ContohPratinjau.kt`.

## Pemeriksaan (QA)
- `./gradlew :app:assembleDebug` dan tes unit hijau.
- Jalankan di emulator ke server Railway, lalu coba alur ini:
  1. Masuk sebagai penyewa, cari barang, sewa dengan transfer, unggah bukti.
  2. Periksa bukti di dasbor admin.
  3. Masuk sebagai pemilik, lalu terima pesanan.
  4. Kembali sebagai penyewa, konfirmasi barang diterima, lalu beri ulasan.
- Matikan internet. Layar harus menampilkan pesan gagal dan tombol Coba lagi.
