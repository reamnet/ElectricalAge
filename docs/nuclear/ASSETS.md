# Nuclear assets

Terra owns the asset pass, all graphical code and the in-game visual audit. Stage 01 creates no art files. The material registry points its default item model to vanilla's existing `minecraft:clay_ball` definition. Replace that reference with distinct final assets before release.

| Registry ID or planned family | Terra deliverables | Stage 01 status |
|---|---|---|
| `eln:nuclear_concentrate` | Item texture, displayed icon, `assets/eln/items/nuclear_concentrate.json` and `assets/eln/models/item/nuclear_concentrate.json`. Review grade display across inventory, hand and dropped item. | Existing vanilla model reference only. |
| `eln:nuclear_rod_blank` | Item texture, inventory and in-hand model, `assets/eln/items/nuclear_rod_blank.json` and `assets/eln/models/item/nuclear_rod_blank.json`. | Queue A registration can reuse the same reference. |
| `eln:nuclear_fuel_rod` | Fuel rod artwork, readable grade treatment and `assets/eln/items/nuclear_fuel_rod.json` plus `assets/eln/models/item/nuclear_fuel_rod.json`. | Queue A registration can reuse the same reference. |
| `eln:nuclear_fuel_assembly` | Assembly artwork and grade treatment, `assets/eln/items/nuclear_fuel_assembly.json` and `assets/eln/models/item/nuclear_fuel_assembly.json`. | Queue A registration can reuse the same reference. |
| Planned `eln:nuclear_ore` | Ore-block texture, `assets/eln/blockstates/nuclear_ore.json`, `assets/eln/models/block/nuclear_ore.json` and `assets/eln/items/nuclear_ore.json`. Add `assets/eln/models/item/nuclear_ore.json` if the item model differs from the block model. Any additional host variant needs its own matching set. | Pending. Ore registration and worldgen follow this asset dependency. |
| Planned `eln:nuclear_raw_ore` | Raw ore texture, icon, `assets/eln/items/nuclear_raw_ore.json` and `assets/eln/models/item/nuclear_raw_ore.json`. | Pending with ore registration. |
| Centrifuge and rod forming machine | Checked CAD/OBJ source, atlas, blockstates and block/item model JSON, icon, collision and connection markers, moving parts, powered/idle feedback, sounds and machine GUI. | Pending, IDs assigned with implementation. |
| Reactor and port faces | CAD at the fixed footprint, atlas, blockstates and block/item model JSON, inventory icon, ghost-cell collision/selection alignment, port geometry, active/cooling/failed state effects, sound and damaged appearance. | Pending. |
| Separate external controller | Model, textures, blockstates, item and block model JSON, icon, part hitboxes, GUI layout, fuel/heat/level/condition cues, readable actions and failure feedback. | Pending. |
| Separate physical annunciator | Model, textures, blockstates, item and block model JSON, icon, light meshes and non-color cues for running, cooling, failure and unavailable. | Pending. |
| Spent fuel, cleanup, protective and containment items | Distinct icons, textures, item definitions and models, blockstates and block models where placeable, and in-game effect/sound treatment. | Pending until runtime IDs and interactions are reviewed. |

For each final asset, record the registered ID, exact source and packaged asset paths, the corresponding interaction or port constraints, and actual Minecraft evidence. Check collision and ports in all rotations. Check UI at multiple scales and annunciator reading from ordinary play distance. Update the registration reference and any datagen exclusion when the authored item definition takes over.
