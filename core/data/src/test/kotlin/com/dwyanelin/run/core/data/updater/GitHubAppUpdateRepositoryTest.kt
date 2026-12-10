package com.dwyanelin.run.core.data.updater

import com.dwyanelin.run.core.domain.model.AppUpdateInfo
import com.dwyanelin.run.core.domain.model.AppVersion
import com.dwyanelin.run.core.domain.model.UpdateCheckResult
import com.dwyanelin.run.core.domain.model.UpdateInstallResult
import com.dwyanelin.run.core.domain.port.Clock
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.security.MessageDigest
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class GitHubAppUpdateRepositoryTest {
    private class FakeHttpClient : UpdateHttpClient {
        val textResponses = mutableMapOf<String, String>()
        val binaryResponses = mutableMapOf<String, ByteArray>()
        var getTextCount: Int = 0
        var failNextWithIo: Boolean = false

        override suspend fun getText(url: String): String {
            getTextCount += 1
            if (failNextWithIo) {
                failNextWithIo = false
                throw IOException("offline")
            }
            return textResponses[url] ?: throw IOException("404: $url")
        }

        override suspend fun downloadToFileAndSha256(url: String, destination: File): String {
            val bytes = binaryResponses[url] ?: throw IOException("404: $url")
            destination.parentFile?.mkdirs()
            destination.writeBytes(bytes)
            val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
            return digest.joinToString(separator = "") { "%02x".format(it) }
        }
    }

    private fun sha256Hex(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256")
        .digest(bytes)
        .joinToString(separator = "") { "%02x".format(it) }

    @Test
    fun `detects newer release throttles background checks and verifies sha256 strictly`() =
        runTest {
            val cacheDir = Files.createTempDirectory("purerun-updater-test").toFile()
            try {
                var nowMillis = 10_000L
                val http = FakeHttpClient()
                val latestUrl = "https://api.github.com/repos/dwyanelin/run/releases/latest"
                val baseDownload =
                    "https://github.com/dwyanelin/run/releases/download/v1.0.106"
                val apkUrl = "$baseDownload/PureRun-v1.0.106-release.apk"
                val checksumUrl = "$baseDownload/checksums.txt"

                http.textResponses[latestUrl] = """
                    {
                      "tag_name": "v1.0.106",
                      "body": "PureRun v1.0.106 release",
                      "assets": [
                        {
                          "name": "PureRun-v1.0.106-release.apk",
                          "browser_download_url": "$apkUrl"
                        },
                        {
                          "name": "checksums.txt",
                          "browser_download_url": "$checksumUrl"
                        }
                      ]
                    }
                """.trimIndent()

                val repo = GitHubAppUpdateRepository(
                    runtimeConfig = UpdateRuntimeConfig(
                        installedVersion = AppVersion(code = 105, name = "1.0.105"),
                        githubRepository = "dwyanelin/run"
                    ),
                    httpClient = http,
                    uriProvider = UpdateUriProvider { file -> "content://purerun/${file.name}" },
                    clock = Clock { nowMillis },
                    updatesCacheDir = cacheDir
                )

                val firstCheck = repo.checkForUpdate(force = false)
                assertTrue(firstCheck is UpdateCheckResult.UpdateAvailable)
                val info = (firstCheck as UpdateCheckResult.UpdateAvailable).info
                assertEquals(106, info.version.code)
                assertEquals(1, http.getTextCount)

                // Throttled check within 6h reuses cached result without network hit
                nowMillis += 60_000L
                val throttled = repo.checkForUpdate(force = false)
                assertTrue(throttled is UpdateCheckResult.UpdateAvailable)
                assertEquals(1, http.getTextCount)

                // Force check bypasses throttle
                repo.checkForUpdate(force = true)
                assertEquals(2, http.getTextCount)

                // Matching SHA-256 succeeds and returns content URI
                val validApkBytes = "signed-release-apk-payload".toByteArray()
                val expectedSha = sha256Hex(validApkBytes)
                http.binaryResponses[apkUrl] = validApkBytes
                http.textResponses[checksumUrl] = "$expectedSha  PureRun-v1.0.106-release.apk\n"

                val okInstall = repo.downloadAndVerifyUpdate(info)
                assertTrue(okInstall is UpdateInstallResult.ReadyToInstall)
                assertEquals(
                    "content://purerun/PureRun-v1.0.106-release.apk",
                    (okInstall as UpdateInstallResult.ReadyToInstall).contentUriString
                )
                assertTrue(File(cacheDir, "PureRun-v1.0.106-release.apk").exists())

                // Tampered APK bytes fail SHA-256 verification and delete cached APK immediately
                http.binaryResponses[apkUrl] = "tampered-evil-apk-bytes".toByteArray()
                val mismatchInstall = repo.downloadAndVerifyUpdate(info)
                assertEquals(UpdateInstallResult.ChecksumMismatch, mismatchInstall)
                assertFalse(File(cacheDir, "PureRun-v1.0.106-release.apk").exists())
            } finally {
                cacheDir.deleteRecursively()
            }
        }

    @Test
    fun `returns up to date when already on latest version and fails gracefully offline`() =
        runTest {
            val cacheDir = Files.createTempDirectory("purerun-updater-uptodate").toFile()
            try {
                val http = FakeHttpClient()
                val latestUrl = "https://api.github.com/repos/dwyanelin/run/releases/latest"
                http.textResponses[latestUrl] = """{"tag_name":"v1.0.106","body":"","assets":[]}"""

                val repo = GitHubAppUpdateRepository(
                    runtimeConfig = UpdateRuntimeConfig(
                        installedVersion = AppVersion(code = 106, name = "1.0.106"),
                        githubRepository = "dwyanelin/run"
                    ),
                    httpClient = http,
                    uriProvider = UpdateUriProvider { "content://unused" },
                    clock = Clock { 10_000L },
                    updatesCacheDir = cacheDir
                )

                assertEquals(UpdateCheckResult.UpToDate, repo.checkForUpdate(force = true))

                http.failNextWithIo = true
                assertTrue(repo.checkForUpdate(force = true) is UpdateCheckResult.Failed)

                val badUrlInfo = AppUpdateInfo(
                    version = AppVersion(107, "1.0.107"),
                    releaseNotes = "",
                    apkDownloadUrl = "https://missing/apk",
                    checksumsDownloadUrl = "https://missing/checksums.txt",
                    apkFileName = "a.apk"
                )
                assertTrue(repo.downloadAndVerifyUpdate(badUrlInfo) is UpdateInstallResult.Failed)
            } finally {
                cacheDir.deleteRecursively()
            }
        }
}
