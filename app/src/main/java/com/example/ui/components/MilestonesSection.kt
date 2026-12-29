package com.example.ui.components

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.MilitaryTech
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.JetBrainsMono
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

data class MilestoneSpec(
    val targetDays: Int,
    @StringRes val titleRes: Int,
    val icon: ImageVector
)

val CHALLENGE_MILESTONES: List<MilestoneSpec> = listOf(
    MilestoneSpec(1, R.string.milestone_name_1, Icons.Rounded.Flag),
    MilestoneSpec(7, R.string.milestone_name_7, Icons.Rounded.Bolt),
    MilestoneSpec(14, R.string.milestone_name_14, Icons.Rounded.Star),
    MilestoneSpec(30, R.string.milestone_name_30, Icons.Rounded.CalendarMonth),
    MilestoneSpec(60, R.string.milestone_name_60, Icons.Rounded.Shield),
    MilestoneSpec(100, R.string.milestone_name_100, Icons.Rounded.MilitaryTech),
    MilestoneSpec(180, R.string.milestone_name_180, Icons.Rounded.AutoAwesome),
    MilestoneSpec(250, R.string.milestone_name_250, Icons.Rounded.WorkspacePremium),
    MilestoneSpec(300, R.string.milestone_name_300, Icons.Rounded.EmojiEvents),
    MilestoneSpec(365, R.string.milestone_name_365, Icons.Rounded.WorkspacePremium)
)

fun milestoneSpecForDay(dayCount: Int): MilestoneSpec? =
    CHALLENGE_MILESTONES.firstOrNull { it.targetDays == dayCount }

@Composable
fun MilestoneBadgesCard(
    completedDays: Int,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .testTag("milestone_badges_card")
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(R.string.milestones_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.milestones_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // 2 columns x 5 rows grid — stays crisp and compact on small Android phones
            CHALLENGE_MILESTONES.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    pair.forEach { spec ->
                        MilestoneBadgeTile(
                            spec = spec,
                            unlocked = completedDays >= spec.targetDays,
                            completedDays = completedDays,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MilestoneBadgeTile(
    spec: MilestoneSpec,
    unlocked: Boolean,
    completedDays: Int,
    modifier: Modifier = Modifier
) {
    val containerColor = if (unlocked) {
        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }
    val borderColor = if (unlocked) {
        MaterialTheme.colorScheme.secondary.copy(alpha = 0.65f)
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier.alpha(if (unlocked) 1f else 0.62f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(
                        if (unlocked) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = spec.icon,
                    contentDescription = null,
                    tint = if (unlocked) {
                        MaterialTheme.colorScheme.onSecondary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = stringResource(spec.titleRes),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
                Text(
                    text = stringResource(
                        R.string.milestone_progress_count,
                        completedDays.coerceAtMost(spec.targetDays),
                        spec.targetDays
                    ),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMono
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

private data class ConfettiParticle(
    val xRatio: Float,
    val angleRad: Float,
    val speed: Float,
    val sizeDp: Float,
    val spinSpeed: Float,
    val colorIndex: Int
)

@Composable
fun ConfettiCelebrationOverlay(
    milestoneDay: Int?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val visible = milestoneDay != null
    val haptic = LocalHapticFeedback.current
    val progress = remember { Animatable(0f) }

    val particles = remember(milestoneDay) {
        val rng = Random(milestoneDay ?: 0)
        List(44) {
            ConfettiParticle(
                xRatio = rng.nextFloat().coerceIn(0.12f, 0.88f),
                angleRad = (rng.nextFloat() * 120f + 210f) * (Math.PI.toFloat() / 180f),
                speed = rng.nextFloat() * 0.55f + 0.35f,
                sizeDp = rng.nextFloat() * 6f + 6f,
                spinSpeed = (rng.nextFloat() - 0.5f) * 540f,
                colorIndex = rng.nextInt(4)
            )
        }
    }

    LaunchedEffect(milestoneDay) {
        if (milestoneDay != null) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            progress.snapTo(0f)
            progress.animateTo(1f, tween(durationMillis = 2_400, easing = LinearEasing))
            delay(400)
            onDismiss()
        }
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + scaleIn(initialScale = 0.92f),
        exit = fadeOut(),
        modifier = modifier.fillMaxSize()
    ) {
        val emerald = MaterialTheme.colorScheme.primary
        val gold = MaterialTheme.colorScheme.secondary
        val cream = MaterialTheme.colorScheme.secondaryContainer
        val coral = MaterialTheme.colorScheme.error
        val palette = listOf(emerald, gold, cream, coral)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable { onDismiss() },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val t = progress.value
                particles.forEach { p ->
                    val startX = size.width * p.xRatio
                    val startY = size.height * 0.36f
                    val travel = size.height * 0.68f * p.speed
                    val vx = cos(p.angleRad) * travel * 0.45f
                    val vy = sin(p.angleRad) * travel * 0.5f
                    val gravity = size.height * 0.85f * t * t
                    val x = startX + vx * t
                    val y = startY + vy * t + gravity
                    val alpha = (1f - t).coerceIn(0f, 1f)
                    val s = p.sizeDp.dp.toPx()

                    rotate(degrees = p.spinSpeed * t, pivot = Offset(x, y)) {
                        drawRect(
                            color = palette[p.colorIndex].copy(alpha = alpha),
                            topLeft = Offset(x - s / 2f, y - s / 2f),
                            size = Size(s, s * 0.65f)
                        )
                    }
                }
            }

            milestoneDay?.let { day ->
                val spec = milestoneSpecForDay(day)
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    tonalElevation = 6.dp,
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.secondary),
                    modifier = Modifier
                        .padding(horizontal = 28.dp)
                        .testTag("milestone_celebration_card")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.secondaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = spec?.icon ?: Icons.Rounded.EmojiEvents,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = stringResource(R.string.milestone_celebration_badge),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                            )
                        }
                        Text(
                            text = stringResource(R.string.milestone_celebration_title, day),
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                        if (spec != null) {
                            Text(
                                text = stringResource(
                                    R.string.milestone_celebration_subtitle,
                                    stringResource(spec.titleRes)
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
    }
}
