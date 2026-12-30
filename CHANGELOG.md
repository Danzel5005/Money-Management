# Changelog

Catatan perubahan aplikasi Android (Kotlin) di folder `android-kotlin`.

## 2.5.0-beta.3 (31 Desember 2026)

Versi percobaan. Berisi semua yang ada di 2.5.0-beta.2.

### Baru

- **Total tagihan dan cicilan** di Kalender, untuk bulan yang sedang kamu lihat. Yang sudah lunas ikut
  dihitung, piutang tidak. Barisnya tidak tampil kalau bulan itu tidak punya tagihan.
- **Tahun ini** di pilihan rentang **Ekspor laporan**, dari 1 Januari sampai hari ini.

### Berubah

- Dialog pendek, seperti konfirmasi dan menu tombol **+**, tampil sedikit lebih rendah supaya
  tombolnya lebih dekat ke jempol.

## 2.5.0-beta.2 (30 Desember 2026)

Versi percobaan. Berisi semua yang ada di 2.5.0-beta.1, ditambah perbaikan Kalender.

### Berubah

- Geser kalender ke kiri atau kanan, dan bulannya ikut bergerak bersama jarimu seperti saat berpindah
  halaman. Sebelumnya bulannya hanya memudar setelah jari dilepas. Berlaku juga saat memilih tanggal.
- Keterangan di bawah kalender memakai lambang yang sama dengan tanggalnya: **!** hampir habis,
  **↗** keluar jatah, dan **◀** habis, tanpa bulatan warna di sampingnya.

### Diperbaiki

- Di layar kecil dengan teks besar, lambang status di tanggal tidak lagi hilang, dan tombol bulan
  berikutnya tidak menyempit.

## 2.5.0-beta.1 (30 Desember 2026)

Versi percobaan. Ditawarkan otomatis ke HP yang menyalakan **Ikut versi beta** di
**Pengaturan > Pembaruan dan bantuan**.

### Baru

- **Halaman dompet.** Ketuk kartu dompet di Beranda untuk membukanya. Di sana ada saldo dan sisa
  jatah hari ini, tombol **Catat**, **Transfer**, **Cocokkan saldo**, dan **Ubah dompet**, tabungan
  dan tagihan dompet itu, serta riwayatnya. Riwayat bisa disaring: semua, pengeluaran, pemasukan,
  atau transfer.
- Dari halaman dompet, tombol **+** dan **Catat** langsung memilih dompet itu, dan **Transfer**
  memakainya sebagai dompet asal.

### Berubah

- Mengetuk kartu dompet sekarang membuka halaman dompet, bukan Laporan. Laporannya ada di tautan
  **Lihat laporan** pada halaman itu.
- Kartu dompet membesar menjadi bagian atas halamannya, lalu mengecil kembali saat ditutup.
- Saldo bergulir ke angka baru setelah kamu mencatat, dan hanya angka yang berubah yang bergerak.
- Tombol simpan berubah menjadi centang dan tulisan **Tercatat**, menggantikan pesan di bawah layar.
- Baris di daftar bergeser ke tempat barunya saat ada yang dihapus, ditambah, atau disaring.
- Sakelar, pilihan, dan tombol sedikit memantul saat disentuh.
- Kalau animasi dimatikan di pengaturan HP, gerakan ini juga ikut mati.

### Diperbaiki

- Logo dompet yang dipilih dari galeri sekarang tampil di kartu dompet di Beranda.

## 2.4.0 (30 Desember 2026)

### Baru

- **Barang terbanyak** di Laporan. Aplikasi membaca barang dari catatan pengeluaran, misalnya
  "kopi 18rb, roti 12rb" atau "2 kopi, telur 1kg", termasuk catatan lama. Buka **Lihat semua
  barang** untuk melihat total, berapa kali dibeli, dan kapan terakhir dibeli.
- Saat menulis catatan, nama barang yang pernah dicatat muncul sebagai saran. Barang yang terbaca
  tampil di bawah catatan. Ketuk yang bukan barang untuk mencoretnya, dan aplikasi mengingatnya.
- Nama yang berbeda untuk barang yang sama bisa digabung, misalnya "telur" dan "telur ayam".
- Barang tanpa harga tetap dihitung berapa kali dibeli, tetapi tidak masuk total belanja.
- **Ikut versi beta** di **Pengaturan > Pembaruan dan bantuan**, untuk mencoba fitur baru lebih
  dulu. Mati sampai kamu menyalakannya. Kalau dimatikan lagi, versi beta tetap terpasang sampai
  versi stabil berikutnya terbit.

### Berubah

- Persen di kartu **Total saldo** hanya menghitung uang bulan ini: saldo di awal bulan ditambah
  pemasukan sejak itu. Sebelumnya semua pengeluaran sejak awal ikut dihitung, jadi persennya terus
  mengecil. Persennya kembali ke 100% tiap tanggal 1. Tanggalnya bisa diganti di
  **Pengaturan > Dompet**, dan **Mulai ulang sekarang** mengembalikannya ke 100% kapan saja.
- Dialog pendek, seperti konfirmasi, menu tombol +, dan **Cocokkan saldo**, tampil di tengah layar.
  Formulir panjang dan daftar tetap dari bawah.
- Catatan transaksi bisa sampai 160 huruf, sebelumnya 80.
- **Sisa jatah kemarin** tidak tampil kalau saldo dompet tidak cukup untuk jatah hari ini
  ditambah sisa itu. Begitu saldonya cukup, tawarannya muncul lagi.

### Diperbaiki

- Di layar kecil dengan teks besar, nama hari di kalender tidak lagi bertumpuk, tulisan tombol dialog
  tidak terpenggal di tengah kata, dan tahun di kolom tanggal tidak terpotong.

## 2.3.2 (27 Desember 2026)

### Baru

- **Profil**. Pisahkan catatan, misalnya uang pribadi dan uang usaha. Tiap profil punya dompet,
  pengaturan, dan PIN sendiri. Buat di **Pengaturan > Profil**, sampai delapan profil. Catatanmu
  yang sekarang ada di profil pertama dan tidak berubah.
- Pengingat semua profil tetap muncul, dengan nama profilnya. Auto-catat dan widget mengikuti
  profil yang terakhir dibuka.
- Transaksi di Konfirmasi bisa dicatat ke dompet profil lain. Ketuk **Ubah**, lalu pilih
  profilnya. Kalau profil itu terkunci PIN, transaksinya dipindahkan ke Konfirmasi di sana.
- Auto-catat membaca email transaksi Livin' by Mandiri dari notifikasi Gmail. Nyalakan di
  **Pengaturan > Pencatatan > Kelola notifikasi dipantau**. Kalau nominalnya tidak tertulis di
  notifikasi, kamu mengisinya di Konfirmasi.

### Berubah

- **Atur** sekarang bernama **Pengaturan**, dan isinya dibagi per kategori. Di layar lebar,
  daftar kategori dan isinya tampil berdampingan.

## 2.3.1 (26 Desember 2026)

### Diperbaiki

- Jam pengingat tidak lagi bertuliskan "WIB". Pengingat mengikuti jam HP, jadi tulisan itu
  salah untuk pengguna di WITA dan WIT.
- **Ambil kembali** di Target tabungan sekarang redup selama nominalnya kosong. Sebelumnya
  tombol itu bisa ditekan tetapi tidak terjadi apa-apa.
- Keterangan **Cadangan** di Atur menyebut semua isinya: dompet, transaksi, kategori, tagihan,
  target tabungan, utang-piutang, dan tempat sampah. Isi berkasnya tidak berubah.
- Pembaca layar menyebut nama tiap warna kartu, menyebut transaksi yang akan dipulihkan atau
  dihapus, dan mengenali saringan kategori sebagai pilihan ganda.
- Penanda fokus untuk keyboard terlihat utuh di tombol PIN, menu samping, dan Kalender.
- Tombol angka di layar PIN bisa dicapai dengan Tab. Sebelumnya fokus keyboard tertinggal di
  layar di belakangnya.

### Berubah

- Kalender memberi tanda selain warna: **!** untuk Hampir habis, **↗** untuk Keluar jatah, dan
  **◀** untuk Habis. Kotak tanggalnya juga lebih lebar, jadi lebih mudah diketuk.
- Garis tepi kolom isian dan tombol lebih jelas. Teks merah dan kuning lebih mudah dibaca di
  atas efek kaca.
- Urutan **Atur** disusun ulang. Dompet, pencatatan, dan pengingat sekarang paling atas.
- Istilah disamakan: "HP", "Keluar jatah", dan jam seperti 06.00 di semua tempat.

## 2.3.0 (26 Desember 2026)

### Baru

- Bahasa Inggris. Pilih di **Atur > Tampilan > Bahasa**. Pengingat, widget, dan PDF ikut
  berganti. Bawaannya tetap Indonesia, dan catatanmu tidak berubah.
- Menghapus transaksi sekarang punya dua pilihan: **kembalikan saldo** atau **saldo tetap**.
  "Saldo tetap" meninggalkan baris Penyesuaian saldo yang tidak masuk Laporan. Berguna
  untuk membuang catatan koreksi yang membuat pengeluaranmu terlihat terlalu besar.
- **Tempat sampah** di Atur. Transaksi yang dihapus bisa dibatalkan langsung, atau
  dipulihkan sampai 30 hari.
- **Cocokkan saldo** di Ubah dompet, untuk menyamakan saldo aplikasi dengan saldo
  sebenarnya tanpa menambah pengeluaran.
- Pilih tanggal saat mencatat pengeluaran dan pemasukan. Bisa dimatikan di Atur.
- **Sisa jatah kemarin** di kartu dompet. Pilih disimpan, atau ditambah ke jatah hari ini.
  Tiap dompet bisa diatur: tanya, tampilkan saja, atau mati.
- Pengingat **"Udah catat belum?"** paling banyak dua kali sehari, dan berhenti begitu ada
  catatan hari itu.
- **Cari dan saring transaksi** di Laporan dan di "Lihat semua". Cari dari catatan,
  kategori, dompet, atau nominal, lalu saring menurut jenis, dompet, tanggal, dan kategori.
- **Kunci aplikasi** dengan PIN 6 angka dan sidik jari (Android 9 ke atas). Awalnya mati.
  Lupa PIN bisa dibuat ulang lewat kunci layar HP, tanpa menghapus data. Di Android 12 ke
  bawah, tangkapan layar tidak bisa dibuat selama kunci menyala.
- **Cadangan otomatis** harian atau mingguan di `Download/Dompet DEN`. Tujuh berkas
  terbaru disimpan. Cadangan yang kamu buat sendiri tidak pernah dihapus aplikasi.
- Cadangan bisa **dikunci dengan kata sandi**. Kata sandi yang lupa tidak bisa dipulihkan,
  dan berkasnya tidak bisa dibuka di versi 2.2.0.
- **Target tabungan** lewat tombol +. Uangnya bisa disisihkan di dalam dompet atau di
  dompet terpisah. Yang disisihkan tidak ikut dihitung di perkiraan sisa hari. Kalau ada
  tenggat, aplikasi menyarankan setoran per bulan.
- Laporan **membandingkan dengan periode sebelumnya** untuk jumlah hari yang sama, misalnya
  1–26 Desember dengan 1–26 November.
- **Utang-piutang** lewat tombol +. Bisa dibayar bebas atau dicicil tetap (pilih di Atur),
  dengan atau tanpa dompet. Tidak masuk Laporan dan tidak memotong jatah. Jatuh temponya
  tampil di Kalender dan diingatkan.
- **Ekspor CSV** di Laporan: semua transaksi dalam satu berkas untuk Excel atau Google Sheets.
- **Warna dan logo kartu dompet** saat menambah atau mengubah dompet: 12 warna, warna bebas,
  12 logo, atau gambar dari galeri.

### Berubah

- Pengingat jatah harian punya kalimat baru yang lebih santai, dengan angkanya di bawah.
- Tagihan punya isian **Dibayar dari**. Kalau diisi, tagihan bulan ini yang belum lunas
  ikut dihitung di "Cukup N hari". Boleh dikosongkan.
- Membayar tagihan lewat tombol **Bayar** tidak lagi memotong jatah hari itu. Saldo dan
  Laporan tetap berubah.
- Teks Indonesia dirapikan supaya tidak bercampur: "Backup" jadi "Cadangan", "Edit" jadi
  "Ubah", "Default" jadi "Bawaan", "Reset" jadi "Atur ulang". Berkas cadangan lama tetap
  bisa dipulihkan.

### Diperbaiki

- Tombol **Urungkan** setelah mengubah transfer lama tidak lagi menghapus transfer itu.
- "Cukup N hari lagi" tidak lagi turun sehari kalau belanjamu masih sesuai jatah. Yang
  disisihkan sekarang hanya sisa jatah hari ini, bukan jatah penuh.
- Titik tagihan di Kalender tidak lagi menimpa angka tanggal di layar sempit dengan teks besar.

## 2.2.0 (24 Desember 2026)

Versi ini perlu diunduh dan dipasang manual sekali lagi, karena 2.1.0 belum bisa
memperbarui diri. Pasang langsung di atas versi lama, jangan hapus aplikasinya dulu.

### Baru

- Aplikasi memeriksa versi baru di GitHub saat dibuka, lalu mengunduhnya di latar
  belakang. Kartu di Beranda muncul saat pembaruan siap dipasang.
- Atur > Pembaruan aplikasi menampilkan versi, status, progres unduhan, dan tombol
  **Cek pembaruan**. Pesannya membedakan internet yang terputus, GitHub yang bermasalah,
  dan rilis yang belum menyediakan pembaruan otomatis.
- Tagihan dan cicilan di halaman Kalender: sekali bayar atau tiap bulan, dengan jumlah
  cicilan bila ada batasnya. Titik di kalender menandai jatuh tempo, dan berubah jadi
  lingkaran kosong setelah lunas.
- Saat membayar, pengeluarannya bisa langsung dicatat ke dompet pilihanmu, atau
  tagihannya cukup ditandai lunas.
- Pengingat tagihan datang sehari sebelum, pada harinya, dan sehari sesudah jatuh tempo,
  sekitar jam 09.00. Tagihan ikut tersimpan di file backup.
- Atur > Notifikasi dipantau menampilkan status Terhubung, Terputus, atau Izin belum
  diberikan, dan tombol **Hubungkan ulang**.
- **Aktivitas terakhir** di halaman yang sama menjelaskan kenapa sebuah notifikasi
  dicatat atau dilewati. Isi notifikasinya tidak disimpan.
- Notifikasi yang masuk saat pembaca terputus ikut dibaca begitu tersambung lagi, selama
  belum lewat 24 jam dan masih ada di panel notifikasi.

### Diubah

- Aplikasi sekarang meminta izin internet. Izin ini hanya dipakai untuk memeriksa dan
  mengunduh pembaruan dari GitHub. Catatan keuanganmu tidak dikirim.
- Saat memasang pembaruan pertama kali, Android meminta izin "Instal aplikasi tidak
  dikenal" untuk Dompet DEN.

### Diperbaiki

- Transaksi dengan nominal dan teks yang sama di hari berbeda tidak lagi hilang.
- Pembayaran yang juga menyebut cashback, voucher, atau kode transaksi tidak lagi ditolak.
- Biaya admin, saldo akhir, dan cashback tidak lagi mengganggu pembacaan nominal.
- "Pembayaran ke Toko Maju telah diterima" dicatat sebagai pengeluaran, bukan pemasukan.

## 2.1.0 (24 Desember 2026)

Aplikasi berganti nama dari Dompet Jatah menjadi **Dompet DEN**. Data lama tetap
terbaca karena ID aplikasi (`com.dompetjatah.app`) dan lokasi penyimpanannya sama.
Pasang versi ini langsung di atas versi lama, jangan hapus aplikasinya dulu.
Backup dari versi sebelumnya tetap bisa dipulihkan.

### Baru

- Kartu dompet di Beranda digeser ke samping, menggantikan tumpukan kartu. Total
  saldo tetap di atas. Ketuk kartu untuk membuka Laporan dompet itu.
- Menghapus dompet juga menghapus saldo dan catatannya. Sebelum itu muncul
  peringatan berisi apa saja yang hilang, dan nama dompet harus diketik. Dompet
  terakhir juga bisa dihapus.
- Transfer dengan dompet yang sudah dihapus tetap tersimpan dengan nama "Dompet
  dihapus", supaya saldo dompet lainnya tidak berubah.
- Atur > Laporkan bug membuka issue GitHub yang sudah terisi. Data keuangan tidak
  ikut terkirim.
- Backup dan laporan PDF langsung tersimpan di folder Download/Dompet DEN dan bisa
  dibuka dari File Manager. Menu bagikan tidak dipakai lagi.
- Splash screen baru dengan logo dan nama Dompet DEN.
- Widget dompet untuk layar utama.
- Pilihan efek kaca: Liquid Glass, Hyperglass, atau mati.

### Diubah

- Formulir dompet langsung tertutup setelah dompet berhasil ditambah atau diedit.
- Tampilan semua halaman dan modal dirapikan: judul, jarak, status, dan pesan
  kosong. Teks abu-abu lebih gelap supaya mudah dibaca.
- Catatan transaksi yang panjang tampil sampai tiga baris.
- Nama berkas backup sekarang diawali `dompet-den`.

### Diperbaiki

- Menggulir daftar pilihan (dropdown) tidak lagi ikut menggulir halaman atau modal
  di belakangnya.
- Mengedit transfer membuka formulir transfer. Sebelumnya yang terbuka formulir
  pengeluaran.
- Ikon jam dan baterai terbaca di mode gelap saat tema berganti.
- Tanggal di halaman Konfirmasi tampil lengkap, bukan sebagai kode seperti
  `2026-12-22`.

## 2.0.0

- Aplikasi Android ditulis ulang dengan Kotlin dan Jetpack Compose. Data dari versi
  sebelumnya dipindahkan otomatis.
