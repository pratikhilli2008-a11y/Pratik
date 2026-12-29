package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.LocalDayClock
import com.example.data.local.MissedDayEntity
import com.example.data.repository.ChallengeRepository
import com.example.data.repository.MatrixCell
import com.example.data.repository.MatrixCellStatus
import com.example.ui.components.MilestoneBadgesCard
import com.example.ui.state.ChallengeUiState
import com.example.ui.theme.JetBrainsMono
import kotlin.math.ceil

@Composable
fun ProgressScreen(
    state: ChallengeUiState.Ready,
    onSettlePenalties: () -> Unit,
    modifier: Modifier = Modifier
) {
    val snapshot = state.snapshot

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .testTag("discipline_list")
        ) {
            item {
                Column(
                    modifier = Modifier.padding(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = stringResource(R.string.discipline_title),
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = stringResource(R.string.discipline_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Streaks Row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StreakMetricCard(
                        icon = Icons.Rounded.LocalFireDepartment,
                        label = stringResource(R.string.discipline_streak_current),
                        value = stringResource(R.string.discipline_days_unit, snapshot.currentStreakDays),
                        accent = MaterialTheme.colorScheme.primary,
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                        modifier = Modifier.weight(1f)
                    )
                    StreakMetricCard(
                        icon = Icons.Rounded.EmojiEvents,
                        label = stringResource(R.string.discipline_streak_best),
                        value = stringResource(R.string.discipline_days_unit, snapshot.bestStreakDays),
                        accent = MaterialTheme.colorScheme.secondary,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Always-visible Penalty Balance Card
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = if (snapshot.pendingPenaltyAmount > 0) {
                        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLowest
                    },
                    border = BorderStroke(
                        1.dp,
                        if (snapshot.pendingPenaltyAmount > 0) {
                            MaterialTheme.colorScheme.error.copy(alpha = 0.35f)
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("discipline_penalty_balance_card")
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.discipline_penalty_summary_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = if (snapshot.pendingPenaltyAmount > 0) {
                                    MaterialTheme.colorScheme.onErrorContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (snapshot.pendingPenaltyAmount > 0) {
                                    MaterialTheme.colorScheme.error.copy(alpha = 0.14f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                }
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.board_penalty_next_label,
                                        snapshot.nextMissedPenaltyAmount
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (snapshot.pendingPenaltyAmount > 0) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.board_penalty_pending_label),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (snapshot.pendingPenaltyAmount > 0) {
                                        MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.8f)
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                                Text(
                                    text = LocalDayClock.formatCurrencyInr(snapshot.pendingPenaltyAmount),
                                    style = MaterialTheme.typography.headlineMedium.copy(
                                        fontFamily = JetBrainsMono,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = if (snapshot.pendingPenaltyAmount > 0) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    }
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.board_penalty_total_label),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (snapshot.pendingPenaltyAmount > 0) {
                                        MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.8f)
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                                Text(
                                    text = LocalDayClock.formatCurrencyInr(snapshot.totalPenaltyAmount),
                                    style = MaterialTheme.typography.headlineMedium.copy(
                                        fontFamily = JetBrainsMono,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            // 365-Day Sealed Matrix (Zero rupee amounts revealed!)
            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = stringResource(R.string.discipline_consistency_title),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.discipline_consistency_subtitle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        ConsistencyMatrixCanvas(
                            cells = snapshot.matrixCells,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            MatrixLegendDot(
                                color = MaterialTheme.colorScheme.primary,
                                label = stringResource(R.string.legend_completed)
                            )
                            MatrixLegendDot(
                                color = MaterialTheme.colorScheme.error,
                                label = stringResource(R.string.legend_missed)
                            )
                            MatrixLegendDot(
                                color = MaterialTheme.colorScheme.secondary,
                                label = stringResource(R.string.legend_today)
                            )
                            MatrixLegendDot(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                label = stringResource(R.string.legend_upcoming)
                            )
                        }
                    }
                }
            }

            // Amount-Free Milestone Badges
            item {
                MilestoneBadgesCard(completedDays = snapshot.completedCount)
            }

            // Escalating Penalty Formula Card
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.secondaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.TrendingUp,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Text(
                                text = stringResource(R.string.penalty_formula_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = stringResource(R.string.penalty_formula_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(1, 2, 3, 4).forEach { missIdx ->
                                val amount = missIdx * ChallengeRepository.PENALTY_STEP_RUPEES
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = "Miss #$missIdx",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "+₹$amount",
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                fontFamily = JetBrainsMono
                                            ),
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Pending Penalty Settlement Card OR Spotless Record
            item {
                if (snapshot.pendingPenaltyAmount > 0) {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = stringResource(R.string.penalty_pending_title),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                    Text(
                                        text = LocalDayClock.formatCurrencyInr(snapshot.pendingPenaltyAmount),
                                        style = MaterialTheme.typography.displayLarge.copy(
                                            fontFamily = JetBrainsMono
                                        ),
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Outlined.WarningAmber,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                            Button(
                                onClick = onSettlePenalties,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.error,
                                    contentColor = MaterialTheme.colorScheme.onError
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("settle_penalty_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.penalty_mark_settled),
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                } else if (snapshot.missedDays.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(18.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Verified,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = stringResource(R.string.penalty_none_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = stringResource(R.string.penalty_none_desc),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                )
                            }
                        }
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.penalty_settled_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = LocalDayClock.formatCurrencyInr(snapshot.settledPenaltyAmount),
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = JetBrainsMono
                                ),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            // Missed Days Log (never leaks deposited amounts)
            if (snapshot.missedDays.isNotEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.missed_log_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                items(
                    items = snapshot.missedDays,
                    key = { it.epochDay }
                ) { missed ->
                    MissedDayRow(missedDay = missed)
                }
            }
        }
    }
}

@Composable
private fun StreakMetricCard(
    icon: ImageVector,
    label: String,
    value: String,
    accent: Color,
    containerColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = containerColor,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = value,
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ConsistencyMatrixCanvas(
    cells: List<MatrixCell>,
    modifier: Modifier = Modifier
) {
    val savedColor = MaterialTheme.colorScheme.primary
    val missedColor = MaterialTheme.colorScheme.error
    val todayColor = MaterialTheme.colorScheme.secondary
    val upcomingColor = MaterialTheme.colorScheme.surfaceVariant

    val columns = 25
    val rows = ceil(cells.size.coerceAtLeast(1) / columns.toFloat()).toInt().coerceAtLeast(1)
    val approxHeight = (rows * 12).dp.coerceIn(140.dp, 260.dp)

    Canvas(
        modifier = modifier
            .height(approxHeight)
            .semantics {
                contentDescription = "365-day sealed consistency matrix showing saved, missed, and remaining days without dollar amounts"
            }
    ) {
        if (cells.isEmpty()) return@Canvas
        val gap = 3.dp.toPx()
        val cellSize = ((size.width - gap * (columns - 1)) / columns).coerceAtLeast(4f)
        val totalGridHeight = rows * cellSize + (rows - 1) * gap
        val verticalScale = if (totalGridHeight > size.height) size.height / totalGridHeight else 1f
        val drawSize = cellSize * verticalScale
        val drawGap = gap * verticalScale

        cells.forEachIndexed { idx, cell ->
            val col = idx % columns
            val row = idx / columns
            val x = col * (drawSize + drawGap)
            val y = row * (drawSize + drawGap)
            val topLeft = Offset(x, y)
            val rectSize = Size(drawSize, drawSize)
            val radius = CornerRadius(drawSize * 0.28f, drawSize * 0.28f)

            when (cell.status) {
                MatrixCellStatus.SAVED_SEALED -> {
                    drawRoundRect(color = savedColor, topLeft = topLeft, size = rectSize, cornerRadius = radius)
                }
                MatrixCellStatus.MISSED -> {
                    drawRoundRect(color = missedColor, topLeft = topLeft, size = rectSize, cornerRadius = radius)
                }
                MatrixCellStatus.TODAY_SAVED -> {
                    drawRoundRect(color = savedColor, topLeft = topLeft, size = rectSize, cornerRadius = radius)
                    drawRoundRect(
                        color = todayColor,
                        topLeft = topLeft,
                        size = rectSize,
                        cornerRadius = radius,
                        style = Stroke(width = 1.6.dp.toPx())
                    )
                }
                MatrixCellStatus.TODAY_OPEN -> {
                    drawRoundRect(
                        color = todayColor.copy(alpha = 0.25f),
                        topLeft = topLeft,
                        size = rectSize,
                        cornerRadius = radius
                    )
                    drawRoundRect(
                        color = todayColor,
                        topLeft = topLeft,
                        size = rectSize,
                        cornerRadius = radius,
                        style = Stroke(width = 1.6.dp.toPx())
                    )
                }
                MatrixCellStatus.UPCOMING -> {
                    drawRoundRect(color = upcomingColor, topLeft = topLeft, size = rectSize, cornerRadius = radius)
                }
            }
        }
    }
}

@Composable
private fun MatrixLegendDot(
    color: Color,
    label: String
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(9.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.Normal
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@Composable
private fun MissedDayRow(missedDay: MissedDayEntity) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = LocalDayClock.formatFull(missedDay.epochDay),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.missed_day_row_label, missedDay.consecutiveIndex),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "+${LocalDayClock.formatCurrencyInr(missedDay.penaltyAmount)}",
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono),
                    color = if (missedDay.isSettled) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.error
                    }
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (missedDay.isSettled) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.errorContainer
                    }
                ) {
                    Text(
                        text = stringResource(
                            if (missedDay.isSettled) R.string.missed_day_settled else R.string.missed_day_pending
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (missedDay.isSettled) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onErrorContainer
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
        }
    }
}
