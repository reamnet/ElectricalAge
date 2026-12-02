# Nuclear expansion progress

## Stage 01 baseline

The nuclear worktree branches from `cdc85c88d519d098c7262aa482037055b3cb43d7` (Record final busbar regression and packaging results). Its starting checkout was clean and matched the busbar-circuit base. The legacy ID manifest's Git blob is `8e412fbbe58a754e801b7adf6cab524233c2fc30`.

Validation used Java 25 and 21 from `/tmp/eln-port-java-env.sh`, with a separate cache under `build/nuclear-stage01/gradle`. Commands ran serially. Test worlds and raw evidence are under the ignored `build/nuclear-stage01/` paths.

| Check at the base revision | Result |
|---|---|
| `python3 tools/mctest/mctest doctor` | Both JDKs and desktop tools present. RCON settings and live client/server were unavailable in this worktree. The direct Gradle GameTest runner booted a dedicated server. |
| `./gradlew --offline --no-daemon --max-workers=2 :test :cad:test :fluidcore:test` | The unfiltered root run was interrupted before JUnit wrote a summary. The captured thread dump showed `RouterDifferentialTest.pipesRouteAsBefore` still executing. |
| `./gradlew --offline --no-daemon --max-workers=2 :test --tests mods.eln.sim.ThermalUnitsTest --tests mods.eln.sim.fluid.FluidCoreTest --tests mods.eln.api.MachineCoreTest :cad:test :fluidcore:test` | Exit 0. 39 focused root tests passed. The existing task reports show 18 CAD passes restored from cache and 102 fluid-core passes with two skips. XML in `baseline-junit/`. |
| `./gradlew --offline --no-daemon --max-workers=2 -I build/nuclear-stage01/gametest.gradle runGameTestServer` | 2,201 of 2,204 passed. Gradle exit 1, server exit 3. The required failures were `golden_descriptors`, `golden_slots` and `jei_every_item_reachable`. Only `nibble_memory_chip` was unreachable among 936 listed items. The server reported 17.28 minutes. Evidence in `baseline-gametest.log`. |

## Stage 01 files

- `docs/nuclear/ARCHITECTURE.md`, `API.md`, `TEST_PLAN.md`, `ASSETS.md` and `qwen-queue-a.json` define the implementation boundary and handoff.
- `src/main/java/mods/eln/nuclear/NuclearContent.java`, `NuclearGrade.java`, `NuclearLang.java` and `NuclearMaterialItem.java` add the material, data component, translation source and tooltip.
- `src/main/java/mods/eln/registry/ElnRegistry.java` adds the registration and tab hooks. `src/main/java/mods/eln/datagen/ElnLang.java` calls the expansion's language map, with output in `src/generated/resources/assets/eln/lang/en_us.json` and its tracked checksum in `src/generated/resources/.cache/23faabe202ebbbe822376d02b4ea7a6d3a181c72`.
- `src/main/resources/data/eln/recipe/nuclear_concentrate.json` adds the reference survival recipe. `src/main/resources/data/eln/advancement/recipes/misc/nuclear_concentrate.json` unlocks it.
- `src/main/java/mods/eln/gametest/cases/NuclearMaterialCases.java`, its registration in `src/main/java/mods/eln/gametest/ElnGameTests.java`, and `src/test/java/mods/eln/nuclear/NuclearGradeTest.java` cover the reference slice.

## Stage 01 verification

The tested implementation is commit `5cadfedc9e6dd8065a2c386d323b6a525ebd9dec`. The handoff commit adds the version 2 queue.

| Command | Result |
|---|---|
| `./gradlew --offline --no-daemon --max-workers=2 :test --tests mods.eln.nuclear.NuclearGradeTest :jar` | Exit 0. Two grade codec tests passed. The production JAR contains the registration and grade classes, recipe, advancement and translations. Evidence in `slice-unit-jar.log`. |
| `./gradlew --offline --no-daemon --max-workers=2 runClientData` | Exit 0. Of 4,511 tracked outputs, datagen wrote only the English language file and updated its checksum. Evidence in `slice-datagen.log`. |
| `./gradlew --offline --no-daemon --max-workers=2 -I build/nuclear-stage01/slice-gametest.gradle runGameTestServer -PelnGameTests=nuclear_reference_concentrate,recipes_no_two_alike,jei_every_item_reachable,ore_drops_raw,golden_recipes` | Five of six passed. Gradle and the server both exited 1 for the same historical JEI failure. `nibble_memory_chip` remained the only unreachable item, now among 937 listed items. The reference recipe, item-model reference, grade ingredient, stack separation, NBT and network codec all passed. The recipe overlap check found zero clashes across 2,008 recipes. Existing ore drops and historical recipes passed. Evidence in `slice-gametest.log`. |
| Queue and registry checks | Both recipe JSON files, the generated English JSON and Queue A parsed with no duplicate keys. The kit validator accepted all 17 tasks. The registry manifest, historical goldens, solver and existing assets have no edits. |

## Handoff

Queue A covers material registration, grade-preserving crafting, recipe unlocks, localization and bounded tests. The first pilot task is `register-rod-blank`. Validate the reviewed candidate in the live recipe manager and regenerate the English checksum during hosted integration. Grade 1 is available through the reference recipe. Grades 2 and 3 are testable through stack components now and have a survival route once the centrifuge ships.

Ore registration, loot and worldgen wait for Terra's ore blockstate and models. Once that dependency is available, configured and placed features, mining tags and loot are suitable nonvisual tasks. The kit runner excludes `neoforge/biome_modifier` paths, so enabling the new feature needs a hosted integration edit. The first ore stage should replace the reference concentrate recipe once the survival processing route is ready.

Materials use the vanilla clay-ball item definition pending Terra's asset pass. This slice has no placeable nuclear machine, port, reactor state, hazard, GUI or SCADA control. Client placement, visual inspection and multiplayer remain feature-stage tests.

## Queue A integration checkpoint

The reviewed candidate consists of 15 commits from `9a555b273` through `b86879db46fe50cd8cb5e3acd5a9b664ccfac05f`, based on `18f51e48a`. The correction and recovered test commit is `ad30957fd` (see `git rev-parse ad30957fd` for its full identity). All 17 queue tasks are represented: three material registrations, seven recipes, three unlock advancements, translations, and three test tasks. Candidate paths were checked against the literal queue allowlists; there are no Qwen-authored graphics. Existing IDs, native solver and historical goldens were unchanged.

Review found that the three assembly recipes used `ingredients` where this Minecraft version requires `key`; the initial dedicated-server run failed registry loading on all three. The correction uses `key`. The rod-blank advancement had an extra recipe criterion and was corrected to the requested inventory criterion. The assembly test's missing-rod grid lacked its third slot and was corrected. The failed rod-forming worktree contained an extra blank line at EOF; its test was recovered and corrected, including a direct component-absence check. The failed unlock-test worktree failed offline dependency resolution; its Java pattern-variable scoping also required correction. No tests or snapshots were weakened.

Changed files comprise `NuclearContent.java`, `NuclearLang.java`, the generated English language file and checksum, `NuclearMaterialCases.java`, `NuclearRecipeUnlockTest.java`, the seven `nuclear_rod_blank`, `nuclear_fuel_rod_grade_1` through `_3`, and `nuclear_fuel_assembly_grade_1` through `_3` recipe JSONs, and the three matching blank, rod and assembly advancement JSONs.

| Check | Actual result |
|---|---|
| Baseline `:test --tests mods.eln.nuclear.NuclearGradeTest` at `18f51e48a` | Passed: 2 tests. |
| `./gradlew --offline --no-daemon --max-workers=2 :test --tests mods.eln.nuclear.NuclearGradeTest --tests mods.eln.nuclear.NuclearRecipeUnlockTest :jar` | Passed: 5 JUnit tests and production JAR, after corrections. |
| `./gradlew --offline --no-daemon --max-workers=2 runClientData` | Passed; one generated checksum refreshed. |
| `./gradlew --offline --no-daemon --max-workers=2 -I build/nuclear-stage01/slice-gametest.gradle runGameTestServer -PelnGameTests=nuclear_reference_concentrate,nuclear_rod_forming,nuclear_fuel_assembly,recipes_no_two_alike,golden_recipes` | Initial run failed to load the three assembly recipes; corrected retry passed all 6 required tests. Recipe overlap reported 0 clashes among 2,015 recipes. Dedicated-server dev runtime; evidence in ignored `build/nuclear-stage01/queue-a-gametest*.log`. |

The full suites were not rerun at this checkpoint. The previous full GameTest baseline had three named failures and the unfiltered root unit run was interrupted, as documented above. Queue A materials still use the vanilla placeholder model; no visual, survival placement, multiplayer, ore, machine, or save/reload gameplay validation was performed here. Next: Stage 03 Terra asset inventory and finished material/ore artwork, registration and worldgen, then powered centrifuge with dedicated tests and actual client evidence. Rod forming machinery remains a later checkpoint if the centrifuge fills the stage. Run the required full integration and pre-push checks before publishing.

## Stage 03 preliminary recipe boundary checkpoint

Commit `8116108ce` extends `src/main/java/mods/eln/gametest/cases/NuclearMaterialCases.java` with tests that use full stacks and reject a different item carrying a forged grade component, for each grade. With `GRADLE_USER_HOME=build/nuclear-stage01/gradle`, `./gradlew --offline --no-daemon --max-workers=2 -I build/nuclear-stage01/slice-gametest.gradle runGameTestServer -PelnGameTests=nuclear_rod_forming,nuclear_fuel_assembly` passed all 3 required tests on a dedicated dev server; the ignored log is `build/nuclear-stage01/stage03-recipe-boundaries.log`.

Stage 03 is not implemented: the clay-ball item reference, all final material/ore art and client inspection, ore block registration and generation, centrifuge and powered rod forming remain outstanding. A generated fuel-assembly concept is not a finished or integrated asset. The wire machine accumulates work from accepted electrical solver steps; the centrifuge must additionally bind progress to input identity and components and validate it on reload before committing inventory changes. Start the next session with the material/ore asset slice and its client inspection, then implement the centrifuge against that contract. No supplementary Qwen queue is ready: the ore tasks depend on the missing Terra assets and current later-machine interfaces do not exist. Full pre-push verification and push remain outstanding.

## Stage 03 ore and material slice

Implementation commit `cab5e6dc9` adds authored block/item models and reproducible 16-pixel PNGs, two new ore blocks, their raw drop, mining tags, loot tables, additive Overworld generation and a raw-ore-to-grade-1 concentrate recipe for the existing macerator. `docs/nuclear/ASSETS.md` maps the IDs to exact asset paths; `tools/nuclear/create_textures.py` is the Pillow source. `NuclearContent.java`, `NuclearLang.java`, `ElnModels.java`, `ElnMachineRecipes.java`, `NuclearMaterialCases.java`, `OreDropCases.java`, generated English and its cache, and the assets and data listed by `git show --stat cab5e6dc9` changed. No legacy manifest or golden was edited.

With the dedicated `build/nuclear-stage01/gradle` cache, `./gradlew --offline --no-daemon --max-workers=2 runClientData :jar -I build/nuclear-stage01/slice-gametest.gradle runGameTestServer -PelnGameTests=nuclear_reference_concentrate,nuclear_rod_forming,nuclear_fuel_assembly,ore_drops_raw` passed five required tests. An initial attempt encountered duplicate authored/generated blockstates; excluding the authored blocks from the fallback generator and removing the two untracked stale outputs resolved it. After the macerator recipe and ore drop checks, `./gradlew --offline --no-daemon --max-workers=2 :jar -I build/nuclear-stage01/slice-gametest.gradle runGameTestServer -PelnGameTests=ore_drops_raw,nuclear_reference_concentrate` passed three required tests. Both ores dropped raw ore, silk touch returned the block, and iron but not stone picks met tool requirements. The test confirms the macerator recipe exists; powered operation and its output are not yet tested. Logs are under ignored `build/nuclear-stage01/stage03-ore-check-retry.log` and `stage03-ore-drop.log`.

`runClient` launched the actual client and logged atlas construction, but `scrot` captured black desktop and window images on this session's XWayland desktop, despite a viewable Minecraft window. No normal placement, inventory visual inspection or client screenshot evidence was obtained. Worldgen fixed-seed distribution and fortune drops remain untested. The fictional centrifuge, grade upgrade, GUI, animation, powered rod forming, full regression, Qwen supplementary queue and push remain incomplete. Next: restore an observable client desktop, verify/correct these models, then implement the centrifuge and its conservation, reload and interruption tests; do not treat this slice as Stage 03 completion.

## Stage 03 centrifuge checkpoint

Commits `684e4eb0d` and `4977422b2` add component-aware fictional grade conversion and its paid, input-bound, serialized work state. `0e618b7ec` adds a checked CAD model. `873d50413340bff25a371376a175875cf1291c2f` registers the centrifuge as `eln:nuclear_centrifuge` at the new transparent-node ID 8300, adds the EA Machine API consumer, sided inventory, switch, periodic publication, GUI, renderer, control LEDs, item icon, shaped recipe and advancement. The legacy solver is unchanged. See `git show --stat` for exact changed paths; no historic golden snapshot was changed.

- `./gradlew --offline --no-daemon --max-workers=2 generateCadModels` passed its geometry checker with 74 models. The initial five-angle model preview used `:test --tests mods.eln.cad.DeviceModelPreviewTest -PcadPreviews=$PWD/build/nuclear-stage01/previews -PcadPreviewModels=nuclearcentrifuge`; an initial relative output directory failed, the absolute existing directory passed. The control LEDs and lever were added afterward and passed the CAD checker; the old preview predates them.
- `./gradlew --offline --no-daemon --max-workers=2 :jar -I build/nuclear-stage01/slice-gametest.gradle runGameTestServer -PelnGameTests=nuclear_powered_centrifuge,nuclear_centrifuge_work,nuclear_processing_boundary` passed four required tests at `873d50413`: wired EA conversion consumed one input and recorded 80,000 fictional work joules, work tests covered an input-grade swap, reload, and an output obstruction during completion. Harness node save/restore checks also passed. `stage03-device-final-check.log` is under ignored `build/nuclear-stage01/`.
- Prior to the final LED/menu change, the recipe collision test passed with zero clashes among 2,016 recipes. Datagen succeeded after adding the item icon. The resulting JAR contains the centrifuge model, icon, item definitions and recipe. A complete repeat datagen, full test suites and pre-push gate have not been run.
- Client: F2 writes usable native screenshots even though X11 captures are black. In a disposable singleplayer survival world with commands enabled, `/give` supplied a machine and concentrate; normal right-click placement, menu interaction and input insertion worked. Saving, quitting, reopening and inspecting the same machine retained its input. Screenshots are listed in `ASSETS.md`. The observed overlapping menu hint was removed afterward, and the final menu and status-light revision still need in-game inspection. This did not test a wired client operation, multiplayer or all orientations.

### Supplementary local Qwen queue

`docs/nuclear/qwen-queue-b.json` began as the nonvisual processor verification queue and reached 26 tasks at `e44437305`. The repository runner extends version 2 with dedicated server validation. Use the current launch below.

Remaining Stage 03: powered rod manufacturing through a component-aware two-input machine path, configurable options and JEI support, powered interaction and automation/reload tests on the actual node, final client GUI/model/port and multiplayer checks, fixed-seed ore-generation and fortune validation, repeat datagen, full regression versus the baseline, and push. The existing plate/macerator recipe path matches item identity but not grade; do not use it for graded inputs without solving that contract. Run the final pre-push checks and investigate failures before publishing.

## V3 transition and overnight handoff

Stage 01 and Queue A are complete. Stage 03 has the full material/ore slice, macerator registration and the wired centrifuge through the final menu-spacing checkpoint `e44437305`. The actual powered rod former still needs a node, EA Machine consumer and presentation. `RodFormerRecipe` supplies its component-aware material and slot contract. Queue B adds the independently testable work and inventory pieces, automation and reload tests, powered macerator tests, ore verification, recipe and JEI data checks, and small reactor save values. It has 40 tasks with two direct dependencies on the rod work task. The V3 Stage 03q run uses Queue B. Later reactor and hazards work can use new named queues without reusing B.

Use the repository runner from this clean branch. Each task gets a fresh Codex session in its own worktree. `--no-merge` leaves candidates on their individual local task branches. The two rod follow-ups start from the validated work candidate. Logs, exact prompts, candidate SHAs and `results.jsonl` are under the printed run directory. Review the diffs and integrate accepted patches before wiring the device. Multiple independent test patches to the same fixture may need conflict resolution during review.

```bash
cd ~/projects/electrical-age-port/ElectricalAge-nuclear
source /tmp/eln-port-java-env.sh
python3 tools/nuclear/run-qwen-verified.py \
  --base HEAD --phase b --hours 20 --limit 40 \
  --profile local --provider lan-ollama --model qwen3.8:27b \
  --ollama-url http://192.168.1.217:11434 \
  --context 98304 --compact 85000 --catalog "$HOME/.codex/qwen96k-model.json" \
  --gradle-home "$HOME/.gradle-eln-nuclear-qwen-v3" --check-minutes 20 --no-merge
```

Use this command on the committed preparation checkpoint. Adding `--dry-run` validates the committed queue and catalog without starting model sessions. The 20-hour cap is an upper bound. With the previous local task pace and dedicated server worktree checks, allow roughly 4–8 hours if tasks finish normally. Long retries and individual timeouts can extend the run. The Windows Ollama server must expose the requested 98,304-token context. The runner verifies it through the same API used for inference.

The first Qwen cache lacked offline JUnit resolution metadata. A separate cache cloned from the validated Stage 03 Gradle home passed the offline production JAR, five focused JUnit tests and nine required dedicated server tests. Evidence is in ignored `build/nuclear-overnight/cache-prime-v3.log` and `preparation-offline.log`. The previous full baseline failures remain documented above.

The runner validated all 40 entries in dry-run mode. After the Windows Ollama restart it loaded the original `qwen3.8:27b` tag at 98,304 tokens through the Responses API. A single `rod-recipe-contract` smoke attempt at preparation commit `c7ea448ad` passed the clean-worktree offline JAR build and all three required dedicated server tests, including the new named assertion. Its independent candidate is `7eab34adf47347632c0bd93f74a0999e1aa780bc`, with logs under the directory recorded in `build/nuclear-overnight/runner-smoke.log`. The overnight launch above has all 40 tasks available.

Next hosted work starts with Sol reviewing Queue B and establishing the rod-former power and registration handoff. Terra then supplies its CAD, icon, indicators and two-input menu layout and checks the shipped Stage 03 art. Sol completes device wiring, powered progression, the JEI handoff, fresh-chunk/survival verification and the Stage 03 integration gate before moving to the reactor core.

## Queue B integration and Stage 03 engineering

Queue B ran from `b708eb903a078f00b30434ed1c759f35020c6097`. Its task worktrees, exact prompts, runner logs and `results.jsonl` are under `../ElectricalAge-nuclear-qwen-runs/b-20261129-022014-1019802/` relative to this checkout. Implementation commit `78ef580a79a32a8cad9e47e33d98dab2e1428889` integrates **40 of 40 requirements**. All 28 successful candidates were checked against their original allowlists and base, then their shared test hunks were composed together. Ten failed tasks were repaired from their preserved source and both dependency-blocked tasks were completed. The V3 runner and its dedicated GameTest gate retain their original implementation and queue.

| Recovered task | Diagnosis and resolution |
|---|---|
| `rod-former-work` | The candidate used the wrong CompoundTag getter types and captured a mutable local in its energy callback. The repaired work uses exact NBT tags, binds both input component maps, caps the final request and rechecks the live inventory after the callback. |
| `macerator-nuclear-reload` | Removed the invalid reflection import and verified progress and the one-item result on the reconstructed native macerator. |
| `ore-fixed-seed-vein`, `ore-biome-overworld` | Updated the live feature and biome API calls for Minecraft 26.3 and reconciled the shared worldgen case with the independently accepted dimension test. |
| `recipe-decoder-bad-grade` | The runner rejected an out-of-scope compiler argument file. The allowed source was repaired and revalidated using the registry-backed native codec. The generated compiler file stayed in the original worktree. |
| `ore-fortune-drops` | The dedicated test looked up a block ID where the loot table needed the block's actual table key. Both ore variants passed the bounded seeded rolls through the corrected native lookup. |
| `work-no-power`, `work-invalid-delivery` | Replaced the unsupported stack equality call and fixed the lambda capture. Both tests retain their inventory and paid-work assertions. |
| `work-output-full` | The dedicated test compared a stack clamped to its 64-item maximum with its 99-item container limit. The corrected fixture uses the effective per-item capacity and proves that full output retains partial work through reload. |
| `recipe-book-live` | Repaired Java pattern scope and Gson array access. The live check resolves every expected reward, including the new rod former unlock, and assembles both machine recipes. |

`rod-former-interruption` covers disable, separate input swaps and a blocked final commit. `rod-former-saves-config` covers named stack round trips, different configured cost, invalid tags and final completion after reload. The overnight failures were source or fixture defects and one generated-file allowlist rejection. The earlier cache-prime log separately records missing offline JUnit metadata. That condition was absent from these ten overnight failures.

The rod former is a registered 230 V, 2 kW EA consumer with a synced fictional work-cost setting, component-aware input binding, native item automation, a three-slot menu, save/reload and client publication. JEI has two centrifuge upgrades and three grade-preserving rod-forming entries. Stage 03 keeps the hand crafting recipes during the survival progression review. The stock model, icon and menu provide interim presentation. Terra's next task is the [Stage 03V rod former asset contract](ASSETS.md#stage-03v-rod-former-handoff). Sol then wires the delivered assets to the renderer and switch and verifies the packaged client and dedicated-server interaction.

A subsequent text-only Qwen queue could extend the native rod former tests to runtime config reload and both power flanks in all four rotations. It could also turn the fresh-chunk audit into a repeatable standalone check.

### Verification

Logs and test worlds are under ignored `build/nuclear-queue-b/`. Validation used the pinned JDKs and the verified offline V3 Gradle cache. The full Gradle build and tests use a separate checkout with its own compiled outputs. The GameTest run uses the documented disposable server directory and the original 1.12 goldens.

| Check | Result |
|---|---|
| Queue B combined dedicated server | 30 required tests passed, including the 39 named Queue B assertions across shared cases and the new placed rod former and JEI cases. The placed rod former drew 80,000 work joules across a reload, preserved both inputs while disabled or blocked, and produced exactly one grade-3 rod. |
| Recipe correctness and registry | Zero collisions among 2,017 crafting recipes. Both machine recipes and all expected live unlock rewards resolved, and malformed graded JSON failed decoding. The old manifest entries match the Stage 01 and Queue B bases. The sole added Queue B manifest key is transparent node 8301. The nuclear alarm remains at 6592. |
| Focused JUnit, CAD and fluid core | 65 root tests passed, including the reactor-save-values requirement, nuclear codecs and recipe unlocks, native machine accounting and GUI layout checks. CAD passed 18. Fluid core passed 102 with two existing skips. |
| Full build and unfiltered JUnit | `build test` passed at `59de4d54ec`. Root JUnit reported 1,439 passes and six skips across 1,445 tests. CAD passed 18 and fluid core passed 102 with two skips. |
| Full dedicated server regression | At `59de4d54ec`, 2,228 of 2,231 required tests passed in 19.37 minutes. The failing case IDs were `golden_descriptors`, `golden_slots` and `jei_every_item_reachable`. The 611 descriptor differences and 366 slot differences match the Stage 01 baseline assertion for assertion. The JEI audit also exposed missing acquisition pages for the two nuclear ores and raw ore, alongside the existing unreachable `nibble_memory_chip`. |
| Final JEI follow-up | Added a player-facing ore acquisition page and fed the nuclear processing pages into the same survival acquisition graph as the oil pages. The combined dedicated rerun passed 30 of 31 required tests. Only the historical `nibble_memory_chip` still failed reachability. Every Queue B assertion and the ore page check passed. The final JEI change also passed the 65 focused JUnit tests. |
| Repeat datagen | Zero writes and no generated tree diff. |
| Production JAR | Built from the clean render-wiring revision `59de4d54ec0cb1c3cca9658808a378b7aad0f982`. Embedded revision `59de4d54ec0c`, SHA-256 `ee299e90c225d2f4e096ffab1273f61f0602d4ae858ab05f8c65f2045fc1be8e`. The JAR contains the device classes, model references, recipe, unlock and translations. The packaged JAR passed six dedicated tests with the rod former set to 72,000 work joules. |
| Fresh normal world | A dedicated server loaded that JAR and generated a disposable Overworld with seed 123456789. Of 64 saved full chunks near the origin, 40 contained the stone ore palette entry and 61 contained the deepslate entry. The fixture server also established that the live biome modifier adds the placed feature to tested Overworld biomes and excludes Nether and End controls. |

The first full run surfaced missing visibility on the interim housing. Commit `59de4d54ec` enables the native block model render shape. The existing publication catalog then passed 718 of 718 devices without a change to its assertions. The two modern processors use the historical harness's existing classification for new devices. Legacy rows and historical golden files retain their original checks.

## Stage 03V graphical handoff

The powered rod former has a checked, one-cell CAD asset, palette atlas, terminal plates, movable press, switch and three indicator parts; a matching 16 × 16 inventory icon; a three-slot/two-input EA screen layout and screen presentation; and a client-only animation helper. Sol's integration remains required: the registered device still uses the engineering checkpoint housing and generic menu. Exact part names, dimensions, geometry, inputs, screen coordinates and integration steps are in [ASSETS](ASSETS.md#stage-03v-graphical-delivery).

The centrifuge CAD now has both standard floor terminals matching its two powered flanks, with terminal hitboxes specified. Its runtime descriptor still needs the visual cable-lug and hitbox opt-ins. Five-angle CAD previews show both models with textures. A magnified pixel review of the existing material and ore textures found them present and consistent. No material or ore files were regenerated or changed.

The checked CAD build and focused `LayoutTest` plus `DeviceModelPreviewTest` passed. The first preview invocation failed because its output directory did not exist; creating it resolved the failure. A dev client reached resource loading, but its window was not exposed to the available X11 input tool, so no new native F2 screenshot, live animation, menu interaction, power terminal, rotated collision or material-in-game evidence is claimed. These checks remain for the integrated model and screen. The `mctest doctor` also reported absent server properties in this worktree. This stage does not implement Stage 04 or alter machine simulation, recipes, inventory behavior or persistence.

## Stage 03I final integration

Started from `30c34a5ca`. The rod former now uses the supplied CAD housing, press, toggle, indicators, status renderer, item icon and two-input screen. Both processors use their CAD hitboxes and native flank floor lugs. The first dedicated run exposed vanilla's cached full-block collision and a rod former lever tip outside the supplied selection box. Both blocks now request dynamic shapes. The former's control hitbox extends 0.8 px farther toward the lever tip. The rendered meshes, textures and GUI artwork retain the handoff assets.

The [survival review](ARCHITECTURE.md#stage-03-survival-progression) keeps the existing hand recipe IDs and unlocks. Maceration is the powered ore route, the centrifuge gates grades 2 and 3, and the former supports automation. The grade and item counts agree across both rod-forming routes. The registry manifest and historical golden files match the checkpoint.

| Check | Result |
|---|---|
| Focused JUnit | 66 passed. Covers nuclear codecs, recipe unlocks, EA machine accounting, layout and hitbox rotation. |
| `build test` | Passed. Root JUnit passed 1,439 with six skips. CAD passed 18. Fluid core passed 102 with two skips. |
| Focused dedicated GameTests | 35 passed. Both machines took actual EA power through native floor cables. All four facings passed collision, selection, lever, terminal height and electrical mask checks. The powered former preserved paid work and input grade across reload and extracted exactly one result for one operation. The recipe audit found zero collisions among 2,017 crafting recipes. |
| Full dedicated GameTests | 2,232 of 2,235 passed. `golden_descriptors` had the same 611 failed assertions as the Stage 01 baseline and `golden_slots` had the same 366. `jei_every_item_reachable` still listed only `nibble_memory_chip` as unreachable. |
| Repeat datagen | Zero writes and identical generated-tree SHA-256 listings on the repeat. |

Native client checks used a disposable copy of `Nuclear Visual QA` and two player-built 230 V circuits. Mouse events sent through X11 did not reliably reach the WSLg client. The Windows input bridge reached the running app, and a local keyboard binding supplied world use. Minecraft wrote native F2 screenshots under `build/nuclear-stage03i/client/screenshots/`. At GUI scale 2, the former accepted both stacks through its menu, reported 1.98 kW while working and returned eight grade-1 rods through the output slot. Its world lever published `Off` on the next menu open. The centrifuge accepted grade-1 concentrate and reported 1,969 W with progress. The two frames of each working device show the moving press or rotor and lit indicators.

| Native capture | File |
|---|---|
| Former in hand and placed | `2026-11-29_12.11.15.png` |
| Former working menu and two tool positions | `2026-11-29_12.14.59.png`, `2026-11-29_12.15.24.png`, `2026-11-29_12.15.26.png` |
| Centrifuge working menu and two rotor positions | `2026-11-29_15.56.16.png`, `2026-11-29_15.56.39.png`, `2026-11-29_15.56.40.png` |
| Former output tooltip, output transfer and lever-off status | `2026-11-29_15.56.45.png`, `2026-11-29_15.56.46.png`, `2026-11-29_15.56.52.png` |
| Former dropped, centrifuge held and both flank lugs in the world | `2026-11-29_15.57.28.png` |

The dedicated server loaded the production mod from `mods/eln.jar` and reopened the saved QA world. At GUI scale 1, Stage03A saw the former's saved `Off` state. Stage03B used the world lever while Stage03A's menu stayed open. It updated to the idle input status over the network. Stage03A also extracted grade-2 concentrate from the powered centrifuge at scale 1. The client captures are `Stage03A/screenshots/2026-11-29_15.59.49.png`, `Stage03B/screenshots/2026-11-29_16.00.50.png`, and `Stage03A/screenshots/2026-11-29_16.00.53.png`, `2026-11-29_16.01.24.png` and `2026-11-29_16.01.25.png`, under `build/nuclear-stage03i/`.

Client inspection sampled one orientation in the built QA rigs. The other orientations are covered by the native server tests. Visual inspection of every ore and material appearance and all translated menus remains open. Evidence logs are retained locally in `build/nuclear-stage03i/`. The production artifact is `build/libs/eln-26.3-0.1.0-port.jar`.

The clean JAR embeds `66c1540c1735` and has SHA-256 `338a28065281f7fded5f06311561be110ea9f860d716d594dd07749106fda958`. Its models, atlases, hitboxes, item definitions, screen, recipe and registry manifest were checked inside the archive. The packaged dedicated run passed all 11 required tests. Datagen at the clean commit reported zero writes and the worktree stayed clean. GitHub confirmed the Stage 03 commit on `feature/nuclear-power-expansion`.

## Stage 04 foundation

The engineering work starts at the published `1021e5212` checkpoint. The reactor kit now places one controller and 26 UUID-bound fragment reservations with the EA front-XN transform. Permissions can cancel the whole placement. A confirmed mismatch dismantles the reservations, and unloaded chunks suspend the reactor. Reload restores the owned charge and requires rearming.

The controller implements fictional grade-bound work, residual heat, damage and one pending spent result. Its two-slot inventory accepts Stage 03 fuel assemblies and emits spent assemblies. EA's thermal shell and fluid network carry heat and water through the two declared ports. Server control uses a menu ID and a new session identity for each open. External control sessions expose start and stop, while status consumers read a range-checked public snapshot.

The [internal interface](API.md#stage-04-programming-interfaces) covers registration, saves, ports, inventory, control and public status. The [Terra handoff](ASSETS.md#stage-04-terra-handoff) gives the model frame, precise port coordinates, indicator parts, collision boundaries and screen inputs. The engineering JAR provides command-accessible content and the dedicated fixtures. Terra supplies client assets and visual verification. Sol will wire the screen, physical panel and annunciator and complete two-client and plant acceptance. Player exposure and world effects are later gameplay slices.

### Queue C

[Queue C](qwen-queue-c.json) contains 40 independent text-only candidates. It has 26 focused JUnit additions and 14 new named GameTest assertions. All 40 have dedicated-server gates. The tasks cover footprint and registry contracts, stale or malformed bindings, work and status edge cases, inventory transactions, validation of external control, and native water filtering. Assets and solver changes stay with Terra and Sol respectively. The repository runner retains the Queue B path controls, per-task worktrees, local provider check, offline builds and dedicated assertion verification.

The runner dry run validated all 40 entries and the 98,304-token model catalog at commit `c88be54ca1159f5d90b4ffc6bfa06737eaa52786`. It accepted every literal path, exact test selector and named assertion. The command below starts the local candidate queue using the existing dedicated Qwen Gradle cache.

```bash
cd /home/matthew/projects/electrical-age-port/ElectricalAge-nuclear
source /tmp/eln-port-java-env.sh
python3 tools/nuclear/run-qwen-verified.py \
  --base c88be54ca1159f5d90b4ffc6bfa06737eaa52786 --phase c --hours 24 --limit 40 \
  --profile local --provider lan-ollama --model qwen3.8:27b \
  --ollama-url http://192.168.1.217:11434 \
  --context 98304 --compact 85000 --catalog "$HOME/.codex/qwen96k-model.json" \
  --gradle-home "$HOME/.gradle-eln-nuclear-qwen-v3" --check-minutes 20 --no-merge
```

Add `--dry-run` to repeat the preparation check. The runner publishes the local candidate branch names and result paths for review.

### Stage 04 verification

The implementation is `b12577165`. The clean checkout at `c88be54ca115` produced `build/nuclear-stage04/eln-26.3-0.1.0-port.jar`. The archive embeds `c88be54ca115` and has SHA-256 `336515d97f7d6aac5bf7f9ddff3c940c364263601eea8965479372e6f898ebd7`. It includes both generations of nuclear machinery and the byte-identical legacy registry manifest. Evidence is under `build/nuclear-stage04/` in this checkout.

| Check | Result |
|---|---|
| Clean offline JAR and focused JUnit | 22 nuclear tests passed, including the seven new foundation checks. |
| Packaged dedicated server | All 45 selected tests passed from `mods/eln.jar`, including nine reactor cases, the Stage 03 powered machines and their material chain, and existing recipe and pipe checks. The reactor moved measurable steam into a real EA pipe. Both occupied chunks evicted and reloaded with the same binding and remaining charge. |
| Historical failure comparison | All 611 descriptor and 366 slot assertions matched the Stage 03 baseline exactly. JEI reported the same sole unreachable item, `nibble_memory_chip`. |
| CAD and fluid-core JUnit | CAD passed 18. Fluid core passed 102 with two skips. |
| Repeat datagen | Zero writes on the second run. The first run generated the four English names and standard EA particle blockstates for the two new blocks. |
| Additional unfiltered JUnit | Stopped while running the legacy `RouterDifferentialTest.pipesRouteAsBefore`. The focused tests and packaged regression supply this checkpoint's validation. |

Stage 04 art integration, two-client acceptance and a complete generator-to-load plant remain for the next stage checkpoint.

## Stage 04Q integration and recovery

Commit `b95e6590def91ea0a5bd6a099e12a665bf8e5488` integrates all 40 Queue C requirements from `c88be54ca1159f5d90b4ffc6bfa06737eaa52786`. It retains coverage from the 24 passing candidates and recovers the 16 failed candidates. The 26 focused JUnit classes and 14 named dedicated cases are integrated together. The shared `NuclearReactorCases` additions were reconciled at their imports, registration points and fixture helpers. The candidate diffs were checked against each literal allowlist and reviewed against the live server contracts. The original worktrees and logs remain in `../ElectricalAge-nuclear-qwen-runs/c-20261129-170451-1107738/`.

### Failure causes

The offline gate reported 11 compilation failures and three JUnit assertion failures. Two more candidates reached the dedicated server and failed there. All 40 model sessions produced candidate source. Queue C recorded zero validation timeouts, missing dependency failures or blocked tasks. Gameplay implementation, V3 runner, dependencies, legacy IDs and historical golden snapshots retain the Stage 04 base.

| Task | Underlying cause and recovery |
|---|---|
| `footprint-immutable-origin` | `cells::remove` needs an argument. The draft also expected a copy of an immutable list to be the same object. The recovered test checks values after actual mutation of the source position and exercises list mutation with valid calls. |
| `binding-dimension-identity` | The installed `BlockPos` has no taking-`BlockPos` constructor, and its base type has no setter. The recovered mutable-position test asserts stable equality and hash while the source remains changed. |
| `binding-malformed-world` | The test compared a required string to an `Optional` and used `not-a-valid-identifier`, a valid bare path in the default namespace. It now uses genuinely invalid identifier text and unwraps the valid control. |
| `binding-malformed-position` | Java array initializers omitted `[]`, and the test chained NBT setters as if they returned the parent compound. It now replaces the native field and checks rejection of incorrect lengths, type and absence, with an exact signed position control. |
| `work-entry-boundaries` | The adjacent floating-point value is `Math.nextDown`. The recovered test uses it before verifying exact threshold equality for each grade. |
| `work-save-version` | A shared fixture compared required NBT strings and integers to `Optional`, so every case failed before its intended check. The repaired fixture reaches all four version mutations and the valid load. |
| `work-save-valid-failed` | Two assertions compared the saved state string to `Optional<String>`. The recovered tests exercise both crafted and runtime-produced failed ledgers, retaining their legitimate reserve and partial charge. |
| `status-codec-state-names` | The draft used `getKeys` and treated the typed getters as primitive or direct string values. `keySet` and checked unwraps verify the precise public schema and state names. |
| `status-availability-normalization` | The draft treated `Optional<Boolean>` as `boolean` and integers as direct values. It now also supplies the inconsistent availability flags on the wire and verifies normalized re-encoding. |
| `placement-fluid-obstruction` | The draft relied on a nonexistent `ChunkPos(BlockPos)` constructor. A local GameTest footprint supplies isolation and support. The source is explicitly replaced with air for the same-footprint positive control. |
| `fragment-orphan-cleanup` | Missing `ServerLevel` import and nonexistent `ctx.at(BlockPos)` overload. The draft's new NBT compound also lacked the block-entity type ID. The combined fixture reuses the native full-metadata fragment reload path and verifies both cleanup paths and the untouched neighbour. |
| `inventory-wrong-component` | Missing `NuclearGrade` import. The combined fixture waits for live formation, then checks all six sides, exact accepted components for each grade and both slot directions. |
| `control-distance-and-witness` | Unsupported `ChunkPos(BlockPos)` construction hid an additional wrong ticket-removal call. The live linked fixture uses matched temporary ticket APIs and independently verifies the witness and player range after a successful start. |
| `control-payload-codec` | One bucket supplies about 3.4% of rated coolant. Grade 1 requires 15%, so the supposedly valid START stayed OFF. A wet positive control proves an unknown action leaves state intact and the same-tick valid request can still start. |
| `port-wrong-face-bucket` | The status method reference lacked its class import. The recovered test compares actual bucket exchanges, exact persisted water mass and the later public fill fraction in their respective units. |
| `port-native-water-transfer` | The named transfer assertion passed. The standard persistence check failed because direct mass mutation injected the legacy crude alias, which normal restore expands into its constituent species. The fixture now supplies a registered diesel species through `EaUnits.add`, which also books its enthalpy. The native persistence check runs unchanged. |

### Future local queues

Queue A passed 15/17 at the original gate, Queue B passed 28/40 with two tasks withheld after a dependency failed, and Queue C passed 24/40 with all tasks attempted. The gates and workloads differ. Queue A ran no dedicated server validations. Queue B specified dedicated coverage for 39 tasks and Queue C for all 40. Queue C passed 17/26 unit candidates and 7/14 dedicated-fixture candidates. Both test types repeatedly used APIs from the wrong Minecraft version or assumed incorrect fixture preconditions. The source logs support supplying more precise API signatures and setup conditions as tasks become more involved. All failed sessions completed within their budgets. The earlier Queue A offline metadata miss and Queue B preflight cache miss were real environment issues. Queue C found the needed metadata and reached Java compilation, JUnit or the actual server.

- Pin a small, compiled 26.3 example in each prompt that uses an unfamiliar API. Include optional NBT reads, exact tag checks and full-metadata entity reload, or the native chunk, bucket, fluid and transaction fixture that matches the task. The [native fixture conventions](API.md#native-fixture-conventions) identify the regression points.
- Specify known-good preconditions and an independently observed effect in each negative test. Give live tasks the setup tick, required coolant/authorization, relevant units, poll or publish cadence and cleanup. Name the persistence pass whenever a fixture mutates live native fluid or inventory.
- Pilot one save/codec task and one native fixture from a clean offline worktree before starting an overnight batch. Reuse the proven fixture, split tasks that mix multiple new runtime surfaces, and keep shared class additions independently registered for easy composition. Feed exact compiler or named assertion diagnostics into a targeted repair task when needed.
- Keep the verified cache preflight and report compile, assertion, dependency, timeout and scope failures separately. Retain the V3 runner, independent worktrees, named dedicated gates, 98,304-token context, 85,000-token compaction and the graphical path constraints. Qwen has zero graphical assignments.

### Engineering review

| Area | Verified contract |
|---|---|
| Formation and ownership | Normal placement reserves 27 loaded cells only after clearance, nine supports and permissions are checked. Cancellation rolls back the placement and kit. Confirmed defects release matching UUID reservations. Unavailable cells suspend the owner and passive lookup leaves chunks unloaded. |
| Persistence and inventory | Native reload preserves a legitimate bound partial charge, bounded reserve, inventory and pending spend. Invalid work data cannot create heat or spend. Native transactions reject wrong item components and roll back uncommitted insertions. A blocked spent slot retains one result and resumes its delivery once space returns. |
| Control and synchronization | START/STOP uses the open menu ID, new session UUID, loaded dimension and controller identity, player authorization, range and live access witness. Flag changes are immediate and numeric tracking is sampled. Private inventory and save fields stay out of the public update tag. |
| Fictional resource accounting | The work ledger spends integer game work into credited heat and finite residual reserve. The real EA feed pipe supplies measured water without putting the foreign species into the vessel. The native steam port supplies a real EA pipe. The full turbine-to-load game balance is a separate acceptance test. |

### Verification

Logs, the per-candidate audit, focused JUnit XML and disposable test worlds are under ignored `build/nuclear-stage04q/`. Both the combined dev run and the packaged run included all 14 named Queue C assertions and the Stage 03 and Stage 04 regression selection.

| Check | Result |
|---|---|
| Focused root JUnit | 119 passed across 30 classes. |
| Unfiltered `build test` | Passed in a clean checkout of the integration commit. Root JUnit passed 1,543 with six skips. CAD passed 18. Fluid core passed 102 with two skips. |
| Combined dedicated GameTests | 59/59 passed. The mixed-fluid fixture conserved 0.5000 native kg of water within 0.1%, with about 0.4690 in the vessel. The vessel contained no foreign species and the native pipe persistence check passed. The recipe audit found zero clashes among 2,017 recipes. |
| Packaged dedicated GameTests | 59/59 passed from `mods/eln.jar` using the exact verified production archive. |
| Full pre-push dedicated GameTests | 2,255/2,258 passed, including all 14 Queue C assertions. The server exited 3 with the exact baseline failures. `golden_descriptors` and `golden_slots` reproduced all 611 and 366 failing assertions, and `jei_every_item_reachable` still lists only `nibble_memory_chip`. |
| Repeat datagen | Both runs wrote zero files. All 4,521 generated outputs had identical hashes after both runs, and the verification checkout stayed clean. |
| Production archive | `build/libs/eln-26.3-0.1.0-port.jar` embeds `b95e6590def9`. SHA-256 is `36fe0864a4ffe70ecaa551649348d2cc4f2d8c07ffe53926f264cf2d533d6318`. The archive contains the controller, reservation, menu, request, generated blockstates, translations and powered processor entries. The legacy registry manifest is byte-identical to `1021e5212`. |
| Stage 05 layout dimensions | All 15 reactor and nine linked-console rectangles fit within the specified frames without overlap. Rendered appearance and translated label widths await the assets and client integration. |

Stage 05 starts with the [Terra assignment](ASSETS.md#stage-04-terra-handoff). Terra designs the assets. Sol wires native blocks, screens, target bounds and linked status. Client captures, two-player dedicated acceptance and the complete turbine-to-load plant remain open before proceeding to Stage 06.

## Stage 05 graphical assets

The reactor housing, linked console, annunciator, four item icons, two layouts, button motion helper and conservative per-cell geometry are authored. Paths, renderer inputs, exact boxes and Sol's integration checklist are recorded in [ASSETS](ASSETS.md#stage-05-graphical-delivery). These assets are not integrated into the server-published status or new panel registrations; native client and dedicated-server acceptance remain open. Stage 06 has not started.

## Stage 05I integration

The integration starts from `c2f1b7ab5`. It connects Terra's CAD, collision, particle and inventory assets to the native reactor and two new placeable devices. The owner menu and linked console use the authored layouts. Both remote devices publish their own server-sampled status. The kit, console and annunciator are craftable. The [player and programming contract](API.md#stage-05i-panels-and-client-interaction) describes linking and controls.

The first packaged run passed both new named cases. Steam from the installed reactor reached the existing 48 V turbine and generated a peak 1,085 W for an electrical heater. The heater rose 16.8 K. The recipe audit reported zero collisions across 2,020 crafting recipes. The focused JUnit run and two datagen passes completed successfully, and the second datagen wrote zero files.

The mixed-liquid Queue C test exposed an overloaded pipe fixture. A retry against the exact Stage 04Q JAR reproduced the stall, and one Stage 05I retry transferred water but missed conservation. The original fixture put 0.500 kg of water plus diesel into a 0.0675 L pipe. A larger pipe gives the same water charge and a larger diesel charge a gas cap. The correction retains the original transfer, purity and 0.1% conservation assertions, adds coupling and capacity preconditions, and passed its isolated packaged retry.

The first native client captured the reactor and local menu. It revealed a dark housing from light sampled inside an opaque cell, and absent live telemetry from Minecraft's incremental packet handler. The runtime now samples the exposed front and explicitly decodes both chunk and incremental update paths. Full and final-package checks are tracked below as they complete.

### Stage 05I V3 verification

Verification started from clean `03c5b99ce0aa8b90e13c817df00d9e666545a726`, three commits ahead of the `c6b014aa2` remote-tracking checkpoint. `backup/nuclear-stage05i-recovered` still names that starting commit. The original hazard run, failed retry and interrupted pilot retain their worktrees and untracked drafts. Earlier Stage 05I evidence remains under `build/nuclear-stage05i/`. New logs, reports, disposable worlds and the clean build checkout are under `build/nuclear-stage05i-v3/`.

The old production JAR and both archived live clients used `4d03434cc674`, 40,037,688 bytes, SHA-256 `8d954af6c76e616d0a60e3c8eae07f2f037e637ee2cb5030c755dead83ca49b8`. That revision samples lighting at the exposed front and routes incremental reactor, fragment and panel update packets through their update-tag decoder. The new archive has identical assets and client-facing code. The binary diff changes the reactor controller, its GameTests and build metadata.

| Check | Result |
|---|---|
| Active housing eviction | The isolated starting revision rejected the first water fill before native block-entity ticking was ready. Waiting for the ticketed chunk ring and entity loads allowed the original native setup. A subsequent combined run still reproduced both chunks retained and work falling from 1,640 to 1,396 after ticket removal. Vanilla's ordinary block-entity dirty call can refresh temporary chunk tickets through chunk and neighbour lookups. Active save marking now calls `markUnsaved` on the already loaded chunk. The combined development and packaged cases observed both ticket lists empty, both old block entities gone, a passive lookup and a 25-tick unloaded interval. Reload restored the same binding on a fresh owner, state OFF and the same 2,260 work units. |
| Native water filter | The Stage 04Q reproduction used the exact archived `b95e6590def9` JAR, SHA-256 `36fe0864a4ffe70ecaa551649348d2cc4f2d8c07ffe53926f264cf2d533d6318`. Its small overfilled pipe transferred zero water and stalled 19.80 s. The early Stage 05I conservation retry retained only 0.4667 of 0.5000 kg. The capacity correction's dirty isolated JAR `c2f1b7ab5dcf-dirty` passed, but the old 61-case package still recorded 8.75 s stalled and 7.60 s dropped. The V3 combined development and exact JAR runs retained the capacity and coupling checks, 0.5000 kg total water conserved within 0.1%, 0.2077 kg in the vessel, no foreign species in the vessel, and native pipe persistence. Both recorded 0.00 s stalled and 0.00 s dropped under the original threshold. |
| Focused JUnit | 130 passed across 31 suites, including the nuclear tests and GUI layouts. |
| Development and packaged selections | 61/61 each, including the two cases above. The packaged reactor supplied the existing turbine, which delivered 1,084.742 W peak to the heater and raised it by 16.784 K. |
| Unfiltered JUnit | Root 1,543 passed with six skips. CAD 18 passed. Fluid core 102 passed with two skips. |
| Registry and recipes | Packaged `nuclear_registry_compat` and `nuclear_reactor_registry_additions` passed. The packaged registry manifest matches the Stage 04Q baseline byte for byte. Recipe collision count was zero among 2,020 recipes. |
| Clean archive | `build/nuclear-stage05i-v3/eln-26.3-0.1.0-port.jar` embeds `ca5213d89d31`, 40,039,208 bytes, SHA-256 `91279e4d660110bb1e4b2d6b7ae96eb81bc19563be329f0833a65315703e90ef`. The packaged server used a byte-identical `mods/eln.jar`. |
| Full packaged GameTests | 2,257 of 2,260 passed. Server exit 3. The only failures were `golden_descriptors`, `golden_slots` and `jei_every_item_reachable`. All 611 descriptor and 366 slot failure messages match Stage 04Q. The only unreachable item is `nibble_memory_chip`, with 948 listed items after the three new recipes. Both required Stage 05I cases also passed here. |
| Repeat datagen | Both runs wrote zero files. All 4,523 generated-tree file hashes match before, after the first pass and after the repeat. The clean build checkout remained clean. |

Native F2 evidence at the original live revision shows the owner menu with fuel and spent output, the second player's live RUNNING console, spent extraction into the hotbar, the console at 62 blocks, the north, east and south placements in addition to the original west housing, and the four inventory, held and dropped item views. The screenshots and `live-remote.log` are preserved under `build/nuclear-stage05i/`. The archived attempt to manually lay the complete plant did not pass both placement checks. The exact packaged turbine fixture verifies the electrical and heat result.

The new exact archive also reopened a disposable copy of the saved live world with both native clients connected. The controller and the two distant panels retained their UUID. After setting up a cold test state in the copy, the owner used Start and Stop from the physical console's menu at 62 blocks. The second player's local screen and the remote console both displayed live RUNNING telemetry, and the dedicated server saved COOLDOWN after Stop with 6,216 work units remaining. Inputs, state observations and native F2 frames are in `live-cold-controls.log`, `live-Stage05A/screenshots/` and `live-Stage05B/screenshots/`. A fresh player-built pipe route remains a separate manual check. The interrupted historical full-server and pre-push logs remain archived as interrupted evidence.

The subsequent exact `c34312944257` package exercised a fresh player-built plant on the local dedicated server. Commands supplied creative inventory, a floor and camera positions. Native use placed the housing, linked console, annunciator, 48 V turbine and electric heater. The player filled the vessel with ordinary buckets, moved the assembly through the native inventory, laid a fresh alloy pipe through two flange clicks and started the reactor with the linked console's physical button. Both pipe endpoints passed block checks. The cold turbine read zero and the heater read 20.0 °C. With a grade-3 assembly the sampled turbine peaked at 1.04 kW and 5.54 g/s of in-game steam, and the heater rose 14.22 K. The reactor produced one spent assembly. Both electrical devices disappeared later in that run. A second fresh grade-1 plant accepted Start and Stop and retained both devices through the observation, with no measured electrical output by Stop. The native F2 captures, port checks, network dump and sampled outputs are in `build/nuclear-stage06-final-20261201-195102/`.

The exact `d208a0de9fc4` package passed the fresh manual route and controlled shutdown with both hazard switches off. Both flanges coupled on a newly laid alloy route. The grade-2 assembly drove the cold plant to 608 W, 4.24 g/s of in-game steam and a 5.06 K heater rise before the owner pressed Stop on the physical linked console. The reactor entered COOLDOWN with 1,632 paid work units remaining and damage zero. Through the sampled cooldown it reached 1.08 kW and a 29.21 K heater rise. Both devices remained in place at the final observation and the world save completed. This covers a normal player-built plant and controlled stop. Long unattended operation and the short-route grade-3 balance remain outside the observed window. The measurements, native captures and fluid topology are in `build/nuclear-stage06-owner-20261201-204501/`.

## Stage 06 hazard foundation

Reviewed the eight assignments from `03c5b99ce0aa8b90e13c817df00d9e666545a726` against the original manifest, exact prompts, allowed paths, transcripts, candidate diffs and original offline gates. The five original passing commits and both failed run sets remain in their independent worktrees. Evidence for review is in `build/nuclear-stage05i-v3/hazard-original-audit.txt` and integrated results are under `build/nuclear-stage06-v3/`.

| Assignment | Integrated disposition |
|---|---|
| `exposure-value-codec` | Accepted `ef164eca2`. Strict version-1 integer exposure storage and positive, bounds and corrupt-tag controls. |
| `hazard-source-sample` | Accepted `170ebf15e`. Loaded-world-independent Manhattan sample with widened signed coordinate differences. |
| `equipment-point-protection` | Accepted `a4cdbdf1d`. Bounded subtraction, point-domain validation and zero saturation. |
| `detector-payload-validation` | Accepted `ff0af4a82`. Presentation record with checked game tick, availability and point domain. |
| `waste-stack-predicate` | Accepted `21fca9e34`. Added maximum-count acceptance and checks that native item identity, count and all components are preserved across each predicate query. |
| `panel-live-reload-fixture` | Recovered the original native draft. The restored annunciator first observes RUNNING with the neighboring console untouched. STOP at tick 13 gives the tick-14 poll a real grade-1 cooldown window. The old five-tick delay consumed the small residual reserve before the assertion. Same-coordinate controller replacement still invalidates both bindings. |
| `failure-receipt-codec` | Recovered the original receipt value and tests. Uses the installed primitive codec interface to validate an exact nonnegative long before narrowing and reads optional nested tags correctly. Adds both inclusive bounds and corrupt fractional, oversized and nonfinite controls. |
| `hazard-config-values` | Recovered the original bounded record and all negative controls. The NBT codec checks canonical boolean bytes and exact integer tags before reading. Integer-as-boolean, noncanonical bytes, and coerced numeric tags are refused. |

The integrated offline JAR build and all six original JUnit selections passed, totaling 48 tests. The original dedicated selections passed all three required tests, including both named `qwen panel-live-reload-fixture` and `qwen waste-stack-predicate` assertions. `foundation-junit.log`, the JUnit XML and `foundation-game.log` record the integrated gates.

## Stage 06 server adapter

The loaded reactor controller now contributes ambient points and records a bounded marker on a native transition to FAILED when both server settings are enabled. The server samples eligible players on the configured interval, applies the strongest tagged gear once, persists the checked score in a native player attachment and syncs it to the owner. The detector read is passive. A versioned per-level saved-data record keeps the first receipt and marker together.

The offline JAR build and focused nuclear JUnit run passed 170 tests. The dedicated development selection passed 62/62. A second dedicated selection passed 2/2 with both hazard switches enabled. The native fixture observed the dry cooldown transition, one marker for the failed identity, first-receipt retention and unloaded detection. The default run verified the same failure cannot create a marker while the switches are off. Evidence is in `build/nuclear-stage06-v3/`.

### Stage 06 exact-package verification

Verification started on clean `246805de99dc769416d7cf8c6a6cc955eb9eefc6`. The previously pushed checkpoint was `337db3119c21c76ad2ba6d436096cc5884b97655`. The installed server fires its post-tick event even when the world clock is frozen. At a sampling boundary this could repeat the same award or decay. Commit `c34312944257adc0c8646aaef54f2a5a2100d237` uses the native tick-state guard, including vanilla tick stepping. The interfaces used by Stage 07Q keep their original implementation pin. The starting revision's full JUnit and JAR are preserved separately in `build/nuclear-stage06-verification-20261201-193947/`.

The clean archive embeds `c34312944257` and is 40,077,099 bytes. Its SHA-256 is `c1fe106c19afbbb841f044c5ed5b73f985d1e4af0b37c8792d0bd6ea763d1c23`. Use `build/nuclear-stage06-final-20261201-195102/eln-26.3-0.1.0-port.jar`. That directory retains the test checkout, launch inputs, raw results, logs and native saves.

| Gate | Result |
|---|---|
| Full JUnit | Root 1,594 passed and 6 skipped across 265 suites. All 170 earlier focused cases matched in the final full result. CAD 18 passed. Fluid core 102 passed and 2 skipped. Zero unit test failures. |
| Exact packaged nuclear selection | 62/62 required cases passed. Both hazard switches were off under defaults. With both on, exposure off only, and marker creation off only, all three separate runs passed 2/2. The native failure transition created an automatic marker only with both switches enabled. |
| Native fixtures | Loaded ambient readings were passive. Reading an absent chunk left it absent. The marker and first receipt persisted together, its origin read 24 points under the marker-creation-off setting, and duplicate creation was refused. The reactor chunk-eviction case saw both columns and old entities removed and both ticket lists empty. It restored the same binding and 2,260 work in OFF. The mixed-water fixture retained native coupling, purity, persistence and 0.5000 kg aggregate water with 0.00 s stalled or dropped. |
| Full packaged dedicated GameTests | 2,258 of 2,261 passed. Exit 3 matches the established failures `golden_descriptors`, `golden_slots` and `jei_every_item_reachable`. The 611 descriptor and 366 slot assertions match Stage 05I exactly. `nibble_memory_chip` remains the sole unreachable item among 948. |
| Registry and recipes | Exact registry compatibility and additive registry cases passed. The legacy manifest in the source and archive and the historical goldens match the pushed checkpoint. The native recipe audit found zero clashes among 2,020 recipes. |
| Repeat datagen | Both runs reported zero files written. All 4,523 generated-tree hashes match before, after the first run and after the repeat. The detached build checkout stayed clean. |

The first exact-package multiplayer run stepped the world across two sample boundaries. The two owners reached 12 and 8 points. A two-second pause on a sample boundary produced no further changes. Later the near-marker and distant controls reached 31 and 7. Both clients initially received only their own values, but after the first player's death and respawn, that client's tracked peer carried its private seven-point score. NeoForge's initial entity attachment broadcast reads the sync handler without its recipient predicate. This archive fails owner-only synchronization across that lifecycle. The original client probe and native saves are retained in `live-marker.log` and `live-save-after-respawn.log` under the evidence directory above. Commit `d208a0de9fc4695573431ad76914a7060769a20d` removes exposure from attachment broadcasting and sends bounded updates directly to the owning connection. It retains the same saved attachment, death copy and Stage 07Q interfaces.

### Owner-only multiplayer verification

The clean archive `build/nuclear-stage06-owner-20261201-204501/eln-26.3-0.1.0-port.jar` embeds `d208a0de9fc4`, is 40,079,401 bytes and has SHA-256 `76d40d9384e33535e5f2b324635a51ded122c6c9b8650b5eec2312c558baea8c`. The dedicated server and both normal clients used that exact file. The new focused class passed four tests, including the owner update's bounded codec.

- In a fresh world, two native steps advanced distinct scores from 6 and 4 to 12 and 8. The frozen boundary stayed unchanged between steps. The server supplied both values. A read-only probe of the client entities showed each private value on its owner's local player and no value on the actually tracked peer.
- After a disposable dry-failure setup, the normal solver latched the failure once. The nearby, unladen survival player moved from 12 to 31 while the distant adventure player decayed from 8 to 7. Both client views and the version-1 disk records retained those values after native death and respawn, client reconnection, the enabled restart, the Nether round trip and a second dedicated restart with both switches off. The disabled survival control carried a grade-3 rod next to the marker and remained at 31.
- Both restarts retained one radius-4 marker with the first UUID and exact tick 1,169. An independent re-entry into FAILED at the same identity left the first receipt unchanged. Save, reload, duplicate refusal and the disabled result matched the original marker record. Evidence is in `live-sampling.log`, `live-marker.log`, `reload-owner-acceptance.log`, `live-disabled-restart.log` and the native data under the archive's evidence directory.

The same archive passed 1,595 root JUnit tests with six skips, 18 CAD tests, and 102 fluid-core tests with two skips. The 171 focused results in the full suite cover the original 170 cases and the new owner codec test. Packaged nuclear selection passed 62/62 with the defaults, and the three explicit configurations each passed 2/2. The full packaged dedicated run passed 2,258/2,261. It reproduced only the three historical cases above, with the same 611 descriptor and 366 slot assertions and `nibble_memory_chip` as the sole unreachable item. Both registry compatibility cases passed and the legacy manifest and goldens match the pushed checkpoint. The recipe audit found zero collisions across 2,020 recipes. Both datagen runs wrote zero files, all 4,523 generated-tree hashes matched, and the detached checkout stayed clean. Stage 06 is verified within the documented server adapter scope.

## Stage 07Q preparation

The queue assigns 22 bounded programming tasks around detector use, the protective vest, waste storage, native transfers, and exposure and marker persistence. Every task pins the verified Stage 06 implementation base, declares literal paths and dependencies, and requires a named JUnit suite and a named dedicated assertion. The locker and equipment contracts are in [API](API.md#stage-07q-supporting-equipment). The next three asset surfaces are in [ASSETS](ASSETS.md#stage-07-equipment-graphical-handoff).

The two-task pilot covers the checked waste serialization schema and a native player attachment save and reload fixture. Both are independent. Both attempts share the task's original model allowance and 12 minutes of validation time. The 18-hour queue limit covers the manifest's time allowances. Actual duration depends on model and validation time, and prerequisite failure can defer dependent work. Confirm the pilot's candidate diffs and named checks before authorizing the full queue.

The original launch revision `9ac99aa07693c7b863f47fe85660029360c37339` added the manifest and equipment API text. The pinned candidate checkout `1e9c0c39ac5b8607b6bc4548e35fa24e39850ea6` contains the Stage 06 implementation and predates that text. The revised manifest gives the local model a literal read-only reference to the contract in the original launch revision. The implementation pin, 22 assignment IDs, 12 prerequisite sets, file scopes, validation gates and time allowances are unchanged. The launch below resolves the latest manifest commit. Run the runner script from a checkout with the diagnostic preservation correction in `246805de99dc769416d7cf8c6a6cc955eb9eefc6` or a descendant.

The revised prompts use registry-aware NBT for real spent stacks, the installed fake-player contract, a loaded Nether witness for the dimension control, and before/after ticket snapshots for passive eviction. The waste slot tests stale placement and pickup separately. The automation fixture uses a sided wrapper because the native wrapper's unsided extraction skips `canTakeItemThroughFace`. The two item registration checks tolerate the separately registered locker. The complete and two-task dry runs passed with the 98,304-token catalog, and all 14 deterministic runner tests passed. The 22 assignments reserve 17 hours and 59 minutes in total at the supplied per-task budgets. Preflight and execution still share the 18-hour deadline. The pilot is pending supervised local execution.

```bash
source ~/.config/eln/java-env.sh
manifest_rev=$(git log -1 --format=%H -- docs/nuclear/qwen-queue-stage07q.json)
queue=(--base "$manifest_rev" --phase stage07q --profile local --provider lan-ollama
       --model qwen3.8:27b --ollama-url http://192.168.1.217:11434
       --context 98304 --compact 85000 --catalog "$HOME/.codex/qwen96k-model.json"
       --gradle-home "$HOME/.gradle-eln-nuclear-qwen-v3" --check-minutes 12 --no-merge --recover)
python3 tools/nuclear/run-qwen-verified.py "${queue[@]}" --hours 18 --limit 22 --dry-run
python3 tools/nuclear/run-qwen-verified.py "${queue[@]}" --hours 2 --limit 2 --only waste-storage-codec exposure-player-save
python3 tools/nuclear/run-qwen-verified.py "${queue[@]}" --hours 18 --limit 22
```

## Stage 07Q hosted integration

The development branch started clean at Terra's `4944645de9e4fe0268e13c35d625702d35246212`, with the verified Stage 06 checkpoint `cc9e56427a5ba69cbb24e2990cf36f1f0fe2f35b` and the audited manifest revision `eb28efc0b6a6bcaf68b25f211e6543738fb4621d` in its ancestry. The queue retained the `1e9c0c39ac5b8607b6bc4548e35fa24e39850ea6` implementation pin. Its saved 22-entry manifest matches the tasks in the committed manifest. The local runner and validation processes had exited before hosted validation. The run ledger contains seven results and ends after the dosimeter-message recovery. The dosimeter-server-use worktree contains untracked source and a truncated compile log, with no final result, JUnit report, dedicated result or candidate commit. The original and recovery worktrees, untracked source, prompts and diagnostics remain in `../ElectricalAge-nuclear-qwen-runs/stage07q-20261201-225522-36921/`.

| Assignment | Local result | Integrated disposition |
|---|---|---|
| `waste-storage-codec` | Original and diagnostic compile failed | Hosted recovery of the copied stack and versioned format. Decode validates a raw saved record before creating the checked public value. The native fixture uses `ItemLore` and the installed lowercase `count` field. |
| `waste-native-container` | Blocked | Hosted one-slot native bin with independent snapshots and a committed dirty notification. |
| `waste-native-slot` | Blocked | Hosted chamber slot shares the bin's acceptance and availability checks. |
| `waste-automation-commit` | Blocked | Hosted sided native wrapper with exact resource matching and commit and rollback coverage. |
| `waste-menu-transfer` | Blocked | Hosted menu uses the chamber first, then 27 main inventory slots and nine hotbar slots. |
| `waste-save-after-rollback` | Blocked | Hosted component-preserving round trip with a separate untouched bin and committed extraction. |
| `dosimeter-message` | Diagnostic recovery passed | Reviewed `1cda32957736ef1cd86f21c6e8e77d222fa94186` and applied it as `a5b650825`. Three JUnit checks and the named dedicated assertion passed in the original recovery. |
| `dosimeter-server-use` | Interrupted during compiler output | Hosted recovery of the retained item and unit draft. It checks the cooldown before reading, compares translated action-bar content and counts messages from before the use. |
| `dosimeter-packet-boundary` | Unattempted | Hosted framing and truncation tests retain the 13-byte value contract. |
| `vest-equippable-properties` | Unattempted | Hosted chest component, stack limit and equipment asset key. |
| `exposure-player-save` | Unattempted | Hosted native fake-player save/load and independent corrupt-field coverage. |
| `exposure-game-modes` | Unattempted | Hosted explicit survival and adventure predicate with all four native modes exercised. |
| `hazard-source-eviction` | Unattempted | Hosted passive detector coverage before and after actual chunk eviction, with both ticket lists compared. |
| `marker-persisted-cap` | Unattempted | Hosted full-capacity, oversized-save and first-receipt coverage. |
| `marker-receipt-tombstone` | Unattempted | Hosted idempotent clear, backward-compatible active flag and persistent duplicate suppression. |
| `marker-cross-dimension` | Unattempted | Hosted same-data lookup against the loaded Overworld and Nether, plus receipt codec coverage. |
| `hazard-runtime-bounds` | Unattempted | Hosted point-cap, radius-zero and disabled controls on real samples. |
| `equipment-native-registration` | Unattempted | Hosted additive dosimeter and vest registrations with exact ID and equipment checks. |
| `vest-native-integration` | Unattempted | Hosted one protective tag entry and native carried, equipped, removed and ordinary-chest controls. |
| `locker-native-entity` | Unattempted | Hosted additive block, item, entity and menu, loaded owner checks and native ValueInput/ValueOutput storage. |
| `locker-break-release` | Unattempted | Hosted one-time exact release under the normal block drop rule, with replacement and unload controls. |
| `equipment-language-keys` | Unattempted | Hosted localized names, GUI title and two bounded readings, plus the vest tooltip. |

The two codec attempts first failed record-builder inference. The original also used a noncanonical record constructor and passed a list to the native lore component. The recovery fixed the lore call but still left the builder inferred as `Object` and would have validated after calling the rejecting constructor. The hosted fix retains defensive copies, uses a typed saved record and validates before construction. Empty, null, missing, unknown and fractional version tests use the installed NBT and JSON operations. The dosimeter recovery and integration use the current branch's owner-only exposure sync and frozen-clock guard.

The equipment integration checkpoint `1a665eefc` uses Terra's existing textures, equipment asset, CAD model and fixed GUI. Slot 0 maps directly to `spent`; the native player rows and hotbar follow the authored inventory rectangle in the 176 × 136 panel. The locker hull, latch outline, interaction region and single rendered part use the same facing. The particle-only block model stays available to vanilla hit and break effects. Existing registry IDs and goldens remain at their Stage 06 versions. The three recipes use copper and a power resistor for the dosimeter, a leather chestplate and alloy plates for the vest, and a chest, lever and alloy plates for the locker. Each unlocks from an ingredient available before the first spent assembly.

The focused JUnit run passed 216 tests with one skip, and the final development dedicated selection passed all five required tests, including all 22 manifest-named assertions. Logs and the clean archive live in `build/nuclear-stage07/`.

### Stage 07 exact-package and native acceptance

The clean archive embeds `1a665eefc90e` from `1a665eefc90ebe7529c6dad4adbcd8e4cc8f4482`. It is 40,155,128 bytes and its SHA-256 is `b296b4d6a3735fc220757629de8a1e12c2173628175d0acaadf7dd0ea465734a`. The exact file is `build/nuclear-stage07/eln-26.3-0.1.0-port.jar`. The dedicated GameTest install, both native clients and both live server launches used byte-identical copies. The archive contains 26 audited equipment resource entries. The existing registry manifest matches the Stage 06 checkpoint in both the source tree and archive.

- Packaged nuclear selection passed all 62 required cases. `assignment-evidence-final.tsv` pairs every manifest task with its focused JUnit XML and passing dedicated assertion. The native recipe audit found zero clashes across 2,023 recipes. Both legacy registry checks passed.
- The dedicated fixtures exercised checked copies, exact component equality, commit and rollback, save after a rolled-back extraction, real eviction and reload, cached handler invalidation, and replacement with an empty owner. They verified that two viewers' menu click paths refuse mutation while a transfer is open. The release unit tests cover the empty chamber and a copied positive snapshot. The dedicated and live cases verify that a stored stack is emitted once with exact count and components.
- The two normal clients joined a disposable copy of the Stage 06 world. The physical controller at `30 63 8` retained UUID `4b21df9a-70ff-4703-96e6-40d6922e8e79`. The dosimeter showed 0 points in the quiet area and 19 points next to the saved marker, using the main and off hand respectively. Reconnection after the exposure-disabled restart showed the native unavailable action bar message.
- Native item use placed the locker in all four facings. The dedicated fixture checked the corresponding hull, outline, front face and latch region for each facing. The clients opened the east and west latches and the rear click left the world view open. Native F2 captures show the original item icons, held and dropped items, the latch and particles, and both GUI scales with a localized title and the server-synced item tooltip. The slim and wide client profiles each rendered the vest on their peer. Both used the native equip action and the wearer removed the vest through the inventory. The second player's chest stack survived restart.
- Two survival viewers opened the same locker. A normal click inserted Alpha ×3, the second viewer's Beta ×2 and stick shift-clicks were refused, and two extraction attempts yielded a single Alpha ×3 in the second player's inventory. A hopper inserted Epsilon into another locker while the menu stayed open and the slot updated. Moving the viewer out of reach closed the menu. An independent hopper retained fresh fuel when it tried to insert into the locker. The live recipe book acquired all three recipes when the player received alloy plates and a power resistor.
- The first sustained mining attempt also broke a floor cell behind the locker and yielded an incomplete drop observation. The controlled repeat used a single locker over a thick floor. A normal player break emitted one locker item and exactly the stored named two-item stack. The earlier native screenshot captures the authored block-particle swatch during mining. The dedicated fixtures also cover native block removal and same-position replacement. Native save and restart preserved Gamma ×2 and Delta ×4 in separate lockers, including both names, and retained the second player's equipped vest.

The command transcripts, including the controlled mining run, are `live-menu.log`, `live-automation.log`, `live-equipment.log`, `live-physical-break-control.log` and `live-restart.log` beneath `build/nuclear-stage07/`. The same directory holds the F2 captures, launches, package proofs and native saves.

### Stage 07 regression and reproducibility

The isolated checkout at `1a665eefc90e` passed `:build`. The full root JUnit run passed 1,629 tests across 287 suites with six skips. Gradle retrieved the unchanged CAD and fluid-core results from cache, with 18 and 102 passes respectively and two fluid-core skips. The isolated build reproduced the production JAR byte for byte. Both datagen runs wrote zero files, all 4,523 generated-tree hashes matched, and the isolated checkout stayed clean. The three packaged configuration selections each passed both required cases.

The final focused run passed all 218 tests, including the positive release-copy test, the Stage 07 manifest selections, layout checks and the locker CAD preview. JUnit runs before default item components are bound for a world. The positive test uses the registered spent-assembly item with a local component prototype. Its mutation checks prove that the independently saved value remains intact after the issued stack changes.

The unfiltered exact-package run passed 2,257 of 2,261 required cases and exited 4. All 611 `golden_descriptors` and 366 `golden_slots` messages match Stage 06 exactly. `jei_every_item_reachable` still reports only `nibble_memory_chip`, with 951 listed items and 2,503 acquisition routes. The additional `awg_voxel_ceiling_to_wall_large_aluminum` failure measured 0.0 m of returned cable at tick 95. The archived Stage 06 JAR reproduced the identical assertion in one of two independent runs of the same 50-case AWG batch. Stage 07 passed both batch reruns, and both archives passed every isolated rerun of the case. All 35 compared AWG and harness classes are byte-identical across the packages. The observation is intermittent and remains outside the three established baseline failures. The source and assertions for the AWG fixture were left intact. See `full-packaged.log`, `regression-summary.json`, `awg-class-comparison.json` and the `awg-stage*` and `awg-batch-stage*` logs under `build/nuclear-stage07/`.

### Stage 08 release handoff

Prepare the release notes and distribution metadata for the pinned Minecraft, NeoForge and Java versions. Document the default-off fictional settings, survival recipes, saved-data compatibility and the established regression exceptions. Resolve the intermittent AWG refund observation in release qualification. The final distribution install should exercise the archive on a fresh survival world and a copy of a released save, including a longer multiplayer and plant soak. The short grade-3 turbine route and long unattended operation remain open plant balance checks. Player or operator marker cleanup and automatic ageing remain separate gameplay policy decisions. The production archive is available locally for release review.

## Stage 08 production qualification

Stage 08 started from clean `c2241a95fd1b1e776c034ee872f26b5429768a14`. The reference Stage 07 archive is `1a665eefc90eb` with SHA-256 `b296b4d6a3735fc220757629de8a1e12c2173628175d0acaadf7dd0ea465734a`. Raw logs, temporary development probes, native saves and screenshots remain local under `build/nuclear-stage08/`.

### Requirement audit

| Item | Release scope |
|---|---|
| Native assets and integration | Stage 07 accepted the authored models, four locker rotations, latch and menu, both player models and native equipment interactions. Stage 08 runs the same assets on the final archive and exercises recipe-book and JEI discovery. |
| Production game loop | Verify newly generated ore, the paid processing chain, all three grades, survival crafting, a player-built plant, linked control, equipment and saved storage. Manual and powered rod forming are both supported survival paths. |
| Compatibility and regression | Preserve released registry IDs, save fields and goldens. Verify an older world, all hazard settings, acquisition, exact package contents and repeatable builds. Keep the three established historical failures separate from AWG qualification. |
| Deferred mechanics | Marker expiry, player or operator cleanup, additional world damage, generic SCADA control and alternate turbine or generator chains are optional future assignments. The retained marker receipts and the installed linked control are the V3 contracts. |
| Presentation and hosting | The expansion ships English keys and the authored assets. Broader localization, physical audio parity and larger or online-authenticated multiplayer stress are outside the bounded release checks. |

The [player guide](PLAYER_GUIDE.md) covers installation, gameplay, configuration, compatibility and limits. The distribution packages the project licenses, upstream attribution, the ProjectE notice and third-party license texts for the nested libraries.

### AWG refund

Stage 07's additional full-suite failure reproduced on the archived Stage 06 archive. Both Stage 07 50-case reruns passed. The selected Stage 06 and Stage 07 AWG and harness classes matched byte for byte. In Stage 08, temporary packaged probes ran 64 copies of the same ceiling-to-wall fixture with its original floor and 64 with an added catch block below the ground node. All 128 cuts emitted the exact one-metre refund. Thirteen then failed the old tick-95 search, eight with the open floor and five with the catch block. Each failing item's native entity was still alive at relative y = −3. Its horizontal travel carried it beyond the narrow search box, in one case more than five blocks from the corner. The trials used isolated fixtures on a dedicated server with no other validation workloads.

Commit `12369986d` measures newly emitted native item entities synchronously at the cut and asserts one new spool of exactly one metre. It retains the delayed open-circuit, surviving-arm and total-length checks. Cable placement, physics, drops and saves are unchanged. The temporary probe patches and logs are in `awg-probe-sampling*.diff` and `awg-probe-sampling-{open,caught}.log`.

### Plant trials

The archived grade-3 trial logged a native `PRESSURE_VESSEL (OVERPRESSURE, 2517354)` failure at the 48 V turbine. The preceding sample showed 49.08 V and 1.04 kW. The turbine's configured pressure watchdog selected its existing explosion outcome, beside the attached heater. In Stage 08, a relief-only fixture subsequently ran low on water before the grade-3 charge was complete. The qualified layout adds the existing native relief fitting to the steam line and a separately powered submersible water feed. Electrical ratings and solver rules are unchanged.

Commit `1eb2cef32` adds one full-charge, 1,040-tick dedicated fixture per grade, paired with the existing 48 V heater. Each consumes one assembly, reaches a loaded output, finishes cooldown with zero damage, leaves both devices installed and produces one spent assembly. The grade-1 fixture also stops then resumes the same paid charge. Grade 1 makes a usable entry charge without concentrate upgrades. Grades 2 and 3 cost one and two upgrade passes per rod respectively. In the same 48 V load setup, both higher grades approach the same peak electrical output. Grade 3 adds heat and steam demand and benefits from the continuing water supply. This observation is limited to the tested load and charge window.

### Fresh survival and installed graphics

The final archive was installed on a dedicated server and two clients. A fresh Overworld on seed `7240883` generated a deepslate ore vein at `-123 -48 -105`. The survival client mined it with an iron pickaxe and collected the raw ore. Commands supplied the pickaxe and cleared an approach. At a supplied workshop and test power feed, the player placed the native 48 V macerator, inserted the mined ore through its menu and took one grade-1 concentrate from the output. The machine drew 198 W early in that operation.

The native recipe book crafted the reference grade-1 concentrate, rod blanks, two grade-1 rods and one grade-1 assembly. It also crafted the reactor, console, annunciator, dosimeter, vest and locker from supplied ordinary ingredients. The player placed the housing and both bound panels, loaded the crafted assembly through the controller's inventory and started from the linked button. The plant used accelerated bucket priming and elevated placement poses. The player made both fluid joints with the alloy pipe kit and placed the existing turbine and heater in their native adjacent electrical positions. The cold turbine started at zero, later sampled 258 W and 2.43 g/s of in-game steam, and the heater rose from 20.0 °C to 24.1 °C. The full survival charge finished with one spent assembly, zero damage, and both devices installed.

Both clients loaded JEI 31.12.0.65 for NeoForge with MezzConfig 0.6.8. The ELN plugin registered its recipe categories and entries on the installed client. F2 screenshots under `screenshots/` capture the naturally generated ore, macerator, crafting book, loaded controller, the remote view, a worn vest and the locker at GUI scales 1 and 2. The headless fixture matrix covers the two powered concentrate upgrades, component-aware rod forming, saved progress and native side rules. The checks use supplied workshop infrastructure and ingredients, and do not time an unassisted progression from an empty spawn inventory.

### Multiplayer and persistence

Two native survival clients shared the dedicated world for a measured continuous window of 13 minutes 27 seconds, from game tick 5,172 to 21,328. They exercised crafting, ore processing, a shared locker, an equipped vest, the handheld detector, the linked plant and native chunk eviction. In the locker, incompatible and invalid insertions left the original three assemblies intact. Competing extraction gave the original stack to one client. The other named stack remained at two, and a hopper deposited a separate named stack of four in the open menu. The record shows all three stacks in their expected inventories after restart.

Both clients travelled out of range and the native server reported the locker and reactor locations unloaded. After a dedicated restart and two reconnects, the named locker stack, stored spent result, equipped vest and both linked panel bindings reopened with their previous state. The unprotected owner's fictional score remained 100 in the version-1 disk attachment and the owner's client before and after restart. A read-only inspection of both native client instances found no score attachment on the tracked peer. The vest wearer had the default score. This was a two-client, offline local soak with one complete plant charge.

The final archive also opened a disposable copy of the verified Stage 07 world without the optional GuideME or JEI mods on the server. It preserved both named locker stacks and the existing reactor's binding. The server saved and exited cleanly. All 139 archive paths with nuclear asset and data names match the Stage 07 archive byte for byte. The new archive also contains all 58 explicitly authored English keys.

### Exact production checks

The runtime checkpoint is `9e0d206c4732e29923b65a4b02fdfd19efebefd7`. The 40,181,479-byte archive is `build/nuclear-stage08/eln-26.3-0.1.0-port.jar`, embeds `9e0d206c4732` and has SHA-256 `c5f2439dc12d6abf9916588865e20cc8222a943d7e4134f669aa8e871241c400`. A separate clean checkout rebuilt it byte for byte. Every dedicated package test and both native clients used copies of this archive. ZIP validation found bundled notices and no test saves, logs or credentials. The native server also started from a copied Stage 07 save on the pinned loader without optional integrations.

| Gate | Result |
|---|---|
| Full root JUnit | 1,630 passed, six skipped, zero failures out of 1,636. The extra test relative to the Stage 07 runtime checkpoint checks consumption of the stored waste stack on release and was already present at the Stage 08 starting commit. |
| Focused root JUnit | 217 passed, one output-directory-dependent preview skipped. The separate explicit locker preview passed and produced its software CAD image. |
| CAD and fluid-core | Direct task reruns passed 18 of 18 CAD tests and 102 of 104 fluid-core tests. The other two fluid-core tests were skipped. |
| Packaged nuclear and recipe cases | 65 of 65 passed. All three powered-feed and relieved plant fixtures finished one charge and cooldown. Peak power measured 236.34 W, 1,086.58 W and 1,090.65 W for grades 1, 2 and 3 respectively. |
| Hazard configuration combinations | All four configurations passed with two dedicated tests per run. |
| Independent AWG selection | 51 of 51 passed. The original case verified the exact one-metre refund and the later topology. |
| Full packaged dedicated regression | 2,261 of 2,264 passed in 17.40 minutes. The three failures match the original historical list. The original AWG case passed in this run too. |
| Historical comparison | `golden_descriptors` and `golden_slots` match all 611 and 366 archived failing assertions respectively. JEI's sole unreachable item remains the legacy `nibble_memory_chip`, among 951 listed items. |
| Registry and crafting | The legacy registry manifest and golden source files match Stage 06. The archive contains the identical registry manifest. The live recipe audit found zero collisions across 2,023 recipes. |
| Repeat datagen | Both runs wrote zero files. The 4,523 generated-tree hashes match before and after each run, and the detached worktree is clean. |

Nuclear Expansion V3 is ready for production release on the qualified Minecraft 26.3, NeoForge 26.3.0.75-beta and Java 25 stack. The three historical comparisons remain the known regression baseline. The verified JAR is ready to accompany the [player guide](PLAYER_GUIDE.md) and the corresponding source revision. Branch push and publication are separate release actions.
