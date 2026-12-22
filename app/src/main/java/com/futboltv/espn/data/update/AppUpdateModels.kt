package com.futboltv.espn.data.update

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class GitHubAssetDto(
    val id: Long = 0L,
    val name: String = "",
    val size: Long = 0L,
    @SerialName("url") val apiUrl: String = "",
    @SerialName("browser_download_url") val browserDownloadUrl: String = "",
    @SerialName("content_type") val contentType: String = "",
    @SerialName("updated_at") val updatedAt: String? = null
)

@Serializable
data class GitHubReleaseDto(
    val id: Long = 0L,
    @SerialName("tag_name") val tagName: String = "",
    val name: String? = null,
    val body: String? = null,
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    @SerialName("published_at") val publishedAt: String? = null,
    @SerialName("target_commitish") val targetCommitish: String? = null,
    val assets: List<GitHubAssetDto> = emptyList()
)

@Serializable
data class RemoteVersionJsonDto(
    val versionCode: Int = 0,
    val versionName: String = "",
    val commitSha: String = "",
    val apkFile: String = ""
)

@Serializable
data class GitHubCommitDetailDto(
    val message: String = ""
)

@Serializable
data class GitHubCommitDto(
    val sha: String = "",
    val commit: GitHubCommitDetailDto? = null
)

enum class AppUpdateStatus {
    IDLE,
    CHECKING,
    UP_TO_DATE,
    UPDATE_AVAILABLE,
    DOWNLOADING,
    READY_TO_INSTALL,
    ERROR
}

data class AppUpdateState(
    val repo: String = "",
    val currentVersionName: String = "",
    val currentVersionCode: Int = 1,
    val currentCommitSha: String = "",
    val status: AppUpdateStatus = AppUpdateStatus.IDLE,
    val autoUpdateEnabled: Boolean = true,
    val hasTokenConfigured: Boolean = false,
    val updateAvailable: Boolean = false,
    val latestVersionName: String? = null,
    val latestVersionCode: Int? = null,
    val latestTag: String? = null,
    val latestCommitSha: String? = null,
    val latestCommitMessage: String? = null,
    val releaseNotes: String? = null,
    val apkAssetName: String? = null,
    val apkBrowserUrl: String? = null,
    val apkApiUrl: String? = null,
    val apkSizeBytes: Long = 0L,
    val downloadProgress: Float = 0f,
    val downloadedApkPath: String? = null,
    val lastCheckedAtMillis: Long = 0L,
    val statusMessage: String? = null,
    val errorMessage: String? = null
)
