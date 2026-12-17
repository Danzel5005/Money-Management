package com.dompetjatah.app.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dompetjatah.app.domain.Dates
import dev.chrisbanes.haze.rememberHazeState
import com.dompetjatah.app.ui.components.LocalHazeState
import com.dompetjatah.app.ui.components.glassSource
import com.dompetjatah.app.ui.components.GlassSurface
import com.dompetjatah.app.ui.components.pressClickable
import com.dompetjatah.app.ui.components.AddFab
import com.dompetjatah.app.ui.components.BottomNav
import com.dompetjatah.app.ui.components.Eyebrow
import com.dompetjatah.app.ui.components.OutlineButton
import com.dompetjatah.app.ui.components.PrimaryButton
import com.dompetjatah.app.ui.components.pageSwipe
import com.dompetjatah.app.ui.screens.CalendarScreen
import com.dompetjatah.app.ui.screens.HomeScreen
import com.dompetjatah.app.ui.screens.InboxScreen
import com.dompetjatah.app.ui.screens.ReportsScreen
import com.dompetjatah.app.ui.screens.SetupScreen
import com.dompetjatah.app.ui.sheets.AutoCaptureSettingsSheet
import com.dompetjatah.app.ui.sheets.BackupSheet
import com.dompetjatah.app.ui.sheets.CategoriesSheet
import com.dompetjatah.app.ui.sheets.CategoryFormSheet
import com.dompetjatah.app.ui.sheets.ConfirmationSheet
import com.dompetjatah.app.ui.sheets.GreetingSheet
import com.dompetjatah.app.ui.sheets.SettingsSheet
import com.dompetjatah.app.ui.sheets.TransactionChoiceSheet
import com.dompetjatah.app.ui.sheets.TransactionEntrySheet
import com.dompetjatah.app.ui.sheets.TransferSheet
import com.dompetjatah.app.ui.sheets.WalletFormSheet
import com.dompetjatah.app.ui.theme.AppTheme
import com.dompetjatah.app.ui.theme.DompetJatahTheme
import com.dompetjatah.app.ui.theme.LocalReduceMotion
import com.dompetjatah.app.ui.theme.Motion
import com.dompetjatah.app.ui.theme.Radius
import com.dompetjatah.app.ui.theme.Spacing
import com.dompetjatah.app.ui.theme.motionDuration
import com.dompetjatah.app.ui.theme.rememberReduceMotion

/**
 * The whole app: theme, page, navigation, sheet host and toast.
 *
 * Mirrors the web app's composition root — one place decides what is on screen,
 * and the screens themselves only render and report intent.
 */
@Composable
fun DompetJatahApp(viewModel: AppViewModel) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val dark = when (ui.theme) {
        "light" -> false
        "dark" -> true
        else -> isSystemInDarkTheme()
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.refreshToday()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val reduceMotion = rememberReduceMotion()
    CompositionLocalProvider(LocalReduceMotion provides reduceMotion) {
        DompetJatahTheme(dark = dark, fontScale = ui.fontScale) {
            Surface(color = AppTheme.colors.body, modifier = Modifier.fillMaxSize()) {
                BackHandler(enabled = true) {
                    when {
                        ui.timePicker != null -> viewModel.closeTimePicker()
                        ui.sheet != null -> viewModel.closeSheet()
                        ui.showWalletBalances -> viewModel.collapseWalletStack()
                        ui.view != View.Home -> viewModel.setView(View.Home)
                        else -> Unit
                    }
                }
                when {
                    ui.migrationFailed != null -> RecoveryScreen(viewModel, ui.migrationFailed!!)
                    !ui.ready -> LoadingScreen()
                    ui.needsSetup -> SetupScreen(onCreate = { name, amount, allowance ->
                        if (viewModel.createFirstWallet(name, amount, allowance)) null else "Penyimpanan gagal."
                    })
                    else -> MainShell(viewModel, ui, reduceMotion)
                }
            }
        }
    }
}

@Composable
private fun LoadingScreen() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text("Memuat…", style = AppTheme.typography.body, color = AppTheme.colors.muted)
    }
}

/**
 * Shown only when the saved document exists but cannot be read — the app must
 * never fall through to an empty list in that case.
 */
@Composable
private fun RecoveryScreen(viewModel: AppViewModel, message: String) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(Spacing.s6),
    ) {
        Eyebrow("PEMULIHAN DATA")
        Spacer(Modifier.height(Spacing.s3))
        Text(
            "Data tidak dapat dibaca",
            style = AppTheme.typography.title,
            fontWeight = FontWeight.Bold,
            color = AppTheme.colors.ink,
        )
        Spacer(Modifier.height(Spacing.s2))
        Text(message, style = AppTheme.typography.body, color = AppTheme.colors.text2)
        Spacer(Modifier.height(Spacing.s3))
        Text(
            "Data lamamu tidak dihapus. Coba lagi, atau ekspor data mentah untuk diamankan.",
            style = AppTheme.typography.foot,
            color = AppTheme.colors.muted,
        )
        Spacer(Modifier.height(Spacing.s5))
        PrimaryButton("Coba lagi", viewModel::retryStartup)
        Spacer(Modifier.height(Spacing.s2))
        OutlineButton("Ekspor data mentah", {
            if (!viewModel.exportRawLegacy()) viewModel.toast("Data mentah tidak dapat diekspor.")
        })
    }
}

@Composable
private fun MainShell(viewModel: AppViewModel, ui: UiState, reduceMotion: Boolean) {
    val context = LocalContext.current
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted -> viewModel.onNotificationPermissionResult(granted) }
    val backupPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val raw = runCatching {
            context.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
        }.getOrNull()
        if (raw == null) viewModel.toast("File backup tidak dapat dibaca.") else viewModel.chooseBackup(raw)
    }

    val haze = rememberHazeState()
    CompositionLocalProvider(LocalHazeState provides haze) {
    Box(Modifier.fillMaxSize().imePadding()) {
        val pageScroll = remember { mutableMapOf<View, ScrollState>() }
        val density = LocalDensity.current
        var viewportTop by remember { mutableFloatStateOf(0f) }
        val currentScroll = pageScroll.getOrPut(ui.view) { ScrollState(0) }
        Column(Modifier.fillMaxSize()) {
            val compactTitle = when (ui.view) {
                View.Home -> ui.state.greeting.headerOr()
                else -> ui.view.title
            }
            TopBar(currentScroll, compactTitle, viewModel::openSettings)
            AnimatedContent(
                targetState = ui.view,
                modifier = Modifier
                    .weight(1f)
                    .pageSwipe(
                        // Only a swipe that does not start inside the calendar card
                        // moves the page; inside it, the same gesture changes month.
                        onSwipeLeft = { viewModel.shiftView(1) },
                        onSwipeRight = { viewModel.shiftView(-1) },
                    ),
                transitionSpec = {
                    val forward = targetState.ordinal > initialState.ordinal
                    val reduce = reduceMotion
                    val alpha = if (reduce) 1f else 0.35f
                    val offset = if (reduce) 0 else (26 * density.density * (if (forward) 1 else -1)).toInt()
                    val slide = tween<IntOffset>(motionDuration(Motion.page, reduce), easing = Motion.easeOut)
                    val fade = tween<Float>(motionDuration(Motion.page, reduce), easing = Motion.easeOut)
                    (slideInHorizontally(slide) { offset } + fadeIn(fade, initialAlpha = alpha))
                        .togetherWith(fadeOut(tween(motionDuration(Motion.page, reduce)))) using SizeTransform(clip = false)
                },
                label = "page",
            ) { view ->
                val scroll = pageScroll.getOrPut(view) { ScrollState(0) }
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .glassSource(haze)
                        .onGloballyPositioned { viewportTop = it.positionInRoot().y }
                        .verticalScroll(scroll)
                        .padding(horizontal = Spacing.s4)
                        .padding(top = Spacing.s5, bottom = 96.dp),
                ) {
                    when (view) {
                    View.Home -> HomeScreen(
                        ui = ui,
                        onEditGreeting = { viewModel.openSheet(Sheet.GreetingEdit) },
                        onSettings = viewModel::openSettings,
                        onOpenReports = { viewModel.setView(View.Reports) },
                        onOpenExpense = { viewModel.openExpense() },
                        onOpenIncome = viewModel::openIncome,
                        onEditExpense = viewModel::openEditExpense,
                        onExpandStack = viewModel::expandWalletStack,
                        onPickWallet = { viewModel.pickHomeWallet(it) },
                        scrollState = scroll,
                        viewportTop = { viewportTop },
                    )
                    View.Calendar -> CalendarScreen(
                        ui = ui,
                        onPrevMonth = { viewModel.shiftCalendarMonth(-1) },
                        onNextMonth = { viewModel.shiftCalendarMonth(1) },
                        onSelectDate = viewModel::selectDate,
                        onAddTransaction = { viewModel.openExpense() },
                        onEditExpense = viewModel::openEditExpense,
                    )
                    View.Reports -> ReportsScreen(
                        ui = ui,
                        onSelectWallet = viewModel::setReportWallet,
                        onSelectPeriod = viewModel::setReportPeriod,
                        onSelectType = viewModel::setReportType,
                        onLoadMore = viewModel::loadMore,
                        onExportPdf = viewModel::exportPdf,
                        onAddTransaction = { viewModel.openExpense() },
                        onEditExpense = viewModel::openEditExpense,
                        onSetRange = viewModel::setReportRange,
                        onFrom = { viewModel.setReportDates(it, ui.reportTo) },
                        onTo = { viewModel.setReportDates(ui.reportFrom, it) },
                    )
                    View.Inbox -> InboxScreen(
                        auto = ui.autoCapture,
                        onOpenPermission = { AutoCaptureActions.openNotificationAccessSettings(context) },
                        onToggleApp = { AutoCaptureActions.toggleApp(viewModel, it) },
                        onAccept = { AutoCaptureActions.acceptDirect(viewModel, it) },
                        onEdit = { viewModel.openExpense(row = it) },
                        onIgnore = { AutoCaptureActions.ignore(viewModel, it.id) },
                        onAcceptAll = { AutoCaptureActions.acceptAll(viewModel) },
                        onRetry = { AutoCaptureActions.load(viewModel) },
                        onOpenSettings = { viewModel.openSheet(Sheet.AutoCaptureSettings) },
                        onAddTransaction = { viewModel.openExpense() },
                    )
                    }
                }
            }
        }

        Column(
            modifier = Modifier.align(Alignment.BottomCenter),
            horizontalAlignment = Alignment.End,
        ) {
            Box(Modifier.padding(end = 19.dp, bottom = 12.dp)) {
                AddFab(onClick = { viewModel.openTransactionChoice() })
            }
            BottomNav(
                current = ui.view,
                pendingCount = ui.autoCapture.pendingCount,
                onSelect = { viewModel.setView(it) },
            )
        }

        SheetHost(viewModel, ui, permissionLauncher::launch, backupPicker::launch)

        ToastHost(ui, viewModel::undo)
    }
    }
}

@Composable
private fun TopBar(
    scroll: ScrollState,
    compactTitle: String,
    onSettings: () -> Unit,
) {
    val colors = AppTheme.colors
    val reduce = LocalReduceMotion.current
    val haze = LocalHazeState.current
    // Collapses once the large heading has scrolled away (64dp).
    val collapse by remember(scroll) {
        derivedStateOf { (scroll.value / 96f).coerceIn(0f, 1f) }
    }
    val bar: @Composable () -> Unit = {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .height(56.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .padding(horizontal = Spacing.s4),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(29.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(colors.green),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(AppIcon.Wallet, size = 18.dp, color = Color.White)
                }
                Spacer(Modifier.width(Spacing.s2))
                Row {
                    Text(
                        "dompet",
                        style = AppTheme.typography.body,
                        fontWeight = FontWeight.ExtraBold,
                        color = colors.ink,
                        letterSpacing = (-0.7).sp,
                    )
                    Text(
                        "jatah",
                        style = AppTheme.typography.body,
                        fontWeight = FontWeight.ExtraBold,
                        color = colors.green,
                        letterSpacing = (-0.7).sp,
                    )
                }
                Spacer(Modifier.weight(1f))
                if (collapse < 0.5f) {
                    Text(
                        text = Dates.weekdayDayMonth(Dates.now()),
                        style = AppTheme.typography.foot,
                        color = colors.text3,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(Spacing.s2))
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(Radius.control))
                        .pressClickable(onClick = onSettings)
                        .semantics { contentDescription = "Pengaturan dompet" },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(AppIcon.Settings, size = 20.dp, color = colors.text3)
                }
            }
            // Compact title fades in as the large heading scrolls under the bar.
            if (collapse > 0f) {
                Text(
                    text = compactTitle,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(start = 124.dp, end = 56.dp)
                        .graphicsLayer {
                            alpha = if (reduce) (if (collapse > 0.5f) 1f else 0f) else collapse
                        },
                    style = AppTheme.typography.foot,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
    if (haze != null) {
        // Blurs the content scrolling under the bar, including behind the status bar.
        GlassSurface(
            hazeState = haze,
            shape = RoundedCornerShape(0.dp),
            modifier = Modifier.fillMaxWidth(),
            tint = colors.navBg,
            blurRadius = 28,
            content = { bar() },
        )
    } else {
        bar()
    }
}

@Composable
private fun ToastHost(ui: UiState, onUndo: (UndoAction) -> Unit) {
    val current = ui.toast
    val reduce = LocalReduceMotion.current
    // Hold the last toast for the slide-out, then drop it.
    var last by remember { mutableStateOf<Toast?>(null) }
    if (current != null && last !== current) last = current
    val shown = current ?: last ?: return
    LaunchedEffect(current) {
        if (current == null) {
            kotlinx.coroutines.delay(motionDuration(Motion.fast, reduce).toLong())
            last = null
        }
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = 96.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        contentAlignment = Alignment.BottomCenter,
    ) {
        AnimatedVisibility(
            visible = current != null,
            enter = fadeIn(tween(motionDuration(Motion.fast, reduce))) +
                slideInVertically(tween(motionDuration(Motion.fast, reduce), easing = Motion.easeOut)) { if (reduce) 0 else it / 4 },
            exit = fadeOut(tween(motionDuration(Motion.fast, reduce))) +
                slideOutVertically(tween(motionDuration(Motion.fast, reduce))) { if (reduce) 0 else it / 4 },
        ) {
            Row(
                modifier = Modifier
                    .padding(horizontal = Spacing.s4)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF263B2D))
                    .padding(start = Spacing.s4, end = if (shown.undo != null) Spacing.s1 else Spacing.s4),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(shown.message, style = AppTheme.typography.foot, color = Color.White)
                val undo = shown.undo
                if (undo != null) {
                    Spacer(Modifier.width(Spacing.s2))
                    Box(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0x2BFFFFFF))
                            .clickable(role = Role.Button, onClick = { onUndo(undo) })
                            .padding(horizontal = Spacing.s3),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            "Urungkan",
                            style = AppTheme.typography.foot,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFFBFE8C8),
                        )
                    }
                }
            }
        }
    }
}

/**
 * One sheet at a time, chosen from [UiState.sheet].
 *
 * Sheets are pure functions of state plus callbacks, so this is the only place
 * that knows how a sheet's intent reaches the view model.
 */
@Composable
private fun SheetHost(
    viewModel: AppViewModel,
    ui: UiState,
    requestPermission: (String) -> Unit,
    pickBackup: (Array<String>) -> Unit,
) {
    // Keep the last sheet in the tree for the exit animation, then drop it.
    val reduce = LocalReduceMotion.current
    var lastSheet by remember { mutableStateOf<Sheet?>(null) }
    if (ui.sheet != null && lastSheet !== ui.sheet) lastSheet = ui.sheet
    val visible = ui.sheet != null && ui.sheetVisible
    LaunchedEffect(ui.sheet) {
        if (ui.sheet == null) {
            kotlinx.coroutines.delay(motionDuration(Motion.sheetOut, reduce).toLong())
            lastSheet = null
        }
    }
    val sheet = lastSheet ?: return
    if (!visible && ui.sheet != null) return
    CompositionLocalProvider(
        com.dompetjatah.app.ui.sheets.LocalSheetVisible provides visible,
        com.dompetjatah.app.ui.sheets.LocalInsideSheet provides true,
    ) {
        SheetContent(viewModel, ui, sheet, requestPermission, pickBackup)
    }
}

@Composable
private fun SheetContent(
    viewModel: AppViewModel,
    ui: UiState,
    sheet: Sheet,
    requestPermission: (String) -> Unit,
    pickBackup: (Array<String>) -> Unit,
) {
    when (sheet) {
        is Sheet.TransactionChoice -> TransactionChoiceSheet(
            onDismiss = viewModel::closeSheet,
            onExpense = { viewModel.openExpense() },
            onIncome = viewModel::openIncome,
            onTransfer = { viewModel.openTransfer() },
        )
        is Sheet.TransactionEntry -> TransactionEntrySheet(
            ui = ui,
            sheet = sheet,
            onDismiss = viewModel::closeSheet,
            onSubmit = { amount, walletId, category, note ->
                viewModel.saveExpense(
                    AppViewModel.ExpenseInput(
                        amount = amount,
                        walletId = walletId,
                        category = category,
                        note = note,
                        entryType = ui.expenses.firstOrNull { it.id == sheet.editingId }?.type ?: sheet.entryType,
                        editingId = sheet.editingId,
                        captureId = sheet.captureId,
                    ),
                )
            },
            onDelete = { id ->
                viewModel.confirm(
                    title = "Hapus transaksi?",
                    message = "Transaksi ini akan dihapus permanen.",
                    confirmLabel = "Hapus",
                    danger = true,
                    action = ConfirmAction.DeleteExpense(id),
                )
            },
        )
        is Sheet.Transfer -> TransferSheet(
            ui = ui,
            sheet = sheet,
            onDismiss = viewModel::closeSheet,
            onSubmit = { from, to, amount, fee, date, note ->
                viewModel.saveTransfer(
                    AppViewModel.TransferInput(
                        fromWalletId = from,
                        toWalletId = to,
                        amount = amount,
                        fee = fee,
                        date = date,
                        note = note,
                        editingId = sheet.editingId,
                    ),
                )
            },
            onDelete = { id ->
                viewModel.confirm(
                    title = "Hapus transfer?",
                    message = "Saldo kedua dompet dikembalikan dan biaya admin terkait akan dihapus.",
                    confirmLabel = "Hapus",
                    danger = true,
                    action = ConfirmAction.DeleteTransfer(id),
                )
            },
            onAddWallet = { viewModel.openSheet(Sheet.WalletForm()) },
        )
        is Sheet.Wallets -> SettingsSheet(
            ui = ui,
            onDismiss = viewModel::closeSheet,
            onEditWallet = { id -> viewModel.openSheet(Sheet.WalletForm(id)) },
            onDeleteWallet = { id ->
                val wallet = ui.wallets.firstOrNull { it.id == id }
                if (wallet != null && ui.wallets.size == 1 && (wallet.amount > 0 || ui.expenses.any { it.walletId == id })) {
                    viewModel.toast("Tambahkan dompet lain dan pindahkan saldo/transaksi sebelum menghapus dompet terakhir.")
                } else if (wallet != null) {
                    viewModel.confirm(
                        title = "Hapus dompet?",
                        message = if (ui.wallets.size > 1) {
                            "Saldo awal dan transaksi dari ${wallet.name} akan dipindahkan ke dompet lain agar catatan tidak hilang."
                        } else {
                            "Dompet kosong ini akan dihapus."
                        },
                        confirmLabel = "Hapus dompet",
                        danger = true,
                        action = ConfirmAction.DeleteWallet(wallet.id),
                    )
                }
            },
            onManageCategories = { viewModel.openSheet(Sheet.Categories("expense")) },
            onToggleNotifications = viewModel::toggleNotifications,
            onAddTime = { viewModel.addNotificationTime(ui.addTimeDraft) },
            onRemoveTime = viewModel::removeNotificationTime,
            onOpenTimePicker = viewModel::openTimePicker,
            onResetTimes = viewModel::resetNotificationTimes,
            onRequestNotifications = { viewModel.requestNotificationPermission(requestPermission) },
            onOpenBackup = { viewModel.openSheet(Sheet.Backup) },
            onCalendarReminder = viewModel::createCalendarReminder,
            onOpenAutoCaptureSettings = { viewModel.openSheet(Sheet.AutoCaptureSettings) },
            onTheme = viewModel::setTheme,
            onFont = viewModel::setFont,
            timePicker = ui.timePicker,
            onPickTime = viewModel::pickTime,
            onCancelTime = viewModel::closeTimePicker,
            onConfirmTime = viewModel::applyTimePicker,
        )
        is Sheet.WalletForm -> WalletFormSheet(
            ui = ui,
            sheet = sheet,
            onDismiss = viewModel::closeSheet,
            onSave = { name, amount, allowance -> viewModel.saveWallet(sheet.editingId, name, amount, allowance) },
        )
        is Sheet.Categories -> CategoriesSheet(
            ui = ui,
            sheet = sheet,
            onDismiss = { viewModel.openSheet(Sheet.Wallets) },
            onBack = { viewModel.openSheet(Sheet.Wallets) },
            onType = { viewModel.openSheet(Sheet.Categories(it)) },
            onEdit = { viewModel.openSheet(Sheet.CategoryForm(sheet.type, it)) },
            onDelete = { name ->
                val used = ui.expenses.any { it.type == sheet.type && it.category == name }
                viewModel.confirm(
                    title = "Hapus kategori?",
                    message = if (used) "Kategori ini dipakai transaksi. Transaksinya akan dipindahkan ke Lainnya."
                    else "Kategori $name akan dihapus.",
                    confirmLabel = if (used) "Pindahkan dan hapus" else "Hapus",
                    danger = true,
                    action = ConfirmAction.DeleteCategory(sheet.type, name),
                )
            },
            onAdd = { viewModel.openSheet(Sheet.CategoryForm(sheet.type)) },
        )
        is Sheet.CategoryForm -> CategoryFormSheet(
            state = ui.state,
            sheet = sheet,
            onDismiss = { viewModel.openSheet(Sheet.Categories(sheet.type)) },
            onBack = { viewModel.openSheet(Sheet.Categories(sheet.type)) },
            onSave = { name, special ->
                val message = viewModel.saveCategory(sheet.type, sheet.editingName, name, special)
                if (message == null) viewModel.openSheet(Sheet.Categories(sheet.type))
                message
            },
        )
        is Sheet.GreetingEdit -> GreetingSheet(
            state = ui.state,
            onDismiss = viewModel::closeSheet,
            onSave = { header, footer -> viewModel.saveGreeting(header, footer) },
            onReset = viewModel::resetGreeting,
        )
        is Sheet.Backup -> BackupSheet(
            state = ui.state,
            onDismiss = viewModel::closeSheet,
            onDownload = viewModel::downloadBackup,
            onPickFile = { pickBackup(arrayOf("application/json")) },
        )
        is Sheet.AutoCaptureSettings -> AutoCaptureSettingsSheet(
            auto = ui.autoCapture,
            onDismiss = viewModel::closeSheet,
            onOpenPermission = { AutoCaptureActions.openNotificationAccessSettings(viewModel.context()) },
            onToggleApp = { AutoCaptureActions.toggleApp(viewModel, it) },
            onToggleRaw = { AutoCaptureActions.setRawLogging(viewModel, it) },
            onOpenBattery = { AutoCaptureActions.openBatterySettings(viewModel.context()) },
            onOpenInbox = {
                viewModel.closeSheet()
                viewModel.setView(View.Inbox)
            },
            onDeletePending = {
                viewModel.confirm(
                    title = "Hapus semua transaksi menunggu?",
                    message = "Transaksi yang belum dikonfirmasi akan dihapus. Transaksi yang sudah tercatat tidak terpengaruh.",
                    confirmLabel = "Hapus semua",
                    danger = true,
                    action = ConfirmAction.DeletePendingCaptures,
                )
            },
            onBack = { viewModel.openSheet(Sheet.Wallets) },
        )
        is Sheet.ParserTest -> Unit
        // A picker is a sub-state of Atur and renders inside that sheet.
        is Sheet.TimePicker -> Unit
        is Sheet.Confirmation -> ConfirmationSheet(sheet, onDismiss = viewModel::closeSheet) {
            viewModel.runConfirmation(sheet.action)
        }
    }
}
