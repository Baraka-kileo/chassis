// the built-in "On this phone" module: Home shelves made from what is saved on the phone, so they
// follow the same rules as any other module's shelves. The first module to fill the Home block.

package com.mochyy.mochymusic.modules.builtin

import android.content.Context
import com.mochyy.mochymusic.R
import com.mochyy.mochymusic.blocks.LegacyItems
import com.mochyy.mochymusic.constants.HideVideoSongsKey
import com.mochyy.mochymusic.db.MusicDatabase
import com.mochyy.mochymusic.db.entities.Song
import com.mochyy.mochymusic.extensions.filterVideoSongs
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
import com.mochyy.mochymusic.module.StreamOption
import com.mochyy.mochymusic.utils.dataStore
import com.mochyy.mochymusic.utils.get
import kotlinx.coroutines.flow.first
import java.util.concurrent.ConcurrentHashMap

class OnDeviceModule(
    private val context: Context,
    private val database: () -> MusicDatabase,
) : HomeModule, ModuleFields, LegacyItems {

    override val info = ModuleInfo(
        id = Id,
        name = "On this phone",
        version = "1.0",
        description = "Home shelves made from what you play and save on this phone. Nothing leaves the phone.",
    )

    override fun attach(host: ModuleHost) {}

    override val fields = listOf(
        ModuleField(
            id = ShowMostPlayed,
            label = "Most played shelf",
            kind = FieldKind.Toggle,
            default = "true",
            description = "Your most played songs on Home.",
        ),
        ModuleField(
            id = Range,
            label = "Most played: time range",
            kind = FieldKind.Select,
            options = listOf(
                StreamOption(Range30Days, "Last 30 days", "What you played this month"),
                StreamOption(Range7Days, "Last 7 days", "What you played this week"),
                StreamOption(RangeAll, "All time", "Everything you ever played"),
            ),
            default = Range30Days,
        ),
    )

    @Volatile private var values: Map<String, String> = emptyMap()

    override fun onFields(values: Map<String, String>) {
        this.values = values
    }

    // the songs behind the last shelves, so a tap still plays through the old path (see LegacyItems)
    private val songs = ConcurrentHashMap<String, Song>()

    override suspend fun home(request: HomeRequest): HomeResult {
        // everything fits on one part, so "more" has nothing to add
        if (request.cursor != null) return HomeResult(emptyList())
        val shelves = listOfNotNull(mostPlayed())
        return HomeResult(shelves)
    }

    private suspend fun mostPlayed(): Shelf? {
        if (values[ShowMostPlayed] == "false") return null
        val since = when (values[Range] ?: Range30Days) {
            Range7Days -> System.currentTimeMillis() - DayMs * 7
            RangeAll -> 0L
            else -> System.currentTimeMillis() - DayMs * 30
        }
        val hideVideoSongs = context.dataStore.get(HideVideoSongsKey, false)
        val found = database().mostPlayedSongs(fromTimeStamp = since, limit = 20)
            .first()
            .filterVideoSongs(hideVideoSongs)
            .distinctBy { it.id }
            .take(20)
        if (found.isEmpty()) return null
        found.forEach { songs[it.id] = it }
        return Shelf(
            id = MostPlayedShelf,
            title = context.getString(R.string.home_most_played),
            items = found.map { it.toItem() },
            style = ShelfStyle.CHART,
            more = ItemRef(Id, MostPlayedShelf),
        )
    }

    private fun Song.toItem() = Item(
        ref = ItemRef(Id, id),
        kind = ItemKind.SONG,
        title = song.title,
        subtitle = artists.joinToString(", ") { it.name },
        art = song.thumbnailUrl,
        durationMs = song.duration.takeIf { it > 0 }?.let { it * 1000L },
        explicit = song.explicit,
        playable = true,
    )

    override fun legacyItem(ref: ItemRef): Any? = songs[ref.id]

    // the old "see all" screen, until the Pages block can open this shelf itself
    override fun legacyRoute(ref: ItemRef): String? = if (ref.id == MostPlayedShelf) "section_detail/most_played" else null

    companion object {
        const val Id = "on-device"
        private const val ShowMostPlayed = "showMostPlayed"
        private const val Range = "mostPlayedRange"
        private const val Range30Days = "30d"
        private const val Range7Days = "7d"
        private const val RangeAll = "all"
        private const val MostPlayedShelf = "most-played"
        private const val DayMs = 86_400_000L
    }
}
