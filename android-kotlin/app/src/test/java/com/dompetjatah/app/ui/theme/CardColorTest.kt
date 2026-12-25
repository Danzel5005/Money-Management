package com.dompetjatah.app.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.dompetjatah.app.data.NavIconStore
import com.dompetjatah.app.domain.Wallet
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CardColorTest {

    private fun ratio(card: Color) = (CardLabel.luminance() + 0.05) / (card.luminance() + 0.05)

    @Test
    fun `labels stay readable on every colour that can be picked`() {
        for (hex in CARD_COLORS) assertTrue(hex, ratio(cardColor(hex)!!) >= 4.5)
        for (hue in 0 until 360 step 10) for (level in 0..4) {
            val picked = Color.hsv(hue.toFloat(), level / 4f, 1f)
            assertTrue("$hue $level", ratio(readableCard(picked)) >= 4.49)
        }
        // A colour that is already dark enough is not touched.
        assertEquals(Color(0xFF256F4F), cardColor("#256F4F"))
    }

    @Test
    fun `anything else falls back to the automatic colour`() {
        for (hex in listOf(null, "", "red", "#12345", "#12345G", "#FF256F4F")) assertNull(cardColor(hex))
    }

    @Test
    fun `colour and logo are saved with the wallet, and a wallet without them stays as it was`() {
        val old = """{"id":"a","name":"BCA","amount":5}"""
        val wallet = Wallet.fromJson(JSONObject(old))
        assertEquals(setOf("id", "name", "amount"), wallet.toJson().keys().asSequence().toSet())
        val styled = wallet.copy(color = "#256F4F", icon = "Bank")
        assertEquals(styled, Wallet.fromJson(styled.toJson()))
    }

    @Test
    fun `a wallet id can not leave the icon folder`() {
        assertTrue(Regex("wallet-[0-9a-f-]+").matches(NavIconStore.walletKey("../../databases/x")))
    }
}
