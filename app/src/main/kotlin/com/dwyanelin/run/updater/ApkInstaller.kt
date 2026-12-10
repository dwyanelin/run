package com.dwyanelin.run.updater

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.core.net.toUri
import com.dwyanelin.run.R

internal object ApkInstaller {
    private const val APK_MIME_TYPE = "application/vnd.android.package-archive"

    fun launchSystemInstaller(context: Context, contentUriString: String) {
        if (!context.packageManager.canRequestPackageInstalls()) {
            Toast.makeText(
                context,
                context.getString(R.string.update_install_permission_hint),
                Toast.LENGTH_LONG
            ).show()
            val settingsIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                "package:${context.packageName}".toUri()
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(settingsIntent)
            return
        }

        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(contentUriString.toUri(), APK_MIME_TYPE)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(installIntent)
    }
}
