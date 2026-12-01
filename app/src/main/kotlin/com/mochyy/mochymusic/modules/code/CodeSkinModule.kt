// pairs a signed code module with its manifest's look, player, settings and art so a code zip can ship a custom player and live surface

package com.mochyy.mochymusic.modules.code

import com.mochyy.mochymusic.module.AccountState
import com.mochyy.mochymusic.module.DiagnosticStep
import com.mochyy.mochymusic.module.LookModule
import com.mochyy.mochymusic.module.LyricsModule
import com.mochyy.mochymusic.module.MetadataModule
import com.mochyy.mochymusic.module.MochyModule
import com.mochyy.mochymusic.module.ModuleArt
import com.mochyy.mochymusic.module.ModuleChoice
import com.mochyy.mochymusic.module.ModuleFeature
import com.mochyy.mochymusic.module.ModuleField
import com.mochyy.mochymusic.module.ModuleFields
import com.mochyy.mochymusic.module.ModuleHost
import com.mochyy.mochymusic.module.ModuleInfo
import com.mochyy.mochymusic.module.ResolveResult
import com.mochyy.mochymusic.module.SignInSpec
import com.mochyy.mochymusic.module.SourceModule
import com.mochyy.mochymusic.module.TrackMetadata
import com.mochyy.mochymusic.module.TrackQuery
import com.mochyy.mochymusic.module.bridge.BridgedModule
import com.mochyy.mochymusic.modules.AudioModule
import com.mochyy.mochymusic.modules.ModuleAudio
import com.mochyy.mochymusic.modules.skin.ModuleSkin
import com.mochyy.mochymusic.modules.skin.SkinGlass
import com.mochyy.mochymusic.modules.skin.SkinParser
import com.mochyy.mochymusic.modules.skin.SkinSource
import com.mochyy.mochymusic.modules.skin.appliedLook
import com.mochyy.mochymusic.modules.web.FieldRange
import com.mochyy.mochymusic.modules.web.FieldRanges
import com.mochyy.mochymusic.modules.web.ManifestSettings
import com.mochyy.mochymusic.modules.web.WebModuleManifest
import com.mochyy.mochymusic.modules.web.resolveModuleArt
import com.mochyy.mochymusic.ui.player.styles.SurfaceSession
import java.io.File

internal class CodeSkinModule private constructor(
    private val inner: BridgedModule,
    private val manifest: WebModuleManifest,
    files: File?,
    nativeDir: File?,
) : SourceModule, LyricsModule, LookModule, MetadataModule, ModuleArt, ModuleFields, SkinSource, FieldRanges, AudioModule, AutoCloseable,
    com.mochyy.mochymusic.module.HomeModule, com.mochyy.mochymusic.module.PageModule, com.mochyy.mochymusic.module.PlayModule, com.mochyy.mochymusic.module.SearchModule, com.mochyy.mochymusic.module.LibraryModule, com.mochyy.mochymusic.module.RadioModule, com.mochyy.mochymusic.module.LibraryEditModule {

    override val info: ModuleInfo get() = inner.info

    override val skin: ModuleSkin? = SkinParser.parse(
        inner.info.id, inner.info.name, manifest.player, manifest.font, manifest.pages,
        files, base = null, manifest.actions, manifest.glass, manifest.players, manifest.bar, manifest.mini,
        surface = inner.surface, floating = manifest.floating, background = manifest.background,
        appBackground = manifest.appBackground, sheet = manifest.sheet, menu = manifest.menu, sheets = manifest.sheets,
    )

    override val adds: Set<ModuleFeature> = buildSet {
        addAll(inner.adds)
        if (skin != null || manifest.lookValues.isNotEmpty()) add(ModuleFeature.Look)
        if (manifest.bringsAudio) add(ModuleFeature.AudioProcessor)
    }

    // its own code may bring a native library of effects as well as scripts
    override val audio: ModuleAudio? = manifest.audio?.let { ModuleAudio(inner.info.id, inner.info.name, it, files, nativeDir) }

    override val signIn: SignInSpec? get() = inner.signIn

    override val choices: List<ModuleChoice> get() = inner.choices

    override val icon: String? = resolveModuleArt(manifest.icon, files, base = null) ?: inner.icon

    override val banner: String? = resolveModuleArt(manifest.banner, files, base = null) ?: inner.banner

    private val settings = ManifestSettings(manifest)

    override val fields: List<ModuleField> get() = settings.fields.ifEmpty { inner.fields }

    override val ranges: Map<String, FieldRange> get() = settings.ranges

    override fun onFields(values: Map<String, String>) {
        settings.values = values
        inner.onFields(values)
    }

    override val look: Map<String, String>
        get() = appliedLook(inner.look + settings.look(manifest.lookValues), skin)

    override val glass: SkinGlass? get() = settings.glass(skin?.glass)

    override fun attach(host: ModuleHost) = inner.attach(host)

    override fun accountState(): AccountState = inner.accountState()

    override fun onSignInHeader(name: String, value: String, url: String): Boolean = inner.onSignInHeader(name, value, url)

    override suspend fun verifyAccount(): AccountState = inner.verifyAccount()

    override fun signOut() = inner.signOut()

    override suspend fun resolve(track: TrackQuery, picks: Map<String, String>): ResolveResult = inner.resolve(track, picks)

    override suspend fun diagnose(track: TrackQuery, picks: Map<String, String>, report: (DiagnosticStep) -> Unit): ResolveResult =
        inner.diagnose(track, picks, report)

    override suspend fun lyrics(track: TrackQuery): String? = inner.lyrics(track)

    override suspend fun metadata(track: TrackQuery): TrackMetadata? = inner.metadata(track)

    // the zip's own code fills Home, opens pages and plays tickets; the wrapper only passes them through
    override suspend fun home(request: com.mochyy.mochymusic.module.HomeRequest) = inner.home(request)

    override suspend fun search(request: com.mochyy.mochymusic.module.SearchRequest) = inner.search(request)
    override suspend fun library(request: com.mochyy.mochymusic.module.LibraryRequest) = inner.library(request)
    override suspend fun radio(request: com.mochyy.mochymusic.module.RadioRequest) = inner.radio(request)
    override suspend fun save(ref: com.mochyy.mochymusic.module.ItemRef, kind: String, saved: Boolean) = inner.save(ref, kind, saved)
    override suspend fun playlists() = inner.playlists()
    override suspend fun addToPlaylist(playlist: com.mochyy.mochymusic.module.ItemRef, songs: List<com.mochyy.mochymusic.module.ItemRef>) = inner.addToPlaylist(playlist, songs)
    override suspend fun removeFromPlaylist(playlist: com.mochyy.mochymusic.module.ItemRef, songs: List<com.mochyy.mochymusic.module.ItemRef>) = inner.removeFromPlaylist(playlist, songs)
    override suspend fun createPlaylist(title: String, songs: List<com.mochyy.mochymusic.module.ItemRef>) = inner.createPlaylist(title, songs)
    override suspend fun renamePlaylist(playlist: com.mochyy.mochymusic.module.ItemRef, title: String) = inner.renamePlaylist(playlist, title)
    override suspend fun deletePlaylist(playlist: com.mochyy.mochymusic.module.ItemRef) = inner.deletePlaylist(playlist)

    override suspend fun page(ref: com.mochyy.mochymusic.module.ItemRef, cursor: String?) = inner.page(ref, cursor)

    override suspend fun tracks(ref: com.mochyy.mochymusic.module.ItemRef) = inner.tracks(ref)

    override fun close() {
        SurfaceSession.release(inner.surface)
        inner.close()
    }

    companion object {
        /** returns [inner] untouched when the manifest has no skin, look or art of its own (so older code zips like js modules stay as-is) */
        fun wrap(inner: BridgedModule, manifest: WebModuleManifest?, files: File?, nativeDir: File? = null): MochyModule {
            if (manifest == null) return inner
            val hasExtras = manifest.changesLook || manifest.icon != null || manifest.banner != null || manifest.settings.isNotEmpty() || manifest.bringsAudio
            return if (hasExtras) CodeSkinModule(inner, manifest, files, nativeDir) else inner
        }
    }
}
