package com.example.tide.util

import com.example.tide.settings.CategoryColorToken
import java.util.Locale

object CategoryColorCodec {
    fun decode(raw: String?): Map<String, CategoryColorToken> {
        val value = raw?.trim().orEmpty()
        if (value.isBlank()) return emptyMap()
        return value.split(';').mapNotNull { pair ->
            val parts = pair.split('=')
            if (parts.size != 2) return@mapNotNull null
            val key = parts[0].trim().lowercase(Locale.ROOT)
            val token = runCatching { CategoryColorToken.valueOf(parts[1].trim().uppercase(Locale.ROOT)) }.getOrNull()
            if (key.isBlank() || token == null) null else key to token
        }.toMap()
    }

    fun encode(map: Map<String, CategoryColorToken>): String {
        if (map.isEmpty()) return ""
        return map.entries
            .sortedBy { it.key }
            .joinToString(";") { (category, token) -> "${category.trim().lowercase(Locale.ROOT)}=${token.name}" }
    }

    fun upsert(raw: String?, category: String, token: CategoryColorToken): String {
        val map = decode(raw).toMutableMap()
        val normalized = category.trim().lowercase(Locale.ROOT)
        if (normalized.isBlank()) return encode(map)
        map[normalized] = token
        return encode(map)
    }

    fun remove(raw: String?, category: String): String {
        val map = decode(raw).toMutableMap()
        map.remove(category.trim().lowercase(Locale.ROOT))
        return encode(map)
    }
}
