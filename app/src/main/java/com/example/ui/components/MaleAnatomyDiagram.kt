package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.CharcoalBg
import com.example.ui.theme.CharcoalInset
import com.example.ui.theme.CoolLightGray
import com.example.ui.theme.ElectricLime
import com.example.ui.theme.LocalCardBorderColor
import com.example.ui.theme.LocalOutlineWidth
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SlateSurface

private data class MuscleGlowSpot(
    val x: Float,
    val y: Float,
    val radiusFraction: Float,
    val isBack: Boolean
)

private val frontMuscleCoordinates: Map<String, List<MuscleGlowSpot>> = mapOf(
    "chest" to listOf(
        MuscleGlowSpot(0.42f, 0.255f, 0.115f, false),
        MuscleGlowSpot(0.58f, 0.255f, 0.115f, false)
    ),
    "front_delts" to listOf(
        MuscleGlowSpot(0.34f, 0.23f, 0.085f, false),
        MuscleGlowSpot(0.66f, 0.23f, 0.085f, false)
    ),
    "side_delts" to listOf(
        MuscleGlowSpot(0.33f, 0.24f, 0.085f, false),
        MuscleGlowSpot(0.67f, 0.24f, 0.085f, false)
    ),
    "biceps" to listOf(
        MuscleGlowSpot(0.305f, 0.325f, 0.075f, false),
        MuscleGlowSpot(0.695f, 0.325f, 0.075f, false)
    ),
    "abs" to listOf(
        MuscleGlowSpot(0.50f, 0.345f, 0.11f, false),
        MuscleGlowSpot(0.50f, 0.42f, 0.10f, false)
    ),
    "core" to listOf(
        MuscleGlowSpot(0.50f, 0.365f, 0.125f, false)
    ),
    "hips" to listOf(
        MuscleGlowSpot(0.415f, 0.50f, 0.095f, false),
        MuscleGlowSpot(0.585f, 0.50f, 0.095f, false)
    ),
    "quads" to listOf(
        MuscleGlowSpot(0.425f, 0.585f, 0.115f, false),
        MuscleGlowSpot(0.575f, 0.585f, 0.115f, false)
    ),
    "calves" to listOf(
        MuscleGlowSpot(0.415f, 0.775f, 0.085f, false),
        MuscleGlowSpot(0.585f, 0.775f, 0.085f, false)
    )
)

private val backMuscleCoordinates: Map<String, List<MuscleGlowSpot>> = mapOf(
    "upper_back" to listOf(
        MuscleGlowSpot(0.50f, 0.235f, 0.125f, true)
    ),
    "lats" to listOf(
        MuscleGlowSpot(0.42f, 0.31f, 0.115f, true),
        MuscleGlowSpot(0.58f, 0.31f, 0.115f, true)
    ),
    "rear_delts" to listOf(
        MuscleGlowSpot(0.35f, 0.23f, 0.085f, true),
        MuscleGlowSpot(0.65f, 0.23f, 0.085f, true)
    ),
    "side_delts" to listOf(
        MuscleGlowSpot(0.34f, 0.235f, 0.082f, true),
        MuscleGlowSpot(0.66f, 0.235f, 0.082f, true)
    ),
    "triceps" to listOf(
        MuscleGlowSpot(0.31f, 0.325f, 0.075f, true),
        MuscleGlowSpot(0.69f, 0.325f, 0.075f, true)
    ),
    "glutes" to listOf(
        MuscleGlowSpot(0.44f, 0.485f, 0.105f, true),
        MuscleGlowSpot(0.56f, 0.485f, 0.105f, true)
    ),
    "hips" to listOf(
        MuscleGlowSpot(0.42f, 0.495f, 0.095f, true),
        MuscleGlowSpot(0.58f, 0.495f, 0.095f, true)
    ),
    "hamstrings" to listOf(
        MuscleGlowSpot(0.425f, 0.61f, 0.105f, true),
        MuscleGlowSpot(0.575f, 0.61f, 0.105f, true)
    ),
    "calves" to listOf(
        MuscleGlowSpot(0.415f, 0.775f, 0.088f, true),
        MuscleGlowSpot(0.585f, 0.775f, 0.088f, true)
    )
)

/**
 * Studio-grade Stealth Luxury masculine anatomical muscle map using high-resolution
 * anterior & posterior male physique artwork with luminous Electric Lime (#C8F558)
 * primary and Champagne Gold (#D4AF37) synergist muscle illumination overlays.
 * Strictly masculine anatomy only — no feminine views anywhere.
 */
@Composable
fun MaleAnatomyDiagram(
    activeMuscleKeys: Set<String>,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    showFrontBackToggle: Boolean = true
) {
    val orderedKeys = remember(activeMuscleKeys) { activeMuscleKeys.toList() }
    val primaryKey = orderedKeys.firstOrNull()
    val defaultPosterior = activeMuscleKeys.any {
        it in setOf("lats", "upper_back", "rear_delts", "hamstrings", "glutes", "calves", "triceps")
    } && activeMuscleKeys.none {
        it in setOf("chest", "quads", "biceps", "abs")
    }
    var showBack by remember(activeMuscleKeys) { mutableStateOf(defaultPosterior) }
    val outlineWidth = LocalOutlineWidth.current
    val borderColor = LocalCardBorderColor.current
    val descText = "Professional male anatomy muscle map highlighting ${activeMuscleKeys.joinToString(", ")}"

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(SlateSurface)
            .border(outlineWidth, borderColor, RoundedCornerShape(18.dp))
            .padding(14.dp)
            .semantics { contentDescription = descText }
    ) {
        if (showFrontBackToggle) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "ANATOMY SCAN",
                        style = MaterialTheme.typography.labelSmall,
                        color = ChampagneGold
                    )
                    Text(
                        text = stringResource(R.string.exercise_male_anatomy_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = PureWhite
                    )
                }

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(CharcoalBg)
                        .border(1.dp, borderColor, RoundedCornerShape(50))
                        .padding(3.dp)
                ) {
                    val frontSelected = !showBack
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (frontSelected) ElectricLime else Color.Transparent)
                            .clickable { showBack = false }
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                            .testTag("anatomy_toggle_front")
                    ) {
                        Text(
                            text = stringResource(R.string.exercise_anatomy_front),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (frontSelected) CharcoalBg else CoolLightGray
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (showBack) ElectricLime else Color.Transparent)
                            .clickable { showBack = true }
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                            .testTag("anatomy_toggle_back")
                    ) {
                        Text(
                            text = stringResource(R.string.exercise_anatomy_back),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (showBack) CharcoalBg else CoolLightGray
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }

        if (compact) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(CharcoalInset)
                    .border(1.dp, borderColor, RoundedCornerShape(14.dp))
                    .padding(vertical = 8.dp, horizontal = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ProMaleAnatomyView(
                    isBackView = false,
                    activeKeys = orderedKeys,
                    primaryKey = primaryKey,
                    modifier = Modifier
                        .weight(1f)
                        .aspectRatio(0.75f)
                )
                ProMaleAnatomyView(
                    isBackView = true,
                    activeKeys = orderedKeys,
                    primaryKey = primaryKey,
                    modifier = Modifier
                        .weight(1f)
                        .aspectRatio(0.75f)
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(CharcoalInset)
                    .border(1.dp, borderColor, RoundedCornerShape(14.dp))
                    .padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ProMaleAnatomyView(
                    isBackView = showBack,
                    activeKeys = orderedKeys,
                    primaryKey = primaryKey,
                    modifier = Modifier
                        .weight(1.15f)
                        .aspectRatio(0.75f)
                )
                ProMaleAnatomyView(
                    isBackView = !showBack,
                    activeKeys = orderedKeys,
                    primaryKey = primaryKey,
                    modifier = Modifier
                        .weight(0.85f)
                        .aspectRatio(0.75f)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LegendItem("Primary Target", ElectricLime)
            LegendItem("Synergist", ChampagneGold)
        }
    }
}

@Composable
private fun LegendItem(label: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = CoolLightGray
        )
    }
}

@Composable
private fun ProMaleAnatomyView(
    isBackView: Boolean,
    activeKeys: List<String>,
    primaryKey: String?,
    modifier: Modifier = Modifier
) {
    val drawableId = if (isBackView) {
        R.drawable.img_male_anatomy_back_1798221624096
    } else {
        R.drawable.img_male_anatomy_front_1798221627093
    }
    val coordMap = if (isBackView) backMuscleCoordinates else frontMuscleCoordinates

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(CharcoalBg)
    ) {
        Image(
            painter = painterResource(id = drawableId),
            contentDescription = if (isBackView) "Posterior male anatomy" else "Anterior male anatomy",
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize()
        )

        // Luminous WHOOP/Equinox muscle activation overlays
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            activeKeys.forEach { key ->
                val spots = coordMap[key.lowercase()].orEmpty()
                val isPrimary = key == primaryKey
                val glowColor = if (isPrimary) ElectricLime else ChampagneGold

                spots.forEach { spot ->
                    val center = Offset(w * spot.x, h * spot.y)
                    val radius = (minOf(w, h) * spot.radiusFraction * 1.45f).coerceAtLeast(12f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                glowColor.copy(alpha = if (isPrimary) 0.72f else 0.56f),
                                glowColor.copy(alpha = if (isPrimary) 0.30f else 0.20f),
                                Color.Transparent
                            ),
                            center = center,
                            radius = radius
                        ),
                        radius = radius,
                        center = center,
                        blendMode = BlendMode.Screen
                    )
                    // Precision targeting core dot
                    drawCircle(
                        color = glowColor.copy(alpha = 0.92f),
                        radius = 3.dp.toPx(),
                        center = center
                    )
                }
            }
        }

        // Subtle view micro-label
        Text(
            text = if (isBackView) "POSTERIOR" else "ANTERIOR",
            style = MaterialTheme.typography.labelSmall,
            color = MutedSlate,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 4.dp)
        )
    }
}
