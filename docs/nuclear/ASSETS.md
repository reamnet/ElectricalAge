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

## Stage 03 ore and material implementation

The following authored assets are in `src/main/resources/assets/eln/`. Pixel sources are reproducible with `tools/nuclear/create_textures.py` (Pillow). All still need actual in-game inspection; the dev client launched but the available X11 desktop and window captures were black.

| Registered ID | Texture | Model and item definition |
|---|---|---|
| `eln:nuclear_ore` | `textures/block/nuclear_ore.png` | `blockstates/nuclear_ore.json`, `models/block/nuclear_ore.json`, `items/nuclear_ore.json` |
| `eln:deepslate_nuclear_ore` | `textures/block/deepslate_nuclear_ore.png` | `blockstates/deepslate_nuclear_ore.json`, `models/block/deepslate_nuclear_ore.json`, `items/deepslate_nuclear_ore.json` |
| `eln:nuclear_raw_ore` | `textures/item/nuclear_raw_ore.png` | `models/item/nuclear_raw_ore.json`, `items/nuclear_raw_ore.json` |
| `eln:nuclear_concentrate` | `textures/item/nuclear_concentrate.png` | `models/item/nuclear_concentrate.json`, `items/nuclear_concentrate.json` |
| `eln:nuclear_rod_blank` | `textures/item/nuclear_rod_blank.png` | `models/item/nuclear_rod_blank.json`, `items/nuclear_rod_blank.json` |
| `eln:nuclear_fuel_rod` | `textures/item/nuclear_fuel_rod.png` | `models/item/nuclear_fuel_rod.json`, `items/nuclear_fuel_rod.json` |
| `eln:nuclear_fuel_assembly` | `textures/item/nuclear_fuel_assembly.png` | `models/item/nuclear_fuel_assembly.json`, `items/nuclear_fuel_assembly.json` |

The first table records the Stage 01 handoff. The material and ore files above are shipped in the Stage 03 tree. Final in-game checks for both ore variants and all inventory, hand and dropped material appearances remain open.

| Registered ID | Model source and generated assets | Item asset | Evidence and remaining inspection |
|---|---|---|---|
| `eln:nuclear_centrifuge` | `src/cadmodels/java/mods/eln/cad/models/NuclearCentrifuge.java`; CAD build emits `assets/eln/model/nuclearcentrifuge/` OBJ, atlas, rotation origin and hitbox | `src/main/resources/assets/eln/textures/item/nuclear_centrifuge.png`; generated item definitions under `src/generated/resources/assets/eln/` | Five-angle software preview `build/nuclear-stage01/previews/model-nuclearcentrifuge.png` is from the first geometry version. Native client screenshots `run/screenshots/2026-11-28_22.28.55.png`, `2026-11-28_22.29.45.png` and `2026-11-28_22.32.02.png` show held model, survival placement and menu input after reload before the status-light revision. A menu overlap shown in that run was corrected; re-inspect the corrected version, animation, port alignment and collision. |
| Planned `eln:nuclear_rod_former` | Terra to supply checked CAD/OBJ, atlas, collision and power-port markers consistent with the EA device frame, plus visible idle and working states | Terra to supply the machine icon and item appearance | The menu needs two distinctly identified inputs (blank and concentrate), one output, paid-work progress and enabled/working feedback. Final device registration and opening/sync wiring are Sol's stage. |

Terra's Stage 03 visual pass covers the centrifuge's final menu at multiple GUI scales, indicators and rotor under delivered power, collision and the left/right power hookups in each rotation. Reactor, controller, annunciator and later item art follow their respective hosted stages.
