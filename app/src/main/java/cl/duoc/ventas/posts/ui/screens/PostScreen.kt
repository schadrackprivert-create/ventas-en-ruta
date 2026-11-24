package cl.duoc.ventas.posts.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import cl.duoc.ventas.posts.data.model.*
import cl.duoc.ventas.posts.viewmodel.PostViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PostScreen(onBack: () -> Unit, vm: PostViewModel = viewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    var editId by rememberSaveable { mutableStateOf<Int?>(null) } // 0 = crear
    var partial by rememberSaveable { mutableStateOf(false) }
    var deleteId by rememberSaveable { mutableStateOf<Int?>(null) }
    Scaffold(topBar = { TopAppBar(title = { Text("Publicaciones API") }, navigationIcon = {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver a ventas") }
    }, actions = { IconButton(onClick = vm::refresh, enabled = !state.busy) { Icon(Icons.Default.Refresh, "Actualizar publicaciones") } }) }) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item { Text("JSONPlaceholder · datos públicos de prueba. Crear, editar y eliminar son simulaciones: al actualizar se recuperan los datos originales.", style = MaterialTheme.typography.bodySmall) }
                item { Button(onClick = { partial = false; editId = 0 }, enabled = !state.busy) { Text("Crear publicación") } }
                if (state.error.isNotBlank()) item {
                    Text(state.error, color = MaterialTheme.colorScheme.error)
                    TextButton(onClick = vm::refresh, enabled = !state.busy) { Text("Reintentar consulta") }
                }
                if (state.message.isNotBlank()) item { Text(state.message, color = MaterialTheme.colorScheme.primary) }
                state.created?.let { created -> item { Card {
                    Column(Modifier.padding(16.dp)) {
                        Text("Última creación simulada · #${created.id}", style = MaterialTheme.typography.titleMedium)
                        Text(created.title); Text(created.body)
                        Text("Solo respuesta de POST; no está disponible para editar en el servidor.", style = MaterialTheme.typography.bodySmall)
                    }
                } } }
                if (state.loaded && state.posts.isEmpty()) item { Text("No hay publicaciones en la lista. Puedes actualizar para consultar la API.") }
                items(state.posts, key = { it.id }) { post -> Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("#${post.id} · Usuario ${post.userId}", style = MaterialTheme.typography.labelMedium)
                        Text(post.title, style = MaterialTheme.typography.titleMedium)
                        Text(post.body)
                        Row {
                            TextButton(onClick = { vm.detail(post.id) }, enabled = !state.busy) { Text("Detalle") }
                            TextButton(onClick = { partial = false; editId = post.id }, enabled = !state.busy) { Text("Editar") }
                        }
                        Row {
                            TextButton(onClick = { partial = true; editId = post.id }, enabled = !state.busy) { Text("Solo título") }
                            TextButton(onClick = { deleteId = post.id }, enabled = !state.busy) { Text("Eliminar") }
                        }
                    }
                } }
            }
        }
    }
    editId?.let { id ->
        val post = state.posts.find { it.id == id }
        PostForm(post, partial, state.busy, state.error, close = { editId = null }) { input ->
            if (id == 0) vm.create(input) { editId = null }
            else vm.update(id, input, partial) { editId = null }
        }
    }
    deleteId?.let { id -> AlertDialog(onDismissRequest = { if (!state.busy) deleteId = null },
        title = { Text("Eliminar publicación #$id") }, text = { Column { Text("La API simulará la eliminación. Volverá a aparecer al actualizar."); if (state.error.isNotBlank()) Text(state.error, color = MaterialTheme.colorScheme.error) } },
        confirmButton = { TextButton(onClick = { vm.delete(id) { deleteId = null } }, enabled = !state.busy) { Text("Confirmar eliminación") } },
        dismissButton = { TextButton(onClick = { deleteId = null }, enabled = !state.busy) { Text("Cancelar") } }) }
    state.detail?.let { post -> AlertDialog(onDismissRequest = vm::closeDetail, title = { Text("Detalle #${post.id}") },
        text = { Column(Modifier.verticalScroll(rememberScrollState())) { Text("Datos originales del servidor · Usuario ${post.userId}"); Text(post.title, style = MaterialTheme.typography.titleMedium); Text(post.body) } },
        confirmButton = { TextButton(onClick = vm::closeDetail) { Text("Cerrar") } }) }
}

@Composable
private fun PostForm(post: Post?, partial: Boolean, busy: Boolean, error: String, close: () -> Unit, save: (PostInput) -> Unit) {
    var user by rememberSaveable(post?.id) { mutableStateOf((post?.userId ?: 1).toString()) }
    var title by rememberSaveable(post?.id) { mutableStateOf(post?.title.orEmpty()) }
    var body by rememberSaveable(post?.id) { mutableStateOf(post?.body.orEmpty()) }
    var attempted by rememberSaveable { mutableStateOf(false) }
    val titleError = title.isBlank() || title.trim().length > 200
    val userError = user.toIntOrNull() !in 1..10
    val bodyError = body.isBlank() || body.trim().length > 5000
    AlertDialog(onDismissRequest = { if (!busy) close() }, title = { Text(if (post == null) "Crear publicación" else if (partial) "Cambiar título (PATCH)" else "Editar publicación (PUT)") },
        text = { Column(Modifier.verticalScroll(rememberScrollState()).imePadding(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Usa contenido ficticio. La operación se envía a una API pública de prueba.", style = MaterialTheme.typography.bodySmall)
            if (!partial) OutlinedTextField(user, { user = it }, label = { Text("Usuario (1–10)") }, enabled = !busy, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), isError = attempted && userError,
                supportingText = { if (attempted && userError) Text("Ingresa un número entre 1 y 10") })
            OutlinedTextField(title, { title = it }, label = { Text("Título") }, enabled = !busy, isError = attempted && titleError,
                supportingText = { if (attempted && titleError) Text("Entre 1 y 200 caracteres") })
            if (!partial) OutlinedTextField(body, { body = it }, label = { Text("Contenido") }, enabled = !busy, minLines = 3, maxLines = 6,
                isError = attempted && bodyError, supportingText = { if (attempted && bodyError) Text("Entre 1 y 5000 caracteres") })
            if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
            if (busy) CircularProgressIndicator(Modifier.size(24.dp))
        } }, confirmButton = { Button(enabled = !busy, onClick = {
            attempted = true
            if (!titleError && (partial || (!bodyError && !userError))) save(PostInput(user.toIntOrNull() ?: 1, title, body))
        }) { Text("Enviar") } }, dismissButton = { TextButton(onClick = close, enabled = !busy) { Text("Cancelar") } })
}
