package com.snow.night.data

import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class Entry(
    val title: String,
    val url: String,
    val time: Long,
    var uri: String = "",
    var state: Int = 0,
) {
    companion object {
        const val RUNNING = 1
        const val DONE = 2
        const val FAILED = 3
    }
}

class EntryFile private constructor(private val file: File, private val limit: Int) {
    val items: MutableList<Entry> = load()

    private fun load(): MutableList<Entry> = try {
        val array = JSONArray(file.readText())
        MutableList(array.length()) { i ->
            val j = array.getJSONObject(i)
            val state = j.optInt("state").let { if (it == Entry.RUNNING) Entry.FAILED else it }
            Entry(j.getString("title"), j.getString("url"), j.getLong("time"), j.optString("uri"), state)
        }
    } catch (e: Exception) {
        mutableListOf()
    }

    fun add(entry: Entry) {
        items.add(0, entry)
        while (items.size > limit) items.removeAt(items.size - 1)
        save()
    }

    fun remove(entry: Entry) {
        items.remove(entry)
        save()
    }

    fun clear() {
        items.clear()
        save()
    }

    fun save() {
        if (file.parentFile?.exists() != true) return
        val array = JSONArray()
        items.forEach {
            array.put(
                JSONObject()
                    .put("title", it.title)
                    .put("url", it.url)
                    .put("time", it.time)
                    .put("uri", it.uri)
                    .put("state", it.state)
            )
        }
        file.writeText(array.toString())
    }

    companion object {
        private val cache = HashMap<String, EntryFile>()

        @Synchronized
        fun of(file: File, limit: Int): EntryFile = cache.getOrPut(file.path) { EntryFile(file, limit) }
    }
}
