package com.aistudio.lifetrackhub.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write")
}

fun handleFirestoreError(
    error: Throwable,
    operationType: OperationType,
    path: String?
): Exception {
    val currentUser = runCatching { Firebase.auth.currentUser }.getOrNull()
    val payload: JsonObject = buildJsonObject {
        put("error", error.message ?: error.toString())
        put("operationType", operationType.value)
        put("path", path ?: "")
        put(
            "authInfo",
            buildJsonObject {
                put("userId", currentUser?.uid ?: "")
                put("email", currentUser?.email ?: "")
                put("emailVerified", currentUser?.isEmailVerified ?: false)
                put("isAnonymous", currentUser?.isAnonymous ?: false)
                put(
                    "providerInfo",
                    buildJsonArray {
                        currentUser?.providerData?.forEach { info ->
                            add(
                                buildJsonObject {
                                    put("providerId", info.providerId)
                                    put("email", info.email ?: "")
                                }
                            )
                        }
                    }
                )
            }
        )
    }
    val json = Json.encodeToString(payload)
    Log.e("FirestoreError", json, error)
    return if (error is Exception) error else Exception(json, error)
}
