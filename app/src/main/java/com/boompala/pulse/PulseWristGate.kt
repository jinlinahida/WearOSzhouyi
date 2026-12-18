package com.boompala.pulse

/** Contact and timestamp gate for a single measurement, driven on the main looper. */
internal class PulseWristGate(private val hasWearDetector: Boolean) {
    private var worn = false
    private var contactSince = Long.MIN_VALUE
    private var lastContactChange = Long.MIN_VALUE

    val maySample: Boolean get() = worn
    var restartPending: Boolean = false
        private set

    fun wearDetectorChanged(onWrist: Boolean, timestampNanos: Long) {
        if (hasWearDetector) change(onWrist, timestampNanos)
    }

    fun heartRateContactChanged(hasContact: Boolean, timestampNanos: Long) {
        if (!hasWearDetector) change(hasContact, timestampNanos)
    }

    fun accepts(timestampNanos: Long): Boolean = worn && timestampNanos >= contactSince

    fun consumeRestart(): Boolean = restartPending.also { restartPending = false }

    private fun change(onWrist: Boolean, timestampNanos: Long) {
        if (timestampNanos < lastContactChange) return
        lastContactChange = timestampNanos
        if (onWrist == worn) return
        worn = onWrist
        if (onWrist) contactSince = timestampNanos else restartPending = true
    }
}
