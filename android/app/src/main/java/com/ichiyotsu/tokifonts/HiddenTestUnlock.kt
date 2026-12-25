package com.ichiyotsu.tokifonts

/** Five deliberate consecutive taps, bounded by both inter-tap and total time. */
internal class HiddenTestUnlock(
    private val maxGapMs: Long = 750,
    private val maxSequenceMs: Long = 2_800,
) {
    private var count = 0
    private var startedAtMs = 0L
    private var lastTapMs = 0L
    private var unlocked = false

    fun tap(nowMs: Long): Boolean {
        if (unlocked) return false
        if (count == 0 || nowMs < lastTapMs ||
            nowMs - lastTapMs > maxGapMs || nowMs - startedAtMs > maxSequenceMs
        ) {
            count = 0
            startedAtMs = nowMs
        }
        lastTapMs = nowMs
        count++
        if (count != 5) return false
        unlocked = true
        return true
    }
}
