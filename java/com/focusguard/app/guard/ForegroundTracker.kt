package com.focusguard.app.guard

enum class FgEventType { RESUMED, PAUSED, STOPPED, SCREEN_OFF }

/**
 * Turns a time-ordered stream of UsageStats activity events into "which package is in front".
 *
 * It tracks resumed *activities* (package + class), not just packages, so events of the same app that
 * arrive in a different order (A2 resumed before A1 paused) can never make a visible app look "gone".
 * A resumed activity of another package replaces everything else (single foreground app model).
 * Pure Kotlin so it is unit-testable; replaying the same recent events is harmless (idempotent).
 *
 * Known limitation: split-screen / picture-in-picture are reduced to "the most recently resumed app".
 */
class ForegroundTracker {

    private data class Entry(val pkg: String, val cls: String, val sinceMs: Long)

    private val resumed = ArrayList<Entry>()

    /** Package in front, or null when unknown (nothing resumed since the last pause/screen-off). */
    val current: String? get() = resumed.lastOrNull()?.pkg

    /** Event time at which [current] came to the front. */
    val currentSinceMs: Long? get() = resumed.lastOrNull()?.sinceMs

    fun onEvent(type: FgEventType, packageName: String, className: String = "", timeMs: Long = 0L) {
        when (type) {
            FgEventType.RESUMED -> {
                resumed.removeAll { it.pkg != packageName || it.cls == className }
                resumed.add(Entry(packageName, className, timeMs))
            }
            FgEventType.PAUSED, FgEventType.STOPPED ->
                resumed.removeAll { it.pkg == packageName && it.cls == className }
            FgEventType.SCREEN_OFF -> resumed.clear()
        }
    }
}
