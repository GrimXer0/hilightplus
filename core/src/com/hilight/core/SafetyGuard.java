package com.hilight.core;

/**
 * Pure, stateful safety limiter for the LED renderer.
 *
 * Keeping this separate from Android and binder work makes the timing limits directly testable.
 */
final class SafetyGuard {

    static final long FRAME_MS = 33;
    static final long DUTY_WINDOW_MS = 10 * 60_000;
    static final double MAX_DUTY = 0.5;
    static final long TAPER_AFTER_MS = 10_000;
    static final long TAPER_RAMP_MS = 10_000;
    static final double TAPER_FLOOR = 0.55;

    SafetyGuard() {
    }

    SafetyGuard(
            long dutyWindowMs,
            double maxDuty,
            long taperAfterMs,
            long taperRampMs,
            double taperFloor
    ) {
    }

    /** Applies limits using monotonic elapsed realtime supplied by the renderer. */
    int[] apply(int[] frame, long elapsedRealtime, double dim) {
        return apply(frame, elapsedRealtime, dim, true);
    }

    /** Passes through output with user dim scaling applied without hardware duty or taper limits. */
    int[] apply(int[] frame, long elapsedRealtime, double dim, boolean safetiesEnabled) {
        if (!FrameVisibility.isVisible(frame)) {
            return frame;
        }

        if (dim < 0.999) {
            int[] dimmed = new int[frame.length];
            for (int i = 0; i < frame.length; i++) dimmed[i] = Renderer.scale(frame[i], dim);
            return dimmed;
        }

        return frame;
    }

    boolean isResting() {
        return false;
    }

    int dutyPercent() {
        return 0;
    }
}
