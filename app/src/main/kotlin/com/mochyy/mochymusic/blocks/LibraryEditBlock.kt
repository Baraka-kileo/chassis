// the Library edits block: saves and unsaves a module's items, and changes the person's playlists on
// that module's service. a ticket only ever goes back to the module that made it. a heart changes at
// once (what the person just did is remembered here), and goes back if the service says no

package com.mochyy.mochymusic.blocks

import com.mochyy.mochymusic.module.Item
import com.mochyy.mochymusic.module.ItemRef
import com.mochyy.mochymusic.module.LibraryEditModule
import com.mochyy.mochymusic.module.ModuleFeature
import com.mochyy.mochymusic.modules.ModuleRegistry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LibraryEditBlock @Inject constructor(
    private val registry: ModuleRegistry,
) {
    // what the person saved or unsaved in this app run, by ticket; it wins over what a module sent
    // earlier, since a shelf drawn before the change still carries the old mark
    private val _marks = MutableStateFlow<Map<ItemRef, Boolean>>(emptyMap())
    val marks: StateFlow<Map<ItemRef, Boolean>> = _marks.asStateFlow()

    /** for menus: an edit keeps going after its menu closes (a sheet's own scope ends with it) */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    // goes up after every change that worked, so Library and open pages ask their module again
    private val _version = MutableStateFlow(0)
    val version: StateFlow<Int> = _version.asStateFlow()

    private fun editor(moduleId: String): LibraryEditModule? =
        registry.entries.value.firstOrNull { it.id == moduleId && it.active && it.adds(ModuleFeature.LibraryEdits) }?.module as? LibraryEditModule

    /** true when the ticket's module can save things and change playlists */
    fun edits(ref: ItemRef): Boolean = editor(ref.moduleId) != null

    /** saved or not, as far as the app knows: what the person just did, else what the module sent */
    fun isSaved(item: Item, marks: Map<ItemRef, Boolean> = _marks.value): Boolean = marks[item.ref] ?: item.saved ?: false

    /** saves or unsaves; the mark changes at once and goes back when the module says no */
    suspend fun save(ref: ItemRef, kind: String, saved: Boolean): Boolean {
        val module = editor(ref.moduleId) ?: return false
        val before = _marks.value[ref]
        _marks.update { it + (ref to saved) }
        val done = ask("save") { module.save(ref, kind, saved) } == true
        if (done) {
            changed()
        } else {
            _marks.update { if (before == null) it - ref else it + (ref to before) }
        }
        return done
    }

    /** the person's own playlists on the module's service */
    suspend fun playlists(moduleId: String): List<Item> {
        val module = editor(moduleId) ?: return emptyList()
        return ask("playlists") { module.playlists() }.orEmpty()
            .filter { it.ref.moduleId == moduleId }
    }

    suspend fun addToPlaylist(playlist: ItemRef, songs: List<ItemRef>): Boolean =
        change(playlist, "add") { it.addToPlaylist(playlist, songs.own(playlist)) }

    suspend fun removeFromPlaylist(playlist: ItemRef, songs: List<ItemRef>): Boolean =
        change(playlist, "remove") { it.removeFromPlaylist(playlist, songs.own(playlist)) }

    /** a new playlist on [moduleId]'s service with [songs] in it; its ticket, null when it failed */
    suspend fun createPlaylist(moduleId: String, title: String, songs: List<ItemRef>): ItemRef? {
        val module = editor(moduleId) ?: return null
        val name = title.trim().take(MaxTitle).ifEmpty { return null }
        val made = ask("create") { module.createPlaylist(name, songs.filter { it.moduleId == moduleId }) }
            ?.takeIf { it.moduleId == moduleId }
        if (made != null) changed()
        return made
    }

    suspend fun renamePlaylist(playlist: ItemRef, title: String): Boolean {
        val name = title.trim().take(MaxTitle).ifEmpty { return false }
        return change(playlist, "rename") { it.renamePlaylist(playlist, name) }
    }

    suspend fun deletePlaylist(playlist: ItemRef): Boolean = change(playlist, "delete") { it.deletePlaylist(playlist) }

    private suspend fun change(ref: ItemRef, what: String, call: suspend (LibraryEditModule) -> Boolean): Boolean {
        val module = editor(ref.moduleId) ?: return false
        val done = ask(what) { call(module) } == true
        if (done) changed()
        return done
    }

    private fun changed() = _version.update { it + 1 }

    // only the playlist's own module's songs go to it
    private fun List<ItemRef>.own(playlist: ItemRef) = filter { it.moduleId == playlist.moduleId }

    // off the main thread, with a time limit; a module that throws or is slow simply did nothing
    private suspend fun <T> ask(what: String, call: suspend () -> T): T? = withContext(Dispatchers.IO) {
        withTimeoutOrNull(TimeoutMs) {
            runCatching { call() }.onFailure { Timber.tag(Tag).w(it, "%s failed", what) }.getOrNull()
        }
    }

    private companion object {
        const val Tag = "LibraryEditBlock"
        const val TimeoutMs = 15_000L
        const val MaxTitle = 150
    }
}
