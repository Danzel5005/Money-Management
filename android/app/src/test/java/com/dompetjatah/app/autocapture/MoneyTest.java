package com.dompetjatah.app.autocapture;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import org.junit.Test;

import java.math.BigDecimal;

/** Indonesian currency parsing. Period = thousands, comma = decimal. */
public class MoneyTest {

    private static long rupiah(String text) {
        Money.Amount amount = Money.pickPrimary(text);
        assertNotNull("expected an amount in: " + text, amount);
        return amount.rupiah;
    }

    @Test
    public void parsesThousandsSeparator() {
        assertEquals(25000L, rupiah("Pembayaran Rp25.000 berhasil"));
        assertEquals(25000L, rupiah("Pembayaran Rp 25.000 berhasil"));
        assertEquals(1250000L, rupiah("Transfer masuk IDR 1.250.000"));
    }

    @Test
    public void parsesDecimalWithComma() {
        assertEquals(25001L, rupiah("Pembayaran Rp25.000,50 berhasil"));
    }

    @Test
    public void parsesEnglishGroupingOnlyWhenUnambiguous() {
        // "1,250,000" can only be grouping: the comma appears more than once.
        assertEquals(1250000L, rupiah("Paid IDR 1,250,000"));
    }

    @Test
    public void rejectsAmountWithoutCurrencyMarker() {
        assertNull(Money.pickPrimary("Kode 123456 jangan dibagikan"));
        assertNull(Money.pickPrimary("Pesanan 25000 selesai"));
    }

    @Test
    public void rejectsBalanceOnlyNotification() {
        // A balance is not a transaction amount.
        assertNull(Money.pickPrimary("Saldo Rp250.000"));
    }

    @Test
    public void prefersPrimaryAmountOverBalance() {
        Money.Amount amount = Money.pickPrimary(
                "Pembayaran sebesar Rp25.000 berhasil. Saldo Rp475.000");
        assertNotNull(amount);
        assertEquals(25000L, amount.rupiah);
    }

    @Test
    public void refusesAmbiguousEqualAmounts() {
        // Two equally strong figures with no balance context: refuse to guess.
        assertNull(Money.pickPrimary("Transfer Rp50.000 dan Rp75.000"));
    }

    @Test
    public void rejectsAbsurdlyLargeNumbers() {
        assertNull(Money.pickPrimary("Rp999999999999999"));
    }

    @Test
    public void normalizeHandlesBothSeparators() {
        assertEquals(new BigDecimal("1500.75"), Money.normalize("1.500,75"));
        assertEquals(new BigDecimal("1500.75"), Money.normalize("1,500.75"));
        assertEquals(new BigDecimal("25000"), Money.normalize("25.000"));
    }

    @Test
    public void zeroIsNotATransaction() {
        assertNull(Money.pickPrimary("Pembayaran Rp0"));
    }
}
