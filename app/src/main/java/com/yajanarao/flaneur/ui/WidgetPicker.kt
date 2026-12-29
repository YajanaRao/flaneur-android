package com.yajanarao.flaneur.ui

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.os.Build
import android.view.View
import android.widget.FrameLayout
import android.widget.RemoteViews
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import androidx.core.view.drawToBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

internal data class WidgetChoice(val info: AppWidgetProviderInfo?, val label: String) {
    val key = info?.provider?.flattenToString() ?: "dashboard"
}

internal fun AppWidgetProviderInfo.heightRange(density: Float): IntRange {
    val height = (minHeight / density).roundToInt().coerceAtLeast(72)
    if (resizeMode and AppWidgetProviderInfo.RESIZE_VERTICAL == 0) return height..height
    val min = (minResizeHeight / density).roundToInt().coerceIn(72, height)
    val max = if (Build.VERSION.SDK_INT >= 31 && maxResizeHeight > 0) {
        (maxResizeHeight / density).roundToInt()
    } else 600
    return min..max.coerceAtLeast(height)
}

@Composable
internal fun WidgetPicker(
    manager: AppWidgetManager,
    includeDashboard: Boolean,
    query: String,
    onQuery: (String) -> Unit,
    onSelect: (WidgetChoice) -> Unit,
    onCancel: () -> Unit,
    dashboardPreview: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val colors = LocalFlaneurColors.current
    val list = rememberLazyListState()
    var choices by remember { mutableStateOf<List<WidgetChoice>?>(null) }
    LaunchedEffect(includeDashboard) {
        choices = withContext(Dispatchers.IO) {
            val pm = context.packageManager
            val apps = runCatching { manager.installedProviders }.getOrDefault(emptyList())
                .filter { it.widgetCategory and AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN != 0 }
                .mapNotNull { info ->
                    runCatching {
                        val app = pm.getApplicationInfo(info.provider.packageName, 0).loadLabel(pm).toString()
                        val name = info.loadLabel(pm)
                        WidgetChoice(info, if (app == name) name else "$app · $name")
                    }.getOrNull()
                }.sortedBy { it.label.lowercase() }
            if (includeDashboard) listOf(WidgetChoice(null, "Flaneur · Alarm & battery")) + apps else apps
        }
    }
    val filtered = remember(choices, query) {
        val terms = query.trim().split(Regex("\\s+"))
        choices.orEmpty().filter { item -> terms.all { item.label.contains(it, ignoreCase = true) } }
    }
    Column(Modifier.fillMaxSize().imePadding().padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Add widget", Modifier.weight(1f), color = colors.text, fontSize = 22.sp)
            TextButton(onClick = onCancel) { Text("Cancel") }
        }
        OutlinedTextField(
            value = query,
            onValueChange = { onQuery(it); list.requestScrollToItem(0) },
            placeholder = { Text("Search apps and widgets", color = colors.muted) },
            singleLine = true,
            shape = RoundedCornerShape(28.dp),
            modifier = Modifier.fillMaxWidth(),
            trailingIcon = if (query.isEmpty()) null else {
                { TextButton(onClick = { onQuery(""); list.requestScrollToItem(0) }) { Text("Clear") } }
            },
        )
        if (filtered.isEmpty()) {
            Text(
                if (choices == null) "Loading widgets…" else "No matching widgets",
                color = colors.text, modifier = Modifier.padding(16.dp),
            )
        }
        LazyColumn(state = list, contentPadding = PaddingValues(vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(filtered, key = { it.key }) { choice ->
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                        .background(colors.surfaceSolid.copy(alpha = 0.82f))
                        .clickable { onSelect(choice) }.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(choice.label, Modifier.weight(1f), color = colors.text, fontSize = 16.sp)
                        val info = choice.info
                        if (Build.VERSION.SDK_INT >= 31 && info != null && info.targetCellWidth > 0 && info.targetCellHeight > 0) {
                            Text("${info.targetCellWidth} × ${info.targetCellHeight}", color = colors.muted, fontSize = 13.sp)
                        }
                    }
                    if (choice.info == null) dashboardPreview()
                    else WidgetPreview(choice.info, Modifier.fillMaxWidth().height(132.dp))
                }
            }
        }
    }
}

@Composable
internal fun WidgetPreview(info: AppWidgetProviderInfo, modifier: Modifier) {
    val context = LocalContext.current
    val density = LocalDensity.current.density
    val colors = LocalFlaneurColors.current
    var image by remember(info.provider, density) { mutableStateOf<ImageBitmap?>(null) }
    var loaded by remember(info.provider, density) { mutableStateOf(false) }
    LaunchedEffect(info.provider, density) {
        val thumbnail = withContext(Dispatchers.IO) {
            runCatching {
                val drawable = info.loadPreviewImage(context, context.resources.displayMetrics.densityDpi)
                    ?: return@runCatching null
                val w = drawable.intrinsicWidth.coerceAtLeast(1)
                val h = drawable.intrinsicHeight.coerceAtLeast(1)
                val scale = minOf(1f, 1024f / maxOf(w, h))
                drawable.toBitmap((w * scale).roundToInt().coerceAtLeast(1), (h * scale).roundToInt().coerceAtLeast(1))
                    .asImageBitmap()
            }.getOrNull()
        }
        image = thumbnail ?: runCatching {
            if (Build.VERSION.SDK_INT < 31 || info.previewLayout == 0) return@runCatching null
            val view = RemoteViews(info.provider.packageName, info.previewLayout).apply(context, FrameLayout(context))
            val w = info.minWidth.coerceIn((120 * density).toInt(), (360 * density).toInt())
            val h = info.minHeight.coerceIn((72 * density).toInt(), (260 * density).toInt())
            view.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
            view.layout(0, 0, w, h)
            view.drawToBitmap().asImageBitmap()
        }.getOrNull()
        loaded = true
    }
    Box(modifier, contentAlignment = Alignment.Center) {
        val bitmap = image
        if (bitmap != null) Image(bitmap, contentDescription = "Widget preview", modifier = Modifier.fillMaxSize())
        else if (loaded) {
            var icon by remember(info.provider) { mutableStateOf<ImageBitmap?>(null) }
            LaunchedEffect(info.provider) {
                icon = withContext(Dispatchers.IO) {
                    runCatching { info.loadIcon(context, 0)?.toBitmap(96, 96)?.asImageBitmap() }.getOrNull()
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                icon?.let { Image(it, contentDescription = null, modifier = Modifier.size(36.dp)) }
                Text("No preview from app", color = colors.muted, fontSize = 13.sp)
            }
        }
    }
}
