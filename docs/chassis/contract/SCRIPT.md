# The script source (for devs)

Chassis is a fork of Mochy Music by realidkroo (GPL-3.0). The builder guide for this is the wiki
page "Script modules"; this page is how it's built.

## What it is

A web module whose manifest has `"script": "main.js"` answers its resources (`home`, `find`,
`library`, `radio`, `page`, `tracks`) by running that file on the phone, not by asking a server.
The answer is the same JSON, read by the same `BlockJson`, so nothing above `WebModule` changes.

## Where the code is

| Part | File |
|---|---|
| The engine: one call = one fresh QuickJS, bindings, limits | `modules/script/.../ScriptEngine.kt` |
| Tests on a PC (engine, limits, the docs sample) | `modules/script/src/test/...` (`./gradlew :modules:script:test`) |
| `script` in the manifest, path check | `app/.../modules/web/WebModuleManifest.kt` (`scriptPath`) |
| A call goes to the script or the server | `app/.../modules/web/WebModule.kt` (`answer`, `script`, `readScript`) |
| `.js` kept from a zip | `app/.../modules/skin/SkinFiles.kt` (`Kinds`) |
| The sample | `docs/modules/sample-script/` |

## How a call runs

`answer(call, path, params)`: with a script, `params` become one object (all values are text)
and `ScriptEngine.call(name, request)` runs, in this order:
1. `prelude.js`: `settings`, `storage`, `console`, `fetch`.
2. `main.js`: the module's file (so an error's line number is the module's own).
3. `call.js`: `await name(request)`, then `JSON.stringify` back to Kotlin.

The bindings are the only way out: `fetch` → `ModuleHost.http` (the per-module sandboxed client
and `ModuleUrlGuard`), `storage` → `ModuleHost.storage` (sealed with `SecretVault`, blocked from
the app's own secrets by `SecretGuard`), `console.log` → `ModuleHost.log` (redacted).

## Limits

| Limit | Value | Why |
|---|---|---|
| Time | 20 s per call, and the caller's cancel stops it | a stuck script can't hang the app (quickjs-kt 1.0.17+ interrupts) |
| Memory | 32 MB per call | a runaway list stops the call, not the app |
| Stack | 512 KB | deep recursion stops the call |
| Script size | 1 MB | |
| State | none between calls | each call is a fresh engine; keep things in `storage` |

## Where the script comes from

- **Zip:** the unpacked files folder (`SkinFiles`). A zip needs `"url"` to be a `WebModule`.
- **Link:** `GET <base>/<script>` once per app run, kept as `script.js` in the module's folder,
  read from there when the download fails. A failed read is not remembered: the next call tries
  again.

## Not yet

- Sign-in (step 5): a way for a script to open the service's login page and get the code back.
- Songs straight from a script (`stream`): songs are still found by the app's matching.
- A per-module "stuck" note in the UI when its script keeps timing out.
