// the Matching block, first version: the player still keys every song by an id from Mochy's own
// catalog, so a module's song is matched to one before it plays. Then the Audio source block plays
// it from whatever sources the person picked (a hi-res module first, if they put one first).
// NEXT: make matching a job modules can fill too, so a catalog can match against itself.

package com.mochyy.mochymusic.blocks

import androidx.media3.common.MediaItem
import com.mochyy.mochymusic.extensions.toMediaItem
import com.mochyy.mochymusic.importer.ImportedTrack
import com.mochyy.mochymusic.importer.TrackMatcher
import com.mochyy.mochymusic.module.PlayableTrack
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

    /** the songs that could be matched, in order; a song nothing matched is left out */
    suspend fun mediaItems(tracks: List<PlayableTrack>): List<MediaItem> = withContext(Dispatchers.IO) {
        if (tracks.isEmpty()) return@withContext emptyList()
        val matcher = TrackMatcher()
        val gate = Semaphore(ParallelSearches)
        coroutineScope {
            tracks.take(MaxSongs).map { playable ->
                async {
                    gate.withPermit {
                        val track = playable.track
                        runCatching {
                            matcher.match(
                                ImportedTrack(
                                    title = track.title,
                                    artist = track.artists.joinToString(", "),
                                    album = track.album,
                                    durationMs = track.durationMs,
                                    videoId = track.videoId,
                                    thumbnailUrl = playable.item.art,
                                ),
                            )?.toMediaItem()
                        }.getOrNull()
                    }
                }
            }.awaitAll().filterNotNull()
        }
    }

    private companion object {
        const val ParallelSearches = 4
        /** a queue longer than this is cut, so a huge playlist doesn't search for minutes */
        const val MaxSongs = 100
    }
}
