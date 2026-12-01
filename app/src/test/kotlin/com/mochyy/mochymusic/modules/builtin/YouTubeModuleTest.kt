package com.mochyy.mochymusic.modules.builtin

import com.mochyy.mochymusic.module.HomeRequest
import com.mochyy.mochymusic.module.ItemKind
import com.mochyy.mochymusic.module.ItemRef
import com.mochyy.mochymusic.module.ShelfStyle
import com.music.innertube.models.AlbumItem
import com.music.innertube.models.Artist
import com.music.innertube.models.ArtistItem
import com.music.innertube.models.PlaylistItem
import com.music.innertube.models.SongItem
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

// the YouTube module turns YouTube's items into plain items, with nothing YouTube-shaped left in them
class YouTubeModuleTest {
    private val song = SongItem(id = "v1", title = "Song", artists = listOf(Artist("A", null), Artist("B", null)), duration = 200, thumbnail = "https://i/1")
    private val album = AlbumItem(browseId = "MPRE1", playlistId = "OLAK1", title = "Album", artists = listOf(Artist("A", null)), year = 2020, thumbnail = "https://i/2")
    private val artist = ArtistItem(id = "UC1", title = "A", thumbnail = null, shuffleEndpoint = null, radioEndpoint = null)
    private val playlist = PlaylistItem(id = "PL1", title = "Mix", author = Artist("YT", null), songCountText = "20 songs", thumbnail = null, playEndpoint = null, shuffleEndpoint = null, radioEndpoint = null)

    @Test fun itemsBecomePlainItems() {
        val s = YouTubeModule.item(song)
        assertEquals(ItemRef("youtube", "v1"), s.ref)
        assertEquals(ItemKind.SONG, s.kind)
        assertEquals("A, B", s.subtitle)
        assertEquals(200_000L, s.durationMs)
        assertTrue(s.playable)
        assertEquals("A • 2020", YouTubeModule.item(album).subtitle)
        assertEquals(ItemKind.ARTIST, YouTubeModule.item(artist).kind)
        assertEquals("YT • 20 songs", YouTubeModule.item(playlist).subtitle)
    }

    @Test fun shelvesGetAStyleFromWhatIsOnThem() {
        assertEquals(ShelfStyle.LIST_GRID, YouTubeModule.styleOf(listOf(song, song)))
        assertEquals(ShelfStyle.ROUND_ROW, YouTubeModule.styleOf(listOf(artist)))
        assertEquals(ShelfStyle.ROW, YouTubeModule.styleOf(listOf(song, album)))
    }

    @Test fun theAppsFiltersAreKindsOfItem() {
        assertEquals(com.music.innertube.YouTube.SearchFilter.FILTER_SONG, YouTubeModule.filterFor(ItemKind.SONG))
        assertEquals(com.music.innertube.YouTube.SearchFilter.FILTER_ARTIST, YouTubeModule.filterFor(ItemKind.ARTIST))
        assertNull(YouTubeModule.filterFor("hologram"))
    }

    @Test fun fillHomeOffGivesNothing() = runBlocking {
        val module = YouTubeModule()
        module.onFields(mapOf(YouTubeModule.FillHome to "false", YouTubeModule.FillSearch to "false"))
        assertEquals(0, module.home(HomeRequest()).shelves.size)
        assertEquals(0, module.search(com.mochyy.mochymusic.module.SearchRequest("abba")).shelves.size)
        assertTrue(module.suggestions("abba").isEmpty())
        assertNull(module.legacyRoute(ItemRef("youtube", "nothing")))
    }
}
