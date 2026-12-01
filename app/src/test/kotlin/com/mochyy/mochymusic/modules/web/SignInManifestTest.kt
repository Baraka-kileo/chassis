package com.mochyy.mochymusic.modules.web

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

// a module's "signIn" block: only an https page, only plain header names, and never one the network sets itself
class SignInManifestTest {

    private fun spec(block: String) = WebModuleManifest.parse("""{ "id": "x", "name": "Demo", "signIn": $block }""")!!.signIn

    @Test fun aGoodBlockBecomesASignIn() {
        val block = spec("""{ "url": "https://music.example.com/login", "origins": ["https://id.example.com"],
            "headers": ["Authorization", "X-Token", "Host", "bad header", "authorization"], "subtitle": "Your songs" }""")!!
        assertEquals(listOf("authorization", "x-token"), block.headerNames)
        val s = block.spec("Demo")!!
        assertEquals("https://music.example.com/login", s.startUrl)
        assertEquals(setOf("https://music.example.com"), s.sessionOrigins)
        assertEquals(listOf("https://music.example.com", "https://id.example.com"), s.origins)
        assertEquals("Sign in to Demo", s.title)
        assertEquals("Your songs", s.subtitle)
    }

    @Test fun theContractVersionIsTodaysUnlessSaid() {
        assertEquals(com.mochyy.mochymusic.module.MODULE_API_VERSION, WebModuleManifest.parse("""{ "id": "x" }""")!!.contractVersion)
        assertEquals(3, WebModuleManifest.parse("""{ "id": "x", "contract": 3 }""")!!.contractVersion)
        // a module made for a newer contract than this app knows isn't loaded
        assertNull(WebModuleManifest.parse("""{ "id": "x", "contract": 99 }"""))
    }

    @Test fun aBlockThatCantWorkIsNoSignIn() {
        assertNull(spec("""{ "url": "http://music.example.com", "headers": ["authorization"] }""")!!.spec("Demo"))
        assertNull(spec("""{ "url": "https://music.example.com", "headers": ["host", "cookie jar"] }""")!!.spec("Demo"))
        assertNull(WebModuleManifest.parse("""{ "id": "x" }""")!!.signIn)
    }
}
