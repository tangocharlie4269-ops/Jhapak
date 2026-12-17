package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.AutoAcceptSettings
import com.example.data.model.DriverProfile
import com.example.data.model.PlatformPreference
import com.example.data.model.RideRecord
import com.example.data.model.VehicleType
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class DriverRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun observeProfile(userId: String): Flow<DriverProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            DriverProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    fun observeSettings(userId: String): Flow<AutoAcceptSettings?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "users/$uid/settings/preferences"
        emitAll(
            db.collection("users").document(uid)
                .collection("settings").document("preferences")
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            AutoAcceptSettings::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    fun observeRides(userId: String): Flow<List<RideRecord>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "users/$uid/rides"
        emitAll(
            db.collection("users").document(uid)
                .collection("rides")
                .orderBy("rideTimestampMs", Query.Direction.DESCENDING)
                .limit(200)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        RideRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun ensureDriverInitialized(defaultName: String): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Not signed in"))
        val profileRef = db.collection("users").document(uid)
        val settingsRef = profileRef.collection("settings").document("preferences")
        return try {
            val profileSnap = profileRef.get().await()
            if (!profileSnap.exists()) {
                val safeName = defaultName.trim().ifBlank { "Auto Driver" }.take(80)
                val profilePayload = mapOf(
                    "userId" to uid,
                    "driverName" to safeName,
                    "mobileNumber" to "",
                    "vehicleRegNumber" to "",
                    "vehicleType" to VehicleType.AUTO_RICKSHAW.name,
                    "platformPreference" to PlatformPreference.BOTH.name,
                    "assistantActive" to false,
                    "onlineStatus" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                profileRef.set(profilePayload).await()
            }

            val settingsSnap = settingsRef.get().await()
            if (!settingsSnap.exists()) {
                val settingsPayload = mapOf(
                    "userId" to uid,
                    "autoAcceptEnabled" to false,
                    "minimumFare" to 50.0,
                    "maxPickupDistanceKm" to 2.5,
                    "minEarningsPerKm" to 14.0,
                    "preferredAreas" to emptyList<String>(),
                    "workStartHour" to 6L,
                    "workStartMinute" to 0L,
                    "workEndHour" to 22L,
                    "workEndMinute" to 0L,
                    "platformFilter" to PlatformPreference.BOTH.name,
                    "minTripDistanceKm" to 1.5,
                    "avoidShortTrips" to false,
                    "voiceAlertsEnabled" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                settingsRef.set(settingsPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid")
            Result.failure(e)
        }
    }

    suspend fun updateAssistantAndOnlineStatus(
        assistantActive: Boolean,
        onlineStatus: Boolean
    ): Result<Unit> {
        var path = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            path = docRef.path
            docRef.update(
                mapOf(
                    "assistantActive" to assistantActive,
                    "onlineStatus" to onlineStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveProfile(
        driverName: String,
        mobileNumber: String,
        vehicleRegNumber: String,
        vehicleType: VehicleType,
        platformPreference: PlatformPreference
    ): Result<Unit> {
        var path = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            val cleanName = driverName.trim()
            require(cleanName.isNotEmpty() && cleanName.length <= 80) {
                "Driver name must be between 1 and 80 characters"
            }
            val cleanMobile = mobileNumber.trim()
            require(cleanMobile.length <= 20) {
                "Mobile number must be 20 characters or fewer"
            }
            val cleanReg = vehicleRegNumber.trim().uppercase()
            require(cleanReg.length <= 24) {
                "Vehicle registration must be 24 characters or fewer"
            }
            val docRef = db.collection("users").document(uid)
            path = docRef.path
            docRef.update(
                mapOf(
                    "driverName" to cleanName,
                    "mobileNumber" to cleanMobile,
                    "vehicleRegNumber" to cleanReg,
                    "vehicleType" to vehicleType.name,
                    "platformPreference" to platformPreference.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveSettings(settings: AutoAcceptSettings): Result<Unit> {
        var path = "users/unauthenticated/settings/preferences"
        return try {
            val uid = requireUserId()
            val clampedMinFare = settings.minimumFare.coerceIn(0.0, 50000.0)
            val clampedMaxPickup = settings.maxPickupDistanceKm.coerceIn(0.1, 100.0)
            val clampedMinEpk = settings.minEarningsPerKm.coerceIn(0.0, 500.0)
            val clampedMinTrip = settings.minTripDistanceKm.coerceIn(0.0, 200.0)
            val cleanAreas = settings.preferredAreas
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
                .take(15)

            val docRef = db.collection("users").document(uid)
                .collection("settings").document("preferences")
            path = docRef.path
            docRef.update(
                mapOf(
                    "autoAcceptEnabled" to settings.autoAcceptEnabled,
                    "minimumFare" to clampedMinFare,
                    "maxPickupDistanceKm" to clampedMaxPickup,
                    "minEarningsPerKm" to clampedMinEpk,
                    "preferredAreas" to cleanAreas,
                    "workStartHour" to settings.workStartHour.coerceIn(0L, 23L),
                    "workStartMinute" to settings.workStartMinute.coerceIn(0L, 59L),
                    "workEndHour" to settings.workEndHour.coerceIn(0L, 23L),
                    "workEndMinute" to settings.workEndMinute.coerceIn(0L, 59L),
                    "platformFilter" to settings.platformFilterEnum().name,
                    "minTripDistanceKm" to clampedMinTrip,
                    "avoidShortTrips" to settings.avoidShortTrips,
                    "voiceAlertsEnabled" to settings.voiceAlertsEnabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun recordRideDecision(record: RideRecord): Result<Unit> {
        var path = "users/unauthenticated/rides"
        return try {
            val uid = requireUserId()
            val cleanPickup = record.pickupLocation.trim().ifEmpty { "Unknown Pickup" }.take(160)
            val cleanDest = record.destination.trim().ifEmpty { "Unknown Destination" }.take(160)
            val safeFare = record.estimatedFare.coerceIn(0.0, 100000.0)
            val safePickupDist = record.pickupDistanceKm.coerceIn(0.0, 200.0)
            val safeTripDist = record.tripDistanceKm.coerceIn(0.1, 500.0)
            val safeEpk = record.earningsPerKm.coerceIn(0.0, 10000.0)
            val safeReason = record.recommendationReason.trim().take(240)
            val safeTs = if (record.rideTimestampMs > 0L) record.rideTimestampMs else System.currentTimeMillis()

            val docRef = db.collection("users").document(uid)
                .collection("rides").document()
            path = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "platform" to record.platformEnum().name,
                "pickupLocation" to cleanPickup,
                "destination" to cleanDest,
                "estimatedFare" to safeFare,
                "pickupDistanceKm" to safePickupDist,
                "tripDistanceKm" to safeTripDist,
                "earningsPerKm" to safeEpk,
                "recommended" to record.recommended,
                "recommendationReason" to safeReason,
                "decision" to record.decisionEnum().name,
                "decisionSource" to record.decisionSourceEnum().name,
                "rideTimestampMs" to safeTs,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    private fun logStreamErrorIfActive(
        error: Throwable,
        operationType: OperationType,
        path: String,
        uid: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }
}
