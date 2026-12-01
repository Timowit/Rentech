-- Uji coba Rentech dipindah ke Medan.
-- Barang lama yang masih memakai lokasi bawaan dibagi ke beberapa kecamatan supaya pilihan lokasi bisa dicoba.
alter table barang alter column lokasi set default 'Medan Baru';

update barang
set lokasi = (array['Medan Baru', 'Medan Petisah', 'Medan Selayang', 'Medan Johor', 'Medan Sunggal'])[1 + (id % 5)]
where lokasi = 'Jakarta Selatan';
