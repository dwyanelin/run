package com.dwyanelin.run.core.domain.service

import com.dwyanelin.run.core.domain.model.AppVersion
import java.util.Locale

public object Sha256ChecksumParser {
    private const val SHA256_HEX_LENGTH: Int = 64
    private val HEX_REGEX: Regex = Regex("^[0-9a-f]{64}$")
    private val WHITESPACE_SPLIT_REGEX: Regex = Regex("\\s+")

    public fun extractExpectedSha256(checksumsContent: String, targetFileName: String): String? {
        val normalizedTarget = targetFileName.trim()
        if (normalizedTarget.isEmpty()) {
            return null
        }
        return checksumsContent
            .lineSequence()
            .firstNotNullOfOrNull { rawLine -> matchLineSha256(rawLine, normalizedTarget) }
    }

    private fun matchLineSha256(rawLine: String, normalizedTarget: String): String? {
        val line = rawLine.trim()
        if (line.isEmpty() || line.startsWith("#")) {
            return null
        }
        val parts = line.split(WHITESPACE_SPLIT_REGEX, limit = 2)
        val candidateHash = parts[0].lowercase(Locale.US)
        val isValidHash =
            candidateHash.length == SHA256_HEX_LENGTH && HEX_REGEX.matches(candidateHash)
        val isMatchingTarget =
            parts.size == 1 || matchesFileName(parts[1], normalizedTarget)
        return if (isValidHash && isMatchingTarget) candidateHash else null
    }

    private fun matchesFileName(rawFileColumn: String, normalizedTarget: String): Boolean {
        val candidateFile = rawFileColumn.removePrefix("*").trim()
        return candidateFile == normalizedTarget || candidateFile.endsWith("/$normalizedTarget")
    }

    public fun verifySha256(
        actualSha256Hex: String,
        checksumsContent: String,
        targetFileName: String
    ): Boolean {
        val normalizedActual = actualSha256Hex.trim().lowercase(Locale.US)
        val isValidActual =
            normalizedActual.length == SHA256_HEX_LENGTH && HEX_REGEX.matches(normalizedActual)
        if (!isValidActual) {
            return false
        }
        return extractExpectedSha256(checksumsContent, targetFileName) == normalizedActual
    }

    public fun parseVersionFromReleaseTag(tagName: String): AppVersion? {
        val cleaned = tagName.trim().removePrefix("v").removePrefix("V")
        val parsedCode = cleaned.substringAfterLast('.').toIntOrNull()
        return if (parsedCode != null && parsedCode > 0) {
            AppVersion(code = parsedCode, name = cleaned)
        } else {
            null
        }
    }
}
