package com.dompetjatah.app.ui

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Which shell the window gets. The breakpoints are the web app's two landscape
 * media queries: sidebar from 761dp, compact controls up to 900dp. They overlap
 * on purpose, so a 761–900dp phone gets the sidebar with compact controls.
 */
data class AppLayout(
    val landscape: Boolean = false,
    /** Navigation rail on the left instead of the bottom bar. */
    val sidebar: Boolean = false,
    /** Phone landscape: lower bottom bar, smaller add button. */
    val compact: Boolean = false,
) {
    val twoColumns: Boolean get() = landscape
    val bottomNavHeight: Dp get() = if (sidebar) 0.dp else if (compact) 48.dp else 56.dp
    val fabSize: Dp get() = if (compact) 46.dp else 52.dp

    companion object {
        val contentMaxWidth = 1200.dp
        val sheetMaxWidth = 540.dp
        val widePanelMaxWidth = 860.dp
        val widePanelList = 272.dp
        val sidebarWidth = 250.dp
        val sidebarCollapsedWidth = 76.dp
        val topBarHeight = 56.dp

        fun of(widthDp: Float, heightDp: Float): AppLayout {
            val landscape = widthDp > heightDp
            return AppLayout(
                landscape = landscape,
                sidebar = landscape && widthDp >= 761f,
                compact = landscape && widthDp <= 900f,
            )
        }
    }
}

val LocalAppLayout = compositionLocalOf { AppLayout() }

/**
 * What fits in the top bar's row, widest first: brand + date, date only, then
 * neither. The compact title always gets the remaining slot and ellipsises.
 */
data class HeaderFit(val showBrand: Boolean, val showDate: Boolean) {
    companion object {
        fun of(available: Float, brand: Float, date: Float, gap: Float): HeaderFit = when {
            brand + gap + date <= available -> HeaderFit(showBrand = true, showDate = true)
            date <= available -> HeaderFit(showBrand = false, showDate = true)
            else -> HeaderFit(showBrand = false, showDate = false)
        }
    }
}
