package com.example.data

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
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
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class ProEditorRepository(private val db: FirebaseFirestore) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to sync cloud data.")
    }

    private fun handleStreamError(error: Throwable, uid: String, op: OperationType, path: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
    }

    suspend fun ensureUserProfile(defaultName: String, defaultHandle: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val safeName = defaultName.trim().ifBlank { "Creator" }.take(60)
                val safeHandle = defaultHandle.trim().lowercase()
                    .replace(Regex("[^a-z0-9_]"), "_")
                    .ifBlank { "creator_${uid.take(5)}" }
                    .take(40)
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "handle" to safeHandle,
                    "bio" to "Creating cinematic edits with Pro Editor by Yaseen Edits.",
                    "membershipTier" to "FREE",
                    "aiCredits" to 25L,
                    "followersCount" to 0L,
                    "followingCount" to 0L,
                    "postsCount" to 0L,
                    "watermarkEnabled" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeProfile(): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snap ->
                    snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    handleStreamError(error, uid, OperationType.GET, path)
                    throw error
                }
        )
    }

    suspend fun updateProfile(
        displayName: String,
        handle: String,
        bio: String,
        watermarkEnabled: Boolean
    ): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            path = docRef.path
            docRef.update(
                mapOf(
                    "displayName" to displayName.trim().ifBlank { "Creator" }.take(60),
                    "handle" to handle.trim().lowercase().replace(Regex("[^a-z0-9_]"), "_").take(40).ifBlank { "creator" },
                    "bio" to bio.trim().take(240),
                    "watermarkEnabled" to watermarkEnabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun consumeAiCredit(currentCredits: Long): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            path = docRef.path
            val nextCredits = (currentCredits - 1L).coerceAtLeast(0L)
            docRef.update(
                mapOf(
                    "aiCredits" to nextCredits,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeProjects(): Flow<List<EditorProject>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/projects"
        emitAll(
            db.collection("users").document(uid).collection("projects")
                .snapshots()
                .map { snap ->
                    snap.toObjects(EditorProject::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    handleStreamError(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun saveProject(
        existingId: String?,
        title: String,
        projectType: String,
        aspectRatio: String,
        durationMs: Long,
        clipCount: Long,
        mediaUri: String,
        accentHex: String,
        adjustmentsSummary: String,
        watermarkEnabled: Boolean
    ): Result<String> {
        var path = "users/unknown/projects"
        return try {
            val uid = requireUserId()
            val collection = db.collection("users").document(uid).collection("projects")
            val docRef = if (!existingId.isNullOrBlank()) collection.document(existingId) else collection.document()
            path = docRef.path
            val safeTitle = title.trim().ifBlank { "Untitled Edit" }.take(100)
            val safeRatio = if (aspectRatio in listOf("9:16", "16:9", "1:1", "4:5", "3:4")) aspectRatio else "9:16"
            val safeType = if (projectType == "PHOTO") "PHOTO" else "VIDEO"
            if (!existingId.isNullOrBlank()) {
                val snap = docRef.get().await()
                if (snap.exists()) {
                    docRef.update(
                        mapOf(
                            "title" to safeTitle,
                            "projectType" to safeType,
                            "aspectRatio" to safeRatio,
                            "durationMs" to durationMs.coerceIn(0L, 36_000_000L),
                            "clipCount" to clipCount.coerceIn(0L, 500L),
                            "mediaUri" to mediaUri.take(1000),
                            "accentHex" to accentHex.take(20),
                            "adjustmentsSummary" to adjustmentsSummary.take(300),
                            "watermarkEnabled" to watermarkEnabled,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                    return Result.success(docRef.id)
                }
            }
            val payload = mapOf(
                "userId" to uid,
                "title" to safeTitle,
                "projectType" to safeType,
                "aspectRatio" to safeRatio,
                "durationMs" to durationMs.coerceIn(0L, 36_000_000L),
                "clipCount" to clipCount.coerceIn(0L, 500L),
                "mediaUri" to mediaUri.take(1000),
                "accentHex" to accentHex.take(20),
                "adjustmentsSummary" to adjustmentsSummary.take(300),
                "watermarkEnabled" to watermarkEnabled,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteProject(projectId: String): Result<Unit> {
        var path = "users/unknown/projects/$projectId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("projects").document(projectId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observePresets(): Flow<List<ColorPreset>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/presets"
        emitAll(
            db.collection("users").document(uid).collection("presets")
                .snapshots()
                .map { snap ->
                    snap.toObjects(ColorPreset::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    handleStreamError(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun saveColorPreset(name: String, grade: ColorGradeState): Result<Unit> {
        var path = "users/unknown/presets"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("presets").document()
            path = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "name" to name.trim().ifBlank { "Custom Look" }.take(60),
                "brightness" to grade.brightness.toDouble().coerceIn(-1.0, 1.0),
                "contrast" to grade.contrast.toDouble().coerceIn(0.0, 3.0),
                "saturation" to grade.saturation.toDouble().coerceIn(0.0, 3.0),
                "exposure" to grade.exposure.toDouble().coerceIn(-2.0, 2.0),
                "temperature" to grade.temperature.toDouble().coerceIn(-1.0, 1.0),
                "tint" to grade.tint.toDouble().coerceIn(-1.0, 1.0),
                "vignette" to grade.vignette.toDouble().coerceIn(0.0, 1.0),
                "sharpen" to grade.sharpen.toDouble().coerceIn(0.0, 1.0),
                "fade" to grade.fade.toDouble().coerceIn(0.0, 1.0),
                "grain" to grade.grain.toDouble().coerceIn(0.0, 1.0),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeCommunityPosts(): Flow<List<CommunityPost>> = flow {
        val uid = requireUserId()
        val path = "communityPosts"
        emitAll(
            db.collection(path)
                .whereEqualTo("visibility", "PUBLIC")
                .snapshots()
                .map { snap ->
                    snap.toObjects(CommunityPost::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    handleStreamError(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun publishCommunityPost(
        authorName: String,
        title: String,
        caption: String,
        mediaType: String,
        aspectRatio: String,
        filterUsed: String
    ): Result<Unit> {
        val path = "communityPosts"
        return try {
            val uid = requireUserId()
            val docRef = db.collection(path).document()
            val payload = mapOf(
                "authorId" to uid,
                "authorName" to authorName.trim().ifBlank { "Creator" }.take(60),
                "title" to title.trim().ifBlank { "New Edit" }.take(100),
                "caption" to caption.trim().take(500),
                "mediaType" to if (mediaType == "PHOTO") "PHOTO" else "VIDEO",
                "aspectRatio" to aspectRatio.take(16),
                "filterUsed" to filterUsed.take(60),
                "visibility" to "PUBLIC",
                "likesCount" to 0L,
                "commentsCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun likePost(postId: String): Result<Unit> {
        val path = "communityPosts/$postId"
        return try {
            requireUserId()
            db.collection("communityPosts").document(postId)
                .update(
                    mapOf(
                        "likesCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeComments(postId: String): Flow<List<PostComment>> = flow {
        val uid = requireUserId()
        val path = "communityPosts/$postId/comments"
        emitAll(
            db.collection("communityPosts").document(postId).collection("comments")
                .whereEqualTo("visibility", "PUBLIC")
                .snapshots()
                .map { snap ->
                    snap.toObjects(PostComment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    handleStreamError(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun addComment(postId: String, authorName: String, body: String): Result<Unit> {
        val path = "communityPosts/$postId/comments"
        return try {
            val uid = requireUserId()
            val commentText = body.trim().take(500)
            require(commentText.isNotEmpty()) { "Comment cannot be empty" }
            val commentRef = db.collection("communityPosts").document(postId).collection("comments").document()
            commentRef.set(
                mapOf(
                    "postId" to postId,
                    "authorId" to uid,
                    "authorName" to authorName.trim().ifBlank { "Creator" }.take(60),
                    "body" to commentText,
                    "visibility" to "PUBLIC",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            db.collection("communityPosts").document(postId)
                .update(
                    mapOf(
                        "commentsCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeMessages(): Flow<List<DirectMessage>> = flow {
        val uid = requireUserId()
        val path = "messages"
        emitAll(
            db.collection(path)
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(DirectMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    handleStreamError(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun sendMessage(
        senderName: String,
        recipientId: String,
        body: String
    ): Result<Unit> {
        val path = "messages"
        return try {
            val uid = requireUserId()
            val cleanRecipient = recipientId.trim().ifBlank { uid }
            val cleanBody = body.trim().take(1000)
            require(cleanBody.isNotEmpty()) { "Message cannot be empty" }
            val docRef = db.collection(path).document()
            docRef.set(
                mapOf(
                    "senderId" to uid,
                    "senderName" to senderName.trim().ifBlank { "Creator" }.take(60),
                    "recipientId" to cleanRecipient,
                    "memberUids" to listOf(uid, cleanRecipient),
                    "body" to cleanBody,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeNotifications(): Flow<List<AppNotification>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/notifications"
        emitAll(
            db.collection("users").document(uid).collection("notifications")
                .snapshots()
                .map { snap ->
                    snap.toObjects(AppNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    handleStreamError(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun addLocalNotification(title: String, body: String, category: String = "EXPORT"): Result<Unit> {
        var path = "users/unknown/notifications"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("notifications").document()
            path = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "title" to title.trim().take(100),
                    "body" to body.trim().take(300),
                    "category" to category.take(40),
                    "seen" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun submitReport(targetId: String, targetType: String, reason: String): Result<Unit> {
        val path = "reports"
        return try {
            val uid = requireUserId()
            val safeReason = reason.trim().take(400)
            require(safeReason.length >= 3) { "Please provide at least 3 characters for your report." }
            val docRef = db.collection(path).document()
            docRef.set(
                mapOf(
                    "reporterId" to uid,
                    "targetId" to targetId.take(128),
                    "targetType" to if (targetType in listOf("POST", "USER", "COMMENT")) targetType else "POST",
                    "reason" to safeReason,
                    "status" to "OPEN",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // Admin-only queries & actions
    fun observeAllReportsForAdmin(): Flow<List<ModerationReport>> = flow {
        val uid = requireUserId()
        val path = "reports"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ModerationReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    handleStreamError(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeAllUsersForAdmin(): Flow<List<UserProfile>> = flow {
        val uid = requireUserId()
        val path = "users"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snap ->
                    snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    handleStreamError(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun resolveReportAsAdmin(reportId: String, newStatus: String): Result<Unit> {
        val path = "reports/$reportId"
        return try {
            requireUserId()
            db.collection("reports").document(reportId).update(
                mapOf(
                    "status" to newStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateStudioConfigAsAdmin(
        announcement: String,
        featuredTitle: String,
        watermarkText: String
    ): Result<Unit> {
        val path = "appConfig/studio"
        return try {
            requireUserId()
            db.collection("appConfig").document("studio").set(
                mapOf(
                    "announcement" to announcement.trim().take(300),
                    "featuredTemplateTitle" to featuredTitle.trim().take(100),
                    "creatorWatermarkText" to watermarkText.trim().ifBlank { "Yaseen Edits" }.take(60),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeStudioConfig(): Flow<StudioConfig?> = flow {
        val uid = requireUserId()
        val path = "appConfig/studio"
        emitAll(
            db.collection("appConfig").document("studio")
                .snapshots()
                .map { snap ->
                    snap.toObject(StudioConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    handleStreamError(error, uid, OperationType.GET, path)
                    throw error
                }
        )
    }
}
