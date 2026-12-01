// the built-in "YouTube Music" module (roadmap step 6). YouTube used to be called straight from the
// screens; now each job moves in here, one block at a time, and the screens ask the block. Home is
// the first. Its own switch ("youtube-music", on by default) is apart from YouTube audio ("youtube"
// in the audio sources), so someone who plays from other sources keeps YouTube's catalog. "Fill
// Home" and "Fill Search" turn one block off.
//
// The app's own Home still draws YouTube's feed with its rich parts (video rows, speed dial, chips),
// so it reads the raw page through [homePage] (TEMPORARY, like LegacyItems). Everything else, a
// module page's "shelves" block for one, gets plain shelves from [home].

package com.mochyy.mochymusic.modules.builtin

import com.mochyy.mochymusic.blocks.LegacyItems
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
import com.mochyy.mochymusic.module.LibraryEditModule
import com.mochyy.mochymusic.module.ModuleInfo
import com.mochyy.mochymusic.module.PlayableTrack
import com.mochyy.mochymusic.module.RadioModule
import com.mochyy.mochymusic.module.RadioRequest
import com.mochyy.mochymusic.module.RadioResult
import com.mochyy.mochymusic.module.TrackQuery
import com.mochyy.mochymusic.module.PageHeader
import com.mochyy.mochymusic.module.PageModule
import com.mochyy.mochymusic.module.PageResult
import com.mochyy.mochymusic.module.PageShelfIds
import com.mochyy.mochymusic.module.SearchModule
import com.mochyy.mochymusic.module.SearchRequest
import com.mochyy.mochymusic.module.SearchSuggestModule
import com.mochyy.mochymusic.module.Shelf
import com.mochyy.mochymusic.module.ShelfStyle
import com.music.innertube.YouTube
import com.music.innertube.models.AlbumItem
import com.music.innertube.models.ArtistItem
import com.music.innertube.models.PlaylistItem
import com.music.innertube.models.SongItem
import com.music.innertube.models.YTItem
import com.music.innertube.models.SearchSuggestions
import com.music.innertube.models.BrowseEndpoint
import com.music.innertube.models.WatchEndpoint
import com.music.innertube.pages.NextResult
import com.music.innertube.pages.RelatedPage
import com.music.innertube.pages.AlbumPage
import com.music.innertube.pages.ArtistItemsPage
import com.music.innertube.pages.ArtistPage
import com.music.innertube.pages.HomePage
import com.music.innertube.pages.PlaylistContinuationPage
import com.music.innertube.pages.PlaylistPage
import com.music.innertube.pages.SearchResult
import com.music.innertube.pages.SearchSummaryPage
import java.util.concurrent.ConcurrentHashMap

class YouTubeModule : HomeModule, SearchModule, SearchSuggestModule, PageModule, RadioModule, LibraryEditModule, ModuleFields, LegacyItems {

    init { instance = this }

    override val adds: Set<ModuleFeature> = setOf(ModuleFeature.Home, ModuleFeature.Search, ModuleFeature.Pages, ModuleFeature.Radio, ModuleFeature.LibraryEdits)

    override val info = ModuleInfo(
        id = Id,
        name = "YouTube Music",
        version = "1.0",
        description = "YouTube Music's Home feed, and its songs. Turn it off and other modules fill the app.",
    )

    override fun attach(host: ModuleHost) {}

    override val fields = listOf(
        ModuleField(
            id = FillHome,
            label = "Fill Home",
            kind = FieldKind.Toggle,
            default = "true",
            description = "YouTube Music's feed on Home. Off leaves Home to your other modules.",
        ),
        ModuleField(
            id = FillSearch,
            label = "Fill Search",
            kind = FieldKind.Toggle,
            default = "true",
            description = "YouTube Music's results and suggestions in Search. Off leaves Search to your other modules.",
        ),
    )

    @Volatile private var values: Map<String, String> = emptyMap()

    override fun onFields(values: Map<String, String>) {
        this.values = values
    }

    val fillsHome: Boolean get() = values[FillHome] != "false"
    val fillsSearch: Boolean get() = values[FillSearch] != "false"

    // the YouTube items behind the last shelves, so a tap opens or plays them the old way (see LegacyItems)
    private val items = ConcurrentHashMap<String, YTItem>()

    /**
     * TEMPORARY: YouTube's raw Home page, for the app's own Home drawing. A chip's [params] filter
     * it, a [continuation] gives the next part. 
     */
    suspend fun homePage(params: String? = null, continuation: String? = null): Result<HomePage> {
        return YouTube.home(continuation = continuation, params = params)
            .onSuccess { page -> page.sections.forEach { section -> section.items.forEach(::remember) } }
    }

    /** TEMPORARY, like [homePage]: new releases and moods, for Home's own rows */
    suspend fun explore() = YouTube.explore()

    /** TEMPORARY, like [homePage]: the charts, for Home's top hits */
    suspend fun charts() = YouTube.getChartsPage()

    override suspend fun home(request: HomeRequest): HomeResult {
        if (!fillsHome) return HomeResult(emptyList())
        val page = homePage(params = request.chip, continuation = request.cursor).getOrNull() ?: return HomeResult(emptyList())
        return HomeResult(
            shelves = page.sections.mapIndexedNotNull { index, section ->
                val shelfItems = section.items.map(::item)
                if (shelfItems.isEmpty()) null
                else Shelf(id = "feed-$index", title = section.title, items = shelfItems, style = styleOf(section.items), subtitle = section.label)
            },
            chips = page.chips.orEmpty().mapNotNull { chip ->
                chip.endpoint?.params?.let { Item(ItemRef(Id, it), kind = "chip", title = chip.title) }
            },
            cursor = page.continuation,
        )
    }

    // ---- Search (row 2) ----

    /** TEMPORARY, like [homePage]: YouTube's "all" results, for the app's own Search drawing */
    suspend fun searchSummary(query: String): Result<SearchSummaryPage> =
        YouTube.searchSummary(query).onSuccess { page -> page.summaries.forEach { it.items.forEach(::remember) } }

    /** TEMPORARY: YouTube's results of one kind, and the next part of them */
    suspend fun searchFiltered(query: String, filter: YouTube.SearchFilter): Result<SearchResult> =
        YouTube.search(query, filter).onSuccess { it.items.forEach(::remember) }

    suspend fun searchMore(continuation: String): Result<SearchResult> =
        YouTube.searchContinuation(continuation).onSuccess { it.items.forEach(::remember) }

    /** TEMPORARY: what to search, and a few things to open straight away, while the person types */
    suspend fun suggestionsPage(query: String): Result<SearchSuggestions> =
        YouTube.searchSuggestions(query).onSuccess { it.recommendedItems.forEach(::remember) }

    override suspend fun search(request: SearchRequest): HomeResult {
        if (!fillsSearch) return HomeResult(emptyList())
        val filter = request.chip?.let(::filterFor)
        if (request.cursor != null || filter != null) {
            val result = (request.cursor?.let { searchMore(it) } ?: filter?.let { searchFiltered(request.query, it) })?.getOrNull()
                ?: return HomeResult(emptyList())
            val found = result.items.map(::item)
            return HomeResult(
                shelves = if (found.isEmpty()) emptyList() else listOf(Shelf("found", request.query, found, ShelfStyle.LIST)),
                cursor = result.continuation,
            )
        }
        val page = searchSummary(request.query).getOrNull() ?: return HomeResult(emptyList())
        return HomeResult(
            shelves = page.summaries.mapIndexedNotNull { index, summary ->
                val found = summary.items.map(::item)
                if (found.isEmpty()) null else Shelf("summary-$index", summary.title, found, styleOf(summary.items).let { if (it == ShelfStyle.LIST_GRID) ShelfStyle.LIST else it })
            },
        )
    }

    override suspend fun suggestions(query: String): List<String> =
        if (!fillsSearch) emptyList() else suggestionsPage(query).getOrNull()?.queries.orEmpty()

    // ---- Pages (row 3) ----

    /** TEMPORARY, like [homePage]: the raw pages for the app's own artist, album and playlist screens */
    suspend fun artistPage(id: String): Result<ArtistPage> =
        YouTube.artist(id).onSuccess { page -> remember(page.artist); page.sections.forEach { it.items.forEach(::remember) } }

    suspend fun artistItems(endpoint: BrowseEndpoint): Result<ArtistItemsPage> =
        YouTube.artistItems(endpoint).onSuccess { it.items.forEach(::remember) }

    suspend fun artistItemsMore(continuation: String) =
        YouTube.artistItemsContinuation(continuation).onSuccess { it.items.forEach(::remember) }

    suspend fun albumPage(id: String, withSongs: Boolean = true): Result<AlbumPage> =
        YouTube.album(id, withSongs).onSuccess { page -> remember(page.album); page.songs.forEach(::remember) }

    suspend fun playlistPage(id: String): Result<PlaylistPage> =
        YouTube.playlist(id).onSuccess { page -> remember(page.playlist); page.songs.forEach(::remember) }

    suspend fun playlistMore(continuation: String): Result<PlaylistContinuationPage> =
        YouTube.playlistContinuation(continuation).onSuccess { it.songs.forEach(::remember) }

    override suspend fun page(ref: ItemRef, cursor: String?): PageResult? {
        val id = ref.id
        return when (kindOfId(id)) {
            ItemKind.ARTIST -> if (cursor != null) null else artistPage(id).getOrNull()?.let(::artistResult)
            ItemKind.ALBUM -> if (cursor != null) null else albumPage(id).getOrNull()?.let(::albumResult)
            else -> if (cursor != null) {
                playlistMore(cursor).getOrNull()?.let { more ->
                    PageResult(PageHeader(title = ""), listOf(Shelf("songs", "", more.songs.map(::item), ShelfStyle.LIST)), more.continuation)
                }
            } else {
                playlistPage(id).getOrNull()?.let(::playlistResult)
            }
        }
    }

    // ---- Up next and radio (row 4) ----

    /** TEMPORARY, like [homePage]: what plays after a song or in a playlist, for the player's own queues */
    suspend fun next(endpoint: WatchEndpoint, continuation: String? = null): Result<NextResult> =
        YouTube.next(endpoint, continuation)

    /** TEMPORARY: "related" for a song (the endpoint comes with [next]) */
    suspend fun related(endpoint: BrowseEndpoint): Result<RelatedPage> = YouTube.related(endpoint)

    /** TEMPORARY: songs by their ids, or a playlist's, ready to queue */
    suspend fun queue(videoIds: List<String>? = null, playlistId: String? = null): Result<List<SongItem>> =
        YouTube.queue(videoIds, playlistId)

    /** more songs like the seed: YouTube's own radio for it, a part at a time */
    override suspend fun radio(request: RadioRequest): RadioResult {
        val videoId = request.seed.videoId ?: request.seedRef?.takeIf { it.moduleId == Id && items[it.id] is SongItem }?.id
            ?: return RadioResult(emptyList())
        val result = next(WatchEndpoint(videoId = videoId, playlistId = "RDAMVM$videoId"), request.cursor).getOrNull()
            ?: return RadioResult(emptyList())
        val tracks = result.items.filter { it.id != videoId }.map(::playable)
        return RadioResult(tracks, result.continuation)
    }

    // ---- Library and saving (row 5) ----
    // TEMPORARY, like [homePage]: the account's library and every edit, for the app's own library
    // sync, menus and playlist screens. They need a signed-in YouTube account, as before.

    suspend fun library(browseId: String, tabIndex: Int = 0) = YouTube.library(browseId, tabIndex)
    suspend fun libraryContinuation(continuation: String) = YouTube.libraryContinuation(continuation)
    suspend fun likeVideo(videoId: String, like: Boolean) = YouTube.likeVideo(videoId, like)
    suspend fun likePlaylist(playlistId: String, like: Boolean) = YouTube.likePlaylist(playlistId, like)
    suspend fun subscribeChannel(channelId: String, subscribe: Boolean) = YouTube.subscribeChannel(channelId, subscribe)
    suspend fun toggleSongLibrary(videoId: String, addToLibrary: Boolean) = YouTube.toggleSongLibrary(videoId, addToLibrary)
    suspend fun feedback(tokens: List<String>) = YouTube.feedback(tokens)
    fun createPlaylist(title: String) = YouTube.createPlaylist(title)
    suspend fun addToPlaylist(playlistId: String, videoId: String) = YouTube.addToPlaylist(playlistId, videoId)
    suspend fun addVideosToPlaylist(playlistId: String, videoIds: List<String>, batchSize: Int = 50) =
        YouTube.addVideosToPlaylist(playlistId, videoIds, batchSize)
    suspend fun addVideosToPlaylistWithSetVideoIds(playlistId: String, videoIds: List<String>, batchSize: Int = 50) =
        YouTube.addVideosToPlaylistWithSetVideoIds(playlistId, videoIds, batchSize)
    suspend fun addPlaylistToPlaylist(playlistId: String, addPlaylistId: String) = YouTube.addPlaylistToPlaylist(playlistId, addPlaylistId)
    suspend fun removeFromPlaylist(playlistId: String, videoId: String, setVideoId: String) =
        YouTube.removeFromPlaylist(playlistId, videoId, setVideoId)
    suspend fun moveSongPlaylist(playlistId: String, setVideoId: String, successorSetVideoId: String?) =
        YouTube.moveSongPlaylist(playlistId, setVideoId, successorSetVideoId)
    suspend fun renamePlaylist(playlistId: String, name: String) = YouTube.renamePlaylist(playlistId, name)
    suspend fun deletePlaylist(playlistId: String) = YouTube.deletePlaylist(playlistId)

    // the same, as the plain saving job every module speaks (LibraryEdits)
    override suspend fun save(ref: ItemRef, kind: String, saved: Boolean): Boolean = when (kind) {
        ItemKind.SONG, ItemKind.VIDEO -> likeVideo(ref.id, saved).isSuccess
        ItemKind.ARTIST -> subscribeChannel(ref.id, saved).isSuccess
        ItemKind.ALBUM -> (items[ref.id] as? AlbumItem)?.playlistId?.let { likePlaylist(it, saved).isSuccess } ?: false
        else -> likePlaylist(ref.id.removePrefix("VL"), saved).isSuccess
    }

    override suspend fun playlists(): List<Item> =
        library("FEmusic_liked_playlists").getOrNull()?.items.orEmpty()
            .filterIsInstance<PlaylistItem>().filter { it.isEditable }
            .onEach(::remember).map(::item)

    override suspend fun addToPlaylist(playlist: ItemRef, songs: List<ItemRef>): Boolean =
        addVideosToPlaylist(playlist.id.removePrefix("VL"), songs.map { it.id }).isSuccess

    override suspend fun createPlaylist(title: String, songs: List<ItemRef>): ItemRef? {
        val id = runCatching { createPlaylist(title) }.getOrNull() ?: return null
        if (songs.isNotEmpty()) addVideosToPlaylist(id, songs.map { it.id })
        return ItemRef(Id, id)
    }

    override suspend fun renamePlaylist(playlist: ItemRef, title: String): Boolean = renamePlaylist(playlist.id.removePrefix("VL"), title).isSuccess

    override suspend fun deletePlaylist(playlist: ItemRef): Boolean = deletePlaylist(playlist.id.removePrefix("VL")).isSuccess

    private fun remember(item: YTItem) { items[item.id] = item }

    override fun legacyItem(ref: ItemRef): Any? = items[ref.id]

    override fun legacyRoute(ref: ItemRef): String? = when (val item = items[ref.id]) {
        is AlbumItem -> "album/${item.id}"
        is ArtistItem -> "artist/${item.id}"
        is PlaylistItem -> "online_playlist/${item.id}"
        else -> null
    }

    companion object {
        const val Id = "youtube-music"
        const val FillHome = "fillHome"

        @Volatile private var instance: YouTubeModule? = null

        /** whether the person has the module on; the registry sets it */
        @Volatile var isOn: () -> Boolean = { true }

        /**
         * TEMPORARY (roadmap step 6): the module while it's on, for the player's queues and the
         * other places that aren't built by injection.
         */
        val current: YouTubeModule? get() = instance?.takeIf { isOn() }

        /** a YouTube song as a song to play: what people see, and what the audio sources look for */
        fun playable(song: SongItem) = PlayableTrack(
            item(song),
            TrackQuery(
                title = song.title, artists = song.artists.map { it.name }, album = song.album?.name,
                durationMs = song.duration?.let { it * 1000L }, videoId = song.id,
            ),
        )

        /** what a screen gets while the YouTube module is off: a failure, so it shows its "couldn't load" state */
        fun off(): Result<Nothing> = Result.failure(IllegalStateException("The YouTube Music module is off"))
        const val FillSearch = "fillSearch"

        /** the app's filters are kinds of item; YouTube calls them search filters */
        fun filterFor(kind: String): YouTube.SearchFilter? = when (kind) {
            ItemKind.SONG -> YouTube.SearchFilter.FILTER_SONG
            ItemKind.ALBUM -> YouTube.SearchFilter.FILTER_ALBUM
            ItemKind.ARTIST -> YouTube.SearchFilter.FILTER_ARTIST
            ItemKind.PLAYLIST -> YouTube.SearchFilter.FILTER_COMMUNITY_PLAYLIST
            ItemKind.VIDEO -> YouTube.SearchFilter.FILTER_VIDEO
            else -> null
        }

        fun item(yt: YTItem): Item = when (yt) {
            is SongItem -> Item(
                ref = ItemRef(Id, yt.id), kind = ItemKind.SONG, title = yt.title,
                subtitle = yt.artists.joinToString(", ") { it.name }, art = yt.thumbnail,
                durationMs = yt.duration?.let { it * 1000L }, explicit = yt.explicit, playable = true,
            )
            is AlbumItem -> Item(
                ref = ItemRef(Id, yt.id), kind = ItemKind.ALBUM, title = yt.title,
                subtitle = listOfNotNull(yt.artists?.joinToString(", ") { it.name }, yt.year?.toString()).joinToString(" • ").ifEmpty { null },
                art = yt.thumbnail, explicit = yt.explicit, playable = true,
            )
            is ArtistItem -> Item(ref = ItemRef(Id, yt.id), kind = ItemKind.ARTIST, title = yt.title, art = yt.thumbnail)
            is PlaylistItem -> Item(
                ref = ItemRef(Id, yt.id), kind = ItemKind.PLAYLIST, title = yt.title,
                subtitle = listOfNotNull(yt.author?.name, yt.songCountText).joinToString(" • ").ifEmpty { null },
                art = yt.thumbnail, playable = true,
            )
        }

        /** YouTube's ids say what they are: UC… is an artist's channel, MPRE… an album, the rest playlists */
        fun kindOfId(id: String): String = when {
            id.startsWith("UC") || id.startsWith("FEmusic_library_privately_owned_artist") -> ItemKind.ARTIST
            id.startsWith("MPRE") -> ItemKind.ALBUM
            else -> ItemKind.PLAYLIST
        }

        fun artistResult(page: ArtistPage) = PageResult(
            header = PageHeader(
                title = page.artist.title, art = page.artist.thumbnail, kind = ItemKind.ARTIST,
                description = page.description, playable = page.sections.any { s -> s.items.any { it is SongItem } },
                saved = page.subscribed, stats = page.monthlyListenerCount ?: page.subscriberCountText,
            ),
            shelves = page.sections.mapIndexedNotNull { index, section ->
                val found = section.items.map(::item)
                if (found.isEmpty()) null
                else Shelf(artistShelfId(index, section.title, section.items), section.title, found,
                    styleOf(section.items).let { if (it == ShelfStyle.LIST_GRID) ShelfStyle.LIST else it })
            },
        )

        fun albumResult(page: AlbumPage) = PageResult(
            header = PageHeader(
                title = page.album.title, subtitle = page.album.artists?.joinToString(", ") { it.name },
                art = page.album.thumbnail, kind = ItemKind.ALBUM, description = page.description,
                playable = page.songs.isNotEmpty(), year = page.album.year,
            ),
            shelves = listOfNotNull(
                Shelf(PageShelfIds.TOP_SONGS, page.album.title, page.songs.map(::item), ShelfStyle.LIST).takeIf { page.songs.isNotEmpty() },
                Shelf(PageShelfIds.RELATED, "", page.otherVersions.map(::item), ShelfStyle.ROW).takeIf { page.otherVersions.isNotEmpty() },
            ),
        )

        fun playlistResult(page: PlaylistPage) = PageResult(
            header = PageHeader(
                title = page.playlist.title, subtitle = page.playlist.author?.name, art = page.playlist.thumbnail,
                kind = ItemKind.PLAYLIST, playable = page.songs.isNotEmpty(), stats = page.playlist.songCountText,
            ),
            shelves = listOfNotNull(
                Shelf("songs", page.playlist.title, page.songs.map(::item), ShelfStyle.LIST).takeIf { page.songs.isNotEmpty() },
                page.related?.takeIf { it.isNotEmpty() }?.let { Shelf(PageShelfIds.RELATED, "", it.map(::item), ShelfStyle.ROW) },
            ),
            cursor = page.songsContinuation,
        )

        /** the shared ids for an artist's shelves, from what is on them; YouTube's titles change with the language */
        private fun artistShelfId(index: Int, title: String, items: List<YTItem>): String {
            val t = title.lowercase()
            return when {
                index == 0 && items.all { it is SongItem } -> PageShelfIds.TOP_SONGS
                "single" in t -> PageShelfIds.SINGLES
                "album" in t -> PageShelfIds.ALBUMS
                "video" in t -> PageShelfIds.VIDEOS
                "playlist" in t -> PageShelfIds.PLAYLISTS
                items.all { it is ArtistItem } -> PageShelfIds.RELATED
                else -> "section-$index"
            }
        }

        /** songs draw as lines, artists as circles, the rest as covers */
        fun styleOf(items: List<YTItem>): String = when {
            items.all { it is SongItem } -> ShelfStyle.LIST_GRID
            items.all { it is ArtistItem } -> ShelfStyle.ROUND_ROW
            else -> ShelfStyle.ROW
        }
    }
}
