package com.hilight.core;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertFalse;

import java.util.Arrays;
import java.util.Random;

import org.json.JSONObject;
import org.junit.Test;

public final class RendererTest {

    @Test
    public void randomFadeAdvancesOnlyFromTheSuppliedMonotonicTime() throws Exception {
        JSONObject config = new JSONObject()
                .put("mode", "random")
                .put("randomIntervalMs", 1_000)
                .put("randomSmooth", true)
                .put("randomPerLed", true);

        Renderer renderer = new Renderer(new Random(7));
        int[] start = renderer.frame(config, 10_000, 8);
        int[] halfway = renderer.frame(config, 10_500, 8);

        assertFalse(Arrays.equals(start, halfway));

        // A second renderer with the same seed and elapsed times produces the same frames. Epoch
        // wall time between these calls is intentionally irrelevant.
        Renderer replay = new Renderer(new Random(7));
        assertArrayEquals(start, replay.frame(config, 10_000, 8));
        assertArrayEquals(halfway, replay.frame(config, 10_500, 8));
    }

    @Test
    public void strobeDoubleBurstRendersCorrectly() throws Exception {
        JSONObject config = new JSONObject()
                .put("mode", "strobe")
                .put("speedMs", 1_000)
                .put("color", 0xFFFF0000L);

        Renderer renderer = new Renderer();

        // At t = 140ms (phase 0.14, peak of first pulse): bright red
        int[] burst1 = renderer.frame(config, 140, 8);
        int red1 = (burst1[0] >> 16) & 0xFF;
        org.junit.Assert.assertTrue(red1 > 180);

        // At t = 700ms (phase 0.70, calm floor): subtle low red
        int[] floor = renderer.frame(config, 700, 8);
        int redFloor = (floor[0] >> 16) & 0xFF;
        org.junit.Assert.assertTrue(redFloor < 30);
    }
}
