package com.example.infodorik

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

fun JsonObject.str(key: String): String =
    this[key]?.jsonPrimitive?.contentOrNull ?: ""

fun JsonObject.bool(key: String): Boolean =
    this[key]?.jsonPrimitive?.booleanOrNull ?: false

fun JsonObject.long(key: String): Long =
    this[key]?.jsonPrimitive?.longOrNull ?: 0L

private val sensitiveWords = setOf("password", "secret", "pin", "puk", "token")

private fun String.isSensitiveKey(): Boolean =
    split("_").any { it.lowercase() in sensitiveWords }

/** Converts every entry to a human-readable string for display. Masks sensitive fields. */
fun JsonObject.displayEntries(): List<Pair<String, String>> =
    entries.map { (key, value) ->
        val display = if (key.isSensitiveKey()) {
            "••••••••"
        } else when (value) {
            is JsonNull -> "—"
            is JsonPrimitive -> value.contentOrNull ?: "—"
            is JsonArray -> value.joinToString(", ") { el ->
                if (el is JsonPrimitive) el.contentOrNull ?: el.toString() else el.toString()
            }.ifEmpty { "—" }
            is JsonObject -> value.toString()
        }
        key to display
    }
