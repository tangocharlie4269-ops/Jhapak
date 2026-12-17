package com.example.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Api
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AutoAcceptSettings
import com.example.data.model.PlatformPreference
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.JetBlack
import com.example.ui.theme.PureWhite
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: AutoAcceptSettings,
    isSaving: Boolean,
    onSaveSettings: (AutoAcceptSettings) -> Unit,
    modifier: Modifier = Modifier
) {
    var autoAcceptEnabled by remember(settings) { mutableStateOf(settings.autoAcceptEnabled) }
    var minimumFareText by remember(settings) {
        mutableStateOf(settings.minimumFare.roundToInt().toString())
    }
    var maxPickupKm by remember(settings) {
        mutableFloatStateOf(settings.maxPickupDistanceKm.toFloat())
    }
    var minEpk by remember(settings) {
        mutableFloatStateOf(settings.minEarningsPerKm.toFloat())
    }
    var preferredAreas by remember(settings) { mutableStateOf(settings.preferredAreas) }
    var newAreaText by remember { mutableStateOf("") }
    var workStartHour by remember(settings) { mutableIntStateOf(settings.workStartHour.toInt()) }
    var workStartMinute by remember(settings) { mutableIntStateOf(settings.workStartMinute.toInt()) }
    var workEndHour by remember(settings) { mutableIntStateOf(settings.workEndHour.toInt()) }
    var workEndMinute by remember(settings) { mutableIntStateOf(settings.workEndMinute.toInt()) }
    var platformFilter by remember(settings) { mutableStateOf(settings.platformFilterEnum()) }
    var avoidShortTrips by remember(settings) { mutableStateOf(settings.avoidShortTrips) }
    var minTripKm by remember(settings) { mutableFloatStateOf(settings.minTripDistanceKm.toFloat()) }
    var voiceAlertsEnabled by remember(settings) { mutableStateOf(settings.voiceAlertsEnabled) }

    var editingStartTime by remember { mutableStateOf<Boolean?>(null) }

    LaunchedEffect(settings) {
        autoAcceptEnabled = settings.autoAcceptEnabled
        minimumFareText = settings.minimumFare.roundToInt().toString()
        maxPickupKm = settings.maxPickupDistanceKm.toFloat()
        minEpk = settings.minEarningsPerKm.toFloat()
        preferredAreas = settings.preferredAreas
        workStartHour = settings.workStartHour.toInt()
        workStartMinute = settings.workStartMinute.toInt()
        workEndHour = settings.workEndHour.toInt()
        workEndMinute = settings.workEndMinute.toInt()
        platformFilter = settings.platformFilterEnum()
        avoidShortTrips = settings.avoidShortTrips
        minTripKm = settings.minTripDistanceKm.toFloat()
        voiceAlertsEnabled = settings.voiceAlertsEnabled
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 640.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )

            // Master Auto-Accept Assistance Card
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = JetBlack,
                    contentColor = PureWhite
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Auto Accept Assistance",
                            style = MaterialTheme.typography.titleLarge,
                            color = PureWhite
                        )
                        Text(
                            text = "Uses authorised partner APIs when connected, or instant notification alerts & scoring.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = PureWhite.copy(alpha = 0.75f)
                        )
                    }
                    Switch(
                        checked = autoAcceptEnabled,
                        onCheckedChange = { autoAcceptEnabled = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = JetBlack,
                            checkedTrackColor = EmeraldBright
                        ),
                        modifier = Modifier.testTag("auto_accept_toggle")
                    )
                }
            }

            // Fare & Distance Rules Card
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = "Fare & Distance Thresholds",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    OutlinedTextField(
                        value = minimumFareText,
                        onValueChange = { input ->
                            minimumFareText = input.filter { it.isDigit() }.take(5)
                        },
                        label = { Text("Minimum Fare (₹)") },
                        prefix = { Text("₹ ") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("min_fare_input")
                    )

                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Max Pickup Distance", style = MaterialTheme.typography.bodyLarge)
                            Text(
                                text = "${String.format("%.1f", maxPickupKm)} km",
                                style = MaterialTheme.typography.titleMedium,
                                color = EmeraldPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Slider(
                            value = maxPickupKm,
                            onValueChange = { maxPickupKm = it },
                            valueRange = 0.5f..10.0f,
                            steps = 18,
                            colors = SliderDefaults.colors(
                                thumbColor = EmeraldPrimary,
                                activeTrackColor = EmeraldPrimary
                            ),
                            modifier = Modifier.testTag("max_pickup_slider")
                        )
                    }

                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Min Earnings per km", style = MaterialTheme.typography.bodyLarge)
                            Text(
                                text = "₹${String.format("%.1f", minEpk)}/km",
                                style = MaterialTheme.typography.titleMedium,
                                color = EmeraldPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Slider(
                            value = minEpk,
                            onValueChange = { minEpk = it },
                            valueRange = 8f..40f,
                            steps = 31,
                            colors = SliderDefaults.colors(
                                thumbColor = EmeraldPrimary,
                                activeTrackColor = EmeraldPrimary
                            ),
                            modifier = Modifier.testTag("min_epk_slider")
                        )
                    }
                }
            }

            // Preferred Operating Areas Card
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Preferred Operating Areas",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Leave empty to allow all zones, or add priority localities (max 15).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = newAreaText,
                            onValueChange = { newAreaText = it.take(36) },
                            label = { Text("Add area (e.g. Indiranagar)") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("add_area_input")
                        )
                        IconButton(
                            onClick = {
                                val trimmed = newAreaText.trim()
                                if (trimmed.isNotEmpty() &&
                                    preferredAreas.size < 15 &&
                                    preferredAreas.none { it.equals(trimmed, ignoreCase = true) }
                                ) {
                                    preferredAreas = preferredAreas + trimmed
                                    newAreaText = ""
                                }
                            },
                            modifier = Modifier.testTag("add_area_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = "Add preferred area",
                                tint = EmeraldPrimary
                            )
                        }
                    }

                    if (preferredAreas.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            preferredAreas.forEach { area ->
                                InputChip(
                                    selected = true,
                                    onClick = {
                                        preferredAreas = preferredAreas.filterNot { it == area }
                                    },
                                    label = { Text(area) },
                                    trailingIcon = {
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = "Remove $area",
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Working Hours & Ride Filtering Card
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = "Working Hours & Filtering",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { editingStartTime = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("work_start_time_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Schedule,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Start: ${formatTime(workStartHour, workStartMinute)}")
                        }

                        OutlinedButton(
                            onClick = { editingStartTime = false },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("work_end_time_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Schedule,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("End: ${formatTime(workEndHour, workEndMinute)}")
                        }
                    }

                    Text(
                        text = "Platform Filter",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PlatformPreference.entries.forEach { pref ->
                            FilterChip(
                                selected = platformFilter == pref,
                                onClick = { platformFilter = pref },
                                label = { Text(pref.displayName) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = EmeraldPrimary,
                                    selectedLabelColor = PureWhite
                                )
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Avoid Short Trips", style = MaterialTheme.typography.bodyLarge)
                            Text(
                                text = "Flag trips shorter than ${String.format("%.1f", minTripKm)} km",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = avoidShortTrips,
                            onCheckedChange = { avoidShortTrips = it },
                            modifier = Modifier.testTag("avoid_short_trips_switch")
                        )
                    }

                    if (avoidShortTrips) {
                        Slider(
                            value = minTripKm,
                            onValueChange = { minTripKm = it },
                            valueRange = 0.5f..6.0f,
                            steps = 10,
                            colors = SliderDefaults.colors(
                                thumbColor = EmeraldPrimary,
                                activeTrackColor = EmeraldPrimary
                            )
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Voice Announcements", style = MaterialTheme.typography.bodyLarge)
                            Text(
                                text = "Speak fare & ₹/km recommendation aloud",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = voiceAlertsEnabled,
                            onCheckedChange = { voiceAlertsEnabled = it },
                            modifier = Modifier.testTag("voice_alerts_switch")
                        )
                    }
                }
            }

            // Authorized API Readiness Card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Api,
                        contentDescription = null,
                        tint = EmeraldPrimary
                    )
                    Column {
                        Text(
                            text = "Authorised Integration Ready",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Rule evaluation runs automatically via notification assist; official OAuth partner APIs plug in cleanly without password collection.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Button(
                onClick = {
                    val parsedMinFare = minimumFareText.toDoubleOrNull() ?: settings.minimumFare
                    onSaveSettings(
                        settings.copy(
                            autoAcceptEnabled = autoAcceptEnabled,
                            minimumFare = parsedMinFare,
                            maxPickupDistanceKm = (maxPickupKm * 10).roundToInt() / 10.0,
                            minEarningsPerKm = (minEpk * 10).roundToInt() / 10.0,
                            preferredAreas = preferredAreas,
                            workStartHour = workStartHour.toLong(),
                            workStartMinute = workStartMinute.toLong(),
                            workEndHour = workEndHour.toLong(),
                            workEndMinute = workEndMinute.toLong(),
                            platformFilter = platformFilter.name,
                            minTripDistanceKm = (minTripKm * 10).roundToInt() / 10.0,
                            avoidShortTrips = avoidShortTrips,
                            voiceAlertsEnabled = voiceAlertsEnabled
                        )
                    )
                },
                enabled = !isSaving,
                colors = ButtonDefaults.buttonColors(
                    containerColor = EmeraldPrimary,
                    contentColor = PureWhite
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("save_settings_button")
            ) {
                Text(
                    text = if (isSaving) "Saving..." else stringResource(R.string.settings_save),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    editingStartTime?.let { isStart ->
        val timeState = rememberTimePickerState(
            initialHour = if (isStart) workStartHour else workEndHour,
            initialMinute = if (isStart) workStartMinute else workEndMinute,
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { editingStartTime = null },
            title = { Text(if (isStart) "Shift Start Time" else "Shift End Time") },
            text = { TimePicker(state = timeState) },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (isStart) {
                            workStartHour = timeState.hour
                            workStartMinute = timeState.minute
                        } else {
                            workEndHour = timeState.hour
                            workEndMinute = timeState.minute
                        }
                        editingStartTime = null
                    }
                ) {
                    Text("Set")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingStartTime = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

private fun formatTime(hour: Int, minute: Int): String {
    return String.format("%02d:%02d", hour, minute)
}
