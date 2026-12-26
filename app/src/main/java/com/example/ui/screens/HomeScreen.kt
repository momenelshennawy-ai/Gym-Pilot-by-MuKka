package com.example.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.GymPilotUiState
import com.example.ui.components.MaleAnatomyDiagram
import com.example.ui.components.MusclePill
import com.example.ui.components.PilotCard
import com.example.ui.components.PilotPrimaryButton
import com.example.ui.components.SafetyFormFooter
import com.example.ui.components.formatShortDate
import com.example.ui.components.formatWeight
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ChampagneGoldDim
import com.example.ui.theme.CharcoalBg
import com.example.ui.theme.CharcoalInset
import com.example.ui.theme.CoolLightGray
import com.example.ui.theme.ElectricLime
import com.example.ui.theme.ElectricLimeDim
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.LocalCardBorderColor
import com.example.ui.theme.LocalOutlineWidth
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.dayAccentColor

@Composable
fun HomeScreen(
    uiState: GymPilotUiState,
    onStartOrResumeDay: (String) -> Unit,
    onOpenDaysTab: () -> Unit,
    onOpenProgressTab: () -> Unit,
    onOpenSessionSummary: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeSession = uiState.activeSession
    val lastCompleted = uiState.lastCompletedSession
    val suggestedDay = uiState.suggestedNextDay ?: uiState.days.firstOrNull()
    val plankWeek = uiState.settings.effectivePlankWeek()
    val plankTarget = uiState.settings.effectivePlankTargetSeconds()
    val outlineWidth = LocalOutlineWidth.current
    val borderColor = LocalCardBorderColor.current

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
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // 1. Stealth Luxury Brand Header with Official Uploaded Logo
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_brand_logo),
                            contentDescription = "Pilot by Mukka logo",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color.Black)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "PERSONAL TRAINING",
                                style = MaterialTheme.typography.labelSmall,
                                color = ChampagneGold
                            )
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.headlineSmall,
                                color = PureWhite
                            )
                        }
                    }
                    MusclePill(
                        label = stringResource(R.string.home_plank_target_chip, plankWeek, plankTarget),
                        backgroundColor = ChampagneGoldDim,
                        textColor = ChampagneGold,
                        borderColor = ChampagneGold.copy(alpha = 0.45f)
                    )
                }
            }

            // 2. Featured Hero Workout Card (Dark Luxury Photo + Glassmorphism Gradient + Lime Pill START)
            item {
                val heroDay = if (activeSession != null) {
                    uiState.dayById(activeSession.dayId)
                } else {
                    suggestedDay
                }
                val exCount = heroDay?.let { uiState.exercisesForDay(it.id).size } ?: 6
                val grpCount = heroDay?.let { uiState.groupsForDay(it.id).size } ?: 3

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(SlateSurface)
                        .border(outlineWidth, borderColor, RoundedCornerShape(20.dp))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_hero_gym_stealth_1798221625709),
                        contentDescription = "Featured workout gym atmosphere",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize()
                    )

                    // Dramatic dark glassmorphism overlay gradient
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.verticalGradient(
                                    0.0f to CharcoalBg.copy(alpha = 0.48f),
                                    0.45f to CharcoalBg.copy(alpha = 0.78f),
                                    1.0f to CharcoalBg.copy(alpha = 0.96f)
                                )
                            )
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (activeSession != null) "SESSION IN PROGRESS" else "TODAY'S WORKOUT",
                                style = MaterialTheme.typography.labelMedium,
                                color = ElectricLime
                            )
                            if (lastCompleted != null) {
                                val lastDay = uiState.dayById(lastCompleted.dayId)
                                MusclePill(
                                    label = "LAST: ${lastDay?.subtitle?.uppercase() ?: ""}",
                                    backgroundColor = CharcoalBg.copy(alpha = 0.72f),
                                    textColor = ChampagneGold,
                                    borderColor = ChampagneGold.copy(alpha = 0.45f)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(18.dp))

                        Text(
                            text = if (heroDay != null) "${heroDay.subtitle} — ${heroDay.title}" else "Day 1 — Chest & Back",
                            style = MaterialTheme.typography.displaySmall,
                            color = PureWhite
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        if (activeSession != null && heroDay != null) {
                            val groups = uiState.groupsForDay(heroDay.id)
                            val doneGroups = groups.count { uiState.isGroupCompleteInSession(activeSession.id, it) }
                            val setsCount = uiState.setLogsForSession(activeSession.id).count { it.completed }
                            Text(
                                text = stringResource(R.string.day_overview_progress, doneGroups, groups.size, setsCount),
                                style = MaterialTheme.typography.bodyMedium,
                                color = CoolLightGray
                            )
                        } else {
                            Text(
                                text = "${stringResource(R.string.days_exercises_count, exCount)}  •  ${stringResource(R.string.days_groups_count, grpCount)}  •  Plank ${plankTarget}s",
                                style = MaterialTheme.typography.bodyMedium,
                                color = CoolLightGray
                            )
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        PilotPrimaryButton(
                            text = if (activeSession != null) {
                                stringResource(R.string.home_continue_workout).uppercase()
                            } else {
                                "START"
                            },
                            onClick = { heroDay?.let { onStartOrResumeDay(it.id) } },
                            icon = Icons.Rounded.PlayArrow,
                            containerColor = ElectricLime,
                            contentColor = CharcoalBg,
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "home_continue_workout_button"
                        )
                    }
                }
            }

            // 3. Key Hero Metrics Strip (Tabular Bold Numbers)
            item {
                val totalSessions = uiState.completedSessions.size
                val totalCompletedSets = uiState.setLogs.count { it.completed }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    PilotCard(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(16.dp),
                        onClick = onOpenProgressTab
                    ) {
                        Text(
                            text = "SESSIONS LOGGED",
                            style = MaterialTheme.typography.labelSmall,
                            color = CoolLightGray
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = totalSessions.toString(),
                                style = MaterialTheme.typography.displaySmall,
                                color = PureWhite
                            )
                            Text(
                                text = "$totalCompletedSets sets",
                                style = MaterialTheme.typography.bodySmall,
                                color = ElectricLime,
                                modifier = Modifier.padding(bottom = 5.dp)
                            )
                        }
                    }

                    PilotCard(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(16.dp),
                        onClick = onOpenDaysTab
                    ) {
                        Text(
                            text = "PLANK TARGET",
                            style = MaterialTheme.typography.labelSmall,
                            color = ChampagneGold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "${plankTarget}s",
                                style = MaterialTheme.typography.displaySmall,
                                color = PureWhite
                            )
                            Text(
                                text = "Week $plankWeek",
                                style = MaterialTheme.typography.bodySmall,
                                color = CoolLightGray,
                                modifier = Modifier.padding(bottom = 5.dp)
                            )
                        }
                    }
                }
            }

            // 4. Free Choice of Day 1, Day 2, or Day 3
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.home_choose_any_day),
                            style = MaterialTheme.typography.titleLarge,
                            color = PureWhite
                        )
                        Text(
                            text = "ALL DAYS →",
                            style = MaterialTheme.typography.labelMedium,
                            color = ElectricLime,
                            modifier = Modifier
                                .clickable { onOpenDaysTab() }
                                .padding(vertical = 4.dp)
                                .testTag("home_all_days_badge")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        uiState.days.forEach { day ->
                            val isSuggested = suggestedDay?.id == day.id
                            val lastDate = uiState.lastCompletedDateForDay(day.id)
                            val exCount = uiState.exercisesForDay(day.id).size
                            val accent = dayAccentColor(day.id)
                            PilotCard(
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("home_day_card_${day.id}"),
                                borderColorOverride = if (isSuggested) ElectricLime.copy(alpha = 0.55f) else null,
                                accentStripColor = accent,
                                contentPadding = PaddingValues(13.dp),
                                onClick = { onStartOrResumeDay(day.id) }
                            ) {
                                Text(
                                    text = day.subtitle.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSuggested) ElectricLime else CoolLightGray
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = day.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = PureWhite,
                                    maxLines = 2
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "$exCount exercises",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MutedSlate
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                if (isSuggested) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .background(ElectricLimeDim)
                                            .border(1.dp, ElectricLime.copy(alpha = 0.45f), RoundedCornerShape(50))
                                            .padding(horizontal = 8.dp, vertical = 3.dp)
                                    ) {
                                        Text(
                                            text = "NEXT",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ElectricLime
                                        )
                                    }
                                } else {
                                    Text(
                                        text = if (lastDate != null) formatShortDate(lastDate) else "Ready",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MutedSlate,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 5. Compact Recent Workout History Preview
            item {
                PilotCard(
                    modifier = Modifier.testTag("home_recent_history_card"),
                    onClick = {
                        if (lastCompleted != null) {
                            onOpenSessionSummary(lastCompleted.id)
                        } else {
                            onOpenDaysTab()
                        }
                    }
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
                            Icon(
                                imageVector = Icons.Outlined.History,
                                contentDescription = null,
                                tint = ChampagneGold,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = stringResource(R.string.home_recent_history),
                                style = MaterialTheme.typography.titleLarge,
                                color = PureWhite
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = stringResource(R.string.home_open_details),
                            tint = CoolLightGray,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    if (lastCompleted == null) {
                        Text(
                            text = stringResource(R.string.home_no_workouts_yet),
                            style = MaterialTheme.typography.titleMedium,
                            color = PureWhite
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.home_no_workouts_tip),
                            style = MaterialTheme.typography.bodyMedium,
                            color = CoolLightGray
                        )
                    } else {
                        val lastDay = uiState.dayById(lastCompleted.dayId)
                        val sessionLogs = uiState.setLogsForSession(lastCompleted.id).filter { it.completed }
                        val logsByEx = sessionLogs.groupBy { it.exerciseId }
                        val plank = uiState.plankForSession(lastCompleted.id)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${lastDay?.subtitle ?: ""} — ${lastDay?.title ?: ""}",
                                style = MaterialTheme.typography.titleMedium,
                                color = PureWhite
                            )
                            Text(
                                text = formatShortDate(lastCompleted.completedAt),
                                style = MaterialTheme.typography.labelMedium,
                                color = CoolLightGray
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        HorizontalDivider(color = HairlineBorder)
                        Spacer(modifier = Modifier.height(8.dp))

                        logsByEx.entries.take(4).forEach { (exId, logs) ->
                            val ex = uiState.exerciseById(exId)
                            val maxW = logs.maxOfOrNull { it.weight } ?: 0.0
                            val unit = logs.firstOrNull()?.unit ?: uiState.settings.defaultUnit
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = ex?.name ?: exId,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = CoolLightGray,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "${logs.size}×  ${formatWeight(maxW, unit)}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = PureWhite
                                )
                            }
                        }

                        if (plank != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(CharcoalInset)
                                    .border(1.dp, HairlineBorder, RoundedCornerShape(10.dp))
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Timer,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp),
                                    tint = ChampagneGold
                                )
                                Text(
                                    text = "Plank Week ${plank.weekNumber}: ${plank.completedSeconds}s completed",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ChampagneGold
                                )
                            }
                        }
                    }
                }
            }

            // 6. Pro Male Body Progress Dashboard Card
            item {
                val trainedKeys = uiState.recentTrainedMuscleKeys()
                PilotCard(
                    modifier = Modifier.testTag("home_body_progress_card"),
                    onClick = onOpenProgressTab
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.FitnessCenter,
                                contentDescription = null,
                                tint = ElectricLime,
                                modifier = Modifier.size(20.dp)
                            )
                            Column {
                                Text(
                                    text = stringResource(R.string.home_body_progress),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = PureWhite
                                )
                                Text(
                                    text = "${trainedKeys.size} muscle zones recently activated",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CoolLightGray
                                )
                            }
                        }
                        MusclePill(
                            label = stringResource(R.string.home_open_details),
                            backgroundColor = SlateElevated,
                            textColor = ElectricLime,
                            borderColor = ElectricLime.copy(alpha = 0.35f)
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    MaleAnatomyDiagram(
                        activeMuscleKeys = trainedKeys.ifEmpty { setOf("chest", "lats", "front_delts", "quads") },
                        compact = true,
                        showFrontBackToggle = false
                    )

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Bolt,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                            tint = MutedSlate
                        )
                        Text(
                            text = stringResource(R.string.personal_records_label),
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedSlate
                        )
                    }
                }
            }

            item {
                SafetyFormFooter()
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}
