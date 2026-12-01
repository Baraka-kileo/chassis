// the script source: a module's JavaScript, run on the phone in QuickJS. a script answers the same
// calls as a web module (home, find, library, radio, page, tracks) with the same JSON, so the app
// reads it with the same parser. it only reaches the outside through what's bound here: fetch (the
// app's guarded http), storage (sealed per module, for a login token), settings and console.log.
// QuickJS has no files, no network and no phone access of its own.

package com.mochyy.mochymusic.module.script

import com.dokar.quickjs.binding.asyncFunction
import com.dokar.quickjs.binding.function
import com.dokar.quickjs.evaluate
import com.dokar.quickjs.quickJs
import com.mochyy.mochymusic.module.HttpRequest
import com.mochyy.mochymusic.module.ModuleHost
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

class ScriptEngine(
    private val source: String,
    private val host: () -> ModuleHost?,
    private val settings: () -> Map<String, String>,
) {
    /** the names of the calls the script defines, so the app knows what it can answer */
    val defines: Set<String> = Calls.filter { name -> Regex("""(function\s+$name\s*\()|((const|let|var)\s+$name\s*=)""").containsMatchIn(source) }.toSet()

    /**
     * Runs one call ([name] with [request] as its one argument) in a fresh engine and gives back what
     * it returned, as JSON text. Null when the script doesn't define it, throws, or takes too long.
     */
    suspend fun call(name: String, request: JsonObject): String? {
        if (name !in defines) return null
        return withContext(Dispatchers.IO) {
            withTimeoutOrNull(TimeoutMs) {
                runCatching { run(name, request) }
                    .onFailure { host()?.log("script $name failed: ${it.message}") }
                    .getOrNull()
            }
        }
    }

    private suspend fun run(name: String, request: JsonObject): String? = quickJs {
        memoryLimit = MemoryLimit
        maxStackSize = StackLimit
        // a stuck script (an endless loop) is stopped here, and also when the caller cancels
        evaluationTimeoutMillis = TimeoutMs
        var out: String? = null
        var error: String? = null
        function("__return") { args -> out = args.getOrNull(0) as? String; null }
        function("__error") { args -> error = args.getOrNull(0)?.toString(); null }
        function("__log") { args -> host()?.log(args.joinToString(" ")); null }
        function("__storageGet") { args -> host()?.storage?.get(args.getOrNull(0)?.toString().orEmpty()) }
        function("__storageSet") { args ->
            host()?.storage?.set(args.getOrNull(0)?.toString().orEmpty(), args.getOrNull(1)?.toString())
            null
        }
        asyncFunction("__fetch") { args -> fetch(args.getOrNull(0)?.toString().orEmpty(), args.getOrNull(1)?.toString()) }

        val settingsJson = JsonObject(settings().mapValues { JsonPrimitive(it.value) }).toString()
        // three steps, so an error's line number points at the module's own file
        evaluate<Any?>(Prelude.replace("__SETTINGS__", settingsJson), "prelude.js", false)
        evaluate<Any?>(source, "main.js", false)
        evaluate<Any?>(callOf(name, request.toString()), "call.js", false)
        error?.let { host()?.log("script $name threw: $it") }
        out
    }

    // the app's own http: the module's address guard and sandbox apply, as for a web module
    private suspend fun fetch(url: String, optionsJson: String?): String = withContext(Dispatchers.IO) {
        val options = optionsJson?.let { runCatching { Json.parseToJsonElement(it).jsonObject }.getOrNull() } ?: JsonObject(emptyMap())
        val headers = (options["headers"] as? JsonObject)?.mapValues { it.value.jsonPrimitive.contentOrNull.orEmpty() }.orEmpty()
        val body = (options["body"] as? JsonPrimitive)?.contentOrNull
        val request = HttpRequest(
            url = url,
            method = (options["method"] as? JsonPrimitive)?.contentOrNull?.uppercase() ?: "GET",
            headers = headers,
            body = body?.encodeToByteArray(),
            contentType = headers.entries.firstOrNull { it.key.equals("content-type", true) }?.value,
        )
        val response = runCatching { host()?.http(request) }.getOrNull()
        buildJsonObject {
            put("status", response?.code ?: 0)
            put("ok", response?.ok == true)
            put("body", response?.text.orEmpty())
            put("headers", JsonObject(response?.headers.orEmpty().mapValues { JsonPrimitive(it.value) }))
        }.toString()
    }

    private fun callOf(name: String, requestJson: String) = """
        ;(async () => __return(JSON.stringify((await $name($requestJson)) ?? null)))()
          .catch((e) => __error(String(e) + (e && e.stack ? "\n" + e.stack : "")));
    """.trimIndent()

    companion object {
        /** what a script can answer, the same names as a web module's resources */
        val Calls = listOf("home", "find", "library", "radio", "page", "tracks", "edit", "suggest")

        const val TimeoutMs = 20_000L
        const val MemoryLimit = 32L * 1024 * 1024
        const val StackLimit = 512L * 1024

        // what every script sees before its own code: settings, storage, console and a fetch that
        // works like the browser's for the parts a module needs (status, ok, headers, text(), json())
        private val Prelude = """
            const settings = Object.freeze(__SETTINGS__);
            const storage = Object.freeze({
              get: (key) => __storageGet(String(key)),
              set: (key, value) => { __storageSet(String(key), value == null ? null : String(value)); },
            });
            const console = Object.freeze({ log: (...parts) => __log(parts.map((p) => typeof p === "string" ? p : JSON.stringify(p)).join(" ")) });
            async function fetch(url, options) {
              const o = options || {};
              const body = o.body == null ? null : (typeof o.body === "string" ? o.body : JSON.stringify(o.body));
              const r = JSON.parse(await __fetch(String(url), JSON.stringify({ method: o.method || "GET", headers: o.headers || {}, body })));
              return { status: r.status, ok: r.ok, headers: r.headers, text: async () => r.body, json: async () => JSON.parse(r.body) };
            }
        """.trimIndent()
    }
}
