// the module api as json both ways, for the bridge; anything missing reads as its default, so an older or newer side still gets along

package com.mochyy.mochymusic.module.bridge

import com.mochyy.mochymusic.module.AccountState
import com.mochyy.mochymusic.module.DiagnosticStep
import com.mochyy.mochymusic.module.FieldKind
import com.mochyy.mochymusic.module.HomeRequest
import com.mochyy.mochymusic.module.SearchRequest
import com.mochyy.mochymusic.module.LibraryRequest
import com.mochyy.mochymusic.module.RadioRequest
import com.mochyy.mochymusic.module.RadioResult
import com.mochyy.mochymusic.module.HomeResult
import com.mochyy.mochymusic.module.HttpRequest
import com.mochyy.mochymusic.module.Item
import com.mochyy.mochymusic.module.ItemKind
import com.mochyy.mochymusic.module.ItemRef
import com.mochyy.mochymusic.module.ItemListModule
import com.mochyy.mochymusic.module.ItemProblem
import com.mochyy.mochymusic.module.ItemsAdded
import com.mochyy.mochymusic.module.LicenseServer
import com.mochyy.mochymusic.module.MatchedTrack
import com.mochyy.mochymusic.module.MochyModule
import com.mochyy.mochymusic.module.ModuleArt
import com.mochyy.mochymusic.module.ModuleChoice
import com.mochyy.mochymusic.module.ModuleField
import com.mochyy.mochymusic.module.ModuleFeature
import com.mochyy.mochymusic.module.ModuleInfo
import com.mochyy.mochymusic.module.ModuleItem
import com.mochyy.mochymusic.module.ModuleServer
import com.mochyy.mochymusic.module.PageHeader
import com.mochyy.mochymusic.module.PageResult
import com.mochyy.mochymusic.module.PlayableTrack
import com.mochyy.mochymusic.module.ResolveResult
import com.mochyy.mochymusic.module.ServerListModule
import com.mochyy.mochymusic.module.ServerProblem
import com.mochyy.mochymusic.module.Shelf
import com.mochyy.mochymusic.module.ShelfStyle
import com.mochyy.mochymusic.module.SignInSpec
import com.mochyy.mochymusic.module.SourceStream
import com.mochyy.mochymusic.module.StreamDrm
import com.mochyy.mochymusic.module.StreamFormat
import com.mochyy.mochymusic.module.StreamOption
import com.mochyy.mochymusic.module.TrackMetadata
import com.mochyy.mochymusic.module.TrackQuery
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import kotlin.io.encoding.Base64

internal object Wire {
    /** at most this many suggestions while typing, each at most this long */
    const val MaxSuggestions = 10
    const val MaxSuggestionChars = 100


    /** what a module says about itself once it's made */
    class About(
        val info: ModuleInfo,
        val adds: Set<ModuleFeature>,
        val signIn: SignInSpec?,
        val servers: Boolean,
        val items: Boolean,
        val itemsLabel: String,
        val itemsAbout: String,
        val icon: String? = null,
        val banner: String? = null,
    )

    val Empty = JsonObject(emptyMap())

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun parse(text: String): JsonElement = runCatching { json.parseToJsonElement(text) }.getOrDefault(JsonNull)

    fun objectOf(text: String): JsonObject = parse(text) as? JsonObject ?: Empty

    // ---- the module itself ----

    fun aboutToJson(module: MochyModule): JsonObject = buildJsonObject {
        put("info", infoToJson(module.info))
        put("adds", strings(module.adds.map { it.name }))
        module.signIn?.let { put("signIn", signInToJson(it)) }
        put("servers", module is ServerListModule)
        if (module is ItemListModule) {
            put("items", true)
            put("itemsLabel", module.itemsLabel)
            put("itemsAbout", module.itemsAbout)
        }
        if (module is ModuleArt) {
            put("icon", module.icon)
            put("banner", module.banner)
        }
    }

    fun aboutFrom(o: JsonObject) = About(
        info = infoFrom(o.obj("info")),
        adds = o.strings("adds").mapNotNull { enumOrNull<ModuleFeature>(it) }.toSet(),
        signIn = (o["signIn"] as? JsonObject)?.let(::signInFrom),
        servers = o.bool("servers"),
        items = o.bool("items"),
        itemsLabel = o.text("itemsLabel").orEmpty(),
        itemsAbout = o.text("itemsAbout").orEmpty(),
        icon = o.text("icon"),
        banner = o.text("banner"),
    )

    private fun infoToJson(info: ModuleInfo) = buildJsonObject {
        put("id", info.id)
        put("name", info.name)
        put("version", info.version)
        put("description", info.description)
        put("apiVersion", info.apiVersion)
        put("sourceUrl", info.sourceUrl)
        put("author", info.author)
    }

    // a module too old to say its api version reads as version 0, and mochy turns that away
    private fun infoFrom(o: JsonObject) = ModuleInfo(
        id = o.text("id").orEmpty(),
        name = o.text("name").orEmpty(),
        version = o.text("version").orEmpty(),
        description = o.text("description").orEmpty(),
        apiVersion = o.long("apiVersion")?.toInt() ?: 0,
        sourceUrl = o.text("sourceUrl"),
        author = o.text("author"),
    )

    private fun signInToJson(spec: SignInSpec) = buildJsonObject {
        put("startUrl", spec.startUrl)
        put("origins", strings(spec.origins))
        put("sessionOrigins", strings(spec.sessionOrigins))
        put("desktopSite", spec.desktopSite)
        put("title", spec.title)
        put("subtitle", spec.subtitle)
    }

    private fun signInFrom(o: JsonObject) = SignInSpec(
        startUrl = o.text("startUrl").orEmpty(),
        origins = o.strings("origins"),
        sessionOrigins = o.strings("sessionOrigins").toSet(),
        desktopSite = o.bool("desktopSite"),
        title = o.text("title").orEmpty(),
        subtitle = o.text("subtitle").orEmpty(),
    )

    fun accountToJson(state: AccountState) = buildJsonObject {
        when (state) {
            AccountState.SignedOut -> put("state", "signedOut")
            is AccountState.SignedIn -> {
                put("state", "signedIn")
                put("text", state.label)
            }
            is AccountState.Expired -> {
                put("state", "expired")
                put("text", state.reason)
            }
        }
    }

    fun accountFrom(element: JsonElement): AccountState {
        val o = element as? JsonObject ?: return AccountState.SignedOut
        val text = o.text("text").orEmpty()
        return when (o.text("state")) {
            "signedIn" -> AccountState.SignedIn(text)
            "expired" -> AccountState.Expired(text)
            else -> AccountState.SignedOut
        }
    }

    fun choicesToJson(choices: List<ModuleChoice>) = JsonArray(
        choices.map { choice ->
            buildJsonObject {
                put("id", choice.id)
                put("label", choice.label)
                put("options", JsonArray(choice.options.map { option ->
                    buildJsonObject {
                        put("id", option.id)
                        put("label", option.label)
                        put("description", option.description)
                    }
                }))
            }
        },
    )

    fun choicesFrom(element: JsonElement): List<ModuleChoice> = element.objects().map { o ->
        ModuleChoice(
            id = o.text("id").orEmpty(),
            label = o.text("label").orEmpty(),
            options = o["options"].objects().map { StreamOption(it.text("id").orEmpty(), it.text("label").orEmpty(), it.text("description").orEmpty()) },
        )
    }

    fun fieldsToJson(fields: List<ModuleField>) = JsonArray(
        fields.map { field ->
            buildJsonObject {
                put("id", field.id)
                put("label", field.label)
                put("kind", field.kind.name)
                put("default", field.default)
                put("hint", field.hint)
                put("description", field.description)
                put("options", JsonArray(field.options.map { option ->
                    buildJsonObject {
                        put("id", option.id)
                        put("label", option.label)
                        put("description", option.description)
                    }
                }))
            }
        },
    )

    // a kind this mochy doesn't know yet reads as a line to type in, the one every value fits
    fun fieldsFrom(element: JsonElement): List<ModuleField> = element.objects().mapNotNull { o ->
        val id = o.text("id")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
        ModuleField(
            id = id,
            label = o.text("label").orEmpty().ifBlank { id },
            kind = enumOrNull<FieldKind>(o.text("kind").orEmpty()) ?: FieldKind.Text,
            options = o["options"].objects().map { StreamOption(it.text("id").orEmpty(), it.text("label").orEmpty(), it.text("description").orEmpty()) },
            default = o.text("default").orEmpty(),
            hint = o.text("hint").orEmpty(),
            description = o.text("description").orEmpty(),
        )
    }

    fun metadataToJson(metadata: TrackMetadata?): JsonElement = if (metadata == null) JsonNull else buildJsonObject {
        put("album", metadata.album)
        put("releaseDate", metadata.releaseDate)
        put("genres", strings(metadata.genres))
        put("writers", strings(metadata.writers))
        put("producers", strings(metadata.producers))
        put("label", metadata.label)
        put("about", metadata.about)
        put("coverUrl", metadata.coverUrl)
        put("isrc", metadata.isrc)
    }

    fun metadataFrom(element: JsonElement): TrackMetadata? {
        val o = element as? JsonObject ?: return null
        return TrackMetadata(
            album = o.text("album"),
            releaseDate = o.text("releaseDate"),
            genres = o.strings("genres"),
            writers = o.strings("writers"),
            producers = o.strings("producers"),
            label = o.text("label"),
            about = o.text("about"),
            coverUrl = o.text("coverUrl"),
            isrc = o.text("isrc"),
        )
    }

    // ---- songs ----

    fun trackToJson(track: TrackQuery) = buildJsonObject {
        put("title", track.title)
        put("artists", strings(track.artists))
        put("album", track.album)
        put("durationMs", track.durationMs)
        put("isrc", track.isrc)
        put("videoId", track.videoId)
    }

    fun trackFrom(o: JsonObject) = TrackQuery(
        title = o.text("title").orEmpty(),
        artists = o.strings("artists"),
        album = o.text("album"),
        durationMs = o.long("durationMs"),
        isrc = o.text("isrc"),
        videoId = o.text("videoId"),
    )

    /** a stream's license server can't cross as json, so it goes as an id the module hands out and mochy asks back with */
    fun resultToJson(result: ResolveResult, licenseId: (LicenseServer) -> String) = buildJsonObject {
        when (result) {
            is ResolveResult.Found -> put("found", streamToJson(result.stream, licenseId))
            is ResolveResult.NotFound -> put("notFound", result.reason)
            is ResolveResult.Unavailable -> put("unavailable", result.reason)
        }
    }

    fun resultFrom(element: JsonElement, license: (String) -> LicenseServer): ResolveResult {
        val o = element as? JsonObject ?: return ResolveResult.Unavailable(NoAnswer)
        (o["found"] as? JsonObject)?.let { return ResolveResult.Found(streamFrom(it, license)) }
        o.text("notFound")?.let { return ResolveResult.NotFound(it) }
        return ResolveResult.Unavailable(o.text("unavailable") ?: NoAnswer)
    }

    private fun streamToJson(stream: SourceStream, licenseId: (LicenseServer) -> String) = buildJsonObject {
        put("url", stream.url)
        put("format", stream.format.name)
        put("headers", mapToJson(stream.headers))
        (stream.drm as? StreamDrm.Widevine)?.let { drm ->
            put("widevine", buildJsonObject {
                put("license", licenseId(drm.license))
                put("initData", strings(drm.initData.map { Base64.encode(it) }))
            })
        }
        put("sourceLabel", stream.sourceLabel)
        put("qualityLabel", stream.qualityLabel)
        put("matched", buildJsonObject {
            put("id", stream.matched.id)
            put("title", stream.matched.title)
            put("artist", stream.matched.artist)
            put("album", stream.matched.album)
            put("durationMs", stream.matched.durationMs)
            put("confidence", stream.matched.confidence)
        })
        put("codec", stream.codec)
        put("sampleRateHz", stream.sampleRateHz)
    }

    private fun streamFrom(o: JsonObject, license: (String) -> LicenseServer): SourceStream {
        val matched = o.obj("matched")
        val widevine = o["widevine"] as? JsonObject
        return SourceStream(
            url = o.text("url").orEmpty(),
            format = o.text("format")?.let { enumOrNull<StreamFormat>(it) } ?: StreamFormat.Progressive,
            headers = mapFrom(o["headers"]),
            drm = widevine?.let { StreamDrm.Widevine(license(it.text("license").orEmpty()), it.strings("initData").map { data -> Base64.decode(data) }) },
            sourceLabel = o.text("sourceLabel").orEmpty(),
            qualityLabel = o.text("qualityLabel").orEmpty(),
            matched = MatchedTrack(
                id = matched.text("id").orEmpty(),
                title = matched.text("title").orEmpty(),
                artist = matched.text("artist").orEmpty(),
                album = matched.text("album"),
                durationMs = matched.long("durationMs"),
                confidence = matched.text("confidence")?.toFloatOrNull() ?: 0f,
            ),
            codec = o.text("codec"),
            sampleRateHz = o.long("sampleRateHz")?.toInt(),
        )
    }

    fun stepToJson(step: DiagnosticStep) = buildJsonObject {
        put("name", step.name)
        put("ok", step.ok)
        put("detail", step.detail)
    }

    fun stepFrom(o: JsonObject) = DiagnosticStep(o.text("name").orEmpty(), (o["ok"] as? JsonPrimitive)?.booleanOrNull, o.text("detail").orEmpty())

    // ---- servers and items ----

    fun serversToJson(servers: List<ModuleServer>) = JsonArray(
        servers.map {
            buildJsonObject {
                put("url", it.url)
                put("name", it.name)
                put("builtIn", it.builtIn)
            }
        },
    )

    fun serversFrom(element: JsonElement) = element.objects().map { ModuleServer(it.text("url").orEmpty(), it.text("name").orEmpty(), it.bool("builtIn")) }

    // a problem a newer module knows and this mochy doesn't still reads as one
    fun serverProblemFrom(element: JsonElement): ServerProblem? =
        (element as? JsonPrimitive)?.contentOrNull?.let { enumOrNull<ServerProblem>(it) ?: ServerProblem.NotAServer }

    fun itemsToJson(items: List<ModuleItem>) = JsonArray(
        items.map {
            buildJsonObject {
                put("id", it.id)
                put("name", it.name)
                put("detail", it.detail)
                put("icon", it.icon)
                it.working?.let { working -> put("working", working) }
            }
        },
    )

    fun itemsFrom(element: JsonElement) = element.objects().map {
        ModuleItem(
            it.text("id").orEmpty(),
            it.text("name").orEmpty(),
            it.text("detail").orEmpty(),
            icon = it.text("icon"),
            working = (it["working"] as? JsonPrimitive)?.booleanOrNull,
        )
    }

    fun addedToJson(added: ItemsAdded) = buildJsonObject {
        when (added) {
            is ItemsAdded.Added -> put("added", strings(added.names))
            is ItemsAdded.Problem -> put("problem", added.problem.name)
        }
    }

    fun addedFrom(element: JsonElement): ItemsAdded {
        val o = element as? JsonObject ?: return ItemsAdded.Problem(ItemProblem.Broken)
        if (o["added"] is JsonArray) return ItemsAdded.Added(o.strings("added"))
        return ItemsAdded.Problem(o.text("problem")?.let { enumOrNull<ItemProblem>(it) } ?: ItemProblem.Broken)
    }

    // ---- what the module reaches through mochy ----

    fun requestToJson(request: HttpRequest) = buildJsonObject {
        put("url", request.url)
        put("method", request.method)
        put("headers", mapToJson(request.headers))
        put("contentType", request.contentType)
    }

    fun requestFrom(o: JsonObject, body: ByteArray?) = HttpRequest(
        url = o.text("url").orEmpty(),
        method = o.text("method") ?: "GET",
        headers = mapFrom(o["headers"]),
        body = body,
        contentType = o.text("contentType"),
    )

    // ---- Home, Pages and Play: tickets, items, shelves ----

    fun refToJson(ref: ItemRef) = buildJsonObject {
        put("moduleId", ref.moduleId)
        put("id", ref.id)
    }

    fun refFrom(o: JsonObject) = ItemRef(o.text("moduleId").orEmpty(), o.text("id").orEmpty())

    private fun refOrNull(element: JsonElement?): ItemRef? = (element as? JsonObject)?.let(::refFrom)

    fun itemToJson(item: Item) = buildJsonObject {
        put("ref", refToJson(item.ref))
        put("kind", item.kind)
        put("title", item.title)
        put("subtitle", item.subtitle)
        put("art", item.art)
        item.durationMs?.let { put("durationMs", it) }
        put("explicit", item.explicit)
        put("playable", item.playable)
        item.saved?.let { put("saved", it) }
    }

    fun itemFrom(o: JsonObject) = Item(
        ref = refFrom(o.obj("ref")),
        kind = o.text("kind") ?: ItemKind.SONG,
        title = o.text("title").orEmpty(),
        subtitle = o.text("subtitle"),
        art = o.text("art"),
        durationMs = o.long("durationMs"),
        explicit = o.bool("explicit"),
        playable = o.bool("playable"),
        saved = (o["saved"] as? JsonPrimitive)?.booleanOrNull,
    )

    fun itemList(items: List<Item>) = JsonArray(items.map(::itemToJson))

    fun itemsOf(element: JsonElement?) = element.objects().map(::itemFrom)

    fun refsToJson(refs: List<ItemRef>) = JsonArray(refs.map(::refToJson))

    fun refsFrom(element: JsonElement?) = element.objects().map(::refFrom)

    fun shelfToJson(shelf: Shelf) = buildJsonObject {
        put("id", shelf.id)
        put("title", shelf.title)
        put("items", itemList(shelf.items))
        put("style", shelf.style)
        put("subtitle", shelf.subtitle)
        shelf.more?.let { put("more", refToJson(it)) }
    }

    fun shelfFrom(o: JsonObject) = Shelf(
        id = o.text("id").orEmpty(),
        title = o.text("title").orEmpty(),
        items = itemsOf(o["items"]),
        style = o.text("style") ?: ShelfStyle.ROW,
        subtitle = o.text("subtitle"),
        more = refOrNull(o["more"]),
    )

    private fun shelfList(shelves: List<Shelf>) = JsonArray(shelves.map(::shelfToJson))

    private fun shelvesOf(element: JsonElement?) = element.objects().map(::shelfFrom)

    fun homeRequestToJson(request: HomeRequest) = buildJsonObject {
        put("chip", request.chip)
        put("cursor", request.cursor)
    }

    fun homeRequestFrom(o: JsonObject) = HomeRequest(o.text("chip"), o.text("cursor"))

    fun searchRequestToJson(request: SearchRequest) = buildJsonObject {
        put("query", request.query)
        put("chip", request.chip)
        put("cursor", request.cursor)
    }

    fun searchRequestFrom(o: JsonObject) = SearchRequest(o.text("query").orEmpty(), o.text("chip"), o.text("cursor"))

    fun libraryRequestToJson(request: LibraryRequest) = buildJsonObject {
        put("kind", request.kind)
        put("cursor", request.cursor)
    }

    fun libraryRequestFrom(o: JsonObject) = LibraryRequest(o.text("kind"), o.text("cursor"))

    fun radioRequestToJson(request: RadioRequest) = buildJsonObject {
        put("seed", trackToJson(request.seed))
        request.seedRef?.let { put("seedRef", refToJson(it)) }
        put("cursor", request.cursor)
    }

    fun radioRequestFrom(o: JsonObject) = RadioRequest(trackFrom(o.obj("seed")), refOrNull(o["seedRef"]), o.text("cursor"))

    fun radioResultToJson(result: RadioResult) = buildJsonObject {
        put("tracks", playableToJson(result.tracks))
        put("cursor", result.cursor)
    }

    /** a module that sent nothing usable has no more songs, never an error */
    fun radioResultFrom(element: JsonElement): RadioResult {
        val o = element as? JsonObject ?: return RadioResult(emptyList())
        return RadioResult(o["tracks"]?.let(::playableFrom).orEmpty(), o.text("cursor"))
    }

    fun homeResultToJson(result: HomeResult) = buildJsonObject {
        put("shelves", shelfList(result.shelves))
        put("chips", itemList(result.chips))
        put("cursor", result.cursor)
    }

    /** a module that sent nothing usable gave no shelves, never an error */
    fun homeResultFrom(element: JsonElement): HomeResult {
        val o = element as? JsonObject ?: return HomeResult(emptyList())
        return HomeResult(shelvesOf(o["shelves"]), itemsOf(o["chips"]), o.text("cursor"))
    }

    fun pageToJson(page: PageResult?): JsonElement = if (page == null) JsonNull else buildJsonObject {
        put("header", buildJsonObject {
            put("title", page.header.title)
            put("subtitle", page.header.subtitle)
            put("art", page.header.art)
            put("kind", page.header.kind)
            put("description", page.header.description)
            put("playable", page.header.playable)
            page.header.saved?.let { put("saved", it) }
            put("editable", page.header.editable)
            page.header.year?.let { put("year", it) }
            put("stats", page.header.stats)
            put("banner", page.header.banner)
        })
        put("shelves", shelfList(page.shelves))
        put("cursor", page.cursor)
    }

    fun pageFrom(element: JsonElement): PageResult? {
        val o = element as? JsonObject ?: return null
        val h = o.obj("header")
        val header = PageHeader(
            title = h.text("title").orEmpty(),
            subtitle = h.text("subtitle"),
            art = h.text("art"),
            kind = h.text("kind") ?: ItemKind.PLAYLIST,
            description = h.text("description"),
            playable = h.bool("playable"),
            saved = (h["saved"] as? JsonPrimitive)?.booleanOrNull,
            editable = h.bool("editable"),
            year = (h["year"] as? JsonPrimitive)?.intOrNull?.takeIf { it in 1..9999 },
            stats = h.text("stats")?.take(80),
            banner = h.text("banner"),
        )
        return PageResult(header, shelvesOf(o["shelves"]), o.text("cursor"))
    }

    fun playableToJson(tracks: List<PlayableTrack>) = JsonArray(
        tracks.map {
            buildJsonObject {
                put("item", itemToJson(it.item))
                put("track", trackToJson(it.track))
            }
        },
    )

    fun playableFrom(element: JsonElement) = element.objects().map { PlayableTrack(itemFrom(it.obj("item")), trackFrom(it.obj("track"))) }

    fun mapToJson(map: Map<String, String>) = JsonObject(map.mapValues { JsonPrimitive(it.value) })

    fun mapFrom(element: JsonElement?): Map<String, String> =
        (element as? JsonObject)?.mapNotNull { (key, value) -> (value as? JsonPrimitive)?.contentOrNull?.let { key to it } }?.toMap().orEmpty()

    fun JsonObject.text(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull

    fun JsonObject.obj(key: String): JsonObject = this[key] as? JsonObject ?: Empty

    private fun JsonObject.long(key: String): Long? = (this[key] as? JsonPrimitive)?.longOrNull

    fun JsonObject.bool(key: String): Boolean = (this[key] as? JsonPrimitive)?.booleanOrNull == true

    private fun JsonObject.strings(key: String): List<String> = (this[key] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }.orEmpty()

    private fun JsonElement?.objects(): List<JsonObject> = (this as? JsonArray)?.filterIsInstance<JsonObject>().orEmpty()

    private fun strings(values: Iterable<String>) = JsonArray(values.map(::JsonPrimitive))

    private inline fun <reified T : Enum<T>> enumOrNull(name: String): T? = enumValues<T>().firstOrNull { it.name == name }

    private const val NoAnswer = "The module gave no answer"
}
