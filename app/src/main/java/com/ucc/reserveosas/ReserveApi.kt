package com.ucc.reserveosas

import okhttp3.OkHttpClient
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST

data class ApiResult<T>(val ok: Boolean, val data: T?, val error: ApiError?)
data class ApiError(val code: String, val message: String)

data class LoginBody(val email: String, val password: String, val device_name: String = "Android app")
data class LoginData(val token: String, val must_change_password: Boolean, val user: User)
data class User(val id: Int, val email: String, val full_name: String, val role: String, val role_label: String)

interface ReserveApi {
    @POST("auth/login") suspend fun login(@Body body: LoginBody): Response<ApiResult<LoginData>>
    @GET("me") suspend fun me(): Response<ApiResult<User>>
}

object Api {
    // Ends with a slash; endpoint paths above start without one.
    private const val BASE_URL = "https://bscs-projects.com/ucc-reserveosas/public/api/v1/"
    var token: String? = null

    private val client = OkHttpClient.Builder()
        .addInterceptor { chain ->
            val request = chain.request().newBuilder()
            token?.let { request.header("Authorization", "Bearer $it") }
            chain.proceed(request.build())
        }
        .build()

    val service: ReserveApi = Retrofit.Builder()
        .baseUrl(BASE_URL)
        .client(client)
        .addConverterFactory(GsonConverterFactory.create())
        .build()
        .create(ReserveApi::class.java)
}