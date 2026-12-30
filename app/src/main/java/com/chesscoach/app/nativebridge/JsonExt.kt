package com.chesscoach.app.nativebridge

import org.json.JSONArray
import org.json.JSONObject

/** Typed outcome wrapper for bridge calls so controllers never inspect raw JSON error strings. */
sealed interface BridgeResult<out T> {
    data class Ok<T>(val value: T) : BridgeResult<T>
    data class Err(val message: String) : BridgeResult<Nothing>

    fun getOrNull(): T? = (this as? Ok)?.value
}

/** Typed outcome for asynchronous/cancellable engine, review, and ask calls. */
sealed interface BridgeOutcome<out T> {
    data class Ok<T>(val value: T) : BridgeOutcome<T>
    data object Cancelled : BridgeOutcome<Nothing>
    data object Skipped : BridgeOutcome<Nothing>
    data class Err(val message: String) : BridgeOutcome<Nothing>

    fun getOrNull(): T? = (this as? Ok)?.value
}

internal fun safeJsonObject(json: String): JSONObject? = try {
    JSONObject(json)
} catch (_: Exception) {
    null
}

internal fun jsonErrorMessage(json: String, fallback: String = "Operation failed"): String = try {
    JSONObject(json).optString("error", fallback).ifBlank { fallback }
} catch (_: Exception) {
    fallback
}

internal fun JSONArray?.toStringList(): List<String> {
    if (this == null) return emptyList()
    return List(length()) { optString(it) }
}

internal fun JSONArray?.toIntList(): List<Int> {
    if (this == null) return emptyList()
    return List(length()) { optInt(it) }
}

internal fun JSONArray?.toPvSteps(): List<PvStepDto> {
    if (this == null) return emptyList()
    return List(length()) { i ->
        getJSONObject(i).let {
            PvStepDto(
                plyOffset = it.optInt("plyOffset", i),
                moveLabel = it.optString("moveLabel"),
                uci = it.optString("uci"),
                san = it.optString("san"),
                note = it.optString("note"),
            )
        }
    }
}
