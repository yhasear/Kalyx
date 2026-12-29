package com.kalyx.app.data.repository

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.kalyx.app.data.model.Story
import com.kalyx.app.data.model.User
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class StoryRepository(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    private val collection = firestore.collection("stories")

    fun observeActiveStories(): Flow<List<Story>> = callbackFlow {
        val now = System.currentTimeMillis()
        val reg = collection
            .whereGreaterThan("expiresAt", now)
            .addSnapshotListener { snap, _ ->
                if (snap != null) {
                    val currentNow = System.currentTimeMillis()
                    val active = snap.documents
                        .mapNotNull { it.toObject(Story::class.java)?.copy(id = it.id) }
                        .filter { it.expiresAt > currentNow }
                        .sortedByDescending { it.createdAt }
                    trySend(active)
                }
            }
        awaitClose { reg.remove() }
    }

    suspend fun postStory(
        author: User,
        mediaUrl: String,
        caption: String = ""
    ): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        val ref = collection.document()
        val story = Story(
            id = ref.id,
            authorUid = author.uid,
            authorName = author.displayName,
            authorUsername = author.username,
            authorAvatarUrl = author.avatarUrl,
            mediaUrl = mediaUrl,
            caption = caption.trim(),
            createdAt = now,
            expiresAt = now + 24L * 60L * 60L * 1000L, // 24 hours
            viewers = listOf(author.uid)
        )
        ref.set(story).await()
    }

    suspend fun markViewed(storyId: String, uid: String) {
        if (storyId.isBlank() || uid.isBlank()) return
        runCatching {
            collection.document(storyId)
                .update("viewers", FieldValue.arrayUnion(uid))
                .await()
        }
    }

    suspend fun deleteStory(storyId: String) {
        if (storyId.isBlank()) return
        runCatching {
            collection.document(storyId).delete().await()
        }
    }
}
