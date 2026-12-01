-- Pesan chat bisa membawa titik lokasi untuk serah terima barang.
alter table pesan add column lat double precision;
alter table pesan add column lon double precision;
alter table pesan add constraint pesan_lokasi_lengkap check ((lat is null) = (lon is null));
