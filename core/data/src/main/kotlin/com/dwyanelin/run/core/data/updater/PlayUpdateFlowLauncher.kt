package com.dwyanelin.run.core.data.updater

import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest

public interface PlayUpdateFlowLauncher {
    public fun launchFlexibleUpdate(launcher: ActivityResultLauncher<IntentSenderRequest>): Boolean
}
