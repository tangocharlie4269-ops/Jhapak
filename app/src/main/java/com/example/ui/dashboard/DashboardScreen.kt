package com.example.ui.dashboard

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AddAlert
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.model.AutoAcceptSettings
import com.example.data.model.DriverProfile
import com.example.data.model.IncomingRideRequest
import com.example.data.model.RideEvaluation
import com.example.data.model.RidePlatform
import com.example.service.RideNotificationBus
import com.example.ui.DashboardMetrics
import com.example.ui.theme.AlertRed
import com.example.ui.theme.AlertRedTint
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.EmeraldTint
import com.example.ui.theme.JetBlack
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.PureWhite
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberTint
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    profile: DriverProfile,
    settings: AutoAcceptSettings,
    metrics: DashboardMetrics,
    currentRide: IncomingRideRequest?,
    currentEvaluation: RideEvaluation?,
    isSaving: Boolean,
    onToggleAssistant: () -> Unit,
    onToggleOnline: () -> Unit,
    onAcceptRide: (RidePlatform) -> Unit,
    onRejectRide: () -> Unit,
    onDismissRide: () -> Unit,
    onSubmitRideOffer: (RidePlatform, String, String, Double?, Double, Double) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var listenerEnabled by remember {
        mutableStateOf(RideNotificationBus.isNotificationListenerEnabled(context))
    }
    var showEvaluateSheet by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                listenerEnabled = RideNotificationBus.isNotificationListenerEnabled(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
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
            // Cockpit Hero Card with Online Toggle & Large Start/Stop Assistant Button
            CockpitControlCard(
                profile = profile,
                autoAcceptEnabled = settings.autoAcceptEnabled,
                onToggleAssistant = onToggleAssistant,
                onToggleOnline = onToggleOnline
            )

            // Notification Listener & Compliance Status Strip
            NotificationPermissionStrip(
                listenerEnabled = listenerEnabled,
                onGrantAccess = { RideNotificationBus.openNotificationListenerSettings(context) }
            )

            // 2x2 Driver Metrics Grid
            MetricsGrid(metrics = metrics)

            // Ride Request Assistance Section
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.ride_assist_header),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                TextButton(
                    onClick = { showEvaluateSheet = true },
                    modifier = Modifier.testTag("evaluate_ride_offer_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.AddAlert,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.ride_evaluate_button))
                }
            }

            if (currentRide != null && currentEvaluation != null) {
                ActiveRideAssistCard(
                    ride = currentRide,
                    evaluation = currentEvaluation,
                    isSaving = isSaving,
                    onManualAccept = { onAcceptRide(currentRide.platform) },
                    onReject = onRejectRide,
                    onDismiss = onDismissRide,
                    onOpenApp = {
                        RideNotificationBus.launchRideApp(context, currentRide.platform)
                    }
                )
            } else {
                WaitingRideCard(
                    assistantActive = profile.assistantActive,
                    onEvaluateClick = { showEvaluateSheet = true }
                )
            }

            // Authorized API / Policy Notice
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Shield,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = stringResource(R.string.compliance_banner),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    if (showEvaluateSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showEvaluateSheet = false },
            sheetState = sheetState
        ) {
            EvaluateRideSheetContent(
                onCancel = { showEvaluateSheet = false },
                onEvaluate = { platform, pickup, dest, fare, pickupKm, tripKm ->
                    onSubmitRideOffer(platform, pickup, dest, fare, pickupKm, tripKm)
                    showEvaluateSheet = false
                }
            )
        }
    }
}

@Composable
private fun CockpitControlCard(
    profile: DriverProfile,
    autoAcceptEnabled: Boolean,
    onToggleAssistant: () -> Unit,
    onToggleOnline: () -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "assistantPulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )

    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = JetBlack,
            contentColor = PureWhite
        ),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.5.dp,
                color = if (profile.assistantActive) EmeraldBright else ObsidianElevated,
                shape = RoundedCornerShape(24.dp)
            )
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = profile.driverName.ifBlank { "Auto Driver" },
                        style = MaterialTheme.typography.titleLarge,
                        color = PureWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .scale(if (profile.onlineStatus) pulseScale else 1f)
                                .clip(CircleShape)
                                .background(
                                    if (profile.onlineStatus) EmeraldBright else PureWhite.copy(alpha = 0.4f)
                                )
                        )
                        Text(
                            text = if (profile.onlineStatus) {
                                stringResource(R.string.status_online)
                            } else {
                                stringResource(R.string.status_offline)
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = if (profile.onlineStatus) EmeraldBright else PureWhite.copy(alpha = 0.7f)
                        )
                        if (profile.vehicleRegNumber.isNotBlank()) {
                            Text(
                                text = "• ${profile.vehicleRegNumber}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = PureWhite.copy(alpha = 0.7f)
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.PowerSettingsNew,
                        contentDescription = null,
                        tint = if (profile.onlineStatus) EmeraldBright else PureWhite.copy(alpha = 0.6f),
                        modifier = Modifier.size(18.dp)
                    )
                    Switch(
                        checked = profile.onlineStatus,
                        onCheckedChange = { onToggleOnline() },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = JetBlack,
                            checkedTrackColor = EmeraldBright,
                            uncheckedThumbColor = PureWhite,
                            uncheckedTrackColor = ObsidianElevated
                        ),
                        modifier = Modifier.testTag("online_status_switch")
                    )
                }
            }

            // Large Start / Stop Assistant Button
            Button(
                onClick = onToggleAssistant,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (profile.assistantActive) PureWhite else EmeraldBright,
                    contentColor = JetBlack
                ),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(68.dp)
                    .testTag("start_stop_assistant_button")
            ) {
                Icon(
                    imageVector = if (profile.assistantActive) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = if (profile.assistantActive) {
                        stringResource(R.string.assistant_stop)
                    } else {
                        stringResource(R.string.assistant_start)
                    },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (profile.assistantActive) {
                        stringResource(R.string.assistant_running_hint)
                    } else {
                        stringResource(R.string.assistant_idle_hint)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = PureWhite.copy(alpha = 0.78f)
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (autoAcceptEnabled) EmeraldBright.copy(alpha = 0.2f) else ObsidianElevated
                ) {
                    Text(
                        text = if (autoAcceptEnabled) "Auto-Rule ON" else "Assist Only",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (autoAcceptEnabled) EmeraldBright else PureWhite.copy(alpha = 0.75f),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun NotificationPermissionStrip(
    listenerEnabled: Boolean,
    onGrantAccess: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (listenerEnabled) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            WarningAmberTint
        },
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = if (listenerEnabled) {
                        Icons.Filled.NotificationsActive
                    } else {
                        Icons.Filled.NotificationsOff
                    },
                    contentDescription = null,
                    tint = if (listenerEnabled) EmeraldPrimary else WarningAmber
                )
                Text(
                    text = if (listenerEnabled) {
                        stringResource(R.string.listener_enabled)
                    } else {
                        stringResource(R.string.listener_disabled)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = JetBlack
                )
            }
            if (!listenerEnabled) {
                TextButton(
                    onClick = onGrantAccess,
                    modifier = Modifier.testTag("grant_notification_access_button")
                ) {
                    Text(
                        text = stringResource(R.string.listener_grant_action),
                        color = JetBlack,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun MetricsGrid(metrics: DashboardMetrics) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MetricTile(
                label = stringResource(R.string.metric_daily_trips),
                value = metrics.dailyTrips.toString(),
                accentColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f)
            )
            MetricTile(
                label = stringResource(R.string.metric_daily_earnings),
                value = "₹${metrics.dailyEarnings.roundToInt()}",
                accentColor = EmeraldPrimary,
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MetricTile(
                label = stringResource(R.string.metric_accepted),
                value = metrics.totalAccepted.toString(),
                accentColor = EmeraldPrimary,
                modifier = Modifier.weight(1f)
            )
            MetricTile(
                label = stringResource(R.string.metric_rejected),
                value = metrics.totalRejected.toString(),
                accentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    accentColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier.border(
            1.dp,
            MaterialTheme.colorScheme.outline,
            RoundedCornerShape(18.dp)
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                color = accentColor,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun ActiveRideAssistCard(
    ride: IncomingRideRequest,
    evaluation: RideEvaluation,
    isSaving: Boolean,
    onManualAccept: () -> Unit,
    onReject: () -> Unit,
    onDismiss: () -> Unit,
    onOpenApp: () -> Unit
) {
    val recBg = if (evaluation.recommended) EmeraldTint else AlertRedTint
    val recTint = if (evaluation.recommended) EmeraldPrimary else AlertRed

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 2.dp,
                color = if (evaluation.recommended) EmeraldBright else AlertRed,
                shape = RoundedCornerShape(22.dp)
            )
            .testTag("active_ride_assist_card")
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = JetBlack,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = ride.platform.displayName.uppercase(),
                            color = EmeraldBright,
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    Text(
                        text = if (ride.fromSystemNotification) "From Notification" else "Evaluated Offer",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Dismiss ride alert"
                    )
                }
            }

            // Recommendation Banner
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = recBg,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = if (evaluation.recommended) {
                            Icons.Filled.CheckCircle
                        } else {
                            Icons.Filled.ThumbDown
                        },
                        contentDescription = null,
                        tint = recTint
                    )
                    Column {
                        Text(
                            text = if (evaluation.recommended) "ACCEPT RECOMMENDED" else "SKIP RECOMMENDED",
                            style = MaterialTheme.typography.labelLarge,
                            color = recTint
                        )
                        Text(
                            text = evaluation.reason,
                            style = MaterialTheme.typography.bodyMedium,
                            color = JetBlack
                        )
                    }
                }
            }

            // Pickup & Destination
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.LocationOn,
                        contentDescription = "Pickup",
                        tint = EmeraldPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = "PICKUP",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = ride.pickupLocation,
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Route,
                        contentDescription = "Destination",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = "DESTINATION",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = ride.destination,
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

            // Fare, Distances & Earnings/km Breakdown
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                StatColumn(
                    title = "Est. Fare",
                    value = ride.estimatedFare?.let { "₹${it.roundToInt()}" } ?: "N/A"
                )
                StatColumn(
                    title = "Pickup",
                    value = "${String.format("%.1f", ride.pickupDistanceKm)} km"
                )
                StatColumn(
                    title = "Trip",
                    value = "${String.format("%.1f", ride.tripDistanceKm)} km"
                )
                StatColumn(
                    title = "Earn / km",
                    value = if (ride.estimatedFare != null) {
                        "₹${String.format("%.1f", evaluation.earningsPerKm)}"
                    } else "N/A",
                    highlight = evaluation.recommended
                )
            }

            // Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onReject,
                    enabled = !isSaving,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("reject_ride_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.ThumbDown,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.ride_reject))
                }

                Button(
                    onClick = onManualAccept,
                    enabled = !isSaving,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EmeraldPrimary,
                        contentColor = PureWhite
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1.3f)
                        .height(52.dp)
                        .testTag("manual_accept_ride_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.ThumbUp,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.ride_accept_manual),
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (ride.platform.packageName != null) {
                TextButton(
                    onClick = onOpenApp,
                    modifier = Modifier
                        .align(Alignment.End)
                        .testTag("open_partner_app_button")
                ) {
                    Text("${stringResource(R.string.ride_open_app)} (${ride.platform.displayName})")
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun StatColumn(
    title: String,
    value: String,
    highlight: Boolean = false
) {
    Column(horizontalAlignment = Alignment.Start) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = if (highlight) EmeraldPrimary else MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun WaitingRideCard(
    assistantActive: Boolean,
    onEvaluateClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.DirectionsCar,
                    contentDescription = null,
                    tint = EmeraldPrimary,
                    modifier = Modifier.size(28.dp)
                )
            }
            Text(
                text = if (assistantActive) {
                    stringResource(R.string.ride_waiting_title)
                } else {
                    "Assistant Paused"
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = stringResource(R.string.ride_waiting_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedButton(
                onClick = onEvaluateClick,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("empty_evaluate_ride_button")
            ) {
                Text(stringResource(R.string.ride_evaluate_button))
            }
        }
    }
}

@Composable
private fun EvaluateRideSheetContent(
    onCancel: () -> Unit,
    onEvaluate: (RidePlatform, String, String, Double?, Double, Double) -> Unit
) {
    var platform by remember { mutableStateOf(RidePlatform.OLA) }
    var pickup by remember { mutableStateOf("") }
    var destination by remember { mutableStateOf("") }
    var fareText by remember { mutableStateOf("") }
    var pickupDistText by remember { mutableStateOf("1.2") }
    var tripDistText by remember { mutableStateOf("4.5") }
    var formError by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Score Ride Request",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Check fare per km and accept recommendation against your saved rules.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(RidePlatform.OLA, RidePlatform.UBER, RidePlatform.OTHER).forEach { item ->
                FilterChip(
                    selected = platform == item,
                    onClick = { platform = item },
                    label = { Text(item.displayName) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = EmeraldPrimary,
                        selectedLabelColor = PureWhite
                    )
                )
            }
        }

        OutlinedTextField(
            value = pickup,
            onValueChange = { pickup = it },
            label = { Text("Pickup Location") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("ride_pickup_input")
        )
        OutlinedTextField(
            value = destination,
            onValueChange = { destination = it },
            label = { Text("Destination") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("ride_destination_input")
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = fareText,
                onValueChange = { fareText = it },
                label = { Text("Est. Fare (₹)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("ride_fare_input")
            )
            OutlinedTextField(
                value = pickupDistText,
                onValueChange = { pickupDistText = it },
                label = { Text("Pickup (km)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("ride_pickup_km_input")
            )
            OutlinedTextField(
                value = tripDistText,
                onValueChange = { tripDistText = it },
                label = { Text("Trip (km)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("ride_trip_km_input")
            )
        }

        AnimatedVisibility(visible = formError != null) {
            Text(
                text = formError.orEmpty(),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp, bottom = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onCancel,
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
            ) {
                Text("Cancel")
            }
            Button(
                onClick = {
                    val pickupDist = pickupDistText.toDoubleOrNull()
                    val tripDist = tripDistText.toDoubleOrNull()
                    val fare = fareText.trim().takeIf { it.isNotEmpty() }?.toDoubleOrNull()
                    if (pickup.isBlank() || destination.isBlank()) {
                        formError = "Enter both pickup location and destination."
                    } else if (pickupDist == null || pickupDist < 0.0) {
                        formError = "Enter a valid pickup distance."
                    } else if (tripDist == null || tripDist < 0.1) {
                        formError = "Trip distance must be at least 0.1 km."
                    } else {
                        onEvaluate(platform, pickup, destination, fare, pickupDist, tripDist)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                modifier = Modifier
                    .weight(1.2f)
                    .height(50.dp)
                    .testTag("submit_ride_evaluation_button")
            ) {
                Text("Check Recommendation", fontWeight = FontWeight.Bold)
            }
        }
    }
}
