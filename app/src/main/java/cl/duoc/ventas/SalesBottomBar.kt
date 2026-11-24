package cl.duoc.ventas

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.ListAlt
import androidx.compose.material3.*
import androidx.compose.runtime.Composable

@Composable
fun SalesBottomBar(page: String, unread: Int, navigate: (String) -> Unit) {
    val tabs = listOf("Inicio", "Cámara", "Eventos", "Alertas", "Perfil")
    NavigationBar {
        tabs.forEach { tab -> NavigationBarItem(
            selected = page == tab || tab == "Inicio" && page !in tabs,
            onClick = { navigate(tab) },
            icon = {
                BadgedBox(badge = { if (tab == "Alertas" && unread > 0) Badge { Text(if (unread > 99) "99+" else unread.toString()) } }) {
                    Icon(when(tab) { "Inicio" -> Icons.Default.Home; "Cámara" -> Icons.Default.PhotoCamera; "Eventos" -> Icons.AutoMirrored.Filled.ListAlt; "Alertas" -> Icons.Default.Notifications; else -> Icons.Default.Person }, null)
                }
            }, label = { Text(tab, maxLines = 1) }
        ) }
    }
}
