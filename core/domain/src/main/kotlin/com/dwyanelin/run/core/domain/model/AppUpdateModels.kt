package com.dwyanelin.run.core.domain.model

public class AppUpdateInfo(
    public val version: AppVersion,
    public val releaseNotes: String,
    public val apkDownloadUrl: String,
    public val checksumsDownloadUrl: String,
    public val apkFileName: String
) {
    init {
        require(apkDownloadUrl.isNotBlank()) { "APK download URL must not be blank." }
        require(checksumsDownloadUrl.isNotBlank()) { "Checksums download URL must not be blank." }
        require(apkFileName.isNotBlank()) { "APK file name must not be blank." }
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is AppUpdateInfo) return false
        return version == other.version &&
            releaseNotes == other.releaseNotes &&
            apkDownloadUrl == other.apkDownloadUrl &&
            checksumsDownloadUrl == other.checksumsDownloadUrl &&
            apkFileName == other.apkFileName
    }

    override fun hashCode(): Int {
        var result = version.hashCode()
        result = HASH_MULTIPLIER * result + releaseNotes.hashCode()
        result = HASH_MULTIPLIER * result + apkDownloadUrl.hashCode()
        result = HASH_MULTIPLIER * result + checksumsDownloadUrl.hashCode()
        result = HASH_MULTIPLIER * result + apkFileName.hashCode()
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

public sealed interface UpdateInstallResult {
    public class ReadyToInstall(
        public val contentUriString: String
    ) : UpdateInstallResult

    public object ChecksumMismatch : UpdateInstallResult

    public class Failed(
        public val reason: String
    ) : UpdateInstallResult
}
