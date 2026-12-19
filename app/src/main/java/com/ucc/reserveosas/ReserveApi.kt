package com.ucc.reserveosas

import com.google.gson.Gson
import com.google.gson.JsonParseException
import com.ucc.reserveosas.model.ApiResult
import com.ucc.reserveosas.model.Dashboard
import com.ucc.reserveosas.model.ActionResult
import com.ucc.reserveosas.model.CancelResult
import com.ucc.reserveosas.model.ChangePasswordBody
import com.ucc.reserveosas.model.RescheduleBody
import com.ucc.reserveosas.model.RescheduleOverview
import com.ucc.reserveosas.model.RescheduleResult
import com.ucc.reserveosas.model.Deleted
import com.ucc.reserveosas.model.DraftList
import com.ucc.reserveosas.model.DraftSummary
import com.ucc.reserveosas.model.FormOptions
import com.ucc.reserveosas.model.IdBody
import com.ucc.reserveosas.model.SubmitResult
import com.ucc.reserveosas.model.EndorseBody
import com.ucc.reserveosas.model.EndorseResult
import com.ucc.reserveosas.model.LoginBody
import com.ucc.reserveosas.model.AdminResult
import com.ucc.reserveosas.model.ActivityTypeList
import com.ucc.reserveosas.model.AdminUserPage
import com.ucc.reserveosas.model.AdminNoticeList
import com.ucc.reserveosas.model.AuditPage
import com.ucc.reserveosas.model.CampusList
import com.ucc.reserveosas.model.HolidayList
import com.ucc.reserveosas.model.SettingList
import com.ucc.reserveosas.model.OrganizationList
import com.ucc.reserveosas.model.VenueList
import com.ucc.reserveosas.model.DeviceBody
import com.ucc.reserveosas.model.DeviceResult
import com.ucc.reserveosas.model.DeviceTokenBody
import com.ucc.reserveosas.model.LoginData
import com.ucc.reserveosas.model.ProfileEmailBody
import com.ucc.reserveosas.model.ProfileNameBody
import com.ucc.reserveosas.model.UserBody
import com.ucc.reserveosas.model.UserIdBody
import com.ucc.reserveosas.model.MonthlyReport
import com.ucc.reserveosas.model.NoticeList
import com.ucc.reserveosas.model.NotificationBinPage
import com.ucc.reserveosas.model.NotificationCounts
import com.ucc.reserveosas.model.NotificationPage
import com.ucc.reserveosas.model.NotificationTarget
import com.ucc.reserveosas.model.BulkCancelBody
import com.ucc.reserveosas.model.BulkCancelResult
import com.ucc.reserveosas.model.BulkPreview
import com.ucc.reserveosas.model.DecideBody
import com.ucc.reserveosas.model.MessageResult
import com.ucc.reserveosas.model.OfficeCancelBody
import com.ucc.reserveosas.model.QrResult
import com.ucc.reserveosas.model.ReasonBody
import com.ucc.reserveosas.model.RequestIdBody
import com.ucc.reserveosas.model.RescheduleDecisionBody
import com.ucc.reserveosas.model.ReviewOptions
import com.ucc.reserveosas.model.ReviewQueue
import com.ucc.reserveosas.model.ReviewReschedules
import com.ucc.reserveosas.model.VerifyDocumentBody
import com.ucc.reserveosas.model.RequestDetail
import com.ucc.reserveosas.model.RequestPage
import com.ucc.reserveosas.model.SignedOut
import com.ucc.reserveosas.model.TokenData
import com.ucc.reserveosas.model.User
import kotlinx.coroutines.CancellationException
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.Part
import retrofit2.http.PartMap
import retrofit2.http.Path
import retrofit2.http.POST
import retrofit2.http.Query
import retrofit2.http.Streaming
import retrofit2.http.Url
import java.io.IOException
import java.util.concurrent.TimeUnit

/** Endpoints. Paths start without a slash; the base URL ends with one. */
interface ReserveApi {
    @POST("auth/login") suspend fun login(@Body body: LoginBody): Response<ApiResult<LoginData>>
    @POST("auth/logout") suspend fun logout(): Response<ApiResult<SignedOut>>
    /** The website's Dashboard numbers (Phase 2b). [recentCampus]: Super Admin list filter. */
    @GET("dashboard") suspend fun dashboard(@Query("recent_campus") recentCampus: Int? = null): Response<ApiResult<Dashboard>>
    @GET("history") suspend fun history(
        @Query("status") status: String?,
        @Query("q") q: String?,
        @Query("page") page: Int,
    ): Response<ApiResult<com.ucc.reserveosas.model.HistoryPage>>
    @POST("auth/change-password") suspend fun changePassword(@Body body: ChangePasswordBody): Response<ApiResult<TokenData>>
    @GET("me") suspend fun me(): Response<ApiResult<User>>

    // Requests (screen 2). Null query values are left out of the URL.
    @GET("requests") suspend fun requests(
        @Query("status") status: String?,
        @Query("q") q: String?,
        @Query("page") page: Int,
        @Query("per_page") perPage: Int,
        // Phase 2c: the website's stat tiles (group), dates and the Super Admin's campus filter.
        @Query("group") group: String? = null,
        @Query("date_from") dateFrom: String? = null,
        @Query("date_to") dateTo: String? = null,
        @Query("campus") campus: Int? = null,
    ): Response<ApiResult<RequestPage>>
    @GET("requests/open") suspend fun openRequests(): Response<ApiResult<com.ucc.reserveosas.model.OpenRequests>>
    @GET("requests/show") suspend fun request(@Query("id") id: Int): Response<ApiResult<RequestDetail>>
    @GET("requests/show") suspend fun requestByRef(@Query("ref") ref: String): Response<ApiResult<RequestDetail>>
    @POST("requests/endorse") suspend fun endorse(@Body body: EndorseBody): Response<ApiResult<EndorseResult>>

    // New request and drafts (screen 3). Text fields go in [fields]; PDFs (documents[<key>]) and
    // repeated fields (remove_documents[]) in [parts].
    @GET("form-options") suspend fun formOptions(): Response<ApiResult<FormOptions>>
    @Multipart @POST("requests") suspend fun submitRequest(
        @PartMap fields: Map<String, @JvmSuppressWildcards RequestBody>,
        @Part parts: List<MultipartBody.Part>,
    ): Response<ApiResult<SubmitResult>>
    @GET("drafts") suspend fun drafts(): Response<ApiResult<DraftList>>
    @GET("drafts/show") suspend fun draft(@Query("id") id: Int): Response<ApiResult<DraftSummary>>
    @Multipart @POST("drafts") suspend fun saveDraft(
        @PartMap fields: Map<String, @JvmSuppressWildcards RequestBody>,
        @Part parts: List<MultipartBody.Part>,
    ): Response<ApiResult<DraftSummary>>
    @POST("drafts/delete") suspend fun deleteDraft(@Body body: IdBody): Response<ApiResult<Deleted>>

    // Requester actions (screen 4).
    @POST("requests/cancel") suspend fun cancelRequest(@Body body: IdBody): Response<ApiResult<CancelResult>>
    @Multipart @POST("requests/signed-form") suspend fun uploadSignedForm(
        @PartMap fields: Map<String, @JvmSuppressWildcards RequestBody>,
        @Part parts: List<MultipartBody.Part>,
    ): Response<ApiResult<ActionResult>>
    @Multipart @POST("requests/resubmit") suspend fun resubmitRequest(
        @PartMap fields: Map<String, @JvmSuppressWildcards RequestBody>,
        @Part parts: List<MultipartBody.Part>,
    ): Response<ApiResult<ActionResult>>
    @GET("reschedules") suspend fun reschedules(): Response<ApiResult<RescheduleOverview>>
    @POST("reschedules") suspend fun requestReschedule(@Body body: RescheduleBody): Response<ApiResult<RescheduleResult>>
    @POST("reschedules/withdraw") suspend fun withdrawReschedule(@Body body: IdBody): Response<ApiResult<RescheduleResult>>

    // Notifications and notices (screen 5).
    @GET("notifications") suspend fun notifications(@Query("page") page: Int, @Query("per_page") perPage: Int): Response<ApiResult<NotificationPage>>
    @POST("notifications/read") suspend fun markNotificationRead(@Body body: NotificationTarget): Response<ApiResult<NotificationCounts>>
    @POST("notifications/delete") suspend fun deleteNotification(@Body body: NotificationTarget): Response<ApiResult<NotificationCounts>>
    @GET("notifications/bin") suspend fun notificationBin(@Query("page") page: Int, @Query("per_page") perPage: Int): Response<ApiResult<NotificationBinPage>>
    @POST("notifications/restore") suspend fun restoreNotification(@Body body: NotificationTarget): Response<ApiResult<NotificationCounts>>
    @POST("notifications/purge") suspend fun purgeNotification(@Body body: NotificationTarget): Response<ApiResult<NotificationCounts>>
    @GET("notices") suspend fun notices(): Response<ApiResult<NoticeList>>

    // OSAS review (screen 7). campus_id: Super Admin's campus filter (null = all; staff always get their own).
    @GET("review/queue") suspend fun reviewQueue(@Query("tab") tab: String, @Query("campus_id") campusId: Int?): Response<ApiResult<ReviewQueue>>
    @GET("review/options") suspend fun reviewOptions(): Response<ApiResult<ReviewOptions>>
    @GET("review/reschedules") suspend fun reviewReschedules(@Query("campus_id") campusId: Int?): Response<ApiResult<ReviewReschedules>>
    @POST("review/verify-document") suspend fun verifyDocument(@Body body: VerifyDocumentBody): Response<ApiResult<MessageResult>>
    @POST("review/decide") suspend fun decide(@Body body: DecideBody): Response<ApiResult<MessageResult>>
    @POST("review/sign") suspend fun acceptScan(@Body body: RequestIdBody): Response<ApiResult<MessageResult>>
    @POST("review/return-scan") suspend fun returnScan(@Body body: ReasonBody): Response<ApiResult<MessageResult>>
    @POST("review/revoke") suspend fun revoke(@Body body: ReasonBody): Response<ApiResult<MessageResult>>
    @POST("review/cancel") suspend fun officeCancel(@Body body: OfficeCancelBody): Response<ApiResult<MessageResult>>
    @POST("review/reschedules/decide") suspend fun decideReschedule(@Body body: RescheduleDecisionBody): Response<ApiResult<MessageResult>>

    // OSAS office filing and bulk cancel (screen 7b).
    @Multipart @POST("review/office-requests") suspend fun officeRequest(
        @PartMap fields: Map<String, @JvmSuppressWildcards RequestBody>,
        @Part parts: List<MultipartBody.Part>,
    ): Response<ApiResult<ActionResult>>
    @GET("review/bulk-cancel") suspend fun bulkPreview(
        @Query("from") from: String,
        @Query("to") to: String,
        @Query("campus_id") campusId: Int?,
    ): Response<ApiResult<BulkPreview>>
    @POST("review/bulk-cancel") suspend fun bulkCancel(@Body body: BulkCancelBody): Response<ApiResult<BulkCancelResult>>

    // Reports (screen 8a). campus_id: "all" or an id (Super Admin only; staff always get their campus).
    @GET("reports") suspend fun report(@Query("month") month: String, @Query("campus_id") campusId: String): Response<ApiResult<MonthlyReport>>

    // Super Admin: users (screen 8b). campus: "" = all, "0" = no campus, or an id; status: active, inactive or null.
    @GET("admin/users") suspend fun adminUsers(
        @Query("q") q: String?,
        @Query("role") role: String?,
        @Query("campus") campus: String?,
        @Query("status") status: String?,
        @Query("page") page: Int,
    ): Response<ApiResult<AdminUserPage>>
    @POST("admin/users") suspend fun createUser(@Body body: UserBody): Response<ApiResult<AdminResult>>
    @POST("admin/users/update") suspend fun updateUser(@Body body: UserBody): Response<ApiResult<AdminResult>>
    @POST("admin/users/toggle-active") suspend fun toggleUserActive(@Body body: UserIdBody): Response<ApiResult<AdminResult>>
    @POST("admin/users/reset-password") suspend fun resetUserPassword(@Body body: UserIdBody): Response<ApiResult<AdminResult>>

    // Super Admin catalog pages (screen 8c).
    @GET("admin/campuses") suspend fun adminCampuses(): Response<ApiResult<CampusList>>
    @GET("admin/organizations") suspend fun adminOrganizations(): Response<ApiResult<OrganizationList>>
    @GET("admin/venues") suspend fun adminVenues(): Response<ApiResult<VenueList>>
    @GET("admin/activity-types") suspend fun adminActivityTypes(): Response<ApiResult<ActivityTypeList>>

    // Super Admin system pages (screen 8d); changes go through adminAction below.
    @GET("admin/notices") suspend fun adminNotices(): Response<ApiResult<AdminNoticeList>>
    @GET("admin/holidays") suspend fun adminHolidays(@Query("year") year: Int): Response<ApiResult<HolidayList>>
    @GET("admin/settings") suspend fun adminSettings(): Response<ApiResult<SettingList>>
    @GET("admin/audit-logs") suspend fun auditLogs(
        @Query("q") q: String?,
        @Query("action") action: String?,
        @Query("from") from: String?,
        @Query("to") to: String?,
        @Query("page") page: Int,
    ): Response<ApiResult<AuditPage>>

    /**
     * Any Super Admin change, e.g. "venues/update" or "campuses/toggle-status" (API.md, Super Admin).
     * The body uses the website's field names; null values are left out.
     */
    @POST("admin/{action}") suspend fun adminAction(
        @Path(value = "action", encoded = true) action: String,
        @Body body: Map<String, @JvmSuppressWildcards Any?>,
    ): Response<ApiResult<AdminResult>>

    /**
     * Calendar (screen 9). Not the API's {ok, data} format but the website's {success, events, holidays}
     * (events and holidays are maps by date, sent as [] when empty), so it is read as raw JSON.
     * campus_id: "all" or an id (only faculty advisers and the Super Admin can choose).
     */
    @GET("calendar/events") suspend fun calendarEvents(
        @Query("year") year: Int,
        @Query("month") month: Int,
        @Query("campus_id") campusId: String,
    ): Response<com.google.gson.JsonObject>

    // Profile (screen 9): each answers with the updated user (as GET me, without the unread counts).
    @POST("profile/name") suspend fun updateName(@Body body: ProfileNameBody): Response<ApiResult<User>>
    @POST("profile/email") suspend fun updateEmail(@Body body: ProfileEmailBody): Response<ApiResult<User>>
    @Multipart @POST("profile/photo") suspend fun uploadPhoto(@Part photo: MultipartBody.Part): Response<ApiResult<User>>
    @POST("profile/photo/remove") suspend fun removePhoto(): Response<ApiResult<User>>

    // Push notifications (screen 10). The server pushes only to phones whose sign-in is still valid.
    @POST("devices/register") suspend fun registerDevice(@Body body: DeviceBody): Response<ApiResult<DeviceResult>>
    @POST("devices/unregister") suspend fun unregisterDevice(@Body body: DeviceTokenBody): Response<ApiResult<DeviceResult>>

    /** QR check (screen 6). Works without sign-in; every scan is logged by the server. */
    @GET("qr/verify") suspend fun verifyQr(@Query("code") code: String): Response<ApiResult<QrResult>>

    /** A document's `download_url` (the PDF itself, not JSON). */
    @Streaming @GET suspend fun download(@Url url: String): Response<ResponseBody>
}

object Api {
    const val BASE_URL = "https://bscs-projects.com/ucc-reserveosas/public/api/v1/"

    /** The website, for pages the app links to (forgot password, create account). */
    const val WEB_URL = "https://bscs-projects.com/ucc-reserveosas/public/"

    /** The API's host name: the token is only ever sent there. */
    val HOST: String = BASE_URL.toHttpUrl().host

    /** The sign-in token, sent on every call. Set by SessionViewModel; null when signed out. */
    @Volatile var token: String? = null

    /**
     * Called (on any thread) when a call answers 401 while signed in: the token was revoked or
     * expired. SessionViewModel sets it and goes back to sign-in.
     */
    @Volatile var onSessionEnded: ((message: String) -> Unit)? = null

    /** Shared HTTP client; also used for images (QR codes). */
    val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(120, TimeUnit.SECONDS)   // Uploads: several PDFs of up to 10 MB each.
        .addInterceptor { chain ->
            val original = chain.request()
            val request = original.newBuilder()
            if (original.header("Accept") == null) request.header("Accept", "application/json")
            if (original.url.host == HOST) {
                token?.let { request.header("Authorization", "Bearer $it") }
            }
            chain.proceed(request.build())
        }
        .build()

    val service: ReserveApi = Retrofit.Builder()
        .baseUrl(BASE_URL)
        .client(http)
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
            val fail = Outcome.Fail(
                status = res.code(),
                code = body?.error?.code ?: "http_${res.code()}",
                message = body?.error?.message ?: fallbackMessage(res.code()),
            )
            if (fail.sessionEnded && Api.token != null) Api.onSessionEnded?.invoke(fail.message)
            fail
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
