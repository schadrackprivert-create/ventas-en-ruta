package cl.duoc.ventas.posts

import cl.duoc.ventas.posts.data.model.*
import cl.duoc.ventas.posts.data.remote.ApiService
import cl.duoc.ventas.posts.repository.PostRepository
import cl.duoc.ventas.posts.viewmodel.PostViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.*
import org.junit.*
import org.junit.Assert.*
import retrofit2.Response
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class PostViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private lateinit var api: FakeApi
    @Before fun setup() { Dispatchers.setMain(dispatcher); api = FakeApi() }
    @After fun close() { Dispatchers.resetMain() }
    private fun model() = PostViewModel(PostRepository(api))
    @Test fun creacionesRepetidasNoDuplicanIdsEnLista() = runTest(dispatcher) {
        val vm = model(); advanceUntilIdle()
        repeat(2) { vm.create(PostInput(1,"Nuevo","Demo")); advanceUntilIdle() }
        assertEquals(1,vm.state.value.posts.size)
        assertEquals(101,vm.state.value.created?.id)
    }
    @Test fun errorConservaFormularioSinEjecutarCallback() = runTest(dispatcher) {
        val vm = model(); advanceUntilIdle(); api.fail = true
        var closed = false
        vm.create(PostInput(1,"Nuevo","Demo")) { closed = true }; advanceUntilIdle()
        assertFalse(closed); assertFalse(vm.state.value.busy); assertTrue(vm.state.value.error.isNotBlank())
        assertNull(vm.state.value.created)
    }
    @Test fun cambiosSimuladosSeReinicianAlActualizar() = runTest(dispatcher) {
        val vm = model(); advanceUntilIdle()
        vm.update(1,PostInput(1,"Editado","Demo"),false); advanceUntilIdle()
        assertEquals("Editado",vm.state.value.posts.single().title)
        vm.delete(1); advanceUntilIdle(); assertTrue(vm.state.value.posts.isEmpty())
        vm.refresh(); advanceUntilIdle(); assertEquals("Original",vm.state.value.posts.single().title)
    }
    @Test fun errorDeRefrescoConservaListaAnterior() = runTest(dispatcher) {
        val vm = model(); advanceUntilIdle(); api.fail = true
        vm.refresh(); advanceUntilIdle()
        assertEquals(1,vm.state.value.posts.size); assertTrue(vm.state.value.error.isNotBlank())
    }
    @Test fun dobleEnvioMientrasOcupadoSeIgnora() = runTest(dispatcher) {
        val vm = model(); advanceUntilIdle()
        vm.create(PostInput(1,"Nuevo","Demo")); vm.create(PostInput(1,"Otro","Demo")); advanceUntilIdle()
        assertEquals(1,api.creates)
    }
    private class FakeApi : ApiService {
        var fail = false
        var creates = 0
        private val original = Post(1,1,"Original","Contenido")
        private fun check() { if(fail) throw IOException("Sin red") }
        override suspend fun getPosts(): List<Post> { check(); return listOf(original) }
        override suspend fun getPost(id: Int): Post { check(); return original }
        override suspend fun createPost(input: PostInput): Post { check(); creates++; return Post(input.userId,101,input.title,input.body) }
        override suspend fun updatePost(id: Int,input: PostInput): Post { check(); return Post(input.userId,id,input.title,input.body) }
        override suspend fun patchPost(id: Int,fields: Map<String,String>): Post { check(); return original.copy(title=fields.getValue("title")) }
        override suspend fun deletePost(id: Int): Response<Unit> { check(); return Response.success(Unit) }
    }
}
