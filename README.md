<img src="logo.png" alt="Logo Dompet DEN" width="96">

# Dompet DEN

Dompet DEN menjawab dua pertanyaan: hari ini masih boleh belanja berapa, dan uangmu
cukup sampai tanggal berapa. Kamu isi saldo dan jatah harian tiap dompet, lalu catat
yang masuk dan keluar. Aplikasi yang menghitung sisanya.

Aplikasi Android ini berbahasa Indonesia, tidak butuh akun, dan tidak meminta izin
internet.

**[Unduh APK versi terbaru](https://github.com/Danzel5005/Money-Management/releases/latest)**
(Android 7.0 ke atas) · [Lihat perubahan tiap versi](CHANGELOG.md)

| Beranda | Kalender | Laporan |
| :---: | :---: | :---: |
| <img src="docs/screenshots/beranda.png" alt="Beranda: total saldo, perkiraan uang cukup 124 hari, dan kartu Dompet Utama" width="250"> | <img src="docs/screenshots/kalender.png" alt="Kalender Desember 2026 dengan warna status jatah di tiap tanggal" width="250"> | <img src="docs/screenshots/laporan.png" alt="Laporan 7 hari: total pengeluaran dan pemasukan, grafik per hari, dan kategori terbanyak" width="250"> |

Semua angka di gambar adalah data contoh.

## Cara menghitungnya

Misalnya saldo sebuah dompet Rp3.873.000 dan jatahnya Rp75.000 per hari.

- Kalau hari ini sudah terpakai Rp23.000, sisa jatah hari ini Rp52.000.
- Setelah jatah hari ini disisihkan, saldonya cukup untuk 50 hari lagi.

Setiap dompet mendapat status dari angka itu:

| Status | Artinya |
| --- | --- |
| Aman | Pemakaian hari ini di bawah 80% jatah |
| Hampir habis | Pemakaian sudah 80% jatah atau lebih |
| Keluar jatah | Pemakaian melewati jatah |
| Habis | Saldo dompet lebih kecil dari sisa jatah hari ini |

Pengeluaran yang jarang, seperti servis motor, bisa dimasukkan ke kategori khusus.
Saldonya tetap berkurang, tetapi jatah harianmu tidak ikut terpakai.

## Yang bisa dilakukan

**Mencatat**
- Catat pengeluaran, pemasukan, dan transfer antar dompet, termasuk biaya adminnya.
- Pisahkan uang ke beberapa dompet, masing-masing dengan saldo dan jatah sendiri.
- Buat kategori sendiri untuk pengeluaran dan pemasukan.

**Memantau**
- Geser kartu dompet di Beranda, lalu ketuk untuk membuka laporan dompet itu.
- Lihat di Kalender hari mana yang melewati jatah dan sampai kapan saldo bertahan.
- Baca laporan 7 hari, bulan ini, atau tahun ini, lengkap dengan kategori terbanyak.
- Pasang widget di layar utama untuk melihat saldo tanpa membuka aplikasi.
- Terima pengingat sisa jatah pada jam yang kamu tentukan.

**Menyimpan**
- Ekspor laporan ke PDF atau simpan backup. Keduanya masuk ke folder
  `Download/Dompet DEN`.
- Pulihkan semua catatan dari file backup, misalnya saat ganti HP.

## Catat dari notifikasi

<img src="docs/screenshots/konfirmasi.png" alt="Halaman Konfirmasi berisi transaksi dari GoPay, BCA mobile, dan DANA yang menunggu keputusan" width="250" align="right">

Dompet DEN bisa membaca notifikasi transaksi lalu mengisikan catatannya untukmu.
Fitur ini mati sampai kamu mengizinkannya dan memilih aplikasi yang dipantau.

Transaksi yang terbaca masuk ke halaman Konfirmasi. Kamu yang memutuskan: terima,
ubah, atau abaikan. Transaksi yang mungkin tercatat dua kali diberi tanda.

Aplikasi yang didukung: BCA mobile, myBCA, BRImo, Livin' by Mandiri, Jago, GoPay, OVO,
DANA, dan ShopeePay.

Android memberi izin ini untuk semua notifikasi di HP, bukan per aplikasi. Dompet DEN
hanya memproses notifikasi dari aplikasi yang kamu pilih.

<br clear="right">

## Datamu

- Catatan disimpan di HP. Dompet DEN tidak punya server dan tidak meminta izin internet.
- Kalau pencadangan Google di HP-mu aktif, Android bisa ikut mencadangkan catatanmu.
  Data dari notifikasi dikecualikan.
- Menghapus aplikasi juga menghapus catatannya. Simpan backup dulu.
- Menghapus dompet menghapus saldo dan catatannya. Kamu harus mengetik nama dompetnya
  dulu, karena langkah ini tidak bisa dibatalkan.

| Hapus dompet | Mode gelap |
| :---: | :---: |
| <img src="docs/screenshots/hapus-dompet.png" alt="Peringatan hapus dompet yang meminta nama dompet diketik" width="250"> | <img src="docs/screenshots/beranda-gelap.png" alt="Beranda dalam mode gelap" width="250"> |

## Memasang dan memperbarui

1. Unduh file `.apk` dari [halaman rilis](https://github.com/Danzel5005/Money-Management/releases/latest).
2. Buka filenya di HP dan izinkan pemasangan dari sumber itu saat Android bertanya.
3. Untuk memperbarui, pasang APK baru di atas yang lama. Catatanmu tetap ada.

Kalau Android menolak pembaruannya, jangan hapus aplikasi lama sebelum menyimpan backup.

## Melaporkan bug

Di aplikasi, buka **Atur > Laporkan bug** dan tulis apa yang terjadi. Browser membuka
issue GitHub yang sudah terisi dengan tulisanmu, versi aplikasi, versi Android, dan
tipe HP. Data dompet tidak ikut. Kamu perlu akun GitHub untuk mengirimnya.

Bisa juga langsung [buat issue di sini](https://github.com/Danzel5005/Money-Management/issues/new).

## Untuk pengembang

Aplikasi Android ada di `android-kotlin/`, ditulis dengan Kotlin dan Jetpack Compose.
Kamu perlu JDK 21 dan Android SDK 36.

```powershell
cd android-kotlin
.\gradlew.bat testDebugUnitTest
.\gradlew.bat assembleDebug
```

APK-nya muncul di `android-kotlin/app/build/outputs/apk/debug/`. Build memakai kunci di
`~/.android/debug.keystore`. APK dengan kunci berbeda tidak bisa dipasang di atas APK
dari halaman rilis.

| Folder | Isi |
| --- | --- |
| `android-kotlin/` | Aplikasi Android yang dirilis sekarang |
| `src/` | Versi web, pendahulu versi Kotlin |
| `android/` | Pembungkus Capacitor untuk versi web |
| `docs/` | Format data dan catatan teknis |

Format penyimpanan dan backup dijelaskan di [docs/DATA_CONTRACT.md](docs/DATA_CONTRACT.md).

Untuk menjalankan versi web, lalu buka `http://127.0.0.1:5173`:

```sh
npm install
npm run dev
```

Tesnya dijalankan dengan `npm test`.
