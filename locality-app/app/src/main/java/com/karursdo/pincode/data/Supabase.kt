package com.karursdo.pincode.data

import com.karursdo.pincode.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

class ApiException(val code: Int, message: String) : IOException(message)

/** Minimal PostgREST client for the shared Karur SDO Supabase project. */
object Supabase {
    private val base = BuildConfig.SUPABASE_URL.trimEnd('/') + "/rest/v1/"
    private val anon = BuildConfig.SUPABASE_ANON_KEY
    val configured get() = BuildConfig.SUPABASE_URL.isNotBlank() && anon.isNotBlank()

    private suspend fun call(method: String, path: String, body: String? = null, prefer: String? = null): String = withContext(Dispatchers.IO) {
        if (!configured) throw IOException("Cloud is not configured in this build")
        val c = (URL(base + path).openConnection() as HttpURLConnection).apply {
            requestMethod = method // Android's HttpURLConnection (OkHttp-backed) accepts PATCH
            connectTimeout = 15000; readTimeout = 30000
            setRequestProperty("apikey", anon)
            setRequestProperty("Authorization", "Bearer $anon")
            setRequestProperty("Accept", "application/json")
            if (prefer != null) setRequestProperty("Prefer", prefer)
            if (body != null) { doOutput = true; setRequestProperty("Content-Type", "application/json") }
        }
        try {
            if (body != null) c.outputStream.use { it.write(body.toByteArray()) }
            val code = c.responseCode
            val text = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() } ?: ""
            if (code !in 200..299) throw ApiException(code, "HTTP $code $text")
            text
        } finally { c.disconnect() }
    }

    suspend fun select(table: String, query: String): List<JsonObject> {
        val t = call("GET", "$table?$query")
        return (Json.parseToJsonElement(t.ifBlank { "[]" }) as? JsonArray)?.mapNotNull { it as? JsonObject } ?: emptyList()
    }

    /** PostgREST returns at most 1,000 rows per request — read in pages. */
    suspend fun selectAll(table: String, query: String): List<JsonObject> {
        val out = mutableListOf<JsonObject>()
        var off = 0
        while (true) {
            val rows = select(table, "$query&limit=1000&offset=$off")
            out += rows
            if (rows.size < 1000) return out
            off += 1000
        }
    }

    suspend fun upsert(table: String, rows: JsonElement) {
        call("POST", table, rows.toString(), "resolution=merge-duplicates,return=minimal")
    }

    suspend fun patch(table: String, filter: String, values: JsonElement) {
        call("PATCH", "$table?$filter", values.toString(), "return=minimal")
    }

    suspend fun delete(table: String, filter: String) {
        call("DELETE", "$table?$filter", null, "return=minimal")
    }

    fun friendly(e: Throwable): String {
        val m = e.message ?: e.toString()
        return when {
            Regex("new_name|entry_type|beat|kind_check|23514|PGRST204", RegexOption.IGNORE_CASE).containsMatchIn(m) && e is ApiException ->
                "The database needs migration_v29 — please inform the administrator."
            m.contains("app_locality") && Regex("404|does not exist|schema cache|PGRST205|42P01").containsMatchIn(m) ->
                "Corrections are not switched on yet — please inform the administrator."
            e is java.net.UnknownHostException || e is java.net.SocketTimeoutException || e is java.net.ConnectException ->
                "No internet connection. Please try again."
            else -> "Something went wrong: " + m.take(140)
        }
    }
}
