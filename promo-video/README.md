# Video promo Dompet DEN

Video vertikal 1080x1920, 20 detik, dibuat dengan [Remotion](https://www.remotion.dev).

```bash
npm install
npm run dev                                 # pratinjau di browser
npx remotion render Promo out/promo.mp4     # hasil akhir
python3 make-audio.py                       # buat ulang suara (perlu numpy)
```

Teks dan warna ada di `src/`, satu berkas tiap adegan. Semua angka adalah data contoh.
