package cl.duoc.ventas.posts.data.remote

import cl.duoc.ventas.posts.data.model.*
import retrofit2.Response
import retrofit2.http.*

interface ApiService {
    @GET("posts") suspend fun getPosts(): List<Post>
    @GET("posts/{id}") suspend fun getPost(@Path("id") id: Int): Post
    @POST("posts") suspend fun createPost(@Body input: PostInput): Post
    @PUT("posts/{id}") suspend fun updatePost(@Path("id") id: Int, @Body input: PostInput): Post
    @PATCH("posts/{id}") suspend fun patchPost(@Path("id") id: Int, @Body fields: Map<String, String>): Post
    @DELETE("posts/{id}") suspend fun deletePost(@Path("id") id: Int): Response<Unit>
}
