# Advanced Power Systems V1 continuation

## Setup checkpoint

- **Branch and current checkpoint.** `feature/advanced-power-systems-v1`, at the commit that adds this record. Resolve its hash with `git log -1 --format=%H -- docs/aps/CONTINUATION.md`. The checked starting revision was `57ae3a4e99b331551cc2c31bcf0a4ebf401054a1`.
- **Completed functionality.** Established the seven APS records. Confirmed that pinned official upstream `dc48f79343f609e4225c2624e5d84e020abed884` is already an ancestor of the starting revision. Verified the donor release tag `v2.0.0-testing.16` resolves to `aac66a367484d6a838f48b823bd08ae30142146d` remotely and in the clean detached checkout at `~/projects/electrical-age-port/ElectricalAge-APS-donor`.
- **Source reuse decisions.** Reviewed the pinned donor license and initial notice locations. Feature-specific equivalent searches, donor file review and reuse choices start with the first phase assignment. No donor files have been imported.
- **Checks passed.** Verified destination and donor pins, upstream ancestry and the SHA-256 of the existing production JAR. The V4 qualification summary records its build source at `699f09e50edbddf3409aadf1acbfa416d9f64dfa`. The only difference from that commit to the APS starting revision is `tools/native-v4/native-nuclear-controls.py`. Setup did not rerun baseline qualification or launch a game.
- **Known failures and environment.** `mctest doctor` found both JDKs, the wrapper, Python and the desktop tools. It exited 1 because the fresh APS worktree lacks `run/server.properties` and its own built JAR. The older `/tmp/eln-port-java-env.sh` wrapper is absent. The existing qualification environment at `~/.config/eln/java-env.sh` loads the installed JDKs and Gradle cache. Prepare a local server configuration and APS artifact when the assigned work needs native runs.
- **Pending functionality.** Awaiting individual phase scope. There is no APS gameplay code, asset, recipe or integration in this checkpoint.
- **Uncommitted work and active processes.** None at this checkpoint. No repository changes outside these records, and no builds, clients or servers started for APS.
- **Exact next action.** On receipt of the first APS phase assignment, record its scope in `FEATURE_MANIFEST.md`, search the destination for equivalent behavior, then inspect the corresponding files, dependencies, tests and notices at the pinned donor revision before editing mod code.

## Qualified baseline evidence

- Production JAR relative to the sibling Nuclear Advanced Controls V4 worktree at `../ElectricalAge-nuclear-advanced-controls-v4/.gradle/eln-nuclear-controls-v4/run.699f09e50edb.r8Ag0n/eln-26.3-0.1.0-port.jar`. SHA-256 verified locally as `4b17afdd642c959cb4d7e5f943f14cbafb74baab1ad308b45456f4f1e354b613`.
- Qualification summary at `../nuclear-advanced-controls-v4-evidence.kCBPXJ/SUMMARY.txt`, relative to the APS worktree root. It records the original automated gates, native continuation on the same archive and byte-for-byte rebuild verification.
