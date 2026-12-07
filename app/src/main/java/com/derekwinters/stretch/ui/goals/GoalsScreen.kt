package com.derekwinters.stretch.ui.goals

import android.app.Application
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.derekwinters.coldfront.ui.AppText
import com.derekwinters.coldfront.ui.ColdfrontTheme
import com.derekwinters.coldfront.ui.CountStepper
import com.derekwinters.coldfront.ui.HorizontalDivider
import com.derekwinters.coldfront.ui.ListLayout
import com.derekwinters.coldfront.ui.StockListItem
import com.derekwinters.coldfront.ui.TextButton
import com.derekwinters.coldfront.ui.TextRole
import com.derekwinters.stretch.StretchApp
import com.derekwinters.stretch.data.Stretch
import com.derekwinters.stretch.goals.GoalMath
import com.derekwinters.stretch.goals.GoalRef
import com.derekwinters.stretch.goals.GoalRow
import com.derekwinters.stretch.goals.GoalStepper
import com.derekwinters.stretch.goals.StepperEdit
import com.derekwinters.stretch.goals.StepperTap
import com.derekwinters.stretch.goals.StretchRef
import com.derekwinters.stretch.ui.stretches.StretchEditDialog
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate

data class GoalsState(
    /** GOAL-002: every stretch, by name, with its goal (0 for none) and today's progress. */
    val rows: List<GoalRow> = emptyList(),
    val loaded: Boolean = false,
)

class GoalsViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as StretchApp
    private val repo = app.repository

    /** Taps are applied one at a time, each planned from the stored goal (GOAL-002). */
    private val taps = Mutex()

    val state: StateFlow<GoalsState> = combine(
        repo.stretches,
        repo.goals,
        // SCHED-016: today from the app clock.
        repo.countsOn(LocalDate.now(app.clock)),
    ) { stretches, goals, counts ->
        GoalsState(
            GoalMath.goalRows(
                stretches.map { StretchRef(it.id, it.name) },
                goals.map { GoalRef(it.stretchId, it.timesPerDay) },
                counts,
            ),
            loaded = true,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), GoalsState())

    /**
     * GOAL-002 invariant: one tap is exactly one `setGoal` or `removeGoal` (each its own
     * GOAL-009 transaction). The count is read from the database after the previous tap has
     * been written, so quick repeated taps are never planned from a stale count.
     */
    fun tap(stretchId: Long, tap: StepperTap) {
        viewModelScope.launch {
            taps.withLock {
                val count = repo.goals.first().firstOrNull { it.stretchId == stretchId }?.timesPerDay ?: 0
                when (val edit = GoalStepper.plan(count, tap)) {
                    StepperEdit.None -> Unit
                    is StepperEdit.Set -> repo.setGoal(stretchId, edit.timesPerDay)
                    StepperEdit.Remove -> repo.removeGoal(stretchId)
                }
            }
        }
    }

    /** LIB-007: adds [stretch] to the library; it then appears in the list at 0. */
    fun createStretch(stretch: Stretch) {
        viewModelScope.launch { repo.saveStretch(stretch) }
    }
}

@Composable
fun GoalsScreen(
    viewModel: GoalsViewModel = viewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var creating by remember { mutableStateOf(false) }

    GoalsContent(
        state = state,
        onTap = viewModel::tap,
        onNewStretch = { creating = true },
    )

    if (creating) {
        StretchEditDialog(
            initial = Stretch(name = ""),
            onDismiss = { creating = false },
            onSave = { newStretch ->
                creating = false
                viewModel.createStretch(newStretch)
            },
        )
    }
}

/**
 * GOAL-002: the goals screen drawn from its state alone. [GoalsScreen] feeds it from
 * [GoalsViewModel]; the store screenshots feed it directly (STORE-SHOT-003). It is the Goals tab
 * (HOME-004), so it has no back arrow. HOME-013: coldfront-ui's list layout, rows, dividers,
 * stepper and text button.
 */
@Composable
fun GoalsContent(
    state: GoalsState,
    onTap: (stretchId: Long, tap: StepperTap) -> Unit,
    onNewStretch: () -> Unit,
) {
    val spacing = ColdfrontTheme.spacing
    ListLayout(title = "Daily goals") {
        item {
            AppText(
                "Set how many times a day you want to do each stretch. Once every goal is " +
                    "met for the day, reminders stay quiet until tomorrow.",
                role = TextRole.Meta,
                modifier = Modifier.padding(horizontal = spacing.lg, vertical = spacing.md),
            )
        }
        items(state.rows, key = { it.stretchId }) { row ->
            StockListItem(
                headline = row.stretchName,
                // GOAL-002: the ✓ once met, in the text, since a row's supporting line is text.
                supportingText = if (row.hasGoal) progressText(row) else null,
                trailingContent = {
                    // GOAL-002 invariant: the reported count is mapped back to the one tap it
                    // came from; the ViewModel plans that tap from the stored count.
                    CountStepper(
                        count = row.count,
                        onCountChange = { reported ->
                            GoalStepper.tapFor(row.count, reported)?.let { tap -> onTap(row.stretchId, tap) }
                        },
                        decrementDescription = "Fewer ${row.stretchName}",
                        incrementDescription = "More ${row.stretchName}",
                        range = 0..GoalStepper.MAX,
                    )
                },
            )
            HorizontalDivider()
        }
        if (state.loaded) {
            item {
                // LIB-007: the library's editor; the new stretch then appears above at 0.
                TextButton(
                    text = "+ New stretch…",
                    onClick = onNewStretch,
                    modifier = Modifier.padding(horizontal = spacing.sm, vertical = spacing.xs),
                )
            }
            item { Spacer(Modifier.height(spacing.xxl)) }
        }
    }
}

/** GOAL-002: "n of count today", with a ✓ once the goal is met. */
private fun progressText(row: GoalRow): String =
    "${row.done} of ${row.count} today" + if (row.met) " ✓" else ""
