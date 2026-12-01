package com.mochyy.mochymusic.module.bridge

import com.mochyy.mochymusic.module.AccountState
import com.mochyy.mochymusic.module.DiagnosticStep
import com.mochyy.mochymusic.module.FieldKind
import com.mochyy.mochymusic.module.HttpRequest
import com.mochyy.mochymusic.module.ItemListModule
import com.mochyy.mochymusic.module.ItemProblem
import com.mochyy.mochymusic.module.ItemsAdded
import com.mochyy.mochymusic.module.LicenseServer
import com.mochyy.mochymusic.module.MatchedTrack
import com.mochyy.mochymusic.module.MetadataModule
import com.mochyy.mochymusic.module.ModuleArt
import com.mochyy.mochymusic.module.ModuleChoice
import com.mochyy.mochymusic.module.ModuleFeature
import com.mochyy.mochymusic.module.ModuleField
import com.mochyy.mochymusic.module.ModuleFields
import com.mochyy.mochymusic.module.ModuleHost
import com.mochyy.mochymusic.module.ModuleInfo
import com.mochyy.mochymusic.module.ModuleItem
import com.mochyy.mochymusic.module.ResolveResult
import com.mochyy.mochymusic.module.SourceModule
import com.mochyy.mochymusic.module.SourceStream
import com.mochyy.mochymusic.module.StreamDrm
import com.mochyy.mochymusic.module.StreamFormat
import com.mochyy.mochymusic.module.StreamOption
import com.mochyy.mochymusic.module.TrackMetadata
import com.mochyy.mochymusic.module.TrackQuery
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.awaitCancellation

// a module the bridge test loads on its own class loader, it reports back only through mochy's host
class FakeModule : SourceModule, ItemListModule {

    override val info = ModuleInfo("fake", "Fake", "1.0", "Answers the bridge test")

    override val itemsLabel = "Scripts"
    override val itemsAbout = ""

    override val choices = listOf(ModuleChoice("quality", "Stream", listOf(StreamOption("lossless", "Lossless", "FLAC"))))

    private lateinit var host: ModuleHost
    private val kept = ArrayList<ModuleItem>()

    override fun attach(host: ModuleHost) {
        this.host = host
        host.storage.set("folder", host.folder.path)
    }

    override fun accountState(): AccountState = AccountState.SignedIn("ready")

    override suspend fun resolve(track: TrackQuery, picks: Map<String, String>): ResolveResult {
        if (track.title == "boom") throw IllegalStateException("the module broke")
        if (track.title == "slow") {
            try {
                awaitCancellation()
            } catch (e: CancellationException) {
                host.log("slow search cancelled")
                throw e
            }
        }
        val answer = host.http(HttpRequest("https://fake.example/search?q=${track.title}"))
        host.log("search said ${answer.header("Content-Type")} ${answer.text}")
        return ResolveResult.Found(
            SourceStream(
                url = "https://cdn.example/espresso.mpd?q=${picks["quality"]}",
                format = StreamFormat.Dash,
                headers = mapOf("Referer" to "https://fake.example"),
                drm = StreamDrm.Widevine(LicenseServer { it.reversedArray() }, listOf(byteArrayOf(1, 2, 3))),
                sourceLabel = "Fake",
                qualityLabel = "FLAC · 24-bit · 96 kHz",
                matched = MatchedTrack("1", track.title, track.artists.joinToString(), null, 175_000, 0.9f),
                codec = "FLAC",
                sampleRateHz = 96_000,
            ),
        )
    }

    override suspend fun diagnose(track: TrackQuery, picks: Map<String, String>, report: (DiagnosticStep) -> Unit): ResolveResult {
        report(DiagnosticStep("Find", null, "Looking…"))
        report(DiagnosticStep("Find", false, "Not there"))
        return ResolveResult.NotFound("Not there")
    }

    override val items: List<ModuleItem> get() = kept.toList()

    override suspend fun addZip(fileName: String, bytes: ByteArray): ItemsAdded {
        val name = "$fileName:${bytes.size}"
        kept += ModuleItem(name, name, "")
        return ItemsAdded.Added(listOf(name))
    }

    override suspend fun addLink(link: String): ItemsAdded = ItemsAdded.Problem(ItemProblem.NotALink)

    override fun removeItem(id: String) {
        kept.removeAll { it.id == id }
    }
}

// a module built against an older api, which mochy has to turn away
class OldModule : SourceModule {
    override val info = ModuleInfo("old", "Old", "1.0", "Too old", apiVersion = 2)
    override fun attach(host: ModuleHost) = Unit
    override suspend fun resolve(track: TrackQuery, picks: Map<String, String>): ResolveResult = ResolveResult.NotFound("")
    override suspend fun diagnose(track: TrackQuery, picks: Map<String, String>, report: (DiagnosticStep) -> Unit): ResolveResult = ResolveResult.NotFound("")
}

// a module with everything that came later: settings of its own, song facts, pictures and items that say whether they work
class FakeRichModule : MetadataModule, ModuleFields, ModuleArt, ItemListModule {
    override val info = ModuleInfo("rich", "Rich", "1.0", "Brings song info")
    override val adds = setOf(ModuleFeature.Metadata)
    override val icon = "https://rich.example/icon.png"
    override val banner = "https://rich.example/banner.webp"
    override val itemsLabel = "Sources"
    override val itemsAbout = ""

    private var values: Map<String, String> = emptyMap()

    override val fields = listOf(
        ModuleField("region", "Region", FieldKind.Select, listOf(StreamOption("us", "US", ""), StreamOption("jp", "Japan", "")), default = "us"),
        ModuleField("token", "Token", FieldKind.Text, hint = "Paste it"),
    )

    override fun onFields(values: Map<String, String>) {
        this.values = values
    }

    override fun attach(host: ModuleHost) = Unit

    // answers in the region it was last told, so the test sees the values arrived
    override suspend fun metadata(track: TrackQuery): TrackMetadata? =
        TrackMetadata(genres = listOf("Pop"), label = values["region"], writers = listOf("Amy Allen"), about = "Says hi")

    override val items = listOf(ModuleItem("a", "A", "", icon = "https://rich.example/a.png", working = false))

    override suspend fun addZip(fileName: String, bytes: ByteArray): ItemsAdded = ItemsAdded.Problem(ItemProblem.NothingFound)

    override suspend fun addLink(link: String): ItemsAdded = ItemsAdded.Problem(ItemProblem.NotALink)

    override fun removeItem(id: String) = Unit
}


// a module that fills Home, opens its own pages and plays its own tickets, all through the bridge
class FakeShelfModule : com.mochyy.mochymusic.module.HomeModule, com.mochyy.mochymusic.module.PageModule, com.mochyy.mochymusic.module.PlayModule, com.mochyy.mochymusic.module.SearchModule, com.mochyy.mochymusic.module.LibraryModule, com.mochyy.mochymusic.module.RadioModule, com.mochyy.mochymusic.module.LibraryEditModule, com.mochyy.mochymusic.module.SearchSuggestModule {

    override suspend fun suggestions(query: String): List<String> = listOf("$query live", "$query remix", "  ", "$query live")

    override val info = ModuleInfo("shelves", "Shelves", "1.0", "Fills Home")
    override val adds = setOf(ModuleFeature.Home, ModuleFeature.Pages, ModuleFeature.Play, ModuleFeature.Search, ModuleFeature.Library, ModuleFeature.Radio, ModuleFeature.LibraryEdits)
    override fun attach(host: ModuleHost) = Unit

    private val song = com.mochyy.mochymusic.module.Item(
        com.mochyy.mochymusic.module.ItemRef("shelves", "s1"), "song", "Espresso",
        subtitle = "Sabrina Carpenter", art = "https://shelves.example/1.jpg", durationMs = 175_000, playable = true,
    )

    override suspend fun home(request: com.mochyy.mochymusic.module.HomeRequest) = com.mochyy.mochymusic.module.HomeResult(
        shelves = listOf(
            com.mochyy.mochymusic.module.Shelf(
                "new", "New for you", listOf(song), "chart",
                more = com.mochyy.mochymusic.module.ItemRef("shelves", "all-new"),
            ),
        ),
        cursor = if (request.cursor == null) "page-2" else null,
    )

    override suspend fun search(request: com.mochyy.mochymusic.module.SearchRequest) = com.mochyy.mochymusic.module.HomeResult(
        shelves = if (request.query.contains("espresso", ignoreCase = true)) listOf(com.mochyy.mochymusic.module.Shelf("songs", "Songs", listOf(song), "list")) else emptyList(),
    )

    // only playlists were saved, so asking for albums finds nothing
    override suspend fun library(request: com.mochyy.mochymusic.module.LibraryRequest) = com.mochyy.mochymusic.module.HomeResult(
        shelves = if (request.kind == null || request.kind == "playlist") listOf(
            com.mochyy.mochymusic.module.Shelf("saved", "Saved playlists", listOf(song.copy(ref = com.mochyy.mochymusic.module.ItemRef("shelves", "all-new"), kind = "playlist", title = "New for you")), "row"),
        ) else emptyList(),
    )

    // one more song after the seed, then the radio says there's no more
    override suspend fun radio(request: com.mochyy.mochymusic.module.RadioRequest) =
        if (request.cursor != null) com.mochyy.mochymusic.module.RadioResult(emptyList())
        else com.mochyy.mochymusic.module.RadioResult(
            listOf(com.mochyy.mochymusic.module.PlayableTrack(song.copy(title = "Please Please Please"), TrackQuery("Please Please Please", listOf(request.seed.artists.first())))),
            cursor = "more",
        )

    override suspend fun page(ref: com.mochyy.mochymusic.module.ItemRef, cursor: String?) =
        if (ref.id != "all-new") null
        else com.mochyy.mochymusic.module.PageResult(
            com.mochyy.mochymusic.module.PageHeader("New for you", kind = "playlist", playable = true, saved = saved.contains("all-new"), editable = true),
            listOf(com.mochyy.mochymusic.module.Shelf("songs", "Songs", listOf(song), "list")),
        )

    override suspend fun tracks(ref: com.mochyy.mochymusic.module.ItemRef) =
        listOf(com.mochyy.mochymusic.module.PlayableTrack(song, TrackQuery("Espresso", listOf("Sabrina Carpenter"), durationMs = 175_000)))

    // what the person saved, and their one playlist, kept in memory
    val saved = mutableSetOf<String>()
    val inPlaylist = mutableListOf<String>()
    var playlistName = "Mine"

    override suspend fun save(ref: com.mochyy.mochymusic.module.ItemRef, kind: String, saved: Boolean): Boolean {
        if (saved) this.saved += ref.id else this.saved -= ref.id
        return true
    }

    override suspend fun playlists() = listOf(song.copy(ref = com.mochyy.mochymusic.module.ItemRef("shelves", "mine"), kind = "playlist", title = playlistName, saved = true))

    override suspend fun addToPlaylist(playlist: com.mochyy.mochymusic.module.ItemRef, songs: List<com.mochyy.mochymusic.module.ItemRef>) =
        (playlist.id == "mine").also { if (it) inPlaylist += songs.map { s -> s.id } }

    override suspend fun removeFromPlaylist(playlist: com.mochyy.mochymusic.module.ItemRef, songs: List<com.mochyy.mochymusic.module.ItemRef>) =
        inPlaylist.removeAll(songs.map { it.id })

    override suspend fun createPlaylist(title: String, songs: List<com.mochyy.mochymusic.module.ItemRef>) =
        com.mochyy.mochymusic.module.ItemRef("shelves", "new-" + title.lowercase())

    override suspend fun renamePlaylist(playlist: com.mochyy.mochymusic.module.ItemRef, title: String): Boolean {
        playlistName = title
        return true
    }
}
