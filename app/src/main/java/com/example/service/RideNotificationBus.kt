package com.example.service

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.text.TextUtils
import com.example.data.model.IncomingRideRequest
import com.example.data.model.RidePlatform
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

object RideNotificationBus {
    private val _currentRideRequest = MutableStateFlow<IncomingRideRequest?>(null)
    val currentRideRequest: StateFlow<IncomingRideRequest?> = _currentRideRequest.asStateFlow()

    private val _assistantMonitoringEnabled = MutableStateFlow(false)
    val assistantMonitoringEnabled: StateFlow<Boolean> = _assistantMonitoringEnabled.asStateFlow()

    fun setMonitoringEnabled(enabled: Boolean) {
        _assistantMonitoringEnabled.value = enabled
    }

    fun publishRideRequest(request: IncomingRideRequest) {
        _currentRideRequest.value = request
    }

    fun clearCurrentRideRequest() {
        _currentRideRequest.value = null
    }

    fun isNotificationListenerEnabled(context: Context): Boolean {
        val pkgName = context.packageName
        val flat = Settings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners"
        ) ?: return false
        if (TextUtils.isEmpty(flat)) return false
        val names = flat.split(":")
        val targetComponent = ComponentName(pkgName, RideNotificationListenerService::class.java.name)
        return names.any { name ->
            val cn = ComponentName.unflattenFromString(name)
            cn != null && cn == targetComponent
        }
    }

    fun openNotificationListenerSettings(context: Context) {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun launchRideApp(context: Context, platform: RidePlatform): Boolean {
        val pkg = platform.packageName ?: return false
        val launchIntent = context.packageManager.getLaunchIntentForPackage(pkg) ?: return false
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(launchIntent)
        return true
    }

    fun parseRideNotification(
        packageName: String,
        title: String,
        body: String
    ): IncomingRideRequest? {
        val combined = "$title\n$body"
        val lower = combined.lowercase()

        val platform = when {
            packageName.contains("ola", ignoreCase = true) || lower.contains("ola") -> RidePlatform.OLA
            packageName.contains("uber", ignoreCase = true) || lower.contains("uber") -> RidePlatform.UBER
            else -> RidePlatform.OTHER
        }

        val looksLikeRideAlert = platform != RidePlatform.OTHER && (
            lower.contains("ride") ||
                lower.contains("trip") ||
                lower.contains("pickup") ||
                lower.contains("drop") ||
                lower.contains("fare") ||
                lower.contains("km") ||
                lower.contains("₹") ||
                lower.contains("rs")
            )
        if (!looksLikeRideAlert) return null

        val fareRegex = Regex("""(?:₹|rs\.?\s*|inr\s*)(\d+(?:\.\d{1,2})?)""", RegexOption.IGNORE_CASE)
        val fare = fareRegex.find(combined)?.groupValues?.getOrNull(1)?.toDoubleOrNull()

        val kmMatches = Regex("""(\d+(?:\.\d{1,2})?)\s*km""", RegexOption.IGNORE_CASE)
            .findAll(combined)
            .mapNotNull { it.groupValues.getOrNull(1)?.toDoubleOrNull() }
            .toList()

        val pickupDist = kmMatches.getOrNull(0) ?: 1.0
        val tripDist = kmMatches.getOrNull(1) ?: kmMatches.getOrNull(0) ?: 3.0

        val pickupMatch = Regex("""(?:pickup|from)[:\s-]+([^\n•|]+)""", RegexOption.IGNORE_CASE)
            .find(combined)?.groupValues?.getOrNull(1)?.trim()
        val dropMatch = Regex("""(?:drop|dest(?:ination)?|to)[:\s-]+([^\n•|]+)""", RegexOption.IGNORE_CASE)
            .find(combined)?.groupValues?.getOrNull(1)?.trim()

        val pickup = pickupMatch?.takeIf { it.isNotEmpty() } ?: title.ifBlank { "Detected Pickup" }
        val dest = dropMatch?.takeIf { it.isNotEmpty() } ?: body.lines().firstOrNull()?.take(80)
            ?.ifBlank { "See partner app" } ?: "See partner app"

        return IncomingRideRequest(
            requestId = UUID.randomUUID().toString(),
            platform = platform,
            pickupLocation = pickup.take(160),
            destination = dest.take(160),
            estimatedFare = fare,
            pickupDistanceKm = pickupDist.coerceIn(0.0, 200.0),
            tripDistanceKm = tripDist.coerceIn(0.1, 500.0),
            rawNotificationTitle = title.take(120),
            rawNotificationBody = body.take(240),
            fromSystemNotification = true
        )
    }
}
