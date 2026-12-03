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
