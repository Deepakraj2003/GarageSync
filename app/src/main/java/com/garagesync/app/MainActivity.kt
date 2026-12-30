package com.garagesync.app

import android.os.Bundle
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.garagesync.app.data.logic.VehicleData
import com.garagesync.app.ui.GarageSyncViewModel
import com.garagesync.app.ui.components.Glyph
import com.garagesync.app.ui.components.GlyphIcon
import com.garagesync.app.ui.components.Label
import com.garagesync.app.ui.screens.AddDocumentScreen
import com.garagesync.app.ui.screens.DetailsScreen
import com.garagesync.app.ui.screens.DocumentScreen
import com.garagesync.app.ui.screens.FuelDetailScreen
import com.garagesync.app.ui.screens.FuelScreen
import com.garagesync.app.ui.screens.GarageScreen
import com.garagesync.app.ui.screens.HomeScreen
import com.garagesync.app.ui.screens.InsightsScreen
import com.garagesync.app.ui.screens.NewEntryScreen
import com.garagesync.app.ui.screens.NoVehicleScreen
import com.garagesync.app.ui.screens.ProfileScreen
import com.garagesync.app.ui.screens.RemindersScreen
import com.garagesync.app.ui.screens.ServiceDetailScreen
import com.garagesync.app.ui.screens.ServiceScreen
import com.garagesync.app.ui.screens.SignInScreen
import com.garagesync.app.ui.screens.VaultGate
import com.garagesync.app.ui.screens.VaultScreen
import com.garagesync.app.ui.screens.VehicleFormScreen
import com.garagesync.app.ui.screens.ViewerScreen
import com.garagesync.app.ui.theme.Amber
import com.garagesync.app.ui.theme.GarageSyncTheme
import com.garagesync.app.ui.theme.Navy
import com.garagesync.app.ui.theme.colors
import com.garagesync.app.util.Money
import com.garagesync.app.util.canUseVaultLock

/** Long enough to pick a bill from another app without having to unlock again. */
private const val VAULT_RELOCK_MILLIS = 60_000L

class MainActivity : FragmentActivity() {
    private val viewModel: GarageSyncViewModel by viewModels {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                GarageSyncViewModel((application as GarageSyncApplication).appGraph) as T
        }
    }
    private var stoppedAt: Long? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val prefs by viewModel.prefs.collectAsState()
            SideEffect { Money.symbol = prefs.currency }
            GarageSyncTheme(darkTheme = prefs.darkTheme) { GarageSyncApp(viewModel, prefs.darkTheme) }
        }
    }

    override fun onStart() {
        super.onStart()
        val away = stoppedAt?.let { SystemClock.elapsedRealtime() - it } ?: 0
        if (away > VAULT_RELOCK_MILLIS) viewModel.setVaultUnlocked(false)
        stoppedAt = null
    }

    override fun onStop() {
        super.onStop()
        stoppedAt = SystemClock.elapsedRealtime()
    }
}

private val TABS = listOf(
    Triple("Home", Glyph.Home, "home"),
    Triple("Fuel", Glyph.Fuel, "fuel"),
    Triple("Service", Glyph.Wrench, "service"),
    Triple("Vault", Glyph.Lock, "vault"),
)

@Composable
private fun GarageSyncApp(viewModel: GarageSyncViewModel, darkTheme: Boolean) {
    val context = LocalContext.current
    val message by viewModel.message.collectAsState()
    LaunchedEffect(message) {
        message?.let {
            Toast.makeText(context, it, Toast.LENGTH_LONG).show()
            viewModel.showMessage(null)
        }
    }
    val user by viewModel.currentUser.collectAsState()
    if (user == null) {
        SystemBars(lightStatusIcons = true, lightNavigationIcons = darkTheme)
        SignInScreen(viewModel)
        return
    }

    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val garage by viewModel.garage.collectAsState()
    val selected by viewModel.selected.collectAsState()
    val prefs by viewModel.prefs.collectAsState()
    val unlocked by viewModel.vaultUnlocked.collectAsState()
    val lockShown = (route == "vault" || route?.startsWith("document/") == true) && !unlocked && prefs.lockVault && selected != null &&
        remember { context.canUseVaultLock() }
    SystemBars(lightStatusIcons = darkTheme || lockShown, lightNavigationIcons = darkTheme)

    val go: (String) -> Unit = { target ->
        if (TABS.any { it.third == target }) nav.openTab(target) else nav.navigate(target) { launchSingleTop = true }
    }
    val back: () -> Unit = { if (nav.previousBackStackEntry != null) nav.popBackStack() }

    /** Screens about one vehicle share the loading and "no vehicle yet" states. */
    @Composable
    fun WithVehicle(content: @Composable (VehicleData) -> Unit) {
        val data = selected
        when {
            data != null -> content(data)
            garage == null -> Box(Modifier.fillMaxSize().background(colors.background), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = colors.strong)
            }
            else -> NoVehicleScreen(viewModel, go)
        }
    }

    Column(Modifier.fillMaxSize().background(colors.background)) {
        NavHost(nav, startDestination = "home", modifier = Modifier.weight(1f)) {
            composable("home") { WithVehicle { HomeScreen(viewModel, it, go) } }
            composable("fuel") { WithVehicle { FuelScreen(it, go) } }
            composable("service") { WithVehicle { ServiceScreen(viewModel, it, go) } }
            composable("vault") { WithVehicle { data -> VaultGate(viewModel) { VaultScreen(viewModel, data, go) } } }
            composable("fuel/{id}") { e -> WithVehicle { FuelDetailScreen(viewModel, it, e.text("id").orEmpty(), back, go) } }
            composable("service/{id}") { e -> WithVehicle { ServiceDetailScreen(viewModel, it, e.text("id").orEmpty(), back, go) } }
            composable(
                "new/{kind}?id={id}&done={done}",
                listOf(optional("id"), navArgument("done") { type = NavType.BoolType; defaultValue = false }),
            ) { e ->
                WithVehicle {
                    NewEntryScreen(viewModel, it, e.text("kind") == "service", e.text("id"), e.arguments?.getBoolean("done") == true, back)
                }
            }
            composable("reminders") { WithVehicle { RemindersScreen(viewModel, it, back, go) } }
            composable("details") { WithVehicle { DetailsScreen(viewModel, it, back, go) } }
            composable("insights") { WithVehicle { InsightsScreen(viewModel, it, back) } }
            composable("garage") { GarageScreen(viewModel, garage.orEmpty(), selected?.vehicle?.id, back, go) }
            composable("profile") { ProfileScreen(viewModel, garage.orEmpty(), back, go) }
            composable("vehicle?id={id}", listOf(optional("id"))) { e ->
                val id = e.text("id")
                if (id == null) {
                    VehicleFormScreen(viewModel, null, back)
                } else {
                    garage?.firstOrNull { it.vehicle.id == id }?.let { VehicleFormScreen(viewModel, it, back) }
                }
            }
            composable("add_document?type={type}", listOf(optional("type"))) { e ->
                WithVehicle { AddDocumentScreen(viewModel, it.vehicle.id, e.text("type"), back) }
            }
            composable("document/{id}") { e ->
                WithVehicle { data ->
                    VaultGate(viewModel, isTab = false) { DocumentScreen(viewModel, data.vehicle.id, e.text("id").orEmpty(), back, go) }
                }
            }
            composable("viewer") {
                val file = remember { viewModel.openAttachment }
                if (file != null) ViewerScreen(file, back) else LaunchedEffect(Unit) { back() }
            }
        }
        if (TABS.any { it.third == route }) {
            BottomBar(route, onTab = nav::openTab, onAdd = { if (selected != null) go("new/${if (route == "service") "service" else "fuel"}") else go("vehicle") })
        }
    }
}

private fun optional(name: String) = navArgument(name) { type = NavType.StringType; nullable = true }

private fun NavBackStackEntry.text(name: String): String? = arguments?.getString(name)

private fun NavHostController.openTab(route: String) = navigate(route) {
    popUpTo("home") { saveState = true }
    launchSingleTop = true
    restoreState = true
}

@Composable
private fun SystemBars(lightStatusIcons: Boolean, lightNavigationIcons: Boolean) {
    val activity = LocalContext.current as FragmentActivity
    SideEffect {
        WindowCompat.getInsetsController(activity.window, activity.window.decorView).apply {
            isAppearanceLightStatusBars = !lightStatusIcons
            isAppearanceLightNavigationBars = !lightNavigationIcons
        }
    }
}

@Composable
private fun BottomBar(route: String?, onTab: (String) -> Unit, onAdd: () -> Unit) = Column(Modifier.background(colors.card).navigationBarsPadding()) {
    Box(Modifier.fillMaxWidth().height(1.dp).background(colors.line))
    Row(Modifier.fillMaxWidth().height(70.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        TABS.forEachIndexed { i, (label, glyph, target) ->
            if (i == 2) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Box(
                        Modifier.size(54.dp).clip(CircleShape).background(Amber).clickable(role = Role.Button, onClick = onAdd)
                            .semantics { contentDescription = "New entry" },
                        contentAlignment = Alignment.Center,
                    ) { GlyphIcon(Glyph.Plus, size = 26, stroke = 2.2f, tint = Navy) }
                }
            }
            val on = route == target
            val ink = if (on) colors.ink else colors.muted
            Box(
                Modifier.weight(1f).height(70.dp)
                    .clickable(remember { MutableInteractionSource() }, indication = null, role = Role.Tab) { if (!on) onTab(target) }
                    .semantics { selected = on },
            ) {
                if (on) Box(Modifier.align(Alignment.TopCenter).size(20.dp, 3.dp).clip(CircleShape).background(Amber))
                Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    GlyphIcon(glyph, stroke = if (on) 2f else 1.7f, tint = ink)
                    Label(label, size = 13f, weight = if (on) 600 else 500, color = ink)
                }
            }
        }
    }
}
