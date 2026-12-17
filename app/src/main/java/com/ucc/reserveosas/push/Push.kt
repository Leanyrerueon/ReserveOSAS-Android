package com.ucc.reserveosas.push

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import com.ucc.reserveosas.Api
import com.ucc.reserveosas.MainActivity
import com.ucc.reserveosas.Outcome
import com.ucc.reserveosas.R
import com.ucc.reserveosas.apiCall
import com.ucc.reserveosas.model.DeviceBody
import com.ucc.reserveosas.model.DeviceTokenBody
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Push notifications (screen 10). Firebase is set up only when app/google-services.json was present at
 * build time (see app/build.gradle.kts); otherwise everything here quietly does nothing and the app
 * relies on refreshing the unread counts when it comes back to the front, as before.
 */
object Push {
    const val CHANNEL_ID = "updates"
    /** Intent extras for a tapped notification (also the keys of the server's `data`). */
    const val EXTRA_OPEN = "open"
    const val EXTRA_REF = "ref"

    fun isAvailable(context: Context): Boolean = FirebaseApp.getApps(context).isNotEmpty()

    /** The notification channel (Android 8+). Safe to call many times. */
    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channel = NotificationChannel(CHANNEL_ID, "Request updates", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "Reviews, approvals, reschedules, reminders and OSAS notices"
        }
        context.getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
    }

    private suspend fun firebaseToken(): String? = suspendCancellableCoroutine { cont ->
        FirebaseMessaging.getInstance().token.addOnCompleteListener { task ->
            cont.resume(if (task.isSuccessful) task.result else null)
        }
    }

    /** Sends this phone's token to the server for the signed-in user. Call after sign-in and on app start. */
    suspend fun register(context: Context, deviceName: String? = null, token: String? = null) {
        if (!isAvailable(context) || Api.token == null) return
        val t = token ?: firebaseToken() ?: return
        apiCall { registerDevice(DeviceBody(t, device_name = deviceName)) }
    }

    /** Before signing out: this phone stops getting this user's notifications. Best effort. */
    suspend fun unregister(context: Context) {
        if (!isAvailable(context) || Api.token == null) return
        val t = firebaseToken() ?: return
        val r = apiCall { unregisterDevice(DeviceTokenBody(t)) }
        if (r is Outcome.Fail) return   // The server also ignores tokens of ended sign-ins.
    }

    /** Shows a notification (used while the app is open; in the background Android shows it itself). */
    fun show(context: Context, title: String, body: String, ref: String?) {
        createChannel(context)
        val intent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .putExtra(EXTRA_OPEN, "notifications")
            .apply { if (ref != null) putExtra(EXTRA_REF, ref) }
        val pending = PendingIntent.getActivity(
            context, (ref ?: title).hashCode(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify((System.currentTimeMillis() % Int.MAX_VALUE).toInt(), n)
        } catch (e: SecurityException) {
            // Notifications not allowed (Android 13+ permission declined): the in-app list still has it.
        }
    }
}
