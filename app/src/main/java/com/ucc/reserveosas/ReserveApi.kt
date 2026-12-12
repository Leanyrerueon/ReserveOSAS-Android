package com.ucc.reserveosas

import com.google.gson.Gson
import com.google.gson.JsonParseException
import com.ucc.reserveosas.model.ApiResult
import com.ucc.reserveosas.model.ChangePasswordBody
import com.ucc.reserveosas.model.LoginBody
import com.ucc.reserveosas.model.LoginData
import com.ucc.reserveosas.model.SignedOut
import com.ucc.reserveosas.model.TokenData
import com.ucc.reserveosas.model.User
import kotlinx.coroutines.CancellationException
import okhttp3.OkHttpClient
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import java.io.IOException
import java.util.concurrent.TimeUnit

/** Endpoints. Paths start without a slash; the base URL ends with one. */
interface ReserveApi {
    @POST("auth/login") suspend fun login(@Body body: LoginBody): Response<ApiResult<LoginData>>
    @POST("auth/logout") suspend fun logout(): Response<ApiResult<SignedOut>>
    @POST("auth/change-password") suspend fun changePassword(@Body body: ChangePasswordBody): Response<ApiResult<TokenData>>
    @GET("me") suspend fun me(): Response<ApiResult<User>>
}

object Api {
    const val BASE_URL = "https://bscs-projects.com/ucc-reserveosas/public/api/v1/"

    /** The website, for pages the app links to (forgot password, create account). */
    const val WEB_URL = "https://bscs-projects.com/ucc-reserveosas/public/"

    /** The sign-in token, sent on every call. Set by SessionViewModel; null when signed out. */
    @Volatile var token: String? = null

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            val request = chain.request().newBuilder()
                .header("Accept", "application/json")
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

/** The result of one API call: the `data`, or an error the screen can show as is. */
sealed interface Outcome<out T> {
    data class Ok<T>(val data: T) : Outcome<T>

    /** [status] is the HTTP status, or 0 when the server could not be reached. */
    data class Fail(val status: Int, val code: String, val message: String) : Outcome<Nothing> {
        /** The token is missing, expired or revoked: the app must go back to sign-in. */
        val sessionEnded: Boolean get() = status == 401 && code != "invalid_credentials"
        val isNetwork: Boolean get() = status == 0
    }
}

private val errorGson = Gson()

/**
 * Runs one call and turns every way it can end into an [Outcome]:
 * `Outcome.Ok(data)`, the API's own error (`error.message`, same wording as the website),
 * or a plain message when the phone is offline or the server sent something unexpected.
 */
suspend fun <T> apiCall(block: suspend ReserveApi.() -> Response<ApiResult<T>>): Outcome<T> {
    return try {
        val res = Api.service.block()
        val body: ApiResult<*>? = if (res.isSuccessful) res.body() else parseErrorBody(res)
        val data = if (res.isSuccessful) res.body()?.data else null
        if (res.isSuccessful && body?.ok == true && data != null) {
            Outcome.Ok(data)
        } else {
            Outcome.Fail(
                status = res.code(),
                code = body?.error?.code ?: "http_${res.code()}",
                message = body?.error?.message ?: fallbackMessage(res.code()),
            )
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: IOException) {
        Outcome.Fail(0, "network", "Could not reach the server. Check your internet connection and try again.")
    } catch (e: JsonParseException) {
        Outcome.Fail(0, "bad_response", "The server sent an unexpected answer. Please try again later.")
    }
}

private fun parseErrorBody(res: Response<*>): ApiResult<*>? = try {
    res.errorBody()?.string()?.let { errorGson.fromJson(it, ApiResult::class.java) }
} catch (e: Exception) {
    null   // Not JSON (for example the host's own error page).
}

private fun fallbackMessage(status: Int): String = when (status) {
    401 -> "Please sign in again."
    403 -> "You are not allowed to do this."
    404 -> "Not found."
    429 -> "Too many tries. Please wait a moment and try again."
    in 500..599 -> "The server had a problem. Please try again later."
    else -> "Something went wrong (error $status). Please try again."
}
