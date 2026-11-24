package cl.duoc.ventas.profile.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cl.duoc.ventas.profile.ui.components.*

@Composable
fun RegistroIntegralScreen(vm: UsuarioViewModel, onSaved: () -> Unit) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val errores by vm.errores.collectAsStateWithLifecycle()
    val cargando by vm.cargando.collectAsStateWithLifecycle()
    val ocupado by vm.ocupado.collectAsStateWithLifecycle()
    val exito by vm.mensajeExito.collectAsStateWithLifecycle()
    var capturaPendiente by rememberSaveable { mutableStateOf<String?>(null) }
    var modoPremium by rememberSaveable { mutableStateOf(state.modoEspecial) }
    var politica by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(state.modoEspecial) { modoPremium = state.modoEspecial }
    val textoDerivado by remember { derivedStateOf { if (modoPremium) "Modo Premium activado" else "Activar modo Premium" } }
    val color by animateColorAsState(if (modoPremium) Color(0xFF2E7D32) else Color.Gray, label = "modoPremium")
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        capturaPendiente?.let { raw ->
            if (success) vm.actualizarFoto(Uri.parse(raw), captura = true) else vm.descartarCaptura(Uri.parse(raw))
        }
        capturaPendiente = null
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri -> vm.actualizarFoto(uri) }
    if (cargando) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) { CircularProgressIndicator(); Text("Cargando perfil local…") }
        }
        return
    }
    Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Registro integral", style = MaterialTheme.typography.headlineLarge)
        Text("Ventas en Ruta", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleMedium)
        Text("Perfil local de demostración. Usa datos y fotos ficticios. Funciona sin la API; no crea una cuenta comercial.", style = MaterialTheme.typography.bodySmall)
        ImagenInteligente(state.fotoUri, Modifier.align(Alignment.CenterHorizontally))
        errores.fotoUri?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(enabled = !ocupado && capturaPendiente == null, onClick = {
                try {
                    val uri = vm.crearCaptura()
                    capturaPendiente = uri.toString()
                    camera.launch(uri)
                } catch (_: Exception) {
                    capturaPendiente?.let { vm.descartarCaptura(Uri.parse(it)) }
                    capturaPendiente = null
                    vm.mostrarError("No se pudo abrir la cámara. Puedes usar Galería.")
                }
            }) { Text("Cámara") }
            OutlinedButton(enabled = !ocupado, onClick = {
                try { gallery.launch("image/*") } catch (_: Exception) { vm.mostrarError("No hay selector de imágenes disponible") }
            }) { Text("Galería") }
        }
        Campo("Nombre", state.nombre, errores.nombre, vm::onNombreChange, !ocupado)
        Campo("Correo", state.correo, errores.correo, vm::onCorreoChange, !ocupado, KeyboardType.Email)
        Campo("Clave de práctica", state.clave, errores.clave, vm::onClaveChange, !ocupado, KeyboardType.Password, true)
        Text("La clave solo se valida; no se guarda ni cambia tu acceso a ventas.", style = MaterialTheme.typography.bodySmall)
        Campo("Dirección ficticia", state.direccion, errores.direccion, vm::onDireccionChange, !ocupado)
        Row(Modifier.fillMaxWidth().toggleable(value = state.aceptaTerminos, enabled = !ocupado, role = Role.Checkbox, onValueChange = vm::onTerminosChange), verticalAlignment = Alignment.CenterVertically) {
            Checkbox(state.aceptaTerminos, onCheckedChange = null, enabled = !ocupado)
            Text("Acepto las políticas de seguridad y tratamiento de datos de esta demostración")
        }
        TextButton(onClick = { politica = true }) { Text("Leer políticas de la demostración") }
        errores.aceptaTerminos?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Button(onClick = vm::toggleModoEspecial, enabled = !ocupado, colors = ButtonDefaults.buttonColors(containerColor = color)) { Text(textoDerivado) }
        PremiumCard(state.modoEspecial)
        AnimatedVisibility(visible = exito.isNotBlank()) { Text(exito, color = MaterialTheme.colorScheme.primary) }
        if (ocupado) CircularProgressIndicator(Modifier.size(28.dp))
        Button(onClick = { vm.guardarEnRoom(onSaved) }, enabled = !ocupado,
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF164DFF), contentColor = Color.White),
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text("Crear perfil de demostración") }
        Text("El perfil se guarda en este dispositivo. No se envía un correo de verificación ni se asignan permisos comerciales.", style = MaterialTheme.typography.bodySmall)
    }
    if (politica) AlertDialog(onDismissRequest = { politica = false }, title = { Text("Datos de la demostración") },
        text = { Text("Usa datos y fotos ficticios. El nombre, correo, dirección y foto se guardan localmente para mostrar tu perfil. La clave solo se valida y no se guarda. Puedes eliminar el perfil desde Listado. Este registro no envía correos ni comparte datos con Google o Apple.") },
        confirmButton = { TextButton(onClick = { politica = false }) { Text("Cerrar") } })
}

@Composable
private fun Campo(label: String, value: String, error: String?, change: (String) -> Unit, enabled: Boolean, type: KeyboardType = KeyboardType.Text, password: Boolean = false) {
    var visible by rememberSaveable { mutableStateOf(false) }
    OutlinedTextField(value, change, label = { Text(label) }, isError = error != null,
        supportingText = error?.let { { Text(it) } }, singleLine = true, enabled = enabled,
        keyboardOptions = KeyboardOptions(keyboardType = type),
        visualTransformation = if (password && !visible) PasswordVisualTransformation() else VisualTransformation.None,
        trailingIcon = if (password) { { IconButton(onClick = { visible = !visible }) {
            Icon(if (visible) Icons.Default.VisibilityOff else Icons.Default.Visibility, if (visible) "Ocultar clave" else "Mostrar clave")
        } } } else null,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth())
}
