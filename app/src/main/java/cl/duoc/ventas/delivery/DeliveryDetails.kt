package cl.duoc.ventas.delivery

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import cl.duoc.ventas.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.io.File
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private fun eventDate(value: String): String = runCatching {
    OffsetDateTime.parse(value).atZoneSameInstant(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss"))
}.getOrDefault(value)

@Composable
fun OrderHistory(orderId: Int, state: UiState, close: () -> Unit) {
    val order = state.data.orders.find { it.id == orderId }
    val events = state.data.audit.filter { it.order_id == orderId }
    AlertDialog(onDismissRequest = close, title = { Text("Historial · Pedido #$orderId") }, text = {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Text("Estado actual: ${order?.status.orEmpty()}", style = MaterialTheme.typography.titleMedium)
                Text(if (state.offline) "Historial guardado · sin conexión" else "Eventos registrados por el servidor", style = MaterialTheme.typography.bodySmall)
            }
            if (events.isEmpty()) item { Text("No hay eventos anteriores registrados para este pedido. Los próximos cambios aparecerán aquí.") }
            itemsIndexed(events) { index, event ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("${index + 1}. ${event.event.replace("orders:", "Pedido:").replace("deliveries:", "Entrega:")}", style = MaterialTheme.typography.titleSmall)
                    Text("${event.actor} · ${eventDate(event.date)}", style = MaterialTheme.typography.bodySmall)
                    if (!event.note.isNullOrBlank()) Text(event.note)
                    HorizontalDivider()
                }
            }
        }
    }, confirmButton = { TextButton(onClick = close) { Text("Cerrar") } })
}

@Composable
fun AttachEvidence(delivery: Delivery, state: UiState, vm: AppViewModel, close: () -> Unit) {
    val context = LocalContext.current
    val photos = remember { EvidencePhotos(context.applicationContext) }
    val scope = rememberCoroutineScope()
    var path by rememberSaveable(delivery.id) { mutableStateOf<String?>(null) }
    var capture by rememberSaveable(delivery.id) { mutableStateOf<String?>(null) }
    var preparing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    val busy = state.busy || preparing
    fun importPhoto(uri: Uri, fromCamera: Boolean = false) {
        preparing = true; error = ""
        scope.launch {
            try { val next = photos.prepare(uri); photos.discard(path); path = next }
            catch (e: Exception) { if (e is CancellationException) throw e; error = e.message ?: "No se pudo preparar la foto" }
            finally { if (fromCamera) photos.discardCapture(uri); capture = null; preparing = false }
        }
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        capture?.let { raw -> if (ok) importPhoto(Uri.parse(raw), true) else { photos.discardCapture(Uri.parse(raw)); capture = null } }
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let { importPhoto(it) } }
    fun dismiss() { if (!busy) { photos.discard(path); capture?.let { photos.discardCapture(Uri.parse(it)) }; close() } }
    AlertDialog(onDismissRequest = ::dismiss, title = { Text("Foto · Entrega #${delivery.id}") }, text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Adjunta una foto de la entrega. Se guardará en la API y será visible para quienes tienen acceso a este pedido.")
            if (delivery.has_evidence) Text("Al guardar se reemplazará la foto actual; el cambio quedará en el historial.")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(enabled = !busy && capture == null, onClick = {
                    try { val uri = photos.capture(); capture = uri.toString(); camera.launch(uri) }
                    catch (_: Exception) { capture?.let { photos.discardCapture(Uri.parse(it)) }; capture = null; error = "No se pudo abrir la cámara. Prueba Galería." }
                }) { Text("Cámara") }
                OutlinedButton(enabled = !busy, onClick = {
                    try { gallery.launch(arrayOf("image/*")) } catch (_: Exception) { error = "No hay selector de imágenes disponible" }
                }) { Text("Galería") }
            }
            path?.let { AsyncImage(File(it), "Vista previa de evidencia", Modifier.fillMaxWidth().height(200.dp)) }
            Text("La imagen se reduce a un máximo de 256 KB y se elimina su información de ubicación.", style = MaterialTheme.typography.bodySmall)
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
            if (state.message.isNotBlank()) Text(state.message, color = MaterialTheme.colorScheme.error)
            if (state.offline || state.message.isNotBlank()) TextButton(onClick = { vm.refresh() }, enabled = !busy) { Text("Actualizar entrega y conexión") }
            if (delivery.status != "En ruta") Text("La entrega ya no está En ruta. No se puede cambiar su foto.", color = MaterialTheme.colorScheme.error)
        }
    }, confirmButton = { Button(enabled = !busy && !state.offline && delivery.status == "En ruta" && path?.let { File(it).isFile } == true, onClick = {
        vm.attachEvidence(delivery, path!!) { photos.discard(path); close() }
    }) { Text("Guardar foto") } }, dismissButton = { TextButton(onClick = ::dismiss, enabled = !busy) { Text("Volver") } })
}
