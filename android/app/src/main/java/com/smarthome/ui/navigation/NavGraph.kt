package com.smarthome.ui.navigation

import androidx.compose.animation.*
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.*
import com.smarthome.ui.screens.bathroom.BathroomScreen
import com.smarthome.ui.screens.bedroom.BedroomScreen
import com.smarthome.ui.screens.dashboard.DashboardScreen
import com.smarthome.ui.screens.living.LivingRoomScreen
import com.smarthome.ui.screens.scenes.ScenesScreen
import com.smarthome.ui.screens.security.SecurityScreen
import com.smarthome.ui.screens.settings.SettingsScreen
import com.smarthome.ui.theme.*

sealed class Screen(
    val route: String,
    val title: String,
    val icon: ImageVector
) {
    object Dashboard : Screen("dashboard", "总览",  Icons.Default.Home)
    object Living    : Screen("living",    "客厅",  Icons.Default.LightMode)
    object Bathroom  : Screen("bathroom",  "浴室",  Icons.Default.WaterDrop)
    object Bedroom   : Screen("bedroom",   "卧室",  Icons.Default.AcUnit)
    object Scenes    : Screen("scenes",    "场景",  Icons.Default.AutoAwesome)
    object Security  : Screen("security",  "门禁",  Icons.Default.Security)
    object Settings  : Screen("settings",  "设置",  Icons.Default.Settings)
}

val bottomNavItems = listOf(
    Screen.Dashboard,
    Screen.Living,
    Screen.Bathroom,
    Screen.Bedroom,
    Screen.Scenes,
    Screen.Security,
    Screen.Settings
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SmartHomeNavGraph() {
    val navController = rememberNavController()

    Scaffold(
        bottomBar = {
            NavigationBar(
                containerColor = CardBackground,
                contentColor = Primary
            ) {
                val navBackStackEntry by navController.currentBackStackEntryAsState()
                val currentDestination = navBackStackEntry?.destination
                bottomNavItems.forEach { screen ->
                    val selected = currentDestination?.hierarchy?.any { it.route == screen.route } == true
                    NavigationBarItem(
                        icon = {
                            Icon(
                                screen.icon,
                                contentDescription = screen.title,
                                tint = if (selected) Primary else TextTertiary
                            )
                        },
                        label = {
                            Text(
                                screen.title,
                                color = if (selected) Primary else TextTertiary,
                                style = MaterialTheme.typography.labelSmall
                            )
                        },
                        selected = selected,
                        onClick = {
                            navController.navigate(screen.route) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Primary,
                            selectedTextColor = Primary,
                            indicatorColor = PrimaryGlow,
                            unselectedIconColor = TextTertiary,
                            unselectedTextColor = TextTertiary
                        )
                    )
                }
            }
        },
        containerColor = Background
    ) { paddingValues ->
        NavHost(
            navController = navController,
            startDestination = Screen.Dashboard.route,
            modifier = Modifier.padding(paddingValues),
            enterTransition  = { slideInHorizontally() + fadeIn() },
            exitTransition   = { slideOutHorizontally() + fadeOut() }
        ) {
            composable(Screen.Dashboard.route) {
                DashboardScreen(
                    onNavigateToLiving    = { navController.navigate(Screen.Living.route) },
                    onNavigateToSecurity  = { navController.navigate(Screen.Security.route) },
                    onNavigateToBathroom  = { navController.navigate(Screen.Bathroom.route) },
                    onNavigateToBedroom   = { navController.navigate(Screen.Bedroom.route) }
                )
            }
            composable(Screen.Living.route)   { LivingRoomScreen() }
            composable(Screen.Bathroom.route) { BathroomScreen() }
            composable(Screen.Bedroom.route)  { BedroomScreen() }
            composable(Screen.Scenes.route)   { ScenesScreen() }
            composable(Screen.Security.route) { SecurityScreen() }
            composable(Screen.Settings.route) { SettingsScreen() }
        }
    }
}
