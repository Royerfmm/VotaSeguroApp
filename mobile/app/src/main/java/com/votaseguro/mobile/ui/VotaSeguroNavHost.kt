package com.votaseguro.mobile.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.votaseguro.mobile.AppContainer
import com.votaseguro.mobile.ui.ballot.BallotScreen
import com.votaseguro.mobile.ui.ballot.BallotViewModel
import com.votaseguro.mobile.ui.home.HomeScreen
import com.votaseguro.mobile.ui.home.HomeViewModel
import com.votaseguro.mobile.ui.login.LoginScreen
import com.votaseguro.mobile.ui.login.LoginViewModel
import com.votaseguro.mobile.ui.password.ChangePasswordScreen
import com.votaseguro.mobile.ui.password.ChangePasswordViewModel
import com.votaseguro.mobile.ui.polling.PollingPlaceScreen
import com.votaseguro.mobile.ui.profile.ProfileScreen
import com.votaseguro.mobile.ui.profile.ProfileViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private object Routes {
    const val LOGIN = "login?expired={expired}"
    const val CHANGE_PASSWORD = "change-password"
    const val HOME = "home"
    const val PROFILE = "profile"
    const val POLLING_PLACE = "polling-place"
    const val BALLOT = "ballot/{electionId}"

    fun ballot(electionId: String) = "ballot/$electionId"

    fun login(expired: Boolean) = "login?expired=$expired"
}

/**
 * Sign in, forced password change (first sign in with the temporary password), the home with the active elections,
 * their candidates, the polling place and "Mis datos". Signing out, or a session that ended, goes back to sign in
 * and clears the back stack so no screen can be reopened with the back button.
 */
@Composable
fun VotaSeguroNavHost(container: AppContainer) {
    val navController = rememberNavController()
    val sessionEnded by container.sessionKeeper.ended.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    fun signOut(expired: Boolean) {
        container.sessionKeeper.stop()
        if (!expired) {
            scope.launch(Dispatchers.IO) { container.authService.logout() }
        }
        navController.goToLogin(expired)
    }

    // The session ended on the server (closed by an administrator, account deactivated) or the token expired.
    LaunchedEffect(sessionEnded) {
        if (sessionEnded && navController.currentDestination?.route != Routes.LOGIN) {
            withContext(Dispatchers.IO) { container.authService.logout() }
            navController.goToLogin(expired = true)
        }
    }

    NavHost(navController = navController, startDestination = Routes.login(expired = false)) {
        composable(
            route = Routes.LOGIN,
            arguments = listOf(navArgument("expired") {
                type = NavType.BoolType
                defaultValue = false
            }),
        ) { entry ->
            val viewModel = viewModel { LoginViewModel(container.authService) }
            LoginScreen(
                viewModel = viewModel,
                sessionExpired = entry.arguments?.getBoolean("expired") ?: false,
                onSignedIn = { mustChangePassword ->
                    container.sessionKeeper.start()
                    navController.navigate(if (mustChangePassword) Routes.CHANGE_PASSWORD else Routes.HOME) {
                        popUpTo(navController.graph.id) { inclusive = true }
                    }
                },
            )
        }
        composable(Routes.CHANGE_PASSWORD) {
            val viewModel = viewModel { ChangePasswordViewModel(container.authService) }
            ChangePasswordScreen(
                viewModel = viewModel,
                onChanged = {
                    navController.navigate(Routes.HOME) {
                        popUpTo(navController.graph.id) { inclusive = true }
                    }
                },
                onSignedOut = {
                    container.sessionKeeper.stop()
                    navController.goToLogin(expired = false)
                },
            )
        }
        composable(Routes.HOME) {
            val viewModel = viewModel { HomeViewModel(container.electionService) }
            HomeScreen(
                viewModel = viewModel,
                onOpenCandidates = { electionId -> navController.navigate(Routes.ballot(electionId)) },
                onOpenPollingPlace = { navController.navigate(Routes.POLLING_PLACE) },
                onOpenProfile = { navController.navigate(Routes.PROFILE) },
                onSignOut = { signOut(expired = false) },
                onSessionExpired = { signOut(expired = true) },
            )
        }
        composable(
            route = Routes.BALLOT,
            arguments = listOf(navArgument("electionId") { type = NavType.StringType }),
        ) { entry ->
            val electionId = entry.arguments?.getString("electionId").orEmpty()
            val viewModel = viewModel { BallotViewModel(container.electionService, electionId) }
            BallotScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
                onSessionExpired = { signOut(expired = true) },
            )
        }
        composable(Routes.POLLING_PLACE) {
            val viewModel = viewModel { ProfileViewModel(container.profileService, container.authService) }
            PollingPlaceScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
                onSessionExpired = { signOut(expired = true) },
            )
        }
        composable(Routes.PROFILE) {
            val viewModel = viewModel { ProfileViewModel(container.profileService, container.authService) }
            ProfileScreen(
                viewModel = viewModel,
                onSignedOut = { expired ->
                    container.sessionKeeper.stop()
                    navController.goToLogin(expired)
                },
                onBack = { navController.popBackStack() },
            )
        }
    }
}

private fun NavHostController.goToLogin(expired: Boolean) {
    navigate(Routes.login(expired)) {
        popUpTo(graph.id) { inclusive = true }
    }
}
