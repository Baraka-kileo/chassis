// the Matching block, first version: the player still keys every song by an id from Mochy's own
// catalog, so a module's song is matched to one before it plays. Then the Audio source block plays
// it from whatever sources the person picked (a hi-res module first, if they put one first).
// What it finds is remembered while the app runs, so a second tap plays at once, and the cover of
// the song it found stands in for a module that sent no picture.
// NEXT: make matching a job modules can fill too, so a catalog can match against itself.

package com.mochyy.mochymusic.blocks

import android.util.LruCache
import androidx.media3.common.MediaItem
import com.mochyy.mochymusic.extensions.toMediaItem
import com.mochyy.mochymusic.importer.ImportedTrack
import com.mochyy.mochymusic.importer.TrackMatcher
import com.mochyy.mochymusic.module.PlayableTrack
import com.mochyy.mochymusic.module.TrackQuery
import com.music.innertube.models.SongItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MatchingBlock @Inject constructor() {

    /** what was found for a song; a song nothing matched is remembered too, so it isn't searched again and again */
    private val found = LruCache<String, Found>(MaxRemembered)

    private data class Found(val song: SongItem?)

    /** one gate for every search, so covers loading on a screen and a tap never flood the network */
    private val gate = Semaphore(ParallelSearches)

    /** the songs that could be matched, in order; a song nothing matched is left out */
    suspend fun mediaItems(tracks: List<PlayableTrack>): List<MediaItem> = withContext(Dispatchers.IO) {
        if (tracks.isEmpty()) return@withContext emptyList()
        coroutineScope {
            tracks.take(MaxSongs).map { playable ->
                async { match(playable.track, playable.item.art)?.toMediaItem() }
            }.awaitAll().filterNotNull()
        }
    }

    /** the picture of the song this query finds; null when nothing matches */
    suspend fun cover(track: TrackQuery): String? = withContext(Dispatchers.IO) {
        match(track, null)?.thumbnail?.takeIf { it.isNotBlank() }
    }

    private suspend fun match(track: TrackQuery, art: String?): SongItem? {
        val key = keyOf(track)
        found.get(key)?.let { return it.song }
        val song = gate.withPermit {
            // another caller may have found it while this one waited
            found.get(key)?.let { return@withPermit it.song }
            runCatching {
                TrackMatcher().match(
                    ImportedTrack(
                        title = track.title,
                        artist = track.artists.joinToString(", "),
                        album = track.album,
                        durationMs = track.durationMs,
                        videoId = track.videoId,
                        thumbnailUrl = art,
                    ),
                )
            }.getOrElse { return@withPermit null } // a failed search (no network) is tried again next time
                .also { found.put(key, Found(it)) }
        }
        return song
    }

    private fun keyOf(track: TrackQuery): String = listOf(
        track.videoId.orEmpty(),
        track.isrc.orEmpty(),
        track.title.trim().lowercase(),
        track.artists.joinToString(",") { it.trim().lowercase() },
        track.album.orEmpty().trim().lowercase(),
        ((track.durationMs ?: 0L) / 1000).toString(),
    ).joinToString("|")

    private companion object {
        const val ParallelSearches = 4
        /** a queue longer than this is cut, so a huge playlist doesn't search for minutes */
        const val MaxSongs = 100
        const val MaxRemembered = 500
    }
}
