package com.dwyanelin.run.core.data.updater

import com.dwyanelin.run.core.domain.model.AppVersion
import com.dwyanelin.run.core.domain.model.UpdateCheckResult
import com.dwyanelin.run.core.domain.port.Clock
import java.io.IOException
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class GitHubAppUpdateRepositoryTest {
    private class FakeHttpClient : UpdateHttpClient {
        val textResponses = mutableMapOf<String, String>()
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
    }

    @Test
    fun `detects newer release verifies checksums entry and throttles checks`() = runTest {
        var nowMillis = 10_000L
        val http = FakeHttpClient()
        val latestUrl = "https://api.github.com/repos/dwyanelin/run/releases/latest"
        val releasePage = "https://github.com/dwyanelin/run/releases/tag/v1.0.107"
        val dlBase = "https://github.com/dwyanelin/run/releases/download/v1.0.107"
        val checksumUrl = "$dlBase/checksums.txt"
        val apkDownloadUrl = "$dlBase/PureRun-v1.0.107-release.apk"
        val validSha = "a".repeat(64)

        http.textResponses[latestUrl] = """
            {
              "tag_name": "v1.0.107",
              "html_url": "$releasePage",
              "body": "PureRun v1.0.107 release",
              "assets": [
                {
                  "name": "PureRun-v1.0.107-release.apk",
                  "browser_download_url": "$apkDownloadUrl"
                },
                {
                  "name": "checksums.txt",
                  "browser_download_url": "$checksumUrl"
                }
              ]
            }
        """.trimIndent()
        http.textResponses[checksumUrl] = "$validSha  PureRun-v1.0.107-release.apk\n"

        val repo = GitHubAppUpdateRepository(
            runtimeConfig = UpdateRuntimeConfig(
                installedVersion = AppVersion(code = 106, name = "1.0.106"),
                githubRepository = "dwyanelin/run"
            ),
            httpClient = http,
            clock = Clock { nowMillis }
        )

        val firstCheck = repo.checkForUpdate(force = false)
        assertTrue(firstCheck is UpdateCheckResult.UpdateAvailable)
        val info = (firstCheck as UpdateCheckResult.UpdateAvailable).info
        assertEquals(107, info.version.code)
        assertEquals(releasePage, info.releasePageUrl)
        assertEquals(validSha, info.expectedSha256)
        assertEquals(2, http.getTextCount)

        // Throttled check within 6h reuses cached result without extra network requests
        nowMillis += 60_000L
        val throttled = repo.checkForUpdate(force = false)
        assertTrue(throttled is UpdateCheckResult.UpdateAvailable)
        assertEquals(2, http.getTextCount)

        // Force check bypasses throttle
        repo.checkForUpdate(force = true)
        assertEquals(4, http.getTextCount)
    }

    @Test
    fun `returns up to date rejects missing checksums and fails gracefully offline`() = runTest {
        val http = FakeHttpClient()
        val latestUrl = "https://api.github.com/repos/dwyanelin/run/releases/latest"
        http.textResponses[latestUrl] = """{"tag_name":"v1.0.106","body":"","assets":[]}"""

        val repo = GitHubAppUpdateRepository(
            runtimeConfig = UpdateRuntimeConfig(
                installedVersion = AppVersion(code = 106, name = "1.0.106"),
                githubRepository = "dwyanelin/run"
            ),
            httpClient = http,
            clock = Clock { 10_000L }
        )

        assertEquals(UpdateCheckResult.UpToDate, repo.checkForUpdate(force = true))

        http.textResponses[latestUrl] = """
            {
              "tag_name": "v1.0.108",
              "html_url": "https://github.com/dwyanelin/run/releases/tag/v1.0.108",
              "body": "",
              "assets": [
                {
                  "name": "PureRun-v1.0.108-release.apk",
                  "browser_download_url": "https://x/a.apk"
                }
              ]
            }
        """.trimIndent()
        assertTrue(repo.checkForUpdate(force = true) is UpdateCheckResult.Failed)

        http.failNextWithIo = true
        assertTrue(repo.checkForUpdate(force = true) is UpdateCheckResult.Failed)
    }
}
