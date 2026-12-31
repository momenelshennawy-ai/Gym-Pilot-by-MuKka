package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.ExerciseEntity
import com.example.data.local.SetLogEntity
import com.example.ui.CountdownTimerState
import com.example.ui.GymPilotUiState
import com.example.ui.components.BetweenSetPlankCard
import com.example.ui.components.MaleAnatomyDiagram
import com.example.ui.components.MusclePill
import com.example.ui.components.PilotCard
import com.example.ui.components.PilotOutlinedButton
import com.example.ui.components.PilotPrimaryButton
import com.example.ui.components.SafetyFormFooter
import com.example.ui.components.UntouchedExerciseImage
import com.example.ui.components.formatShortDate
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ExerciseDetailScreen(
    sessionId: String,
    exerciseId: String,
    uiState: GymPilotUiState,
    prefillDateMillis: Long?,
    betweenSetPlankTimer: CountdownTimerState,
    onPrepareSets: () -> Unit,
    onSaveSet: (SetLogEntity) -> Unit,
    onAddSet: () -> Unit,
    onRemoveSet: (String) -> Unit,
    onStartBetweenSetPlank: (afterSetNumber: Int, durationSeconds: Int) -> Unit,
    onSkipBetweenSetPlank: (afterSetNumber: Int, durationSeconds: Int) -> Unit,
    onResetBetweenSetPlank: () -> Unit,
    onAdjustBetweenSetPlankSeconds: (Int) -> Unit,
    onRecordCardio: (afterSetNumber: Int, type: String, durationSec: Int, speed: Double?, count: Int?, customText: String) -> Unit = { _, _, _, _, _, _ -> },
    onUpdateExercise: (ExerciseEntity) -> Unit,
    onCompleteAndAdvance: () -> Unit,
    onBack: () -> Unit
) {
    val exercise = uiState.exerciseById(exerciseId)
    val sets = uiState.setLogsForSessionExercise(sessionId, exerciseId)
    var showEditDialog by remember { mutableStateOf(false) }
    var activeBetweenPlankAfterSet by remember { mutableIntStateOf(0) }
    var showBetweenSetCardio by remember { mutableStateOf(false) }

    LaunchedEffect(sessionId, exerciseId) {
        onPrepareSets()
        onResetBetweenSetPlank()
        activeBetweenPlankAfterSet = 0
        showBetweenSetCardio = false
    }

    if (exercise == null) {
        Box(
            modifier = Modifier.fillMaxSize().background(CharcoalBg),
            contentAlignment = Alignment.Center
        ) {
            Text("Exercise not found", color = PureWhite)
        }
        return
    }

    val muscleKeys = exercise.muscleKeys.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
    val isMinimalLabel = exercise.minimalLabelMode

    Scaffold(
        containerColor = CharcoalBg,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = CharcoalBg,
                    titleContentColor = PureWhite,
                    navigationIconContentColor = PureWhite,
                    actionIconContentColor = PureWhite
                ),
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("exercise_detail_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                title = {
                    Text(
                        text = "0${exercise.order}  ${exercise.name}",
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1
                    )
                },
                actions = {
                    IconButton(
                        onClick = { showEditDialog = true },
                        modifier = Modifier.testTag("exercise_edit_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = stringResource(R.string.exercise_edit_info),
                            tint = ChampagneGold
                        )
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
                // 1. Exercise Reference Image — preserves uploaded file cleanly
                item {
                    UntouchedExerciseImage(
                        assetPath = exercise.imagePath,
                        contentDescription = exercise.name,
                        maxHeight = 320.dp,
                        dramaticMoodDefault = !isMinimalLabel,
                        allowMoodToggle = true
                    )
                }

                // 2. For Wrist & Forearm Exercise (minimalLabelMode = true):
                //    Display ONLY the exercise name beside/below the image — NO anatomical labels or extra text.
                if (isMinimalLabel) {
                    item {
                        PilotCard(accentStripColor = ElectricLime) {
                            Text(
                                text = exercise.name,
                                style = MaterialTheme.typography.headlineMedium,
                                color = PureWhite
                            )
                        }
                    }
                } else {
                    item {
                        PilotCard(accentStripColor = ElectricLime) {
                            Text(
                                text = stringResource(R.string.exercise_target_muscles).uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = ChampagneGold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = exercise.name,
                                style = MaterialTheme.typography.headlineMedium,
                                color = PureWhite
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                exercise.targetMuscles
                                    .split(",")
                                    .map { it.trim() }
                                    .filter { it.isNotEmpty() }
                                    .forEachIndexed { idx, muscleName ->
                                        val isPrimary = idx == 0
                                        MusclePill(
                                            label = muscleName,
                                            backgroundColor = if (isPrimary) ElectricLimeDim else ChampagneGoldDim,
                                            textColor = if (isPrimary) ElectricLime else ChampagneGold,
                                            borderColor = if (isPrimary) ElectricLime.copy(alpha = 0.45f) else ChampagneGold.copy(alpha = 0.4f)
                                        )
                                    }
                            }
                        }
                    }

                    // 3. Studio-Grade Masculine Anatomy Map (omitted for minimalLabelMode Wrist & Forearm)
                    item {
                        MaleAnatomyDiagram(
                            activeMuscleKeys = muscleKeys,
                            compact = false,
                            showFrontBackToggle = true
                        )
                    }

                    // 4. Editable Form & Notes Card
                    item {
                        PilotCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.exercise_explanation),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = PureWhite
                                )
                                TextButton(onClick = { showEditDialog = true }) {
                                    Text(stringResource(R.string.exercise_edit_info), color = ElectricLime)
                                }
                            }
                            Text(
                                text = exercise.explanation,
                                style = MaterialTheme.typography.bodyMedium,
                                color = CoolLightGray
                            )
                        }
                    }
                }

                // 5. Dedicated Between-Set Interval (Manual Plank + Cardio Break between individual sets)
                item {
                    val effectiveAfterSet = if (activeBetweenPlankAfterSet > 0) {
                        activeBetweenPlankAfterSet
                    } else {
                        (sets.count { it.completed }).coerceAtLeast(1)
                    }
                    val contextLabel = if (activeBetweenPlankAfterSet > 0) {
                        "After Set $activeBetweenPlankAfterSet • Before Set ${activeBetweenPlankAfterSet + 1}"
                    } else {
                        "Between Sets • ${exercise.name}"
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        BetweenSetPlankCard(
                            timer = betweenSetPlankTimer,
                            defaultSeconds = uiState.settings.betweenSetPlankSeconds,
                            contextLabel = contextLabel,
                            headerLabel = "BETWEEN-SET PLANK",
                            completedHeadline = "Plank Complete! Optional Cardio Below",
                            continueLabel = "CONTINUE TO CARDIO",
                            onAdjustDuration = onAdjustBetweenSetPlankSeconds,
                            onStart = {
                                onStartBetweenSetPlank(effectiveAfterSet, uiState.settings.betweenSetPlankSeconds)
                            },
                            onSkip = {
                                onSkipBetweenSetPlank(effectiveAfterSet, uiState.settings.betweenSetPlankSeconds)
                                showBetweenSetCardio = true
                            },
                            onDismiss = {
                                onResetBetweenSetPlank()
                                showBetweenSetCardio = true
                            }
                        )

                        if (showBetweenSetCardio) {
                            IntermediateCardioCard(
                                onRecordCardioAndContinue = { type, durationSec, speed, count, customText ->
                                    onRecordCardio(effectiveAfterSet, type, durationSec, speed, count, customText)
                                    showBetweenSetCardio = false
                                    activeBetweenPlankAfterSet = 0
                                },
                                primaryButtonText = "LOG CARDIO & NEXT SET",
                                skipButtonText = "SKIP CARDIO & NEXT SET"
                            )
                        } else {
                            PilotOutlinedButton(
                                text = "Add Cardio Break (After Set $effectiveAfterSet)",
                                onClick = { showBetweenSetCardio = true },
                                accentBorder = ChampagneGold.copy(alpha = 0.5f),
                                contentColor = ChampagneGold,
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "exercise_toggle_cardio_button"
                            )
                        }
                    }
                }

                // 6. Sets Header + Prefill Badge
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.exercise_sets_header,
                                    sets.size.coerceAtLeast(exercise.defaultSets),
                                    exercise.defaultReps
                                ),
                                style = MaterialTheme.typography.titleLarge,
                                color = PureWhite
                            )
                            PilotOutlinedButton(
                                text = stringResource(R.string.exercise_add_set),
                                onClick = onAddSet,
                                icon = Icons.Rounded.Add,
                                accentBorder = ElectricLime.copy(alpha = 0.45f),
                                contentColor = ElectricLime,
                                testTag = "exercise_add_set_button"
                            )
                        }
                        if (prefillDateMillis != null) {
                            MusclePill(
                                label = stringResource(
                                    R.string.exercise_prefill_hint,
                                    formatShortDate(prefillDateMillis)
                                ),
                                backgroundColor = ChampagneGoldDim,
                                textColor = ChampagneGold,
                                borderColor = ChampagneGold.copy(alpha = 0.4f)
                            )
                        }
                    }
                }

                // 7. Immediate-Save Set Rows (copies previous set's values as editable defaults)
                items(sets, key = { it.id }) { setLog ->
                    SetLogRowCard(
                        setLog = setLog,
                        canDelete = sets.size > 1,
                        defaultRestSeconds = uiState.settings.restDurationSeconds,
                        onUpdate = { updated ->
                            onSaveSet(updated)
                            if (updated.completed && !setLog.completed && setLog.setNumber < sets.size) {
                                // Enter idle/ready between-set break — NEVER auto-start the Plank timer
                                onResetBetweenSetPlank()
                                activeBetweenPlankAfterSet = updated.setNumber
                                showBetweenSetCardio = false
                            }
                        },
                        onDelete = { onRemoveSet(setLog.id) }
                    )
                }

                // 8. Complete Exercise / Next Exercise Actions (always enabled manually)
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        PilotPrimaryButton(
                            text = stringResource(R.string.exercise_complete_btn),
                            onClick = onCompleteAndAdvance,
                            icon = Icons.Rounded.CheckCircle,
                            containerColor = ElectricLime,
                            contentColor = CharcoalBg,
                            modifier = Modifier.weight(1f),
                            testTag = "exercise_complete_button"
                        )
                        PilotOutlinedButton(
                            text = stringResource(R.string.exercise_next_btn),
                            onClick = onCompleteAndAdvance,
                            icon = Icons.AutoMirrored.Rounded.ArrowForward,
                            accentBorder = ChampagneGold.copy(alpha = 0.6f),
                            contentColor = ChampagneGold,
                            modifier = Modifier.weight(1f),
                            testTag = "exercise_next_button"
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

    if (showEditDialog) {
        EditExerciseDialog(
            exercise = exercise,
            onDismiss = { showEditDialog = false },
            onSave = { updated ->
                onUpdateExercise(updated)
                showEditDialog = false
            }
        )
    }
}

@Composable
private fun SetLogRowCard(
    setLog: SetLogEntity,
    canDelete: Boolean,
    defaultRestSeconds: Int,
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
    var noteText by remember(setLog.id, setLog.note) { mutableStateOf(setLog.note) }
    var showNote by remember(setLog.id) { mutableStateOf(setLog.note.isNotBlank()) }

    PilotCard(
        backgroundColor = if (setLog.completed) SlateElevated else SlateSurface,
        borderColorOverride = when {
            setLog.completed -> ElectricLime.copy(alpha = 0.55f)
            setLog.isSkipped -> AlertCrimson.copy(alpha = 0.55f)
            else -> null
        },
        contentPadding = PaddingValues(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (setLog.completed) ElectricLime else CharcoalInset)
                        .border(
                            1.dp,
                            if (setLog.completed) ElectricLime else HairlineBorder,
                            RoundedCornerShape(12.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "${setLog.setNumber}",
                        style = MaterialTheme.typography.titleMedium,
                        color = if (setLog.completed) CharcoalBg else PureWhite
                    )
                }
                val labelBadge = setLog.effectiveSetLabel
                if (labelBadge.isNotBlank()) {
                    val isOpen = labelBadge.equals("OPEN", ignoreCase = true)
                    MusclePill(
                        label = labelBadge,
                        backgroundColor = if (isOpen) ElectricLimeDim else ChampagneGoldDim,
                        textColor = if (isOpen) ElectricLime else ChampagneGold,
                        borderColor = if (isOpen) ElectricLime.copy(alpha = 0.55f) else ChampagneGold.copy(alpha = 0.55f),
                        modifier = Modifier.testTag("set_label_${setLog.setNumber}")
                    )
                }
            }

            OutlinedTextField(
                value = repsText,
                onValueChange = { raw ->
                    val filtered = raw.filter { it.isDigit() }.take(3)
                    repsText = filtered
                    val parsed = filtered.toIntOrNull() ?: 0
                    onUpdate(setLog.copy(reps = parsed))
                },
                label = { Text(stringResource(R.string.exercise_reps_label)) },
                singleLine = true,
                colors = stealthTextFieldColors(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier
                    .weight(0.85f)
                    .testTag("set_reps_${setLog.setNumber}")
            )

            OutlinedTextField(
                value = weightText,
                onValueChange = { raw ->
                    val filtered = raw.filter { it.isDigit() || it == '.' }.take(6)
                    weightText = filtered
                    val parsed = filtered.toDoubleOrNull() ?: 0.0
                    onUpdate(setLog.copy(weight = parsed))
                },
                label = { Text(stringResource(R.string.exercise_weight_label)) },
                singleLine = true,
                colors = stealthTextFieldColors(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier
                    .weight(1f)
                    .testTag("set_weight_${setLog.setNumber}")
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
                    .padding(horizontal = 10.dp)
                    .testTag("set_unit_${setLog.setNumber}"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = setLog.unit,
                    style = MaterialTheme.typography.labelLarge,
                    color = ChampagneGold
                )
            }

            Checkbox(
                checked = setLog.completed,
                onCheckedChange = { checked ->
                    onUpdate(
                        setLog.copy(
                            completed = checked,
                            status = if (checked) SetLogEntity.STATUS_COMPLETED else SetLogEntity.STATUS_PENDING,
                            restDurationSeconds = if (checked) (setLog.restDurationSeconds ?: defaultRestSeconds) else setLog.restDurationSeconds
                        )
                    )
                },
                colors = CheckboxDefaults.colors(
                    checkedColor = ElectricLime,
                    checkmarkColor = CharcoalBg,
                    uncheckedColor = CoolLightGray
                ),
                modifier = Modifier.testTag("set_check_${setLog.setNumber}")
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val typeBg = when (setLog.setType) {
                    SetLogEntity.TYPE_WARMUP -> ChampagneGoldDim
                    SetLogEntity.TYPE_DROP -> AlertCrimsonDim
                    SetLogEntity.TYPE_FAILURE -> AlertCrimsonDim
                    else -> ElectricLimeDim
                }
                val typeFg = when (setLog.setType) {
                    SetLogEntity.TYPE_WARMUP -> ChampagneGold
                    SetLogEntity.TYPE_DROP -> AlertCrimson
                    SetLogEntity.TYPE_FAILURE -> AlertCrimson
                    else -> ElectricLime
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(typeBg)
                        .border(1.dp, typeFg.copy(alpha = 0.45f), RoundedCornerShape(50))
                        .clickable { onUpdate(setLog.copy(setType = setLog.nextSetType())) }
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .testTag("set_type_${setLog.setNumber}")
                ) {
                    Text(
                        text = setLog.setTypeShortLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = typeFg
                    )
                }

                if (setLog.completed && setLog.weight > 0.0) {
                    val volVal = setLog.volume
                    val volStr = if (volVal % 1.0 == 0.0) "${volVal.toInt()}" else String.format(java.util.Locale.US, "%.1f", volVal)
                    Text(
                        text = "Vol $volStr ${setLog.unit}",
                        style = MaterialTheme.typography.labelSmall,
                        color = CoolLightGray
                    )
                }

                setLog.restDurationSeconds?.let { restSec ->
                    if (setLog.completed) {
                        Text(
                            text = "• ${restSec}s",
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedSlate
                        )
                    }
                }

                Text(
                    text = if (showNote) "Hide note" else "+ Note",
                    style = MaterialTheme.typography.labelMedium,
                    color = MutedSlate,
                    modifier = Modifier
                        .clickable { showNote = !showNote }
                        .padding(vertical = 4.dp)
                )
                if (setLog.isSkipped) {
                    MusclePill("Skipped", AlertCrimsonDim, textColor = AlertCrimson)
                }
            }
            if (canDelete) {
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("set_delete_${setLog.setNumber}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "Remove set",
                        tint = MutedSlate,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        if (showNote) {
            Spacer(modifier = Modifier.height(4.dp))
            OutlinedTextField(
                value = noteText,
                onValueChange = {
                    noteText = it
                    onUpdate(setLog.copy(note = it))
                },
                placeholder = { Text(stringResource(R.string.exercise_note_hint)) },
                singleLine = true,
                colors = stealthTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
fun EditExerciseDialog(
    exercise: ExerciseEntity,
    onDismiss: () -> Unit,
    onSave: (ExerciseEntity) -> Unit
) {
    var name by remember { mutableStateOf(exercise.name) }
    var targetMuscles by remember { mutableStateOf(exercise.targetMuscles) }
    var explanation by remember { mutableStateOf(exercise.explanation) }
    var defaultSets by remember { mutableStateOf(exercise.defaultSets.toString()) }
    var defaultReps by remember { mutableStateOf(exercise.defaultReps.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SlateSurface,
        titleContentColor = PureWhite,
        textContentColor = CoolLightGray,
        title = {
            Text(
                text = stringResource(R.string.exercise_edit_info),
                style = MaterialTheme.typography.titleLarge,
                color = PureWhite
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Exercise Name") },
                    singleLine = true,
                    colors = stealthTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = targetMuscles,
                    onValueChange = { targetMuscles = it },
                    label = { Text(stringResource(R.string.exercise_target_muscles)) },
                    colors = stealthTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = defaultSets,
                        onValueChange = { defaultSets = it.filter { ch -> ch.isDigit() }.take(2) },
                        label = { Text("Default Sets") },
                        colors = stealthTextFieldColors(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = defaultReps,
                        onValueChange = { defaultReps = it.filter { ch -> ch.isDigit() }.take(3) },
                        label = { Text("Default Reps") },
                        colors = stealthTextFieldColors(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = explanation,
                    onValueChange = { explanation = it },
                    label = { Text(stringResource(R.string.exercise_explanation)) },
                    colors = stealthTextFieldColors(),
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            PilotPrimaryButton(
                text = stringResource(R.string.action_save),
                onClick = {
                    val setsVal = (defaultSets.toIntOrNull() ?: exercise.defaultSets).coerceIn(1, 12)
                    val repsVal = (defaultReps.toIntOrNull() ?: exercise.defaultReps).coerceIn(1, 100)
                    val inferredKeys = inferMuscleKeysFromText(targetMuscles, exercise.muscleKeys)
                    onSave(
                        exercise.copy(
                            name = name.trim().ifEmpty { exercise.name },
                            targetMuscles = targetMuscles.trim().ifEmpty { exercise.targetMuscles },
                            muscleKeys = inferredKeys,
                            explanation = explanation.trim(),
                            defaultSets = setsVal,
                            defaultReps = repsVal
                        )
                    )
                }
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel), color = CoolLightGray)
            }
        }
    )
}

private fun inferMuscleKeysFromText(targetText: String, fallback: String): String {
    val lower = targetText.lowercase()
    val keys = mutableSetOf<String>()
    if ("chest" in lower || "pec" in lower) keys += "chest"
    if ("lat" in lower || "back" in lower) keys += "lats"
    if ("rear delt" in lower) keys += "rear_delts"
    if ("lateral delt" in lower || "side delt" in lower) keys += "side_delts"
    if ("anterior delt" in lower || "front delt" in lower || "delt" in lower || "shoulder" in lower) keys += "front_delts"
    if ("bicep" in lower) keys += "biceps"
    if ("tricep" in lower) keys += "triceps"
    if ("forearm" in lower || "wrist" in lower) keys += "forearms"
    if ("quad" in lower) keys += "quads"
    if ("hamstring" in lower) keys += "hamstrings"
    if ("glute" in lower) keys += "glutes"
    if ("hip" in lower || "abductor" in lower || "adductor" in lower) keys += "hips"
    if ("calf" in lower || "calves" in lower) keys += "calves"
    if ("abs" in lower || "core" in lower) keys += "abs"
    return if (keys.isEmpty()) fallback else keys.joinToString(",")
}
