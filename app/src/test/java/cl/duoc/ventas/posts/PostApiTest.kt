package cl.duoc.ventas.posts

import cl.duoc.ventas.posts.data.model.PostInput
import cl.duoc.ventas.posts.data.remote.RetrofitInstance
import cl.duoc.ventas.posts.repository.PostRepository
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.*
import org.junit.Assert.*
import retrofit2.HttpException

class PostApiTest {
    private lateinit var server: MockWebServer
    private lateinit var repo: PostRepository
    private val json = """{"userId":1,"id":1,"title":"Demo","body":"Contenido"}"""
    @Before fun setup() { server = MockWebServer(); server.start(); repo = PostRepository(RetrofitInstance.create(server.url("/").toString())) }
    @After fun close() { server.shutdown() }
    @Test fun consultaListaYDetalle() = runBlocking {
        server.enqueue(MockResponse().setBody("[$json]"))
        assertEquals("Demo", repo.getPosts().single().title)
        assertEquals("/posts", server.takeRequest().path)
        server.enqueue(MockResponse().setBody(json))
        assertEquals(1, repo.getPost(1).id)
        assertEquals("/posts/1", server.takeRequest().path)
    }
    @Test fun postEnviaJsonSinCredencialesComerciales() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(201).setBody(json.replace("\"id\":1", "\"id\":101")))
        assertEquals(101, repo.create(PostInput(1," Demo ","Contenido")).id)
        val request = server.takeRequest()
        assertEquals("POST",request.method); assertEquals("/posts",request.path)
        assertNull(request.getHeader("Authorization"))
        assertTrue(request.body.readUtf8().contains("\"title\":\"Demo\""))
    }
    @Test fun putReemplazaYPatchSoloEnviaTitulo() = runBlocking {
        server.enqueue(MockResponse().setBody(json))
        repo.update(1,PostInput(1,"Demo","Contenido"))
        val put = server.takeRequest()
        assertEquals("PUT",put.method); assertTrue(put.body.readUtf8().contains("\"body\""))
        server.enqueue(MockResponse().setBody(json))
        repo.patchTitle(1,"Otro")
        val patch = server.takeRequest()
        assertEquals("PATCH",patch.method); assertEquals("/posts/1",patch.path)
        assertEquals("{\"title\":\"Otro\"}",patch.body.readUtf8())
    }
    @Test fun deleteAcepta204YRechaza500() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(204)); repo.delete(1)
        assertEquals("DELETE",server.takeRequest().method)
        server.enqueue(MockResponse().setResponseCode(500))
        try { repo.delete(1); fail("Debe fallar") } catch(e: HttpException) { assertEquals(500,e.code()) }
    }
    @Test fun datosInvalidosNoLleganALaRed() = runBlocking {
        for(input in listOf(PostInput(0,"A","B"),PostInput(1," ","B"),PostInput(1,"A"," "),PostInput(11,"A","B"))) {
            try { repo.create(input); fail("Debe validar") } catch(_: IllegalArgumentException) {}
        }
        assertEquals(0,server.requestCount)
    }
    @Test fun erroresHttpDeLecturaNoSeConfundenConListaVacia() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(503))
        try { repo.getPosts(); fail("Debe propagar error") } catch(e: HttpException) { assertEquals(503,e.code()) }
    }
}
