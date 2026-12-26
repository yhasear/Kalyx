package com.kalyx.app.navigation

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.google.firebase.auth.FirebaseAuth
import com.kalyx.app.ui.auth.AuthScreen
import com.kalyx.app.ui.chat.ChatScreen
import com.kalyx.app.ui.home.HomeScreen
import com.kalyx.app.ui.vault.VaultScreen

@Composable
fun KalyxNavGraph() {
    val navController = rememberNavController()
    val startDestination = if (FirebaseAuth.getInstance().currentUser != null) "home" else "auth"

    NavHost(
        navController = navController,
        startDestination = startDestination
    ) {
        composable("auth") {
            AuthScreen(
                onAuthenticated = {
                    navController.navigate("home") {
                        popUpTo("auth") { inclusive = true }
                    }
                }
            )
        }

        composable("home") {
            HomeScreen(
                onOpenChat = { chatId, peerUid, peerName, peerUsername ->
                    val encodedName = Uri.encode(peerName)
                    val encodedHandle = Uri.encode(peerUsername)
                    navController.navigate("chat/$chatId/$peerUid/$encodedName/$encodedHandle")
                },
                onOpenVault = {
                    navController.navigate("vault")
                },
                onSignedOut = {
                    navController.navigate("auth") {
                        popUpTo("home") { inclusive = true }
                    }
                }
            )
        }

        composable("vault") {
            VaultScreen(
                onBack = { navController.popBackStack() },
                onJumpToMessage = { chatId, peerUid, peerName, peerUsername, _, _ ->
                    if (chatId.isNotBlank() && peerUid.isNotBlank()) {
                        val encodedName = Uri.encode(peerName)
                        val encodedHandle = Uri.encode(peerUsername)
                        navController.navigate("chat/$chatId/$peerUid/$encodedName/$encodedHandle")
                    }
                }
            )
        }

        composable(
            route = "chat/{chatId}/{peerUid}/{peerName}/{peerUsername}",
            arguments = listOf(
                navArgument("chatId") { type = NavType.StringType },
                navArgument("peerUid") { type = NavType.StringType },
                navArgument("peerName") { type = NavType.StringType },
                navArgument("peerUsername") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val chatId = backStackEntry.arguments?.getString("chatId").orEmpty()
            val peerUid = backStackEntry.arguments?.getString("peerUid").orEmpty()
            val peerName = Uri.decode(backStackEntry.arguments?.getString("peerName").orEmpty())
            val peerUsername = Uri.decode(backStackEntry.arguments?.getString("peerUsername").orEmpty())

            ChatScreen(
                chatId = chatId,
                peerUid = peerUid,
                peerName = peerName,
                peerUsername = peerUsername,
                onBack = { navController.popBackStack() }
            )
        }
    }
}
