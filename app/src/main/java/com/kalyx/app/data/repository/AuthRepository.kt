package com.kalyx.app.data.repository

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestore
import com.kalyx.app.data.model.User
import kotlinx.coroutines.tasks.await

class AuthRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    val currentUser: FirebaseUser?
        get() = auth.currentUser

    suspend fun signIn(email: String, password: String): Result<User> = runCatching {
        val result = auth.signInWithEmailAndPassword(email.trim(), password).await()
        val uid = result.user?.uid ?: error("Authentication failed.")
        val doc = firestore.collection("users").document(uid).get().await()
        doc.toObject(User::class.java) ?: User(uid = uid, email = email.trim())
    }

    suspend fun signUp(
        email: String,
        password: String,
        rawUsername: String,
        displayName: String
    ): Result<User> = runCatching {
        val cleanHandle = rawUsername.trim().lowercase().removePrefix("@")
        require(cleanHandle.matches(Regex("^[a-z0-9_]{3,20}$"))) {
            "Username must be 3–20 chars (letters, numbers, underscore)."
        }

        // Pre-check username availability before creating Auth account
        val usernameRef = firestore.collection("usernames").document(cleanHandle)
        val existing = usernameRef.get().await()
        if (existing.exists()) {
            error("@$cleanHandle is already taken.")
        }

        val authResult = auth.createUserWithEmailAndPassword(email.trim(), password).await()
        val uid = authResult.user?.uid ?: error("Could not create account.")

        val newUser = User(
            uid = uid,
            username = cleanHandle,
            displayName = displayName.trim().ifBlank { cleanHandle },
            email = email.trim(),
            accentHex = "#6366F1",
            createdAt = System.currentTimeMillis()
        )

        val userRef = firestore.collection("users").document(uid)

        // Atomic reservation of @username + user profile
        try {
            firestore.runTransaction { tx ->
                if (tx.get(usernameRef).exists()) {
                    throw IllegalStateException("@$cleanHandle is already taken.")
                }
                tx.set(usernameRef, mapOf("uid" to uid))
                tx.set(userRef, newUser)
            }.await()
        } catch (e: Exception) {
            // Roll back auth user if username claim lost a race
            authResult.user?.delete()?.await()
            throw e
        }

        newUser
    }

    fun signOut() {
        auth.signOut()
    }
}
