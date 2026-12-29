package com.example.ui.components

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.notifications.ReminderScheduler
import com.example.notifications.ReminderSettings
import com.example.ui.theme.JetBrainsMono

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReminderDialog(
    initialSettings: ReminderSettings,
    onSave: (ReminderSettings) -> Unit,
    onSendTestNotification: (ReminderSettings) -> Unit,
    onSendTestPenaltyNotification: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var saveEnabled by rememberSaveable { mutableStateOf(initialSettings.enabled) }
    var penaltyEnabled by rememberSaveable { mutableStateOf(initialSettings.penaltyEnabled) }
    var showSavePicker by rememberSaveable { mutableStateOf(false) }
    var showPenaltyPicker by rememberSaveable { mutableStateOf(false) }
    var permissionDenied by rememberSaveable { mutableStateOf(false) }
    var pendingPermissionTarget by rememberSaveable { mutableStateOf<String?>(null) }

    val saveTimePicker = rememberTimePickerState(
        initialHour = initialSettings.hour,
        initialMinute = initialSettings.minute,
        is24Hour = false
    )
    val penaltyTimePicker = rememberTimePickerState(
        initialHour = initialSettings.penaltyHour,
        initialMinute = initialSettings.penaltyMinute,
        is24Hour = false
    )

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            permissionDenied = false
            when (pendingPermissionTarget) {
                "save" -> saveEnabled = true
                "penalty" -> penaltyEnabled = true
            }
        } else {
            permissionDenied = true
            when (pendingPermissionTarget) {
                "save" -> saveEnabled = false
                "penalty" -> penaltyEnabled = false
            }
        }
        pendingPermissionTarget = null
    }

    val anyEnabled = saveEnabled || penaltyEnabled
    val previewSettings = ReminderSettings(
        enabled = saveEnabled,
        hour = saveTimePicker.hour,
        minute = saveTimePicker.minute,
        penaltyEnabled = penaltyEnabled,
        penaltyHour = penaltyTimePicker.hour,
        penaltyMinute = penaltyTimePicker.minute
    )

    fun requestEnable(target: String, setFlag: (Boolean) -> Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !ReminderScheduler.hasNotificationPermission(context)
        ) {
            pendingPermissionTarget = target
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            permissionDenied = false
            setFlag(true)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = RoundedCornerShape(28.dp),
        title = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(
                            if (anyEnabled) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (anyEnabled) {
                            Icons.Rounded.NotificationsActive
                        } else {
                            Icons.Outlined.Notifications
                        },
                        contentDescription = null,
                        tint = if (anyEnabled) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(20.dp)
                    )
                }
                Text(
                    text = stringResource(R.string.reminder_dialog_title),
                    style = MaterialTheme.typography.headlineMedium
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                AnimatedVisibility(visible = permissionDenied) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(R.string.reminder_permission_denied),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                // SECTION 1: Daily Save Reminder
                Text(
                    text = stringResource(R.string.reminder_channel_name),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = stringResource(R.string.reminder_dialog_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                ReminderToggleCard(
                    label = stringResource(R.string.reminder_toggle_label),
                    checked = saveEnabled,
                    onCheckedChange = { want ->
                        if (want) requestEnable("save") { saveEnabled = it } else saveEnabled = false
                    },
                    switchTag = "reminder_enable_switch"
                )

                ReminderTimeCard(
                    label = stringResource(R.string.reminder_time_label),
                    formattedTime = previewSettings.formatTime(),
                    showPicker = showSavePicker,
                    onTogglePicker = {
                        showSavePicker = !showSavePicker
                        if (showSavePicker) showPenaltyPicker = false
                    },
                    timePickerState = saveTimePicker,
                    buttonTag = "reminder_toggle_time_picker_button"
                )

                AnimatedVisibility(visible = saveEnabled) {
                    FilledTonalButton(
                        onClick = { onSendTestNotification(previewSettings) },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("reminder_send_test_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(text = stringResource(R.string.reminder_test_button))
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // SECTION 2: Separate Penalty Alert Reminder
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.WarningAmber,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.penalty_reminder_section_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                Text(
                    text = stringResource(R.string.penalty_reminder_section_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                ReminderToggleCard(
                    label = stringResource(R.string.penalty_reminder_toggle_label),
                    checked = penaltyEnabled,
                    onCheckedChange = { want ->
                        if (want) requestEnable("penalty") { penaltyEnabled = it } else penaltyEnabled = false
                    },
                    isErrorAccent = true,
                    switchTag = "penalty_reminder_enable_switch"
                )

                ReminderTimeCard(
                    label = stringResource(R.string.penalty_reminder_time_label),
                    formattedTime = previewSettings.formatPenaltyTime(),
                    showPicker = showPenaltyPicker,
                    onTogglePicker = {
                        showPenaltyPicker = !showPenaltyPicker
                        if (showPenaltyPicker) showSavePicker = false
                    },
                    timePickerState = penaltyTimePicker,
                    buttonTag = "penalty_reminder_toggle_time_picker_button"
                )

                AnimatedVisibility(visible = penaltyEnabled) {
                    FilledTonalButton(
                        onClick = onSendTestPenaltyNotification,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("penalty_reminder_send_test_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.WarningAmber,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(text = stringResource(R.string.penalty_reminder_test_button))
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(R.string.reminder_privacy_note),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(previewSettings) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier.testTag("reminder_save_button")
            ) {
                Text(text = stringResource(R.string.reminder_save_button))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("reminder_cancel_button")
            ) {
                Text(text = stringResource(R.string.vault_cancel))
            }
        }
    )
}

@Composable
private fun ReminderToggleCard(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    switchTag: String,
    isErrorAccent: Boolean = false
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = if (isErrorAccent) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onPrimary,
                    checkedTrackColor = if (isErrorAccent) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier.testTag(switchTag)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReminderTimeCard(
    label: String,
    formattedTime: String,
    showPicker: Boolean,
    onTogglePicker: () -> Unit,
    timePickerState: androidx.compose.material3.TimePickerState,
    buttonTag: String
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Schedule,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = formattedTime,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                TextButton(
                    onClick = onTogglePicker,
                    modifier = Modifier.testTag(buttonTag)
                ) {
                    Text(
                        text = stringResource(
                            if (showPicker) R.string.reminder_hide_picker
                            else R.string.reminder_change_time
                        )
                    )
                }
            }

            AnimatedVisibility(visible = showPicker) {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    TimePicker(
                        state = timePickerState,
                        colors = TimePickerDefaults.colors(
                            clockDialColor = MaterialTheme.colorScheme.surfaceVariant,
                            selectorColor = MaterialTheme.colorScheme.primary,
                            timeSelectorSelectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            timeSelectorSelectedContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            periodSelectorSelectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                            periodSelectorSelectedContentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    )
                }
            }
        }
    }
}
