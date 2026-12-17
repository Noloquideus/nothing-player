package dev.noloquideus.nothingplayer.dna

/** Pure decisions kept separate from WorkManager so enqueue behavior is unit-testable. */
internal object AudioDnaBatchPolicy {
    fun shouldSkip(
        force: Boolean,
        currentProfileHash: String?,
        requestedHash: String,
        task: AudioDnaAnalysisTaskEntity?,
    ): Boolean {
        if (force || currentProfileHash != requestedHash) return false
        return task?.taskStatus() == AudioDnaTaskStatus.COMPLETED || task == null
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
