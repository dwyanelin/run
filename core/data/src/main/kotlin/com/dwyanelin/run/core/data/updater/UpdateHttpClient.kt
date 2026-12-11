package com.dwyanelin.run.core.data.updater

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

public fun interface UpdateHttpClient {
    public suspend fun getText(url: String): String
}

@Singleton
public class HttpsUrlConnectionClient @Inject constructor() : UpdateHttpClient {
    override suspend fun getText(url: String): String = withContext(Dispatchers.IO) {
        val connection = openHttpsConnection(url)
        try {
            verifySuccessStatus(connection)
            connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    private fun openHttpsConnection(url: String): HttpURLConnection {
        require(url.startsWith("https://")) { "Only HTTPS URLs are permitted for update checks." }
        return (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = TIMEOUT_MILLIS
            readTimeout = TIMEOUT_MILLIS
            instanceFollowRedirects = true
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", USER_AGENT)
        }
    }

    private fun verifySuccessStatus(connection: HttpURLConnection) {
        val code = connection.responseCode
        if (code !in HTTP_OK_MIN..HTTP_OK_MAX) {
            throw IOException("HTTP $code while contacting GitHub Releases API.")
        }
    }

    private companion object {
        private const val TIMEOUT_MILLIS: Int = 15_000
        private const val HTTP_OK_MIN: Int = 200
        private const val HTTP_OK_MAX: Int = 299
        private const val USER_AGENT: String = "PureRun-Android"
    }
}
