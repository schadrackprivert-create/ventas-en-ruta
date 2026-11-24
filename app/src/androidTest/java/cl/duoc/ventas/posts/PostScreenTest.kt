package cl.duoc.ventas.posts

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.ViewModelStore
import androidx.test.platform.app.InstrumentationRegistry
import cl.duoc.ventas.posts.data.model.*
import cl.duoc.ventas.posts.data.remote.ApiService
import cl.duoc.ventas.posts.repository.PostRepository
import cl.duoc.ventas.posts.ui.screens.PostScreen
import cl.duoc.ventas.posts.viewmodel.PostViewModel
import org.junit.*
import org.junit.Assert.*
import retrofit2.Response
import java.io.File
import java.io.IOException
import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap

class PostScreenTest {
    @get:Rule val compose = createComposeRule()
    private val api = ScreenApi()
    private val store = ViewModelStore()
    private lateinit var vm: PostViewModel
    private fun show() {
        compose.runOnUiThread { vm = PostViewModel(PostRepository(api)); store.put("posts", vm) }
        compose.setContent { MaterialTheme { PostScreen(onBack = {}, vm = vm) } }
        compose.waitUntil(5000) { !vm.state.value.busy }
    }
    @After fun clear() { compose.runOnUiThread { store.clear() } }
    private fun capture(name: String) {
        compose.waitForIdle()
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val folder = File(instrumentation.targetContext.getExternalFilesDir(null), "guia15").apply { mkdirs() }
        val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        File(folder, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
    @Test fun muestraTitulosYPermiteDesplazarse() {
        show()
        compose.onNodeWithText("Título 1").assertIsDisplayed()
        capture("listado-test")
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Título 2"))
        compose.onNodeWithText("Título 2").assertIsDisplayed()
    }
    @Test fun formularioVacioNoEnviaSolicitud() {
        show()
        compose.onNodeWithText("Crear publicación").performClick()
        compose.onNodeWithText("Enviar").performClick()
        compose.onNodeWithText("Entre 1 y 200 caracteres").assertExists()
        compose.onNodeWithText("Entre 1 y 5000 caracteres").assertExists()
        assertEquals(0, api.creates)
        compose.onNodeWithText("Cancelar").performClick()
    }
    @Test fun cancelarEliminacionNoBorraYConfirmarlaSi() {
        show()
        compose.onAllNodesWithText("Eliminar")[0].performScrollTo().performClick()
        compose.onNodeWithText("Cancelar").performClick()
        assertEquals(0, api.deletes)
        compose.onAllNodesWithText("Eliminar")[0].performScrollTo().performClick()
        compose.onNodeWithText("Confirmar eliminación").performClick()
        compose.waitUntil(5000) { vm.state.value.posts.none { it.id == 1 } }
        assertEquals(1, api.deletes)
        compose.onNodeWithText("Título 1").assertDoesNotExist()
    }
    @Test fun errorDeRedMuestraReintentoYSeRecupera() {
        api.fail = true
        show()
        compose.onNodeWithText("Reintentar consulta").assertIsDisplayed()
        capture("error-test")
        api.fail = false
        compose.onNodeWithText("Reintentar consulta").performClick()
        compose.waitUntil(5000) { vm.state.value.posts.size == 2 }
        compose.onNodeWithText("Título 1").assertIsDisplayed()
        compose.onNodeWithText("Reintentar consulta").assertDoesNotExist()
    }
    private class ScreenApi : ApiService {
        @Volatile var fail = false
        @Volatile var creates = 0
        @Volatile var deletes = 0
        val posts = listOf(Post(1, 1, "Título 1", "Contenido 1"), Post(2, 2, "Título 2", "Contenido 2"))
        override suspend fun getPosts(): List<Post> { if (fail) throw IOException("Sin red"); return posts }
        override suspend fun getPost(id: Int) = posts.first { it.id == id }
        override suspend fun createPost(input: PostInput): Post { creates++; return Post(input.userId, 101, input.title, input.body) }
        override suspend fun updatePost(id: Int, input: PostInput) = Post(input.userId, id, input.title, input.body)
        override suspend fun patchPost(id: Int, fields: Map<String, String>) = getPost(id).copy(title = fields.getValue("title"))
        override suspend fun deletePost(id: Int): Response<Unit> { deletes++; return Response.success(Unit) }
    }
}
