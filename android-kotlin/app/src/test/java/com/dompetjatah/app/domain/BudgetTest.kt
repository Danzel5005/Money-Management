package com.dompetjatah.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Ported one-for-one from `src/budget.test.js`. Behaviour, not implementation:
 * if a number moved, one of these fails.
 */
class BudgetTest {

    @Test
    fun `daily budget keeps the allowance fixed and recalculates remaining coverage`() {
        val wallet = wallet("w", 3_000_000, periods = 30, mode = "daily")
        val expenses = listOf(entry("a", amount = 200_000, date = "2026-11-07"))
        val result = calculateBudget(wallet, expenses, date(2026, 11, 7))

        assertEquals(100_000L, result.dailyAllowance)
        assertEquals(2_800_000L, result.remaining)
        assertEquals(28, result.remainingPeriods)
        assertEquals(STATUS_OVER, result.status)
    }

    @Test
    fun `monthly split uses the actual number of days in the month`() {
        val wallet = wallet("w", 30_000_000, periods = 3, mode = "monthly")
        assertEquals(29, getPeriodDates(date(2024, 2, 15)).days)
        val result = calculateBudget(wallet, emptyList(), date(2026, 11, 7))
        assertEquals(333_333L, result.dailyAllowance)
        assertEquals(3, result.remainingPeriods)
    }

    @Test
    fun `status boundaries distinguish near-limit from over-budget`() {
        assertEquals(STATUS_SAFE, getStatus(79, 100))
        assertEquals(STATUS_NEAR, getStatus(80, 100))
        assertEquals(STATUS_OVER, getStatus(101, 100))
    }

    @Test
    fun `near threshold keeps javascript float rounding`() {
        // 333_333 * 0.8 is 266_666.4 in a browser, so ceil() is 266_667, not 266_666.
        assertEquals(STATUS_SAFE, getStatus(266_666, 333_333))
        assertEquals(STATUS_NEAR, getStatus(266_667, 333_333))
    }

    @Test
    fun `small budgets still include the final rounded remainder period`() {
        val wallet = wallet("w", 1, periods = 30, mode = "daily")
        assertEquals(30, calculateBudget(wallet, emptyList(), date(2026, 11, 7)).remainingPeriods)
    }

    @Test
    fun `income increases the remaining balance and extends coverage without changing the quota`() {
        val wallet = wallet("w", 1_000_000, periods = 30, mode = "daily")
        val entries = listOf(
            entry("a", amount = 300_000, date = "2026-11-07"),
            entry("b", type = TYPE_INCOME, amount = 500_000, date = "2026-11-06"),
        )
        val result = calculateBudget(wallet, entries, date(2026, 11, 7))

        assertEquals(500_000L, result.totalIncome)
        assertEquals(300_000L, result.totalSpent)
        assertEquals(1_200_000L, result.remaining)
        assertEquals(33_333L, result.dailyAllowance)
        assertEquals(37, result.remainingPeriods)
    }

    @Test
    fun `daily and monthly rounding remainders land in their final periods`() {
        val dailyWallet = wallet("w", 3_000_001, periods = 30, mode = "daily", startDate = "2026-10-09")
        assertEquals(100_000L, getDailyAllowance(dailyWallet, date(2026, 11, 6)))
        assertEquals(100_001L, getDailyAllowance(dailyWallet, date(2026, 11, 7)))

        val monthlyWallet = wallet("w", 30_000_002, periods = 3, mode = "monthly", startDate = "2026-09-07")
        assertEquals(10_000_000L, getMonthlyAllowance(monthlyWallet, date(2026, 10, 1)))
        assertEquals(10_000_002L, getMonthlyAllowance(monthlyWallet, date(2026, 11, 1)))
        assertEquals(333_333L, getDailyAllowance(monthlyWallet, date(2026, 11, 29)))
        assertEquals(333_345L, getDailyAllowance(monthlyWallet, date(2026, 11, 30)))
    }

    @Test
    fun `expected exhaustion date follows daily periods and clamps monthly dates`() {
        val dailyWallet = wallet("w", 3_000_000, periods = 30, mode = "daily")
        val monthlyWallet = wallet("w", 3_000_000, periods = 3, mode = "monthly")

        assertEqualsDate(date(2026, 11, 12), getExpectedExhaustionDate(dailyWallet, 5, date(2026, 11, 7)))
        assertEqualsDate(date(2026, 2, 28), getExpectedExhaustionDate(monthlyWallet, 1, date(2026, 1, 31)))
    }

    @Test
    fun `remaining days sets a full allowance aside while nothing is spent`() {
        assertEquals(9, calculateRemainingDays(100_000, 10_000))
    }

    @Test
    fun `spending within today's allowance does not cost a day`() {
        val wallets = listOf(wallet("w", 750_000, dailyAllowance = 75_000))
        val now = date(2026, 11, 7)
        fun days(amount: Long, category: String = "Makanan") = calculateWalletsBudget(
            wallets, listOf(entry("a", walletId = "w", amount = amount, category = category, date = "2026-11-07")), now, listOf("Khusus"),
        ).remainingDays
        assertEquals(9, calculateWalletsBudget(wallets, emptyList(), now).remainingDays)
        assertEquals(9, days(75_000))
        assertEquals(8, days(150_000))
        // A special category leaves today's allowance untouched, so all of it is still set aside.
        assertEquals(8, days(75_000, "Khusus"))
    }

    @Test
    fun `remaining days returns zero for no allowance or balance at or below allowance`() {
        assertEquals(0, calculateRemainingDays(100_000, 0))
        assertEquals(0, calculateRemainingDays(10_000, 10_000))
        assertEquals(0, calculateRemainingDays(5_000, 10_000))
    }

    @Test
    fun `legacy migration keeps wallet settings and attaches old transactions`() {
        val legacy = org.json.JSONObject()
            .put("wallet", org.json.JSONObject().put("name", "Dompet Lama").put("amount", 1_000_000).put("periods", 20).put("mode", "daily").put("startDate", "2026-01-01"))
            .put(
                "expenses",
                org.json.JSONArray()
                    .put(org.json.JSONObject().put("id", "transaksi-lama").put("amount", 25_000).put("type", "expense").put("date", "2026-01-02"))
                    .put(org.json.JSONObject().put("id", "transaksi-tanpa-jenis").put("amount", 5_000).put("date", "2026-01-03"))
                    .put(org.json.JSONObject().put("id", "pemasukan-lama").put("amount", 50_000).put("type", "income").put("category", "Pemasukan").put("date", "2026-01-04")),
            )
            .put("categories", org.json.JSONArray(listOf("Makanan", "Lainnya")))

        val migrated = Normalise.migrateLegacyState(legacy)!!

        assertEquals("Dompet Lama", migrated.wallets[0].name)
        assertEquals(50_000L, migrated.wallets[0].dailyAllowance)
        assertEquals("transaksi-lama", migrated.expenses[0].id)
        assertEquals("wallet-default", migrated.expenses[0].walletId)
        assertEquals(TYPE_EXPENSE, migrated.expenses[1].type)
        assertEquals("Lainnya", migrated.expenses[2].category)
        assertEquals(listOf("Makanan", "Lainnya"), migrated.categories.expense)
    }

    @Test
    fun `multiple wallets add balances and daily allowances, remaining days sum each wallet`() {
        val wallets = listOf(
            wallet("cash", 60_000, dailyAllowance = 10_000),
            wallet("bank", 40_000, dailyAllowance = 10_000),
        )
        val expenses = listOf(
            entry("a", walletId = "cash", amount = 15_000, date = "2026-11-07"),
            entry("b", type = TYPE_INCOME, walletId = "bank", amount = 5_000, date = "2026-11-07"),
        )
        val result = calculateWalletsBudget(wallets, expenses, date(2026, 11, 7))

        assertEquals(20_000L, result.dailyAllowance)
        assertEquals(90_000L, result.totalBalance)
        // cash is past its allowance, so nothing is set aside: 45_000 / 10_000 = 4.
        // bank has spent nothing: (45_000 - 10_000) / 10_000 = 3.
        assertEquals(7, result.remainingDays)
        assertEqualsDate(date(2026, 11, 14), result.expectedExhaustionDate)
    }

    @Test
    fun `special-category spending reduces wallet balance but not daily quota usage`() {
        val wallets = listOf(
            wallet("cash", 100_000, dailyAllowance = 10_000),
            wallet("bank", 100_000, dailyAllowance = 20_000),
        )
        val expenses = listOf(
            entry("a", walletId = "cash", amount = 20_000, category = "Khusus", date = "2026-11-07"),
            entry("b", walletId = "cash", amount = 5_000, category = "Makanan", date = "2026-11-07"),
            entry("c", walletId = "bank", amount = 5_000, category = "Khusus", date = "2026-11-07"),
        )
        val result = calculateWalletsBudget(wallets, expenses, date(2026, 11, 7), listOf("Khusus"))

        assertEquals(30_000L, result.totalSpent)
        assertEquals(170_000L, result.totalBalance)
        assertEquals(5_000L, result.spentToday)
        assertEquals(75_000L, result.wallets[0].balance)
        assertEquals(5_000L, result.wallets[0].spentToday)
        assertEquals(95_000L, result.wallets[1].balance)
        assertEquals(0L, result.wallets[1].spentToday)
    }

    @Test
    fun `wallet status falls back to the balance when it is lower than the remaining allowance`() {
        val wallets = listOf(
            wallet("tight", 5_000, dailyAllowance = 20_000, name = "Tight"),
            wallet("roomy", 500_000, dailyAllowance = 20_000, name = "Roomy"),
        )
        val result = calculateWalletsBudget(wallets, emptyList(), date(2026, 11, 7))
        assertEquals(STATUS_EMPTY, result.wallets[0].status)
        assertEquals(20_000L, result.wallets[0].remainingToday)
        assertEquals(STATUS_SAFE, result.wallets[1].status)

        // Aturan berlaku walau jatah belum terpakai sama sekali.
        val display = getWalletDisplay(result.wallets[0])
        assertEquals(true, display.isBalanceLimited)
        assertEquals(5_000L, display.amount)
        assertEquals(STATUS_EMPTY, display.status)
        assertEquals(20_000L, getWalletDisplay(result.wallets[1]).amount)
    }

    @Test
    fun `worst status prioritises over then empty then near then safe`() {
        assertEquals(STATUS_NEAR, getWorstStatus(listOf(STATUS_SAFE, STATUS_NEAR)))
        assertEquals(STATUS_EMPTY, getWorstStatus(listOf(STATUS_EMPTY, STATUS_NEAR, STATUS_SAFE)))
        assertEquals(STATUS_OVER, getWorstStatus(listOf(STATUS_EMPTY, STATUS_OVER)))
        assertEquals(STATUS_SAFE, getWorstStatus(emptyList()))
    }

    @Test
    fun `scoped wallet budget only reports the selected wallet`() {
        val wallets = listOf(
            wallet("cash", 60_000, dailyAllowance = 10_000, name = "Cash"),
            wallet("bank", 400_000, dailyAllowance = 30_000, name = "Bank"),
        )
        val budget = calculateWalletsBudget(wallets, emptyList(), date(2026, 11, 7), emptyList())
        assertEquals(40_000L, budget.dailyAllowance)
        assertEquals(10_000L, scopeWalletBudget(budget, "cash", date(2026, 11, 7)).dailyAllowance)
        assertEquals(60_000L, scopeWalletBudget(budget, "cash", date(2026, 11, 7)).totalBalance)
        assertEquals(40_000L, scopeWalletBudget(budget, "all", date(2026, 11, 7)).dailyAllowance)
        assertEquals(budget, scopeWalletBudget(budget, "missing", date(2026, 11, 7)))
    }

    @Test
    fun `transfer changes source and destination balances without becoming income or expense`() {
        val wallets = listOf(
            wallet("bca", 5_000_000, dailyAllowance = 100_000, name = "MyBCA"),
            wallet("gopay", 100_000, dailyAllowance = 20_000, name = "GoPay"),
        )
        val entries = listOf(
            entry("tf", type = TYPE_TRANSFER, walletId = null, amount = 500_000, fee = 2_500, fromWalletId = "bca", toWalletId = "gopay", date = "2026-11-07"),
            entry("fee", walletId = "bca", amount = 2_500, category = "Biaya Admin", linkedTransferId = "tf", date = "2026-11-07"),
        )
        val budget = calculateWalletsBudget(wallets, entries, date(2026, 11, 7), emptyList())
        assertEquals(5_097_500L, budget.totalBalance)
        assertEquals(2_500L, budget.totalSpent)
        assertEquals(0L, budget.totalIncome)
        assertEquals(4_497_500L, budget.wallets[0].balance)
        assertEquals(600_000L, budget.wallets[1].balance)
        assertEquals(4_497_500L, getWalletBalance(wallets[0], entries))
    }

    @Test
    fun `transfer validation and notification candidate helper`() {
        assertEquals("Pilih dua dompet yang berbeda.", transferValidation("a", "a", 1000, 0))
        assertEquals("", transferValidation("a", "b", 1000, 0))
        val candidates = findTransferCandidates(
            listOf(
                object : PendingCapture {
                    override val id = "debit"
                    override val type = TYPE_EXPENSE
                    override val amount = 50_000L
                    override val postedAt = 100_000L
                },
                object : PendingCapture {
                    override val id = "credit"
                    override val type = TYPE_INCOME
                    override val amount = 50_000L
                    override val postedAt = 200_000L
                },
            ),
        )
        assertEquals(1, candidates.size)
        assertEquals("debit", candidates[0].debitId)
        assertEquals("credit", candidates[0].incomeId)
        assertEquals(50_000L, candidates[0].amount)
    }

    @Test
    fun `transfer balance guard prevents a negative source or destination after fees`() {
        val wallets = listOf(wallet("from", 100_000), wallet("to", 0))
        assertEquals(
            false,
            getTransferBalances(wallets, emptyList(), "from", "to", 90_000, 10_001).sufficient,
        )
        assertEquals(
            false,
            getTransferBalances(
                wallets,
                listOf(entry("x", walletId = "to", amount = 400_000)),
                "from", "to", 300_000, 0,
            ).sufficient,
        )
        assertEquals(
            true,
            getTransferBalances(wallets, emptyList(), "from", "to", 100_000, 0).sufficient,
        )
    }

    @Test
    fun `editing or deleting transfer entries removes the linked admin fee consistently`() {
        val old = listOf(
            entry("tf", type = TYPE_TRANSFER, walletId = null, amount = 100_000, fee = 2_500, fromWalletId = "a", toWalletId = "b"),
            entry("old-fee", walletId = "a", amount = 2_500, linkedTransferId = "tf"),
        )
        val edited = replaceTransferEntries(
            old,
            entry("tf", type = TYPE_TRANSFER, walletId = null, amount = 120_000, fee = 0, fromWalletId = "a", toWalletId = "b"),
        ) { entry("new-fee") }
        assertEquals(1, edited.size)
        assertEquals(120_000L, edited[0].amount)
        assertEquals(0, edited.count { it.linkedTransferId == "tf" })

        val deleted = old.filter { it.id != "tf" && it.linkedTransferId != "tf" }
        assertEquals(0, deleted.size)
    }

    @Test
    fun `notification snapshot keeps one raw entry per wallet so alarm time can format it`() {
        val wallets = listOf(
            wallet("a", 5_000, dailyAllowance = 10_000, name = "Dompet A"),
            wallet("b", 100_000, dailyAllowance = 10_000, name = "Dompet B"),
        )
        val snapshot = buildNotificationSnapshot(
            calculateWalletsBudget(wallets, emptyList(), date(2026, 11, 7)).wallets,
            "2026-11-07",
        )
        assertEquals("2026-11-07", snapshot.dateKey)
        assertEquals(2, snapshot.wallets.size)
        assertEquals(5_000L, snapshot.wallets[0].balance)
    }

    @Test
    fun `Semua Dompet sums each wallet's remaining days`() {
        val now = date(2026, 11, 7)
        val wallets = listOf(
            wallet("a", 100_000, dailyAllowance = 10_000),
            wallet("b", 35_000, dailyAllowance = 10_000),
            wallet("c", 5_000, dailyAllowance = 10_000),
        )
        val result = calculateWalletsBudget(wallets, emptyList(), now)
        assertEquals(listOf(9, 2, 0), result.wallets.map { it.remainingDays })
        assertEquals(11, result.remainingDays)
        assertEqualsDate(date(2026, 11, 18), result.expectedExhaustionDate)
        assertEquals(2, scopeWalletBudget(result, "b", now).remainingDays)
    }

    @Test
    fun `legacy state without wallets is not mistaken for a fresh install`() {
        // migrateLegacyState returns null only when there is neither a wallets array
        // nor a single wallet, the caller must not treat that as "empty app".
        assertNull(Normalise.migrateLegacyState(org.json.JSONObject()))
        assertNull(Normalise.migrateLegacyState(org.json.JSONObject().put("expenses", org.json.JSONArray())))
    }

    @Test
    fun `the percentage left counts this period only`() {
        val old = entry("old", amount = 98_000_000, date = "2026-11-20")
        val spent = entry("a", amount = 1_000_000, date = "2026-12-05")
        val pay = entry("b", type = TYPE_INCOME, amount = 1_000_000, date = "2026-12-10")
        val state = AppState(expenses = listOf(old, spent, pay))
        // 2 million at the start, 1 spent, 1 earned: 2 of 3 million left.
        assertEquals(2f / 3f, state.moneyLeft(2_000_000, PercentReset().start(date(2026, 12, 20))), 0.0001f)
        assertEquals(1f, state.moneyLeft(2_000_000, PercentReset().start(date(2027, 1, 1))), 0f)
        assertEquals(0f, state.moneyLeft(-5_000, "2026-12-01"), 0f)
        // A manual restart leaves out what was spent earlier that day.
        assertEquals(1f, state.moneyLeft(2_000_000, "2026-12-05T12:00"), 0f)
        assertEquals(2f / 3f, state.moneyLeft(2_000_000, "2026-12-05T11:59"), 0.0001f)
    }

    @Test
    fun `the percentage period starts on the chosen day or at a manual restart`() {
        assertEquals("2026-11-25", PercentReset(25).start(date(2026, 12, 24)))
        assertEquals("2026-12-25", PercentReset(25).start(date(2026, 12, 25)))
        assertEquals("2027-02-28", PercentReset(31).start(date(2027, 3, 30)))
        val early = PercentReset(25, "2026-12-23T08:10")
        assertEquals("2026-12-23T08:10", early.start(date(2026, 12, 23)))
        assertEquals("2026-12-23T08:10", early.start(date(2027, 1, 24)))
        assertEquals("2027-01-25", early.start(date(2027, 1, 25)))
        assertEquals("2026-12-25", PercentReset(25, "2026-12-10T08:10").start(date(2026, 12, 25)))
        assertEquals("2026-12-28T09:00", PercentReset(25, "2026-12-28T09:00").start(date(2026, 12, 30)))
    }

    @Test
    fun `any date of the past month becomes the start of the percentage period`() {
        for (today in listOf(date(2026, 12, 30), date(2027, 3, 1), date(2027, 3, 31), date(2028, 2, 28))) {
            var picked = Dates.addDays(Dates.addMonthsClamped(today, -1), 1)
            while (picked <= today) {
                assertEquals(Dates.key(picked), PercentReset(picked.get(java.util.Calendar.DAY_OF_MONTH)).start(today))
                picked = Dates.addDays(picked, 1)
            }
        }
        // The last day of a short month stands in for the days it does not have.
        assertEquals("2028-02-29", PercentReset(30).start(date(2028, 2, 29)))
    }
}
