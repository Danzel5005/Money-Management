![Dompet DEN Logo](logo.png)

# Dompet DEN

Dompet DEN (sebelumnya Dompet Jatah) adalah aplikasi pencatat uang lokal untuk membantu mengatur saldo,
memantau pengeluaran, dan memperkirakan berapa lama saldo akan bertahan.

![Beranda-landscape-darkmode
](Beranda_Landscape.png)
![Beranda-portrait-lightmode](Beranda_Portrait.jpg)

## Fitur

- Mengelola beberapa dompet, saldo awal, dan jatah harian masing-masing.
- Mencatat pemasukan dan pengeluaran, termasuk kategori dan catatan opsional.
  Tanggal dan waktu transaksi otomatis mengikuti saat transaksi disimpan.
  Pengeluaran ditolak bila membuat saldo dompet menjadi negatif.
- Melihat sisa saldo, jatah, status pemakaian, dan perkiraan tanggal saldo habis.
  Status "Habis" (biru) muncul saat saldo dompet lebih kecil dari sisa jatah.
- Memilih dompet pada Beranda dan Laporan, atau melihat gabungan semua dompet.
- Melihat pengeluaran harian di kalender. Warna menunjukkan status jatah;
  bingkai menandai periode saldo diperkirakan masih bertahan.
- Berpindah Beranda, Kalender, dan Laporan dengan geser horizontal (mode portrait).
- Melihat laporan pengeluaran harian, bulanan, dan tahunan, grafik mingguan,
  rincian kategori, jatah per dompet, serta daftar transaksi.
- Membuat event pengingat pada tanggal saldo diperkirakan habis di kalender
  perangkat.
- Menerima pengingat jatah harian pada jam yang dapat diubah di halaman Atur,
  lengkap dengan sisa tiap dompet. Jadwal tetap berjalan setelah perangkat
  dinyalakan ulang.
- Mengelola kategori pemasukan dan pengeluaran, serta mengekspor laporan PDF
  untuk rentang "Hari ini", "Bulan ini", atau tanggal khusus.
- Menandai kategori pengeluaran sebagai kategori khusus: transaksi tetap
  mengurangi saldo dan estimasi hari saldo bertahan, tetapi tidak mengurangi
  pemakaian jatah harian.
- Mengubah teks sambutan Beranda dan menyimpannya di perangkat.
- Mengedit atau menghapus dompet dan transaksi. Di aplikasi Android (Kotlin),
  menghapus dompet juga menghapus saldo dan riwayatnya, setelah nama dompet
  diketik sebagai konfirmasi.
- Di aplikasi Android, backup dan laporan PDF tersimpan di folder
  Download/Dompet DEN. Bug bisa dilaporkan lewat Atur > Laporkan bug, yang membuka
  issue GitHub di repositori ini.
- Menyimpan data di perangkat menggunakan penyimpanan lokal; tidak memerlukan
  akun atau koneksi internet untuk penggunaan sehari-hari.


## Menjalankan aplikasi web

```sh
npm install
npm run dev
```

Buka `http://127.0.0.1:5173`.



## Build Android

Pastikan JDK 21 atau lebih baru dan Android SDK API 36/build tools tersedia,
lalu jalankan:

```sh
npm run android:apk
```

APK debug akan dibuat di `android/app/build/outputs/apk/debug/app-debug.apk`.
