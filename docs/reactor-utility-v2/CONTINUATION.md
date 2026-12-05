# Reactor and Utility Refinement V2 continuation

## Source and preserved evidence

- Worktree `ElectricalAge-reactor-utility-refinement-v2`, branch `feature/reactor-utility-refinement-v2`. It was already isolated at the APS V1 tip `74c545dee0fe2e801458bd49ebc7cd18f4271dfb` when this work began.
- The APS archive in `../ElectricalAge-advanced-power-systems-v1/.gradle/eln-advanced-power-systems-v1/run.74c545dee0fe.uF7mkQ/` matched SHA-256 `b572c52b08516b59e26379d1ddef70a3d3df137418565e131ed5bdc35da6eb24`. Its report records passing focused, archive and byte-for-byte rebuild checks, with open native and full-suite gates. It records three inherited full-suite exceptions and the APS energy-exporter GUI packet failure in the same archive. The APS branch, archive and qualification directory were left in place.
- Reactor diagnostics, native board device controls and the fictional sandbox landed in `2ac13d139`. Attachable indicators and legacy retention landed in `8565b7c8a`. Native load control and tab sizing landed in `2093879a5`. Final native equipment picking and chassis salvage landed in `ffc713870`. The player-facing workflow is in [the V2 player guide](PLAYER_GUIDE.md).

## Shutdown investigation

Replayed the packaged APS archive with a copy of its existing native Survival plant. The player-built installation used a separately powered waterlogged 50 V submersible pump, alloy water and steam pipes, a 12 bar relief valve, the native 50 V turbine and a 50 V heater. Installed and bound the Advanced Reactor Control Board using player clicks. Loaded one grade at a time through the reactor inventory and started at 100% demand in Auto. Sampled authoritative controller NBT, the actual turbine and heater circuits, and dedicated server state as work ran and stopped.

| Grade | Paid work completed | Peak sampled heater load | Server stop |
| --- | ---: | ---: | --- |
| 1 | 2,400 | 392 W | `CHARGE_COMPLETE` |
| 2 | 4,800 | 1,145 W | `CHARGE_COMPLETE` |
| 3 | 7,200 | 1,090 W | `CHARGE_COMPLETE` |

All three returned one spent assembly and retained zero damage. The reproduction logged a water vessel near its 2 kg fill throughout. The accounts identify normal charge exhaustion for these runs. The reported unexpected stop remains unidentified without a matching reproduction. The state-machine audit found a separate cause-reporting defect. The generic post-step stop handler could record `COOLANT` after the advanced controller deliberately stopped for full spent storage. V2 preserves `SPENT_OUTPUT` and the paid charge in that path. The protection thresholds remain the existing gameplay values.

Baseline logs and captures are in `.gradle/eln-reactor-utility-refinement-v2/evidence/` under `baseline-grades.log`, `baseline-grades-12.log` and `baseline/`. This directory is outside Gradle's cleanable build output. Mouse misalignment on the WSL desktop was resolved by allowing the native harness to use X11 clicks on the focused Windows client.

## Verification

Evidence lives under `.gradle/eln-reactor-utility-refinement-v2/evidence/`.

- `focused-junit.log` records 220 passing tests. `regression-load-fix.log` records 167 passing focused GameTests, including the spent-output classification, diagnostics and equipment commands, nuclear protections, APS modules, legacy pole behavior, mounted indicator fault, reset and conductor isolation, the native load-bank inhibit, and the recipe collision check.
- `recipes-package.log` passed the packaged recipe collision check. `all-computercraft.log` passed five required cases with CC: Tweaked loaded, including the four named APS ComputerCraft cases. `datagen-idempotence.log` reported zero files rewritten and no tracked generated-resource changes.
- The packaged sandbox-off and sandbox-on matrices passed three cases each. The on matrix includes single-event accounting, bounded block damage, persistent failure, chassis replacement and one-time inventory salvage. See `sandbox-off.log` and `sandbox-on-salvage.log`. The packaged native sandbox replay in `final-native-sandbox/` used the board to trigger `MELTDOWN`, removed two of three test glass decorations at the configured block cap, and confirmed that clearing the marker once left the chassis failed. The WSL client lacked an OpenAL device, so audible playback remains unverified.
- `candidate-az5/` records the packaged two-client practice sequence. One item was loaded from the operator's held stack of two, a second client could not start the reactor, AZ-5 latched, acknowledgement left the latch set, and cooldown gated Reset. Once eligible, Reset preserved the paid charge. A new Start resumed it and the final Stop was logged as `OPERATOR_STOP`. The same replay includes native pump control and commanded versus measured screenshots.
- `candidate-equipment/` contains the native mount and paid removal of an indicator from a player-placed 120/240 V secondary pole. The first use consumed one from a stock of two, the second use consumed none, and removal restored two. The in-game screen reported `De-energized` on Service L1. The energized fault, acknowledgement and reset, circuit isolation and SCADA reading used the focused mounted-pole GameTest.
- `candidate-restart/` records an earlier dedicated restart after chunk eviction with the exact reactor identity, 5,316 paid work units and identical equipment link data. `native-final-restart/` reproduced the check after commissioning all five devices on the later load-bank fix. The same archive, reactor identity, 2,142 paid work units and all five link records matched across the dedicated restart. The board opened in the native client.
- `final-native-equipment/` shows the packaged candidate driving the native water throttle, steam throttle and turbine to 50%. The native load bank caught its internal pull-down being mistaken for external wiring. `c8e8e479f` switches that check to the load bank's actual native port. `native-load-fix/` repeated those controls and used the same board to set an installed 600 W bank to 50% under turbine power. The server measured conductance consistent with 300 W at its commissioned 50 V, the client bank screen showed 300 W requested and 266 W measured at 47.1 V, and all five links survived chunk eviction with 2,142 paid work units. That replay's JAR SHA-256 was `f7855d03da3f6479fec6fe9767869e216a14933aa1f04e7d43ba0e044a3d9d77`. Its game source was `c8e8e479f` with only evidence and tools pending.
- `final-archive-check.log` verified the 1,039 existing registry entries, APS donor notices, and packaged compatibility assets on the sandbox and equipment replay archive `eln-ffc713870.jar`, SHA-256 `ff114d3c738486a37a59f89f8efea82dc9cd828eed695c6b8058cdbe596a445a`. The current development JAR is at `build/libs/eln-26.3-0.1.0-port.jar`. See `development-archive.log` for its provenance and SHA-256.

## Resume production qualification

Source `~/.config/eln/java-env.sh` and run sequential Gradle workloads with `--offline --no-parallel --max-workers=2`. The local native launcher uses a copied server world and loopback ports 26262 and 26263. Keep the APS archive and original world as immutable inputs.

Run [the standalone production verifier](../../tools/verify-reactor-utility-v2.sh) from a clean feature checkout to qualify a fresh artifact. It pins the APS checksum, audits registry and resource compatibility, runs focused, full-suite comparison and packaged checks, and verifies the native reports against the same candidate hash. It also checks generated resource idempotence and archive reproducibility. The full verifier remains open. The evidence above spans multiple candidate revisions, with the revision recorded alongside each packaged native session.

Use `ELN_V4_RESUME_WORLD` to point the [native runner](../../tools/native-v4/native-reactor-utility-v2.py) at a retained copy of the plant. Set `ELN_RUV2_EQUIPMENT=1` to replay just the valves, turbine and load bank on a stopped plant with paid fuel left. Set `ELN_RUV2_RESTART=1` for a restart inspection after the eviction stage. The native runner copies the selected world into the named evidence directory before launching.
