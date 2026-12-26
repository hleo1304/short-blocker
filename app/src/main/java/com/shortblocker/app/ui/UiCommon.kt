package com.shortblocker.app.ui

import android.content.Context
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shortblocker.app.R
import com.shortblocker.app.data.BlockTarget
import com.shortblocker.app.ui.theme.LocalShortBlockerThemeTokens

fun targetContentDescription(context: Context, target: BlockTarget): String = when (target) {
    BlockTarget.InstagramReels -> context.getString(R.string.cd_instagram_logo)
    BlockTarget.YoutubeShorts -> context.getString(R.string.cd_youtube_shorts_logo)
    BlockTarget.YoutubeVideos -> context.getString(R.string.cd_youtube_videos_logo)
    BlockTarget.TikTok -> context.getString(R.string.cd_tiktok_logo)
    is BlockTarget.GenericApp -> context.getString(
        R.string.cd_generic_app_icon,
        target.getDisplayName(context)
    )
}

fun targetShortFilterLabel(context: Context, target: BlockTarget): String = when (target) {
    BlockTarget.InstagramReels -> context.getString(R.string.stats_new_filter_insta)
    BlockTarget.YoutubeShorts -> context.getString(R.string.stats_new_filter_yt_shorts)
    BlockTarget.YoutubeVideos -> context.getString(R.string.stats_new_filter_yt_videos)
    BlockTarget.TikTok -> context.getString(R.string.stats_new_filter_tiktok)
    is BlockTarget.GenericApp -> target.getDisplayName(context)
}

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = title,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.2.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier.padding(top = 4.dp, start = 2.dp)
    )
}

@Composable
fun monochromeSwitchColors(): SwitchColors {
    val colors = MaterialTheme.colorScheme
    val tokens = LocalShortBlockerThemeTokens.current
    return SwitchDefaults.colors(
        checkedThumbColor = colors.onPrimary,
        checkedTrackColor = colors.primary,
        checkedBorderColor = colors.primary,
        uncheckedThumbColor = tokens.switchUncheckedThumb,
        uncheckedTrackColor = tokens.switchUncheckedTrack,
        uncheckedBorderColor = tokens.switchUncheckedBorder,
        disabledCheckedThumbColor = colors.onPrimary,
        disabledCheckedTrackColor = colors.primary.copy(alpha = 0.55f),
        disabledCheckedBorderColor = colors.primary.copy(alpha = 0.55f),
        disabledUncheckedThumbColor = tokens.switchUncheckedThumb.copy(alpha = 0.4f),
        disabledUncheckedTrackColor = tokens.switchUncheckedTrack.copy(alpha = 0.5f),
        disabledUncheckedBorderColor = tokens.switchUncheckedBorder.copy(alpha = 0.4f)
    )
}

@Composable
fun MonochromeDivider(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(MaterialTheme.colorScheme.outlineVariant)
    )
}

@Composable
fun CloseCrossIcon(
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val stroke = 2.dp.toPx()
        drawLine(
            color = color,
            start = Offset(0f, 0f),
            end = Offset(size.width, size.height),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
        drawLine(
            color = color,
            start = Offset(size.width, 0f),
            end = Offset(0f, size.height),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
    }
}

@Composable
fun FilterSlidersIcon(
    color: Color,
    modifier: Modifier = Modifier
) {
    val surfaceColor = MaterialTheme.colorScheme.surface
    Canvas(modifier = modifier) {
        val stroke = 1.5.dp.toPx()
        val knobR = size.minDimension * 0.12f
        val leftX = size.width * 0.08f
        val rightX = size.width * 0.92f
        val ys = floatArrayOf(size.height * 0.22f, size.height * 0.50f, size.height * 0.78f)
        val knobXs = floatArrayOf(size.width * 0.34f, size.width * 0.68f, size.width * 0.44f)

        for (i in 0..2) {
            val y = ys[i]
            val kx = knobXs[i]
            drawLine(
                color = color,
                start = Offset(leftX, y),
                end = Offset(rightX, y),
                strokeWidth = stroke,
                cap = StrokeCap.Round
            )
            drawCircle(
                color = surfaceColor,
                radius = knobR,
                center = Offset(kx, y)
            )
            drawCircle(
                color = color,
                radius = knobR,
                center = Offset(kx, y),
                style = Stroke(width = stroke)
            )
        }
    }
}

@Composable
fun ChevronIcon(
    expanded: Boolean,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurface
) {
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        label = "chevronRotation"
    )
    val path = remember { Path() }

    Canvas(
        modifier = modifier
            .defaultMinSize(minWidth = 18.dp, minHeight = 18.dp)
            .graphicsLayer { rotationZ = rotation }
    ) {
        val strokeWidth = (size.minDimension * 0.12f).coerceAtLeast(1.5.dp.toPx())
        path.reset()
        path.moveTo(size.width * 0.22f, size.height * 0.36f)
        path.lineTo(size.width * 0.50f, size.height * 0.64f)
        path.lineTo(size.width * 0.78f, size.height * 0.36f)
        drawPath(
            path = path,
            color = tint,
            style = Stroke(
                width = strokeWidth,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )
    }
}

@Composable
fun LockIcon(
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    contentDescription: String? = null
) {
    val shacklePath = remember { Path() }
    val semanticModifier = if (contentDescription != null) {
        modifier.semantics { this.contentDescription = contentDescription }
    } else {
        modifier
    }

    Canvas(
        modifier = semanticModifier.defaultMinSize(minWidth = 14.dp, minHeight = 14.dp)
    ) {
        val w = size.width
        val h = size.height
        val shackleStroke = (size.minDimension * 0.13f).coerceAtLeast(1.3.dp.toPx())

        shacklePath.reset()
        shacklePath.moveTo(w * 0.31f, h * 0.45f)
        shacklePath.lineTo(w * 0.31f, h * 0.33f)
        shacklePath.cubicTo(
            w * 0.31f, h * 0.15f,
            w * 0.69f, h * 0.15f,
            w * 0.69f, h * 0.33f
        )
        shacklePath.lineTo(w * 0.69f, h * 0.45f)
        drawPath(
            path = shacklePath,
            color = tint,
            style = Stroke(
                width = shackleStroke,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )

        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.19f, h * 0.45f),
            size = Size(w * 0.62f, h * 0.43f),
            cornerRadius = CornerRadius(w * 0.10f, w * 0.10f)
        )
    }
}

/**
 * Prominent disclosure dialog shown before opening Android Accessibility Settings,
 * complying with Google Play AccessibilityService policy.
 */
@Composable
fun AccessibilityDisclosureDialog(
    onAccept: () -> Unit,
    onDecline: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val tokens = LocalShortBlockerThemeTokens.current
    AlertDialog(
        onDismissRequest = onDecline,
        containerColor = colors.surface,
        titleContentColor = colors.onSurface,
        textContentColor = colors.onSurface,
        shape = RoundedCornerShape(tokens.cardCornerRadius),
        title = {
            Text(
                text = stringResource(R.string.disclosure_dialog_title),
                fontSize = 18.sp,
                lineHeight = 23.sp,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Box(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    text = stringResource(R.string.disclosure_dialog_message),
                    color = colors.onSurfaceVariant,
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onAccept,
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primary,
                    contentColor = colors.onPrimary
                ),
                elevation = null
            ) {
                Text(
                    text = stringResource(R.string.disclosure_dialog_accept),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDecline,
                colors = ButtonDefaults.textButtonColors(
                    contentColor = colors.onSurface
                )
            ) {
                Text(
                    text = stringResource(R.string.disclosure_dialog_decline),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    )
}
