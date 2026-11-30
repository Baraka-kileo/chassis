// a queue of a module's songs that keeps going with a radio (the Radio block) once its own songs
// run out. it plays like any radio: only while autoplay is on, and when the module has no more,
// the player falls back to its usual radio

package com.mochyy.mochymusic.playback.queues

import androidx.media3.common.MediaItem
import com.mochyy.mochymusic.models.MediaMetadata

class BlockRadioQueue(
    val title: String?,
    private val items: List<MediaItem>,
    private val startIndex: Int = 0,
    /** the next songs for a cursor (null at first), and the cursor after them; null when there are no more */
    private val more: suspend (cursor: String?) -> Pair<List<MediaItem>, String?>?,
) : Queue {
    override val preloadItem: MediaMetadata? = null

    override val firstSongId: String? get() = items.getOrNull(startIndex)?.mediaId

    // what comes after the module's songs is a radio, so it follows the autoplay switch
    override val continuesAsRadio: Boolean get() = true

    @Volatile private var cursor: String? = null
    @Volatile private var done = false

    override suspend fun getInitialStatus() = Queue.Status(title, items, startIndex)

    override fun hasNextPage(): Boolean = !done

    override suspend fun nextPage(): List<MediaItem> {
        val (songs, next) = more(cursor) ?: (emptyList<MediaItem>() to null)
        // no cursor, or the same one again (a static file can't move on), means this was the last part
        if (songs.isEmpty() || next == null || next == cursor) done = true
        cursor = next
        return songs
    }
}
