package cl.duoc.ventas.profile.ui.components

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage

@Composable
fun ImagenInteligente(uri: Uri?, modifier: Modifier = Modifier) {
    val shape = modifier.size(120.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant)
    if (uri == null) Icon(Icons.Default.Person, "Sin foto de perfil", shape)
    else AsyncImage(model = uri, contentDescription = "Foto de perfil de prueba", modifier = shape, contentScale = ContentScale.Crop)
}
