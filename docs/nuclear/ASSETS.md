# Nuclear assets

Terra exclusively designs the graphical assets and owns their visual audit. Sol wires the models, hitboxes, screens and renderer inputs into the game. Qwen is strictly text-only and has zero graphical assignments. The table below records the Stage 01 starting point, when the material registry used vanilla's `minecraft:clay_ball` definition.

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
| `eln:nuclear_rod_former` | `src/cadmodels/java/mods/eln/cad/models/NuclearRodFormer.java` emits `assets/eln/model/nuclearrodformer/`. Stage 03I uses the CAD parts, authored hitbox and client animation. | `textures/item/nuclear_rod_former.png` in the inventory, rest-pose CAD model in hand and on the ground. | The registered screen uses `gui/nuclear_rod_former.json`. See the Stage 03V contract below and the [Stage 03I verification](PROGRESS.md#stage-03i-final-integration). |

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

The table records Terra's graphical delivery. Stage 03I connected these assets to the registered device. Paths are repository-relative, and the build generates the CAD output under `build/`.

| Asset | Source and identifier | Delivered appearance / coordinate details |
|---|---|---|
| Former model | `src/cadmodels/java/mods/eln/cad/models/NuclearRodFormer.java`; registered in `src/cadmodels/java/mods/eln/cad/models/Models.java` and `src/main/resources/assets/eln/model/index.txt`; key `nuclearrodformer` | `generateCadModels` writes `nuclearrodformer.obj`, `.mtl`, `.txt`, `.hitbox` and `tex.png` in `build/generated/cad/assets/eln/model/nuclearrodformer/`. The shared palette uses `OilKit.PAINT_200V` for `paint`, plus darksteel, steel, castiron, brass, copper, rubber, red, led_green and led_amber. A skid, enclosure, exposed die and press, rear frame, front controls and two terminal plates form a single-cell industrial machine. |
| Former icon | `src/main/resources/assets/eln/textures/item/nuclear_rod_former.png`, generated by `tools/nuclear/create_textures.py` | 16 × 16 RGBA inventory artwork, asset ID `eln:item/nuclear_rod_former`. Datagen selects this texture for the inventory icon and the held model particles. |
| Former screen | `src/main/resources/assets/eln/gui/nuclear_rod_former.json`, `src/main/java/mods/eln/nuclear/RodFormerScreen.java`; presentation strings in `src/main/java/mods/eln/nuclear/NuclearLang.java` and `src/generated/resources/assets/eln/lang/en_us.json` | EA layout, 176 × 190 px, coordinates from upper left. Title (8,6), state (8,20), watts (8,32), captions Blank (15,49), Concentrate (53,49), Rod (132,49). Slot frames (22,61), (70,61), (137,61), 18 × 18; actual slot origins (23,62), (71,62), (138,62). Work arrow (101,62), 24 × 16. Inventory label (8,95); player inventory frame (7,107), 162 × 76, first item origin (8,108), hotbar y=166. The two input slot IDs remain 0/1 and output 2. Strings have distinct states and power uses `Meters.watts`. |
| Former animation | `src/main/java/mods/eln/nuclear/RodFormerAnimation.java` | `refresh(dt, display)` and `draw(display, main, press, toggle, power, run, fault)` are ready for the renderer after `front.glRotateXnRef()`. `WORKING` cycles every 1.2 seconds from rest to −2 px Y and back. `WAITING_FOR_POWER` and `BLOCKED` hold the current pose; `OFF`, `IDLE`, `FAULT` reset to rest. Switch uses `Travel.smooth(0.12)` and `MachineSwitch.drawToggle`; lamps use `Led.draw`. Enable = `display.enabled()`, run = WORKING, fault = FAULT. Progress arrow uses the server's `progress()`; animation does not award work. The fault lamp is subject to the existing burnt-render path. |

**Coordinates and connections.** All CAD coordinates are pixels from the block corner, Y up, front XN at X=0; the exported OBJ uses centre (8,8,8) as (0,0,0), and floor Y=−0.5. The skid is (1,0,1)–(15,2,15). The bounding height is 15. Power plate centres are (8,2.25,0) and (8,2.25,16), normals −Z and +Z; the standard EA terminal plate occupies X=4.5..11.5, Y=0..4 with the stripe at 4..4.5. The copper studs reach each face. The EA cable lug extends 2.3 px into the adjacent cell. These are the only physical connectors; all inventory sides are logical. `main` is stationary. The `press` has origin (8,10.5,8), exported origin (0,0.15625,0); its rest ram is at x/z=(8,8), y=9.5..12.5 and its stroke remains in the cell. `toggle` has origin (1.5,7,8), exported (−0.40625,−0.0625,0), and its +X bound/pivot is x=1.5; its handle is x=0.5..1.5. `ledpower`, `ledrun`, `ledfault` face XN at x=1.3..1.5, y=8.5 and z=7,8,9 respectively. Rotate the entire set and its hitboxes using EA's front-XN convention.

The integrated former `.hitbox` contains `(1,0,1,15,2,15)`, `(2,2,2,14,15,14)`, `(0.5,6,6.5,2,9,9.5)`, `(4.25,0,0,11.75,4.5,1)` and `(4.25,0,15,11.75,4.5,16)` in block-local px, with minimum coordinates first. The control box reaches X=0.5 so selection includes the lever tip. The central box encloses the moving tool. The switch target is based on the toggle part's bounding box, expanded by `MachineSwitch.aims`. Both machines request dynamic native collision so their authored shapes can follow the facing stored by the node.

**Runtime integration.** `RodFormerDescriptor` loads `nuclearrodformer` and its six named parts, uses `ModelHitbox.of(model)` for collision and selection, and passes `toggle` to the standard `MachineSwitch`. `RodFormerRender` refreshes the animation from `display()` and draws it after `front.glRotateXnRef()`. The descriptor draws the item in the rest pose with all lamps dark. `ClientScreens` registers `RodFormerScreen` and the layout `nuclear_rod_former`. The layout places the three existing menu slots, and the default blockstate supplies particles for the transparent-node renderer. The slot predicates, publication and switch action retain their existing contracts. The caption rectangles have fixed widths. Translated strings should be reviewed against them.

**Centrifuge visual correction.** `NuclearCentrifuge.java` supplies two floor terminals at (8,2.25,0) and (8,2.25,16) and the corresponding boxes in `nuclearcentrifuge.hitbox`. `CentrifugeDescriptor` uses that hitbox and `CableTerminals.FLANKS`. The `main`, `rotor`, `ledpower`, `ledrun` and `toggle` parts, atlas key `nuclearcentrifuge`, icon `textures/item/nuclear_centrifuge.png`, and Y-axis rotor origin (8,14.3,8) retain their Stage 03V coordinates. `CentrifugeRender` advances the rotor at 120 degrees/s when enabled and reporting positive watts. It otherwise holds the rotor, and uses the two lamp parts for enabled and running.

**Evidence.** The checked CAD task generated all 75 models. Five-angle software previews with atlas mapping are `build/nuclear-stage03v/model-nuclearrodformer.png` and `build/nuclear-stage03v/model-nuclearcentrifuge.png`. The EA `LayoutTest` passes for the former layout. Terra inspected the raw ore, concentrate, blank, fuel rod, assembly, both ore blocks and centrifuge icon at a magnified pixel scale. The [Stage 03I progress entry](PROGRESS.md#stage-03i-final-integration) records native client captures and the dedicated rotation and collision checks.

## Stage 04 Terra handoff

This is the Stage 05 art assignment. Its input is the verified Stage 04 server contract. Terra delivers the three models, four icons, two layouts and the resource definitions below. Sol integrates them with the block entities, control witnesses, menu, status publication and native port hit targets.

The housing occupies 3 × 3 × 3 blocks. In source CAD pixels, its origin is the lower corner of the bottom front centre cell. Source X increases toward the back, Y increases up and Z increases right. The shell bounds are X=0..48, Y=0..48, Z=−16..32. Export relative to the centre of the owning cell at **(8,8,8)** with front XN. Divide source offsets from this point by 16 for exported OBJ coordinates. Use the same XN rotation for the shell, indicators, ports, hitboxes and pick targets. Components remain in their assigned cells in all four orientations.

| Attachment | Occupied cell | Source centre | Exported centre | Outward normal |
|---|---|---|---|---|
| Water intake | (1,0,−1) | (24,8,−16) | (1,0,−1.5) | −Z |
| Steam outlet | (1,2,0) | (24,48,8) | (1,2.5,0) | +Y |

Both connectors are native EA centred pipe endpoints at the face centre (8,8). Keep a clear 8 × 8 px connection envelope centred on the flange and leave the adjacent cell clear of artwork and collision. Keep outer controls on the front face of the owner, away from both pipe collars. The runtime has full-cell collision and selection until Sol integrates the authored shapes. Supply per-cell local box bounds in pixels from each cell corner, with the owning-cell offset and min/max coordinates. An outline or collision box stays within 0..16 on each axis of its cell. Include a closed floor on walkable areas and preserve selection at both port faces. List any visible cutout that changes gameplay reach.

| Front | Intake cell offset and outward face | Outlet cell offset and outward face |
|---|---|---|
| XN (west) | (1,0,−1), north | (1,2,0), up |
| XP (east) | (−1,0,1), south | (−1,2,0), up |
| ZN (north) | (1,0,1), east | (0,2,1), up |
| ZP (south) | (−1,0,−1), west | (0,2,−1), up |

| Deliverable | Asset path or CAD key | Required parts and origin |
|---|---|---|
| Controller housing | `src/cadmodels/java/mods/eln/cad/models/NuclearReactor.java`, key `nuclearreactor` | `main` and separately drawable `led_run`, `led_cool`, `led_fault`, `led_unavailable`. The four front indicator centres in source pixels are (0.5,10,4), (0.5,10,6.5), (0.5,10,9), (0.5,10,11.5), with normal −X. Aim the two stationary collars at the table attachments. |
| External control console | `src/cadmodels/java/mods/eln/cad/models/NuclearControlPanel.java`, key `nuclearcontrolpanel` | One 16 × 16 × 16 px envelope, origin (8,8,8), front XN. Supply `main`, `start`, `stop` and `led_link`. Put their front centres at (1,7,5), (1,7,11), and (1,11,8) respectively, with normal −X. The button rest positions lie within the envelope and travel up to 1 px in +X. Supply front selection boxes for both actions. |
| Annunciator | `src/cadmodels/java/mods/eln/cad/models/NuclearAnnunciator.java`, key `nuclearannunciator` | One 16 × 16 × 16 px envelope, origin (8,8,8), front XN. Supply `main`, `led_run`, `led_cool`, `led_fault` and `led_unavailable`, with front centres at (1,10,4), (1,10,6.5), (1,10,9), (1,10,11.5). The first layout has no external physical connectors on either panel device. |
| CAD outputs | Add the three keys to the CAD model list and model index. The checked build packages to `assets/eln/model/<key>/`. | Deliver named OBJ parts, MTL, 16 px cell texture atlas, part-origin metadata and collision and selection boxes. Include one row per occupied cell with its local boxes, or explicitly mark it purposefully empty. Use the standard single-cell `.hitbox` format for the panel and annunciator. |
| Inventory artwork | `src/main/resources/assets/eln/textures/item/nuclear_reactor.png`, `nuclear_control_panel.png`, `nuclear_annunciator.png`, `nuclear_spent_assembly.png` | Provide 16 × 16 RGBA icons for these four items. The spent assembly needs a distinct spent silhouette or marking. A reservation has no inventory item. |
| Block resources | `assets/eln/blockstates/<id>.json` and `assets/eln/models/block/<id>.json` under `src/main/resources` | Supply particle/model references for `nuclear_reactor`, `nuclear_reactor_fragment`, `nuclear_control_panel` and `nuclear_annunciator`. The fragment uses the matching shell particles and no rendered shell. Draw the 27-cell model once from the controller block entity and provide its rotated render bounds to Sol. Resolve the generated particle fallback when authored blockstates are wired. |
| Item resources | `assets/eln/items/<id>.json` and `assets/eln/models/item/<id>.json` under `src/main/resources` | Match the four icons above. Keep the reactor kit a compact item depiction. The two small devices use their unlit rest pose in any model-based hand or dropped view. The spent assembly uses its flat item art. |
| Screen layouts | `src/main/resources/assets/eln/gui/nuclear_reactor.json` and `nuclear_control_panel.json` | Use the panel sizes, frame-relative coordinates and stable IDs below. Supply any custom sprite named by the layout with its UV rectangle and rest/hover/press/disabled states. Use the standard EA panel, widgets and slot frames where they fit. |

### Moving parts and renderer inputs

Use the facing from the host block state and one `NuclearReactorStatus` from server publication. `formed` and `available` are separate inputs. Treat either false as unavailable. The models use the following poses and cues.

| State | Housing and annunciator | Console and screen |
|---|---|---|
| Unavailable | Illuminate `led_unavailable` only | Link lamp off. Show unavailable and hide all numeric readings. Disable Start and Stop. |
| OFF | Neutral, all lamps off | Link lamp on. Show Off and the available readings. |
| RUNNING | Illuminate `led_run` only | Link lamp on. Show Running and the available readings. |
| COOLDOWN | Illuminate `led_cool` only | Link lamp on. Show Cooldown and the available readings. |
| DAMAGED or FAILED | Illuminate `led_fault` only | Link lamp on. Show the distinct Damaged or Failed label and the available readings. |

Use legible shapes or text to distinguish the four active lamp cues independently of color. Static mesh parts share their model origin. Housing, collars and annunciator stay stationary. Each console button has a rest pose and moves separately in +X by up to 1 px during a press, returning on release. Its origin is the corresponding front centre in the model table, exported at (−7/16,−1/16,−3/16) for `start` and (−7/16,−1/16,3/16) for `stop`. Keep both travel envelopes within the console cell and keep their front selection boxes distinct. Press animation acknowledges local input. Lifecycle indicators follow the server snapshot. The first layout uses these visual cues and the existing block feedback.

### Screen dimensions and data

Coordinates are EA layout rectangles `[left, top, width, height]` in GUI pixels. Both panels use title `[8,6,180,9]`, state `[8,19,180,9]`, work `[8,32,86,9]`, shell `[102,32,86,9]`, water `[8,44,86,9]`, steam `[102,44,86,9]` and damage `[8,56,180,9]`.

| Panel | Size | Layout |
|---|---|---|
| Reactor | 196 × 200 | Fuel label `[8,71,42,9]`, spent label `[53,71,43,9]`, slot 0 frame `[17,83,18,18]`, slot 1 frame `[61,83,18,18]`. Start action 0 `[100,83,42,18]`, Stop action 1 `[146,83,42,18]`. Inventory label `[17,104,162,9]` and inventory area `[17,117,162,76]`. |
| Linked control panel | 196 × 100 | Start action 0 `[8,75,86,18]` and Stop action 1 `[102,75,86,18]`. This menu has zero item slots. |

The local menu's 16 × 16 item anchors are (18,84) and (62,84). Player slots 2–28 start at (18,118), with 18 px row and column pitch over three rows. Hotbar slots 29–37 start at (18,176). Text uses translations and the EA unit formatters. Check scaled GUI 1 and 2, including long state labels and the widest telemetry values. Remaining work is an integer game value, shell temperature is absolute kelvin, water is a fraction, steam is outward EA mB/s, and damage is a score from 0 to 100. The local slots show native synced item stacks. The annunciator has no screen.

Sol supplies a server-published status view at the linked console and annunciator so either can display a loaded target outside client tracking range. Show Start as enabled for an available OFF or DAMAGED target. Show Stop as enabled whenever the target is available. The server still checks current fuel, coolant, heat, pending output and authorization on each request. Local menu actions and linked controls send the current menu ID, session UUID and Start/Stop action. Use the same unavailable cue for an unlinked console and one whose target can no longer be resolved.

### Acceptance

Terra supplies the checked CAD results, exact asset and box paths, state/animation specimens, UI coordinates and native Minecraft screenshot paths from the integrated build. Capture the assembled housing, pipe attachment, outline and collision, console targets, annunciator cues and held and dropped items in the four facings where applicable. Capture both menus at GUI scales 1 and 2.

Sol verifies the same production JAR with two clients on a dedicated server. Open both menus, move fuel and spent stacks, issue near-simultaneous Start and Stop from owner and authorized second viewer, and verify an unauthorized viewer cannot control either position. Reopen and reconnect to check stale-session refusal. Move out of menu range, unload or replace the target, and verify immediate unavailable feedback, cleared readings and safe recovery. Observe the remote console and annunciator while the target is outside client tracking but loaded, then unload the target. Run the separate turbine, generator and electrical load acceptance with measured resource flow.

## Stage 05 graphical delivery

This is an asset handoff, not integrated gameplay. Coordinates and state semantics in the Stage 04 handoff above remain authoritative. No controller simulation or packet contract has been changed.

| Asset ID | Authored paths and output |
|---|---|
| `nuclearreactor` | `src/cadmodels/java/mods/eln/cad/models/NuclearReactor.java`; generated `build/generated/cad/assets/eln/model/nuclearreactor/{nuclearreactor.obj,nuclearreactor.mtl,tex.png}`. |
| `nuclearcontrolpanel` | `src/cadmodels/java/mods/eln/cad/models/NuclearControlPanel.java`; generated same directory pattern with OBJ, MTL, `tex.png`, `.txt` and `.hitbox`. |
| `nuclearannunciator` | `src/cadmodels/java/mods/eln/cad/models/NuclearAnnunciator.java`; generated same directory pattern with OBJ, MTL, `tex.png` and `.hitbox`. Shared indicator geometry: `src/cadmodels/java/mods/eln/cad/models/NuclearVisuals.java`. |
| Inventory | `src/main/resources/assets/eln/textures/item/{nuclear_reactor,nuclear_control_panel,nuclear_annunciator,nuclear_spent_assembly}.png`, 16×16 RGBA, IDs `eln:item/<name>`. Reproduce using `tools/nuclear/create_textures.py` with Pillow. Matching authored definitions `assets/eln/items/<name>.json` and flat models `assets/eln/models/item/<name>.json` use these textures. |
| Block particles | `src/main/resources/assets/eln/blockstates/{nuclear_reactor,nuclear_reactor_fragment,nuclear_control_panel,nuclear_annunciator}.json` and matching `models/block/<name>.json`. These are particle-only, with no baked shell; fragment shares reactor particle art. `ElnModels` skips the two existing generated blockstates to avoid duplicate resources. Future panel registration must also skip generating those authored blockstates. |
| GUI | `src/main/resources/assets/eln/gui/nuclear_reactor.json` and `nuclear_control_panel.json`. EA standard slot, button and inventory widgets; no custom sprite. |
| Motion | `src/main/java/mods/eln/nuclear/NuclearPanelAnimation.java`: independent local booleans `startPressed` and `stopPressed`, refreshed with elapsed seconds, smooth 0.06 s, each slides +X by 1/16 block and returns on release. Call `draw` after the XN transform. No fictional toggle is required by this contract. |

All model positions use the owner-cell centre `(8,8,8)` as OBJ zero and source XN as front. The housing spans X `.1..47.5`, Y `0..48`, Z `-16..32` including the collars; pipe centres and rotation table are those above. The water and steam collars end at their native face planes and do not enter adjacent cells. Housing `main` is stationary. Housing and annunciator each have `led_run`, `led_cool`, `led_fault`, `led_unavailable`, centred on the four specified coordinates; they have horizontal, vertical, square and long horizontal lens silhouettes respectively. Console `main`, `start`, `stop`, `led_link` use the specified centres, with start/stop origins in the emitted `.txt`. Console button rest bounds are X `.7..1.3`, Y `6.1..7.9`, Z `4.1..5.9` or `10.1..11.9`; travel ends at X `1.7..2.3`. Front action selection boxes are these bounds expanded to X `.5..2.4`, Y `5.8..8.2`, and Z `3.8..6.2` / `9.8..12.2` respectively. They are distinct and remain within the cell. `led_link` bounds are X `.8..1.3`, Y `10.6..11.4`, Z `7.6..8.4`.

The conservative authored housing collision and selection are in `docs/nuclear/assets/nuclear_reactor_cells.json`: one full-cell box in each of the 27 cells, preserving existing behavior, floor and port-face selection. These are intentionally solid equipment; the narrow visual edge recesses are not gameplay openings. The console and annunciator boxes are emitted in their `.hitbox` files. Rotate offsets and boxes together by host facing. The two native pipe endpoint faces must keep their existing interaction priority over the solid selection box.

For the two layouts the IDs `title`, `state`, `work`, `shell`, `water`, `steam`, `damage`, `fuel`, `spent`, `inventory`, `start`, `stop` and slot IDs `0`, `1` occupy exactly the frame rectangles and inventory anchors in the preceding contract. Sol should bind localized text and standard buttons, map Start/Stop to actions 0/1 with the existing session witness, suppress numeric readings and disable both buttons when unavailable, and enforce the contract's enable rules from the published snapshot. Match the native synced slot indices and units. Do not infer server state from button animation.

Sol must register the two panel blocks/items and menus, their client renderers and screens, the server-published remote status, and the named OBJ parts. Render the complete housing once from the owner block entity with an expanded rotated three-cell render bound; do not render it on fragments. Apply the host-facing XN transform to all parts, collision boxes, targets and both ports. Draw the indicator parts using `Led.draw`: unavailable for `!formed || !available`, otherwise only run for RUNNING, cool for COOLDOWN, fault for DAMAGED/FAILED, and no lit status for OFF. Console link is lit exactly when available. The button helper consumes local input only; the server remains authoritative. Bind the authored inventory items and particle models; render panel rest poses if choosing model-based hand views. Maintain the no-item fragment. Remove any generated-resource fallbacks when wiring registration.

The checked atlas is built from EA palette materials `paint` (`OilKit.PAINT_200V`), darksteel, steel, castiron, led_green, led_amber and red. Native rendering, translation fit, in-game collision/port reach, held/dropped views and remote visibility remain to be verified after integration. The software preview depicts all named parts simultaneously and cannot establish the appearance of individual lit states or interaction behavior. The small status shapes need an ordinary-play-distance readability review.

**Validation.** `generateCadModels` passed for 78 checked models. `:test --tests mods.eln.gui.LayoutTest --tests mods.eln.cad.DeviceModelPreviewTest` passed with `-PcadPreviews=<absolute repo>/build/nuclear-stage05 -PcadPreviewModels=nuclearreactor,nuclearcontrolpanel,nuclearannunciator`. Inspected five-angle atlas-mapped previews `build/nuclear-stage05/model-nuclearreactor.png`, `model-nuclearcontrolpanel.png`, and `model-nuclearannunciator.png`: shell ribs, both collars and front parts are visible, with no obvious missing texture or broken geometry. The housing lens shapes are very small at the preview's whole-machine scale; actual play-distance readability is unresolved. LayoutTest verifies rectangle bounds and overlaps, not text rendering or translated widths. An initial preview attempt using a relative output directory failed to write the image; the successful run used an existing absolute directory. No native Minecraft captures are claimed before Sol's integration.

## Stage 07 equipment graphical handoff

Terra owns the three equipment surfaces below. Use the existing reactor, linked console, annunciator, and spent assembly art as the visual family. Their Stage 05I resource files and hit targets already passed integration.

| Planned ID | Deliverables |
|---|---|
| `eln:nuclear_dosimeter` | 16 × 16 RGBA inventory and held icon at `textures/item/nuclear_dosimeter.png`, the standard generated item model at `models/item/nuclear_dosimeter.json`, and `items/nuclear_dosimeter.json`. Make the instrument distinct from the annunciator at inventory scale. Normal hand use reports ambient fictional points or unavailable in the standard action bar. |
| `eln:nuclear_protective_vest` | 16 × 16 RGBA item icon at `textures/item/nuclear_protective_vest.png`, generated item model and item definition with the matching ID. Supply `equipment/nuclear_protective_vest.json` and the 64 × 32 humanoid chest-layer texture at `textures/entity/equipment/humanoid/nuclear_protective_vest.png`. The equipment asset uses key `eln:nuclear_protective_vest` and the native chest slot. Verify regular and slim player views and keeping offhand-held geometry clear. |
| `eln:nuclear_waste_locker` | CAD source `src/cadmodels/java/mods/eln/cad/models/NuclearWasteLocker.java` with generated key `nuclearwastelocker`, stationary named `main` part, atlas, particle reference, and collision and selection boxes. Supply matching blockstate, block model, item definition and 16 × 16 item icon. Use a closed locker for held and dropped views. Keep the front latch legible without color. |

Paths in the table are relative to `src/main/resources/assets/eln/` unless stated otherwise. The locker occupies one floor-supported 16 × 16 × 16 px cell. Use the EA front-XN frame with X = 0 as the front, Y up and an OBJ origin at (8, 8, 8). The skid occupies (1,0,1)–(15,2,15) and the case occupies (1,2,1)–(15,15,15). The latch hit target occupies (0.5,6,6)–(2,10,10). Include the latch in the selection shape and keep the hull and fixed latch inside the cell in all four facings. The front presents the interaction. Automation is a logical inventory capability on all faces.

The locker uses the standard EA panel and slot styles in a 176 × 136 px frame. Put the one chamber slot at (80,23), the player inventory rows at y = 52, 70, 88 and the hotbar at y = 110. Start player inventory and hotbar columns at x = 8 with an 18 px step. Reserve the title row at y = 6. Use `assets/eln/gui/nuclear_waste_locker.json` for the eventual layout and give the chamber slot the stable ID `spent`. Verify used space at GUI scales 1 and 2. The panel needs the translated title, the slot, the player inventory and the native item tooltip.

After Terra delivers the assets, Sol binds the locker shape and front interaction to the native owner, installs the menu screen, wires the item renders and data provider, and runs exact-package placement, worn-vest, detector-use, storage and two-client acceptance. The Stage 07Q programming queue covers text and native behavior. Its manifests carry literal source and test paths.

### Next Terra assignment

Deliver the dosimeter icon, vest icon and chest equipment layer, and the locker model, shapes, particle binding, closed item icon and single-slot layout. The registry IDs, interaction target and layout anchors above are stable enough to start the art independent of the pilot. Use the checked assets from Stage 05I as palette and scale references.

- Use the standard `minecraft:item/generated` parent and matching `eln:item/nuclear_dosimeter`, `eln:item/nuclear_protective_vest` and `eln:item/nuclear_waste_locker` layer references. Put the three item definitions under `items/` and the three models under `models/item/`. The dosimeter and locker use their ordinary generated held views. Keep the instruments readable as 16 × 16 RGBA sprites.
- The vest equipment JSON has a `layers.humanoid` entry referencing `eln:nuclear_protective_vest`. Follow the installed vanilla humanoid chest UV islands with transparent unused pixels, keeping the 64 × 32 layer neutral with no dye channel. No leggings layer is needed. Supply normal and slim model previews, including the chest area and arms in first- and third-person when native integration can render them.
- Register `NuclearWasteLocker::models` in the existing CAD generator list. Supply the `nuclearwastelocker` OBJ and MTL, `tex.png`, and `nuclearwastelocker.hitbox` under the generator's `build/generated/cad/assets/eln/model/nuclearwastelocker/` output. Attach the separate local collision and selection boxes to the handoff. Collision covers the skid and case. Outline also includes the fixed latch. The fixed `main` part is the only world part. Sol renders it once from the locker block entity, rotating the front, outline and interaction coordinates together. The latch target is on the exposed front, including the projected edges in the existing rectangle. It needs no open or contents-dependent animation.
- Supply `blockstates/nuclear_waste_locker.json` and `models/block/nuclear_waste_locker.json` as the particle-only block reference in all four facings. Reference a flat swatch at `textures/block/nuclear_waste_locker.png`. The blockstate supplies particles and the block entity renderer supplies the visible body. The closed item icon uses the item texture rather than the blockstate particle reference.
- Use the existing layout widget schema. In `gui/nuclear_waste_locker.json`, set the title to `[8,6,160,9]`, the `spent` slot frame to `[79,22,18,18]` around its 16-pixel native item anchor, and the standard inventory frame to `[7,51,162,76]`. The native screen supplies the localized title, slot contents and tooltip.

Hand back the authored path list, CAD output and checked previews, collision and selection boxes, item and vest previews, and layout validation. Run the CAD generator and focused layout validation in the asset branch. Sol and Terra verify native placement in all four facings, the latch, particle, held/dropped, equipped and GUI views after the art and programming are composed. [Integration and acceptance](STAGE07_INTEGRATION.md)

## Stage 07V graphical delivery

The authored files below are prepared for the pending Stage 07 integration; no item, block, menu, renderer or equipment registration is added by this delivery. The paths are relative to `src/main/resources/assets/eln/` unless otherwise stated. Regenerate PNGs with `python tools/nuclear/create_stage07v_textures.py` (Pillow). PNGs use RGBA with binary alpha; the particle swatch is opaque. The item sprites are 16 × 16, as is the particle swatch. The vest is 64 × 32 and has only humanoid body and arm islands painted; unused pixels are transparent. It has no dye or leggings layer.

| Asset | Authored files |
|---|---|
| Dosimeter | `textures/item/nuclear_dosimeter.png`, `models/item/nuclear_dosimeter.json`, `items/nuclear_dosimeter.json` |
| Vest | `textures/item/nuclear_protective_vest.png`, `textures/entity/equipment/humanoid/nuclear_protective_vest.png`, `equipment/nuclear_protective_vest.json`, `models/item/nuclear_protective_vest.json`, `items/nuclear_protective_vest.json` |
| Locker | `src/cadmodels/java/mods/eln/cad/models/NuclearWasteLocker.java`, CAD catalogue and `model/index.txt`; `textures/block/nuclear_waste_locker.png`, `textures/item/nuclear_waste_locker.png`, `blockstates/nuclear_waste_locker.json`, `models/block/nuclear_waste_locker.json`, `models/item/nuclear_waste_locker.json`, `items/nuclear_waste_locker.json`, `gui/nuclear_waste_locker.json` |

The CAD task generates `build/generated/cad/assets/eln/model/nuclearwastelocker/{nuclearwastelocker.obj,nuclearwastelocker.mtl,nuclearwastelocker.hitbox,tex.png}`. The single `main` part is static. In block-corner pixels its actual geometry bounds are (0.5,0,1)–(15,15,15); exported coordinates are centred at (8,8,8) and divided by 16. Front is XN. The skid is (1,0,1)–(15,2,15), the case is (1,2,1)–(15,15,15), and the latch lies within the specified (0.5,6,6)–(2,10,10) target. The generated hitbox contains the two collision boxes for skid and case. For the **outline**, union those boxes with the latch target; the generated collision hitbox alone does not contain the latch. Rotate collision, outline, render and the front-latch hit target together in the EA XN frame. There are no ports, emissive states, movable parts or contents-dependent animation. The particle-only block model is used for every facing; it does not draw the body.

The 176 × 136 layout reserves title (8,6,160,9), `spent` frame (79,22,18,18), and inventory frame (7,51,162,76). The chamber item origin is (80,23); player rows are (8,52), (8,70), (8,88), hotbar (8,110), with 18-pixel column steps. The frames and title do not overlap. The native screen must render the localized title and native item tooltips. `ElnLayouts` normally looks up numeric slot IDs, so Sol must explicitly map the menu's slot 0 to `spent` (and preserve the native server slot order), rather than assuming the generic numeric lookup will do so.

Sol should bind the generated item definitions to the registered IDs and prevent datagen from overwriting the authored resources; bind the vest's equipment asset key `eln:nuclear_protective_vest` to native chest equipment; load and render the locker `main` part once from the block entity with the XN facing transform, set particles from the supplied block model, and install the separately described collision, outline and interaction boxes. Bind `spent` to server slot 0 and use the native menu and inventory synchronization. Keep generated item views for held and dropped items. These instructions do not change the Stage 07Q programming interfaces.

**Checks and evidence.** `generateCadModels --max-workers=2` passed the CAD checker (79 models). `:test --tests '*LayoutTest' --tests '*DeviceModelPreviewTest' -PcadPreviews=<absolute build/nuclear-stage07v path> -PcadPreviewModels=nuclearwastelocker --max-workers=2` passed after correcting an initial relative preview path that the test could not create. The authored PNGs regenerated byte-for-byte, decode at their stated dimensions, and have transparent unused equipment pixels. The generated OBJ's single part and bounds and the GUI anchors were checked. Five software CAD views are in `build/nuclear-stage07v/model-nuclearwastelocker.png`. `tools/nuclear/preview_stage07v.py` produces `items.png`, `vest-uv-study.png` and `locker-gui.png` there; these are pixel/UV and layout studies, not native renders. The GUI study uses representative text, not Minecraft font rendering. Previews and generated CAD outputs under `build/` are reproducible local artifacts, not committed resources.

The original Terra handoff left native rendering and visual acceptance for integration. The UV studies approximate regular and slim views. The later native acceptance uses both player models, first and third person, offhand, four placed rotations, collision and front latch targeting, particles, held and dropped items, and GUI scales 1 and 2. [Stage 07 integration](STAGE07_INTEGRATION.md)

The composed Stage 07 archive was exercised with both player models and both GUI scales. The gameplay and F2 evidence are recorded with the exact package. [Native Stage 07 acceptance](PROGRESS.md#stage-07-exact-package-and-native-acceptance)

## Gameplay Refinement V4 housing and controls

The reactor, control console and annunciator use the generated CAD models from
`src/cadmodels/java/mods/eln/cad/models`. The housing has a two-skid base, steel corner posts,
painted access panels, a rear cooler, louvres, a front meter window and two separate cabinet hatches.
The generator draws the four port names on the housing and routes their orientation with the same
front-XN frame as the normally placed structure.

| Connection | Local cell | Face | CAD center in pixels |
| --- | --- | --- | --- |
| WATER IN | (1, 0, −1) | −Z | (24, 8, −16) |
| STEAM OUT | (1, 2, 0) | +Y | (24, 48, 8) |
| FUEL RODS IN | (0, 1, −1) | −X | (0, 24, −8) |
| WASTE FUEL OUT | (0, 1, 1) | −X | (0, 24, 24) |

The water collar has a blue ring and the steam collar a copper ring. The front hatches use blue for
assembly input and orange for spent output. The per-cell collision and selection bounds still
occupy the established 27 cells. The two centered pipe endpoints and the console button travel
retain their original gameplay coordinates.

The world renderer uses nine independently addressed lamps on the housing and annunciator.
The control console keeps its separate Start and Stop geometry and lights its link indicator
when its target is available. The runtime sends display and link state names alongside the
original telemetry. Tracking updates omit the installer, target coordinates and UUID.
The open console shows target coordinates to an authorized operator.

The three V4 inventory textures use 32 × 32 RGBA sprites generated by
`tools/nuclear/create_textures.py`. The local controller and linked console share the same
high-contrast panel treatment, with a separate address row in the linked screen.
