// The whole sample module: two Home shelves, search, one page, songs to play and one setting. Copy this file
// to start your own module; every part is explained in the builder wiki ("Home shelves").

package com.chassis.samplehome

import android.app.Service
import android.content.Intent
import android.os.IBinder
import com.mochyy.mochymusic.module.FieldKind
import com.mochyy.mochymusic.module.HomeModule
import com.mochyy.mochymusic.module.HomeRequest
import com.mochyy.mochymusic.module.HomeResult
import com.mochyy.mochymusic.module.Item
import com.mochyy.mochymusic.module.ItemKind
import com.mochyy.mochymusic.module.ItemRef
import com.mochyy.mochymusic.module.ModuleFeature
import com.mochyy.mochymusic.module.ModuleField
import com.mochyy.mochymusic.module.ModuleFields
import com.mochyy.mochymusic.module.ModuleHost
import com.mochyy.mochymusic.module.ModuleInfo
import com.mochyy.mochymusic.module.PageHeader
import com.mochyy.mochymusic.module.PageModule
import com.mochyy.mochymusic.module.PageResult
import com.mochyy.mochymusic.module.PlayModule
import com.mochyy.mochymusic.module.PlayableTrack
import com.mochyy.mochymusic.module.SearchModule
import com.mochyy.mochymusic.module.SearchRequest
import com.mochyy.mochymusic.module.Shelf
import com.mochyy.mochymusic.module.ShelfStyle
import com.mochyy.mochymusic.module.TrackQuery
import com.mochyy.mochymusic.module.LibraryModule
import com.mochyy.mochymusic.module.LibraryRequest
import com.mochyy.mochymusic.module.RadioModule
import com.mochyy.mochymusic.module.RadioRequest
import com.mochyy.mochymusic.module.RadioResult

/** the app finds the module through this service in the manifest; it never runs */
class SampleHomeService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null
}

class SampleHomeModule : HomeModule, SearchModule, PageModule, PlayModule, LibraryModule, RadioModule, ModuleFields {

    override val info = ModuleInfo(
        id = Id,
        name = "Sample shelves",
        version = "1.0",
        description = "A test module from outside the app: Home shelves, search, a page, a library and a radio.",
    )

    // a module that does several jobs lists all of them
    override val adds = setOf(ModuleFeature.Home, ModuleFeature.Search, ModuleFeature.Pages, ModuleFeature.Play, ModuleFeature.Library, ModuleFeature.Radio)

    override fun attach(host: ModuleHost) {}

    // ---- settings: show up on the module's page in the app ----

    override val fields = listOf(
        ModuleField(ShowMix, "Show the mix shelf", FieldKind.Toggle, default = "true", description = "A second shelf with one playlist."),
    )

    @Volatile private var values: Map<String, String> = emptyMap()

    override fun onFields(values: Map<String, String>) {
        this.values = values
    }

    // ---- the songs this module knows ----

    private data class Song(val id: String, val title: String, val artist: String, val seconds: Int)

    private val songs = listOf(
        Song("s1", "Blinding Lights", "The Weeknd", 200),
        Song("s2", "Levitating", "Dua Lipa", 203),
        Song("s3", "Bohemian Rhapsody", "Queen", 354),
        Song("s4", "Clocks", "Coldplay", 307),
        Song("s5", "Bad Guy", "Billie Eilish", 194),
    )

    private fun Song.item() = Item(
        ref = ItemRef(Id, id),
        kind = ItemKind.SONG,
        title = title,
        subtitle = artist,
        durationMs = seconds * 1000L,
        playable = true,
    )

    private fun Song.playable() = PlayableTrack(item(), TrackQuery(title, listOf(artist), durationMs = seconds * 1000L))

    private val mix = Item(ItemRef(Id, MixId), ItemKind.PLAYLIST, "Sample mix", subtitle = "5 songs", playable = true)

    // ---- Home: what shelves to show ----

    override suspend fun home(request: HomeRequest): HomeResult {
        if (request.cursor != null) return HomeResult(emptyList())
        val shelves = buildList {
            add(Shelf(id = "picks", title = "Sample picks", items = songs.map { it.item() }, style = ShelfStyle.LIST_GRID, more = mix.ref))
            if (values[ShowMix] != "false") add(Shelf(id = "mixes", title = "Sample mixes", items = listOf(mix), style = ShelfStyle.ROW))
        }
        return HomeResult(shelves)
    }

    // ---- Search: the same shelves, for what someone typed ----

    override suspend fun search(request: SearchRequest): HomeResult {
        val words = request.query.lowercase().split(' ').filter { it.isNotBlank() }
        val found = songs.filter { song -> words.all { "${song.title} ${song.artist}".lowercase().contains(it) } }
        if (found.isEmpty()) return HomeResult(emptyList())
        return HomeResult(listOf(Shelf(id = "songs", title = "From the sample", items = found.map { it.item() }, style = ShelfStyle.LIST)))
    }

    // ---- Library: what the person "saved" (a real module asks its service) ----

    override suspend fun library(request: LibraryRequest): HomeResult {
        if (request.cursor != null) return HomeResult(emptyList())
        if (request.kind != null && request.kind != ItemKind.PLAYLIST) return HomeResult(emptyList())
        return HomeResult(listOf(Shelf(id = "saved", title = "Saved in the sample", items = listOf(mix), style = ShelfStyle.ROW)))
    }

    // ---- Radio: more songs like the last one (here: the sample's other songs) ----

    override suspend fun radio(request: RadioRequest): RadioResult {
        // one part only: after these, the app's own radio takes over
        if (request.cursor != null) return RadioResult(emptyList())
        val seedTitle = request.seed.title.lowercase()
        return RadioResult(songs.filter { it.title.lowercase() != seedTitle }.shuffled().map { it.playable() }, cursor = "end")
    }

    // ---- Pages: what a ticket opens ----

    override suspend fun page(ref: ItemRef, cursor: String?): PageResult? {
        if (ref.id != MixId) return null
        return PageResult(
            header = PageHeader(title = "Sample mix", subtitle = "5 songs", kind = ItemKind.PLAYLIST, description = "From the sample module", playable = true),
            shelves = listOf(Shelf(id = "songs", title = "Sample mix", items = songs.map { it.item() }, style = ShelfStyle.LIST)),
        )
    }

    // ---- Play: what a ticket plays ----

    override suspend fun tracks(ref: ItemRef): List<PlayableTrack> = when (ref.id) {
        MixId -> songs.map { it.playable() }
        else -> songs.filter { it.id == ref.id }.map { it.playable() }
    }

    companion object {
        const val Id = "sample-shelves"
        private const val MixId = "mix"
        private const val ShowMix = "showMix"
    }
}
