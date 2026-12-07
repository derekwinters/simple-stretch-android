package com.derekwinters.stretch.ui.schedule

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.derekwinters.coldfront.ui.AlertDialog
import com.derekwinters.coldfront.ui.AppText
import com.derekwinters.coldfront.ui.Card
import com.derekwinters.coldfront.ui.CheckboxRow
import com.derekwinters.coldfront.ui.ChoiceChips
import com.derekwinters.coldfront.ui.ColdfrontTheme
import com.derekwinters.coldfront.ui.NumberField
import com.derekwinters.coldfront.ui.SecondaryButton
import com.derekwinters.coldfront.ui.StatusIconButton
import com.derekwinters.coldfront.ui.TextButton
import com.derekwinters.coldfront.ui.TextField
import com.derekwinters.coldfront.ui.TextRole
import com.derekwinters.coldfront.ui.TimePicker
import com.derekwinters.coldfront.ui.Toggle
import com.derekwinters.stretch.data.Stretch
import com.derekwinters.stretch.scheduling.RepeatRule
import com.derekwinters.stretch.ui.common.Formatting
import com.derekwinters.stretch.ui.stretches.StretchEditDialog
import java.time.LocalTime

@Composable
fun ScheduleEditScreen(
    onDone: () -> Unit,
    viewModel: ScheduleEditViewModel = viewModel(),
) {
    val stretches by viewModel.allStretches.collectAsStateWithLifecycle()
    ScheduleEditContent(
        form = viewModel.form,
        stretches = stretches,
        isNew = viewModel.isNew,
        loading = viewModel.loading,
        canSave = viewModel.canSave,
        onBack = onDone,
        onSave = { viewModel.save(onDone) },
        onDelete = { viewModel.delete(onDone) },
        onCreateStretch = viewModel::createStretch,
    )
}

/**
 * SCHED-001 / SCHED-011 / SCHED-012: the schedule editor drawn from its [form] and the stretch
 * library. [ScheduleEditScreen] feeds it from [ScheduleEditViewModel]; the store screenshots feed
 * it directly (STORE-SHOT-004). HOME-013: its header stays Material's, since coldfront-ui's
 * screen header holds one action and this one has two (Delete and Save); everything under it is
 * coldfront-ui's.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleEditContent(
    form: ScheduleEditForm,
    stretches: List<Stretch>,
    isNew: Boolean,
    loading: Boolean,
    canSave: Boolean,
    onBack: () -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
    onCreateStretch: (Stretch, (Long) -> Unit) -> Unit,
) {
    val context = LocalContext.current
    val colors = ColdfrontTheme.colors

    // Which dialog is open: time picker for a reminder (key) or for a new one (-1), stretch picker.
    // Special keys for the repeating window's start and end times.
    var timeDialogFor by remember { mutableStateOf<Long?>(null) }
    var stretchDialogFor by remember { mutableStateOf<Long?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = colors.bg,
        topBar = {
            TopAppBar(
                title = { Text(if (isNew) "New schedule" else "Edit schedule") },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.bg),
                navigationIcon = {
                    StatusIconButton(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        onClick = onBack,
                    )
                },
                actions = {
                    if (!isNew) {
                        StatusIconButton(
                            icon = Icons.Filled.Delete,
                            contentDescription = "Delete schedule",
                            onClick = { confirmDelete = true },
                        )
                    }
                    TextButton(text = "Save", onClick = onSave, enabled = canSave && !loading)
                },
            )
        },
    ) { padding ->
        if (!loading) LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    AppText("Name", role = TextRole.Meta)
                    TextField(
                        value = form.name,
                        onValueChange = { form.name = it },
                        contentDescription = "Name",
                        placeholder = "e.g. Workday",
                    )
                }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppText("Enabled", modifier = Modifier.weight(1f), role = TextRole.BodyStrong)
                    Toggle(checked = form.enabled, onCheckedChange = { form.enabled = it }, contentDescription = "Enabled")
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    AppText("Days", role = TextRole.BodyStrong)
                    val days = Formatting.orderedDays()
                    // HOME-013: seven day chips in two rows on a phone.
                    ChoiceChips(
                        options = days.map { Formatting.shortDay(it) },
                        isSelected = { days[it] in form.days },
                        onToggle = { form.toggleDay(days[it]) },
                        multiSelect = true,
                        columns = 4,
                    )
                    if (form.days.isEmpty()) {
                        AppText(
                            "Pick at least one day, or this schedule will never remind you.",
                            role = TextRole.Meta,
                            color = colors.destructive,
                        )
                    }
                }
            }
            item {
                // SCHED-001: set times or repeating.
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    AppText("Reminders", role = TextRole.BodyStrong)
                    ChoiceChips(
                        options = listOf("Set times", "Repeating"),
                        isSelected = { (it == 1) == form.repeating },
                        onToggle = { form.repeating = it == 1 },
                    )
                }
            }
            if (form.repeating) {
                item {
                    RepeatingSection(
                        form = form,
                        onPickStart = { timeDialogFor = KEY_WINDOW_START },
                        onPickEnd = { timeDialogFor = KEY_WINDOW_END },
                    )
                }
            }
            if (!form.repeating) item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppText("Reminder times", role = TextRole.BodyStrong, modifier = Modifier.weight(1f))
                    SecondaryButton(text = "+ Add time", onClick = { timeDialogFor = -1L })
                }
            }
            if (!form.repeating && form.reminders.isEmpty()) {
                item {
                    AppText("No reminder times yet.", role = TextRole.Meta)
                }
            }
            if (!form.repeating) items(form.reminders, key = { it.key }) { r ->
                val names = stretches.filter { it.id in r.stretchIds }.map { it.name }
                Card(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            AppText(
                                Formatting.time(context, r.time),
                                role = TextRole.Title,
                                modifier = Modifier.clickable { timeDialogFor = r.key },
                            )
                            AppText(
                                if (names.isEmpty()) "No set stretches (optional, tap to choose)" else names.joinToString(", "),
                                color = colors.accent,
                                modifier = Modifier.clickable { stretchDialogFor = r.key }.padding(vertical = 4.dp),
                            )
                        }
                        StatusIconButton(
                            icon = Icons.Filled.Delete,
                            contentDescription = "Remove time",
                            onClick = { form.removeReminder(r.key) },
                        )
                    }
                }
            }
        }
    }

    timeDialogFor?.let { key ->
        if (key == KEY_WINDOW_START || key == KEY_WINDOW_END) {
            val isStart = key == KEY_WINDOW_START
            TimePickerDialog(
                title = if (isStart) "From" else "Until",
                initial = if (isStart) form.windowStart else form.windowEnd,
                onDismiss = { timeDialogFor = null },
                onConfirm = { time ->
                    if (isStart) form.windowStart = time else form.windowEnd = time
                    timeDialogFor = null
                },
            )
        } else {
            val existing = form.reminders.firstOrNull { it.key == key }
            TimePickerDialog(
                title = "Reminder time",
                initial = existing?.time ?: LocalTime.of(10, 0),
                onDismiss = { timeDialogFor = null },
                onConfirm = { time ->
                    if (existing == null) form.addReminder(time) else form.updateTime(key, time)
                    timeDialogFor = null
                },
            )
        }
    }

    stretchDialogFor?.let { key ->
        val existing = form.reminders.firstOrNull { it.key == key }
        if (existing != null) {
            StretchPickerDialog(
                stretches = stretches,
                initial = existing.stretchIds,
                onDismiss = { stretchDialogFor = null },
                onConfirm = { ids ->
                    form.updateStretches(key, ids)
                    stretchDialogFor = null
                },
                onCreateStretch = onCreateStretch,
            )
        }
    }

    if (confirmDelete) {
        AlertDialog(
            title = "Delete schedule?",
            text = "\"${form.name}\" and all of its reminder times will be removed.",
            confirmText = "Delete",
            onConfirm = {
                confirmDelete = false
                onDelete()
            },
            onDismissRequest = { confirmDelete = false },
            cancelText = "Cancel",
            isConfirmDestructive = true,
        )
    }
}

/**
 * SCHED-001 / SCHED-012: a time, picked on coldfront-ui's hour and minute drums in its dialog,
 * in the 12- or 24-hour form the system is set to.
 */
@Composable
private fun TimePickerDialog(
    title: String,
    initial: LocalTime,
    onDismiss: () -> Unit,
    onConfirm: (LocalTime) -> Unit,
) {
    var pending by remember { mutableStateOf(initial) }
    AlertDialog(
        title = title,
        confirmText = "OK",
        onConfirm = { onConfirm(pending) },
        onDismissRequest = onDismiss,
        cancelText = "Cancel",
        content = {
            TimePicker(
                time = pending,
                onTimeChange = { pending = it },
                hourDescription = "Hour",
                minuteDescription = "Minute",
                periodDescription = "AM or PM",
            )
        },
    )
}

@Composable
private fun StretchPickerDialog(
    stretches: List<Stretch>,
    initial: Set<Long>,
    onDismiss: () -> Unit,
    onConfirm: (Set<Long>) -> Unit,
    onCreateStretch: (Stretch, (Long) -> Unit) -> Unit,
) {
    var selected by remember { mutableStateOf(initial) }
    var creating by remember { mutableStateOf(false) }

    // LIB-007: the library's editor replaces the picker until saved or cancelled; the ticks are
    // remembered here, and the new stretch is ticked once it has its id.
    if (creating) {
        StretchEditDialog(
            initial = Stretch(name = ""),
            onDismiss = { creating = false },
            onSave = { newStretch ->
                creating = false
                onCreateStretch(newStretch) { newId -> selected = selected + newId }
            },
        )
        return
    }

    AlertDialog(
        title = "Stretches for this time",
        confirmText = "OK",
        onConfirm = { onConfirm(selected) },
        onDismissRequest = onDismiss,
        cancelText = "Cancel",
        content = {
            Column {
                if (stretches.isEmpty()) {
                    AppText("Your stretch library is empty. Add one below.")
                } else {
                    LazyColumn(Modifier.heightIn(max = 360.dp)) {
                        items(stretches, key = { it.id }) { s ->
                            // The whole row takes the tap.
                            CheckboxRow(
                                checked = s.id in selected,
                                onCheckedChange = { checked ->
                                    selected = if (checked) selected + s.id else selected - s.id
                                },
                                label = s.name,
                            )
                        }
                    }
                }
                TextButton(text = "+ New stretch…", onClick = { creating = true })
            }
        },
    )
}

private const val KEY_WINDOW_START = -2L
private const val KEY_WINDOW_END = -3L

private val INTERVAL_CHOICES = listOf(15, 20, 30, 45, 60, 90, 120)

/** SCHED-011 / SCHED-012: interval, minute past the hour, window, and a preview of the slots. */
@Composable
private fun RepeatingSection(
    form: ScheduleEditForm,
    onPickStart: () -> Unit,
    onPickEnd: () -> Unit,
) {
    val context = LocalContext.current
    val colors = ColdfrontTheme.colors
    var minuteText by remember { mutableStateOf(form.minutePastHour.toString()) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AppText("Every", role = TextRole.BodyStrong)
        val choices = (INTERVAL_CHOICES + form.intervalMinutes).distinct().sorted()
        ChoiceChips(
            options = choices.map { minutes -> if (minutes % 60 == 0) "${minutes / 60} h" else "$minutes min" },
            isSelected = { form.intervalMinutes == choices[it] },
            onToggle = { form.intervalMinutes = choices[it] },
            columns = 4,
        )
        AppText("At minute past the hour (0-59)", role = TextRole.Meta)
        NumberField(
            value = minuteText,
            onValueChange = { v ->
                val digits = v.filter { it.isDigit() }.take(2)
                minuteText = digits
                digits.toIntOrNull()?.takeIf { it in 0..59 }?.let { form.minutePastHour = it }
            },
            contentDescription = "At minute past the hour (0-59)",
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            AppText("From", role = TextRole.BodyStrong)
            SecondaryButton(text = Formatting.time(context, form.windowStart), onClick = onPickStart)
            AppText("until", role = TextRole.BodyStrong)
            SecondaryButton(text = Formatting.time(context, form.windowEnd), onClick = onPickEnd)
        }
        val slots = form.previewSlots
        AppText(
            when {
                form.windowEnd.isBefore(form.windowStart) -> "The end time must be after the start time."
                slots.isEmpty() -> "No reminder fits between these times."
                else -> "${slots.size} a day: " + slots.joinToString(", ") { Formatting.time(context, it) }
            },
            role = TextRole.Meta,
            color = if (slots.isEmpty()) colors.destructive else colors.dim,
        )
        AppText(
            "Reminders include the end time. Repeating reminders don't pick stretches; the stretch " +
                "session suggests your unmet goals instead.",
            role = TextRole.Meta,
        )
        if (form.intervalMinutes !in RepeatRule.MIN_INTERVAL..RepeatRule.MAX_INTERVAL) {
            AppText("Pick an interval.", color = colors.destructive)
        }
    }
}
