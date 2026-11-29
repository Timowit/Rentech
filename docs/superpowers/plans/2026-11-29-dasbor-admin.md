# Dasbor Admin Rentech: Rencana Implementasi (Bagian 2 dari 3)

**Spec:** `docs/superpowers/specs/2026-11-24-server-admin-database-design.md`
**Atas nama:** marifw11 (`git pakai-kawan`, cek dengan `git siapa`).
**Branch:** `feat/admin`.

## Brief PM

**Masalah.** Layar A10–A12 (verifikasi), C05 (bukti transfer), dan G04 (Hubungi tim) menjanjikan "tim Rentech memeriksa". Server sudah punya fungsinya (`VerifikasiLayanan`, `PesananLayanan.periksaBukti`, `BantuanLayanan.balas`), tapi belum ada tempat untuk tim itu bekerja.

**Hasil yang dibutuhkan.** Admin membuka `/admin` di browser, masuk, lalu:
1. **Verifikasi**: melihat foto KTP dan swafoto berdampingan bersama nama, NIK, email, dan nomor HP. Klik foto untuk memperbesar. Pilih *Terima*, atau *Tolak* dengan minimal satu alasan.
2. **Bukti transfer**: melihat total yang harus dibayar, dengan kode unik ditonjolkan, di samping foto bukti. Pilih *Sesuai* atau *Tidak sesuai* beserta alasannya.
3. **Hubungi tim**: daftar percakapan terbuka, membuka satu percakapan, membalas. Pesan baru muncul sendiri setiap 5 detik.

Angka di menu adalah jumlah antrean sungguhan dari database, tidak dikarang.

**Gagal walau jalan.**
- Foto KTP, swafoto, atau bukti bisa dibuka tanpa sesi admin, atau lewat `/foto/...` publik.
- Token aplikasi (JWT di header) bisa dipakai sebagai sesi admin, atau sebaliknya.
- Akun yang status adminnya dicabut masih bisa memakai cookie lamanya.
- Aksi admin bisa dipicu dari situs lain (CSRF).

## Aturan supaya tidak bentrok dengan tim
- Semua kode dasbor ada di paket baru `server/.../admin/`. File milik Bagian 1 hanya ditambah, tidak diubah perilakunya:
  - `Aplikasi.kt`: satu baris `rutAdmin(...)`.
  - `PesananLayanan.kt`: satu fungsi baca `antreanBukti()` di sebelah `periksaBukti`.
  - `build.gradle.kts`: dua dependensi Ktor.
- Logika bisnis tetap di kelas `…Layanan`. Dasbor hanya memanggilnya, tidak menulis ke tabel sendiri.
- Tidak ada framework frontend. HTML dirender server dengan kotlinx.html. JavaScript kecil di satu file `admin.js`, dan dasbor tetap bisa dipakai tanpa JavaScript (formulir biasa).

## Rancangan teknis
- **Sesi**: cookie `rentech_admin` berisi JWT bertanda tangan `JWT_SECRET` dengan klaim `admin_id` (bukan `id`, jadi tidak lolos sebagai token aplikasi), berlaku 12 jam. Cookie `HttpOnly`, `SameSite=Strict`, dan `Secure` saat diakses lewat HTTPS (Railway, lewat `X-Forwarded-Proto`).
- Setiap permintaan `/admin/*` memeriksa ulang `pengguna.admin = true` di database.
- **Foto privat**: `GET /admin/foto/privat/...`. Path yang tidak diawali `privat/` atau memuat `..` menghasilkan 404.
- **Hasil aksi**: setelah POST, server redirect ke halaman asal dengan pesan berhasil atau galat (pola Post/Redirect/Get, jadi refresh tidak mengirim ulang).
- **Tampilan**: warna Rentech Tokens (cobalt `#2346F5`, latar `#F6F7F9`, dan seterusnya), Inter untuk judul dan Roboto untuk isi, skala huruf 12/14/22/36, dan jarak 8/13/21/34/55.

## Tugas (coder)
1. Tes gagal dulu di `admin/AdminTest.kt` untuk semua poin "Gagal walau jalan" ditambah alur verifikasi, bukti, dan balasan bantuan.
2. Dependensi, `AdminSesi.kt`, `AdminRute.kt`, `AdminHalaman.kt`, dan aset `admin.css`, `admin.js`.
3. `./gradlew test` hijau.

## Pemeriksaan (QA)
- Seluruh tes server hijau, bukan hanya `AdminTest`.
- Jalankan server lokal dengan seed, masuk sebagai admin, lalu coba ketiga alur di browser. Periksa juga tampilan di layar sempit.
- Coba buka foto privat tanpa sesi, dan coba memakai token aplikasi sebagai cookie.
