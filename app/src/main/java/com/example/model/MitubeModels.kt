package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

const val SUPER_ADMIN_EMAIL = "deividgil65@gmail.com"

fun isSuperAdminUser(email: String?, isEmailVerified: Boolean): Boolean =
    email?.trim()?.equals(SUPER_ADMIN_EMAIL, ignoreCase = true) == true && isEmailVerified

enum class VerifiedBadge(val label: String) {
    NONE("Sin insignia"),
    BLUE("Verificado Azul"),
    GOLD("Verificado Especial");

    companion object {
        fun fromRaw(raw: String?): VerifiedBadge =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class VideoCategory(val label: String) {
    CINE("Cine"),
    TUTORIAL("Tutorial"),
    MUSICA("Música"),
    ARTE_IA("Arte Digital"),
    TECH("Tech"),
    VLOG("Vlog");

    companion object {
        fun fromRaw(raw: String?): VideoCategory =
            entries.firstOrNull { it.name == raw } ?: CINE
    }
}

enum class LicenseType(val title: String, val badge: String, val legalSummary: String) {
    MITUBE_ORIGINAL(
        title = "mitube Original · Todos los Derechos",
        badge = "ORIGINAL PRO",
        legalSummary = "Obra protegida. Prohibida la descarga, redistribución o re-subida sin autorización."
    ),
    CC_BY_NC_ND(
        title = "Creative Commons BY-NC-ND",
        badge = "CC BY-NC-ND",
        legalSummary = "Uso compartido con atribución obligatoria, sin fines comerciales ni obras derivadas."
    ),
    COMMERCIAL_PRO(
        title = "Licencia Comercial Verificada",
        badge = "COMERCIAL PRO",
        legalSummary = "Derechos reservados con autorización sujeta a registro de sello temporal."
    );

    companion object {
        fun fromRaw(raw: String?): LicenseType =
            entries.firstOrNull { it.name == raw } ?: MITUBE_ORIGINAL
    }
}

enum class ColorFilterPreset(val label: String) {
    NATURAL("Natural"),
    CYAN_NOIR("Cian Noir"),
    AMBER_GOLD("Ámbar Dorado"),
    HIGH_CONTRAST("Alto Contraste");

    companion object {
        fun fromRaw(raw: String?): ColorFilterPreset =
            entries.firstOrNull { it.name == raw } ?: NATURAL
    }
}

enum class WatermarkMode(val label: String) {
    ORBITAL("Orbital Anti-Recorte"),
    CORNER_BR("Esquina Estudio"),
    CENTER_GHOST("Sello Central Sutil");

    companion object {
        fun fromRaw(raw: String?): WatermarkMode =
            entries.firstOrNull { it.name == raw } ?: ORBITAL
    }
}

enum class ProjectStatus(val label: String) {
    DRAFT("Borrador"),
    EXPORTED("Renderizado"),
    PUBLISHED("Publicado");

    companion object {
        fun fromRaw(raw: String?): ProjectStatus =
            entries.firstOrNull { it.name == raw } ?: DRAFT
    }
}

enum class VideoVisibility(val label: String) {
    PUBLIC("Público en mitube"),
    PRIVATE("Privado (Solo yo)");

    companion object {
        fun fromRaw(raw: String?): VideoVisibility =
            entries.firstOrNull { it.name == raw } ?: PUBLIC
    }
}

@Keep
@IgnoreExtraProperties
data class ChannelProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val handle: String = "",
    val bio: String = "",
    val defaultLicense: String = LicenseType.MITUBE_ORIGINAL.name,
    val verifiedBadge: String = VerifiedBadge.NONE.name,
    val protectedVideosCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StudioProject(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val description: String = "",
    val category: String = VideoCategory.CINE.name,
    val sourceUri: String = "",
    val exportedUri: String = "",
    val durationMs: Long = 0L,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = 0L,
    val colorFilter: String = ColorFilterPreset.NATURAL.name,
    val audioMuted: Boolean = false,
    val watermarkText: String = "@creador",
    val watermarkMode: String = WatermarkMode.ORBITAL.name,
    val watermarkOpacity: Double = 0.72,
    val licenseType: String = LicenseType.MITUBE_ORIGINAL.name,
    val audioSourceNote: String = "Audio original grabado en estudio",
    val projectStatus: String = ProjectStatus.DRAFT.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PublishedVideo(
    @DocumentId val id: String = "",
    val creatorId: String = "",
    val creatorName: String = "",
    val creatorHandle: String = "",
    val creatorBadge: String = VerifiedBadge.NONE.name,
    val title: String = "",
    val description: String = "",
    val category: String = VideoCategory.CINE.name,
    val visibility: String = VideoVisibility.PUBLIC.name,
    val playbackUri: String = "",
    val durationMs: Long = 0L,
    val colorFilter: String = ColorFilterPreset.NATURAL.name,
    val watermarkText: String = "",
    val watermarkMode: String = WatermarkMode.ORBITAL.name,
    val watermarkOpacity: Double = 0.72,
    val licenseType: String = LicenseType.MITUBE_ORIGINAL.name,
    val downloadLocked: Boolean = true,
    val sha256Seal: String = "",
    val certificateId: String = "",
    val originalityScore: Long = 0L,
    val scanSummary: String = "",
    val likesCount: Long = 0L,
    val viewsCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CopyrightCertificate(
    @DocumentId val id: String = "",
    val videoId: String = "",
    val creatorId: String = "",
    val creatorName: String = "",
    val videoTitle: String = "",
    val sha256Seal: String = "",
    val licenseType: String = LicenseType.MITUBE_ORIGINAL.name,
    val originalityScore: Long = 0L,
    val scanSummary: String = "",
    val downloadLocked: Boolean = true,
    @ServerTimestamp val issuedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VideoComment(
    @DocumentId val id: String = "",
    val videoId: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorHandle: String = "",
    val authorBadge: String = VerifiedBadge.NONE.name,
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class OriginalityReport(
    val score: Int,
    val riskLevel: String,
    val verdict: String,
    val findings: List<String>,
    val recommendations: List<String>,
    val approvedForPublish: Boolean
)
