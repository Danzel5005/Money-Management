# Pembaruan otomatis Dompet DEN

Aplikasi mengambil pembaruan dari GitHub Releases di `Danzel5005/Money-Management`. Repo ini
publik, jadi HP pengguna tidak memerlukan token.

## Cara kerja di HP

1. Saat dibuka, aplikasi membaca `latest.json` dari rilis terbaru, paling sering setiap 4 jam.
2. Kalau `versionCode` di sana lebih tinggi, APK (sekitar 3,5 MB) diunduh di latar belakang,
   lewat Wi-Fi maupun data seluler.
3. Ukuran dan SHA-256 unduhan dicocokkan dengan `latest.json`. Yang tidak cocok dibuang.
4. Beranda menampilkan kartu **Versi {nomor} siap dipasang**. Pemasangan hanya berjalan setelah
   pengguna menekan **Pasang**.
5. Android memeriksa tanda tangan APK. APK dengan kunci lain ditolak.

HP yang menyalakan **Ikut versi beta** juga membaca `latest.json` beta, lalu mengambil versi yang
lebih tinggi dari keduanya. Lihat [Versi beta](#versi-beta).

Status dan tombol **Cek pembaruan** ada di **Pengaturan > Pembaruan dan bantuan**. APK debug tidak
memeriksa pembaruan.

## Persiapan sekali saja: kunci tanda tangan

GitHub Actions membutuhkan kunci yang menandatangani 2.1.0. Simpan sebagai secret:

```powershell
gh secret set ANDROID_KEYSTORE_BASE64 --repo Danzel5005/Money-Management --body ([Convert]::ToBase64String([IO.File]::ReadAllBytes("D:\.android\debug.keystore")))
```

Simpan juga salinan `debug.keystore` di tempat aman di luar komputer ini. Kalau kunci hilang,
tidak ada versi baru yang bisa dipasang di atas aplikasi yang sudah terpasang.

## Merilis versi baru

### Cara cepat: `rilis.bat`

1. Tambahkan bagian `## 2.2.1 (tanggal)` di paling atas `CHANGELOG.md`. Isinya menjadi catatan
   rilis.
2. Klik dua kali `rilis.bat`, lalu isi nomor versinya. Kalau versi di `build.gradle` sudah lebih
   tinggi dari rilis terakhir, nomor itu langsung dipakai.
3. Periksa daftar berkas yang tampil, lalu ketik nomor versi sekali lagi untuk merilis.

Skrip menaikkan `versionName` dan `versionCode`, menjalankan tes, meng-commit perubahan pada
berkas yang sudah dikenal Git, lalu mengirim branch dan tag ke GitHub. Skrip ini perlu Node.js 18
ke atas.

### Cara manual

1. Tambahkan bagian versi di `CHANGELOG.md`.
2. Naikkan `versionCode` dan `versionName` di `android-kotlin/app/build.gradle`. `versionCode`
   harus selalu naik.
3. Commit, lalu push `main` dan tag:

   ```powershell
   git push origin main
   git tag v2.2.1
   git push origin v2.2.1
   ```

Workflow memeriksa tag, tes, tanda tangan, dan `versionCode`, lalu mengunggah APK dan
`latest.json` ke draft. Setelah keduanya lengkap, rilis **langsung terbit** dan ditawarkan ke
semua HP. Coba dulu APK-nya di HP sendiri sebelum membuat tag. Jangan membuat rilis manual di
GitHub: tanpa `latest.json`, pengecekan pembaruan di semua HP gagal.

### Versi beta

Branch menentukan jalurnya: `main` untuk stabil, `beta` untuk beta. Versi beta bernama
`2.5.0-beta.1`, `2.5.0-beta.2`, dan seterusnya, lalu berakhir sebagai `2.5.0`.

1. Buat branch dari `main`: `git switch -c beta`. Kalau sudah ada, `git switch beta`, lalu
   `git merge main`.
2. Tambahkan bagian `## 2.5.0-beta.1 (tanggal)` di `CHANGELOG.md`, lalu jalankan `rilis.bat`.
   Skrip mengenali branch `beta` dan menawarkan nomor beta berikutnya.
3. Setelah fiturnya siap, gabungkan ke `main` (`git switch main`, `git merge beta`), tulis bagian
   `## 2.5.0 (tanggal)`, lalu jalankan `rilis.bat`. HP yang ikut beta juga pindah ke versi ini.

Perbaikan stabil seperti 2.4.1 boleh terbit selama beta 2.5.0 berjalan. HP yang masih ikut beta
tidak ditawari versi itu supaya fitur betanya tidak hilang, jadi masukkan perbaikannya ke beta juga.

Beta terbit sebagai prerelease, sehingga tidak pernah menjadi rilis "latest" dan tidak sampai ke HP
lain. GitHub tidak punya alamat tetap untuk prerelease terbaru, jadi workflow menyalin `latest.json`
ke rilis bertag **`jalur-beta`**. Rilis itu dibuat otomatis pada beta pertama. Jangan dihapus.

`versionCode` harus lebih tinggi dari rilis stabil **dan** beta terakhir. `rilis.bat` mengurusnya.
Kalau menaikkannya manual, periksa kedua `latest.json`.

Kalau hanya langkah **Arahkan jalur beta** yang gagal, APK-nya sudah terbit tetapi belum ditawarkan.
Unduh `latest.json` dari rilis beta itu, lalu jalankan
`gh release upload jalur-beta latest.json --clobber`.

### Tanpa GitHub Actions

Dipakai untuk 2.2.0 sampai 2.3.1, sebelum secret kunci diisi pada 26 Desember 2026. Sekarang
hanya cadangan kalau GitHub Actions bermasalah. Matikan dulu workflow **Release** di tab Actions,
karena push tag juga menjalankannya.

1. Commit dan push `main`, lalu jalankan `testDebugUnitTest assembleRelease` dengan kunci rilis.
2. Salin APK menjadi `Dompet-DEN-<versi>.apk`. Pastikan `apksigner verify --print-certs`
   menampilkan sidik jari di tabel paling bawah.
3. Jalankan `node tools/latest-json.mjs <apk>` dan simpan hasilnya sebagai `latest.json`.
4. Push tag, buat rilis draft, unggah **kedua** berkas, periksa, baru terbitkan.

### Kalau rilis bermasalah

- **Workflow gagal:** rilis tetap draft dan tidak sampai ke pengguna. Untuk gangguan sesaat,
  jalankan ulang dari tab Actions. Kalau kodenya perlu diperbaiki, hapus tag di GitHub dan lokal,
  lalu buat lagi setelah perbaikannya di-commit.
- **Versi yang terbit ternyata rusak:** terbitkan versi yang lebih tinggi. Android menolak turun
  versi.
- Jangan mengganti berkas pada rilis yang sudah terbit. SHA-256 di `latest.json` tidak cocok lagi.
  Satu-satunya pengecualian adalah `latest.json` di `jalur-beta`.

## Yang tidak boleh diubah

| Nilai | Isi | Akibat bila berubah |
| --- | --- | --- |
| `applicationId` | `com.dompetjatah.app` | Terpasang sebagai aplikasi kedua dengan data kosong |
| Kunci tanda tangan | SHA-256 `0b4442eb...` | Android menolak pembaruan |
| `UpdateManifest.REPOSITORY` | repo di atas | Aplikasi berhenti menerima pembaruan |
| Nama APK | `Dompet-DEN-<versi>.apk` | Unduhan gagal |
| Tag `jalur-beta` | `latest.json` beta terbaru | HP yang ikut beta tidak menemukan beta baru |

`UpdateManifestTest` dan workflow gagal kalau nilai ini berubah.

## Batasan Android

Diuji 24 Desember 2026 di emulator Android 17 dengan Google Play. Pada 26 Desember 2026, 2.2.0
memperbarui diri ke 2.3.0 dari rilis GitHub sungguhan, dan semua saldo tetap sama.

| Yang tidak bisa | Bukti |
| --- | --- |
| 2.1.0 memperbarui diri ke 2.2.0 | APK 2.1.0 tidak punya izin `INTERNET`, jadi harus dipasang manual sekali |
| Memasang tanpa izin pengguna | Android menampilkan "Permission required" sampai izin "Instal aplikasi tidak dikenal" dinyalakan |
| Menjamin tanpa dialog | Setelah izin diberikan, Play Protect tetap menampilkan "App scan recommended" untuk APK yang belum pernah dilihatnya |
| Memasang diam-diam saat aplikasi ditinggalkan, seperti DEN POS | Dialog Play Protect muncul di atas layar lain 4 detik setelah pengguna keluar dari aplikasi, jadi jalur ini dihapus |
| Turun versi | `INSTALL_FAILED_VERSION_DOWNGRADE` |
| Memakai kunci lain | `INSTALL_FAILED_UPDATE_INCOMPATIBLE` |

**Verifikasi developer Google.** Aturan ini berlaku di Indonesia sejak 30 September 2026. Menurut
[FAQ Google](https://developer.android.com/developer-verification/guides/faq), APK yang dipasang
langsung belum terkena, tetapi bagian lain halaman itu menyebut pembaruan aplikasi yang tidak
terdaftar bisa gagal. Pantau halaman itu, dan pertimbangkan mendaftarkan aplikasi.

## Keamanan

Siapa pun yang bisa mendorong tag ke repo ini dapat mengirim aplikasi bertanda tangan ke semua
HP. Aktifkan 2FA di akun GitHub dan batasi akses tulis repo.
