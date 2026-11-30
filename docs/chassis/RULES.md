# Rules

These rules hold for every change in Chassis.

1. **Nothing is hard-coded.** App code never names a service ("YouTube", "Spotify"), a
   shelf ("Jump back in") or a module feature. Service names live only inside modules.
2. **The user changes modules, not the app.** A new service, a new shelf or a new setting
   is a module change. If a change needs app code, the block is missing a part. Fix the
   block, not the one case.
3. **The contract has a version.** The contract is the list of shapes that the app and
   the modules share. Each change to a shape adds 1 to `MODULE_API_VERSION`. The app
   turns away a module with a version it does not know, and tells the user why.
4. **The app works after each step.** Each step is small. After each step the app builds
   (`./gradlew :app:compileArm64FossDebugKotlin`) and still plays music.
5. **Wrap first, unplug later.** Old code is put inside a module as it is. We change it
   only after it works as a module.
6. **Keep the credit.** Chassis is a fork of Mochy Music by realidkroo, which is a fork of
   ViviMusic, built on Metrolist. Never remove `AGENTS.md`, the README credits, the
   LICENSE or any credit line. See `AGENTS.md`.
7. **No paywalls.** The app and its modules stay free.
8. **Document what can change.** Each block, shape and setting that a module can change
   goes in these docs.
9. **Each working step ends with docs for builders.** Other people build modules on this
   system. When a step works, we update two places:
   - our plan in `docs/chassis/`, and
   - the builder guide in `docs/wiki/` (Mochy's existing module pages), so a person can
     build a module from it.
   Write for the builder: simple words, a small working example, and the safe way to do
   it (what a module must never do, how the app protects the user). Think of the user
   too: simple, friendly and safe comes before clever.
