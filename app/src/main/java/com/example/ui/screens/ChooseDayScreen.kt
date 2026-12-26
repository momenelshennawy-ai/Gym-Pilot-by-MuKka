package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.GymPilotUiState
import com.example.ui.components.MusclePill
import com.example.ui.components.PilotCard
import com.example.ui.components.PilotPrimaryButton
import com.example.ui.components.SafetyFormFooter
import com.example.ui.components.formatShortDate
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ChampagneGoldDim
import com.example.ui.theme.CharcoalBg
import com.example.ui.theme.CoolLightGray
import com.example.ui.theme.ElectricLime
import com.example.ui.theme.ElectricLimeDim
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.dayAccentColor

@Composable
fun ChooseDayScreen(
    uiState: GymPilotUiState,
    onSelectDay: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val suggestedDay = uiState.suggestedNextDay
    val activeSession = uiState.activeSession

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
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "3-DAY SPLIT",
                        style = MaterialTheme.typography.labelSmall,
                        color = ChampagneGold
                    )
                    Text(
                        text = stringResource(R.string.days_title),
                        style = MaterialTheme.typography.headlineLarge,
                        color = PureWhite
                    )
                    Text(
                        text = stringResource(R.string.days_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = CoolLightGray
                    )
                }
            }

            if (suggestedDay != null && uiState.lastCompletedSession != null) {
                item {
                    MusclePill(
                        label = stringResource(
                            R.string.home_suggested_next,
                            "${suggestedDay.subtitle} — ${suggestedDay.title}"
                        ),
                        backgroundColor = ElectricLimeDim,
                        textColor = ElectricLime,
                        borderColor = ElectricLime.copy(alpha = 0.4f)
                    )
                }
            }

            items(uiState.days, key = { it.id }) { day ->
                val exercises = uiState.exercisesForDay(day.id)
                val groups = uiState.groupsForDay(day.id)
                val lastCompleted = uiState.lastCompletedDateForDay(day.id)
                val isActive = activeSession?.dayId == day.id
                val isSuggested = suggestedDay?.id == day.id
                val accent = dayAccentColor(day.id)

                PilotCard(
                    modifier = Modifier.testTag("choose_day_card_${day.id}"),
                    borderColorOverride = when {
                        isActive -> ElectricLime.copy(alpha = 0.65f)
                        isSuggested -> ChampagneGold.copy(alpha = 0.50f)
                        else -> null
                    },
                    accentStripColor = accent,
                    onClick = { onSelectDay(day.id) }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = day.subtitle.uppercase(),
                                style = MaterialTheme.typography.labelMedium,
                                color = accent
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = day.title,
                                style = MaterialTheme.typography.headlineMedium,
                                color = PureWhite
                            )
                        }
                        when {
                            isActive -> MusclePill(
                                label = stringResource(R.string.days_in_progress).uppercase(),
                                backgroundColor = ElectricLimeDim,
                                textColor = ElectricLime,
                                borderColor = ElectricLime.copy(alpha = 0.45f)
                            )
                            isSuggested && uiState.lastCompletedSession != null -> MusclePill(
                                label = "SUGGESTED NEXT",
                                backgroundColor = ChampagneGoldDim,
                                textColor = ChampagneGold,
                                borderColor = ChampagneGold.copy(alpha = 0.45f)
                            )
                            lastCompleted != null -> Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = stringResource(R.string.days_completed),
                                tint = ElectricLime
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MusclePill(
                            label = stringResource(R.string.days_exercises_count, exercises.size),
                            backgroundColor = SlateElevated,
                            textColor = CoolLightGray
                        )
                        MusclePill(
                            label = stringResource(R.string.days_groups_count, groups.size),
                            backgroundColor = SlateElevated,
                            textColor = CoolLightGray
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider(color = HairlineBorder)
                    Spacer(modifier = Modifier.height(10.dp))

                    exercises.forEach { ex ->
                        Text(
                            text = "${ex.order}.  ${ex.name}",
                            style = MaterialTheme.typography.bodySmall,
                            color = CoolLightGray
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (lastCompleted != null) {
                                stringResource(R.string.days_last_done, formatShortDate(lastCompleted))
                            } else {
                                stringResource(R.string.days_never_done)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedSlate
                        )
                        PilotPrimaryButton(
                            text = if (isActive) {
                                stringResource(R.string.home_continue_workout)
                            } else {
                                "START"
                            },
                            onClick = { onSelectDay(day.id) },
                            icon = Icons.Rounded.PlayArrow,
                            containerColor = if (isSuggested || isActive) ElectricLime else PureWhite,
                            contentColor = CharcoalBg,
                            testTag = "start_day_btn_${day.id}"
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
