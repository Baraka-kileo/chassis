// what the person chose for Home: which shelves are hidden and in what order. Kept by each shelf's
// key (module id + shelf id), never by its title, so it works the same for every module.

package com.mochyy.mochymusic.blocks

import android.content.Context
import androidx.core.content.edit
import com.mochyy.mochymusic.constants.ShelfStylesKey
import com.mochyy.mochymusic.utils.dataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class HomeLayout @Inject constructor(@ApplicationContext private val context: Context) {
    private val prefs = context.getSharedPreferences("home_layout", Context.MODE_PRIVATE)

    private val _version = MutableStateFlow(0)

    /** moves on every change, so Home can draw again */
    val version: StateFlow<Int> = _version.asStateFlow()

    fun hidden(): Set<String> = prefs.getStringSet(HiddenKey, emptySet()).orEmpty()

    fun isHidden(key: String): Boolean = key in hidden()

    fun setHidden(key: String, hidden: Boolean) {
        val now = hidden().toMutableSet().apply { if (hidden) add(key) else remove(key) }
        prefs.edit { putStringSet(HiddenKey, now) }
        _version.value++
    }

    private fun order(): List<String> = prefs.getString(OrderKey, null)?.split('\n')?.filter { it.isNotBlank() }.orEmpty()

    /** puts the shelves in the person's order; a shelf they never moved keeps its module's place after the moved ones it follows */
    fun arrange(shelves: List<PlacedShelf>, withHidden: Boolean = false): List<PlacedShelf> {
        val order = order()
        val hidden = hidden()
        val placed = shelves.withIndex().sortedWith(
            compareBy({ order.indexOf(it.value.key).let { at -> if (at < 0) order.size + it.index else at } }),
        ).map { it.value }
        return if (withHidden) placed else placed.filter { it.key !in hidden }
    }

    /** moves one shelf up ([by] -1) or down ([by] 1) among [shown], which is the list as the person sees it */
    fun move(key: String, by: Int, shown: List<String>) {
        val list = shown.toMutableList()
        val from = list.indexOf(key)
        val to = (from + by).coerceIn(0, list.lastIndex)
        if (from < 0 || from == to) return
        list.add(to, list.removeAt(from))
        // the full saved order keeps shelves that aren't showing right now (a module switched off) where they were
        val rest = order().filter { it !in list }
        prefs.edit { putString(OrderKey, (list + rest).joinToString("\n")) }
        _version.value++
    }

    /** the person's own drawing for one shelf, null for "as the module or the look says" */
    fun styleFor(key: String): String? = prefs.getString(StylePrefix + key, null)

    fun setStyle(key: String, style: String?) {
        prefs.edit { if (style == null) remove(StylePrefix + key) else putString(StylePrefix + key, style) }
        _version.value++
    }

    /** a look module's shelf styles, read fresh each time */
    suspend fun lookStyles(): Map<String, String> = ShelfLook.parse(context.dataStore.data.first()[ShelfStylesKey])

    /** the shelf with the drawing it gets: the person's pick, else the look's, else its own */
    fun restyle(placed: PlacedShelf, look: Map<String, String>): PlacedShelf {
        val style = ShelfLook.styleFor(placed.shelf.style, styleFor(placed.key), look)
        return if (style == placed.shelf.style) placed else placed.copy(shelf = placed.shelf.copy(style = style))
    }

    /** back to each module's own order and drawing, with nothing hidden */
    fun reset() {
        prefs.edit {
            remove(OrderKey)
            remove(HiddenKey)
            prefs.all.keys.filter { it.startsWith(StylePrefix) }.forEach { remove(it) }
        }
        _version.value++
    }

    private companion object {
        const val HiddenKey = "hidden"
        const val OrderKey = "order"
        const val StylePrefix = "style_"
    }
}
