package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AutoAcceptSettings
import com.example.data.model.DecisionSource
import com.example.data.model.DriverProfile
import com.example.data.model.IncomingRideRequest
import com.example.data.model.PlatformPreference
import com.example.data.model.RideDecision
import com.example.data.model.RideEvaluation
import com.example.data.model.RidePlatform
import com.example.data.model.RideRecord
import com.example.data.model.RideRuleEvaluator
import com.example.data.model.VehicleType
import com.example.data.repository.DriverRepository
import com.example.service.RideNotificationBus
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.UUID

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class DashboardMetrics(
    val dailyTrips: Int = 0,
    val dailyEarnings: Double = 0.0,
    val totalAccepted: Int = 0,
    val totalRejected: Int = 0
)

enum class ReportPeriod(val label: String) {
    DAILY("Daily"),
    WEEKLY("Weekly"),
    MONTHLY("Monthly")
}

data class ChartBucket(
    val label: String,
    val earnings: Double,
    val tripCount: Int
)

class JhapakViewModel(
    private val repository: DriverRepository,
    private val currentUserId: String,
    defaultDisplayName: String
) : ViewModel() {

    val profileState: StateFlow<UiState<DriverProfile>> =
        repository.observeProfile(currentUserId)
            .map<DriverProfile?, UiState<DriverProfile>> { profile ->
                val resolved = profile ?: DriverProfile(userId = currentUserId)
                RideNotificationBus.setMonitoringEnabled(resolved.assistantActive)
                UiState.Success(resolved)
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing profile", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load driver profile"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val settingsState: StateFlow<UiState<AutoAcceptSettings>> =
        repository.observeSettings(currentUserId)
            .map<AutoAcceptSettings?, UiState<AutoAcceptSettings>> { settings ->
                UiState.Success(settings ?: AutoAcceptSettings(userId = currentUserId))
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing settings", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load auto-accept rules"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val ridesState: StateFlow<UiState<List<RideRecord>>> =
        repository.observeRides(currentUserId)
            .map<List<RideRecord>, UiState<List<RideRecord>>> { rides ->
                UiState.Success(rides)
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing rides", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load trip history"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val currentRideRequest: StateFlow<IncomingRideRequest?> = RideNotificationBus.currentRideRequest

    val currentEvaluation: StateFlow<RideEvaluation?> =
        combine(currentRideRequest, settingsState) { request, settingsUi ->
            val settings = (settingsUi as? UiState.Success)?.data
                ?: AutoAcceptSettings(userId = currentUserId)
            request?.let { RideRuleEvaluator.evaluate(it, settings) }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = null
        )

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    init {
        viewModelScope.launch {
            val result = repository.ensureDriverInitialized(defaultDisplayName)
            result.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Unable to initialize driver workspace"
            }
        }
    }

    fun clearActionMessage() {
        _actionMessage.value = null
    }

    fun toggleAssistant() {
        val currentProfile = (profileState.value as? UiState.Success)?.data ?: return
        val nextAssistant = !currentProfile.assistantActive
        val nextOnline = if (nextAssistant) true else currentProfile.onlineStatus
        RideNotificationBus.setMonitoringEnabled(nextAssistant)
        viewModelScope.launch {
            repository.updateAssistantAndOnlineStatus(
                assistantActive = nextAssistant,
                onlineStatus = nextOnline
            ).onFailure { err ->
                RideNotificationBus.setMonitoringEnabled(currentProfile.assistantActive)
                _actionMessage.value = err.localizedMessage ?: "Failed to update assistant status"
            }
        }
    }

    fun toggleOnlineStatus() {
        val currentProfile = (profileState.value as? UiState.Success)?.data ?: return
        val nextOnline = !currentProfile.onlineStatus
        val nextAssistant = if (!nextOnline) false else currentProfile.assistantActive
        RideNotificationBus.setMonitoringEnabled(nextAssistant)
        viewModelScope.launch {
            repository.updateAssistantAndOnlineStatus(
                assistantActive = nextAssistant,
                onlineStatus = nextOnline
            ).onFailure { err ->
                RideNotificationBus.setMonitoringEnabled(currentProfile.assistantActive)
                _actionMessage.value = err.localizedMessage ?: "Failed to update online status"
            }
        }
    }

    fun submitRideOfferForEvaluation(
        platform: RidePlatform,
        pickupLocation: String,
        destination: String,
        estimatedFare: Double?,
        pickupDistanceKm: Double,
        tripDistanceKm: Double
    ) {
        val request = IncomingRideRequest(
            requestId = UUID.randomUUID().toString(),
            platform = platform,
            pickupLocation = pickupLocation.trim().ifBlank { "Pickup Point" },
            destination = destination.trim().ifBlank { "Destination" },
            estimatedFare = estimatedFare,
            pickupDistanceKm = pickupDistanceKm.coerceIn(0.0, 200.0),
            tripDistanceKm = tripDistanceKm.coerceIn(0.1, 500.0),
            fromSystemNotification = false
        )
        RideNotificationBus.publishRideRequest(request)
    }

    fun acceptCurrentRide(onLaunchPartnerApp: (RidePlatform) -> Unit = {}) {
        val request = currentRideRequest.value ?: return
        val eval = currentEvaluation.value
        val record = RideRecord(
            userId = currentUserId,
            platform = request.platform.name,
            pickupLocation = request.pickupLocation,
            destination = request.destination,
            estimatedFare = request.estimatedFare ?: 0.0,
            pickupDistanceKm = request.pickupDistanceKm,
            tripDistanceKm = request.tripDistanceKm,
            earningsPerKm = eval?.earningsPerKm ?: request.tripEarningsPerKm,
            recommended = eval?.recommended ?: true,
            recommendationReason = eval?.reason ?: "Manually accepted",
            decision = RideDecision.ACCEPTED.name,
            decisionSource = if (request.fromSystemNotification) {
                DecisionSource.NOTIFICATION_ASSIST.name
            } else {
                DecisionSource.MANUAL.name
            },
            rideTimestampMs = request.receivedAtMs
        )
        viewModelScope.launch {
            _isSaving.value = true
            repository.recordRideDecision(record)
                .onSuccess {
                    RideNotificationBus.clearCurrentRideRequest()
                    _actionMessage.value = "Ride accepted & logged"
                    onLaunchPartnerApp(request.platform)
                }
                .onFailure { err ->
                    _actionMessage.value = err.localizedMessage ?: "Could not save ride decision"
                }
            _isSaving.value = false
        }
    }

    fun rejectCurrentRide() {
        val request = currentRideRequest.value ?: return
        val eval = currentEvaluation.value
        val record = RideRecord(
            userId = currentUserId,
            platform = request.platform.name,
            pickupLocation = request.pickupLocation,
            destination = request.destination,
            estimatedFare = request.estimatedFare ?: 0.0,
            pickupDistanceKm = request.pickupDistanceKm,
            tripDistanceKm = request.tripDistanceKm,
            earningsPerKm = eval?.earningsPerKm ?: request.tripEarningsPerKm,
            recommended = eval?.recommended ?: false,
            recommendationReason = eval?.reason ?: "Skipped by driver",
            decision = RideDecision.REJECTED.name,
            decisionSource = if (request.fromSystemNotification) {
                DecisionSource.NOTIFICATION_ASSIST.name
            } else {
                DecisionSource.MANUAL.name
            },
            rideTimestampMs = request.receivedAtMs
        )
        viewModelScope.launch {
            _isSaving.value = true
            repository.recordRideDecision(record)
                .onSuccess {
                    RideNotificationBus.clearCurrentRideRequest()
                    _actionMessage.value = "Ride skipped & recorded"
                }
                .onFailure { err ->
                    _actionMessage.value = err.localizedMessage ?: "Could not save skip decision"
                }
            _isSaving.value = false
        }
    }

    fun dismissCurrentRide() {
        RideNotificationBus.clearCurrentRideRequest()
    }

    fun saveSettings(updated: AutoAcceptSettings) {
        viewModelScope.launch {
            _isSaving.value = true
            repository.saveSettings(updated)
                .onSuccess {
                    _actionMessage.value = "Auto-accept rules saved"
                }
                .onFailure { err ->
                    _actionMessage.value = err.localizedMessage ?: "Failed to save settings"
                }
            _isSaving.value = false
        }
    }

    fun saveProfile(
        driverName: String,
        mobileNumber: String,
        vehicleRegNumber: String,
        vehicleType: VehicleType,
        platformPreference: PlatformPreference
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            repository.saveProfile(
                driverName = driverName,
                mobileNumber = mobileNumber,
                vehicleRegNumber = vehicleRegNumber,
                vehicleType = vehicleType,
                platformPreference = platformPreference
            ).onSuccess {
                _actionMessage.value = "Driver profile updated"
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Failed to save profile"
            }
            _isSaving.value = false
        }
    }

    fun computeDashboardMetrics(rides: List<RideRecord>): DashboardMetrics {
        val startOfToday = startOfTodayMs()
        val todayAccepted = rides.filter {
            it.rideTimestampMs >= startOfToday && it.decisionEnum() == RideDecision.ACCEPTED
        }
        val totalAccepted = rides.count { it.decisionEnum() == RideDecision.ACCEPTED }
        val totalRejected = rides.count { it.decisionEnum() == RideDecision.REJECTED }
        return DashboardMetrics(
            dailyTrips = todayAccepted.size,
            dailyEarnings = todayAccepted.sumOf { it.estimatedFare },
            totalAccepted = totalAccepted,
            totalRejected = totalRejected
        )
    }

    fun filterRidesForPeriod(rides: List<RideRecord>, period: ReportPeriod): List<RideRecord> {
        val now = System.currentTimeMillis()
        val cutoff = when (period) {
            ReportPeriod.DAILY -> startOfTodayMs()
            ReportPeriod.WEEKLY -> now - 7L * 24L * 60L * 60L * 1000L
            ReportPeriod.MONTHLY -> now - 30L * 24L * 60L * 60L * 1000L
        }
        return rides.filter { it.rideTimestampMs >= cutoff }
    }

    fun buildChartBuckets(rides: List<RideRecord>, period: ReportPeriod): List<ChartBucket> {
        val accepted = rides.filter { it.decisionEnum() == RideDecision.ACCEPTED }
        val cal = Calendar.getInstance()
        return when (period) {
            ReportPeriod.DAILY -> {
                val slots = listOf("Morning", "Afternoon", "Evening", "Night")
                val totals = DoubleArray(4)
                val counts = IntArray(4)
                accepted.forEach { ride ->
                    cal.timeInMillis = ride.rideTimestampMs
                    val hour = cal.get(Calendar.HOUR_OF_DAY)
                    val idx = when (hour) {
                        in 5..11 -> 0
                        in 12..16 -> 1
                        in 17..20 -> 2
                        else -> 3
                    }
                    totals[idx] += ride.estimatedFare
                    counts[idx]++
                }
                slots.indices.map { i -> ChartBucket(slots[i], totals[i], counts[i]) }
            }
            ReportPeriod.WEEKLY -> {
                val dayFormat = java.text.SimpleDateFormat("EEE", java.util.Locale.getDefault())
                val buckets = mutableListOf<ChartBucket>()
                for (daysAgo in 6 downTo 0) {
                    val dayStart = Calendar.getInstance().apply {
                        add(Calendar.DAY_OF_YEAR, -daysAgo)
                        set(Calendar.HOUR_OF_DAY, 0)
                        set(Calendar.MINUTE, 0)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                    }
                    val startMs = dayStart.timeInMillis
                    val endMs = startMs + 24L * 60L * 60L * 1000L
                    val dayRides = accepted.filter { it.rideTimestampMs in startMs until endMs }
                    buckets.add(
                        ChartBucket(
                            label = dayFormat.format(dayStart.time),
                            earnings = dayRides.sumOf { it.estimatedFare },
                            tripCount = dayRides.size
                        )
                    )
                }
                buckets
            }
            ReportPeriod.MONTHLY -> {
                val now = System.currentTimeMillis()
                val weekMs = 7L * 24L * 60L * 60L * 1000L
                (3 downTo 0).map { weeksAgo ->
                    val endMs = now - weeksAgo * weekMs
                    val startMs = endMs - weekMs
                    val weekRides = accepted.filter { it.rideTimestampMs in startMs until endMs }
                    ChartBucket(
                        label = "W${4 - weeksAgo}",
                        earnings = weekRides.sumOf { it.estimatedFare },
                        tripCount = weekRides.size
                    )
                }
            }
        }
    }

    private fun startOfTodayMs(): Long {
        return Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    private companion object {
        const val TAG = "JhapakVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
