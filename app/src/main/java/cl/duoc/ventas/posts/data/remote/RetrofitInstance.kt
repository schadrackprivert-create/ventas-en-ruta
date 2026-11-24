package cl.duoc.ventas.posts.data.remote

import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object RetrofitInstance {
    const val BASE_URL = "https://jsonplaceholder.typicode.com/"
    val api: ApiService by lazy { create() }
    // Cliente independiente: nunca envía la sesión ni las credenciales de ventas.
    fun create(baseUrl: String = BASE_URL): ApiService = Retrofit.Builder()
        .baseUrl(baseUrl)
        .client(OkHttpClient.Builder().connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS).callTimeout(20, TimeUnit.SECONDS).build())
        .addConverterFactory(GsonConverterFactory.create())
        .build().create(ApiService::class.java)
}
