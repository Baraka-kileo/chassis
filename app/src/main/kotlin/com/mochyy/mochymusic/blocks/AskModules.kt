// how every block asks its modules: all at once, each with a time limit, and a module that fails or
// is slow only loses its own answer. Home and Search both go through here, so they behave the same

package com.mochyy.mochymusic.blocks

import com.mochyy.mochymusic.module.HomeResult
import com.mochyy.mochymusic.module.MochyModule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber

/** the shelves of every module's answer, stamped with their module, empty ones dropped, in the modules' order */
internal suspend fun <M : MochyModule> askForShelves(
    modules: List<M>,
    timeoutMs: Long,
    tag: String,
    call: suspend (M) -> HomeResult,
): List<PlacedShelf> = withContext(Dispatchers.IO) {
    coroutineScope {
        modules.map { module ->
            async {
                val result = withTimeoutOrNull(timeoutMs) {
                    runCatching { call(module) }
                        .onFailure { Timber.tag(tag).w(it, "${module.info.id} couldn't answer") }
                        .getOrNull()
                }
                result?.shelves.orEmpty()
                    .filter { it.items.isNotEmpty() }
                    .map { PlacedShelf(module.info.id, it.ownedBy(module.info.id)) }
            }
        }.awaitAll().flatten().distinctBy { it.key }
    }
}

/** a page writer names a module by its own id ("my-shelves"); mochy keeps it as "web.my-shelves" or "local.my-shelves" */
fun moduleMatches(entryId: String, written: String): Boolean =
    entryId.equals(written, ignoreCase = true) || entryId.substringAfter('.').equals(written, ignoreCase = true)
