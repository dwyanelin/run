package com.dwyanelin.run.core.data.updater

import com.dwyanelin.run.core.data.di.UpdatesCacheDir
import com.dwyanelin.run.core.domain.model.AppUpdateInfo
import com.dwyanelin.run.core.domain.model.AppVersion
import com.dwyanelin.run.core.domain.model.UpdateCheckResult
import com.dwyanelin.run.core.domain.model.UpdateInstallResult
import com.dwyanelin.run.core.domain.port.AppUpdateRepository
import com.dwyanelin.run.core.domain.port.Clock
import com.dwyanelin.run.core.domain.service.Sha256ChecksumParser
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

@Singleton
public class GitHubAppUpdateRepository @Inject constructor(
    private val runtimeConfig: UpdateRuntimeConfig,
    private val httpClient: UpdateHttpClient,
    private val uriProvider: UpdateUriProvider,
    private val clock: Clock,
    @UpdatesCacheDir private val updatesCacheDir: File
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

    override suspend fun downloadAndVerifyUpdate(info: AppUpdateInfo): UpdateInstallResult {
        val safeFileName = File(info.apkFileName).name
        val targetApk = File(updatesCacheDir, safeFileName)
        return try {
            val checksumsText = httpClient.getText(info.checksumsDownloadUrl)
            val actualSha256 = httpClient.downloadToFileAndSha256(
                url = info.apkDownloadUrl,
                destination = targetApk
            )
            val verified = Sha256ChecksumParser.verifySha256(
                actualSha256Hex = actualSha256,
                checksumsContent = checksumsText,
                targetFileName = info.apkFileName
            )
            if (!verified) {
                targetApk.delete()
                UpdateInstallResult.ChecksumMismatch
            } else {
                UpdateInstallResult.ReadyToInstall(uriProvider.getInstallContentUri(targetApk))
            }
        } catch (exception: IOException) {
            targetApk.delete()
            UpdateInstallResult.Failed(exception.message ?: "Download failed")
        } catch (exception: IllegalArgumentException) {
            targetApk.delete()
            UpdateInstallResult.Failed(exception.message ?: "Invalid download URL")
        }
    }

    private fun evaluateRelease(release: GitHubReleaseDto): UpdateCheckResult {
        val remoteVersion = Sha256ChecksumParser.parseVersionFromReleaseTag(release.tagName)
        return when {
            remoteVersion == null ->
                UpdateCheckResult.Failed("Unrecognized release tag: ${release.tagName}")

            !remoteVersion.isNewerThan(installedVersion) ->
                UpdateCheckResult.UpToDate

            else -> buildUpdateAvailableResult(release, remoteVersion)
        }
    }

    private fun buildUpdateAvailableResult(
        release: GitHubReleaseDto,
        remoteVersion: AppVersion
    ): UpdateCheckResult {
        val apkAsset = release.assets.firstOrNull { asset ->
            asset.name.endsWith(".apk", ignoreCase = true) &&
                asset.browserDownloadUrl.startsWith("https://")
        }
        val checksumsAsset = release.assets.firstOrNull { asset ->
            asset.name.equals(CHECKSUMS_FILE_NAME, ignoreCase = true) &&
                asset.browserDownloadUrl.startsWith("https://")
        }
        return if (apkAsset == null || checksumsAsset == null) {
            UpdateCheckResult.Failed("Release assets missing signed APK or checksums.txt")
        } else {
            UpdateCheckResult.UpdateAvailable(
                AppUpdateInfo(
                    version = remoteVersion,
                    releaseNotes = release.body.trim(),
                    apkDownloadUrl = apkAsset.browserDownloadUrl,
                    checksumsDownloadUrl = checksumsAsset.browserDownloadUrl,
                    apkFileName = apkAsset.name
                )
            )
        }
    }

    public companion object {
        public const val CHECK_THROTTLE_MILLIS: Long = 6 * 60 * 60 * 1_000L
        public const val CHECKSUMS_FILE_NAME: String = "checksums.txt"
    }
}
