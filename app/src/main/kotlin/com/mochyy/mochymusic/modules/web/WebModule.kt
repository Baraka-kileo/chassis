// a module added from a link: a service that answers search, stream, lyrics and song facts over plain http, no code of its own runs in mochy

package com.mochyy.mochymusic.modules.web

import android.content.res.Resources
import com.mochyy.mochymusic.R
import com.mochyy.mochymusic.module.AccountState
import com.mochyy.mochymusic.module.SignInSpec
import com.mochyy.mochymusic.module.CatalogTrack
import com.mochyy.mochymusic.module.DiagnosticStep
import com.mochyy.mochymusic.module.HomeModule
import com.mochyy.mochymusic.module.HomeRequest
import com.mochyy.mochymusic.module.HomeResult
import com.mochyy.mochymusic.module.HttpRequest
import com.mochyy.mochymusic.module.ItemRef
import com.mochyy.mochymusic.module.PageModule
import com.mochyy.mochymusic.module.PageResult
import com.mochyy.mochymusic.module.SearchModule
import com.mochyy.mochymusic.module.SearchSuggestModule
import com.mochyy.mochymusic.module.LibraryModule
import com.mochyy.mochymusic.module.LibraryEditModule
import com.mochyy.mochymusic.module.Item
import com.mochyy.mochymusic.module.LibraryRequest
import com.mochyy.mochymusic.module.RadioModule
import com.mochyy.mochymusic.module.RadioRequest
import com.mochyy.mochymusic.module.RadioResult
import com.mochyy.mochymusic.module.SearchRequest
import com.mochyy.mochymusic.module.PlayModule
import com.mochyy.mochymusic.module.PlayableTrack
import com.mochyy.mochymusic.module.bridge.BlockJson
import com.mochyy.mochymusic.module.LookModule
import com.mochyy.mochymusic.module.LyricsModule
import com.mochyy.mochymusic.module.MatchedTrack
import com.mochyy.mochymusic.module.MetadataModule
import com.mochyy.mochymusic.module.ModuleArt
import com.mochyy.mochymusic.module.ModuleChoice
import com.mochyy.mochymusic.module.ModuleField
import com.mochyy.mochymusic.module.ModuleFields
import com.mochyy.mochymusic.module.ModuleFeature
import com.mochyy.mochymusic.module.ModuleHost
import com.mochyy.mochymusic.module.ModuleInfo
import com.mochyy.mochymusic.module.NO_ACCOUNT_LABEL
import com.mochyy.mochymusic.module.ResolveResult
import com.mochyy.mochymusic.module.SourceModule
import com.mochyy.mochymusic.module.SourceStream
import com.mochyy.mochymusic.module.StreamFormat
import com.mochyy.mochymusic.module.StreamOption
import com.mochyy.mochymusic.module.TrackMatcher
import com.mochyy.mochymusic.module.TrackMetadata
import com.mochyy.mochymusic.module.TrackQuery
import com.mochyy.mochymusic.modules.DeviceDecoders
import com.mochyy.mochymusic.modules.security.ModuleUrlGuard
import com.mochyy.mochymusic.modules.skin.ModuleSkin
import com.mochyy.mochymusic.modules.skin.SkinGlass
import com.mochyy.mochymusic.modules.skin.SkinParser
import com.mochyy.mochymusic.modules.skin.SkinSource
import com.mochyy.mochymusic.modules.skin.appliedLook
import com.mochyy.mochymusic.module.script.ScriptEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import java.io.File
import java.net.URI
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap

internal class WebModule(
    val base: String,
    private val manifest: WebModuleManifest,
    private val resources: Resources,
    // the pictures and fonts a zip brought, when it came as one
    files: File? = null,
) : SourceModule, LyricsModule, LookModule, MetadataModule, ModuleArt, ModuleFields, SkinSource, FieldRanges,
    HomeModule, PageModule, PlayModule, SearchModule, SearchSuggestModule, LibraryModule, RadioModule, LibraryEditModule {

    private val siteName = runCatching { URI(base).host }.getOrNull().orEmpty()

    override val info = ModuleInfo(
        id = WebModuleManifest.idFor(base, manifest),
        name = manifest.name.ifBlank { siteName },
        version = manifest.version.ifBlank { "1" },
        description = manifest.description.ifBlank { "Added from $siteName" },
        apiVersion = manifest.contractVersion,
        author = manifest.author,
    )

    override val skin: ModuleSkin? = SkinParser.parse(
        info.id, info.name, manifest.player, manifest.font, manifest.pages, files, base,
        manifest.actions, manifest.glass, manifest.players, manifest.bar, manifest.mini,
        floating = manifest.floating, background = manifest.background, appBackground = manifest.appBackground,
        sheet = manifest.sheet, menu = manifest.menu, sheets = manifest.sheets, templates = manifest.templates,
    )

    override val icon: String? = resolveModuleArt(manifest.icon, files, base)

    override val banner: String? = resolveModuleArt(manifest.banner, files, base)

    override val adds: Set<ModuleFeature> = buildSet {
        if (manifest.playsSongs) add(ModuleFeature.AudioSource)
        if (manifest.hasLyrics) add(ModuleFeature.Lyrics)
        if (manifest.hasMetadata) add(ModuleFeature.Metadata)
        if (manifest.hasHome) add(ModuleFeature.Home)
        if (manifest.hasFind) add(ModuleFeature.Search)
        if (manifest.hasLibrary) add(ModuleFeature.Library)
        if (manifest.hasRadio) add(ModuleFeature.Radio)
        if (manifest.hasEdits) add(ModuleFeature.LibraryEdits)
        if (manifest.hasPages) add(ModuleFeature.Pages)
        if (manifest.hasTracks) add(ModuleFeature.Play)
        if (manifest.look.isNotEmpty() || skin != null || manifest.settings.any { it.changesLook }) add(ModuleFeature.Look)
    }

    // quality and atmos are the stream and mix choices for a module that plays songs, everything else is a field on its page
    private val settings = ManifestSettings(manifest, skip = if (manifest.playsSongs) setOf(QualityKey, AtmosKey) else emptySet())

    override val fields: List<ModuleField> get() = settings.fields

    override val ranges: Map<String, FieldRange> get() = settings.ranges

    override fun onFields(values: Map<String, String>) {
        settings.values = values
    }

    // the base look with whatever the picked settings lay over it, worked out again each time since a pick can change it
    override val look: Map<String, String> get() = appliedLook(settings.look(manifest.lookValues), skin)

    override val glass: SkinGlass? get() = settings.glass(skin?.glass)

    // read from resources each time so the chips follow the app's language
    override val choices: List<ModuleChoice>
        get() = if (ModuleFeature.AudioSource !in adds) emptyList() else listOf(
            ModuleChoice(
                ChoiceQuality, resources.getString(R.string.quality_module_stream),
                listOf(
                    option(OptionLossless, R.string.web_quality_lossless, R.string.web_quality_lossless_detail),
                    option(OptionHiRes, R.string.web_quality_hires, R.string.web_quality_hires_detail),
                    option(OptionHigh, R.string.web_quality_high, R.string.web_quality_high_detail),
                    option(OptionLow, R.string.web_quality_low, R.string.web_quality_low_detail),
                ),
            ),
            ModuleChoice(
                ChoiceMix, resources.getString(R.string.web_mix),
                listOf(
                    option(OptionStereo, R.string.web_mix_stereo, R.string.web_mix_stereo_detail),
                    option(OptionAtmos, R.string.web_mix_atmos, R.string.web_mix_atmos_detail),
                ),
            ),
        )

    private fun option(id: String, label: Int, detail: Int) = StreamOption(id, resources.getString(label), resources.getString(detail))

    private lateinit var host: ModuleHost
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val matches = ConcurrentHashMap<String, CatalogTrack>()
    private val misses = ConcurrentHashMap<String, Long>()

    // a search answer may already carry each song's stream, then there's no second request; keyed by what was asked too
    private val directStreams = ConcurrentHashMap<String, String>()

    // the songs that are an atmos mix, tidal lists those as songs of their own
    private val atmosRows = ConcurrentHashMap.newKeySet<String>()

    override fun attach(host: ModuleHost) {
        this.host = host
    }

    // ---- account: a module may ask for a sign-in; the headers it names go along with its own requests ----

    override val signIn: SignInSpec? = manifest.signIn?.spec(info.name)
    private val signInHeaders: List<String> = if (signIn == null) emptyList() else manifest.signIn?.headerNames.orEmpty()

    private fun signedHeaders(): Map<String, String> {
        if (signInHeaders.isEmpty() || !::host.isInitialized) return emptyMap()
        return signInHeaders.mapNotNull { name -> host.storage.get(SignInKey + name)?.let { name to it } }.toMap()
    }

    private val signedIn: Boolean get() = signInHeaders.isNotEmpty() && signedHeaders().size == signInHeaders.size

    // what goes with every request to the module's own server: the account's headers once it's signed in
    private val headers: Map<String, String> get() = BaseHeaders + signedHeaders()

    override fun onSignInHeader(name: String, value: String, url: String): Boolean {
        val key = name.trim().lowercase()
        val kept = value.trim()
        if (key !in signInHeaders || kept.isEmpty() || kept.length > MaxSignInChars || kept.any { it == '\r' || it == '\n' }) return signedIn
        host.storage.set(SignInKey + key, kept)
        return signedIn
    }

    override fun accountState(): AccountState {
        if (signInHeaders.isNotEmpty() && !signedIn) return AccountState.SignedOut
        val label = if (signInHeaders.isEmpty()) NO_ACCOUNT_LABEL else "Signed in"
        val reason = host.storage.get("unreachable") ?: return AccountState.SignedIn(label)
        val markedAt = host.storage.get("unreachable_at")?.toLongOrNull() ?: 0L
        return if (System.currentTimeMillis() - markedAt < UnreachableRetryMs) AccountState.Expired(reason) else AccountState.SignedIn(label)
    }

    override suspend fun verifyAccount(): AccountState {
        if (signInHeaders.isNotEmpty() && !signedIn) return AccountState.SignedOut
        // a script module has no server to ask; it's in once the headers are kept
        if (manifest.scriptPath != null) return accountState()
        val response = runCatching { host.http(HttpRequest("$base/manifest.json", headers = headers)) }.getOrNull()
        return if (response?.ok == true) {
            host.storage.set("unreachable", null)
            AccountState.SignedIn(if (signInHeaders.isEmpty()) "$NO_ACCOUNT_LABEL · $siteName answers" else "Signed in · $siteName answers")
        } else {
            val reason = "$siteName didn't answer (${response?.code ?: "offline"})"
            markUnreachable(reason)
            AccountState.Expired(reason)
        }
    }

    override fun signOut() {
        if (::host.isInitialized) signInHeaders.forEach { host.storage.set(SignInKey + it, null) }
        matches.clear()
        misses.clear()
    }

    // ---- songs ----------------------------------------------------------------------------------

    override suspend fun resolve(track: TrackQuery, picks: Map<String, String>): ResolveResult = diagnose(track, picks) {}

    override suspend fun diagnose(track: TrackQuery, picks: Map<String, String>, report: (DiagnosticStep) -> Unit): ResolveResult {
        if (ModuleFeature.AudioSource !in adds) return ResolveResult.Unavailable("${info.name} doesn't play songs")
        val tier = picks[ChoiceQuality]?.takeIf { it in TidalNames } ?: OptionLossless
        // the atmos mix only when this phone can decode it, otherwise the stereo one plays instead of silence
        val atmos = picks[ChoiceMix] == OptionAtmos && DeviceDecoders.canPlay(AtmosCodec)
        val asked = "$tier|$atmos"
        val key = "${track.title}|${track.artists.joinToString(",")}|$asked"
        val missedAt = misses[key]
        if (missedAt != null && System.currentTimeMillis() - missedAt < MissMemoryMs) {
            report(DiagnosticStep("Find the song", false, "Not on ${info.name}"))
            return ResolveResult.NotFound("Not on ${info.name}")
        }

        report(DiagnosticStep("Find the song", null, "Searching ${info.name}…"))
        val found = matches[key] ?: run {
            val query = "${track.artists.firstOrNull().orEmpty()} ${TrackMatcher.core(track.title)}".trim()
            val response = runCatching { host.http(HttpRequest("$base/search?q=${enc(query)}&${paramsFor(tier, atmos)}", headers = headers)) }.getOrElse {
                report(DiagnosticStep("Find the song", false, "$siteName didn't answer"))
                markUnreachable("$siteName didn't answer")
                return ResolveResult.Unavailable("$siteName didn't answer")
            }
            if (!response.ok) {
                report(DiagnosticStep("Find the song", false, "$siteName answered ${response.code}"))
                return ResolveResult.Unavailable("$siteName answered ${response.code}")
            }
            host.storage.set("unreachable", null)
            val best = pick(TrackMatcher.ranked(track, tracksIn(response.text, asked)), atmos)
            if (best == null) {
                misses[key] = System.currentTimeMillis()
                report(DiagnosticStep("Find the song", false, "No matching recording of “${track.title}”"))
                return ResolveResult.NotFound("No matching recording on ${info.name}")
            }
            matches[key] = best
            best
        }
        report(DiagnosticStep("Find the song", true, "${found.title} · ${found.artist}"))

        report(DiagnosticStep("Stream", null, "Asking for the stream…"))
        val asTiered = streamFor(found, tier, atmos)
        // a 192 khz master this phone can't decode would be passed over, the same song in cd quality is the better answer
        val stream = if (asTiered != null && tier == OptionHiRes && !DeviceDecoders.canPlay(asTiered)) {
            streamFor(found, OptionLossless, atmos) ?: asTiered
        } else {
            asTiered
        }
        if (stream == null) {
            report(DiagnosticStep("Stream", false, "$siteName gave no stream Mochy can play"))
            return ResolveResult.Unavailable("$siteName gave no stream Mochy can play")
        }
        report(DiagnosticStep("Stream", true, stream.qualityLabel))
        return ResolveResult.Found(
            stream.copy(
                matched = MatchedTrack(
                    id = found.id,
                    title = found.title,
                    artist = found.artist,
                    album = found.album,
                    durationMs = found.durationMs,
                    confidence = TrackMatcher.score(track, found),
                ),
            ),
        )
    }

    // tidal lists the atmos mix as its own song: take it when atmos is wanted, keep to the stereo one otherwise
    private fun pick(ranked: List<TrackMatcher.Scored>, atmos: Boolean): CatalogTrack? {
        val (immersive, stereo) = ranked.partition { it.track.id in atmosRows }
        val preferred = if (atmos) immersive + stereo else stereo + immersive
        return preferred.firstOrNull()?.track
    }

    // the service's own settings as people set them (or their defaults), then the picked quality and mix in the words the service declared for them
    private fun paramsFor(tier: String, atmos: Boolean): String {
        val params = LinkedHashMap<String, String>()
        manifest.settings.forEach { setting -> setting.defaultValue?.takeIf { setting.key.isNotBlank() }?.let { params[setting.key] = it } }
        params.putAll(settings.current().filterValues { it.isNotEmpty() })
        params[manifest.setting(QualityKey)?.key ?: QualityKey] = qualityValue(tier)
        val atmosKey = manifest.setting(AtmosKey)?.key ?: AtmosKey
        val mix = atmosValue(atmos)
        if (mix != null) params[atmosKey] = mix else params.remove(atmosKey)
        return params.entries.joinToString("&") { (key, value) -> "${enc(key)}=${enc(value)}" }
    }

    // the declared option nearest the picked quality; a service that declares none gets tidal's names, which most of them use
    private fun qualityValue(tier: String): String {
        val setting = manifest.setting(QualityKey)
        val offered = setting?.values.orEmpty()
        if (offered.isEmpty()) return TidalNames.getValue(tier)
        val hiRes = offered.filter { HiResWords.containsMatchIn(it) }
        val lossless = offered.filter { LosslessWords.containsMatchIn(it) && it !in hiRes }
        val lossy = offered.filter { it !in hiRes && it !in lossless }
        val high = lossy.firstOrNull { HighWords.containsMatchIn(it) }
        return when (tier) {
            OptionHiRes -> hiRes.firstOrNull() ?: lossless.firstOrNull()
            OptionLossless -> lossless.firstOrNull() ?: hiRes.firstOrNull()
            OptionLow -> lossy.firstOrNull { LowWords.containsMatchIn(it) } ?: high
            else -> high ?: lossy.firstOrNull()
        } ?: setting?.defaultValue ?: offered.first()
    }

    // the atmos switch in the service's own words; a service with no such switch only hears about atmos when it's wanted
    private fun atmosValue(atmos: Boolean): String? {
        val setting = manifest.setting(AtmosKey)
        val offered = setting?.values.orEmpty()
        return when {
            atmos -> offered.firstOrNull { AtmosOnWords.matches(it) } ?: "auto"
            setting != null -> offered.firstOrNull { AtmosOffWords.matches(it) } ?: "0"
            else -> null
        }
    }

    private fun tracksIn(text: String, asked: String): List<CatalogTrack> {
        val root = runCatching { json.parseToJsonElement(text) as? JsonObject }.getOrNull() ?: return emptyList()
        val tracks = root["tracks"] as? JsonArray ?: return emptyList()
        return tracks.mapNotNull { element ->
            val t = element as? JsonObject ?: return@mapNotNull null
            val id = t.string("id") ?: return@mapNotNull null
            // seconds, though a few services send milliseconds
            val duration = (t["duration"] as? JsonPrimitive)?.doubleOrNull?.let { if (it > 10_000) it.toLong() else (it * 1000).toLong() }
            CatalogTrack(
                id = id,
                title = t.string("title") ?: return@mapNotNull null,
                artist = t.string("artist").orEmpty(),
                album = t.string("album"),
                durationMs = duration,
                isrc = t.string("isrc"),
            ).also { track ->
                t.string("streamURL")?.let { directStreams["$asked|${track.id}"] = it }
                if (t.marksAtmos()) atmosRows += track.id
            }
        }
    }

    private fun streamFor(track: CatalogTrack, tier: String, atmos: Boolean): SourceStream? {
        val rowIsAtmos = track.id in atmosRows
        directStreams["$tier|$atmos|${track.id}"]?.let { url -> return streamOf(url, JsonObject(emptyMap()), rowIsAtmos) }
        val response = runCatching { host.http(HttpRequest("$base/stream/${enc(track.id)}?${paramsFor(tier, atmos)}", headers = headers)) }.getOrNull()
        if (response == null || !response.ok) return null
        val answer = runCatching { json.parseToJsonElement(response.text) as? JsonObject }.getOrNull() ?: return null
        if ((answer["encrypted"] as? JsonPrimitive)?.let { it.booleanOrNull ?: (it.contentOrNull !in setOf(null, "", "false", "none")) } == true) return null
        val url = answer.string("url")?.takeIf { ModuleUrlGuard.isSafeRemoteUrl(it) } ?: return null
        return streamOf(url, answer, rowIsAtmos)
    }

    private fun streamOf(url: String, answer: JsonObject, rowIsAtmos: Boolean): SourceStream {
        val stated = listOfNotNull(answer.string("manifest"), answer.string("mediaType"), answer.string("format")).joinToString(" ").lowercase()
        val format = when {
            "hls" in stated || "m3u8" in stated || ".m3u8" in url -> StreamFormat.Hls
            "dash" in stated || "mpd" in stated || ".mpd" in url -> StreamFormat.Dash
            else -> StreamFormat.Progressive
        }
        val named = codecName(answer.string("codec") ?: answer.string("fileCodec") ?: answer.string("format") ?: url.substringBefore('?').substringAfterLast('.', ""))
        // an atmos dash stream often names no codec at all, only its mix says what it is
        val codec = if ((rowIsAtmos || answer.marksAtmos()) && (named == null || named == "E-AC-3")) AtmosCodec else named
        // some services only write "24-bit 96 kHz" in their quality text, and the decoder check needs the rate
        val qualityText = listOfNotNull(answer.string("quality"), answer.string("streamQuality"), answer.string("audioQuality")).joinToString(" ")
        val rate = (answer["sampleRate"] as? JsonPrimitive)?.doubleOrNull?.let { if (it < 1000) (it * 1000).toInt() else it.toInt() }
            ?: KhzLabel.find(qualityText)?.groupValues?.get(1)?.toDoubleOrNull()?.let { (it * 1000).toInt() }
        val bits = (answer["bitDepth"] as? JsonPrimitive)?.doubleOrNull?.toInt()
            ?: BitsLabel.find(qualityText)?.groupValues?.get(1)?.toIntOrNull()
        val quality = listOfNotNull(answer.string("quality"), answer.string("audioQuality")).firstOrNull { it.isNotBlank() }
        val label = quality ?: listOfNotNull(codec, bits?.let { "$it-bit" }, rate?.let { "${it / 1000.0} kHz".replace(".0 ", " ") }).joinToString(" · ").ifEmpty { "Stream" }
        return SourceStream(
            url = url,
            format = format,
            sourceLabel = info.name,
            qualityLabel = label,
            codec = codec,
            sampleRateHz = rate,
            matched = MatchedTrack("", "", "", null, null, 0f),
        )
    }

    private fun codecName(raw: String): String? = when (raw.lowercase().trim()) {
        "flac" -> "FLAC"
        "alac" -> "ALAC"
        "aac", "mp4a", "m4a", "mp4" -> "AAC"
        "opus", "webm" -> "Opus"
        "mp3", "mpeg" -> "MP3"
        // the player's badge names, so the decoder check and the badge read the same word
        "eac3-joc", "eac3_joc", "ec3-joc", "ec+3", "atmos" -> AtmosCodec
        "eac3", "ec-3", "e-ac-3" -> "E-AC-3"
        "ac3", "ac-3" -> "AC-3"
        else -> null
    }

    // atmos shows up in a flag, a mix list, or a quality name, depending on the service and on row or stream
    private fun JsonObject.marksAtmos(): Boolean {
        if ((this["atmos"] as? JsonPrimitive)?.booleanOrNull == true) return true
        val modes = (this["audioModes"] as? JsonArray)?.joinToString(" ") { (it as? JsonPrimitive)?.contentOrNull.orEmpty() }
        val text = listOfNotNull(string("audioMode"), modes, string("audioQuality"), string("quality"), string("streamQuality"), string("codec"), string("format"))
        return AtmosWords.containsMatchIn(text.joinToString(" "))
    }

    // ---- lyrics ---------------------------------------------------------------------------------

    override suspend fun lyrics(track: TrackQuery): String? {
        if (ModuleFeature.Lyrics !in adds) return null
        val response = runCatching { host.http(HttpRequest("$base/lyrics?${songParams(track)}", headers = headers)) }.getOrNull()
        if (response == null || !response.ok) return null
        val answer = runCatching { json.parseToJsonElement(response.text) as? JsonObject }.getOrNull()
            ?: return response.text.takeIf { it.isNotBlank() && !it.trimStart().startsWith("{") }
        // timed lyrics first, plain ones when that's all there is
        return listOf("syncedLyrics", "lrc", "lyrics", "plainLyrics").firstNotNullOfOrNull { answer.string(it)?.takeIf(String::isNotBlank) }
    }

    // ---- Home, pages and songs (chassis blocks) -----------------------------------------------------
    // the same JSON as a zip's own code (BlockJson); a ticket is a path, so a folder of plain JSON
    // files on any static host works: home, page/<id>, tracks/<id>. a module with a "script" answers
    // the same calls on the phone instead (modules/script), with the same JSON

    override suspend fun home(request: HomeRequest): HomeResult {
        if (ModuleFeature.Home !in adds) return HomeResult(emptyList())
        val text = answer(
            "home", "home",
            listOfNotNull(request.cursor?.let { "cursor" to it }, request.chip?.let { "chip" to it }),
        ) ?: return HomeResult(emptyList())
        return BlockJson.home(text, info.id, ::safeArt)
    }

    override suspend fun search(request: SearchRequest): HomeResult {
        if (ModuleFeature.Search !in adds) return HomeResult(emptyList())
        // the same answer as home: shelves, and if it has them chips and a cursor
        val text = answer(
            "find", "find",
            listOfNotNull("q" to request.query, request.cursor?.let { "cursor" to it }, request.chip?.let { "chip" to it }),
        ) ?: return HomeResult(emptyList())
        return BlockJson.home(text, info.id, ::safeArt)
    }

    // what to search while the person types: suggest?q= → {"suggestions": [...]}
    override suspend fun suggestions(query: String): List<String> {
        if (!manifest.hasSuggest) return emptyList()
        val text = answer("suggest", "suggest", listOf("q" to query)) ?: return emptyList()
        return BlockJson.suggestions(text)
    }

    override suspend fun library(request: LibraryRequest): HomeResult {
        if (ModuleFeature.Library !in adds) return HomeResult(emptyList())
        val text = answer(
            "library", "library",
            listOfNotNull(request.kind?.let { "kind" to it }, request.cursor?.let { "cursor" to it }),
        ) ?: return HomeResult(emptyList())
        return BlockJson.home(text, info.id, ::safeArt)
    }

    override suspend fun radio(request: RadioRequest): RadioResult {
        if (ModuleFeature.Radio !in adds) return RadioResult(emptyList())
        val seed = request.seed
        val params = listOfNotNull(
            "title" to seed.title,
            "artist" to seed.artists.joinToString(", "),
            seed.album?.let { "album" to it },
            seed.isrc?.let { "isrc" to it },
            seed.durationMs?.let { "duration" to (it / 1000).toString() },
            // the module's own ticket for the seed, only when it's this module's
            request.seedRef?.takeIf { it.moduleId == info.id }?.let { "id" to it.id },
            request.cursor?.let { "cursor" to it },
        )
        val text = answer("radio", "radio", params) ?: return RadioResult(emptyList())
        return BlockJson.radio(text, info.id, ::safeArt)
    }

    override suspend fun page(ref: ItemRef, cursor: String?): PageResult? {
        if (ModuleFeature.Pages !in adds) return null
        val text = answer("page", "page/${enc(ref.id)}", listOfNotNull("id" to ref.id, cursor?.let { "cursor" to it }), inPath = "id") ?: return null
        return BlockJson.page(text, info.id, ::safeArt)
    }

    override suspend fun tracks(ref: ItemRef): List<PlayableTrack> {
        if (ModuleFeature.Play !in adds) return emptyList()
        val text = answer("tracks", "tracks/${enc(ref.id)}", listOf("id" to ref.id), inPath = "id") ?: return emptyList()
        return BlockJson.tracks(text, info.id, ::safeArt)
    }

    // ---- library edits: one call, "edit", with an action ----------------------------------------------
    // a script's edit(request), or POST <base>/edit with the same JSON. the answer is {"ok": true},
    // {"ok": true, "id": "<new playlist>"} for create, and {"items": [...]} for playlists. only this
    // module's own tickets are ever sent to it

    override suspend fun save(ref: ItemRef, kind: String, saved: Boolean): Boolean =
        own(ref) && ok(edit(if (saved) "save" else "unsave", "id" to JsonPrimitive(ref.id), "kind" to JsonPrimitive(kind)))

    override suspend fun playlists(): List<Item> {
        if (ModuleFeature.LibraryEdits !in adds) return emptyList()
        val text = editText("playlists") ?: return emptyList()
        return BlockJson.items(text, info.id, ::safeArt)
    }

    override suspend fun addToPlaylist(playlist: ItemRef, songs: List<ItemRef>): Boolean =
        own(playlist) && ok(edit("add", "playlist" to JsonPrimitive(playlist.id), "ids" to ids(songs)))

    override suspend fun removeFromPlaylist(playlist: ItemRef, songs: List<ItemRef>): Boolean =
        own(playlist) && ok(edit("remove", "playlist" to JsonPrimitive(playlist.id), "ids" to ids(songs)))

    override suspend fun createPlaylist(title: String, songs: List<ItemRef>): ItemRef? {
        val answer = edit("create", "title" to JsonPrimitive(title), "ids" to ids(songs))?.takeIf(::ok) ?: return null
        return answer.string("id")?.takeIf { it.isNotBlank() }?.let { ItemRef(info.id, it) }
    }

    override suspend fun renamePlaylist(playlist: ItemRef, title: String): Boolean =
        own(playlist) && ok(edit("rename", "playlist" to JsonPrimitive(playlist.id), "title" to JsonPrimitive(title)))

    override suspend fun deletePlaylist(playlist: ItemRef): Boolean =
        own(playlist) && ok(edit("delete", "playlist" to JsonPrimitive(playlist.id)))

    private fun own(ref: ItemRef) = ModuleFeature.LibraryEdits in adds && ref.moduleId == info.id

    private fun ids(refs: List<ItemRef>) = JsonArray(refs.filter { it.moduleId == info.id }.map { JsonPrimitive(it.id) })

    private fun ok(answer: JsonObject?) = (answer?.get("ok") as? JsonPrimitive)?.booleanOrNull == true

    private suspend fun edit(action: String, vararg fields: Pair<String, JsonElement>): JsonObject? =
        editText(action, *fields)?.let { text -> runCatching { json.parseToJsonElement(text) as? JsonObject }.getOrNull() }

    private suspend fun editText(action: String, vararg fields: Pair<String, JsonElement>): String? {
        val request = JsonObject(mapOf("action" to JsonPrimitive(action)) + fields)
        if (manifest.scriptPath != null) return script()?.call("edit", request)
        return withContext(Dispatchers.IO) {
            val query = settings.current().mapNotNull { (key, value) -> value.takeIf { it.isNotEmpty() }?.let { "${enc(key)}=${enc(it)}" } }.joinToString("&")
            val url = "$base/edit" + if (query.isEmpty()) "" else "?$query"
            val body = request.toString().encodeToByteArray()
            runCatching { host.http(HttpRequest(url, method = "POST", headers = headers, body = body, contentType = "application/json")) }
                .getOrNull()?.takeIf { it.ok }?.text
        }
    }

    // one call's answer as JSON text, null when there's none. a script gets [params] as one object
    // ({ q, cursor, … }); a web module gets them as a query string, except [inPath], already in [path]
    private suspend fun answer(call: String, path: String, params: List<Pair<String, String>>, inPath: String? = null): String? {
        if (manifest.scriptPath != null) {
            val script = script() ?: return null
            return script.call(call, JsonObject(params.associate { (key, value) -> key to JsonPrimitive(value) }))
        }
        return getText(path, params.filter { it.first != inPath }.map { (key, value) -> "${enc(key)}=${enc(value)}" })
    }

    // the answer's text, with the module's settings as query parameters like every other call; null when it didn't answer
    private fun getText(path: String, params: List<String>): String? {
        val query = (params + settings.current().mapNotNull { (key, value) -> value.takeIf { it.isNotEmpty() }?.let { "${enc(key)}=${enc(it)}" } })
            .joinToString("&")
        val url = "$base/$path" + if (query.isEmpty()) "" else "?$query"
        val response = runCatching { host.http(HttpRequest(url, headers = headers)) }.getOrNull()
        return response?.takeIf { it.ok }?.text
    }

    // ---- the script source ------------------------------------------------------------------------
    // the script is read once per app run: from the zip's files, or downloaded from next to the
    // manifest and kept in the module's folder, so it still works offline. a failed read tries again
    // on the next call

    private val files: File? = files
    private val scriptLock = Mutex()

    @Volatile
    private var engine: ScriptEngine? = null

    private suspend fun script(): ScriptEngine? = engine ?: scriptLock.withLock {
        engine ?: withContext(Dispatchers.IO) { readScript() }?.let { source ->
            ScriptEngine(source, host = { if (::host.isInitialized) host else null }, settings = { settings.current() })
        }?.also { engine = it }
    }

    private fun readScript(): String? {
        val path = manifest.scriptPath ?: return null
        files?.let { folder ->
            val file = File(folder, path)
            if (file.isFile && file.length() <= MaxScriptBytes) return runCatching { file.readText() }.getOrNull()
        }
        if (!::host.isInitialized) return null
        val kept = File(host.folder, "script.js")
        val fresh = runCatching { host.http(HttpRequest("$base/$path", headers = mapOf("User-Agent" to "Mochy"))) }.getOrNull()
            ?.takeIf { it.ok && it.body.size <= MaxScriptBytes }?.text
        if (fresh != null) {
            runCatching { kept.writeText(fresh) }
            return fresh
        }
        return kept.takeIf { it.isFile }?.let { runCatching { it.readText() }.getOrNull() }
    }

    // a picture only from a safe web address, the same rule as a song's cover
    private fun safeArt(link: String?): String? = link?.takeIf { ModuleUrlGuard.isSafeRemoteUrl(it) }

    // ---- song facts -----------------------------------------------------------------------------

    override suspend fun metadata(track: TrackQuery): TrackMetadata? {
        if (ModuleFeature.Metadata !in adds) return null
        val response = runCatching { host.http(HttpRequest("$base/metadata?${songParams(track)}", headers = headers)) }.getOrNull()
        if (response == null || !response.ok) return null
        val o = runCatching { json.parseToJsonElement(response.text) as? JsonObject }.getOrNull() ?: return null
        val found = TrackMetadata(
            album = o.string("album"),
            releaseDate = o.string("releaseDate") ?: o.string("released") ?: o.string("year"),
            genres = o.list("genres").ifEmpty { listOfNotNull(o.string("genre")) },
            writers = o.list("writers"),
            producers = o.list("producers"),
            label = o.string("label"),
            about = o.string("about") ?: o.string("description"),
            coverUrl = (o.string("coverUrl") ?: o.string("cover") ?: o.string("artwork"))?.takeIf { ModuleUrlGuard.isSafeRemoteUrl(it) },
            isrc = o.string("isrc"),
        )
        // an answer with nothing in it is the same as not knowing the song
        return found.takeIf { it != TrackMetadata() }
    }

    // what the song is, the way the lyrics and facts calls send it, followed by the module's own settings
    private fun songParams(track: TrackQuery): String = buildList {
        add("title=${enc(track.title)}")
        add("artist=${enc(track.artists.joinToString(", "))}")
        track.album?.let { add("album=${enc(it)}") }
        track.durationMs?.let { add("duration=${it / 1000}") }
        track.isrc?.let { add("isrc=${enc(it)}") }
        settings.current().forEach { (key, value) -> if (value.isNotEmpty()) add("${enc(key)}=${enc(value)}") }
    }.joinToString("&")

    // a list of names, or one string with commas in it, the way services write them
    private fun JsonObject.list(name: String): List<String> = when (val value = this[name]) {
        is JsonArray -> value.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.takeIf(String::isNotBlank) }
        is JsonPrimitive -> value.contentOrNull?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty()
        else -> emptyList()
    }

    private fun markUnreachable(reason: String) {
        host.storage.set("unreachable", reason)
        host.storage.set("unreachable_at", System.currentTimeMillis().toString())
    }

    private fun JsonObject.string(name: String): String? = (this[name] as? JsonPrimitive)?.contentOrNull

    private fun enc(text: String) = URLEncoder.encode(text, "UTF-8").replace("+", "%20")

    private companion object {
        const val MissMemoryMs = 30L * 60 * 1000
        const val MaxScriptBytes = 1L * 1024 * 1024
        const val MaxSignInChars = 8 * 1024
        const val UnreachableRetryMs = 10L * 60 * 1000
        val BaseHeaders = mapOf("Accept" to "application/json", "User-Agent" to "Mochy")
        // where a signed-in header is kept in the module's own sealed storage
        const val SignInKey = "signin."

        // the id the audio quality page looks for to list a module's qualities
        const val ChoiceQuality = "quality"
        const val OptionLossless = "lossless"
        const val OptionHiRes = "hires"
        const val OptionHigh = "high"
        const val OptionLow = "low"
        const val ChoiceMix = "mix"
        const val OptionStereo = "stereo"
        const val OptionAtmos = "atmos"

        const val QualityKey = "quality"
        const val AtmosKey = "atmos"
        const val AtmosCodec = "DOLBY ATMOS"

        val TidalNames = mapOf(OptionLossless to "LOSSLESS", OptionHiRes to "HI_RES_LOSSLESS", OptionHigh to "HIGH", OptionLow to "LOW")
        val HiResWords = Regex("""hi[-_ ]?res|24[-_ ]?bit|max""", RegexOption.IGNORE_CASE)
        val LosslessWords = Regex("""lossless|flac|alac|hi[-_ ]?fi|\bcd\b|16[-_ ]?bit""", RegexOption.IGNORE_CASE)
        val HighWords = Regex("""high|320|256|normal|standard""", RegexOption.IGNORE_CASE)
        val LowWords = Regex("""low|96|128|min""", RegexOption.IGNORE_CASE)
        val AtmosOnWords = Regex("""auto|on|1|true|yes|always""", RegexOption.IGNORE_CASE)
        val AtmosOffWords = Regex("""off|0|false|no|none|never|stereo""", RegexOption.IGNORE_CASE)
        val AtmosWords = Regex("""atmos|joc|ec\+3""", RegexOption.IGNORE_CASE)
        val KhzLabel = Regex("""([\d.]+)\s*kHz""", RegexOption.IGNORE_CASE)
        val BitsLabel = Regex("""(\d{2})\s*-?\s*bit""", RegexOption.IGNORE_CASE)
    }
}
