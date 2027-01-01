package com.yajanarao.flaneur

import android.Manifest
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yajanarao.flaneur.ui.AppActionSheet
import com.yajanarao.flaneur.data.AppShortcut
import com.yajanarao.flaneur.data.InstalledApp
import com.yajanarao.flaneur.ui.FlaneurComposeTheme
import com.yajanarao.flaneur.ui.HomeScreen
import com.yajanarao.flaneur.ui.LauncherViewModel
import com.yajanarao.flaneur.ui.LocalFlaneurColors
import com.yajanarao.flaneur.ui.QuietToast
import com.yajanarao.flaneur.ui.SearchOverlay
import com.yajanarao.flaneur.ui.rememberSearchMotion
import com.yajanarao.flaneur.ui.SettingsThemeSheet
import com.yajanarao.flaneur.ui.UpdateViewModel
import com.yajanarao.flaneur.ui.UpdateSheet

class MainActivity : ComponentActivity() {
    private val viewModel: LauncherViewModel by viewModels()
    private val updates: UpdateViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyEdgeToEdge(isDark = true)

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()

            LaunchedEffect(state.theme) {
                applyEdgeToEdge(isDark = state.theme.palette.isDark)
            }

            FlaneurRoot(viewModel, updates)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_HOME)) {
            viewModel.onHomePressed()
        }
    }

    private fun applyEdgeToEdge(isDark: Boolean) {
        val style = if (isDark) {
            SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        } else {
            SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
        }
        enableEdgeToEdge(
            statusBarStyle = style,
            navigationBarStyle = style,
        )
    }
}

@Composable
private fun FlaneurRoot(viewModel: LauncherViewModel, updates: UpdateViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current

    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        viewModel.onContactsPermissionResult(granted)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.onResume()
                updates.checkLatest()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    FlaneurComposeTheme(theme = state.theme) {
        val colors = LocalFlaneurColors.current
        val motion = rememberSearchMotion(state.searchOpen)
        val view = LocalView.current
        fun confirmPin() {
            view.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY)
        }
        fun pinShortcut(app: InstalledApp, sc: AppShortcut) {
            viewModel.pinShortcutToQuickSlot(app, sc)
            confirmPin()
        }
        val tint = remember(colors) {
            val strength = 0.48f
            Brush.verticalGradient(
                0f to colors.wallpaperTop.copy(alpha = strength),
                0.38f to colors.wallpaperMid.copy(alpha = strength - 0.16f),
                1f to colors.wallpaperBottom.copy(alpha = strength + 0.18f),
            )
        }
        Box(modifier = Modifier.fillMaxSize().background(tint).drawBehind {
            drawRect(colors.bg, alpha = if (state.widgetsOpen) 0.55f else motion.progress * 0.42f)
        }) {
            HomeScreen(
                motion = motion,
                onPreviewSearch = viewModel::previewSearch,
                onWidgets = viewModel::showWidgets,
                onEditWidgets = viewModel::editWidgets,
                onOpenApps = { viewModel.openSearch(typing = false) },
                onCloseApps = viewModel::closeSearch,
                updateTag = updates.release?.tag?.takeIf { updates.automatic && !updates.snoozed },
                onUpdate = { updates.visible = true },
                state = state,
                onOpenSearch = { viewModel.openSearch() },
                onOpenSettings = { viewModel.openSettingsSheet() },
                onToggleDnd = { viewModel.onDndToggle() },
                onLaunchApp = viewModel::launchApp,
                onToggleExpand = { viewModel.toggleAnchorExpanded(it) },
                onLaunchShortcut = { app, sc -> viewModel.launchShortcut(app, sc) },
                onPinShortcut = ::pinShortcut,
                onOpenActionSheet = { viewModel.openActionSheet(it) },
                onOpenDefaultHomeSettings = { viewModel.openDefaultHomeSettings() },
                onScrubLetter = { viewModel.setScrubLetter(it) },
                appsForLetter = { letter -> viewModel.appsForLetter(letter) },
                onQuickSlotTap = { viewModel.onQuickSlotTap() },
                onQuickSlotLongPress = { viewModel.openSettingsSheet() },
                onCameraTap = { viewModel.onCameraTap() },
            )

            if (state.typing) {
                SearchOverlay(
                    motion = motion,
                    state = state,
                    onQueryChange = { viewModel.updateSearchQuery(it) },
                    onAcceptGhost = { viewModel.acceptGhostCompletion() },
                    onExecuteTopHit = { viewModel.executeTopHit() },
                    onHitClick = { viewModel.executeHit(it) },
                    onShortcutClick = { app, sc ->
                        viewModel.closeSearch()
                        viewModel.launchShortcut(app, sc)
                    },
                    onPinShortcut = ::pinShortcut,
                    onContactWhatsApp = { contact ->
                        viewModel.closeSearch()
                        viewModel.openWhatsApp(contact)
                    },
                    onContactCall = { contact ->
                        viewModel.closeSearch()
                        viewModel.dialContact(contact)
                    },
                    onClose = { viewModel.closeSearch() },
                )
            }

            AppActionSheet(
                app = state.actionSheetApp,
                isPinned = state.actionSheetApp?.packageName in state.pinnedPackageSet,
                onTogglePin = {
                    viewModel.togglePinApp(it)
                    confirmPin()
                },
                onPinShortcut = ::pinShortcut,
                onAppInfo = { viewModel.openAppInfo(it) },
                onUninstall = { viewModel.uninstallApp(it) },
                onDismiss = { viewModel.closeActionSheet() },
            )

            SettingsThemeSheet(
                updates = updates,
                visible = state.settingsSheetOpen,
                currentTheme = state.theme,
                dayStart = state.dayStart,
                dayEnd = state.dayEnd,
                quickSlot = state.quickSlot,
                installedApps = state.installedApps,
                permissionStatus = state.permissionStatus,
                onSelectTheme = { viewModel.setTheme(it) },
                onDayStart = { viewModel.setDayStart(it) },
                onDayEnd = { viewModel.setDayEnd(it) },
                onSetWallpaper = { viewModel.setTimeOfDayWallpaper() },
                onPinQuickShortcut = ::pinShortcut,
                onWidgets = { viewModel.showWidgets(true) },
                onEditWidgets = { viewModel.editWidgets(true) },
                onResetQuickSlot = { viewModel.clearPinnedQuickSlot() },
                onOpenDefaultHome = { viewModel.openDefaultHomeSettings() },
                onOpenDndAccess = { viewModel.openDndSettings() },
                onOpenUsageAccess = { viewModel.openUsageSettings() },
                onRequestContacts = {
                    contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                },
                onDismiss = { viewModel.closeSettingsSheet() },
            )

            UpdateSheet(updates)

            QuietToast(
                message = state.toastMessage,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 14.dp),
            )
        }
    }
}
