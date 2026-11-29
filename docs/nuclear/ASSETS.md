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
| `eln:nuclear_rod_former` | The engineering checkpoint uses a stock block model. The checked CAD model and animation are Stage 03V deliverables. | Stock EA machine icon until Stage 03V | The native three-slot menu is wired. See the Stage 03V contract below. |

Terra's Stage 03 visual pass covers the centrifuge's final menu at multiple GUI scales, indicators and rotor under delivered power, collision and the left/right power hookups in each rotation. Reactor, controller, annunciator and later item art follow their respective hosted stages.

## Stage 03V rod former handoff

The server registers `eln:nuclear_rod_former` at EA descriptor ID 8301. The engineering checkpoint uses the vanilla iron-block housing, the existing EA advanced machine icon and the generic EA inventory screen. Terra owns the replacement assets, animation and GUI layout. Sol owns the final model, screen and hit-target registration and their verification against the shipped JAR.

### Model and placement

| Contract | Specification |
|---|---|
| CAD source and asset key | Add `src/cadmodels/java/mods/eln/cad/models/NuclearRodFormer.java` to the CAD model catalogue. Export the model as `nuclearrodformer` in `assets/eln/model/nuclearrodformer/`. Use the shared CAD palette and atlas. |
| Footprint and model origin | One floor-supported 16 × 16 × 16 px cell. CAD coordinates are corner-based, Y up, front XN at X=0, rear at X=16. The OBJ origin is the exact cell centre (8, 8, 8) in CAD coordinates. The floor is Y=−0.5 in the OBJ. All geometry, including the stroke, stays inside the cell. |
| Housing and collision | Reserve a continuous floor skid from (1, 0, 1) to (15, 2, 15). Maximum housing height is 15 px. Keep the enclosure and control cluster inside the cell. Supply oriented hitboxes from the fixed housing, skid and terminal blocks. Moving hardware and light planes stay inside that collision envelope. |
| EA left power terminal | Conductor centre (8, 2.25, 0), outward normal −Z. Use the EA flank terminal plate, spanning X=4.5..11.5 and Y=0..4. |
| EA right power terminal | Conductor centre (8, 2.25, 16), outward normal +Z. Mirror the left terminal plate. The stud reaches the face plane. |
| Cable clearance | Keep each flank's X=6..10, Y=0..3.5 approach clear of protrusions other than the standard terminal. EA floor lugs extend 2.3 px beyond the face. Both flanks connect to the same 230 V EA input. The six inventory faces are logical automation access. There are no fluid, shaft or signal connectors. |
| Exported parts | `main` is the fixed housing including both terminals. `press` is the moving tool, with CAD origin (8, 10.5, 8) and a 2 px stroke along −Y from its rest pose. `toggle` uses the standard XN-facing lever, with its mount centred at (1.5, 7, 8) and its +X bound at the pivot. `ledpower`, `ledrun` and `ledfault` are individually addressable front indicators. |
| Inventory and held item | Add the icon at `src/main/resources/assets/eln/textures/item/nuclear_rod_former.png`, matching the EA item icon set. Use the closed, de-energized model with the tool at rest for hand and dropped views. |

The renderer applies `front.glRotateXnRef()` before drawing the parts. The standard floor lug uses `CableTerminals.FLANKS`. Sol will connect the CAD hitbox and lever to the descriptor and `MachineSwitch`, enable held-model rendering and remove the interim baked block and item model references when the assets land.

### Animation and renderer fields

`RodFormerRender.display()` returns the latest `RodFormerDisplay`. The normal transparent-node header carries facing and burnt status. The device's payload then carries the state ordinal as one unsigned byte, the paid progress fraction as a double in [0, 1], and measured watts as a nonnegative double. Tracking publishes approximately twice per second and an open menu requests updates every five ticks. Inventory artwork reads the normal synced menu stacks. The client eases visual changes in `refresh(dt)` with `mods.eln.anim`. Paid progress and output stay owned by the server.

| Published state and ordinal | Visual target |
|---|---|
| `OFF` 0 | Lever down, tool at rest, all lamps dark. Keep any retained paid progress visible in the menu. |
| `IDLE` 1 | Lever up, enable lamp lit, tool at rest. The menu identifies that the inputs are incomplete or unusable. |
| `WAITING_FOR_POWER` 2 | Lever up, enable lamp lit, run and fault lamps dark. Freeze the working stroke and show the power wait status. |
| `BLOCKED` 3 | Lever up, enable lamp lit, run and fault lamps dark. Hold the stroke and show the output obstruction status. |
| `WORKING` 4 | Lever up, enable and run lamps lit. Animate the 2 px stroke and use the published work fraction for the progress bar. A completed operation resets that fraction. |
| `FAULT` 5 | Tool at rest, enable and run lamps dark, fault lamp lit where the burnt rendering path permits it. The native burnt-node rules close the menu. |

`enabled()` is true for states 1 through 4. Use it for the lever target and enable lamp. The press may cycle while `WORKING` even at the completion snapshot where progress has reset to zero. Keep the idle, waiting, blocked and fault states distinguishable in text.

### GUI

Use the EA layout engine and `ElnScreen`. Supply `src/main/resources/assets/eln/gui/nuclear_rod_former.json` and the screen presentation for the existing `ElnNodeMenu`. The current backing panel is 176 × 190 px with title, player inventory anchored at (8, 108), and hotbar at Y=166. The default 16 × 16 item-slot origins are (35, 62) for slot 0, (61, 62) for slot 1 and (125, 62) for slot 2. The layout can reposition those three slots together with their captions while keeping the slot indices stable.

- Slot 0 takes reactor rod blanks, slot 1 takes graded concentrate, and slot 2 displays the extract-only fuel rod. Label the two input roles separately. Show the existing grade text via the stack tooltip.
- Show a paid-work bar driven by `progress()`, the localized machine state, and measured draw formatted with `Meters.watts`. Leave sufficient room for all six state labels and scaled text. The stock sneak-use switch remains available. The world lever uses the same server action.
- Verify the model, both native floor lugs, collision, lever click, held/dropped icon and working animation in all four horizontal orientations. Check menu slot interaction and spacing at multiple GUI scales. Use native F2 captures and record paths. Run the CAD checker and `LayoutTest`, then hand the assets to Sol for integrated client and dedicated-server checks.
