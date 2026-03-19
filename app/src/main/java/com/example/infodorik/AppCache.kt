package com.example.infodorik

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import kotlin.time.Duration

/**
 * Generic file-based JSON cache with timestamps.
 *
 * Each cache entry lives in `filesDir/ac_<key>.json` and contains the payload
 * alongside its creation timestamp. Multiple ViewModel instances pointing to the
 * same `context.filesDir` share the same backing files; keep keys namespaced to
 * avoid accidental collisions (e.g. "overview", "lines_screen", "calls").
 */
class AppCache(context: Context) {

    companion object {
        /** Shared Json instance — use this in ViewModels for encode/decode. */
        val json = Json { ignoreUnknownKeys = true }
    }

    @Serializable
    private data class Entry(val payload: String, val cachedAtMs: Long)

    private val dir = context.filesDir

    // ── Low-level string API ─────────────────────────────────────────────────

    suspend fun loadString(key: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            json.decodeFromString<Entry>(file(key).readText()).payload
        }.getOrNull()
    }

    suspend fun saveString(key: String, payload: String) = withContext(Dispatchers.IO) {
        writeAtomic(file(key), json.encodeToString(Entry(payload, System.currentTimeMillis())))
    }

    /** How old is this cache entry? Returns null if entry doesn't exist. */
    suspend fun ageMillis(key: String): Long? = withContext(Dispatchers.IO) {
        runCatching {
            System.currentTimeMillis() - json.decodeFromString<Entry>(file(key).readText()).cachedAtMs
        }.getOrNull()
    }

    /** True if entry exists AND its age is below [ttl]. */
    suspend fun isFresh(key: String, ttl: Duration = CacheConfig.TTL): Boolean =
        (ageMillis(key) ?: Long.MAX_VALUE) < ttl.inWholeMilliseconds

    suspend fun clearKey(key: String) = withContext(Dispatchers.IO) { file(key).delete() }

    // ── Typed convenience API ────────────────────────────────────────────────

    suspend fun <T> load(key: String, deserialize: (String) -> T): T? =
        loadString(key)?.let { runCatching { deserialize(it) }.getOrNull() }

    suspend fun <T> save(key: String, data: T, serialize: (T) -> String) =
        saveString(key, serialize(data))

    // ── Private ──────────────────────────────────────────────────────────────

    private fun file(key: String) = File(dir, "ac_$key.json")

    private fun writeAtomic(target: File, content: String) {
        val tmp = File(target.parent, "${target.name}.tmp")
        tmp.writeText(content)
        tmp.renameTo(target)
    }
}
