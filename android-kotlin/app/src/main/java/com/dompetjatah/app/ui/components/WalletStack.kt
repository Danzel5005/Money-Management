package com.dompetjatah.app.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.dompetjatah.app.domain.Money
import com.dompetjatah.app.domain.WalletBudget
import com.dompetjatah.app.domain.getWalletDisplay
import com.dompetjatah.app.ui.theme.AppTheme
import com.dompetjatah.app.ui.theme.Motion
import com.dompetjatah.app.ui.theme.Radius
import com.dompetjatah.app.ui.theme.Spacing

/**
 * "Dompet saya": one card per wallet, collapsed into a stack that fans open.
 *
 * Behaviour, order and copy are ported from `walletStack()`:
 * collapsed shows the selected wallet with up to three peeks behind it, tapping
 * fans every card open, the last card carries the allowance detail, and picking
 * one makes it the front card again.
 */
@Composable
fun WalletStack(
    wallets: List<WalletBudget>,
    homeWalletId: String,
    expanded: Boolean,
    onOpen: () -> Unit,
    onPick: (String) -> Unit,
    modifier: Modifier = Modifier,
    frame: StackFrame? = null,
) {
    if (wallets.isEmpty()) return
    val colors = AppTheme.colors
    val byId = wallets.associateBy { it.id }
    val front = if (homeWalletId != "all" && byId.containsKey(homeWalletId)) {
        byId.getValue(homeWalletId)
    } else {
        wallets.first()
    }
    val ordered = listOf(front) + wallets.filter { it.id != front.id }
    val extra = (ordered.size - 4).coerceAtLeast(0)
    val multi = ordered.size > 1

    Column(modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = Spacing.s3, start = Spacing.s1, end = Spacing.s1),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Dompet saya",
                style = AppTheme.typography.title,
                fontWeight = FontWeight.Bold,
                color = colors.ink,
                letterSpacing = (-0.4).sp,
            )
            Text(
                text = "${ordered.size} dompet" + if (extra > 0) " \u00B7 +$extra" else "",
                style = AppTheme.typography.foot,
                color = colors.text3,
            )
        }

        Box(modifier = Modifier.fillMaxWidth()) {
            if (expanded && multi) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = Spacing.s4),
                ) {
                    ordered.forEachIndexed { index, wallet ->
                        FanCard(
                            wallet = wallet,
                            isFront = wallet.id == front.id,
                            isLast = index == ordered.lastIndex,
                            onClick = { onPick(wallet.id) },
                        )
                    }
                }
            } else if (multi && frame != null) {
                ScrollWalletStack(
                    wallets = ordered,
                    front = front,
                    frame = frame,
                    onOpen = onOpen,
                    onPick = onPick,
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = if (multi) 30.dp else 0.dp),
                ) {
                    // Decorative plates: geometry only, never focusable.
                    if (multi) {
                        val peeks = ordered.drop(1).take(3)
                        for ((depth, wallet) in peeks.withIndex()) {
                            val level = depth + 1
                            val face = walletFace(wallet.id)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1.7f)
                                    .offset(y = (-10 * level).dp)
                                    .zIndex((4 - level).toFloat())
                                    .drawBehind {
                                        drawRoundRect(
                                            brush = Brush.linearGradient(
                                                listOf(face.first, face.second),
                                                start = Offset.Zero,
                                                end = Offset(size.width, size.height),
                                            ),
                                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(
                                                Radius.group.toPx(),
                                                Radius.group.toPx(),
                                            ),
                                        )
                                    },
                            )
                        }
                    }
                    FrontCard(
                        wallet = front,
                        multi = multi,
                        onClick = if (multi) onOpen else ({ onPick(front.id) }),
                    )
                }
            }
        }
    }
}

/**
 * Where the scroll stack lives: the page's scroll, the line under the top bar, and
 * the balance card it must never cover.
 *
 * Positions are measured against the scrolling content itself, not the screen, so
 * they are the same number at any scroll offset and cannot jump mid-fling.
 */
@Stable
class StackFrame(val scroll: ScrollState) {
    /** The page's content column; its top is scroll offset zero. */
    var content: LayoutCoordinates? = null

    /** Bottom of the top bar, in pixels from the top of the page. */
    var barBottom by mutableFloatStateOf(0f)

    /** Bottom of the "Total saldo" card, in content pixels. */
    var balanceBottom by mutableFloatStateOf(Float.NEGATIVE_INFINITY)

    fun topOf(child: LayoutCoordinates): Float? =
        content?.takeIf { it.isAttached && child.isAttached }?.localPositionOf(child, Offset.Zero)?.y
}

/**
 * Scroll stack: each card pins under the top bar as the page scrolls and the next
 * card piles on top, leaving a strip with the covered card's name above it. At
 * most two strips show. The geometry lives in [StackMath] and is read only inside
 * `graphicsLayer` / draw, so scrolling never recomposes, and touches follow the
 * cards because the layer moves their hit area too.
 */
@Composable
private fun ScrollWalletStack(
    wallets: List<WalletBudget>,
    front: WalletBudget,
    frame: StackFrame,
    onOpen: () -> Unit,
    onPick: (String) -> Unit,
) {
    val density = LocalDensity.current
    val gap = Spacing.s3
    // Grows with the text so the name in the strip is never cut.
    val peek = maxOf(16.dp, with(density) { AppTheme.typography.min.lineHeight.toDp() })
    var stackTop by remember { mutableFloatStateOf(Float.NaN) }

    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val cardHeight = maxWidth / 1.7f
        val math = remember(stackTop, cardHeight, peek, wallets.size, frame.barBottom, frame.balanceBottom, density) {
            if (stackTop.isNaN()) null else with(density) {
                val peekPx = peek.toPx()
                StackMath(
                    stackTop = stackTop,
                    stride = (cardHeight + gap).toPx(),
                    count = wallets.size,
                    // Room for both strips between the bar and the front card.
                    pin = frame.barBottom + Spacing.s2.toPx() + peekPx * StackMath.MAX_BEHIND,
                    peek = peekPx,
                    guardBottom = frame.balanceBottom,
                )
            }
        }
        Column(
            Modifier
                .fillMaxWidth()
                .onGloballyPositioned { coords -> frame.topOf(coords)?.let { stackTop = it } },
        ) {
            wallets.forEachIndexed { index, wallet ->
                val isFront = wallet.id == front.id
                val display = getWalletDisplay(wallet)
                val shape = RoundedCornerShape(Radius.group)
                val covered = { math?.depth(index, frame.scroll.value.toFloat())?.coerceAtMost(1f) ?: 0f }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(cardHeight)
                        .zIndex(index.toFloat())
                        .graphicsLayer {
                            val m = math ?: return@graphicsLayer
                            val scroll = frame.scroll.value.toFloat()
                            translationY = m.translation(index, scroll)
                            val scale = m.scale(index, scroll)
                            scaleX = scale
                            scaleY = scale
                            alpha = m.alpha(index, scroll)
                            transformOrigin = TransformOrigin(0.5f, 0f)
                            this.shape = shape
                            clip = true
                        }
                        .drawWithContent {
                            drawContent()
                            val dim = math?.dim(index, frame.scroll.value.toFloat()) ?: 0f
                            if (dim > 0f) drawRect(Color.Black, alpha = dim)
                        },
                ) {
                    WalletCardFace(
                        wallet = wallet,
                        label = walletCardLabel(
                            wallet,
                            display,
                            if (isFront) ". Ketuk untuk melihat semua dompet." else "",
                        ),
                        // The full content gives way to the strip as the card is covered.
                        contentAlpha = { (1f - (covered() - 0.6f) / 0.3f).coerceIn(0f, 1f) },
                        onClick = { if (isFront) onOpen() else onPick(wallet.id) },
                    )
                    if (index != wallets.lastIndex) {
                        Text(
                            text = wallet.name,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(peek)
                                .graphicsLayer { alpha = ((covered() - 0.7f) / 0.3f).coerceIn(0f, 1f) }
                                .clearAndSetSemantics { }
                                .padding(horizontal = Spacing.s4),
                            style = AppTheme.typography.min,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (index != wallets.lastIndex) Spacer(Modifier.height(gap))
            }
        }
    }
}

@Composable
private fun WalletCardFace(wallet: WalletBudget, label: String, contentAlpha: () -> Float, onClick: () -> Unit) {
    val display = getWalletDisplay(wallet)
    val face = walletFace(wallet.id)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(Radius.group))
            .background(Brush.linearGradient(listOf(face.first, face.second)))
            .pressClickable(onClick = onClick)
            .semantics { contentDescription = label }
            .graphicsLayer { alpha = contentAlpha() }
            .padding(Spacing.s4),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(Spacing.s1),
            ) {
                Text(
                    text = wallet.name,
                    style = AppTheme.typography.sub,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = Money.rupiah(wallet.balance),
                    style = AppTheme.typography.title.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    color = if (wallet.balance < 0) Color(0xFFFFD9D4) else Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Monogram(wallet.name)
        }
        Spacer(Modifier.weight(1f))
        CardFoot(wallet, display)
    }
}

@Composable
private fun FrontCard(wallet: WalletBudget, multi: Boolean, onClick: () -> Unit) {
    val display = getWalletDisplay(wallet)
    val face = walletFace(wallet.id)
    val label = walletCardLabel(wallet, display, if (multi) ". Ketuk untuk melihat semua dompet." else "")
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1.7f)
            .zIndex(5f)
            .clip(RoundedCornerShape(Radius.group))
            .background(Brush.linearGradient(listOf(face.first, face.second)))
            .pressClickable(onClick = onClick, haptic = true)
            .semantics { contentDescription = label }
            .padding(Spacing.s4),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(Spacing.s1),
            ) {
                Text(
                    text = wallet.name,
                    style = AppTheme.typography.sub,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = Money.rupiah(wallet.balance),
                    style = AppTheme.typography.title.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    color = if (wallet.balance < 0) Color(0xFFFFD9D4) else Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Monogram(wallet.name)
        }
        Spacer(Modifier.weight(1f))
        CardFoot(wallet, display)
    }
}

@Composable
private fun FanCard(wallet: WalletBudget, isFront: Boolean, isLast: Boolean, onClick: () -> Unit) {
    val display = getWalletDisplay(wallet)
    val face = walletFace(wallet.id)
    val label = walletCardLabel(wallet, display, if (isFront) ", terpilih, semua dompet terbuka" else "")
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = if (isLast) 0.dp else 0.dp)
            .clip(RoundedCornerShape(Radius.group))
            .background(Brush.linearGradient(listOf(face.first, face.second)))
            .pressClickable(onClick = onClick, haptic = true)
            .semantics { contentDescription = label }
            .animateContentSize(tween(Motion.base)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 86.dp)
                .padding(horizontal = Spacing.s4, vertical = Spacing.s3),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(Spacing.s1),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = wallet.name,
                        modifier = Modifier.weight(1f, fill = false),
                        style = AppTheme.typography.body,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.size(Spacing.s2))
                    Text(
                        text = Money.rupiah(wallet.balance),
                        style = AppTheme.typography.body.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = if (wallet.balance < 0) Color(0xFFFFD9D4) else Color.White,
                    )
                }
                Totals(wallet)
            }
            Spacer(Modifier.size(Spacing.s3))
            Monogram(wallet.name)
        }
        if (isLast) {
            Column(
                modifier = Modifier.padding(start = Spacing.s4, end = Spacing.s4, bottom = Spacing.s4),
                verticalArrangement = Arrangement.spacedBy(Spacing.s1),
            ) {
                FootText(wallet, display)
                StatusBadgeOnCard(display.status)
            }
        }
    }
}

@Composable
private fun Monogram(name: String) {
    val letters = run {
        val words = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        val raw = if (words.size > 1) "${words[0][0]}${words[1][0]}" else (words.firstOrNull() ?: "?").take(2)
        raw.uppercase()
    }
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(Radius.control))
            .background(Color(0xF2FFFFFF)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = letters,
            style = AppTheme.typography.foot,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF1B3A29),
            letterSpacing = 0.2.sp,
        )
    }
}

@Composable
private fun Totals(wallet: WalletBudget) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s2),
    ) {
        TotalItem("Pengeluaran", wallet.totalSpent, Modifier.weight(1f))
        TotalItem("Pemasukan", wallet.totalIncome, Modifier.weight(1f))
    }
}

@Composable
private fun TotalItem(label: String, amount: Long, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(Spacing.s1)) {
        Text(label, style = AppTheme.typography.min, color = Color(0xFFE8EFEB), maxLines = 1)
        Text(
            text = Money.rupiah(amount),
            style = AppTheme.typography.min.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun CardFoot(wallet: WalletBudget, display: com.dompetjatah.app.domain.WalletDisplay) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s2)) {
        Totals(wallet)
        FootText(wallet, display)
        StatusBadgeOnCard(display.status)
    }
}

@Composable
private fun FootText(wallet: WalletBudget, display: com.dompetjatah.app.domain.WalletDisplay) {
    val allowanceLeft = if (display.isBalanceLimited) wallet.balance else wallet.remainingToday
    Row(
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "Cukup ",
            style = AppTheme.typography.foot,
            color = Color(0xFFE8EFEB),
        )
        Text(
            text = "${wallet.remainingDays} hari",
            style = AppTheme.typography.foot.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
        )
        Text(
            text = " \u00B7 sisa jatah ",
            style = AppTheme.typography.foot,
            color = Color(0xFFE8EFEB),
        )
        Text(
            text = Money.rupiah(allowanceLeft),
            style = AppTheme.typography.foot.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
        )
    }
}

/**
 * The badge on a coloured card: "Keluar jatah" gets its own dark plate so it
 * still clears contrast on the gradient, as the web app did.
 */
@Composable
private fun StatusBadgeOnCard(status: String) {
    if (status == "over") {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(Radius.pill))
                .background(Color(0xFF59221F))
                .padding(horizontal = Spacing.s2, vertical = Spacing.s1),
            horizontalArrangement = Arrangement.spacedBy(Spacing.s1),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("\u2197", style = AppTheme.typography.foot, fontWeight = FontWeight.Bold, color = Color.White)
            Text(
                "Keluar jatah",
                style = AppTheme.typography.foot,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
            )
        }
        return
    }
    StatusBadge(status, Modifier.clip(RoundedCornerShape(Radius.pill)))
}

/** Six gradients, assigned by hashing the id so a wallet keeps its colour. */
@Composable
fun walletFace(id: String): Pair<Color, Color> {
    var hash = 0
    for (character in id) hash = (hash * 31 + character.code) and 0x7FFFFFFF
    val faces = AppTheme.colors.walletFaces
    return faces[hash % faces.size]
}

private fun walletCardLabel(
    wallet: WalletBudget,
    display: com.dompetjatah.app.domain.WalletDisplay,
    suffix: String,
): String {
    val allowanceLeft = if (display.isBalanceLimited) wallet.balance else wallet.remainingToday
    val statusText = when (display.status) {
        "over" -> "Keluar jatah"
        "empty" -> "Habis"
        "near" -> "Hampir habis"
        else -> "Aman"
    }
    return "${wallet.name}, saldo ${Money.rupiah(wallet.balance)}, " +
        "total pengeluaran ${Money.rupiah(wallet.totalSpent)}, " +
        "total pemasukan ${Money.rupiah(wallet.totalIncome)}, " +
        "cukup ${wallet.remainingDays} hari, sisa jatah ${Money.rupiah(allowanceLeft)}, $statusText$suffix"
}
