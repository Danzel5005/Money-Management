<p>
<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/readme/sampul-gelap.png">
  <img src="docs/readme/sampul-terang.png" alt="Dompet DEN. Hari ini sisa jatah jajan berapa? Di sampingnya, dua HP menampilkan layar Beranda dalam mode terang dan mode gelap." width="100%">
</picture>
</p>

# Dompet DEN

Kamu isi saldo dan jatah harian tiap dompet, lalu catat uang yang masuk dan keluar.
Dompet DEN menghitung sisa jatah hari ini dan sampai tanggal berapa uangmu cukup.

Aplikasi Android ini berbahasa Indonesia dan Inggris, dan tidak butuh akun. Internet hanya dipakai untuk
memeriksa dan mengunduh pembaruan aplikasi.

**[Unduh APK versi terbaru](https://github.com/Danzel5005/Money-Management/releases/latest)**
untuk Android 7.0 ke atas. [Baca perubahan tiap versi](CHANGELOG.md).

Semua angka di gambar dan video adalah data contoh.

## Video singkat dan cara memasang

<p>
<a href="https://cdn.jsdelivr.net/gh/Danzel5005/Money-Management@main/docs/readme/iklan.mp4"><img src="docs/readme/iklan.webp" alt="Cuplikan video: saldo Rp3.873.000 bertanda Aman retak, muncul tulisan Saldomu bohong, lalu struk belanja menumpuk." width="270"></a>
</p>

**[Tonton videonya, 64 detik](https://cdn.jsdelivr.net/gh/Danzel5005/Money-Management@main/docs/readme/iklan.mp4)**. Setengah bagian akhirnya menunjukkan cara mengunduh dan
memasang APK dari halaman ini.

## Satu angka untuk hari ini

Saldo besar di awal bulan tidak memberi tahu berapa yang aman dipakai hari ini. Karena itu
setiap dompet punya jatah harian, dan yang ditampilkan adalah sisanya.

<p>
<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/readme/jatah-gelap.png">
  <img src="docs/readme/jatah-terang.png" alt="Contoh: jatah Rp75.000 per hari, sisa jatah hari ini Rp52.000, terpakai Rp23.000. Saldo Rp3.873.000 cukup untuk 50 hari lagi." width="100%">
</picture>
</p>

Pada contoh ini saldonya Rp3.873.000 dan jatahnya Rp75.000 per hari. Setelah sisa jatah hari
ini disisihkan, uangnya cukup untuk 50 hari lagi.

Kartu **Total saldo** juga menunjukkan berapa persen uang bulan ini yang tersisa: saldo di awal bulan
ditambah pemasukan sejak itu, dikurangi yang sudah terpakai. Persennya kembali ke 100% tiap tanggal 1.
Kalau gajianmu di tanggal lain, pilih tanggalnya di **Pengaturan > Dompet**, atau ketuk
**Mulai ulang sekarang** di sana.

Setiap dompet mendapat status dari angka itu:

| Status | Artinya |
| --- | --- |
| Aman | Pemakaian hari ini di bawah 80% jatah |
| Hampir habis | Pemakaian sudah 80% jatah atau lebih |
| Keluar jatah | Pemakaian melewati jatah |
| Habis | Saldo dompet lebih kecil dari sisa jatah hari ini |

Pengeluaran yang jarang, seperti servis motor, bisa dimasukkan ke kategori khusus.
Saldonya tetap berkurang, tetapi jatah harianmu tidak ikut terpakai.

## Lihat hari yang melewati jatah

<p><img src="docs/readme/pantau.png" alt="Kalender Desember 2026 dengan warna dan tanda status jatah di tiap tanggal, dan Laporan 7 hari dengan grafik pengeluaran per hari" width="100%"></p>

Kalender mewarnai tiap tanggal menurut status jatahnya, dengan tanda **!** untuk hampir habis,
**↗** untuk keluar jatah, dan **◀** untuk habis. Garis tepi hijau menunjukkan sampai kapan saldomu
bertahan. Laporan merangkum 7 hari, bulan ini, atau tahun ini, lengkap dengan kategori
terbanyak, lalu membandingkannya dengan periode sebelumnya untuk jumlah hari yang sama.

Semua transaksi bisa dicari dan disaring menurut jenis, dompet, tanggal, dan kategori. Untuk
diolah sendiri, ekspor laporannya ke PDF atau seluruh transaksinya ke CSV yang bisa dibuka di
Excel dan Google Sheets.

**Barang terbanyak** di Laporan menghitung barang dari catatanmu. Tulis "kopi 18rb, roti 12rb", lalu
lihat total tiap barang, berapa kali dibeli, dan kapan terakhir dibeli. Catatan lama ikut terbaca, dan
nama barang yang pernah ditulis muncul sebagai saran. Barang tanpa harga hanya dihitung berapa kali
dibeli. Kalau ada yang salah terbaca, coret atau gabungkan dengan barang lain.

Tagihan dan cicilan ditandai di kalender pada tanggal jatuh temponya. Tambahkan lewat
**Tambah tagihan** di halaman Kalender, untuk sekali bayar atau tiap bulan. Saat membayar,
pengeluarannya bisa langsung dicatat. Pengingatnya datang sehari sebelum, pada harinya, dan
sehari sesudah kalau belum kamu tandai lunas. Kalau kamu memilih dompet untuk membayarnya,
tagihan bulan ini ikut dihitung di perkiraan berapa hari uangmu cukup.

Uang bisa dipisah ke beberapa dompet, masing-masing dengan saldo dan jatah sendiri. Transfer
antar dompet dicatat bersama biaya adminnya, dan kategori bisa kamu buat sendiri. Widget di
layar utama menampilkan saldo tanpa membuka aplikasi, dan pengingat sisa jatah datang pada
jam yang kamu tentukan. Tampilannya bisa terang atau gelap.

## Tabungan, utang, dan piutang

<p><img src="docs/readme/rencana.png" alt="Target tabungan Liburan yang sudah terkumpul sebagian dengan saran setoran per bulan, dan daftar utang-piutang dengan sisa dan jatuh temponya" width="100%"></p>

Ketuk tombol **+**, lalu pilih **Target tabungan**. Uangnya bisa disisihkan di dalam dompet atau
disimpan di dompet terpisah. Uang yang disisihkan tetap terlihat di saldo, tetapi tidak dihitung
di perkiraan sisa hari. Kalau ada tenggat, aplikasi menyarankan setoran per bulan.

**Utang-piutang** mencatat uang yang kamu pinjam atau pinjamkan, dibayar bebas atau dicicil tetap
tiap bulan. Catatannya tidak masuk Laporan dan tidak memotong jatah harian. Yang punya jatuh tempo
ikut tampil di Kalender dan diingatkan.

## Atur sesukamu

<p><img src="docs/readme/kartu.png" alt="Beranda dengan kartu dompet biru berlogo bank, dan halaman Ubah dompet berisi pilihan warna dan logo kartu" width="100%"></p>

- **Kartu dompet** bisa diberi warna dan logo sendiri, juga gambar dari galeri.
- **Sisa jatah kemarin** muncul di kartu dompet. Simpan saja, atau tambahkan ke jatah hari ini.
- **Salah catat?** Saat menghapus, pilih saldonya dikembalikan atau tetap. Catatan yang dihapus
  bisa dipulihkan dari **Tempat sampah** selama 30 hari.
- **Cocokkan saldo** menyamakan saldo aplikasi dengan saldo sebenarnya tanpa menambah pengeluaran.
- **Kunci aplikasi** memakai PIN 6 angka, dan sidik jari di Android 9 ke atas. Nyalakan di
  **Pengaturan > Kunci aplikasi**.
- **Bahasa** bisa diganti ke Inggris di **Pengaturan > Tampilan**.
- **Profil** memisahkan catatan, misalnya uang pribadi dan uang usaha. Tiap profil punya dompet,
  pengaturan, dan PIN sendiri. Buat di **Pengaturan > Profil**, sampai delapan profil.

## Catat dari notifikasi

<p><img src="docs/readme/konfirmasi.png" alt="Halaman Konfirmasi berisi transaksi dari GoPay dan BCA mobile dengan tombol Konfirmasi, Ubah, dan Abaikan" width="100%"></p>

Dompet DEN bisa membaca notifikasi transaksi lalu mengisikan catatannya untukmu. Fitur ini
mati sampai kamu mengizinkannya dan memilih aplikasi yang dipantau.

Transaksi yang terbaca masuk ke halaman Konfirmasi. Kamu yang memutuskan: terima, ubah,
atau abaikan. Transaksi yang mungkin tercatat dua kali diberi tanda.

Aplikasi yang didukung: BCA mobile, myBCA, BRImo, Livin' by Mandiri, Jago, GoPay, OVO,
DANA, dan ShopeePay. Email transaksi dari Livin' by Mandiri juga terbaca lewat notifikasi Gmail.

Transaksi masuk ke profil yang sedang dibuka. Saat mengubahnya di Konfirmasi, kamu bisa
mencatatnya ke dompet profil lain.

Android memberi izin ini untuk semua notifikasi di HP, bukan per aplikasi. Dompet DEN
hanya memproses notifikasi dari aplikasi yang kamu pilih.

Kalau sebuah transaksi tidak muncul, buka **Pengaturan > Pencatatan > Kelola notifikasi dipantau**.
**Aktivitas terakhir** di sana menjelaskan kenapa sebuah notifikasi dicatat atau dilewati.

## Datamu tetap di HP

Dompet DEN tidak punya server dan tidak mengirim catatanmu ke mana pun. Sejak 2.2.0 aplikasi
memakai internet untuk satu hal: memeriksa dan mengunduh pembaruan dari GitHub. Laporan dan
cadangan tersimpan di folder `Download/Dompet DEN`, dan semua catatan bisa dipulihkan dari file
cadangan, misalnya saat ganti HP.

- Cadangan dibuat otomatis tiap hari, dan tujuh berkas terbaru disimpan. Ubah jadwalnya di
  **Pengaturan > Data > Kelola cadangan**.
- Cadangan bisa dikunci dengan kata sandi. Kata sandi yang lupa tidak bisa dipulihkan.
- Kalau pencadangan Google di HP-mu aktif, Android bisa ikut mencadangkan catatanmu.
  Data dari notifikasi dikecualikan.
- Menghapus aplikasi juga menghapus catatannya. Simpan cadangan dulu.
- Tiap profil punya cadangan sendiri. Berkas profil tambahan memuat nama profilnya.
- Menghapus profil menghapus semua dompet, catatan, dan pengaturan di dalamnya.
- Menghapus dompet menghapus saldo dan catatannya. Kamu harus mengetik nama dompetnya
  dulu, karena langkah ini tidak bisa dibatalkan.

## Memasang dan memperbarui

Dompet DEN tidak ada di Play Store, jadi file APK-nya dipasang langsung di HP. Kamu perlu
Android 7.0 atau lebih baru. Nama menu di bawah bisa sedikit berbeda di tiap merek HP.

### Memasang pertama kali

1. Buka [halaman rilis](https://github.com/Danzel5005/Money-Management/releases/latest)
   dari browser di HP.
2. Di bagian **Assets**, ketuk file yang namanya diawali `Dompet-DEN` dan berakhiran
   `.apk`. File `latest.json` dan dua file "Source code" tidak perlu diunduh.
3. Buka file itu dari notifikasi unduhan, atau dari folder **Download** di File Manager.
4. Kalau Android menolak karena sumbernya tidak dikenal, ketuk **Setelan**, nyalakan izin
   untuk browser atau File Manager yang kamu pakai, lalu kembali.
5. Ketuk **Instal**, lalu buka Dompet DEN.

Setelah selesai, izin di langkah 4 boleh dimatikan lagi.

### Memperbarui ke versi baru

Mulai versi 2.2.0, aplikasi mengunduh versi baru sendiri saat dibuka. Kalau sudah siap,
Beranda menampilkan kartu seperti **Versi 2.4.0 siap dipasang**.

1. Simpan cadangan dulu: buka **Pengaturan > Data > Kelola cadangan > Simpan berkas cadangan**.
   Filenya masuk ke `Download/Dompet DEN`.
2. Ketuk **Pasang** di Beranda. Pada pemasangan pertama, Android meminta izin: ketuk
   **Setelan**, nyalakan izin untuk Dompet DEN, lalu ketuk **Update**.
3. Kalau Play Protect menawarkan pemindaian, kamu yang memutuskan memindai atau tidak.

Untuk memeriksa sendiri, buka **Pengaturan > Pembaruan dan bantuan > Cek pembaruan**.

### Mencoba versi beta

Versi beta berisi fitur baru yang masih diuji, jadi bisa bermasalah. Simpan cadangan dulu, lalu
nyalakan **Pengaturan > Pembaruan dan bantuan > Ikut versi beta**.

Kalau dimatikan lagi, versi beta tetap terpasang sampai versi stabil berikutnya terbit, karena
Android tidak bisa turun versi. Untuk kembali saat itu juga, aplikasinya harus dihapus dan dipasang
ulang. Langkahnya muncul di bawah tombol tadi. Simpan cadangan sebelum menghapus.

### Memperbarui dari 2.1.0 ke bawah

Versi 2.1.0 ke bawah belum bisa mengunduh versi baru sendiri. Unduh APK dari halaman rilis, buka filenya, lalu
ketuk **Update**. Jangan hapus aplikasi yang lama. Catatanmu tetap ada.

### Pindah ke HP baru

1. Di HP lama, simpan berkas cadangan seperti langkah di atas.
2. Kirim file `.json` itu ke HP baru, lalu pasang Dompet DEN di sana.
3. Buka **Pengaturan > Data > Kelola cadangan > Pulihkan dari berkas** dan pilih file tadi. Semua catatan
   yang sudah ada di HP baru diganti dengan isi cadangan.

### Kalau ada kendala

| Yang terjadi | Yang bisa dilakukan |
| --- | --- |
| Muncul peringatan Play Protect | Pastikan APK berasal dari halaman rilis di atas. Kamu yang memutuskan lanjut atau tidak. |
| "Aplikasi tidak terinstal" saat memperbarui | Jangan hapus aplikasi lama. Simpan cadangan, lalu [laporkan](#melaporkan-bug). |
| Notifikasi dipantau berstatus Terputus | Buka **Pengaturan > Pencatatan > Kelola notifikasi dipantau**, lalu ketuk **Hubungkan ulang**. |
| Akses notifikasi tidak bisa dinyalakan di Android 13 ke atas | Buka info aplikasi Dompet DEN di Setelan Android, ketuk menu titik tiga, lalu pilih **Izinkan setelan terbatas**. |

## Melaporkan bug

Di aplikasi, buka **Pengaturan > Pembaruan dan bantuan > Laporkan masalah** dan tulis apa yang
terjadi. Browser membuka issue GitHub yang sudah terisi dengan tulisanmu, versi aplikasi, versi Android, dan
tipe HP. Data dompet tidak ikut. Kamu perlu akun GitHub untuk mengirimnya.

Bisa juga langsung [buat issue di sini](https://github.com/Danzel5005/Money-Management/issues/new).

## Untuk pengembang

Repo ini berisi dua aplikasi Android. Yang dirilis sekarang adalah versi Kotlin.

| | Kotlin dan Jetpack Compose | Web dengan pembungkus Capacitor |
| --- | --- | --- |
| Status | Dirilis sejak 2.1.0 | Pendahulu versi Kotlin |
| Kode tampilan dan logika | `android-kotlin/` | `src/` |
| Proyek Android | `android-kotlin/` | `android/` |
| Perlu Node.js | Tidak | Ya, versi 22 ke atas |
| Hasil APK debug | `android-kotlin/app/build/outputs/apk/debug/app-debug.apk` | `android/app/build/outputs/apk/debug/app-debug.apk` |

<details>
<summary><b>Build APK Kotlin</b> (folder <code>android-kotlin/</code>)</summary>

<br>

Kamu perlu JDK 21 dan Android SDK 36. Arahkan `ANDROID_HOME` ke folder SDK, atau buka
`android-kotlin/` di Android Studio supaya lokasinya diatur otomatis.

Dari folder utama repo, di PowerShell:

```powershell
cd android-kotlin
.\gradlew.bat testDebugUnitTest
.\gradlew.bat assembleDebug
```

Perintah kedua menjalankan tes, perintah ketiga membuat APK. Di macOS atau Linux, ganti
`.\gradlew.bat` dengan `./gradlew`.

Build membutuhkan kunci di `~/.android/debug.keystore` dan gagal kalau file itu tidak ada. Buat
sekali saja dengan `keytool` dari JDK:

```powershell
mkdir -Force "$HOME\.android"
keytool -genkeypair -keystore "$HOME\.android\debug.keystore" -storepass android -keypass android -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Android Debug,O=Android,C=US"
```

APK dengan kunci berbeda tidak bisa dipasang di atas APK dari halaman rilis. Kalau kamu
memegang kunci rilisnya, salin file itu ke sana dan jangan membuat yang baru.

</details>

<details>
<summary><b>Build APK Capacitor</b> (folder <code>src/</code> dan <code>android/</code>)</summary>

<br>

Kamu perlu Node.js 22 ke atas, JDK 21, dan Android SDK 36, dengan `ANDROID_HOME` mengarah ke
folder SDK. Kode aplikasinya ada di `src/`. Folder `android/` hanya membungkus hasil build
web itu menjadi APK, ditambah plugin native.

Dari folder utama repo, di PowerShell:

```powershell
npm install
npm test
npm run android:apk
```

`npm run android:apk` menjalankan tiga langkah: Vite membangun `src/` ke `dist/`, Capacitor
menyalin `dist/` ke `android/`, lalu Gradle membuat APK. Skrip ini untuk Windows. Di macOS atau
Linux, jalankan `npm run android:sync`, lalu `cd android && ./gradlew assembleDebug`.

Untuk mencoba versi web di browser tanpa membuat APK, jalankan `npm run dev` dan buka
`http://127.0.0.1:5173`.

</details>

Kedua APK memakai ID `com.dompetjatah.app`, jadi tidak bisa terpasang berdampingan di satu HP.
Nomor versi APK Capacitor juga lebih rendah, sehingga Android menolak memasangnya di atas versi
Kotlin. Pakai emulator atau HP lain untuk mencobanya, supaya catatanmu tidak perlu dihapus.

Alasan di balik tampilannya ada di [DESIGN.md](DESIGN.md). Cara merilis versi baru ada di [UPDATER.md](UPDATER.md). Format penyimpanan dan backup dijelaskan di [docs/DATA_CONTRACT.md](docs/DATA_CONTRACT.md).
