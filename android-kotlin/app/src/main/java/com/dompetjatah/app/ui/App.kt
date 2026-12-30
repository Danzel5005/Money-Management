package com.dompetjatah.app.ui

import com.dompetjatah.app.categoryLabel
import com.dompetjatah.app.t
import androidx.compose.ui.graphics.rememberGraphicsLayer
import com.dompetjatah.app.native.Downloads
import com.dompetjatah.app.ui.components.GlassBackdrop
import com.dompetjatah.app.ui.components.GlassMode
import com.dompetjatah.app.ui.components.LocalGlassBackdrop
import com.dompetjatah.app.ui.components.LocalGlassMode
import com.dompetjatah.app.ui.components.liquidGlassSource
import com.dompetjatah.app.ui.components.liquidSupported
import android.os.Build
import android.view.WindowManager.LayoutParams.FLAG_SECURE
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.dompetjatah.app.ui.screens.PinScreen
import com.dompetjatah.app.ui.sheets.AllEntriesSheet
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.ui.focus.focusProperties
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.offset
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.coroutines.launch
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dompetjatah.app.domain.Dates
import dev.chrisbanes.haze.rememberHazeState
import com.dompetjatah.app.ui.components.LocalHazeState
import com.dompetjatah.app.ui.components.glassSource
import com.dompetjatah.app.ui.components.GlassSurface
import com.dompetjatah.app.ui.components.ignoresJumpedTaps
import com.dompetjatah.app.ui.components.pressClickable
import com.dompetjatah.app.ui.components.AddFab
import com.dompetjatah.app.ui.components.BottomNav
import com.dompetjatah.app.ui.components.OutlineButton
import com.dompetjatah.app.ui.components.PrimaryButton
import com.dompetjatah.app.ui.screens.CalendarScreen
import com.dompetjatah.app.ui.screens.HomeScreen
import com.dompetjatah.app.ui.screens.InboxScreen
import com.dompetjatah.app.ui.screens.ReportsScreen
import com.dompetjatah.app.ui.screens.SetupScreen
import com.dompetjatah.app.ui.screens.WalletScreen
import com.dompetjatah.app.domain.WalletBudget
import com.dompetjatah.app.ui.components.LocalWalletGrowth
import com.dompetjatah.app.ui.components.WalletGrowth
import com.dompetjatah.app.ui.components.grownFromCard
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import com.dompetjatah.app.ui.sheets.AutoCaptureSettingsSheet
import com.dompetjatah.app.ui.sheets.BackupPasswordSheet
import com.dompetjatah.app.backup.BACKUP_OFF
import com.dompetjatah.app.ui.sheets.BackupSheet
import com.dompetjatah.app.ui.sheets.BillDetailSheet
import com.dompetjatah.app.ui.sheets.BillFormSheet
import com.dompetjatah.app.ui.sheets.CategoriesSheet
import com.dompetjatah.app.ui.sheets.CategoryFormSheet
import com.dompetjatah.app.ui.sheets.ConfirmationSheet
import com.dompetjatah.app.ui.sheets.BugReportSheet
import com.dompetjatah.app.ui.sheets.DeleteWalletSheet
import com.dompetjatah.app.ui.sheets.GreetingSheet
import com.dompetjatah.app.ui.sheets.DeleteProfileSheet
import com.dompetjatah.app.ui.sheets.ProfileFormSheet
import com.dompetjatah.app.ui.sheets.ProfileSwitch
import com.dompetjatah.app.ui.sheets.SettingsSheet
import com.dompetjatah.app.data.NavIconStore
import com.dompetjatah.app.data.Profiles
import com.dompetjatah.app.ui.sheets.DebtDetailSheet
import com.dompetjatah.app.ui.sheets.DebtFormSheet
import com.dompetjatah.app.ui.sheets.DebtPaymentSheet
import com.dompetjatah.app.ui.sheets.DebtsSheet
import com.dompetjatah.app.ui.sheets.GoalDetailSheet
import com.dompetjatah.app.ui.sheets.GoalFormSheet
import com.dompetjatah.app.ui.sheets.GoalsSheet
import com.dompetjatah.app.ui.sheets.ItemDetailSheet
import com.dompetjatah.app.ui.sheets.ItemsSheet
import com.dompetjatah.app.ui.sheets.TransactionChoiceSheet
import com.dompetjatah.app.ui.sheets.TransactionEntrySheet
import com.dompetjatah.app.ui.sheets.ReconcileSheet
import com.dompetjatah.app.ui.sheets.TransferSheet
import com.dompetjatah.app.ui.sheets.TrashSheet
import com.dompetjatah.app.ui.sheets.UpdateBanner
import com.dompetjatah.app.ui.sheets.WalletFormSheet
import com.dompetjatah.app.ui.theme.AppTheme
import com.dompetjatah.app.ui.theme.ToastAction
import com.dompetjatah.app.ui.theme.ToastButton
import com.dompetjatah.app.ui.theme.ToastSurface
import com.dompetjatah.app.ui.theme.DompetJatahTheme
import com.dompetjatah.app.ui.theme.LocalReduceMotion
import com.dompetjatah.app.ui.theme.Motion
import com.dompetjatah.app.ui.theme.Radius
import com.dompetjatah.app.ui.theme.Spacing
import com.dompetjatah.app.ui.theme.motionDuration
import com.dompetjatah.app.ui.theme.rememberReduceMotion
import com.dompetjatah.app.update.Updater
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import com.dompetjatah.app.ui.components.BrandMark
import com.dompetjatah.app.ui.components.LocalCovered
import com.dompetjatah.app.ui.components.LocalDataEpoch
import com.dompetjatah.app.ui.components.LocalOverlay
import com.dompetjatah.app.ui.components.PagePager
import com.dompetjatah.app.ui.components.rememberIntro
import com.dompetjatah.app.ui.components.Sidebar
import com.dompetjatah.app.ui.sheets.LocalSheetProgress
import com.dompetjatah.app.ui.theme.UnscaledMotion
import kotlinx.coroutines.withContext

/**
 * The whole app: theme, page, navigation, sheet host and toast.
 *
 * Mirrors the web app's composition root, one place decides what is on screen,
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
    val context = LocalContext.current
    val activity = context as? android.app.Activity
    LaunchedEffect(ui.exitRequested) {
        if (ui.exitRequested) activity?.finish()
    }
    // The clock and battery follow the app's theme, which can differ from the phone's.
    LaunchedEffect(activity, dark) {
        val window = activity?.window ?: return@LaunchedEffect
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
    }
    // Nothing to read in the list of recent apps while the lock is on.
    LaunchedEffect(activity, ui.lock.enabled) {
        if (Build.VERSION.SDK_INT >= 33) {
            activity?.setRecentsScreenshotEnabled(!ui.lock.enabled)
        } else {
            // Older versions can only hide it together with screenshots.
            activity?.window?.setFlags(if (ui.lock.enabled) FLAG_SECURE else 0, FLAG_SECURE)
        }
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) viewModel.onHidden()
            if (event == Lifecycle.Event.ON_START) viewModel.onShown()
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshToday()
                Updater.onAppVisible(context)
            }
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
                        ui.openWallet != null -> viewModel.closeWallet()
                        ui.view != View.Home -> viewModel.setView(View.Home)
                        else -> viewModel.confirmExit()
                    }
                }
                val pin = ui.lock.task
                // Covered, not removed: what was being typed is still there after unlocking.
                Box(
                    if (pin == null) Modifier.fillMaxSize()
                    else Modifier.fillMaxSize().onPreviewKeyEvent { it.key != Key.Back }.outOfReach(),
                ) {
                    when {
                        ui.migrationFailed != null -> {
                            RecoveryScreen(viewModel, ui, ui.migrationFailed!!)
                            ToastHost(ui, viewModel::undo)
                        }
                        !ui.ready -> LoadingScreen()
                        ui.needsSetup -> {
                            SetupScreen(
                                onCreate = { name, amount, allowance ->
                                    if (viewModel.createFirstWallet(name, amount, allowance)) null else t("Penyimpanan gagal.")
                                },
                                switch = { ProfileSwitch(ui.profiles, ui.profileId, viewModel::openProfile, it) },
                                // Pengaturan opens only once there is a wallet, so an unwanted profile goes from here.
                                onDeleteProfile = if (ui.profileId == Profiles.FIRST) null else ({ viewModel.openSheet(Sheet.DeleteProfile) }),
                            )
                            if (ui.sheet is Sheet.DeleteProfile) DeleteProfileSheet(ui, viewModel::closeSheet, viewModel::deleteProfile)
                        }
                        else -> MainShell(viewModel, ui, reduceMotion)
                    }
                }
                if (pin != null) {
                    PinScreen(
                        lock = ui.lock,
                        task = pin,
                        waitLeft = viewModel::pinWait,
                        onCheck = viewModel::checkPin,
                        onSave = viewModel::savePin,
                        onUnlock = viewModel::unlock,
                        onForgot = viewModel::pinForgotten,
                        onCancel = viewModel::cancelPin,
                        switch = { ProfileSwitch(ui.profiles, ui.profileId, viewModel::openProfile, it) },
                    )
                }
            }
        }
    }
}

@Composable
private fun LoadingScreen() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(t("Memuat…"), style = AppTheme.typography.body, color = AppTheme.colors.muted)
    }
}

/**
 * Shown only when the saved document exists but cannot be read, the app must
 * never fall through to an empty list in that case.
 */
@Composable
private fun RecoveryScreen(viewModel: AppViewModel, ui: UiState, message: String) {
    val saveFile = rememberFileSaver(viewModel)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(Spacing.s6),
    ) {
        Text(
            t("Data tidak dapat dibaca"),
            style = AppTheme.typography.title,
            fontWeight = FontWeight.Bold,
            color = AppTheme.colors.ink,
        )
        Spacer(Modifier.height(Spacing.s2))
        Text(message, style = AppTheme.typography.body, color = AppTheme.colors.text2)
        Spacer(Modifier.height(Spacing.s3))
        Text(
            t("Data lamamu tidak dihapus. Coba lagi, atau ekspor data mentah untuk diamankan."),
            style = AppTheme.typography.foot,
            color = AppTheme.colors.muted,
        )
        Spacer(Modifier.height(Spacing.s5))
        PrimaryButton(t("Coba lagi"), viewModel::retryStartup)
        Spacer(Modifier.height(Spacing.s2))
        OutlineButton(t("Ekspor data mentah"), {
            saveFile { viewModel.exportRawLegacy() }
        })
        ProfileSwitch(ui.profiles, ui.profileId, viewModel::openProfile, Modifier.padding(top = Spacing.s5))
    }
}

/** Runs a save, asking for storage access first on the Android versions that need it. */
@Composable
private fun rememberFileSaver(viewModel: AppViewModel): (() -> Unit) -> Unit {
    val context = LocalContext.current
    var waiting by remember { mutableStateOf<(() -> Unit)?>(null) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) waiting?.invoke() else viewModel.storageRefused()
        waiting = null
    }
    return { save ->
        if (Downloads.needsPermission(context)) {
            waiting = save
            launcher.launch(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else {
            save()
        }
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
        if (raw == null) viewModel.toast(t("Berkas cadangan tidak dapat dibaca.")) else viewModel.chooseBackup(raw)
    }

    val iconPicker = rememberNavIconPicker(viewModel::setNavIcon)

    val haze = rememberHazeState()
    val backdropLayer = rememberGraphicsLayer()
    val backdrop = remember(backdropLayer) { GlassBackdrop(backdropLayer) }
    val glassMode = GlassMode.of(ui.glass)
    val liquid = glassMode == GlassMode.Liquid && liquidSupported
    val overlay = remember { mutableStateOf<(@Composable () -> Unit)?>(null) }
    val scope = rememberCoroutineScope()
    // One scroll position per page, kept through rotation and recreation.
    val scrolls = View.entries.map { rememberSaveable(saver = ScrollState.Saver) { ScrollState(0) } }
    val walletScroll = rememberSaveable(saver = ScrollState.Saver) { ScrollState(0) }
    // Pages skip recomposition while only sheets, toasts or pickers change.
    val candidate = ui.copy(
        view = View.Home, openWallet = null, sheet = null, sheetVisible = false, saved = false, overSheet = null, overVisible = false, toast = null,
        timePicker = null, addTimeDraft = "", navIcons = emptyMap(), lock = LockUi(), backup = BackupUi(), settingsCategory = null, profiles = emptyList(),
    )
    val pageUi = remember(candidate) { candidate }
    // Only what waits to be seen reads this, so opening a sheet redraws no page.
    val covered = remember { mutableStateOf(false) }
    val coveredNow = (ui.sheet != null && ui.sheetVisible) || ui.lock.task != null
    SideEffect { covered.value = coveredNow }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val layout = AppLayout.of(maxWidth.value, maxHeight.value)
        // The sidebar already covers the start side, its cutout included.
        val sides = WindowInsets.safeDrawing.only(
            if (layout.sidebar) WindowInsetsSides.End else WindowInsetsSides.Horizontal,
        )
        val bars = WindowInsets.systemBars.union(WindowInsets.displayCutout).asPaddingValues()
        CompositionLocalProvider(
            LocalHazeState provides haze,
            LocalGlassMode provides glassMode,
            LocalGlassBackdrop provides if (liquid) backdrop else null,
            LocalAppLayout provides layout,
            LocalOverlay provides overlay,
            LocalCovered provides covered,
            LocalDataEpoch provides ui.epoch,
        ) {
            Box(Modifier.fillMaxSize().imePadding()) {
                val collapsed = ui.state.sidebarCollapsed
                val cutoutStart = WindowInsets.safeDrawing.only(WindowInsetsSides.Start).asPaddingValues()
                    .calculateLeftPadding(LocalLayoutDirection.current)
                val railWidth = if (collapsed) AppLayout.sidebarCollapsedWidth else AppLayout.sidebarWidth
                val shownRail by animateDpAsState(
                    railWidth,
                    tween(motionDuration(Motion.fast, reduceMotion), easing = Motion.easeOut),
                    label = "rail",
                )
                // Content takes its final width at once and slides into place, so the
                // pages are measured one time instead of on every frame.
                Box(
                    Modifier
                        .fillMaxSize()
                        .padding(start = if (layout.sidebar) railWidth + cutoutStart else 0.dp)
                        .graphicsLayer { if (layout.sidebar) translationX = (shownRail - railWidth).toPx() },
                ) {
                    val room = PageRoom(
                        top = bars.calculateTopPadding() + AppLayout.topBarHeight,
                        bottom = bars.calculateBottomPadding() + layout.bottomNavHeight + Spacing.s8,
                        sides = sides,
                    )
                    // The bars blur whatever is in here: the pages and the wallet over them.
                    WalletGrowthLayout(
                        openId = ui.openWallet,
                        onHome = ui.view == View.Home,
                        modifier = Modifier
                            .fillMaxSize()
                            .then(if (liquid) Modifier.liquidGlassSource(backdrop) else Modifier.glassSource(haze)),
                    ) {
                        PagePager(
                            current = ui.view.ordinal,
                            count = View.entries.size,
                            onSettle = { viewModel.setView(View.entries[it]) },
                            modifier = Modifier.fillMaxSize().then(if (ui.openWallet != null) Modifier.outOfReach() else Modifier),
                            edgeGuardStart = if (layout.sidebar) 0.dp else 24.dp,
                        ) { index ->
                            PageHost(
                                view = View.entries[index],
                                ui = pageUi,
                                viewModel = viewModel,
                                scroll = scrolls[index],
                                room = room,
                                onOpenWallet = { id ->
                                    scope.launch { walletScroll.scrollTo(0) }
                                    viewModel.openWallet(id)
                                },
                            )
                        }
                        WalletHost(
                            openId = ui.openWallet,
                            toOtherTab = ui.view != View.Home,
                            ui = pageUi,
                            viewModel = viewModel,
                            scroll = walletScroll,
                            room = room,
                            onReport = { id ->
                                // The report starts at its top, not where it was left last time.
                                scope.launch { scrolls[View.Reports.ordinal].scrollTo(0) }
                                viewModel.openWalletReport(id)
                            },
                        )
                    }
                    val opened = ui.budget?.wallets?.firstOrNull { it.id == ui.openWallet }
                    TopBar(
                        scroll = scrolls[ui.view.ordinal],
                        compactTitle = opened?.name ?: if (ui.view == View.Home) ui.state.greeting.headerOr() else ui.view.title,
                        onBack = if (opened == null) null else viewModel::closeWallet,
                        brand = !layout.sidebar,
                        sides = sides,
                        onSettings = viewModel::openSettings,
                    )
                    Column(
                        modifier = Modifier.align(Alignment.BottomEnd),
                        horizontalAlignment = Alignment.End,
                    ) {
                        Box(
                            Modifier
                                .windowInsetsPadding(sides)
                                .padding(end = 19.dp, bottom = Spacing.s3)
                                .then(if (layout.sidebar) Modifier.navigationBarsPadding() else Modifier),
                        ) {
                            AddFab(onClick = { viewModel.openTransactionChoice() }, size = layout.fabSize)
                        }
                        if (!layout.sidebar) {
                            BottomNav(
                                current = ui.view,
                                pendingCount = ui.autoCapture.pendingCount,
                                onSelect = { viewModel.setView(it) },
                                icons = ui.navIcons,
                                height = layout.bottomNavHeight,
                                compact = layout.compact,
                                insets = sides,
                            )
                        }
                    }
                }
                if (layout.sidebar) {
                    Sidebar(
                        current = ui.view,
                        pendingCount = ui.autoCapture.pendingCount,
                        icons = ui.navIcons,
                        collapsed = collapsed,
                        width = shownRail,
                        onSelect = { viewModel.setView(it) },
                        onCollapse = viewModel::setSidebarCollapsed,
                    )
                }

                SheetHost(viewModel, ui, permissionLauncher::launch, backupPicker::launch, iconPicker)

                overlay.value?.invoke()

                ToastHost(ui, viewModel::undo)
            }
        }
    }
}

/** Still there, but not for a screen reader or a keyboard: something covers it. */
private fun Modifier.outOfReach(): Modifier =
    clearAndSetSemantics {}.focusProperties { onEnter = { cancelFocusChange() } }.focusGroup()

/** What the bars and cutouts leave for a page. */
private data class PageRoom(val top: Dp, val bottom: Dp, val sides: WindowInsets)

@Composable
private fun PageFrame(scroll: ScrollState, room: PageRoom, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = modifier
            .fillMaxSize()
            // Opaque, because a page slides over its neighbour when a tab is tapped.
            .background(AppTheme.colors.body)
            .ignoresJumpedTaps()
            .verticalScroll(scroll),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier
                .windowInsetsPadding(room.sides)
                .widthIn(max = AppLayout.contentMaxWidth)
                .fillMaxWidth()
                .padding(horizontal = Spacing.s4)
                .padding(top = room.top + Spacing.s5, bottom = room.bottom),
            content = content,
        )
    }
}

/** Holds the pages and the wallet over them, so a card can grow from the one into the other. */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun WalletGrowthLayout(openId: String?, onHome: Boolean, modifier: Modifier, content: @Composable () -> Unit) {
    val open = rememberUpdatedState(openId)
    val active = rememberUpdatedState(onHome && !LocalReduceMotion.current)
    SharedTransitionLayout(modifier) {
        val growth = remember(this) { WalletGrowth(this, open, active) }
        CompositionLocalProvider(LocalWalletGrowth provides growth, content = content)
    }
}

/** The page of one wallet, over the pages of the tabs and outside their sideways swipe. */
@Composable
private fun WalletHost(
    openId: String?,
    toOtherTab: Boolean,
    ui: UiState,
    viewModel: AppViewModel,
    scroll: ScrollState,
    room: PageRoom,
    onReport: (String) -> Unit,
) {
    val reduce = LocalReduceMotion.current
    // Kept for the way out, when the wallet itself can already be deleted.
    val last = remember { arrayOfNulls<Pair<UiState, WalletBudget>>(1) }
    ui.budget?.wallets?.firstOrNull { it.id == openId }?.let { last[0] = ui to it }
    AnimatedVisibility(
        visible = openId != null,
        // The head comes from its card, so the page around it only has to fade.
        enter = fadeIn(tween(if (reduce) Motion.reducedFade else Motion.base)),
        // To another tab it leaves like Beranda does, pushed out by the page that slides in.
        exit = if (toOtherTab && !reduce) slideOutHorizontally(tween(Motion.page, easing = Motion.easeOut)) { -it }
        else fadeOut(tween(if (reduce) Motion.reducedFade else Motion.fast)),
    ) {
        val (shown, wallet) = last[0] ?: return@AnimatedVisibility
        val id = wallet.id
        PageFrame(scroll, room, Modifier.semantics { paneTitle = wallet.name }) {
            WalletScreen(
                ui = shown,
                wallet = wallet,
                onRecord = { viewModel.openExpense() },
                onTransfer = viewModel::openTransfer,
                onReconcile = { viewModel.openSheet(Sheet.Reconcile(id)) },
                onEditWallet = { viewModel.openSheet(Sheet.WalletForm(id)) },
                onOpenGoal = { viewModel.openSheet(Sheet.GoalDetail(it)) },
                onOpenBill = { bill, due -> viewModel.openSheet(Sheet.BillDetail(bill, due)) },
                onEditEntry = viewModel::openEditEntry,
                onReport = { onReport(id) },
                headModifier = Modifier.grownFromCard(id, page = this@AnimatedVisibility),
            )
        }
    }
}

/** One page: its own scroll, under the top bar and above the bottom bar. */
@Composable
private fun PageHost(
    view: View,
    ui: UiState,
    viewModel: AppViewModel,
    scroll: ScrollState,
    room: PageRoom,
    onOpenWallet: (String) -> Unit,
) {
    val context = LocalContext.current
    val saveFile = rememberFileSaver(viewModel)
    PageFrame(scroll, room) {
        if (view == View.Home) UpdateBanner(onInstall = { Updater.install(context) })
        when (view) {
            View.Home -> HomeScreen(
                ui = ui,
                onEditGreeting = { viewModel.openSheet(Sheet.GreetingEdit) },
                onViewAll = viewModel::openAllEntries,
                onOpenExpense = { viewModel.openExpense() },
                onOpenIncome = viewModel::openIncome,
                onEditExpense = viewModel::openEditEntry,
                onOpenWallet = onOpenWallet,
                onLeftover = viewModel::answerLeftover,
                intro = rememberIntro(Unit, play = remember { viewModel.takeIntro() }, whenUncovered = true),
            )
            View.Calendar -> CalendarScreen(
                ui = ui,
                onPrevMonth = { viewModel.shiftCalendarMonth(-1) },
                onNextMonth = { viewModel.shiftCalendarMonth(1) },
                onSelectDate = viewModel::selectDate,
                onAddTransaction = { viewModel.openExpense() },
                onEditExpense = viewModel::openEditEntry,
                onOpenBill = { id, due ->
                    viewModel.openSheet(if (ui.state.debts.any { it.id == id }) Sheet.DebtDetail(id) else Sheet.BillDetail(id, due))
                },
                onAddBill = { viewModel.openBillForm() },
            )
            View.Reports -> ReportsScreen(
                ui = ui,
                onSelectWallet = viewModel::setReportWallet,
                onSelectPeriod = viewModel::setReportPeriod,
                onSelectType = viewModel::setReportType,
                onSearch = viewModel::openSearch,
                onLoadMore = viewModel::loadMore,
                onExportPdf = { saveFile(viewModel::exportPdf) },
                onExportCsv = { saveFile(viewModel::exportCsv) },
                onAddTransaction = { viewModel.openExpense() },
                onEditExpense = viewModel::openEditEntry,
                onItems = { viewModel.openSheet(Sheet.Items) },
                onItem = { viewModel.openSheet(Sheet.ItemDetail(it)) },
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

/**
 * One row: brand, a flexible middle slot, settings. The slot holds the date until
 * the large heading has scrolled away, then the compact title; the date is fully
 * gone before the title starts to show, so the two never overlap.
 */
@Composable
private fun TopBar(
    scroll: ScrollState,
    compactTitle: String,
    brand: Boolean,
    sides: WindowInsets,
    onSettings: () -> Unit,
    /** Set on the page of a wallet: a way back in place of the brand, and the title always there. */
    onBack: (() -> Unit)?,
) {
    val haze = LocalHazeState.current
    val bar: @Composable () -> Unit = {
        val colors = AppTheme.colors
        val reduce = LocalReduceMotion.current
        val collapse = {
            val raw = if (onBack != null) 1f else (scroll.value / 96f).coerceIn(0f, 1f)
            if (reduce) (if (raw > 0.5f) 1f else 0f) else raw
        }
        val today = Dates.weekdayDayMonth(Dates.now())
        val dateStyle = AppTheme.typography.foot
        val brandStyle = AppTheme.typography.body.copy(fontWeight = FontWeight.ExtraBold)
        val measurer = rememberTextMeasurer()
        BoxWithConstraints(
            Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .windowInsetsPadding(sides)
                .padding(horizontal = Spacing.s4),
        ) {
            val density = LocalDensity.current
            val fit = remember(maxWidth, today, dateStyle, density) {
                with(density) {
                    // Logo, settings button and the gaps beside the slot are always there.
                    val fixed = (if (brand) 29.dp + Spacing.s2 else 0.dp) + 48.dp + Spacing.s2
                    HeaderFit.of(
                        available = (maxWidth - fixed).toPx(),
                        brand = if (brand) measurer.measure("Dompet DEN", brandStyle).size.width.toFloat() else 0f,
                        date = measurer.measure(today, dateStyle, maxLines = 1).size.width.toFloat(),
                        gap = Spacing.s4.toPx(),
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().height(AppLayout.topBarHeight),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (onBack != null) {
                    Box(
                        modifier = Modifier
                            // The arrow, not its touch area, lines up with the page.
                            .offset(x = (-14).dp)
                            .size(48.dp)
                            .clip(RoundedCornerShape(Radius.control))
                            .pressClickable(onClick = onBack)
                            .semantics { contentDescription = t("Kembali") },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(AppIcon.Left, size = 20.dp, color = colors.ink)
                    }
                } else if (brand) {
                    BrandMark(showName = fit.showBrand)
                    Spacer(Modifier.width(Spacing.s2))
                }
                Box(Modifier.weight(1f)) {
                    if (fit.showDate && onBack == null) {
                        Text(
                            text = today,
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .graphicsLayer { alpha = (1f - 2f * collapse()).coerceIn(0f, 1f) },
                            style = dateStyle,
                            color = colors.text3,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = compactTitle,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .graphicsLayer { alpha = (2f * collapse() - 1f).coerceIn(0f, 1f) },
                        style = dateStyle,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.ink,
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
                        .semantics { contentDescription = t("Pengaturan") },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(AppIcon.Settings, size = 20.dp, color = colors.text3)
                }
            }
        }
    }
    if (haze != null) {
        // Pages scroll under the bar, so it blurs them, status bar included.
        GlassSurface(
            hazeState = haze,
            shape = RectangleShape,
            modifier = Modifier.fillMaxWidth(),
            tint = AppTheme.colors.navBg,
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
    val layout = LocalAppLayout.current
    LaunchedEffect(current) {
        if (current == null) {
            kotlinx.coroutines.delay(motionDuration(Motion.fast, reduce).toLong())
            last = null
        }
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            // Above the add button, which it would otherwise cover.
            .navigationBarsPadding()
            .padding(bottom = layout.bottomNavHeight + layout.fabSize + Spacing.s3 * 2)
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
                    .background(ToastSurface)
                    .padding(vertical = if (shown.undo != null) 0.dp else Spacing.s2)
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
                            .background(ToastButton)
                            .clickable(role = Role.Button, onClick = { onUndo(undo) })
                            .padding(horizontal = Spacing.s3),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            t("Urungkan"),
                            style = AppTheme.typography.foot,
                            fontWeight = FontWeight.ExtraBold,
                            color = ToastAction,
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
    pickNavIcon: (String) -> Unit,
) {
    SheetLayer(ui.sheet, ui.sheet != null && ui.sheetVisible) { sheet ->
        SheetContent(viewModel, ui, sheet, requestPermission, pickBackup, pickNavIcon)
    }
    // A modal opened from a sheet sits on it. Its glass could only blur the page,
    // not the sheet it covers, so it is drawn solid.
    CompositionLocalProvider(LocalGlassMode provides GlassMode.Off) {
        SheetLayer(ui.overSheet, ui.overSheet != null && ui.overVisible) { sheet ->
            SheetContent(viewModel, ui, sheet, requestPermission, pickBackup, pickNavIcon)
        }
    }
}

/** One modal level: slides [current] in and out, and keeps it for its exit animation. */
@Composable
private fun SheetLayer(current: Sheet?, visible: Boolean, content: @Composable (Sheet) -> Unit) {
    // Keep the last sheet in the tree for the exit animation, then drop it.
    val reduce = LocalReduceMotion.current
    var lastSheet by remember { mutableStateOf(current) }
    if (current != null && lastSheet !== current) lastSheet = current
    // Starts open when the activity comes back with a sheet already up.
    val progress = remember { Animatable(if (visible) 1f else 0f) }
    LaunchedEffect(visible) {
        val goal = if (visible) 1f else 0f
        if (reduce) {
            withContext(UnscaledMotion) { progress.animateTo(goal, tween(Motion.reducedFade)) }
        } else {
            progress.animateTo(goal, tween(if (visible) Motion.sheetIn else Motion.sheetOut, easing = Motion.sheetEasing))
        }
        if (!visible) lastSheet = null
    }
    val sheet = lastSheet ?: return
    val shown = remember(progress) { { progress.value } }
    CompositionLocalProvider(
        LocalSheetProgress provides shown,
        com.dompetjatah.app.ui.sheets.LocalSheetVisible provides visible,
        com.dompetjatah.app.ui.sheets.LocalInsideSheet provides true,
    ) {
        content(sheet)
    }
}

/** What a form shows: frozen once it has saved, or its own new record would count against the balance. */
private class FormView(var ui: UiState, var saved: Boolean = false)

@Composable
private fun rememberFormView(sheet: Sheet, ui: UiState): FormView {
    val visible = com.dompetjatah.app.ui.sheets.LocalSheetVisible.current
    val form = remember(sheet) { FormView(ui) }
    // Kept as it was while the sheet slides away, too.
    if (visible) {
        form.saved = ui.saved
        if (!ui.saved) form.ui = ui
    }
    return form
}

@Composable
private fun SheetContent(
    viewModel: AppViewModel,
    ui: UiState,
    sheet: Sheet,
    requestPermission: (String) -> Unit,
    pickBackup: (Array<String>) -> Unit,
    pickNavIcon: (String) -> Unit,
) {
    val saveFile = rememberFileSaver(viewModel)
    when (sheet) {
        is Sheet.TransactionChoice -> TransactionChoiceSheet(
            onDismiss = viewModel::closeSheet,
            onExpense = { viewModel.openExpense() },
            onIncome = viewModel::openIncome,
            onTransfer = { viewModel.openTransfer() },
            onGoals = { viewModel.openSheet(Sheet.Goals) },
            onDebts = { viewModel.openSheet(Sheet.Debts) },
        )
        is Sheet.TransactionEntry -> {
            val form = rememberFormView(sheet, ui)
            TransactionEntrySheet(
                ui = form.ui,
                saved = form.saved,
                sheet = sheet,
                onDismiss = viewModel::closeSheet,
                otherState = viewModel::otherState,
                onMove = { target ->
                    sheet.captureId?.let { AutoCaptureActions.move(viewModel, it, target) }
                    viewModel.closeSheet()
                },
                onSubmit = { amount, walletId, category, note, date, profileId ->
                    viewModel.saveExpense(
                        AppViewModel.ExpenseInput(
                            amount = amount,
                            walletId = walletId,
                            category = category,
                            note = note,
                            entryType = ui.expenses.firstOrNull { it.id == sheet.editingId }?.type ?: sheet.entryType,
                            editingId = sheet.editingId,
                            captureId = sheet.captureId,
                            date = date,
                            bill = sheet.bill,
                            profileId = profileId,
                        ),
                        fromForm = true,
                    )
                },
                onDelete = { id ->
                    viewModel.confirmDelete(id)
                },
                onIgnoreItem = viewModel::ignoreItem,
            )
        }
        is Sheet.Items -> ItemsSheet(
            ui = ui,
            onDismiss = viewModel::closeSheet,
            onOpen = { viewModel.openSheet(Sheet.ItemDetail(it)) },
            onRestore = { viewModel.ignoreItem(it, false) },
        )
        is Sheet.ItemDetail -> ItemDetailSheet(
            ui = ui,
            key = sheet.key,
            onBack = { viewModel.openSheet(Sheet.Items) },
            onDismiss = viewModel::closeSheet,
            onEdit = viewModel::openEditEntry,
            onIgnore = {
                viewModel.ignoreItem(sheet.key, true)
                viewModel.openSheet(Sheet.Items)
            },
            onMerge = {
                viewModel.mergeItem(sheet.key, it)
                viewModel.openSheet(Sheet.ItemDetail(it))
            },
            onSplit = viewModel::splitItem,
        )
        is Sheet.Debts -> DebtsSheet(
            ui = ui,
            onDismiss = viewModel::closeSheet,
            onOpen = { viewModel.openSheet(Sheet.DebtDetail(it)) },
            onAdd = { viewModel.openSheet(Sheet.DebtForm()) },
        )
        is Sheet.DebtDetail -> DebtDetailSheet(
            ui = ui,
            sheet = sheet,
            onDismiss = viewModel::closeSheet,
            onPay = { viewModel.openSheet(Sheet.DebtPay(sheet.id)) },
            onEdit = { viewModel.openSheet(Sheet.DebtForm(sheet.id)) },
            onDelete = viewModel::confirmDeleteDebt,
            onRemovePayment = viewModel::confirmRemovePayment,
        )
        is Sheet.DebtForm -> DebtFormSheet(
            ui = ui,
            sheet = sheet,
            onDismiss = { viewModel.openSheet(sheet.editingId?.let { Sheet.DebtDetail(it) } ?: Sheet.Debts) },
            onSave = { debt, walletId ->
                viewModel.saveDebt(debt, walletId).also { if (it == null) viewModel.openSheet(Sheet.DebtDetail(debt.id)) }
            },
        )
        is Sheet.DebtPay -> DebtPaymentSheet(
            ui = ui,
            sheet = sheet,
            onDismiss = { viewModel.openSheet(Sheet.DebtDetail(sheet.id)) },
            onSave = { debt, payment, walletId ->
                viewModel.payDebt(debt, payment, walletId).also { if (it == null) viewModel.openSheet(Sheet.DebtDetail(debt.id)) }
            },
        )
        is Sheet.Goals -> GoalsSheet(
            ui = ui,
            onDismiss = viewModel::closeSheet,
            onOpen = { viewModel.openSheet(Sheet.GoalDetail(it)) },
            onAdd = { viewModel.openSheet(Sheet.GoalForm()) },
        )
        is Sheet.GoalDetail -> GoalDetailSheet(
            ui = ui,
            sheet = sheet,
            // From the page of a wallet it goes back there, not to the list it did not come from.
            onDismiss = { if (ui.openWallet != null) viewModel.closeSheet() else viewModel.openSheet(Sheet.Goals) },
            onMove = { goal, delta -> viewModel.saveGoal(goal.copy(saved = goal.saved + delta)) },
            onTransfer = { viewModel.openSheet(Sheet.Transfer(toWalletId = it)) },
            onEdit = { viewModel.openSheet(Sheet.GoalForm(sheet.id)) },
        )
        is Sheet.GoalForm -> GoalFormSheet(
            ui = ui,
            sheet = sheet,
            onDismiss = { viewModel.openSheet(sheet.editingId?.let { Sheet.GoalDetail(it) } ?: Sheet.Goals) },
            onSave = { goal -> viewModel.saveGoal(goal).also { if (it == null) viewModel.openSheet(Sheet.GoalDetail(goal.id)) } },
            onDelete = viewModel::confirmDeleteGoal,
        )
        is Sheet.BillForm -> BillFormSheet(
            ui = ui,
            sheet = sheet,
            onDismiss = viewModel::closeSheet,
            onRequestNotifications = { viewModel.requestNotificationPermission(requestPermission) },
            onSave = viewModel::saveBill,
            onDelete = { bill ->
                viewModel.confirm(
                    title = t("Hapus tagihan?"),
                    message = t("{0} hilang dari kalender dan tidak diingatkan lagi. Pengeluaran yang sudah tercatat tetap ada.", bill.name),
                    confirmLabel = t("Hapus"),
                    danger = true,
                    action = ConfirmAction.DeleteBill(bill.id),
                )
            },
        )
        is Sheet.BillDetail -> BillDetailSheet(
            ui = ui,
            sheet = sheet,
            onDismiss = viewModel::closeSheet,
            onPay = { viewModel.payBill(it, sheet.due) },
            onMark = { viewModel.markBill(sheet.id, sheet.due, it) },
            onEdit = { viewModel.openBillForm(sheet.id) },
        )
        is Sheet.Transfer -> {
            val form = rememberFormView(sheet, ui)
            TransferSheet(
                ui = form.ui,
                saved = form.saved,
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
                    viewModel.confirmDelete(id)
                },
                onAddWallet = { viewModel.openSheet(Sheet.WalletForm()) },
            )
        }
        is Sheet.ProfileForm -> ProfileFormSheet(
            ui = ui,
            rename = sheet.rename,
            onDismiss = { viewModel.openSheet(Sheet.Wallets) },
            onSave = { viewModel.saveProfile(sheet.rename, it) },
        )
        is Sheet.DeleteProfile -> DeleteProfileSheet(
            ui = ui,
            onDismiss = { viewModel.openSheet(Sheet.Wallets) },
            onDelete = viewModel::deleteProfile,
        )
        is Sheet.Wallets -> SettingsSheet(
            ui = ui,
            category = ui.settingsCategory,
            onCategory = viewModel::setSettingsCategory,
            onOpenProfile = viewModel::openProfile,
            onEditProfile = { viewModel.openSheet(Sheet.ProfileForm(rename = it != null)) },
            onDeleteProfile = { viewModel.openSheet(Sheet.DeleteProfile) },
            onDismiss = viewModel::closeSheet,
            onEditWallet = { id -> viewModel.openSheet(Sheet.WalletForm(id)) },
            onDeleteWallet = { id -> viewModel.openSheet(Sheet.DeleteWallet(id)) },
            onManageCategories = { viewModel.openSheet(Sheet.Categories("expense")) },
            onPercentReset = viewModel::setPercentReset,
            onToggleNotifications = viewModel::toggleNotifications,
            onAddTime = { viewModel.addNotificationTime(ui.addTimeDraft) },
            onRemoveTime = viewModel::removeNotificationTime,
            onOpenTimePicker = viewModel::openTimePicker,
            onResetTimes = viewModel::resetNotificationTimes,
            onRequestNotifications = { viewModel.requestNotificationPermission(requestPermission) },
            onOpenBackup = { viewModel.openSheet(Sheet.Backup) },
            onOpenTrash = { viewModel.openSheet(Sheet.Trash) },
            onReportBug = { viewModel.openSheet(Sheet.BugReport) },
            onBeta = viewModel::chooseBeta,
            onReleasePage = viewModel::openReleasePage,
            onCalendarReminder = viewModel::createCalendarReminder,
            onOpenAutoCaptureSettings = { viewModel.openSheet(Sheet.AutoCaptureSettings) },
            onTheme = viewModel::setTheme,
            onFont = viewModel::setFont,
            onLanguage = viewModel::setLanguage,
            onGlass = viewModel::setGlass,
            onPickDate = viewModel::togglePickDate,
            onDebtInstalments = viewModel::setDebtInstalments,
            onPin = viewModel::startPin,
            onFingerprint = viewModel::toggleFingerprint,
            onLockMinutes = viewModel::setLockMinutes,
            onWidgetWallet = viewModel::toggleWidgetWallet,
            onWidgetTotal = viewModel::setWidgetTotal,
            onWidgetBackground = viewModel::setWidgetBackground,
            onAddWidget = viewModel::addWidgetToHome,
            timePicker = ui.timePicker,
            onPickHour = viewModel::pickHour,
            onPickMinute = viewModel::pickMinute,
            onCancelTime = viewModel::closeTimePicker,
            onConfirmTime = viewModel::applyTimePicker,
            onPickNavIcon = { pickNavIcon(it.iconKey) },
            onResetNavIcon = { viewModel.resetNavIcon(it.iconKey) },
            onThemeNavIcon = viewModel::setNavIconThemed,
        )
        is Sheet.WalletForm -> WalletFormSheet(
            ui = ui,
            sheet = sheet,
            onDismiss = viewModel::closeSheet,
            onSave = { name, amount, allowance, edit -> viewModel.saveWallet(sheet.editingId, name, amount, allowance, edit) },
            onReconcile = { viewModel.openSheet(Sheet.Reconcile(it)) },
            onPickLogo = { pickNavIcon(NavIconStore.walletKey(it)) },
            onResetLogo = { viewModel.resetNavIcon(NavIconStore.walletKey(it)) },
        )
        is Sheet.BugReport -> BugReportSheet(
            device = viewModel.bugReportDevice,
            onDismiss = { viewModel.openSheet(Sheet.Wallets) },
            onSend = viewModel::sendBugReport,
        )
        is Sheet.DeleteWallet -> DeleteWalletSheet(
            ui = ui,
            walletId = sheet.id,
            onDismiss = viewModel::closeSheet,
            onDelete = { viewModel.deleteWallet(sheet.id) },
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
                    title = t("Hapus kategori?"),
                    message = if (used) t("Kategori ini dipakai transaksi. Transaksinya akan dipindahkan ke Lainnya.")
                    else t("Kategori {0} akan dihapus.", categoryLabel(name)),
                    confirmLabel = if (used) t("Pindahkan dan hapus") else t("Hapus"),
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
            onDownload = { saveFile(viewModel::downloadBackup) },
            onPickFile = { pickBackup(arrayOf("application/json")) },
            backup = ui.backup,
            onSchedule = { schedule ->
                // Turning it off needs no storage access.
                if (schedule == BACKUP_OFF) viewModel.setBackupSchedule(schedule) else saveFile { viewModel.setBackupSchedule(schedule) }
            },
            onPassword = { if (ui.backup.encrypted) viewModel.clearBackupPassword() else viewModel.openSheet(Sheet.BackupPassword()) },
        )
        is Sheet.BackupPassword -> BackupPasswordSheet(
            sheet = sheet,
            working = ui.backup.working,
            onDismiss = { viewModel.openSheet(Sheet.Backup) },
            onSubmit = { password -> sheet.raw?.let { viewModel.openLockedBackup(it, password) } ?: viewModel.setBackupPassword(password) },
        )
        is Sheet.AutoCaptureSettings -> AutoCaptureSettingsSheet(
            auto = ui.autoCapture,
            onDismiss = viewModel::closeSheet,
            onOpened = { AutoCaptureActions.load(viewModel, silent = true) },
            onReconnect = { AutoCaptureActions.reconnect(viewModel) },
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
                    title = t("Hapus semua transaksi menunggu?"),
                    message = t("Transaksi yang belum dikonfirmasi akan dihapus. Transaksi yang sudah tercatat tidak terpengaruh."),
                    confirmLabel = t("Hapus semua"),
                    danger = true,
                    action = ConfirmAction.DeletePendingCaptures,
                )
            },
            onBack = { viewModel.openSheet(Sheet.Wallets) },
        )
        is Sheet.AllEntries -> AllEntriesSheet(
            ui = ui,
            sheet = sheet,
            onDismiss = viewModel::closeSheet,
            onEdit = viewModel::openEditEntry,
        )
        is Sheet.Trash -> TrashSheet(
            ui = ui,
            onDismiss = { viewModel.openSheet(Sheet.Wallets) },
            onRestore = viewModel::confirmRestore,
            onDelete = viewModel::confirmDeleteForever,
        )
        is Sheet.Reconcile -> ReconcileSheet(
            ui = ui,
            sheet = sheet,
            onDismiss = viewModel::closeSheet,
            onSubmit = { viewModel.confirmAdjust(sheet.walletId, it) },
        )
        is Sheet.ParserTest -> Unit
        // A picker is a sub-state of Pengaturan and renders inside that sheet.
        is Sheet.TimePicker -> Unit
        is Sheet.Confirmation -> ConfirmationSheet(sheet, onDismiss = viewModel::closeSheet, onConfirm = viewModel::runConfirmation)
    }
}
