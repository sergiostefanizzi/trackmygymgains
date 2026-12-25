package com.trackmygymgains.ui.settings

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.trackmygymgains.R
import com.trackmygymgains.data.settings.ThemeMode
import com.trackmygymgains.ui.common.formatDate
import java.time.ZoneId
import java.util.Locale

object SettingsTags {
    const val IMPORT = "settings_import"
    const val PLAN = "settings_plan"
    const val VERSION = "settings_version"
    private const val THEME_PREFIX = "settings_theme_"

    fun theme(mode: ThemeMode) = THEME_PREFIX + mode.name.lowercase(Locale.ROOT)
}

/** Root of the settings section: wires the ViewModel and reads the app version. */
@Composable
fun SettingsRoute(
    onImport: () -> Unit,
    viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory),
) {
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val plan by viewModel.activePlan.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val version = remember(context) {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
    }
    SettingsScreen(
        themeMode = themeMode,
        plan = plan,
        version = version,
        onThemeChange = viewModel::setThemeMode,
        onImport = onImport,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    themeMode: ThemeMode,
    plan: ActivePlanInfo?,
    version: String,
    onThemeChange: (ThemeMode) -> Unit,
    onImport: () -> Unit,
) {
    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(R.string.settings_title)) }) },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Section(R.string.settings_section_plan) { PlanRows(plan, onImport) }
            Section(R.string.settings_section_appearance) { ThemeChooser(themeMode, onThemeChange) }
            Section(R.string.settings_section_about) {
                ListItem(
                    supportingContent = { Text(version) },
                    leadingContent = { Icon(painterResource(R.drawable.ic_info), contentDescription = null) },
                    colors = rowColors(),
                    modifier = Modifier.testTag(SettingsTags.VERSION),
                ) { Text(stringResource(R.string.settings_version)) }
            }
        }
    }
}

/** A header above a rounded container. */
@Composable
private fun Section(@StringRes title: Int, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(title),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 16.dp).semantics { heading() },
        )
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            Column(content = content)
        }
    }
}

@Composable
private fun rowColors() = ListItemDefaults.colors(containerColor = Color.Transparent)

@Composable
private fun ColumnScope.PlanRows(plan: ActivePlanInfo?, onImport: () -> Unit) {
    if (plan != null) {
        val date = formatDate(plan.importedAt, ZoneId.systemDefault(), Locale.ITALIAN)
        ListItem(
            supportingContent = { Text(stringResource(R.string.settings_plan_imported, date)) },
            leadingContent = { Icon(painterResource(R.drawable.ic_list_alt), contentDescription = null) },
            colors = rowColors(),
            modifier = Modifier.testTag(SettingsTags.PLAN),
        ) { Text(plan.name) }
        HorizontalDivider(Modifier.padding(horizontal = 16.dp))
    }
    ListItem(
        leadingContent = { Icon(painterResource(R.drawable.ic_upload_file), contentDescription = null) },
        trailingContent = { Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null) },
        colors = rowColors(),
        modifier = Modifier
            .clickable(role = Role.Button, onClick = onImport)
            .testTag(SettingsTags.IMPORT),
    ) { Text(stringResource(if (plan == null) R.string.settings_import else R.string.settings_import_new)) }
}

/** Three selectable cards; with large fonts they wrap instead of breaking their labels. */
@Composable
private fun ThemeChooser(selected: ThemeMode, onSelect: (ThemeMode) -> Unit) {
    FlowRow(
        Modifier.fillMaxWidth().padding(12.dp).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ThemeMode.entries.forEach { mode ->
            ThemeCard(
                icon = mode.icon,
                label = mode.label,
                selected = mode == selected,
                onClick = { onSelect(mode) },
                modifier = Modifier.weight(1f).testTag(SettingsTags.theme(mode)),
            )
        }
    }
}

@Composable
private fun ThemeCard(
    @DrawableRes icon: Int,
    @StringRes label: Int,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.medium
    val border = if (selected) BorderStroke(2.dp, colors.primary) else BorderStroke(1.dp, colors.outlineVariant)
    val content = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant
    Column(
        modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(if (selected) colors.primaryContainer else colors.surfaceContainerHigh)
            .border(border, shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = content)
        Text(
            stringResource(label),
            style = MaterialTheme.typography.labelLarge,
            color = content,
            textAlign = TextAlign.Center,
        )
    }
}

private val ThemeMode.icon: Int
    get() = when (this) {
        ThemeMode.SYSTEM -> R.drawable.ic_brightness_auto
        ThemeMode.LIGHT -> R.drawable.ic_light_mode
        ThemeMode.DARK -> R.drawable.ic_dark_mode
    }

private val ThemeMode.label: Int
    get() = when (this) {
        ThemeMode.SYSTEM -> R.string.settings_theme_system
        ThemeMode.LIGHT -> R.string.settings_theme_light
        ThemeMode.DARK -> R.string.settings_theme_dark
    }
