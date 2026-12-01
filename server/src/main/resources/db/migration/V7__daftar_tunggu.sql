-- Daftar tunggu dari layar "Rentech segera hadir". Satu email satu baris; mendaftar lagi memperbarui isinya.
create table daftar_tunggu (
    id     serial primary key,
    nama   text not null,
    email  text not null unique,
    kota   text not null,
    peran  text not null check (peran in ('penyewa', 'pemilik')),
    kabari boolean not null default true,
    dibuat timestamptz not null default now()
);
