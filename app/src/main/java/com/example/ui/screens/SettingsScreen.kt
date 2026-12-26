package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.example.data.local.ExerciseEntity
import com.example.ui.GymPilotUiState
import com.example.ui.components.MusclePill
import com.example.ui.components.PilotCard
import com.example.ui.components.PilotOutlinedButton
import com.example.ui.components.SafetyFormFooter
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ChampagneGoldDim
import com.example.ui.theme.CharcoalBg
import com.example.ui.theme.CharcoalInset
import com.example.ui.theme.CoolLightGray
import com.example.ui.theme.ElectricLime
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SlateElevated
import com.example.util.TimerAlertHelper

@Composable
fun SettingsScreen(
    uiState: GymPilotUiState,
    onSetUnit: (String) -> Unit,
    onSetSound: (Boolean) -> Unit,
    onSetVibration: (Boolean) -> Unit,
    onSetNotifications: (Boolean) -> Unit,
    onSetHighContrast: (Boolean) -> Unit,
    onSetPlankWeekOverride: (Int) -> Unit,
    onSetRestDuration: (Int) -> Unit,
    onSetBetweenSetPlankSeconds: (Int) -> Unit,
    onSetLanguage: (String) -> Unit,
    onUpdateExercise: (ExerciseEntity) -> Unit,
    onExportJson: () -> Unit,
    onImportJson: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val settings = uiState.settings
    val effectiveWeek = settings.effectivePlankWeek()
    val effectiveTarget = settings.effectivePlankTargetSeconds()
    var editingExercise by remember { mutableStateOf<ExerciseEntity?>(null) }
    var expandExercises by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onSetNotifications(true)
            onShowMessage("Timer notifications enabled.")
        } else {
            onSetNotifications(false)
            onShowMessage("Notification permission denied — in-app alert & sound will still trigger.")
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(CharcoalBg),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "PREFERENCES",
                        style = MaterialTheme.typography.labelSmall,
                        color = ChampagneGold
                    )
                    Text(
                        text = stringResource(R.string.settings_title),
                        style = MaterialTheme.typography.headlineLarge,
                        color = PureWhite
                    )
                }
            }

            // 1. Units & Language
            item {
                PilotCard(accentStripColor = ElectricLime) {
                    Text(
                        text = stringResource(R.string.settings_units),
                        style = MaterialTheme.typography.titleMedium,
                        color = PureWhite
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SegmentedChoiceButton(
                            label = "Kilograms (kg)",
                            selected = settings.defaultUnit == "kg",
                            onClick = { onSetUnit("kg") },
                            modifier = Modifier.weight(1f).testTag("settings_unit_kg")
                        )
                        SegmentedChoiceButton(
                            label = "Pounds (lb)",
                            selected = settings.defaultUnit == "lb",
                            onClick = { onSetUnit("lb") },
                            modifier = Modifier.weight(1f).testTag("settings_unit_lb")
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = stringResource(R.string.settings_language),
                        style = MaterialTheme.typography.titleMedium,
                        color = PureWhite
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SegmentedChoiceButton(
                            label = "English",
                            selected = settings.languageCode == "en",
                            onClick = { onSetLanguage("en") },
                            modifier = Modifier.weight(1f).testTag("settings_lang_en")
                        )
                        SegmentedChoiceButton(
                            label = "العربية",
                            selected = settings.languageCode == "ar",
                            onClick = { onSetLanguage("ar") },
                            modifier = Modifier.weight(1f).testTag("settings_lang_ar")
                        )
                    }
                }
            }

            // 2. Weekly Plank Progression Override
            item {
                PilotCard(
                    borderColorOverride = ChampagneGold.copy(alpha = 0.45f),
                    accentStripColor = ChampagneGold
                ) {
                    Text(
                        text = stringResource(R.string.settings_plank_week),
                        style = MaterialTheme.typography.titleMedium,
                        color = PureWhite
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    MusclePill(
                        label = "Week $effectiveWeek  →  ${effectiveTarget}s target",
                        backgroundColor = ChampagneGoldDim,
                        textColor = ChampagneGold,
                        borderColor = ChampagneGold.copy(alpha = 0.45f)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (settings.plankWeekOverride > 0) {
                            "Manual override active (Week ${settings.plankWeekOverride}). Tap Auto to resume weekly progression."
                        } else {
                            "Auto-progressing +10s per week from start date (30 + (week - 1) × 10)."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = CoolLightGray
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PilotOutlinedButton(
                            text = "Auto",
                            onClick = { onSetPlankWeekOverride(0) },
                            accentBorder = ChampagneGold.copy(alpha = 0.5f),
                            contentColor = ChampagneGold,
                            testTag = "settings_plank_auto"
                        )
                        IconButton(
                            onClick = {
                                val next = (effectiveWeek - 1).coerceAtLeast(1)
                                onSetPlankWeekOverride(next)
                            },
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(CharcoalInset)
                                .border(1.dp, HairlineBorder, RoundedCornerShape(12.dp))
                                .testTag("settings_plank_minus")
                        ) {
                            Icon(Icons.Rounded.Remove, contentDescription = "Decrease plank week", tint = PureWhite)
                        }
                        Text(
                            text = "W$effectiveWeek",
                            style = MaterialTheme.typography.titleLarge,
                            color = PureWhite,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                        IconButton(
                            onClick = { onSetPlankWeekOverride(effectiveWeek + 1) },
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(CharcoalInset)
                                .border(1.dp, HairlineBorder, RoundedCornerShape(12.dp))
                                .testTag("settings_plank_plus")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Increase plank week", tint = PureWhite)
                        }
                    }
                }
            }

            // 3. Alerts, Rest Timer & Contrast
            item {
                PilotCard {
                    Text(
                        text = stringResource(R.string.settings_alerts),
                        style = MaterialTheme.typography.titleMedium,
                        color = PureWhite
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    SettingToggleRow(
                        label = stringResource(R.string.settings_sound),
                        checked = settings.soundEnabled,
                        onCheckedChange = onSetSound,
                        testTag = "settings_toggle_sound"
                    )
                    SettingToggleRow(
                        label = stringResource(R.string.settings_vibration),
                        checked = settings.vibrationEnabled,
                        onCheckedChange = onSetVibration,
                        testTag = "settings_toggle_vibration"
                    )
                    SettingToggleRow(
                        label = stringResource(R.string.settings_notifications),
                        checked = settings.notificationsEnabled && TimerAlertHelper.hasNotificationPermission(context),
                        onCheckedChange = { enable ->
                            if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !TimerAlertHelper.hasNotificationPermission(context)) {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                onSetNotifications(enable)
                            }
                        },
                        testTag = "settings_toggle_notifications"
                    )
                    SettingToggleRow(
                        label = stringResource(R.string.settings_accessibility),
                        checked = settings.highContrastMode,
                        onCheckedChange = onSetHighContrast,
                        testTag = "settings_toggle_contrast"
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                    HorizontalDivider(color = HairlineBorder)
                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Superset Rest Timer",
                            style = MaterialTheme.typography.bodyLarge,
                            color = PureWhite
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            IconButton(
                                onClick = { onSetRestDuration(settings.restDurationSeconds - 15) },
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(CharcoalInset)
                                    .border(1.dp, HairlineBorder, RoundedCornerShape(10.dp))
                            ) {
                                Icon(Icons.Rounded.Remove, contentDescription = "Decrease rest time", tint = PureWhite)
                            }
                            Text(
                                text = "${settings.restDurationSeconds}s",
                                style = MaterialTheme.typography.titleMedium,
                                color = ElectricLime
                            )
                            IconButton(
                                onClick = { onSetRestDuration(settings.restDurationSeconds + 15) },
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(CharcoalInset)
                                    .border(1.dp, HairlineBorder, RoundedCornerShape(10.dp))
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = "Increase rest time", tint = PureWhite)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Between-Set Plank",
                            style = MaterialTheme.typography.bodyLarge,
                            color = PureWhite
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            IconButton(
                                onClick = { onSetBetweenSetPlankSeconds(settings.betweenSetPlankSeconds - 5) },
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(CharcoalInset)
                                    .border(1.dp, HairlineBorder, RoundedCornerShape(10.dp))
                            ) {
                                Icon(Icons.Rounded.Remove, contentDescription = "Decrease between-set plank", tint = PureWhite)
                            }
                            Text(
                                text = "${settings.betweenSetPlankSeconds}s",
                                style = MaterialTheme.typography.titleMedium,
                                color = ChampagneGold
                            )
                            IconButton(
                                onClick = { onSetBetweenSetPlankSeconds(settings.betweenSetPlankSeconds + 5) },
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(CharcoalInset)
                                    .border(1.dp, HairlineBorder, RoundedCornerShape(10.dp))
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = "Increase between-set plank", tint = PureWhite)
                            }
                        }
                    }
                }
            }

            // 4. Backup & Restore
            item {
                PilotCard {
                    Text(
                        text = stringResource(R.string.settings_backup),
                        style = MaterialTheme.typography.titleMedium,
                        color = PureWhite
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Export all workout sessions, set weights, cardio logs, plank records, and exercise edits to a local JSON file.",
                        style = MaterialTheme.typography.bodySmall,
                        color = CoolLightGray
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        PilotOutlinedButton(
                            text = stringResource(R.string.history_export_json),
                            onClick = onExportJson,
                            icon = Icons.Outlined.Upload,
                            modifier = Modifier.weight(1f),
                            testTag = "settings_export_json_button"
                        )
                        PilotOutlinedButton(
                            text = stringResource(R.string.history_import_json),
                            onClick = onImportJson,
                            icon = Icons.Outlined.Download,
                            modifier = Modifier.weight(1f),
                            testTag = "settings_import_json_button"
                        )
                    }
                }
            }

            // 5. Manage Exercises & Explanations
            item {
                PilotCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { expandExercises = !expandExercises }
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.settings_edit_exercises),
                                style = MaterialTheme.typography.titleMedium,
                                color = PureWhite
                            )
                            Text(
                                text = "${uiState.exercises.size} exercises across 3 days",
                                style = MaterialTheme.typography.bodySmall,
                                color = CoolLightGray
                            )
                        }
                        MusclePill(
                            label = if (expandExercises) "Hide" else "Manage",
                            backgroundColor = SlateElevated,
                            textColor = ElectricLime
                        )
                    }

                    if (expandExercises) {
                        Spacer(modifier = Modifier.height(10.dp))
                        uiState.exercises.forEachIndexed { idx, ex ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { editingExercise = ex }
                                    .padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${ex.dayId.uppercase()} #${ex.order}  •  ${ex.name}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = PureWhite
                                    )
                                    Text(
                                        text = ex.targetMuscles,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MutedSlate
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Outlined.Edit,
                                    contentDescription = "Edit ${ex.name}",
                                    tint = ChampagneGold
                                )
                            }
                            if (idx < uiState.exercises.lastIndex) {
                                HorizontalDivider(color = HairlineBorder)
                            }
                        }
                    }
                }
            }

            item {
                SafetyFormFooter()
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    editingExercise?.let { ex ->
        EditExerciseDialog(
            exercise = ex,
            onDismiss = { editingExercise = null },
            onSave = { updated ->
                onUpdateExercise(updated)
                editingExercise = null
            }
        )
    }
}

@Composable
private fun SegmentedChoiceButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) ElectricLime else CharcoalInset)
            .border(1.dp, if (selected) ElectricLime else HairlineBorder, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) CharcoalBg else CoolLightGray
        )
    }
}

@Composable
private fun SettingToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = PureWhite,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = CharcoalBg,
                checkedTrackColor = ElectricLime,
                uncheckedThumbColor = CoolLightGray,
                uncheckedTrackColor = CharcoalInset,
                uncheckedBorderColor = HairlineBorder
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}
