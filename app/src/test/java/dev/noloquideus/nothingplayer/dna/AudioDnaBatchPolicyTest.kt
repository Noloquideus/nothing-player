package dev.noloquideus.nothingplayer.dna

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioDnaBatchPolicyTest {
    @Test
    fun currentProfileWithoutTaskIsAlreadyComplete() {
        assertTrue(AudioDnaBatchPolicy.shouldSkip(false, "hash", "hash", null))
    }

    @Test
    fun staleProfileIsEnqueuedEvenWhenTaskWasCompletedForAnotherHash() {
        val task = AudioDnaAnalysisTaskEntity(
            trackUri = "track",
            sourceHash = "new",
            createdAt = 1,
            updatedAt = 1,
            status = AudioDnaTaskStatus.COMPLETED.name,
        )
        assertFalse(AudioDnaBatchPolicy.shouldSkip(false, "old", "new", task))
    }

    @Test
    fun forceAlwaysEnqueues() {
        val task = AudioDnaAnalysisTaskEntity(
            trackUri = "track",
            sourceHash = "hash",
            createdAt = 1,
            updatedAt = 1,
            status = AudioDnaTaskStatus.COMPLETED.name,
        )
        assertFalse(AudioDnaBatchPolicy.shouldSkip(true, "hash", "hash", task))
    }

    @Test
    fun runningTaskIsRecoveredToPending() {
        assertTrue(AudioDnaBatchPolicy.normalizedStatus(AudioDnaTaskStatus.RUNNING) == AudioDnaTaskStatus.PENDING)
    }

    @Test
    fun failedTaskCanBeRetriedWithoutForce() {
        val task = AudioDnaAnalysisTaskEntity("track", "hash", createdAt = 1, updatedAt = 1, status = AudioDnaTaskStatus.FAILED.name)
        assertTrue(AudioDnaBatchPolicy.shouldReplaceWork(false, null, "hash", task))
    }

    @Test
    fun pendingTaskKeepsWorkManagerDeduplication() {
        val task = AudioDnaAnalysisTaskEntity("track", "hash", createdAt = 1, updatedAt = 1, status = AudioDnaTaskStatus.PENDING.name)
        assertFalse(AudioDnaBatchPolicy.shouldReplaceWork(false, null, "hash", task))
    }

    @Test
    fun automaticSchedulerDoesNotRetryFailedTasksAfterRestart() {
        val task = AudioDnaAnalysisTaskEntity("track", "hash", createdAt = 1, updatedAt = 1, status = AudioDnaTaskStatus.FAILED.name)
        assertTrue(AudioDnaBatchPolicy.shouldSkip(false, null, "hash", task, automatic = true))
    }

    @Test
    fun automaticSchedulerDoesNotRetryCancelledTasksAfterRestart() {
        val task = AudioDnaAnalysisTaskEntity("track", "hash", createdAt = 1, updatedAt = 1, status = AudioDnaTaskStatus.CANCELLED.name)
        assertTrue(AudioDnaBatchPolicy.shouldSkip(false, null, "hash", task, automatic = true))
    }

    @Test
    fun pausedTaskIsDurableUntilExplicitResume() {
        val task = AudioDnaAnalysisTaskEntity("track", "hash", createdAt = 1, updatedAt = 1, status = AudioDnaTaskStatus.PAUSED.name)
        assertTrue(AudioDnaBatchPolicy.shouldSkip(false, null, "hash", task, automatic = true))
    }

    @Test
    fun pendingTaskWithNoWorkCanBeRecovered() {
        val task = AudioDnaAnalysisTaskEntity("track", "hash", createdAt = 1, updatedAt = 1, status = AudioDnaTaskStatus.PENDING.name)
        assertFalse(AudioDnaBatchPolicy.shouldSkip(false, null, "hash", task, automatic = true, workIsActive = false))
        assertTrue(AudioDnaBatchPolicy.shouldSkip(false, null, "hash", task, automatic = true, workIsActive = true))
    }
}
