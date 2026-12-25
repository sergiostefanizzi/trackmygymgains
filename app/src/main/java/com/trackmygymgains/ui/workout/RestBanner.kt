package com.trackmygymgains.ui.workout

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.ZeroCornerSize
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.trackmygymgains.R
import com.trackmygymgains.timer.RestTimerState
import com.trackmygymgains.ui.common.formatRest

/**
 * Bottom banner shown while the rest timer is Running or Finished; nothing when Idle.
 * With the keyboard open it shrinks to one line, so that the fields stay usable.
 */
@Composable
internal fun RestBanner(
    state: RestTimerState,
    compact: Boolean,
    onAdjust: (Int) -> Unit,
    onSkip: () -> Unit,
    onFinishedShown: () -> Unit,
) {
    when (state) {
        RestTimerState.Idle -> Unit
        is RestTimerState.Running -> BannerSurface(finished = false) {
            if (compact) {
                CompactRow {
                    RestTime(state.remainingSeconds, compact = true, Modifier.weight(1f))
                    SkipButton(onSkip)
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    RestTime(state.remainingSeconds, compact = false)
                    state.label?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).testTag(WorkoutTags.REST_LABEL),
                        )
                    }
                }
                val progress by animateFloatAsState(
                    targetValue = (state.remainingMillis / (state.totalSeconds * 1000f)).coerceIn(0f, 1f),
                    label = "restProgress",
                )
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { onAdjust(-15) },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag(WorkoutTags.REST_MINUS),
                    ) { Text(stringResource(R.string.workout_rest_minus)) }
                    OutlinedButton(
                        onClick = { onAdjust(15) },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag(WorkoutTags.REST_PLUS),
                    ) { Text(stringResource(R.string.workout_rest_plus)) }
                    SkipButton(onSkip, Modifier.weight(1f))
                }
            }
        }
        is RestTimerState.Finished -> BannerSurface(finished = true) {
            val title: @Composable (Modifier) -> Unit = { modifier ->
                Text(
                    stringResource(R.string.workout_rest_finished),
                    style = if (compact) {
                        MaterialTheme.typography.titleMedium
                    } else {
                        MaterialTheme.typography.headlineSmall
                    },
                    modifier = modifier.testTag(WorkoutTags.REST_FINISHED),
                )
            }
            val stop: @Composable (Modifier) -> Unit = { modifier ->
                Button(
                    onClick = onFinishedShown,
                    modifier = modifier.testTag(WorkoutTags.REST_STOP),
                ) { Text(stringResource(R.string.workout_rest_stop), style = MaterialTheme.typography.titleMedium) }
            }
            if (compact) {
                CompactRow {
                    title(Modifier.weight(1f))
                    stop(Modifier.heightIn(min = 48.dp))
                }
            } else {
                title(Modifier)
                stop(Modifier.fillMaxWidth().heightIn(min = 56.dp))
            }
        }
    }
}

@Composable
private fun BannerSurface(finished: Boolean, content: @Composable () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        color = if (finished) colors.primaryContainer else colors.surfaceContainerHigh,
        contentColor = if (finished) colors.onPrimaryContainer else colors.onSurface,
        shape = MaterialTheme.shapes.large.copy(bottomStart = ZeroCornerSize, bottomEnd = ZeroCornerSize),
        shadowElevation = 6.dp,
        modifier = Modifier.fillMaxWidth().testTag(WorkoutTags.REST_BANNER),
    ) {
        Column(
            Modifier.animateContentSize().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) { content() }
    }
}

@Composable
private fun CompactRow(content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        content = content,
    )
}

@Composable
private fun RestTime(seconds: Int, compact: Boolean, modifier: Modifier = Modifier) {
    Text(
        formatRest(seconds),
        style = if (compact) MaterialTheme.typography.displaySmall else MaterialTheme.typography.displayMedium,
        modifier = modifier.testTag(WorkoutTags.REST_TIME),
    )
}

@Composable
private fun SkipButton(onSkip: () -> Unit, modifier: Modifier = Modifier) {
    Button(
        onClick = onSkip,
        modifier = modifier.heightIn(min = 48.dp).testTag(WorkoutTags.REST_SKIP),
    ) { Text(stringResource(R.string.workout_rest_skip)) }
}
