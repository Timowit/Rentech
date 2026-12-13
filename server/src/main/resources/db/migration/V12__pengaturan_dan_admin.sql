-- Rekening tujuan: pendapatan pemilik, deposit, dan pengembalian dana penyewa.
alter table pengguna add column bank text;
alter table pengguna add column no_rekening text;
alter table pengguna add column nama_rekening text;
-- Akun yang diblokir admin atau dihapus pemiliknya tidak bisa masuk lagi.
alter table pengguna add column diblokir boolean not null default false;
alter table pengguna add column dihapus_pada timestamptz;

-- true = ditutup tim Rentech (melanggar aturan). Berbeda dari "tersedia", yang diatur pemilik sendiri.
alter table barang add column ditutup boolean not null default false;

alter table pesanan add column diingatkan boolean not null default false;

-- Catatan uang yang sudah ditransfer admin. Yang belum dihitung dari pesanan (lihat Pencairan.kt).
create table pencairan (
    id          serial primary key,
    pesanan_id  integer not null references pesanan (id),
    jenis       text not null check (jenis in ('sewa', 'potongan', 'deposit', 'refund')),
    pengguna_id integer not null references pengguna (id),
    jumlah      bigint not null check (jumlah > 0),
    admin_id    integer references pengguna (id),
    dibuat      timestamptz not null default now(),
    unique (pesanan_id, jenis)
);
