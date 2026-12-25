package com.trackmygymgains.ui.common

import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.trackmygymgains.R

object NoPlanTags {
    const val EMPTY = "no_plan_empty"
    const val IMPORT = "no_plan_import"
}

/** Empty state of the sections that need a plan. */
@Composable
fun NoPlanContent(onImport: () -> Unit, modifier: Modifier = Modifier) {
    EmptyState(
        icon = R.drawable.ic_list_alt,
        title = R.string.no_plan_title,
        text = R.string.no_plan_text,
        tag = NoPlanTags.EMPTY,
        modifier = modifier,
        action = {
            Button(onClick = onImport, modifier = Modifier.testTag(NoPlanTags.IMPORT)) {
                Text(stringResource(R.string.no_plan_import))
            }
        },
    )
}
