package com.mochyy.mochymusic.modules.web

import com.mochyy.mochymusic.module.FieldKind
import com.mochyy.mochymusic.modules.skin.BarTarget
import com.mochyy.mochymusic.modules.skin.PageBlock
import com.mochyy.mochymusic.modules.skin.SkinBlock
import com.mochyy.mochymusic.modules.skin.SkinParser
import com.mochyy.mochymusic.modules.skin.appliedLook
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

// the showcase module in the docs, read by the app's own parsers: every part it promises is really there,
// so a typo in its JSON can't quietly drop a block on the phone
class ShowcaseManifestTest {

    private val manifest = requireNotNull(WebModuleManifest.parse(File("../docs/modules/showcase/manifest.json").readText()))
    private val base = "https://example.com/showcase"
    private val skin = requireNotNull(
        SkinParser.parse(
            WebModuleManifest.idFor(base, manifest), manifest.name, manifest.player, manifest.font, manifest.pages, null, base,
            manifest.actions, manifest.glass, manifest.players, manifest.bar, manifest.mini,
            floating = manifest.floating, background = manifest.background, appBackground = manifest.appBackground,
            sheet = manifest.sheet, menu = manifest.menu, sheets = manifest.sheets, templates = manifest.templates,
        ),
    )

    @Test
    fun itDesignsEveryKindOfItem() {
        // the song row, cards, big card and page header, each built from the player's own blocks
        assertEquals(setOf("song", "card", "artist", "big", "header"), skin.templates.keys)
        assertTrue(skin.templates.getValue("big").hero)
        assertTrue(skin.templates.getValue("song").blocks.isNotEmpty())
        assertEquals(156f, skin.templates.getValue("card").width?.value)
    }

    @Test
    fun itIsAScriptModuleForEveryBlock() {
        assertEquals("web.showcase", WebModuleManifest.idFor(base, manifest))
        assertEquals("main.js", manifest.scriptPath)
        assertTrue(manifest.hasSuggest)
        assertTrue(manifest.hasHome && manifest.hasFind && manifest.hasLibrary && manifest.hasRadio)
        assertTrue(manifest.hasEdits && manifest.hasPages && manifest.hasTracks)
        assertTrue(manifest.changesLook)
    }

    @Test
    fun everyPartOfTheLookIsRead() {
        assertNotNull(skin.appBackground)
        assertNotNull(skin.floating)
        assertNotNull(skin.sheet)
        // the player keeps every block: lyrics and the visualizer each behind a setting
        val player = requireNotNull(skin.player)
        assertEquals(13, player.blocks.size)
        assertTrue(player.blocks.any { it is SkinBlock.Visualizer || (it.toString().contains("Visualizer")) })
        // the bar: five tabs, one of them the module's own page
        val bar = requireNotNull(skin.bar)
        assertEquals(5, bar.tabs.size)
        assertEquals(BarTarget.Page("showcase"), bar.tabs[2].target)
    }

    @Test
    fun thePagesKeepEveryBlock() {
        assertEquals(listOf("home-ui", "showcase", "quick-hub"), skin.pages.map { it.id })
        val home = skin.pages[0]
        assertEquals(listOf("home"), home.replaces)
        assertNotNull(home.condition)
        assertEquals(12, home.blocks.size)
        // four shelves blocks: Home, a page inside Home, search by the playing artist, and the library
        assertEquals(4, home.blocks.count { it is PageBlock.Shelves })
        val inside = home.blocks.filterIsInstance<PageBlock.Shelves>().first { it.id != null }
        assertEquals("web.showcase", inside.module)
        assertEquals("mix-rock", inside.id)

        val tab = skin.pages[1]
        assertTrue(tab.inSettings)
        assertEquals(15, tab.blocks.size)
        // the app's own lists, drawn with the showcase's templates
        assertEquals(1, tab.blocks.count { it is PageBlock.Songs })
        assertEquals(1, tab.blocks.count { it is PageBlock.Playlists })
        assertEquals(2, tab.blocks.count { it is PageBlock.Card })
        assertEquals(2, tab.blocks.count { it is PageBlock.AppSetting })
    }

    @Test
    fun theSettingsChangeTheLook() {
        val settings = ManifestSettings(manifest)
        assertEquals(listOf("theme", "mood", "useHome", "player", "softCovers", "showLyrics"), settings.fields.map { it.id })
        assertEquals(FieldKind.Select, settings.fields[0].kind)
        assertEquals(FieldKind.Toggle, settings.fields[2].kind)

        // as it comes: pink, the module's own player, the module's glass left to mochy
        var look = appliedLook(settings.look(manifest.lookValues), skin)
        assertEquals("#FF6B9D", look["accentColor"])
        assertEquals("MODULE", look["playerStyle"])
        assertEquals("18", look["thumbnailCornerRadius"])

        settings.values = mapOf("theme" to "forest", "player" to "flagship", "softCovers" to "true")
        look = appliedLook(settings.look(manifest.lookValues), skin)
        assertEquals("#66BB6A", look["accentColor"])
        assertEquals("true", look["pureBlack"])
        assertEquals("FLAGSHIP", look["playerStyle"])
        assertEquals("32", look["thumbnailCornerRadius"])
        // the script gets every setting, with its default when nobody set it
        assertEquals("all", settings.current()["mood"])
    }
}
