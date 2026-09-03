package com.hilight.studio

import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Compact, unified preset dashboard for HiLight+.
 */
@Composable
fun DashboardScreen(store: Store) {
    val ctx = LocalContext.current
    val enabled by store.enabled.collectAsStateWithLifecycle()
    val ambient by store.ambient.collectAsStateWithLifecycle()
    val status by store.status.collectAsStateWithLifecycle()
    val rules by store.rules.collectAsStateWithLifecycle()
    val privacyRules by store.privacyRules.collectAsStateWithLifecycle()
    val bluetoothRules by store.bluetoothRules.collectAsStateWithLifecycle()
    val chargingAlert by store.chargingAlert.collectAsStateWithLifecycle()
    val batterySaverAlert by store.batterySaverAlert.collectAsStateWithLifecycle()
    val alarmAlert by store.alarmAlert.collectAsStateWithLifecycle()
    val suppression by store.suppression.collectAsStateWithLifecycle()
    val previewLook by store.previewLook.collectAsStateWithLifecycle()

    val profile = rememberDeviceProfile()

    var pickingAppForNotification by remember { mutableStateOf(false) }
    var pickingContactForNotification by remember { mutableStateOf(false) }
    var pickingBluetoothDevice by remember { mutableStateOf(false) }
    var colorPickerTarget by remember { mutableStateOf<ColorPickerTarget?>(null) }

    var pendingBtAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    val btPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            pendingBtAction?.invoke()
        }
        pendingBtAction = null
    }

    val requestBtPermission: (() -> Unit) -> Unit = { onGranted ->
        if (Permissions.hasBluetoothConnectPermission(ctx)) {
            onGranted()
        } else {
            pendingBtAction = onGranted
            btPermissionLauncher.launch(android.Manifest.permission.BLUETOOTH_CONNECT)
        }
    }

    var showNotificationAccessDialog by remember { mutableStateOf(false) }
    var pendingNotificationAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    val postNotifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        if (!Permissions.hasNotificationListenerAccess(ctx)) {
            showNotificationAccessDialog = true
        } else {
            pendingNotificationAction?.invoke()
            pendingNotificationAction = null
        }
    }

    val requestNotificationPermissions: (() -> Unit) -> Unit = { onGranted ->
        pendingNotificationAction = onGranted
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !Permissions.hasPostNotificationPermission(ctx)
        ) {
            postNotifLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        } else if (!Permissions.hasNotificationListenerAccess(ctx)) {
            showNotificationAccessDialog = true
        } else {
            onGranted()
            pendingNotificationAction = null
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                if (pendingNotificationAction != null && Permissions.hasNotificationListenerAccess(ctx)) {
                    pendingNotificationAction?.invoke()
                    pendingNotificationAction = null
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val isRecorderActive = remember(privacyRules) { store.isRecorderPresetActive(privacyRules) }
    val catchAllRule = remember(rules) { rules.firstOrNull { it.isCatchAll && it.trigger == Trigger.NOTIFICATION } }
    val appAndContactRules = remember(rules) { rules.filter { !it.isCatchAll && it.trigger == Trigger.NOTIFICATION } }
    val anyDeviceBtRule = remember(bluetoothRules) { bluetoothRules.firstOrNull { it.isAnyDevice && it.event == BluetoothEvent.CONNECT } }
    val specificBtRules = remember(bluetoothRules) { bluetoothRules.filter { !it.isAnyDevice && it.event == BluetoothEvent.CONNECT } }

    LaunchedEffect(Unit) {
        if (ambient.pattern != Pattern.OFF) {
            store.setAmbient(ambient.copy(pattern = Pattern.OFF))
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Hero & Master Toggle Card
        PixelCard(tone = 0) {
            val shown = previewLook ?: ambient
            val isHeroActive = (enabled && status.alive) || previewLook != null
            DeviceHero(
                pattern = if (enabled || previewLook != null) shown.pattern else Pattern.OFF,
                cfg = shown,
                active = isHeroActive,
                profile = profile,
            )
            PixelToggleRow(
                title = stringResource(R.string.dashboard_master_title),
                subtitle = null,
                checked = enabled,
                onChange = { on ->
                    if (on) {
                        val hasActiveNotifRules = (catchAllRule?.enabled == true) || appAndContactRules.any { it.enabled }
                        if (hasActiveNotifRules && !Permissions.hasNotificationListenerAccess(ctx)) {
                            requestNotificationPermissions {
                                store.setEnabled(true)
                            }
                        } else {
                            store.setEnabled(true)
                        }
                    } else {
                        store.setEnabled(false)
                    }
                },
            )
            suppression?.let {
                Caption(
                    stringResource(
                        when (it) {
                            Suppression.LOW_BATTERY -> R.string.live_suppressed_low_battery
                            Suppression.POWER_SAVER -> R.string.live_suppressed_power_saver
                            Suppression.SCREEN_ON -> R.string.live_suppressed_screen_on
                            Suppression.NOT_FACE_DOWN -> R.string.live_suppressed_not_face_down
                        }
                    )
                )
            }
        }

        // Presets Card
        PixelCard {
            SectionTitle(stringResource(R.string.dashboard_title))
            PresetRow(
                title = stringResource(R.string.dashboard_recorder_title),
                subtitle = stringResource(R.string.dashboard_recorder_subtitle),
                icon = Icons.Rounded.Mic,
                iconTint = Color(0xFFFF1744),
                checked = isRecorderActive,
                onCheckedChange = { on ->
                    store.setRecorderPreset(on)
                    if (on) {
                        store.preview(
                            pattern = Pattern.BREATHE,
                            color = 0xFFFF1744.toInt(),
                            speedMs = 500,
                            brightness = 1f,
                        )
                    }
                },
            )
            PresetRow(
                title = stringResource(R.string.dashboard_charging_title),
                subtitle = stringResource(R.string.dashboard_charging_subtitle),
                icon = Icons.Rounded.BatteryChargingFull,
                iconTint = if (chargingAlert) Color(0xFF00E676) else MaterialTheme.colorScheme.onSurfaceVariant,
                checked = chargingAlert,
                onCheckedChange = { on ->
                    store.setChargingAlert(on)
                    if (on) {
                        store.preview(
                            pattern = Pattern.CHARGE_FILL,
                            color = batteryColorForPct(store.rawBatteryPct()),
                            speedMs = 1500,
                            brightness = 1f,
                            durationMs = 3500,
                        )
                    }
                },
            )
            PresetRow(
                title = stringResource(R.string.dashboard_battery_saver_alert_title),
                subtitle = stringResource(R.string.dashboard_battery_saver_alert_subtitle),
                icon = Icons.Rounded.BatteryAlert,
                iconTint = if (batterySaverAlert) Color(0xFFFF1744) else MaterialTheme.colorScheme.onSurfaceVariant,
                checked = batterySaverAlert,
                onCheckedChange = { on ->
                    store.setBatterySaverAlert(on)
                    if (on) {
                        store.preview(
                            pattern = Pattern.CHARGE_DRAIN,
                            color = 0xFFFF1744.toInt(),
                            speedMs = 800,
                            brightness = 1f,
                            durationMs = 3500,
                        )
                    }
                },
            )
            PresetRow(
                title = stringResource(R.string.dashboard_alarm_title),
                subtitle = stringResource(R.string.dashboard_alarm_subtitle),
                icon = Icons.Rounded.Alarm,
                iconTint = if (alarmAlert) Color(0xFFFFD600) else MaterialTheme.colorScheme.onSurfaceVariant,
                checked = alarmAlert,
                onCheckedChange = { on ->
                    if (on) {
                        requestNotificationPermissions {
                            store.setAlarmAlert(true)
                            store.preview(
                                pattern = Pattern.STROBE,
                                color = 0xFFFFD600.toInt(),
                                speedMs = 1200,
                                brightness = 0.75f,
                            )
                        }
                    } else {
                        store.setAlarmAlert(false)
                    }
                },
            )
        }

        // Bluetooth Devices Card
        PixelCard {
            SectionTitle(stringResource(R.string.dashboard_bluetooth_title))
            Caption(stringResource(R.string.dashboard_bluetooth_subtitle))
            Spacer(Modifier.height(4.dp))

            val anyEnabled = anyDeviceBtRule?.enabled ?: false
            val anyColor = anyDeviceBtRule?.color ?: 0xFF2979FF.toInt()
            PresetRow(
                title = stringResource(R.string.dashboard_bluetooth_any),
                icon = Icons.Rounded.Bluetooth,
                iconTint = if (anyEnabled) Color(anyColor) else MaterialTheme.colorScheme.onSurfaceVariant,
                checked = anyEnabled,
                onCheckedChange = { on ->
                    if (on) {
                        requestBtPermission {
                            if (anyDeviceBtRule != null) {
                                store.upsertBluetoothRule(anyDeviceBtRule.copy(enabled = true))
                                store.preview(
                                    pattern = anyDeviceBtRule.pattern,
                                    color = anyDeviceBtRule.color,
                                    speedMs = anyDeviceBtRule.speedMs,
                                    brightness = anyDeviceBtRule.brightness,
                                )
                            } else {
                                store.addSimpleBluetoothRule(BluetoothRule.ANY_DEVICE, "", anyColor)
                                store.preview(
                                    pattern = Pattern.WAVE,
                                    color = anyColor,
                                    speedMs = 600,
                                    brightness = 1f,
                                )
                            }
                        }
                    } else {
                        if (anyDeviceBtRule != null) store.upsertBluetoothRule(anyDeviceBtRule.copy(enabled = false))
                    }
                },
                colorDot = anyColor,
                onColorClick = { colorPickerTarget = ColorPickerTarget.BluetoothAny(anyColor) },
            )

            specificBtRules.forEach { bRule ->
                PresetRow(
                    title = bRule.deviceName.ifEmpty { bRule.deviceAddress },
                    icon = Icons.Rounded.Bluetooth,
                    iconTint = if (bRule.enabled) Color(bRule.color) else MaterialTheme.colorScheme.onSurfaceVariant,
                    checked = bRule.enabled,
                    onCheckedChange = { on ->
                        if (on) {
                            requestBtPermission {
                                store.upsertBluetoothRule(bRule.copy(enabled = true))
                                store.preview(
                                    pattern = bRule.pattern,
                                    color = bRule.color,
                                    speedMs = bRule.speedMs,
                                    brightness = bRule.brightness,
                                )
                            }
                        } else {
                            store.upsertBluetoothRule(bRule.copy(enabled = false))
                        }
                    },
                    colorDot = bRule.color,
                    onColorClick = { colorPickerTarget = ColorPickerTarget.BluetoothRuleTarget(bRule) },
                    onDelete = { store.removeBluetoothRule(bRule) },
                )
            }

            OutlinedButton(
                onClick = {
                    requestBtPermission {
                        pickingBluetoothDevice = true
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.dashboard_bluetooth_add))
            }
        }

        // Notifications Card
        PixelCard {
            SectionTitle(stringResource(R.string.dashboard_notifications_title))
            Caption(stringResource(R.string.dashboard_notifications_subtitle))
            Spacer(Modifier.height(4.dp))

            val catchEnabled = catchAllRule?.enabled ?: false
            val catchColor = catchAllRule?.color ?: 0xFF00E5FF.toInt()
            PresetRow(
                title = stringResource(R.string.dashboard_notifications_all),
                icon = Icons.Rounded.Notifications,
                iconTint = if (catchEnabled) Color(catchColor) else MaterialTheme.colorScheme.onSurfaceVariant,
                checked = catchEnabled,
                onCheckedChange = { on ->
                    if (on) {
                        requestNotificationPermissions {
                            if (catchAllRule != null) {
                                store.upsertRule(catchAllRule.copy(enabled = true))
                                store.preview(
                                    pattern = catchAllRule.pattern,
                                    color = catchAllRule.color,
                                    speedMs = catchAllRule.speedMs,
                                    brightness = catchAllRule.brightness,
                                )
                            } else {
                                store.addSimpleAppRule(AppRule.ANY_APP, "All Notifications", catchColor)
                                store.preview(
                                    pattern = Pattern.PULSE,
                                    color = catchColor,
                                    speedMs = 600,
                                    brightness = 1f,
                                )
                            }
                        }
                    } else {
                        if (catchAllRule != null) store.upsertRule(catchAllRule.copy(enabled = false))
                    }
                },
                colorDot = catchColor,
                onColorClick = { colorPickerTarget = ColorPickerTarget.NotificationCatchAll(catchColor) },
            )

            appAndContactRules.forEach { aRule ->
                val label = if (aRule.isConversationRule) {
                    stringResource(R.string.dashboard_contact_prefix) + (aRule.conversationName ?: aRule.label)
                } else {
                    aRule.label
                }
                PresetRow(
                    title = label,
                    customLeading = {
                        if (aRule.isConversationRule) {
                            Icon(
                                Icons.Rounded.Person,
                                contentDescription = null,
                                tint = if (aRule.enabled) Color(aRule.color) else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(24.dp),
                            )
                        } else {
                            InstalledAppBadge(pkg = aRule.pkg)
                        }
                    },
                    checked = aRule.enabled,
                    onCheckedChange = { on ->
                        if (on) {
                            requestNotificationPermissions {
                                store.upsertRule(aRule.copy(enabled = true))
                                store.preview(
                                    pattern = aRule.pattern,
                                    color = aRule.color,
                                    speedMs = aRule.speedMs,
                                    brightness = aRule.brightness,
                                )
                            }
                        } else {
                            store.upsertRule(aRule.copy(enabled = false))
                        }
                    },
                    colorDot = aRule.color,
                    onColorClick = { colorPickerTarget = ColorPickerTarget.AppRuleTarget(aRule) },
                    onDelete = { store.removeRule(aRule) },
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        requestNotificationPermissions {
                            pickingAppForNotification = true
                        }
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.dashboard_notifications_add_app))
                }
                OutlinedButton(
                    onClick = {
                        requestNotificationPermissions {
                            pickingContactForNotification = true
                        }
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Rounded.Person, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.dashboard_notifications_add_contact))
                }
            }
        }
    }

    // Pickers
    if (pickingAppForNotification) {
        AppPickerDialog(
            onDismiss = { pickingAppForNotification = false },
            onPick = { app ->
                pickingAppForNotification = false
                colorPickerTarget = ColorPickerTarget.NewAppRule(app.pkg, app.label)
            },
        )
    }

    if (pickingContactForNotification) {
        ConversationPickerDialog(
            store = store,
            pkg = AppRule.ANY_APP,
            appLabel = stringResource(R.string.rules_any_app),
            onDismiss = { pickingContactForNotification = false },
            onPicked = { ref ->
                pickingContactForNotification = false
                colorPickerTarget = ColorPickerTarget.NewContactRule(
                    pkg = ref.pkg,
                    label = ref.name,
                    contactName = ref.name,
                    contactKey = ref.key,
                    isGroup = ref.isGroup,
                )
            },
        )
    }

    if (pickingBluetoothDevice) {
        val bondedDevices = remember(pickingBluetoothDevice) { store.getBondedBluetoothDevices() }
        BluetoothDevicePickerDialog(
            devices = bondedDevices,
            onDismiss = { pickingBluetoothDevice = false },
            onPick = { device ->
                pickingBluetoothDevice = false
                colorPickerTarget = ColorPickerTarget.NewBluetoothRule(device.address, device.name)
            },
        )
    }

    // Color Picker Dialog
    colorPickerTarget?.let { target ->
        SimpleColorPickerDialog(
            initialColor = target.currentColor,
            onDismiss = { colorPickerTarget = null },
            onColorChosen = { newColor ->
                when (target) {
                    is ColorPickerTarget.BluetoothAny -> {
                        val rule = anyDeviceBtRule
                        if (rule != null) {
                            store.upsertBluetoothRule(rule.copy(color = newColor))
                            store.preview(
                                pattern = rule.pattern,
                                color = newColor,
                                speedMs = rule.speedMs,
                                brightness = rule.brightness,
                            )
                        } else {
                            store.addSimpleBluetoothRule(BluetoothRule.ANY_DEVICE, "", newColor)
                            store.preview(
                                pattern = Pattern.WAVE,
                                color = newColor,
                                speedMs = 600,
                                brightness = 1f,
                            )
                        }
                    }
                    is ColorPickerTarget.BluetoothRuleTarget -> {
                        store.upsertBluetoothRule(target.rule.copy(color = newColor))
                        store.preview(
                            pattern = target.rule.pattern,
                            color = newColor,
                            speedMs = target.rule.speedMs,
                            brightness = target.rule.brightness,
                        )
                    }
                    is ColorPickerTarget.NotificationCatchAll -> {
                        val rule = catchAllRule
                        if (rule != null) {
                            store.upsertRule(rule.copy(color = newColor))
                            store.preview(
                                pattern = rule.pattern,
                                color = newColor,
                                speedMs = rule.speedMs,
                                brightness = rule.brightness,
                            )
                        } else {
                            store.addSimpleAppRule(AppRule.ANY_APP, "All Notifications", newColor)
                            store.preview(
                                pattern = Pattern.PULSE,
                                color = newColor,
                                speedMs = 600,
                                brightness = 1f,
                            )
                        }
                    }
                    is ColorPickerTarget.AppRuleTarget -> {
                        store.upsertRule(target.rule.copy(color = newColor))
                        store.preview(
                            pattern = target.rule.pattern,
                            color = newColor,
                            speedMs = target.rule.speedMs,
                            brightness = target.rule.brightness,
                        )
                    }
                    is ColorPickerTarget.NewAppRule -> {
                        store.addSimpleAppRule(target.pkg, target.label, newColor)
                        store.preview(
                            pattern = Pattern.PULSE,
                            color = newColor,
                            speedMs = 600,
                            brightness = 1f,
                        )
                    }
                    is ColorPickerTarget.NewContactRule -> {
                        store.addSimpleContactRule(
                            pkg = target.pkg,
                            label = target.label,
                            contactName = target.contactName,
                            contactKey = target.contactKey,
                            isGroup = target.isGroup,
                            color = newColor,
                        )
                        store.preview(
                            pattern = Pattern.PULSE,
                            color = newColor,
                            speedMs = 600,
                            brightness = 1f,
                        )
                    }
                    is ColorPickerTarget.NewBluetoothRule -> {
                        store.addSimpleBluetoothRule(target.address, target.name, newColor)
                        store.preview(
                            pattern = Pattern.WAVE,
                            color = newColor,
                            speedMs = 600,
                            brightness = 1f,
                        )
                    }
                }
                colorPickerTarget = null
            },
        )
    }

    if (showNotificationAccessDialog) {
        AlertDialog(
            onDismissRequest = {
                showNotificationAccessDialog = false
                pendingNotificationAction = null
            },
            shape = MaterialTheme.shapes.extraLarge,
            title = { Text(stringResource(R.string.dashboard_notif_permission_title)) },
            text = {
                Text(
                    stringResource(R.string.dashboard_notif_permission_body),
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showNotificationAccessDialog = false
                        Permissions.openNotificationListenerSettings(ctx)
                    }
                ) {
                    Text(stringResource(R.string.dashboard_notif_permission_action))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showNotificationAccessDialog = false
                        pendingNotificationAction = null
                    }
                ) {
                    Text(stringResource(R.string.dashboard_permission_cancel))
                }
            },
        )
    }
}

/** Unified, concise row for presets and rules. */
@Composable
private fun PresetRow(
    title: String,
    subtitle: String? = null,
    icon: ImageVector? = null,
    iconTint: Color = MaterialTheme.colorScheme.primary,
    customLeading: (@Composable () -> Unit)? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    colorDot: Int? = null,
    onColorClick: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (customLeading != null) {
                customLeading()
            } else if (icon != null) {
                Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(24.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (subtitle != null) Caption(subtitle)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (colorDot != null && onColorClick != null) {
                ColorDot(color = colorDot, onClick = onColorClick)
                Spacer(Modifier.width(8.dp))
            }
            Switch(checked = checked, onCheckedChange = onCheckedChange)
            if (onDelete != null) {
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Rounded.Delete,
                        contentDescription = stringResource(R.string.common_delete),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

private sealed class ColorPickerTarget(val currentColor: Int) {
    class BluetoothAny(c: Int) : ColorPickerTarget(c)
    class BluetoothRuleTarget(val rule: BluetoothRule) : ColorPickerTarget(rule.color)
    class NotificationCatchAll(c: Int) : ColorPickerTarget(c)
    class AppRuleTarget(val rule: AppRule) : ColorPickerTarget(rule.color)
    class NewAppRule(val pkg: String, val label: String) : ColorPickerTarget(0xFF00E676.toInt())
    class NewContactRule(
        val pkg: String,
        val label: String,
        val contactName: String,
        val contactKey: String?,
        val isGroup: Boolean,
    ) : ColorPickerTarget(0xFFFF4081.toInt())
    class NewBluetoothRule(val address: String, val name: String) : ColorPickerTarget(0xFF2979FF.toInt())
}

@Composable
private fun ColorDot(color: Int, onClick: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(CircleShape)
            .background(Color(color))
            .border(2.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
            .clickable {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onClick()
            },
    )
}

@Composable
private fun SimpleColorPickerDialog(
    initialColor: Int,
    onDismiss: () -> Unit,
    onColorChosen: (Int) -> Unit,
) {
    var selectedColor by remember { mutableIntStateOf(initialColor) }
    val haptics = LocalHapticFeedback.current

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.extraLarge,
        title = { Text(stringResource(R.string.dashboard_choose_color)) },
        text = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                PRESET_COLORS.forEach { c ->
                    val selected = c == selectedColor
                    val scale by animateFloatAsState(
                        if (selected) 1.18f else 1f,
                        spring(dampingRatio = 0.42f, stiffness = Spring.StiffnessMedium),
                        label = "swatchScale",
                    )
                    Box(
                        modifier = Modifier
                            .scale(scale)
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Color(c))
                            .border(
                                if (selected) 3.dp else 1.dp,
                                if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                CircleShape,
                            )
                            .clickable {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                selectedColor = c
                            },
                    )
                }
            }
        },
        confirmButton = {
            FilledTonalButton(onClick = { onColorChosen(selectedColor) }) {
                Text(stringResource(R.string.common_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_cancel))
            }
        },
    )
}

@Composable
private fun BluetoothDevicePickerDialog(
    devices: List<BluetoothDeviceRef>,
    onDismiss: () -> Unit,
    onPick: (BluetoothDeviceRef) -> Unit,
) {
    val ctx = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.extraLarge,
        title = { Text(stringResource(R.string.dashboard_bluetooth_choose)) },
        text = {
            if (devices.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        stringResource(R.string.dashboard_bluetooth_no_devices),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                ctx.startActivity(Intent(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                })
                            }
                        },
                    ) {
                        Text(stringResource(R.string.dashboard_bluetooth_open_settings))
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(devices, key = { it.address }) { dev ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.medium)
                                .clickable { onPick(dev) }
                                .padding(vertical = 10.dp, horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bluetooth,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp),
                            )
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(dev.name.ifEmpty { dev.address }, style = MaterialTheme.typography.bodyLarge)
                                if (dev.name.isNotEmpty()) Caption(dev.address)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
        },
    )
}

@Composable
private fun InstalledAppBadge(pkg: String) {
    val ctx = LocalContext.current
    val bitmap by produceState<android.graphics.Bitmap?>(initialValue = null, pkg) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                ctx.packageManager.getApplicationIcon(pkg).toBitmap(width = 48, height = 48)
            }.getOrNull()
        }
    }

    if (bitmap != null) {
        Image(
            bitmap = bitmap!!.asImageBitmap(),
            contentDescription = null,
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape),
        )
    } else {
        Icon(
            imageVector = Icons.Rounded.Notifications,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(24.dp),
        )
    }
}

data class InstalledApp(val pkg: String, val label: String, val info: ApplicationInfo?)

@Composable
fun AppPickerDialog(
    onDismiss: () -> Unit,
    onPick: (InstalledApp) -> Unit,
    alsoOffer: Set<String> = emptySet(),
    excludePackage: String? = null,
) {
    val ctx = LocalContext.current
    var query by remember { mutableStateOf("") }
    val apps by produceState(initialValue = emptyList<InstalledApp>(), alsoOffer, excludePackage) {
        value = withContext(Dispatchers.IO) {
            val pm = ctx.packageManager
            val launchable = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val launcherApps = pm.queryIntentActivities(launchable, 0)
                .mapNotNull { ri ->
                    val ai = ri.activityInfo?.applicationInfo ?: return@mapNotNull null
                    InstalledApp(ai.packageName, pm.getApplicationLabel(ai).toString(), ai)
                }
            val launcherPackages = launcherApps.mapTo(mutableSetOf()) { it.pkg }
            val learnedOnly = (alsoOffer - launcherPackages).mapNotNull { pkg ->
                runCatching {
                    val ai = pm.getApplicationInfo(pkg, 0)
                    InstalledApp(pkg, pm.getApplicationLabel(ai).toString(), ai)
                }.getOrNull()
            }
            (launcherApps + learnedOnly)
                .distinctBy { it.pkg }
                .filterNot { it.pkg == excludePackage }
                .sortedBy { it.label.lowercase() }
        }
    }

    val anyAppLabel = stringResource(R.string.rules_any_app)

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.extraLarge,
        confirmButton = {
            TextButton(onClick = onDismiss) { ButtonLabel(stringResource(R.string.common_cancel)) }
        },
        title = {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.rules_picker_title))
                if (apps.isNotEmpty()) {
                    val count = if (query.isBlank()) apps.size else apps.count {
                        it.label.contains(query, ignoreCase = true) || it.pkg.contains(query, ignoreCase = true)
                    }
                    ConversationBadge("$count")
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(stringResource(R.string.rules_picker_search)) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Rounded.Clear, contentDescription = null)
                            }
                        }
                    },
                    singleLine = true,
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth(),
                )

                val shown = apps.filter {
                    it.label.contains(query, ignoreCase = true) || it.pkg.contains(query, ignoreCase = true)
                }
                val showCatchAll = excludePackage != AppRule.ANY_APP &&
                    (query.isBlank() || anyAppLabel.contains(query, ignoreCase = true) || "any".contains(query, ignoreCase = true))

                if (apps.isEmpty()) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 160.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(32.dp))
                    }
                } else if (shown.isEmpty() && !showCatchAll) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 160.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                Icons.Rounded.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(32.dp),
                            )
                            Caption(stringResource(R.string.rules_picker_search))
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 400.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (showCatchAll) {
                            item(key = AppRule.ANY_APP) {
                                PixelCard(
                                    modifier = Modifier.padding(horizontal = 0.dp, vertical = 2.dp),
                                    tone = 1,
                                    shape = MaterialTheme.shapes.medium,
                                    onClick = {
                                        onPick(InstalledApp(AppRule.ANY_APP, anyAppLabel, null))
                                    },
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                                    ) {
                                        Box(
                                            Modifier
                                                .size(40.dp)
                                                .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                Icons.Rounded.Apps,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.size(22.dp),
                                            )
                                        }
                                        Column(Modifier.weight(1f)) {
                                            Text(anyAppLabel, style = MaterialTheme.typography.titleMedium)
                                            Caption(stringResource(R.string.rules_any_app_caption))
                                        }
                                    }
                                }
                            }
                        }
                        items(shown, key = { it.pkg }) { app ->
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(MaterialTheme.shapes.medium)
                                    .clickable { onPick(app) }
                                    .padding(horizontal = 8.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                AppIcon(app)
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text = app.label,
                                        style = MaterialTheme.typography.bodyLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Caption(app.pkg)
                                }
                            }
                        }
                    }
                }
            }
        },
    )
}

@Composable
private fun AppIcon(app: InstalledApp) {
    val ctx = LocalContext.current
    val bmp by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, app.pkg) {
        val info = app.info ?: return@produceState
        value = withContext(Dispatchers.IO) {
            runCatching {
                ctx.packageManager.getApplicationIcon(info).toBitmap(96, 96).asImageBitmap()
            }.getOrNull()
        }
    }
    Box(
        Modifier
            .size(40.dp)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.shapes.medium),
        contentAlignment = Alignment.Center,
    ) {
        if (bmp != null) {
            Image(
                bitmap = bmp!!,
                contentDescription = null,
                modifier = Modifier
                    .size(36.dp)
                    .clip(MaterialTheme.shapes.small),
            )
        } else {
            Icon(
                Icons.Rounded.Notifications,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}
