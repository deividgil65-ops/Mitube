package com.example.data

import android.content.Context
import com.example.R
import com.example.model.ChannelProfile
import com.example.model.CopyrightCertificate
import com.example.model.LicenseType
import com.example.model.ProjectStatus
import com.example.model.PublishedVideo
import com.example.model.SUPER_ADMIN_EMAIL
import com.example.model.StudioProject
import com.example.model.VerifiedBadge
import com.example.model.VideoCategory
import com.example.model.VideoComment
import com.example.model.VideoVisibility
import com.example.model.isSuperAdminUser
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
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
import java.util.UUID

class MitubeRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Debes iniciar sesión con Google para usar mitube.")

    private fun sanitizeId(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120).ifBlank { "id_${UUID.randomUUID().toString().replace("-", "")}" }

    // --- CHANNEL PROFILE ---

    fun observeChannel(userId: String): Flow<ChannelProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Sesión cambiada; lectura rechazada." }
        val path = "channels/$uid"
        emitAll(
            db.collection("channels").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(ChannelProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureChannelExists(
        userId: String,
        displayName: String,
        handle: String,
        isVerifiedAdminEmail: Boolean = false
    ): Result<ChannelProfile> {
        val path = "channels/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Sesión cambiada." }
            val docRef = db.collection("channels").document(uid)
            val existingSnap = docRef.get().await()
            if (existingSnap.exists()) {
                val existing = existingSnap.toObject(ChannelProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                if (existing != null) {
                    if (isVerifiedAdminEmail && existing.verifiedBadge != VerifiedBadge.GOLD.name) {
                        runCatching {
                            docRef.update(
                                mapOf(
                                    "verifiedBadge" to VerifiedBadge.GOLD.name,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            ).await()
                        }
                        return Result.success(existing.copy(verifiedBadge = VerifiedBadge.GOLD.name))
                    }
                    return Result.success(existing)
                }
            }

            val cleanName = displayName.trim().ifBlank { "Creador mitube" }.take(60)
            val rawHandle = handle.trim().let { if (it.startsWith("@")) it else "@$it" }.replace(" ", "")
            val cleanHandle = rawHandle.ifBlank { "@creador" }.take(35).let { if (it.length < 2) "@creador" else it }
            val initialBadge = if (isVerifiedAdminEmail) VerifiedBadge.GOLD.name else VerifiedBadge.NONE.name

            val payload = mapOf(
                "userId" to uid,
                "displayName" to cleanName,
                "handle" to cleanHandle,
                "bio" to "Creador en mitube con protección SHA-256.",
                "defaultLicense" to LicenseType.MITUBE_ORIGINAL.name,
                "verifiedBadge" to initialBadge,
                "protectedVideosCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            val created = docRef.get().await()
                .toObject(ChannelProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: ChannelProfile(
                    id = uid,
                    userId = uid,
                    displayName = cleanName,
                    handle = cleanHandle,
                    bio = "Creador en mitube con protección SHA-256.",
                    defaultLicense = LicenseType.MITUBE_ORIGINAL.name,
                    verifiedBadge = initialBadge,
                    protectedVideosCount = 0L
                )
            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateChannelProfile(
        userId: String,
        displayName: String,
        handle: String,
        bio: String,
        defaultLicense: LicenseType
    ): Result<Unit> {
        val path = "channels/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Sesión cambiada." }
            val cleanName = displayName.trim().take(60)
            require(cleanName.isNotEmpty()) { "El nombre del canal no puede estar vacío." }
            val formattedHandle = handle.trim().let { if (it.startsWith("@")) it else "@$it" }.replace(" ", "").take(35)
            require(formattedHandle.length >= 2) { "El handle debe tener al menos 2 caracteres." }
            val cleanBio = bio.trim().take(240)

            db.collection("channels").document(uid).update(
                mapOf(
                    "displayName" to cleanName,
                    "handle" to formattedHandle,
                    "bio" to cleanBio,
                    "defaultLicense" to defaultLicense.name,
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

    fun observeAllChannelsForAdmin(): Flow<List<ChannelProfile>> = flow {
        val uid = requireUserId()
        val user = auth.currentUser
        check(isSuperAdminUser(user?.email, user?.isEmailVerified == true)) {
            "Solo $SUPER_ADMIN_EMAIL puede listar canales para insignias."
        }
        val path = "channels"
        emitAll(
            db.collection("channels")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(ChannelProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.displayName.lowercase() }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun setCreatorVerifiedBadge(
        targetUserId: String,
        grantBlue: Boolean
    ): Result<Unit> {
        val cleanTargetId = sanitizeId(targetUserId)
        val path = "channels/$cleanTargetId"
        return try {
            val uid = requireUserId()
            val user = auth.currentUser
            check(isSuperAdminUser(user?.email, user?.isEmailVerified == true)) {
                "Solo $SUPER_ADMIN_EMAIL puede asignar insignias de verificado."
            }
            check(cleanTargetId != uid) {
                "La cuenta principal conserva su insignia especial amarilla."
            }
            val newBadge = if (grantBlue) VerifiedBadge.BLUE.name else VerifiedBadge.NONE.name

            val videosSnap = db.collection("videos")
                .whereEqualTo("creatorId", cleanTargetId)
                .get()
                .await()

            val targetChannelRef = db.collection("channels").document(cleanTargetId)
            val videoRefs = videosSnap.documents.map { it.reference }
            val firstChunk = videoRefs.take(450)
            val remainingChunks = videoRefs.drop(450).chunked(450)

            val firstBatch = db.batch()
            firstBatch.update(
                targetChannelRef,
                mapOf(
                    "verifiedBadge" to newBadge,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            firstChunk.forEach { videoRef ->
                firstBatch.update(
                    videoRef,
                    mapOf(
                        "creatorBadge" to newBadge,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            firstBatch.commit().await()

            remainingChunks.forEach { chunk ->
                val overflowBatch = db.batch()
                chunk.forEach { videoRef ->
                    overflowBatch.update(
                        videoRef,
                        mapOf(
                            "creatorBadge" to newBadge,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                overflowBatch.commit().await()
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- PUBLIC FEED & CREATOR PORTFOLIO ---

    fun observePublicFeed(): Flow<List<PublishedVideo>> = flow {
        val uid = requireUserId()
        val path = "videos"
        emitAll(
            db.collection("videos")
                .whereEqualTo("visibility", VideoVisibility.PUBLIC.name)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(PublishedVideo::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeCreatorVideos(userId: String): Flow<List<PublishedVideo>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Sesión cambiada." }
        val path = "videos"
        emitAll(
            db.collection("videos")
                .whereEqualTo("creatorId", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(PublishedVideo::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeVideo(videoId: String): Flow<PublishedVideo?> = flow {
        val uid = requireUserId()
        val cleanId = sanitizeId(videoId)
        val path = "videos/$cleanId"
        emitAll(
            db.collection("videos").document(cleanId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(PublishedVideo::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun getCertificate(certificateId: String): Result<CopyrightCertificate?> {
        val cleanId = sanitizeId(certificateId)
        val path = "certificates/$cleanId"
        return try {
            requireUserId()
            val snap = db.collection("certificates").document(cleanId).get().await()
            val cert = if (snap.exists()) {
                snap.toObject(CopyrightCertificate::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } else null
            Result.success(cert)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    // --- STUDIO PROJECTS ---

    fun observeStudioProjects(userId: String): Flow<List<StudioProject>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Sesión cambiada." }
        val path = "users/$uid/projects"
        emitAll(
            db.collection("users").document(uid).collection("projects")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(StudioProject::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveStudioProject(userId: String, project: StudioProject): Result<String> {
        var path = "users/$userId/projects"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Sesión cambiada." }
            val cleanTitle = project.title.trim().ifBlank { "Proyecto mitube" }.take(100)
            val cleanDesc = project.description.trim().take(500)
            val cleanWatermark = project.watermarkText.trim().ifBlank { "@creador" }.take(50)
            val cleanAudioNote = project.audioSourceNote.trim().take(200)
            val opacity = project.watermarkOpacity.coerceIn(0.1, 1.0)
            val safeDuration = project.durationMs.coerceAtLeast(0L)
            val safeStart = project.trimStartMs.coerceAtLeast(0L)
            val safeEnd = project.trimEndMs.coerceAtLeast(0L)

            val colRef = db.collection("users").document(uid).collection("projects")
            val isNew = project.id.isBlank()
            val docId = if (isNew) {
                sanitizeId("proj_${UUID.randomUUID().toString().replace("-", "").take(16)}")
            } else {
                sanitizeId(project.id)
            }
            val docRef = colRef.document(docId)
            path = docRef.path

            if (isNew) {
                val payload = mapOf(
                    "userId" to uid,
                    "title" to cleanTitle,
                    "description" to cleanDesc,
                    "category" to VideoCategory.fromRaw(project.category).name,
                    "sourceUri" to project.sourceUri.take(1000),
                    "exportedUri" to project.exportedUri.take(1000),
                    "durationMs" to safeDuration,
                    "trimStartMs" to safeStart,
                    "trimEndMs" to safeEnd,
                    "colorFilter" to project.colorFilter,
                    "audioMuted" to project.audioMuted,
                    "watermarkText" to cleanWatermark,
                    "watermarkMode" to project.watermarkMode,
                    "watermarkOpacity" to opacity,
                    "licenseType" to project.licenseType,
                    "audioSourceNote" to cleanAudioNote,
                    "projectStatus" to ProjectStatus.fromRaw(project.projectStatus).name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                docRef.update(
                    mapOf(
                        "title" to cleanTitle,
                        "description" to cleanDesc,
                        "category" to VideoCategory.fromRaw(project.category).name,
                        "sourceUri" to project.sourceUri.take(1000),
                        "exportedUri" to project.exportedUri.take(1000),
                        "durationMs" to safeDuration,
                        "trimStartMs" to safeStart,
                        "trimEndMs" to safeEnd,
                        "colorFilter" to project.colorFilter,
                        "audioMuted" to project.audioMuted,
                        "watermarkText" to cleanWatermark,
                        "watermarkMode" to project.watermarkMode,
                        "watermarkOpacity" to opacity,
                        "licenseType" to project.licenseType,
                        "audioSourceNote" to cleanAudioNote,
                        "projectStatus" to ProjectStatus.fromRaw(project.projectStatus).name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteStudioProject(userId: String, projectId: String): Result<Unit> {
        val cleanId = sanitizeId(projectId)
        val path = "users/$userId/projects/$cleanId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Sesión cambiada." }
            db.collection("users").document(uid).collection("projects").document(cleanId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- ATOMIC PUBLISH WITH CRYPTOGRAPHIC SHA-256 SEAL & CERTIFICATE ---

    suspend fun publishProtectedVideo(
        channel: ChannelProfile,
        project: StudioProject,
        playbackUri: String,
        sha256Seal: String,
        originalityScore: Int,
        scanSummary: String,
        visibility: VideoVisibility
    ): Result<PublishedVideo> {
        val videoId = sanitizeId("vid_${UUID.randomUUID().toString().replace("-", "").take(16)}")
        val certId = sanitizeId("cert_${UUID.randomUUID().toString().replace("-", "").take(16)}")
        val path = "videos/$videoId"
        return try {
            val uid = requireUserId()
            val cleanTitle = project.title.trim().take(100).let { if (it.length < 2) "Video mitube" else it }
            val cleanDesc = project.description.trim().take(600)
            val cleanCreatorName = channel.displayName.trim().ifBlank { "Creador mitube" }.take(60)
            val cleanHandle = channel.handle.trim().let { if (it.startsWith("@")) it else "@$it" }.take(35)
                .let { if (it.length < 2) "@creador" else it }
            val cleanPlaybackUri = playbackUri.trim().take(1000)
            require(cleanPlaybackUri.isNotEmpty()) { "Selecciona o exporta un video antes de publicar." }
            require(sha256Seal.matches(Regex("^[a-fA-F0-9]{64}$"))) { "Sello SHA-256 inválido." }
            val safeScore = originalityScore.coerceIn(0, 100).toLong()
            val cleanScanSummary = scanSummary.trim().ifBlank { "Verificado por Escáner mitube." }.take(600)
            val cleanWatermark = project.watermarkText.trim().ifBlank { cleanHandle }.take(50)
            val safeOpacity = project.watermarkOpacity.coerceIn(0.1, 1.0)
            val safeDuration = project.durationMs.coerceAtLeast(0L)

            val certRef = db.collection("certificates").document(certId)
            val videoRef = db.collection("videos").document(videoId)

            val certPayload = mapOf(
                "videoId" to videoId,
                "creatorId" to uid,
                "creatorName" to cleanCreatorName,
                "videoTitle" to cleanTitle,
                "sha256Seal" to sha256Seal,
                "licenseType" to LicenseType.fromRaw(project.licenseType).name,
                "originalityScore" to safeScore,
                "scanSummary" to cleanScanSummary,
                "downloadLocked" to true,
                "issuedAt" to FieldValue.serverTimestamp()
            )

            val currentUser = auth.currentUser
            val resolvedBadge = when {
                isSuperAdminUser(currentUser?.email, currentUser?.isEmailVerified == true) -> VerifiedBadge.GOLD.name
                channel.verifiedBadge == VerifiedBadge.BLUE.name || channel.verifiedBadge == VerifiedBadge.GOLD.name -> channel.verifiedBadge
                else -> VerifiedBadge.NONE.name
            }

            val videoPayload = mapOf(
                "creatorId" to uid,
                "creatorName" to cleanCreatorName,
                "creatorHandle" to cleanHandle,
                "creatorBadge" to resolvedBadge,
                "title" to cleanTitle,
                "description" to cleanDesc,
                "category" to VideoCategory.fromRaw(project.category).name,
                "visibility" to visibility.name,
                "playbackUri" to cleanPlaybackUri,
                "durationMs" to safeDuration,
                "colorFilter" to project.colorFilter,
                "watermarkText" to cleanWatermark,
                "watermarkMode" to project.watermarkMode,
                "watermarkOpacity" to safeOpacity,
                "licenseType" to LicenseType.fromRaw(project.licenseType).name,
                "downloadLocked" to true,
                "sha256Seal" to sha256Seal,
                "certificateId" to certId,
                "originalityScore" to safeScore,
                "scanSummary" to cleanScanSummary,
                "likesCount" to 0L,
                "viewsCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val batch = db.batch()
            batch.set(certRef, certPayload)
            batch.set(videoRef, videoPayload)
            batch.commit().await()

            // Best-effort increment channel protected count
            runCatching {
                db.collection("channels").document(uid).update(
                    mapOf(
                        "protectedVideosCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            if (project.id.isNotBlank()) {
                runCatching {
                    db.collection("users").document(uid)
                        .collection("projects").document(sanitizeId(project.id))
                        .update(
                            mapOf(
                                "projectStatus" to ProjectStatus.PUBLISHED.name,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                }
            }

            val createdVideo = videoRef.get().await()
                .toObject(PublishedVideo::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: PublishedVideo(
                    id = videoId,
                    creatorId = uid,
                    creatorName = cleanCreatorName,
                    creatorHandle = cleanHandle,
                    creatorBadge = resolvedBadge,
                    title = cleanTitle,
                    description = cleanDesc,
                    category = VideoCategory.fromRaw(project.category).name,
                    visibility = visibility.name,
                    playbackUri = cleanPlaybackUri,
                    durationMs = safeDuration,
                    colorFilter = project.colorFilter,
                    watermarkText = cleanWatermark,
                    watermarkMode = project.watermarkMode,
                    watermarkOpacity = safeOpacity,
                    licenseType = LicenseType.fromRaw(project.licenseType).name,
                    downloadLocked = true,
                    sha256Seal = sha256Seal,
                    certificateId = certId,
                    originalityScore = safeScore,
                    scanSummary = cleanScanSummary
                )

            Result.success(createdVideo)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun incrementVideoLike(videoId: String): Result<Unit> {
        val cleanId = sanitizeId(videoId)
        val path = "videos/$cleanId"
        return try {
            requireUserId()
            db.collection("videos").document(cleanId).update(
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

    suspend fun incrementVideoView(videoId: String): Result<Unit> {
        val cleanId = sanitizeId(videoId)
        val path = "videos/$cleanId"
        return try {
            requireUserId()
            db.collection("videos").document(cleanId).update(
                mapOf(
                    "viewsCount" to FieldValue.increment(1L),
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

    fun observeVideoComments(videoId: String): Flow<List<VideoComment>> = flow {
        val uid = requireUserId()
        val cleanVideoId = sanitizeId(videoId)
        val path = "videos/$cleanVideoId/comments"
        emitAll(
            db.collection("videos").document(cleanVideoId).collection("comments")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(VideoComment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addVideoComment(videoId: String, text: String): Result<Unit> {
        val cleanVideoId = sanitizeId(videoId)
        val commentId = sanitizeId("cmt_${UUID.randomUUID().toString().replace("-", "").take(16)}")
        val path = "videos/$cleanVideoId/comments/$commentId"
        return try {
            val uid = requireUserId()
            val cleanText = text.trim().take(500)
            require(cleanText.isNotEmpty()) { "Escribe un comentario antes de publicar." }

            val channelSnap = db.collection("channels").document(uid).get().await()
            val channel = if (channelSnap.exists()) {
                channelSnap.toObject(ChannelProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } else null

            val user = auth.currentUser
            val isAdmin = isSuperAdminUser(user?.email, user?.isEmailVerified == true)
            val authorName = (channel?.displayName ?: user?.displayName ?: "Creador mitube")
                .trim().ifBlank { "Creador mitube" }.take(60)
            val rawHandle = (channel?.handle ?: user?.email?.substringBefore("@") ?: "creador")
                .trim().let { if (it.startsWith("@")) it else "@$it" }.replace(" ", "")
            val authorHandle = rawHandle.take(35).let { if (it.length < 2) "@creador" else it }
            val resolvedBadge = when {
                isAdmin -> VerifiedBadge.GOLD.name
                channel?.verifiedBadge == VerifiedBadge.BLUE.name || channel?.verifiedBadge == VerifiedBadge.GOLD.name -> channel.verifiedBadge
                else -> VerifiedBadge.NONE.name
            }

            val payload = mapOf(
                "videoId" to cleanVideoId,
                "authorId" to uid,
                "authorName" to authorName,
                "authorHandle" to authorHandle,
                "authorBadge" to resolvedBadge,
                "text" to cleanText,
                "createdAt" to FieldValue.serverTimestamp()
            )
            db.collection("videos").document(cleanVideoId)
                .collection("comments").document(commentId)
                .set(payload)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteVideoComment(videoId: String, commentId: String): Result<Unit> {
        val cleanVideoId = sanitizeId(videoId)
        val cleanCommentId = sanitizeId(commentId)
        val path = "videos/$cleanVideoId/comments/$cleanCommentId"
        return try {
            requireUserId()
            db.collection("videos").document(cleanVideoId)
                .collection("comments").document(cleanCommentId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun deletePublishedVideo(videoId: String): Result<Unit> {
        val cleanId = sanitizeId(videoId)
        val path = "videos/$cleanId"
        return try {
            requireUserId()
            val videoRef = db.collection("videos").document(cleanId)
            val commentsSnap = runCatching { videoRef.collection("comments").get().await() }.getOrNull()
            commentsSnap?.documents?.chunked(450)?.forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { doc -> batch.delete(doc.reference) }
                runCatching { batch.commit().await() }
            }
            videoRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
