package com.derekwinters.stretch.ui.session

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.derekwinters.coldfront.ui.AppText
import com.derekwinters.coldfront.ui.Checkbox
import com.derekwinters.coldfront.ui.ColdfrontTheme
import com.derekwinters.coldfront.ui.HorizontalDivider
import com.derekwinters.coldfront.ui.ListLayout
import com.derekwinters.coldfront.ui.ScreenHeaderAction
import com.derekwinters.coldfront.ui.ScreenHeaderBack
import com.derekwinters.coldfront.ui.StockListItem
import com.derekwinters.coldfront.ui.TextRole
import com.derekwinters.stretch.StretchApp
import com.derekwinters.stretch.goals.ReminderOrigin
import com.derekwinters.stretch.goals.SessionEntry
import com.derekwinters.stretch.goals.SessionHeadings
import com.derekwinters.stretch.goals.SessionLayout
import com.derekwinters.stretch.goals.SessionTop
import com.derekwinters.stretch.ui.SessionRoute
import com.derekwinters.stretch.ui.common.Formatting
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate

class SessionViewModel(
    application: Application,
    savedStateHandle: SavedStateHandle,
) : AndroidViewModel(application) {
    private val app = application as StretchApp
    private val repo = app.repository

    /** SCHED-016: today and the reminder's local time are read from the app clock. */
    private val clock = app.clock

    /** SESS-001: what the opening reminder named, if anything. */
    private val reminderStretchIds: List<Long> = ReminderOrigin.parseIds(savedStateHandle.get<String>(ARG_IDS))
    private val scheduleName: String? = savedStateHandle.get<String>(ARG_SCHEDULE)
    private val scheduledAt: Long = savedStateHandle.get<Long>(ARG_AT) ?: -1L

    /** SESS-002/005: both sections are read once, so nothing moves while the screen is shown. */
    var layout by mutableStateOf(SessionLayout(null, emptyList(), emptyList()))
        private set
    var loading by mutableStateOf(true)
        private set

    /** SESS-002 invariant: nothing is pre-checked, however the screen was opened. */
    var checked by mutableStateOf<Set<Long>>(emptySet())
        private set
    var saving by mutableStateOf(false)
        private set

    init {
        viewModelScope.launch {
            val named = if (scheduleName != null && scheduledAt >= 0) reminderStretchIds else null
            layout = repo.sessionLayout(LocalDate.now(clock), named)
            loading = false
        }
    }

    /** SESS-002: the top section's heading, or null when there is no top section. */
    fun topHeading(): String? = when (layout.top) {
        SessionTop.FROM_REMINDER -> {
            val time = Instant.ofEpochMilli(scheduledAt).atZone(clock.zone).toLocalTime()
            SessionHeadings.fromReminder(Formatting.time(getApplication<Application>(), time), scheduleName.orEmpty())
        }
        SessionTop.GOALS_SHORT -> SessionHeadings.GOALS_SHORT
        null -> null
    }

    fun toggle(stretchId: Long) {
        checked = if (stretchId in checked) checked - stretchId else checked + stretchId
    }

    /** SESS-003: one completion per checked stretch, in either section, then close. */
    fun save(onDone: () -> Unit) {
        if (checked.isEmpty() || saving) return
        saving = true
        viewModelScope.launch {
            repo.logCompletions(checked)
            saving = false
            onDone()
        }
    }

    companion object {
        const val ARG_IDS = SessionRoute.ARG_IDS
        const val ARG_SCHEDULE = SessionRoute.ARG_SCHEDULE
        const val ARG_AT = SessionRoute.ARG_AT
    }
}

@Composable
fun SessionScreen(
    onDone: () -> Unit,
    viewModel: SessionViewModel = viewModel(),
) {
    SessionContent(
        layout = if (viewModel.loading) null else viewModel.layout,
        topHeading = if (viewModel.loading) null else viewModel.topHeading(),
        checked = viewModel.checked,
        canSave = viewModel.checked.isNotEmpty() && !viewModel.saving,
        onBack = onDone,
        onSave = { viewModel.save(onDone) },
        onToggle = viewModel::toggle,
    )
}

/**
 * SESS-002/003: the session screen drawn from its state alone; [layout] is null while it loads.
 * [SessionScreen] feeds it from [SessionViewModel]; the store screenshots feed it directly
 * (STORE-SHOT-002). HOME-013: coldfront-ui's list layout with Save in its header, rows, dividers
 * and checkboxes.
 */
@Composable
fun SessionContent(
    layout: SessionLayout?,
    topHeading: String?,
    checked: Set<Long>,
    canSave: Boolean,
    onBack: () -> Unit,
    onSave: () -> Unit,
    onToggle: (stretchId: Long) -> Unit,
) {
    val colors = ColdfrontTheme.colors
    ListLayout(
        title = "Stretch session",
        back = ScreenHeaderBack(contentDescription = "Back", onClick = onBack),
        action = ScreenHeaderAction.TextAction(label = "Save", onClick = onSave, enabled = canSave),
    ) {
        if (layout != null) {
            if (layout.topEntries.isEmpty() && layout.others.isEmpty()) {
                item {
                    AppText(
                        "Your stretch library is empty. Add stretches from the library screen.",
                        role = TextRole.Meta,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
            // SESS-002: the reminder's stretches, or the goals still short, highlighted.
            if (topHeading != null) {
                item(key = "top-heading") {
                    SectionHeading(topHeading, colors.accent)
                }
                items(layout.topEntries, key = { it.stretchId }) { entry ->
                    SessionRow(
                        entry = entry,
                        checked = entry.stretchId in checked,
                        highlighted = true,
                        onToggle = { onToggle(entry.stretchId) },
                    )
                }
            }
            // SESS-002: every other stretch, alphabetical, always expanded.
            if (layout.others.isNotEmpty()) {
                if (topHeading != null) {
                    item(key = "others-heading") {
                        SectionHeading(SessionHeadings.OTHERS, colors.dim)
                    }
                }
                items(layout.others, key = { it.stretchId }) { entry ->
                    SessionRow(
                        entry = entry,
                        checked = entry.stretchId in checked,
                        highlighted = false,
                        onToggle = { onToggle(entry.stretchId) },
                    )
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun SectionHeading(text: String, color: Color) {
    AppText(
        text.uppercase(),
        role = TextRole.Section,
        color = color,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
    )
}

/**
 * SESS-002: one stretch, its checkbox at the row's end. HOME-013: a highlighted row keeps a fill
 * of its own, the accent at [HIGHLIGHT_ALPHA], since no role carries a highlight.
 */
@Composable
private fun SessionRow(entry: SessionEntry, checked: Boolean, highlighted: Boolean, onToggle: () -> Unit) {
    val fill = if (highlighted) ColdfrontTheme.colors.accent.copy(alpha = HIGHLIGHT_ALPHA) else Color.Transparent
    StockListItem(
        headline = entry.name,
        modifier = Modifier.background(fill).clickable(onClick = onToggle),
        supportingText = progressLabel(entry),
        trailingContent = {
            Checkbox(checked = checked, onCheckedChange = { onToggle() }, contentDescription = entry.name)
        },
    )
    HorizontalDivider()
}

/** HOME-013: the session's highlighted rows' fill, the accent at this opacity. */
private const val HIGHLIGHT_ALPHA = 0.12f

/** SESS-002: "n of target today" for goals; nothing special otherwise. */
private fun progressLabel(entry: SessionEntry): String {
    val target = entry.target ?: return if (entry.done > 0) "Done ${entry.done}× today · no goal" else "No goal"
    return if (entry.done >= target) {
        "Goal met: ${entry.done} of $target today"
    } else {
        "${entry.done} of $target today"
    }
}
