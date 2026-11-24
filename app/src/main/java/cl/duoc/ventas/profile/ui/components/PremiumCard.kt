package cl.duoc.ventas.profile.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun PremiumCard(modoEspecial: Boolean) {
    AnimatedVisibility(visible = modoEspecial) {
        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
            Text("¡Beneficios Premium activados!", Modifier.padding(16.dp))
        }
    }
}
