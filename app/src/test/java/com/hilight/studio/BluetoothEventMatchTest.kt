package com.hilight.studio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BluetoothEventMatchTest {

    private fun findRule(
        rules: List<BluetoothRule>,
        address: String,
        event: BluetoothEvent,
    ): BluetoothRule? {
        val active = rules.filter { it.enabled && it.event == event }
        return active.firstOrNull { it.deviceAddress.equals(address, ignoreCase = true) }
            ?: active.firstOrNull { it.isAnyDevice }
    }

    @Test
    fun `exact device address match takes priority over any device rule`() {
        val specific = BluetoothRule(
            deviceAddress = "AA:BB:CC:DD:EE:FF",
            deviceName = "My Buds",
            event = BluetoothEvent.CONNECT,
            pattern = Pattern.BREATHE,
        )
        val generic = BluetoothRule(
            deviceAddress = BluetoothRule.ANY_DEVICE,
            deviceName = "",
            event = BluetoothEvent.CONNECT,
            pattern = Pattern.SOLID,
        )

        val rules = listOf(generic, specific)
        val matched = findRule(rules, "aa:bb:cc:dd:ee:ff", BluetoothEvent.CONNECT)
        assertEquals(specific, matched)
    }

    @Test
    fun `wildcard matches when no specific rule exists`() {
        val generic = BluetoothRule(
            deviceAddress = BluetoothRule.ANY_DEVICE,
            deviceName = "",
            event = BluetoothEvent.CONNECT,
            pattern = Pattern.SOLID,
        )
        val specific = BluetoothRule(
            deviceAddress = "11:22:33:44:55:66",
            deviceName = "Car",
            event = BluetoothEvent.CONNECT,
        )

        val rules = listOf(generic, specific)
        val matched = findRule(rules, "99:88:77:66:55:44", BluetoothEvent.CONNECT)
        assertEquals(generic, matched)
    }

    @Test
    fun `event type must match`() {
        val connectRule = BluetoothRule(
            deviceAddress = "AA:BB:CC:DD:EE:FF",
            event = BluetoothEvent.CONNECT,
        )

        val rules = listOf(connectRule)
        assertNull(findRule(rules, "AA:BB:CC:DD:EE:FF", BluetoothEvent.DISCONNECT))
    }

    @Test
    fun `disabled rule is ignored`() {
        val disabledSpecific = BluetoothRule(
            deviceAddress = "AA:BB:CC:DD:EE:FF",
            event = BluetoothEvent.CONNECT,
            enabled = false,
        )
        val enabledGeneric = BluetoothRule(
            deviceAddress = BluetoothRule.ANY_DEVICE,
            event = BluetoothEvent.CONNECT,
            enabled = true,
        )

        val rules = listOf(disabledSpecific, enabledGeneric)
        val matched = findRule(rules, "AA:BB:CC:DD:EE:FF", BluetoothEvent.CONNECT)
        assertEquals(enabledGeneric, matched)
    }
}
