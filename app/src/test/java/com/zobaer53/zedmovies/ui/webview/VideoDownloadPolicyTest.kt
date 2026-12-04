package com.zobaer53.zedmovies.ui.webview

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoDownloadPolicyTest {
    @Test
    fun acceptsDirectHttpsMp4() {
        assertTrue(
            isSupportedDirectVideoDownload(
                "https://cdn.example.test/movies/title.mp4?token=abc",
                "title.mp4",
                "application/octet-stream"
            )
        )
    }

    @Test
    fun acceptsKnownVideoMimeTypeWhenUrlHasNoExtension() {
        assertTrue(
            isSupportedDirectVideoDownload(
                "https://cdn.example.test/download?id=42",
                "download.mp4",
                "video/mp4"
            )
        )
    }

    @Test
    fun rejectsPlainHttp() {
        assertFalse(
            isSupportedDirectVideoDownload(
                "http://cdn.example.test/title.mp4",
                "title.mp4",
                "video/mp4"
            )
        )
    }

    @Test
    fun rejectsHlsAndDashManifestsAndSegments() {
        listOf("title.m3u8", "title.mpd", "segment.ts", "segment.m4s").forEach { name ->
            assertFalse(
                isSupportedDirectVideoDownload(
                    "https://cdn.example.test/$name",
                    name,
                    "video/mp4"
                )
            )
        }
    }

    @Test
    fun rejectsUnknownFileTypes() {
        assertFalse(
            isSupportedDirectVideoDownload(
                "https://cdn.example.test/archive.zip",
                "archive.zip",
                "application/zip"
            )
        )
    }

    @Test
    fun rejectsUrlsWithEmbeddedCredentials() {
        assertFalse(
            isSupportedDirectVideoDownload(
                "https://user:password@cdn.example.test/title.mp4",
                "title.mp4",
                "video/mp4"
            )
        )
    }
    @Test
    fun rejectsNonVideoMimeEvenWhenFileNameLooksLikeMp4() {
        assertFalse(
            isSupportedDirectVideoDownload(
                "https://cdn.example.test/title.mp4",
                "title.mp4",
                "application/zip"
            )
        )
    }

}
