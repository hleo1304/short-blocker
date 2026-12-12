package com.shortblocker.app.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shortblocker.app.R
import com.shortblocker.app.data.BlockTarget
import com.shortblocker.app.ui.theme.PureBlack
import com.shortblocker.app.ui.theme.PureWhite

data class TargetUiInfo(
    val target: BlockTarget,
    @param:DrawableRes val iconRes: Int,
    @param:StringRes val labelRes: Int,
    @param:StringRes val contentDescRes: Int
)

private val SHORT_VIDEO_TARGET_INFOS = listOf(
    TargetUiInfo(
        target = BlockTarget.INSTAGRAM_REELS,
        iconRes = R.drawable.ic_instagram_mono,
        labelRes = R.string.label_insta_reels,
        contentDescRes = R.string.cd_instagram_logo
    ),
    TargetUiInfo(
        target = BlockTarget.YOUTUBE_SHORTS,
        iconRes = R.drawable.ic_youtube_mono,
        labelRes = R.string.label_youtube_shorts,
        contentDescRes = R.string.cd_youtube_logo
    ),
    TargetUiInfo(
        target = BlockTarget.TIKTOK,
        iconRes = R.drawable.ic_tiktok_mono,
        labelRes = R.string.label_tiktok,
        contentDescRes = R.string.cd_tiktok_logo
    )
)

private val GAME_TARGET_INFOS = listOf(
    TargetUiInfo(
        target = BlockTarget.BRAWL_STARS,
        iconRes = R.drawable.ic_brawlstars_mono,
        labelRes = R.string.label_brawl_stars,
        contentDescRes = R.string.cd_brawl_stars_logo
    ),
    TargetUiInfo(
        target = BlockTarget.CLASH_OF_CLANS,
        iconRes = R.drawable.ic_clashofclans_mono,
        labelRes = R.string.label_clash_of_clans,
        contentDescRes = R.string.cd_clash_of_clans_logo
    ),
    TargetUiInfo(
        target = BlockTarget.CLASH_ROYALE,
        iconRes = R.drawable.ic_clashroyale_mono,
        labelRes = R.string.label_clash_royale,
        contentDescRes = R.string.cd_clash_royale_logo
    )
)

private val ALL_TARGET_INFOS = SHORT_VIDEO_TARGET_INFOS + GAME_TARGET_INFOS

private val TARGET_INFO_BY_TARGET: Map<BlockTarget, TargetUiInfo> =
    ALL_TARGET_INFOS.associateBy { it.target }

fun allTargetUiInfos(): List<TargetUiInfo> = ALL_TARGET_INFOS

fun shortVideoTargetUiInfos(): List<TargetUiInfo> = SHORT_VIDEO_TARGET_INFOS

fun gameTargetUiInfos(): List<TargetUiInfo> = GAME_TARGET_INFOS

fun targetUiInfoFor(target: BlockTarget): TargetUiInfo =
    TARGET_INFO_BY_TARGET.getValue(target)

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = title,
        color = PureBlack,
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
fun monochromeSwitchColors(): SwitchColors = SwitchDefaults.colors(
    checkedThumbColor = PureWhite,
    checkedTrackColor = PureBlack,
    checkedBorderColor = PureBlack,
    uncheckedThumbColor = PureBlack,
    uncheckedTrackColor = Color.Transparent,
    uncheckedBorderColor = PureBlack,
    disabledCheckedThumbColor = PureWhite,
    disabledCheckedTrackColor = PureBlack.copy(alpha = 0.55f),
    disabledCheckedBorderColor = PureBlack.copy(alpha = 0.55f),
    disabledUncheckedThumbColor = PureBlack.copy(alpha = 0.4f),
    disabledUncheckedTrackColor = Color.Transparent,
    disabledUncheckedBorderColor = PureBlack.copy(alpha = 0.4f)
)

@Composable
fun MonochromeDivider(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(PureBlack.copy(alpha = 0.15f))
    )
}

@Composable
fun ChevronIcon(
    expanded: Boolean,
    modifier: Modifier = Modifier,
    tint: Color = PureBlack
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
    tint: Color = PureBlack,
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
