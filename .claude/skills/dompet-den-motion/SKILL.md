---
name: dompet-den-motion
description: Aturan gerakan UI Dompet DEN (Kotlin, Jetpack Compose). Pakai saat menambah, mengubah, atau memeriksa animasi, transisi, angka bergulir, tombol simpan, daftar, sheet, atau halaman dompet di repo Money-Management.
---

# Gerakan Dompet DEN

Sebut nama gerakannya, jangan "kasih animasi". Setiap gerakan harus menjawab satu pertanyaan
pengguna: dari mana ini datang, apa yang berubah, atau apakah sudah tersimpan. Kalau tidak
menjawab apa pun, jangan ditambahkan.

Rasa yang dipilih: hidup, dengan pantulan kecil. Datanya uang dan aplikasinya dipakai tiap hari,
jadi gerakan tidak boleh menahan ketukan berikutnya atau menampilkan nominal yang salah.

Kode ada di `android-kotlin/app/src/main/java/com/dompetjatah/app/ui/`.

## Pilih gerakan

| Yang terjadi | Gerakan | Nilai |
| --- | --- | --- |
| Kartu dompet ditekan, halaman dompet terbuka | Shared element | spring tanpa pantulan, sekitar 350 ms |
| Switch, segmented control, tombol dilepas | Spring | damping 0,7, stiffness 400 |
| Simpan berhasil | Morph | total paling lama 650 ms |
| Daftar pertama kali tampil | Stagger | jeda 40 ms, paling banyak 8 baris |
| Baris masuk, hilang, atau pindah karena data berubah | Layout animation | geser 280 ms, hilang 150 ms |
| Saldo atau sisa jatah berubah | Rolling numbers | 350 ms, tanpa pantulan |
| Sheet, menu, toast ditutup | Exit animation | selalu lebih cepat dari masuknya |
| Animasi HP dimatikan | Reduced motion | fade 100 ms atau langsung |

## Aturan umum

1. Semua durasi, easing, dan spring berasal dari `theme/Motion.kt`. Jangan menulis angka di layar.
   Token lama dikunci `MotionTest`. Tambah token baru beserta tesnya, jangan ubah yang lama.
2. Baca `LocalReduceMotion.current` di setiap gerakan baru. Kalau aktif, tidak ada geser, skala,
   gulir digit, atau jeda berurutan.
3. Animasikan lewat `graphicsLayer` atau fase layout. Jangan membuat halaman recompose tiap frame.
4. Gerakan bisa dipotong. Ketukan, Kembali, dan geser tetap bekerja saat animasi berjalan.
5. Data disimpan dulu, baru animasi. Gerakan tidak pernah menunda penulisan ke disk.
6. Jangan membuat loading palsu. Datanya lokal, jadi tidak ada yang ditunggu.
7. Satu perubahan, satu gerakan utama. Jangan menumpuk stagger, rolling, dan morph bersamaan.

## Resep

### Shared element
- `SharedTransitionLayout` membungkus pager dan halaman dompet, di bawah `TopBar` dan `BottomNav`.
- Pakai `sharedBounds` karena isi kartu dan kepala halaman berbeda. Kuncinya `wallet-<id>`.
- Hanya kartu di tengah slider yang didaftarkan. Tetangganya memakai skala dan alpha sendiri.
- Tidak bekerja lewat `Dialog` atau `ModalBottomSheet`, jadi tujuannya halaman biasa.
- Bentuk sudut tidak ikut berubah sendiri. Atur klip overlay-nya.

### Spring
- Pantulan hanya untuk benda kecil: thumb, pilihan, tombol.
- Thumb tidak boleh keluar dari relnya. Batasi nilainya atau klip.
- Sheet, halaman, bar progres, dan angka tidak memantul. Sheet yang memantul membuka celah di
  tepi bawah, dan bar yang memantul menunjukkan persen yang salah.

### Morph
- Urutan: "Simpan" menyusut jadi lingkaran berisi ✓, lalu melebar jadi "Tercatat", lalu sheet tutup.
- Hanya setelah penyimpanan berhasil. Kalau gagal, tombol tetap dan `FormError` tampil.
- Kunci tombol sejak ketukan pertama supaya tidak tercatat dua kali.
- Kembali, tarik ke bawah, atau ketuk luar langsung menutup sheet.
- Umumkan hasilnya ke TalkBack lewat live region.

### Stagger
- Hanya saat daftar pertama kali tampil. Tidak saat menggulir, menyaring, memuat lagi, atau
  pindah tab, karena semua tab sudah dibuat sejak awal.
- Baris kesembilan dan seterusnya muncul bersama baris kedelapan.

### Layout animation
- `key(entry.id)` di setiap baris, tidak pernah memakai indeks.
- Daftar di aplikasi ini berupa `Column` di dalam `verticalScroll`. `animateItem` hanya ada di
  `LazyColumn`, dan `LazyColumn` di dalam `verticalScroll` membuat aplikasi crash.
- Di atas 60 baris, ganti dengan crossfade.

### Rolling numbers
- Digit dicocokkan dari kanan, supaya 99.000 ke 100.000 tidak mengacak semua digit.
- Naik bergulir ke atas, turun ke bawah. Titik ribuan dan "Rp" tidak bergulir.
- Pakai angka sama lebar (`tnum`). Nilai pertama tampil langsung tanpa bergulir.
- TalkBack membaca satu nominal utuh, bukan digit satu per satu.
- Kalau tidak muat, pakai teks biasa dengan elipsis.
- Jangan dipakai di kolom ketik, baris daftar, PDF, CSV, atau widget.

### Exit animation
- Keluar sekitar 60 sampai 75 persen dari waktu masuk. Sheet sekarang 300 dan 220 ms.

## Periksa sebelum selesai

- [ ] Tidak ada durasi atau spring di luar `Motion.kt`
- [ ] Skala animasi HP 0: semua layar tetap bisa dipakai
- [ ] Ketuk dua kali cepat, Kembali di tengah animasi, dan putar layar tidak merusak apa pun
- [ ] Layar 320 dp, teks terbesar, landscape, mode terang dan gelap
- [ ] Nominal akhir di layar sama dengan data
- [ ] `testDebugUnitTest` lulus
