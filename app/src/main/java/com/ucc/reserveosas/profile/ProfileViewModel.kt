package com.ucc.reserveosas.profile

import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ucc.reserveosas.Outcome
import com.ucc.reserveosas.apiCall
import com.ucc.reserveosas.model.ProfileEmailBody
import com.ucc.reserveosas.model.ProfileNameBody
import com.ucc.reserveosas.model.User
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * Screen 9: the signed-in user's profile: name, email (needs the current password) and profile
 * picture (not for OSAS accounts). Each change answers with the updated user, passed to [onUser]
 * (the session) so Home and the saved sign-in show it at once.
 */
class ProfileViewModel(app: Application) : AndroidViewModel(app) {
    var firstName by mutableStateOf("")
    var middleName by mutableStateOf("")
    var lastName by mutableStateOf("")
    var email by mutableStateOf("")
    var currentPassword by mutableStateOf("")

    var busy by mutableStateOf<String?>(null)
        private set
    var message by mutableStateOf<String?>(null)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    private var openedFor: Int? = null

    /** Fills the form from [user] the first time (kept on rotation). */
    fun open(user: User) {
        if (openedFor == user.id) return
        openedFor = user.id
        firstName = user.first_name ?: user.full_name
        middleName = user.middle_name.orEmpty()
        lastName = user.last_name.orEmpty()
        email = user.email
        currentPassword = ""
        message = null
        error = null
    }

    fun clearMessages() {
        message = null
        error = null
    }

    private fun run(name: String, success: String, onUser: (User) -> Unit, call: suspend () -> Outcome<User>) {
        if (busy != null) return
        busy = name
        message = null
        error = null
        viewModelScope.launch {
            when (val r = call()) {
                is Outcome.Ok -> {
                    onUser(r.data)
                    message = success
                }
                is Outcome.Fail -> error = r.message
            }
            busy = null
        }
    }

    fun saveName(onUser: (User) -> Unit) {
        if (firstName.isBlank() || lastName.isBlank()) {
            error = "First name and last name are required."
            return
        }
        run("name", "Your name was updated.", onUser) {
            apiCall { updateName(ProfileNameBody(firstName.trim(), middleName.trim(), lastName.trim())) }
        }
    }

    fun saveEmail(onUser: (User) -> Unit) {
        if (currentPassword.isEmpty()) {
            error = "Enter your current password to change your email."
            return
        }
        run("email", "Your email was updated. Your old address was told about the change.", { user ->
            currentPassword = ""
            onUser(user)
        }) {
            apiCall { updateEmail(ProfileEmailBody(email.trim(), currentPassword)) }
        }
    }

    /** Uploads the picked image (JPG, PNG or WEBP; the server checks the type and size). */
    fun uploadPhoto(uri: Uri, onUser: (User) -> Unit) {
        run("photo", "Your profile picture was updated.", onUser) {
            val part = withContext(Dispatchers.IO) { readPhoto(uri) }
            if (part == null) Outcome.Fail(0, "read_failed", "That image couldn't be read. Please choose another one.")
            else apiCall { uploadPhoto(part) }
        }
    }

    fun removePhoto(onUser: (User) -> Unit) =
        run("remove", "Your profile picture was removed.", onUser) { apiCall { removePhoto() } }

    private fun readPhoto(uri: Uri): MultipartBody.Part? = try {
        val resolver = getApplication<Application>().contentResolver
        var name = "photo.jpg"
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0)?.let { name = it }
        }
        val type = resolver.getType(uri) ?: "image/jpeg"
        // Profile pictures are small (2 MB by default), so reading it at once is fine.
        val bytes = resolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
        MultipartBody.Part.createFormData("photo", name, bytes.toRequestBody(type.toMediaType()))
    } catch (e: Exception) {
        null
    }

    /** On sign-out: forget everything. */
    fun reset() {
        openedFor = null; firstName = ""; middleName = ""; lastName = ""; email = ""; currentPassword = ""
        busy = null; message = null; error = null
    }
}
