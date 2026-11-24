package cl.duoc.ventas

import android.content.Context
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.*
import java.io.File
import java.util.concurrent.TimeUnit

data class User(val id: Int, val username: String, val role: String, val active: Boolean)
data class Login(val token: String, val user: User)
data class Client(val id: Int, val name: String, val address: String, val branch: String, val latitude: Double, val longitude: Double, val phone: String? = null, val active: Boolean? = null, val version: Int? = null)
data class Product(val id: Int, val name: String, val price: Int, val stock: Int? = null, val category: String? = null, val unit: String? = null, val active: Boolean? = null, val version: Int? = null)
data class Line(val product_id: Int, val quantity: Int)
data class Order(val id: Int, val client_id: Int, val seller_id: Int, val items: List<Line>, val total: Int, val date: String, val priority: String, val status: String, val version: Int)
data class Route(val id: Int, val name: String, val driver_id: Int, val vehicle: String, val branch: String, val schedule: String, val active: Boolean? = null, val version: Int? = null)
data class Delivery(val id: Int, val order_id: Int, val route_id: Int, val driver_id: Int, val status: String, val note: String, val version: Int, val has_evidence: Boolean = false)
data class Sale(val order_id: Int, val total: Int, val date: String)
data class Audit(val order_id: Int, val event: String, val actor: String, val date: String, val note: String? = null)
data class Evidence(val image_base64: String, val mime_type: String)
data class AccessRequest(val uid: String, val email: String, val name: String, val requested_at: String, val status: String = "pending", val company_id: String = "", val company_name: String = "", val user_id: Int? = null)
data class AccountProfile(val name: String, val email: String, val image_base64: String? = null, val company_name: String = "Ventas en Ruta")
data class Snapshot(val profile: AccountProfile? = null, val current_user: User? = null, val access_requests: List<AccessRequest>? = emptyList(), val clients: List<Client> = emptyList(), val products: List<Product> = emptyList(), val orders: List<Order> = emptyList(), val routes: List<Route> = emptyList(), val deliveries: List<Delivery> = emptyList(), val sales: List<Sale> = emptyList(), val users: List<User> = emptyList(), val audit: List<Audit> = emptyList(), val goal: Int = 0, val updated_at: String = "")

interface Api {
    @GET("identity") suspend fun identity(): User
    @POST("deliveries/{id}/evidence") suspend fun attachEvidence(@Header("Authorization") auth: String, @Path("id") id: Int, @Body body: Map<String, @JvmSuppressWildcards Any>): Map<String, Any>
    @GET("deliveries/{id}/evidence") suspend fun evidence(@Header("Authorization") auth: String, @Path("id") id: Int): Evidence
    @POST("login") suspend fun login(@Body body: Map<String, String>): Login
    @POST("logout") suspend fun logout(@Header("Authorization") auth: String): Map<String, Any>
    @GET("snapshot") suspend fun snapshot(@Header("Authorization") auth: String): Snapshot
    @POST("{resource}") suspend fun create(@Header("Authorization") auth: String, @Path("resource") resource: String, @Body body: Map<String, @JvmSuppressWildcards Any>): Map<String, Any>
    @PATCH("{resource}/{id}") suspend fun update(@Header("Authorization") auth: String, @Path("resource") resource: String, @Path("id") id: Int, @Body body: Map<String, @JvmSuppressWildcards Any>): Map<String, Any>
}

class Repository(context: Context) {
    private var firebaseUid: String? = null
    private val cache = File(context.filesDir, "snapshot.json")
    private val gson = Gson()
    var api: Api? = null
        private set
    var session: Login? = null
        private set
    val auth get() = "Bearer ${session?.token.orEmpty()}"
    fun connect(url: String) {
        val baseUrl = validateApiUrl(url)
        val client = OkHttpClient.Builder().connectTimeout(5, TimeUnit.SECONDS).readTimeout(15, TimeUnit.SECONDS).callTimeout(25, TimeUnit.SECONDS).followRedirects(false).followSslRedirects(false)
            .addInterceptor { chain ->
                val expected = firebaseUid
                if (expected == null) chain.proceed(chain.request()) else {
                    val current = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser
                    if (current == null || current.uid != expected) throw java.io.IOException("La cuenta cambió. Vuelve a ingresar.")
                    val token = try { com.google.android.gms.tasks.Tasks.await(current.getIdToken(false), 10, TimeUnit.SECONDS).token }
                        catch (e: Exception) { throw java.io.IOException("No se pudo renovar la sesión", e) }
                    if (token.isNullOrBlank()) throw java.io.IOException("Sesión no disponible")
                    chain.proceed(chain.request().newBuilder().header("Authorization", "Bearer $token").build())
                }
            }.build()
        api = Retrofit.Builder().baseUrl(baseUrl).client(client).addConverterFactory(GsonConverterFactory.create()).build().create(Api::class.java)
    }
    suspend fun loginFirebase(url: String): Login {
        clearSession()
        val current = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser
        require(current != null && current.isEmailVerified) { "Inicia sesión y verifica tu correo." }
        firebaseUid = current.uid
        connect(url)
        val user = api!!.identity()
        check(com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid == firebaseUid) { "La cuenta cambió" }
        return Login("", user).also { session = it }
    }
    suspend fun login(name: String, password: String): Login {
        firebaseUid = null
        val login = api!!.login(mapOf("username" to name.trim(), "password" to password))
        clearCache()
        session = login
        return login
    }
    suspend fun refresh(): Snapshot {
        val result = api!!.snapshot(auth)
        withContext(Dispatchers.IO) {
            val temp = File(cache.parentFile, "snapshot.tmp")
            temp.writeText(gson.toJson(result))
            if (!temp.renameTo(cache)) { cache.writeText(temp.readText()); temp.delete() }
        }
        return result
    }
    suspend fun cached(): Snapshot? = withContext(Dispatchers.IO) {
        runCatching { if (cache.exists() && session != null) gson.fromJson(cache.readText(), Snapshot::class.java) else null }.getOrNull()
    }
    suspend fun clearCache() = withContext(Dispatchers.IO) { cache.delete(); Unit }
    suspend fun clearSession() { session = null; firebaseUid = null; clearCache() }
}
