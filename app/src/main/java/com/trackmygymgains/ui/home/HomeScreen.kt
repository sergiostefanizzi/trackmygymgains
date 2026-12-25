package com.trackmygymgains.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.trackmygymgains.R
import com.trackmygymgains.data.repo.WorkoutDay
import com.trackmygymgains.ui.common.NoPlanContent
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

object HomeTags {
    const val LOADING = "home_loading"
    const val OPEN_SESSION = "home_open_session"
    const val RESUME = "home_resume"
    const val START_DISABLED_HINT = "home_start_disabled_hint"

    fun startTag(dayId: Long) = "home_start_$dayId"

    fun dayTag(dayId: Long) = "home_day_$dayId"
}

/** Stateful wrapper around [HomeScreen]. */
@Composable
fun HomeRoute(
    onImport: () -> Unit,
    onOpenWorkout: () -> Unit,
    onOpenDay: (dayId: Long) -> Unit,
    viewModel: HomeViewModel = viewModel(factory = HomeViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) {
        viewModel.sessionStarted.collect { onOpenWorkout() }
    }
    HomeScreen(
        state = state,
        onImport = onImport,
        onStartDay = viewModel::startWorkout,
        onOpenDay = onOpenDay,
        onResumeSession = onOpenWorkout,
    )
}

/** Clock time (HH:mm) in the device zone, used for "iniziato alle HH:mm". */
internal fun formatStartTime(epochMillis: Long): String =
    Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("HH:mm"))

/** Stateless root of the plan section: plan name, "in corso" card and one card per day. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: HomeUiState,
    onImport: () -> Unit,
    onStartDay: (dayId: Long) -> Unit,
    onOpenDay: (dayId: Long) -> Unit,
    onResumeSession: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text((state as? HomeUiState.Content)?.plan?.name ?: stringResource(R.string.nav_plan))
                },
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (state) {
                is HomeUiState.Content -> {
                    val open = state.openSession
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (open != null) {
                            item(key = "open_session") {
                                OpenSessionCard(open = open, onResume = onResumeSession)
                            }
                            item(key = "start_disabled_hint") {
                                Text(
                                    stringResource(R.string.home_start_disabled_hint),
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.testTag(HomeTags.START_DISABLED_HINT),
                                )
                            }
                        }
                        items(state.plan.days, key = { it.id }) { day ->
                            DayCard(
                                day = day,
                                startEnabled = open == null,
                                onOpen = { onOpenDay(day.id) },
                                onStart = { onStartDay(day.id) },
                            )
                        }
                    }
                }
                HomeUiState.NoPlan -> NoPlanContent(onImport)
                HomeUiState.Loading -> Box(
                    Modifier.fillMaxSize().testTag(HomeTags.LOADING),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            }
        }
    }
}

/** A plan day with its start button. With a null [onOpen] the card itself is not clickable. */
@Composable
internal fun DayCard(day: WorkoutDay, startEnabled: Boolean, onOpen: (() -> Unit)?, onStart: () -> Unit) {
    val modifier = Modifier.fillMaxWidth().testTag(HomeTags.dayTag(day.id))
    val content: @Composable ColumnScope.() -> Unit = {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(
                        R.string.home_day_summary,
                        day.name,
                        pluralStringResource(R.plurals.exercises_count, day.exercises.size, day.exercises.size),
                    ),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                if (onOpen != null) {
                    Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null)
                }
            }
            Button(
                onClick = onStart,
                enabled = startEnabled,
                modifier = Modifier.fillMaxWidth().testTag(HomeTags.startTag(day.id)),
            ) {
                Text(stringResource(R.string.home_start_workout))
            }
        }
    }
    if (onOpen != null) {
        Card(onClick = onOpen, modifier = modifier, content = content)
    } else {
        Card(modifier = modifier, content = content)
    }
}

/** Compact "workout in progress" card. */
@Composable
private fun OpenSessionCard(open: OpenSessionInfo, onResume: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().testTag(HomeTags.OPEN_SESSION),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    ) {
        Row(
            Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.home_open_session_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Text(
                    stringResource(
                        R.string.home_open_session_summary,
                        open.dayName,
                        formatStartTime(open.startedAt),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            Button(onClick = onResume, modifier = Modifier.testTag(HomeTags.RESUME)) {
                Text(stringResource(R.string.home_resume))
            }
        }
    }
}
