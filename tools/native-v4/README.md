# Native Gameplay Refinement V4 checks

Run the release workflow from the clean refinement worktree.

```bash
bash tools/verify-sync-release.sh --gameplay-v4
```

The V4 profile copies these drivers into its private result directory and uses the existing Stage 08 Java runtime, Minecraft client assets, and desktop input helpers. The drivers use a dedicated server and actual clients. Server commands prepare the disposable world, supply stock, position the actors and read measurements. The copied world uses peaceful difficulty to keep hostile mobs from changing the placement fixtures. Player clicks create the routes, connect machines and operate the reactor. Each driver stops its own processes.

For a focused rerun, source the configured Java environment first. Point `ELN_NUCLEAR_FIXTURES` at the local `ElectricalAge-nuclear` worktree with the qualified Stage 08 artifacts. Point `ELN_NATIVE_OUTPUT_ROOT` at an existing evidence directory. Then invoke a driver with a runtime JAR and a unique scenario directory name. The Windows desktop helpers require the working WSLg setup used by the Stage 08 workflow.
