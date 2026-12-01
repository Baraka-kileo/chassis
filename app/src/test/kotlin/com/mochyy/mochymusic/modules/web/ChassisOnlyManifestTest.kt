package com.mochyy.mochymusic.modules.web

import com.mochyy.mochymusic.modules.skin.PageBlock
import com.mochyy.mochymusic.modules.skin.SkinParser
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

// the "Only in Chassis" module in the docs, read by the app's own parsers: every block it shows is kept,
// and its shelves ask for this module by the id the app gives it
class ChassisOnlyManifestTest {

    private val text = File("../docs/modules/chassis-only/manifest.json").readText()
    private val manifest = requireNotNull(WebModuleManifest.parse(text))
    private val base = "https://example.com/chassis-only"
    private val id = WebModuleManifest.idFor(base, manifest)
    private val skin = requireNotNull(
        SkinParser.parse(
            id, manifest.name, manifest.player, manifest.font, manifest.pages, null, base,
            manifest.actions, manifest.glass, manifest.players, manifest.bar, manifest.mini,
            floating = manifest.floating, background = manifest.background, appBackground = manifest.appBackground,
            sheet = manifest.sheet, menu = manifest.menu, sheets = manifest.sheets, templates = manifest.templates,
        ),
    )

    @Test
    fun everyBlockIsKept() {
        val written = (Json.parseToJsonElement(text).jsonObject["pages"]!!.jsonArray[0].jsonObject["blocks"] as JsonArray).size
        assertEquals(written, skin.pages.single().blocks.size)
    }

    @Test
    fun itIsAScriptModuleWithItsOwnDesign() {
        assertEquals("web.chassis-only", id)
        assertEquals("main.js", manifest.scriptPath)
        assertTrue(manifest.hasHome && manifest.hasFind && manifest.hasLibrary && manifest.hasRadio && manifest.hasEdits)
        assertEquals(setOf("song", "card", "artist", "big", "header"), skin.templates.keys)
        // the shelves on its page ask for this module by its real id
        val shelves = skin.pages.single().blocks.filterIsInstance<PageBlock.Shelves>()
        assertEquals(3, shelves.size)
        assertTrue(shelves.all { it.modules == listOf(id) })
        assertTrue(File("../docs/modules/chassis-only/main.js").exists())
    }
}
