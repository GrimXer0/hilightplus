package com.hilight.studio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GuardStateTest {

    @Test
    fun `nothing suppresses a healthy phone`() {
        assertNull(GuardState().suppression())
    }

    @Test
    fun `face down gate defaults off and fails closed when enabled`() {
        assertNull(GuardState(faceDown = false).suppression())
        assertEquals(
            Suppression.NOT_FACE_DOWN,
            GuardState(faceDownOnly = true, faceDown = false).suppression(),
        )
        assertNull(GuardState(faceDownOnly = true, faceDown = true).suppression())
    }

    @Test
    fun `global face down gate covers notification and privacy suppression`() {
        val state = GuardState(faceDownOnly = true, faceDown = false)

        assertEquals(Suppression.NOT_FACE_DOWN, state.alertSuppression())
    }

    @Test
    fun `screen off explanation keeps its existing priority`() {
        assertEquals(
            Suppression.SCREEN_ON,
            GuardState(
                screenOffOnly = true,
                screenOn = true,
                faceDownOnly = true,
                faceDown = false,
            ).suppression(),
        )
    }

    @Test
    fun `manual preview bypasses only face down gate`() {
        val faceGate = GuardState(faceDownOnly = true, faceDown = false)
        val saverGate = faceGate.copy(powerSaveMode = true)

        assertNull(faceGate.outputSuppression(true, AlertSource.PREVIEW))
        assertEquals(
            Suppression.NOT_FACE_DOWN,
            faceGate.outputSuppression(true, AlertSource.NOTIFICATION),
        )
        assertEquals(
            Suppression.POWER_SAVER,
            saverGate.outputSuppression(true, AlertSource.PREVIEW),
        )
    }

    @Test
    fun `battery saver alert bypasses power saver guard but respects face down gate`() {
        val faceGate = GuardState(faceDownOnly = true, faceDown = false, powerSaveMode = true)
        // Gated by face down when faceDownOnly is on
        assertEquals(
            Suppression.NOT_FACE_DOWN,
            faceGate.outputSuppression(true, AlertSource.BATTERY_SAVER),
        )
        // Allowed when face down (or faceDownOnly = false) even with powerSaveMode = true
        val faceDownSaver = faceGate.copy(faceDown = true)
        assertNull(faceDownSaver.outputSuppression(true, AlertSource.BATTERY_SAVER))
    }

    @Test
    fun `battery saver pauses the array at any level`() {
        assertEquals(
            Suppression.POWER_SAVER,
            GuardState(powerSaveMode = true, batteryPct = 90).suppression(),
        )
    }

    @Test
    fun `battery saver can be opted out of`() {
        assertNull(GuardState(saverGuard = false, powerSaveMode = true).suppression())
    }

    @Test
    fun `low battery does not pause the array`() {
        assertNull(GuardState(batteryPct = 1).suppression())
        assertNull(GuardState(batteryPct = 9).suppression())
    }

    @Test
    fun `charging does not pause the array but battery saver does`() {
        assertNull(GuardState(batteryPct = 100).suppression())
        assertEquals(
            Suppression.POWER_SAVER,
            GuardState(batteryPct = 100, powerSaveMode = true).suppression(),
        )
    }

    @Test
    fun `screen-off-only outranks every power rule`() {
        assertEquals(
            Suppression.SCREEN_ON,
            GuardState(
                screenOffOnly = true,
                screenOn = true,
                powerSaveMode = true,
                batteryPct = 1,
            ).suppression(),
        )
    }

    // ---------------------------------------------------------------- notification flashes

    @Test
    fun `the screen-off-only switch darkens the always-on look but not a flash`() {
        val s = GuardState(screenOffOnly = true, screenOn = true)
        assertEquals(Suppression.SCREEN_ON, s.suppression())
        assertNull(s.alertSuppression())
    }

    @Test
    fun `battery saver silences a flash too`() {
        assertEquals(
            Suppression.POWER_SAVER,
            GuardState(powerSaveMode = true).alertSuppression(),
        )
    }

    @Test
    fun `a low battery does not silence a flash`() {
        assertNull(GuardState(batteryPct = 2).alertSuppression())
    }

    @Test
    fun `screen on plus a real reason still silences a flash`() {
        // the exemption is for the screen switch alone, not a blanket pass
        val s = GuardState(screenOffOnly = true, screenOn = true, powerSaveMode = true)
        assertEquals(Suppression.POWER_SAVER, s.alertSuppression())
    }

    @Test
    fun `power saver suppression remains active regardless of safetiesEnabled`() {
        val s = GuardState(safetiesEnabled = false, powerSaveMode = true, batteryPct = 1)
        assertEquals(Suppression.POWER_SAVER, s.suppression())
        assertEquals(Suppression.POWER_SAVER, s.alertSuppression())
    }

    @Test
    fun `battery color scales hue smoothly from red at 0 pct to green at 100 pct`() {
        val red = batteryColorForPct(0)
        val yellow = batteryColorForPct(50)
        val green = batteryColorForPct(100)

        // Red (0%): Red component 255, Green 0
        assertEquals(0xFF, (red shr 16) and 0xFF)
        assertEquals(0x00, (red shr 8) and 0xFF)

        // Yellow (50%): Hue is ~67.5 deg
        assertTrue(((yellow shr 16) and 0xFF) > 200)
        assertEquals(0xFF, (yellow shr 8) and 0xFF)

        // Green (100%): Hue is 135 deg, Green is 255, Red is 0
        assertEquals(0x00, (green shr 16) and 0xFF)
        assertEquals(0xFF, (green shr 8) and 0xFF)
    }

    @Test
    fun `charge fill renders upward from bottom LED 4 to top LED 0 across layers`() {
        val renderer = com.hilight.core.Renderer()
        val cfg = org.json.JSONObject()
            .put("mode", "charge_fill")
            .put("speedMs", 1000)
            .put("color", 0xFF00FF00.toInt())

        // Bottom layer 0 is LED 4
        // Layer 1 is LEDs 3, 5
        // Layer 2 is LEDs 2, 6
        // Layer 3 is LEDs 1, 7
        // Layer 4 is LED 0

        // At t = 200ms (diff = 1.0 for layer 0): bottom LED 4 is lit, rest dark
        val frame1 = renderer.frame(cfg, 200, 8)
        assertEquals(0xFF00FF00.toInt(), frame1[4])
        assertEquals(0xFF000000.toInt(), frame1[0])

        // At t = 600ms (fillPos = 3.0): layers 0, 1, 2 fully lit (LEDs 4, 3, 5, 2, 6)
        val frame2 = renderer.frame(cfg, 600, 8)
        assertEquals(0xFF00FF00.toInt(), frame2[4])
        assertEquals(0xFF00FF00.toInt(), frame2[3])
        assertEquals(0xFF00FF00.toInt(), frame2[5])
        assertEquals(0xFF00FF00.toInt(), frame2[2])
        assertEquals(0xFF00FF00.toInt(), frame2[6])
        assertEquals(0xFF000000.toInt(), frame2[0])

        // At t = 950ms (diff = 4.75 - 4 = 0.75): top LED 0 is partially lit (> 0 and < 0xFF)
        val frame3 = renderer.frame(cfg, 950, 8)
        val g = (frame3[0] shr 8) and 0xFF
        assertTrue(g in 180..200)

        // At t = 1500ms (t > speedMs): holds fully lit and does not loop back
        val frame4 = renderer.frame(cfg, 1500, 8)
        for (i in 0 until 8) {
            assertEquals(0xFF00FF00.toInt(), frame4[i])
        }
    }

    @Test
    fun `charge drain renders downward from top LED 0 to bottom LED 4 across layers`() {
        val renderer = com.hilight.core.Renderer()
        val red = 0xFFFF1744.toInt()
        val cfg = org.json.JSONObject()
            .put("mode", "charge_drain")
            .put("speedMs", 1000)
            .put("color", red)

        // Inverse drain layer:
        // Drain layer 0: LED 0
        // Drain layer 1: LEDs 1, 7
        // Drain layer 2: LEDs 2, 6
        // Drain layer 3: LEDs 3, 5
        // Drain layer 4: LED 4

        // At t = 0ms: all LEDs fully lit in red
        val frame0 = renderer.frame(cfg, 0, 8)
        for (i in 0 until 8) {
            assertEquals(red, frame0[i])
        }

        // At t = 200ms (diff = 1.0 for drain layer 0): top LED 0 is dark (0xFF000000), rest remain lit
        val frame1 = renderer.frame(cfg, 200, 8)
        assertEquals(0xFF000000.toInt(), frame1[0])
        assertEquals(red, frame1[1])
        assertEquals(red, frame1[4])

        // At t = 600ms (drainPos = 3.0): layers 0, 1, 2 fully drained (LEDs 0, 1, 7, 2, 6)
        val frame2 = renderer.frame(cfg, 600, 8)
        assertEquals(0xFF000000.toInt(), frame2[0])
        assertEquals(0xFF000000.toInt(), frame2[1])
        assertEquals(0xFF000000.toInt(), frame2[7])
        assertEquals(0xFF000000.toInt(), frame2[2])
        assertEquals(0xFF000000.toInt(), frame2[6])
        assertEquals(red, frame2[3])
        assertEquals(red, frame2[5])
        assertEquals(red, frame2[4])

        // At t = 1500ms (t > speedMs): completely drained to dark and holds dark
        val frame3 = renderer.frame(cfg, 1500, 8)
        for (i in 0 until 8) {
            assertEquals(0xFF000000.toInt(), frame3[i])
        }
    }
}

