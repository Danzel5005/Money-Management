package com.dompetjatah.app.ui.screens

import com.dompetjatah.app.categoryLabel
import com.dompetjatah.app.t
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow

import androidx.compose.ui.unit.dp
import com.dompetjatah.app.domain.Dates
import com.dompetjatah.app.ui.AppIcon
import com.dompetjatah.app.ui.AutoCaptureUi
import com.dompetjatah.app.ui.Icon
import com.dompetjatah.app.ui.InboxRules
import com.dompetjatah.app.ui.PendingCaptureRow
import com.dompetjatah.app.ui.components.Card
import com.dompetjatah.app.ui.components.OutlineButton
import com.dompetjatah.app.ui.components.PageHeading
import com.dompetjatah.app.ui.components.PrimaryButton
import com.dompetjatah.app.ui.components.SwitchRow
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import com.dompetjatah.app.ui.theme.AppTheme
import com.dompetjatah.app.ui.theme.LocalReduceMotion
import com.dompetjatah.app.ui.theme.Motion
import com.dompetjatah.app.ui.theme.motionDuration
import com.dompetjatah.app.ui.components.Haptic
import com.dompetjatah.app.ui.components.rememberHaptic
import kotlinx.coroutines.launch
import com.dompetjatah.app.ui.theme.Radius
import com.dompetjatah.app.ui.theme.Spacing
import kotlin.math.abs
import com.dompetjatah.app.ui.components.pressClickable

/** Avatar tones, copied from `AVATAR_TONE` in `auto-capture-view.js`. */
private val AVATAR_TONE = mapOf(
    "gopay" to Color(0xFF00AED6),
    "ovo" to Color(0xFF4C3494),
    "dana" to Color(0xFF118EEA),
    "shopeepay" to Color(0xFFEE4D2D),
    "bca" to Color(0xFF0060AF),
    "livin" to Color(0xFFF5A623),
    "brimo" to Color(0xFF0A5AA8),
    "jago" to Color(0xFFF7B500),
    "lain" to Color(0xFF818A83),
)

private val DARK_TEXT_TONES = setOf("gopay", "dana", "shopeepay", "livin", "jago", "lain")

/**
 * Konfirmasi: the auto-capture inbox.
 *
 * Five states, in the same precedence as `renderAutoCaptureView`: onboarding
 * (no permission or no watched app), loading skeleton, read error, empty, list.
 * Swipe right accepts, left ignores, with the same 96dp threshold and the same
 * "claim only after a clearly horizontal move" rule as `inbox-swipe.js`.
 */
@Composable
fun InboxScreen(
    auto: AutoCaptureUi,
    onOpenPermission: () -> Unit,
    onToggleApp: (String) -> Unit,
    onAccept: (PendingCaptureRow) -> Unit,
    onEdit: (PendingCaptureRow) -> Unit,
    onIgnore: (PendingCaptureRow) -> Unit,
    onAcceptAll: () -> Unit,
    onRetry: () -> Unit,
    onOpenSettings: () -> Unit,
    onAddTransaction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AppTheme.colors
    if (!auto.loaded && !auto.loading && auto.error.isEmpty() && !auto.permissionGranted) {
        // Nothing read yet: show the onboarding card rather than a spinner.
        Onboarding(auto, onOpenPermission, onToggleApp, Modifier.fillMaxWidth())
        return
    }
    Column(modifier.fillMaxWidth()) {
        if (auto.error.isNotEmpty()) {
            Card(contentPadding = Spacing.s3) {
                Text(
                    t("Kotak konfirmasi tidak tersedia"),
                    style = AppTheme.typography.body,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.ink,
                )
                Spacer(Modifier.height(Spacing.s2))
                Text(auto.error, style = AppTheme.typography.foot, color = colors.muted)
                Spacer(Modifier.height(Spacing.s3))
                PrimaryButton(t("Coba lagi"), onRetry)
            }
            return
        }
        // A capture moved here from another profile waits even when nothing is watched in this one.
        if (auto.transactions.isEmpty() && (!auto.permissionGranted || auto.enabledApps.isEmpty())) {
            Onboarding(auto, onOpenPermission, onToggleApp, Modifier.fillMaxWidth())
            return
        }
        if (auto.loading && auto.transactions.isEmpty()) {
            Skeleton()
            return
        }
        InboxHeader(auto, onAcceptAll)
        Spacer(Modifier.height(Spacing.s4))
        val groups = InboxRules.groupByDay(auto.transactions, System.currentTimeMillis())
        if (groups.isEmpty()) {
            EmptyInbox(onOpenSettings)
        } else {
            for (group in groups) {
                Text(
                    group.label,
                    modifier = Modifier.semantics { heading() },
                    style = AppTheme.typography.sub,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.text2,
                )
                Spacer(Modifier.height(Spacing.s2))
                for (row in group.items) {
                    key(row.id) {
                        var appeared by remember(row.id) { mutableStateOf(false) }
                        LaunchedEffect(row.id) { appeared = true }
                        val reduce = LocalReduceMotion.current
                        AnimatedVisibility(
                            visible = appeared,
                            enter = fadeIn(tween(motionDuration(Motion.page, reduce))) +
                                slideInVertically(tween(motionDuration(Motion.page, reduce))) { if (reduce) 0 else it / 8 },
                        ) {
                            SwipeableCaptureCard(
                                row = row,
                                onAccept = { onAccept(row) },
                                onEdit = { onEdit(row) },
                                onIgnore = { onIgnore(row) },
                            )
                        }
                    }
                    Spacer(Modifier.height(Spacing.s2))
                }
                Spacer(Modifier.height(Spacing.s3))
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable(role = Role.Button, onClick = onAddTransaction),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                t("Catat transaksi sendiri"),
                style = AppTheme.typography.foot,
                fontWeight = FontWeight.SemiBold,
                color = colors.green,
            )
        }
    }
}

@Composable
private fun InboxHeader(auto: AutoCaptureUi, onAcceptAll: () -> Unit) {
    val colors = AppTheme.colors
    val (incoming, outgoing, count) = InboxRules.totals(auto.transactions)
    val eligible = InboxRules.eligibleForBulk(auto.transactions)
    val heldBack = InboxRules.heldBack(auto.transactions)
    PageHeading(
        t("Perlu dikonfirmasi"),
        if (count > 0) t("{0} transaksi menunggu keputusanmu.", count) else t("Tidak ada yang menunggu."),
    )
    if (count == 0) return
    Card(contentPadding = Spacing.s4) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.s3)) {
            TotalBlock(t("Masuk"), incoming, colors.green, Modifier.weight(1f))
            TotalBlock(t("Keluar"), outgoing, colors.ink, Modifier.weight(1f))
        }
        Spacer(Modifier.height(Spacing.s3))
        if (heldBack.isNotEmpty()) {
            Text(
                t("Cek sendiri {0} transaksi yang belum pasti atau mungkin tercatat dua kali.", heldBack.size),
                style = AppTheme.typography.foot,
                color = colors.text3,
            )
            Spacer(Modifier.height(Spacing.s3))
        }
        if (eligible.isNotEmpty()) PrimaryButton(t("Terima {0} transaksi", eligible.size), onAcceptAll)
    }
}

@Composable
private fun TotalBlock(label: String, amount: Long, ink: Color, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(label, style = AppTheme.typography.foot, color = AppTheme.colors.text3)
        Text(
            com.dompetjatah.app.domain.Money.rupiah(amount),
            style = AppTheme.typography.body.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.SemiBold,
            color = ink,
        )
    }
}

/**
 * The card gesture. The row follows the finger, dims, and only a clearly
 * horizontal drag is claimed, vertical scrolling of the list keeps working.
 */
@Composable
private fun SwipeableCaptureCard(
    row: PendingCaptureRow,
    onAccept: () -> Unit,
    onEdit: () -> Unit,
    onIgnore: () -> Unit,
) {
    val reduce = LocalReduceMotion.current
    val haptic = rememberHaptic()
    val scope = rememberCoroutineScope()
    val threshold = with(LocalDensity.current) { 96.dp.toPx() }
    var dragX by remember(row.id) { mutableFloatStateOf(0f) }
    var armed by remember(row.id) { mutableStateOf(false) }
    Box {
    // What letting go will do, in words, in the room the card leaves behind.
    if (dragX != 0f) {
        val accepting = dragX > 0
        val colors = AppTheme.colors
        val ink = if (accepting) colors.green else colors.red
        Row(
            Modifier
                .matchParentSize()
                .clip(RoundedCornerShape(Radius.group))
                .background(if (accepting) colors.greenPale else colors.dangerPale)
                .padding(horizontal = Spacing.s4)
                .clearAndSetSemantics { },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (accepting) Arrangement.Start else Arrangement.End,
        ) {
            Text(
                if (accepting) t("Konfirmasi") else t("Abaikan"),
                style = AppTheme.typography.foot,
                fontWeight = if (armed) FontWeight.Bold else FontWeight.Medium,
                color = ink,
            )
        }
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { translationX = dragX }
            .pointerInput(row.id) {
                var dx = 0f
                var claimed = false
                detectHorizontalDragGestures(
                    onDragStart = { dx = 0f; claimed = false },
                    onHorizontalDrag = { change, amount ->
                        dx += amount
                        if (!claimed && abs(dx) > 12f * density) claimed = true
                        if (claimed) {
                            change.consume()
                            dragX = dx
                            val nowArmed = abs(dx) >= threshold
                            if (nowArmed && !armed) haptic.performHapticFeedback(Haptic.tap)
                            armed = nowArmed
                        }
                    },
                    onDragEnd = {
                        val accepted = claimed && abs(dx) >= threshold
                        if (accepted) {
                            haptic.performHapticFeedback(Haptic.confirm)
                            if (dx > 0) onAccept() else onIgnore()
                        }
                        dx = 0f
                        claimed = false
                        armed = false
                        if (reduce) {
                            dragX = 0f
                        } else {
                            val start = dragX
                            scope.launch {
                                Animatable(start).animateTo(0f, Motion.sheetSpring) { dragX = value }
                            }
                        }
                    },
                    onDragCancel = {
                        dx = 0f
                        claimed = false
                        armed = false
                        if (reduce) {
                            dragX = 0f
                        } else {
                            val start = dragX
                            scope.launch {
                                Animatable(start).animateTo(0f, Motion.sheetSpring) { dragX = value }
                            }
                        }
                    },
                )
            },
    ) {
        CaptureCard(row, onAccept, onEdit, onIgnore)
    }
    }
}


@Composable
private fun CaptureCard(
    row: PendingCaptureRow,
    onAccept: () -> Unit,
    onEdit: () -> Unit,
    onIgnore: () -> Unit,
) {
    val colors = AppTheme.colors
    val provider = row.provider()
    val tone = AVATAR_TONE[provider.tone] ?: AVATAR_TONE.getValue("lain")
    val foreground = if (DARK_TEXT_TONES.contains(provider.tone)) Color(0xFF101B14) else Color.White
    val posted = java.util.Calendar.getInstance().apply { timeInMillis = row.postedAt }

    Card(contentPadding = Spacing.s3) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(Radius.control))
                    .background(tone),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    provider.initial,
                    style = AppTheme.typography.sub,
                    fontWeight = FontWeight.ExtraBold,
                    color = foreground,
                )
            }
            Spacer(Modifier.size(Spacing.s3))
            Column(Modifier.weight(1f)) {
                Text(
                    row.merchant?.takeIf { it.isNotBlank() } ?: provider.label,
                    style = AppTheme.typography.body,
                    fontWeight = FontWeight.Medium,
                    color = colors.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(Spacing.s1))
                val time = Dates.timeLabel(posted.get(java.util.Calendar.HOUR_OF_DAY), posted.get(java.util.Calendar.MINUTE))
                Text(
                    "${provider.label} \u00B7 $time \u00B7 ${categoryLabel(row.suggestedCategory ?: "Lainnya")}",
                    style = AppTheme.typography.foot,
                    color = colors.text3,
                )
                // Only what asks for a second look; a sure one needs no label.
                val warning = when {
                    row.possibleDuplicate -> t("Mungkin tercatat dua kali")
                    row.needsAmount -> t("Nominal tidak ada di notifikasi")
                    row.confidence < 60 -> row.confidenceLabel()
                    else -> null
                }
                if (warning != null) {
                    Spacer(Modifier.height(Spacing.s1))
                    Chip(warning, colors.warnPale, colors.warnInk)
                }
            }
            Spacer(Modifier.size(Spacing.s2))
            Text(
                InboxRules.signedAmount(row),
                style = AppTheme.typography.body.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.SemiBold,
                color = if (row.type == "income") colors.green else colors.ink,
                textAlign = TextAlign.End,
            )
        }
        Spacer(Modifier.height(Spacing.s3))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.s2)) {
            ActionButton(t("Konfirmasi"), colors.green, colors.greenPale, colors.greenLine, Modifier.weight(1.3f), onAccept)
            ActionButton(t("Ubah"), colors.text2, colors.field, colors.fieldLine, Modifier.weight(1f), onEdit)
            ActionButton(t("Abaikan"), colors.red, colors.field, colors.fieldLine, Modifier.weight(1f), onIgnore)
        }
    }
}

@Composable
private fun Chip(label: String, background: Color, ink: Color) {
    Text(
        label,
        modifier = Modifier
            .clip(RoundedCornerShape(Radius.pill))
            .background(background)
            .padding(horizontal = Spacing.s2, vertical = Spacing.s1),
        style = AppTheme.typography.foot,
        fontWeight = FontWeight.SemiBold,
        color = ink,
    )
}

@Composable
private fun ActionButton(
    label: String,
    ink: Color,
    background: Color,
    border: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(Radius.control))
            .background(background)
            .border(1.dp, border, RoundedCornerShape(Radius.control))
            .pressClickable(onClick = onClick)
            .padding(horizontal = Spacing.s1),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = AppTheme.typography.foot, fontWeight = FontWeight.SemiBold, color = ink, maxLines = 1)
    }
}

@Composable
private fun Skeleton() {
    val colors = AppTheme.colors
    val reduce = LocalReduceMotion.current
    val transition = rememberInfiniteTransition(label = "skeleton")
    val pulse by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0.55f,
        animationSpec = infiniteRepeatable(
            animation = tween(700, easing = Motion.easeOut),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "skeletonPulse",
    )
    val blockAlpha = if (reduce) 1f else pulse
    Column {
        Text(
            t("Memuat transaksi menunggu konfirmasi."),
            style = AppTheme.typography.foot,
            color = colors.muted,
        )
        Spacer(Modifier.height(Spacing.s3))
        repeat(3) {
            val block = colors.surface3.copy(alpha = blockAlpha)
            Card(contentPadding = Spacing.s3) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(40.dp).clip(RoundedCornerShape(Radius.control)).background(block))
                    Spacer(Modifier.size(Spacing.s3))
                    Column(Modifier.weight(1f)) {
                        Box(Modifier.fillMaxWidth(0.46f).height(9.dp).clip(RoundedCornerShape(6.dp)).background(block))
                        Spacer(Modifier.height(Spacing.s2))
                        Box(Modifier.fillMaxWidth().height(9.dp).clip(RoundedCornerShape(6.dp)).background(block))
                    }
                }
            }
            Spacer(Modifier.height(Spacing.s2))
        }
    }
}

@Composable
private fun EmptyInbox(onOpenSettings: () -> Unit) {
    val colors = AppTheme.colors
    Card(contentPadding = Spacing.s6) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier.size(56.dp).clip(CircleShape).background(colors.greenPale),
                contentAlignment = Alignment.Center,
            ) {
                Icon(AppIcon.Check, size = 30.dp, color = colors.green)
            }
            Spacer(Modifier.height(Spacing.s3))
            Text(
                t("Semua sudah beres"),
                style = AppTheme.typography.body,
                fontWeight = FontWeight.SemiBold,
                color = colors.ink,
            )
            Spacer(Modifier.height(Spacing.s2))
            Text(
                t("Transaksi dari notifikasi yang kamu aktifkan akan muncul di sini untuk dikonfirmasi."),
                style = AppTheme.typography.foot,
                color = colors.muted,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(Spacing.s3))
            PrimaryButton(t("Atur aplikasi yang dipantau"), onOpenSettings)
        }
    }
}

/** Onboarding: what is read, stored and never sent. Copy is verbatim. */
@Composable
private fun Onboarding(
    auto: AutoCaptureUi,
    onOpenPermission: () -> Unit,
    onToggleApp: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AppTheme.colors
    Column(modifier) {
        Card(contentPadding = Spacing.s5) {
            Text(
                t("Catat dari notifikasi, tetap kamu yang putuskan"),
                modifier = Modifier.semantics { heading() },
                style = AppTheme.typography.title,
                color = colors.ink,
            )
            Spacer(Modifier.height(Spacing.s2))
            Text(
                t("Dompet DEN bisa membaca notifikasi transaksi dari aplikasi bank dan dompet digital ") +
                    t("yang kamu pilih, lalu menaruhnya di halaman Konfirmasi."),
                style = AppTheme.typography.foot,
                color = colors.muted,
            )
            Spacer(Modifier.height(Spacing.s3))
            for ((title, body) in listOf(
                t("Tidak pernah otomatis tercatat.") to t(" Setiap transaksi harus kamu terima, ubah, atau abaikan."),
                t("Diproses di HP-mu.") to t(" Isi notifikasi tidak dikirim ke server mana pun."),
                t("Hanya dari aplikasi pilihanmu.") to t(" Aplikasi lain diabaikan."),
                t("Bisa dicabut kapan saja") to t(" lewat pengaturan akses notifikasi Android."),
            )) {
                Text(
                    buildAnnotatedString {
                        withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = colors.ink)) { append(title) }
                        append(body)
                    },
                    modifier = Modifier.padding(bottom = Spacing.s2),
                    style = AppTheme.typography.sub,
                    color = colors.text2,
                )
            }
            Spacer(Modifier.height(Spacing.s2))
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Radius.control))
                    .background(colors.surface2)
                    .border(1.dp, colors.line, RoundedCornerShape(Radius.control))
                    .padding(Spacing.s3),
            ) {
                Column {
                    Text(
                        t("Yang penting diketahui"),
                        style = AppTheme.typography.foot,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.ink,
                    )
                    Spacer(Modifier.height(Spacing.s1))
                    Text(
                        t("Akses notifikasi diberikan Android untuk seluruh notifikasi HP, bukan hanya ") +
                            t("aplikasi yang kamu pilih. Dompet DEN menyaring sendiri dan hanya memproses ") +
                            t("notifikasi dari aplikasi yang kamu aktifkan."),
                        style = AppTheme.typography.foot,
                        color = colors.muted,
                    )
                }
            }
            Spacer(Modifier.height(Spacing.s3))
            if (auto.permissionGranted) {
                OutlineButton(t("Kelola akses notifikasi"), onOpenPermission)
            } else {
                PrimaryButton(t("Buka akses notifikasi"), onOpenPermission)
            }
            Spacer(Modifier.height(Spacing.s2))
            Text(
                if (auto.permissionGranted) t("Akses sudah aktif. Pilih aplikasi yang dipantau di bawah ini.")
                else t("Aplikasi yang dipantau bisa diubah kapan saja di Pengaturan."),
                modifier = Modifier.fillMaxWidth(),
                style = AppTheme.typography.foot,
                color = colors.muted,
                textAlign = TextAlign.Center,
            )
        }
        Spacer(Modifier.height(Spacing.s3))
        Card(contentPadding = Spacing.s5) {
            Text(
                t("Aplikasi yang dipantau"),
                style = AppTheme.typography.body,
                fontWeight = FontWeight.SemiBold,
                color = colors.ink,
            )
            Spacer(Modifier.height(Spacing.s1))
            Text(t("Pilih aplikasi yang notifikasinya ingin dibaca."), style = AppTheme.typography.foot, color = colors.muted)
            Spacer(Modifier.height(Spacing.s2))
            AppList(auto.apps.map { com.dompetjatah.app.ui.MonitoredAppRow(it.packageName, it.label, it.enabled) }, onToggleApp)
        }
    }
}

@Composable
private fun AppList(apps: List<com.dompetjatah.app.ui.MonitoredAppRow>, onToggle: (String) -> Unit) {
    val colors = AppTheme.colors
    for (app in apps) {
        val provider = com.dompetjatah.app.ui.CAPTURE_PROVIDERS.firstOrNull { it.packageName == app.packageName }
        val tone = AVATAR_TONE[provider?.tone ?: "lain"] ?: AVATAR_TONE.getValue("lain")
        SwitchRow(app.label, app.enabled, { onToggle(app.packageName) }, leading = {
            Box(
                modifier = Modifier.size(28.dp).clip(RoundedCornerShape(Radius.small)).background(tone),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    provider?.initial ?: "?",
                    style = AppTheme.typography.foot,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (DARK_TEXT_TONES.contains(provider?.tone)) Color(0xFF101B14) else Color.White,
                )
            }
        })
    }
}