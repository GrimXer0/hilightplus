package com.hilight.studio

import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log

/**
 * Listens for system Bluetooth connection events and forwards them to [Store] to trigger Bluetooth rules.
 */
class BluetoothReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent == null) return
        val event = when (intent.action) {
            BluetoothDevice.ACTION_ACL_CONNECTED -> BluetoothEvent.CONNECT
            BluetoothDevice.ACTION_ACL_DISCONNECTED -> BluetoothEvent.DISCONNECT
            else -> return
        }

        val device: BluetoothDevice? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
        }

        if (device == null) return

        val address = device.address ?: ""
        val name = getDeviceNameSafely(context, device)

        Log.d(TAG, "Bluetooth event: ${event.name}, address=$address, name=$name")
        Store.get(context).onBluetoothEvent(address, name, event)
    }

    private fun getDeviceNameSafely(context: Context, device: BluetoothDevice): String {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                context.checkSelfPermission(android.Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
            ) {
                ""
            } else {
                device.alias ?: device.name ?: ""
            }
        }.getOrDefault("")
    }

    companion object {
        private const val TAG = "BluetoothReceiver"
    }
}
