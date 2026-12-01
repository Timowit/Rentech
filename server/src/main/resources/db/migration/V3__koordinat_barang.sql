-- Titik perkiraan pusat kecamatan untuk menghitung jarak barang. Sama dengan KECAMATAN_MEDAN di Lokasi.kt.
-- Jarak contoh (jarak_demo) tidak dipakai lagi: jarak dihitung di aplikasi dari lokasi penyewa.
alter table barang add column lat double precision not null default 3.5735;
alter table barang add column lon double precision not null default 98.6563;

update barang b
set lat = k.lat, lon = k.lon
from (values
    ('Medan Amplas', 3.5458, 98.7106),
    ('Medan Area', 3.5799, 98.6964),
    ('Medan Barat', 3.6064, 98.6729),
    ('Medan Baru', 3.5735, 98.6563),
    ('Medan Belawan', 3.7755, 98.6850),
    ('Medan Deli', 3.6615, 98.6833),
    ('Medan Denai', 3.5694, 98.7139),
    ('Medan Helvetia', 3.6080, 98.6343),
    ('Medan Johor', 3.5297, 98.6705),
    ('Medan Kota', 3.5788, 98.6880),
    ('Medan Labuhan', 3.7183, 98.6773),
    ('Medan Maimun', 3.5806, 98.6799),
    ('Medan Marelan', 3.7230, 98.6533),
    ('Medan Perjuangan', 3.6050, 98.7067),
    ('Medan Petisah', 3.5902, 98.6656),
    ('Medan Polonia', 3.5633, 98.6676),
    ('Medan Selayang', 3.5541, 98.6413),
    ('Medan Sunggal', 3.5845, 98.6236),
    ('Medan Tembung', 3.5985, 98.7271),
    ('Medan Timur', 3.6026, 98.6935),
    ('Medan Tuntungan', 3.5048, 98.6170)
) as k (nama, lat, lon)
where b.lokasi = k.nama;

alter table barang drop column jarak_demo;
