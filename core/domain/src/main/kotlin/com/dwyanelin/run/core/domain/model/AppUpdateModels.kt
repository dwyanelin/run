package com.dwyanelin.run.core.domain.model

public enum class AppUpdateInstallState {
    IDLE,
    DOWNLOADING,
    DOWNLOADED,
    INSTALLING,
    FAILED
}

public sealed interface UpdateCheckResult {
    public object UpToDate : UpdateCheckResult

    public class UpdateAvailable(
        public val availableVersionCode: Int
    ) : UpdateCheckResult {
        init {
            require(availableVersionCode > 0) {
                "Available version code must be positive."
            }
        }

        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is UpdateAvailable) return false
            return availableVersionCode == other.availableVersionCode
        }

        override fun hashCode(): Int = availableVersionCode
    }

    public object DownloadedReadyToInstall : UpdateCheckResult

    public object UnavailableOutsidePlay : UpdateCheckResult

    public class Failed(
        public val reason: String
    ) : UpdateCheckResult {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is Failed) return false
            return reason == other.reason
        }

        override fun hashCode(): Int = reason.hashCode()
    }
}
