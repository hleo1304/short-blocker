package com.shortblocker.app

import android.content.Intent
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.shortblocker.app.data.BlockerPreferences
import com.shortblocker.app.service.AccessibilityServiceUtils
import com.shortblocker.app.ui.theme.PureBlack
import com.shortblocker.app.ui.theme.PureWhite
import com.shortblocker.app.ui.theme.ShortBlockerTheme

private const val LATEST_APK_URL =
    "https://github.com/hleo1304/short-blocker/releases/latest/download/short-blocker.apk"

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                AndroidColor.TRANSPARENT,
                AndroidColor.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.light(
                AndroidColor.TRANSPARENT,
                AndroidColor.TRANSPARENT
            )
        )

        setContent {
            ShortBlockerTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    ShortBlockerScreen()
                }
            }
        }
    }
}

@Composable
private fun ShortBlockerScreen() {
    val context = LocalContext.current
    val preferences = remember(context) { BlockerPreferences(context) }

    var isServiceEnabled by remember {
        mutableStateOf(AccessibilityServiceUtils.isShortBlockerServiceEnabled(context))
    }
    var showRestrictedHelp by remember { mutableStateOf(false) }
    var blockInstagramReels by remember {
        mutableStateOf(preferences.isInstagramReelsBlocked())
    }
    var blockYoutubeShorts by remember {
        mutableStateOf(preferences.isYoutubeShortsBlocked())
    }
    var blockBrawlStars by remember {
        mutableStateOf(preferences.isBrawlStarsBlocked())
    }
    var blockClashOfClans by remember {
        mutableStateOf(preferences.isClashOfClansBlocked())
    }
    var blockClashRoyale by remember {
        mutableStateOf(preferences.isClashRoyaleBlocked())
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        isServiceEnabled = AccessibilityServiceUtils.isShortBlockerServiceEnabled(context)
        blockInstagramReels = preferences.isInstagramReelsBlocked()
        blockYoutubeShorts = preferences.isYoutubeShortsBlocked()
        blockBrawlStars = preferences.isBrawlStarsBlocked()
        blockClashOfClans = preferences.isClashOfClansBlocked()
        blockClashRoyale = preferences.isClashRoyaleBlocked()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        AccessibilityStatusBanner(
            isEnabled = isServiceEnabled,
            onOpenSettings = {
                AccessibilityServiceUtils.openAccessibilitySettings(context)
            }
        )

        if (!isServiceEnabled) {
            RestrictedSettingsHelpSection(
                expanded = showRestrictedHelp,
                onToggle = { showRestrictedHelp = !showRestrictedHelp },
                onOpenAppDetails = {
                    AccessibilityServiceUtils.openAppDetailsSettings(context)
                }
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = stringResource(R.string.app_name),
            color = PureBlack,
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.5).sp
        )

        SectionHeader(title = stringResource(R.string.section_short_videos))

        BlockerToggleCard(
            iconRes = R.drawable.ic_instagram_mono,
            iconContentDescription = stringResource(R.string.cd_instagram_logo),
            label = stringResource(R.string.label_insta_reels),
            checked = blockInstagramReels,
            onCheckedChange = { enabled ->
                blockInstagramReels = enabled
                preferences.setInstagramReelsBlocked(enabled)
            }
        )

        BlockerToggleCard(
            iconRes = R.drawable.ic_youtube_mono,
            iconContentDescription = stringResource(R.string.cd_youtube_logo),
            label = stringResource(R.string.label_youtube_shorts),
            checked = blockYoutubeShorts,
            onCheckedChange = { enabled ->
                blockYoutubeShorts = enabled
                preferences.setYoutubeShortsBlocked(enabled)
            }
        )

        Spacer(modifier = Modifier.height(4.dp))

        SectionHeader(title = stringResource(R.string.section_games))

        BlockerToggleCard(
            iconRes = R.drawable.ic_brawlstars_mono,
            iconContentDescription = stringResource(R.string.cd_brawl_stars_logo),
            label = stringResource(R.string.label_brawl_stars),
            checked = blockBrawlStars,
            onCheckedChange = { enabled ->
                blockBrawlStars = enabled
                preferences.setBrawlStarsBlocked(enabled)
            }
        )

        BlockerToggleCard(
            iconRes = R.drawable.ic_clashofclans_mono,
            iconContentDescription = stringResource(R.string.cd_clash_of_clans_logo),
            label = stringResource(R.string.label_clash_of_clans),
            checked = blockClashOfClans,
            onCheckedChange = { enabled ->
                blockClashOfClans = enabled
                preferences.setClashOfClansBlocked(enabled)
            }
        )

        BlockerToggleCard(
            iconRes = R.drawable.ic_clashroyale_mono,
            iconContentDescription = stringResource(R.string.cd_clash_royale_logo),
            label = stringResource(R.string.label_clash_royale),
            checked = blockClashRoyale,
            onCheckedChange = { enabled ->
                blockClashRoyale = enabled
                preferences.setClashRoyaleBlocked(enabled)
            }
        )

        Spacer(modifier = Modifier.height(12.dp))

        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            TextButton(
                onClick = {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(LATEST_APK_URL))
                    runCatching { context.startActivity(intent) }
                },
                colors = ButtonDefaults.textButtonColors(
                    contentColor = PureBlack.copy(alpha = 0.6f)
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Text(
                    text = stringResource(R.string.action_update),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    textDecoration = TextDecoration.Underline
                )
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        color = PureBlack,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.2.sp,
        modifier = Modifier.padding(top = 4.dp, start = 2.dp)
    )
}

@Composable
private fun AccessibilityStatusBanner(
    isEnabled: Boolean,
    onOpenSettings: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, PureBlack)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .then(
                            if (isEnabled) {
                                Modifier.background(PureBlack)
                            } else {
                                Modifier.border(1.5.dp, PureBlack, CircleShape)
                            }
                        )
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = stringResource(R.string.service_status_label),
                        color = PureBlack,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = stringResource(
                            if (isEnabled) R.string.status_active else R.string.status_inactive
                        ),
                        color = PureBlack,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Button(
                onClick = onOpenSettings,
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isEnabled) Color.Transparent else PureBlack,
                    contentColor = if (isEnabled) PureBlack else PureWhite
                ),
                border = BorderStroke(1.dp, PureBlack),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                elevation = null
            ) {
                Text(
                    text = stringResource(
                        if (isEnabled) R.string.action_settings else R.string.action_activate
                    ),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun BlockerToggleCard(
    @DrawableRes iconRes: Int,
    iconContentDescription: String,
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        onClick = { onCheckedChange(!checked) },
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = Color.Transparent,
        border = BorderStroke(1.5.dp, PureBlack)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    painter = painterResource(id = iconRes),
                    contentDescription = iconContentDescription,
                    tint = PureBlack,
                    modifier = Modifier.size(26.dp)
                )
                Spacer(modifier = Modifier.width(16.dp))
                Text(
                    text = label,
                    color = PureBlack,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = PureWhite,
                    checkedTrackColor = PureBlack,
                    checkedBorderColor = PureBlack,
                    uncheckedThumbColor = PureBlack,
                    uncheckedTrackColor = Color.Transparent,
                    uncheckedBorderColor = PureBlack
                )
            )
        }
    }
}

@Composable
private fun RestrictedSettingsHelpSection(
    expanded: Boolean,
    onToggle: () -> Unit,
    onOpenAppDetails: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        TextButton(
            onClick = onToggle,
            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
        ) {
            Text(
                text = stringResource(
                    if (expanded) R.string.restricted_help_hide else R.string.restricted_help_toggle
                ),
                color = PureBlack,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                textDecoration = TextDecoration.Underline
            )
        }

        AnimatedVisibility(visible = expanded) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                shape = RoundedCornerShape(12.dp),
                color = Color.Transparent,
                border = BorderStroke(1.dp, PureBlack)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.restricted_help_steps),
                        color = PureBlack,
                        fontSize = 12.sp,
                        lineHeight = 18.sp
                    )

                    Button(
                        onClick = onOpenAppDetails,
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.Transparent,
                            contentColor = PureBlack
                        ),
                        border = BorderStroke(1.dp, PureBlack),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        elevation = null
                    ) {
                        Text(
                            text = stringResource(R.string.action_open_app_details),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}
