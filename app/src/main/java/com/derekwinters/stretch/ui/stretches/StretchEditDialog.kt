package com.derekwinters.stretch.ui.stretches

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.derekwinters.coldfront.ui.AlertDialog
import com.derekwinters.coldfront.ui.AppText
import com.derekwinters.coldfront.ui.ColdfrontTheme
import com.derekwinters.coldfront.ui.NumberField
import com.derekwinters.coldfront.ui.TextButton
import com.derekwinters.coldfront.ui.TextField
import com.derekwinters.coldfront.ui.TextRole
import com.derekwinters.stretch.data.Stretch

/**
 * The stretch editor (LIB-001), shared by the library screen and the "New stretch…" entry of
 * every stretch picker (LIB-007). [initial] with id 0 is a new stretch; [onDelete] is null for a
 * new stretch, which hides the delete button. HOME-013: coldfront-ui's dialog and fields; each
 * field's name is shown above it and is its content description.
 */
@Composable
fun StretchEditDialog(
    initial: Stretch,
    onDismiss: () -> Unit,
    onSave: (Stretch) -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    var name by remember { mutableStateOf(initial.name) }
    var description by remember { mutableStateOf(initial.description) }
    var duration by remember { mutableStateOf(initial.durationSeconds?.toString() ?: "") }
    var confirmDelete by remember { mutableStateOf(false) }

    if (confirmDelete && onDelete != null) {
        AlertDialog(
            title = "Delete \"${initial.name}\"?",
            text = "It will also be removed from any reminder times that use it, and its goal and completion history will be deleted.",
            confirmText = "Delete",
            onConfirm = onDelete,
            onDismissRequest = { confirmDelete = false },
            cancelText = "Cancel",
            isConfirmDestructive = true,
        )
        return
    }

    AlertDialog(
        title = if (initial.id == 0L) "New stretch" else "Edit stretch",
        confirmText = "Save",
        onConfirm = {
            onSave(
                initial.copy(
                    name = name.trim(),
                    description = description.trim(),
                    durationSeconds = duration.toIntOrNull()?.takeIf { it > 0 },
                ),
            )
        },
        onDismissRequest = onDismiss,
        cancelText = "Cancel",
        confirmEnabled = name.isNotBlank(),
        content = {
            Column(verticalArrangement = Arrangement.spacedBy(ColdfrontTheme.spacing.sm)) {
                AppText("Name", role = TextRole.Meta)
                TextField(value = name, onValueChange = { name = it }, contentDescription = "Name")
                AppText("Instructions (optional)", role = TextRole.Meta)
                TextField(
                    value = description,
                    onValueChange = { description = it },
                    contentDescription = "Instructions (optional)",
                    singleLine = false,
                    minLines = 2,
                )
                AppText("Duration in seconds (optional)", role = TextRole.Meta)
                NumberField(
                    value = duration,
                    onValueChange = { v -> duration = v.filter { it.isDigit() }.take(4) },
                    contentDescription = "Duration in seconds (optional)",
                )
                if (onDelete != null) {
                    TextButton(text = "Delete stretch", onClick = { confirmDelete = true })
                }
            }
        },
    )
}
