package com.dwyanelin.run.updater

import android.content.Context
import android.content.Intent
import androidx.core.net.toUri

internal object ReleaseBrowserLauncher {
    private const val ALLOWED_PREFIX = "https://github.com/"

    fun openReleasePage(context: Context, releaseUrl: String) {
        if (!releaseUrl.startsWith(ALLOWED_PREFIX)) {
            return
        }
        val intent = Intent(Intent.ACTION_VIEW, releaseUrl.toUri()).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }
}
