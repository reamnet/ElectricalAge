# Nuclear test plan

Keep test worlds and reports disposable. Build with the two pinned JDKs and a dedicated Gradle cache. Run Gradle tasks serially in the nuclear worktree. Keep `golden/1.12` and the legacy registry manifest intact. See [project test commands](../testing.md).

## Stage 01 acceptance

- Record the clean busbar source revision and newly measured baseline suite results in [Progress](PROGRESS.md). Preserve named baseline failures when comparing results.
- `./gradlew :test --tests mods.eln.nuclear.NuclearGradeTest` checks the bounded persistent codec and network codec.
- `./gradlew runGameTestServer -PelnGameTests=nuclear_reference_concentrate,recipes_no_two_alike,jei_every_item_reachable,ore_drops_raw,golden_recipes` checks the real registry and recipe manager, stack identity and persistence, crafting conflicts, existing ore behavior, the acquisition audit and the historical recipe comparison. The harness reports JEI's historical failure separately.
- Verify the actual vanilla model reference resolves, the language output matches its provider, the old IDs and historical goldens have no diff, and `./gradlew :jar` contains the item, recipe and translations. Use the kit runner's committed-queue `--dry-run` preflight.
- Stage 01 is a material test. User placement, fluid hookups, menus and multiplayer are checked after those features exist. Terra owns in-game visual inspection.

## Queue A review

- Check every task diff against the queue's literal path allowlist. Verify that every intermediate registry declaration packages and that the final recipe IDs, unlocks and generated translations agree. Run a fresh dedicated GameTest server for recipe decoding. A successful `:jar` alone does not load recipes.
- Craft all three grades using test stacks, and assert counts, exact grade and the selected IDs. Reject wrong item identities, removed grades, cross-grade assembly and incomplete grids. Test on both sides of the stack count boundary and verify that renamed inputs still work.
- Verify ore only after an ore block, matching item and assets, loot and generation hook exist. Use a fixed seed across new Overworld chunks, confirm mineable tags and tool levels, test silk-touch and normal/fortune drops, and confirm existing ore placement is unchanged. Test dimension and biome restrictions and no retrogen.

## Later checkpoints

| Slice | Required coverage |
|---|---|
| Powered processing | Count paid EA energy, including the last step. Test stalled and brownout starts, blocked outputs, interrupted/reloaded progress, invalid or max-grade input, and simultaneous player, hopper and menu operations. Verify conservation and no grade upgrade through crafting or inventory movement. |
| Formation and placement | In actual Minecraft, use normal interactions, rotate all four ways, stand on and collide with the housing, try an obstructed footprint and a chunk boundary, break at origin and edge, reclaim once, and check water/steam ports with native pipes. Record screenshot paths and actual port locations. |
| Power chain | With the existing turbine and generator under load, measure paid fuel work, heat into water, steam mass/energy flow, shaft output and delivered EA energy. Test blocked steam, wrong inlet fluid, reversed pipe, zero downstream demand, cooling interruption and stable reconnection. Compare solver stalls and conservation to existing boiler plant fixtures. |
| Control and annunciation | Test link to loaded correct target, unknown/moved/unloaded target, cross-dimension and stale UUID rejection, command authorization, range and rate limiting. Inspect the separate physical annunciator in the client with open and closed controller menus. Connect two clients to one dedicated server and verify tracking, GUI sync and simultaneous input. |
| Lifecycle and hazards | Test dry cold, powered dry, partial refill, graceful stop, residual heat recovery, repeated failure and restart. Test configuration toggles, bounded contiguous effects across chunk boundaries, expiry and cleanup, persistence after reactor removal, and increasing carried exposure by grade. Verify unloaded areas receive no updates or forced tickets. |
| Packaging integration | Re-run the full unit and dedicated GameTest suites and compare failure identities against the recorded baseline. Validate save/reload and asset/data pack decoding with the packaged JAR on dedicated server and matching client. Check the embedded revision and SHA-256. |

Prefer the existing `TestCase` and fixture hooks from `ElnGameTests`, `OreDropCases`, `HpPlantCases`, `ShaftPlantCases` and `GuiPacketFuzzCases`. GameTests prove state and conservation. Client placement, rendering, sound and multiplayer each require their own evidence.

## Stage 03 overnight queue

- Queue B keeps all 26 tasks present at `e44437305` and adds 14. Each server test task has a named passing assertion so a pre-existing check or a misspelled case cannot satisfy its gate. Recipe data changes also trigger the native server recipe load and collision check. The queue's negative recipe test exercises the native codec with malformed grade data.
- The rod former work and automation tasks exercise the registered material stacks, both input roles, component-bound payment, output backpressure and exact consumption. Reload restores only valid bindings at the same configured cost. The powered device and its final per-side capabilities get their own real node tests after integration.
- Fixed-seed placement tests the decoded feature in a disposable fixture. The separate biome and Fortune checks use the loaded biome and loot registries. A fresh-chunk generation check remains part of Stage 03 integration.
- Review independent candidates individually. The runner's exact-path, build and assertion gates provide evidence for review. Re-run the impacted tests together after integration, especially where multiple candidates extend the same case.
