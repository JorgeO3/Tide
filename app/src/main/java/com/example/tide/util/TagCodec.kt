package com.example.tide.util

import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

object TagCodec {
    private val json = Json { ignoreUnknownKeys = true }

    fun serialize(tags: List<String>): String? {
        val normalized = normalize(tags)
        if (normalized.isEmpty()) return null
        return runCatching {
            json.encodeToString(ListSerializer(String.serializer()), normalized)
        }.getOrElse {
            normalized.joinToString(",")
        }
    }

    fun deserialize(raw: String?): List<String> {
        val value = raw?.trim().orEmpty()
        if (value.isEmpty()) return emptyList()

        val parsed = runCatching {
            json.decodeFromString(ListSerializer(String.serializer()), value)
        }.getOrElse {
            value.split(",", ";", "\n")
        }
        return normalize(parsed)
    }

    fun fromInput(raw: String): List<String> {
        return normalize(raw.split(",", ";", "\n"))
    }

    private fun normalize(values: List<String>): List<String> {
        val deduplicated = linkedMapOf<String, String>()
        values.forEach { entry ->
            val cleaned = entry.trim().removePrefix("#")
            if (cleaned.isBlank()) return@forEach
            val key = cleaned.lowercase()
            if (!deduplicated.containsKey(key)) {
                deduplicated[key] = cleaned
            }
        }
        return deduplicated.values.toList()
    }
}
