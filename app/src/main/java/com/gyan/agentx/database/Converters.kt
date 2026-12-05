package com.gyan.agentx.database

import androidx.room.TypeConverter
import org.json.JSONArray

/** Room converters: sets/lists of strings are stored as JSON arrays. */
class Converters {

    @TypeConverter
    fun fromStringSet(value: Set<String>): String {
        val arr = JSONArray()
        value.forEach { arr.put(it) }
        return arr.toString()
    }

    @TypeConverter
    fun toStringSet(value: String): Set<String> =
        runCatching {
            val arr = JSONArray(value)
            LinkedHashSet<String>().apply {
                for (i in 0 until arr.length()) add(arr.getString(i))
            }
        }.getOrDefault(emptySet())

    @TypeConverter
    fun fromStringList(value: List<String>): String {
        val arr = JSONArray()
        value.forEach { arr.put(it) }
        return arr.toString()
    }

    @TypeConverter
    fun toStringList(value: String): List<String> =
        runCatching {
            val arr = JSONArray(value)
            List(arr.length()) { i -> arr.getString(i) }
        }.getOrDefault(emptyList())
}
