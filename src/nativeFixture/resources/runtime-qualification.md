# Runtime / physiology qualification handoff (nonshipping)

## Status
Source implementation and bounded direct API compilation are NOT native acceptance. No Gradle,
Minecraft, native GameTest, connected-client or visual run was launched by the runtime owner.
All invocations require the coordinator's explicit bounded grant. Existing healing remains unchanged.

## APIs
- `SpiceRuntime.register(IEventBus)` registers config, config sync and native Finish HP handling.
- `applyCompletedServing(Player, ItemStack)` is for a known adapter's committed serving; ordinary native
  item/FD pie Finish already invokes runtime and MUST NOT also call this.
- `applyCompletedUnits(Player, double)` takes canonical units captured before a paid serving transaction.
- `registerExternalCompletionOwner(ResourceLocation, Predicate<ItemStack>)` excludes exactly those items
  whose adapter already settles paid portions; no global Finish cancellation.
- `isConsumption(DamageSource)` identifies the native attackerless damage type (physiology Booze exemption).
- `SpiceRuntimeConfig` exposes the negotiated server settings and delegates to root `SpiceMath` overloads.

Only the seasoning/native Diet path awards ordinary item Spice. Runtime HP never fabricates nutrition.
The optional physiology typed beverage adapter settles each real paid Sip independently. The profile
stores ONLY the captured canonical dose, encoded as a bounded mantissa/exponent pair in its already-supported
Diet entitlement map (`better_spicy_farmers:units_mantissa`, `...:units_exponent`). There is no HP budget or copy of
food/provenance. `hpCost(wholeUnits*fraction)` and `dietGain(wholeUnits*fraction)` apply per-serving caps.
Thus four units consumed whole cost 8 HP, but four separately completed one-unit portions cost 16 HP.

Accepted legacy Water does not publish the typed API. `BeverageAvailability` checks class resources
BEFORE loading `BeverageCompat`; absent ABI selects the legacy native Finish path; partial ABI fails
explicitly. This is admission logic, not proof of native compatibility. Do not upgrade Water implicitly.

## Authored native fixtures (UNCOMPILED / UNRUN)
`SpiceRuntimeGameTests` uses actual Item.use and the protected native use-item tick, rather than posting
synthetic Finish events. Three cases cover damage/armor/resistance/absorption/source attribution,
cap/partial/start-cancel, and hunger/saturation/positive Spice/creative/spectator. FakePlayer.die is a
no-op, so these cases explicitly do NOT qualify lethal or Death's Door behavior.

Sibling `SpicePhysiologyGameTests` has four cases: old Diet group-key payload migration and persistence;
actual sole Diet intake/full-group HP/Booze/upper-band drain; creative and aborted intake; actual Curio
paid beverage fractions. The typed-beverage case explicitly requires the separately qualified typed
Water fixture, not the accepted legacy provider. Its values must not be used to infer legacy acceptance.

## Remaining mandatory native/client matrix
1. Build pinned Forge 47.4.22, apply both runtime/Diet mixin configs, preserve exact source hashes and all
   failures. Qualify runtime with no physiology and no Diet: HP still applies, no fabricated tracker.
2. Diet-only + runtime: group defaults zero, native full-hunger completed consumption awards once,
   full-group consumption still pays, creative/spectator/cancelled/no-payment Finish awards neither.
3. Physiology + accepted legacy Water bytes: load without typed API linkage, native ordinary intake,
   saturation/HP behavior and existing healing unchanged. Separately audit old Water autosip boundaries.
4. Optional typed Water fixture only by explicit provider binding: paid profile validates before source
   payment; first paid fraction immediately awards/charges; invalid/cancelled release does neither;
   held item changes do not re-resolve a paid dose; reload preserves dose; native final Finish adds nothing.
5. Real connected survival player (NOT FakePlayer), actual accepted Death's Door: nonlethal cost,
   lethal threshold entering ordinary injury/door path, repeated ordinary trauma/final death/revival;
   distinct source and accepted damage ledger, no arbitrary health setters or bypass-door tag.
6. Shield, armor, resistance, absorption and high Booze simultaneously: actual HP reduction matches
   native source cost, absorption remains unchanged, no attacking entity, stale attacker gets no kill
   credit, retaliation/lifesteal/kill reward loops absent. Ordinary unrelated damage remains unchanged.
7. Correct-tool versus wrong-tool mining; separate Grain perks retained only by Grain. Spice-only
   move/swim modifiers and no Fruit unlock duplication. Nectar amplification remains within final
   configured caps (defaults mining 40%, movement 20%). Native decay includes Spice.
8. Actual old player save: Earth does not migrate to Spice; all other states survive; no temperature
   guard/drift correction. New Spice save/reload and protocol 6 client packet read the same slot.
9. Dedicated remote client: negotiated SERVER settings at login and live reload match server math and
   numerical guide; disconnect/reconnect clears old config mirror. Real screenshot review of standalone
   Spice UI: HUD selects newmod badge if present, otherwise the identical physiology-owned copy; font
   always uses the owned copy. Other seven atlas cells and all atlas bytes remain unchanged.

## Optional physiology boundary
Upgraded physiology remains runnable without Better Spicy Farmers. `compat.SpiceBridge` has no newmod
imports/types in its outer API; `ModList.isLoaded` guards a nested `Loaded` class containing all direct
newmod links. Without the provider, intake/cost/benefits are zero, the owned zero-default Spice group
still exists and decays, and Earth never returns or migrates. The dependency is optional AFTER, not a
provider cycle. The font uses its own byte-identical generated badge and a vanilla group icon.

Actual separate JVM classpaths passed all public absent-provider fallbacks and the real present-provider
Loaded config/math/API delegates: `/home/dev/.tmp/spice-optional-classloading-20261026T221922Z`, with all
source/dependency/root immutable compiled-provider snapshot PRE/POST hashes identical. The standalone
JVM has no initialized Forge ModList; the present run calls Loaded directly. This proves actual class
loading/delegation, NOT native mod-list/bootstrap acceptance. The earlier PRE-hash preparation failure
against concurrently changing root build classes is preserved at
`/home/dev/.tmp/spice-optional-classloading-20261026T221747Z`; no JVM ran in that failed preparation.

Optional absent/present resource tests each passed 94 assertions on production badge selection and
actual font/PNG bytes; actual TOML/JSON metadata parsed successfully at
`/home/dev/.tmp/spice-optional-resources-20261026T222054Z`. Physiology's generated badge copy and both
source/native hashes are documented in its `art/SPICE-BADGE-PROVENANCE.md`. No new art license grant or
real-client visual acceptance is asserted.

## Actual bounded lightweight evidence
- `/home/dev/.tmp/spice-behavior-20261026T212357Z`: Java17 pure production tests PASS 12397 assertions,
  including canonical caps, dose bit-exact codec, per-portion cap nonlinearity, snapshot and Nectar.
- `/home/dev/.tmp/spice-water-abi-20261026T211159Z`: 8 ABI admission cases PASS including actual accepted
  Water ZIP; input SHA recorded. This is not an actual mod-loader run.
- `/home/dev/.tmp/spice-runtime-javac-20261026T212357Z`: actual cached Forge47.4.13 API compile PASS for
  runtime/API/core/inference/seasoning closure, no stubs; NOT pinned47.4.22 qualification. No native
  fixture compilation or physiology compilation is implied; typed provider binding remains root-owned.
