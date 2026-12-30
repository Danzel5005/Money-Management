# Data contract

What is stored, where, in which shape, and what happens to it on update.

The native build writes the **same JSON document** the Capacitor build wrote, so
the two apps and their backups stay interchangeable. Nothing is renamed, no
field is silently dropped, and every migration rule from the reference is applied
unchanged.

## Where data lives

| Data | Capacitor build | Kotlin build | Notes |
|---|---|---|---|
| Main document | WebView localStorage `dompet-jatah-v1`, origin `https://localhost` | `filesDir/state/state.json` | Same JSON shape. |
| Raw copy of the old document | - | `filesDir/migration/legacy-state.json` | Written before parsing; never deleted. |
| Migration flag | - | `filesDir/state/migrated.flag` | Set only after a verified import. |
| Theme | localStorage `dompet-jatah-theme` | SharedPreferences `dompet-jatah-appearance` → `theme` | Seeded once from the old value. |
| Text size | localStorage `dompet-jatah-font` | SharedPreferences `dompet-jatah-appearance` → `font` | Seeded once from the old value. |
| Auto-capture queue | SQLite `auto_capture.db` v2 | **unchanged** | Reused through the original Java classes; no schema change. |
| Auto-capture settings | SharedPreferences `auto_capture_prefs` | **unchanged** | Reused as-is. |
| Reminder snapshot | SharedPreferences `dompet-jatah-notifications` | **unchanged** | Reused as-is, so pending alarms keep working. |
| Calendar reminder id | `dompet-jatah-calendar` | same file | Not required for correctness; the event is found by title. |

`app_webview/` is never touched by the native build. It is what the migration
reads and what makes "read failed" distinguishable from "fresh install".

## The document

```jsonc
{
  "wallets": [ Wallet ],
  "expenses": [ Entry ],
  "bills": [ Bill ],           // Kotlin 2.2.0 and later; absent means none
  "trash": [ TrashItem ],      // 2.3.0 and later; absent means empty
  "goals": [ Goal ],           // 2.3.0 and later; absent means empty
  "debts": [ Debt ],           // 2.3.0 and later; absent means empty
  "items": Items,              // 2.4.0 and later; absent until something is decided
  "percentReset": { "day": 1..31, "restarted": "yyyy-MM-ddTHH:mm"? }, // 2.4.0 and later; absent means day 1
  "categories": { "expense": [String], "income": [String], "specialExpense": [String] },
  "notifications": { "enabled": Boolean, "times": ["HH:mm"] },
  "greeting": { "header": String, "footer": String },
  "homeWalletId": String,      // wallet id or "all"
  "reportWalletId": String,    // wallet id or "all"
  "sidebarCollapsed": Boolean,
  "selectedDate": String?      // only present when the user picked a day
}
```

Any key not listed here is preserved verbatim and written back on save and on
export. That is what lets a backup from a future build survive a round trip.

### Wallet

| Field | Type | Default | Rule |
|---|---|---|---|
| `id` | String | new UUID | Stable; a wallet's colour is hashed from it. |
| `name` | String | "Dompet Utama" | 32 characters max in the form. |
| `amount` | Long (rupiah) | required | Must be > 0 in the form; stored as given. |
| `dailyAllowance` | Long? | null | null means "derive from `amount`/`periods`". Clamped at 0 on read. |
| `startDate` | String? (`YYYY-MM-DD`) | today | Used by the legacy allowance maths. |
| `periods` | Int | 0 | Only the legacy single-wallet shape has it. |
| `mode` | String? | null | `"daily"` or `"monthly"`, legacy only. |
| `color` | String? (`#RRGGBB`) | null | 2.3.0. Colour of the card; null or invalid is automatic. |
| `icon` | String? | null | 2.3.0. Name of a built-in logo. A gallery picture is not in the document. |
| `leftoverMode` | String? | null | 2.3.0. What the card does with unspent allowance: null asks, `"show"`, `"off"`. |
| `leftover` | Object? | null | 2.3.0. `from`: first day not answered yet. `added`: day the leftover was added on → first day it covered. Amounts are never stored; they are worked out from the entries. |

Wallets added by the native build carry `id`, `name`, `amount`, `dailyAllowance`
and `startDate`: the same fields the web build wrote.

### Entry

| Field | Type | Applies to | Rule |
|---|---|---|---|
| `id` | String | all | New UUID. |
| `type` | `"expense"` \| `"income"` \| `"transfer"` | all | Anything else reads as `expense`. |
| `walletId` | String? | expense, income | Absent on transfers. |
| `fromWalletId` / `toWalletId` | String? | transfer | |
| `amount` | Long (rupiah) | all | Integer rupiah. |
| `fee` | Long? | transfer | `max(0, value)` on migration. |
| `category` | String? | expense, income | `"Pemasukan"` becomes `"Lainnya"` on migration. |
| `note` | String? | all | 80 characters max in the form. |
| `date` | String (`YYYY-MM-DD`) | all | Device-local day. |
| `time` | String? (`HH:mm`) | all | Device-local clock at recording time. |
| `timestamp` | String (`YYYY-MM-DDTHH:mm:00`) | all | Sort key; never parsed for display. |
| `linkedTransferId` | String? | the auto-created fee | Ties the fee to its transfer. |
| `createdAt` | String? (ISO instant) | transfer | |
| `kind` | String? | expense, income | 2.3.0. Absent on an ordinary record. `"bill"`: paid through **Bayar**; it changes the balance and the reports but not the daily allowance. `"adjustment"`: a balance correction; it changes only the balance. `"debt"`: money borrowed, lent or paid back; it changes only the balance. |
| `debtId` | String? | null | 2.3.0. The debt a `"debt"` entry belongs to. |

`kind` never replaces `type`: an unknown `type` reads as an expense, so a new one
would turn income into spending in an older build. 2.2.0 keeps `kind` as an unknown
key and shows the right balance, but it counts a bill payment against the allowance,
and it drops `kind` when that entry is edited there.

### Bill

| Field | Type | Rule |
|---|---|---|
| `id` | String | New UUID. |
| `name` | String | 40 characters max in the form. |
| `amount` | Long (rupiah) | One payment. Must be > 0 in the form; clamped at 0 on read. |
| `dueDate` | String (`YYYY-MM-DD`) | First due date. A bill without a readable one is left out on read. |
| `monthly` | Boolean | `true` repeats on the same day; shorter months use their last day. |
| `times` | Int | How many months it runs; 0 has no end. Ignored when `monthly` is false. |
| `paid` | [String] (`YYYY-MM`) | Months already paid. |
| `walletId` | String? | 2.3.0. The wallet it is paid from. Unpaid months up to the current one are set aside in "Cukup N hari". Absent: only a reminder. |

Paying a bill can add a normal expense Entry. The two are not linked afterwards:
deleting that Entry leaves the bill paid, and the other way round.

The Kotlin 2.1.0 build does not know `bills` but keeps the key. The Capacitor build
drops it: a backup exported there has no bills.

### TrashItem

| Field | Type | Rule |
|---|---|---|
| `id` | String | Id of the deleted entry. |
| `deletedAt` | String (`YYYY-MM-DD`) | Gone for good 30 days later, checked when the app opens. |
| `entries` | [Entry] | The entry; for a transfer also its admin fee. Never counted anywhere. |
| `adjustments` | [String] | Ids of the adjustment entries left in its place by "saldo tetap". Restoring removes them. |

2.2.0 and 2.1.0 keep `trash` untouched but cannot show it.

### Goal

2.3.0 and later, in the root list `goals`. 2.2.0 keeps it untouched but does not count it.

| Field | Type | Rule |
|---|---|---|
| `id`, `name` | String | |
| `target` | Integer | What to collect. |
| `walletId` | String | Where the money is. Deleting the wallet deletes the goal. |
| `separate` | Boolean | `true`: the wallet's whole balance is the savings. One goal per such wallet. |
| `saved` | Integer | Set aside inside the wallet. It stays in the balance and is taken off only for the days left and the "Habis" status. |
| `deadline` | String? (`YYYY-MM-DD`) | Optional. |

### Debt

2.3.0 and later, in the root list `debts`. 2.2.0 keeps it untouched but cannot show it.

| Field | Type | Rule |
|---|---|---|
| `id`, `name` | String | `name` is the other person. |
| `owed` | Boolean | `true`: borrowed. `false`: lent. |
| `amount`, `date` | Integer, String | The whole debt and the day it began. |
| `dueDate` | String? (`YYYY-MM-DD`) | Optional; the first instalment when `times` is not 0. |
| `times` | Integer | Monthly instalments. 0: paid back freely. |
| `payments` | [{ `id`, `amount`, `date` }] | What is left is `amount` minus these. |

An entry with the same `id` as the debt, or as a payment, moves the wallet's balance. There is
none when no wallet was chosen or the wallet was deleted. A deleted debt is kept whole in the
`debt` field of its trash item.

### Items

2.4.0 and later, in the root object `items`. Older versions keep it untouched. The items themselves
are never stored: they are read from the notes each time. Only decisions about names are, and every
name is lower case with single spaces.

| Field | Type | Rule |
|---|---|---|
| `ignored` | [String] | Names that are not items. |
| `merged` | { String: String } | A name and the one it counts as. Never a chain. |
| `stores` | [String] | Shop names from notifications. A note that is only this is not an item. |

### Categories

`expense` and `income` keep their order; the chip row renders that order.
`specialExpense` holds expense category names that do **not** count against the
daily quota. Defaults are `Makanan, Transportasi, Belanja, Tagihan, Hiburan,
Lainnya` and `Gaji, Bonus, Lainnya`.

### Notifications

`times` keeps only valid `HH:mm` values, de-duplicated and sorted; an empty or
invalid list falls back to `10:00, 15:00, 19:00, 23:00`. `enabled` defaults to
true.

### Greeting

Empty strings mean "use the default". Defaults are
`Halo, tetap di jalur` and `Setiap keputusan kecil bikin uangmu bertahan lebih lama`.

## Migration rules, applied in order

Ported line for line from `migrateLegacyState` and `normaliseState`:

1. If `wallets` is an array, every wallet keeps its fields; a wallet without an
   `id` gets a new UUID.
2. If the document has a single `wallet` object instead (the oldest shape), it
   becomes `wallets: [{ id: "wallet-default", … }]` and its `dailyAllowance` is
   derived when absent.
3. Every entry gets a `type`: `income`, `transfer`, or `expense`.
4. An income entry categorised `"Pemasukan"` becomes `"Lainnya"`.
5. Every non-transfer entry gets a `walletId` (the first wallet when missing);
   transfers lose theirs.
6. A transfer's `fee` is coerced to a non-negative integer.
7. `categories.expense` / `.income` fall back to the defaults when absent or
   empty; `specialExpense` falls back to `[]`.
8. `notifications.times` falls back to the four defaults; `greeting` to empty.
9. `homeWalletId` / `reportWalletId` fall back to `"all"`.
10. If any entry has a `linkedTransferId` and `Biaya Admin` is not a category, it
    is added, this is what keeps an old transfer's fee visible.

## Failure rules

| Situation | Behaviour |
|---|---|
| No document, device never ran the old app | Onboarding. |
| No document, `app_webview/` exists | **Recovery screen**, never onboarding: the old data may be unreadable, not absent. |
| Legacy read throws, times out, or returns `null` | Recovery screen. |
| Document exists but is not valid JSON | Recovery screen, with the raw file exportable. |
| Document is valid but has no `expenses` array | Treated as onboarding (a theme-only document). |
| Save fails | State stays on the previous value; a toast says storage failed. |
| Restore backup fails | Current data untouched. |

The recovery screen offers **"Coba lagi"** and **"Ekspor data mentah"**, and the
raw bytes are never overwritten by the failure path.

## Backup file

`dompet-jatah-backup-YYYY-MM-DD.json`, validated by `src/backup.js`:

```jsonc
{
  "app": "dompet-jatah",
  "version": 1,
  "createdAt": "2026-12-17T12:05:44.355Z",
  "wallets": [ … ],
  "expenses": [ … ],
  "bills": [ … ],
  "trash": [ … ],
  "goals": [ … ],
  "debts": [ … ],
  "items": { … },
  "percentReset": { … },
  "categories": { … },
  "notifications": { … },
  "greeting": { … },
  "homeWalletId": "all",
  "reportWalletId": "all",
  "sidebarCollapsed": false
}
```

- Field names and types are identical to the reference.
- Unknown keys are preserved on import and re-exported.
- Validation order and error strings are copied verbatim, including
  "Berkas cadangan dari versi aplikasi yang lebih baru." for `version > 1`.
- A backup locked with a password (2.3.0) is `{ "app": "dompet-jatah", "version": 2, "kdf":
  "PBKDF2-HMAC-SHA256", "iterations", "salt", "cipher": "AES-256-GCM", "iv", "data" }`. `data`
  is the whole version 1 file, encrypted; `salt`, `iv` and `data` are Base64. Version 1
  readers refuse it with the message above and change nothing.
- Automatic backups are named `dompet-den-otomatis-YYYY-MM-DD.json`; only files with that
  name are ever removed by the app, and the newest seven stay.
- `version` of a plain backup stays `1`. Theme, text size and auto-capture data are **not** in the
  file; adding them would change the contract and needs sign-off.

Verified both ways:

- **Capacitor → Kotlin**: a file produced by `createBackup` imports and restores
  (`BackupTest`, `DocumentRepositoryTest`).
- **Kotlin → Capacitor**: a file produced by the native export is accepted by the
  reference `parseBackup` and yields the same summary, types, amounts and times.

## Money

Every amount is a `Long` rupiah. The reference's `Math.floor` divisions are
`Math.floorDiv` here, and the near-limit threshold is computed in `Double`
because that is what the browser did (`333_333 * 0.8 = 266_666.4`, so
`Math.ceil` is `266_667`: a test pins this). Source data was checked for
non-integers: every stored amount on the reference device is an integer rupiah.
