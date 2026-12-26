package com.kalyx.app.data.repository

import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ServerValue
import com.google.firebase.database.ValueEventListener
import com.kalyx.app.data.model.LiveDraft
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

data class PresenceStatus(
    val online: Boolean = false,
    val lastSeen: Long = 0L
)

class LiveModeRepository(
    private val db: FirebaseDatabase = FirebaseDatabase.getInstance()
) {
    fun setOnline(uid: String) {
        if (uid.isBlank()) return
        val presenceRef = db.getReference("presence").child(uid)
        val connectedRef = db.getReference(".info/connected")

        connectedRef.addValueEventListener(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val connected = snapshot.getValue(Boolean::class.java) ?: false
                if (connected) {
                    presenceRef.onDisconnect().setValue(
                        mapOf("online" to false, "lastSeen" to ServerValue.TIMESTAMP)
                    )
                    presenceRef.setValue(
                        mapOf("online" to true, "lastSeen" to ServerValue.TIMESTAMP)
                    )
                }
            }

            override fun onCancelled(error: DatabaseError) = Unit
        })
    }

    fun setOffline(uid: String) {
        if (uid.isBlank()) return
        db.getReference("presence").child(uid).setValue(
            mapOf("online" to false, "lastSeen" to ServerValue.TIMESTAMP)
        )
    }

    fun observePresence(uid: String): Flow<Boolean> = callbackFlow {
        val ref = db.getReference("presence").child(uid).child("online")
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                trySend(snapshot.getValue(Boolean::class.java) ?: false)
            }

            override fun onCancelled(error: DatabaseError) = Unit
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    fun observePresenceStatus(uid: String): Flow<PresenceStatus> = callbackFlow {
        val ref = db.getReference("presence").child(uid)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val online = snapshot.child("online").getValue(Boolean::class.java) ?: false
                val lastSeen = snapshot.child("lastSeen").getValue(Long::class.java) ?: 0L
                trySend(PresenceStatus(online = online, lastSeen = lastSeen))
            }

            override fun onCancelled(error: DatabaseError) = Unit
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    fun updateLiveDraft(chatId: String, uid: String, active: Boolean, draft: String) {
        val ref = db.getReference("live_mode").child(chatId).child(uid)
        if (!active) {
            ref.removeValue()
        } else {
            ref.setValue(
                mapOf(
                    "active" to true,
                    "draft" to draft,
                    "updatedAt" to ServerValue.TIMESTAMP
                )
            )
        }
    }

    fun observePeerLiveDraft(chatId: String, peerUid: String): Flow<LiveDraft> = callbackFlow {
        val ref = db.getReference("live_mode").child(chatId).child(peerUid)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val draft = snapshot.getValue(LiveDraft::class.java) ?: LiveDraft()
                trySend(draft)
            }

            override fun onCancelled(error: DatabaseError) = Unit
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }
}
