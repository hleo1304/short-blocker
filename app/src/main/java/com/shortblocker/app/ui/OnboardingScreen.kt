package com.shortblocker.app.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.shortblocker.app.R
import com.shortblocker.app.data.BlockTarget
import com.shortblocker.app.service.AccessibilityServiceUtils
import com.shortblocker.app.ui.theme.LocalShortBlockerThemeTokens

private const val TOTAL_ONBOARDING_STEPS = 3

@Composable
fun OnboardingScreen(
    onFinishOnboarding: () -> Unit
) {
    val context = LocalContext.current
    var currentStep by rememberSaveable { mutableIntStateOf(0) }
    var isServiceEnabled by remember {
        mutableStateOf(AccessibilityServiceUtils.isShortBlockerServiceEnabled(context))
    }
    var hasCompletedCallbackFired by remember { mutableStateOf(false) }
    var showDisclosureDialog by remember { mutableStateOf(false) }

    val completeOnboarding: () -> Unit = {
        if (!hasCompletedCallbackFired) {
            hasCompletedCallbackFired = true
            onFinishOnboarding()
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        val enabled = AccessibilityServiceUtils.isShortBlockerServiceEnabled(context)
        isServiceEnabled = enabled
        if (enabled) {
            completeOnboarding()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .padding(horizontal = 20.dp, vertical = 18.dp)
    ) {
        OnboardingHeader(
            currentStep = currentStep,
            totalSteps = TOTAL_ONBOARDING_STEPS,
            onSkip = completeOnboarding
        )

        Spacer(modifier = Modifier.height(20.dp))

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            AnimatedContent(
                targetState = currentStep,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "onboardingStepContent"
            ) { step ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    when (step) {
                        0 -> WelcomeStepContent()
                        1 -> DisclosureStepContent()
                        else -> ActivationStepContent(
                            isServiceEnabled = isServiceEnabled,
                            onOpenAccessibilitySettings = {
                                showDisclosureDialog = true
                            },
                            onOpenAppDetails = {
                                AccessibilityServiceUtils.openAppDetailsSettings(context)
                            }
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        OnboardingBottomBar(
            currentStep = currentStep,
            totalSteps = TOTAL_ONBOARDING_STEPS,
            onBack = {
                if (currentStep > 0) {
                    currentStep -= 1
                }
            },
            onNext = {
                if (currentStep < TOTAL_ONBOARDING_STEPS - 1) {
                    currentStep += 1
                } else {
                    completeOnboarding()
                }
            }
        )
    }

    if (showDisclosureDialog) {
        AccessibilityDisclosureDialog(
            onAccept = {
                showDisclosureDialog = false
                AccessibilityServiceUtils.openAccessibilitySettings(context)
            },
            onDecline = {
                showDisclosureDialog = false
            }
        )
    }
}

@Composable
private fun OnboardingHeader(
    currentStep: Int,
    totalSteps: Int,
    onSkip: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(R.string.onboarding_step_format, currentStep + 1, totalSteps),
                color = colors.onBackground,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )

            TextButton(
                onClick = onSkip,
                colors = ButtonDefaults.textButtonColors(contentColor = colors.onBackground),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = stringResource(R.string.onboarding_action_skip),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            for (index in 0 until totalSteps) {
                val filled = index <= currentStep
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(
                            if (filled) colors.primary else colors.outlineVariant
                        )
                )
            }
        }
    }
}

@Composable
private fun WelcomeStepContent() {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val tokens = LocalShortBlockerThemeTokens.current
    val targets = remember { BlockTarget.builtInSpecialTargets }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        OnboardingTitleBlock(
            eyebrow = stringResource(R.string.onboarding_welcome_eyebrow),
            title = stringResource(R.string.onboarding_welcome_title),
            subtitle = stringResource(R.string.onboarding_welcome_subtitle)
        )

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(tokens.cardCornerRadius),
            color = colors.surface,
            border = BorderStroke(tokens.cardBorderWidth, tokens.cardBorderColor)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    targets.forEach { target ->
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .border(1.dp, colors.outlineVariant, RoundedCornerShape(8.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            MonochromeTargetIcon(
                                target = target,
                                contentDescription = targetContentDescription(context, target),
                                tintForVector = colors.onSurface,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                }

                MonochromeDivider()

                OnboardingBulletRow(
                    title = stringResource(R.string.onboarding_welcome_blocked_title),
                    body = stringResource(R.string.onboarding_welcome_blocked_body)
                )

                MonochromeDivider()

                OnboardingBulletRow(
                    title = stringResource(R.string.onboarding_welcome_preserved_title),
                    body = stringResource(R.string.onboarding_welcome_preserved_body)
                )

                MonochromeDivider()

                OnboardingBulletRow(
                    title = stringResource(R.string.onboarding_welcome_focus_title),
                    body = stringResource(R.string.onboarding_welcome_focus_body)
                )
            }
        }
    }
}

@Composable
private fun DisclosureStepContent() {
    val colors = MaterialTheme.colorScheme
    val tokens = LocalShortBlockerThemeTokens.current
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        OnboardingTitleBlock(
            eyebrow = stringResource(R.string.onboarding_disclosure_eyebrow),
            title = stringResource(R.string.onboarding_disclosure_title),
            subtitle = stringResource(R.string.onboarding_disclosure_subtitle)
        )

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(tokens.cardCornerRadius),
            color = colors.surface,
            border = BorderStroke(tokens.cardBorderWidth, tokens.cardBorderColor)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                OnboardingBulletRow(
                    title = stringResource(R.string.onboarding_disclosure_local_title),
                    body = stringResource(R.string.onboarding_disclosure_local_body)
                )

                MonochromeDivider()

                OnboardingBulletRow(
                    title = stringResource(R.string.onboarding_disclosure_zero_data_title),
                    body = stringResource(R.string.onboarding_disclosure_zero_data_body)
                )

                MonochromeDivider()

                OnboardingBulletRow(
                    title = stringResource(R.string.onboarding_disclosure_control_title),
                    body = stringResource(R.string.onboarding_disclosure_control_body)
                )
            }
        }
    }
}

@Composable
private fun ActivationStepContent(
    isServiceEnabled: Boolean,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenAppDetails: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val tokens = LocalShortBlockerThemeTokens.current
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        OnboardingTitleBlock(
            eyebrow = stringResource(R.string.onboarding_activation_eyebrow),
            title = stringResource(R.string.onboarding_activation_title),
            subtitle = stringResource(R.string.onboarding_activation_subtitle)
        )

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(tokens.cardCornerRadius),
            color = colors.surface,
            border = BorderStroke(tokens.cardBorderWidth, tokens.cardBorderColor)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .then(
                                if (isServiceEnabled) {
                                    Modifier.background(colors.onSurface)
                                } else {
                                    Modifier.border(1.5.dp, colors.outline, CircleShape)
                                }
                            )
                    )
                    Text(
                        text = stringResource(R.string.onboarding_activation_status_label),
                        color = colors.onSurface,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Text(
                    text = stringResource(
                        if (isServiceEnabled) {
                            R.string.onboarding_activation_status_active
                        } else {
                            R.string.onboarding_activation_status_inactive
                        }
                    ),
                    color = colors.onSurface,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        ActivationStepCard(
            badge = stringResource(R.string.onboarding_step1_badge),
            title = stringResource(R.string.onboarding_step1_title),
            body = stringResource(R.string.onboarding_step1_body),
            buttonLabel = stringResource(R.string.onboarding_step1_button),
            isPrimaryButton = true,
            onClick = onOpenAccessibilitySettings
        )

        ActivationStepCard(
            badge = stringResource(R.string.onboarding_step2_badge),
            title = stringResource(R.string.onboarding_step2_title),
            body = stringResource(R.string.onboarding_step2_body),
            buttonLabel = stringResource(R.string.onboarding_step2_button),
            isPrimaryButton = false,
            onClick = onOpenAppDetails
        )

        Text(
            text = stringResource(R.string.onboarding_activation_auto_note),
            color = colors.onSurfaceVariant,
            fontSize = 12.sp,
            lineHeight = 17.sp,
            modifier = Modifier.padding(horizontal = 2.dp)
        )
    }
}

@Composable
private fun OnboardingTitleBlock(
    eyebrow: String,
    title: String,
    subtitle: String
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SectionHeader(title = eyebrow)
        Text(
            text = title,
            color = colors.onBackground,
            fontSize = 26.sp,
            lineHeight = 31.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.5).sp
        )
        Text(
            text = subtitle,
            color = colors.onSurfaceVariant,
            fontSize = 14.sp,
            lineHeight = 20.sp
        )
    }
}

@Composable
private fun OnboardingBulletRow(
    title: String,
    body: String
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .padding(top = 6.dp)
                .size(6.dp)
                .clip(CircleShape)
                .background(colors.onSurface)
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = title,
                color = colors.onSurface,
                fontSize = 15.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = body,
                color = colors.onSurfaceVariant,
                fontSize = 13.sp,
                lineHeight = 18.sp
            )
        }
    }
}

@Composable
private fun ActivationStepCard(
    badge: String,
    title: String,
    body: String,
    buttonLabel: String,
    isPrimaryButton: Boolean,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val tokens = LocalShortBlockerThemeTokens.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(tokens.cardCornerRadius),
        color = colors.surface,
        border = BorderStroke(tokens.cardBorderWidth, tokens.cardBorderColor)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(colors.primary)
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = badge,
                    color = colors.onPrimary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
            }

            Text(
                text = title,
                color = colors.onSurface,
                fontSize = 16.sp,
                lineHeight = 21.sp,
                fontWeight = FontWeight.SemiBold
            )

            Text(
                text = body,
                color = colors.onSurfaceVariant,
                fontSize = 13.sp,
                lineHeight = 18.sp
            )

            Button(
                onClick = onClick,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isPrimaryButton) colors.primary else Color.Transparent,
                    contentColor = if (isPrimaryButton) colors.onPrimary else colors.onSurface
                ),
                border = BorderStroke(1.dp, colors.outline),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                elevation = null
            ) {
                Text(
                    text = buttonLabel,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun OnboardingBottomBar(
    currentStep: Int,
    totalSteps: Int,
    onBack: () -> Unit,
    onNext: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val isFirstStep = currentStep == 0
    val isLastStep = currentStep >= totalSteps - 1

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (!isFirstStep) {
            Button(
                onClick = onBack,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.Transparent,
                    contentColor = colors.onSurface
                ),
                border = BorderStroke(1.dp, colors.outline),
                contentPadding = PaddingValues(vertical = 13.dp),
                elevation = null
            ) {
                Text(
                    text = stringResource(R.string.onboarding_action_back),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Button(
            onClick = onNext,
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.primary,
                contentColor = colors.onPrimary
            ),
            contentPadding = PaddingValues(vertical = 13.dp),
            elevation = null
        ) {
            Text(
                text = stringResource(
                    if (isLastStep) {
                        R.string.onboarding_action_finish
                    } else {
                        R.string.onboarding_action_next
                    }
                ),
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
