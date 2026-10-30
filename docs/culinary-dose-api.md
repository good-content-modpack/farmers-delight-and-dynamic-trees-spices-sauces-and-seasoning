# Optional culinary dose providers (source-only)

`SpiceApi.registerDoseProvider(ResourceLocation owner, BiFunction<Player, ItemStack, OptionalDouble> provider)` is a setup-only canonical per-portion override. It never depends on cooking. Providers must be pure/deterministic, accept null player and return empty for unmanaged items. Duplicate owners and registration after the first nonempty-stack resolution are rejected; multiple matching providers and invalid/negative/nonfinite doses fail closed.

A present dose is **actual intrinsic plus sauce Spice units per edible serving**, already divided by actual output yield. It replaces native inference, not adds to it. Never multiply by food quality or add the named sauce again. `SpiceApi.resolveUnits` is the shared authority used for display, Diet Spice gain and actual HP cost. No provider retains existing catalog/inference/seasoning behavior.

The central culinary completion owner must register `SpiceRuntime.registerExternalCompletionOwner(owner, predicate)` for its managed stacks, then call `SpiceRuntime.applyCompletedUnits(player, capturedActualUnits)` exactly once after actual paid portion commit. Existing ordinary Finish otherwise remains the HP-cost owner. Completion-owner registration also rejects duplicates and registrations after the first Finish. Do not call on preview/start/rejected unchanged result/cancellation. Physiology's culinary completion applies Spice Diet gain separately; do not replay native Diet consumption as well.

Existing paid beverages retain their reserve/partial-sip path. This API is not authorization to award whole-drink doses on fractional sips.

`CulinaryDoseProviderTest` covers absent providers, unscaled dose identity, duplicate/late registration, overlap and invalid values. Three direct JVM tests and direct real-mapped Java compilation passed under `/home/dev/.tmp/cooking-providers-20261028/`. These do not establish native transaction/HP attribution/UI or pack acceptance. No deployment/activation occurred.

Serialized Java17 Gradle `compileJava test stageRuntimeJar` subsequently passed in 57s (17 JUnit tests, 0 failures/errors/skips; standalone main-driven tests are not counted as JUnit acceptance). Source manifests, build log and exact staged JAR hash are retained in `/home/dev/.tmp/cooking-providers-20261028/gradle/provider-builds.json`. This is source-build qualification, not native/visual acceptance.
