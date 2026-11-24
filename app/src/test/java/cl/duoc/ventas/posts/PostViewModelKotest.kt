package cl.duoc.ventas.posts

import cl.duoc.ventas.posts.data.model.*
import cl.duoc.ventas.posts.data.remote.ApiService
import cl.duoc.ventas.posts.repository.PostRepository
import cl.duoc.ventas.posts.viewmodel.PostViewModel
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.mockk.*
import kotlinx.coroutines.*
import kotlinx.coroutines.test.*
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class PostViewModelKotest : StringSpec({
    "la carga pasa de ocupado a datos disponibles" {
        runTest {
            Dispatchers.setMain(StandardTestDispatcher(testScheduler))
            try {
                val api = mockk<ApiService>()
                val posts = listOf(Post(1, 1, "Demo", "Contenido"))
                coEvery { api.getPosts() } returns posts
                val vm = PostViewModel(PostRepository(api))
                vm.state.value.busy shouldBe true
                advanceUntilIdle()
                vm.state.value.posts shouldContainExactly posts
                vm.state.value.busy shouldBe false
                vm.state.value.loaded shouldBe true
            } finally { Dispatchers.resetMain() }
        }
    }
    "un error permite reintentar y recupera el listado" {
        runTest {
            Dispatchers.setMain(StandardTestDispatcher(testScheduler))
            try {
                val api = mockk<ApiService>()
                coEvery { api.getPosts() } throws IOException("Sin red")
                val vm = PostViewModel(PostRepository(api)); advanceUntilIdle()
                vm.state.value.error.isNotBlank() shouldBe true
                vm.state.value.busy shouldBe false
                val posts = listOf(Post(1, 2, "Recuperado", "Demo"))
                coEvery { api.getPosts() } returns posts
                vm.refresh(); advanceUntilIdle()
                vm.state.value.posts shouldContainExactly posts
                vm.state.value.error shouldBe ""
                coVerify(exactly = 2) { api.getPosts() }
            } finally { Dispatchers.resetMain() }
        }
    }
    "cancelar una corrutina no se presenta como un fallo de red" {
        runTest {
            Dispatchers.setMain(StandardTestDispatcher(testScheduler))
            try {
                val api = mockk<ApiService>()
                coEvery { api.getPosts() } throws CancellationException("Cancelada")
                val vm = PostViewModel(PostRepository(api)); advanceUntilIdle()
                vm.state.value.error shouldBe ""
                vm.state.value.busy shouldBe false
            } finally { Dispatchers.resetMain() }
        }
    }
})
