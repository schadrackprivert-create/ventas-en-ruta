package cl.duoc.ventas.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import cl.duoc.ventas.R
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

private tailrec fun Context.activity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.activity()
    else -> null
}

@Composable
fun AuthScreen(onDemo: () -> Unit, onProfiles: () -> Unit, onPosts: () -> Unit, onEnterSales: () -> Unit = {}, vm: AuthViewModel = viewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    if (state.uid != null && state.verified) {
        LaunchedEffect(state.uid, state.checked, state.busy) {
            if (state.checked && !state.busy) onEnterSales()
        }
        Column(Modifier.fillMaxSize().statusBarsPadding().padding(24.dp), verticalArrangement=Arrangement.spacedBy(16.dp)) {
            Text("Ventas en Ruta",style=MaterialTheme.typography.headlineMedium)
            if(state.busy || state.checked) { LinearProgressIndicator(Modifier.fillMaxWidth()); Text("Comprobando tu sesión…") }
            else {
                Text(state.error.ifBlank { "Comprueba tu conexión para continuar." })
                Button(onClick=vm::checkVerification) { Text("Reintentar") }
                TextButton(onClick=vm::logout) { Text("Cambiar de cuenta") }
            }
        }
        return
    }
    val activity = LocalContext.current.activity()
    var login by rememberSaveable { mutableStateOf(false) }
    var email by rememberSaveable { mutableStateOf("") }
    // No guardar contraseñas en SavedStateHandle, preferencias ni estado serializable.
    var password by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    var googleConsent by remember { mutableStateOf(false) }
    var visible by remember { mutableStateOf(false) }
    var accepted by rememberSaveable { mutableStateOf(false) }
    var policies by rememberSaveable { mutableStateOf(false) }
    var localError by remember { mutableStateOf("") }
    val errorLocation = remember { BringIntoViewRequester() }
    LaunchedEffect(state.error, localError) {
        if (state.error.isNotBlank() || localError.isNotBlank()) errorLocation.bringIntoView()
    }
    LaunchedEffect(state.uid) { if (state.uid != null) { password = ""; confirmation = "" } }
    val canSend = state.configured && !state.busy
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()
        .verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("VENTAS EN RUTA", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
        Text(if (state.uid != null) "Verifica tu correo" else if (login) "Bienvenido de nuevo" else "Crea tu cuenta", style = MaterialTheme.typography.headlineLarge)
        Text(if (state.uid != null) state.email else "Regístrate para comenzar", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Card(Modifier.widthIn(max = 480.dp).fillMaxWidth(), shape = RoundedCornerShape(24.dp)) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (!state.configured) Text("Registro no disponible todavía. Falta conectar Firebase para activar el correo, Google y Apple.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (state.uid == null) {
                    OutlinedTextField(email, { email = it }, label = { Text("Correo electrónico") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), enabled = !state.busy,
                        shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(password, { password = it }, label = { Text("Contraseña") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), enabled = !state.busy,
                        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                        leadingIcon = { Icon(Icons.Default.Lock, null) }, trailingIcon = {
                            IconButton(onClick = { visible = !visible }) { Icon(if (visible) Icons.Default.VisibilityOff else Icons.Default.Visibility, if (visible) "Ocultar contraseña" else "Mostrar contraseña") }
                        }, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth())
                    if (!login) OutlinedTextField(confirmation, { confirmation = it }, label = { Text("Confirmar contraseña") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), enabled = !state.busy,
                        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                        shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth())
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(accepted, onCheckedChange = { accepted = it }, enabled = !state.busy)
                        Text("Acepto las políticas de seguridad y tratamiento de datos", style = MaterialTheme.typography.bodySmall)
                    }
                    TextButton(onClick = { policies = true }) { Text("Leer políticas") }
                    Button(onClick = {
                        localError = if (login) "" else AuthValidation.registration(email, password, confirmation, accepted).orEmpty()
                        if (localError.isEmpty()) { if (login) vm.login(email, password) else vm.register(email, password, confirmation, accepted) }
                    }, enabled = canSend, shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF164DFF), contentColor = Color.White),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                        Text(if (login) "Iniciar sesión" else "Crear cuenta y enviar verificación")
                    }
                    Text("Los permisos comerciales se asignan por un administrador.", style = MaterialTheme.typography.bodySmall)
                    if (login) TextButton(onClick = { vm.reset(email) }, enabled = canSend) { Text("Olvidé mi contraseña") }
                    TextButton(onClick = { login = !login; localError = ""; password = ""; confirmation = "" }, enabled = !state.busy) {
                        Text(if (login) "Crear una cuenta nueva" else "Ya tengo cuenta · Iniciar sesión")
                    }
                    HorizontalDivider()
                    Text("O continuar con", modifier = Modifier.align(Alignment.CenterHorizontally), style = MaterialTheme.typography.bodySmall)
                    Text("Google permite crear una cuenta o iniciar sesión sin completar las contraseñas de este formulario.", style = MaterialTheme.typography.bodySmall)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        OutlinedButton(onClick = {
                            localError = ""
                            when {
                                !state.configured || !state.googleConfigured -> localError = "Esta instalación no tiene la configuración de Google. Usa la APK oficial o configura Firebase antes de compilar."
                                activity == null -> localError = "No se pudo abrir Google. Cierra y vuelve a abrir la app."
                                !login && !accepted -> googleConsent = true
                                else -> vm.google(activity, true)
                            }
                        },
                            enabled = !state.busy,
                            colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White),
                            shape = RoundedCornerShape(16.dp), modifier = Modifier.weight(1f).height(56.dp)) {
                            Icon(painterResource(R.drawable.ic_google), "Continuar con Google", tint = Color.Unspecified, modifier = Modifier.size(24.dp))
                        }
                        OutlinedButton(onClick = { activity?.let { vm.apple(it, accepted) } }, enabled = canSend && activity != null,
                            colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White, contentColor = Color.Black),
                            shape = RoundedCornerShape(16.dp), modifier = Modifier.weight(1f).height(56.dp)) {
                            Icon(painterResource(R.drawable.ic_apple), "Continuar con Apple", modifier = Modifier.size(24.dp))
                        }
                    }
                } else {
                    Text(state.name.ifBlank { "Cuenta registrada" }, style = MaterialTheme.typography.titleLarge)
                    if (state.verified && state.checked) {
                        Icon(Icons.Default.CheckCircle, "Correo verificado", tint = Color(0xFF60D8AD))
                        Text("Correo verificado", style = MaterialTheme.typography.titleMedium)
                        Text("Tu identidad está verificada. El servidor comprobará tus permisos comerciales.")
                    } else {
                        Text("Verifica tu correo", style = MaterialTheme.typography.titleLarge)
                        Text("Abre el enlace recibido en tu correo y vuelve aquí para comprobarlo. No se habilita la cuenta como verificada hasta confirmarlo con el servidor.")
                        Button(onClick = vm::checkVerification, enabled = canSend) { Text("Ya verifiqué · Comprobar") }
                        TextButton(onClick = vm::resend, enabled = canSend) { Text("Reenviar verificación") }
                    }
                    TextButton(onClick = vm::logout, enabled = !state.busy) { Text("Cerrar sesión") }
                }
                if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                Column(Modifier.bringIntoViewRequester(errorLocation)) {
                    if (localError.isNotBlank()) Text(localError, color = MaterialTheme.colorScheme.error)
                    if (state.error.isNotBlank()) Text(state.error, color = MaterialTheme.colorScheme.error)
                }
                if (state.message.isNotBlank()) Text(state.message, color = MaterialTheme.colorScheme.primary)
            }
        }
        if (cl.duoc.ventas.BuildConfig.DEBUG) TextButton(onClick = onDemo, enabled = !state.busy) { Text("Abrir demostración de ventas") }
    }
    if (googleConsent) AlertDialog(onDismissRequest = { googleConsent = false }, title = { Text("Continuar con Google") },
        text = { Column { Text("Para crear tu cuenta necesitas aceptar las políticas de seguridad y tratamiento de datos.")
            TextButton(onClick = { policies = true }) { Text("Leer políticas") } } },
        confirmButton = { TextButton(onClick = { googleConsent = false; accepted = true; activity?.let { vm.google(it, true) } }) { Text("Aceptar y continuar") } },
        dismissButton = { TextButton(onClick = { googleConsent = false }) { Text("Cancelar") } })
    if (policies) AlertDialog(onDismissRequest = { policies = false }, title = { Text("Seguridad y tratamiento de datos") },
        text = { Column(Modifier.verticalScroll(rememberScrollState())) {
            Text("Al registrarte, Firebase Authentication procesa tu nombre, correo y credenciales para autenticarte, verificar el correo y recuperar tu cuenta. Las contraseñas no se guardan en la base local ni se escriben en registros de la app. Google y Apple gestionan la autenticación en sus propios servicios si eliges esas opciones. No se vinculan automáticamente cuentas de distintos proveedores.")
            Spacer(Modifier.height(12.dp))
            Text("El servidor comprueba tu identidad y los permisos de tu empresa. Los administradores pueden consultar y resolver tu solicitud de acceso. La foto de perfil es opcional. Para solicitar cambios o eliminación de tus datos, contacta al administrador de tu empresa. No se recopila ubicación en segundo plano.")
        } }, confirmButton = { TextButton(onClick = { policies = false }) { Text("Cerrar") } })
}
