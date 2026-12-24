package com.kalyx.app.data.repository

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.kalyx.app.data.model.Conversation
import com.kalyx.app.data.model.Message
import com.kalyx.app.data.model.User
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class ChatRepository(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    fun observeConversations(currentUid: String): Flow<List<Conversation>> = callbackFlow {
        val registration = firestore.collection("conversations")
            .whereArrayContains("participants", currentUid)
            .addSnapshotListener { snapshot, _ ->
                if (snapshot != null) {
                    val items = snapshot.documents
                        .mapNotNull { doc ->
                            doc.toObject(Conversation::class.java)?.copy(id = doc.id)
                        }
                        .sortedByDescending { it.updatedAt }
                    trySend(items)
                }
            }
        awaitClose { registration.remove() }
    }

    suspend fun getUser(uid: String): User? =
        firestore.collection("users").document(uid).get().await().toObject(User::class.java)

    suspend fun startConversationByUsername(
        currentUser: User,
        rawHandle: String
    ): Result<String> = runCatching {
        val cleanHandle = rawHandle.trim().lowercase().removePrefix("@")
        require(cleanHandle.isNotBlank()) { "Enter a @username." }
        require(cleanHandle != currentUser.username) { "You can't message yourself." }

        val usernameDoc = firestore.collection("usernames").document(cleanHandle).get().await()
        val peerUid = usernameDoc.getString("uid") ?: error("@$cleanHandle not found.")
        val peerUser = getUser(peerUid) ?: error("Could not load user profile.")

        // Deterministic chat ID so two users always share one conversation
        val sortedIds = listOf(currentUser.uid, peerUid).sorted()
        val chatId = "${sortedIds[0]}_${sortedIds[1]}"
        val chatRef = firestore.collection("conversations").document(chatId)

        if (!chatRef.get().await().exists()) {
            val conversation = Conversation(
                id = chatId,
                participants = sortedIds,
                participantNames = mapOf(
                    currentUser.uid to currentUser.displayName,
                    peerUser.uid to peerUser.displayName
                ),
                participantUsernames = mapOf(
                    currentUser.uid to currentUser.username,
                    peerUser.uid to peerUser.username
                ),
                lastMessage = "Channel opened",
                lastSenderId = currentUser.uid,
                updatedAt = System.currentTimeMillis(),
                unreadCount = mapOf(currentUser.uid to 0L, peerUser.uid to 0L)
            )
            chatRef.set(conversation).await()
        }
        chatId
    }

    fun observeMessages(chatId: String): Flow<List<Message>> = callbackFlow {
        val registration = firestore.collection("conversations")
            .document(chatId)
            .collection("messages")
            .orderBy("timestamp", Query.Direction.ASCENDING)
            .addSnapshotListener { snapshot, _ ->
                if (snapshot != null) {
                    val items = snapshot.documents.mapNotNull { doc ->
                        doc.toObject(Message::class.java)?.copy(id = doc.id)
                    }
                    trySend(items)
                }
            }
        awaitClose { registration.remove() }
    }

    suspend fun sendMessage(
        chatId: String,
        sender: User,
        peerUid: String,
        text: String
    ): Result<Unit> = runCatching {
        val trimmed = text.trim()
        require(trimmed.isNotEmpty())
        val now = System.currentTimeMillis()
        val chatRef = firestore.collection("conversations").document(chatId)
        val msgRef = chatRef.collection("messages").document()

        val message = Message(
            id = msgRef.id,
            senderId = sender.uid,
            senderName = sender.displayName,
            text = trimmed,
            type = "TEXT",
            timestamp = now
        )

        val batch = firestore.batch()
        batch.set(msgRef, message)
        batch.update(
            chatRef,
            mapOf(
                "lastMessage" to trimmed,
                "lastSenderId" to sender.uid,
                "updatedAt" to now,
                "unreadCount.$peerUid" to FieldValue.increment(1)
            )
        )
        batch.commit().await()
    }

    suspend fun clearUnread(chatId: String, uid: String) {
        runCatching {
            firestore.collection("conversations")
                .document(chatId)
                .update("unreadCount.$uid", 0L)
                .await()
        }
    }
}
