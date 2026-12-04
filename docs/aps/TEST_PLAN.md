# Advanced Power Systems V1 test plan

## Checkpoint verification

APS-03 passed seven unit tests using `:test --tests '*BatteryBankTest'`. These include three donor chemistry and BMS regressions and tests for exact capacity, conservation, specialization, aging, venting and persisted retry time. The first run is in `/tmp/eln-aps03-model.log`.

The integrated suite passed all 18 native cases with `runGameTestServer -PelnComputerCraftRuntime '-PelnGameTests=aps03_*,battery_*,modular_busbar_junction_and_feed,awg_native_kit_session'`. The live solver charged two empty packs, delivered a shared load from both with accounted losses, supplied a native AWG and busbar branch, and ran the existing ATS and UPS from a 400 V container. Protection and instrumentation checked short-circuit recovery, full-charge cutoff, temperature faults, dry and wet cooling, authorization and lockout, disconnected readings, Grid Map labels, and CC: Tweaked capability values. Existing battery cases covered legacy float, absorption and fault behavior. See `/tmp/eln-aps03-integrated-final-cc.log`.

Datagen produced the equipment inventory and all 14 recipes. The separate GameTest runtime without either CC: Tweaked or GuideME passed all seven required cases. Its loaded mod list and test outputs are in `/tmp/eln-aps03-final-optional-absent.log`.

The native loopback server and client mounted all four battery and container variants in survival and displayed the BMS and shunt menus. The real SCADA Monitor linked and isolated a standard LiFePO4 battery. A local CraftOS computer read its stored energy and temperature and received `false` for an ungranted direct switch. The dedicated server restarted with the container and the SCADA-isolated battery still isolated. RCON and the reopened client reported 6.99 MJ and 94% service life for the container. Captures `four-battery-chemistries.png`, `industrial-containers.png`, `battery-management-menu.png`, `battery-shunt-menu.png`, `battery-scada-isolated.png`, `battery-live-computercraft.png` and `container-isolated-after-restart.png` are in `/tmp/eln-aps03-smoke/`. The restarted readings are in `/tmp/eln-aps03-restarted-inspect.log`. Audio and live contact damage remain unverified.

The development JAR contains all 1,006 prior registry mappings, the 14 APS-03 mappings, matching models and recipes, and the donor notice. CC: Tweaked and GuideME remain separate runtime mods.

APS-02 SCADA passed data generation and 17 focused native GameTests, including the linker's click path, manual and radio references, monitor packets, stale menu commands, lockout, trip alarms, radio loss, persistence and private reactor readings. The developer logs are `/tmp/eln-aps02-scada-check2.log` for datagen and `/tmp/eln-aps02-scada-check5.log` for the final focused run.

The native 26.3 server and client loaded without CC: Tweaked. The client mounted the SCADA Monitor and Transmitter, collected a relay with the Linker, and showed the manual and radio rows together. Both rows changed to Closed after switching on the monitor. Captures `scada-monitor.png`, `scada-switching.png`, `scada-transmitter.png` and `scada-wall.png` are under `/tmp/eln-aps02-smoke/`.

The six focused exporter GameTests passed with `runGameTestServer '-PelnGameTests=wp11_energy_converter,wp11_exporter*,wp11_legacy_exporter*,aps02_exporter*'`. They cover front/back exposure, rejected FE input, transaction rollback, sustained receiver demand, finite capacity, idle draw and both saved exporter formats. At the default ratio the sustained case exported 6,206 FE and kept about 0.4 J from 4,654.9 converted J. The 83 FE receiver reached its exact capacity and idle draw fell to about 2.304 µW. The log is `/tmp/eln-aps02-fe-check1.log`.

Four tests passed with `runGameTestServer -PelnComputerCraftRuntime '-PelnGameTests=aps02_cc_tweaked*,aps02_scada*'` and four without CC: Tweaked using `runGameTestServer '-PelnGameTests=aps02_scada*,aps02_exporter*'`. The loaded CC: Tweaked case exercises NeoForge's actual peripheral capability registration with mod 1.122.0 and checks measurements, grant, denial, lockout, persistence and revocation. Logs are `/tmp/eln-aps02-cc-check2.log` and `/tmp/eln-aps02-cc-absent.log`. [Published NeoForge artifact](https://modrinth.com/mod/cc-tweaked/version/dNPuF2s9)

The field checkpoint passed 19 focused cases. The native AWG case traced a paid bend and branch via actual solver endpoints and round-tripped the stable cable part ID. The integrated follow-up with CC: Tweaked passed 48 cases, including physical breaker scheduling, retained protective trip during bulk copy, alarm subscriptions and the accepted and blocked multiblock footprints. See `/tmp/eln-aps02-field-check1.log` and `/tmp/eln-aps02-integrated-with-cc.log`.

Ten cases passed without GuideME or CC: Tweaked. The native client with both installed read the FE menu, traced seven loaded cable blocks, highlighted a machine terminal, showed a blocked generator footprint, opened the Ledger's SCADA page and applied a panel schedule. CraftOS read typed values from the adjacent relay and a direct `setClosed` returned false while the relay stayed closed. The alert button changed to On. See `/tmp/eln-aps02-integrated-optional-absent.log` and `/tmp/eln-aps02-smoke/`.

The layout follow-up passed all five cases with `runGameTestServer '-PelnGameTests=aps02_panel*,forkpatch_panel_publication*,aps02_multiblock*,awg_native_kit_session'`. The final client reopened the saved panel after a dedicated server restart. The title and both bank labels rendered inside their frame and Circuit 1 still showed Close at 00:00. See `/tmp/eln-aps02-layout-final-retry.log` and `/tmp/eln-aps02-smoke/panel-schedule-final.png`. The contact hazard classifier passed headless. Live contact damage and audio remain unverified.

Setup verifies branch and source pins, the donor release tag and detached checkout, and the SHA-256 of the existing Nuclear Advanced Controls V4 production archive. The results and local environment findings are in [Continuation](CONTINUATION.md).

APS-01 checkpoint 1 passed `runClientData` and all 11 focused native GameTests using `runGameTestServer '-PelnGameTests=aps_*,forkpatch_wire_snips*'`. The new cases cover paid span selection and removal, sneak cutting, retained poles, single refunds, sign mounting and save round trips.

Checkpoint 2 passed `runClientData`, `:test --tests '*ForkPatchStandbyTest'`, and 62 cases through `runGameTestServer '-PelnGameTests=aps_*,forkpatch_standby*,forkpatch_distribution*'`. New cases exercise normal relay load, instantaneous protection, deliberate trip reset, rated fuse replacement, multiple lock owners and fault indication.

Checkpoint 3 passed `runClientData` and 87 cases through `runGameTestServer '-PelnGameTests=aps_*,forkpatch_scada*,forkpatch_wire_snips*,forkpatch_standby*,forkpatch_distribution*,grid_distribution_*'`. The instrument case recorded 42 V and −15 V on independent scope channels, a 230 V meter reading and 5.99925 A through the series shunt. Additional cases cover held-item label input and exact paper cost, native map edges, thermal load and palette readings, typed telemetry, unloaded and out-of-range lookup, and refusal of commands without an active console menu or after a protective trip.

The final focused JUnit run passed 31 tests across relay curves and retries, native ATS and console control. The native smoke used a loopback RCON server and matching NeoForge dev client. F2 captures recorded the relay closing, opening under a worker lock, the grid map identifying the placed indicator pole, and the camera marking a mounted thermal conductor. The Label Gun's programmed value was read back over RCON and its applied value was present in the saved Electrical Age world data. The smoke found an Oscilloscope title overlap, an oversized inherited Fault Indicator Pole menu and a rotated warning sign. The layout follow-up corrects these and makes the ATS fields fit at 1280×760.

The follow-up passed all 94 cases using `runGameTestServer '-PelnGameTests=aps_*,forkpatch_standby*,forkpatch_distribution*,forkpatch_wire_snips*,forkpatch_switchgear*,forkpatch_scada*'`. On reopening the saved world, the scope and fault indicator menus fit the screen, a fresh warning sign mounted upright, and changing the ATS mode from Auto to Mains left both contacts open while checking the unpowered inputs. F2 captures are in `/tmp/eln-aps01-smoke/` and the final GameTest log is `/tmp/eln-aps01-layout-final.log`. The local client joined through Direct Connection and RCON handled setup and a graceful world save. Audio was unavailable on this host.

For each implementation checkpoint, select checks for the changed behavior and nearby regressions. Reuse relevant donor tests and add a destination GameTest for each device change. Record the exact commands, test IDs, results and evidence in the checkpoint entry. Follow the [repository test conventions](../testing.md).

| Area | Checks to select where applicable |
| --- | --- |
| Simulation and gameplay | Rated and partial loads, energy accounting, battery limits, conversion losses, fault and recovery transitions, and a native device in the same circuit. |
| Voxel cabling and saves | Supported terminals, paid placement and recovery, existing AWG and legacy connections, chunk unload and reload, and cold restart with registry and ownership intact. |
| Player interaction and assets | Survival placement and recipes, menu actions and telemetry, textures, model orientations, port alignment, and native client or dedicated multiplayer behavior where the feature uses them. |
| Optional integrations | Startup and base gameplay with the dependency absent. Run integration-specific checks with a verified compatible version present. Record incompatible or unavailable dependencies. |

Use the existing Java environment at `~/.config/eln/java-env.sh` and its Gradle cache on this host. Run expensive jobs sequentially, normally with `--no-parallel --max-workers=2`. Use `:test --tests` for root filters and `runGameTestServer -PelnGameTests=...` for focused GameTests. Run `runClientData` for generated resources affected by a change. Keep compilation and active test or client JVMs from sharing mutable build output. Check `mctest doctor` before using its server or desktop controls and distinguish live gameplay evidence from stand-in results.

## Integrated release

Reuse the Stage 08 fixtures, archive checks and verifier infrastructure in [`tools/verify-sync-release.sh`](../../tools/verify-sync-release.sh). The existing profiles target their own branches. Fit the APS release gate to the APS branch when the integrated release is assigned.

The integrated gate covers build, unit suites, focused and full dedicated and packaged GameTests, recipe and archive audits, registry and compatibility checks, datagen idempotence, native acceptance and a reproducible build. Compare results with the qualified production archive. The prior full dedicated and packaged runs each passed 2,550 of 2,553 with the three documented historical golden/JEI exceptions. Preserve existing assertions and fail on new regressions. The [continuation record](CONTINUATION.md) identifies the baseline archive and qualification evidence.

## APS-04 wind

- `runClientData` produced the native recipe, inventory models, language and blockstate.
- `:test --tests '*ApsWindTest'` passed the donor rotor coefficient and pitch assertions. `runGameTestServer '-PelnGameTests=aps04_wind*,forkpatch_utility_wind*'` passed both required cases. The PMG delivered about 240 W to the loaded fixture through one paid AWG metre. The open-load case feathered at 90° and consumed less than one microwatt. SCADA read the loaded native device and the remote contact isolated its output. The native reconnection and persistence checks passed. Evidence is in `/tmp/eln-aps04-wind-test.log`.
- Native client rendering, real-weather output and integrated backup transitions are pending.

## APS-04 official solar compatibility

`runGameTestServer '-PelnGameTests=aps04_mppt*,mppt*,solar_panel*'` passed eight required native cases. The new managed 48 V LiFePO4 case measured 250.3 W PV input, 242.8 W controller output and 241.8 W entering the battery. It verified increased stored energy, the native 5 A charge limit, efficiency, SCADA discovery and persistence. The existing cases covered both trackers, high battery voltage, current limiting and the input watchdog. Evidence is in `/tmp/eln-aps04-solar-test.log`.

## APS-04 diesel

The 400 V ATS case starts the small diesel on utility loss and transfers approximately 3.994 kW to the load, without overlapping contacts. After mains return the engine shuts down. The tank debits 30.23 kJ of available electrical work for 24.18 kJ generated plus crank and idle consumption. The managed LiFePO4 case accepts 7.998 kW from the 8 kW set, then completes the full-charge standby interval. The native case checks rejection of gasoline and the three efficiency steps. Evidence is in `/tmp/eln-aps04-integrated-test2.log` and `/tmp/eln-aps04-coupled-test2.log`.

The registry comparison against APS-03 source `631c4e333322` found all 1,020 existing identities unchanged and 14 new transparent identities.

## APS-04 conversion and integrated microgrid

`runGameTestServer '-PelnGameTests=aps04*,aps03_battery_protection*,aps03_container_native*,nuclear_reactor_control_authorization,nuclear_reactor_turbine_load'` passed 20 required tests with CC: Tweaked 1.122.0. The installed CC peripheral returned live typed readings and rejected a direct change to the inverter. The battery protection case retained its genuine short trip and native recovery. Nuclear authorization and the reactor/turbine load case passed through the existing native interfaces. Evidence is in `/tmp/eln-aps04-final2-cc.log`.

- Grid-tie cases verified 230 V, 400 V and central 3.2 kV export, the donor voltage-watt taper, dead-grid isolation, energy bounds and operator shutdown. The stand-alone inverter supplied about 364 W from the official panel without utility. The hybrid exported 4.38 kJ of solar energy in its test window and isolated the utility feed when power was removed.
- The 230 V and 400 V hybrids sustained about 320 W on the isolated load during utility loss. At their measured charge points the 48 V LiFePO4 battery accepted about 750 W and the 400 V container accepted about 9 kW. In both cases bypass resumed only after a stable utility return. Both boxes opened the reverse-fed string while the remaining inputs supplied about 200 W. The recombiner exposed two distinct ports on its ghost block.
- The integrated test feeds its 48 V bank from the permanent-magnet turbine through paid AWG, then measures the official panel, protected output, utility loss, diesel backup through a native one-way step-down, and automatic utility return. The turbine delivered about 750 W and the bank accepted 721 W through the feeder. The protected load ran at approximately 320 W through the tested source states. The fixture provides controlled weather and temporary metered connections between selected mounted devices, with native placement, paid wind cable and serialized equipment checks.

With both CC: Tweaked and GuideME absent, datagen succeeded and 64 focused native GameTests passed. The checks included the new power systems and the affected native standby, solar, off-grid, SCADA and APS-03 busbar paths. The 19 targeted JUnit cases covered the rotor and native off-grid conversion. Evidence is in `/tmp/eln-aps04-final-absent.log`.

## APS-04 dedicated client and restart

- Started a dedicated NeoForge 26.3 server on localhost, joined with an actual Minecraft client and placed the turbine, three diesel sets, both floor hybrid tiers, both grid-tie tiers, off-grid and central inverters, both combiners and both wall hybrids. Inspected their world models, live lamps, cabinet nameplates and sampled inventory icons. Verified the slim front faces and new rear casing after correcting their donor wall-mesh orientation. The client reopened the saved 400 V hybrid in Self-use mode after a dedicated save, stop and restart. F2 artifacts include `equipment-final.png`, `grid-tie-final.png`, `wall-hybrids-final.png`, `inventory-final.png` and `hybrid-configured-after-restart.png` in `build/aps04-native/`.
- Ran `eln:aps04_conversion_microgrid` in the dedicated world with the client connected and stepped its controlled source phases. The 48 V bank accepted 721 W from wind. Native logs recorded 320 W on the protected circuit during outage and diesel service, then ATS return to mains and diesel standby. The live probe confirmed 230 V at the ATS output and about 330 W from the diesel feeding the step-down. The native hybrid menu showed 230 V and 320 W output. The fixture uses temporary meters and connections for selected paths and a real paid AWG wind feeder. Evidence is in `build/aps04-native/live-microgrid.log`, `server-restart.log` and the `microgrid-*.png` screenshots.
- Live battery vent effects, contact damage and audible playback remain pending final qualification. The client host did not initialize its sound device.

The seven-case field diagnostic follow-up verified that the hybrid probe shows the load terminal separately from the battery rail. During DC backup the 230 V case read 230 V output and 47.5 V battery. The 400 V case read its actual 400 V output and the corresponding battery reading. The same follow-up covered grid-tie isolation, hybrid export and the integrated transition. Evidence is in `/tmp/eln-aps04-final-field-probe.log`.

## APS-05 focused development evidence

- Two JUnit cases retain the donor thermal-magnetic curve and verify the upstream delay plus the latched NBT state. Eighteen focused GameTests exercised cabinet protection, command authorization, scheduled switching, padlocks, native busway and paid AWG connectivity, modular tap adjustment, isolated multicore paths and relevant topology/persistence cases. The busway-to-AWG load received 9.998 A and dropped to 0 A on an open way. The tap relay reached +1 and 221.22 V. See `/tmp/eln-aps05-focused.log`.
- Seventeen cases passed with both optional integrations absent, including the existing Nuclear Controls V4 cases and the crafting collision audit. Nine cases passed with CC: Tweaked, including new board contact and measurement checks. See `/tmp/eln-aps05-optional-absent.log` and `/tmp/eln-aps05-optional-cc.log`.
- The final recipe audit found zero clashes among 2,068 recipes and preserved all qualified retirements. JEI reached every listed item except the qualified `nibble_memory_chip` gap (993 listed, 2,549 acquisition paths). Replacing legacy cable inputs removed 19 other missing paths. See `/tmp/eln-aps05-jei-final.log`.
- The APS archive check preserved 1,034 APS-04 identities and 989 Nuclear Controls V4 identities. It checked 50 APS item/recipe pairs, 3,256 baseline resources, 22 retirements and five donor notices. The two focused packaged hazard configurations passed three cases each. See `build/aps05-native/archive-validation.log` and `packaged-hazards-{on,off}.log`.
- Actual Survival clicks installed the industrial boards, busway, 400 V diesel/ATS branch and load, including the paid AWG runs. The selector transferred the 3.20 kW load to the automatic backup and returned it to the primary. The SCADA Monitor opened and restored the cabinet incomer at 0 and 3.20 kW and displayed the existing reactor's authorized read-only status. The reactor and its bound operator station retained the qualified identities. See `build/aps05-native/native-ats-transition.log`, `scada-remote-switch.log`, `native-reactor-scada.log` and `nuclear-read-only-monitor.png`.
- A packaged client observed the live vent cloud after a controlled lab heat trigger on a player-placed battery. Its block remained present and the status latched VENTED. A normal 23.9 kW overload tripped the live industrial way. The opt-in fictional contact event reduced a nearby player's health from 20 to 16.02. See `build/aps05-native/battery-live-vent.png`, `visual-scada-vent.log` and `live-contact-damage.log`.
- The corrected packaged client reopened the saved operating branch at 400 V and 3.20 kW. The cabinet face, live breaker ratings and all five inventory sprites were inspected. A second client saw the owner's lock, attempted a remote close and left the incomer isolated and the load at 0 W. The owner's release and deliberate close restored 3.20 kW. The second client did not receive the private reactor row. With effects disabled, the same 23.9 kW overload tripped and the observer remained at 20 health. See `build/aps05-native/final-native-restart.log`, `final-observer-owner-lock.png`, `final-two-client-authorization.log` and `contact-damage-off.log`.
- The vanilla installation chunk unloaded while the player was away. The native topology and 3.20 kW load were available on return. See `build/aps05-native/native-chunk-confirmed.log`. The complete combined nuclear, renewables, battery, overhead and distribution installation still requires the standalone native acceptance below. The developer's diesel/ATS branch and legacy plant are saved in `run/aps05-native-dev`.
- Nine focused compatibility cases passed after the final cabinet and transformer display changes. The packaged client showed the complete transformer title, 400 V secondary, oil temperature and automatic tap setting. See `build/aps05-native/final-compatibility.log` and `final-transformer-auto.png`.
- The host's audio socket responded after the missing Ubuntu PulseAudio client libraries were supplied in a local, untracked directory. In the packaged observer OpenAL initialized on `RDP Sink`. The local board's real open and close operations moved the load from 3.20 kW to 0 W and back. The receiving client's audio stream recorded both switch transients at the observed times, with peaks of 30,725 and 27,990 in signed 16-bit PCM. See `build/aps05-native/live-equipment-playback.log` and `cabinet-playback.wav`. This verifies real digital equipment playback. Speaker output and the independent SCADA alarm sound were not checked.

## APS-05 standalone production qualification

Use the clean APS branch and the configured Java 25, local dependency cache, pinned donor checkout and qualified Nuclear Controls V4 archive and run logs. The profile also uses the existing Stage 08 package and native fixtures. It performs the clean build, root/CAD/fluid-core JUnit, dedicated APS and optional dependency cases, full dedicated and packaged suites, packaged nuclear and electrical hazards, native regressions, datagen comparisons, archive inspection and byte-identical clean rebuild. New GameTest failures or changes to the assertions behind the qualified exceptions fail the gate.

```bash
bash tools/verify-sync-release.sh --advanced-power-systems-v1
```

The JAR and `SUMMARY.txt` are in `.gradle/eln-advanced-power-systems-v1/run.<source-prefix>.<suffix>/`. Keep the exit-code table, per-gate logs and SHA-256 with the archive. `ELN_APS_BASELINE_RESULTS` and `ELN_APS_DONOR` can locate the verified local baseline bundle and detached donor elsewhere on disk.

The native utility stage opens a disposable copy of the preceding native nuclear run and starts two packaged Minecraft clients. From a terminal, it waits for the initial gameplay work and repeats the checks after a clean dedicated restart. It uses the existing Stage 08 native launch prerequisites, including a working desktop and client assets. To run the utility evidence stage noninteractively, set `ELN_APS_NATIVE_EVIDENCE` to the directory containing equivalent records from the byte-identical production candidate. Missing evidence or a different archive hash fails this gate.

### Native utility acceptance

Use ordinary player placement, terminal linking, inventory tools and menus. The fixture supplies a controlled world and reusable qualified plant. Server commands can stock inventory, prepare the site, vary conditions and read results. Build actual paid connections from the plant to the distribution installation.

| Evidence key | Required observation |
| --- | --- |
| `plant` | Existing reactor and turbine run under the qualified operator controls, and the authorized nuclear SCADA link displays live read-only status. |
| `renewable_storage` | Solar and wind feed the hybrid or the installation bus. Capture the battery charging and discharging, the BMS state and the battery energy change at a known load. |
| `automatic_transfers` | Remove primary supply using its control, observe diesel start and ATS transfer, then restore supply and observe retransfer and diesel standby. Record source and output readings around both changes. |
| `overhead_feeder` | Player-built overhead spans, modular substation connections and protection carry a measured distribution load. |
| `distribution` | Install all four board variants, busway straight/corner/junction and a paid AWG feeder. Inspect models, icons, board menus and tap control. Capture two healthy independent ways under load. |
| `multicore` | Route eight-core and four-core stock using the native preview through floor and wall/ceiling transitions. Check color selection, isolated crossing and two different voltages or currents on separate cores. |
| `protection_lockout` | Trip one way under controlled overload and retain service on the healthy way. Check manual reset and the Minecraft clock schedule. Padlock the board and test both local and authorized remote close denial. |
| `energy_isolation` | Compare energy delivered at the load with generation and storage work, allowing for native losses. Verify no backfeed into disconnected supplies or across an open way. |
| `scada_diagnostics` | Link the cabinet, bar and transformer. Read breaker, conductor and oil status through the shared tools and observe a configured alarm. |
| `unauthorized_player` | With both clients online, deny ungranted switching and removal of the other player's padlock. |
| `paid_inventory` | Record spool lengths and block counts before and after layout and removal in Survival. Check one charge per section/route and the prescribed refund; cancel a preview and check for zero debit. |
| `chunk_reload` | Leave the installation outside both players' simulation range, let it unload, return and verify stable identities, independent conductors and schedules. |
| `dedicated_restart` | Save and restart. Rejoin both clients and check plant identity, links, received power, topology, locks and accepted transfer behavior. |
| `vent_effect` | In the disposable hazard world, heat a player-placed battery with the optional lab heat command or normal gameplay. See the brief cloud and confirm the block and vent fault remain in place. |
| `contact_damage` | In the disposable hazard world, observe nearby living-entity health change during a configured fictional contact flash and no such damage with the setting disabled. |
| `audible_playback` | Hear equipment or alarm playback in a client with working audio. Record which event and the host audio status. |

For each key, record `{"pass":true,"observation":"...","evidence":["relative-file"]}` in the `checks` object of `acceptance.json`. Include the candidate's `sha256`, two `players` and `"normal_player_placement":true` at the top level. Include at least three F2 screenshots and retain the measurement or restart logs. Stop a failing native check at the observed result and record the blocker. The archive requires a complete passing record for qualification.
