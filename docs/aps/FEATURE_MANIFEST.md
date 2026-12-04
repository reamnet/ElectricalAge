# Advanced Power Systems V1 feature manifest

APS-01 covers protection, field diagnostics and common telemetry and control. The setup checkpoint established the branch, donor reference and project records.

For each assigned feature, record its exact donor implementation, destination equivalent, reuse decision, intended gameplay scope, dependencies, registry and save impact, and verification status. Link to the corresponding [reuse entry](CODE_REUSE.md), [balance evidence](BALANCE.md) and [test results](TEST_PLAN.md).

| Phase | Feature | Destination equivalent | Donor implementation | Scope and status |
| --- | --- | --- | --- | --- |
| Setup | Project records and pinned references | Qualified Nuclear Advanced Controls V4 baseline | Release `2.0.0-testing.16` at `aac66a367484d6a838f48b823bd08ae30142146d` | Verified and recorded in [Continuation](CONTINUATION.md) |

## APS-01 source and registry comparison

Donor numbers are legacy descriptor lookups from `ItemRegistration.kt` (meter group 14), `SixNodeRegistration.kt` (groups 80, 82, 84, 85 and 86), and `TransparentNodeRegistration.kt` (grid group 123). The donor generates item names during registration. Destination entries below come from `src/main/resources/eln-ids.json`. The corresponding donor lookup slots for the assigned items and devices are free in the APS starting tree. Preserve existing destination IDs wherever a feature already has a counterpart.

| Requested feature | Donor lookup and implementation | Destination comparison and APS-01 scope |
| --- | --- | --- |
| Overcurrent Protection Relay | Six-node `5120`. `sixnode/protection/OvercurrentRelay.kt` uses four trip curves, instantaneous trip, remote trip, a status output and optional reclose shots. `Switchgear.kt` provides a one-cable inventory, GUI and contact behavior. | The existing electrical relay switches a contact by signal. The destination recloser provides a pole protection state machine. Neither covers a configurable inverse-time relay on a voxel cable face. Reuse the donor trip logic and native mounting, menu and contact APIs. |
| Automatic Transfer Switch | Six-node `5122`. `sixnode/protection/BatterySwitches.kt` supplies automatic, forced primary, forced backup and off modes, configurable voltage tolerance and delays. | `7942 automatic_transfer_switch`, `7950 wall_mounted_automatic_transfer_switch` use `transparentnode/standby/TransferControl.kt` and `AtsUnit.kt`. Preserve generator requests, backup input stability, brownout behavior and the break-before-make gap. Add useful donor settings and modes on those units. |
| Lockout Padlock | Shared-item `900`. `item/Lockout.kt` stores each worker's UUID, opens the device and blocks closure while any lock is installed. | Destination reclosers have protective lockout. Add operator lockout independently of stored protection faults. Apply it at control entry points so local, automated and remote closure obey the same state. |
| Recloser Pole | Transparent `7883`. `gridnode/sectionalizer/Sectionalizer.kt` uses the donor inverse-time relay and three attempts on a 12.8 kV single path. | `7977 three_phase_recloser_pole`, and modular reclosers `14108` through `14110`, already include native protection. Extend the existing pole and its controls. The donor 12.8 kV variant is outside the APS voltage scope. |
| Fuse Cutout Pole | Transparent `7884`. `gridnode/sectionalizer/Sectionalizer.kt` applies fuse heat and a replace-on-failure state to a 12.8 kV single path. | `7975 single_phase_fused_cutout_pole` and `7976 three_phase_fused_cutout_pole` already use `utility/DistributionPoleUnit.kt` and `CutoutFuse.kt`. Retain their cutout and cartridge behavior, then add the service interaction. |
| Fault Indicator Pole | Transparent `7885`. `gridnode/sectionalizer/Sectionalizer.kt` latches peak fault current, flashes, and clears manually or after a stable line interval. | No dedicated fault indication item in the destination manifest. Use the native overhead pole topology and adapt the donor detection and reset behavior without a 12.8 kV rating. |
| Hook Stick | Shared-item `902`. `gridnode/sectionalizer/Sectionalizer.kt` uses `SimpleToolDescriptor` and its pole interaction to open and re-fuse. | Native poles accept a cartridge and have empty-hand extraction. Add a hook stick entering the same cartridge and contact operations. |
| Replacement Cutout Fuse | Shared-item `903`. `SimpleToolDescriptor` identifies one generic spare for the donor cutout. | `7876 pole_fuse_link`; rated cartridges `7884`–`7894`, including equivalent `7890 20_a_pole_fuse`; `7895 blown_pole_fuse`. Use the existing paid, rated cartridges. |
| Two-channel Oscilloscope | Six-node `5248`. `sixnode/oscilloscope/Oscilloscope.kt` contains the `ScopeTrace` ring buffer, two input taps, sample controls, persistence for settings and plotted trace. | Data Loggers `5952`–`5955` serve a different recording role. Reuse the donor scope and adapt sampling and publication to native electrical processes and client rendering. |
| Thermal Camera | Shared-item `899`. `item/ThermalCamera.kt` gathers the hottest visible loads and `client/ThermalCameraOverlay.kt` renders heat spots. | Thermal Probe `6464`, thermometers, probe output and thermal loads already exist. Reuse their server readings with the donor bounded camera scan and native networking. |
| Panel Voltmeter | Six-node `5504`. `sixnode/panelmeter/PanelMeter.kt` reads voltage and drives an analog needle against configurable full scale. | Voltage Probe `6401` measures voltage for signal output. Use existing meters and native loads in the donor visual panel meter. |
| Panel Ammeter | Six-node `5505`. The same `PanelMeter.kt` uses a low-resistance series shunt to drive the analog needle. | Current measurement and probes exist. Use the shared panel descriptor and series path from the donor. |
| Label Gun | Shared-item `908`. `item/LabelGun.kt`, `item/WorldTools.kt` and `client/LabelGunScreen.kt` implement text input, paper cost and labels across parts. | Destination names exist for specific device types, including nuclear devices. Add bounded labels on the native node and voxel target path while preserving existing device naming and identity. |
| Grid Map foundations | Shared-item `906`. `item/GridMap.kt` builds a local node/edge projection and `client/GridMapScreen.kt` presents it. | Existing `GridLink` records own each paid span. Sample those records for a bounded read-only map. |
| Missing Wire Cutter functionality | Shared-item `907`. `item/WorldTools.kt` selects two poles, or all links on a sneaked click, and refunds the cut cable. | **Headless verified.** `7873 wire_snips` retains inventory cutting and now releases native paid spans through `GridLink.onBreakElement()`. |
| Industrial warning signs | Six-node `5440`–`5443`. `sixnode/sign/WarningSign.kt`, `model/warningsign/`, four pictograms and matching dye recipes. | **Headless verified.** Four passive signs use their free donor lookup slots. The existing Tutorial Sign serves a different purpose. |
| Shared telemetry and authorized controls | `sixnode/scada/Scada.kt` adapts device readouts and `ComputerControllable` actions for monitor `5376` and transmitter `5377`. | Grid Control Console `8065 grid_control_console` and `transparentnode/industrial/ScadaLink.kt` resolve loaded targets and gate commands through the native console. APS extends that path with typed device snapshots and local contact interlocks. |

The lookup audit against `16ed4ce66` preserved all 989 existing destination entries. The 14 additions are the four passive signs, relay, lockout padlock, Hook Stick, indicator pole, oscilloscope, two panel meters, camera, Label Gun and Grid Map. The ATS variants, recloser and cutout poles, rated fuse cartridges, Wire Snips and Grid Control Console retain their existing lookups.

APS-01 is complete. The [test plan](TEST_PLAN.md) records the focused unit and native GameTests and the live NeoForge client checks. The [player guide](PLAYER_GUIDE.md) covers operation and installation.

The [development rules](DEVELOPMENT_RULES.md) define system preservation, voltage scope and optional integration requirements for future entries.

## APS-02 SCADA, automation and interoperability

| Priority | Feature | Destination and donor scope |
| --- | --- | --- |
| 1 | SCADA Monitor, Linker and Transmitter | Donor six-node lookups `5376` and `5377` and shared-item lookup `905`. Extend the native Grid Control Console's loaded lookup and switching, APS device telemetry and equipment labels. Keep the donor 16-device limit and channel discovery. Use the existing reactor identity, instrument readings and operator checks for private read-only telemetry. |
| 2 | Demand-responsive FE export | Adapt donor `FeExportControl` to the existing native Machine API exporter and transactional NeoForge energy handler. Retain registry IDs, saved factor and buffer, and conversion units. |
| 3 | Optional CC: Tweaked | Version 1.122.0 for Minecraft 26.3 loaded with NeoForge `26.3.0.75-beta`. The donor dynamic peripheral uses native slots and SCADA measurements. An operator can grant one computer switching through the existing powered Console. [Upstream release](https://github.com/cc-tweaked/CC-Tweaked/releases/tag/v26.3-1.122.0) |
| 4 | Field and automation improvements | Survey paid voxel and overhead circuits, highlight native ports, report measured voltage drop, and preview valid and obstructed multiblock footprints. Existing panels schedule branch contacts, manual SCADA links support authorized bulk settings, and monitors notify subscribed players of alarms. The optional Ledger page and two advancements introduce field use. Fictional relay and breaker contact effects are configurable and default off. |

APS-02 preserved all 1,003 APS-01 registry entries and added the three SCADA lookups above. Focused automation passed with both optional dependencies absent and with CC: Tweaked enabled. Native client checks covered the monitor, transmitter, exporter, circuit diagnostics, panel schedule, Ledger and CraftOS. [Test results](TEST_PLAN.md)

## APS-03 advanced energy storage

| Equipment | Destination lookups | Gameplay |
| --- | --- | --- |
| Lead-acid, Nickel-cadmium, Lithium-ion and LiFePO4 batteries | Transparent nodes `1032–1035` | Four 48 V batteries. The donor voltage, resistance, heat and wear behavior is shared through a chemistry descriptor. |
| The same four industrial containers | Transparent nodes `1052–1055` in donor order, starting with LiFePO4 | 400 V integrated management, liquid cooling and native eight-block placement. Existing AWG and rigid busbars carry power through the terminals. |
| Four matching cell packs | Shared items `1152–1155` in donor order, starting with LiFePO4 | Nine batteries per pack and three matching packs per container. Packs are crafting components. |
| Battery Management System | Six-node `5121` | Series contact with the donor low/full hysteresis, bounded overcurrent recovery, nominal voltage and current settings, and status lamps. |
| Battery Shunt Monitor | Six-node `5506` | Series shunt follows the connected battery-side conductors and reports actual measurements. A signal output carries state of charge. |

The 14 standard registrations preserve all 1,006 earlier entries. The donor's capacity, current, voltage and life specializations are retained as shared profiles so normal crafting and JEI expose only the standard equipment. Existing battery lookups and world saves still use their original electrical behavior. [Code reuse](CODE_REUSE.md) · [Balance](BALANCE.md)

## APS-04 generation and conversion

| Feature | Donor and native scope | Status |
| --- | --- | --- |
| Permanent-Magnet Wind Turbine | Donor transparent lookup `3140`. Uses the native wind mast, rotation, obstruction and AWG terminal with donor permanent-magnet, pitch and wake behavior. The original wind turbine retains its lookup. | Implemented. Focused native and rotor tests passed. Client inspection pending. |
| Solar and MPPT | Donor monocrystalline sub-ID 8 and `MpptLogic`. Official `PvCurve`, fixed and rotating panels, and two MPPT tiers already cover tracked nonlinear PV and protect the charge ceiling. | Preserved native equipment and tracker, enabled read-only APS telemetry, and verified APS-03 48 V LiFePO4 charging. |
| Automated diesel | Donor transparent `4608`–`4610` conflict with native wire machines. Native diesel lookups are `4616` small, `4617` large and `4618` medium. Reuses native standby tank, signal and ATS link. | Three profiles at 400 V. Donor start, regulator and charge standby, with native fuel accounting, SCADA and lockout. Existing gasoline standby items retain their IDs. |
| Grid-tie and off-grid | Donor six-node group 81. Native equivalents use transparent group 73 offsets 7–9 and share the cabinet solver. The central inverter uses offset 2. | 230 V and 400 V grid-tie, 230 V off-grid, 3.2 kV central. Existing solar cabinets and MPPT controllers retain their IDs. |
| Managed hybrid | Donor transparent group 73 offsets 0, 1, 3 and 4. Native uses the same slots. Transmission to the load uses the existing isolated charger/inverter and transfer contact. | Floor and wall units have 230 V/48 V or 400 V/400 V line/battery ports. Mains and battery transfers preserve native BMS protection. |
| String combiner and recombiner | Donor transparent group 73 offsets 5 and 6. Native uses the same slots. | Three independently protected strings or four independently protected feeder inputs. The wide unit exposes two of its native terminals on its right reservation. |

The APS-04 registry comparison preserves the 1,020 APS-03 identities. The 14 new transparent identities comprise one turbine, three diesel sets, eight inverters and two combiners. The existing official panels and MPPT are the supported solar charging path. The single differential PV input on the central inverter takes combined strings through the native combiner equipment. Hybrid Export PV uses solar energy and reserves the attached battery for local service.

The focused server tests covered the new electrical roles with optional integrations present and absent. The dedicated client inspected placement, models, inventory art, menus and the integrated 230 V installation. See [Test plan](TEST_PLAN.md).

## APS-05 industrial distribution

| Donor feature | Disposition | Native implementation |
| --- | --- | --- |
| Breaker Box | Adapted | Industrial Breaker Box, three adjustable ways and a separately protected incomer. The American 12-circuit split-phase equipment is retained. |
| Sub-Main Board | Adapted | Wall-mounted board with a separately timed incomer and three adjustable ways. |
| Sub-Main Cabinet | Adapted | Two-block floor cabinet with three higher-current ways and floor cable entries. |
| Main Distribution Board | Adapted | Two-block floor cabinet with four ways and deliberately slower protection upstream. |
| Enclosed busways | Adapted | Enclosed Copper Busway is a modular busbar profile. Straight runs, corners, junctions, colors and equipment sockets share the native rigid topology. |
| Multicircuit power conduit | Consolidated | The original eight-conductor 18/20 AWG spools carry separate colored cores on the native voxel routing and paid stock path. |
| Multicircuit feeder conduit | Consolidated | Existing 4/3, 6/3 and 8/3 stock use the official voxel router for new insulated feeder routes. Native color matching and compatible taps replace indexed donor side masks. Previously placed six-node cable keeps its registry identity and loads normally. |
| Crossover | Already available | The voxel engine handles nonjoining crossings. |
| Duplicate supply cables, bundles and spools | Intentionally deferred | Existing AWG stock covers their function in the shared voxel topology. |
| Transformer adjustment and monitoring | Adapted | The existing modular transformer retains its native windings, oil heating, voltage classes and protection. Optional timed automatic tap changes, worker lockouts, shared commands, telemetry and a load-dependent sound use the same device. |
| Compact unit substations and unqualified high-voltage variants | Intentionally deferred | Their cabinets combine functions already available on the modular yard. The solver scope and retired equipment set remain the same. |
| Player-wired utility and live optional effects | Implemented and demonstrated | The native 400 V yard includes solar, a managed storage bank, a hybrid, diesel backup, ATS, protected overhead and SCADA. The permanent-magnet turbine and the retained nuclear turbine each supplied the same remote load through a native one-way converter and modular transformer. Packaged clients captured a battery vent, configured contact damage and cabinet playback at the digital sink. Independent audible alarm verification and standalone qualification remain open. See [Test plan](TEST_PLAN.md). |

### Cross-phase disposition

The earlier phase tables retain the detailed source and destination comparisons.

| Phase | Implemented or adapted | Already available or consolidated | Intentionally deferred or blocked |
| --- | --- | --- | --- |
| APS-01 | Relay, ATS improvements, lockout, recloser, cutout and replacement fuse, fault indicator, hook stick, oscilloscope, thermal camera, panel meters, label gun, Grid Map, wire cutter and warning signs, telemetry and controls | Existing cables, grids, protection and transfer architecture | Separate experimental high-voltage classes |
| APS-02 | SCADA monitor, linker, transmitter, authorized switching, routing diagnostics, scheduling, bulk settings and fictional hazards | Grid Control Console, native FE exporter and optional ComputerCraft and Ledger adapters | APS-05 recorded live contact damage and industrial breaker audio. The monitor's alert subscription reports faults through the existing text notification and alarm indicator. |
| APS-03 | Four standard chemistries, four containers, four packs, BMS and shunt | Native electrical and thermal solver, optional integration, fans, busbars and instrument network | Additional donor variants remain descriptor specializations. APS-05 verified the optional vent cloud in a controlled native world. |
| APS-04 | PMG wind turbine, three diesels, eight inverter profiles and two protected combiners | Existing solar panels and MPPT, native standby/ATS paths and storage telemetry | Separate monocrystalline panel and high-voltage classes. The central inverter uses combined strings at the single differential PV input. |
| APS-05 | Four industrial boards, enclosed busway, modular transformer regulator and player-wired utility demonstration | Native multicore power and feeder routes, modular switchgear, diagnostics and protected overhead architecture | Standalone production qualification and independent audible alarm verification on a working audio host. |
