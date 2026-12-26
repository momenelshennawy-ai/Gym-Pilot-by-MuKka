package com.example.ui.screens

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.GymPilotSeedData
import com.example.data.local.PlankEntryEntity
import com.example.data.local.SetLogEntity
import com.example.ui.CountdownTimerState
import com.example.ui.GymPilotUiState
import com.example.ui.components.KeepScreenOnWhileActive
import com.example.ui.components.MusclePill
import com.example.ui.components.PilotCard
import com.example.ui.components.PilotOutlinedButton
import com.example.ui.components.PilotPrimaryButton
import com.example.ui.components.SafetyFormFooter
import com.example.ui.components.UntouchedExerciseImage
import com.example.ui.components.stealthTextFieldColors
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.AlertCrimsonDim
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ChampagneGoldDim
import com.example.ui.theme.CharcoalBg
import com.example.ui.theme.CharcoalInset
import com.example.ui.theme.CoolLightGray
import com.example.ui.theme.ElectricLime
import com.example.ui.theme.ElectricLimeDim
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.SlateSurface

/**
 * End-of-Workout Finisher – Abs & Plank (Modification 9):
 * 1) Existing progressive Plank (Week 1 = 30s, +10s/week) — strictly independent from the 40s between-set plank timer.
 * 2) "Abdominal Exercise" (exact temporary label + uploaded Abdominal_Exercise_93e825a8.jpeg asset),
 *    default 3 sets, add/delete sets, independent editable weight & reps per set.
 * Users may skip the finisher; skipped items are recorded as Not Completed.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlankFinisherScreen(
    sessionId: String,
    uiState: GymPilotUiState,
    plankTimer: CountdownTimerState,
    onInitPlank: () -> Unit,
    onPrepareAbsSets: () -> Unit,
    onStartPlank: () -> Unit,
    onPausePlank: () -> Unit,
    onResumePlank: () -> Unit,
    onRestartPlank: () -> Unit,
    onSkipPlank: () -> Unit,
    onSaveAbsSet: (SetLogEntity) -> Unit,
    onAddAbsSet: () -> Unit,
    onRemoveAbsSet: (String) -> Unit,
    onFinishWorkout: (skipUnfinishedAsNotCompleted: Boolean) -> Unit,
    onOpenSettings: () -> Unit,
    onBack: () -> Unit
) {
    val week = uiState.settings.effectivePlankWeek()
    val targetSeconds = uiState.settings.effectivePlankTargetSeconds()
    val existingPlank = uiState.plankForSession(sessionId)
    val absExercise = uiState.finisherAbsExercise()
    val absSets = uiState.setLogsForSessionExercise(sessionId, GymPilotSeedData.ID_FINISHER_ABS)

    KeepScreenOnWhileActive(keepAwake = plankTimer.isRunning)

    LaunchedEffect(week, targetSeconds) {
        onInitPlank()
    }
    LaunchedEffect(sessionId) {
        onPrepareAbsSets()
    }

    Scaffold(
        containerColor = CharcoalBg,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = CharcoalBg,
                    titleContentColor = PureWhite,
                    navigationIconContentColor = PureWhite,
                    actionIconContentColor = ChampagneGold
                ),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                title = {
                    Text(
                        text = "Finisher: Abs & Plank",
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Outlined.Settings, contentDescription = "Adjust week in Settings")
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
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
                // Header card
                item {
                    PilotCard(
                        borderColorOverride = ChampagneGold.copy(alpha = 0.45f),
                        accentStripColor = ChampagneGold
                    ) {
                        MusclePill(
                            label = stringResource(R.string.plank_week_target, week, targetSeconds),
                            backgroundColor = ChampagneGoldDim,
                            textColor = ChampagneGold,
                            borderColor = ChampagneGold.copy(alpha = 0.5f)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Part 1: Weekly Progressive Plank (30s base + 10s/week)",
                            style = MaterialTheme.typography.titleMedium,
                            color = PureWhite
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Separate from the 40s between-set plank timer. Complete or skip below.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedSlate
                        )
                    }
                }

                // Part 1: Progressive Plank Timer
                item {
                    val plankDone = plankTimer.isCompleted || existingPlank?.status == PlankEntryEntity.STATUS_COMPLETED
                    val plankSkipped = existingPlank?.isSkipped == true && !plankDone

                    PilotCard(
                        accentStripColor = when {
                            plankDone -> ElectricLime
                            plankSkipped -> AlertCrimson
                            else -> ChampagneGold
                        }
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CountdownRingCanvas(
                                progress = if (plankDone) 1f else plankTimer.progressFraction,
                                activeColor = when {
                                    plankDone -> ElectricLime
                                    plankSkipped -> AlertCrimson
                                    else -> ChampagneGold
                                },
                                modifier = Modifier.size(200.dp)
                            )
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "${if (plankDone) 0 else plankTimer.remainingSeconds}s",
                                    style = MaterialTheme.typography.displayLarge,
                                    color = PureWhite,
                                    modifier = Modifier.testTag("plank_timer_digits")
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = when {
                                        plankDone -> "COMPLETED"
                                        plankSkipped -> "NOT COMPLETED (SKIPPED)"
                                        plankTimer.isRunning -> "HOLD STRONG"
                                        plankTimer.isPaused -> "PAUSED"
                                        else -> "WEEK $week  •  ${targetSeconds}s"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = when {
                                        plankDone -> ElectricLime
                                        plankSkipped -> AlertCrimson
                                        else -> ChampagneGold
                                    },
                                    textAlign = TextAlign.Center
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        if (plankDone) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = ElectricLime)
                                Spacer(modifier = Modifier.size(8.dp))
                                Text(
                                    text = "Plank logged (${targetSeconds}s)",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = ElectricLime
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                when {
                                    plankTimer.isRunning -> {
                                        PilotPrimaryButton(
                                            text = stringResource(R.string.rest_pause),
                                            onClick = onPausePlank,
                                            icon = Icons.Rounded.Pause,
                                            containerColor = PureWhite,
                                            contentColor = CharcoalBg,
                                            modifier = Modifier.weight(1f),
                                            testTag = "plank_pause_button"
                                        )
                                    }
                                    plankTimer.isPaused -> {
                                        PilotPrimaryButton(
                                            text = stringResource(R.string.rest_resume),
                                            onClick = onResumePlank,
                                            icon = Icons.Rounded.PlayArrow,
                                            containerColor = ElectricLime,
                                            contentColor = CharcoalBg,
                                            modifier = Modifier.weight(1f),
                                            testTag = "plank_resume_button"
                                        )
                                    }
                                    else -> {
                                        PilotPrimaryButton(
                                            text = "START PLANK",
                                            onClick = onStartPlank,
                                            icon = Icons.Rounded.PlayArrow,
                                            containerColor = ElectricLime,
                                            contentColor = CharcoalBg,
                                            modifier = Modifier.weight(1f),
                                            testTag = "plank_start_button"
                                        )
                                    }
                                }
                                PilotOutlinedButton(
                                    text = "SKIP",
                                    onClick = onSkipPlank,
                                    icon = Icons.Rounded.SkipNext,
                                    contentColor = CoolLightGray,
                                    testTag = "plank_skip_button"
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            PilotOutlinedButton(
                                text = stringResource(R.string.plank_cancel_restart),
                                onClick = onRestartPlank,
                                icon = Icons.Outlined.Refresh,
                                contentColor = CoolLightGray,
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "plank_restart_button"
                            )
                        }
                    }
                }

                // Part 2: Abdominal Exercise (exact temporary label + uploaded asset)
                item {
                    PilotCard(accentStripColor = ElectricLime) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "PART 2 • FINISHER",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ChampagneGold
                                )
                                Text(
                                    text = "Abdominal Exercise",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = PureWhite
                                )
                            }
                            PilotOutlinedButton(
                                text = "Add Set",
                                onClick = onAddAbsSet,
                                icon = Icons.Rounded.Add,
                                accentBorder = ElectricLime.copy(alpha = 0.45f),
                                contentColor = ElectricLime,
                                testTag = "finisher_abs_add_set"
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        UntouchedExerciseImage(
                            assetPath = absExercise?.imagePath ?: "gym_pilot_reference/updates/abdominal_exercise.jpeg",
                            contentDescription = "Abdominal Exercise",
                            maxHeight = 240.dp
                        )
                    }
                }

                items(absSets, key = { it.id }) { setLog ->
                    FinisherAbsSetRow(
                        setLog = setLog,
                        canDelete = absSets.size > 1,
                        onUpdate = onSaveAbsSet,
                        onDelete = { onRemoveAbsSet(setLog.id) }
                    )
                }

                // Complete Workout & Save OR Skip Remaining Finisher
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        PilotPrimaryButton(
                            text = "FINISH & SAVE WORKOUT",
                            onClick = { onFinishWorkout(false) },
                            icon = Icons.Rounded.CheckCircle,
                            containerColor = ElectricLime,
                            contentColor = CharcoalBg,
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "finisher_save_workout_button"
                        )
                        PilotOutlinedButton(
                            text = "SKIP FINISHER & FINISH WORKOUT",
                            onClick = { onFinishWorkout(true) },
                            icon = Icons.Rounded.SkipNext,
                            contentColor = CoolLightGray,
                            accentBorder = AlertCrimson.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "finisher_skip_all_button"
                        )
                    }
                }

                item {
                    SafetyFormFooter()
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
        }
    }
}

@Composable
private fun FinisherAbsSetRow(
    setLog: SetLogEntity,
    canDelete: Boolean,
    onUpdate: (SetLogEntity) -> Unit,
    onDelete: () -> Unit
) {
    var weightText by remember(setLog.id, setLog.weight) {
        mutableStateOf(
            if (setLog.weight == 0.0) ""
            else if (setLog.weight % 1.0 == 0.0) setLog.weight.toInt().toString()
            else setLog.weight.toString()
        )
    }
    var repsText by remember(setLog.id, setLog.reps) { mutableStateOf(setLog.reps.toString()) }

    PilotCard(
        backgroundColor = if (setLog.completed) SlateElevated else SlateSurface,
        borderColorOverride = when {
            setLog.completed -> ElectricLime.copy(alpha = 0.55f)
            setLog.isSkipped -> AlertCrimson.copy(alpha = 0.5f)
            else -> null
        },
        contentPadding = PaddingValues(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (setLog.completed) ElectricLime else CharcoalInset)
                    .border(1.dp, if (setLog.completed) ElectricLime else HairlineBorder, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "${setLog.setNumber}",
                    style = MaterialTheme.typography.titleMedium,
                    color = if (setLog.completed) CharcoalBg else PureWhite
                )
            }

            OutlinedTextField(
                value = repsText,
                onValueChange = { raw ->
                    val filtered = raw.filter { it.isDigit() }.take(3)
                    repsText = filtered
                    onUpdate(setLog.copy(reps = filtered.toIntOrNull() ?: 0))
                },
                label = { Text("Reps") },
                singleLine = true,
                colors = stealthTextFieldColors(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(0.85f)
            )

            OutlinedTextField(
                value = weightText,
                onValueChange = { raw ->
                    val filtered = raw.filter { it.isDigit() || it == '.' }.take(6)
                    weightText = filtered
                    onUpdate(setLog.copy(weight = filtered.toDoubleOrNull() ?: 0.0))
                },
                label = { Text("Weight") },
                singleLine = true,
                colors = stealthTextFieldColors(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f)
            )

            Box(
                modifier = Modifier
                    .height(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(CharcoalInset)
                    .border(1.dp, HairlineBorder, RoundedCornerShape(12.dp))
                    .clickable {
                        val nextUnit = if (setLog.unit == "kg") "lb" else "kg"
                        onUpdate(setLog.copy(unit = nextUnit))
                    }
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(setLog.unit, style = MaterialTheme.typography.labelLarge, color = ChampagneGold)
            }

            Checkbox(
                checked = setLog.completed,
                onCheckedChange = { checked ->
                    onUpdate(
                        setLog.copy(
                            completed = checked,
                            status = if (checked) SetLogEntity.STATUS_COMPLETED else SetLogEntity.STATUS_PENDING
                        )
                    )
                },
                colors = CheckboxDefaults.colors(
                    checkedColor = ElectricLime,
                    checkmarkColor = CharcoalBg,
                    uncheckedColor = CoolLightGray
                )
            )
        }
        if (canDelete || setLog.isSkipped) {
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (setLog.isSkipped) {
                    MusclePill("Not Completed", AlertCrimsonDim, textColor = AlertCrimson)
                } else {
                    Spacer(modifier = Modifier.size(1.dp))
                }
                if (canDelete) {
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = "Remove set",
                            tint = MutedSlate,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
