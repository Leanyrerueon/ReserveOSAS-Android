package com.ucc.reserveosas.push

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.ucc.reserveosas.Api
import com.ucc.reserveosas.session.TokenStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Receives push messages while the app is open (in the background Android shows them itself, from the
 * message's `notification` part) and new Firebase tokens (sent to the server if someone is signed in).
 */
class ReserveMessagingService : FirebaseMessagingService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        scope.launch {
            // The service can run without the app: take the saved sign-in if the app hasn't loaded it.
            if (Api.token == null) Api.token = TokenStore(applicationContext).load()?.token
            Push.register(applicationContext, token = token)
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val title = message.notification?.title ?: message.data["title"] ?: "ReserveOSAS"
        val body = message.notification?.body ?: message.data["body"] ?: return
        Push.show(applicationContext, title, body, message.data[Push.EXTRA_REF])
    }
}
