package com.hilight.studio

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.BluetoothDisabled
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Section displaying all configured Bluetooth device rules.
 */
@Composable
fun BluetoothRulesSection(
    rules: List<BluetoothRule>,
    lastMatch: Map<String, Long>,
    onToggle: (BluetoothRule) -> Unit,
    onEdit: (BluetoothRule) -> Unit,
    onTest: (BluetoothRule) -> Unit,
    onDelete: (BluetoothRule) -> Unit,
) {
    if (rules.isNotEmpty()) {
        PixelCard(tone = 2) {
            SectionTitle(
                text = stringResource(R.string.bluetooth_section_title),
                trailing = { ConversationBadge("${rules.size}") },
            )
            Caption(stringResource(R.string.rules_intro_bluetooth))
        }
    }

    rules.forEachIndexed { index, rule ->
        key(rule.id) {
            AnimatedVisibility(
                visible = true,
                enter = fadeIn(tween(220, delayMillis = index * 40)) +
                    slideInVertically(spring(dampingRatio = Spring.DampingRatioLowBouncy)) { it / 6 } +
                    scaleIn(tween(240), initialScale = 0.97f),
            ) {
                BluetoothRuleCard(
                    rule = rule,
                    lastMatchedMs = lastMatch[rule.id],
                    onToggle = { onToggle(rule) },
                    onEdit = { onEdit(rule) },
                    onTest = { onTest(rule) },
                    onDelete = { onDelete(rule) },
                )
            }
        }
    }
}

@Composable
private fun BluetoothRuleCard(
    rule: BluetoothRule,
    lastMatchedMs: Long?,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onTest: () -> Unit,
    onDelete: () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    var confirmingDelete by remember { mutableStateOf(false) }
    PixelCard {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                Modifier
                    .weight(1f)
                    .padding(end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (!rule.randomColor) {
                    Box(
                        Modifier
                            .size(14.dp)
                            .background(Color(rule.color), CircleShape)
                    )
                }
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            if (rule.isAnyDevice) stringResource(R.string.bluetooth_device_any)
                            else rule.deviceName.ifBlank { rule.deviceAddress },
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        ConversationBadge(
                            stringResource(rule.event.shortLabelRes)
                        )
                    }
                    Caption(
                        stringResource(
                            R.string.rules_card_summary,
                            if (rule.randomColor) stringResource(R.string.rules_random_colour)
                            else stringResource(rule.pattern.labelRes),
                            stringResource(rule.event.shortLabelRes),
                        )
                    )
                    Caption(
                        if (lastMatchedMs != null) {
                            stringResource(R.string.rules_last_matched, relativeAgo(lastMatchedMs))
                        } else {
                            stringResource(R.string.rules_not_matched_yet)
                        }
                    )
                }
            }
            Switch(
                checked = rule.enabled,
                onCheckedChange = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onToggle()
                },
            )
        }
        LedStrip(
            rule.pattern,
            Ambient(
                pattern = rule.pattern,
                color = rule.color,
                speedMs = rule.speedMs,
                brightness = rule.brightness,
            ),
            active = rule.enabled,
            heightDp = 34,
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FilledTonalButton(onClick = onEdit, modifier = Modifier.weight(1f)) {
                ButtonLabel(stringResource(R.string.common_edit))
            }
            FilledTonalButton(onClick = onTest, modifier = Modifier.weight(1f)) {
                ButtonLabel(stringResource(R.string.common_test))
            }
            TextButton(onClick = { confirmingDelete = true }, modifier = Modifier.weight(1f)) {
                ButtonLabel(stringResource(R.string.common_delete))
            }
        }
    }

    if (confirmingDelete) {
        ConfirmDeleteDialog(
            onConfirm = onDelete,
            onDismiss = { confirmingDelete = false },
        )
    }
}

@Composable
fun BluetoothDevicePickerDialog(
    store: Store,
    onDismiss: () -> Unit,
    onPick: (BluetoothDeviceRef) -> Unit,
) {
    val ctx = LocalContext.current
    var hasPermission by remember {
        mutableStateOf(hasBluetoothConnectPermission(ctx))
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { isGranted ->
        hasPermission = isGranted
    }

    val pairedDevices by produceState(initialValue = emptyList<BluetoothDeviceRef>(), hasPermission) {
        value = withContext(Dispatchers.IO) {
            store.getBondedBluetoothDevices()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.extraLarge,
        title = { Text(stringResource(R.string.bluetooth_picker_title)) },
        text = {
            Column(
                Modifier
                    .heightIn(max = 450.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Option 1: Any Bluetooth device
                PixelCard(
                    modifier = Modifier.padding(horizontal = 0.dp),
                    tone = 1,
                    onClick = {
                        onPick(BluetoothDeviceRef(BluetoothRule.ANY_DEVICE, ""))
                    },
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(Icons.Rounded.Bluetooth, contentDescription = null)
                        Column {
                            Text(
                                stringResource(R.string.bluetooth_device_any),
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Caption(stringResource(R.string.bluetooth_device_any_caption))
                        }
                    }
                }

                if (!hasPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    PixelCard(tone = 0) {
                        Caption(stringResource(R.string.bluetooth_permission_needed))
                        FilledTonalButton(
                            onClick = {
                                permissionLauncher.launch(android.Manifest.permission.BLUETOOTH_CONNECT)
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            ButtonLabel(stringResource(R.string.bluetooth_grant_permission))
                        }
                    }
                } else if (pairedDevices.isEmpty()) {
                    Caption(stringResource(R.string.bluetooth_no_paired_devices))
                } else {
                    pairedDevices.forEach { device ->
                        PixelCard(
                            modifier = Modifier.padding(horizontal = 0.dp),
                            tone = 1,
                            onClick = { onPick(device) },
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(Icons.Rounded.BluetoothConnected, contentDescription = null)
                                Column {
                                    Text(
                                        device.name.ifBlank { device.address },
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (device.name.isNotBlank() && device.address.isNotBlank()) {
                                        Caption(device.address)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { ButtonLabel(stringResource(R.string.common_cancel)) }
        },
    )
}

@Composable
fun BluetoothRuleEditorDialog(
    rule: BluetoothRule,
    existing: List<BluetoothRule>,
    onDismiss: () -> Unit,
    onSave: (BluetoothRule) -> Unit,
    onTest: (BluetoothRule) -> Unit,
    faceDownNoticeAccepted: Boolean,
    faceDownSensorAvailable: Boolean,
    faceDownState: FaceDownState,
    onAcceptFaceDownNotice: () -> Unit,
) {
    var r by remember(rule) { mutableStateOf(rule) }
    var confirmingFaceDown by remember { mutableStateOf(false) }
    val replacesAnother = existing.any { it.id == r.id && it != rule }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.extraLarge,
        title = {
            Text(
                if (r.isAnyDevice) stringResource(R.string.bluetooth_device_any)
                else r.deviceName.ifBlank { r.deviceAddress }
            )
        },
        confirmButton = {
            Button(onClick = { onSave(r) }) { ButtonLabel(stringResource(R.string.common_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { ButtonLabel(stringResource(R.string.common_cancel)) }
        },
        text = {
            Column(
                Modifier
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                LedStrip(
                    r.pattern,
                    Ambient(
                        pattern = r.pattern,
                        color = r.color,
                        speedMs = r.speedMs,
                        brightness = r.brightness,
                    ),
                    heightDp = 38,
                )

                val connectLabel = stringResource(R.string.bluetooth_event_connect)
                val disconnectLabel = stringResource(R.string.bluetooth_event_disconnect)
                SegmentedSelector(
                    options = BluetoothEvent.entries,
                    selected = r.event,
                    label = { if (it == BluetoothEvent.CONNECT) connectLabel else disconnectLabel },
                    onSelect = { r = r.copy(event = it) },
                )

                PatternCarousel(
                    selected = r.pattern,
                    options = Pattern.entries.filter { it != Pattern.OFF && it != Pattern.CUSTOM },
                    onSelect = { r = r.copy(pattern = it) },
                )

                ToggleRow(
                    stringResource(R.string.rules_random_colour_each_time), r.randomColor,
                ) { r = r.copy(randomColor = it) }
                if (!r.randomColor) {
                    ColorPicker(r.color, { r = r.copy(color = it) })
                }

                GatedDurationSlider(
                    label = stringResource(R.string.rules_show_for),
                    valueMs = r.durationMs,
                    minMs = 2_000,
                    safeMaxMs = Limits.WARN_ABOVE_MS,
                    extendedMaxMs = Limits.RULE_MAX_MS,
                    unlockLabel = stringResource(R.string.rules_allow_one_minute),
                    warnFirst = stringResource(R.string.rules_duration_warn_first_title) to
                        stringResource(R.string.rules_duration_warn_first_body),
                    warnSecond = stringResource(R.string.rules_duration_warn_second_title) to
                        stringResource(R.string.rules_duration_warn_second_body),
                    onChange = { r = r.copy(durationMs = it) },
                )

                ToggleRow(
                    stringResource(R.string.rules_only_screen_off), r.onlyWhenScreenOff,
                ) {
                    r = r.copy(onlyWhenScreenOff = it)
                }

                ToggleRow(
                    label = stringResource(R.string.rules_only_face_down),
                    checked = r.onlyWhenFaceDown,
                    enabled = faceDownSensorAvailable || r.onlyWhenFaceDown,
                ) { wanted ->
                    when {
                        !wanted -> r = r.copy(onlyWhenFaceDown = false)
                        faceDownNoticeAccepted -> r = r.copy(onlyWhenFaceDown = true)
                        else -> confirmingFaceDown = true
                    }
                }
                Caption(stringResource(R.string.face_down_caution))
                if (!faceDownSensorAvailable) {
                    Caption(stringResource(R.string.face_down_no_sensor))
                }

                if (r.pattern.usesSpeed) {
                    PixelSlider(
                        stringResource(R.string.rules_time_per_cycle),
                        r.speedMs.toFloat(), 150f..5000f,
                        { r = r.copy(speedMs = it.toInt()) },
                        typeInSeconds = true,
                    ) { formatDuration(it.toInt()) }
                }

                PixelSlider(
                    stringResource(R.string.rules_brightness),
                    r.brightness, 0.05f..1f,
                    { r = r.copy(brightness = it) },
                ) { stringResource(R.string.common_percent, (it * 100).toInt()) }

                FilledTonalButton(onClick = { onTest(r) }, modifier = Modifier.fillMaxWidth()) {
                    ButtonLabel(stringResource(R.string.rules_test_on_leds))
                }

                if (replacesAnother) {
                    Caption(stringResource(R.string.bluetooth_replace_warning))
                }
            }
        },
    )

    if (confirmingFaceDown) {
        FaceDownConsentDialog(
            onAccepted = {
                onAcceptFaceDownNotice()
                r = r.copy(onlyWhenFaceDown = true)
                confirmingFaceDown = false
            },
            onDismiss = { confirmingFaceDown = false },
        )
    }
}

private fun hasBluetoothConnectPermission(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        context.checkSelfPermission(android.Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
    } else {
        true
    }
}
