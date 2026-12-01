package com.mochyy.mochymusic.module.script

import com.mochyy.mochymusic.module.HttpRequest
import com.mochyy.mochymusic.module.HttpResponse
import com.mochyy.mochymusic.module.ModuleHost
import com.mochyy.mochymusic.module.ModuleStorage
import com.mochyy.mochymusic.module.bridge.BlockJson
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

// the sample in the docs, run the way the app runs it and read with the app's own parser
class SampleScriptTest {
    private val saved = mutableMapOf<String, String>()
    private val host = object : ModuleHost {
        override val storage = object : ModuleStorage {
            override fun get(key: String) = saved[key]
            override fun set(key: String, value: String?) { if (value == null) saved.remove(key) else saved[key] = value }
        }
        override fun http(request: HttpRequest) = HttpResponse(404, ByteArray(0))
        override fun log(message: String) = println(message)
        override val folder = File("build/tmp")
    }
    private val source = File("../../docs/modules/sample-script/main.js").readText()
    private val engine = ScriptEngine(source, { host }, { emptyMap() })

    private fun ask(vararg params: Pair<String, String>) = JsonObject(params.associate { it.first to JsonPrimitive(it.second) })

    @Test fun answersEveryResourceItLists() = runBlocking {
        assertEquals(setOf("home", "find", "page", "tracks", "radio", "library", "edit"), engine.defines)

        val home = BlockJson.home(engine.call("home", ask())!!, "web.sample-script")
        assertEquals(listOf("Script picks", "Script mixes"), home.shelves.map { it.title })

        val found = BlockJson.home(engine.call("find", ask("q" to "queen"))!!, "web.sample-script")
        assertEquals(listOf("Bohemian Rhapsody", "Dancing Queen"), found.shelves.single().items.map { it.title })
        // the search is kept, so Home shows it again
        val again = BlockJson.home(engine.call("home", ask())!!, "web.sample-script")
        assertEquals("You searched for “queen”", again.shelves.last().title)

        val page = BlockJson.page(engine.call("page", ask("id" to "all"))!!, "web.sample-script")!!
        assertEquals(8, page.shelves.single().items.size)
        assertNull(BlockJson.page(engine.call("page", ask("id" to "nope")) ?: "null", "web.sample-script"))

        val tracks = BlockJson.tracks(engine.call("tracks", ask("id" to "s2"))!!, "web.sample-script")
        assertEquals("Levitating", tracks.single().track.title)

        val first = BlockJson.radio(engine.call("radio", ask("title" to "Clocks", "artist" to "Coldplay"))!!, "web.sample-script")
        assertEquals(3, first.tracks.size)
        assertEquals("3", first.cursor)
        val last = BlockJson.radio(engine.call("radio", ask("artist" to "Coldplay", "cursor" to "6"))!!, "web.sample-script")
        assertEquals(1, last.tracks.size)
        assertNull(last.cursor)
    }

    private fun edit(action: String, vararg fields: Pair<String, JsonElement>) =
        JsonObject(mapOf("action" to JsonPrimitive(action)) + fields)

    private fun ok(text: String?) = text!!.contains("\"ok\":true")

    @Test fun savesAndKeepsPlaylists() = runBlocking {
        val id = "web.sample-script"
        // nothing saved yet: the library is empty and hearts are off
        assertEquals(0, BlockJson.home(engine.call("library", ask())!!, id).shelves.size)
        assertEquals(false, BlockJson.home(engine.call("home", ask())!!, id).shelves.first().items[1].saved)

        // save a song: its heart fills on Home, and it shows in the library
        assertTrue(ok(engine.call("edit", edit("save", "id" to JsonPrimitive("s2"), "kind" to JsonPrimitive("song")))))
        assertEquals(true, BlockJson.home(engine.call("home", ask())!!, id).shelves.first().items[1].saved)
        assertEquals(listOf("Levitating"), BlockJson.home(engine.call("library", ask())!!, id).shelves.single().items.map { it.title })

        // a new playlist with one song, then one more
        val made = engine.call("edit", edit("create", "title" to JsonPrimitive("Road"), "ids" to JsonArray(listOf(JsonPrimitive("s1")))))!!
        assertTrue(ok(made))
        val playlist = BlockJson.items(engine.call("edit", edit("playlists"))!!, id).single()
        assertEquals("Road", playlist.title)
        assertEquals(id, playlist.ref.moduleId)
        assertTrue(ok(engine.call("edit", edit("add", "playlist" to JsonPrimitive(playlist.ref.id), "ids" to JsonArray(listOf(JsonPrimitive("s3")))))))
        val page = BlockJson.page(engine.call("page", ask("id" to playlist.ref.id))!!, id)!!
        assertTrue(page.header.editable)
        assertEquals(listOf("Blinding Lights", "Bohemian Rhapsody"), page.shelves.single().items.map { it.title })
        assertEquals(2, BlockJson.tracks(engine.call("tracks", ask("id" to playlist.ref.id))!!, id).size)

        // take one out, rename, then delete
        assertTrue(ok(engine.call("edit", edit("remove", "playlist" to JsonPrimitive(playlist.ref.id), "ids" to JsonArray(listOf(JsonPrimitive("s1")))))))
        assertTrue(ok(engine.call("edit", edit("rename", "playlist" to JsonPrimitive(playlist.ref.id), "title" to JsonPrimitive("Trip")))))
        val renamed = BlockJson.page(engine.call("page", ask("id" to playlist.ref.id))!!, id)!!
        assertEquals("Trip", renamed.header.title)
        assertEquals(1, renamed.shelves.single().items.size)
        assertTrue(ok(engine.call("edit", edit("delete", "playlist" to JsonPrimitive(playlist.ref.id)))))
        assertNull(BlockJson.page(engine.call("page", ask("id" to playlist.ref.id)) ?: "null", id))

        // unsave: the library is empty again
        assertTrue(ok(engine.call("edit", edit("unsave", "id" to JsonPrimitive("s2"), "kind" to JsonPrimitive("song")))))
        assertEquals(0, BlockJson.home(engine.call("library", ask())!!, id).shelves.size)
    }
}
