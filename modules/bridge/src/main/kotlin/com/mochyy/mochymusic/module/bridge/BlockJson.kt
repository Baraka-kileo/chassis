// the JSON for the Home, Pages and Play blocks, the same for a web module and a zip's own code. It
// reads hand-written JSON kindly: an item may give "id" instead of a "ref", a song may give "artist"
// as one string and "duration" in seconds. Every ticket is stamped with the module that sent it, so
// a module can never hand out another module's tickets.

package com.mochyy.mochymusic.module.bridge

import com.mochyy.mochymusic.module.HomeResult
import com.mochyy.mochymusic.module.Item
import com.mochyy.mochymusic.module.ItemKind
import com.mochyy.mochymusic.module.ItemRef
import com.mochyy.mochymusic.module.PageResult
import com.mochyy.mochymusic.module.PlayableTrack
import com.mochyy.mochymusic.module.RadioResult
import com.mochyy.mochymusic.module.Shelf
import com.mochyy.mochymusic.module.TrackQuery
import com.mochyy.mochymusic.module.bridge.Wire.obj
import com.mochyy.mochymusic.module.bridge.Wire.text
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull

object BlockJson {

    /** a module's Home answer; anything unreadable is no shelves */
    fun home(text: String, moduleId: String, art: (String?) -> String? = { it }): HomeResult {
        val o = Wire.parse(text) as? JsonObject ?: return HomeResult(emptyList())
        val result = Wire.homeResultFrom(withItems(o))
        return result.copy(shelves = result.shelves.map { it.stamped(moduleId, art) }, chips = result.chips.map { it.stamped(moduleId, art) })
    }

    /** a module's page answer; null when it isn't one */
    fun page(text: String, moduleId: String, art: (String?) -> String? = { it }): PageResult? {
        val o = Wire.parse(text) as? JsonObject ?: return null
        if (o["header"] !is JsonObject) return null
        val page = Wire.pageFrom(withItems(o)) ?: return null
        return page.copy(
            header = page.header.copy(art = art(page.header.art), banner = page.header.banner?.let(art)),
            shelves = page.shelves.map { it.stamped(moduleId, art) },
        )
    }

    /** the songs a ticket plays: a list, or {"tracks": [...]}; each one as {"item", "track"} or as one flat song */
    fun tracks(text: String, moduleId: String, art: (String?) -> String? = { it }): List<PlayableTrack> {
        val list = when (val e = Wire.parse(text)) {
            is JsonArray -> e
            is JsonObject -> e["tracks"] as? JsonArray ?: return emptyList()
            else -> return emptyList()
        }
        return list.filterIsInstance<JsonObject>().mapNotNull { o ->
            if (o["track"] is JsonObject) {
                Wire.playableFrom(JsonArray(listOf(withRef(o.obj("item")).let { item -> JsonObject(o + ("item" to item)) })))
                    .firstOrNull()
            } else {
                flatSong(o)
            }?.let { it.copy(item = it.item.stamped(moduleId, art)) }
                ?.takeIf { it.track.title.isNotBlank() }
        }
    }

    /** the next songs of a radio: the same songs as [tracks], and {"tracks": [...], "cursor": "..."} when there are more */
    fun radio(text: String, moduleId: String, art: (String?) -> String? = { it }): RadioResult {
        val cursor = (Wire.parse(text) as? JsonObject)?.text("cursor")
        return RadioResult(tracks(text, moduleId, art), cursor)
    }

    /** a plain list of items, {"items": [...]}, for example the person's playlists; anything unreadable is none */
    /** `{"suggestions": ["…"]}`: what to search, trimmed, short and without repeats */
    fun suggestions(text: String): List<String> =
        ((Wire.parse(text) as? JsonObject)?.get("suggestions") as? JsonArray).orEmpty()
            .mapNotNull { (it as? kotlinx.serialization.json.JsonPrimitive)?.takeIf { p -> p.isString }?.content?.trim()?.take(Wire.MaxSuggestionChars)?.takeIf(String::isNotEmpty) }
            .distinct().take(Wire.MaxSuggestions)

    fun items(text: String, moduleId: String, art: (String?) -> String? = { it }): List<Item> {
        val list = (Wire.parse(text) as? JsonObject)?.get("items") as? JsonArray ?: return emptyList()
        return Wire.itemsOf(JsonArray(list.map { (it as? JsonObject)?.let(::withRef) ?: it }))
            .filter { it.title.isNotBlank() }
            .map { it.stamped(moduleId, art) }
    }

    // ---- kind reading ----

    /** an item written as {"id": "s1", ...} gets its ref; shelves and pages are walked for their items */
    private fun withItems(o: JsonObject): JsonObject = JsonObject(
        o.mapValues { (key, value) ->
            when {
                key == "shelves" && value is JsonArray -> JsonArray(value.map { shelf -> (shelf as? JsonObject)?.let(::shelfWithItems) ?: shelf })
                key == "chips" && value is JsonArray -> JsonArray(value.map { (it as? JsonObject)?.let(::withRef) ?: it })
                else -> value
            }
        },
    )

    private fun shelfWithItems(shelf: JsonObject): JsonObject = JsonObject(
        shelf.mapValues { (key, value) ->
            when {
                key == "items" && value is JsonArray -> JsonArray(value.map { (it as? JsonObject)?.let(::withRef) ?: it })
                // "more": "all-new" is a ticket of the module's own
                key == "more" && value is JsonPrimitive -> JsonObject(mapOf("id" to value))
                else -> value
            }
        },
    )

    private fun withRef(item: JsonObject): JsonObject {
        if (item["ref"] is JsonObject) return item
        val id = item["id"] ?: return item
        return JsonObject(item + ("ref" to JsonObject(mapOf("id" to id))))
    }

    private fun flatSong(o: JsonObject): PlayableTrack? {
        val title = o.text("title") ?: return null
        val artists = when (val a = o["artists"]) {
            is JsonArray -> a.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
            else -> o.text("artist")?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty()
        }
        val durationMs = (o["durationMs"] as? JsonPrimitive)?.longOrNull
            ?: (o["duration"] as? JsonPrimitive)?.longOrNull?.times(1000)
        val item = Item(
            ref = ItemRef("", o.text("id") ?: title),
            kind = o.text("kind") ?: ItemKind.SONG,
            title = title,
            subtitle = o.text("subtitle") ?: artists.joinToString(", ").ifEmpty { null },
            art = o.text("art"),
            durationMs = durationMs,
            playable = true,
        )
        return PlayableTrack(item, TrackQuery(title, artists, album = o.text("album"), durationMs = durationMs, isrc = o.text("isrc")))
    }

    private fun Item.stamped(moduleId: String, art: (String?) -> String?) =
        copy(ref = ItemRef(moduleId, ref.id), art = art(this.art))

    private fun Shelf.stamped(moduleId: String, art: (String?) -> String?) =
        copy(items = items.map { it.stamped(moduleId, art) }, more = more?.let { ItemRef(moduleId, it.id) })
}
