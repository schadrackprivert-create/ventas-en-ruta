package cl.duoc.ventas.profile.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cl.duoc.ventas.profile.data.UsuarioEntity

@Composable
fun ListadoOfflineScreen(vm: UsuarioViewModel, onVer: () -> Unit) {
    val usuarios by vm.usuarios.collectAsStateWithLifecycle()
    val busqueda by vm.busqueda.collectAsStateWithLifecycle()
    val ocupado by vm.ocupado.collectAsStateWithLifecycle()
    var eliminar by remember { mutableStateOf<UsuarioEntity?>(null) }
    Column(Modifier.fillMaxSize().padding(20.dp)) {
        Text("Listado offline", style = MaterialTheme.typography.headlineMedium)
        Text("Perfiles locales · ${usuarios.size} resultados")
        OutlinedTextField(busqueda, vm::buscar, label = { Text("Buscar por correo") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(vertical = 12.dp)) {
            if (usuarios.isEmpty()) item { Text("No hay perfiles que mostrar. Registra uno o cambia la búsqueda.") }
            items(usuarios, key = { it.id }) { u ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(u.nombre, style = MaterialTheme.typography.titleMedium)
                        Text(u.correo)
                        Text(if (u.modoEspecial) "Premium" else "Básico")
                        Row {
                            TextButton(onClick = { vm.verRegistro(u); onVer() }) { Text("Ver perfil") }
                            TextButton(onClick = { eliminar = u }, enabled = !ocupado) { Text("Eliminar") }
                        }
                    }
                }
            }
        }
    }
    eliminar?.let { u -> AlertDialog(onDismissRequest = { eliminar = null }, title = { Text("Eliminar perfil local") },
        text = { Text("Se eliminará el registro de ${u.nombre} de este dispositivo.") },
        confirmButton = { TextButton(onClick = { vm.eliminar(u); eliminar = null }) { Text("Eliminar") } },
        dismissButton = { TextButton(onClick = { eliminar = null }) { Text("Cancelar") } }) }
}
