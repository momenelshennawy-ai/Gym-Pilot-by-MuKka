package com.example.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.CountdownTimerState
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ChampagneGoldDim
import com.example.ui.theme.CharcoalBg
import com.example.ui.theme.CharcoalInset
import com.example.ui.theme.CoolLightGray
import com.example.ui.theme.ElectricLime
import com.example.ui.theme.ElectricLimeDim
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.PureWhite

private fun Context.findActivity(): Activity? {
    var ctx: Context? = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

/**
 * Keeps the screen awake ONLY while [keepAwake] is true.
 * Guarantees FLAG_KEEP_SCREEN_ON is cleared immediately on completion, skip, pause, or screen exit.
 */
@Composable
fun KeepScreenOnWhileActive(keepAwake: Boolean) {
    val context = LocalContext.current
    DisposableEffect(context, keepAwake) {
        val window = context.findActivity()?.window
        if (keepAwake) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
}

/**
 * Full-bleed pure black launch splash preserving the uploaded Pilot by Mukka logo seamlessly.
 */
@Composable
fun BrandSplashScreen(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_brand_logo),
            contentDescription = "Pilot by Mukka logo",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .size(280.dp)
                .padding(16.dp)
        )
    }
}

/**
 * Dedicated independent 40-second Between-Set Plank Timer Card.
 * Separate from the end-of-workout weekly progressive plank finisher.
 */
@Composable
fun BetweenSetPlankCard(
    timer: CountdownTimerState,
    defaultSeconds: Int,
    contextLabel: String,
    onAdjustDuration: (Int) -> Unit,
    onStart: () -> Unit,
    onSkip: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    headerLabel: String = "BETWEEN-SET PLANK",
    completedHeadline: String = "Plank Complete!",
    continueLabel: String = "CONTINUE TO NEXT SET"
) {
    // Keep screen awake STRICTLY while timer is actively running
    KeepScreenOnWhileActive(keepAwake = timer.isRunning)

    PilotCard(
        modifier = modifier.testTag("between_set_plank_card"),
        borderColorOverride = if (timer.isCompleted) ElectricLime.copy(alpha = 0.65f) else ChampagneGold.copy(alpha = 0.6f),
        accentStripColor = if (timer.isCompleted) ElectricLime else ChampagneGold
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
                    imageVector = Icons.Outlined.Timer,
                    contentDescription = null,
                    tint = ChampagneGold,
                    modifier = Modifier.size(20.dp)
                )
                Column {
                    Text(
                        text = headerLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = ChampagneGold
                    )
                    Text(
                        text = contextLabel,
                        style = MaterialTheme.typography.titleSmall,
                        color = PureWhite
                    )
                }
            }
            if (!timer.isRunning && !timer.isCompleted) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(
                        onClick = { onAdjustDuration((defaultSeconds - 5).coerceAtLeast(10)) },
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(CharcoalInset)
                            .border(1.dp, HairlineBorder, RoundedCornerShape(10.dp))
                            .testTag("bsp_minus_button")
                    ) {
                        Icon(Icons.Rounded.Remove, contentDescription = "Decrease duration", tint = PureWhite)
                    }
                    Text(
                        text = "${defaultSeconds}s",
                        style = MaterialTheme.typography.titleSmall,
                        color = ChampagneGold,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    IconButton(
                        onClick = { onAdjustDuration((defaultSeconds + 5).coerceAtMost(180)) },
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(CharcoalInset)
                            .border(1.dp, HairlineBorder, RoundedCornerShape(10.dp))
                            .testTag("bsp_plus_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Increase duration", tint = PureWhite)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(if (timer.isCompleted) ElectricLimeDim else CharcoalInset)
                .border(
                    1.dp,
                    if (timer.isCompleted) ElectricLime.copy(alpha = 0.5f) else HairlineBorder,
                    RoundedCornerShape(14.dp)
                )
                .padding(vertical = 18.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "${if (timer.isRunning || timer.isPaused || timer.isCompleted) timer.remainingSeconds else defaultSeconds}s",
                    style = MaterialTheme.typography.displayMedium,
                    color = if (timer.isCompleted) ElectricLime else PureWhite,
                    modifier = Modifier.testTag("bsp_timer_digits")
                )
                Text(
                    text = when {
                        timer.isCompleted -> completedHeadline
                        timer.isRunning -> "HOLD • SCREEN STAYS AWAKE"
                        else -> "Independent ${defaultSeconds}s recovery plank (editable)"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (timer.isCompleted) ElectricLime else CoolLightGray
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (timer.isCompleted) {
            PilotPrimaryButton(
                text = continueLabel,
                onClick = onDismiss,
                icon = Icons.Rounded.CheckCircle,
                containerColor = ElectricLime,
                contentColor = CharcoalBg,
                modifier = Modifier.fillMaxWidth(),
                testTag = "bsp_continue_button"
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!timer.isRunning) {
                    PilotPrimaryButton(
                        text = "START PLANK",
                        onClick = onStart,
                        icon = Icons.Rounded.PlayArrow,
                        containerColor = ChampagneGold,
                        contentColor = CharcoalBg,
                        modifier = Modifier.weight(1f),
                        testTag = "bsp_start_button"
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .clip(RoundedCornerShape(50))
                            .background(ChampagneGoldDim)
                            .border(1.dp, ChampagneGold.copy(alpha = 0.5f), RoundedCornerShape(50)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "ACTIVE...",
                            style = MaterialTheme.typography.labelLarge,
                            color = ChampagneGold
                        )
                    }
                }
                PilotOutlinedButton(
                    text = "SKIP",
                    onClick = onSkip,
                    icon = Icons.Rounded.SkipNext,
                    contentColor = CoolLightGray,
                    modifier = Modifier.width(120.dp),
                    testTag = "bsp_skip_button"
                )
            }
        }
    }
}
