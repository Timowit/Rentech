-- Kode verifikasi kini dikirim lewat email, bukan WhatsApp: yang diverifikasi adalah email akun.
alter table pengguna rename column hp_terverifikasi to email_terverifikasi;
