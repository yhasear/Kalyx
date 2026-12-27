package com.kalyx.app.data.notifications

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

class KalyxMessagingService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        saveTokenToFirestore(token)
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)

        val data = remoteMessage.data
        val type = data["type"] ?: "MESSAGE"
        val chatId = data["chatId"]
        val senderName = data["senderName"] ?: remoteMessage.notification?.title ?: "Kalyx"

        when (type) {
            "LIVE_AUDIO" -> {
                KalyxNotificationHelper.showNotification(
                    context = applicationContext,
                    notificationId = (chatId ?: "audio").hashCode(),
                    channelId = KalyxNotificationHelper.CHANNEL_LIVE_AUDIO,
                    title = senderName,
                    body = "Incoming Live Audio session",
                    chatId = chatId,
                    isCall = true
                )
            }
            else -> {
                val preview = data["preview"]
                    ?: remoteMessage.notification?.body
                    ?: "New encrypted signal"
                KalyxNotificationHelper.showNotification(
                    context = applicationContext,
                    notificationId = (chatId ?: System.currentTimeMillis().toString()).hashCode(),
                    channelId = KalyxNotificationHelper.CHANNEL_MESSAGES,
                    title = senderName,
                    body = preview,
                    chatId = chatId,
                    isCall = false
                )
            }
        }
    }

    companion object {
        /**
         * Call once after login / app startup to keep Firestore's fcmToken fresh.
         */
        fun syncCurrentToken() {
            val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
            FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
                if (!token.isNullOrBlank()) {
                    FirebaseFirestore.getInstance()
                        .collection("users")
                        .document(uid)
                        .update("fcmToken", token)
                }
            }
        }

        private fun saveTokenToFirestore(token: String) {
            val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
            FirebaseFirestore.getInstance()
                .collection("users")
                .document(uid)
                .update("fcmToken", token)
        }
    }
}
