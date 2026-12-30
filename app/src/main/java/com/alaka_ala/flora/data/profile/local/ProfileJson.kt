package com.alaka_ala.flora.data.profile.local

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.JsonParseException
import com.google.gson.reflect.TypeToken

/** Небольшие JSON-конвертеры для колонок metadataJson/genresJson. */
object ProfileJson {
    val gson: Gson = GsonBuilder()
        .serializeNulls()
        .disableHtmlEscaping()
        .create()

    private val stringListType = object : TypeToken<List<String>>() {}.type
    private val stringMapType = object : TypeToken<Map<String, String>>() {}.type

    fun encodeGenres(genres: List<String>): String? {
        val cleaned = genres.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        return if (cleaned.isEmpty()) null else gson.toJson(cleaned)
    }

    fun decodeGenres(json: String?): List<String> {
        if (json.isNullOrBlank()) return emptyList()
        return try {
            gson.fromJson<List<String>>(json, stringListType).orEmpty()
        } catch (_: JsonParseException) {
            emptyList()
        } catch (_: RuntimeException) {
            emptyList()
        }
    }

    fun encodeMetadata(metadata: Map<String, String>): String =
        if (metadata.isEmpty()) "{}" else gson.toJson(metadata)

    fun decodeMetadata(json: String?): Map<String, String> {
        if (json.isNullOrBlank()) return emptyMap()
        return try {
            gson.fromJson<Map<String, String>>(json, stringMapType).orEmpty()
        } catch (_: JsonParseException) {
            emptyMap()
        } catch (_: RuntimeException) {
            emptyMap()
        }
    }
}
