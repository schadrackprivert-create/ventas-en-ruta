package cl.duoc.ventas.posts.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cl.duoc.ventas.posts.data.model.*
import cl.duoc.ventas.posts.repository.PostRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.io.IOException

data class PostState(
    val posts: List<Post> = emptyList(), val busy: Boolean = false,
    val error: String = "", val message: String = "", val loaded: Boolean = false,
    val detail: Post? = null, val created: Post? = null
)

class PostViewModel(private val repository: PostRepository = PostRepository()) : ViewModel() {
    private val mutable = MutableStateFlow(PostState())
    val state = mutable.asStateFlow()
    init { refresh() }
    private fun work(block: suspend () -> Unit) {
        if (mutable.value.busy) return
        mutable.update { it.copy(busy = true, error = "", message = "") }
        viewModelScope.launch {
            try { block() }
            catch (e: Exception) {
                if (e is CancellationException) throw e
                val message = when (e) {
                    is HttpException -> "La API respondió HTTP ${e.code()}. Intenta nuevamente."
                    is IOException -> "No se pudo conectar. Revisa Internet y reintenta; no se confirmó ningún cambio."
                    is IllegalArgumentException -> e.message ?: "Revisa los datos ingresados"
                    else -> "La respuesta no pudo procesarse. Intenta nuevamente."
                }
                mutable.update { it.copy(error = message) }
            } finally { mutable.update { it.copy(busy = false) } }
        }
    }
    fun refresh() = work {
        val posts = repository.getPosts()
        mutable.update { it.copy(posts = posts, loaded = true, created = null, detail = null,
            message = "GET completado: ${posts.size} publicaciones originales. Las simulaciones anteriores se reiniciaron.") }
    }
    fun detail(id: Int) = work {
        val post = repository.getPost(id)
        mutable.update { it.copy(detail = post, message = "Detalle consultado en la API (GET).") }
    }
    fun closeDetail() { mutable.update { it.copy(detail = null) } }
    fun create(input: PostInput, done: () -> Unit = {}) = work {
        val post = repository.create(input)
        // POST devuelve id 101 repetidamente. Se muestra aparte, sin duplicar claves ni
        // permitir PUT sobre una publicación que no existe realmente en el servidor.
        mutable.update { it.copy(created = post, message = "POST aceptado. Creación simulada; no persistida en el servidor.") }
        done()
    }
    fun update(id: Int, input: PostInput, partial: Boolean, done: () -> Unit = {}) = work {
        val post = if (partial) repository.patchTitle(id, input.title) else repository.update(id, input)
        mutable.update { it.copy(posts = it.posts.map { old -> if (old.id == id) post else old },
            message = "${if (partial) "PATCH" else "PUT"} aceptado. Cambio simulado hasta actualizar la lista.") }
        done()
    }
    fun delete(id: Int, done: () -> Unit = {}) = work {
        repository.delete(id)
        mutable.update { it.copy(posts = it.posts.filterNot { p -> p.id == id }, message = "DELETE aceptado. Eliminación simulada hasta actualizar la lista.") }
        done()
    }
}
