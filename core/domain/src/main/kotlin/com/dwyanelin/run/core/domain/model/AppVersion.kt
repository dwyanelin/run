package com.dwyanelin.run.core.domain.model

public class AppVersion(
    public val code: Int,
    public val name: String
) {
    init {
        require(code > 0) { "Version code must be positive." }
        require(name.isNotBlank()) { "Version name must not be blank." }
    }

    public fun isNewerThan(other: AppVersion): Boolean = code > other.code

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is AppVersion) return false
        return code == other.code && name == other.name
    }

    override fun hashCode(): Int = 31 * code + name.hashCode()

    override fun toString(): String = "$name ($code)"
}
