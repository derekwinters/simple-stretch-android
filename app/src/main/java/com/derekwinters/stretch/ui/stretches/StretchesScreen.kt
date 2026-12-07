package com.derekwinters.stretch.ui.stretches

import android.app.Application
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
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
import com.derekwinters.coldfront.ui.AppText
import com.derekwinters.coldfront.ui.ColdfrontTheme
import com.derekwinters.coldfront.ui.FabIconButton
import com.derekwinters.coldfront.ui.HorizontalDivider
import com.derekwinters.coldfront.ui.ListLayout
import com.derekwinters.coldfront.ui.ScreenHeaderBack
import com.derekwinters.coldfront.ui.StockListItem
import com.derekwinters.coldfront.ui.TextRole
import com.derekwinters.stretch.StretchApp
import com.derekwinters.stretch.data.Stretch
import com.derekwinters.stretch.notifications.Notifications
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class StretchesViewModel(application: Application) : AndroidViewModel(application) {
    private val repo = (application as StretchApp).repository

    val stretches: StateFlow<List<Stretch>> =
        repo.stretches.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun save(stretch: Stretch) {
        viewModelScope.launch { repo.saveStretch(stretch) }
    }

    fun delete(stretch: Stretch) {
        viewModelScope.launch { repo.deleteStretch(stretch) }
    }
}

/** LIB-006: the stretch library. HOME-013: coldfront-ui's list layout, rows, dividers and FAB. */
@Composable
fun StretchesScreen(
    onBack: () -> Unit,
    viewModel: StretchesViewModel = viewModel(),
) {
    val stretches by viewModel.stretches.collectAsStateWithLifecycle()
    // null = closed; Stretch with id 0 = new.
    var editing by remember { mutableStateOf<Stretch?>(null) }
    val spacing = ColdfrontTheme.spacing

    ListLayout(
        title = "My stretches", // LIB-006
        back = ScreenHeaderBack(contentDescription = "Back", onClick = onBack),
        bottomSlot = {
            FabIconButton(
                icon = Icons.Filled.Add,
                contentDescription = "Add stretch",
                onClick = { editing = Stretch(name = "") },
            )
        },
    ) {
        // LIB-006: say how to add one, so the + button is not the only clue.
        item {
            AppText(
                "Add your own stretches with +",
                role = TextRole.Meta,
                modifier = Modifier.padding(horizontal = spacing.lg, vertical = spacing.md),
            )
        }
        items(stretches, key = { it.id }) { s ->
            StockListItem(
                headline = s.name,
                modifier = Modifier.clickable { editing = s },
                supportingText = s.description.takeIf { it.isNotBlank() },
                trailingContent = if (s.durationSeconds != null) {
                    { AppText(Notifications.formatDuration(s.durationSeconds), role = TextRole.Meta) }
                } else {
                    null
                },
            )
            HorizontalDivider()
        }
        // Room under the last row for the FAB.
        item { Spacer(Modifier.height(88.dp)) }
    }

    editing?.let { s ->
        StretchEditDialog(
            initial = s,
            onDismiss = { editing = null },
            onSave = {
                viewModel.save(it)
                editing = null
            },
            onDelete = if (s.id != 0L) {
                {
                    viewModel.delete(s)
                    editing = null
                }
            } else {
                null
            },
        )
    }
}
