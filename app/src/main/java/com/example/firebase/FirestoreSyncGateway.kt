package com.example.firebase

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

data class RemoteSyncRecord(
    val docId: String,
    val farmerId: String,
    val recordType: String,
    val entityStatus: String?,
    val animalId: String?,
    val userRecordedAtMs: Long,
    val serverNormalizedAtMs: Long,
    val deviceLastModified: String,
    val deletedFlag: Boolean,
    val schemaVersion: String,
    val fields: Map<String, Any>,
    val updatedAtMs: Long
)

class FirestoreSyncGateway(
    private val db: FirebaseFirestore
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        val uid = Firebase.auth.currentUser?.uid
        check(!uid.isNullOrBlank()) { "User must be signed in with Google before accessing Firestore." }
        return uid
    }

    fun currentSignedInUid(): String? = try {
        Firebase.auth.currentUser?.uid?.takeIf { it.isNotBlank() }
    } catch (_: Exception) {
        null
    }

    suspend fun upsertFarmerProfile(
        ownerName: String,
        farmName: String,
        coopName: String?,
        district: String?,
        taluka: String?,
        preferredLanguage: String,
        customGroups: List<String>
    ): Result<Unit> {
        var path = "farmers/unauthenticated"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("farmers").document(uid)
            path = docRef.path
            val existing = docRef.get().await()
            val payload = mutableMapOf<String, Any>(
                "farmerId" to uid,
                "ownerName" to ownerName.trim().ifEmpty { "Farmer" }.take(120),
                "farmName" to farmName.trim().ifEmpty { "My Dairy Farm" }.take(120),
                "preferredLanguage" to (preferredLanguage.takeIf { it in setOf("en", "gu", "hi") } ?: "en"),
                "customGroups" to customGroups.take(30),
                "schemaVersion" to SCHEMA_VERSION,
                "mockData" to false,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            coopName?.takeIf { it.isNotBlank() }?.let { payload["coopName"] = it.take(120) }
            district?.takeIf { it.isNotBlank() }?.let { payload["district"] = it.take(80) }
            taluka?.takeIf { it.isNotBlank() }?.let { payload["taluka"] = it.take(80) }

            if (!existing.exists()) {
                payload["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(payload).await()
            } else {
                payload.remove("farmerId")
                payload.remove("mockData")
                docRef.update(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun commitRecordBatch(
        collectionName: String,
        records: List<RemoteSyncRecord>
    ): Result<Long> {
        if (records.isEmpty()) return Result.success(System.currentTimeMillis())
        var path = "farmers/unauthenticated/$collectionName"
        return try {
            val uid = requireUserId()
            val colRef = db.collection("farmers").document(uid).collection(collectionName)
            path = colRef.path
            records.chunked(500).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { record ->
                    require(record.farmerId == uid) { "Refusing cross-farmer batch write." }
                    val docRef = colRef.document(record.docId)
                    val payload = linkedMapOf<String, Any?>(
                        "farmerId" to uid,
                        "recordType" to collectionName,
                        "entityStatus" to record.entityStatus?.take(40),
                        "animalId" to record.animalId?.take(64),
                        "userRecordedAtMs" to record.userRecordedAtMs,
                        "serverNormalizedAtMs" to record.serverNormalizedAtMs,
                        "deviceLastModified" to record.deviceLastModified.ifBlank { "android" }.take(80),
                        "deletedFlag" to record.deletedFlag,
                        "mockData" to false,
                        "schemaVersion" to SCHEMA_VERSION,
                        "fields" to record.fields.entries.take(64).associate { it.key to it.value },
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    ).filterValues { it != null }
                    batch.set(docRef, payload, SetOptions.merge())
                }
                batch.commit().await()
            }
            // Fetch calibrated server timestamp sample from farmer profile marker
            val serverSampleMs = measureServerTimeOffsetSample(uid)
            Result.success(serverSampleMs)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun fetchCollectionDeltas(
        collectionName: String,
        sinceServerNormalizedMs: Long
    ): Result<List<RemoteSyncRecord>> {
        var path = "farmers/unauthenticated/$collectionName"
        return try {
            val uid = requireUserId()
            val colRef = db.collection("farmers").document(uid).collection(collectionName)
            path = colRef.path
            val snap = if (sinceServerNormalizedMs > 0L) {
                colRef.whereGreaterThan("serverNormalizedAtMs", sinceServerNormalizedMs).get().await()
            } else {
                colRef.get().await()
            }
            val list = snap.documents.mapNotNull { doc -> doc.toRemoteSyncRecord(collectionName) }
            Result.success(list)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun deleteRecord(collectionName: String, docId: String): Result<Unit> {
        var path = "farmers/unauthenticated/$collectionName/$docId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("farmers").document(uid).collection(collectionName).document(docId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private suspend fun measureServerTimeOffsetSample(uid: String): Long {
        return try {
            val doc = db.collection("farmers").document(uid).get().await()
            val ts = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            ts?.toDate()?.time ?: System.currentTimeMillis()
        } catch (_: Exception) {
            System.currentTimeMillis()
        }
    }

    private fun DocumentSnapshot.toRemoteSyncRecord(expectedCollection: String): RemoteSyncRecord? {
        val raw = data ?: return null
        val fieldsMap = (raw["fields"] as? Map<*, *>)
            ?.entries
            ?.mapNotNull { (k, v) -> if (k is String && v != null) k to v else null }
            ?.toMap()
            ?: emptyMap()
        return RemoteSyncRecord(
            docId = id,
            farmerId = raw["farmerId"] as? String ?: return null,
            recordType = raw["recordType"] as? String ?: expectedCollection,
            entityStatus = raw["entityStatus"] as? String,
            animalId = raw["animalId"] as? String,
            userRecordedAtMs = (raw["userRecordedAtMs"] as? Number)?.toLong() ?: 0L,
            serverNormalizedAtMs = (raw["serverNormalizedAtMs"] as? Number)?.toLong() ?: 0L,
            deviceLastModified = raw["deviceLastModified"] as? String ?: "remote",
            deletedFlag = raw["deletedFlag"] as? Boolean ?: false,
            schemaVersion = raw["schemaVersion"] as? String ?: SCHEMA_VERSION,
            fields = fieldsMap,
            updatedAtMs = getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time
                ?: System.currentTimeMillis()
        )
    }

    companion object {
        const val SCHEMA_VERSION = "4.3.0"
    }
}
