package com.garagesync.app

import android.os.Bundle
import android.graphics.Color as AndroidColor
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.garagesync.app.ui.GarageSyncViewModel
import com.garagesync.app.ui.screens.AddFuelScreen
import com.garagesync.app.ui.screens.AddPaperScreen
import com.garagesync.app.ui.screens.AddServiceScreen
import com.garagesync.app.ui.screens.DocumentDetailScreen
import com.garagesync.app.ui.screens.FuelTrackerScreen
import com.garagesync.app.ui.screens.GarageScreen
import com.garagesync.app.ui.screens.HomeScreen
import com.garagesync.app.ui.screens.PapersScreen
import com.garagesync.app.ui.screens.ProfileScreen
import com.garagesync.app.ui.screens.RemindersScreen
import com.garagesync.app.ui.screens.ServiceScreen
import com.garagesync.app.ui.screens.SignInScreen
import com.garagesync.app.ui.screens.VehicleDetailsScreen
import com.garagesync.app.ui.components.VaultGate
import com.garagesync.app.ui.theme.GarageSyncTheme
import com.garagesync.app.ui.theme.OnSurfaceMutedDark
import com.garagesync.app.ui.theme.OrangePrimaryDark

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT),
        )

        val appGraph = (application as GarageSyncApplication).appGraph
        val factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                GarageSyncViewModel(appGraph) as T
        }

        setContent {
            val viewModel: GarageSyncViewModel = viewModel(factory = factory)

            GarageSyncTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    GarageSyncApp(viewModel = viewModel)
                }
            }
        }
    }
}

private val BOTTOM_NAV_ROUTES = setOf("home", "garage", "service", "profile")

@Composable
private fun GarageSyncApp(viewModel: GarageSyncViewModel) {
    val user by viewModel.currentUser.collectAsState()

    if (user == null) {
        SignInScreen(viewModel = viewModel)
        return
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (currentRoute in BOTTOM_NAV_ROUTES) {
                AppBottomBar(navController = navController, currentRoute = currentRoute)
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = "home",
            modifier = Modifier.padding(innerPadding),
        ) {
            composable("home") {
                HomeScreen(
                    viewModel = viewModel,
                    onAddFuel = { vehicleId -> navController.navigate("fuel_tracker/$vehicleId") },
                    onEditEntry = { vehicleId, entryId -> navController.navigate("add_fuel/$vehicleId?entryId=$entryId") },
                    onOpenService = { vehicleId -> navController.navigate("service_detail/$vehicleId") },
                    onOpenPapers = { vehicleId -> navController.navigate("papers/$vehicleId") },
                    onOpenReminders = { vehicleId -> navController.navigate("reminders/$vehicleId") },
                    onOpenDetails = { vehicleId -> navController.navigate("vehicle_details/$vehicleId") },
                    onSignOut = { viewModel.signOut() },
                )
            }

            composable("garage") {
                GarageScreen(
                    viewModel = viewModel,
                    onOpenVehicle = { vehicleId -> navController.navigate("vehicle/$vehicleId") },
                )
            }

            composable("service") {
                val vehicleId by viewModel.vehicleId.collectAsState()
                val id = vehicleId
                if (id == null) {
                    NoVehicleState(onGoToGarage = {
                        navController.navigate("garage") {
                            popUpTo("home") { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    })
                } else {
                    ServiceScreen(
                        viewModel = viewModel,
                        vehicleId = id,
                        onBack = null,
                        onAddService = { navController.navigate("add_service/$id") },
                        onEditEntry = { entryId -> navController.navigate("add_service/$id?entryId=$entryId") },
                    )
                }
            }

            composable("profile") {
                ProfileScreen(viewModel = viewModel, onSignOut = { viewModel.signOut() })
            }

            composable(
                route = "vehicle/{vehicleId}",
                arguments = listOf(navArgument("vehicleId") { type = NavType.StringType }),
            ) { backStack ->
                val vehicleId = backStack.arguments?.getString("vehicleId").orEmpty()
                VehicleDashboardScreenRoute(viewModel, vehicleId, navController)
            }

            composable(
                route = "fuel_tracker/{vehicleId}",
                arguments = listOf(navArgument("vehicleId") { type = NavType.StringType }),
            ) { backStack ->
                val vehicleId = backStack.arguments?.getString("vehicleId").orEmpty()
                FuelTrackerScreen(
                    viewModel = viewModel,
                    vehicleId = vehicleId,
                    onBack = { navController.popBackStack() },
                    onAddFuel = { navController.navigate("add_fuel/$vehicleId") },
                    onEditEntry = { entryId -> navController.navigate("add_fuel/$vehicleId?entryId=$entryId") },
                )
            }

            composable(
                route = "add_fuel/{vehicleId}?entryId={entryId}",
                arguments = listOf(
                    navArgument("vehicleId") { type = NavType.StringType },
                    navArgument("entryId") { type = NavType.StringType; nullable = true },
                ),
            ) { backStack ->
                AddFuelScreen(
                    viewModel = viewModel,
                    vehicleId = backStack.arguments?.getString("vehicleId").orEmpty(),
                    editingEntryId = backStack.arguments?.getString("entryId"),
                    onBack = { navController.popBackStack() },
                )
            }

            composable(
                route = "service_detail/{vehicleId}",
                arguments = listOf(navArgument("vehicleId") { type = NavType.StringType }),
            ) { backStack ->
                val vehicleId = backStack.arguments?.getString("vehicleId").orEmpty()
                ServiceScreen(
                    viewModel = viewModel,
                    vehicleId = vehicleId,
                    onBack = { navController.popBackStack() },
                    onAddService = { navController.navigate("add_service/$vehicleId") },
                    onEditEntry = { entryId -> navController.navigate("add_service/$vehicleId?entryId=$entryId") },
                )
            }

            composable(
                route = "add_service/{vehicleId}?entryId={entryId}",
                arguments = listOf(
                    navArgument("vehicleId") { type = NavType.StringType },
                    navArgument("entryId") { type = NavType.StringType; nullable = true },
                ),
            ) { backStack ->
                AddServiceScreen(
                    viewModel = viewModel,
                    vehicleId = backStack.arguments?.getString("vehicleId").orEmpty(),
                    editingEntryId = backStack.arguments?.getString("entryId"),
                    onBack = { navController.popBackStack() },
                )
            }

            composable(
                route = "papers/{vehicleId}",
                arguments = listOf(navArgument("vehicleId") { type = NavType.StringType }),
            ) { backStack ->
                val vehicleId = backStack.arguments?.getString("vehicleId").orEmpty()
                VaultGate {
                    PapersScreen(
                        viewModel = viewModel,
                        vehicleId = vehicleId,
                        onBack = { navController.popBackStack() },
                        onAddPaper = { navController.navigate("add_paper/$vehicleId") },
                        onOpenDocument = { documentId -> navController.navigate("document/$vehicleId/$documentId") },
                    )
                }
            }

            composable(
                route = "add_paper/{vehicleId}",
                arguments = listOf(navArgument("vehicleId") { type = NavType.StringType }),
            ) { backStack ->
                AddPaperScreen(
                    viewModel = viewModel,
                    vehicleId = backStack.arguments?.getString("vehicleId").orEmpty(),
                    onBack = { navController.popBackStack() },
                )
            }

            composable(
                route = "document/{vehicleId}/{documentId}",
                arguments = listOf(
                    navArgument("vehicleId") { type = NavType.StringType },
                    navArgument("documentId") { type = NavType.StringType },
                ),
            ) { backStack ->
                DocumentDetailScreen(
                    viewModel = viewModel,
                    vehicleId = backStack.arguments?.getString("vehicleId").orEmpty(),
                    documentId = backStack.arguments?.getString("documentId").orEmpty(),
                    onBack = { navController.popBackStack() },
                )
            }

            composable(
                route = "vehicle_details/{vehicleId}",
                arguments = listOf(navArgument("vehicleId") { type = NavType.StringType }),
            ) { backStack ->
                VehicleDetailsScreen(
                    viewModel = viewModel,
                    vehicleId = backStack.arguments?.getString("vehicleId").orEmpty(),
                    onBack = { navController.popBackStack() },
                )
            }

            composable(
                route = "reminders/{vehicleId}",
                arguments = listOf(navArgument("vehicleId") { type = NavType.StringType }),
            ) { backStack ->
                RemindersScreen(
                    viewModel = viewModel,
                    vehicleId = backStack.arguments?.getString("vehicleId").orEmpty(),
                    onBack = { navController.popBackStack() },
                )
            }
        }
    }
}

@Composable
private fun NoVehicleState(onGoToGarage: () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Add a vehicle to get started")
            TextButton(onClick = onGoToGarage) {
                Text("Go to Garage")
            }
        }
    }
}

@Composable
private fun VehicleDashboardScreenRoute(viewModel: GarageSyncViewModel, vehicleId: String, navController: NavHostController) {
    com.garagesync.app.ui.screens.VehicleDashboardScreen(
        viewModel = viewModel,
        vehicleId = vehicleId,
        onAddFuel = { id -> navController.navigate("fuel_tracker/$id") },
        onEditEntry = { id, entryId -> navController.navigate("add_fuel/$id?entryId=$entryId") },
        onOpenService = { id -> navController.navigate("service_detail/$id") },
        onOpenPapers = { id -> navController.navigate("papers/$id") },
        onOpenReminders = { id -> navController.navigate("reminders/$id") },
        onOpenDetails = { id -> navController.navigate("vehicle_details/$id") },
        onBack = { navController.popBackStack() },
    )
}

@Composable
private fun AppBottomBar(navController: NavHostController, currentRoute: String?) {
    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
        val items = listOf(
            Triple("Home", Icons.Filled.Home, "home"),
            Triple("Garage", Icons.Filled.DirectionsCar, "garage"),
            Triple("Service", Icons.Filled.Build, "service"),
            Triple("Profile", Icons.Filled.Person, "profile"),
        )
        items.forEach { (label, icon, route) ->
            NavigationBarItem(
                selected = currentRoute == route,
                onClick = {
                    if (currentRoute != route) {
                        navController.navigate(route) {
                            popUpTo("home") { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                },
                icon = { Icon(icon, contentDescription = label) },
                label = { Text(label) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = OrangePrimaryDark,
                    selectedTextColor = OrangePrimaryDark,
                    indicatorColor = OrangePrimaryDark.copy(alpha = 0.15f),
                    unselectedIconColor = OnSurfaceMutedDark,
                    unselectedTextColor = OnSurfaceMutedDark,
                ),
            )
        }
    }
}
