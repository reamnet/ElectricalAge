# Native Gameplay Refinement V4 checks

Run the release workflow from the clean refinement worktree.

```bash
bash tools/verify-sync-release.sh --gameplay-v4
```

The V4 profile copies these drivers into its private result directory and uses the existing Stage 08 Java runtime, Minecraft client assets, and desktop input helpers. The drivers use a dedicated server and actual clients. Server commands prepare the disposable world, supply stock, position the actors and read measurements. The copied world uses peaceful difficulty to keep hostile mobs from changing the placement fixtures. Player clicks create the routes, connect machines and operate the reactor. Each driver stops its own processes.

For a focused rerun, source the configured Java environment first. Point `ELN_NUCLEAR_FIXTURES` at the local `ElectricalAge-nuclear` worktree with the qualified Stage 08 artifacts. Point `ELN_NATIVE_OUTPUT_ROOT` at an existing evidence directory. Then invoke a driver with a runtime JAR and a unique scenario directory name. The Windows desktop helpers require the working WSLg setup used by the Stage 08 workflow.

## Nuclear Advanced Controls V4

The release profile is `bash tools/verify-sync-release.sh --nuclear-controls-v4` from a clean `feature/nuclear-advanced-controls-v4` worktree. It uses the locally qualified Gameplay V4 archive and Stage 08 runtime fixtures. The default native scenario builds a fresh survival plant, adds the control room and uses the two clients to operate it, then restarts the dedicated server. Logs, F2 screenshots, saved identities and turbine measurements are written under the release run directory.

During development, the same native driver can use a copy of a previously captured plant save through `ELN_V4_RESUME_WORLD`. Supply an empty output parent with `ELN_NATIVE_OUTPUT_ROOT` and the Stage 08 worktree with `ELN_NUCLEAR_FIXTURES`. The driver accepts the candidate JAR path and a new output directory name. The release profile always starts from the original fixture and runs the fresh-plant sequence.

## Reactor control-board presentation

Use `native-reactor-board.py` with the candidate JAR and the existing Stage 08 client fixtures. Set
`ELN_V4_RESUME_WORLD` to a retained stopped industrial plant with a paid Grade 3 charge. The default
scenario places a board in Survival and captures the console while linked, unlinked, running, tripped
and showing an authorized fictional sandbox event. It checks the observer's access with a second
client and pauses the event before terminal effects.

Set `ELN_REACTOR_BOARD_SCENARIO=restart` and use the console scenario's saved world as
`ELN_V4_RESUME_WORLD`. Set `ELN_REACTOR_BOARD_PRIOR` to its `board-results.json` to compare the
charge, latch, reactor and equipment links after restarting. The `fluid` scenario uses a retained
small plant and the fluid-module commissioning replay. It shows the board reading and controlling
both native channels with the sandbox disabled. Give each run a fresh scenario directory name.
