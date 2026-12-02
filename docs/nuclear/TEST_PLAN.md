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

## Stage 04 foundation

| Check | Acceptance |
|---|---|
| Focused JUnit | `./gradlew :test --tests 'mods.eln.nuclear.*'` covers the fixed footprint, outward normals, address codec, unavailable status, finite work under each grade, exhaustion and corrupt save recovery. |
| Formation GameTests | `nuclear_reactor_formation_xn`, `_xp`, `_zn` and `_zp` place a kit through item use, verify all owned cells and exposed ports, replace a fragment, reclaim one kit and reject stale UUIDs. `nuclear_reactor_protected_placement` cancels the standard NeoForge event and verifies that every block and the kit roll back. |
| Gameplay GameTests | `nuclear_reactor_native_plant` uses real EA pipes, sided transfer, controlled start/stop and observed steam mass in the pipe. `nuclear_reactor_spent_backpressure` holds exactly one spent result through full output and releases it when a slot opens. |
| Persistence and sync GameTests | `nuclear_reactor_reload_and_sync` replaces the real block entity and checks fuel, charge, session lifetime, linked control and the public tracking tag. `nuclear_reactor_chunk_eviction` evicts both occupied chunk columns and checks loaded identity, disarming and no offline work. |
| Stage 03 regression | Re-run powered centrifuge, powered rod former, processing and graded item cases on the dedicated server. Check the recipe collision pass and compare the legacy registry manifest and historical goldens to the published checkpoint. |
| Queue C | Validate the committed manifest and model catalog with the repository runner's dry run. A local candidate needs its offline JAR and exact JUnit selector or named dedicated assertion. Every candidate also runs at least one dedicated server check. Review each candidate's diff and retest the accepted set after integration. |
| Client handoff | Following Terra's asset delivery, verify normal world interaction, authored port hit targets and collision in four facings, two-client session and telemetry behavior, and annunciation outside target tracking range. A complete turbine-to-load plant and the full dedicated suite remain integration gates. |

## Stage 05I integration

- Run `nuclear_reactor_formation_xn`, `_xp`, `_zn` and `_zp` for the rotated solid cell shapes, exact two face centres and public fragment routing metadata.
- Run `nuclear_reactor_linked_panels` for binding through normal item use, button hit actions, authorization, independent telemetry, saved identity and rejection after replacement at the same coordinates.
- Run `nuclear_reactor_turbine_load` for an initially cold existing steam turbine, an EA pipe route from the placed reactor and a 48 V heater. Compare positive measured steam output, turbine consumption, generated power and heater temperature against the dry baseline.
- Record the two clients' native F2 views and distinguish actual menu, inventory and remote interactions from server-side tests. Keep visual defects with Terra and compare dedicated regression failure identities with the Stage 04Q baseline.

## Stage 06 and Stage 07

- Run the exact clean production archive in the dedicated nuclear selection and the full dedicated suite. Exercise both hazard switches off, both on, and each individually off. Record the active configuration from the checks and compare the three historical failures by assertion and affected item.
- With two native clients on the matching archive, produce distinct nonzero server exposure values by ordinary sampling. Verify each owner receives their own value and an independently tracked peer receives no attachment. Recheck the peer immediately after death and respawn, login, a dimension round trip and a world restart before giving either player another sample. Verify the first marker receipt and bounded radius across reload and repeated failure of the same identity. Use the native passive-read and eviction fixture for unloaded checks.
- Run the fresh manual turbine-to-load check independently of the fixture. Use ordinary item placement, bucket loading, native pipe-kit clicks and linked control. Record the cold baseline and post-start steam, turbine electrical output and load temperature.
- After candidate and art delivery, run the [Stage 07 integration checks](STAGE07_INTEGRATION.md) on the exact JAR. Include both client GUI scales and legacy saves, wrong and overfull stacks, stale automation and menu paths, native rollback, reload and break, and two-player arbitration. Regenerate English and recheck registry, recipe and acquisition baselines.

## Stage 08

- Compare the exact production JAR, embedded clean runtime revision and legacy registry manifest to the archived checkpoints. Build again from a detached checkout. Check the included license and attribution, dependent library notices and raw resource paths. Run datagen twice and compare hashes against both the runtime source tree and the first run.
- Qualify the AWG transition family independently of the general regression. Record the native emitted item at the cut and keep the later topology and electrical checks. Check the archived flake evidence against the new result.
- Run `nuclear_qualified_plant_grade_1`, `nuclear_qualified_plant_grade_2` and `nuclear_qualified_plant_grade_3` through one complete charge and cooldown. Confirm connected, loaded existing machines, paid work, a native powered feed, bounded steam pressure, electrical load and one spent result. Combine that fixture evidence with the archived player-laid plant and fresh native acceptance.
- Exercise naturally generated ore on a disposable survival world. Record ingredient or workshop setup separately from native harvesting, crafting, process work, construction and recipe discovery. Verify the JEI plugin and compare the live acquisition graph and recipe collisions.
- Record the wall time and game ticks from two-client testing. Include a period of normal loaded operation, shared storage, chunk transitions, reconnects, dedicated restart, equipment and an owner-only score. Use the separate packaged configuration matrix for default-off and independent switch behavior.

## Local candidate recovery

`tools/nuclear/run-qwen-verified.py` still accepts committed version-2 manifests. A manifest with no `base_commit` starts worktrees at the supplied `--base` revision. A manifest may pin the same full `base_commit` in every task. The pin must be an ancestor of the commit containing the manifest. The runner creates independent candidate branches by default. Existing invocations can keep `--no-merge`.

Use `--recover` to allow one fresh local attempt after a compiler error, a JUnit assertion failure or a named dedicated GameTest failure. Both attempts share the original model minutes, validation minutes and global deadline. An exact diagnostic excerpt and the candidate diff go into the fresh context as data. Only scope-checked changes are copied, including permitted untracked source. The original index and worktree stay available. Dependency failures, infrastructure failures, deadlines and scope violations go to review. Recovery can also defer if the original budget has expired or the prompt will exceed its size bound.

Each successful attempt passes the offline JAR build, the selected root JUnit tests and the original dedicated GameTest gate where specified. After a JUnit assertion failure, a compiled candidate still runs its selected dedicated cases within the same validation deadline. Review the candidate commit before integrating it. The output directory contains prompts, untouched original and recovery logs, classified diagnostics, `attempts.jsonl` and task-level `results.jsonl`. These two files retain invocation order and candidate commit provenance. Dry run validates the committed manifest with no model or worktree activity.

```bash
source ~/.config/eln/java-env.sh
python3 tools/nuclear/run-qwen-verified.py --base 03c5b99ce0aa8b90e13c817df00d9e666545a726 \
  --phase hazards --only failure-receipt-codec panel-live-reload-fixture --limit 2 --hours 2 \
  --profile local --provider lan-ollama --model qwen3.8:27b --ollama-url http://192.168.1.217:11434 \
  --context 98304 --compact 85000 --catalog "$HOME/.codex/qwen96k-model.json" \
  --gradle-home "$HOME/.gradle-eln-nuclear-qwen-v3" --check-minutes 12 --recover --dry-run
python3 -m unittest discover -s tools/nuclear -p 'test_run_qwen_verified.py'
```
