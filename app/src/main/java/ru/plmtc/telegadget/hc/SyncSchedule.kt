package ru.plmtc.telegadget.hc

/** Uses elapsed realtime, including time spent in deep sleep. */
internal class SyncSchedule(private var lastStart: Long) {
    private var initialSyncPending = true

    data class Decision(val sync: Boolean, val delayMs: Long)

    fun update(
        now: Long,
        intervalMs: Long,
        screenOff: Boolean,
        force: Boolean = false,
        onConnect: Boolean = false,
    ): Decision {
        val due = now - lastStart >= intervalMs
        val sync = force || due || (onConnect && (initialSyncPending || !screenOff))
        if (sync) {
            initialSyncPending = false
            lastStart = now
        }
        return Decision(sync, intervalMs - (now - lastStart))
    }
}
