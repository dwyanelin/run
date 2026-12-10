package com.dwyanelin.run.core.data.updater

import com.dwyanelin.run.core.domain.model.AppVersion

public data class UpdateRuntimeConfig(
    val installedVersion: AppVersion,
    val githubRepository: String
)
