// Jalankan dari root repo SETELAH apply-mybca-patch.mjs:  node apply-myBca-catatan-patch.mjs
// Menambah dukungan notifikasi "Catatan Finansial" myBCA. Aman dijalankan ulang.
import fs from "node:fs";

const B = "android/app/src/main/java/com/dompetjatah/app/autocapture/";
const T = "android/app/src/test/java/com/dompetjatah/app/autocapture/ParserFixtureTest.java";

function read(p) {
  if (!fs.existsSync(p)) { console.error("File tidak ditemukan: " + p + " (jalankan dari root repo)"); process.exit(1); }
  return fs.readFileSync(p, "utf8");
}
function sub(p, oldS, newS, marker) {
  let s = read(p);
  const crlf = s.includes("\r\n");
  if (crlf) s = s.replace(/\r\n/g, "\n");
  if (s.includes(marker || newS)) { console.log("lewati (sudah ada): " + p); return; }
  if (!s.includes(oldS)) { console.error("GAGAL, teks lama tidak ditemukan di " + p + ":\n" + oldS.slice(0, 90)); process.exit(1); }
  s = s.replace(oldS, () => newS);
  if (crlf) s = s.replace(/\n/g, "\r\n");
  fs.writeFileSync(p, s, "utf8");
  console.log("ok: " + p);
}

// 1. BcaParser (dipakai bersama oleh BCA mobile dan myBCA)
const bca = B + "parsers/BcaParser.java";
sub(bca,
  "package com.dompetjatah.app.autocapture.parsers;\n",
  "package com.dompetjatah.app.autocapture.parsers;\n\nimport com.dompetjatah.app.autocapture.ParsedTransaction;\nimport com.dompetjatah.app.autocapture.TextRules;\n",
  "import com.dompetjatah.app.autocapture.TextRules;");
sub(bca,
  `+ "transaksi kredit|tarik tunai|transfer dana|biaya transaksi";`,
  `+ "transaksi kredit|tarik tunai|transfer dana|biaya transaksi|"
                + "pengeluaran sebesar|expense of";`,
  "pengeluaran sebesar|expense of");
sub(bca,
`        return "transaksi kredit masuk|dana masuk|setoran|transfer masuk";
    }
`,
`        return "transaksi kredit masuk|dana masuk|setoran|transfer masuk|"
                + "pemasukan sebesar|income of";
    }

    /**
     * Wording of myBCA "Catatan Finansial" digests (weekly/monthly totals, budgets).
     * These carry a rupiah figure but are not a single transaction, so they are rejected.
     * The word list is a conservative guess; extend it when a real digest slips through.
     */
    private static final String[] DIGEST_WORDS = {
            "bulan ini", "minggu ini", "bulan lalu", "minggu lalu",
            "anggaran", "budget", "ringkasan", "rekap",
    };

    @Override
    public ParsedTransaction parse(String title, String text) {
        String combined = TextRules.normalize(title) + " " + TextRules.normalize(text);
        for (String word : DIGEST_WORDS) {
            if (combined.contains(word)) return null;
        }
        return super.parse(title, text);
    }
`,
  "DIGEST_WORDS");

// 2. "di kategori Belanja" bukan nama merchant
sub(B + "TextRules.java",
`        if (Money.normalize(cleaned) != null) {`,
`        String lowered = cleaned.toLowerCase(Locale.ROOT);
        if (lowered.startsWith("kategori ") || lowered.startsWith("category ")) {
            // "di kategori Belanja" names a category, not a merchant.
            return fallback == null ? "" : fallback;
        }
        if (Money.normalize(cleaned) != null) {`,
  `lowered.startsWith("kategori ")`);

// 3. Tes dengan teks asli dari perangkat
let ts = read(T);
if (!ts.includes("myBcaCatatanFinansialExpenseIsCaptured")) {
  const crlf = ts.includes("\r\n");
  if (crlf) ts = ts.replace(/\r\n/g, "\n");
  const idx = ts.lastIndexOf("}");
  const add = `
    // ------------------------------------------------------------------
    // Teks asli dari perangkat: myBCA "Catatan Finansial" dan GoPay top up
    // ------------------------------------------------------------------

    @Test
    public void myBcaCatatanFinansialExpenseIsCaptured() {
        String p = "com.bca.mybca.omni.android";
        assertCaptured(p, "Catatan Finansial", "Pengeluaran sebesar IDR 21,000.00 di kategori Belanja.", 21000L, ParsedTransaction.TYPE_EXPENSE);
        ParsedTransaction parsed = NotificationProcessor.parse(p, "Catatan Finansial",
                "Pengeluaran sebesar IDR 21,000.00 di kategori Belanja.");
        assertEquals("myBCA", parsed.merchant);
    }

    @Test
    public void myBcaCatatanFinansialIncomeIsCaptured() {
        assertCaptured("com.bca.mybca.omni.android", "Catatan Finansial",
                "Pemasukan sebesar IDR 100,000.00 di kategori Gaji.", 100000L, ParsedTransaction.TYPE_INCOME);
    }

    @Test
    public void myBcaDigestIsRejected() {
        assertNull(NotificationProcessor.parse("com.bca.mybca.omni.android", "Catatan Finansial",
                "Pengeluaran sebesar IDR 2,500,000.00 bulan ini di kategori Belanja."));
    }

    @Test
    public void gopayTopUpViaBcaPhoneBankingIsIncome() {
        assertCaptured("com.gojek.gopay", "Top up berhasil",
                "Top up Rp20.000 via BCA Phone banking sudah masuk.", 20000L, ParsedTransaction.TYPE_INCOME);
    }
`;
  ts = ts.slice(0, idx) + add + ts.slice(idx);
  if (crlf) ts = ts.replace(/\n/g, "\r\n");
  fs.writeFileSync(T, ts, "utf8");
  console.log("ok: " + T + " (tes baru)");
}
console.log("\nSelesai. Cek dengan: git diff --stat");
