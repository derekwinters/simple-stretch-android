package com.derekwinters.stretch.ui.trends

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.ListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.derekwinters.coldfront.ui.AppText
import com.derekwinters.coldfront.ui.Card
import com.derekwinters.coldfront.ui.ChoiceChips
import com.derekwinters.coldfront.ui.ColdfrontTheme
import com.derekwinters.coldfront.ui.ListLayout
import com.derekwinters.coldfront.ui.ProgressBar
import com.derekwinters.coldfront.ui.ScreenHeaderBack
import com.derekwinters.coldfront.ui.StatusIconButton
import com.derekwinters.coldfront.ui.TextRole
import com.derekwinters.stretch.trends.DayStatus
import com.derekwinters.stretch.trends.Period
import com.derekwinters.stretch.trends.PeriodKind
import com.derekwinters.stretch.ui.common.Formatting
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** TREND-004: e.g. "Oct 5 – 11, 2026", "Sep 28 – Oct 4, 2026" or "October 2026". */
private fun periodLabel(period: Period): String {
    val locale = Locale.getDefault()
    return when (period.kind) {
        PeriodKind.MONTH -> period.start.format(DateTimeFormatter.ofPattern("MMMM yyyy", locale))
        PeriodKind.WEEK -> {
            val start = period.start.format(DateTimeFormatter.ofPattern("MMM d", locale))
            val end = if (period.start.month == period.end.month) {
                period.end.format(DateTimeFormatter.ofPattern("d, yyyy", locale))
            } else {
                period.end.format(DateTimeFormatter.ofPattern("MMM d, yyyy", locale))
            }
            "$start – $end"
        }
    }
}

private fun days(n: Int): String = if (n == 1) "1 day" else "$n days"

/** TREND-004..006: week/month daily-score chart with summary. */
@Composable
fun TrendsScreen(
    onOpenDay: (LocalDate) -> Unit,
    viewModel: TrendsViewModel = viewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    TrendsContent(
        state = state,
        onOpenDay = onOpenDay,
        onSetKind = viewModel::setKind,
        onPrevious = viewModel::previous,
        onNext = viewModel::next,
    )
}

/** The Trends screens' items sit 16dp in from the screen's edges, 8dp from each other. */
private val ItemPadding = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)

/**
 * TREND-004..006: the Trends screen drawn from its state alone. [TrendsScreen] feeds it from
 * [TrendsViewModel]; the store screenshots feed it directly (STORE-SHOT-005). HOME-013:
 * coldfront-ui's list layout, chips, icon buttons and cards; the chart is the app's own.
 */
@Composable
fun TrendsContent(
    state: TrendsState,
    onOpenDay: (LocalDate) -> Unit,
    onSetKind: (PeriodKind) -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
) {
    val unit = if (state.period.kind == PeriodKind.WEEK) "week" else "month"
    val kinds = listOf(PeriodKind.WEEK, PeriodKind.MONTH)

    // TREND-009: the Trends tab (HOME-004), so no back arrow.
    ListLayout(title = "Trends") {
        item {
            ChoiceChips(
                options = listOf("Week", "Month"),
                isSelected = { kinds[it] == state.period.kind },
                onToggle = { onSetKind(kinds[it]) },
                modifier = ItemPadding,
            )
        }
        item {
            Row(ItemPadding, verticalAlignment = Alignment.CenterVertically) {
                StatusIconButton(
                    icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDescription = "Previous $unit",
                    onClick = onPrevious,
                    enabled = state.canGoPrevious,
                )
                AppText(
                    periodLabel(state.period),
                    modifier = Modifier.weight(1f).semantics { heading() },
                    role = TextRole.BodyStrong,
                    textAlign = TextAlign.Center,
                )
                StatusIconButton(
                    icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "Next $unit",
                    onClick = onNext,
                    enabled = state.canGoNext,
                )
            }
        }
        if (state.loaded && state.firstGoalDay == null) {
            item {
                AppText(
                    "Set a daily goal to start seeing trends. Each day is scored by how much of " +
                        "that day's goals you completed.",
                    role = TextRole.Meta,
                    modifier = ItemPadding,
                )
            }
        }
        item {
            Row(ItemPadding, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatCard(
                    label = "Average",
                    value = state.summary.average?.let { percent(it) } ?: "–",
                    detail = "over ${days(state.summary.countedDays)}",
                    modifier = Modifier.weight(1f),
                )
                StatCard(
                    label = "All goals met",
                    value = days(state.summary.allMetDays),
                    detail = "this $unit",
                    modifier = Modifier.weight(1f),
                )
                StatCard(
                    label = "Streak",
                    value = days(state.streak),
                    detail = "all goals met",
                    modifier = Modifier.weight(1f),
                )
            }
        }
        item {
            Card(ItemPadding.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppText("Daily score", role = TextRole.BodyStrong)
                    DailyScoreChart(
                        days = state.days,
                        kind = state.period.kind,
                        today = state.today,
                        onDayClick = onOpenDay,
                    )
                    AppText(
                        "Score = goal stretches done (up to each target) ÷ total target. Dashed " +
                            "days were skipped or had no goals and don't count. Tap a day for details.",
                        role = TextRole.Meta,
                    )
                }
            }
        }
        item { Spacer(Modifier.height(8.dp)) }
    }
}

@Composable
private fun StatCard(label: String, value: String, detail: String, modifier: Modifier = Modifier) {
    Card(modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            AppText(label, role = TextRole.Meta)
            AppText(value, role = TextRole.Title)
            AppText(detail, role = TextRole.Meta)
        }
    }
}

/**
 * TREND-007/008: one day's goals, cumulative-score step chart and completion list. HOME-013:
 * coldfront-ui's list layout and progress bars; the chart is the app's own, and the completion
 * rows, which lead with their time, stay Material rows.
 */
@Composable
fun DayDetailScreen(
    onBack: () -> Unit,
    viewModel: DayDetailViewModel = viewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val colors = ColdfrontTheme.colors
    // SCHED-016: the zone and "now" come from the app clock.
    val clock = viewModel.clock
    val zone = clock.zone
    val title = state.date.format(DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.getDefault()))

    ListLayout(title = title, back = ScreenHeaderBack(contentDescription = "Back", onClick = onBack)) {
        val score = state.score
        if (state.loaded && score != null) {
            item {
                AppText(
                    when (score.status) {
                        DayStatus.SCORED -> "Score ${dayStatusText(score)}"
                        DayStatus.SKIPPED -> "This day was skipped, so it isn't scored."
                        DayStatus.NO_GOALS -> "No goals were set on this day, so it isn't scored."
                        DayStatus.FUTURE -> "This day hasn't happened yet."
                    },
                    role = TextRole.BodyStrong,
                    modifier = ItemPadding,
                )
            }
        }
        if (state.goals.isNotEmpty()) {
            item { SectionTitle("Goals that day") }
            items(state.goals) { g ->
                Column(ItemPadding, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AppText(g.stretchName, modifier = Modifier.weight(1f))
                        AppText(
                            "${g.done}/${g.target}",
                            role = if (g.met) TextRole.BodyStrong else TextRole.Body,
                            color = if (g.met) colors.accent else colors.fg,
                        )
                    }
                    ProgressBar(g.done.toFloat() / g.target)
                }
            }
        }
        if (state.steps.isNotEmpty()) {
            item { SectionTitle("Through the day") }
            item {
                val now = LocalDateTime.now(clock)
                val endSecond = when {
                    state.date == now.toLocalDate() -> now.toLocalTime().toSecondOfDay()
                    state.date.isBefore(now.toLocalDate()) -> 24 * 3600
                    else -> 0
                }
                val last = state.steps.last().score
                val reached = state.steps.drop(1).joinToString("; ") { s ->
                    "${Formatting.time(context, LocalTime.ofSecondOfDay(s.secondOfDay.toLong()))} ${percent(s.score)}"
                }
                IntradayChart(
                    steps = state.steps,
                    endSecond = endSecond,
                    description = "Score through the day, ending at ${percent(last)}" +
                        if (reached.isEmpty()) "." else ": $reached.",
                    modifier = ItemPadding,
                )
            }
        }
        item { SectionTitle("Completed stretches") }
        if (state.loaded && state.completions.isEmpty()) {
            item {
                AppText("Nothing logged on this day.", role = TextRole.Meta, modifier = ItemPadding)
            }
        }
        items(state.completions) { c ->
            val time = Instant.ofEpochMilli(c.atMillis).atZone(zone).toLocalTime()
            ListItem(
                leadingContent = { Text(Formatting.time(context, time), style = ColdfrontTheme.typography.bodyStrong) },
                headlineContent = { Text(c.stretchName) },
            )
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun SectionTitle(text: String) {
    AppText(
        text,
        role = TextRole.BodyStrong,
        modifier = Modifier
            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp)
            .semantics { heading() },
    )
}
