package com.yajanarao.flaneur.ui

import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yajanarao.flaneur.data.AppShortcut
import com.yajanarao.flaneur.data.InstalledApp
import com.yajanarao.flaneur.data.LiveNotification
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
    updateTag: String?,
    onUpdate: () -> Unit,
    state: LauncherUiState,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    onToggleDnd: () -> Unit,
    onOtpTap: (LiveNotification) -> Unit,
    onNotificationTap: (LiveNotification) -> Unit,
    onLaunchApp: (InstalledApp) -> Unit,
    onToggleExpand: (String) -> Unit,
    onLaunchShortcut: (InstalledApp, AppShortcut) -> Unit,
    onPinShortcut: (InstalledApp, AppShortcut) -> Unit,
    onOpenActionSheet: (InstalledApp) -> Unit,
    onOpenDefaultHomeSettings: () -> Unit,
    onScrubLetter: (String?) -> Unit,
    appsForLetter: (String) -> List<InstalledApp>,
    onQuickSlotTap: () -> Unit,
    onQuickSlotLongPress: () -> Unit,
    onCameraTap: () -> Unit,
) {
    val colors = LocalFlaneurColors.current

    BackHandler(
        enabled = state.activeScrubLetter != null ||
            state.expandedAnchorPackage != null ||
            state.permissionStatus.isDefaultHome,
    ) {
        when {
            state.activeScrubLetter != null -> onScrubLetter(null)
            state.expandedAnchorPackage != null -> onToggleExpand(state.expandedAnchorPackage)
            else -> Unit // Swallow back on resting Home screen when set as default launcher
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(
                    brush = Brush.radialGradient(
                        colorStops = arrayOf(
                            0.0f to colors.wallpaperTop,
                            0.56f to colors.wallpaperMid,
                            1.0f to colors.wallpaperBottom,
                        ),
                        center = Offset(size.width * 0.42f, 0f),
                        radius = maxOf(size.width, size.height) * 0.92f,
                    )
                )
            }
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            CalmTopHeader(
                onPullDownSearch = onOpenSearch,
                onLongPressSettings = onOpenSettings,
            )

            // Main bottom-weighted thumb zone + right-edge A-Z scrub rail
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                ThumbZone(
                    state = state,
                    onOpenSettings = onOpenSettings,
                    updateTag = updateTag,
                    onUpdate = onUpdate,
                    onToggleDnd = onToggleDnd,
                    onOtpTap = onOtpTap,
                    onNotificationTap = onNotificationTap,
                    onLaunchApp = onLaunchApp,
                    onToggleExpand = onToggleExpand,
                    onLaunchShortcut = onLaunchShortcut,
                    onPinShortcut = onPinShortcut,
                    onOpenActionSheet = onOpenActionSheet,
                    onOpenDefaultHomeSettings = onOpenDefaultHomeSettings,
                )

                if (state.availableLetters.isNotEmpty()) {
                    AzScrubRail(
                        letters = state.availableLetters,
                        activeLetter = state.activeScrubLetter,
                        onScrubLetter = onScrubLetter,
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 3.dp, top = 8.dp, bottom = 8.dp),
                    )
                }

                val activeLetter = state.activeScrubLetter
                if (activeLetter != null) {
                    AzOverlay(
                        letter = activeLetter,
                        apps = appsForLetter(activeLetter),
                        onAppClick = { app ->
                            onScrubLetter(null)
                            onLaunchApp(app)
                        },
                        onAppLongPress = { app ->
                            onScrubLetter(null)
                            onOpenActionSheet(app)
                        },
                        onClose = { onScrubLetter(null) },
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = 14.dp, end = 28.dp, top = 4.dp, bottom = 6.dp),
                    )
                }
            }

            QuickActionStrip(
                quickSlot = state.quickSlot,
                isDndActive = state.isDndActive,
                onQuickSlotTap = onQuickSlotTap,
                onQuickSlotLongPress = onQuickSlotLongPress,
                onDndTap = onToggleDnd,
                onCameraTap = onCameraTap,
            )

            BottomSearchPill(onClick = onOpenSearch)
        }
    }
}

@Composable
private fun CalmTopHeader(
    onPullDownSearch: () -> Unit,
    onLongPressSettings: () -> Unit,
) {
    val colors = LocalFlaneurColors.current
    val context = LocalContext.current
    val density = LocalDensity.current
    val pullThresholdPx = with(density) { 36.dp.toPx() }

    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            val remainder = 1000L - (nowMillis % 1000L)
            delay(remainder.coerceAtLeast(250L))
        }
    }

    val is24Hour = DateFormat.is24HourFormat(context)
    val timeFormatter = remember(is24Hour) {
        SimpleDateFormat(if (is24Hour) "HH:mm" else "h:mm", Locale.getDefault())
    }
    val dateFormatter = remember {
        SimpleDateFormat("EEE, MMM d", Locale.getDefault())
    }
    val nowDate = Date(nowMillis)
    val timeText = timeFormatter.format(nowDate)
    val dateText = dateFormatter.format(nowDate)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .pointerInput(Unit) {
                detectTapGestures(onLongPress = { onLongPressSettings() })
            }
            .pointerInput(pullThresholdPx) {
                var accumulated = 0f
                var triggered = false
                detectVerticalDragGestures(
                    onDragStart = {
                        accumulated = 0f
                        triggered = false
                    },
                    onVerticalDrag = { _, dragAmount ->
                        if (dragAmount > 0f && !triggered) {
                            accumulated += dragAmount
                            if (accumulated >= pullThresholdPx) {
                                triggered = true
                                onPullDownSearch()
                            }
                        }
                    },
                )
            }
            .padding(start = 22.dp, end = 22.dp, top = 14.dp, bottom = 8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = timeText,
                color = colors.text,
                style = TextStyle(
                    fontSize = 36.sp,
                    fontWeight = FontWeight.Light,
                    letterSpacing = (-1.2).sp,
                    lineHeight = 38.sp,
                    fontFeatureSettings = "tnum",
                ),
            )
            Text(
                text = dateText,
                color = colors.muted,
                fontSize = 13.sp,
                fontWeight = FontWeight.Normal,
                modifier = Modifier.padding(bottom = 5.dp),
            )
        }
    }
}

@Composable
private fun ThumbZone(
    state: LauncherUiState,
    onOpenSettings: () -> Unit,
    updateTag: String?,
    onUpdate: () -> Unit,
    onToggleDnd: () -> Unit,
    onOtpTap: (LiveNotification) -> Unit,
    onNotificationTap: (LiveNotification) -> Unit,
    onLaunchApp: (InstalledApp) -> Unit,
    onToggleExpand: (String) -> Unit,
    onLaunchShortcut: (InstalledApp, AppShortcut) -> Unit,
    onPinShortcut: (InstalledApp, AppShortcut) -> Unit,
    onOpenActionSheet: (InstalledApp) -> Unit,
    onOpenDefaultHomeSettings: () -> Unit,
) {
    val colors = LocalFlaneurColors.current
    val scrollState = rememberScrollState()

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val viewportHeight = maxHeight
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(scrollState)
                .heightIn(min = viewportHeight)
                .pointerInput(Unit) {
                    detectTapGestures(onLongPress = { onOpenSettings() })
                }
                .padding(start = 14.dp, end = 28.dp, top = 4.dp, bottom = 6.dp),
            verticalArrangement = Arrangement.Bottom,
        ) {
            // Live & Context Zone (breathes ABOVE anchors so anchors stay put)
            if (updateTag != null) {
                Text(
                    text = "↑  Flaneur $updateTag available  ·  Update",
                    color = colors.accent,
                    fontSize = 14.sp,
                    modifier = Modifier.fillMaxWidth().clickable(onClick = onUpdate).padding(14.dp),
                )
            }
            LiveContextSection(
                isDndActive = state.isDndActive,
                mutedCount = state.mutedNotificationCount,
                otpNotification = state.otpNotification,
                unreadNotifications = state.unreadNotifications,
                onToggleDnd = onToggleDnd,
                onOtpTap = onOtpTap,
                onNotificationTap = onNotificationTap,
            )

            // Fixed Anchors Zone (NEVER reorders)
            if (state.pinnedApps.isNotEmpty()) {
                HorizontalDivider(
                    thickness = 1.dp,
                    color = colors.rule,
                    modifier = Modifier.padding(bottom = 6.dp),
                )

                Column(modifier = Modifier.fillMaxWidth()) {
                    for (app in state.pinnedApps) {
                        val isExpanded = state.expandedAnchorPackage == app.packageName
                        AnchorItemBlock(
                            app = app,
                            isExpanded = isExpanded,
                            isDefaultHome = state.permissionStatus.isDefaultHome,
                            onLaunchApp = { onLaunchApp(app) },
                            onToggleExpand = { onToggleExpand(app.packageName) },
                            onLaunchShortcut = { shortcut -> onLaunchShortcut(app, shortcut) },
                            onPinShortcut = { shortcut -> onPinShortcut(app, shortcut) },
                            onLongPressApp = { onOpenActionSheet(app) },
                            onOpenDefaultHomeSettings = onOpenDefaultHomeSettings,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveContextSection(
    isDndActive: Boolean,
    mutedCount: Int,
    otpNotification: LiveNotification?,
    unreadNotifications: List<LiveNotification>,
    onToggleDnd: () -> Unit,
    onOtpTap: (LiveNotification) -> Unit,
    onNotificationTap: (LiveNotification) -> Unit,
) {
    val colors = LocalFlaneurColors.current
    val hasContent = isDndActive || otpNotification != null || unreadNotifications.isNotEmpty()
    if (!hasContent) return

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (isDndActive) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surfaceRecessed)
                    .border(1.dp, colors.rule, RoundedCornerShape(12.dp))
                    .clickable(onClick = onToggleDnd)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                GlyphBadge(
                    glyph = "☾",
                    size = 24.dp,
                    cornerRadius = 6.dp,
                    background = colors.accentSoft,
                    contentColor = colors.accent,
                    fontSizeSp = 12f,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Do Not Disturb active",
                        color = colors.text,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val subtitle = if (mutedCount > 0) {
                        "$mutedCount muted · tap to disable"
                    } else {
                        "All notifications silenced · tap to disable"
                    }
                    Text(
                        text = subtitle,
                        color = colors.muted,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = "On",
                    color = colors.accent,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        } else {
            if (otpNotification != null && otpNotification.otpMatch != null) {
                val age = LauncherViewModel.formatRelativeAge(otpNotification.postTimeMillis)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.otpBg)
                        .border(1.dp, colors.trunkActive, RoundedCornerShape(12.dp))
                        .clickable { onOtpTap(otpNotification) }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    GlyphBadge(
                        glyph = "✉",
                        size = 24.dp,
                        cornerRadius = 6.dp,
                        background = colors.accentSoft,
                        contentColor = colors.accent,
                        fontSizeSp = 12f,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${otpNotification.title} · OTP",
                            color = colors.text,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "Tap to copy code · $age",
                            color = colors.muted,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(colors.accent)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = otpNotification.otpMatch.formattedCode,
                            color = colors.onAccent,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }

            for (notif in unreadNotifications) {
                val age = LauncherViewModel.formatRelativeAge(notif.postTimeMillis)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.surface)
                        .border(1.dp, colors.rule, RoundedCornerShape(12.dp))
                        .clickable { onNotificationTap(notif) }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.5.dp)
                            .clip(CircleShape)
                            .background(colors.accent),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = notif.title,
                                color = colors.text,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            Text(
                                text = "· ${notif.appLabel}",
                                color = colors.muted,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (notif.text.isNotBlank()) {
                            Text(
                                text = notif.text,
                                color = colors.muted,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Text(
                        text = age,
                        color = colors.muted,
                        fontSize = 11.5.sp,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AnchorItemBlock(
    app: InstalledApp,
    isExpanded: Boolean,
    isDefaultHome: Boolean,
    onLaunchApp: () -> Unit,
    onToggleExpand: () -> Unit,
    onLaunchShortcut: (AppShortcut) -> Unit,
    onPinShortcut: (AppShortcut) -> Unit,
    onLongPressApp: () -> Unit,
    onOpenDefaultHomeSettings: () -> Unit,
) {
    val colors = LocalFlaneurColors.current
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val dragOffsetPx = remember(app.packageName) { Animatable(0f) }
    val thresholdPx = with(density) { 40.dp.toPx() }
    val maxDampedPx = with(density) { 56.dp.toPx() }

    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(if (isExpanded) colors.rowHover else androidx.compose.ui.graphics.Color.Transparent)
                .pointerInput(app.packageName) {
                    var rawDrag = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { rawDrag = 0f },
                        onHorizontalDrag = { _, dragAmount ->
                            rawDrag = (rawDrag + dragAmount).coerceAtLeast(0f)
                            val damped = (rawDrag * 0.65f).coerceIn(0f, maxDampedPx)
                            scope.launch { dragOffsetPx.snapTo(damped) }
                        },
                        onDragEnd = {
                            val shouldToggle = rawDrag >= thresholdPx
                            rawDrag = 0f
                            if (shouldToggle) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onToggleExpand()
                            }
                            scope.launch {
                                dragOffsetPx.animateTo(
                                    targetValue = 0f,
                                    animationSpec = tween(
                                        durationMillis = FlaneurMotion.SNAP_BACK_MS,
                                        easing = FlaneurMotion.EaseOut,
                                    ),
                                )
                            }
                        },
                        onDragCancel = {
                            rawDrag = 0f
                            scope.launch {
                                dragOffsetPx.animateTo(
                                    targetValue = 0f,
                                    animationSpec = tween(
                                        durationMillis = FlaneurMotion.SNAP_BACK_MS,
                                        easing = FlaneurMotion.EaseOut,
                                    ),
                                )
                            }
                        },
                    )
                }
                .combinedClickable(
                    onClick = onLaunchApp,
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onLongPressApp()
                    },
                )
                .graphicsLayer {
                    translationX = dragOffsetPx.value
                },
        ) {
            // Vertical trunk tail beneath parent icon when expanded
            if (isExpanded) {
                val trunkColor = colors.trunk
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val trunkX = 25.dp.toPx()
                    val startY = 38.dp.toPx()
                    drawLine(
                        color = trunkColor,
                        start = Offset(trunkX, startY),
                        end = Offset(trunkX, size.height),
                        strokeWidth = 1.5.dp.toPx(),
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(11.dp),
            ) {
                AppIconView(
                    icon = app.icon,
                    label = app.label,
                    size = 30.dp,
                    cornerRadius = 8.dp,
                )

                Text(
                    text = app.label,
                    color = colors.text,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )

                // Peek chip (tap directly to expand/collapse trunk)
                val chipLabel = when {
                    app.shortcuts.isNotEmpty() -> {
                        val n = app.shortcuts.size
                        "$n ${if (n == 1) "action" else "actions"} ${if (isExpanded) "▾" else "▸"}"
                    }
                    else -> if (isExpanded) "▾" else "▸"
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(7.dp))
                        .background(if (isExpanded) colors.accentSoft else colors.surfaceRecessed)
                        .clickable(onClick = onToggleExpand)
                        .padding(horizontal = 8.dp, vertical = 3.5.dp),
                ) {
                    Text(
                        text = chipLabel,
                        color = if (isExpanded) colors.accent else colors.muted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }

        if (isExpanded) {
            if (app.shortcuts.isNotEmpty()) {
                app.shortcuts.forEachIndexed { idx, shortcut ->
                    TrunkChildRow(
                        title = shortcut.displayLabel,
                        meta = "hold to pin",
                        icon = shortcut.icon,
                        glyph = "›",
                        isLast = idx == app.shortcuts.lastIndex,
                        onClick = { onLaunchShortcut(shortcut) },
                        onLongClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onPinShortcut(shortcut)
                        },
                    )
                }
            } else if (!isDefaultHome) {
                TrunkChildRow(
                    title = "Set Flaneur as default home for shortcuts",
                    meta = "Settings",
                    glyph = "⚙",
                    isLast = true,
                    mutedRow = true,
                    onClick = onOpenDefaultHomeSettings,
                )
            } else {
                TrunkChildRow(
                    title = "No app shortcuts published",
                    glyph = "·",
                    isLast = true,
                    mutedRow = true,
                    onClick = onLaunchApp,
                )
            }
        }
    }
}

@Composable
private fun AzScrubRail(
    letters: List<String>,
    activeLetter: String?,
    onScrubLetter: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalFlaneurColors.current

    Column(
        modifier = modifier
            .width(24.dp)
            .fillMaxHeight()
            .pointerInput(letters) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    fun emitForY(y: Float) {
                        if (letters.isEmpty() || size.height <= 0) return
                        val ratio = (y / size.height.toFloat()).coerceIn(0f, 0.999f)
                        val idx = (ratio * letters.size).toInt().coerceIn(0, letters.lastIndex)
                        onScrubLetter(letters[idx])
                    }
                    emitForY(down.position.y)
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull() ?: break
                        if (!change.pressed) break
                        emitForY(change.position.y)
                        change.consume()
                    }
                }
            }
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        for (letter in letters) {
            val isActive = letter == activeLetter
            Text(
                text = letter,
                color = if (isActive) colors.accent else colors.muted.copy(alpha = 0.68f),
                fontSize = 9.5.sp,
                fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold,
                lineHeight = 10.sp,
                modifier = Modifier.graphicsLayer {
                    val s = if (isActive) 1.45f else 1f
                    scaleX = s
                    scaleY = s
                },
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AzOverlay(
    letter: String,
    apps: List<InstalledApp>,
    onAppClick: (InstalledApp) -> Unit,
    onAppLongPress: (InstalledApp) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalFlaneurColors.current
    val shape = RoundedCornerShape(18.dp)

    Column(
        modifier = modifier
            .clip(shape)
            .background(colors.surfaceSolid.copy(alpha = 0.96f))
            .border(1.dp, colors.rule, shape)
            .padding(14.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = letter,
                color = colors.accent,
                fontSize = 28.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(7.dp))
                    .background(colors.surfaceRecessed)
                    .clickable(onClick = onClose)
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            ) {
                Text(
                    text = "Close",
                    color = colors.muted,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }

        HorizontalDivider(
            thickness = 1.dp,
            color = colors.rule,
            modifier = Modifier.padding(vertical = 8.dp),
        )

        LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth()) {
            items(apps, key = { it.componentName.flattenToShortString() }) { app ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .combinedClickable(
                            onClick = { onAppClick(app) },
                            onLongClick = { onAppLongPress(app) },
                        )
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(11.dp),
                ) {
                    AppIconView(
                        icon = app.icon,
                        label = app.label,
                        size = 30.dp,
                        cornerRadius = 8.dp,
                    )
                    Text(
                        text = app.label,
                        color = colors.text,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun QuickActionStrip(
    quickSlot: QuickSlotTarget,
    isDndActive: Boolean,
    onQuickSlotTap: () -> Unit,
    onQuickSlotLongPress: () -> Unit,
    onDndTap: () -> Unit,
    onCameraTap: () -> Unit,
) {
    val colors = LocalFlaneurColors.current
    val haptic = LocalHapticFeedback.current
    val chipShape = RoundedCornerShape(12.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Slot 1: Pinned Shortcut (CRED Scan / user-pinned shortcut)
        Row(
            modifier = Modifier
                .weight(1f)
                .height(38.dp)
                .clip(chipShape)
                .background(colors.surface)
                .border(1.dp, colors.rule, chipShape)
                .combinedClickable(
                    onClick = onQuickSlotTap,
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onQuickSlotLongPress()
                    },
                )
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Text(text = quickSlot.glyph, color = colors.text, fontSize = 12.5.sp)
            Spacer(Modifier.width(5.dp))
            Text(
                text = quickSlot.label,
                color = colors.text,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // Slot 2: 1-Tap DND Toggle
        Row(
            modifier = Modifier
                .weight(1f)
                .height(38.dp)
                .clip(chipShape)
                .background(if (isDndActive) colors.accentSoft else colors.surface)
                .border(1.dp, if (isDndActive) colors.accent else colors.rule, chipShape)
                .clickable(onClick = onDndTap)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            val dndColor = if (isDndActive) colors.accent else colors.text
            Text(text = "☾", color = dndColor, fontSize = 12.5.sp)
            Spacer(Modifier.width(5.dp))
            Text(
                text = if (isDndActive) "DND On" else "DND",
                color = dndColor,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
        }

        // Slot 3: 1-Tap Camera
        Row(
            modifier = Modifier
                .weight(1f)
                .height(38.dp)
                .clip(chipShape)
                .background(colors.surface)
                .border(1.dp, colors.rule, chipShape)
                .clickable(onClick = onCameraTap)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Text(text = "◉", color = colors.text, fontSize = 12.5.sp)
            Spacer(Modifier.width(5.dp))
            Text(
                text = "Camera",
                color = colors.text,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun BottomSearchPill(onClick: () -> Unit) {
    val colors = LocalFlaneurColors.current
    val pillShape = RoundedCornerShape(23.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp)
                .clip(pillShape)
                .background(colors.surface)
                .border(1.dp, colors.rule, pillShape)
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val iconColor = colors.placeholder
            Canvas(modifier = Modifier.size(15.dp)) {
                val stroke = 1.8.dp.toPx()
                val radius = size.minDimension * 0.31f
                val center = Offset(size.width * 0.43f, size.height * 0.43f)
                drawCircle(
                    color = iconColor,
                    radius = radius,
                    center = center,
                    style = Stroke(width = stroke),
                )
                drawLine(
                    color = iconColor,
                    start = Offset(center.x + radius * 0.72f, center.y + radius * 0.72f),
                    end = Offset(size.width * 0.88f, size.height * 0.88f),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round,
                )
            }
            Text(
                text = "Search apps, people, actions…",
                color = colors.placeholder,
                fontSize = 14.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
