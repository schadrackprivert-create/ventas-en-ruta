package cl.duoc.ventas.profile.ui

import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cl.duoc.ventas.profile.ui.components.ImagenInteligente
import java.text.DateFormat

@Composable
fun ResumenScreen(vm: UsuarioViewModel, onListado: () -> Unit) {
    val usuario by vm.registro.collectAsStateWithLifecycle()
    val cargando by vm.cargando.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Resumen del perfil", style = MaterialTheme.typography.headlineMedium)
        if (cargando) CircularProgressIndicator()
        else usuario?.let { u ->
            ImagenInteligente(u.fotoPath?.let(Uri::parse), Modifier.align(Alignment.CenterHorizontally))
            Text(u.nombre, style = MaterialTheme.typography.headlineSmall)
            Text("Correo: ${u.correo}")
            Text("Dirección: ${u.direccion}")
            Text("Modo al registrar: ${if (u.modoEspecial) "Premium" else "Básico"}")
            Text("Registro #${u.id} · ${DateFormat.getDateTimeInstance().format(u.fechaRegistro)}")
            Text("Guardado en este dispositivo. Disponible sin conexión.")
        } ?: Text("Selecciona un registro del listado o crea uno nuevo.")
        Button(onClick = onListado) { Text("Ver listado offline") }
    }
}
