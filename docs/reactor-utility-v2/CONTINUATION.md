# Reactor and Utility Refinement V2 continuation

## Source and preserved evidence

- Worktree `ElectricalAge-reactor-utility-refinement-v2`, branch `feature/reactor-utility-refinement-v2`. It was already isolated at the APS V1 tip `74c545dee0fe2e801458bd49ebc7cd18f4271dfb` when this work began.
- The APS archive in `../ElectricalAge-advanced-power-systems-v1/.gradle/eln-advanced-power-systems-v1/run.74c545dee0fe.uF7mkQ/` matched SHA-256 `b572c52b08516b59e26379d1ddef70a3d3df137418565e131ed5bdc35da6eb24`. Its report records passing focused, archive and byte-for-byte rebuild checks, with open native and full-suite gates. It records three inherited full-suite exceptions and the APS energy-exporter GUI packet failure in the same archive. The APS branch, archive and qualification directory were left in place.
- Reactor diagnostics, native board device controls and fictional sandbox landed in `2ac13d139`. Attachable fault indicators and legacy retention landed in `8565b7c8a`. The player-facing workflow is in [the V2 player guide](PLAYER_GUIDE.md).

## Shutdown investigation

Replayed the packaged APS archive with a copy of its existing native Survival plant. The player-built installation used a separately powered waterlogged 50 V submersible pump, alloy water and steam pipes, a 12 bar relief valve, the native 50 V turbine and a 50 V heater. Installed and bound the Advanced Reactor Control Board using player clicks. Loaded one grade at a time through the reactor inventory and started at 100% demand in Auto. Sampled authoritative controller NBT, the actual turbine and heater circuits, and dedicated server state as work ran and stopped.

| Grade | Paid work completed | Peak sampled heater load | Server stop |
| --- | ---: | ---: | --- |
| 1 | 2,400 | 392 W | `CHARGE_COMPLETE` |
| 2 | 4,800 | 1,145 W | `CHARGE_COMPLETE` |
| 3 | 7,200 | 1,090 W | `CHARGE_COMPLETE` |

All three returned one spent assembly and retained zero damage. The reproduction logged a water vessel near its 2 kg fill throughout. The accounts identify normal charge exhaustion for these runs. The reported unexpected stop remains unidentified without a matching reproduction. The state-machine audit found a separate cause-reporting defect. The generic post-step stop handler could record `COOLANT` after the advanced controller deliberately stopped for full spent storage. V2 preserves `SPENT_OUTPUT` and the paid charge in that path. The protection thresholds remain the existing gameplay values.

Baseline logs and captures are in `.gradle/eln-reactor-utility-refinement-v2/evidence/` under `baseline-grades.log`, `baseline-grades-12.log` and `baseline/`. This directory is outside Gradle's cleanable build output. Mouse misalignment on the WSL desktop was resolved by allowing the native harness to use X11 clicks on the focused Windows client.

## Verification and resume

Source the installed environment at `~/.config/eln/java-env.sh`. Use `--offline --no-parallel --max-workers=2` for sequential Gradle workloads. The old `/tmp/eln-port-java-env.sh` is absent on this host.

The initial diagnostic JUnit selection passed. Datagen produced the attached indicator recipe, item models and board strings, and the candidate JAR compiled. Continue with the packaged native AZ-5 and equipment playback, the targeted GameTests and the optional sandbox matrix. Use [the production verifier](../../tools/verify-reactor-utility-v2.sh) from a clean feature checkout for the full gates. The verifier pins the APS archive checksum and registry map, inspects the packaged JAR, and retains every stage transcript.

The development archive is `build/libs/eln-26.3-0.1.0-port.jar` in this worktree. Rebuild after the final commits to record their source provenance. The local native launcher uses its own copied server world and loopback ports 26262 and 26263. The APS archive and original world should continue to serve as immutable inputs.
