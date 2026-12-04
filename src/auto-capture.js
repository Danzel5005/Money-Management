import { formatRupiah } from "./budget.js";

/**
 * Pure helpers for the Auto-catat inbox.
 *
 * Kept free of DOM and Capacitor so they can be unit tested with `node --test`,
 * matching how budget.js and views.js are already tested.
 */

export const AUTO_CAPTURE_PROVIDERS = [
  { packageName: "com.gojek.gopay", label: "GoPay", initial: "G", tone: "gopay" },
  { packageName: "ovo.id", label: "OVO", initial: "O", tone: "ovo" },
  { packageName: "id.dana", label: "DANA", initial: "D", tone: "dana" },
  { packageName: "com.shopeepay.id", label: "ShopeePay", initial: "S", tone: "shopeepay" },
  { packageName: "com.bca", label: "BCA mobile", initial: "B", tone: "bca" },
  { packageName: "com.bca.mybca.omni.android", label: "myBCA", initial: "B", tone: "bca" },
  { packageName: "id.bmri.livin", label: "Livin' by Mandiri", initial: "L", tone: "livin" },
  { packageName: "id.co.bri.brimo", label: "BRImo", initial: "R", tone: "brimo" },
  { packageName: "com.jago.digitalBanking", label: "Jago", initial: "J", tone: "jago" },
];

export function providerFor(packageName) {
  return AUTO_CAPTURE_PROVIDERS.find((item) => item.packageName === packageName) || {
    packageName,
    label: "Aplikasi",
    initial: "?",
    tone: "lain",
  };
}

/** Formats an epoch-millisecond timestamp as a local `YYYY-MM-DD` key. */
export function dayKey(timestamp) {
  const date = new Date(timestamp);
  const month = String(date.getMonth() + 1).padStart(2, "0");
  const day = String(date.getDate()).padStart(2, "0");
  return `${date.getFullYear()}-${month}-${day}`;
}

/**
 * Groups pending rows into Hari ini / Kemarin / dated sections, newest first.
 * `now` is injectable so tests do not depend on the clock.
 */
export function groupByDay(transactions, now = new Date()) {
  const today = dayKey(now.getTime());
  const yesterday = dayKey(now.getTime() - 24 * 60 * 60 * 1000);
  const buckets = new Map();

  for (const item of transactions) {
    const key = dayKey(item.postedAt);
    if (!buckets.has(key)) buckets.set(key, []);
    buckets.get(key).push(item);
  }

  const order = [...buckets.keys()].sort((a, b) => (a < b ? 1 : -1));
  return order.map((key) => ({
    key,
    label: key === today ? "Hari ini" : key === yesterday ? "Kemarin" : key,
    items: buckets.get(key).sort((a, b) => b.postedAt - a.postedAt),
  }));
}

/**
 * Incoming and outgoing totals for the header.
 * Possible duplicates are counted, because the user still has to decide.
 */
export function totals(transactions) {
  let incoming = 0;
  let outgoing = 0;
  for (const item of transactions) {
    if (item.type === "income") incoming += item.amount;
    else outgoing += item.amount;
  }
  return { incoming, outgoing, count: transactions.length };
}

/**
 * Rows the "Terima semua" action may include.
 *
 * Suspected duplicates and low-confidence captures are deliberately excluded:
 * accepting them in bulk would risk recording the same purchase twice. They stay
 * for individual review.
 */
export function eligibleForBulkAccept(transactions, minimumConfidence = 60) {
  return transactions.filter((item) => !item.possibleDuplicate && item.confidence >= minimumConfidence);
}

/** Rows held back from bulk accept, with the reason shown in the UI. */
export function heldBackFromBulk(transactions, minimumConfidence = 60) {
  return transactions.filter((item) => item.possibleDuplicate || item.confidence < minimumConfidence);
}

/** Short amount label matching the app's existing rupiah formatting. */
export function signedAmount(transaction) {
  const sign = transaction.type === "income" ? "+" : "-";
  return `${sign}${formatRupiah(transaction.amount)}`;
}

/**
 * Converts a pending capture into the exact shape the existing transaction form
 * validates, so acceptance reuses the current validation path instead of a
 * parallel one.
 *
 * @param {object} transaction pending row from native
 * @param {object} options walletId, category, now
 */
export function toExpenseEntry(transaction, { walletId, category, now = new Date() }) {
  const recordedAt = now;
  const date = dayKey(recordedAt.getTime());
  const time = transaction.postedAt
    ? new Date(transaction.postedAt).toTimeString().slice(0, 5)
    : recordedAt.toTimeString().slice(0, 5);
  return {
    id: null, // assigned by the caller via crypto.randomUUID()
    type: transaction.type,
    walletId,
    amount: transaction.amount,
    category,
    note: (transaction.merchant || "").trim(),
    date,
    time,
    timestamp: `${date}T${time}:00`,
  };
}

/** Confidence label used by the card chip. */
export function confidenceLabel(confidence) {
  if (confidence >= 80) return "Yakin";
  if (confidence >= 60) return "Cukup yakin";
  return "Perlu dicek";
}
