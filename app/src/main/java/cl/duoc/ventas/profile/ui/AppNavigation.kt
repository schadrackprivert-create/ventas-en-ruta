package cl.duoc.ventas.profile.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.*
import cl.duoc.ventas.SalesApp
import cl.duoc.ventas.posts.ui.screens.PostScreen
import cl.duoc.ventas.auth.AuthScreen

@Composable
fun AppNavigation(factory: UsuarioViewModelFactory) {
    val navController = rememberNavController()
    var salesRoute by rememberSaveable { mutableStateOf("ventas") }
    // Compartido por registro, resumen y listado; su propietario es la Activity.
    val vm: UsuarioViewModel = viewModel(factory = factory)
    NavHost(navController, startDestination = "cuenta") {
        composable("cuenta") { RegistrationTheme { AuthScreen(
            onDemo = { salesRoute = "ventas"; navController.navigate("ventas") { launchSingleTop = true } },
            onProfiles = { navController.navigate("registro") { launchSingleTop = true } },
            onPosts = { navController.navigate("posts") { launchSingleTop = true } },
            onEnterSales = { salesRoute = "ventasFirebase"; navController.navigate("ventasFirebase") { launchSingleTop = true } }
        ) } }
        composable("ventas") { SalesApp(onPerfil = { navController.navigate("registro") }, onPosts = { navController.navigate("posts") }, onCuenta = { navController.navigate("cuenta") { launchSingleTop = true } }) }
        composable("ventasFirebase") { SalesApp(firebaseMode = true, onPerfil = { navController.navigate("registro") }, onPosts = { navController.navigate("posts") }, onCuenta = { navController.popBackStack("cuenta", false) }) }
        composable("posts") { PostScreen(onBack = { navController.popBackStack() }) }
        composable("registro") { RegistrationTheme { ProfileShell(vm, "registro", { navController.navigate(salesRoute) { launchSingleTop = true } }, { route -> navController.navigate(route) { launchSingleTop = true } }) {
            RegistroIntegralScreen(vm) { navController.navigate("resumen") { launchSingleTop = true } }
        } } }
        composable("resumen") { ProfileShell(vm, "resumen", { navController.navigate(salesRoute) { launchSingleTop = true } }, { route -> navController.navigate(route) { launchSingleTop = true } }) {
            ResumenScreen(vm) { navController.navigate("listado") { launchSingleTop = true } }
        } }
        composable("listado") { ProfileShell(vm, "listado", { navController.navigate(salesRoute) { launchSingleTop = true } }, { route -> navController.navigate(route) { launchSingleTop = true } }) {
            ListadoOfflineScreen(vm) { navController.navigate("resumen") { launchSingleTop = true } }
        } }
    }
}

@Composable
private fun ProfileShell(vm: UsuarioViewModel, current: String, onVentas: () -> Unit, navigate: (String) -> Unit, content: @Composable () -> Unit) {
    LaunchedEffect(vm) { vm.cargarInicial() }
    val error by vm.error.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            TextButton(onClick = onVentas) { Text("Ventas") }
            TextButton(onClick = { navigate("registro") }, enabled = current != "registro") { Text("Registro") }
            TextButton(onClick = { navigate("listado") }, enabled = current != "listado") { Text("Listado") }
        }
        if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(12.dp))
        Box(Modifier.weight(1f)) { content() }
    }
}

