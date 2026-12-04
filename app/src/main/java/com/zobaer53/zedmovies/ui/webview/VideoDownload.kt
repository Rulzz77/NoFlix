package com.zobaer53.zedmovies.ui.webview

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.webkit.URLUtil
import com.zobaer53.zedmovies.R
import java.net.URI
import java.util.Locale

internal enum class VideoDownloadResult {
    STARTED,
    UNSUPPORTED,
    FAILED
}

/**
 * Starts a user-initiated download only when the stream page exposes a direct HTTPS video file.
 *
 * This deliberately does not inspect the playing media element, extract hidden stream URLs,
 * download HLS/DASH segments, or bypass DRM/access controls.
 */
internal fun startDirectVideoDownload(
    context: Context,
    url: String,
    userAgent: String?,
    contentDisposition: String?,
    mimeType: String?
): VideoDownloadResult {
    val suggestedName = URLUtil.guessFileName(url, contentDisposition, mimeType)
    if (!isSupportedDirectVideoDownload(url, suggestedName, mimeType)) {
        return VideoDownloadResult.UNSUPPORTED
    }

    val fileName = safeVideoFileName(suggestedName, mimeType)
    val destinationName = "NoFlix-${System.currentTimeMillis()}-$fileName"

    return try {
        val request = DownloadManager.Request(Uri.parse(url))
            .setTitle(fileName)
            .setDescription(context.getString(R.string.video_download_notification))
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, destinationName)
            .allowScanningByMediaScanner()
            .setAllowedOverMetered(true)
            .setAllowedOverRoaming(false)

        val normalizedMime = mimeType?.substringBefore(';')?.trim()
        if (!normalizedMime.isNullOrBlank() && '/' in normalizedMime) {
            request.setMimeType(normalizedMime)
        }
        if (!userAgent.isNullOrBlank() && userAgent.none { it == '\r' || it == '\n' }) {
            request.addRequestHeader("User-Agent", userAgent)
        }

        val manager = context.getSystemService(DownloadManager::class.java)
            ?: return VideoDownloadResult.FAILED
        manager.enqueue(request)
        VideoDownloadResult.STARTED
    } catch (_: Exception) {
        VideoDownloadResult.FAILED
    }
}

/**
 * Accepts only ordinary downloadable video files. HLS/DASH manifests and transport segments
 * are intentionally excluded; the URL must be HTTPS and the user must have clicked a page link
 * that caused WebView's DownloadListener to fire.
 */
internal fun isSupportedDirectVideoDownload(
    url: String,
    suggestedFileName: String,
    mimeType: String?
): Boolean {
    val uri = runCatching { URI(url) }.getOrNull() ?: return false
    if (!uri.scheme.equals("https", ignoreCase = true) ||
        uri.host.isNullOrBlank() ||
        uri.rawUserInfo != null
    ) {
        return false
    }

    val pathExtension = extensionOf(uri.path.orEmpty())
    val nameExtension = extensionOf(suggestedFileName)
    if (pathExtension in BLOCKED_STREAM_EXTENSIONS || nameExtension in BLOCKED_STREAM_EXTENSIONS) {
        return false
    }

    val normalizedMime = mimeType
        ?.substringBefore(';')
        ?.trim()
        ?.lowercase(Locale.ROOT)

    // Don't trust an MP4-looking filename when the server declares a different file type.
    if (pathExtension.isNotEmpty() && pathExtension !in SUPPORTED_VIDEO_EXTENSIONS) return false
    if (nameExtension.isNotEmpty() && nameExtension !in SUPPORTED_VIDEO_EXTENSIONS) return false
    if (normalizedMime != null &&
        normalizedMime !in SUPPORTED_VIDEO_MIME_TYPES &&
        normalizedMime !in GENERIC_DOWNLOAD_MIME_TYPES
    ) {
        return false
    }

    return pathExtension in SUPPORTED_VIDEO_EXTENSIONS ||
        nameExtension in SUPPORTED_VIDEO_EXTENSIONS ||
        normalizedMime in SUPPORTED_VIDEO_MIME_TYPES
}

private fun extensionOf(value: String): String =
    value.substringAfterLast('.', "").lowercase(Locale.ROOT)

private fun safeVideoFileName(suggestedName: String, mimeType: String?): String {
    val leafName = suggestedName.substringAfterLast('/').substringAfterLast('\\')
    val cleaned = leafName
        .replace(Regex("[\\u0000-\\u001F\\\\/:*?\"<>|]"), "_")
        .trim()
        .trim('.')
        .take(140)
        .ifBlank { "video" }

    if (extensionOf(cleaned) in SUPPORTED_VIDEO_EXTENSIONS) return cleaned

    val mimeExtension = mimeType
        ?.substringBefore(';')
        ?.trim()
        ?.lowercase(Locale.ROOT)
        ?.let(SUPPORTED_VIDEO_MIME_TYPES::get)
    return if (mimeExtension != null) "$cleaned.$mimeExtension" else "$cleaned.mp4"
}

private val SUPPORTED_VIDEO_EXTENSIONS = setOf("mp4", "m4v", "webm", "mov", "mkv", "avi")

private val BLOCKED_STREAM_EXTENSIONS = setOf("m3u8", "m3u", "mpd", "m4s", "ts")

private val GENERIC_DOWNLOAD_MIME_TYPES = setOf(
    "application/octet-stream",
    "binary/octet-stream",
    "application/force-download",
    "application/download"
)

private val SUPPORTED_VIDEO_MIME_TYPES = mapOf(
    "video/mp4" to "mp4",
    "video/x-m4v" to "m4v",
    "video/webm" to "webm",
    "video/quicktime" to "mov",
    "video/x-matroska" to "mkv",
    "video/x-msvideo" to "avi"
)
