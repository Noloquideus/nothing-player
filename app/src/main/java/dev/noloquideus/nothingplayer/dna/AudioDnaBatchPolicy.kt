package dev.noloquideus.nothingplayer.dna

/** Pure decisions kept separate from WorkManager so enqueue behavior is unit-testable. */
internal object AudioDnaBatchPolicy {
    fun shouldSkip(
        force: Boolean,
        currentProfileHash: String?,
        requestedHash: String,
        task: AudioDnaAnalysisTaskEntity?,
        automatic: Boolean = false,
        workIsActive: Boolean = false,
    ): Boolean {
        if (force) return false
        return when (task?.taskStatus()) {
            AudioDnaTaskStatus.PENDING,
            AudioDnaTaskStatus.RUNNING -> workIsActive
            AudioDnaTaskStatus.PAUSED -> true
            AudioDnaTaskStatus.FAILED,
            AudioDnaTaskStatus.CANCELLED -> automatic
            AudioDnaTaskStatus.COMPLETED -> currentProfileHash == requestedHash
            null -> currentProfileHash == requestedHash
        }
    }

    fun normalizedStatus(status: AudioDnaTaskStatus): AudioDnaTaskStatus = when (status) {
        AudioDnaTaskStatus.RUNNING -> AudioDnaTaskStatus.PENDING
        else -> status
    }

    fun shouldReplaceWork(force: Boolean, currentProfileHash: String?, requestedHash: String, task: AudioDnaAnalysisTaskEntity?): Boolean {
        if (force || task == null) return true
        return task.taskStatus() == AudioDnaTaskStatus.FAILED ||
            task.taskStatus() == AudioDnaTaskStatus.CANCELLED ||
            (task.taskStatus() == AudioDnaTaskStatus.COMPLETED && currentProfileHash != requestedHash)
    }
}
