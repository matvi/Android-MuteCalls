package com.mutecontact.app.presentation.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.mutecontact.app.presentation.contactpicker.ContactPickerScreen
import com.mutecontact.app.presentation.creategroup.CreateGroupScreen
import com.mutecontact.app.presentation.groupdetail.GroupDetailScreen
import com.mutecontact.app.presentation.home.HomeScreen
import com.mutecontact.app.presentation.repeatcaller.RepeatCallerSettingsScreen

sealed class Screen(val route: String) {
    data object Home : Screen("home")
    data object CreateGroup : Screen("group/new")
    data object GroupDetail : Screen("group/{groupId}") {
        fun createRoute(groupId: String) = "group/$groupId"
    }
    data object EditGroup : Screen("group/{groupId}/edit") {
        fun createRoute(groupId: String) = "group/$groupId/edit"
    }
    data object ContactPicker : Screen("group/{groupId}/add-contact") {
        fun createRoute(groupId: String) = "group/$groupId/add-contact"
    }
    data object RepeatCallerSettings : Screen("settings/repeat-caller")
}

@Composable
fun MuteContactNavGraph(navController: NavHostController = rememberNavController()) {
    NavHost(navController = navController, startDestination = Screen.Home.route) {
        composable(Screen.Home.route) {
            HomeScreen(
                onCreateGroup = { navController.navigate(Screen.CreateGroup.route) },
                onOpenGroup = { groupId -> navController.navigate(Screen.GroupDetail.createRoute(groupId)) },
                onOpenRepeatCallerSettings = { navController.navigate(Screen.RepeatCallerSettings.route) },
            )
        }
        composable(Screen.CreateGroup.route) {
            CreateGroupScreen(
                onBack = { navController.popBackStack() },
                onSaved = { navController.popBackStack() },
            )
        }
        composable(
            route = Screen.GroupDetail.route,
            arguments = listOf(navArgument("groupId") { type = NavType.StringType }),
        ) {
            GroupDetailScreen(
                onBack = { navController.popBackStack() },
                onAddContact = { groupId -> navController.navigate(Screen.ContactPicker.createRoute(groupId)) },
                onEditGroup = { groupId -> navController.navigate(Screen.EditGroup.createRoute(groupId)) },
            )
        }
        composable(
            route = Screen.EditGroup.route,
            arguments = listOf(navArgument("groupId") { type = NavType.StringType }),
        ) {
            CreateGroupScreen(
                onBack = { navController.popBackStack() },
                onSaved = { navController.popBackStack() },
            )
        }
        composable(
            route = Screen.ContactPicker.route,
            arguments = listOf(navArgument("groupId") { type = NavType.StringType }),
        ) {
            ContactPickerScreen(onBack = { navController.popBackStack() })
        }
        composable(Screen.RepeatCallerSettings.route) {
            RepeatCallerSettingsScreen(onBack = { navController.popBackStack() })
        }
    }
}
