-- Akun contoh tidak lagi memakai foto profil buatan AI. Aplikasi menampilkan huruf awal nama.
update pengguna set foto = null
where email in (
    'penyewa@rentech.test', 'pemilik@rentech.test', 'penyewa2@rentech.test',
    'penyewa3@rentech.test', 'diperiksa@rentech.test', 'ditolak@rentech.test'
);
