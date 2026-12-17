package com.example

import com.example.data.model.AutoAcceptSettings
import com.example.data.model.IncomingRideRequest
import com.example.data.model.PlatformPreference
import com.example.data.model.RidePlatform
import com.example.data.model.RideRuleEvaluator
import com.example.service.RideNotificationBus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class RideRuleEvaluatorTest {

    private fun middayMillis(): Long {
        return Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
        }.timeInMillis
    }

    @Test
    fun evaluates_profitable_ride_as_recommended() {
        val settings = AutoAcceptSettings(
            minimumFare = 50.0,
            maxPickupDistanceKm = 2.5,
            minEarningsPerKm = 14.0,
            preferredAreas = listOf("Indiranagar"),
            workStartHour = 6L,
            workEndHour = 23L,
            platformFilter = PlatformPreference.BOTH.name
        )
        val request = IncomingRideRequest(
            requestId = "r1",
            platform = RidePlatform.OLA,
            pickupLocation = "Indiranagar 100ft Road",
            destination = "MG Road",
            estimatedFare = 120.0,
            pickupDistanceKm = 1.0,
            tripDistanceKm = 5.0
        )

        val eval = RideRuleEvaluator.evaluate(request, settings, middayMillis())
        assertTrue(eval.recommended)
        assertEquals(24.0, eval.earningsPerKm, 0.01)
        assertTrue(eval.matchedPreferredArea)
    }

    @Test
    fun rejects_ride_exceeding_pickup_distance() {
        val settings = AutoAcceptSettings(
            minimumFare = 50.0,
            maxPickupDistanceKm = 2.0,
            minEarningsPerKm = 12.0,
            workStartHour = 0L,
            workEndHour = 23L
        )
        val request = IncomingRideRequest(
            requestId = "r2",
            platform = RidePlatform.UBER,
            pickupLocation = "Koramangala",
            destination = "HSR Layout",
            estimatedFare = 150.0,
            pickupDistanceKm = 3.5,
            tripDistanceKm = 6.0
        )

        val eval = RideRuleEvaluator.evaluate(request, settings, middayMillis())
        assertFalse(eval.recommended)
    }

    @Test
    fun parses_ride_notification_correctly() {
        val parsed = RideNotificationBus.parseRideNotification(
            packageName = "com.olacabs.driver",
            title = "New Ola Auto Ride • ₹145",
            body = "Pickup: Indiranagar Metro (1.4 km)\nDrop: Silk Board • 6.2 km"
        )
        assertNotNull(parsed)
        assertEquals(RidePlatform.OLA, parsed?.platform)
        assertEquals(145.0, parsed?.estimatedFare ?: 0.0, 0.01)
        assertEquals(1.4, parsed?.pickupDistanceKm ?: 0.0, 0.01)
        assertEquals(6.2, parsed?.tripDistanceKm ?: 0.0, 0.01)
    }
}
