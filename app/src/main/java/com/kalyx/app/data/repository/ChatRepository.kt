package com.kalyx.app.data.repository

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.kalyx.app.data.PushRelay
import com.kalyx.app.data.model.Conversation
import com.kalyx.app.data.model.Message
import com.kalyx.app.data.model.User
import com.kalyx.app.data.model.VaultBookmark
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class ChatRepository(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    private suspend fun resolveRecipients(chatId: String, senderUid: String, peerUid: String): List<String> {
        if (peerUid.isNotBlank()) return listOf(peerUid)
        return runCatching {
            val doc = firestore.collection("conversations").document(chatId).get().await()
            val participants = doc.get("participants") as? List<*> ?: emptyList<Any>()
            participants.filterIsInstance<String>().filter { it != senderUid }
        }.getOrDefault(emptyList())
    }

    private suspend fun notifyRecipients(
        recipientUids: List<String>,
        senderName: String,
        messagePreview: String,
        chatId: String
    ) {
        recipientUids.forEach { uid ->
            runCatching {
                val fcmToken = firestore.collection("users")
                    .document(uid)
                    .get()
                    .await()
                    .getString("fcmToken")
                    .orEmpty()

                if (fcmToken.isNotBlank()) {
                    PushRelay.sendMessagePush(
                        recipientToken = fcmToken,
                        senderName = senderName,
                        messagePreview = messagePreview,
                        chatId = chatId
                    )
                }
            }
        }
    }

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

    suspend fun createGroup(
        currentUser: User,
        groupName: String,
        rawHandles: String
    ): Result<String> = runCatching {
        val cleanName = groupName.trim()
        require(cleanName.isNotBlank()) { "Enter a group name." }

        val handles = rawHandles
            .split(",", " ", "\n")
            .map { it.trim().lowercase().removePrefix("@") }
            .filter { it.isNotBlank() && it != currentUser.username }
            .distinct()

        require(handles.isNotEmpty()) { "Add at least one @username." }

        val participantNames = mutableMapOf(currentUser.uid to currentUser.displayName)
        val participantUsernames = mutableMapOf(currentUser.uid to currentUser.username)
        val participantUids = mutableListOf(currentUser.uid)

        for (handle in handles) {
            val doc = firestore.collection("usernames").document(handle).get().await()
            val uid = doc.getString("uid") ?: error("@$handle not found.")
            if (uid !in participantUids) {
                val user = getUser(uid) ?: error("Could not load @$handle.")
                participantUids.add(uid)
                participantNames[uid] = user.displayName
                participantUsernames[uid] = user.username
            }
        }

        require(participantUids.size >= 2) { "Add at least one valid member." }

        val chatRef = firestore.collection("conversations").document()
        val conversation = Conversation(
            id = chatRef.id,
            participants = participantUids,
            participantNames = participantNames,
            participantUsernames = participantUsernames,
            lastMessage = "${currentUser.displayName} created the group",
            lastSenderId = currentUser.uid,
            updatedAt = System.currentTimeMillis(),
            unreadCount = participantUids.associateWith { 0L },
            isGroup = true,
            groupName = cleanName,
            admins = listOf(currentUser.uid)
        )
        chatRef.set(conversation).await()
        chatRef.id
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
        text: String,
        replyTo: Message? = null,
        parentThreadId: String? = null,
        disappearDurationMs: Long? = null
    ): Result<Unit> = runCatching {
        val trimmed = text.trim()
        require(trimmed.isNotEmpty())
        val now = System.currentTimeMillis()
        val expiresAt = disappearDurationMs?.let { now + it }
        val chatRef = firestore.collection("conversations").document(chatId)
        val msgRef = chatRef.collection("messages").document()
        val recipients = resolveRecipients(chatId, sender.uid, peerUid)

        val message = Message(
            id = msgRef.id,
            senderId = sender.uid,
            senderName = sender.displayName,
            text = trimmed,
            type = "TEXT",
            timestamp = now,
            replyToId = replyTo?.id,
            replyToSender = replyTo?.senderName,
            replyToPreview = replyTo?.text?.take(80),
            parentThreadId = parentThreadId,
            readBy = listOf(sender.uid),
            expiresAt = expiresAt
        )

        val preview = if (parentThreadId != null) "↳ $trimmed" else trimmed
        val updates = mutableMapOf<String, Any>(
            "lastMessage" to preview,
            "lastSenderId" to sender.uid,
            "updatedAt" to now
        )
        recipients.forEach { uid -> updates["unreadCount.$uid"] = FieldValue.increment(1) }

        val batch = firestore.batch()
        batch.set(msgRef, message)
        batch.update(chatRef, updates)
        batch.commit().await()
        notifyRecipients(recipients, sender.displayName, preview, chatId)
    }

    suspend fun sendPoll(
        chatId: String,
        sender: User,
        peerUid: String,
        question: String,
        options: List<String>
    ): Result<Unit> = runCatching {
        val cleanQuestion = question.trim()
        val cleanOptions = options.map { it.trim() }.filter { it.isNotEmpty() }.take(5)
        require(cleanQuestion.isNotEmpty() && cleanOptions.size >= 2)

        val now = System.currentTimeMillis()
        val chatRef = firestore.collection("conversations").document(chatId)
        val msgRef = chatRef.collection("messages").document()
        val preview = "Poll: $cleanQuestion"
        val recipients = resolveRecipients(chatId, sender.uid, peerUid)

        val message = Message(
            id = msgRef.id,
            senderId = sender.uid,
            senderName = sender.displayName,
            text = cleanQuestion,
            type = "POLL",
            timestamp = now,
            pollOptions = cleanOptions,
            readBy = listOf(sender.uid)
        )

        val updates = mutableMapOf<String, Any>(
            "lastMessage" to preview,
            "lastSenderId" to sender.uid,
            "updatedAt" to now
        )
        recipients.forEach { uid -> updates["unreadCount.$uid"] = FieldValue.increment(1) }

        val batch = firestore.batch()
        batch.set(msgRef, message)
        batch.update(chatRef, updates)
        batch.commit().await()
        notifyRecipients(recipients, sender.displayName, preview, chatId)
    }

    suspend fun votePoll(
        chatId: String,
        messageId: String,
        optionIndex: Int,
        uid: String,
        currentlyVoted: Boolean
    ): Result<Unit> = runCatching {
        val ref = firestore.collection("conversations")
            .document(chatId)
            .collection("messages")
            .document(messageId)

        val op = if (currentlyVoted) FieldValue.arrayRemove(uid) else FieldValue.arrayUnion(uid)
        ref.update("pollVotes.$optionIndex", op).await()
    }

    suspend fun sendChecklist(
        chatId: String,
        sender: User,
        peerUid: String,
        title: String,
        items: List<String>
    ): Result<Unit> = runCatching {
        val cleanTitle = title.trim().ifEmpty { "Checklist" }
        val cleanItems = items.map { it.trim() }.filter { it.isNotEmpty() }.take(10)
        require(cleanItems.isNotEmpty())

        val now = System.currentTimeMillis()
        val chatRef = firestore.collection("conversations").document(chatId)
        val msgRef = chatRef.collection("messages").document()
        val preview = "Checklist: $cleanTitle"
        val recipients = resolveRecipients(chatId, sender.uid, peerUid)

        val message = Message(
            id = msgRef.id,
            senderId = sender.uid,
            senderName = sender.displayName,
            text = cleanTitle,
            type = "CHECKLIST",
            timestamp = now,
            checklistItems = cleanItems,
            readBy = listOf(sender.uid)
        )

        val updates = mutableMapOf<String, Any>(
            "lastMessage" to preview,
            "lastSenderId" to sender.uid,
            "updatedAt" to now
        )
        recipients.forEach { uid -> updates["unreadCount.$uid"] = FieldValue.increment(1) }

        val batch = firestore.batch()
        batch.set(msgRef, message)
        batch.update(chatRef, updates)
        batch.commit().await()
        notifyRecipients(recipients, sender.displayName, preview, chatId)
    }

    suspend fun sendVoiceNote(
        chatId: String,
        sender: User,
        peerUid: String,
        audioUrl: String,
        durationMs: Long,
        waveform: List<Float>,
        disappearDurationMs: Long? = null
    ): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        val expiresAt = disappearDurationMs?.let { now + it }
        val chatRef = firestore.collection("conversations").document(chatId)
        val msgRef = chatRef.collection("messages").document()
        val recipients = resolveRecipients(chatId, sender.uid, peerUid)

        val message = Message(
            id = msgRef.id,
            senderId = sender.uid,
            senderName = sender.displayName,
            text = "Voice note",
            type = "VOICE",
            timestamp = now,
            readBy = listOf(sender.uid),
            expiresAt = expiresAt,
            audioUrl = audioUrl,
            audioDurationMs = durationMs,
            waveform = waveform
        )

        val updates = mutableMapOf<String, Any>(
            "lastMessage" to "Voice note",
            "lastSenderId" to sender.uid,
            "updatedAt" to now
        )
        recipients.forEach { uid -> updates["unreadCount.$uid"] = FieldValue.increment(1) }

        val batch = firestore.batch()
        batch.set(msgRef, message)
        batch.update(chatRef, updates)
        batch.commit().await()
        notifyRecipients(recipients, sender.displayName, "Voice note", chatId)
    }

    suspend fun sendImage(
        chatId: String,
        sender: User,
        peerUid: String,
        imageUrl: String,
        caption: String? = null,
        disappearDurationMs: Long? = null
    ): Result<Unit> = runCatching {
        val cleanCaption = caption?.trim()?.takeIf { it.isNotEmpty() }
        val now = System.currentTimeMillis()
        val expiresAt = disappearDurationMs?.let { now + it }
        val chatRef = firestore.collection("conversations").document(chatId)
        val msgRef = chatRef.collection("messages").document()
        val preview = cleanCaption?.let { "Photo: $it" } ?: "Photo"
        val recipients = resolveRecipients(chatId, sender.uid, peerUid)

        val message = Message(
            id = msgRef.id,
            senderId = sender.uid,
            senderName = sender.displayName,
            text = cleanCaption ?: "Photo",
            type = "IMAGE",
            timestamp = now,
            readBy = listOf(sender.uid),
            expiresAt = expiresAt,
            imageUrl = imageUrl,
            imageCaption = cleanCaption
        )

        val updates = mutableMapOf<String, Any>(
            "lastMessage" to preview,
            "lastSenderId" to sender.uid,
            "updatedAt" to now
        )
        recipients.forEach { uid -> updates["unreadCount.$uid"] = FieldValue.increment(1) }

        val batch = firestore.batch()
        batch.set(msgRef, message)
        batch.update(chatRef, updates)
        batch.commit().await()
        notifyRecipients(recipients, sender.displayName, preview, chatId)
    }

    suspend fun toggleChecklistItem(
        chatId: String,
        messageId: String,
        itemIndex: Int,
        newDoneState: Boolean
    ): Result<Unit> = runCatching {
        firestore.collection("conversations")
            .document(chatId)
            .collection("messages")
            .document(messageId)
            .update("checklistDone.$itemIndex", newDoneState)
            .await()
    }

    suspend fun toggleReaction(
        chatId: String,
        messageId: String,
        emoji: String,
        uid: String,
        currentlyReacted: Boolean
    ): Result<Unit> = runCatching {
        val ref = firestore.collection("conversations")
            .document(chatId)
            .collection("messages")
            .document(messageId)

        val op = if (currentlyReacted) FieldValue.arrayRemove(uid) else FieldValue.arrayUnion(uid)
        ref.update("reactions.$emoji", op).await()
    }

    suspend fun editMessage(
        chatId: String,
        messageId: String,
        newText: String,
        isLastMessage: Boolean
    ): Result<Unit> = runCatching {
        val trimmed = newText.trim()
        require(trimmed.isNotEmpty())
        val now = System.currentTimeMillis()
        val chatRef = firestore.collection("conversations").document(chatId)
        val msgRef = chatRef.collection("messages").document(messageId)

        val batch = firestore.batch()
        batch.update(msgRef, mapOf("text" to trimmed, "editedAt" to now))
        if (isLastMessage) {
            batch.update(chatRef, "lastMessage", trimmed)
        }
        batch.commit().await()
    }

    suspend fun deleteMessageForBoth(
        chatId: String,
        messageId: String,
        isLastMessage: Boolean
    ): Result<Unit> = runCatching {
        val chatRef = firestore.collection("conversations").document(chatId)
        val msgRef = chatRef.collection("messages").document(messageId)

        val batch = firestore.batch()
        batch.update(
            msgRef,
            mapOf(
                "text" to "",
                "deleted" to true,
                "editedAt" to System.currentTimeMillis()
            )
        )
        if (isLastMessage) {
            batch.update(chatRef, "lastMessage", "Message deleted")
        }
        batch.commit().await()
    }

    suspend fun toggleBookmark(
        uid: String,
        chatId: String,
        peerUid: String,
        peerName: String,
        peerUsername: String,
        message: Message,
        currentlySaved: Boolean
    ): Result<Unit> = runCatching {
        val vaultId = "${chatId}_${message.id}"
        val ref = firestore.collection("users").document(uid)
            .collection("vault").document(vaultId)

        if (currentlySaved) {
            ref.delete().await()
        } else {
            val item = VaultBookmark(
                id = vaultId,
                chatId = chatId,
                messageId = message.id,
                parentThreadId = message.parentThreadId,
                peerUid = peerUid,
                peerName = peerName,
                peerUsername = peerUsername,
                senderName = message.senderName,
                type = message.type,
                text = message.text,
                savedAt = System.currentTimeMillis()
            )
            ref.set(item).await()
        }
    }

    fun observeBookmarkedIds(uid: String, chatId: String): Flow<Set<String>> = callbackFlow {
        val reg = firestore.collection("users").document(uid)
            .collection("vault")
            .whereEqualTo("chatId", chatId)
            .addSnapshotListener { snap, _ ->
                if (snap != null) {
                    trySend(snap.documents.mapNotNull { it.getString("messageId") }.toSet())
                }
            }
        awaitClose { reg.remove() }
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
