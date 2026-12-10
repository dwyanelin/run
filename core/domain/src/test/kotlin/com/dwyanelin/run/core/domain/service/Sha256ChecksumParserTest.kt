package com.dwyanelin.run.core.domain.service

import com.dwyanelin.run.core.domain.model.AppVersion
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class Sha256ChecksumParserTest {
    private val validHash =
        "a3f5c8e90123456789abcdef0123456789abcdef0123456789abcdef01234567"
    private val otherHash =
        "ffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffff"

    @Test
    fun `extracts and verifies sha256 checksums across gnu coreutils formats`() {
        val nonHex64 = "z".repeat(64)
        val checksums = """
            # Release SHA-256 checksums
            
            not_a_64_char_hash  PureRun-v1.0.106-release.apk
            $nonHex64  PureRun-v1.0.106-release.apk
            $otherHash  other-artifact.apk
            ${validHash.uppercase()}  *release/PureRun-v1.0.106-release.apk
        """.trimIndent()

        assertNull(Sha256ChecksumParser.extractExpectedSha256(checksums, "   "))
        assertNull(Sha256ChecksumParser.extractExpectedSha256(checksums, "missing.apk"))
        assertEquals(
            validHash,
            Sha256ChecksumParser.extractExpectedSha256(checksums, "PureRun-v1.0.106-release.apk")
        )
        assertEquals(
            otherHash,
            Sha256ChecksumParser.extractExpectedSha256(checksums, "other-artifact.apk")
        )
        assertEquals(
            validHash,
            Sha256ChecksumParser.extractExpectedSha256(validHash, "PureRun-v1.0.106-release.apk")
        )

        assertTrue(
            Sha256ChecksumParser.verifySha256(
                actualSha256Hex = validHash.uppercase(),
                checksumsContent = checksums,
                targetFileName = "PureRun-v1.0.106-release.apk"
            )
        )
        assertFalse(
            Sha256ChecksumParser.verifySha256(
                actualSha256Hex = otherHash,
                checksumsContent = checksums,
                targetFileName = "PureRun-v1.0.106-release.apk"
            )
        )
        assertFalse(
            Sha256ChecksumParser.verifySha256(
                actualSha256Hex = "short",
                checksumsContent = checksums,
                targetFileName = "PureRun-v1.0.106-release.apk"
            )
        )
        assertFalse(
            Sha256ChecksumParser.verifySha256(
                actualSha256Hex = "g".repeat(64),
                checksumsContent = checksums,
                targetFileName = "PureRun-v1.0.106-release.apk"
            )
        )
        assertFalse(
            Sha256ChecksumParser.verifySha256(
                actualSha256Hex = validHash,
                checksumsContent = checksums,
                targetFileName = "unknown.apk"
            )
        )
    }

    @Test
    fun `parses monotonic versionCode and versionName from release tags`() {
        assertEquals(
            AppVersion(code = 106, name = "1.0.106"),
            Sha256ChecksumParser.parseVersionFromReleaseTag("v1.0.106")
        )
        assertEquals(
            AppVersion(code = 106, name = "1.0.106"),
            Sha256ChecksumParser.parseVersionFromReleaseTag("V1.0.106")
        )
        assertEquals(
            AppVersion(code = 7, name = "1.0.7"),
            Sha256ChecksumParser.parseVersionFromReleaseTag("1.0.7")
        )
        assertNull(Sha256ChecksumParser.parseVersionFromReleaseTag("   "))
        assertNull(Sha256ChecksumParser.parseVersionFromReleaseTag("v"))
        assertNull(Sha256ChecksumParser.parseVersionFromReleaseTag("v1.0.beta"))
        assertNull(Sha256ChecksumParser.parseVersionFromReleaseTag("v1.0.0"))
        assertNull(Sha256ChecksumParser.parseVersionFromReleaseTag("v1.0.-2"))
    }
}
