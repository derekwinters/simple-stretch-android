package com.derekwinters.stretch.ui.schedule

import android.app.Application
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.derekwinters.coldfront.ui.AppText
import com.derekwinters.coldfront.ui.ColdfrontTheme
import com.derekwinters.coldfront.ui.HorizontalDivider
import com.derekwinters.coldfront.ui.ListLayout
import com.derekwinters.coldfront.ui.SecondaryButton
import com.derekwinters.coldfront.ui.StockListItem
import com.derekwinters.coldfront.ui.TextRole
import com.derekwinters.coldfront.ui.Toggle
import com.derekwinters.stretch.StretchApp
import com.derekwinters.stretch.data.ScheduleWithReminders
import com.derekwinters.stretch.data.days
import com.derekwinters.stretch.data.isRepeating
import com.derekwinters.stretch.data.repeatRule
import com.derekwinters.stretch.data.time
import com.derekwinters.stretch.ui.common.Formatting
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** HOME-010: every schedule, as the Schedules tab lists it. */
data class SchedulesState(
    val schedules: List<ScheduleWithReminders> = emptyList(),
    val loaded: Boolean = false,
)

class SchedulesViewModel(application: Application) : AndroidViewModel(application) {
    private val repo = (application as StretchApp).repository

    val state: StateFlow<SchedulesState> = repo.schedules
        .map { SchedulesState(it, loaded = true) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SchedulesState())

    /** HOME-010 invariant: the repository reschedules as part of the toggle; there is no save. */
    fun setScheduleEnabled(id: Long, enabled: Boolean) {
        viewModelScope.launch { repo.setScheduleEnabled(id, enabled) }
    }
}

/** HOME-010: the Schedules tab. */
@Composable
fun SchedulesScreen(
    onEditSchedule: (Long) -> Unit,
    onNewSchedule: () -> Unit,
    onOpenSkips: () -> Unit,
    viewModel: SchedulesViewModel = viewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    SchedulesContent(
        state = state,
        onEditSchedule = onEditSchedule,
        onNewSchedule = onNewSchedule,
        onOpenSkips = onOpenSkips,
        onSetScheduleEnabled = viewModel::setScheduleEnabled,
    )
}

/**
 * HOME-010: the Schedules tab drawn from its state alone: "Skip other days" at the top (SKIP-002),
 * every schedule with its days, times or repeat summary and its switch, and "New schedule".
 * HOME-013: coldfront-ui's list layout, rows, dividers, toggles and button; the extended "New
 * schedule" button stays Material's, which the library has no labelled FAB for.
 */
@Composable
fun SchedulesContent(
    state: SchedulesState,
    onEditSchedule: (Long) -> Unit,
    onNewSchedule: () -> Unit,
    onOpenSkips: () -> Unit,
    onSetScheduleEnabled: (id: Long, enabled: Boolean) -> Unit,
) {
    val spacing = ColdfrontTheme.spacing
    ListLayout(
        title = "Schedules",
        bottomSlot = {
            // In the accent, as coldfront-ui's FAB is; Material's own default fill has no role.
            ExtendedFloatingActionButton(
                onClick = onNewSchedule,
                containerColor = ColdfrontTheme.colors.accent,
                contentColor = ColdfrontTheme.colors.onAccent,
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("New schedule") },
            )
        },
    ) {
        // HOME-010 / SKIP-002: a labelled button, not an icon.
        item {
            SecondaryButton(
                text = "Skip other days",
                onClick = onOpenSkips,
                modifier = Modifier.padding(horizontal = spacing.lg, vertical = spacing.sm),
            )
        }
        if (state.loaded && state.schedules.isEmpty()) {
            item {
                AppText(
                    "No schedules yet. Tap \"New schedule\" to set up your first reminders.",
                    role = TextRole.Meta,
                    modifier = Modifier.padding(spacing.lg),
                )
            }
        }
        items(state.schedules, key = { it.schedule.id }) { s ->
            ScheduleRow(
                item = s,
                onClick = { onEditSchedule(s.schedule.id) },
                onToggle = { onSetScheduleEnabled(s.schedule.id, it) },
            )
            HorizontalDivider()
        }
        // Room under the last row for the button.
        item { Spacer(Modifier.height(96.dp)) }
    }
}

@Composable
private fun ScheduleRow(
    item: ScheduleWithReminders,
    onClick: () -> Unit,
    onToggle: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val times = item.reminders.map { it.reminder.time }.sorted()
    val timing = when {
        item.schedule.isRepeating -> Formatting.repeatSummary(context, item.schedule.repeatRule)
        times.isEmpty() -> "No reminder times"
        else -> times.joinToString(", ") { Formatting.time(context, it) }
    }
    StockListItem(
        headline = item.schedule.name,
        modifier = Modifier.clickable(onClick = onClick),
        supportingText = "${Formatting.daysSummary(item.schedule.days)} · $timing",
        // HOME-010 invariant: toggling reschedules at once (SchedulesViewModel).
        trailingContent = {
            Toggle(
                checked = item.schedule.enabled,
                onCheckedChange = onToggle,
                contentDescription = "${item.schedule.name} enabled",
            )
        },
    )
}
