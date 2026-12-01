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

// the showcase module's script, run the way the app runs it and read with the app's own parser
class ShowcaseScriptTest {
    private val id = "web.showcase"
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
    private val source = File("../../docs/modules/showcase/main.js").readText()
    private var settings = mapOf("theme" to "sunset", "mood" to "all")
    private val engine = ScriptEngine(source, { host }, { settings })

    private fun ask(vararg params: Pair<String, String>) = JsonObject(params.associate { it.first to JsonPrimitive(it.second) })
    private fun edit(action: String, vararg fields: Pair<String, JsonElement>) = JsonObject(mapOf("action" to JsonPrimitive(action)) + fields)
    private fun ok(text: String?) = text!!.contains("\"ok\":true")
    private suspend fun shelves(call: String, vararg params: Pair<String, String>) = BlockJson.home(engine.call(call, ask(*params))!!, id).shelves

    @Test fun theSettingsChangeHome() = runBlocking {
        assertEquals(setOf("home", "find", "suggest", "page", "tracks", "radio", "library", "edit"), engine.defines)
        assertEquals(listOf("Blinding Lights", "Bohemian Rhapsody", "Bad Guy", "Billie Eilish"), BlockJson.suggestions(engine.call("suggest", ask("q" to "b"))!!))
        val home = shelves("home")
        assertEquals(listOf("Sunset mix of the day", "Sunset picks", "Mixes", "Artists"), home.map { it.title })
        assertEquals(listOf("big-card", "list-grid", "row", "round-row"), home.map { it.style })
        assertEquals(12, home[1].items.size)

        // the person picks Ocean and Rock on the module's page: the script follows
        settings = mapOf("theme" to "ocean", "mood" to "rock")
        val rock = shelves("home")
        assertEquals("Ocean picks · Rock", rock[1].title)
        assertEquals(4, rock[1].items.size)
        assertEquals("Rock mix", rock[0].items.single().title)

        // a setting it doesn't know falls back to the default
        settings = mapOf("theme" to "nope", "mood" to "nope")
        assertEquals("Sunset picks", shelves("home")[1].title)
    }

    @Test fun everyBlockAnswers() = runBlocking {
        val found = shelves("find", "q" to "queen")
        assertEquals(listOf("Songs", "Artists"), found.map { it.title })
        assertEquals(listOf("Bohemian Rhapsody", "Dancing Queen", "Don't Stop Me Now"), found[0].items.map { it.title })
        assertEquals("You searched for “queen”", shelves("home").last().title)
        assertEquals(0, shelves("find", "q" to "zzz").size)

        val artist = BlockJson.page(engine.call("page", ask("id" to "artist-coldplay"))!!, id)!!
        assertEquals("Coldplay", artist.header.title)
        assertEquals(listOf("Clocks", "Yellow"), artist.shelves[0].items.map { it.title })
        val mix = BlockJson.page(engine.call("page", ask("id" to "mix-chill"))!!, id)!!
        assertEquals(3, mix.shelves.single().items.size)
        assertNull(BlockJson.page(engine.call("page", ask("id" to "nope")) ?: "null", id))

        assertEquals(12, BlockJson.tracks(engine.call("tracks", ask("id" to "all"))!!, id).size)
        assertEquals(4, BlockJson.tracks(engine.call("tracks", ask("id" to "mix-rock"))!!, id).size)
        assertEquals(2, BlockJson.tracks(engine.call("tracks", ask("id" to "artist-queen"))!!, id).size)

        // radio after a rock song: the other rock songs first, three at a time
        val first = BlockJson.radio(engine.call("radio", ask("title" to "Mr. Brightside", "artist" to "The Killers"))!!, id)
        assertEquals(listOf("Bohemian Rhapsody", "Don't Stop Me Now", "Smells Like Teen Spirit"), first.tracks.map { it.track.title })
        assertEquals("3", first.cursor)
    }

    @Test fun savesFollowsAndKeepsPlaylists() = runBlocking {
        assertEquals(0, shelves("library").size)
        assertTrue(ok(engine.call("edit", edit("save", "id" to JsonPrimitive("s4"), "kind" to JsonPrimitive("song")))))
        assertTrue(ok(engine.call("edit", edit("save", "id" to JsonPrimitive("artist-queen"), "kind" to JsonPrimitive("artist")))))
        assertTrue(ok(engine.call("edit", edit("save", "id" to JsonPrimitive("mix-pop"), "kind" to JsonPrimitive("playlist")))))
        assertEquals(listOf("Liked in the showcase", "Playlists in the showcase", "Artists you follow"), shelves("library").map { it.title })
        assertEquals(true, BlockJson.page(engine.call("page", ask("id" to "artist-queen"))!!, id)!!.header.saved)

        // an empty name is refused; a real one makes a playlist you can fill, rename and delete
        assertTrue(!ok(engine.call("edit", edit("create", "title" to JsonPrimitive("  ")))))
        assertTrue(ok(engine.call("edit", edit("create", "title" to JsonPrimitive("Drive"), "ids" to JsonArray(listOf(JsonPrimitive("s1")))))))
        val playlist = BlockJson.items(engine.call("edit", edit("playlists"))!!, id).single()
        assertTrue(ok(engine.call("edit", edit("add", "playlist" to JsonPrimitive(playlist.ref.id), "ids" to JsonArray(listOf(JsonPrimitive("s9")))))))
        val page = BlockJson.page(engine.call("page", ask("id" to playlist.ref.id))!!, id)!!
        assertTrue(page.header.editable)
        assertEquals(listOf("Blinding Lights", "Don't Stop Me Now"), page.shelves.single().items.map { it.title })
        assertTrue(ok(engine.call("edit", edit("rename", "playlist" to JsonPrimitive(playlist.ref.id), "title" to JsonPrimitive("Night drive")))))
        assertEquals("Night drive", BlockJson.page(engine.call("page", ask("id" to playlist.ref.id))!!, id)!!.header.title)
        assertTrue(ok(engine.call("edit", edit("delete", "playlist" to JsonPrimitive(playlist.ref.id)))))
        assertEquals(0, BlockJson.items(engine.call("edit", edit("playlists"))!!, id).size)
    }
}
