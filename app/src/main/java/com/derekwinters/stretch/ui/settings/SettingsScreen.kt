package com.derekwinters.stretch.ui.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import com.derekwinters.coldfront.ui.ColdfrontTheme
import com.derekwinters.coldfront.ui.HorizontalDivider
import com.derekwinters.coldfront.ui.ListLayout
import com.derekwinters.coldfront.ui.StockListItem

/**
 * HOME-011: the Settings tab, a list of labelled items. It has no state of its own, so the tab and
 * its tests use this one composable. HOME-013: coldfront-ui's list layout, rows and dividers.
 */
@Composable
fun SettingsContent(onOpenStretches: () -> Unit) {
    ListLayout(title = "Settings") {
        // HOME-004 invariant / LIB-006: the stretch library is reached by a labelled item.
        item {
            StockListItem(
                headline = "My stretches",
                modifier = Modifier.clickable(onClick = onOpenStretches),
                supportingText = "Add, rename or remove stretches",
                trailingContent = {
                    Image(
                        Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        colorFilter = ColorFilter.tint(ColdfrontTheme.colors.dim),
                    )
                },
            )
            HorizontalDivider()
        }
    }
}
