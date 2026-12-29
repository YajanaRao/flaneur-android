package com.yajanarao.flaneur.ui

import android.graphics.Rect
import android.app.AlarmManager
import android.content.Intent
import android.os.BatteryManager
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.Settings
import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.animate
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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Icon
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yajanarao.flaneur.R
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.yajanarao.flaneur.data.AppShortcut
import com.yajanarao.flaneur.data.InstalledApp
import com.yajanarao.flaneur.data.SystemActions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
    motion: SearchMotion,
    onPreviewSearch: () -> Unit,
    onWidgets: (Boolean) -> Unit,
    onEditWidgets: (Boolean) -> Unit,
    onOpenApps: () -> Unit,
    onCloseApps: () -> Unit,
    updateTag: String?,
    onUpdate: () -> Unit,
    state: LauncherUiState,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    onToggleDnd: () -> Unit,
    onLaunchApp: (InstalledApp, Rect?) -> Unit,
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
    PredictiveBackHandler(enabled = state.searchOpen && !state.typing) { events ->
        try {
            events.collect { motion.track(1f - it.progress) }
            onCloseApps()
        } catch (cancel: CancellationException) {
            motion.settle(true)
            throw cancel
        }
    }
    BackHandler(
        enabled = state.activeScrubLetter != null ||
            state.expandedAnchorPackage != null ||
            (!state.searchOpen && state.permissionStatus.isDefaultHome),
    ) {
        when {
            state.activeScrubLetter != null -> onScrubLetter(null)
            state.expandedAnchorPackage != null -> onToggleExpand(state.expandedAnchorPackage)
            else -> Unit // Swallow back on resting Home screen when set as default launcher
        }
    }

    val hidden by remember { derivedStateOf { motion.progress >= 1f } }
    val preview by remember { derivedStateOf { motion.progress > 0f } }
    val feedback = LocalHapticFeedback.current
    val settings = {
        feedback.performHapticFeedback(HapticFeedbackType.LongPress)
        onOpenSettings()
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .layout { measurable, constraints ->
                // Keep Home composed, but skip layout, drawing and touches behind Search.
                if (state.searchOpen && hidden) {
                    layout(constraints.maxWidth, constraints.maxHeight) {}
                } else {
                    val home = measurable.measure(constraints)
                    layout(home.width, home.height) { home.place(0, 0) }
                }
            }
            .graphicsLayer {
                alpha = (1f - motion.progress * 1.5f).coerceAtLeast(0f)
                translationY = -motion.progress * 32.dp.toPx()
            }
            .statusBarsPadding()
            .navigationBarsPadding()
            .then(if (state.widgetsOpen || state.editingWidgets) Modifier else Modifier.searchSwipe(
                motion, closing = false, onStart = onPreviewSearch, onLongSwipe = onOpenSearch, onCommit = onOpenApps,
            )),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            WidgetPage(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                picking = state.widgetsOpen,
                onPicking = onWidgets,
                editing = state.editingWidgets,
                onEditing = onEditWidgets,
                onLongPress = settings,
                dashboardCard = { edit -> DashboardActions(edit) },
                header = {
                    CalmTopHeader(onLongPressSettings = settings)
                    if (updateTag != null) {
                        Text(
                            text = "↑  Flaneur $updateTag available  ·  Update",
                            color = LocalFlaneurColors.current.accent,
                            modifier = Modifier.fillMaxWidth().clickable(onClick = onUpdate).padding(14.dp),
                        )
                    }
                },
            )
            if (!state.widgetsOpen && !state.editingWidgets) {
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

    if ((state.searchOpen || preview) && !state.typing) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
                .graphicsLayer {
                    alpha = motion.progress
                    translationY = (1f - motion.progress) * 144.dp.toPx()
                }
                .searchSwipe(motion, closing = true, onCommit = onCloseApps),
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                AppDrawer(
                    motion = motion,
                    onClose = onCloseApps,
                    state = state,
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
                            onLaunchApp(app, null)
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

            BottomSearchPill(onClick = onOpenSearch)
        }
    }
}

@Composable
private fun CalmTopHeader(
    onLongPressSettings: () -> Unit,
) {
    val colors = LocalFlaneurColors.current
    val context = LocalContext.current

    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            val remainder = 60_000L - (nowMillis % 60_000L)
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
            .padding(start = 22.dp, end = 22.dp, top = 14.dp, bottom = 8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = timeText,
                modifier = Modifier.clickable { openDashboardIntent(context, Intent(AlarmClock.ACTION_SHOW_ALARMS)) },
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
                modifier = Modifier.clickable {
                    val uri = CalendarContract.CONTENT_URI.buildUpon().appendPath("time")
                        .appendPath(System.currentTimeMillis().toString()).build()
                    openDashboardIntent(context, Intent(Intent.ACTION_VIEW, uri))
                }.padding(vertical = 12.dp),
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DashboardActions(onEdit: (() -> Unit)?) {
    fun Modifier.action(click: () -> Unit) =
        if (onEdit == null) this else combinedClickable(onLongClick = onEdit, onClick = click)
    val colors = LocalFlaneurColors.current
    val context = LocalContext.current
    val alarms = remember { context.getSystemService(AlarmManager::class.java) }
    val battery = remember { context.getSystemService(BatteryManager::class.java) }
    var alarm by remember { mutableStateOf<AlarmManager.AlarmClockInfo?>(null) }
    var charge by remember { mutableStateOf("") }
    LifecycleResumeEffect(context) {
        fun refresh() {
            alarm = runCatching { alarms?.nextAlarmClock }.getOrNull()
            val level = battery?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
            charge = when {
                level !in 0..100 -> "Battery"
                battery?.isCharging == true -> "$level% · Charging"
                else -> "$level% · Battery"
            }
        }
        val receiver = object : android.content.BroadcastReceiver() {
            override fun onReceive(context: android.content.Context, intent: Intent) = refresh()
        }
        val filter = android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED).apply {
            addAction(AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED)
        }
        refresh()
        androidx.core.content.ContextCompat.registerReceiver(
            context, receiver, filter, androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        onPauseOrDispose { context.unregisterReceiver(receiver) }
    }
    val next = alarm?.let {
        val date = Date(it.triggerTime)
        "${SimpleDateFormat("EEE", Locale.getDefault()).format(date)} ${DateFormat.getTimeFormat(context).format(date)}"
    }
    Column(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(colors.surfaceSolid.copy(alpha = 0.72f)),
    ) {
        Row(Modifier.fillMaxWidth()) {
            Column(Modifier.weight(1f).action {
                openDashboardIntent(context, Intent(AlarmClock.ACTION_SHOW_ALARMS))
            }.padding(18.dp)) {
                Text("Next alarm", color = colors.muted, fontSize = 13.sp)
                Text(next ?: "Set alarm", color = colors.text, fontSize = 17.sp)
            }
            Column(Modifier.weight(1f).action {
                openDashboardIntent(context, Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS))
            }.padding(18.dp)) {
                Text("Power", color = colors.muted, fontSize = 13.sp)
                Text(charge, color = colors.text, fontSize = 16.sp)
            }
        }
        HorizontalDivider(Modifier.padding(horizontal = 18.dp), color = colors.rule)
        Row(Modifier.fillMaxWidth()) {
            Text("Timers", color = colors.accent, modifier = Modifier.weight(1f).action {
                openDashboardIntent(context, Intent(AlarmClock.ACTION_SHOW_TIMERS))
            }.padding(18.dp))
            Text("New event", color = colors.accent, modifier = Modifier.weight(1f).action {
                openDashboardIntent(context, Intent(Intent.ACTION_INSERT).setType("vnd.android.cursor.dir/event"))
            }.padding(18.dp))
        }
    }
}

private fun openDashboardIntent(context: android.content.Context, intent: Intent) {
    if (!SystemActions.startActivitySafely(context, intent)) {
        android.widget.Toast.makeText(context, "No app available for this action", android.widget.Toast.LENGTH_SHORT).show()
    }
}

@Composable
private fun AppDrawer(
    motion: SearchMotion,
    onClose: () -> Unit,
    state: LauncherUiState,
    onLaunchApp: (InstalledApp, Rect?) -> Unit,
    onToggleExpand: (String) -> Unit,
    onLaunchShortcut: (InstalledApp, AppShortcut) -> Unit,
    onPinShortcut: (InstalledApp, AppShortcut) -> Unit,
    onOpenActionSheet: (InstalledApp) -> Unit,
    onOpenDefaultHomeSettings: () -> Unit,
) {
    val colors = LocalFlaneurColors.current
    val list = rememberLazyListState()
    val density = LocalDensity.current
    val pull = remember(motion, density) {
        object : NestedScrollConnection {
            var distance = 0f
            val travel = with(density) { 144.dp.toPx() }
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput || list.canScrollBackward) return Offset.Zero
                if (distance == 0f && available.y <= 0f) return Offset.Zero
                distance = (distance + available.y).coerceIn(0f, travel)
                motion.track(1f - distance / travel)
                return Offset(0f, available.y)
            }
            override suspend fun onPreFling(available: Velocity): Velocity {
                if (distance <= 0f) return Velocity.Zero
                if (distance > travel / 3) onClose() else motion.settle(true)
                distance = 0f
                return available
            }
        }
    }
    val recent = state.searchHits.filterIsInstance<SearchHit.RecentApp>()
    LazyColumn(
        state = list,
        modifier = Modifier.fillMaxSize().nestedScroll(pull).padding(start = 14.dp, end = 28.dp),
    ) {
        fun androidx.compose.foundation.lazy.LazyListScope.section(name: String, apps: List<InstalledApp>) {
            if (apps.isEmpty()) return
            item(key = name) {
                Text(name, color = colors.accent, fontSize = 14.sp, modifier = Modifier.padding(12.dp))
            }
            items(apps, key = { "$name:${it.componentName.flattenToShortString()}" }) { app ->
                val key = "$name:${app.componentName.flattenToShortString()}"
                AnchorItemBlock(
                    app = app,
                    isExpanded = state.expandedAnchorPackage == key,
                    isDefaultHome = state.permissionStatus.isDefaultHome,
                    onLaunchApp = { bounds -> onLaunchApp(app, bounds) },
                    onToggleExpand = { onToggleExpand(key) },
                    onLaunchShortcut = { onLaunchShortcut(app, it) },
                    onPinShortcut = { onPinShortcut(app, it) },
                    onLongPressApp = { onOpenActionSheet(app) },
                    onOpenDefaultHomeSettings = onOpenDefaultHomeSettings,
                )
            }
        }
        section("Pinned", state.pinnedApps)
        section("Recent", recent.filter { it.ageLabel.isNotBlank() }.map { it.app })
        section("All apps", state.installedApps)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AnchorItemBlock(
    app: InstalledApp,
    isExpanded: Boolean,
    isDefaultHome: Boolean,
    onLaunchApp: (Rect) -> Unit,
    onToggleExpand: () -> Unit,
    onLaunchShortcut: (AppShortcut) -> Unit,
    onPinShortcut: (AppShortcut) -> Unit,
    onLongPressApp: () -> Unit,
    onOpenDefaultHomeSettings: () -> Unit,
) {
    val colors = LocalFlaneurColors.current
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    var reveal by remember(app.packageName) { mutableFloatStateOf(if (isExpanded) 1f else 0f) }
    var dragging by remember(app.packageName) { mutableStateOf(false) }
    val travel = with(density) { 80.dp.toPx() }
    val canExpand = app.shortcuts.isNotEmpty() || !isDefaultHome
    val iconBounds = remember(app.packageName) { Rect() }
    LaunchedEffect(isExpanded, dragging) {
        val target = if (isExpanded) 1f else 0f
        if (!dragging && reveal != target) {
            animate(reveal, target, animationSpec = tween(FlaneurMotion.SNAP_BACK_MS, easing = FlaneurMotion.EaseOut)) { value, _ ->
                reveal = value
            }
        }
    }
    fun toggle() {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        onToggleExpand()
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(if (isExpanded) colors.rowHover else androidx.compose.ui.graphics.Color.Transparent)
                .pointerInput(app.packageName, isExpanded, canExpand, travel) {
                    if (!canExpand && !isExpanded) return@pointerInput
                    detectHorizontalDragGestures(
                        onDragStart = { dragging = true },
                        onHorizontalDrag = { _, dragAmount ->
                            reveal = (reveal + dragAmount / travel).coerceIn(0f, 1f)
                        },
                        onDragEnd = {
                            dragging = false
                            if ((reveal >= 0.5f) != isExpanded) toggle()
                        },
                        onDragCancel = { dragging = false },
                    )
                }
                .combinedClickable(
                    onClick = { onLaunchApp(Rect(iconBounds)) },
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onLongPressApp()
                    },
                ),
        ) {
            // Vertical trunk tail beneath parent icon when expanded
            if (reveal > 0f) {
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
                    size = 32.dp,
                    cornerRadius = 8.dp,
                    modifier = Modifier.onGloballyPositioned { coordinates ->
                        val origin = coordinates.positionOnScreen()
                        val x = origin.x.toInt()
                        val y = origin.y.toInt()
                        iconBounds.set(x, y, x + coordinates.size.width, y + coordinates.size.height)
                    },
                )

                Text(
                    text = app.label,
                    color = colors.text,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )

                if (canExpand || isExpanded) {
                    val tint = if (isExpanded) colors.accent else colors.muted
                    Canvas(
                        Modifier.size(48.dp)
                            .semantics { contentDescription = if (isExpanded) "Collapse shortcuts" else "Show shortcuts" }
                            .clickable { toggle() }
                            .graphicsLayer { rotationZ = reveal * 90f },
                    ) {
                        val tip = center + Offset(2.dp.toPx(), 0f)
                        for (sign in listOf(-1, 1)) {
                            drawLine(tint, center + Offset(-2.dp.toPx(), sign * 4.dp.toPx()), tip, 1.6.dp.toPx(), StrokeCap.Round)
                        }
                    }
                }
            }
        }

        if (isExpanded || dragging || reveal > 0f) {
            Column(Modifier.clipToBounds().layout { measurable, constraints ->
                val children = measurable.measure(constraints)
                layout(children.width, (children.height * reveal).toInt()) { children.place(0, 0) }
            }) {
                if (app.shortcuts.isNotEmpty()) {
                    app.shortcuts.forEachIndexed { idx, shortcut ->
                        TrunkChildRow(
                            title = shortcut.displayLabel,
                            icon = shortcut.icon,
                            glyph = "›",
                            isLast = idx == app.shortcuts.lastIndex,
                            onClick = { onLaunchShortcut(shortcut) },
                            onLongClick = { onPinShortcut(shortcut) },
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
                }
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
    val haptic = LocalHapticFeedback.current

    Column(
        modifier = modifier
            .width(24.dp)
            .fillMaxHeight()
            .pointerInput(letters) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var previous = -1
                    fun emitForY(y: Float) {
                        if (letters.isEmpty() || size.height <= 0) return
                        val ratio = (y / size.height.toFloat()).coerceIn(0f, 0.999f)
                        val idx = (ratio * letters.size).toInt().coerceIn(0, letters.lastIndex)
                        if (idx != previous) {
                            previous = idx
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onScrubLetter(letters[idx])
                        }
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
        if (activeLetter == null) return@Column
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
    val surface = colors.surfaceSolid.copy(alpha = 0.86f)
    val button = Modifier.size(56.dp).clip(CircleShape)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(32.dp, Alignment.CenterHorizontally),
    ) {
        Box(
            modifier = button
                .background(surface)
                .semantics { contentDescription = quickSlot.label }
                .combinedClickable(
                    role = Role.Button,
                    onClick = onQuickSlotTap,
                    onLongClickLabel = "Change shortcut",
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onQuickSlotLongPress()
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            when {
                quickSlot.app == null -> Icon(painterResource(R.drawable.ic_add_shortcut), null, tint = colors.text)
                quickSlot.isCustomPinned || quickSlot.shortcut == null -> AppIconView(
                    icon = quickSlot.shortcut?.icon ?: quickSlot.app.icon,
                    label = quickSlot.label,
                    size = 32.dp,
                )
                else -> Icon(painterResource(R.drawable.ic_scan), null, tint = colors.text)
            }
        }
        Box(
            modifier = button
                .background(if (isDndActive) colors.accent else surface)
                .toggleable(value = isDndActive, role = Role.Switch) { onDndTap() },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painterResource(R.drawable.ic_moon), "Do Not Disturb",
                tint = if (isDndActive) colors.onAccent else colors.text,
            )
        }
        Box(
            modifier = button.background(surface).clickable(role = Role.Button, onClick = onCameraTap),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(R.drawable.ic_camera), "Camera", tint = colors.text)
        }
    }
}

@Composable
private fun BottomSearchPill(onClick: () -> Unit) {
    val colors = LocalFlaneurColors.current
    val pillShape = RoundedCornerShape(28.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .clip(pillShape)
                .background(colors.surfaceSolid.copy(alpha = 0.78f))
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val iconColor = colors.muted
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
                color = colors.muted,
                fontSize = 15.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
