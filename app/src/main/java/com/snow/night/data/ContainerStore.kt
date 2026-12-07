package com.snow.night.data

import android.content.Context
import org.json.JSONObject
import java.io.File
import java.security.SecureRandom

class ContainerStore(context: Context) {
    private val root = File(context.filesDir, "containers").also { it.mkdirs() }
    private val lastId = File(root, ".last-id")

    fun dir(id: Int) = File(root, id.toString())
    private fun cfgOf(id: Int) = File(dir(id), "config.json")

    fun ids(): List<Int> = root.listFiles()?.mapNotNull { it.name.toIntOrNull() } ?: emptyList()

    fun list(): List<Container> = ids().sorted().mapNotNull { get(it) }.sortedBy { it.slot }

    fun get(id: Int): Container? = read(id)?.let { fill(it) }

    private fun read(id: Int): Container? = try {
        val j = JSONObject(cfgOf(id).readText())
        normalize(
            Container(
                id = id,
                name = j.optString("name"),
                country = j.optString("country"),
                lang = j.optString("lang"),
                timezone = j.optString("timezone"),
                geo = j.optString("geo"),
                homepage = j.optString("homepage"),
                slot = j.optInt("slot"),
                seed = j.optInt("seed"),
                canvas = j.optBoolean("canvas", true),
                audio = j.optBoolean("audio", true),
                rects = j.optBoolean("rects", true),
                hardware = j.optBoolean("hardware", true),
                worker = j.optBoolean("worker", true),
                blockSw = j.optBoolean("blockSw", true),
                webrtc = j.optString("webrtc"),
                dnt = j.optBoolean("dnt", false),
            )
        )
    } catch (e: Exception) {
        null
    }

    private fun fill(c: Container): Container {
        if (c.slot > 0 && c.seed != 0) return c
        val filled = normalize(
            c.copy(
                slot = if (c.slot > 0) c.slot else freeSlot(),
                seed = if (c.seed != 0) c.seed else newSeed(),
            )
        )
        save(filled)
        return filled
    }

    private fun freeSlot(): Int {
        val used = ids().mapNotNull { read(it)?.slot }.toSet()
        var slot = 1
        while (slot in used) slot++
        return slot
    }

    private fun newSeed(): Int = SecureRandom().nextInt().let { if (it == 0) 1 else it }

    fun create(template: Container, count: Int) {
        val used = lastId.takeIf { it.exists() }?.readText()?.trim()?.toIntOrNull() ?: 0
        var id = maxOf(ids().maxOrNull() ?: 0, used)
        repeat(count.coerceIn(1, 50)) {
            id++
            val prefix = template.name.trim().ifBlank { "Browser" }
            val slot = freeSlot()
            save(normalize(template.copy(id = id, slot = slot, seed = newSeed(), name = "$prefix $slot")))
        }
        lastId.writeText(id.toString())
    }

    fun update(c: Container) {
        val old = read(c.id) ?: return
        save(normalize(c.copy(slot = old.slot, seed = old.seed)))
    }

    fun delete(id: Int): Boolean = dir(id).deleteRecursively()

    private fun save(c: Container) {
        dir(c.id).mkdirs()
        val j = JSONObject()
            .put("name", c.name)
            .put("country", c.country)
            .put("lang", c.lang)
            .put("timezone", c.timezone)
            .put("geo", c.geo)
            .put("homepage", c.homepage)
            .put("slot", c.slot)
            .put("seed", c.seed)
            .put("canvas", c.canvas)
            .put("audio", c.audio)
            .put("rects", c.rects)
            .put("hardware", c.hardware)
            .put("worker", c.worker)
            .put("blockSw", c.blockSw)
            .put("webrtc", c.webrtc)
            .put("dnt", c.dnt)
        cfgOf(c.id).writeText(j.toString(2))
    }

    private fun normalize(c: Container) = Container(
        id = c.id,
        name = c.name.trim().ifBlank { "Browser" },
        country = c.country.ifBlank { "US" },
        lang = c.lang.ifBlank { "en-US" },
        timezone = c.timezone.ifBlank { "America/New_York" },
        geo = if (c.geo == "ask") "ask" else "deny",
        homepage = c.homepage.trim(),
        slot = c.slot,
        seed = c.seed,
        canvas = c.canvas,
        audio = c.audio,
        rects = c.rects,
        hardware = c.hardware,
        worker = c.worker,
        blockSw = c.blockSw,
        webrtc = if (c.webrtc == "allow" || c.webrtc == "filter") c.webrtc else "block",
        dnt = c.dnt,
    )
}
