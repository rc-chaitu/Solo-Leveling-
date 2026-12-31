package com.example.data

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

data class FirestoreErrorInfo(
    val error: String,
    val operationType: String,
    val path: String?,
)

fun handleFirestoreError(
    error: Throwable,
    operationType: OperationType,
    path: String?,
): String {
    val auth = runCatching { FirebaseAuth.getInstance() }.getOrNull()
    val user = auth?.currentUser
    val payload = JSONObject().apply {
        put("error", error.message ?: error::class.java.simpleName)
        put("operationType", operationType.value)
        put("path", path ?: JSONObject.NULL)
        put(
            "authInfo",
            JSONObject().apply {
                put("userId", user?.uid ?: JSONObject.NULL)
                put("email", user?.email ?: JSONObject.NULL)
                put("emailVerified", user?.isEmailVerified ?: false)
                put("isAnonymous", user?.isAnonymous ?: false)
                put("tenantId", user?.tenantId ?: JSONObject.NULL)
                put(
                    "providerInfo",
                    JSONArray().apply {
                        user?.providerData?.forEach { info ->
                            put(
                                JSONObject().apply {
                                    put("providerId", info.providerId)
                                    put("email", info.email ?: JSONObject.NULL)
                                    put("displayName", info.displayName ?: JSONObject.NULL)
                                }
                            )
                        }
                    },
                )
            },
        )
    }
    val json = payload.toString()
    Log.e("FirestoreError", json, error)
    return error.message ?: "Cloud sync error during ${operationType.value}"
}
