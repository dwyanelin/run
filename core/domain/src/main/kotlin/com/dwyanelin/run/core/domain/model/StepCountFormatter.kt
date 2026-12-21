package com.dwyanelin.run.core.domain.model

public object StepCountFormatter {
    private const val GROUP_SIZE: Int = 3

    public fun format(stepCount: Int): String {
        val clamped = if (stepCount < 0) 0 else stepCount
        val digits = clamped.toString()
        if (digits.length <= GROUP_SIZE) {
            return digits
        }
        val builder = StringBuilder(digits.length + digits.length / GROUP_SIZE)
        val firstGroupLength = digits.length % GROUP_SIZE
        var index = 0
        if (firstGroupLength > 0) {
            builder.append(digits, 0, firstGroupLength)
            index = firstGroupLength
        }
        while (index < digits.length) {
            if (builder.isNotEmpty()) {
                builder.append(',')
            }
            builder.append(digits, index, index + GROUP_SIZE)
            index += GROUP_SIZE
        }
        return builder.toString()
    }
}
