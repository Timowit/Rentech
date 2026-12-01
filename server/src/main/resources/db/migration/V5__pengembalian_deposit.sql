-- Pengembalian barang dan deposit.
-- berjalan → selesai (pemilik menerima barang kembali dalam kondisi baik),
-- atau berjalan → sengketa (pemilik melaporkan kerusakan) → selesai setelah tim Rentech memutuskan potongan deposit.
alter table pesanan drop constraint pesanan_status_check;
alter table pesanan add constraint pesanan_status_check check (status in
    ('menunggu_pemilik', 'diterima_pemilik', 'ditolak_pemilik', 'berjalan', 'sengketa', 'selesai', 'dibatalkan'));

alter table pesanan add column status_deposit text not null default 'ditahan'
    check (status_deposit in ('ditahan', 'dikembalikan', 'dipotong'));
alter table pesanan add column potongan_deposit bigint not null default 0 check (potongan_deposit >= 0);
alter table pesanan add column laporan_kerusakan text;
-- Foto kondisi dari penyewa saat menerima barang, dan dari pemilik saat barang kembali. Disimpan privat.
alter table pesanan add column foto_serah text[] not null default '{}';
alter table pesanan add column foto_kembali text[] not null default '{}';
alter table pesanan add column dikembalikan_pada timestamptz;

-- Sewa yang sudah selesai sebelum migrasi ini: depositnya sudah kembali.
update pesanan set status_deposit = 'dikembalikan' where status = 'selesai';
