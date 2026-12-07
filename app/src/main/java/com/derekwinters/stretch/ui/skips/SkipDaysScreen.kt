package com.derekwinters.stretch.ui.skips

import android.app.Application
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.derekwinters.coldfront.ui.AlertDialog
import com.derekwinters.coldfront.ui.AppText
import com.derekwinters.coldfront.ui.ColdfrontTheme
import com.derekwinters.coldfront.ui.DatePicker
import com.derekwinters.coldfront.ui.HorizontalDivider
import com.derekwinters.coldfront.ui.ListLayout
import com.derekwinters.coldfront.ui.ScreenHeaderBack
import com.derekwinters.coldfront.ui.StatusIconButton
import com.derekwinters.coldfront.ui.StockListItem
import com.derekwinters.coldfront.ui.TextRole
import com.derekwinters.stretch.StretchApp
import com.derekwinters.stretch.ui.common.Formatting
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

class SkipDaysViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as StretchApp
    private val repo = app.repository

    /** Today, from the app clock (SCHED-016). */
    fun today(): LocalDate = LocalDate.now(app.clock)

    /** Today and future skipped dates, soonest first. */
    val upcoming: StateFlow<List<LocalDate>> = repo.skippedDates
        .map { dates ->
            val from = today()
            dates.filter { !it.isBefore(from) }.sorted()
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun add(date: LocalDate) {
        viewModelScope.launch { repo.skipDate(date) }
    }

    fun remove(date: LocalDate) {
        viewModelScope.launch { repo.unskipDate(date) }
    }
}

/**
 * SKIP-002: the skipped days. HOME-013: coldfront-ui's list layout, rows, dividers, icon button
 * and date picker in its dialog; the extended "Skip a day" button stays Material's, which the
 * library has no labelled FAB for.
 */
@Composable
fun SkipDaysScreen(
    onBack: () -> Unit,
    viewModel: SkipDaysViewModel = viewModel(),
) {
    val dates by viewModel.upcoming.collectAsStateWithLifecycle()
    val today = viewModel.today()
    var picking by remember { mutableStateOf(false) }
    val spacing = ColdfrontTheme.spacing

    ListLayout(
        title = "Skipped days",
        back = ScreenHeaderBack(contentDescription = "Back", onClick = onBack),
        bottomSlot = {
            // In the accent, as coldfront-ui's FAB is; Material's own default fill has no role.
            ExtendedFloatingActionButton(
                onClick = { picking = true },
                containerColor = ColdfrontTheme.colors.accent,
                contentColor = ColdfrontTheme.colors.onAccent,
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("Skip a day") },
            )
        },
    ) {
        item {
            AppText(
                "No stretch reminders fire on these days. Past days are cleared automatically.",
                role = TextRole.Meta,
                modifier = Modifier.padding(spacing.lg),
            )
        }
        if (dates.isEmpty()) {
            item {
                AppText("No days skipped.", modifier = Modifier.padding(horizontal = spacing.lg))
            }
        }
        items(dates, key = { it.toEpochDay() }) { date ->
            StockListItem(
                headline = Formatting.date(date),
                supportingText = if (date == today) "Today" else null,
                trailingContent = {
                    StatusIconButton(
                        icon = Icons.Filled.Close,
                        contentDescription = "Remove skip",
                        onClick = { viewModel.remove(date) },
                    )
                },
            )
            HorizontalDivider()
        }
        // Room under the last row for the button.
        item { Spacer(Modifier.height(88.dp)) }
    }

    if (picking) {
        // SKIP-002: today and later; a drum always shows a date, so Skip is always enabled.
        var pending by remember { mutableStateOf(today) }
        AlertDialog(
            title = "Skip a day",
            confirmText = "Skip",
            onConfirm = {
                viewModel.add(pending)
                picking = false
            },
            onDismissRequest = { picking = false },
            cancelText = "Cancel",
            content = {
                DatePicker(
                    date = pending,
                    onDateChange = { pending = it },
                    dayDescription = "Day",
                    monthDescription = "Month",
                    yearDescription = "Year",
                    minDate = today,
                )
            },
        )
    }
}
