# Spesifikasi fitur baru Dompet DEN

Hasil interview 26 Desember 2026. Berlaku untuk `android-kotlin/`. Folder `src/` dan `android/` tidak diubah.

**Status: menunggu "GAS". Belum ada kode yang diubah.**

Tanda **[Asumsi]** berarti belum ditanyakan langsung atau diputuskan sendiri. Koreksi sebelum "GAS" kalau ada yang salah.

## Aturan yang berlaku untuk semua fitur

1. Saldo = saldo awal + semua transaksi. `wallet.amount` tidak diubah oleh fitur mana pun di sini.
2. Tidak ada nilai `type` baru. Versi 2.2.0 membaca `type` yang tidak dikenal sebagai pengeluaran, jadi jenis baru ditandai dengan field tambahan `kind`. Saldo tetap benar kalau cadangan dibuka di 2.2.0.
3. Semua field baru opsional. Cadangan lama tanpa field itu dibaca seperti sekarang.
4. Beranda, Kalender, widget, dan pengingat memakai fungsi hitung yang sama.

Isi `kind` pada transaksi:

| `kind` | Mengubah saldo | Total Laporan | Jatah hari itu |
|---|---|---|---|
| kosong (transaksi biasa) | Ya | Ya | Ya, kecuali kategori khusus |
| `bill` (bayar tagihan) | Ya | Ya | Tidak |
| `adjustment` (penyesuaian) | Ya | Tidak | Tidak |
| `debt` (utang-piutang) | Ya | Tidak | Tidak |

## Rumus "cukup N hari lagi"

```
jatah hari ini = jatah harian + tambahan dari sisa kemarin
disisihkan     = max(0, jatah hari ini - terpakai hari ini)
bisa dipakai   = saldo - tabungan di dalam dompet - tagihan yang dihitung
N              = (bisa dipakai - disisihkan) / jatah harian, dibulatkan ke bawah, minimal 0
```

"Semua Dompet" tetap jumlah N tiap dompet. Dompet dengan jatah Rp0 memberi N = 0.

---

## 1. Perbaikan rumus sisa hari

| Saldo | Jatah | Terpakai hari ini | Sebelum | Sesudah |
|---|---|---|---|---|
| Rp750.000 | Rp75.000 | Rp0 | 9 | 9 |
| Rp675.000 | Rp75.000 | Rp75.000 | 8 | 9 |
| Rp600.000 | Rp75.000 | Rp150.000 | 7 | 8 |

**Test lama yang angkanya berubah:** satu, yaitu `multiple wallets add balances and daily allowances`.

- `cash`: saldo Rp45.000, jatah Rp10.000, terpakai Rp15.000. Yang disisihkan Rp0, jadi 4 hari (dulu 3).
- `bank`: saldo Rp45.000, terpakai Rp0. Yang disisihkan Rp10.000, jadi tetap 3 hari.
- Total 7 hari (dulu 6), tanggal habis 14 November (dulu 13).

Test lain tidak punya pemakaian jatah hari itu atau tidak memeriksa sisa hari, jadi angkanya tetap.

**Selesai kalau:** kedua baris contoh dari permintaan jadi test, dan ada test bahwa belanja kategori khusus tidak mengurangi yang disisihkan.

## 2. Dua bahasa dan perapian bahasa Indonesia

**Keputusan**
- Bahasa Indonesia dan Inggris, diganti di Pengaturan.
- Kata Inggris yang punya padanan wajar diganti: Backup jadi Cadangan, Edit jadi Ubah, Default jadi Bawaan, Reset jadi Atur ulang, File jadi Berkas, Bug jadi Masalah.
- Tetap: Transfer, Widget, PDF, PIN, Admin, nama aplikasi bank, dan nama efek Liquid Glass serta Hyperglass.
- Dikerjakan tepat setelah perbaikan rumus, supaya fitur berikutnya langsung ditulis dalam dua bahasa.

**[Asumsi]**
- Bahasa awal Indonesia untuk semua orang, walau HP berbahasa Inggris.
- Widget, notifikasi, PDF, dan CSV mengikuti bahasa aplikasi. Format uang tetap `Rp1.000.000`.
- Kategori bawaan hanya diterjemahkan di tampilan. Nama yang tersimpan tidak berubah. Kategori buatan sendiri tidak diterjemahkan.
- Pilihan bahasa disimpan di HP dan tidak masuk cadangan, sama seperti tema.
- Nama berkas `dompet-den-backup-...json` tidak berubah, supaya mudah dikenali bersama berkas lama.

**Kasus tepi:** kategori buatan sendiri yang namanya sama dengan kategori bawaan ikut tampil diterjemahkan. Datanya tetap aman.

**Selesai kalau:** tidak ada teks tampilan yang tertulis langsung di kode, kedua bahasa punya kunci teks yang sama persis (diperiksa test), dan tampilan bahasa Inggris tidak terpotong di 320dp dengan font 1,3×.

## 3. Tagihan masuk hitungan

**Keputusan**
- Formulir tagihan mendapat isian **Dibayar dari**, dan boleh dikosongkan. Tagihan tanpa dompet tetap diingatkan tetapi tidak mengurangi N.
- Yang dihitung hanya tagihan bulan berjalan yang belum lunas. Begitu lunas, tidak dihitung lagi sampai bulan berganti.
- Pembayaran lewat tombol **Bayar** tidak memotong jatah hari itu. Saldo dan Laporan tetap berubah.

Contoh: saldo Rp4.500.000, jatah Rp50.000 sudah terpakai penuh hari ini, tagihan Rp350.000 tiap tanggal 10.

| Keadaan | Hitungan | N |
|---|---|---|
| Desember belum lunas | (4.500.000 - 350.000) / 50.000 | 83 |
| Desember lunas, masih Desember, saldo Rp4.500.000 | 4.500.000 / 50.000 | 90 |
| Masuk Januari, belum lunas, saldo Rp4.500.000 | (4.500.000 - 350.000) / 50.000 | 83 |

Akibatnya, N turun di awal bulan ketika tagihan bulan itu mulai dihitung.

Bayar tagihan Rp350.000 dengan jatah Rp50.000: dulu status "Keluar jatah", sekarang sisa jatah tetap Rp50.000.

**[Asumsi]**
- Tagihan yang lewat jatuh tempo dari bulan sebelumnya dan belum lunas tetap dihitung.
- Tagihan sekali bayar mulai dihitung saat bulannya tiba.
- Saat menekan Bayar, dompet di tagihan langsung terpilih tetapi bisa diganti.

**Kasus tepi**
- Tagihan yang dibayar lewat transaksi biasa atau Konfirmasi tetap memotong jatah, karena aplikasi tidak tahu itu tagihan.
- Kalau dompetnya dihapus, isian Dibayar dari dikosongkan dan tagihannya tetap ada.
- Pembayaran tagihan yang sudah tercatat sebelum pembaruan tidak diubah.

**Selesai kalau:** ada test untuk belum lunas, lunas, ganti bulan, lewat jatuh tempo, tanpa dompet, dan pembayaran yang tidak memotong jatah.

## 4. Hapus transaksi salah catat, Tempat sampah, dan Cocokkan saldo

**Latar belakang.** Versi 2.0.0 memindahkan saldo, jatah, dan catatan dompet yang dihapus ke dompet lain. Untuk menyamakan saldo dengan bank, dibuat pengeluaran koreksi, dan pengeluaran itu membuat Laporan terlalu besar. Bug asalnya sudah diperbaiki di 2.1.0. Fitur ini membersihkan akibatnya.

### Hapus dengan dua pilihan

Dialog hapus menampilkan dua pilihan beserta saldo sesudahnya.

| Contoh | Sekarang | Kembalikan saldo (utama) | Saldo tetap |
|---|---|---|---|
| Pengeluaran Rp50.000, saldo awal Rp1.000.000 | Rp950.000 | Rp1.000.000 | Rp950.000 |
| Pemasukan Rp200.000, saldo awal Rp1.000.000 | Rp1.200.000 | Rp1.000.000 | Rp1.200.000 |
| Transfer Rp200.000 + admin Rp2.500, BCA ke GoPay | BCA Rp797.500, GoPay Rp300.000 | BCA Rp1.000.000, GoPay Rp100.000 | BCA Rp797.500, GoPay Rp300.000 |

- **Saldo tetap** meninggalkan baris "Penyesuaian saldo" yang tidak masuk total Laporan dan tidak memotong jatah.
- Biaya admin selalu ikut transfernya.
- Berlaku sama untuk transaksi dari notifikasi. Transaksinya tidak kembali ke Konfirmasi.

### Tempat sampah

- Setelah menghapus, tombol batal muncul sekitar 5 detik.
- Transaksi yang dihapus tersimpan 30 hari di Tempat sampah, lalu dihapus permanen saat aplikasi dibuka.
- Dari sana transaksi bisa dipulihkan atau dihapus permanen.

**[Asumsi]**
- Tempat sampah dibuka dari Pengaturan. Isinya ikut cadangan.
- Memulihkan transaksi "saldo tetap" mengganti baris penyesuaiannya, jadi saldo tidak berubah.
- Baris penyesuaian bisa dihapus, tetapi hanya dengan "kembalikan saldo".
- Kalau hasilnya minus, dialog memberi peringatan dan tetap membolehkan.

### Cocokkan saldo

Saldo aplikasi Rp950.000, saldo asli Rp920.000. Aplikasi mencatat penyesuaian Rp30.000, dan saldo jadi Rp920.000. Total Laporan dan jatah hari ini tidak berubah.

- Sebelum menyimpan selalu muncul peringatan "Mungkin ada yang lupa dicatat?" dengan pilihan **Catat transaksi** atau **Tetap cocokkan**.
- **[Asumsi]** Dibuka dari Ubah dompet. Kalau saldonya sudah sama, tidak ada yang dicatat.

**Kasus tepi**
- Dompetnya sudah dihapus: transaksi tidak bisa dipulihkan dan alasannya ditampilkan. Untuk transfer, minimal satu dompetnya harus masih ada.
- Penyesuaian milik transaksi "saldo tetap" sudah dihapus lebih dulu: pemulihan mengubah saldo, dan dialog menampilkan angkanya.
- Menghapus pembayaran tagihan tidak membatalkan tanda lunas, sama seperti sekarang.
- Mengubah transaksi yang bertanda penyesuaian di 2.2.0 menghilangkan tandanya. Saldonya tetap benar, tetapi masuk Laporan.

**Selesai kalau:** tiap sel tabel di atas punya test, termasuk hapus lalu batal, hapus lalu pulihkan, dan pembersihan setelah 30 hari.

## 5. Pilihan tanggal, sisa jatah kemarin, dan pengingat

### Pilih tanggal transaksi

- Sakelar **Pilih tanggal transaksi** di Pengaturan. Kalau menyala, formulir pengeluaran dan pemasukan punya isian tanggal.
- **[Asumsi]** Awalnya menyala. Tanggal awalnya hari ini, dan tanggal yang belum terjadi tidak bisa dipilih.

### Sisa jatah kemarin

Tampil di kartu tiap dompet di Beranda. Mode per dompet:

| Mode | Yang tampil |
|---|---|
| Tanya (awal) | "Kemarin sisa Rp30.000" dengan tombol **Simpan** dan **Tambah ke hari ini** |
| Hanya tampilkan | Tulisan yang sama tanpa tombol. Jatah tidak berubah |
| Mati | Tidak ada |

Contoh dengan jatah Rp75.000:

| Kejadian | Jatah hari ini |
|---|---|
| Kemarin terpakai Rp45.000, pilih Simpan | Rp75.000 |
| Kemarin terpakai Rp45.000, pilih Tambah | Rp105.000 |
| Setelah ditambah, catatan kemarin bertambah Rp20.000 | Rp85.000 |
| Tiga hari sisa Rp30.000, total Rp90.000, pilih Tambah | Rp150.000 (tambahan dibatasi 1× jatah) |

Pengaruh ke N, saldo Rp750.000 dan belum belanja hari ini: Simpan memberi 9 hari, Tambah Rp30.000 memberi 8 hari.

- Yang belum dijawab dikumpulkan jadi satu total, paling lama 7 hari ke belakang. Yang lebih lama dianggap Simpan.
- Tambahan selalu dihitung ulang dari catatan harinya, jadi mengubah catatan lama ikut mengubah tambahannya.
- Tambahan hanya berlaku pada hari tombolnya ditekan.
- Sisa hanya tampil kalau saldo bebas menutup sisa jatah hari ini ditambah seluruh tambahannya. Ini berlaku di mode Tanya dan Hanya tampilkan. Selama disembunyikan sisanya belum dianggap dijawab, jadi muncul lagi begitu saldonya cukup.

**[Asumsi]**
- Hari tanpa catatan pengeluaran di dompet itu tidak ditawarkan.
- Hari yang jatahnya pernah ditambah dihitung dengan jatah yang sudah ditambah.
- Kalau jatah harian dompet diubah, sisa hari sebelumnya memakai jatah baru, karena riwayat jatah tidak disimpan.
- Setelah memasang pembaruan, hitungan dimulai dari kemarin. Sisa sebelum itu tidak ditawarkan.
- Dompet dengan jatah Rp0 tidak menampilkan sisa.

### Pengingat

- **Udah catat belum?** muncul paling banyak dua kali sehari di jam acak antara 10.00 dan 21.00. Berhenti begitu ada catatan hari itu.
- Pengingat jatah harian memakai gaya santai dan lucu, dengan angka di baris kedua. Kalimatnya berganti menurut status:

```
Dompetmu masih senyum                 Dompetmu minta istirahat
Sisa jatah Rp52.000                   Lewat jatah Rp15.000 hari ini
BCA Rp40.000 · GoPay Rp12.000         BCA lewat Rp15.000
```

**[Asumsi]** Satu jam acak sebelum 15.30 dan satu sesudahnya, supaya tidak berdekatan. Keduanya mengikuti sakelar notifikasi yang sudah ada. Jam pengingat jatah pilihanmu tidak berubah.

**Kasus tepi:** ganti hari saat aplikasi terbuka, sisa Rp0 atau lewat jatah (tidak tampil), dan jam HP dimundurkan (tidak menambah dua kali).

**Selesai kalau:** semua baris tabel punya test, dan angka di Beranda, Kalender, widget, serta pengingat sama setelah jatah ditambah.

## 6. Pencarian dan saringan

- Satu halaman pencarian, dibuka dari daftar transaksi di Laporan dan dari "Lihat semua" di Beranda.
- Mencari di catatan, kategori, nama dompet, dan nominal.
- Saringan: jenis, dompet, rentang tanggal, dan kategori (boleh beberapa). Semuanya bisa digabung.
- **[Asumsi]** Huruf besar dan kecil dianggap sama. `50000` dan `50.000` menemukan nominal yang sama. Jumlah hasil dan totalnya ditampilkan, dan daftar dimuat bertahap.

**Selesai kalau:** ada test untuk tiap saringan, gabungannya, dan hasil kosong.

## 7. Kunci aplikasi

- PIN khusus Dompet DEN, dengan sidik jari sebagai jalan cepat. Awalnya mati.
- Terkunci lagi 1 menit setelah keluar. Di Pengaturan bisa diganti jadi langsung atau 5 menit.
- Angka di widget dan notifikasi tetap tampil.
- **Lupa PIN** memakai kunci layar HP untuk membuat PIN baru, tanpa menghapus data. Artinya, orang yang tahu kunci HP juga bisa mengganti PIN ini.

**[Asumsi]**
- PIN 6 angka. Yang disimpan hanya hasil acakan satu arah dengan salt, di penyimpanan yang tidak ikut cadangan aplikasi maupun cadangan Google.
- Salah 5 kali memberi jeda 30 detik, lalu makin lama. Jedanya bertahan walau aplikasi dimulai ulang.
- Setelah aplikasi dimulai ulang selalu terkunci. Isinya disembunyikan di layar aplikasi terbaru.
- Sidik jari untuk Android 9 ke atas. Android 7 dan 8 memakai PIN saja, supaya tidak perlu pustaka tambahan.
- Membuka lewat widget atau notifikasi tetap melewati kunci.

**Kasus tepi:** HP tanpa kunci layar tidak bisa memakai Lupa PIN. Aplikasi memberi tahu ini saat PIN dibuat.

**Selesai kalau:** test membuktikan PIN tidak ada di dokumen dan cadangan, serta jeda dan waktu kunci ulang benar.

## 8. Cadangan otomatis

- Harian, dan bisa diganti jadi mingguan atau mati. Menyimpan 7 berkas otomatis terbaru di `Download/Dompet DEN`.
- Enkripsi opsional dengan kata sandi, awalnya mati. Kata sandi yang lupa tidak bisa dipulihkan, dan ini dijelaskan sebelum dinyalakan.

**[Asumsi]**
- Awalnya menyala. Dibuat saat aplikasi dibuka, dan hanya kalau ada perubahan sejak cadangan terakhir.
- Berkas otomatis punya nama berbeda dari cadangan manual. Cadangan manual tidak pernah dihapus aplikasi.
- Di Android 9 ke bawah, cadangan otomatis baru berjalan setelah izin penyimpanan diberikan.
- Kalau enkripsi menyala, cadangan manual ikut dienkripsi. Kuncinya diamankan Android Keystore supaya cadangan otomatis tidak perlu menanyakan kata sandi.
- Berkas terenkripsi memakai `version: 2`, jadi 2.2.0 menolaknya dengan pesan "File backup dari versi aplikasi yang lebih baru." Data di versi lama tidak tersentuh.

**Kasus tepi:** penyimpanan penuh atau berkas gagal ditulis tidak menghapus cadangan lama. Setelah aplikasi dipasang ulang, berkas otomatis lama tidak bisa dihapus aplikasi dan dibiarkan.

**Selesai kalau:** test mencakup pemilihan berkas yang dihapus, enkripsi bolak-balik, kata sandi salah, dan berkas rusak.

## 9. Target tabungan

- Tiap target memilih: **disisihkan di dalam dompet** atau **di dompet terpisah**.
- Tenggat opsional. Kalau diisi, tampil saran setoran per bulan. Saran tidak mengubah jatah.

| Contoh | Saldo BCA | Dasar hitungan N |
|---|---|---|
| Sebelum menabung | Rp1.000.000 | Rp1.000.000 |
| Sisihkan Rp200.000 di dalam BCA | Rp1.000.000 | Rp800.000 |
| Pindahkan Rp200.000 ke dompet tabungan | Rp800.000 | Rp800.000 |

Target Rp6.000.000, terkumpul Rp1.200.000, tenggat 6 bulan: saran Rp800.000 per bulan.

**[Asumsi]**
- Saldo selalu tampil utuh, dengan keterangan jumlah yang disisihkan.
- Untuk dompet terpisah, satu dompet untuk satu target, dan seluruh saldonya dihitung sebagai uang terkumpul.
- Uang yang disisihkan bisa diambil kembali. Belanja yang memakainya boleh, dengan peringatan.
- Status "Habis" memakai saldo dikurangi tabungan. Tagihan tidak memengaruhi status.

**Kasus tepi:** menyisihkan lebih dari saldo ditolak. Tenggat yang sudah lewat menampilkan "Tenggat sudah lewat" tanpa saran. Menghapus dompet memperingatkan bahwa target di dalamnya ikut hilang.

## 10. Perbandingan periode lalu

Selalu membandingkan jumlah hari yang sama. Contoh untuk 26 Desember:

| Periode | Dibandingkan dengan |
|---|---|
| 7 hari: 20–26 Desember | 13–19 Desember |
| Bulan ini: 1–26 Desember | 1–26 November |
| Tahun ini: 1 Januari–26 Desember | Tanggal yang sama tahun lalu |

**[Asumsi]** Tampil di kartu Pengeluaran dan Pemasukan, misalnya "Naik Rp120.000 (15%)". Kalau tanggalnya tidak ada, dipakai hari terakhir bulan itu (31 Maret dibandingkan sampai 28 Februari). Tanpa data pembanding, tampil "Belum ada data pembanding".

## 11. Utang-piutang

- Isian dompet opsional. Kalau kosong, saldo tidak berubah.
- Tidak masuk total Laporan dan tidak memotong jatah.
- Dua cara bayar: bebas kapan saja, atau jadwal cicilan tetap. Dipilih di Pengaturan.
- Jatuh tempo opsional, dengan pengingat sehari sebelum, pada harinya, dan sehari sesudah. Tanggalnya ditandai di Kalender.

| Kejadian, saldo BCA Rp1.000.000 | Saldo BCA | Sisa |
|---|---|---|
| Utang Rp500.000 dari Budi, masuk BCA | Rp1.500.000 | Rp500.000 |
| Bayar sebagian Rp200.000 | Rp1.300.000 | Rp300.000 |
| Utang yang sama, dompet dikosongkan | Rp1.000.000 | Rp500.000 |
| Meminjamkan Rp200.000 ke Sari dari BCA | Rp800.000 | Rp200.000 |
| Sari mengembalikan semuanya | Rp1.000.000 | Rp0 |

**[Asumsi]**
- Pilihan cara bayar berlaku untuk utang baru. Utang yang sudah ada tetap memakai cara saat dibuat.
- Pembayaran tidak bisa melebihi sisa.
- Transaksi utang hanya bisa diubah dari halaman utang, supaya sisanya selalu cocok.
- Menghapus utang menampilkan saldo sesudahnya dan ikut memindahkan transaksinya ke Tempat sampah.
- Kalau dompetnya dihapus, catatan utang tetap ada tanpa dompet.

## 12. Ekspor CSV

- Selalu semua transaksi sejak awal, dari semua dompet.
- Kolom: Tanggal, Jam, Jenis, Dompet, Dompet tujuan, Kategori, Catatan, Nominal, Biaya admin.

**[Asumsi]**
- Pemisah titik koma dan UTF-8 dengan BOM, supaya rapi di Excel berbahasa Indonesia. Nominal ditulis angka polos, misalnya `50000`.
- Biaya admin ditulis di baris transfernya, tidak diulang sebagai baris sendiri.
- Penyesuaian dan utang-piutang ditulis dengan Jenis masing-masing. Isi Tempat sampah tidak ikut.
- Teks yang diawali `=`, `+`, `-`, atau `@` diberi tanda petik supaya Excel tidak menjalankannya sebagai rumus.

## 13. Warna dan logo kartu dompet

- Hanya kartu tiap dompet. Kartu Total saldo tetap hijau.
- Warna: sekitar 12 pilihan siap pakai, ditambah warna bebas. Warna yang terlalu terang digelapkan sampai teks putih punya kontras minimal 4,5:1.
- Logo: ikon bawaan atau gambar dari galeri. Logo bank tidak disertakan.

**[Asumsi]** Dompet yang tidak diatur memakai warna otomatis seperti sekarang. Warna dan ikon bawaan ikut cadangan. Gambar galeri tidak ikut, sama seperti ikon menu, dan kalau berkasnya tidak ada yang tampil ikon bawaan.

---

## Perubahan bentuk data

| Tempat | Field baru |
|---|---|
| Transaksi | `kind`, `debtId` |
| Dompet | `leftoverMode`, `leftover` (riwayat jawaban 8 hari terakhir), `color`, `icon` |
| Tagihan | `walletId` |
| Dokumen | `trash`, `goals`, `debts` |

Bahasa, sakelar tanggal, cara bayar utang, pengaturan kunci, dan pengaturan cadangan disimpan di HP saja, tidak masuk cadangan.

**Dampak kalau dibuka di versi lama**

| Berkas | Dibuka di | Hasil |
|---|---|---|
| Cadangan 2.2.0 | Versi baru | Terbaca penuh. Saldo sama |
| Cadangan versi baru | 2.2.0 | Saldo sama, dan field yang tidak dikenal disimpan utuh. Penyesuaian dan utang ikut terhitung di Laporan dan jatah. Tabungan, tagihan, dan sisa jatah tidak memengaruhi N |
| Cadangan versi baru | Versi web lama | Saldo sama. Tagihan sudah hilang di sana sejak sebelumnya, dan `trash`, `goals`, serta `debts` ikut hilang |
| Cadangan terenkripsi | 2.2.0 | Ditolak dengan pesan, data tidak tersentuh |

`version` cadangan biasa tetap `1`. `docs/DATA_CONTRACT.md` diperbarui di commit yang sama dengan perubahan datanya.

## Urutan pengerjaan

Branch baru `feat/fitur-baru` dari `main` terbaru, satu commit per nomor. Tiap commit berisi test dan `CHANGELOG.md`.

1. Perbaikan rumus sisa hari
2. Dua bahasa dan perapian bahasa Indonesia
3. Tagihan masuk hitungan
4. Hapus salah catat, Tempat sampah, Cocokkan saldo
5. Pilihan tanggal, sisa jatah kemarin, pengingat
6. Pencarian dan saringan
7. Kunci aplikasi
8. Cadangan otomatis
9. Target tabungan
10. Perbandingan periode lalu
11. Utang-piutang
12. Ekspor CSV
13. Warna dan logo kartu dompet

Nomor 2 dan 13 tambahan dari akhir interview. Sisanya mengikuti urutan di permintaan awal.

## Selesai kalau

- Semua test unit lolos, dan build debug serta release berhasil.
- Cadangan 2.2.0 dipulihkan, disimpan ulang, lalu saldo tiap dompet tetap sama (test otomatis).
- Tampilan diperiksa di mode terang dan gelap, landscape, layar 320dp, font 1,3×, dan dua bahasa.
- `CHANGELOG.md`, `README.md`, dan `docs/DATA_CONTRACT.md` sesuai dengan hasil akhir.
- Laporan akhir memisahkan yang sudah diuji dan yang belum, misalnya sidik jari, pengingat acak, dan widget di HP asli.
- Tidak ada merge ke `main`, tag, atau rilis tanpa izin.

## Tidak dikerjakan

- Simulasi sebelum beli.
- Akun, server, atau sinkronisasi.
- Pembersihan otomatis untuk data lama yang tercampur akibat bug 2.0.0. Aplikasi tidak bisa membedakan catatan dompet test dari catatan asli, jadi dibersihkan sendiri lewat fitur nomor 4.
