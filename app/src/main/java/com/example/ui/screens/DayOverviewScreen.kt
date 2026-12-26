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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.ExerciseGroupEntity
import com.example.ui.GymPilotUiState
import com.example.ui.components.MusclePill
import com.example.ui.components.PilotCard
import com.example.ui.components.PilotOutlinedButton
import com.example.ui.components.PilotPrimaryButton
import com.example.ui.components.SafetyFormFooter
import com.example.ui.components.UntouchedExerciseImage
import com.example.ui.components.formatWeight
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
import com.example.ui.theme.dayAccentColor
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DayOverviewScreen(
    dayId: String,
    sessionId: String,
    uiState: GymPilotUiState,
    onBack: () -> Unit,
    onOpenExercise: (exerciseId: String) -> Unit,
    onOpenSuperset: (groupId: String, initialSlot: Int) -> Unit,
    onOpenRestCardio: (groupId: String) -> Unit,
    onOpenPlankGate: () -> Unit,
    onSaveGroups: (List<ExerciseGroupEntity>) -> Unit,
    onResetGroups: () -> Unit
) {
    val day = uiState.dayById(dayId)
    val groupsFromDb = uiState.groupsForDay(dayId)
    var editMode by remember { mutableStateOf(false) }
    var editableGroups by remember(groupsFromDb) { mutableStateOf(groupsFromDb) }

    LaunchedEffect(groupsFromDb) {
        if (!editMode) {
            editableGroups = groupsFromDb
        }
    }

    val activeGroups = if (editMode) editableGroups else groupsFromDb
    val completedGroupsCount = activeGroups.count { uiState.isGroupCompleteInSession(sessionId, it) }
    val sessionSetsCount = uiState.setLogsForSession(sessionId).count { it.completed }
    val progress = if (activeGroups.isEmpty()) 0f else completedGroupsCount.toFloat() / activeGroups.size.toFloat()
    val accent = dayAccentColor(dayId)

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
                        onClick = onBack,
                        modifier = Modifier.testTag("day_overview_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = (day?.subtitle ?: dayId).uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = accent
                        )
                        Text(
                            text = day?.title ?: "",
                            style = MaterialTheme.typography.titleLarge,
                            color = PureWhite
                        )
                    }
                },
                actions = {
                    PilotOutlinedButton(
                        text = if (editMode) {
                            stringResource(R.string.day_overview_done_editing)
                        } else {
                            stringResource(R.string.day_overview_edit_groups)
                        },
                        onClick = {
                            if (editMode) {
                                onSaveGroups(editableGroups)
                                editMode = false
                            } else {
                                editableGroups = groupsFromDb
                                editMode = true
                            }
                        },
                        icon = if (editMode) Icons.Rounded.CheckCircle else Icons.Outlined.Edit,
                        accentBorder = if (editMode) ElectricLime else null,
                        contentColor = if (editMode) ElectricLime else PureWhite,
                        modifier = Modifier.padding(end = 12.dp),
                        testTag = "day_overview_edit_groups_button"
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
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Sleek Session Progress Card
                item {
                    PilotCard(accentStripColor = ElectricLime) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "SESSION PROGRESS",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CoolLightGray
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = stringResource(
                                        R.string.day_overview_progress,
                                        completedGroupsCount,
                                        activeGroups.size,
                                        sessionSetsCount
                                    ),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = PureWhite
                                )
                            }
                            Text(
                                text = "${(progress * 100).toInt()}%",
                                style = MaterialTheme.typography.headlineMedium,
                                color = ElectricLime
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(50)),
                            color = ElectricLime,
                            trackColor = CharcoalInset
                        )
                    }
                }

                if (editMode) {
                    item {
                        PilotOutlinedButton(
                            text = stringResource(R.string.day_overview_reset_groups),
                            onClick = {
                                onResetGroups()
                                editMode = false
                            },
                            icon = Icons.Outlined.Refresh,
                            accentBorder = ChampagneGold.copy(alpha = 0.5f),
                            contentColor = ChampagneGold,
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "day_overview_reset_groups_button"
                        )
                    }
                }

                // Ordered Exercise Groups (Supersets & Standalone)
                itemsIndexed(activeGroups, key = { _, grp -> grp.id }) { groupIdx, group ->
                    val exIds = group.exerciseIds()
                    val isGroupComplete = uiState.isGroupCompleteInSession(sessionId, group)
                    val isSuperset = group.type == "superset" || exIds.size >= 2

                    PilotCard(
                        modifier = Modifier.testTag("group_card_${group.id}"),
                        borderColorOverride = if (isGroupComplete) ElectricLime.copy(alpha = 0.45f) else null,
                        accentStripColor = if (isGroupComplete) ElectricLime else accent
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                MusclePill(
                                    label = if (isSuperset) {
                                        "${stringResource(R.string.day_overview_superset).uppercase()} ${groupIdx + 1}"
                                    } else {
                                        stringResource(R.string.day_overview_standalone).uppercase()
                                    },
                                    backgroundColor = if (isGroupComplete) ElectricLimeDim else SlateElevated,
                                    textColor = if (isGroupComplete) ElectricLime else ChampagneGold,
                                    borderColor = if (isGroupComplete) ElectricLime.copy(alpha = 0.45f) else HairlineBorder
                                )
                                if (isGroupComplete) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = "Group completed",
                                        tint = ElectricLime,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            if (editMode) {
                                Row {
                                    IconButton(
                                        onClick = {
                                            if (groupIdx > 0) {
                                                val mutable = editableGroups.toMutableList()
                                                val item = mutable.removeAt(groupIdx)
                                                mutable.add(groupIdx - 1, item)
                                                editableGroups = mutable
                                            }
                                        },
                                        enabled = groupIdx > 0
                                    ) {
                                        Icon(
                                            Icons.Rounded.ArrowUpward,
                                            contentDescription = "Move group up",
                                            tint = if (groupIdx > 0) PureWhite else MutedSlate
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            if (groupIdx < editableGroups.lastIndex) {
                                                val mutable = editableGroups.toMutableList()
                                                val item = mutable.removeAt(groupIdx)
                                                mutable.add(groupIdx + 1, item)
                                                editableGroups = mutable
                                            }
                                        },
                                        enabled = groupIdx < editableGroups.lastIndex
                                    ) {
                                        Icon(
                                            Icons.Rounded.ArrowDownward,
                                            contentDescription = "Move group down",
                                            tint = if (groupIdx < editableGroups.lastIndex) PureWhite else MutedSlate
                                        )
                                    }
                                }
                            } else {
                                PilotOutlinedButton(
                                    text = stringResource(R.string.day_overview_start_rest),
                                    onClick = { onOpenRestCardio(group.id) },
                                    icon = Icons.Outlined.Timer,
                                    testTag = "group_rest_btn_${group.id}"
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        exIds.forEachIndexed { exIndex, exId ->
                            val exercise = uiState.exerciseById(exId) ?: return@forEachIndexed
                            val isExDone = uiState.isExerciseCompleteInSession(sessionId, exId)
                            val sessionExLogs = uiState.setLogsForSessionExercise(sessionId, exId)
                            val maxWeightLogged = sessionExLogs.filter { it.weight > 0.0 }.maxOfOrNull { it.weight }
                            val unit = sessionExLogs.firstOrNull()?.unit ?: uiState.settings.defaultUnit

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (isExDone) ElectricLimeDim else CharcoalInset)
                                    .border(
                                        1.dp,
                                        if (isExDone) ElectricLime.copy(alpha = 0.45f) else HairlineBorder,
                                        RoundedCornerShape(14.dp)
                                    )
                                    .clickable(enabled = !editMode) {
                                        if (isSuperset && exIds.size >= 2) {
                                            onOpenSuperset(group.id, exIndex)
                                        } else {
                                            onOpenExercise(exId)
                                        }
                                    }
                                    .padding(10.dp)
                                    .testTag("exercise_row_$exId"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(modifier = Modifier.width(74.dp)) {
                                    UntouchedExerciseImage(
                                        assetPath = exercise.imagePath,
                                        contentDescription = exercise.name,
                                        maxHeight = 76.dp,
                                        dramaticMoodDefault = !exercise.minimalLabelMode
                                    )
                                }

                                // For Wrist & Forearm Exercise (minimalLabelMode = true), display ONLY the exercise name beside the image
                                if (exercise.minimalLabelMode) {
                                    Text(
                                        text = exercise.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = PureWhite,
                                        modifier = Modifier.weight(1f)
                                    )
                                } else {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = "0${exercise.order}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (isExDone) ElectricLime else ChampagneGold
                                            )
                                            Text(
                                                text = exercise.name,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = PureWhite
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(3.dp))
                                        Text(
                                            text = exercise.targetMuscles,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = CoolLightGray
                                        )
                                        Spacer(modifier = Modifier.height(5.dp))
                                        Text(
                                            text = if (maxWeightLogged != null) {
                                                "${sessionExLogs.count { it.completed }}/${sessionExLogs.size} sets  •  ${formatWeight(maxWeightLogged, unit)}"
                                            } else {
                                                "${exercise.defaultSets} sets × ${exercise.defaultReps} reps"
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (maxWeightLogged != null) ElectricLime else MutedSlate
                                        )
                                    }
                                }

                                if (editMode) {
                                    Column(horizontalAlignment = Alignment.End) {
                                        if (exIds.size > 1) {
                                            IconButton(
                                                onClick = {
                                                    val updated = editableGroups.toMutableList()
                                                    val remainingIds = exIds.filter { it != exId }
                                                    updated[groupIdx] = group.copy(
                                                        exerciseIdsCsv = remainingIds.joinToString(",")
                                                    )
                                                    updated.add(
                                                        groupIdx + 1,
                                                        ExerciseGroupEntity(
                                                            id = "${dayId}_g_${UUID.randomUUID().toString().take(6)}",
                                                            dayId = dayId,
                                                            title = "Standalone",
                                                            type = "standalone",
                                                            exerciseIdsCsv = exId,
                                                            order = groupIdx + 2
                                                        )
                                                    )
                                                    editableGroups = updated
                                                }
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.SwapHoriz,
                                                    contentDescription = "Split into standalone group",
                                                    tint = ChampagneGold
                                                )
                                            }
                                        } else if (groupIdx > 0) {
                                            IconButton(
                                                onClick = {
                                                    val updated = editableGroups.toMutableList()
                                                    val prev = updated[groupIdx - 1]
                                                    val mergedIds = prev.exerciseIds() + exId
                                                    updated[groupIdx - 1] = prev.copy(
                                                        exerciseIdsCsv = mergedIds.joinToString(","),
                                                        type = "superset"
                                                    )
                                                    updated.removeAt(groupIdx)
                                                    editableGroups = updated
                                                }
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.ArrowUpward,
                                                    contentDescription = "Merge into group above",
                                                    tint = ElectricLime
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    Icon(
                                        imageVector = if (isExDone) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                        contentDescription = if (isExDone) "Completed" else "Pending",
                                        tint = if (isExDone) ElectricLime else MutedSlate,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }

                            if (exIndex < exIds.lastIndex) {
                                Spacer(modifier = Modifier.height(10.dp))
                            }
                        }
                    }
                }

                // End-of-Workout Finisher: Abs & Plank Card (Mod 9)
                item {
                    val plankTarget = uiState.settings.effectivePlankTargetSeconds()
                    val plankWeek = uiState.settings.effectivePlankWeek()
                    PilotCard(
                        borderColorOverride = ChampagneGold.copy(alpha = 0.5f),
                        accentStripColor = ChampagneGold
                    ) {
                        Text(
                            text = "END-OF-WORKOUT FINISHER",
                            style = MaterialTheme.typography.labelSmall,
                            color = ChampagneGold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Finisher: Abs & Plank",
                            style = MaterialTheme.typography.titleLarge,
                            color = PureWhite
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Progressive Plank (Week $plankWeek: ${plankTarget}s) + Abdominal Exercise (3 sets).",
                            style = MaterialTheme.typography.bodyMedium,
                            color = CoolLightGray
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        MusclePill(
                            label = stringResource(R.string.plank_week_target, plankWeek, plankTarget),
                            backgroundColor = ChampagneGoldDim,
                            textColor = ChampagneGold,
                            borderColor = ChampagneGold.copy(alpha = 0.45f)
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        PilotPrimaryButton(
                            text = "OPEN FINISHER: ABS & PLANK",
                            onClick = onOpenPlankGate,
                            icon = Icons.Outlined.Flag,
                            containerColor = ChampagneGold,
                            contentColor = CharcoalBg,
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "day_overview_finish_plank_button"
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
