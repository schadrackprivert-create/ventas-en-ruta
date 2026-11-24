package cl.duoc.ventas.posts

import cl.duoc.ventas.posts.data.model.*
import cl.duoc.ventas.posts.data.remote.ApiService
import cl.duoc.ventas.posts.repository.PostRepository
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.kotest.assertions.throwables.shouldThrow
import io.mockk.*
import kotlinx.coroutines.test.runTest
import java.io.IOException

class PostRepositoryKotest : StringSpec({
    "GET retorna los datos recibidos de la API" {
        val api = mockk<ApiService>()
        val expected = listOf(Post(1, 1, "Título 1", "Contenido 1"), Post(2, 2, "Título 2", "Contenido 2"))
        coEvery { api.getPosts() } returns expected
        runTest { PostRepository(api).getPosts() shouldContainExactly expected }
        coVerify(exactly = 1) { api.getPosts() }
    }
    "un fallo de red se propaga y no se convierte en una lista vacía" {
        val api = mockk<ApiService>()
        coEvery { api.getPosts() } throws IOException("Sin red")
        runTest { shouldThrow<IOException> { PostRepository(api).getPosts() } }
    }
    "un formulario inválido no llega al servidor" {
        val api = mockk<ApiService>()
        runTest { shouldThrow<IllegalArgumentException> { PostRepository(api).create(PostInput(1, " ", "Demo")) } }
        coVerify(exactly = 0) { api.createPost(any()) }
    }
    "POST recorta espacios antes de enviar" {
        val api = mockk<ApiService>()
        val input = slot<PostInput>()
        coEvery { api.createPost(capture(input)) } answers { Post(1, 101, input.captured.title, input.captured.body) }
        runTest { PostRepository(api).create(PostInput(1, " Demo ", " Texto ")) }
        input.captured shouldBe PostInput(1, "Demo", "Texto")
    }
})
