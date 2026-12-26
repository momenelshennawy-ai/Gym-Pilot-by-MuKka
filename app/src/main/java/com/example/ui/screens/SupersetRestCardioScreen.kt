package com.example.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.SetLogEntity
import com.example.ui.CountdownTimerState
import com.example.ui.GymPilotUiState
import com.example.ui.components.MusclePill
import com.example.ui.components.PilotCard
import com.example.ui.components.PilotOutlinedButton
import com.example.ui.components.PilotPrimaryButton
import com.example.ui.components.SafetyFormFooter
import com.example.ui.components.formatWeight
import com.example.ui.components.stealthTextFieldColors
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SupersetRestCardioScreen(
    sessionId: String,
    groupId: String,
    uiState: GymPilotUiState,
    restTimer: CountdownTimerState,
    onStartRest: () -> Unit,
    onPauseRest: () -> Unit,
    onResumeRest: () -> Unit,
    onResetRest: () -> Unit,
    onRecordCardioAndContinue: (type: String, durationSec: Int, speed: Double?, count: Int?, customText: String) -> Unit,
    onSaveSet: (SetLogEntity) -> Unit = {},
    onBack: () -> Unit
) {
    val group = uiState.groups.firstOrNull { it.id == groupId }
    val groupExercises = group?.exerciseIds()?.mapNotNull { uiState.exerciseById(it) }.orEmpty()

    LaunchedEffect(groupId) {
        if (!restTimer.isRunning && !restTimer.isPaused && !restTimer.isCompleted) {
            onStartRest()
        }
    }

    Scaffold(
        containerColor = CharcoalBg,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = CharcoalBg,
                    titleContentColor = PureWhite,
                    navigationIconContentColor = PureWhite
                ),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                title = {
                    Text(
                        text = group?.title ?: stringResource(R.string.rest_title),
                        style = MaterialTheme.typography.titleLarge
                    )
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
                if (restTimer.isCompleted || restTimer.showInAppAlert) {
                    item {
                        PilotCard(
                            backgroundColor = ElectricLimeDim,
                            borderColorOverride = ElectricLime.copy(alpha = 0.7f),
                            modifier = Modifier.testTag("rest_complete_alert_banner")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.NotificationsActive,
                                    contentDescription = null,
                                    tint = ElectricLime,
                                    modifier = Modifier.size(24.dp)
                                )
                                Text(
                                    text = stringResource(R.string.rest_done_alert),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = ElectricLime
                                )
                            }
                        }
                    }
                }

                // 1. Group Summary with Recorded Weights
                item {
                    PilotCard(accentStripColor = ElectricLime) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = ElectricLime)
                            Text(
                                text = stringResource(R.string.rest_recorded_weights),
                                style = MaterialTheme.typography.titleLarge,
                                color = PureWhite
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        if (groupExercises.isEmpty()) {
                            Text("Group completed!", style = MaterialTheme.typography.bodyMedium, color = CoolLightGray)
                        } else {
                            groupExercises.forEach { ex ->
                                val logs = uiState.setLogsForSessionExercise(sessionId, ex.id)
                                val completedLogs = logs.filter { it.completed }
                                val weightsSummary = completedLogs
                                    .map { formatWeight(it.weight, it.unit) }
                                    .distinct()
                                    .joinToString(", ")
                                    .ifEmpty { "Not logged" }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "0${ex.order}  ${ex.name}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = CoolLightGray,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "${completedLogs.size}×  $weightsSummary",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = PureWhite
                                    )
                                }
                            }
                        }
                    }
                }

                // 1b. Quick Edit Last Recorded Set during rest interval
                val lastRecordedPair = groupExercises.mapNotNull { ex ->
                    uiState.setLogsForSessionExercise(sessionId, ex.id)
                        .filter { it.completed }
                        .maxByOrNull { it.updatedAt }
                        ?.let { ex.name to it }
                }.maxByOrNull { it.second.updatedAt }
                if (lastRecordedPair != null) {
                    item {
                        QuickEditLastSetCard(
                            exerciseName = lastRecordedPair.first,
                            setLog = lastRecordedPair.second,
                            restSeconds = uiState.settings.restDurationSeconds,
                            onSaveSet = onSaveSet
                        )
                    }
                }

                // 2. Sleek WHOOP-Style Thin Circular 120-Second Rest Ring
                item {
                    PilotCard(accentStripColor = ElectricLime) {
                        Text(
                            text = "RECOVERY INTERVAL",
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricLime
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.rest_timer_label),
                            style = MaterialTheme.typography.titleLarge,
                            color = PureWhite
                        )
                        Spacer(modifier = Modifier.height(16.dp))

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(200.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CountdownRingCanvas(
                                progress = restTimer.progressFraction,
                                activeColor = ElectricLime,
                                modifier = Modifier.size(188.dp)
                            )
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                val min = restTimer.remainingSeconds / 60
                                val sec = restTimer.remainingSeconds % 60
                                Text(
                                    text = String.format("%02d:%02d", min, sec),
                                    style = MaterialTheme.typography.displayLarge,
                                    color = PureWhite,
                                    modifier = Modifier.testTag("rest_timer_digits")
                                )
                                Text(
                                    text = when {
                                        restTimer.isCompleted -> "COMPLETE"
                                        restTimer.isRunning -> "RESTING"
                                        restTimer.isPaused -> "PAUSED"
                                        else -> "READY"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (restTimer.isCompleted) ElectricLime else CoolLightGray
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            when {
                                restTimer.isRunning -> {
                                    PilotPrimaryButton(
                                        text = stringResource(R.string.rest_pause),
                                        onClick = onPauseRest,
                                        icon = Icons.Rounded.Pause,
                                        containerColor = PureWhite,
                                        contentColor = CharcoalBg,
                                        modifier = Modifier.weight(1f),
                                        testTag = "rest_pause_button"
                                    )
                                }
                                restTimer.isPaused -> {
                                    PilotPrimaryButton(
                                        text = stringResource(R.string.rest_resume),
                                        onClick = onResumeRest,
                                        icon = Icons.Rounded.PlayArrow,
                                        containerColor = ElectricLime,
                                        contentColor = CharcoalBg,
                                        modifier = Modifier.weight(1f),
                                        testTag = "rest_resume_button"
                                    )
                                }
                                else -> {
                                    PilotPrimaryButton(
                                        text = "START",
                                        onClick = onStartRest,
                                        icon = Icons.Rounded.PlayArrow,
                                        containerColor = ElectricLime,
                                        contentColor = CharcoalBg,
                                        modifier = Modifier.weight(1f),
                                        testTag = "rest_start_button"
                                    )
                                }
                            }

                            PilotOutlinedButton(
                                text = stringResource(R.string.rest_reset),
                                onClick = onResetRest,
                                icon = Icons.Outlined.Refresh,
                                testTag = "rest_reset_button"
                            )
                        }
                    }
                }

                // 3. Cardio Break Between Supersets
                item {
                    IntermediateCardioCard(
                        onRecordCardioAndContinue = onRecordCardioAndContinue,
                        primaryButtonText = stringResource(R.string.cardio_record_continue)
                    )
                }

                item {
                    SafetyFormFooter()
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
        }
    }
}

/**
 * Shared intermediate Cardio Exercise card reused across both the standalone Rest/Cardio screen
 * and the exact between-round Super Set sequence (Machine A -> Machine B -> 40s Plank -> Cardio -> 120s Rest).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IntermediateCardioCard(
    onRecordCardioAndContinue: (type: String, durationSec: Int, speed: Double?, count: Int?, customText: String) -> Unit,
    primaryButtonText: String = "RECORD CARDIO & CONTINUE",
    skipButtonText: String? = null,
    modifier: Modifier = Modifier
) {
    var selectedCardioType by remember { mutableStateOf("treadmill") }
    var treadmillMinutes by remember { mutableStateOf("3") }
    var treadmillSpeed by remember { mutableStateOf("7") }
    var altCount by remember { mutableStateOf("40") }
    var altDurationSec by remember { mutableStateOf("60") }
    var customActivityName by remember { mutableStateOf("Rowing machine — moderate") }

    PilotCard(
        modifier = modifier.testTag("intermediate_cardio_card"),
        accentStripColor = ChampagneGold,
        borderColorOverride = ChampagneGold.copy(alpha = 0.35f)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.DirectionsRun,
                contentDescription = null,
                tint = ChampagneGold
            )
            Text(
                text = stringResource(R.string.cardio_title),
                style = MaterialTheme.typography.titleLarge,
                color = PureWhite
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        MusclePill(
            label = "Default: ${stringResource(R.string.cardio_treadmill_default)}",
            backgroundColor = ChampagneGoldDim,
            textColor = ChampagneGold,
            borderColor = ChampagneGold.copy(alpha = 0.45f)
        )
        Spacer(modifier = Modifier.height(14.dp))

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CardioChip("Treadmill", selectedCardioType == "treadmill") {
                selectedCardioType = "treadmill"
            }
            CardioChip(
                stringResource(R.string.cardio_jumping_jacks),
                selectedCardioType == "jumping_jacks"
            ) { selectedCardioType = "jumping_jacks" }
            CardioChip(
                stringResource(R.string.cardio_high_knees),
                selectedCardioType == "high_knees"
            ) { selectedCardioType = "high_knees" }
            CardioChip(
                stringResource(R.string.cardio_custom),
                selectedCardioType == "custom"
            ) { selectedCardioType = "custom" }
        }

        Spacer(modifier = Modifier.height(12.dp))

        when (selectedCardioType) {
            "treadmill" -> {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = treadmillMinutes,
                        onValueChange = { treadmillMinutes = it.filter { c -> c.isDigit() }.take(2) },
                        label = { Text("Minutes") },
                        colors = stealthTextFieldColors(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = treadmillSpeed,
                        onValueChange = { treadmillSpeed = it.filter { c -> c.isDigit() || c == '.' }.take(4) },
                        label = { Text("Speed") },
                        colors = stealthTextFieldColors(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            "jumping_jacks", "high_knees" -> {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = altCount,
                        onValueChange = { altCount = it.filter { c -> c.isDigit() }.take(4) },
                        label = { Text("Reps / Count") },
                        colors = stealthTextFieldColors(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = altDurationSec,
                        onValueChange = { altDurationSec = it.filter { c -> c.isDigit() }.take(4) },
                        label = { Text("Seconds") },
                        colors = stealthTextFieldColors(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            "custom" -> {
                OutlinedTextField(
                    value = customActivityName,
                    onValueChange = { customActivityName = it },
                    label = { Text("Activity & intensity") },
                    colors = stealthTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = altDurationSec,
                    onValueChange = { altDurationSec = it.filter { c -> c.isDigit() }.take(4) },
                    label = { Text("Duration (seconds)") },
                    colors = stealthTextFieldColors(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        PilotPrimaryButton(
            text = primaryButtonText,
            onClick = {
                when (selectedCardioType) {
                    "treadmill" -> {
                        val mins = (treadmillMinutes.toIntOrNull() ?: 3).coerceAtLeast(1)
                        val spd = treadmillSpeed.toDoubleOrNull() ?: 7.0
                        onRecordCardioAndContinue("treadmill", mins * 60, spd, null, "Treadmill ${mins}m @ Speed $spd")
                    }
                    "jumping_jacks" -> {
                        val cnt = altCount.toIntOrNull() ?: 40
                        val sec = altDurationSec.toIntOrNull() ?: 60
                        onRecordCardioAndContinue("jumping_jacks", sec, null, cnt, "Jumping Jacks ($cnt reps)")
                    }
                    "high_knees" -> {
                        val cnt = altCount.toIntOrNull() ?: 40
                        val sec = altDurationSec.toIntOrNull() ?: 60
                        onRecordCardioAndContinue("high_knees", sec, null, cnt, "High Knees ($cnt reps)")
                    }
                    else -> {
                        val sec = altDurationSec.toIntOrNull() ?: 120
                        onRecordCardioAndContinue("custom", sec, null, null, customActivityName.trim().ifEmpty { "Custom cardio" })
                    }
                }
            },
            icon = Icons.Rounded.CheckCircle,
            modifier = Modifier.fillMaxWidth(),
            testTag = "cardio_record_continue_button"
        )

        Spacer(modifier = Modifier.height(8.dp))

        PilotOutlinedButton(
            text = skipButtonText ?: stringResource(R.string.cardio_skip),
            onClick = {
                onRecordCardioAndContinue("skipped", 0, null, null, "Skipped cardio")
            },
            icon = Icons.Rounded.SkipNext,
            contentColor = CoolLightGray,
            modifier = Modifier.fillMaxWidth(),
            testTag = "cardio_skip_button"
        )
    }
}

@Composable
private fun CardioChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) ElectricLime else CharcoalInset)
            .border(1.dp, if (selected) ElectricLime else HairlineBorder, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) CharcoalBg else CoolLightGray
        )
    }
}

/**
 * Thin, sleek WHOOP-inspired circular progress ring with soft luminous outer glow halo.
 */
@Composable
fun CountdownRingCanvas(
    progress: Float,
    activeColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val strokeWidth = 8.dp.toPx()
        val glowWidth = 18.dp.toPx()

        // Hairline dark slate track
        drawArc(
            color = HairlineBorder,
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
        )

        if (progress > 0f) {
            val sweep = 360f * progress.coerceIn(0f, 1f)
            // Soft outer glow halo
            drawArc(
                color = activeColor.copy(alpha = 0.22f),
                startAngle = -90f,
                sweepAngle = sweep,
                useCenter = false,
                style = Stroke(width = glowWidth, cap = StrokeCap.Round)
            )
            // Crisp luminous active arc
            drawArc(
                color = activeColor,
                startAngle = -90f,
                sweepAngle = sweep,
                useCenter = false,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
        }
    }
}
