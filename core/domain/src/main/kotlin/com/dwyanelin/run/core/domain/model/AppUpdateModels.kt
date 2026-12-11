package com.dwyanelin.run.core.domain.model

public class AppUpdateInfo(
    public val version: AppVersion,
    public val releaseNotes: String,
    public val releasePageUrl: String,
    public val apkFileName: String,
    public val expectedSha256: String
) {
    init {
        require(releasePageUrl.isNotBlank()) { "Release page URL must not be blank." }
        require(apkFileName.isNotBlank()) { "APK file name must not be blank." }
        require(expectedSha256.isNotBlank()) { "Expected SHA-256 must not be blank." }
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is AppUpdateInfo) return false
        return version == other.version &&
            releaseNotes == other.releaseNotes &&
            releasePageUrl == other.releasePageUrl &&
            apkFileName == other.apkFileName &&
            expectedSha256 == other.expectedSha256
    }

    override fun hashCode(): Int {
        var result = version.hashCode()
        result = HASH_MULTIPLIER * result + releaseNotes.hashCode()
        result = HASH_MULTIPLIER * result + releasePageUrl.hashCode()
        result = HASH_MULTIPLIER * result + apkFileName.hashCode()
        result = HASH_MULTIPLIER * result + expectedSha256.hashCode()
        return result
    }

    private companion object {
        private const val HASH_MULTIPLIER: Int = 31
    }
}

public sealed interface UpdateCheckResult {
    public object UpToDate : UpdateCheckResult

    public class UpdateAvailable(
        public val info: AppUpdateInfo
    ) : UpdateCheckResult

    public class Failed(
        public val reason: String
    ) : UpdateCheckResult
}
