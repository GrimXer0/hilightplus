package com.hilight.core;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertEquals;

import org.junit.Test;

public final class SafetyGuardTest {

    private static final int[] RED = {0xFFFF0000};

    @Test
    public void outputPassesThroughWithoutDutyLimitResting() {
        SafetyGuard guard = new SafetyGuard(100, 0.5, 1_000, 20, 0.5);

        for (int now = 0; now <= 100; now += 10) {
            assertArrayEquals(RED, guard.apply(RED, now, 1.0));
        }
        assertFalse(guard.isResting());
        assertEquals(0, guard.dutyPercent());
    }

    @Test
    public void sustainedLightDoesNotTaper() {
        SafetyGuard guard = new SafetyGuard(1_000, 0.5, 20, 20, 0.5);

        assertArrayEquals(RED, guard.apply(RED, 0, 1.0));
        assertArrayEquals(RED, guard.apply(RED, 10, 1.0));
        assertArrayEquals(RED, guard.apply(RED, 20, 1.0));
        assertArrayEquals(RED, guard.apply(RED, 30, 1.0));
    }

    @Test
    public void dimScalingAppliesCorrectly() {
        SafetyGuard guard = new SafetyGuard(1_000, 0.5, 100, 20, 0.5);

        assertArrayEquals(new int[]{Renderer.scale(RED[0], 0.5)}, guard.apply(RED, 0, 0.5));
    }

    @Test
    public void darkFramePassesThrough() {
        SafetyGuard guard = new SafetyGuard(1_000, 0.5, 20, 20, 0.5);

        assertArrayEquals(new int[]{0}, guard.apply(new int[]{0}, 20, 1.0));
    }
}
