package com.dwyanelin.run.core.domain.port

import com.dwyanelin.run.core.domain.model.AppUpdateInfo
import com.dwyanelin.run.core.domain.model.AppVersion
import com.dwyanelin.run.core.domain.model.UpdateCheckResult
import com.dwyanelin.run.core.domain.model.UpdateInstallResult

public interface AppUpdateRepository {
    public val installedVersion: AppVersion

    public suspend fun checkForUpdate(force: Boolean): UpdateCheckResult

    public suspend fun downloadAndVerifyUpdate(info: AppUpdateInfo): UpdateInstallResult
}
