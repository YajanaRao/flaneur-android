package com.yajanarao.flaneur.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yajanarao.flaneur.data.AppShortcut
import com.yajanarao.flaneur.data.ContactEntry
import com.yajanarao.flaneur.data.InstalledApp

@Composable
fun SearchOverlay(
    state: LauncherUiState,
    onQueryChange: (String) -> Unit,
    onAcceptGhost: () -> String,
    onExecuteTopHit: () -> Unit,
    onHitClick: (SearchHit) -> Unit,
    onShortcutClick: (InstalledApp, AppShortcut) -> Unit,
    onPinShortcut: (InstalledApp, AppShortcut) -> Unit,
    onContactWhatsApp: (ContactEntry) -> Unit,
    onContactCall: (ContactEntry) -> Unit,
    onClose: () -> Unit,
) {
    val colors = LocalFlaneurColors.current
    val focusRequester = remember { FocusRequester() }

    var fieldValue by remember {
        mutableStateOf(
            TextFieldValue(
                text = state.searchQuery,
                selection = TextRange(state.searchQuery.length),
            )
        )
    }

    LaunchedEffect(state.searchQuery) {
        if (fieldValue.text != state.searchQuery) {
            fieldValue = TextFieldValue(
                text = state.searchQuery,
                selection = TextRange(state.searchQuery.length),
            )
        }
    }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    BackHandler(onBack = onClose)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        // Minimal top bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "#1 sits closest to your thumb",
                color = colors.muted,
                fontSize = 12.sp,
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.surfaceRecessed)
                    .clickable(onClick = onClose)
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            ) {
                Text(
                    text = "Done",
                    color = colors.text,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }

        // Bottom-up results: reverseLayout = true puts index 0 (#1) right above the search bar!
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            reverseLayout = true,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            itemsIndexed(
                items = state.searchHits,
                key = { _, hit -> hit.stableKey },
            ) { index, hit ->
                val isTopHit = index == 0
                SearchHitRow(
                    hit = hit,
                    isTopHit = isTopHit,
                    onClick = { onHitClick(hit) },
                    onShortcutClick = onShortcutClick,
                    onPinShortcut = onPinShortcut,
                    onContactWhatsApp = onContactWhatsApp,
                    onContactCall = onContactCall,
                )
            }

            if (state.searchQuery.isBlank() && state.searchHits.isNotEmpty()) {
                item(key = "header:recents") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "RECENT APPS",
                            color = colors.muted.copy(alpha = 0.7f),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.6.sp,
                        )
                        Text(
                            text = "most recent at bottom",
                            color = colors.muted.copy(alpha = 0.6f),
                            fontSize = 10.5.sp,
                        )
                    }
                }
            }
        }

        HorizontalDivider(thickness = 1.dp, color = colors.rule)

        // Bottom search input anchored above IME with inline GhostText + Accept → chip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surfaceSolid)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val inputTextStyle = TextStyle(
                fontSize = 15.sp,
                color = colors.text,
                fontWeight = FontWeight.Normal,
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surfaceRecessed)
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (fieldValue.text.isEmpty()) {
                    Text(
                        text = "Type person, app, URL, or math…",
                        color = colors.placeholder,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                // Inline GhostText mirrors #1 URL completion strictly
                val ghost = state.ghostCompletion
                if (ghost != null && fieldValue.text.isNotEmpty()) {
                    val ghostAnnotated = remember(fieldValue.text, ghost.suffix, colors.placeholder) {
                        buildAnnotatedString {
                            withStyle(SpanStyle(color = Color.Transparent)) {
                                append(fieldValue.text)
                            }
                            withStyle(SpanStyle(color = colors.placeholder)) {
                                append(ghost.suffix)
                            }
                        }
                    }
                    Text(
                        text = ghostAnnotated,
                        style = inputTextStyle,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip,
                    )
                }

                BasicTextField(
                    value = fieldValue,
                    onValueChange = { updated ->
                        fieldValue = updated
                        onQueryChange(updated.text)
                    },
                    singleLine = true,
                    textStyle = inputTextStyle,
                    cursorBrush = SolidColor(colors.accent),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.None,
                        autoCorrectEnabled = false,
                        imeAction = ImeAction.Go,
                    ),
                    keyboardActions = KeyboardActions(
                        onGo = { onExecuteTopHit() },
                        onDone = { onExecuteTopHit() },
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester),
                )
            }

            if (state.ghostCompletion != null) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.accentSoft)
                        .clickable {
                            val accepted = onAcceptGhost()
                            fieldValue = TextFieldValue(
                                text = accepted,
                                selection = TextRange(accepted.length),
                            )
                        }
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                ) {
                    Text(
                        text = "Accept →",
                        color = colors.accent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            } else if (fieldValue.text.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.surfaceRecessed)
                        .clickable {
                            fieldValue = TextFieldValue("")
                            onQueryChange("")
                        }
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                ) {
                    Text(
                        text = "Clear",
                        color = colors.muted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchHitRow(
    hit: SearchHit,
    isTopHit: Boolean,
    onClick: () -> Unit,
    onShortcutClick: (InstalledApp, AppShortcut) -> Unit,
    onPinShortcut: (InstalledApp, AppShortcut) -> Unit,
    onContactWhatsApp: (ContactEntry) -> Unit,
    onContactCall: (ContactEntry) -> Unit,
) {
    val colors = LocalFlaneurColors.current
    val rowBg = if (isTopHit) colors.row else Color.Transparent
    val rowShape = RoundedCornerShape(12.dp)
    val titleStyle = TextStyle(fontSize = 14.5.sp, fontWeight = FontWeight.Medium)
    val subStyle = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Normal)

    when (hit) {
        is SearchHit.Calc -> {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(rowShape)
                    .background(rowBg)
                    .clickable(onClick = onClick)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                GlyphBadge(
                    glyph = "=",
                    size = 30.dp,
                    cornerRadius = 8.dp,
                    background = colors.accentSoft,
                    contentColor = colors.accent,
                    fontSizeSp = 15f,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "= ${hit.result.formatted}",
                        color = colors.text,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${hit.result.expression} · Tap to copy",
                        color = colors.muted,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        is SearchHit.DndToggle -> {
            val title = if (hit.isDndActive) "Turn Off Do Not Disturb" else "Enable Do Not Disturb"
            val sub = if (hit.isDndActive) {
                "Currently active · Tap to restore notifications"
            } else {
                "Mute notifications immediately"
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(rowShape)
                    .background(rowBg)
                    .clickable(onClick = onClick)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                GlyphBadge(
                    glyph = "☾",
                    size = 30.dp,
                    cornerRadius = 8.dp,
                    background = colors.accentSoft,
                    contentColor = colors.accent,
                    fontSizeSp = 14f,
                )
                Column(modifier = Modifier.weight(1f)) {
                    HighlightedText(text = title, marks = hit.titleMarks, style = titleStyle, color = colors.text)
                    Text(text = sub, style = subStyle, color = colors.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        is SearchHit.OpenSettings -> {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(rowShape)
                    .background(rowBg)
                    .clickable(onClick = onClick)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                GlyphBadge(
                    glyph = "⚙",
                    size = 30.dp,
                    cornerRadius = 8.dp,
                    background = colors.accentSoft,
                    contentColor = colors.accent,
                    fontSizeSp = 14f,
                )
                Column(modifier = Modifier.weight(1f)) {
                    HighlightedText(
                        text = "Flaneur Settings & Themes",
                        marks = hit.titleMarks,
                        style = titleStyle,
                        color = colors.text,
                    )
                    Text(
                        text = "Palettes, shortcuts & permissions",
                        style = subStyle,
                        color = colors.muted,
                        maxLines = 1,
                    )
                }
            }
        }

        is SearchHit.AppTree -> {
            Column(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .clip(rowShape)
                        .background(rowBg)
                        .clickable(onClick = onClick),
                ) {
                    val trunkColor = colors.trunk
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val trunkX = 25.dp.toPx()
                        val startY = 40.dp.toPx()
                        drawLine(
                            color = trunkColor,
                            start = Offset(trunkX, startY),
                            end = Offset(trunkX, size.height),
                            strokeWidth = 1.5.dp.toPx(),
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        AppIconView(icon = hit.app.icon, label = hit.app.label, size = 30.dp, cornerRadius = 8.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            HighlightedText(
                                text = hit.app.label,
                                marks = hit.titleMarks,
                                style = titleStyle,
                                color = colors.text,
                            )
                            Text(
                                text = "App · ${hit.app.shortcuts.size} actions",
                                style = subStyle,
                                color = colors.muted,
                                maxLines = 1,
                            )
                        }
                    }
                }
                hit.app.shortcuts.take(4).forEachIndexed { idx, sc ->
                    val count = minOf(hit.app.shortcuts.size, 4)
                    TrunkChildRow(
                        title = sc.displayLabel,
                        meta = "shortcut",
                        icon = sc.icon,
                        glyph = "›",
                        isLast = idx == count - 1,
                        onClick = { onShortcutClick(hit.app, sc) },
                        onLongClick = { onPinShortcut(hit.app, sc) },
                    )
                }
            }
        }

        is SearchHit.Person -> {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(rowShape)
                    .background(rowBg)
                    .clickable(onClick = onClick)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                GlyphBadge(
                    glyph = hit.contact.initials,
                    size = 32.dp,
                    background = colors.accent,
                    contentColor = colors.onAccent,
                    circular = true,
                    fontSizeSp = 11.5f,
                )
                Column(modifier = Modifier.weight(1f)) {
                    HighlightedText(
                        text = hit.contact.name,
                        marks = hit.titleMarks,
                        style = titleStyle,
                        color = colors.text,
                    )
                    HighlightedText(
                        text = hit.contact.phone,
                        marks = hit.subtitleMarks,
                        style = subStyle,
                        color = colors.muted,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    MiniContactChip(label = "WA", onClick = { onContactWhatsApp(hit.contact) })
                    MiniContactChip(label = "☎", onClick = { onContactCall(hit.contact) })
                }
            }
        }

        is SearchHit.Shortcut -> {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(rowShape)
                    .background(rowBg)
                    .clickable(onClick = onClick)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                AppIconView(
                    icon = hit.shortcut.icon ?: hit.app.icon,
                    label = hit.shortcut.displayLabel,
                    size = 30.dp,
                    cornerRadius = 8.dp,
                )
                Column(modifier = Modifier.weight(1f)) {
                    HighlightedText(
                        text = hit.shortcut.displayLabel,
                        marks = hit.titleMarks,
                        style = titleStyle,
                        color = colors.text,
                    )
                    Text(
                        text = "${hit.app.label} · direct action",
                        style = subStyle,
                        color = colors.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        is SearchHit.RecentApp -> {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(rowShape)
                    .background(rowBg)
                    .clickable(onClick = onClick)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                AppIconView(icon = hit.app.icon, label = hit.app.label, size = 30.dp, cornerRadius = 8.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = hit.app.label,
                        style = titleStyle,
                        color = colors.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (hit.ageLabel.isNotEmpty()) "Recent app" else "App",
                        style = subStyle,
                        color = colors.muted,
                        maxLines = 1,
                    )
                }
                if (hit.ageLabel.isNotEmpty()) {
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = hit.ageLabel,
                        color = colors.muted,
                        fontSize = 11.5.sp,
                    )
                }
            }
        }

        is SearchHit.App -> {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(rowShape)
                    .background(rowBg)
                    .clickable(onClick = onClick)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                AppIconView(icon = hit.app.icon, label = hit.app.label, size = 30.dp, cornerRadius = 8.dp)
                Column(modifier = Modifier.weight(1f)) {
                    HighlightedText(
                        text = hit.app.label,
                        marks = hit.titleMarks,
                        style = titleStyle,
                        color = colors.text,
                    )
                    Text(text = "App", style = subStyle, color = colors.muted, maxLines = 1)
                }
            }
        }

        is SearchHit.SavedUrl -> {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(rowShape)
                    .background(rowBg)
                    .clickable(onClick = onClick)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                GlyphBadge(
                    glyph = "↗",
                    size = 30.dp,
                    cornerRadius = 8.dp,
                    background = colors.accentSoft,
                    contentColor = colors.accent,
                    fontSizeSp = 14f,
                )
                Column(modifier = Modifier.weight(1f)) {
                    HighlightedText(
                        text = hit.displayUrl,
                        marks = hit.titleMarks,
                        style = titleStyle,
                        color = colors.text,
                    )
                    HighlightedText(
                        text = hit.entry.title.ifBlank { hit.entry.url },
                        marks = hit.subtitleMarks,
                        style = subStyle,
                        color = colors.muted,
                    )
                }
            }
        }

        is SearchHit.DirectUrl -> {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(rowShape)
                    .background(rowBg)
                    .clickable(onClick = onClick)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                GlyphBadge(
                    glyph = "↗",
                    size = 30.dp,
                    cornerRadius = 8.dp,
                    background = colors.accentSoft,
                    contentColor = colors.accent,
                    fontSizeSp = 14f,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Open ${hit.url}",
                        style = titleStyle,
                        color = colors.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "Open URL in browser",
                        style = subStyle,
                        color = colors.muted,
                        maxLines = 1,
                    )
                }
            }
        }

        is SearchHit.WebSearch -> {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(rowShape)
                    .background(rowBg)
                    .clickable(onClick = onClick)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                GlyphBadge(
                    glyph = "↗",
                    size = 30.dp,
                    cornerRadius = 8.dp,
                    background = colors.accentSoft,
                    contentColor = colors.accent,
                    fontSizeSp = 14f,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Search web for \"${hit.query}\"",
                        style = titleStyle,
                        color = colors.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "Web search fallback",
                        style = subStyle,
                        color = colors.muted,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniContactChip(
    label: String,
    onClick: () -> Unit,
) {
    val colors = LocalFlaneurColors.current
    val shape = RoundedCornerShape(7.dp)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(colors.surfaceSolid)
            .border(1.dp, colors.rule, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 5.dp),
    ) {
        Text(
            text = label,
            color = colors.text,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}
