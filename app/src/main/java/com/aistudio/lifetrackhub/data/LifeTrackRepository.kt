package com.aistudio.lifetrackhub.data

import com.aistudio.lifetrackhub.domain.SampleData
import com.aistudio.lifetrackhub.domain.UserAppData
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.longOrNull

class LifeTrackRepository(
    private val firestore: FirebaseFirestore,
    private val auth: FirebaseAuth
) {
    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        encodeDefaults = true
        explicitNulls = false
    }

    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw SecurityException("User must be signed in.")

    private fun userDocRef(uid: String) = firestore.collection("users").document(uid)

    fun observeUserData(uid: String): Flow<UserAppData?> {
        val path = "users/$uid"
        return userDocRef(uid).snapshots()
            .map { snapshot -> decodeSnapshot(snapshot) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError != null) {
                    handleFirestoreError(firestoreError, OperationType.GET, path)
                }
                throw error
            }
    }

    suspend fun getUserData(uid: String = requireUserId()): Result<UserAppData> {
        val path = "users/$uid"
        return try {
            val snap = userDocRef(uid).get().await()
            val decoded = decodeSnapshot(snap) ?: SampleData.emptyData()
            Result.success(decoded)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.GET, path))
        }
    }

    suspend fun saveUserData(data: UserAppData): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val path = "users/$uid"
        return try {
            val stamped = data.copy(
                lastUpdated = System.currentTimeMillis(),
                version = data.version.coerceAtLeast(1)
            )
            val map = encodeToFirestoreMap(stamped)
            userDocRef(uid).set(map).await()
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.WRITE, path))
        }
    }

    suspend fun deleteUserDocument(): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val path = "users/$uid"
        return try {
            // Delete known subcollections first, then root doc
            listOf("habits", "metrics", "syncState").forEach { sub ->
                val docs = userDocRef(uid).collection(sub).get().await()
                for (doc in docs.documents) {
                    doc.reference.delete().await()
                }
            }
            userDocRef(uid).delete().await()
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.DELETE, path))
        }
    }

    fun exportToJsonString(data: UserAppData): String = json.encodeToString(data)

    fun importFromJsonString(rawJson: String): Result<UserAppData> = runCatching {
        val parsed = json.decodeFromString<UserAppData>(rawJson)
        parsed.copy(lastUpdated = System.currentTimeMillis(), version = parsed.version.coerceAtLeast(1))
    }

    private fun decodeSnapshot(snapshot: DocumentSnapshot): UserAppData? {
        if (!snapshot.exists()) return null
        val raw = snapshot.data ?: return null
        return runCatching {
            val jsonElement = anyToJsonElement(raw)
            json.decodeFromJsonElement(UserAppData.serializer(), jsonElement)
        }.getOrNull()
    }

    private fun encodeToFirestoreMap(data: UserAppData): Map<String, Any> {
        val allowedKeys = setOf(
            "tasks", "transactions", "recurringTransactions", "budget", "exams",
            "habits", "notes", "dailyMetrics", "vtuProfile", "masterPlan",
            "lastUpdated", "version"
        )
        val obj = json.encodeToJsonElement(UserAppData.serializer(), data) as JsonObject
        val out = linkedMapOf<String, Any>()
        for ((k, v) in obj) {
            if (k in allowedKeys) {
                val converted = jsonElementToAny(v)
                if (converted != null) out[k] = converted
            }
        }
        if ("lastUpdated" !in out) out["lastUpdated"] = System.currentTimeMillis()
        return out
    }

    private fun jsonElementToAny(element: JsonElement): Any? = when (element) {
        is JsonNull -> null
        is JsonPrimitive -> when {
            element.isString -> element.content
            element.booleanOrNull != null -> element.booleanOrNull!!
            element.content.contains('.') || element.content.contains('e', ignoreCase = true) ->
                element.doubleOrNull ?: 0.0
            else -> element.longOrNull ?: element.doubleOrNull ?: 0L
        }
        is JsonArray -> element.mapNotNull { jsonElementToAny(it) }
        is JsonObject -> element.mapNotNull { (k, v) -> jsonElementToAny(v)?.let { k to it } }.toMap()
    }

    private fun anyToJsonElement(value: Any?): JsonElement = when (value) {
        null -> JsonNull
        is Boolean -> JsonPrimitive(value)
        is Number -> JsonPrimitive(value)
        is String -> JsonPrimitive(value)
        is Map<*, *> -> JsonObject(
            value.entries
                .filter { it.key is String }
                .associate { (k, v) -> (k as String) to anyToJsonElement(v) }
        )
        is List<*> -> JsonArray(value.map { anyToJsonElement(it) })
        else -> JsonPrimitive(value.toString())
    }
}
