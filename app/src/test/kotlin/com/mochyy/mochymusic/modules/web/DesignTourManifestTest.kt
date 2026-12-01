package com.mochyy.mochymusic.modules.web

import com.mochyy.mochymusic.modules.skin.PageBlock
import com.mochyy.mochymusic.modules.skin.SkinParser
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

// the design tour module in the docs, read by the app's own parsers: no block in its JSON is dropped,
// so what the tour promises is what the phone shows
class DesignTourManifestTest {

    private val text = File("../docs/modules/design-tour/manifest.json").readText()
    private val manifest = requireNotNull(WebModuleManifest.parse(text))
    private val base = "https://example.com/design-tour"
    private val skin = requireNotNull(
        SkinParser.parse(
            WebModuleManifest.idFor(base, manifest), manifest.name, manifest.player, manifest.font, manifest.pages, null, base,
            manifest.actions, manifest.glass, manifest.players, manifest.bar, manifest.mini,
            floating = manifest.floating, background = manifest.background, appBackground = manifest.appBackground,
            sheet = manifest.sheet, menu = manifest.menu, sheets = manifest.sheets, templates = manifest.templates,
        ),
    )

    private fun written(pageId: String): Int = Json.parseToJsonElement(text).jsonObject["pages"]!!.jsonArray
        .map { it.jsonObject }.first { (it["id"] as? kotlinx.serialization.json.JsonPrimitive)?.content == pageId }
        .let { (it["blocks"] as JsonArray).size }

    @Test
    fun everyBlockOnBothPagesIsKept() {
        assertEquals(listOf("tour", "card-lab"), skin.pages.map { it.id })
        assertEquals(written("tour"), skin.pages[0].blocks.size)
        assertEquals(written("card-lab"), skin.pages[1].blocks.size)
    }

    @Test
    fun theCardsAndListsAreThere() {
        val tour = skin.pages[0]
        fun inner(b: PageBlock) = if (b is PageBlock.Conditional) b.inner else b
        val blocks = tour.blocks.map(::inner)
        // four list styles behind the tabs, and the tap-to-open card
        assertEquals(4, blocks.count { it is PageBlock.Songs })
        assertEquals(1, blocks.count { it is PageBlock.Tabs })
        assertTrue(blocks.filterIsInstance<PageBlock.Card>().any { it.target != null })
        // rows of cards keep every card
        assertTrue(blocks.filterIsInstance<PageBlock.Row>().all { it.blocks.isNotEmpty() })
        assertEquals(setOf("song", "card", "artist"), skin.templates.keys)
        assertEquals(5, requireNotNull(skin.bar).tabs.size)
    }
}
