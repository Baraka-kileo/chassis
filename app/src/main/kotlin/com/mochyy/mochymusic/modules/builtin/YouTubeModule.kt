// the built-in "YouTube Music" module (roadmap step 6). YouTube used to be called straight from the
// screens; now each job moves in here, one block at a time, and the screens ask the block. Home is
// the first. Its id is "youtube", the same switch the audio settings always used, so turning YouTube
// off is one switch; "Fill Home" turns only its Home off.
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
import com.mochyy.mochymusic.module.ModuleField
import com.mochyy.mochymusic.module.ModuleFields
import com.mochyy.mochymusic.module.ModuleHost
import com.mochyy.mochymusic.module.ModuleInfo
import com.mochyy.mochymusic.module.Shelf
import com.mochyy.mochymusic.module.ShelfStyle
import com.mochyy.mochymusic.modules.SourceModules
import com.music.innertube.YouTube
import com.music.innertube.models.AlbumItem
import com.music.innertube.models.ArtistItem
import com.music.innertube.models.PlaylistItem
import com.music.innertube.models.SongItem
import com.music.innertube.models.YTItem
import com.music.innertube.pages.HomePage
import java.util.concurrent.ConcurrentHashMap

class YouTubeModule : HomeModule, ModuleFields, LegacyItems {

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
    )

    @Volatile private var values: Map<String, String> = emptyMap()

    override fun onFields(values: Map<String, String>) {
        this.values = values
    }

    val fillsHome: Boolean get() = values[FillHome] != "false"

    // the YouTube items behind the last shelves, so a tap opens or plays them the old way (see LegacyItems)
    private val items = ConcurrentHashMap<String, YTItem>()

    /**
     * TEMPORARY: YouTube's raw Home page, for the app's own Home drawing. A chip's [params] filter
     * it, a [continuation] gives the next part. 
     */
    suspend fun homePage(params: String? = null, continuation: String? = null): Result<HomePage> {
        return YouTube.home(continuation = continuation, params = params)
            .onSuccess { page -> page.sections.forEach { section -> section.items.forEach { items[it.id] = it } } }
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

    override fun legacyItem(ref: ItemRef): Any? = items[ref.id]

    override fun legacyRoute(ref: ItemRef): String? = when (val item = items[ref.id]) {
        is AlbumItem -> "album/${item.id}"
        is ArtistItem -> "artist/${item.id}"
        is PlaylistItem -> "online_playlist/${item.id}"
        else -> null
    }

    companion object {
        const val Id = SourceModules.YouTubeId
        const val FillHome = "fillHome"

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

        /** songs draw as lines, artists as circles, the rest as covers */
        fun styleOf(items: List<YTItem>): String = when {
            items.all { it is SongItem } -> ShelfStyle.LIST_GRID
            items.all { it is ArtistItem } -> ShelfStyle.ROUND_ROW
            else -> ShelfStyle.ROW
        }
    }
}
