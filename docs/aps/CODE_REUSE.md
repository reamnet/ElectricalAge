# Advanced Power Systems V1 code reuse and attribution

The donor is GrumpyDrago’s Electrical Age 1.21.1 NeoForge port, release `2.0.0-testing.16`, tag `v2.0.0-testing.16`, at commit `aac66a367484d6a838f48b823bd08ae30142146d`. No donor code, tests, documentation or assets have been imported at setup. [Donor release](https://github.com/GrumpyDrago/ElectricalAge1.21.1neoforge-port/releases/tag/v2.0.0-testing.16)

## Donor license and notices

The pinned `LICENSE.md` declares LGPL v3.0 for source, and CC BY-NC-SA 3.0 Unported for graphics and 3D models. The default graphics and model attribution is the Electrical Age team. Individual notices apply to the files they cover. For example, `src/main/resources/assets/eln/model/batterybig/batterybighv.obj` also carries a CC BY-NC-SA 3.0 notice. [Pinned license](https://github.com/GrumpyDrago/ElectricalAge1.21.1neoforge-port/blob/aac66a367484d6a838f48b823bd08ae30142146d/LICENSE.md) · [Donor credits](https://github.com/GrumpyDrago/ElectricalAge1.21.1neoforge-port/blob/aac66a367484d6a838f48b823bd08ae30142146d/docs/credits.md)

The license lists the following exceptions. The paths here follow the license’s spelling. Resolve them to the actual pinned asset and inspect its notice before using it.

| Files under `src/main/resources/assets/eln/textures/` as listed in the license | Attribution or designation |
| --- | --- |
| `blocks/2x3solarpanel.png` | Luis Prado |
| `blocks/scanner.png` | Creative Stall |
| Most of `items/` | Guillermo Guso, The Noun Project |
| `items/halogenlamp.png` | LiveDieRespwn |
| `blocks/smallsolarpanel.png`, `blocks/smallrotatingsolarpanel.png`, `blocks/2x3rotatingsolarpanel.png` | Public domain |

The donor also carries separate Forge/FML credits and licenses under `docs/`. Review the selected code headers, asset notices and accompanying materials when preparing each reuse entry. Preserve applicable notices and modification records in the port. For incompatible asset terms, record the provenance of the original replacement.

## Reuse entries

| Feature | Donor path at the pinned revision | Destination path or existing equivalent | Reuse and adaptation reason | License, copyright and notices | Modification record |
| --- | --- | --- | --- | --- | --- |
| Wire Cutter | `src/main/kotlin/mods/eln/item/WorldTools.kt` (`WireCutterDescriptor`), `src/main/kotlin/mods/eln/gametest/ElnExpansionTests.kt` (`wireCutterCutsALine`) | `src/main/kotlin/mods/eln/item/wiresnips/WireSnipsDescriptor.kt`, `src/main/java/mods/eln/gridnode/GridElement.java`, `src/main/kotlin/mods/eln/gametest/cases/ApsDiagnosticsCases.kt` | Keep the donor two-end and sneak cut flow in the existing Wire Snips. Native `GridLink` owns removal and paid refund. Scope selection by dimension and require permission at both loaded endpoints. | LGPL v3.0 | Adapted item NBT, node interaction and test fixture to the 26.3 port. Added a refusal for ambiguous spans between the same endpoints. |
| Industrial signs | `src/main/kotlin/mods/eln/sixnode/sign/WarningSign.kt`, `src/main/kotlin/mods/eln/craft/CraftingRecipes.kt` | `src/main/kotlin/mods/eln/sixnode/sign/WarningSign.kt`, `src/main/java/mods/eln/datagen/ElnRecipes.java`, `src/main/kotlin/mods/eln/gametest/cases/ApsDiagnosticsCases.kt` | Keep donor passive element, pictogram selection, tooltip and recipe. Adapt the draw call and descriptor registration to six-node and voxel hosting in 26.3. | LGPL v3.0 | Adapted descriptor, rendering hooks and item data generation. |
| Warning sign art | `src/main/resources/assets/eln/model/warningsign/` and `src/main/resources/assets/eln/textures/block/{highvoltagesign,arcflashsign,authorizedpersonnelonlysign,lockoutsign}.png` | `src/main/resources/assets/eln/model/warningsign/` and `src/main/resources/assets/eln/textures/item/{high_voltage_sign,arc_flash_sign,authorized_personnel_only_sign,lockout_sign}.png` | Reuse the original mesh, material, atlas, part definitions and inventory pictograms. | CC BY-NC-SA 3.0 Unported, Electrical Age team. See `assets/eln/licenses/aps01-donor.txt`. | Registered the model in the native model index and renamed inventory pictogram paths. |

Add entries when a phase selects implementations, tests or assets. Record why direct reuse was unsuitable for each major rewrite and link to the supporting source and tests.
