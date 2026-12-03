# Advanced Power Systems V1 development rules

Lead the programming, graphical asset work, integration, testing and documentation for the Electrical Age fork. Selectively port useful advanced electrical equipment and gameplay systems from GrumpyDrago’s Electrical Age 1.21.1 NeoForge expansion to Minecraft 26.3. Wait for each individual APS phase assignment before implementing its features. Do not delegate to Terra or Qwen or launch additional models.

## Source pins

| Role | Repository or local checkout | Pinned revision or checksum |
| --- | --- | --- |
| APS destination | [reamnet/ElectricalAge](https://github.com/reamnet/ElectricalAge), `~/projects/electrical-age-port/ElectricalAge-advanced-power-systems-v1`, branch `feature/advanced-power-systems-v1` | Qualified starting revision `57ae3a4e99b331551cc2c31bcf0a4ebf401054a1` |
| Nuclear Advanced Controls V4 | Qualified production source | `699f09e50edbddf3409aadf1acbfa416d9f64dfa` |
| Nuclear Advanced Controls V4 | Qualified production archive SHA-256 | `4b17afdd642c959cb4d7e5f943f14cbafb74baab1ad308b45456f4f1e354b613` |
| Official upstream | [Electrical-Age/ElectricalAge](https://github.com/Electrical-Age/ElectricalAge) | `dc48f79343f609e4225c2624e5d84e020abed884` |
| Donor | [GrumpyDrago/ElectricalAge1.21.1neoforge-port](https://github.com/GrumpyDrago/ElectricalAge1.21.1neoforge-port), release `2.0.0-testing.16`, `~/projects/electrical-age-port/ElectricalAge-APS-donor` | `aac66a367484d6a838f48b823bd08ae30142146d` |

Verify the donor release revision and keep its separate checkout at detached HEAD as a read-only reference. Do not merge the donor wholesale or fetch newer destination upstream revisions during the project.

## Code reuse

For each assigned feature:

1. Search the destination for an existing equivalent.
2. Identify the exact donor implementation and its dependencies.
3. Reuse working destination abstractions wherever available.
4. Import working donor implementations for missing functionality.
5. Adapt only what Minecraft 26.3, NeoForge, Java, Kotlin and the destination architecture require.
6. Reuse relevant donor tests and adapt them to the destination test infrastructure.
7. Preserve attribution and document source provenance.

Prefer existing destination logic first, then a shared destination abstraction extended with donor functionality, then direct donor reuse with minimal adaptations. Write new logic only where these approaches cannot work. Preserve stable mathematics and gameplay behavior. Avoid unnecessary architectural layers, duplicate classes and obsolete Minecraft or NeoForge integration code where a modern destination equivalent exists.

Prioritize reuse of device operating logic, electrical simulation components, protection state machines, battery models, energy conversion logic, control algorithms, compatible persistence structures, GUI behavior, telemetry structures, configuration logic, balanced recipes, licensed and compatible models and textures, regression tests and documentation.

Maintain [Code reuse](CODE_REUSE.md) with exact donor and destination paths, the adaptation reason and the applicable license. Explain why direct reuse was unsuitable for each major rewritten feature.

## Destination architecture

Preserve the following systems and their existing behavior:

- Official voxel cable engine, AWG single-core and multicore cables, geometry, routing, previews, paid cable inventory accounting and legacy cable compatibility.
- Modular substations, modular busbars, overhead power lines, American breaker panels, surface-mounted outlets, UPS units and transfer equipment.
- Native fluid simulation, Nuclear Expansion V3, Nuclear Advanced Controls V4, reactor identity, authorization and emergency shutdown.
- Functional fans, previous equipment retirements, existing registry identities and saved-world compatibility.

Integrate new equipment with the official voxel cable architecture. Keep retired equipment out of new registrations and keep routing in the existing engine.

## Licensing

Review the pinned donor `LICENSE.md` and individual source and asset notices. Preserve LGPL v3 obligations, copyright notices and modification records for reused code. Respect CC BY-NC-SA 3.0 and the applicable attribution exceptions for graphics and models. Create original replacements where asset terms are incompatible with the intended distribution. Maintain third-party notices and asset provenance.

## Electrical simulation and balance

Prefer supported voltage classes and proven operating ranges. Active 12.8 kV, 51.2 kV, 69 kV and 230 kV gameplay equipment requires independent solver qualification. Keep high-voltage solver modernization in its separate project.

Compare donor ratings with native generation capacity, cable ratings, battery capacity and discharge, turbine output, generator fuel use, machine demand, crafting progression, and the construction cost and generation potential of nuclear plants. New equipment should complement existing machinery. Record the comparisons, selected ratings and rationale in [Balance](BALANCE.md). Keep generation accounted for, prevent inventory duplication and free energy, and keep conversion losses and efficiency within configured bounds.

## Optional integrations

Keep ComputerCraft, Jade, GuideME and similar integrations optional. Verify compatibility with Minecraft 26.3 and the pinned NeoForge target. Retain the destination platform and dependency versions. If a compatible dependency is unavailable, preserve an integration-ready interface and document the affected functionality as blocked. Claim support only for verified behavior.

## Workload and checkpoints

The host has about 19 GiB available to WSL, eight CPU threads and 8 GiB swap. Run expensive workloads sequentially, generally with no more than two Gradle workers. Avoid repeatedly polling long builds. Reuse the existing dependency caches and qualification infrastructure. Run focused checks at implementation checkpoints and reserve full production qualification for integrated APS V1. Use the existing Nuclear Advanced Controls V4 qualification evidence. Avoid destructive Git operations and leave pushes and publication for explicit authorization.

Maintain [Feature manifest](FEATURE_MANIFEST.md), [Code reuse](CODE_REUSE.md), [Balance](BALANCE.md), [Test plan](TEST_PLAN.md), [Continuation](CONTINUATION.md) and [Player guide](PLAYER_GUIDE.md) alongside these rules. At every coherent checkpoint, commit the completed work and update the continuation record with the current commit, completed functionality, reuse decisions, passing tests, pending functionality, known failures, uncommitted work, active processes and exact next action. If hosted usage becomes limited, prioritize preserving completed work and recording the continuation point. Resume from the recorded checkpoint and avoid restarting completed phases.
