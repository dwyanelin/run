package com.dwyanelin.run.core.domain.port

import com.dwyanelin.run.core.domain.model.AppVersion
import com.dwyanelin.run.core.domain.model.UpdateCheckResult

public interface AppUpdateRepository {
    public val installedVersion: AppVersion

    public suspend fun checkForUpdate(force: Boolean): UpdateCheckResult
}
