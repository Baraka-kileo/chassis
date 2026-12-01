package com.mochyy.mochymusic.module.script

import com.mochyy.mochymusic.module.HttpRequest
import com.mochyy.mochymusic.module.HttpResponse
import com.mochyy.mochymusic.module.ModuleHost
import com.mochyy.mochymusic.module.ModuleStorage
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ScriptEngineTest {
    private class FakeHost : ModuleHost {
        val saved = mutableMapOf<String, String>()
        val asked = mutableListOf<HttpRequest>()
        val logs = mutableListOf<String>()
        override val storage = object : ModuleStorage {
            override fun get(key: String) = saved[key]
            override fun set(key: String, value: String?) { if (value == null) saved.remove(key) else saved[key] = value }
        }
        override fun http(request: HttpRequest): HttpResponse {
            asked += request
            return HttpResponse(200, """{"name":"from the web","auth":"${request.headers["Authorization"]}"}""".encodeToByteArray())
        }
        override fun log(message: String) { logs += message }
        override val folder = File("build/tmp")
    }

    private fun engine(source: String, host: FakeHost = FakeHost(), settings: Map<String, String> = emptyMap()) =
        ScriptEngine(source, { host }, { settings })

    private val empty = JsonObject(emptyMap())

    @Test fun findsTheCallsTheScriptDefines() {
        val e = engine("function home(r) {}\nconst find = async (r) => 1;\nasync function radio() {}")
        assertEquals(setOf("home", "find", "radio"), e.defines)
    }

    @Test fun returnsWhatTheCallReturns() = runBlocking {
        val out = engine("""function home(r) { return { shelves: [{ title: "Hi " + r.who }] }; }""")
            .call("home", JsonObject(mapOf("who" to JsonPrimitive("you"))))
        assertEquals("""{"shelves":[{"title":"Hi you"}]}""", out)
    }

    @Test fun awaitsFetchThroughTheHost() = runBlocking {
        val host = FakeHost()
        val out = engine(
            """
            async function home() {
              const r = await fetch("https://api.example.com/me", { headers: { Authorization: "Bearer t" } });
              const j = await r.json();
              return { ok: r.ok, status: r.status, name: j.name, auth: j.auth };
            }
            """, host,
        ).call("home", empty)
        assertEquals("""{"ok":true,"status":200,"name":"from the web","auth":"Bearer t"}""", out)
        assertEquals("https://api.example.com/me", host.asked.single().url)
    }

    @Test fun postSendsTheBody() = runBlocking {
        val host = FakeHost()
        engine("""async function home() { await fetch("https://x.test/t", { method: "post", body: { a: 1 }, headers: { "Content-Type": "application/json" } }); return 1; }""", host)
            .call("home", empty)
        val sent = host.asked.single()
        assertEquals("POST", sent.method)
        assertEquals("""{"a":1}""", sent.body?.decodeToString())
        assertEquals("application/json", sent.contentType)
    }

    @Test fun storageAndSettingsWork() = runBlocking {
        val host = FakeHost()
        val e = engine("""function home() { storage.set("token", settings.region + "-1"); return storage.get("token"); }""", host, mapOf("region" to "tz"))
        assertEquals("\"tz-1\"", e.call("home", empty))
        assertEquals("tz-1", host.saved["token"])
    }

    @Test fun anErrorGivesNothing() = runBlocking {
        val host = FakeHost()
        assertNull(engine("""async function home() { throw new Error("broken"); }""", host).call("home", empty))
        assertTrue(host.logs.toString(), host.logs.any { "broken" in it })
    }

    @Test fun aSyntaxErrorGivesNothing() = runBlocking {
        assertNull(engine("function home( { return 1 }").call("home", empty))
    }

    @Test fun aCallItDoesNotDefineGivesNothing() = runBlocking {
        assertNull(engine("function home() { return 1 }").call("find", empty))
    }

    @Test fun ithasNoFilesOrNetworkOfItsOwn() = runBlocking {
        val out = engine(
            """function home() { return [typeof require, typeof process, typeof XMLHttpRequest, typeof std, typeof os].join(","); }""",
        ).call("home", empty)
        assertEquals("\"undefined,undefined,undefined,undefined,undefined\"", out)
    }

    @Test fun tooMuchMemoryGivesNothing() = runBlocking {
        assertNull(engine("""function home() { const a = []; while (true) a.push("xxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx" + a.length); }""").call("home", empty))
    }

    // the risk this version carries: nothing can stop a script that never yields. the call must
    // still come back (timeout) so the app isn't stuck, even if the engine keeps a thread busy
    @Test(timeout = 60_000) fun anEndlessLoopStillReturns() = runBlocking {
        val started = System.currentTimeMillis()
        assertNull(engine("function home() { while (true) {} }").call("home", empty))
        assertTrue(System.currentTimeMillis() - started < 30_000)
    }

    // Home gives modules 10 s: when it gives up, the stuck script must stop then, not run on
    @Test(timeout = 10_000) fun theCallersCancelStopsAStuckScript() = runBlocking {
        val started = System.currentTimeMillis()
        val out = kotlinx.coroutines.withTimeoutOrNull(1_000) { engine("function home() { while (true) {} }").call("home", empty) }
        assertNull(out)
        assertTrue(System.currentTimeMillis() - started < 5_000)
    }

    @Test fun anErrorPointsAtTheModulesOwnLine() = runBlocking {
        val host = FakeHost()
        engine("function home() {\n  return nope.x;\n}", host).call("home", empty)
        assertTrue(host.logs.toString(), host.logs.any { "main.js:2" in it && "nope" in it })
    }
}
