package com.ucc.reserveosas.model

// JSON shapes of the API (htdocs/docs/API.md in the website repository).
// Field names match the JSON keys exactly, so Gson needs no annotations.
// Anything the API may leave out is nullable, so a missing key never crashes the app.

/** Every answer: {"ok": true, "data": {...}} or {"ok": false, "error": {"code", "message"}}. */
data class ApiResult<T>(val ok: Boolean, val data: T?, val error: ApiError?)

data class ApiError(val code: String?, val message: String?, val retry_after: Int?)

/** The signed-in user: from auth/login (`user`) and from GET me (which adds the unread counts). */
data class User(
    val id: Int,
    val email: String,
    val full_name: String,
    val first_name: String?,
    val middle_name: String?,
    val last_name: String?,
    val role: String,
    val role_label: String?,
    val is_reviewer: Boolean,
    val campus_id: Int?,
    val campus_name: String?,
    val photo_url: String?,
    val must_change_password: Boolean,
    val unread_notifications: Int?,
    val unread_notices: Int?,
)

data class LoginBody(val email: String, val password: String, val device_name: String)

data class LoginData(
    val token: String,
    val token_type: String?,
    val expires_in_days: Int?,
    val must_change_password: Boolean,
    val user: User,
)

data class ChangePasswordBody(val current_password: String, val new_password: String)

/** auth/change-password answers with a NEW token (every other device is signed out). */
data class TokenData(val token: String, val token_type: String?, val expires_in_days: Int?)

data class SignedOut(val signed_out: Boolean?)
