package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Tonality
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.CharcoalBg
import com.example.ui.theme.CharcoalInset
import com.example.ui.theme.CoolLightGray
import com.example.ui.theme.ElectricLime
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.LocalCardBorderColor
import com.example.ui.theme.LocalOutlineWidth
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.SlateSurface
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Displays the user's preserved exercise reference PNG from Android assets with
 * ContentScale.Fit (never altering the underlying file or cropping proportions)
 * styled with a dramatic Stealth Luxury dark editorial mood filter and vignette.
 * Optionally includes a subtle toggle to inspect the ungraded original image.
 */
@Composable
fun UntouchedExerciseImage(
    assetPath: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
    maxHeight: Dp = 280.dp,
    dramaticMoodDefault: Boolean = true,
    allowMoodToggle: Boolean = false
) {
    val context = LocalContext.current
    val outlineWidth = LocalOutlineWidth.current
    val borderColor = LocalCardBorderColor.current
    var dramaticMood by remember { mutableStateOf(dramaticMoodDefault) }

    // Dramatic Equinox/WHOOP moody contrast + cool slate grading matrix
    val dramaticColorFilter = remember {
        val contrast = 1.14f
        val brightness = -20f
        val matrix = ColorMatrix(
            floatArrayOf(
                contrast * 0.94f, 0.04f, 0.02f, 0f, brightness,
                0.02f, contrast * 0.96f, 0.02f, 0f, brightness,
                0.02f, 0.03f, contrast * 1.00f, 0f, brightness + 4f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        ColorFilter.colorMatrix(matrix)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(CharcoalInset)
            .border(outlineWidth, borderColor, RoundedCornerShape(16.dp)),
        contentAlignment = Alignment.Center
    ) {
        AsyncImage(
            model = ImageRequest.Builder(context)
                .data("file:///android_asset/$assetPath")
                .crossfade(false)
                .build(),
            contentDescription = contentDescription,
            contentScale = ContentScale.Fit,
            colorFilter = if (dramaticMood) dramaticColorFilter else null,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 96.dp, max = maxHeight)
                .clip(RoundedCornerShape(14.dp))
        )

        if (dramaticMood) {
            // Subtle dark editorial vignette & luxury rim shadow
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to CharcoalBg.copy(alpha = 0.28f),
                            0.25f to Color.Transparent,
                            0.72f to Color.Transparent,
                            1.0f to CharcoalBg.copy(alpha = 0.55f)
                        )
                    )
            )
        }

        if (allowMoodToggle) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(10.dp)
                    .clip(RoundedCornerShape(50))
                    .background(CharcoalBg.copy(alpha = 0.82f))
                    .border(1.dp, HairlineBorder, RoundedCornerShape(50))
                    .clickable { dramaticMood = !dramaticMood }
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Tonality,
                    contentDescription = "Toggle dramatic mood filter",
                    tint = if (dramaticMood) ElectricLime else CoolLightGray,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = if (dramaticMood) "STEALTH" else "RAW",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (dramaticMood) ElectricLime else PureWhite
                )
            }
        }
    }
}

/**
 * Stealth Luxury Dark Mode Card: Deep Slate Gray (#1A1D24) with subtle 1dp hairline border (#262A34)
 * and refined 18dp rounded corners.
 */
@Composable
fun PilotCard(
    modifier: Modifier = Modifier,
    backgroundColor: Color = SlateSurface,
    borderColorOverride: Color? = null,
    accentStripColor: Color? = null,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(18.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val outlineWidth = LocalOutlineWidth.current
    val borderColor = borderColorOverride ?: LocalCardBorderColor.current
    val shape = RoundedCornerShape(18.dp)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
            ),
        shape = shape,
        color = backgroundColor,
        border = BorderStroke(outlineWidth, borderColor)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (accentStripColor != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    accentStripColor,
                                    accentStripColor.copy(alpha = 0.25f),
                                    Color.Transparent
                                )
                            )
                        )
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(contentPadding),
                content = content
            )
        }
    }
}

/**
 * Full-contrast pill-shaped CTA button: Muted Electric Lime (#C8F558) with Matte Charcoal (#0F1115) text.
 */
@Composable
fun PilotPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = ElectricLime,
    contentColor: Color = CharcoalBg,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    testTag: String? = null
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .heightIn(min = 52.dp)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        shape = RoundedCornerShape(50),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
            disabledContainerColor = SlateElevated,
            disabledContentColor = MutedSlate
        ),
        contentPadding = PaddingValues(horizontal = 22.dp, vertical = 13.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(19.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold
        )
    }
}

/**
 * Subtle outlined secondary pill button on dark luxury surfaces.
 */
@Composable
fun PilotOutlinedButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    accentBorder: Color? = null,
    contentColor: Color = PureWhite,
    enabled: Boolean = true,
    testTag: String? = null
) {
    val outlineWidth = LocalOutlineWidth.current
    val borderColor = accentBorder ?: LocalCardBorderColor.current
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .heightIn(min = 48.dp)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        shape = RoundedCornerShape(50),
        border = BorderStroke(outlineWidth, borderColor),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = CharcoalInset.copy(alpha = 0.65f),
            contentColor = contentColor,
            disabledContentColor = MutedSlate
        ),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(17.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold
        )
    }
}

/**
 * Sleek luxury status / muscle pill with refined translucent tint and hairline border.
 */
@Composable
fun MusclePill(
    label: String,
    backgroundColor: Color = SlateElevated,
    modifier: Modifier = Modifier,
    textColor: Color = PureWhite,
    borderColor: Color = HairlineBorder
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(backgroundColor)
            .border(1.dp, borderColor, RoundedCornerShape(50))
            .padding(horizontal = 11.dp, vertical = 5.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = textColor,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
fun stealthTextFieldColors(): TextFieldColors = OutlinedTextFieldDefaults.colors(
    focusedTextColor = PureWhite,
    unfocusedTextColor = PureWhite,
    focusedContainerColor = CharcoalInset,
    unfocusedContainerColor = CharcoalInset,
    focusedBorderColor = ElectricLime,
    unfocusedBorderColor = HairlineBorder,
    focusedLabelColor = ElectricLime,
    unfocusedLabelColor = CoolLightGray,
    cursorColor = ElectricLime,
    focusedPlaceholderColor = MutedSlate,
    unfocusedPlaceholderColor = MutedSlate
)

@Composable
fun SafetyFormFooter(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(CharcoalInset)
            .border(1.dp, HairlineBorder, RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Outlined.Shield,
            contentDescription = null,
            tint = ChampagneGold,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = stringResource(R.string.safety_note),
            style = MaterialTheme.typography.bodySmall,
            color = CoolLightGray
        )
    }
}

fun formatShortDate(epochMillis: Long?): String {
    if (epochMillis == null || epochMillis <= 0L) return "—"
    return SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(epochMillis))
}

fun formatShortDateTime(epochMillis: Long?): String {
    if (epochMillis == null || epochMillis <= 0L) return "—"
    return SimpleDateFormat("MMM d • HH:mm", Locale.getDefault()).format(Date(epochMillis))
}

fun formatDurationMinutes(startMillis: Long, endMillis: Long?): String {
    val end = endMillis ?: System.currentTimeMillis()
    val totalSec = ((end - startMillis) / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return if (min > 0) "${min}m ${sec}s" else "${sec}s"
}

fun formatWeight(weight: Double, unit: String): String {
    val formatted = if (weight % 1.0 == 0.0) weight.toInt().toString() else String.format(Locale.US, "%.1f", weight)
    return "$formatted $unit"
}
