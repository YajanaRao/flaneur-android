package com.yajanarao.flaneur.ui

import android.app.Activity
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Intent
import android.graphics.Outline
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.view.View
import android.view.ViewOutlineProvider
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LifecycleStartEffect
import kotlin.math.roundToInt

private const val DASHBOARD = -1
private const val PREVIEW = -2

@Composable
fun WidgetPage(
    modifier: Modifier,
    picking: Boolean,
    onPicking: (Boolean) -> Unit,
    editing: Boolean,
    onEditing: (Boolean) -> Unit,
    onLongPress: () -> Unit,
    dashboardCard: @Composable ((() -> Unit)?) -> Unit,
    header: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val colors = LocalFlaneurColors.current
    val density = LocalDensity.current.density
    val host = remember { AppWidgetHost(context, 1) }
    val manager = remember { AppWidgetManager.getInstance(context) }
    val prefs = remember { context.getSharedPreferences("widgets", 0) }
    var ids by remember {
        val saved = prefs.getString("order", "").orEmpty().split(',').mapNotNull { it.toIntOrNull() }
        mutableStateOf(if (prefs.contains("dashboardOrder")) saved else listOf(DASHBOARD) + saved)
    }
    var pending by rememberSaveable { mutableIntStateOf(AppWidgetManager.INVALID_APPWIDGET_ID) }
    val scroll = rememberLazyListState()
    val focus = LocalFocusManager.current
    var query by rememberSaveable { mutableStateOf("") }
    var selected by rememberSaveable { mutableStateOf<AppWidgetProviderInfo?>(null) }
    var label by rememberSaveable { mutableStateOf<String?>(null) }
    var position by rememberSaveable { mutableIntStateOf(0) }
    var proposedHeight by rememberSaveable { mutableIntStateOf(0) }
    var proposedScale by rememberSaveable { mutableIntStateOf(100) }
    val placing = picking && label != null
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(picking) {
        if (!picking && pending == AppWidgetManager.INVALID_APPWIDGET_ID) {
            query = ""
            label = null
            selected = null
        }
    }
    LaunchedEffect(placing, position) {
        if (placing) scroll.scrollToItem(position + 1)
    }
    LifecycleStartEffect(host) {
        runCatching { host.startListening() }.onFailure { error = "Widget access is unavailable." }
        onStopOrDispose { runCatching { host.stopListening() } }
    }

    fun save(order: List<Int>) {
        ids = order
        prefs.edit().putString("order", order.joinToString(",")).putBoolean("dashboardOrder", true).apply()
    }
    fun place(id: Int) {
        if (id != DASHBOARD) prefs.edit().putInt("height:$id", proposedHeight).putInt("scale:$id", proposedScale).apply()
        save(ids.toMutableList().apply { add(position.coerceIn(0, size), id) })
        scroll.requestScrollToItem(position + 1)
        onPicking(false)
        onEditing(false)
    }
    fun finish(accepted: Boolean) {
        val id = pending
        pending = AppWidgetManager.INVALID_APPWIDGET_ID
        if (id == AppWidgetManager.INVALID_APPWIDGET_ID) return
        if (accepted && runCatching { manager.getAppWidgetInfo(id) }.getOrNull() != null) {
            place(id)
        } else {
            runCatching { host.deleteAppWidgetId(id) }
        }
    }
    fun failed() {
        finish(false)
        error = "Couldn’t add this widget. Try another one."
    }
    val configure = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        finish(it.resultCode == Activity.RESULT_OK)
    }
    fun configureIfNeeded() {
        runCatching {
            val info = checkNotNull(manager.getAppWidgetInfo(pending))
            val component = info.configure
            if (component == null) finish(true)
            else configure.launch(
                Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE)
                    .setComponent(component).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, pending)
            )
        }.onFailure { failed() }
    }
    val bind = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == Activity.RESULT_OK) configureIfNeeded() else finish(false)
    }
    fun add(info: AppWidgetProviderInfo) {
        if (pending != AppWidgetManager.INVALID_APPWIDGET_ID) return
        error = null
        runCatching {
            pending = host.allocateAppWidgetId()
            if (manager.bindAppWidgetIdIfAllowed(pending, info.provider)) configureIfNeeded()
            else bind.launch(
                Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, pending)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
            )
        }.onFailure { failed() }
    }
    fun back() {
        when {
            placing -> {
                label = null
                selected = null
            }
            picking -> onPicking(false)
            else -> onEditing(false)
        }
        error = null
    }
    BackHandler(enabled = picking || editing) { back() }
    Column(modifier) {
        error?.let { Text(it, color = colors.text) }
        if (picking && !placing) {
            WidgetPicker(
                manager, DASHBOARD !in ids, query, onQuery = { query = it },
                onSelect = { choice ->
                    focus.clearFocus()
                    position = ids.size
                    selected = choice.info
                    label = choice.label
                    proposedHeight = ((choice.info?.minHeight ?: 0) / density).roundToInt().coerceAtLeast(72)
                    proposedScale = 100
                },
                onCancel = ::back,
                dashboardPreview = { dashboardCard(null) },
            )
        } else {
            val rows = if (placing) ids.toMutableList().apply { add(position, PREVIEW) } else ids
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth().pointerInput(placing, editing) {
                    if (!placing && !editing) detectTapGestures(onLongPress = { onLongPress() })
                },
                state = scroll,
                userScrollEnabled = scroll.canScrollForward || scroll.canScrollBackward,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 12.dp),
            ) {
                item(key = "today") { header() }
                itemsIndexed(rows, key = { _, id -> id }) { index, id ->
                    val info = if (id == PREVIEW) selected else remember(id) {
                        if (id == DASHBOARD) null else runCatching { manager.getAppWidgetInfo(id) }.getOrNull()
                    }
                    val initial = ((info?.minHeight ?: 0) / density).roundToInt().coerceAtLeast(72)
                    var height by remember(id) { mutableIntStateOf(prefs.getInt("height:$id", initial)) }
                    var scale by remember(id) { mutableIntStateOf(prefs.getInt("scale:$id", 100)) }
                    Column(Modifier.padding(horizontal = 16.dp).then(
                        if (id == PREVIEW) Modifier.border(2.dp, colors.accent, RoundedCornerShape(24.dp))
                        else Modifier
                    )) {
                        if (id == PREVIEW) {
                            if (info == null) dashboardCard(null)
                            else WidgetPreview(info, Modifier.widgetSize(info, proposedHeight, proposedScale).padding(8.dp))
                        } else if (id == DASHBOARD) {
                            if (placing || editing) dashboardCard(null) else dashboardCard { onEditing(true) }
                        } else if (info == null) Text("Widget unavailable", color = colors.muted)
                        else AndroidView(
                            modifier = Modifier.widgetSize(info, height, scale),
                            factory = { ctx ->
                                host.createView(ctx, id, info).apply {
                                    outlineProvider = WidgetOutline
                                    clipToOutline = true
                                    addOnLayoutChangeListener { view, _, _, _, _, _, _, _, _ ->
                                        val d = view.resources.displayMetrics.density
                                        val w = view.width / d
                                        val h = view.height / d
                                        if (w <= 0 || h <= 0) return@addOnLayoutChangeListener
                                        try {
                                            if (Build.VERSION.SDK_INT >= 31) {
                                                updateAppWidgetSize(Bundle(), listOf(SizeF(w, h)))
                                            } else {
                                                @Suppress("DEPRECATION")
                                                updateAppWidgetSize(Bundle(), w.toInt(), h.toInt(), w.toInt(), h.toInt())
                                            }
                                        } catch (_: SecurityException) {
                                            error = "This widget no longer has access. Try adding it again."
                                        }
                                    }
                                }
                            },
                        )
                        if (editing && !placing) {
                            WidgetControls(index, rows.size, info, height, scale,
                                onMove = { target ->
                                    save(ids.toMutableList().apply { add(target, removeAt(index)) })
                                    scroll.requestScrollToItem(target + 1)
                                },
                                onResize = {
                                    height = it
                                    prefs.edit().putInt("height:$id", it).apply()
                                },
                                onScale = {
                                    scale = it
                                    prefs.edit().putInt("scale:$id", it).apply()
                                },
                                onRemove = {
                                    if (id != DASHBOARD) {
                                        runCatching { host.deleteAppWidgetId(id) }
                                        prefs.edit().remove("height:$id").remove("scale:$id").apply()
                                    }
                                    save(ids - id)
                                },
                            )
                        }
                    }
                }
            }
            if (placing) {
                Text(label.orEmpty(), Modifier.padding(horizontal = 16.dp), color = colors.text, fontSize = 16.sp)
                WidgetControls(position, rows.size, selected, proposedHeight, proposedScale,
                    onMove = { position = it }, onResize = { proposedHeight = it }, onScale = { proposedScale = it })
            }
            if (placing || editing) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    if (placing) {
                        TextButton(onClick = ::back) { Text("Back") }
                        TextButton(onClick = { selected?.let { add(it) } ?: place(DASHBOARD) }) { Text("Place widget") }
                    } else {
                        TextButton(onClick = { onPicking(true) }) { Text("Add widget") }
                        TextButton(onClick = ::back) { Text("Done") }
                    }
                }
            }
        }
    }
}

private object WidgetOutline : ViewOutlineProvider() {
    override fun getOutline(view: View, outline: Outline) {
        outline.setRoundRect(
            view.paddingLeft, view.paddingTop,
            view.width - view.paddingRight, view.height - view.paddingBottom,
            8f * view.resources.displayMetrics.density,
        )
    }
}

private fun Modifier.widgetSize(info: AppWidgetProviderInfo, height: Int, percent: Int) = layout { measurable, constraints ->
    val scale = percent / 100f
    val width = constraints.maxWidth
    var baseWidth = width
    var baseHeight = height.dp.roundToPx()
    // A fixed widget's minHeight is a grid hint, not its rendered height at full width.
    if (info.resizeMode == AppWidgetProviderInfo.RESIZE_NONE && info.minWidth > 0 && info.minHeight > 0) {
        val cell = (width - 8.dp.toPx()) / 4f
        val gap = 6.dp.toPx()
        val hasGrid = Build.VERSION.SDK_INT >= 31 && info.targetCellWidth > 0 && info.targetCellHeight > 0
        val columns = if (Build.VERSION.SDK_INT >= 31 && hasGrid) info.targetCellWidth
            else ((info.minWidth / density + 30f) / 70f).roundToInt().coerceAtLeast(1)
        val rows = if (Build.VERSION.SDK_INT >= 31 && hasGrid) info.targetCellHeight
            else ((info.minHeight / density + 30f) / 70f).roundToInt().coerceAtLeast(1)
        baseWidth = (cell * columns.coerceAtMost(4) - gap).roundToInt().coerceIn(1, width)
        baseHeight = (cell * rows - gap).roundToInt().coerceIn(baseHeight, maxOf(baseHeight, 600.dp.roundToPx()))
    }
    val childWidth = minOf(baseWidth, (width / scale).toInt())
    val child = measurable.measure(Constraints.fixed(childWidth, baseHeight))
    layout(width, (child.height * scale).roundToInt()) {
        child.placeWithLayer(((width - child.width * scale) / 2).roundToInt(), 0) {
            transformOrigin = TransformOrigin(0f, 0f)
            scaleX = scale
            scaleY = scale
        }
    }
}

@Composable
private fun WidgetControls(
    index: Int, count: Int, info: AppWidgetProviderInfo?, height: Int, scale: Int,
    onMove: (Int) -> Unit, onResize: (Int) -> Unit, onScale: (Int) -> Unit, onRemove: (() -> Unit)? = null,
) {
    val range = info?.heightRange(LocalDensity.current.density)
    val colors = LocalFlaneurColors.current
    if (range != null) {
        val resizable = range.first < range.last
        val value = if (resizable) height else scale
        val limits = if (resizable) range else 70..140
        val step = if (resizable) 48 else 10
        val change = if (resizable) onResize else onScale
        Row(
            Modifier.fillMaxWidth().background(colors.surfaceSolid, RoundedCornerShape(16.dp)),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            TextButton(enabled = value > limits.first, onClick = { change((value - step).coerceIn(limits)) }) { Text("−", fontSize = 20.sp) }
            Text(if (resizable) "Height · $height dp" else "Scale · $scale%", color = colors.text)
            TextButton(enabled = value < limits.last, onClick = { change((value + step).coerceIn(limits)) }) { Text("+", fontSize = 20.sp) }
        }
    }
    Row(
        Modifier.fillMaxWidth().background(LocalFlaneurColors.current.surfaceSolid, RoundedCornerShape(16.dp)),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        if (count > 1) {
            TextButton(enabled = index > 0, onClick = { onMove(index - 1) }) { Text("Up") }
            TextButton(enabled = index < count - 1, onClick = { onMove(index + 1) }) { Text("Down") }
        }
        if (onRemove != null) TextButton(onClick = onRemove) { Text("Remove") }
    }
}
