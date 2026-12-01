// the Search block: shelves for what someone typed. the answer is the same shape as Home's, so a
// module that fills Home already knows how to fill Search

package com.mochyy.mochymusic.module

/** what Search asks a module */
data class SearchRequest @JvmOverloads constructor(
    /** what the person typed, trimmed and never empty */
    val query: String,
    /**
     * the filter the person tapped, null for none. The app's own filters are kinds of item
     * ([ItemKind]: "song", "album", "artist", "playlist", "video"); a module that can't filter
     * ignores it and the app keeps only the items of that kind
     */
    val chip: String? = null,
    /** null for the first part; else the cursor of the last answer, to get more */
    val cursor: String? = null,
)

/** a module that answers searches with shelves */
interface SearchModule : MochyModule {
    override val adds: Set<ModuleFeature> get() = setOf(ModuleFeature.Search)

    /** called off the main thread; Search waits a few seconds at most. empty shelves for no results */
    suspend fun search(request: SearchRequest): HomeResult
}

/**
 * A module that suggests what to search while the person types (roadmap 5b). Its own job, so a
 * module that searches doesn't have to suggest; the module api stays 3.
 */
interface SearchSuggestModule : MochyModule {
    /** called off the main thread for each pause in typing; a few words each, the best first */
    suspend fun suggestions(query: String): List<String>
}
