package com.h34then.auracracker.util

import com.squareup.moshi.FromJson
import com.squareup.moshi.JsonAdapter
import com.squareup.moshi.JsonReader
import com.squareup.moshi.JsonWriter
import com.squareup.moshi.Moshi
import com.squareup.moshi.ToJson
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

object JsonCodec {
    val moshi: Moshi = Moshi.Builder()
        .add(AnyMapAdapter())
        .add(KotlinJsonAdapterFactory())
        .build()

    inline fun <reified T> toJson(value: T): String =
        moshi.adapter(T::class.java).toJson(value)

    inline fun <reified T> fromJson(json: String): T? =
        runCatching { moshi.adapter(T::class.java).fromJson(json) }.getOrNull()

    fun mapToJson(map: Map<String, Any?>): String =
        moshi.adapter<Map<String, Any?>>(mapType).toJson(map)

    fun mapFromJson(json: String): Map<String, Any?> =
        moshi.adapter<Map<String, Any?>>(mapType).fromJson(json) ?: emptyMap()

    private val mapType = Types.newParameterizedType(
        Map::class.java,
        String::class.java,
        Any::class.java,
    )
}

/** Moshi adapter for arbitrary JSON object trees used in sync payloads. */
class AnyMapAdapter {
    @ToJson
    fun toJson(writer: JsonWriter, value: Any?) {
        when (value) {
            null -> writer.nullValue()
            is Boolean -> writer.value(value)
            is Number -> writer.value(value)
            is String -> writer.value(value)
            is Map<*, *> -> {
                writer.beginObject()
                value.forEach { (k, v) ->
                    writer.name(k.toString())
                    toJson(writer, v)
                }
                writer.endObject()
            }
            is List<*> -> {
                writer.beginArray()
                value.forEach { toJson(writer, it) }
                writer.endArray()
            }
            else -> writer.value(value.toString())
        }
    }

    @FromJson
    fun fromJson(reader: JsonReader): Any? = readValue(reader)

    private fun readValue(reader: JsonReader): Any? = when (reader.peek()) {
        JsonReader.Token.NULL -> reader.nextNull()
        JsonReader.Token.BOOLEAN -> reader.nextBoolean()
        JsonReader.Token.NUMBER -> reader.nextDouble()
        JsonReader.Token.STRING -> reader.nextString()
        JsonReader.Token.BEGIN_OBJECT -> {
            val map = linkedMapOf<String, Any?>()
            reader.beginObject()
            while (reader.hasNext()) {
                map[reader.nextName()] = readValue(reader)
            }
            reader.endObject()
            map
        }
        JsonReader.Token.BEGIN_ARRAY -> {
            val list = mutableListOf<Any?>()
            reader.beginArray()
            while (reader.hasNext()) {
                list.add(readValue(reader))
            }
            reader.endArray()
            list
        }
        else -> {
            reader.skipValue()
            null
        }
    }
}
