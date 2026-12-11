package com.dwyanelin.run.core.data.updater

import com.dwyanelin.run.core.domain.model.AppUpdateInfo
import com.dwyanelin.run.core.domain.model.AppVersion
import com.dwyanelin.run.core.domain.model.UpdateCheckResult
import com.dwyanelin.run.core.domain.port.AppUpdateRepository
import com.dwyanelin.run.core.domain.port.Clock
import com.dwyanelin.run.core.domain.service.Sha256ChecksumParser
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

@Singleton
public class GitHubAppUpdateRepository @Inject constructor(
    private val runtimeConfig: UpdateRuntimeConfig,
    private val httpClient: UpdateHttpClient,
    private val clock: Clock
) : AppUpdateRepository {
    private val json: Json = Json { ignoreUnknownKeys = true }

    @Volatile
    private var lastCheckTimestampMillis: Long = 0L

    @Volatile
    private var lastSuccessfulResult: UpdateCheckResult? = null

    override val installedVersion: AppVersion
        get() = runtimeConfig.installedVersion

    override suspend fun checkForUpdate(force: Boolean): UpdateCheckResult {
        val now = clock.currentTimeMillis()
        val cached = lastSuccessfulResult
        if (!force && cached != null && now - lastCheckTimestampMillis < CHECK_THROTTLE_MILLIS) {
            return cached
        }
        return try {
            val endpoint =
                "https://api.github.com/repos/${runtimeConfig.githubRepository}/releases/latest"
            val payload = httpClient.getText(endpoint)
            val release = json.decodeFromString<GitHubReleaseDto>(payload)
            val result = evaluateRelease(release)
            lastCheckTimestampMillis = now
            lastSuccessfulResult = result
            result
        } catch (exception: IOException) {
            UpdateCheckResult.Failed(exception.message ?: "Network error")
        } catch (exception: SerializationException) {
            UpdateCheckResult.Failed(exception.message ?: "Malformed release response")
        } catch (exception: IllegalArgumentException) {
            UpdateCheckResult.Failed(exception.message ?: "Invalid release metadata")
        }
    }

    private suspend fun evaluateRelease(release: GitHubReleaseDto): UpdateCheckResult {
        val remoteVersion = Sha256ChecksumParser.parseVersionFromReleaseTag(release.tagName)
        return when {
            remoteVersion == null ->
                UpdateCheckResult.Failed("Unrecognized release tag: ${release.tagName}")

            !remoteVersion.isNewerThan(installedVersion) ->
                UpdateCheckResult.UpToDate

            else -> buildVerifiedUpdateInfo(release, remoteVersion)
        }
    }

    private suspend fun buildVerifiedUpdateInfo(
        release: GitHubReleaseDto,
        remoteVersion: AppVersion
    ): UpdateCheckResult {
        val apkAsset = release.assets.firstOrNull { asset ->
            asset.name.endsWith(".apk", ignoreCase = true)
        }
        val checksumsAsset = release.assets.firstOrNull { asset ->
            asset.name.equals(CHECKSUMS_FILE_NAME, ignoreCase = true) &&
                asset.browserDownloadUrl.startsWith("https://")
        }
        val fallbackUrl =
            "https://github.com/${runtimeConfig.githubRepository}/releases/tag/${release.tagName}"
        val releasePageUrl =
            release.htmlUrl.takeIf { it.startsWith("https://github.com/") } ?: fallbackUrl
        val expectedSha256 = if (apkAsset != null && checksumsAsset != null) {
            val checksumsText = httpClient.getText(checksumsAsset.browserDownloadUrl)
            Sha256ChecksumParser.extractExpectedSha256(checksumsText, apkAsset.name)
        } else {
            null
        }
        return if (apkAsset == null || expectedSha256 == null) {
            UpdateCheckResult.Failed("Release missing signed APK or verified SHA-256 checksum")
        } else {
            UpdateCheckResult.UpdateAvailable(
                AppUpdateInfo(
                    version = remoteVersion,
                    releaseNotes = release.body.trim(),
                    releasePageUrl = releasePageUrl,
                    apkFileName = apkAsset.name,
                    expectedSha256 = expectedSha256
                )
            )
        }
    }

    public companion object {
        public const val CHECK_THROTTLE_MILLIS: Long = 6 * 60 * 60 * 1_000L
        public const val CHECKSUMS_FILE_NAME: String = "checksums.txt"
    }
}
