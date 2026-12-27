package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.friendlyFirestoreMessage
import com.example.data.ProEditorRepository
import com.example.model.AppNotification
import com.example.model.ColorGradeState
import com.example.model.ColorPreset
import com.example.model.CommunityPost
import com.example.model.DirectMessage
import com.example.model.EditorProject
import com.example.model.ModerationReport
import com.example.model.PostComment
import com.example.model.StudioConfig
import com.example.model.UserProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface CloudUiState<out T> {
    data object Loading : CloudUiState<Nothing>
    data class Success<T>(val data: T) : CloudUiState<T>
    data class Error(val message: String) : CloudUiState<Nothing>
}

class CloudStudioViewModel(
    private val repository: ProEditorRepository,
    val currentUserId: String,
    val defaultDisplayName: String,
    val defaultEmail: String,
    val adminAccess: Boolean
) : ViewModel() {

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    init {
        viewModelScope.launch {
            val handleBase = defaultEmail.substringBefore("@").ifBlank { "creator_${currentUserId.take(5)}" }
            repository.ensureUserProfile(defaultDisplayName.ifBlank { "Creator" }, handleBase)
        }
    }

    private fun <T> Flow<T>.asCloudState(fallbackMsg: String): StateFlow<CloudUiState<T>> =
        map<T, CloudUiState<T>> { CloudUiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                emit(CloudUiState.Error(friendlyFirestoreMessage(rootError, fallbackMsg)))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = CloudUiState.Loading
            )

    val profileState: StateFlow<CloudUiState<UserProfile?>> =
        repository.observeProfile().asCloudState("Unable to load profile.")

    val projectsState: StateFlow<CloudUiState<List<EditorProject>>> =
        repository.observeProjects().asCloudState("Unable to load cloud projects.")

    val presetsState: StateFlow<CloudUiState<List<ColorPreset>>> =
        repository.observePresets().asCloudState("Unable to load saved presets.")

    val communityPostsState: StateFlow<CloudUiState<List<CommunityPost>>> =
        repository.observeCommunityPosts().asCloudState("Unable to load community feed.")

    val messagesState: StateFlow<CloudUiState<List<DirectMessage>>> =
        repository.observeMessages().asCloudState("Unable to load messages.")

    val notificationsState: StateFlow<CloudUiState<List<AppNotification>>> =
        repository.observeNotifications().asCloudState("Unable to load notifications.")

    val studioConfigState: StateFlow<CloudUiState<StudioConfig?>> =
        repository.observeStudioConfig().asCloudState("Using default studio config.")

    val adminReportsState: StateFlow<CloudUiState<List<ModerationReport>>> =
        if (adminAccess) {
            repository.observeAllReportsForAdmin().asCloudState("Unable to load reports.")
        } else {
            MutableStateFlow(CloudUiState.Success(emptyList()))
        }

    val adminUsersState: StateFlow<CloudUiState<List<UserProfile>>> =
        if (adminAccess) {
            repository.observeAllUsersForAdmin().asCloudState("Unable to load users.")
        } else {
            MutableStateFlow(CloudUiState.Success(emptyList()))
        }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun saveProject(
        existingId: String?,
        title: String,
        projectType: String,
        aspectRatio: String,
        durationMs: Long,
        clipCount: Long,
        mediaUri: String,
        adjustmentsSummary: String,
        watermarkEnabled: Boolean
    ) {
        viewModelScope.launch {
            val res = repository.saveProject(
                existingId = existingId,
                title = title,
                projectType = projectType,
                aspectRatio = aspectRatio,
                durationMs = durationMs,
                clipCount = clipCount,
                mediaUri = mediaUri,
                accentHex = if (projectType == "PHOTO") "#38BDF8" else "#8B6BFF",
                adjustmentsSummary = adjustmentsSummary,
                watermarkEnabled = watermarkEnabled
            )
            _toastMessage.value = res.fold(
                onSuccess = { "Project auto-saved to cloud" },
                onFailure = { friendlyFirestoreMessage(it, "Could not save project.") }
            )
        }
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            val res = repository.deleteProject(projectId)
            _toastMessage.value = res.fold(
                onSuccess = { "Project deleted" },
                onFailure = { friendlyFirestoreMessage(it, "Could not delete project.") }
            )
        }
    }

    fun saveColorPreset(name: String, grade: ColorGradeState) {
        viewModelScope.launch {
            val res = repository.saveColorPreset(name, grade)
            _toastMessage.value = res.fold(
                onSuccess = { "Saved custom preset \"$name\"" },
                onFailure = { friendlyFirestoreMessage(it, "Could not save preset.") }
            )
        }
    }

    fun updateProfile(displayName: String, handle: String, bio: String, watermarkEnabled: Boolean) {
        viewModelScope.launch {
            val res = repository.updateProfile(displayName, handle, bio, watermarkEnabled)
            _toastMessage.value = res.fold(
                onSuccess = { "Profile updated" },
                onFailure = { friendlyFirestoreMessage(it, "Could not update profile.") }
            )
        }
    }

    fun consumeCreditIfAvailable() {
        val credits = (profileState.value as? CloudUiState.Success)?.data?.aiCredits ?: return
        if (credits > 0L) {
            viewModelScope.launch { repository.consumeAiCredit(credits) }
        }
    }

    fun publishPost(title: String, caption: String, mediaType: String, aspectRatio: String, filterUsed: String) {
        val profileName = (profileState.value as? CloudUiState.Success)?.data?.displayName
            ?: defaultDisplayName.ifBlank { "Creator" }
        viewModelScope.launch {
            val res = repository.publishCommunityPost(profileName, title, caption, mediaType, aspectRatio, filterUsed)
            _toastMessage.value = res.fold(
                onSuccess = { "Published to Creator Community!" },
                onFailure = { friendlyFirestoreMessage(it, "Failed to publish post.") }
            )
        }
    }

    fun likePost(postId: String) {
        viewModelScope.launch { repository.likePost(postId) }
    }

    fun observeComments(postId: String): Flow<List<PostComment>> = repository.observeComments(postId)

    fun addComment(postId: String, body: String) {
        val profileName = (profileState.value as? CloudUiState.Success)?.data?.displayName
            ?: defaultDisplayName.ifBlank { "Creator" }
        viewModelScope.launch {
            val res = repository.addComment(postId, profileName, body)
            if (res.isFailure) {
                _toastMessage.value = friendlyFirestoreMessage(res.exceptionOrNull()!!, "Comment failed.")
            }
        }
    }

    fun sendMessage(recipientId: String, body: String) {
        val profileName = (profileState.value as? CloudUiState.Success)?.data?.displayName
            ?: defaultDisplayName.ifBlank { "Creator" }
        viewModelScope.launch {
            val res = repository.sendMessage(profileName, recipientId, body)
            _toastMessage.value = res.fold(
                onSuccess = { "Message sent" },
                onFailure = { friendlyFirestoreMessage(it, "Failed to send message.") }
            )
        }
    }

    fun addExportNotification(message: String) {
        viewModelScope.launch {
            repository.addLocalNotification("Export Complete", message, "EXPORT")
        }
    }

    fun submitReport(targetId: String, targetType: String, reason: String) {
        viewModelScope.launch {
            val res = repository.submitReport(targetId, targetType, reason)
            _toastMessage.value = res.fold(
                onSuccess = { "Report submitted for admin review" },
                onFailure = { friendlyFirestoreMessage(it, "Could not submit report.") }
            )
        }
    }

    fun resolveReportAsAdmin(reportId: String, status: String) {
        if (!adminAccess) return
        viewModelScope.launch {
            val res = repository.resolveReportAsAdmin(reportId, status)
            _toastMessage.value = res.fold(
                onSuccess = { "Report marked $status" },
                onFailure = { friendlyFirestoreMessage(it, "Admin action failed.") }
            )
        }
    }

    fun updateStudioConfigAsAdmin(announcement: String, featuredTitle: String, watermarkText: String) {
        if (!adminAccess) return
        viewModelScope.launch {
            val res = repository.updateStudioConfigAsAdmin(announcement, featuredTitle, watermarkText)
            _toastMessage.value = res.fold(
                onSuccess = { "Studio settings updated" },
                onFailure = { friendlyFirestoreMessage(it, "Admin config update failed.") }
            )
        }
    }

    companion object {
        fun factory(
            repository: ProEditorRepository,
            uid: String,
            displayName: String,
            email: String,
            adminAccess: Boolean
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                CloudStudioViewModel(repository, uid, displayName, email, adminAccess)
            }
        }
    }
}
