package com.derekwinters.stretch.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.ui.graphics.vector.ImageVector
import com.derekwinters.coldfront.ui.NavigationBarItem
import com.derekwinters.stretch.ui.icons.TabIcons

/**
 * HOME-004: the bottom navigation bar's five items, in bar order. Every item has its [label],
 * always shown (HOME-004 invariant); [selectedIcon] and [icon] are its icon when selected and
 * not.
 */
enum class TopTab(val route: String, val label: String, val icon: ImageVector, val selectedIcon: ImageVector) {
    HOME(Routes.HOME, "Home", Icons.Outlined.Home, Icons.Filled.Home),
    SCHEDULES(Routes.SCHEDULES, "Schedules", TabIcons.CalendarMonthOutlined, TabIcons.CalendarMonthFilled),
    GOALS(Routes.GOALS, "Goals", TabIcons.MilitaryTechOutlined, TabIcons.MilitaryTechFilled),
    TRENDS(Routes.TRENDS, "Trends", TabIcons.ShowChartOutlined, TabIcons.ShowChartFilled),
    SETTINGS(Routes.SETTINGS, "Settings", Icons.Outlined.Settings, Icons.Filled.Settings),
    ;

    companion object {
        /** The tab whose screen [route] is, or null for a screen opened above a tab (no bar). */
        fun forRoute(route: String?): TopTab? = entries.firstOrNull { it.route == route }

        /**
         * HOME-004 / HOME-013: the bar's items for coldfront-ui's `NavigationBarLayout`, in bar
         * order, each labelled (the library always shows the labels).
         */
        val barItems: List<NavigationBarItem> = entries.map { NavigationBarItem(it.label, it.icon, it.selectedIcon) }
    }
}
