-- Notifikasi untuk pemilik membuka tab Permintaan, bukan Sewa saya.
alter table notifikasi drop constraint notifikasi_tujuan_check;
alter table notifikasi add constraint notifikasi_tujuan_check
    check (tujuan in ('sewa_saya', 'permintaan', 'chat', 'ulasan', 'tidak'));
