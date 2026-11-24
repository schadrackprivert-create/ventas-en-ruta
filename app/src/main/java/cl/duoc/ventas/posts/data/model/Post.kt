package cl.duoc.ventas.posts.data.model

data class Post(val userId: Int, val id: Int, val title: String, val body: String)
data class PostInput(val userId: Int, val title: String, val body: String) {
    fun validated(): PostInput {
        require(userId in 1..10) { "Selecciona un usuario entre 1 y 10" }
        require(title.isNotBlank() && title.trim().length <= 200) { "El título debe tener entre 1 y 200 caracteres" }
        require(body.isNotBlank() && body.trim().length <= 5000) { "El contenido debe tener entre 1 y 5000 caracteres" }
        return copy(title = title.trim(), body = body.trim())
    }
}
