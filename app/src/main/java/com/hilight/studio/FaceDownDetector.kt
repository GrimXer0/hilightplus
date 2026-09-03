package com.hilight.studio

import kotlin.math.sqrt

/** What the background position tracker can currently prove. Only [FACE_DOWN] permits output. */
enum class FaceDownState {
    INACTIVE,
    STARTING,
    CHECKING,
    FACE_DOWN,
    NOT_FACE_DOWN,
    UNAVAILABLE,
    STALE,
    START_FAILED,
}

internal const val FACE_DOWN_STALE_AFTER_MS = 5_000L
internal const val PROXIMITY_NEAR_THRESHOLD_CM = 5.0f

/** Fail-closed freshness check shared by notification and renderer-output gates. */
internal fun isFreshFaceDown(
    state: FaceDownState,
    lastSampleElapsedMs: Long,
    nowElapsedMs: Long,
    staleAfterMs: Long = FACE_DOWN_STALE_AFTER_MS,
): Boolean = state == FaceDownState.FACE_DOWN &&
    lastSampleElapsedMs > 0L &&
    nowElapsedMs >= lastSampleElapsedMs &&
    nowElapsedMs - lastSampleElapsedMs <= staleAfterMs

/** Also times out a registration that succeeded but never delivered its first sample. */
internal fun isFaceDownWatchdogStale(
    watchStartedElapsedMs: Long,
    lastSampleElapsedMs: Long,
    nowElapsedMs: Long,
    staleAfterMs: Long = FACE_DOWN_STALE_AFTER_MS,
): Boolean {
    val referenceMs = maxOf(watchStartedElapsedMs, lastSampleElapsedMs)
    return referenceMs > 0L &&
        nowElapsedMs >= referenceMs &&
        nowElapsedMs - referenceMs > staleAfterMs
}

/**
 * Android proximity sensors report distance in centimeters.
 * Binary sensors report 0.0 for near and maximumRange for far.
 * Continuous sensors report actual distance up to maximumRange.
 * Any finite distance less than both maximumRange and [nearThresholdCm] is considered near.
 */
internal fun isProximityNear(
    distance: Float,
    maxRange: Float,
    nearThresholdCm: Float = PROXIMITY_NEAR_THRESHOLD_CM,
): Boolean {
    if (!distance.isFinite() || distance < 0f) return false
    val threshold = if (maxRange.isFinite() && maxRange > 0f) {
        minOf(maxRange, nearThresholdCm)
    } else {
        0f
    }
    return if (threshold > 0f) distance < threshold else distance <= 0f
}

/**
 * Converts gravity and proximity samples into a stable face-down state.
 *
 * Android's positive Z axis points out through the screen, so a negative normalized Z means the
 * screen faces the surface. Separate enter/exit cones prevent edge-angle chatter, and every sample
 * in the settling window must look like plausible gravity so motion cannot win on one lucky frame.
 *
 * In addition to orientation, the proximity sensor must report that the screen is near a surface,
 * preventing false positives when holding the phone upside down in mid-air or while lying down.
 */
internal class FaceDownDetector(
    private val stableMs: Long = 400L,
    private val enterRatio: Float = -0.82f,
    private val exitRatio: Float = -0.65f,
    private val minGravity: Float = 7.0f,
    private val maxGravity: Float = 13.0f,
) {
    private var state = FaceDownState.CHECKING
    private var candidate: FaceDownState? = null
    private var candidateSinceMs = 0L

    private var lastX = 0f
    private var lastY = 0f
    private var lastZ = 1f
    private var hasGravity = false

    private var proximityNear = false
    private var hasProximity = false

    fun reset(): FaceDownState {
        state = FaceDownState.CHECKING
        candidate = null
        candidateSinceMs = 0L
        lastX = 0f
        lastY = 0f
        lastZ = 1f
        hasGravity = false
        proximityNear = false
        hasProximity = false
        return state
    }

    fun updateGravity(x: Float, y: Float, z: Float, nowElapsedMs: Long): FaceDownState {
        lastX = x
        lastY = y
        lastZ = z
        hasGravity = true
        return evaluate(nowElapsedMs)
    }

    fun updateProximity(isNear: Boolean, nowElapsedMs: Long): FaceDownState {
        proximityNear = isNear
        hasProximity = true
        return evaluate(nowElapsedMs)
    }

    fun update(
        x: Float,
        y: Float,
        z: Float,
        nowElapsedMs: Long,
        proximityNear: Boolean = true,
    ): FaceDownState {
        this.proximityNear = proximityNear
        this.hasProximity = true
        return updateGravity(x, y, z, nowElapsedMs)
    }

    private fun evaluate(nowElapsedMs: Long): FaceDownState {
        if (!hasGravity) return state

        val magnitude = sqrt(lastX * lastX + lastY * lastY + lastZ * lastZ)
        val plausible = magnitude.isFinite() && magnitude in minGravity..maxGravity
        val normalizedZ = if (plausible && magnitude > 0f) lastZ / magnitude else 1f
        val isNear = hasProximity && proximityNear

        val target = when (state) {
            FaceDownState.FACE_DOWN -> {
                if (plausible && normalizedZ <= exitRatio && isNear) {
                    FaceDownState.FACE_DOWN
                } else {
                    FaceDownState.NOT_FACE_DOWN
                }
            }
            else -> {
                if (plausible && normalizedZ <= enterRatio && isNear) {
                    FaceDownState.FACE_DOWN
                } else {
                    FaceDownState.NOT_FACE_DOWN
                }
            }
        }

        if (target == state) {
            candidate = null
            return state
        }
        if (candidate != target || nowElapsedMs < candidateSinceMs) {
            candidate = target
            candidateSinceMs = nowElapsedMs
            return state
        }
        if (nowElapsedMs - candidateSinceMs >= stableMs) {
            state = target
            candidate = null
        }
        return state
    }
}
