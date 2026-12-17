package com.dompetjatah.app.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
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
    scrollState: ScrollState? = null,
    viewportTop: () -> Float = { 0f },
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
            } else if (multi && scrollState != null) {
                ScrollWalletStack(
                    wallets = ordered,
                    front = front,
                    scrollState = scrollState,
                    viewportTop = viewportTop,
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
 * Scroll stack: each card pins under the top bar as the page scrolls and the
 * next card piles on top. Position, scale and dim are read inside
 * `graphicsLayer` / `draw`, so scrolling never recomposes. Translation stops at
 * the last card's offset so the stack releases and content below scrolls
 * normally. Max three layers are visible; deeper cards are hidden.
 */
@Composable
private fun ScrollWalletStack(
    wallets: List<WalletBudget>,
    front: WalletBudget,
    scrollState: ScrollState,
    viewportTop: () -> Float,
    onOpen: () -> Unit,
    onPick: (String) -> Unit,
) {
    val density = LocalDensity.current
    val gap = Spacing.s3
    val gapPx = with(density) { gap.toPx() }
    val peekPx = with(density) { 12.dp.toPx() }
    // K = viewport top + stack content y; constant while only the content scrolls.
    var stackK by remember { mutableFloatStateOf(Float.NaN) }

    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val cardHeight = maxWidth / 1.7f
        val stride = with(density) { cardHeight.toPx() } + gapPx
        val lastIndex = wallets.lastIndex
        val hiddenBefore by remember(stride, lastIndex) {
            derivedStateOf {
                if (stackK.isNaN()) 0 else {
                    val contentTop = stackK - viewportTop()
                    val lastTop = contentTop + lastIndex * stride
                    val s = scrollState.value.toFloat().coerceAtMost(lastTop)
                    (((s - contentTop) / stride).toInt()).coerceIn(0, lastIndex) - 2
                }
            }
        }
        Column(
            Modifier
                .fillMaxWidth()
                .onGloballyPositioned { coords ->
                    if (coords.isAttached) stackK = coords.positionInRoot().y + scrollState.value
                },
        ) {
            wallets.forEachIndexed { index, wallet ->
                val isFront = wallet.id == front.id
                val display = getWalletDisplay(wallet)
                val label = walletCardLabel(
                    wallet,
                    display,
                    if (isFront) ". Ketuk untuk melihat semua dompet." else "",
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(cardHeight)
                        .zIndex(index.toFloat())
                        .graphicsLayer {
                            val k = stackK
                            val contentTop = if (k.isNaN()) 0f else k - viewportTop()
                            val top = contentTop + index * stride
                            val lastTop = contentTop + lastIndex * stride
                            val s = scrollState.value.toFloat()
                            val dy = (s - top).coerceIn(0f, (lastTop - top).coerceAtLeast(0f))
                            val lvl = level(s.coerceAtMost(lastTop), top, stride)
                            translationY = dy + peekPx * lvl
                            val scale = 1f - 0.04f * lvl
                            scaleX = scale
                            scaleY = scale
                            transformOrigin = TransformOrigin(0.5f, 0f)
                        }
                        .drawWithContent {
                            if (index <= hiddenBefore) return@drawWithContent
                            drawContent()
                            val k = stackK
                            val contentTop = if (k.isNaN()) 0f else k - viewportTop()
                            val top = contentTop + index * stride
                            val lastTop = contentTop + lastIndex * stride
                            val lvl = level(scrollState.value.toFloat().coerceAtMost(lastTop), top, stride)
                            if (lvl > 0f) drawRect(Color.Black, alpha = 0.07f * lvl)
                        },
                ) {
                    // Cards deeper than two layers are covered: skip them so TalkBack
                    // and touch never reach them.
                    if (index > hiddenBefore) {
                        WalletCardFace(
                            wallet = wallet,
                            label = label,
                            onClick = { if (isFront) onOpen() else onPick(wallet.id) },
                        )
                    }
                }
                if (index != lastIndex) Spacer(Modifier.height(gap))
            }
        }
    }
}

/**
 * Depth of a card under the pinned front: 0 when it is still in flow, up to 2
 * while it is covered. Past 2 the card is hidden (not composed).
 */
private fun level(scroll: Float, top: Float, stride: Float): Float =
    ((scroll - top) / stride).coerceIn(0f, 2f)

@Composable
private fun WalletCardFace(wallet: WalletBudget, label: String, onClick: () -> Unit) {
    val display = getWalletDisplay(wallet)
    val face = walletFace(wallet.id)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(Radius.group))
            .background(Brush.linearGradient(listOf(face.first, face.second)))
            .clickable(role = Role.Button, onClick = onClick)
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
            .clickable(role = Role.Button, onClick = onClick)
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
            .clickable(role = Role.Button, onClick = onClick)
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
