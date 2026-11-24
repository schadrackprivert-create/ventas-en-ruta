package cl.duoc.ventas

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun FirebaseAccessScreen(state: UiState, retry: () -> Unit, account: () -> Unit) {
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(if(state.busy) "Comprobando acceso" else state.accessState.title, style = MaterialTheme.typography.headlineMedium)
        if (state.busy) { LinearProgressIndicator(Modifier.fillMaxWidth()); Text("Verificando tu cuenta y permisos…") }
        else {
            Text(state.message.ifBlank { "Inicia sesión con tu cuenta para continuar." })
            Button(onClick = retry) { Text("Volver a comprobar acceso") }
            OutlinedButton(onClick = account) { Text("Cerrar sesión y cambiar de cuenta") }
        }
    }
}
