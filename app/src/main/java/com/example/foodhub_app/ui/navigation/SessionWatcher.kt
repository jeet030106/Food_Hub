package com.example.foodhub_app.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavController
import com.example.foodhub_app.data.FoodHubSession
import kotlinx.coroutines.delay

/**
 * Sends the user back to the auth screen whenever the session ends, and logs out
 * automatically once the stored JWT expires while the app is in the foreground.
 */
@Composable
fun SessionWatcher(session: FoodHubSession, navController: NavController) {
    LaunchedEffect(Unit) {
        session.logoutEvents.collect {
            navController.navigate(Auth) {
                popUpTo(navController.graph.id) { inclusive = true }
                launchSingleTop = true
            }
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                if (session.isTokenExpired()) session.logout()
                // Sleep until the token expires, but re-check at least once a minute
                // so a token stored after login is picked up.
                val expiry = session.getTokenExpiryMillis()
                val wait = if (expiry == null) 60_000L
                else (expiry - System.currentTimeMillis()).coerceIn(1_000L, 60_000L)
                delay(wait)
            }
        }
    }
}
