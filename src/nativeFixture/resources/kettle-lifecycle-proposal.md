# Kettle actual-unload / two-JVM lifecycle gate — PROPOSAL ONLY

Status: launcher contract and new lifecycle Java fixture await root review. Nothing here has been launched. `scripts/kettle_lifecycle.py` only plans paths and validates receipts; it CANNOT execute a JVM. Its unit tests are synthetic protocol tests, not native qualification.

## Ownership and launch boundary

- Root owns Spicy Gradle configuration, the project-local lock, exact pinned dependency inventory, fixture JVM launches and EULA scope. Do not edit shared build scripts or reuse another project's consent.
- Proposed nonshipping source: `src/nativeFixture/java/com/bettercontent/betterspicyfarmers/kettle/KettleLifecycleFixture.java`. **Not yet implemented.** It would register gated Forge server lifecycle / END-tick / chunk-unload observers, not shipping code or a GameTest.
- Need a root-owned normal dedicated-server run that includes `nativeFixture` output, but does NOT start the GameTest scheduler. The normal GameTest structure force-ticket area is not an unload test.
- Proposed properties: `better_spicy_farmers.kettle.lifecycle.phase=prepare|resume`, `.attempt=<canonical UUID>`, `.receipts=<fresh owned directory>`. Same unique world across exactly two JVMs; different PID/start identity; no existing player worlds.
- Each launch bounded individually; suggested first lifetime <=180s and second <=100s, Java17/max2/home TMP. These are proposals, not grants or bookings. No automatic retry, cache substitution or silently reused attempt.

## Native sequence and exact oracles

1. Root allocates a fresh UUID world and provenance marker. Prepare a remote chunk at least512 blocks from spawn and all test structures. Record dimension, target chunk, actual tickets and player-distance observations. A fixture-owned force ticket may be used ONLY for initial construction/normal ticking, and must then be removed through the ordinary public ticket API. No chunk-manager clears or direct unload calls.
2. Place the actual kettle, FD-valid heat block, four canonical chilli and1000mB water via actual inventory/tank APIs. Advance only ordinary world ticks; at native progress in400..700 replace heat with stone. Record full native ingredient NBT, water, named output, active recipe, progress, world time and BE/capability identities. Do not call kettle.tick(), load(), setChanged() or set progress to manufacture persistence.
3. Drop the fixture-owned remote ticket, ensure no player/spawn/structure ticket keeps the target alive, and observe an ACTUAL target ChunkEvent.Unload plus `getChunkNow()==null`, old BE removed and old LazyOptional capabilities invalid. Poll only nonloading chunk APIs. An incomplete/unobserved unload by1200 ticks is INCONCLUSIVE/FAIL, never success.
4. Reload through the normal public chunk acquisition/ticket path. Require a DIFFERENT BE identity and exact persisted snapshot match before its first processing tick. Heat remains stone, so the unload interval cannot add progress. Require all inventory NBT and both tank identities/volumes unchanged. Record actual load/unload events, no synthetic callbacks.
5. Resume ordinary heat for100..200 ticks, pause again, then root requests orderly save/stop. Capture the final authoritative checkpoint at ServerStopping / after the final processing tick, and the actual closed native region file hashes after process exit. The receipt must identify the owned path and successful save; shutdown without receipt is not success.
6. Start JVM2 against ONLY that same world. On ServerStarted / before first processing tick, load the kettle normally and require an exact checkpoint snapshot. Native loader must recreate the BE; fixture must not restore NBT, inventory, tanks, or counters.
7. Restore native heat. Count ordinary processing ticks; before the remaining `1200-progress` heat ticks, full costs must remain and no sauce may appear. On completion, exactly four ingredients and1000 water become1000mB `chilli_sauce`; no other named fluid. Then40 stable normal ticks with no second commit, duplicate ingredients, extra containers, or lost fluid.
8. Root retains both logs/world/receipts, exact source/dependency PRE/POST hashes, PID/start records, exit statuses and cleanup census. Any mismatch is a preserved genuine RED or explicit setup/inconclusive outcome, not weakened to green.

## Receipt / validator skeleton

The proposed `prepare.json` contains authoritative checkpoint and same-process actual-unload/reload observations; `resume.json` contains before-first-tick and final snapshots plus ordinary-tick receipts. The validator checks canonical attempt/world identity, different positive JVM PIDs, exact ingredient/tank/progress equality, actual unload evidence, no direct load/tick/progress forcing, exact remaining duration, one commit and40stableticks. It is deliberately unable to start a server. Root must approve and implement the native producer/launch contract before its output can be considered native evidence.

The powered Create fixtures remain independent GameTests: they may use real placement and ordinary motor UI controls, but do not substitute for this lifecycle gate. Likewise an in-place `load(saveWithoutMetadata())` test is NOT this gate.
