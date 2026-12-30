# Arah desain Dompet DEN

Alasan di balik pilihan tampilan aplikasi Kotlin. Nilai pastinya ada di
`android-kotlin/app/src/main/java/com/dompetjatah/app/ui/theme/`. Ubah di sana dulu, lalu di sini.

Ditulis untuk 2.3.1 dari tampilan yang sudah ada, bukan dari panduan merek terpisah.

**Pembaca:** orang yang mencatat uang harian di HP, sering sambil berdiri dan dengan satu tangan.
**Karakter:** tenang dan jelas. Angka berbicara, hiasan tidak.
**Dial:** ENERGY 1 / RHYTHM 2 / MOTION 2.

| Pilihan | Alasan |
| --- | --- |
| Hijau sebagai satu aksen | Warna "Aman". Tombol utama dan status baik memakai hijau yang sama |
| Merah, kuning, biru | Hanya untuk status dan peringatan, selalu bersama simbol atau kata |
| 12 warna kartu | Supaya dompet mudah dibedakan. Hanya di kartu dompet dan kepala halaman dompet, dipilih pengguna |
| Inter | Angkanya bisa dibuat sama lebar, jadi nominal rata saat berjajar |
| Satu angka besar tiap layar | Pertanyaan utamanya "berapa yang masih bisa dipakai" |
| Kartu bersudut 20dp, tombol 12dp | Kelompok dan tindakan terlihat beda tanpa garis tebal |
| Barang di catatan berupa baris, bukan pil | Terbaca seperti struk dan harganya sejajar. Pil hanya untuk memilih, seperti kategori |
| Dialog pendek sedikit di bawah tengah, sisanya dari bawah | Satu keputusan kecil tetap terbaca dan tombolnya terjangkau jempol. Formulir panjang dan daftar butuh ruang dan dekat jempol |
| Efek kaca di bilah dan jendela | Menunjukkan layar di belakangnya masih ada. Bisa dimatikan di Pengaturan |
| Gerak hidup tapi singkat | Menjawab dari mana sesuatu datang, apa yang berubah, atau apakah sudah tersimpan. Hanya benda kecil seperti sakelar dan tombol yang memantul. Berhenti kalau animasi dimatikan di HP |

## Batas yang dijaga

- Teks minimal 4,5:1 dan tepi kontrol minimal 3:1, di mode terang dan gelap. Dijaga oleh
  `ContrastTest` dan `GlassTokensTest`.
- Daerah sentuh minimal 44dp di layar 360dp.
- Status tidak pernah dibedakan lewat warna saja.
- Teks memakai "HP", "Keluar jatah", dan ejaan Inggris Britania (colour, instalment).
- Jam ditulis 12.30 dalam bahasa Indonesia dan 12:30 dalam bahasa Inggris.
- Tidak memakai em dash.
