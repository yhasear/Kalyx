package com.kalyx.app.ui.vault

import androidx.lifecycle.ViewModel
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.kalyx.app.data.model.VaultFilter
import com.kalyx.app.data.model.VaultItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class VaultUiState(
    val items: List<VaultItem> = emptyList(),
    val selectedFilter: VaultFilter = VaultFilter.ALL,
    val isLoading: Boolean = true,
    val error: String? = null
) {
    val filteredItems: List<VaultItem>
        get() = items.filter { it.matches(selectedFilter) }
}

class VaultViewModel : ViewModel() {

    private val auth = FirebaseAuth.getInstance()
    private val db = FirebaseFirestore.getInstance()

    private val _uiState = MutableStateFlow(VaultUiState())
    val uiState: StateFlow<VaultUiState> = _uiState.asStateFlow()

    private var registration: ListenerRegistration? = null

    init {
        listenToBookmarks()
    }

    private fun listenToBookmarks() {
        val uid = auth.currentUser?.uid
        if (uid == null) {
            _uiState.update { it.copy(isLoading = false, error = "Not signed in.") }
            return
        }

        registration?.remove()
        registration = db.collection("users")
            .document(uid)
            .collection("bookmarks")
            .orderBy("savedAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    _uiState.update {
                        it.copy(isLoading = false, error = error.localizedMessage ?: "Failed to load Vault.")
                    }
                    return@addSnapshotListener
                }

                val list = snapshot?.documents?.map { doc ->
                    VaultItem(
                        id = doc.id,
                        chatId = doc.getString("chatId").orEmpty(),
                        messageId = doc.getString("messageId").orEmpty(),
                        parentThreadId = doc.getString("parentThreadId"),
                        peerUid = doc.getString("peerUid").orEmpty(),
                        peerName = doc.getString("peerName").orEmpty(),
                        peerUsername = doc.getString("peerUsername").orEmpty(),
                        senderName = doc.getString("senderName").orEmpty(),
                        type = doc.getString("type") ?: "TEXT",
                        text = doc.getString("text").orEmpty(),
                        savedAt = doc.getTimestamp("savedAt")
                    )
                }.orEmpty()

                _uiState.update {
                    it.copy(items = list, isLoading = false, error = null)
                }
            }
    }

    fun selectFilter(filter: VaultFilter) {
        _uiState.update { it.copy(selectedFilter = filter) }
    }

    fun removeBookmark(bookmarkId: String) {
        val uid = auth.currentUser?.uid ?: return
        db.collection("users")
            .document(uid)
            .collection("bookmarks")
            .document(bookmarkId)
            .delete()
    }

    override fun onCleared() {
        registration?.remove()
        super.onCleared()
    }
}
