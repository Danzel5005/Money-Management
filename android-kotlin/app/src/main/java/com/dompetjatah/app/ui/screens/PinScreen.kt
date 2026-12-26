package com.dompetjatah.app.ui.screens

import android.app.Activity
import android.app.KeyguardManager
import android.os.CancellationSignal
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.withResumed
import com.dompetjatah.app.data.LockRules
import com.dompetjatah.app.native.Fingerprint
import com.dompetjatah.app.t
import com.dompetjatah.app.ui.LockUi
import com.dompetjatah.app.ui.PinTask
import com.dompetjatah.app.ui.components.Haptic
import com.dompetjatah.app.ui.components.SettingsActionButton
import com.dompetjatah.app.ui.components.pressClickable
import com.dompetjatah.app.ui.components.rememberHaptic
import com.dompetjatah.app.ui.theme.AppTheme
import com.dompetjatah.app.ui.theme.Spacing
import kotlinx.coroutines.delay

/** Covers the whole app: the lock itself, and making, changing or turning off the PIN. */
@Composable
fun PinScreen(
    lock: LockUi,
    task: PinTask,
    waitLeft: () -> Long,
    onCheck: (String) -> Unit,
    onSave: (String) -> Unit,
    onUnlock: () -> Unit,
    onForgot: () -> Unit,
    onCancel: () -> Unit,
    /** The other profiles, offered on the lock itself. */
    switch: @Composable (Modifier) -> Unit = {},
) {
    val colors = AppTheme.colors
    val context = LocalContext.current
    val activity = context as? Activity
    val haptic = rememberHaptic()
    val focus = LocalFocusManager.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val creating = task is PinTask.Create
    // Plain remember: a half-typed PIN must not end up in saved state.
    var typed by remember(task, lock.attempts) { mutableStateOf("") }
    var first by remember(task) { mutableStateOf<String?>(null) }
    var mismatch by remember(task) { mutableStateOf(false) }
    var wait by remember { mutableLongStateOf(waitLeft()) }
    val phoneLock = remember(lock.shown) { Fingerprint.phoneHasLock(context) }

    // A keyboard starts here, not on the covered app behind.
    val keys = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        focus.clearFocus(force = true)
        keys.requestFocus()
    }
    LaunchedEffect(lock.attempts, lock.shown) {
        wait = waitLeft()
        while (wait > 0) {
            delay(500)
            wait = waitLeft()
        }
    }

    val withFingerprint = task == PinTask.Unlock && lock.fingerprint && lock.fingerprintReady && activity != null
    var asks by remember { mutableStateOf(0) }
    if (withFingerprint) {
        var signal by remember { mutableStateOf<CancellationSignal?>(null) }
        LaunchedEffect(lock.shown, asks) {
            signal?.cancel()
            val next = CancellationSignal().also { signal = it }
            lifecycle.withResumed { Fingerprint.ask(activity!!, next, onUnlock) }
        }
        DisposableEffect(Unit) { onDispose { signal?.cancel() } }
    }
    val confirmPhone = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == Activity.RESULT_OK) onForgot()
    }
    BackHandler { if (task == PinTask.Unlock) activity?.moveTaskToBack(true) else onCancel() }

    fun press(digit: Char) {
        if (lock.checking || wait > 0 || typed.length >= LockRules.PIN_LENGTH) return
        haptic.performHapticFeedback(Haptic.tap)
        mismatch = false
        typed += digit
        if (typed.length < LockRules.PIN_LENGTH) return
        val earlier = first
        when {
            !creating -> onCheck(typed)
            earlier == null -> { first = typed; typed = "" }
            earlier == typed -> onSave(typed)
            else -> { first = null; typed = ""; mismatch = true; haptic.performHapticFeedback(Haptic.confirm) }
        }
    }

    val title = when {
        creating && first != null -> t("Ulangi PIN baru")
        creating -> t("Buat PIN 6 angka")
        task == PinTask.Unlock -> t("Masukkan PIN")
        else -> t("Masukkan PIN sekarang")
    }
    val seconds = (wait + 999) / 1000
    val message = when {
        wait > 0 -> t("Terlalu banyak salah. Tunggu {0}.", "%d:%02d".format(seconds / 60, seconds % 60))
        mismatch -> t("PIN tidak sama. Mulai lagi.")
        lock.wrong && typed.isEmpty() -> t("PIN salah. Coba lagi.")
        else -> ""
    }

    val header: @Composable () -> Unit = {
        Column(Modifier.widthIn(max = 320.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                title,
                modifier = Modifier.semantics { heading() },
                style = AppTheme.typography.title,
                fontWeight = FontWeight.Bold,
                color = colors.ink,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(Spacing.s4))
            Row(
                Modifier.clearAndSetSemantics { contentDescription = t("{0} dari 6 angka terisi", typed.length) },
                horizontalArrangement = Arrangement.spacedBy(Spacing.s3),
            ) {
                repeat(LockRules.PIN_LENGTH) { index ->
                    Box(
                        Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(if (index < typed.length) colors.green else colors.field)
                            .border(1.dp, if (index < typed.length) colors.green else colors.text4, CircleShape),
                    )
                }
            }
            Spacer(Modifier.height(Spacing.s3))
            // Keeps its height while empty, so the keys do not jump.
            Text(
                message,
                modifier = Modifier.heightIn(min = 24.dp).semantics { liveRegion = LiveRegionMode.Polite },
                style = AppTheme.typography.foot,
                color = colors.red,
                textAlign = TextAlign.Center,
            )
            if (creating && !phoneLock) {
                Text(
                    t("HP ini belum punya kunci layar, jadi Lupa PIN tidak bisa dipakai. Pasang kunci layar dulu atau ingat PIN ini baik-baik."),
                    style = AppTheme.typography.foot,
                    color = colors.text2,
                    textAlign = TextAlign.Center,
                )
            }
            Spacer(Modifier.height(Spacing.s3))
            when {
                task != PinTask.Unlock -> SettingsActionButton(t("Batal"), onCancel)
                phoneLock -> SettingsActionButton(t("Lupa PIN"), {
                    @Suppress("DEPRECATION")
                    val intent = context.getSystemService(KeyguardManager::class.java)
                        ?.createConfirmDeviceCredentialIntent(t("Lupa PIN"), t("Buka kunci HP untuk membuat PIN baru."))
                    if (intent != null) confirmPhone.launch(intent)
                })
                else -> Text(
                    t("Lupa PIN butuh kunci layar HP. Pasang dulu di pengaturan HP."),
                    style = AppTheme.typography.foot,
                    color = colors.text3,
                    textAlign = TextAlign.Center,
                )
            }
            if (task == PinTask.Unlock) switch(Modifier.padding(top = Spacing.s4))
        }
    }
    val pad: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.s2)) {
            for (row in listOf("123", "456", "789")) {
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s4)) {
                    for (digit in row) PinKey(digit.toString()) { press(digit) }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s4)) {
                if (withFingerprint) PinKey(t("Sidik jari"), small = true) { asks++ } else Spacer(Modifier.size(72.dp))
                PinKey("0") { press('0') }
                PinKey(t("Hapus"), small = true) { if (!lock.checking) typed = typed.dropLast(1) }
            }
        }
    }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(colors.body)
            .focusRequester(keys)
            .focusable()
            // Taps between the keys must not reach the app underneath.
            .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } } }
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center,
    ) {
        val wide = maxWidth > maxHeight
        Box(Modifier.verticalScroll(rememberScrollState()).padding(Spacing.s4)) {
            if (wide) {
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s8), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f, fill = false)) { header() }
                    pad()
                }
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    header()
                    Spacer(Modifier.height(Spacing.s6))
                    pad()
                }
            }
        }
    }
}

@Composable
private fun PinKey(label: String, small: Boolean = false, onClick: () -> Unit) {
    val colors = AppTheme.colors
    Box(
        Modifier
            .size(72.dp)
            .clip(CircleShape)
            .background(if (small) colors.body else colors.field)
            .pressClickable(onClick = onClick, radius = 36.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = if (small) AppTheme.typography.foot else AppTheme.typography.title,
            fontWeight = FontWeight.SemiBold,
            color = if (small) colors.text2 else colors.ink,
            textAlign = TextAlign.Center,
        )
    }
}
