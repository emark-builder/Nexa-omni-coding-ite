package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Sensors
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalIsDarkStudio
import com.example.ui.theme.LocalReducedMotion
import com.example.ui.theme.NexaCyan
import com.example.ui.theme.NexaMotion

/**
 * Calm, tactile, non-blocking first-run visual intro overlay.
 * - Restrained obsidian/porcelain depth with crisp hairline borders
 * - Instant Skip, tap-to-enter, or jump straight into Quick Code
 * - Always respects system prefers-reduced-motion and in-app Motion preference
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudioIntroOverlay(
    visible: Boolean,
    onSkip: () -> Unit,
    onStartCoding: () -> Unit,
    modifier: Modifier = Modifier
) {
    val reducedMotion = LocalReducedMotion.current
    val isDark = LocalIsDarkStudio.current
    var cardEntered by remember { mutableStateOf(false) }

    LaunchedEffect(visible) {
        if (visible) cardEntered = true
    }

    if (visible) {
        BackHandler { onSkip() }
    }

    val enterAnim = if (reducedMotion) {
        fadeIn(NexaMotion.microTween(true))
    } else {
        fadeIn(NexaMotion.microTween(false, 220)) +
            scaleIn(initialScale = 0.96f, animationSpec = NexaMotion.microSpring(false))
    }

    val exitAnim = if (reducedMotion) {
        fadeOut(NexaMotion.microTween(true))
    } else {
        fadeOut(NexaMotion.microTween(false, 180)) +
            scaleOut(targetScale = 1.02f, animationSpec = NexaMotion.microTween(false, 180))
    }

    val logoScale by animateFloatAsState(
        targetValue = if (cardEntered || reducedMotion) 1f else 0.92f,
        animationSpec = NexaMotion.microSpring(reducedMotion),
        label = "intro_logo_scale"
    )
    val contentAlpha by animateFloatAsState(
        targetValue = if (cardEntered || reducedMotion) 1f else 0f,
        animationSpec = NexaMotion.microTween(reducedMotion, 260),
        label = "intro_content_alpha"
    )

    AnimatedVisibility(
        visible = visible,
        enter = enterAnim,
        exit = exitAnim,
        modifier = modifier
            .fillMaxSize()
            .testTag("studio_intro_overlay")
    ) {
        val backdropBrush = if (isDark) {
            Brush.verticalGradient(
                colors = listOf(
                    Color(0xF5070B13),
                    Color(0xFA0C121E),
                    Color(0xF7070B13)
                )
            )
        } else {
            Brush.verticalGradient(
                colors = listOf(
                    Color(0xF5F5F7FA),
                    Color(0xFAFFFFFF),
                    Color(0xF5EEF2F6)
                )
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(backdropBrush)
                .statusBarsPadding()
                .navigationBarsPadding()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onSkip
                )
        ) {
            // Instant Skip button pinned in its own unobstructed top row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onSkip,
                    modifier = Modifier
                        .testTag("intro_skip_button")
                        .semantics { contentDescription = "Skip visual intro and enter workspace" }
                ) {
                    Text(
                        text = "Skip",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Centered calm focal card (scrollable on short viewports; stops propagation so tapping card doesn't dismiss accidentally)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = MaterialTheme.shapes.extraLarge,
                    color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = if (isDark) 0.92f else 0.98f),
                    tonalElevation = 3.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .widthIn(max = 460.dp)
                        .fillMaxWidth()
                        .alpha(contentAlpha)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {}
                        )
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(1.dp, NexaCyan.copy(alpha = 0.35f)),
                        modifier = Modifier.scale(logoScale)
                    ) {
                        Box(modifier = Modifier.padding(14.dp)) {
                            NexaLogoMark(size = 56.dp)
                        }
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Nexa Omni Coding Site",
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Code Your Future.",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = JetBrainsMonoFamily,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            ),
                            textAlign = TextAlign.Center
                        )
                    }

                    Text(
                        text = "A calm, offline-first coding studio. Type or paste straight into the editor — no starter clutter or forced file setup.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        IntroCapabilityChip(Icons.Outlined.Sensors, "Auto-Detect")
                        IntroCapabilityChip(Icons.Outlined.AutoAwesome, "Coding Sensor")
                        IntroCapabilityChip(Icons.Outlined.Android, "APK Ready")
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onStartCoding,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("intro_enter_button")
                        ) {
                            Text("Start Coding", fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        OutlinedButton(
                            onClick = onSkip,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("intro_workspace_button")
                        ) {
                            Text("Open Workspace")
                        }
                    }

                    Text(
                        text = "Tap outside or Skip anytime • Replayable in Settings",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                        textAlign = TextAlign.Center
                    )
                    }
                }
            }
        }
    }
}

@Composable
private fun IntroCapabilityChip(
    icon: ImageVector,
    label: String
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Medium
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
