# Rentech

Rentech adalah aplikasi Android untuk menyewa barang elektronik dalam waktu singkat, langsung dari pemilik barang di sekitar kita. Satu akun bisa dipakai untuk dua hal: menyewa barang orang lain, atau menyewakan barang sendiri.

## Masalah

Banyak perangkat elektronik cuma dibutuhkan sebentar. Kamera untuk acara keluarga, proyektor untuk presentasi, drone untuk satu proyek video. Membeli barang seperti itu mahal, padahal setelahnya barang itu lebih sering tersimpan di lemari.

Di sisi lain, banyak orang punya perangkat yang jarang dipakai, tapi ragu meminjamkannya ke orang yang tidak dikenal. Penyewa juga punya keraguan sendiri. Keduanya takut barang rusak, uang hilang, atau tidak ada yang bisa dimintai tolong kalau ada masalah.

## Solusi

Rentech mempertemukan penyewa dan pemilik di satu tempat, dan seluruh alurnya disusun supaya kedua pihak merasa aman:

- Setiap pengguna memverifikasi identitas dengan KTP dan swafoto sebelum bisa bertransaksi.
- Pembayaran lewat transfer ditahan Rentech dan baru diteruskan ke pemilik setelah penyewa menerima barang.
- Deposit kembali penuh kalau barang dikembalikan dalam kondisi baik.
- Kondisi barang difoto saat serah terima dan saat pengembalian, jadi ada bukti kalau terjadi sengketa.
- Penyewa dan pemilik saling memberi ulasan setelah sewa selesai.
- Tim dukungan bisa dihubungi kalau ada kendala.

## Fitur

**Untuk penyewa**
- Daftar dan masuk dengan kode OTP lewat email, serta atur ulang kata sandi dengan kode yang sama
- Verifikasi identitas dengan KTP dan swafoto
- Memilih lokasi (kecamatan di Medan atau GPS) lalu mencari barang berdasarkan kategori, harga, jarak, dan kondisi
- Melihat perkiraan lokasi barang di peta OpenStreetMap
- Melihat detail barang, harga per hari, deposit, dan profil pemilik
- Memilih tanggal sewa dari kalender ketersediaan
- Memilih cara serah terima: ambil sendiri atau diantar pemilik
- Membayar dengan transfer bank lalu mengunggah bukti, atau membayar tunai saat serah terima
- Memotret kondisi barang saat menerima, memantau status sewa sampai deposit kembali, dan memberi ulasan
- Chat dengan pemilik dan berbagi lokasi serah terima

**Untuk pemilik**
- Memasang barang dengan foto, kategori, kondisi, dan kecamatan
- Mengatur harga sewa, deposit, dan tanggal ketersediaan
- Menerima atau menolak permintaan sewa
- Mengonfirmasi barang kembali, atau melaporkan kerusakan dengan foto dan usulan potongan deposit
- Melihat ringkasan barang, permintaan, dan pendapatan dari beranda pemilik

**Umum**
- Berpindah peran antara penyewa dan pemilik dari halaman profil
- Pusat bantuan
- Daftar tunggu untuk masa pra-rilis

**Dasbor admin** (`/admin` di server): verifikasi identitas, bukti transfer, laporan kerusakan dan potongan deposit, hubungi tim, dan daftar tunggu.

Uji coba berjalan di Kota Medan. Lokasi barang hanya sampai kecamatan; alamat lengkap dibagikan pemilik lewat chat.

Belum ada: pencairan otomatis ke rekening pemilik (masih diatur tim Rentech secara manual).

## Teknologi

- Kotlin untuk aplikasi Android
- Jetpack Compose dan Material 3 untuk antarmuka
- OpenStreetMap untuk peta lokasi barang (tile langsung, dengan atribusi)
- Brevo untuk mengirim kode OTP lewat email
- PostgreSQL di Railway untuk database

## Server

Server API Rentech ada di folder `server/`, dibangun dengan Kotlin, Ktor, dan PostgreSQL, lalu di-host di Railway. Build-nya terpisah dari aplikasi Android.

**Menjalankan tes**

```
cd server
./gradlew test
```

Tes memakai PostgreSQL sementara (embedded), jadi tidak perlu Docker.

**Variabel environment**

| Nama | Isi |
|---|---|
| `DATABASE_URL` | URL PostgreSQL. Di Railway: `${{Postgres.DATABASE_URL}}` |
| `JWT_SECRET` | Kunci acak untuk token masuk |
| `OTP_DEV` | `true` selama pengembangan: kode OTP selalu `123456` dan tidak dikirim |
| `BREVO_API_KEY` | Kunci API [Brevo](https://brevo.com) untuk mengirim kode OTP lewat email (gratis 300 email/hari). Wajib kalau `OTP_DEV` bukan `true` |
| `EMAIL_PENGIRIM` | Alamat pengirim email kode, harus sudah diverifikasi sebagai sender di Brevo |
| `FOTO_DIR` | Folder foto. Di Railway: `/data/foto` (volume) |
| `ADMIN_EMAIL`, `ADMIN_SANDI` | Akun admin yang dibuat seed. Hanya diisi di Railway |
| `PORT` | Diisi otomatis oleh Railway |

**Data contoh**

Saat server menyala, migrasi dan seed berjalan otomatis. Seed hanya mengisi data contoh kalau tabel barang masih kosong, jadi data yang sudah ada tidak ditimpa. Akun contoh memakai sandi `rentech123`:
- `penyewa@rentech.test` dan `pemilik@rentech.test`: sudah terverifikasi
- `diperiksa@rentech.test`: verifikasinya menunggu di antrean admin
- `ditolak@rentech.test`: verifikasinya ditolak

**Deploy**

```
cd server
railway up
```

