package com.hilight.studio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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

    private fun shouldAbortConnectAlert(
        activeDeviceAddress: String?,
        disconnectAddress: String,
    ): Boolean {
        return activeDeviceAddress.isNullOrEmpty() ||
            activeDeviceAddress == BluetoothRule.ANY_DEVICE ||
            disconnectAddress.isEmpty() ||
            activeDeviceAddress.equals(disconnectAddress, ignoreCase = true)
    }

    @Test
    fun `disconnect aborts when active alert matches device address`() {
        assertTrue(shouldAbortConnectAlert("AA:BB:CC:DD:EE:FF", "aa:bb:cc:dd:ee:ff"))
        assertFalse(shouldAbortConnectAlert("AA:BB:CC:DD:EE:FF", "11:22:33:44:55:66"))
    }

    @Test
    fun `disconnect aborts wildcard active alert on any device disconnection`() {
        assertTrue(shouldAbortConnectAlert(BluetoothRule.ANY_DEVICE, "11:22:33:44:55:66"))
        assertTrue(shouldAbortConnectAlert(null, "11:22:33:44:55:66"))
    }

    @Test
    fun `global bluetooth off aborts any active connect alert`() {
        assertTrue(shouldAbortConnectAlert("AA:BB:CC:DD:EE:FF", ""))
        assertTrue(shouldAbortConnectAlert(BluetoothRule.ANY_DEVICE, ""))
    }
}
