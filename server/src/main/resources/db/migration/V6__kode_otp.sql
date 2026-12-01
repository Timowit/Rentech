-- Kode verifikasi yang dikirim lewat WhatsApp: saat daftar (nomor HP) dan saat lupa kata sandi.
-- Hanya hash-nya yang disimpan. Satu kode berlaku 10 menit dan maksimal 5 kali dicoba.
create table kode_otp (
    id          serial primary key,
    pengguna_id int not null references pengguna (id) on delete cascade,
    tujuan      text not null check (tujuan in ('daftar', 'sandi')),
    kode_hash   text not null,
    kedaluwarsa timestamptz not null,
    percobaan   int not null default 0,
    dipakai     boolean not null default false,
    dibuat      timestamptz not null default now()
);
create index kode_otp_pengguna on kode_otp (pengguna_id, tujuan, id desc);

-- Akun baru harus memverifikasi nomor HP sebelum bisa masuk. Akun lama dianggap sudah.
alter table pengguna add column hp_terverifikasi boolean not null default true;
-- Token yang dibuat sebelum kata sandi diubah tidak berlaku lagi.
alter table pengguna add column sandi_diubah timestamptz;
