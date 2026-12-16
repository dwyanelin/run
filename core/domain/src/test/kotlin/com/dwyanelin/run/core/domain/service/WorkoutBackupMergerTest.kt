package com.dwyanelin.run.core.domain.service

import com.dwyanelin.run.core.domain.model.Distance
import com.dwyanelin.run.core.domain.model.GeoPoint
import com.dwyanelin.run.core.domain.model.SegmentType
import com.dwyanelin.run.core.domain.model.WorkoutBackupExportResult
import com.dwyanelin.run.core.domain.model.WorkoutBackupImportResult
import com.dwyanelin.run.core.domain.model.WorkoutBackupMergePlan
import com.dwyanelin.run.core.domain.model.WorkoutBackupPayload
import com.dwyanelin.run.core.domain.model.WorkoutSegment
import com.dwyanelin.run.core.domain.model.WorkoutSession
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

class WorkoutBackupMergerTest {
    private fun workout(id: String, endTimeMillis: Long? = 50_000L): WorkoutSession =
        WorkoutSession(
            id = id,
            startTimeMillis = 10_000L,
            endTimeMillis = endTimeMillis,
            segments = listOf(
                WorkoutSegment(
                    id = "$id-seg-0",
                    orderIndex = 0,
                    type = SegmentType.RUNNING,
                    sequenceNumberForType = 1,
                    startTimeMillis = 10_000L,
                    endTimeMillis = endTimeMillis,
                    points = listOf(GeoPoint(25.033, 121.565, 4.0f, 3.0f, 10_000L)),
                    distance = Distance.ofMeters(150.0)
                )
            )
        )

    @Test
    fun `deduplicates against existing ids internal duplicates and active sessions`() {
        val w1Existing = workout("w-1")
        val w2New = workout("w-2")
        val w2Duplicate = workout("w-2")
        val w3Active = workout("w-3", endTimeMillis = null)
        val w4New = workout("w-4")

        val plan = WorkoutBackupMerger.planMerge(
            existingSessionIds = setOf("w-1"),
            incomingWorkouts = listOf(w1Existing, w2New, w2Duplicate, w3Active, w4New)
        )

        assertEquals(listOf(w2New, w4New), plan.workoutsToInsert)
        assertEquals(3, plan.skippedCount)
        assertEquals(1, WorkoutBackupMerger.CURRENT_SCHEMA_VERSION)
    }

    @Test
    fun `validates backup model contracts equality and hashCode`() {
        assertThrows(IllegalArgumentException::class.java) {
            WorkoutBackupPayload(" ", 1, "backup.json")
        }
        assertThrows(IllegalArgumentException::class.java) {
            WorkoutBackupPayload("{}", 0, "backup.json")
        }
        assertThrows(IllegalArgumentException::class.java) {
            WorkoutBackupPayload("{}", 1, " ")
        }
        val payload = WorkoutBackupPayload("{}", 2, "purerun-backup.json")
        val payloadSame = WorkoutBackupPayload("{}", 2, "purerun-backup.json")
        assertEquals(payload, payload)
        assertEquals(payload, payloadSame)
        assertEquals(payload.hashCode(), payloadSame.hashCode())
        assertEquals("{}", payload.jsonContent)
        assertEquals(2, payload.workoutCount)
        assertEquals("purerun-backup.json", payload.suggestedFileName)
        assertNotEquals(payload, WorkoutBackupPayload("[]", 2, "purerun-backup.json"))
        assertNotEquals(payload, WorkoutBackupPayload("{}", 3, "purerun-backup.json"))
        assertNotEquals(payload, WorkoutBackupPayload("{}", 2, "other.json"))
        assertFalse(payload.equals("payload"))

        assertThrows(IllegalArgumentException::class.java) {
            WorkoutBackupMergePlan(emptyList(), -1)
        }
        val w1 = workout("w-1")
        val plan = WorkoutBackupMergePlan(listOf(w1), 1)
        val planSame = WorkoutBackupMergePlan(listOf(w1), 1)
        assertEquals(plan, plan)
        assertEquals(plan, planSame)
        assertEquals(plan.hashCode(), planSame.hashCode())
        assertNotEquals(plan, WorkoutBackupMergePlan(emptyList(), 1))
        assertNotEquals(plan, WorkoutBackupMergePlan(listOf(w1), 2))
        assertFalse(plan.equals("plan"))

        assertSame(WorkoutBackupExportResult.Empty, WorkoutBackupExportResult.Empty)
        val ready = WorkoutBackupExportResult.Ready(payload)
        val readySame = WorkoutBackupExportResult.Ready(payloadSame)
        assertEquals(ready, ready)
        assertEquals(ready, readySame)
        assertEquals(ready.hashCode(), readySame.hashCode())
        assertEquals(payload, ready.payload)
        assertNotEquals(
            ready,
            WorkoutBackupExportResult.Ready(WorkoutBackupPayload("[]", 1, "b.json"))
        )
        assertFalse(ready.equals("ready"))

        val exportFail = WorkoutBackupExportResult.Failed("io")
        val exportFailSame = WorkoutBackupExportResult.Failed("io")
        assertEquals(exportFail, exportFail)
        assertEquals(exportFail, exportFailSame)
        assertEquals(exportFail.hashCode(), exportFailSame.hashCode())
        assertEquals("io", exportFail.reason)
        assertNotEquals(exportFail, WorkoutBackupExportResult.Failed("other"))
        assertFalse(exportFail.equals("fail"))

        assertThrows(IllegalArgumentException::class.java) {
            WorkoutBackupImportResult.Success(-1, 0)
        }
        assertThrows(IllegalArgumentException::class.java) {
            WorkoutBackupImportResult.Success(0, -1)
        }
        val importOk = WorkoutBackupImportResult.Success(2, 1)
        val importOkSame = WorkoutBackupImportResult.Success(2, 1)
        assertEquals(importOk, importOk)
        assertEquals(importOk, importOkSame)
        assertEquals(importOk.hashCode(), importOkSame.hashCode())
        assertEquals(2, importOk.importedCount)
        assertEquals(1, importOk.skippedCount)
        assertNotEquals(importOk, WorkoutBackupImportResult.Success(3, 1))
        assertNotEquals(importOk, WorkoutBackupImportResult.Success(2, 0))
        assertFalse(importOk.equals("ok"))

        val importFail = WorkoutBackupImportResult.Failed("bad json")
        val importFailSame = WorkoutBackupImportResult.Failed("bad json")
        assertEquals(importFail, importFail)
        assertEquals(importFail, importFailSame)
        assertEquals(importFail.hashCode(), importFailSame.hashCode())
        assertEquals("bad json", importFail.reason)
        assertNotEquals(importFail, WorkoutBackupImportResult.Failed("other"))
        assertFalse(importFail.equals("fail"))
    }
}
