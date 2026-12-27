package com.chesscoach.app.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/**
 * Lightweight, zero-dependency typed back stack for full-screen navigation.
 */
@Stable
class AppNavigator(initialRoute: AppRoute = AppRoute.Home) {
    private val backStack = mutableStateListOf<AppRoute>(initialRoute)

    val current: AppRoute get() = backStack.lastOrNull() ?: AppRoute.Home
    val canPop: Boolean get() = backStack.size > 1

    var modal: AppModal? by mutableStateOf(null)
        private set

    fun push(route: AppRoute) {
        if (current::class == route::class && route !is AppRoute.Train) {
            return
        }
        if (current is AppRoute.Train && route is AppRoute.Train) {
            backStack[backStack.lastIndex] = route
            return
        }
        backStack.add(route)
    }

    fun pop(): Boolean {
        if (backStack.size <= 1) return false
        backStack.removeAt(backStack.lastIndex)
        return true
    }

    fun popToHome() {
        while (backStack.size > 1) {
            backStack.removeAt(backStack.lastIndex)
        }
    }

    fun showModal(next: AppModal) {
        modal = next
    }

    fun dismissModal() {
        modal = null
    }
}

@Composable
fun rememberAppNavigator(initialRoute: AppRoute = AppRoute.Home): AppNavigator =
    remember { AppNavigator(initialRoute) }
