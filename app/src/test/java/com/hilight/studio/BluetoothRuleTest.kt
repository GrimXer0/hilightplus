package com.hilight.studio

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BluetoothRuleTest {

    @Test
    fun `connect and disconnect defaults are valid and distinct`() {
        val connect = BluetoothRule.default(
            deviceAddress = "00:11:22:33:44:55",
            deviceName = "Pixel Buds",
            event = BluetoothEvent.CONNECT,
        )
        val disconnect = BluetoothRule.default(
            deviceAddress = "00:11:22:33:44:55",
            deviceName = "Pixel Buds",
            event = BluetoothEvent.DISCONNECT,
        )

        assertEquals("00:11:22:33:44:55", connect.deviceAddress)
        assertEquals("Pixel Buds", connect.deviceName)
        assertEquals(BluetoothEvent.CONNECT, connect.event)
        assertEquals(Pattern.WAVE, connect.pattern)
        assertEquals(Pattern.PULSE, disconnect.pattern)
        assertEquals("00:11:22:33:44:55|CONNECT", connect.id)
        assertEquals("00:11:22:33:44:55|DISCONNECT", disconnect.id)
        assertFalse(connect.isAnyDevice)
    }

    @Test
    fun `default connect rule uses wave pattern and 4s duration`() {
        val rule = BluetoothRule()
        assertEquals(Pattern.WAVE, rule.pattern)
        assertEquals(4_000, rule.durationMs)
    }

    @Test
    fun `wildcard device rule identifies as any device`() {
        val anyRule = BluetoothRule.default(
            deviceAddress = BluetoothRule.ANY_DEVICE,
            deviceName = "",
            event = BluetoothEvent.CONNECT,
        )
        assertTrue(anyRule.isAnyDevice)
        assertEquals("*|CONNECT", anyRule.id)
    }

    @Test
    fun `preferences json serialization and deserialization preserves all fields`() {
        val original = BluetoothRule(
            deviceAddress = "AA:BB:CC:DD:EE:FF",
            deviceName = "Car Audio",
            event = BluetoothEvent.CONNECT,
            enabled = true,
            pattern = Pattern.COMET,
            randomColor = true,
            color = 0xFF123456.toInt(),
            durationMs = 15_000,
            speedMs = 1200,
            brightness = 0.85f,
            onlyWhenScreenOff = true,
            onlyWhenFaceDown = true,
        )

        val json = original.toPrefsJson()
        val restored = BluetoothRule.fromJson(json)

        assertEquals(original.deviceAddress, restored.deviceAddress)
        assertEquals(original.deviceName, restored.deviceName)
        assertEquals(original.event, restored.event)
        assertEquals(original.enabled, restored.enabled)
        assertEquals(original.pattern, restored.pattern)
        assertEquals(original.randomColor, restored.randomColor)
        assertEquals(original.color, restored.color)
        assertEquals(original.durationMs, restored.durationMs)
        assertEquals(original.speedMs, restored.speedMs)
        assertEquals(original.brightness, restored.brightness, 0.001f)
        assertEquals(original.onlyWhenScreenOff, restored.onlyWhenScreenOff)
        assertEquals(original.onlyWhenFaceDown, restored.onlyWhenFaceDown)
    }

    @Test
    fun `malformed json values are safely clamped`() {
        val malformed = JSONObject().apply {
            put("deviceAddress", "11:22:33:44:55:66")
            put("event", "INVALID_EVENT")
            put("durationMs", 999_999)
            put("speedMs", -50)
            put("brightness", 5.0)
        }

        val parsed = BluetoothRule.fromJson(malformed)
        assertEquals(BluetoothEvent.CONNECT, parsed.event)
        assertEquals(Pattern.WAVE, parsed.pattern)
        assertEquals(Limits.RULE_MAX_MS, parsed.durationMs)
        assertEquals(100, parsed.speedMs)
        assertEquals(1.0f, parsed.brightness, 0.001f)
    }
}
