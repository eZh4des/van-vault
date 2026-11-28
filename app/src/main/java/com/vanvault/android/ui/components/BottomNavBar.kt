package com.vanvault.android.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Receipt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vanvault.android.domain.model.UserRole
import com.vanvault.android.ui.i18n.LocalAppStrings

enum class NavItem {
    HOME, INVENTORY, SALES, MAP, PROFILE
}

private data class NavDestination(
    val item: NavItem,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

@Composable
fun VanVaultBottomNavBar(
    currentRoute: NavItem,
    onNavigate: (NavItem) -> Unit,
    userRole: UserRole = UserRole.ADMIN
) {
    val strings = LocalAppStrings.current
    val outlineColor = MaterialTheme.colorScheme.outlineVariant

    val destinations = when (userRole) {
        UserRole.CLIENT -> listOf(
            NavDestination(NavItem.HOME, strings.navHome, Icons.Filled.Home, Icons.Outlined.Home),
            NavDestination(NavItem.MAP, strings.navMap, Icons.Filled.Map, Icons.Outlined.Map),
            NavDestination(NavItem.PROFILE, strings.navProfile, Icons.Filled.Person, Icons.Outlined.Person)
        )
        UserRole.TECHNICIAN, UserRole.ADMIN -> listOf(
            NavDestination(NavItem.HOME, strings.navHome, Icons.Filled.Home, Icons.Outlined.Home),
            NavDestination(NavItem.INVENTORY, strings.navInventory, Icons.Filled.Inventory2, Icons.Outlined.Inventory2),
            NavDestination(NavItem.SALES, strings.navSales, Icons.Filled.Receipt, Icons.Outlined.Receipt),
            NavDestination(NavItem.PROFILE, strings.navProfile, Icons.Filled.Person, Icons.Outlined.Person)
        )
    }

    NavigationBar(
        modifier = Modifier
            .fillMaxWidth()
            .drawBehind {
                drawLine(
                    color = outlineColor,
                    start = Offset(0f, 0f),
                    end = Offset(size.width, 0f),
                    strokeWidth = 1.dp.toPx()
                )
            },
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp
    ) {
        val colors = NavigationBarItemDefaults.colors(
            selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
            selectedTextColor = MaterialTheme.colorScheme.primary,
            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
        )

        destinations.forEach { dest ->
            val selected = currentRoute == dest.item
            NavigationBarItem(
                selected = selected,
                onClick = { onNavigate(dest.item) },
                icon = {
                    Icon(
                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                        contentDescription = dest.label
                    )
                },
                label = {
                    Text(
                        text = dest.label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                colors = colors
            )
        }
    }
}
