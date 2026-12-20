2) NAVIGASI HALAMAN: PAGER MENGIKUTI JARI + INTIP HALAMAN SEBELAH
(Menggantikan AnimatedContent di App.kt untuk perpindahan tab; ini juga memperbaiki
slide yang lambat dan mengembalikan efek "halaman ikut tergeser mengikuti jari".)
- Saat drag horizontal, halaman aktif dan halaman tetangga tampil berdampingan dan
  bergeser mengikuti jari 1:1 seperti geser foto di galeri (tetangga sudah
  tercompose sebelum drag mulai, bukan baru muncul setelah lepas).
- Lepas jari: settle dengan spring (damping ~0.85, stiffness medium) berdasarkan
  jarak (> 35% lebar) atau velocity fling. Di halaman pertama/terakhir: rubber-band
  faktor 0.35 lalu kembali.
- Tap menu bawah: animasi programatik <= 200ms, decelerate; slide masuk dan keluar
  bersamaan (parallax: tetangga bergeser penuh, halaman lama -30%).
- Konflik gesture: abaikan 24dp tepi layar (gesture back sistem); dahulukan scroll
  horizontal di dalam konten (Scroll Stack, chip) bila arahnya dominan horizontal;
  vertikal tetap lancar.
- Performa: translasi lewat graphicsLayer, tanpa recompose per frame; hentikan/bekukan
  blur sumber glass selama drag/transisi bila perlu. Target tidak ada frame > 16ms
  (cek JankStats).

3) SCROLL STACK (WalletStack.kt -> ScrollWalletStack)
a) Kartu stack TIDAK BOLEH menimpa BalanceCard hijau "Total Saldo" di posisi scroll
   apa pun (pelan, fling, scroll balik ke atas, setelah rotasi). Z-order: BalanceCard
   di atas stack; garis pin = max(bawah TopBar, bawah BalanceCard yang masih terlihat).
   Perbaiki pengukuran stackK (positionInRoot + scroll sebelum layout settle) supaya
   tidak melompat.
b) Saat kartu baru menumpuk di atas kartu belakang, SISAKAN strip heading kartu
   belakang (+/- 14-16dp, nama dompet terbaca) di ATAS kartu depan. Saat ini
   translationY = dy + peekPx*lvl menggeser kartu belakang ke BAWAH sehingga
   tertutup; ubah jadi ke ATAS (dy - peek*depth), gaya tumpukan Wallet iOS.
   Maksimal 3 lapis terlihat; makin dalam makin kecil (scale -0.04/lapis) dan redup.
c) Tanpa recompose saat scroll (baca state di graphicsLayer). Setelah kartu terakhir
   stack lepas dan konten bawah scroll normal. Hit-test tap mengikuti posisi visual.

4) HEADER: TANGGAL BERTUMPUKAN (App.kt TopBar)
Penyebab: tanggal (tampil saat collapse < 0.5) dan judul compact (alpha = collapse,
padding start 124dp) hidup bersamaan dalam Box overlay; juga tabrakan di layar
sempit/font besar.
- Ganti jadi satu Row: [logo+brand] [slot tengah weight(1f)] [pengaturan]. Slot tengah
  crossfade: tanggal fade-out saat judul compact fade-in, tidak pernah dua-duanya.
- Judul ellipsis 1 baris; bila sempit, sembunyikan teks brand lalu tanggal (bukan menumpuk).
- Uji font scale 1.3x, lebar 320dp, landscape, dan teks sangat panjang.

5) DATE PICKER (hilang, sekarang ketik manual)
- Field tanggal (transaksi, jadwal, dsb.) kembali membuka DATE PICKER kalender grid
  seperti versi web: header bulan + tombol prev/next (swipe bulan), grid 7 kolom
  mulai Senin, hari ini diberi penanda, hari terpilih highlight, tombol "Hari ini",
  "Batal"/"Pilih". Locale id-ID, dukung min/max date.
- Field tidak membuka keyboard; tampilkan tanggal terformat. Gunakan ulang komponen
  grid dari layar Kalender bila ada. Tampil sebagai popup/sheet glass.
- Cari semua tempat yang memakai input tanggal manual dan ganti semuanya.

6) TIME PICKER TIDAK STABIL
Gejala: mengubah jam+menit bersamaan membuat jam snap ke 12; mengubah menit saja pun
jam kembali ke 12.
Dugaan penyebab: state jam di-reset saat menit berubah (state/LazyListState di-key ke
nilai yang berubah, recompose menggeser ulang roda ke initial), atau konversi
24h<->12h salah (12 / 0 / AM-PM).
- Satu sumber kebenaran (hour24, minute) di-hoist; roda memakai rememberLazyListState
  yang di-key HANYA ke pembukaan picker, bukan ke nilai.
- Update state dari posisi settled (snapshotFlow + snap fling), jangan scrollTo ulang
  saat pengguna masih scroll roda lain; koreksi hanya bila nilai eksternal berubah.
- Unit test konversi untuk 00:xx, 12:xx, 23:xx, dan skenario ubah jam+menit
  bersamaan serta menit saja.

7) HYPERGLASS LEBIH TRANSPARAN ~25% + HALAMAN ATUR & TRANSAKSI JADI GLASS
- GlassSurface.kt: satu token (GlassTokens.opacityScale = 0.75f) mengalikan alpha tint
  untuk TopBar, BottomNav (Beranda/Konfirmasi/Kalender/Laporan), dan semua sheet.
  navBg light 0xED -> sekitar 0xB2, dark 0xE8 -> sekitar 0xAE; sheet 0.88 -> ~0.66.
- Sheet Pengaturan ("Atur") dan sheet Transaksi (tambah/edit) memakai glassPanelModifier
  yang sama (blur + tint + border tipis) dengan scrim ringan, isi form tetap terbaca.
- Kontras teks >= 4.5:1 di atas konten apa pun (naikkan saturation/blur sedikit bila
  perlu). Fallback API < 31 (tanpa blur): alpha tidak boleh di bawah 0.85.
  Tidak ada glass bertumpuk di atas glass.

8) ANIMASI SLIDE-UP SHEET TAMBAH TRANSAKSI
- Tombol (FAB) membuka sheet dengan slide up dari bawah, durasi 300ms, easing
  FastOutSlowIn atau spring damping 0.9 (yang terasa paling natural); scrim fade 300ms.
- Tutup: 220ms slide turun + scrim fade. Drag-to-dismiss tetap mengikuti jari.
- Terapkan konsisten ke sheet lain lewat token Motion; reduce-motion = fade singkat.

9) PENGINGAT: JAM KE-4 DST TERJEPIT
- Daftar jam pengingat jangan memakai Row dengan weight yang menyusut. Gunakan
  FlowRow (wrap) dengan chip lebar minimum 96dp atau kolom vertikal yang bisa
  scroll; tombol hapus/tambah tidak boleh terpotong. Uji 1, 3, 4, 6, 10 jam,
  font scale 1.3x, dan landscape.

10) LOGO KUSTOM UNTUK 4 MENU NAVIGASI
- Di Pengaturan tambah section "Ikon navigasi": 4 baris (Beranda, Konfirmasi,
  Kalender, Laporan), tiap baris pratinjau + "Pilih gambar" + "Reset".
- Photo Picker (ActivityResultContracts.PickVisualMedia), crop persegi, downscale
  <= 128px, simpan PNG di filesDir/nav_icons/<view>.png off-main-thread, path di
  AppearancePrefs. Opsi per ikon: "Ikuti warna tema" (monokrom) atau "Warna asli".
- BottomNav dan sidebar landscape memakai sumber ikon yang sama; fallback ke ikon
  bawaan bila file hilang. Badge, contentDescription, hit target 48dp tetap; cache
  bitmap dengan remember. Ikon kustom tidak masuk backup (beri catatan di UI).

11) KRITERIA SELESAI
- ./gradlew test hijau + unit test baru (opacityScale, time picker, offset stack,
  penyimpanan ikon).
- Uji manual: rotasi di tiap tab, font scale 1.3x, dark/light, API 31+ dan < 31,
  reduce-motion, gesture back sistem.
- Ringkas di akhir: file yang diubah dan hal yang tidak bisa diverifikasi di emulator.