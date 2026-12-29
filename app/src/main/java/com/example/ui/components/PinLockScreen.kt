package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.security.AppLockManager
import com.example.ui.theme.JetBrainsMono
import kotlinx.coroutines.delay

enum class PinFlowMode {
    NONE,
    UNLOCK,
    SETUP,
    CHANGE,
    DISABLE
}

@Composable
fun PinLockScreen(
    mode: PinFlowMode,
    onVerifyPin: (String) -> Boolean,
    onSetNewPin: (String) -> Unit,
    onDisablePin: (String) -> Boolean,
    onCancel: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    var entered by remember(mode) { mutableStateOf("") }
    var firstEntry by remember(mode) { mutableStateOf<String?>(null) }
    var errorTextRes by remember(mode) { mutableStateOf<Int?>(null) }
    var shakeTrigger by remember { mutableStateOf(0) }
    val shakeOffset = remember { Animatable(0f) }

    if (onCancel != null) {
        BackHandler(onBack = onCancel)
    }

    LaunchedEffect(shakeTrigger) {
        if (shakeTrigger > 0) {
            for (delta in listOf(-18f, 18f, -12f, 12f, -6f, 6f, 0f)) {
                shakeOffset.animateTo(delta, spring(stiffness = Spring.StiffnessHigh))
            }
        }
    }

    val isConfirmStep = (mode == PinFlowMode.SETUP || mode == PinFlowMode.CHANGE) && firstEntry != null
    val titleRes = when {
        mode == PinFlowMode.UNLOCK -> R.string.pin_unlock_title
        mode == PinFlowMode.DISABLE -> R.string.pin_disable_title
        isConfirmStep -> R.string.pin_confirm_title
        else -> R.string.pin_setup_title
    }
    val subtitleRes = when {
        mode == PinFlowMode.UNLOCK -> R.string.pin_unlock_subtitle
        mode == PinFlowMode.DISABLE -> R.string.pin_disable_subtitle
        isConfirmStep -> R.string.pin_confirm_subtitle
        else -> R.string.pin_setup_subtitle
    }

    fun triggerError(resId: Int) {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        errorTextRes = resId
        shakeTrigger += 1
        entered = ""
    }

    fun onDigitPressed(digit: String) {
        if (entered.length >= AppLockManager.PIN_LENGTH) return
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        errorTextRes = null
        entered += digit
    }

    LaunchedEffect(entered) {
        if (entered.length == AppLockManager.PIN_LENGTH) {
            delay(120)
            when (mode) {
                PinFlowMode.UNLOCK -> {
                    val ok = onVerifyPin(entered)
                    if (!ok) triggerError(R.string.pin_error_wrong)
                }
                PinFlowMode.DISABLE -> {
                    val ok = onDisablePin(entered)
                    if (!ok) triggerError(R.string.pin_error_wrong)
                }
                PinFlowMode.SETUP, PinFlowMode.CHANGE -> {
                    val previous = firstEntry
                    if (previous == null) {
                        firstEntry = entered
                        entered = ""
                    } else if (previous == entered) {
                        onSetNewPin(entered)
                    } else {
                        firstEntry = null
                        triggerError(R.string.pin_error_mismatch)
                    }
                }
                PinFlowMode.NONE -> Unit
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center
    ) {
        if (onCancel != null) {
            IconButton(
                onClick = onCancel,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp)
                    .testTag("pin_cancel_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.cd_pin_cancel),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 360.dp)
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(30.dp)
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = stringResource(titleRes),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = stringResource(subtitleRes),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }

            // 4 Animated PIN Dots
            Row(
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.offset(x = shakeOffset.value.dp)
            ) {
                repeat(AppLockManager.PIN_LENGTH) { index ->
                    val filled = index < entered.length
                    val dotSize by animateDpAsState(
                        targetValue = if (filled) 18.dp else 14.dp,
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        label = "pin_dot_size"
                    )
                    Box(
                        modifier = Modifier
                            .size(dotSize)
                            .clip(CircleShape)
                            .background(
                                when {
                                    errorTextRes != null -> MaterialTheme.colorScheme.error.copy(alpha = 0.35f)
                                    filled -> MaterialTheme.colorScheme.primary
                                    else -> MaterialTheme.colorScheme.surfaceVariant
                                }
                            )
                    )
                }
            }

            Box(
                modifier = Modifier.height(22.dp),
                contentAlignment = Alignment.Center
            ) {
                androidx.compose.animation.AnimatedVisibility(visible = errorTextRes != null) {
                    errorTextRes?.let { resId ->
                        Text(
                            text = stringResource(resId),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            Spacer(Modifier.height(4.dp))

            // 3x4 Numeric Keypad
            val rows = listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9"),
                listOf("", "0", "DEL")
            )
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                rows.forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        row.forEach { key ->
                            when (key) {
                                "" -> Spacer(modifier = Modifier.size(68.dp))
                                "DEL" -> {
                                    IconButton(
                                        onClick = {
                                            if (entered.isNotEmpty()) {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                entered = entered.dropLast(1)
                                            }
                                        },
                                        modifier = Modifier
                                            .size(68.dp)
                                            .testTag("pin_key_backspace")
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.Backspace,
                                            contentDescription = stringResource(R.string.cd_pin_backspace),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }
                                else -> {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier
                                            .size(68.dp)
                                            .clip(CircleShape)
                                            .clickable { onDigitPressed(key) }
                                            .testTag("pin_key_$key")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = key,
                                                style = MaterialTheme.typography.headlineMedium.copy(
                                                    fontFamily = JetBrainsMono,
                                                    fontWeight = FontWeight.SemiBold
                                                ),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
