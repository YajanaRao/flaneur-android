package com.yajanarao.flaneur.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yajanarao.flaneur.core.Mark

@Composable
fun AppIconView(
    icon: ImageBitmap?,
    label: String,
    size: Dp = 30.dp,
    cornerRadius: Dp = 8.dp,
    modifier: Modifier = Modifier,
) {
    val colors = LocalFlaneurColors.current
    val shape = RoundedCornerShape(cornerRadius)
    val monoFilter = remember {
        ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
    }

    val containerModifier = if (colors.monoIcons) {
        modifier
            .size(size)
            .clip(shape)
            .background(colors.surfaceRecessed)
            .border(1.dp, colors.rule, shape)
    } else {
        modifier
            .size(size)
            .clip(shape)
            .background(colors.surfaceRecessed)
    }

    Box(
        modifier = containerModifier,
        contentAlignment = Alignment.Center,
    ) {
        if (icon != null) {
            Image(
                bitmap = icon,
                contentDescription = label,
                contentScale = ContentScale.Crop,
                colorFilter = if (colors.monoIcons) monoFilter else null,
                alpha = if (colors.monoIcons) 0.86f else 1f,
                modifier = if (colors.monoIcons) Modifier.fillMaxSize().padding(3.dp) else Modifier.fillMaxSize(),
            )
        } else {
            Text(
                text = label.trim().firstOrNull()?.uppercase() ?: "•",
                color = colors.text,
                fontSize = (size.value * 0.44f).sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
fun GlyphBadge(
    glyph: String,
    size: Dp = 22.dp,
    cornerRadius: Dp = 6.dp,
    background: Color = LocalFlaneurColors.current.surfaceRecessed,
    contentColor: Color = LocalFlaneurColors.current.muted,
    circular: Boolean = false,
    fontSizeSp: Float = 11f,
    modifier: Modifier = Modifier,
) {
    val shape = if (circular) CircleShape else RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(background),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = glyph,
            color = contentColor,
            fontSize = fontSizeSp.sp,
            fontWeight = if (circular) FontWeight.Bold else FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

@Composable
fun HighlightedText(
    text: String,
    marks: List<Mark>,
    style: TextStyle,
    color: Color,
    highlightColor: Color = LocalFlaneurColors.current.accent,
    maxLines: Int = 1,
    modifier: Modifier = Modifier,
) {
    val annotated = remember(text, marks, highlightColor) {
        buildAnnotatedString {
            append(text)
            for (mark in marks) {
                val start = mark.start.coerceIn(0, text.length)
                val end = (mark.start + mark.length).coerceIn(start, text.length)
                if (end > start) {
                    addStyle(
                        style = SpanStyle(color = highlightColor, fontWeight = FontWeight.SemiBold),
                        start = start,
                        end = end,
                    )
                }
            }
        }
    }

    Text(
        text = annotated,
        style = style,
        color = color,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

/**
 * Flaneur's signature 1.5dp Canvas vertical trunk + curved L-elbow child row.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TrunkChildRow(
    title: String,
    meta: String? = null,
    icon: ImageBitmap? = null,
    glyph: String = "›",
    isLast: Boolean,
    mutedRow: Boolean = false,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val colors = LocalFlaneurColors.current
    val trunkColor = colors.trunk

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(40.dp)
            .clip(RoundedCornerShape(10.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            ),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 1.5.dp.toPx()
            val trunkX = 25.dp.toPx()
            val elbowWidth = 13.dp.toPx()
            val radius = 6.dp.toPx()
            val midY = size.height / 2f

            // Continuous vertical trunk for non-last siblings
            if (!isLast) {
                drawLine(
                    color = trunkColor,
                    start = Offset(trunkX, 0f),
                    end = Offset(trunkX, size.height),
                    strokeWidth = strokePx,
                )
            }

            // Curved L-elbow from top down to midY and right into the child item
            val elbowPath = Path().apply {
                moveTo(trunkX, 0f)
                lineTo(trunkX, (midY - radius).coerceAtLeast(0f))
                quadraticTo(
                    trunkX,
                    midY,
                    trunkX + radius,
                    midY,
                )
                lineTo(trunkX + elbowWidth, midY)
            }
            drawPath(
                path = elbowPath,
                color = trunkColor,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )
        }

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 44.dp, end = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            if (icon != null) {
                AppIconView(
                    icon = icon,
                    label = title,
                    size = 22.dp,
                    cornerRadius = 6.dp,
                )
            } else {
                GlyphBadge(
                    glyph = glyph,
                    size = 22.dp,
                    cornerRadius = 6.dp,
                )
            }

            Text(
                text = title,
                color = if (mutedRow) colors.muted else colors.text,
                fontSize = 13.5.sp,
                fontWeight = if (mutedRow) FontWeight.Normal else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )

            if (!meta.isNullOrBlank()) {
                Spacer(Modifier.width(4.dp))
                Text(
                    text = meta,
                    color = colors.muted,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                )
            }
        }
    }
}

/**
 * Quiet top pill feedback matching Flaneur prototype's `.phone-toast`.
 */
@Composable
fun QuietToast(
    message: String?,
    modifier: Modifier = Modifier,
) {
    val colors = LocalFlaneurColors.current
    var lastMessage by remember { mutableStateOf("") }
    if (!message.isNullOrBlank()) {
        lastMessage = message
    }

    AnimatedVisibility(
        visible = !message.isNullOrBlank(),
        enter = fadeIn(tween(FlaneurMotion.TOAST_ENTER_MS, easing = FlaneurMotion.EaseOut)) +
            scaleIn(
                initialScale = 0.95f,
                animationSpec = tween(FlaneurMotion.TOAST_ENTER_MS, easing = FlaneurMotion.EaseOut),
            ) +
            slideInVertically(
                initialOffsetY = { -it / 2 },
                animationSpec = tween(FlaneurMotion.TOAST_ENTER_MS, easing = FlaneurMotion.EaseOut),
            ),
        exit = fadeOut(tween(FlaneurMotion.TOAST_EXIT_MS, easing = FlaneurMotion.EaseOut)) +
            scaleOut(
                targetScale = 0.96f,
                animationSpec = tween(FlaneurMotion.TOAST_EXIT_MS, easing = FlaneurMotion.EaseOut),
            ) +
            slideOutVertically(
                targetOffsetY = { -it / 2 },
                animationSpec = tween(FlaneurMotion.TOAST_EXIT_MS, easing = FlaneurMotion.EaseOut),
            ),
        modifier = modifier,
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(colors.text)
                .padding(horizontal = 14.dp, vertical = 7.dp),
        ) {
            Text(
                text = lastMessage,
                color = colors.bg,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
