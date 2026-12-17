package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.util.Calendar
import kotlin.math.roundToInt

enum class VehicleType(val displayName: String) {
    AUTO_RICKSHAW("Auto Rickshaw"),
    ELECTRIC_AUTO("Electric Auto (e-Auto)"),
    CNG_AUTO("CNG Auto");

    companion object {
        fun fromRaw(raw: String?): VehicleType =
            entries.firstOrNull { it.name == raw } ?: AUTO_RICKSHAW
    }
}

enum class PlatformPreference(val displayName: String) {
    BOTH("Ola & Uber"),
    OLA("Ola Auto"),
    UBER("Uber Auto");

    companion object {
        fun fromRaw(raw: String?): PlatformPreference =
            entries.firstOrNull { it.name == raw } ?: BOTH
    }
}

enum class RidePlatform(val displayName: String, val packageName: String?) {
    OLA("Ola", "com.olacabs.driver"),
    UBER("Uber", "com.ubercab.driver"),
    OTHER("Other", null);

    companion object {
        fun fromRaw(raw: String?): RidePlatform =
            entries.firstOrNull { it.name == raw } ?: OTHER
    }
}

enum class RideDecision(val displayName: String) {
    ACCEPTED("Accepted"),
    REJECTED("Rejected");

    companion object {
        fun fromRaw(raw: String?): RideDecision =
            entries.firstOrNull { it.name == raw } ?: REJECTED
    }
}

enum class DecisionSource(val displayName: String) {
    MANUAL("Manual Accept"),
    AUTHORISED_API("Authorised API"),
    NOTIFICATION_ASSIST("Notification Assist");

    companion object {
        fun fromRaw(raw: String?): DecisionSource =
            entries.firstOrNull { it.name == raw } ?: MANUAL
    }
}

@Keep
@IgnoreExtraProperties
data class DriverProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val driverName: String = "",
    val mobileNumber: String = "",
    val vehicleRegNumber: String = "",
    val vehicleType: String = VehicleType.AUTO_RICKSHAW.name,
    val platformPreference: String = PlatformPreference.BOTH.name,
    val assistantActive: Boolean = false,
    val onlineStatus: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun vehicleTypeEnum(): VehicleType = VehicleType.fromRaw(vehicleType)
    fun platformPreferenceEnum(): PlatformPreference = PlatformPreference.fromRaw(platformPreference)
}

@Keep
@IgnoreExtraProperties
data class AutoAcceptSettings(
    @DocumentId val id: String = "",
    val userId: String = "",
    val autoAcceptEnabled: Boolean = false,
    val minimumFare: Double = 50.0,
    val maxPickupDistanceKm: Double = 2.5,
    val minEarningsPerKm: Double = 14.0,
    val preferredAreas: List<String> = emptyList(),
    val workStartHour: Long = 6L,
    val workStartMinute: Long = 0L,
    val workEndHour: Long = 22L,
    val workEndMinute: Long = 0L,
    val platformFilter: String = PlatformPreference.BOTH.name,
    val minTripDistanceKm: Double = 1.5,
    val avoidShortTrips: Boolean = false,
    val voiceAlertsEnabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun platformFilterEnum(): PlatformPreference = PlatformPreference.fromRaw(platformFilter)
}

@Keep
@IgnoreExtraProperties
data class RideRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val platform: String = RidePlatform.OLA.name,
    val pickupLocation: String = "",
    val destination: String = "",
    val estimatedFare: Double = 0.0,
    val pickupDistanceKm: Double = 0.0,
    val tripDistanceKm: Double = 1.0,
    val earningsPerKm: Double = 0.0,
    val recommended: Boolean = false,
    val recommendationReason: String = "",
    val decision: String = RideDecision.ACCEPTED.name,
    val decisionSource: String = DecisionSource.MANUAL.name,
    val rideTimestampMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun platformEnum(): RidePlatform = RidePlatform.fromRaw(platform)
    fun decisionEnum(): RideDecision = RideDecision.fromRaw(decision)
    fun decisionSourceEnum(): DecisionSource = DecisionSource.fromRaw(decisionSource)
}

data class IncomingRideRequest(
    val requestId: String,
    val platform: RidePlatform,
    val pickupLocation: String,
    val destination: String,
    val estimatedFare: Double?,
    val pickupDistanceKm: Double,
    val tripDistanceKm: Double,
    val receivedAtMs: Long = System.currentTimeMillis(),
    val rawNotificationTitle: String = "",
    val rawNotificationBody: String = "",
    val fromSystemNotification: Boolean = false
) {
    val tripEarningsPerKm: Double
        get() = if (estimatedFare != null && tripDistanceKm > 0.0) {
            ((estimatedFare / tripDistanceKm) * 100.0).roundToInt() / 100.0
        } else 0.0

    val effectiveEarningsPerKm: Double
        get() {
            val totalKm = pickupDistanceKm + tripDistanceKm
            return if (estimatedFare != null && totalKm > 0.0) {
                ((estimatedFare / totalKm) * 100.0).roundToInt() / 100.0
            } else 0.0
        }
}

data class RideEvaluation(
    val recommended: Boolean,
    val reason: String,
    val earningsPerKm: Double,
    val effectiveEarningsPerKm: Double,
    val matchedPreferredArea: Boolean
)

object RideRuleEvaluator {
    fun evaluate(
        request: IncomingRideRequest,
        settings: AutoAcceptSettings,
        nowMillis: Long = System.currentTimeMillis()
    ): RideEvaluation {
        val fare = request.estimatedFare ?: 0.0
        val epk = request.tripEarningsPerKm
        val effectiveEpk = request.effectiveEarningsPerKm
        val failures = mutableListOf<String>()

        // Platform filter check
        val filter = settings.platformFilterEnum()
        if (filter == PlatformPreference.OLA && request.platform != RidePlatform.OLA) {
            failures.add("Filtered for Ola only")
        } else if (filter == PlatformPreference.UBER && request.platform != RidePlatform.UBER) {
            failures.add("Filtered for Uber only")
        }

        // Working hours check
        if (!isWithinWorkingHours(settings, nowMillis)) {
            failures.add("Outside configured working hours")
        }

        // Minimum fare check (if fare available)
        if (request.estimatedFare != null && fare < settings.minimumFare) {
            failures.add("Fare ₹${fare.roundToInt()} below ₹${settings.minimumFare.roundToInt()} min")
        }

        // Pickup distance check
        if (request.pickupDistanceKm > settings.maxPickupDistanceKm) {
            failures.add("Pickup ${formatKm(request.pickupDistanceKm)} km > ${formatKm(settings.maxPickupDistanceKm)} km limit")
        }

        // Earnings per km check
        if (request.estimatedFare != null && epk < settings.minEarningsPerKm) {
            failures.add("₹${formatTwoDecimals(epk)}/km below ₹${formatTwoDecimals(settings.minEarningsPerKm)}/km min")
        }

        // Short trip filter
        if (settings.avoidShortTrips && request.tripDistanceKm < settings.minTripDistanceKm) {
            failures.add("Trip ${formatKm(request.tripDistanceKm)} km shorter than ${formatKm(settings.minTripDistanceKm)} km")
        }

        // Preferred operating area check (boost / filter when areas are specified)
        val areas = settings.preferredAreas.map { it.trim() }.filter { it.isNotEmpty() }
        val areaMatch = if (areas.isEmpty()) {
            true
        } else {
            areas.any { area ->
                request.pickupLocation.contains(area, ignoreCase = true) ||
                    request.destination.contains(area, ignoreCase = true)
            }
        }
        if (areas.isNotEmpty() && !areaMatch) {
            failures.add("Outside preferred areas")
        }

        val recommended = failures.isEmpty()
        val reason = if (recommended) {
            if (request.estimatedFare != null) {
                "Recommended: ₹${formatTwoDecimals(epk)}/km • ${formatKm(request.pickupDistanceKm)} km pickup"
            } else {
                "Recommended: Matches pickup (${formatKm(request.pickupDistanceKm)} km) and area rules"
            }
        } else {
            "Skip suggested: ${failures.first()}"
        }

        return RideEvaluation(
            recommended = recommended,
            reason = reason,
            earningsPerKm = epk,
            effectiveEarningsPerKm = effectiveEpk,
            matchedPreferredArea = areaMatch
        )
    }

    fun isWithinWorkingHours(settings: AutoAcceptSettings, nowMillis: Long): Boolean {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val currentMinutes = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val startMinutes = (settings.workStartHour.toInt() * 60) + settings.workStartMinute.toInt()
        val endMinutes = (settings.workEndHour.toInt() * 60) + settings.workEndMinute.toInt()
        return if (startMinutes <= endMinutes) {
            currentMinutes in startMinutes..endMinutes
        } else {
            // Overnight shift (e.g., 20:00 to 05:00)
            currentMinutes >= startMinutes || currentMinutes <= endMinutes
        }
    }

    private fun formatKm(value: Double): String = String.format("%.1f", value)
    private fun formatTwoDecimals(value: Double): String = String.format("%.1f", value)
}
