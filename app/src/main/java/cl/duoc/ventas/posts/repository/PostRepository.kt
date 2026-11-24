package cl.duoc.ventas.posts.repository

import cl.duoc.ventas.posts.data.model.*
import cl.duoc.ventas.posts.data.remote.*
import retrofit2.HttpException

class PostRepository(private val api: ApiService = RetrofitInstance.api) {
    suspend fun getPosts() = api.getPosts()
    suspend fun getPost(id: Int) = api.getPost(id)
    suspend fun create(input: PostInput) = api.createPost(input.validated())
    suspend fun update(id: Int, input: PostInput) = api.updatePost(id, input.validated())
    suspend fun patchTitle(id: Int, title: String): Post {
        require(title.isNotBlank() && title.trim().length <= 200) { "El título debe tener entre 1 y 200 caracteres" }
        return api.patchPost(id, mapOf("title" to title.trim()))
    }
    suspend fun delete(id: Int) {
        val response = api.deletePost(id)
        if (!response.isSuccessful) throw HttpException(response)
    }
}
