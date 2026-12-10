package com.dwyanelin.run.core.data.updater

import android.content.Context
import androidx.core.content.FileProvider
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

public fun interface UpdateUriProvider {
    public fun getInstallContentUri(apkFile: File): String
}

@Singleton
public class AndroidFileProviderUriProvider @Inject constructor(
    @ApplicationContext private val context: Context
) : UpdateUriProvider {
    override fun getInstallContentUri(apkFile: File): String = FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        apkFile
    ).toString()
}
