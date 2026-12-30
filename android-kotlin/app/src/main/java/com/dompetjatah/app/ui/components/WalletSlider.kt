package com.dompetjatah.app.ui.components

import com.dompetjatah.app.t
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import com.dompetjatah.app.domain.LeftoverOffer
import com.dompetjatah.app.domain.Money
import com.dompetjatah.app.domain.STATUS_EMPTY
import com.dompetjatah.app.domain.STATUS_NEAR
import com.dompetjatah.app.domain.STATUS_OVER
import com.dompetjatah.app.domain.WalletBudget
import com.dompetjatah.app.domain.WalletDisplay
import com.dompetjatah.app.domain.getWalletDisplay
import com.dompetjatah.app.ui.AppIcon
import com.dompetjatah.app.ui.Icon
import com.dompetjatah.app.ui.LocalAppLayout
import com.dompetjatah.app.ui.theme.AppTheme
import com.dompetjatah.app.ui.theme.CardNegative
import com.dompetjatah.app.ui.theme.CardOverPlate
import com.dompetjatah.app.ui.theme.CardStrip
import com.dompetjatah.app.ui.theme.CardLabel
import com.dompetjatah.app.ui.theme.LocalReduceMotion
import com.dompetjatah.app.ui.theme.Radius
import com.dompetjatah.app.ui.theme.Spacing
import kotlin.math.abs
import kotlinx.coroutines.launch

/** Room beside the middle card: the gap plus what shows of its neighbour. */
private val SideRoom = 36.dp

/** On a tablet a card stays card sized and more neighbours come into view. */
private val CardMaxWidth = 400.dp

/**
 * "Dompet saya": the wallets as a row of cards, the current one in the middle and
 * its neighbours smaller at both sides. Tapping the middle card opens its own page,
 * tapping a neighbour brings it to the middle.
 */
@Composable
fun WalletSlider(
    wallets: List<WalletBudget>,
    onOpenWallet: (String) -> Unit,
    offers: Map<String, LeftoverOffer>,
    logos: Map<String, ImageBitmap>,
    onLeftover: (walletId: String, add: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (wallets.isEmpty()) return
    val colors = AppTheme.colors
    val reduce = LocalReduceMotion.current
    val scope = rememberCoroutineScope()
    // Count, keys and cards all read this one state. The pager looks keys up outside
    // composition, where a captured list would still be the one before an add or delete.
    val shown by rememberUpdatedState(wallets)
    val pager = rememberPagerState { shown.size }
    val many = wallets.size > 1
    // In landscape the slider has a pane of its own and may not leave it.
    val bleed = if (LocalAppLayout.current.twoColumns) 0.dp else Spacing.s4

    // A wallet that was just added is the one to look at.
    var known by remember { mutableIntStateOf(wallets.size) }
    LaunchedEffect(wallets.size) {
        val added = wallets.size == known + 1
        known = wallets.size
        if (added) {
            if (reduce) pager.scrollToPage(wallets.lastIndex) else pager.animateScrollToPage(wallets.lastIndex)
        }
    }

    Column(modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = Spacing.s3),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = t("Dompet saya"),
                modifier = Modifier.alignByBaseline().semantics { heading() },
                style = AppTheme.typography.title,
                color = colors.ink,
            )
            Text(
                text = t("{0} dompet", wallets.size),
                modifier = Modifier.alignByBaseline(),
                style = AppTheme.typography.foot,
                color = colors.text3,
            )
        }
        BoxWithConstraints(Modifier.bleed(bleed).fillMaxWidth()) {
            val room = if (many) SideRoom else bleed
            val cardWidth = (maxWidth - room * 2).coerceAtMost(CardMaxWidth)
            HorizontalPager(
                state = pager,
                modifier = if (many) Modifier.keepsSidewaysSwipe() else Modifier,
                contentPadding = PaddingValues(horizontal = (maxWidth - cardWidth) / 2),
                pageSpacing = Spacing.s3,
                beyondViewportPageCount = 1,
                userScrollEnabled = many,
                key = { shown.getOrNull(it)?.id ?: it },
            ) { page ->
                val wallet = shown.getOrNull(page) ?: return@HorizontalPager
                WalletCard(
                    wallet = wallet,
                    offer = offers[wallet.id],
                    logo = logos[wallet.id],
                    onLeftover = { onLeftover(wallet.id, it) },
                    minHeight = cardWidth / 1.7f,
                    openLabel = if (page == pager.currentPage) t("Buka dompet") else t("Pilih dompet ini"),
                    onClick = {
                        when {
                            page == pager.currentPage -> onOpenWallet(wallet.id)
                            reduce -> scope.launch { pager.scrollToPage(page) }
                            else -> scope.launch { pager.animateScrollToPage(page) }
                        }
                    },
                    middle = page == pager.currentPage,
                    // Read in the layer only, so sliding never recomposes a card.
                    modifier = Modifier.graphicsLayer {
                        val distance = page - (pager.currentPage + pager.currentPageOffsetFraction)
                        alpha = SliderMath.alpha(distance)
                        if (!reduce) {
                            scaleX = SliderMath.scale(distance)
                            scaleY = scaleX
                            transformOrigin = TransformOrigin(SliderMath.originX(distance), 0.5f)
                        }
                    },
                )
            }
        }
        if (many) SliderPosition(pager, wallets.size)
    }
}

/** Dots, or "3 dari 12" once there are too many wallets for dots. */
@Composable
private fun SliderPosition(pager: PagerState, count: Int) {
    val colors = AppTheme.colors
    val current = pager.currentPage.coerceIn(0, count - 1)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = Spacing.s3)
            .clearAndSetSemantics { contentDescription = t("Dompet {0} dari {1}", current + 1, count) },
        horizontalArrangement = Arrangement.spacedBy(Spacing.s2, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (count > SliderMath.MAX_DOTS) {
            Text(
                t("{0} dari {1}", current + 1, count),
                style = AppTheme.typography.foot.copy(fontFeatureSettings = "tnum"),
                color = colors.text3,
            )
            return@Row
        }
        repeat(count) { index ->
            val active = index == current
            Box(
                Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .then(
                        if (active) Modifier.background(colors.green)
                        else Modifier.border(1.5.dp, colors.muted, CircleShape),
                    ),
            )
        }
    }
}

@Composable
private fun WalletCard(
    wallet: WalletBudget,
    offer: LeftoverOffer?,
    logo: ImageBitmap?,
    onLeftover: (add: Boolean) -> Unit,
    minHeight: Dp,
    openLabel: String,
    middle: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val display = getWalletDisplay(wallet)
    val face = walletFace(wallet.id, wallet.wallet.color)
    val shape = RoundedCornerShape(Radius.group)
    val interaction = rememberPress()
    val focused by interaction.collectIsFocusedAsState()
    val growth = cardGrowth(wallet.id, middle)
    Box(
        modifier
            .then(growth.face)
            .fillMaxWidth()
            .pressScale(interaction, 0.98f)
            .clip(shape)
            .background(Brush.linearGradient(listOf(face.first, face.second)))
            .then(if (focused) Modifier.border(3.dp, Color.White, shape) else Modifier)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClickLabel = openLabel,
                role = Role.Button,
                onClick = onClick,
            ),
    ) {
        Column(growth.inside.fillMaxWidth()) {
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(min = minHeight)
                .clearAndSetSemantics { contentDescription = walletLabel(wallet, display, totals = true) }
                .padding(Spacing.s4),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(Modifier.fillMaxWidth()) {
                CardName(wallet, logo, display.status)
                Spacer(Modifier.height(Spacing.s1))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RollingAmount(
                        amount = wallet.balance,
                        modifier = Modifier.weight(1f),
                        style = AppTheme.typography.title,
                        color = if (wallet.balance < 0) CardNegative else Color.White,
                    )
                    Icon(AppIcon.Right, size = 20.dp, color = CardLabel)
                }
                Text(
                    text = coverage(wallet),
                    style = AppTheme.typography.foot,
                    color = CardLabel,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (wallet.setAside > 0) {
                    Text(t("{0} disisihkan", Money.rupiah(wallet.setAside)), style = AppTheme.typography.foot, color = CardLabel)
                }
            }
            Column(
                Modifier.fillMaxWidth().padding(top = Spacing.s3),
                verticalArrangement = Arrangement.spacedBy(Spacing.s1),
            ) {
                CardFigure(allowanceLabel(display), abs(display.amount))
                CardFigure(t("Pengeluaran"), wallet.totalSpent)
                CardFigure(t("Pemasukan"), wallet.totalIncome)
            }
        }
        if (offer != null) LeftoverStrip(offer, ask = wallet.wallet.leftoverMode == null, onLeftover)
        }
    }
}

@Composable
private fun CardName(wallet: WalletBudget, logo: ImageBitmap?, status: String) = Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(Spacing.s2),
) {
    WalletLogo(wallet.wallet.icon, logo)
    Text(
        text = wallet.name,
        modifier = Modifier.weight(1f),
        style = AppTheme.typography.sub,
        fontWeight = FontWeight.SemiBold,
        color = Color.White,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
    StatusBadgeOnCard(status)
}

/** The card as the head of the wallet's own page: the same face, with the balance as the main figure. */
@Composable
fun WalletHead(wallet: WalletBudget, logo: ImageBitmap?, modifier: Modifier = Modifier) {
    val display = getWalletDisplay(wallet)
    val face = walletFace(wallet.id, wallet.wallet.color)
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.group))
            .background(Brush.linearGradient(listOf(face.first, face.second)))
            .clearAndSetSemantics {
                contentDescription = walletLabel(wallet, display, totals = false)
                heading()
            }
            .steadyWhileGrowing()
            .padding(Spacing.s5),
    ) {
        CardName(wallet, logo, display.status)
        Spacer(Modifier.height(Spacing.s2))
        RollingAmount(
            amount = wallet.balance,
            style = AppTheme.typography.large,
            color = if (wallet.balance < 0) CardNegative else Color.White,
            maxLines = Int.MAX_VALUE,
        )
        if (wallet.setAside > 0) {
            Text(t("{0} disisihkan", Money.rupiah(wallet.setAside)), style = AppTheme.typography.foot, color = CardLabel)
        }
        Spacer(Modifier.height(Spacing.s4))
        CardFigure(allowanceLabel(display), abs(display.amount), labelLines = 2)
        Spacer(Modifier.height(Spacing.s1))
        Text(coverage(wallet), style = AppTheme.typography.foot, color = CardLabel)
    }
}

/** What earlier days left over, and what to do with it. */
@Composable
private fun LeftoverStrip(offer: LeftoverOffer, ask: Boolean, onAnswer: (add: Boolean) -> Unit) {
    Column(Modifier.fillMaxWidth().background(CardStrip).padding(horizontal = Spacing.s4, vertical = Spacing.s3)) {
        Text(
            if (offer.yesterdayOnly) t("Kemarin sisa {0}", Money.rupiah(offer.total))
            else t("Sisa {0} dari {1} hari sebelumnya", Money.rupiah(offer.total), offer.days),
            style = AppTheme.typography.foot.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
        )
        if (!ask) return@Column
        if (offer.addable < offer.total) {
            Text(t("Yang bisa ditambah paling banyak {0}.", Money.rupiah(offer.addable)), style = AppTheme.typography.foot, color = CardLabel)
        }
        Spacer(Modifier.height(Spacing.s2))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s2), verticalArrangement = Arrangement.spacedBy(Spacing.s2)) {
            CardButton(t("Simpan")) { onAnswer(false) }
            CardButton(t("Tambah ke hari ini")) { onAnswer(true) }
        }
    }
}

@Composable
private fun CardButton(label: String, onClick: () -> Unit) {
    Box(
        Modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(Radius.control))
            .border(1.dp, CardLabel, RoundedCornerShape(Radius.control))
            .pressClickable(onClick = onClick)
            .padding(horizontal = Spacing.s4),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = AppTheme.typography.foot, fontWeight = FontWeight.SemiBold, color = Color.White)
    }
}

@Composable
private fun CardFigure(label: String, amount: Long, labelLines: Int = 1) {
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s2)) {
        Text(
            label,
            modifier = Modifier.weight(1f),
            style = AppTheme.typography.foot,
            color = CardLabel,
            maxLines = labelLines,
            overflow = TextOverflow.Ellipsis,
        )
        RollingAmount(
            amount = amount,
            style = AppTheme.typography.foot.copy(fontWeight = FontWeight.SemiBold),
            color = Color.White,
            alignEnd = true,
        )
    }
}

/**
 * The badge on a coloured card: "Keluar jatah" gets its own dark plate so it
 * still clears contrast on the gradient, as the web app did.
 */
@Composable
private fun StatusBadgeOnCard(status: String) {
    if (status != STATUS_OVER) {
        StatusBadge(status)
        return
    }
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(Radius.pill))
            .background(CardOverPlate)
            .padding(horizontal = Spacing.s2, vertical = Spacing.s1),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s1),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("\u2197", style = AppTheme.typography.foot, fontWeight = FontWeight.SemiBold, color = Color.White)
        Text(t("Keluar jatah"), style = AppTheme.typography.foot, fontWeight = FontWeight.SemiBold, color = Color.White)
    }
}

private fun coverage(wallet: WalletBudget): String = when {
    wallet.remainingDays > 0 -> t("Cukup {0} hari", wallet.remainingDays)
    wallet.balance > 0 -> t("Hanya cukup untuk hari ini")
    else -> t("Saldo sudah habis")
}

private fun allowanceLabel(display: WalletDisplay): String =
    if (display.amount < 0) t("Keluar jatah hari ini") else t("Sisa jatah hari ini")

private fun walletLabel(wallet: WalletBudget, display: WalletDisplay, totals: Boolean): String {
    val status = when (display.status) {
        STATUS_OVER -> t("Keluar jatah")
        STATUS_EMPTY -> t("Habis")
        STATUS_NEAR -> t("Hampir habis")
        else -> t("Aman")
    }
    return t("{0}, {1}, saldo {2}, ", wallet.name, status, Money.rupiah(wallet.balance)) +
        "${coverage(wallet)}, " +
        (if (wallet.setAside > 0) t("{0} disisihkan", Money.rupiah(wallet.setAside)) + ", " else "") +
        "${allowanceLabel(display)} ${Money.rupiah(abs(display.amount))}" +
        (if (totals) ", " + t("pengeluaran {0}, ", Money.rupiah(wallet.totalSpent)) + t("pemasukan {0}", Money.rupiah(wallet.totalIncome)) else "")
}

/** Lets the slider use the page margins, so a neighbour runs off the screen edge. */
private fun Modifier.bleed(side: Dp): Modifier = if (side == 0.dp) this else layout { measurable, constraints ->
    val extra = side.roundToPx()
    val placeable = measurable.measure(constraints.offset(horizontal = extra * 2))
    layout(placeable.width - extra * 2, placeable.height) { placeable.place(-extra, 0) }
}
