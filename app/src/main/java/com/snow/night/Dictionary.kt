package com.snow.night

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.os.Handler
import android.os.Looper
import java.io.File
import java.io.IOException
import java.util.concurrent.Executors

object Dictionary {
    data class Hit(val word: String, val phonetic: String, val meaning: String, val note: String = "")

    private const val VERSION = 1
    private const val MAX_TOKENS = 6
    private const val MAX_HITS = 3
    private val TOKEN = Regex("[\\p{L}\\p{N}]+(?:['.\\-][\\p{L}\\p{N}]+)*")
    private val KIND_LABELS = listOf(
        'p' to "past tense",
        'd' to "past participle",
        'i' to "present participle",
        '3' to "third person singular",
        'r' to "comparative",
        't' to "superlative",
        's' to "plural",
    )

    private val pool = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private var db: SQLiteDatabase? = null

    fun lookup(context: Context, text: String, done: (List<Hit>?) -> Unit) {
        val app = context.applicationContext
        pool.execute {
            val hits = try {
                search(open(app), text)
            } catch (e: Exception) {
                null
            }
            main.post { done(hits) }
        }
    }

    fun render(hits: List<Hit>): String = hits.joinToString("\n\n") { hit ->
        val head = if (hit.phonetic.isEmpty()) hit.word else "${hit.word}  [${hit.phonetic}]"
        val note = if (hit.note.isEmpty()) "" else "\n(${hit.note})"
        head + note + "\n" + hit.meaning
    }

    @Synchronized
    private fun open(app: Context): SQLiteDatabase {
        db?.let { if (it.isOpen) return it }
        val file = File(app.filesDir, "dict.db")
        val marker = File(app.filesDir, "dict.ver")
        val current = if (marker.exists()) marker.readText().trim() else ""
        if (!file.exists() || current != VERSION.toString()) {
            val temp = File(app.filesDir, "dict.tmp")
            app.assets.open("dict.db").use { input -> temp.outputStream().use { input.copyTo(it) } }
            file.delete()
            if (!temp.renameTo(file)) throw IOException("rename")
            marker.writeText(VERSION.toString())
        }
        return SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY).also { db = it }
    }

    private fun search(db: SQLiteDatabase, input: String): List<Hit> {
        val tokens = TOKEN.findAll(input.replace('\u2019', '\'').lowercase()).map { it.value }.toList()
        if (tokens.isEmpty() || tokens.size > MAX_TOKENS) return emptyList()
        if (tokens.size == 1) return single(db, tokens[0])
        phrase(db, tokens)?.let { return listOf(it) }
        return tokens.take(MAX_HITS).mapNotNull { single(db, it).firstOrNull() }
    }

    private fun phrase(db: SQLiteDatabase, tokens: List<String>): Hit? {
        for (size in tokens.size downTo 2) {
            for (start in 0..tokens.size - size) {
                val part = tokens.subList(start, start + size)
                val keys = listOf(part.joinToString(" "), part.joinToString(" ") { base(db, it) }).distinct()
                for (key in keys) {
                    val hit = entry(db, key)
                    if (hit != null) return hit
                }
            }
        }
        return null
    }

    private fun single(db: SQLiteDatabase, word: String): List<Hit> {
        val hits = mutableListOf<Hit>()
        entry(db, word)?.let { hits.add(it) }
        for ((lemma, kinds) in forms(db, word)) {
            if (hits.size >= MAX_HITS) break
            if (hits.any { it.word == lemma }) continue
            entry(db, lemma)?.let { hits.add(it.copy(note = note(kinds, lemma))) }
        }
        if (hits.isEmpty()) {
            val found = stems(word).firstNotNullOfOrNull { stem -> entry(db, stem)?.copy(note = "form of $stem") }
            if (found != null) hits.add(found)
        }
        return hits
    }

    private fun base(db: SQLiteDatabase, word: String): String = forms(db, word).firstOrNull()?.first ?: word

    private fun entry(db: SQLiteDatabase, key: String): Hit? =
        db.rawQuery("SELECT p, t FROM d WHERE w = ?", arrayOf(key)).use { cursor ->
            if (cursor.moveToFirst()) Hit(key, cursor.getString(0).orEmpty(), cursor.getString(1).orEmpty()) else null
        }

    private fun forms(db: SQLiteDatabase, word: String): List<Pair<String, String>> =
        db.rawQuery("SELECT l, k FROM f WHERE w = ? ORDER BY o", arrayOf(word)).use { cursor ->
            val out = ArrayList<Pair<String, String>>()
            while (cursor.moveToNext()) out.add(cursor.getString(0) to cursor.getString(1))
            out
        }

    private fun note(kinds: String, lemma: String): String {
        val labels = KIND_LABELS.filter { it.first in kinds }.map { it.second }
        return if (labels.isEmpty()) "form of $lemma" else labels.joinToString(" / ") + " of " + lemma
    }

    private fun stems(word: String): List<String> {
        val out = LinkedHashSet<String>()
        fun add(value: String) {
            if (value.length > 1 && value != word) out.add(value)
        }
        if (word.endsWith("'s")) add(word.dropLast(2))
        if (word.endsWith("ies")) add(word.dropLast(3) + "y")
        if (word.endsWith("es")) add(word.dropLast(2))
        if (word.endsWith("s")) add(word.dropLast(1))
        if (word.endsWith("ied")) add(word.dropLast(3) + "y")
        if (word.endsWith("ed")) {
            add(word.dropLast(2))
            add(word.dropLast(1))
        }
        if (word.endsWith("ing")) {
            add(word.dropLast(3))
            add(word.dropLast(3) + "e")
        }
        if (word.endsWith("ly")) add(word.dropLast(2))
        if (word.endsWith("ier") || word.endsWith("iest")) add(word.substringBeforeLast('i') + "y")
        if (word.endsWith("er")) {
            add(word.dropLast(2))
            add(word.dropLast(1))
        }
        if (word.endsWith("est")) {
            add(word.dropLast(3))
            add(word.dropLast(2))
        }
        val undoubled = out.filter { it.length > 2 && it[it.length - 1] == it[it.length - 2] }.map { it.dropLast(1) }
        undoubled.forEach { add(it) }
        return out.toList()
    }
}
