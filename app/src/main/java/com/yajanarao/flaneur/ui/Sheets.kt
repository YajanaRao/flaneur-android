package com.yajanarao.flaneur.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.text.format.DateFormat
import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yajanarao.flaneur.BuildConfig
import com.yajanarao.flaneur.core.FlaneurTheme
import com.yajanarao.flaneur.data.REPOSITORY
import com.yajanarao.flaneur.data.AppShortcut
import com.yajanarao.flaneur.data.InstalledApp
import com.yajanarao.flaneur.data.PermissionStatus
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
private fun FlaneurSheetFrame(
    visible: Boolean,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit,
) {
    val colors = LocalFlaneurColors.current

    if (visible) {
        BackHandler(onBack = onDismiss)
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(FlaneurMotion.SHEET_ENTER_MS, easing = FlaneurMotion.EaseOut)),
        exit = fadeOut(tween(FlaneurMotion.SHEET_EXIT_MS, easing = FlaneurMotion.EaseOut)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.45f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                )
                .navigationBarsPadding()
                .padding(12.dp),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateEnterExit(
                        enter = slideInVertically(
                            initialOffsetY = { it / 6 },
                            animationSpec = tween(FlaneurMotion.SHEET_ENTER_MS, easing = FlaneurMotion.EaseOut),
                        ) + scaleIn(
                            initialScale = 0.97f,
                            animationSpec = tween(FlaneurMotion.SHEET_ENTER_MS, easing = FlaneurMotion.EaseOut),
                        ),
                        exit = slideOutVertically(
                            targetOffsetY = { it / 8 },
                            animationSpec = tween(FlaneurMotion.SHEET_EXIT_MS, easing = FlaneurMotion.EaseOut),
                        ) + scaleOut(
                            targetScale = 0.97f,
                            animationSpec = tween(FlaneurMotion.SHEET_EXIT_MS, easing = FlaneurMotion.EaseOut),
                        ),
                    )
                    .clip(RoundedCornerShape(22.dp))
                    .background(colors.surfaceSolid)
                    .border(1.dp, colors.rule, RoundedCornerShape(22.dp))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    )
                    .padding(14.dp),
            ) {
                content()
            }
        }
    }
}

@Composable
fun AppActionSheet(
    app: InstalledApp?,
    isPinned: Boolean,
    onTogglePin: (InstalledApp) -> Unit,
    onPinShortcut: (InstalledApp, AppShortcut) -> Unit,
    onAppInfo: (InstalledApp) -> Unit,
    onUninstall: (InstalledApp) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalFlaneurColors.current
    var lastApp by remember { mutableStateOf(app) }
    if (app != null) lastApp = app
    val target = lastApp

    FlaneurSheetFrame(visible = app != null, onDismiss = onDismiss) {
        if (target != null) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    AppIconView(icon = target.icon, label = target.label, size = 32.dp, cornerRadius = 8.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = target.label,
                            color = colors.text,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (isPinned) "Pinned anchor · fixed slot" else "Installed app",
                            color = colors.muted,
                            fontSize = 12.sp,
                        )
                    }
                }

                HorizontalDivider(
                    thickness = 1.dp,
                    color = colors.rule,
                    modifier = Modifier.padding(vertical = 6.dp),
                )

                SheetActionButton(
                    label = if (isPinned) "Unpin from Apps" else "Pin to Apps",
                    trailing = if (isPinned) "Remove" else "Anchor",
                    onClick = { onTogglePin(target) },
                )

                val firstShortcut = target.shortcuts.firstOrNull()
                if (firstShortcut != null) {
                    SheetActionButton(
                        label = "Pin \"${firstShortcut.displayLabel}\" to Quick Strip",
                        trailing = "Slot 1",
                        onClick = {
                            onPinShortcut(target, firstShortcut)
                            onDismiss()
                        },
                    )
                }

                SheetActionButton(
                    label = "App Info",
                    trailing = "›",
                    onClick = { onAppInfo(target) },
                )

                SheetActionButton(
                    label = "Uninstall",
                    trailing = "›",
                    destructive = true,
                    onClick = { onUninstall(target) },
                )
            }
        }
    }
}

@Composable
fun SettingsThemeSheet(
    onWidgets: () -> Unit,
    onEditWidgets: () -> Unit,
    updates: UpdateViewModel,
    visible: Boolean,
    currentTheme: FlaneurTheme,
    dayStart: LocalTime,
    dayEnd: LocalTime,
    quickSlot: QuickSlotTarget,
    installedApps: List<InstalledApp>,
    permissionStatus: PermissionStatus,
    onSelectTheme: (FlaneurTheme) -> Unit,
    onDayStart: (LocalTime) -> Unit,
    onDayEnd: (LocalTime) -> Unit,
    onSetWallpaper: () -> Unit,
    onPinQuickShortcut: (InstalledApp, AppShortcut) -> Unit,
    onResetQuickSlot: () -> Unit,
    onOpenDefaultHome: () -> Unit,
    onOpenDndAccess: () -> Unit,
    onOpenUsageAccess: () -> Unit,
    onRequestContacts: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalFlaneurColors.current
    var showShortcutPicker by remember(visible) { mutableStateOf(false) }
    var pickingDayStart by remember(visible) { mutableStateOf(false) }
    var pickingDayEnd by remember(visible) { mutableStateOf(false) }

    val availableShortcuts = remember(installedApps) {
        installedApps.flatMap { app -> app.shortcuts.map { sc -> app to sc } }
    }

    FlaneurSheetFrame(visible = visible, onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "Flaneur",
                        color = colors.text,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "Palette, quick shortcut & permissions",
                        color = colors.muted,
                        fontSize = 12.sp,
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.surfaceRecessed)
                        .clickable(onClick = onDismiss)
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                ) {
                    Text(text = "Done", color = colors.text, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                }
            }

            SheetActionButton("Add widget", "›", onClick = onWidgets)
            SheetActionButton("Edit dashboard", "›", onClick = onEditWidgets)

            SectionHeader("TIME OF DAY")
            SheetActionButton("Day start", formatDayTime(dayStart)) { pickingDayStart = true }
            SheetActionButton("Day end", formatDayTime(dayEnd)) { pickingDayEnd = true }
            SheetActionButton("Set time-of-day wallpaper", "›", onClick = onSetWallpaper)

            // 1. Theme Selector (2x2)
            SectionHeader("PALETTE")
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val themes = FlaneurTheme.entries
                for (rowIdx in 0 until themes.size step 2) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        for (col in 0..1) {
                            val theme = themes.getOrNull(rowIdx + col) ?: continue
                            val selected = theme == currentTheme
                            val shape = RoundedCornerShape(12.dp)
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(shape)
                                    .background(if (selected) colors.accentSoft else colors.surfaceRecessed)
                                    .border(
                                        width = 1.dp,
                                        color = if (selected) colors.accent else colors.rule,
                                        shape = shape,
                                    )
                                    .clickable { onSelectTheme(theme) }
                                    .padding(horizontal = 10.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(Color(theme.palette.bg))
                                        .border(1.5.dp, Color(theme.palette.accent), CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(Color(theme.palette.accent)),
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = theme.displayName,
                                        color = if (selected) colors.accent else colors.text,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                    )
                                    Text(
                                        text = if (theme.palette.monoIcons) "Mono icons" else "Color icons",
                                        color = colors.muted,
                                        fontSize = 10.5.sp,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 2. Quick-Action Slot 1 Shortcut Manager
            SectionHeader("QUICK-ACTION SLOT 1")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surfaceRecessed)
                    .border(1.dp, colors.rule, RoundedCornerShape(12.dp))
                    .clickable { showShortcutPicker = !showShortcutPicker }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = quickSlot.label,
                        color = colors.text,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = when {
                            quickSlot.isCustomPinned -> "Pinned shortcut · tap to change"
                            quickSlot.shortcut != null -> "Auto-detected · tap to change"
                            else -> "Tap to pick any app shortcut"
                        },
                        color = colors.muted,
                        fontSize = 11.5.sp,
                    )
                }
                if (quickSlot.isCustomPinned) {
                    Text(
                        text = "Reset",
                        color = colors.accent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(onClick = onResetQuickSlot)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                } else {
                    Text(
                        text = if (showShortcutPicker) "▾" else "▸",
                        color = colors.muted,
                        fontSize = 12.sp,
                    )
                }
            }

            if (showShortcutPicker) {
                if (availableShortcuts.isEmpty()) {
                    Text(
                        text = if (!permissionStatus.isDefaultHome) {
                            "Set Flaneur as Default Home below to unlock app shortcuts (e.g. CRED Scan QR, Chrome Incognito)."
                        } else {
                            "No dynamic app shortcuts found yet. Launch apps once so Android populates their shortcuts."
                        },
                        color = colors.muted,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 6.dp),
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.surfaceRecessed)
                            .padding(6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        availableShortcuts.take(12).forEach { (app, shortcut) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        onPinQuickShortcut(app, shortcut)
                                        showShortcutPicker = false
                                    }
                                    .padding(horizontal = 8.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                AppIconView(
                                    icon = shortcut.icon ?: app.icon,
                                    label = shortcut.displayLabel,
                                    size = 22.dp,
                                    cornerRadius = 6.dp,
                                )
                                Text(
                                    text = shortcut.displayLabel,
                                    color = colors.text,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = app.label,
                                    color = colors.muted,
                                    fontSize = 11.sp,
                                )
                            }
                        }
                    }
                }
            }

            // 3. Permissions Status & 1-Tap Jumps
            SectionHeader("PERMISSIONS & SETUP")
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                PermissionRow(
                    title = "Default Home App",
                    subtitle = "Home button & inline app shortcuts",
                    granted = permissionStatus.isDefaultHome,
                    onClick = onOpenDefaultHome,
                )
                PermissionRow(
                    title = "Do Not Disturb Policy",
                    subtitle = "1-tap DND toggle in quick strip",
                    granted = permissionStatus.hasDndAccess,
                    onClick = onOpenDndAccess,
                )
                PermissionRow(
                    title = "Usage Access",
                    subtitle = "Recent non-pinned apps in search",
                    granted = permissionStatus.hasUsageAccess,
                    onClick = onOpenUsageAccess,
                )
                PermissionRow(
                    title = "Contacts",
                    subtitle = "1-tap WhatsApp & Dial in search",
                    granted = permissionStatus.hasContactsPermission,
                    onClick = onRequestContacts,
                )
            }

            SectionHeader("ABOUT  ·  ${BuildConfig.VERSION_NAME}  ·  ${if (BuildConfig.DEBUG) "DEBUG" else "STABLE"}")
            if (!BuildConfig.DEBUG) {
                SheetActionButton("Automatic update checks", if (updates.automatic) "On" else "Off") {
                    updates.toggle()
                }
                SheetActionButton("Check for updates", "›") { updates.checkLatest(manual = true) }
                updates.release?.let {
                    SheetActionButton("Update to ${it.tag}", "›") { updates.visible = true }
                }
            }
            val links = LocalUriHandler.current
            fun open(url: String) {
                runCatching { links.openUri(url) }.onFailure { updates.message = "Couldn’t open browser" }
            }
            if (updates.message.isNotEmpty()) Text(updates.message, color = colors.muted, fontSize = 13.sp)
            SheetActionButton("What’s new", "↗") { open("$REPOSITORY/releases") }
            SheetActionButton("GitHub", "↗") { open(REPOSITORY) }
            Spacer(Modifier.height(2.dp))
        }
    }

    if (pickingDayStart) {
        DayTimePickerDialog(
            initial = dayStart,
            onConfirm = {
                onDayStart(it)
                pickingDayStart = false
            },
            onDismiss = { pickingDayStart = false },
        )
    }
    if (pickingDayEnd) {
        DayTimePickerDialog(
            initial = dayEnd,
            onConfirm = {
                onDayEnd(it)
                pickingDayEnd = false
            },
            onDismiss = { pickingDayEnd = false },
        )
    }
}

@Composable
fun UpdateSheet(updates: UpdateViewModel) {
    val release = updates.release ?: return
    val context = LocalContext.current
    val colors = LocalFlaneurColors.current
    fun launch(intent: Intent) {
        runCatching { context.startActivity(intent) }.onFailure {
            updates.message = "Couldn’t open Android’s installer or settings."
        }
    }
    LaunchedEffect(updates.installer) {
        updates.installer?.let {
            updates.consumeInstaller()
            if (updates.visible) launch(it)
        }
    }
    FlaneurSheetFrame(visible = updates.visible, onDismiss = { updates.visible = false }) {
        Column(
            modifier = Modifier.fillMaxWidth().heightIn(max = 560.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Flaneur ${release.tag}", color = colors.text, fontWeight = FontWeight.SemiBold)
            Text(release.notes.ifBlank { "Stable release" }, color = colors.muted, fontSize = 14.sp)
            if (updates.message.isNotEmpty()) Text(updates.message, color = colors.accent, fontSize = 13.sp)
            if (!updates.busy) {
                SheetActionButton("Download & install", Formatter.formatShortFileSize(context, release.bytes)) {
                    if (runCatching { context.packageManager.canRequestPackageInstalls() }.getOrDefault(false)) {
                        updates.download()
                    } else {
                        updates.message = "Allow installs from Flaneur, then tap Download & install again."
                        launch(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}")))
                    }
                }
            }
            SheetActionButton("Remind me tomorrow", "") { updates.later() }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DayTimePickerDialog(
    initial: LocalTime,
    onConfirm: (LocalTime) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val colors = LocalFlaneurColors.current
    val state = rememberTimePickerState(
        initialHour = initial.hour,
        initialMinute = initial.minute,
        is24Hour = DateFormat.is24HourFormat(context),
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = { onConfirm(LocalTime.of(state.hour, state.minute)) }) {
                Text("Set", color = colors.accent)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = colors.muted)
            }
        },
        text = { TimePicker(state = state) },
        containerColor = colors.surfaceSolid,
    )
}

private fun formatDayTime(time: LocalTime): String =
    time.format(DateTimeFormatter.ofPattern("HH:mm", Locale.US))

@Composable
private fun SectionHeader(title: String) {
    val colors = LocalFlaneurColors.current
    Text(
        text = title,
        color = colors.muted,
        fontSize = 10.5.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.7.sp,
        modifier = Modifier.padding(start = 4.dp, top = 2.dp),
    )
}

@Composable
private fun SheetActionButton(
    label: String,
    trailing: String,
    destructive: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = LocalFlaneurColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            color = if (destructive) Color(0xFFFF6B6B) else colors.text,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = trailing,
            color = colors.muted,
            fontSize = 12.sp,
        )
    }
}

@Composable
private fun PermissionRow(
    title: String,
    subtitle: String,
    granted: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalFlaneurColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(11.dp))
            .background(colors.surfaceRecessed)
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = colors.text,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
            Text(
                text = subtitle,
                color = colors.muted,
                fontSize = 11.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(7.dp))
                .background(if (granted) colors.accentSoft else colors.surface)
                .border(1.dp, if (granted) colors.accent else colors.rule, RoundedCornerShape(7.dp))
                .padding(horizontal = 8.dp, vertical = 4.dp),
        ) {
            Text(
                text = if (granted) "Active" else "Grant ›",
                color = if (granted) colors.accent else colors.text,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}
