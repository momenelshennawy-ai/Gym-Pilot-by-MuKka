package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.analytics.AnalyticsEngine
import com.example.data.local.GymPilotSeedData
import com.example.ui.GymPilotUiState
import com.example.ui.components.MusclePill
import com.example.ui.components.PilotCard
import com.example.ui.components.PilotOutlinedButton
import com.example.ui.components.PilotPrimaryButton
import com.example.ui.components.SafetyFormFooter
import com.example.ui.components.formatDurationMinutes
import com.example.ui.components.formatShortDateTime
import com.example.ui.components.formatWeight
import com.example.ui.components.stealthTextFieldColors
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.AlertCrimsonDim
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.CharcoalBg
import com.example.ui.theme.CharcoalInset
import com.example.ui.theme.CoolLightGray
import com.example.ui.theme.ElectricLime
import com.example.ui.theme.ElectricLimeDim
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.PureWhite

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkoutSummaryScreen(
    sessionId: String,
    uiState: GymPilotUiState,
    onUpdateNotes: (String) -> Unit,
    onEditExerciseSets: (exerciseId: String) -> Unit,
    onExportWorkoutPdf: () -> Unit,
    isExportingAiReport: Boolean = false,
    onExportAiReport: () -> Unit = {},
    onDeleteSession: () -> Unit,
    onDoneHome: () -> Unit,
    onBack: () -> Unit
) {
    val session = uiState.sessions.firstOrNull { it.id == sessionId }
    if (session == null) {
        Box(
            modifier = Modifier.fillMaxSize().background(CharcoalBg),
            contentAlignment = Alignment.Center
        ) {
            Text("Session not found", color = PureWhite)
        }
        return
    }

    val day = uiState.dayById(session.dayId)
    val setLogs = uiState.setLogsForSession(session.id)
    val completedLogs = setLogs.filter { it.completed }
    val totalVolume = AnalyticsEngine.calculateSetLogsVolume(completedLogs)
    val unit = completedLogs.firstOrNull()?.unit ?: uiState.settings.defaultUnit
    val cardioList = uiState.cardioForSession(session.id)
    val plank = uiState.plankForSession(session.id)
    val betweenSetPlanks = uiState.betweenSetPlanksForSession(session.id)
    var notes by remember(session.id, session.notes) { mutableStateOf(session.notes) }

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
                        text = stringResource(R.string.summary_title),
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                actions = {
                    IconButton(
                        onClick = onDeleteSession,
                        modifier = Modifier.testTag("summary_delete_session_button")
                    ) {
                        Icon(
                            Icons.Outlined.DeleteOutline,
                            contentDescription = stringResource(R.string.action_delete),
                            tint = AlertCrimson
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
                // 1. Header KPI Summary with Total Training Volume
                item {
                    PilotCard(
                        borderColorOverride = ElectricLime.copy(alpha = 0.45f),
                        accentStripColor = ElectricLime
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = ElectricLime)
                            Column {
                                Text(
                                    text = "${day?.subtitle ?: ""} — ${day?.title ?: ""}",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = PureWhite
                                )
                                Text(
                                    text = formatShortDateTime(session.completedAt ?: session.startedAt),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CoolLightGray
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SummaryStatBox(
                                label = "VOLUME",
                                value = AnalyticsEngine.formatVolume(totalVolume, unit),
                                valueColor = ElectricLime,
                                modifier = Modifier.weight(1.2f)
                            )
                            SummaryStatBox(
                                label = stringResource(R.string.summary_duration).uppercase(),
                                value = formatDurationMinutes(session.startedAt, session.completedAt),
                                valueColor = PureWhite,
                                modifier = Modifier.weight(1f)
                            )
                            SummaryStatBox(
                                label = "SETS / REPS",
                                value = "${completedLogs.size} / ${completedLogs.sumOf { it.reps }}",
                                valueColor = ChampagneGold,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        PilotOutlinedButton(
                            text = "EXPORT WORKOUT PDF REPORT",
                            onClick = onExportWorkoutPdf,
                            icon = Icons.Outlined.PictureAsPdf,
                            accentBorder = ChampagneGold.copy(alpha = 0.6f),
                            contentColor = ChampagneGold,
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "summary_export_pdf_button"
                        )
                    }
                }

                // 2. Full Per-Exercise & Per-Set Breakdown (including archived historical exercises & Finisher Abs)
                item {
                    PilotCard {
                        Text(
                            text = "Exercises, Sets & Recorded Weights",
                            style = MaterialTheme.typography.titleLarge,
                            color = PureWhite
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        val logsByEx = setLogs.groupBy { it.exerciseId }
                        if (logsByEx.isEmpty()) {
                            Text(
                                text = "No sets logged in this session.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MutedSlate
                            )
                        } else {
                            val entries = logsByEx.entries.toList()
                            entries.forEachIndexed { idx, (exId, logsRaw) ->
                                val ex = uiState.exerciseById(exId)
                                val logs = logsRaw.sortedBy { it.setNumber }
                                val exVolume = AnalyticsEngine.calculateSetLogsVolume(logs)
                                val isFinisherAbs = exId == GymPilotSeedData.ID_FINISHER_ABS

                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = ex?.name ?: exId,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = PureWhite
                                                )
                                                if (ex?.isArchived == true) {
                                                    MusclePill("History", CharcoalInset, textColor = MutedSlate)
                                                }
                                                if (isFinisherAbs) {
                                                    MusclePill("Finisher", CharcoalInset, textColor = ChampagneGold)
                                                }
                                            }
                                            Text(
                                                text = "Sets: ${logs.count { it.completed }}/${logs.size}  •  Volume: ${AnalyticsEngine.formatVolume(exVolume, logs.firstOrNull()?.unit ?: unit)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = ElectricLime
                                            )
                                        }
                                        if (!isFinisherAbs) {
                                            IconButton(onClick = { onEditExerciseSets(exId) }) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Edit,
                                                    contentDescription = "Edit sets",
                                                    tint = CoolLightGray
                                                )
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(6.dp))

                                    logs.forEach { set ->
                                        val statusLabel = when {
                                            set.completed -> "Done"
                                            set.isSkipped -> "Not Completed"
                                            else -> "Pending"
                                        }
                                        val statusColor = when {
                                            set.completed -> CoolLightGray
                                            set.isSkipped -> AlertCrimson
                                            else -> MutedSlate
                                        }
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 2.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            val labelSuffix = set.effectiveSetLabel.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
                                            Text(
                                                text = "Set ${set.setNumber}$labelSuffix: ${formatWeight(set.weight, set.unit)} × ${set.reps} reps",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = PureWhite
                                            )
                                            Text(
                                                text = statusLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = statusColor
                                            )
                                        }
                                    }
                                }
                                if (idx < entries.lastIndex) {
                                    HorizontalDivider(color = HairlineBorder)
                                }
                            }
                        }
                    }
                }

                // 3. Finisher Plank & Between-Set 40s Plank Statuses
                item {
                    PilotCard(
                        borderColorOverride = ChampagneGold.copy(alpha = 0.45f),
                        accentStripColor = ChampagneGold
                    ) {
                        Text(
                            text = "PLANK & FINISHER SUMMARY",
                            style = MaterialTheme.typography.labelSmall,
                            color = ChampagneGold
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        if (plank != null) {
                            val isSkipped = plank.isSkipped
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Finisher Plank (Week ${plank.weekNumber}, Target ${plank.targetSeconds}s)",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = PureWhite,
                                    modifier = Modifier.weight(1f)
                                )
                                MusclePill(
                                    label = if (isSkipped) "Not Completed" else "${plank.completedSeconds}s",
                                    backgroundColor = if (isSkipped) AlertCrimsonDim else ElectricLimeDim,
                                    textColor = if (isSkipped) AlertCrimson else ElectricLime
                                )
                            }
                        } else {
                            Text(
                                text = "End-of-Workout Plank: Pending",
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedSlate
                            )
                        }

                        if (betweenSetPlanks.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            HorizontalDivider(color = HairlineBorder)
                            Spacer(modifier = Modifier.height(8.dp))
                            val doneCount = betweenSetPlanks.count { !it.isSkipped }
                            val skippedCount = betweenSetPlanks.count { it.isSkipped }
                            Text(
                                text = "Between-Set 40s Plank Timer: $doneCount completed, $skippedCount skipped",
                                style = MaterialTheme.typography.bodySmall,
                                color = CoolLightGray
                            )
                        }
                    }
                }

                // 4. Cardio Breaks
                item {
                    PilotCard(accentStripColor = ChampagneGold) {
                        Text(
                            text = stringResource(R.string.summary_cardio),
                            style = MaterialTheme.typography.titleMedium,
                            color = PureWhite
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        if (cardioList.isEmpty()) {
                            Text(
                                text = "No cardio breaks recorded.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedSlate
                            )
                        } else {
                            cardioList.forEach { cardio ->
                                val detail = when (cardio.type) {
                                    "treadmill" -> "Treadmill  •  ${cardio.durationSeconds / 60} min @ Speed ${cardio.speed ?: 7.0}"
                                    "skipped" -> "Cardio break skipped"
                                    else -> cardio.customText.ifBlank { "${cardio.type} (${cardio.durationSeconds}s)" }
                                }
                                Text(
                                    text = "•  $detail",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = CoolLightGray
                                )
                            }
                        }
                    }
                }

                // 5. Session Notes
                item {
                    PilotCard {
                        Text(
                            text = stringResource(R.string.summary_notes),
                            style = MaterialTheme.typography.titleMedium,
                            color = PureWhite
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = notes,
                            onValueChange = {
                                notes = it
                                onUpdateNotes(it)
                            },
                            placeholder = { Text("How did the session feel? Seat heights, energy, next targets...") },
                            colors = stealthTextFieldColors(),
                            minLines = 3,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("summary_notes_input")
                        )
                    }
                }

                item {
                    PilotPrimaryButton(
                        text = stringResource(R.string.summary_back_home),
                        onClick = onDoneHome,
                        icon = Icons.Outlined.Home,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "summary_done_home_button"
                    )
                }

                item {
                    PilotOutlinedButton(
                        text = if (isExportingAiReport) "Exporting AI Report..." else "Export AI Report",
                        onClick = onExportAiReport,
                        icon = Icons.Outlined.Description,
                        accentBorder = ElectricLime.copy(alpha = 0.6f),
                        contentColor = ElectricLime,
                        enabled = !isExportingAiReport,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "summary_export_ai_report_button"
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

@Composable
private fun SummaryStatBox(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(CharcoalInset)
            .border(1.dp, HairlineBorder, RoundedCornerShape(12.dp))
            .padding(11.dp),
        horizontalAlignment = Alignment.Start
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MutedSlate
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = valueColor
        )
    }
}
