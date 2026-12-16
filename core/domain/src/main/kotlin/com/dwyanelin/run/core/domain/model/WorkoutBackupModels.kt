package com.dwyanelin.run.core.domain.model

public class WorkoutBackupPayload(
    public val jsonContent: String,
    public val workoutCount: Int,
    public val suggestedFileName: String
) {
    init {
        require(jsonContent.isNotBlank()) { "Backup JSON content must not be blank." }
        require(workoutCount > 0) { "Backup workout count must be positive." }
        require(suggestedFileName.isNotBlank()) { "Suggested file name must not be blank." }
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is WorkoutBackupPayload) return false
        return jsonContent == other.jsonContent &&
            workoutCount == other.workoutCount &&
            suggestedFileName == other.suggestedFileName
    }

    override fun hashCode(): Int {
        var result = jsonContent.hashCode()
        result = HASH_MULTIPLIER * result + workoutCount
        result = HASH_MULTIPLIER * result + suggestedFileName.hashCode()
        return result
    }

    private companion object {
        private const val HASH_MULTIPLIER: Int = 31
    }
}

public class WorkoutBackupMergePlan(
    workoutsToInsert: List<WorkoutSession>,
    public val skippedCount: Int
) {
    public val workoutsToInsert: List<WorkoutSession> = workoutsToInsert.toList()

    init {
        require(skippedCount >= 0) { "Skipped count must be non-negative." }
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is WorkoutBackupMergePlan) return false
        return workoutsToInsert == other.workoutsToInsert &&
            skippedCount == other.skippedCount
    }

    override fun hashCode(): Int = HASH_MULTIPLIER * workoutsToInsert.hashCode() + skippedCount

    private companion object {
        private const val HASH_MULTIPLIER: Int = 31
    }
}

public sealed interface WorkoutBackupExportResult {
    public object Empty : WorkoutBackupExportResult

    public class Ready(
        public val payload: WorkoutBackupPayload
    ) : WorkoutBackupExportResult {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is Ready) return false
            return payload == other.payload
        }

        override fun hashCode(): Int = payload.hashCode()
    }

    public class Failed(
        public val reason: String
    ) : WorkoutBackupExportResult {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is Failed) return false
            return reason == other.reason
        }

        override fun hashCode(): Int = reason.hashCode()
    }
}

public sealed interface WorkoutBackupImportResult {
    public class Success(
        public val importedCount: Int,
        public val skippedCount: Int
    ) : WorkoutBackupImportResult {
        init {
            require(importedCount >= 0) { "Imported count must be non-negative." }
            require(skippedCount >= 0) { "Skipped count must be non-negative." }
        }

        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is Success) return false
            return importedCount == other.importedCount &&
                skippedCount == other.skippedCount
        }

        override fun hashCode(): Int = HASH_MULTIPLIER * importedCount + skippedCount

        private companion object {
            private const val HASH_MULTIPLIER: Int = 31
        }
    }

    public class Failed(
        public val reason: String
    ) : WorkoutBackupImportResult {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is Failed) return false
            return reason == other.reason
        }

        override fun hashCode(): Int = reason.hashCode()
    }
}
