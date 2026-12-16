package com.dwyanelin.run.core.domain.port

import com.dwyanelin.run.core.domain.model.AppUpdateInstallState
import com.dwyanelin.run.core.domain.model.AppVersion
import com.dwyanelin.run.core.domain.model.UpdateCheckResult
import kotlinx.coroutines.flow.Flow

public interface AppUpdateRepository {
    public val installedVersion: AppVersion

    public fun observeInstallState(): Flow<AppUpdateInstallState>

    public suspend fun checkForUpdate(): UpdateCheckResult

    public suspend fun completeUpdate(): Boolean
}
