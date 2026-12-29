package com.garagesync.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.garagesync.app.ui.GarageSyncViewModel
import com.garagesync.app.ui.screens.AddFuelScreen
import com.garagesync.app.ui.screens.HomeScreen
import com.garagesync.app.ui.screens.SignInScreen
import com.garagesync.app.ui.theme.GarageSyncTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val appGraph = (application as GarageSyncApplication).appGraph
        val factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                GarageSyncViewModel(appGraph) as T
        }

        setContent {
            val viewModel: GarageSyncViewModel = viewModel(factory = factory)
            val darkTheme = isSystemInDarkTheme()

            GarageSyncTheme(darkTheme = darkTheme) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    GarageSyncApp(viewModel = viewModel)
                }
            }
        }
    }
}

@Composable
private fun GarageSyncApp(viewModel: GarageSyncViewModel) {
    val user by viewModel.currentUser.collectAsState()

    if (user == null) {
        SignInScreen(viewModel = viewModel)
        return
    }

    val navController = rememberNavController()
    NavHost(navController = navController, startDestination = "home") {
        composable("home") {
            HomeScreen(
                viewModel = viewModel,
                onAddFuel = { navController.navigate("add_fuel") },
                onSignOut = { viewModel.signOut() }
            )
        }
        composable("add_fuel") {
            AddFuelScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() }
            )
        }
    }
}
