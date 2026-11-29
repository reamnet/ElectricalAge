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
| `eln:nuclear_rod_former` | Checked CAD source and animation helper are delivered; the registered device still uses its engineering checkpoint model. | New icon delivered; registration still uses the stock icon. | The layout and screen are delivered but require client registration. See the Stage 03V delivery below. |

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

## Stage 03V graphical delivery

The rod former artwork below is authored and checked, but is **not yet connected to its registered device**. The current registered former still renders the interim iron block and generic menu. The following paths are repository-relative; generated CAD output under `build/` is recreated, not committed.

| Asset | Source and identifier | Delivered appearance / coordinate details |
|---|---|---|
| Former model | `src/cadmodels/java/mods/eln/cad/models/NuclearRodFormer.java`; registered in `src/cadmodels/java/mods/eln/cad/models/Models.java` and `src/main/resources/assets/eln/model/index.txt`; key `nuclearrodformer` | `generateCadModels` writes `build/generated/cad/assets/eln/model/nuclearrodformer/nuclearrodformer.obj`, `.mtl`, `.png`, `.txt`, `.hitbox`. Shared palette: `paint` = `OilKit.PAINT_200V`, plus darksteel, steel, castiron, brass, copper, rubber, red, led_green and led_amber. A skid, enclosure, exposed die and press, rear frame, front controls and two terminal plates form a single-cell industrial machine. |
| Former icon | `src/main/resources/assets/eln/textures/item/nuclear_rod_former.png`, generated by `tools/nuclear/create_textures.py` | 16 × 16 RGBA inventory artwork, asset ID `eln:item/nuclear_rod_former`. Interim datagen still selects `eln:item/advanced_machine_block`; Sol must change it. |
| Former screen | `src/main/resources/assets/eln/gui/nuclear_rod_former.json`, `src/main/java/mods/eln/nuclear/RodFormerScreen.java`; presentation strings in `src/main/java/mods/eln/nuclear/NuclearLang.java` and `src/generated/resources/assets/eln/lang/en_us.json` | EA layout, 176 × 190 px, coordinates from upper left. Title (8,6), state (8,20), watts (8,32), captions Blank (15,49), Concentrate (53,49), Rod (132,49). Slot frames (22,61), (70,61), (137,61), 18 × 18; actual slot origins (23,62), (71,62), (138,62). Work arrow (101,62), 24 × 16. Inventory label (8,95); player inventory frame (7,107), 162 × 76, first item origin (8,108), hotbar y=166. The two input slot IDs remain 0/1 and output 2. Strings have distinct states and power uses `Meters.watts`. |
| Former animation | `src/main/java/mods/eln/nuclear/RodFormerAnimation.java` | `refresh(dt, display)` and `draw(display, main, press, toggle, power, run, fault)` are ready for the renderer after `front.glRotateXnRef()`. `WORKING` cycles every 1.2 seconds from rest to −2 px Y and back. `WAITING_FOR_POWER` and `BLOCKED` hold the current pose; `OFF`, `IDLE`, `FAULT` reset to rest. Switch uses `Travel.smooth(0.12)` and `MachineSwitch.drawToggle`; lamps use `Led.draw`. Enable = `display.enabled()`, run = WORKING, fault = FAULT. Progress arrow uses the server's `progress()`; animation does not award work. The fault lamp is subject to the existing burnt-render path. |

**Coordinates and connections.** All CAD coordinates are pixels from the block corner, Y up, front XN at X=0; the exported OBJ uses centre (8,8,8) as (0,0,0), and floor Y=−0.5. The skid is (1,0,1)–(15,2,15). The bounding height is 15. Power plate centres are (8,2.25,0) and (8,2.25,16), normals −Z and +Z; the standard EA terminal plate occupies X=4.5..11.5, Y=0..4 with the stripe at 4..4.5. The copper studs reach each face. The EA cable lug extends 2.3 px into the adjacent cell. These are the only physical connectors; all inventory sides are logical. `main` is stationary. The `press` has origin (8,10.5,8), exported origin (0,0.15625,0); its rest ram is at x/z=(8,8), y=9.5..12.5 and its stroke remains in the cell. `toggle` has origin (1.5,7,8), exported (−0.40625,−0.0625,0), and its +X bound/pivot is x=1.5; its handle is x=0.5..1.5. `ledpower`, `ledrun`, `ledfault` face XN at x=1.3..1.5, y=8.5 and z=7,8,9 respectively. Rotate the entire set and its hitboxes using EA's front-XN convention.

The generated former `.hitbox` contains these block-local boxes (xmin,ymin,zmin,xmax,ymax,zmax): `(1,0,1,15,2,15)`, `(2,2,2,14,15,14)`, `(1.3,6,6.5,2,9,9.5)`, `(4.25,0,0,11.75,4.5,1)`, `(4.25,0,15,11.75,4.5,16)`. The central box deliberately encloses the moving tool. The switch target is based on the toggle part's bounding box, expanded by `MachineSwitch.aims`.

**Exact integration for Sol.** Load `Eln.obj.getObj("nuclearrodformer")` and parts `main`, `press`, `toggle`, `ledpower`, `ledrun`, `ledfault`; connect `ModelHitbox.of(model)` to the descriptor, and use its `toggle` with the existing `MachineSwitch` action. Change the interim block `RenderShape.MODEL`/baked iron housing to the usual transparent-node renderer and remove interim baked former references. In `RodFormerRender`, own a `RodFormerAnimation`; call its `refresh(dt, display())` and, in `draw()`, rotate by `front.glRotateXnRef()` before its `draw(...)`. Draw the item with the rest pose and all lamps dark, with the descriptor's item-render hook. Register `RodFormerScreen` and `ElnLayouts.register(RodFormerDescriptor.class, "nuclear_rod_former")` at the existing client registration points; apply the layout to the menu using the standard EA route. Point former item datagen at `item/nuclear_rod_former` and regenerate committed data. Keep server slots, their predicates, publishing and action semantics unchanged. Verify English text fits with the real Minecraft font and every GUI scale. The three captions have fixed-width rectangles and translated strings may need layout review in other languages.

**Centrifuge visual correction.** `src/cadmodels/java/mods/eln/cad/models/NuclearCentrifuge.java` replaces the single cosmetic side block with the same pair of floor terminals at (8,2.25,0)/(8,2.25,16) and adds corresponding terminal boxes to `nuclearcentrifuge.hitbox`. Existing `main`, `rotor`, `ledpower`, `ledrun`, `toggle`, atlas key `nuclearcentrifuge`, 16 × 16 icon `src/main/resources/assets/eln/textures/item/nuclear_centrifuge.png`, and rotor origin (8,14.3,8), Y axis, are unchanged. `CentrifugeRender` advances the rotor at 120 degrees/s when enabled and reporting positive watts; it freezes otherwise. It uses the two lamp parts for enabled and running. Sol must set `CableTerminals.FLANKS` in `CentrifugeDescriptor` to draw cable lugs and connect the generated `ModelHitbox.of(model)` if collision/selection is to follow the supplied geometry; the code currently does neither. Verify the orientation and both power links for all four facings, plus rotor, lights, switch, menu spacing and collisions in game.

**Evidence and remaining visual work.** The checked CAD task generated all 75 models. Five-angle software previews (including atlas mapping) are `build/nuclear-stage03v/model-nuclearrodformer.png` and `build/nuclear-stage03v/model-nuclearcentrifuge.png`. The EA `LayoutTest` passes for the new former layout. A magnified pixel inspection of the existing raw ore, concentrate, blank, fuel rod, assembly, two ore blocks and centrifuge icon found no missing texture or obvious inconsistency, so they were not regenerated or altered. These previews do not establish lighting, live animation, item interaction or game collisions. Native F2 captures and all four orientations, powered operation, UI scales, held/dropped models and material/ore in-game views remain required after integration; record the actual screenshot paths. The centrifuge menu remains its existing generic layout and needs in-game spacing inspection.
