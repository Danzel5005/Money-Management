// Jalankan dari root repo:  node apply-mybca-patch.mjs
// Aman dijalankan ulang: edit yang sudah diterapkan dilewati.
import fs from "node:fs";
import path from "node:path";

const B = "android/app/src/main/java/com/dompetjatah/app/autocapture/";
const T = "android/app/src/test/java/com/dompetjatah/app/autocapture/ParserFixtureTest.java";

function read(p) {
  if (!fs.existsSync(p)) { console.error("File tidak ditemukan: " + p + " (jalankan dari root repo)"); process.exit(1); }
  return fs.readFileSync(p, "utf8");
}
function write(p, s) { fs.mkdirSync(path.dirname(p), { recursive: true }); fs.writeFileSync(p, s, "utf8"); }

// Mempertahankan gaya baris file (LF/CRLF) agar tidak merusak diff git di Windows.
function sub(p, oldS, newS) {
  let s = read(p);
  const crlf = s.includes("\r\n");
  if (crlf) s = s.replace(/\r\n/g, "\n");
  if (s.includes(newS)) { console.log("lewati (sudah ada): " + p); return; }
  if (!s.includes(oldS)) { console.error("GAGAL, teks lama tidak ditemukan di " + p + ":\n" + oldS.slice(0, 80)); process.exit(1); }
  s = s.replace(oldS, () => newS);
  if (crlf) s = s.replace(/\n/g, "\r\n");
  write(p, s);
  console.log("ok: " + p);
}

// 1. MyBcaParser
const mybca = B + "parsers/MyBcaParser.java";
if (!fs.existsSync(mybca)) {
  write(mybca, String.raw`package com.dompetjatah.app.autocapture.parsers;

/**
 * myBCA. A separate app from BCA mobile with its own package, so it needs its own
 * registry entry. Package listed as verified in docs/AUTO_CAPTURE_TECHNICAL_AUDIT.md.
 * Shares the BCA vocabulary.
 */
public class MyBcaParser extends BcaParser {

    @Override
    public String packageName() {
        return "com.bca.mybca.omni.android";
    }

    @Override
    public String displayName() {
        return "myBCA";
    }
}
`);
  console.log("ok: " + mybca);
}

// 2. Registry
sub(B + "parsers/ParserRegistry.java",
  "        parsers.add(new BcaParser());\n",
  "        parsers.add(new BcaParser());\n        parsers.add(new MyBcaParser());\n");

// 3. DB migration
const db = B + "AutoCaptureDb.java";
sub(db, "DB_VERSION = 1;", "DB_VERSION = 2;");
sub(db,
`        // Version 1 is the first release. Future migrations go here, one step per
        // version, never a destructive drop of pending rows.
`,
`        // One step per version, never a destructive drop of pending rows.
        if (oldVersion < 2) {
            // v2 adds myBCA. Seeding is CONFLICT_IGNORE, so existing rows and the
            // user's enabled choices are untouched; only missing providers are added.
            seedMonitoredApps(db);
        }
`);

// 4. UI provider list
sub("src/auto-capture.js",
  `  { packageName: "com.bca", label: "BCA mobile", initial: "B", tone: "bca" },\n`,
  `  { packageName: "com.bca", label: "BCA mobile", initial: "B", tone: "bca" },\n  { packageName: "com.bca.mybca.omni.android", label: "myBCA", initial: "B", tone: "bca" },\n`);

// 5. TextRules
const tr = B + "TextRules.java";
sub(tr, `"pin kamu", "pin anda", "kode pin",\n`,
        `"pin kamu", "pin anda", "kode pin",\n            "your otp", "otp is", "passcode", "do not share this code",\n`);
sub(tr, `"isi survei", "survei", "penawaran", "special offer", "nikmati",`,
        `"isi survei", "penawaran", "special offer", "discount", "limited time",`);
sub(tr, `"hadiah", "undian", "menang", "selamat kamu", "selamat anda",`,
        `"hadiah", "undian", "kamu menang", "anda menang", "selamat kamu", "selamat anda",`);
sub(tr, `"khusus untukmu", "khusus untuk anda", "upgrade", "cashback hingga",`,
        `"khusus untukmu", "khusus untuk anda", "cashback hingga",`);
sub(tr, `"saldo bertambah", "berhasil ditambahkan",\n`,
`"saldo bertambah", "berhasil ditambahkan",
            // English
            "you received", "money received", "funds received", "payment received",
            "incoming transfer", "transfer received", "has been credited",
            "was credited", "credited to your", "top up successful", "top-up successful",
`);
sub(tr, `"pembayaran ke", "transfer ke", "dikirim ke", "dibayarkan",\n`,
`"pembayaran ke", "transfer ke", "dikirim ke", "dibayarkan", "pembayaran tagihan",
            // English
            "payment successful", "successful payment", "payment of", "payment to",
            "you paid", "paid to", "paid at", "purchase", "transfer successful",
            "successful transfer", "successfully transferred", "you have transferred",
            "you transferred", "you sent", "sent to", "transferred to", "withdrawal",
            "debited", "debit card", "card transaction", "admin fee", "transfer fee",
            "qr payment",
`);
sub(tr, String.raw`"(?i)\\b(?:di|ke|dari|kepada)\\s+`, String.raw`"(?i)\\b(?:di|ke|dari|kepada|at|to|from)\\s+`);
sub(tr, `sebesar|senilai|sejumlah|tanggal|pada|dengan|berhasil|ref))"`,
        `sebesar|senilai|sejumlah|tanggal|pada|dengan|berhasil|ref|was|has|on|via|successful))"`);

// 6. Tes
sub(T, "assertEquals(8, ParserRegistry.providers().size());",
  `assertEquals(9, ParserRegistry.providers().size());\n        assertTrue(ParserRegistry.isSupported("com.bca.mybca.omni.android"));`);
let ts = read(T);
if (!ts.includes("myBcaIndonesianIsCaptured")) {
  const crlf = ts.includes("\r\n");
  if (crlf) ts = ts.replace(/\r\n/g, "\n");
  const idx = ts.lastIndexOf("}");
  const add = String.raw`
    // ------------------------------------------------------------------
    // myBCA / Livin: Indonesian and English wording
    // ------------------------------------------------------------------

    private static void assertCaptured(String pkg, String title, String text, long amount, String type) {
        ParsedTransaction parsed = NotificationProcessor.parse(pkg, title, text);
        assertNotNull(title + " | " + text, parsed);
        assertEquals(amount, parsed.amount);
        assertEquals(type, parsed.type);
    }

    @Test
    public void myBcaIndonesianIsCaptured() {
        String p = "com.bca.mybca.omni.android";
        assertCaptured(p, "Transaksi Debit", "Transaksi debit Rp 50.000 di INDOMARET berhasil.", 50000L, ParsedTransaction.TYPE_EXPENSE);
        assertCaptured(p, "Dana Masuk", "Dana masuk Rp 250.000 dari ANI WIJAYA.", 250000L, ParsedTransaction.TYPE_INCOME);
    }

    @Test
    public void myBcaEnglishIsCaptured() {
        String p = "com.bca.mybca.omni.android";
        assertCaptured(p, "Transfer Successful", "You have successfully transferred IDR 100,000.00 to BUDI SANTOSO.", 100000L, ParsedTransaction.TYPE_EXPENSE);
        assertCaptured(p, "Incoming Transfer", "You received IDR 250,000.00 from ANI WIJAYA.", 250000L, ParsedTransaction.TYPE_INCOME);
        assertCaptured(p, "Debit Transaction", "Your debit card was used for IDR 50,000.00 at INDOMARET.", 50000L, ParsedTransaction.TYPE_EXPENSE);
    }

    @Test
    public void livinEnglishIsCaptured() {
        String p = "id.bmri.livin";
        assertCaptured(p, "Transfer Successful", "You have transferred Rp100,000 to Budi Santoso.", 100000L, ParsedTransaction.TYPE_EXPENSE);
        assertCaptured(p, "Payment Successful", "Your payment of Rp25,000 to Warung Kopi was successful.", 25000L, ParsedTransaction.TYPE_EXPENSE);
        assertCaptured(p, "Money Received", "You received Rp250,000 from Ani.", 250000L, ParsedTransaction.TYPE_INCOME);
    }

    @Test
    public void transactionWithHarmlessMarketingWordIsNotDropped() {
        assertCaptured("id.bmri.livin", "Pembayaran", "Pembayaran tagihan listrik Rp215.000 berhasil. Nikmati kemudahan bayar tagihan.", 215000L, ParsedTransaction.TYPE_EXPENSE);
    }

    @Test
    public void englishOtpAndPromoStayRejected() {
        assertNull(NotificationProcessor.parse("id.bmri.livin", "Livin'", "Your OTP is 482913. Do not share this code."));
        assertNull(NotificationProcessor.parse("com.bca.mybca.omni.android", "myBCA", "Limited time discount up to IDR 50,000 for you!"));
    }
`;
  ts = ts.slice(0, idx) + add + ts.slice(idx);
  if (crlf) ts = ts.replace(/\n/g, "\r\n");
  write(T, ts);
  console.log("ok: " + T + " (tes baru)");
}
console.log("\nSelesai. Cek dengan: git diff --stat");
