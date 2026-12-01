-- Kondisi barang jadi kolom sendiri supaya bisa disaring di pencarian.
-- Sebelumnya aplikasi menulisnya di depan kelengkapan ("Kondisi sangat baik. …"); tulisan itu dipindahkan ke kolom ini.
alter table barang add column kondisi text not null default 'Baik'
    check (kondisi in ('Baru', 'Sangat baik', 'Baik'));

update barang set kondisi = 'Baru' where kelengkapan ilike 'Kondisi baru%';
update barang set kondisi = 'Sangat baik' where kelengkapan ilike 'Kondisi sangat baik%';

update barang
set kelengkapan = regexp_replace(kelengkapan, '^Kondisi (baru|sangat baik|baik)(\.\s*)?', '', 'i')
where kelengkapan ~* '^Kondisi (baru|sangat baik|baik)';
