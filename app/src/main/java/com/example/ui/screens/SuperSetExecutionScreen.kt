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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.NotificationsActive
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.SetLogEntity
import com.example.ui.CountdownTimerState
import com.example.ui.GymPilotUiState
import com.example.ui.components.BetweenSetPlankCard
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
 * Super Set execution sequence (Final Revision):
 *   Machine A -> Machine B -> Plank (40s, independent w/ wake lock & Skip) -> Cardio Exercise -> Rest (120s) -> Next Round.
 * - Zero rest between Machine A and Machine B inside the same round.
 * - Default 3 rounds; Add Round / Delete Last Round update both machines symmetrically.
 * - Manual Next button is ALWAYS enabled even if a set is incomplete (incomplete sets marked Skipped and revisitable).
 * - Plank (40s) is strictly separate from the end-of-workout progressive Plank (30s Week 1 + 10s/week).
 * - Rest (120s) automatically advances to the next Super Set round upon completion (or Skip).
 */
enum class SupersetStep(val shortLabel: String) {
    MACHINE_A("A"),
    MACHINE_B("B"),
    PLANK_40S("Plank"),
    CARDIO("Cardio"),
    REST_120S("Rest");

    companion object {
        val exactBetweenRoundOrder: List<SupersetStep> = listOf(
            MACHINE_A,
            MACHINE_B,
            PLANK_40S,
            CARDIO,
            REST_120S
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SuperSetExecutionScreen(
    sessionId: String,
    groupId: String,
    initialSlot: Int = 0,
    uiState: GymPilotUiState,
    restTimer: CountdownTimerState,
    betweenSetPlankTimer: CountdownTimerState,
    hasMoreGroupsAfterThis: Boolean,
    onPrepareRounds: () -> Unit,
    onAddRound: () -> Unit,
    onRemoveLastRound: () -> Unit,
    onSaveSet: (SetLogEntity) -> Unit,
    onMarkSetSkipped: (SetLogEntity) -> Unit,
    onStartBetweenSetPlank: (exerciseId: String, afterSetNumber: Int, durationSeconds: Int) -> Unit,
    onSkipBetweenSetPlank: (exerciseId: String, afterSetNumber: Int, durationSeconds: Int) -> Unit,
    onResetBetweenSetPlank: () -> Unit,
    onAdjustBetweenSetPlankSeconds: (Int) -> Unit,
    onRecordCardio: (type: String, durationSec: Int, speed: Double?, count: Int?, customText: String) -> Unit,
    onStartRest120: () -> Unit,
    onPauseRest: () -> Unit,
    onResumeRest: () -> Unit,
    onStopSkipRest: () -> Unit,
    onCompleteGroup: () -> Unit,
    onBack: () -> Unit
) {
    val group = uiState.groups.firstOrNull { it.id == groupId }
    val pairExercises = group?.exerciseIds()?.mapNotNull { uiState.exerciseById(it) }.orEmpty()

    LaunchedEffect(sessionId, groupId) {
        onPrepareRounds()
    }

    if (group == null || pairExercises.size < 2) {
        Box(
            modifier = Modifier.fillMaxSize().background(CharcoalBg),
            contentAlignment = Alignment.Center
        ) {
            Text("Superset not found", color = PureWhite)
        }
        return
    }

    val exA = pairExercises[0]
    val exB = pairExercises[1]
    val setsA = uiState.setLogsForSessionExercise(sessionId, exA.id)
    val setsB = uiState.setLogsForSessionExercise(sessionId, exB.id)
    val roundCount = maxOf(setsA.size, setsB.size).coerceAtLeast(1)

    var currentRoundIdx by remember(groupId) { mutableIntStateOf(0) } // 0-indexed
    var step by remember(groupId, initialSlot) {
        mutableStateOf(if (initialSlot == 1) SupersetStep.MACHINE_B else SupersetStep.MACHINE_A)
    }
    var plankActiveForStep by remember(groupId) { mutableStateOf(false) }
    var restActiveForStep by remember(groupId) { mutableStateOf(false) }

    // Clamp index if rounds were deleted
    if (currentRoundIdx >= roundCount) {
        currentRoundIdx = (roundCount - 1).coerceAtLeast(0)
    }

    val isLastRound = currentRoundIdx >= roundCount - 1
    val activeSlot = if (step == SupersetStep.MACHINE_B) 1 else 0
    val activeExercise = if (activeSlot == 0) exA else exB
    val activeSets = if (activeSlot == 0) setsA else setsB
    val activeSet = activeSets.getOrNull(currentRoundIdx)

    // Auto-start the independent 40s between-round Plank as soon as PLANK_40S begins
    LaunchedEffect(step, currentRoundIdx) {
        if (step == SupersetStep.PLANK_40S) {
            plankActiveForStep = true
            onStartBetweenSetPlank(exB.id, currentRoundIdx + 1, uiState.settings.betweenSetPlankSeconds)
        } else {
            plankActiveForStep = false
        }
    }

    // Automatically move Plank -> Cardio once the 40s timer finishes
    LaunchedEffect(step, plankActiveForStep, betweenSetPlankTimer.isCompleted) {
        if (step == SupersetStep.PLANK_40S && plankActiveForStep && betweenSetPlankTimer.isCompleted) {
            plankActiveForStep = false
            onResetBetweenSetPlank()
            step = SupersetStep.CARDIO
        }
    }

    // Automatically advance Rest (120s) -> Next Super Set round (or group complete) upon completion
    LaunchedEffect(step, restActiveForStep, restTimer.isCompleted) {
        if (step == SupersetStep.REST_120S && restActiveForStep && restTimer.isCompleted) {
            restActiveForStep = false
            onStopSkipRest()
            if (!isLastRound) {
                currentRoundIdx += 1
                step = SupersetStep.MACHINE_A
            } else {
                onCompleteGroup()
            }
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
                    IconButton(
                        onClick = {
                            if (step == SupersetStep.PLANK_40S) onResetBetweenSetPlank()
                            onBack()
                        },
                        modifier = Modifier.testTag("superset_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                title = {
                    Column {
                        Text(
                            text = "${group.title.uppercase()}  •  ROUND ${currentRoundIdx + 1} / $roundCount",
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricLime
                        )
                        Text(
                            text = "${exA.name} & ${exB.name}",
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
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
                // 1. Both Machines Displayed Side-by-Side with Active Highlight
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SupersetMachinePreviewCard(
                            label = "MACHINE A",
                            exerciseName = exA.name,
                            assetPath = exA.imagePath,
                            isActive = step == SupersetStep.MACHINE_A,
                            setSummary = setsA.getOrNull(currentRoundIdx)?.let { s ->
                                when {
                                    s.completed -> "S${s.setNumber} Done"
                                    s.isSkipped -> "S${s.setNumber} Skipped"
                                    else -> "Set ${s.setNumber}"
                                }
                            } ?: "Set ${currentRoundIdx + 1}",
                            onClick = {
                                if (step == SupersetStep.PLANK_40S) onResetBetweenSetPlank()
                                if (step == SupersetStep.REST_120S) onStopSkipRest()
                                restActiveForStep = false
                                step = SupersetStep.MACHINE_A
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("superset_card_a")
                        )
                        SupersetMachinePreviewCard(
                            label = "MACHINE B",
                            exerciseName = exB.name,
                            assetPath = exB.imagePath,
                            isActive = step == SupersetStep.MACHINE_B,
                            setSummary = setsB.getOrNull(currentRoundIdx)?.let { s ->
                                when {
                                    s.completed -> "S${s.setNumber} Done"
                                    s.isSkipped -> "S${s.setNumber} Skipped"
                                    else -> "Set ${s.setNumber}"
                                }
                            } ?: "Set ${currentRoundIdx + 1}",
                            onClick = {
                                if (step == SupersetStep.PLANK_40S) onResetBetweenSetPlank()
                                if (step == SupersetStep.REST_120S) onStopSkipRest()
                                restActiveForStep = false
                                step = SupersetStep.MACHINE_B
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("superset_card_b")
                        )
                    }
                }

                // Exact Sequence Indicator: A -> B -> Plank (40s) -> Cardio -> Rest (120s)
                item {
                    SupersetSequenceIndicator(
                        currentStep = step,
                        plankSeconds = uiState.settings.betweenSetPlankSeconds,
                        restSeconds = uiState.settings.restDurationSeconds
                    )
                }

                // 2. Round Switcher Chips + Add / Delete Last Round Controls
                item {
                    PilotCard(contentPadding = PaddingValues(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "ROUNDS ($roundCount)",
                                style = MaterialTheme.typography.labelMedium,
                                color = ChampagneGold
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                PilotOutlinedButton(
                                    text = "Add Round",
                                    onClick = onAddRound,
                                    icon = Icons.Rounded.Add,
                                    accentBorder = ElectricLime.copy(alpha = 0.45f),
                                    contentColor = ElectricLime,
                                    testTag = "superset_add_round_button"
                                )
                                if (roundCount > 1) {
                                    IconButton(
                                        onClick = onRemoveLastRound,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(CharcoalInset)
                                            .border(1.dp, HairlineBorder, RoundedCornerShape(12.dp))
                                            .testTag("superset_delete_round_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.DeleteOutline,
                                            contentDescription = "Delete last round",
                                            tint = AlertCrimson
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            for (r in 0 until roundCount) {
                                val aSet = setsA.getOrNull(r)
                                val bSet = setsB.getOrNull(r)
                                val bothDone = (aSet?.completed == true) && (bSet?.completed == true)
                                val anySkipped = (aSet?.isSkipped == true) || (bSet?.isSkipped == true)
                                val selected = r == currentRoundIdx && (step == SupersetStep.MACHINE_A || step == SupersetStep.MACHINE_B)

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            when {
                                                selected -> ElectricLime
                                                bothDone -> ElectricLimeDim
                                                anySkipped -> AlertCrimsonDim
                                                else -> CharcoalInset
                                            }
                                        )
                                        .border(
                                            1.dp,
                                            when {
                                                selected -> ElectricLime
                                                bothDone -> ElectricLime.copy(alpha = 0.5f)
                                                anySkipped -> AlertCrimson.copy(alpha = 0.5f)
                                                else -> HairlineBorder
                                            },
                                            RoundedCornerShape(12.dp)
                                        )
                                        .clickable {
                                            if (step == SupersetStep.PLANK_40S) onResetBetweenSetPlank()
                                            if (step == SupersetStep.REST_120S) onStopSkipRest()
                                            restActiveForStep = false
                                            currentRoundIdx = r
                                            step = SupersetStep.MACHINE_A
                                        }
                                        .testTag("superset_round_chip_${r + 1}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "R${r + 1}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = when {
                                            selected -> CharcoalBg
                                            bothDone -> ElectricLime
                                            anySkipped -> AlertCrimson
                                            else -> PureWhite
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // 3. Exact Between-Round Sequence:
                //    MACHINE_A -> MACHINE_B -> PLANK_40S -> CARDIO -> REST_120S -> Next Round
                when (step) {
                    SupersetStep.PLANK_40S -> {
                        item {
                            BetweenSetPlankCard(
                                timer = betweenSetPlankTimer,
                                defaultSeconds = uiState.settings.betweenSetPlankSeconds,
                                contextLabel = "Round ${currentRoundIdx + 1} • Before Cardio",
                                headerLabel = "BETWEEN-ROUND PLANK",
                                completedHeadline = "Plank Complete! Moving to Cardio...",
                                continueLabel = "CONTINUE TO CARDIO",
                                onAdjustDuration = onAdjustBetweenSetPlankSeconds,
                                onStart = {
                                    plankActiveForStep = true
                                    onStartBetweenSetPlank(
                                        exB.id,
                                        currentRoundIdx + 1,
                                        uiState.settings.betweenSetPlankSeconds
                                    )
                                },
                                onSkip = {
                                    plankActiveForStep = false
                                    onSkipBetweenSetPlank(
                                        exB.id,
                                        currentRoundIdx + 1,
                                        uiState.settings.betweenSetPlankSeconds
                                    )
                                    step = SupersetStep.CARDIO
                                },
                                onDismiss = {
                                    plankActiveForStep = false
                                    onResetBetweenSetPlank()
                                    step = SupersetStep.CARDIO
                                }
                            )
                        }
                    }

                    SupersetStep.CARDIO -> {
                        item {
                            val proceedAfterCardio = {
                                if (!isLastRound || hasMoreGroupsAfterThis) {
                                    restActiveForStep = true
                                    step = SupersetStep.REST_120S
                                    onStartRest120()
                                } else {
                                    onCompleteGroup()
                                }
                            }
                            IntermediateCardioCard(
                                onRecordCardioAndContinue = { type, durationSec, speed, count, customText ->
                                    onRecordCardio(type, durationSec, speed, count, customText)
                                    proceedAfterCardio()
                                },
                                primaryButtonText = if (!isLastRound || hasMoreGroupsAfterThis) {
                                    "RECORD CARDIO → ${uiState.settings.restDurationSeconds}s REST"
                                } else {
                                    "RECORD CARDIO & FINISH ${group.title.uppercase()}"
                                },
                                skipButtonText = if (!isLastRound || hasMoreGroupsAfterThis) {
                                    "SKIP CARDIO → ${uiState.settings.restDurationSeconds}s REST"
                                } else {
                                    "SKIP CARDIO & FINISH"
                                }
                            )
                        }
                    }

                    SupersetStep.REST_120S -> {
                        item {
                            PilotCard(
                                borderColorOverride = ElectricLime.copy(alpha = 0.55f),
                                accentStripColor = ElectricLime,
                                modifier = Modifier.testTag("superset_rest_card")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.NotificationsActive,
                                        contentDescription = null,
                                        tint = ElectricLime
                                    )
                                    Text(
                                        text = if (restTimer.isCompleted) {
                                            "REST COMPLETE"
                                        } else {
                                            "ROUND ${currentRoundIdx + 1} REST (${uiState.settings.restDurationSeconds}s)"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = ElectricLime
                                    )
                                }
                                Spacer(modifier = Modifier.height(14.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(190.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CountdownRingCanvas(
                                        progress = restTimer.progressFraction,
                                        activeColor = ElectricLime,
                                        modifier = Modifier.size(176.dp)
                                    )
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        val min = restTimer.remainingSeconds / 60
                                        val sec = restTimer.remainingSeconds % 60
                                        Text(
                                            text = String.format("%02d:%02d", min, sec),
                                            style = MaterialTheme.typography.displayMedium,
                                            color = PureWhite,
                                            modifier = Modifier.testTag("superset_rest_digits")
                                        )
                                        Text(
                                            text = when {
                                                restTimer.isCompleted -> "AUTO-ADVANCING..."
                                                restTimer.isRunning -> "RECOVERING AFTER CARDIO"
                                                else -> "PAUSED"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = CoolLightGray
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(16.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    if (restTimer.isRunning) {
                                        PilotPrimaryButton(
                                            text = stringResource(R.string.rest_pause),
                                            onClick = onPauseRest,
                                            icon = Icons.Rounded.Pause,
                                            containerColor = PureWhite,
                                            contentColor = CharcoalBg,
                                            modifier = Modifier.weight(1f)
                                        )
                                    } else if (restTimer.isPaused) {
                                        PilotPrimaryButton(
                                            text = stringResource(R.string.rest_resume),
                                            onClick = onResumeRest,
                                            icon = Icons.Rounded.PlayArrow,
                                            containerColor = ElectricLime,
                                            contentColor = CharcoalBg,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    PilotPrimaryButton(
                                        text = if (!isLastRound) "START ROUND ${currentRoundIdx + 2}" else "CONTINUE",
                                        onClick = {
                                            restActiveForStep = false
                                            onStopSkipRest()
                                            if (!isLastRound) {
                                                currentRoundIdx += 1
                                                step = SupersetStep.MACHINE_A
                                            } else {
                                                onCompleteGroup()
                                            }
                                        },
                                        icon = Icons.Rounded.SkipNext,
                                        containerColor = if (restTimer.isCompleted) ElectricLime else ChampagneGold,
                                        contentColor = CharcoalBg,
                                        modifier = Modifier.weight(1f),
                                        testTag = "superset_skip_rest_button"
                                    )
                                }
                            }
                        }

                        // Quick Edit Last Recorded Set during rest interval (minimal interaction)
                        val lastSetPair = listOfNotNull(
                            setsB.getOrNull(currentRoundIdx)?.let { exB.name to it },
                            setsA.getOrNull(currentRoundIdx)?.let { exA.name to it }
                        ).maxByOrNull { it.second.updatedAt }
                        if (lastSetPair != null) {
                            item {
                                QuickEditLastSetCard(
                                    exerciseName = lastSetPair.first,
                                    setLog = lastSetPair.second,
                                    restSeconds = uiState.settings.restDurationSeconds,
                                    onSaveSet = onSaveSet
                                )
                            }
                        }
                    }

                    SupersetStep.MACHINE_A, SupersetStep.MACHINE_B -> {
                        if (activeSet != null) {
                            item {
                                SupersetActiveSetCard(
                                    machineLabel = if (step == SupersetStep.MACHINE_A) "MACHINE A" else "MACHINE B",
                                    exerciseName = activeExercise.name,
                                    roundNumber = currentRoundIdx + 1,
                                    setLog = activeSet,
                                    defaultRestSeconds = uiState.settings.restDurationSeconds,
                                    onSaveSet = onSaveSet
                                )
                            }

                            // Always-Enabled Manual NEXT Button:
                            // Machine A -> Machine B (NO rest)
                            // Machine B -> Plank (40s) -> Cardio -> Rest (120s) -> Next Round
                            item {
                                val nextLabel = when (step) {
                                    SupersetStep.MACHINE_A -> "NEXT → ${exB.name.take(18)} (NO REST)"
                                    else -> "NEXT → ${uiState.settings.betweenSetPlankSeconds}s PLANK"
                                }

                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    PilotPrimaryButton(
                                        text = nextLabel,
                                        onClick = {
                                            if (!activeSet.completed) {
                                                onMarkSetSkipped(activeSet)
                                            }
                                            if (step == SupersetStep.MACHINE_A) {
                                                step = SupersetStep.MACHINE_B
                                            } else {
                                                step = SupersetStep.PLANK_40S
                                            }
                                        },
                                        icon = Icons.AutoMirrored.Rounded.ArrowForward,
                                        containerColor = ElectricLime,
                                        contentColor = CharcoalBg,
                                        modifier = Modifier.fillMaxWidth(),
                                        testTag = "superset_next_button"
                                    )

                                    if (step == SupersetStep.MACHINE_B) {
                                        PilotOutlinedButton(
                                            text = "Back to Machine A (Round ${currentRoundIdx + 1})",
                                            onClick = { step = SupersetStep.MACHINE_A },
                                            contentColor = CoolLightGray,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 4. Compact Overview Table of All Rounds (tap any cell to revisit skipped/incomplete sets)
                item {
                    PilotCard(contentPadding = PaddingValues(14.dp)) {
                        Text(
                            text = "ALL ROUNDS SUMMARY (TAP TO REVISIT)",
                            style = MaterialTheme.typography.labelSmall,
                            color = ChampagneGold
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        for (r in 0 until roundCount) {
                            val sA = setsA.getOrNull(r)
                            val sB = setsB.getOrNull(r)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "R${r + 1}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = CoolLightGray,
                                    modifier = Modifier.widthIn(min = 24.dp)
                                )
                                RoundStatusCell(
                                    label = "A",
                                    setLog = sA,
                                    onClick = {
                                        if (step == SupersetStep.PLANK_40S) onResetBetweenSetPlank()
                                        if (step == SupersetStep.REST_120S) onStopSkipRest()
                                        restActiveForStep = false
                                        currentRoundIdx = r
                                        step = SupersetStep.MACHINE_A
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                RoundStatusCell(
                                    label = "B",
                                    setLog = sB,
                                    onClick = {
                                        if (step == SupersetStep.PLANK_40S) onResetBetweenSetPlank()
                                        if (step == SupersetStep.REST_120S) onStopSkipRest()
                                        restActiveForStep = false
                                        currentRoundIdx = r
                                        step = SupersetStep.MACHINE_B
                                    },
                                    modifier = Modifier.weight(1f)
                                )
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
    }
}

@Composable
private fun SupersetMachinePreviewCard(
    label: String,
    exerciseName: String,
    assetPath: String,
    isActive: Boolean,
    setSummary: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    PilotCard(
        modifier = modifier,
        backgroundColor = if (isActive) SlateElevated else SlateSurface,
        borderColorOverride = if (isActive) ElectricLime else HairlineBorder,
        accentStripColor = if (isActive) ElectricLime else null,
        contentPadding = PaddingValues(10.dp),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (isActive) ElectricLime else MutedSlate
            )
            Text(
                text = setSummary,
                style = MaterialTheme.typography.labelSmall,
                color = if (isActive) ChampagneGold else CoolLightGray
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        UntouchedExerciseImage(
            assetPath = assetPath,
            contentDescription = exerciseName,
            maxHeight = 110.dp
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = exerciseName,
            style = MaterialTheme.typography.titleSmall,
            color = if (isActive) PureWhite else CoolLightGray,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SupersetActiveSetCard(
    machineLabel: String,
    exerciseName: String,
    roundNumber: Int,
    setLog: SetLogEntity,
    defaultRestSeconds: Int,
    onSaveSet: (SetLogEntity) -> Unit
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
        borderColorOverride = if (setLog.completed) ElectricLime.copy(alpha = 0.6f) else ChampagneGold.copy(alpha = 0.5f),
        accentStripColor = if (setLog.completed) ElectricLime else ChampagneGold
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "$machineLabel  •  SET $roundNumber",
                    style = MaterialTheme.typography.labelSmall,
                    color = ElectricLime
                )
                Text(
                    text = exerciseName,
                    style = MaterialTheme.typography.headlineSmall,
                    color = PureWhite
                )
            }
            if (setLog.isSkipped) {
                MusclePill("Skipped", AlertCrimsonDim, textColor = AlertCrimson, borderColor = AlertCrimson.copy(alpha = 0.5f))
            } else if (setLog.completed) {
                MusclePill("Done", ElectricLimeDim, textColor = ElectricLime, borderColor = ElectricLime.copy(alpha = 0.5f))
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = repsText,
                onValueChange = { raw ->
                    val filtered = raw.filter { it.isDigit() }.take(3)
                    repsText = filtered
                    onSaveSet(setLog.copy(reps = filtered.toIntOrNull() ?: 0))
                },
                label = { Text(stringResource(R.string.exercise_reps_label)) },
                singleLine = true,
                colors = stealthTextFieldColors(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(0.9f).testTag("superset_reps_input")
            )
            OutlinedTextField(
                value = weightText,
                onValueChange = { raw ->
                    val filtered = raw.filter { it.isDigit() || it == '.' }.take(6)
                    weightText = filtered
                    onSaveSet(setLog.copy(weight = filtered.toDoubleOrNull() ?: 0.0))
                },
                label = { Text(stringResource(R.string.exercise_weight_label)) },
                singleLine = true,
                colors = stealthTextFieldColors(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1.1f).testTag("superset_weight_input")
            )
            Box(
                modifier = Modifier
                    .height(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(CharcoalInset)
                    .border(1.dp, HairlineBorder, RoundedCornerShape(12.dp))
                    .clickable {
                        val nextUnit = if (setLog.unit == "kg") "lb" else "kg"
                        onSaveSet(setLog.copy(unit = nextUnit))
                    }
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(setLog.unit, style = MaterialTheme.typography.labelLarge, color = ChampagneGold)
            }
            Checkbox(
                checked = setLog.completed,
                onCheckedChange = { checked ->
                    onSaveSet(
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
                modifier = Modifier.testTag("superset_set_complete_checkbox")
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SetTypeCyclePill(
                setLog = setLog,
                onCycle = { onSaveSet(setLog.copy(setType = setLog.nextSetType())) },
                testTag = "superset_set_type_chip"
            )
            if (setLog.weight > 0.0 && setLog.reps > 0) {
                val volVal = setLog.weight * setLog.reps
                val volStr = if (volVal % 1.0 == 0.0) "${volVal.toInt()}" else String.format(java.util.Locale.US, "%.1f", volVal)
                Text(
                    text = "Set Volume: $volStr ${setLog.unit}",
                    style = MaterialTheme.typography.labelSmall,
                    color = CoolLightGray
                )
            }
        }
    }
}

@Composable
fun SetTypeCyclePill(
    setLog: SetLogEntity,
    onCycle: () -> Unit,
    testTag: String = "set_type_pill"
) {
    val bg = when (setLog.setType) {
        SetLogEntity.TYPE_WARMUP -> ChampagneGoldDim
        SetLogEntity.TYPE_DROP, SetLogEntity.TYPE_FAILURE -> AlertCrimsonDim
        else -> ElectricLimeDim
    }
    val fg = when (setLog.setType) {
        SetLogEntity.TYPE_WARMUP -> ChampagneGold
        SetLogEntity.TYPE_DROP, SetLogEntity.TYPE_FAILURE -> AlertCrimson
        else -> ElectricLime
    }
    Box(
        modifier = Modifier
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .border(1.dp, fg.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
            .clickable(onClick = onCycle)
            .padding(horizontal = 14.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "Type: ${setLog.setTypeLabel}",
            style = MaterialTheme.typography.labelMedium,
            color = fg
        )
    }
}

/**
 * Compact minimal-interaction editor shown during rest intervals so users can tweak
 * weight, reps, or set type of the last recorded set without leaving the timer.
 */
@Composable
fun QuickEditLastSetCard(
    exerciseName: String,
    setLog: SetLogEntity,
    restSeconds: Int,
    onSaveSet: (SetLogEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val wLabel = if (setLog.weight % 1.0 == 0.0) "${setLog.weight.toInt()}" else String.format(java.util.Locale.US, "%.1f", setLog.weight)
    val weightStep = if (setLog.unit == "lb") 5.0 else 2.5

    PilotCard(
        modifier = modifier.testTag("quick_edit_last_set_card"),
        backgroundColor = SlateElevated,
        borderColorOverride = ChampagneGold.copy(alpha = 0.45f),
        accentStripColor = ChampagneGold,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "EDIT LAST RECORDED SET",
                    style = MaterialTheme.typography.labelSmall,
                    color = ChampagneGold
                )
                Text(
                    text = "$exerciseName  •  Set ${setLog.setNumber}",
                    style = MaterialTheme.typography.titleSmall,
                    color = PureWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            SetTypeCyclePill(
                setLog = setLog,
                onCycle = { onSaveSet(setLog.copy(setType = setLog.nextSetType())) },
                testTag = "quick_edit_set_type"
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            QuickStepperPill(
                label = "WEIGHT",
                value = "$wLabel ${setLog.unit}",
                onMinus = {
                    onSaveSet(
                        setLog.copy(
                            weight = (setLog.weight - weightStep).coerceAtLeast(0.0),
                            completed = true,
                            status = SetLogEntity.STATUS_COMPLETED,
                            restDurationSeconds = restSeconds
                        )
                    )
                },
                onPlus = {
                    onSaveSet(
                        setLog.copy(
                            weight = setLog.weight + weightStep,
                            completed = true,
                            status = SetLogEntity.STATUS_COMPLETED,
                            restDurationSeconds = restSeconds
                        )
                    )
                },
                modifier = Modifier.weight(1f)
            )
            QuickStepperPill(
                label = "REPS",
                value = "${setLog.reps}",
                onMinus = {
                    onSaveSet(
                        setLog.copy(
                            reps = (setLog.reps - 1).coerceAtLeast(0),
                            completed = true,
                            status = SetLogEntity.STATUS_COMPLETED,
                            restDurationSeconds = restSeconds
                        )
                    )
                },
                onPlus = {
                    onSaveSet(
                        setLog.copy(
                            reps = setLog.reps + 1,
                            completed = true,
                            status = SetLogEntity.STATUS_COMPLETED,
                            restDurationSeconds = restSeconds
                        )
                    )
                },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun QuickStepperPill(
    label: String,
    value: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(CharcoalInset)
            .border(1.dp, HairlineBorder, RoundedCornerShape(12.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = MutedSlate)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onMinus),
                contentAlignment = Alignment.Center
            ) {
                Text("−", style = MaterialTheme.typography.titleLarge, color = CoolLightGray)
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = PureWhite
            )
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onPlus),
                contentAlignment = Alignment.Center
            ) {
                Text("+", style = MaterialTheme.typography.titleLarge, color = ElectricLime)
            }
        }
    }
}

@Composable
private fun RoundStatusCell(
    label: String,
    setLog: SetLogEntity?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg = when {
        setLog?.completed == true -> ElectricLimeDim
        setLog?.isSkipped == true -> AlertCrimsonDim
        else -> CharcoalInset
    }
    val textColor = when {
        setLog?.completed == true -> ElectricLime
        setLog?.isSkipped == true -> AlertCrimson
        else -> CoolLightGray
    }
    val text = when {
        setLog == null -> "$label: —"
        setLog.completed -> "$label: ${setLog.reps}×${if (setLog.weight % 1.0 == 0.0) setLog.weight.toInt() else setLog.weight}${setLog.unit}"
        setLog.isSkipped -> "$label: Skipped"
        else -> "$label: Pending"
    }
    Box(
        modifier = modifier
            .height(40.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .border(1.dp, HairlineBorder, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SupersetSequenceIndicator(
    currentStep: SupersetStep,
    plankSeconds: Int,
    restSeconds: Int
) {
    val steps = SupersetStep.exactBetweenRoundOrder
    val activeIdx = steps.indexOf(currentStep)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(SlateSurface)
            .border(1.dp, HairlineBorder, RoundedCornerShape(12.dp))
            .padding(horizontal = 8.dp, vertical = 8.dp)
            .testTag("superset_sequence_indicator"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        steps.forEachIndexed { idx, s ->
            val isCurrent = idx == activeIdx
            val isDone = idx < activeIdx
            val subLabel = when (s) {
                SupersetStep.PLANK_40S -> "${plankSeconds}s"
                SupersetStep.REST_120S -> "${restSeconds}s"
                else -> null
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(
                        when {
                            isCurrent -> if (s == SupersetStep.PLANK_40S || s == SupersetStep.CARDIO) ChampagneGold else ElectricLime
                            isDone -> ElectricLimeDim
                            else -> CharcoalInset
                        }
                    )
                    .padding(vertical = 5.dp, horizontal = 2.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = s.shortLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = when {
                            isCurrent -> CharcoalBg
                            isDone -> ElectricLime
                            else -> CoolLightGray
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (subLabel != null) {
                        Text(
                            text = subLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = when {
                                isCurrent -> CharcoalBg
                                isDone -> ElectricLime
                                else -> MutedSlate
                            },
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
