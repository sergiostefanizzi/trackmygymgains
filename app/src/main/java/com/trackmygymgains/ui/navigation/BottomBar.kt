package com.trackmygymgains.ui.navigation

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.currentBackStackEntryAsState
import com.trackmygymgains.R

object BottomBarTags {
    const val PLAN = "bottom_bar_plan"
    const val WORKOUT = "bottom_bar_workout"
    const val HISTORY = "bottom_bar_history"
    const val SETTINGS = "bottom_bar_settings"
    const val WORKOUT_BADGE = "bottom_bar_workout_badge"
}

/** The sections of the bottom bar, in display order. Each one is a nested graph starting at [root]. */
internal enum class Section(
    val graph: String,
    val root: String,
    val tag: String,
    @StringRes val label: Int,
    @DrawableRes val icon: Int,
    @DrawableRes val selectedIcon: Int,
) {
    PLAN(
        "plan_graph", Routes.HOME, BottomBarTags.PLAN, R.string.nav_plan,
        R.drawable.ic_list_alt, R.drawable.ic_list_alt_filled,
    ),
    WORKOUT(
        "workout_graph", Routes.WORKOUT, BottomBarTags.WORKOUT, R.string.nav_workout,
        R.drawable.ic_exercise, R.drawable.ic_exercise_filled,
    ),
    HISTORY(
        "history_graph", Routes.HISTORY, BottomBarTags.HISTORY, R.string.nav_history,
        R.drawable.ic_history, R.drawable.ic_history_filled,
    ),
    SETTINGS(
        "settings_graph", Routes.SETTINGS, BottomBarTags.SETTINGS, R.string.nav_settings,
        R.drawable.ic_settings, R.drawable.ic_settings_filled,
    ),
}

/** Switches section, saving the stack of the one being left and restoring that of [section]. */
internal fun NavController.selectSection(section: Section) {
    val startId = graph.findStartDestination().id
    navigate(section.graph) {
        popUpTo(startId) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/** Switches to another [section] and shows its root, whatever was on its stack. */
internal fun NavController.openSectionRoot(section: Section) {
    selectSection(section)
    popBackStack(section.root, inclusive = false)
}

/** Bottom bar; [workoutOpen] shows a dot on the workout item while a session is open. */
@Composable
internal fun AppBottomBar(navController: NavController, workoutOpen: Boolean) {
    val entry by navController.currentBackStackEntryAsState()
    val workoutInProgress = stringResource(R.string.nav_workout_in_progress)
    NavigationBar {
        Section.entries.forEach { section ->
            val selected = entry?.destination?.hierarchy?.any { it.route == section.graph } == true
            val badged = section == Section.WORKOUT && workoutOpen
            NavigationBarItem(
                selected = selected,
                onClick = {
                    if (selected) {
                        navController.popBackStack(section.root, inclusive = false)
                    } else {
                        navController.selectSection(section)
                    }
                },
                icon = {
                    // The label already names the item.
                    val iconPainter = painterResource(if (selected) section.selectedIcon else section.icon)
                    if (badged) {
                        BadgedBox(
                            badge = {
                                Badge(
                                    modifier = Modifier.testTag(BottomBarTags.WORKOUT_BADGE),
                                    containerColor = MaterialTheme.colorScheme.primary,
                                )
                            },
                        ) {
                            Icon(iconPainter, contentDescription = null)
                        }
                    } else {
                        Icon(iconPainter, contentDescription = null)
                    }
                },
                label = { SectionLabel(section) },
                alwaysShowLabel = true,
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                ),
                modifier = Modifier
                    .testTag(section.tag)
                    .then(
                        if (badged) Modifier.semantics { stateDescription = workoutInProgress } else Modifier,
                    ),
            )
        }
    }
}

/** One line: the four labels share the width, so very large fonts would split the words. */
@Composable
private fun SectionLabel(section: Section) {
    val density = LocalDensity.current
    val capped = Density(density.density, density.fontScale.coerceAtMost(MAX_LABEL_FONT_SCALE))
    CompositionLocalProvider(LocalDensity provides capped) {
        Text(stringResource(section.label), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

private const val MAX_LABEL_FONT_SCALE = 1.2f
