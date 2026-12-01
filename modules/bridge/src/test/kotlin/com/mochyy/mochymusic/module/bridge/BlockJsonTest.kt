// the sample JSON module in docs/modules/sample-shelves, read the way a web module's answers are read

package com.mochyy.mochymusic.module.bridge

import com.mochyy.mochymusic.module.ItemRef
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class BlockJsonTest {
    private val sample = File("../../docs/modules/sample-shelves")

    private fun read(path: String) = File(sample, path).readText()

    @Test
    fun theSampleHomeHasTwoShelvesAndEveryTicketIsTheModules() {
        val home = BlockJson.home(read("home"), "web.sample-shelves")
        assertEquals(listOf("picks", "mixes"), home.shelves.map { it.id })
        val picks = home.shelves.first()
        assertEquals("list-grid", picks.style)
        assertEquals(5, picks.items.size)
        assertEquals(ItemRef("web.sample-shelves", "s1"), picks.items.first().ref)
        assertEquals(ItemRef("web.sample-shelves", "mix"), picks.more)
        assertTrue(picks.items.all { it.playable })
    }

    @Test
    fun theSamplePageAndSongsRead() {
        val page = BlockJson.page(read("page/mix"), "web.sample-shelves")!!
        assertEquals("Sample mix", page.header.title)
        assertTrue(page.header.playable)
        assertEquals(5, page.shelves.single().items.size)

        val mix = BlockJson.tracks(read("tracks/mix"), "web.sample-shelves")
        assertEquals(5, mix.size)
        assertEquals("Blinding Lights", mix.first().track.title)
        assertEquals(listOf("The Weeknd"), mix.first().track.artists)
        assertEquals(200_000L, mix.first().track.durationMs)
        assertEquals(ItemRef("web.sample-shelves", "s1"), mix.first().item.ref)
    }

    @Test
    fun aModuleCantHandOutAnotherModulesTicketsAndBadAnswersAreEmpty() {
        val sneaky = """{"shelves":[{"id":"x","title":"X","items":[{"ref":{"moduleId":"on-device","id":"1"},"kind":"song","title":"T"}]}]}"""
        assertEquals("web.me", BlockJson.home(sneaky, "web.me").shelves.single().items.single().ref.moduleId)
        assertTrue(BlockJson.home("<html>not json</html>", "web.me").shelves.isEmpty())
        assertNull(BlockJson.page("""{"shelves":[]}""", "web.me"))
        assertTrue(BlockJson.tracks("""{"nothing":true}""", "web.me").isEmpty())
    }

    @Test
    fun picturesOnlyPassTheModulesCheck() {
        val withArt = """{"shelves":[{"id":"x","title":"X","items":[{"id":"1","title":"T","art":"http://bad.example/a.jpg"},{"id":"2","title":"U","art":"https://ok.example/b.jpg"}]}]}"""
        val items = BlockJson.home(withArt, "web.me") { it?.takeIf { link -> link.startsWith("https://") } }.shelves.single().items
        assertEquals(listOf(null, "https://ok.example/b.jpg"), items.map { it.art })
    }

    @Test
    fun suggestionsAreShortTrimmedTextOnly() {
        val text = """{"suggestions":[" queen ","queen live","queen live",3,"","xxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx"]}"""
        val found = BlockJson.suggestions(text)
        assertEquals(listOf("queen", "queen live", "x".repeat(100)), found)
        assertTrue(BlockJson.suggestions("not json").isEmpty())
    }

    @Test
    fun aPageHeaderCarriesYearStatsAndBanner() {
        val text = """{"header":{"title":"A","kind":"album","year":1975,"stats":"12M monthly listeners","banner":"https://ok.example/b.jpg"},"shelves":[]}"""
        val header = BlockJson.page(text, "web.me")!!.header
        assertEquals(1975, header.year)
        assertEquals("12M monthly listeners", header.stats)
        assertEquals("https://ok.example/b.jpg", header.banner)
        assertNull(BlockJson.page("""{"header":{"title":"A","year":-4},"shelves":[]}""", "web.me")!!.header.year)
        // and it crosses the bridge whole
        val back = Wire.pageFrom(Wire.pageToJson(BlockJson.page(text, "web.me")))!!.header
        assertEquals(header, back)
    }
}
