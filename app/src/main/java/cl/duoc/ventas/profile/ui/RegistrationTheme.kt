package cl.duoc.ventas.profile.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

@Composable
fun RegistrationTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = darkColorScheme(
        primary = Color(0xFF829EFF), onPrimary = Color.White,
        background = Color(0xFF171925), surface = Color(0xFF222536),
        surfaceVariant = Color(0xFF303449), onSurface = Color(0xFFF1F2FC),
        onSurfaceVariant = Color(0xFFBFC3D9), outline = Color(0xFF646B89)
    )) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background, content = content)
    }
}
