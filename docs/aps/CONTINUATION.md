# Advanced Power Systems V1 continuation

## APS-05 implementation and focused verification complete

- **Branch and current checkpoint.** `feature/advanced-power-systems-v1`. Resolve the ending revision with `git log -1 --format=%H -- docs/aps/CONTINUATION.md`. The last gameplay source change is `dfa89dc90e1db40aa06294c83aa6b1dbcd807411`.
- **Completed functionality.** Four industrial boards, enclosed copper busway, native multicore feeder routing and automatic modular transformer taps are integrated with existing protection, transfer, diagnostics and SCADA. The player-wired 400 V utility transferred the load among the solar and battery hybrid, automatic diesel backup, wind and the retained nuclear plant. The independent wind and nuclear paths each served the same load through a modular transformer. Both players rejoined the completed installation after a dedicated restart. [Feature manifest](FEATURE_MANIFEST.md) · [Balance](BALANCE.md) · [Player guide](PLAYER_GUIDE.md)
- **Source reuse decisions.** Kept the donor thermal-magnetic breaker logic and regression, board settings and models, enclosed fittings and timed tap regulator. Used the existing voxel router, AWG, rigid circuit, one-way conversion, authorization and reactor controls. The code reuse manifest and packaged notices record the imported files, modifications, LGPL v3 and CC BY-NC-SA 3.0 terms. [Code reuse](CODE_REUSE.md)
- **Tests passed.** The final run passed nine focused JUnit tests, 23 storage, conversion and distribution GameTests, five GameTests in the ComputerCraft stage including all four peripheral cases, and 11 GameTests with optional dependencies removed. Datagen checked 4,804 files and wrote none. The earlier focused packaged hazards passed three cases per configuration. The 2,068-recipe audit found zero collisions and retained the qualified JEI exception. The updated ComputerCraft gate rejected a transcript with one peripheral case removed. Native measurements and captures are under `.gradle/eln-advanced-power-systems-v1/development-evidence/`. [Test plan](TEST_PLAN.md)
- **Pending functionality.** Standalone production qualification and its production-candidate native acceptance remain open. The existing SCADA alert subscription provides text and indicators. Independent audible alarm verification and physical speaker output need a working audio host.
- **Known failures and limits.** A packaged client recorded digital breaker playback earlier. On the final retry the PulseAudio query timed out and OpenAL failed to open the output. Elevated voxel ports require a supported terminal approach or a compatible enclosed busway contact. The two 396 V and 398 V generation samples are measurements in the test yard.
- **Uncommitted work and active processes.** This commit includes the final APS records and verifier selection. The packaged clients and dedicated test world have stopped. The Survival installation is saved in `run/aps05-native-dev`, and the normal local RCON and synced settings are restored. Development evidence is outside the Gradle build directory.
- **Exact next action.** Run `bash tools/verify-sync-release.sh --advanced-power-systems-v1` from the clean worktree on Ubuntu. Complete its two-client operator stage or supply `ELN_APS_NATIVE_EVIDENCE` from the identical candidate. Retain the archive, checksum, source provenance, acceptance logs and `SUMMARY.txt` in `.gradle/eln-advanced-power-systems-v1/run.<source-prefix>.<suffix>/`.

## APS-05 packaged restart and common wind feeder checkpoint

- **Branch and current checkpoint.** `feature/advanced-power-systems-v1`. Resolve this record with `git log -1 --format=%H -- docs/aps/CONTINUATION.md`. The packaged gameplay source is `dfa89dc90e1db40aa06294c83aa6b1dbcd807411`.
- **Completed functionality.** The corrected packaged yard resumed daytime battery charging after restart and retained both loads. The builder extended the existing way through a paid eight-block overhead span, enclosed copper busways, a 400 V single-winding modular transformer and a paid metre of AWG. A separate one-way converter now lets wind feed the same remote load.
- **Source reuse decisions.** The common feeder uses the retained one-way converter and the native sockets, switching, AWG and overhead equipment. Converter windings and core were installed through the normal inventory menu.
- **Tests passed.** After restart the isolated hybrid took 225 W of PV, split supply between the 80 W and 30 W loads and put 99–100 W into the bank at 375 V. With the overhead way open the neighboring load stayed at 80 W, the open way had 0 A, and 30.3 W of wind input delivered 29.4 W at 396 V through the common transformer. See `build/aps05-native/native-final-solar-bank.log`, `native-common-span.log` and `native-common-wind-proof.log`.
- **Pending functionality.** Complete the one-way connection from the retained nuclear turbine to the receiving bay, replay both source paths on a dedicated restart, and run the final focused tests. The standalone release qualification remains pending.
- **Known failures and limits.** The independent SCADA alarm and physical speaker playback remain unverified. Test stock and weather changes are applied to a disposable native world. Terminal links, windings, settings and controls use player interactions.
- **Uncommitted work and active processes.** This evidence checkpoint has no new gameplay changes. The packaged dedicated server and builder are active in `run/aps05-native-dev`. Logs and screenshots are in `build/aps05-native/`.
- **Exact next action.** Finish the native one-way turbine path and inspect the common 400 V secondary with Way 2 open and the wind converter off. Use the retained local nuclear operation and then reset normal yard service before saving.

## APS-05 coupled PV and battery protection checkpoint

- **Branch and current checkpoint.** `feature/advanced-power-systems-v1`. Resolve with `git log -1 --format=%H -- docs/aps/CONTINUATION.md`.
- **Completed functionality.** The 400 V PV stage's real series loss and the battery's settled voltage check allow the hybrid and bank to share or charge under load. Genuine overvoltage and reversed terminals still isolate the battery.
- **Source reuse decisions.** Retained the original protection thresholds, cell model and accepted work checks. Reused the existing PV winding loss path and native solver validation. The scope is the 400 V coupled setup.
- **Tests passed.** Four focused native GameTests passed. Limited PV and the bank jointly supplied 110 W. With a 30 W load, the bank stored the measured surplus. The 48 V pack cases opened at a true 62 V or reversed −8 V and accepted no work. See `build/aps05-native/pv-bank-output-impedance.log`.
- **Pending functionality.** Replay the saved player-wired yard on the corrected packaged JAR to verify restart and PV charging. The common wind and nuclear supply path and full release qualification remain open.
- **Known failures and limits.** Candidate voltage validation alone and a bounded retry alone left a nonconvergent coupled case. The combined change passed the targeted suite. The native replay and wider regression run are pending.
- **Uncommitted work and active processes.** No tracked work pending and no running native client or server. The installed yard persists in `run/aps05-native-dev`.
- **Exact next action.** Rebuild the clean JAR and start the packaged dedicated server with the saved yard to verify both 400 V loads and active PV charging through the battery's two enclosed rails.

## APS-05 final native integration and PV restart investigation

- **Branch and current checkpoint.** `feature/advanced-power-systems-v1`. Resolve with `git log -1 --format=%H -- docs/aps/CONTINUATION.md`. The latest verified implementation is `16559a668e136be4f099fa82a4edd092e130de08`.
- **Completed functionality.** The player-wired solar, battery, hybrid, ATS, diesel, industrial board and overhead branch ran as one 400 V yard. SCADA drove the ATS transfer by opening and restoring the hybrid. The retained reactor and the permanent-magnet turbine powered separate native branches and joined the same SCADA station. The saved yard retained its paths, reserve and identifiers through another dedicated restart.
- **Source reuse decisions.** The latest native links use the established AWG spool path, rigid duct joints, optional controls and original reactor interfaces.
- **Tests passed.** The player-wired ATS restored its mains, backup and 30 W remote load while serving 110 W total. The native wind branch delivered 47.4 W through a metre of paid AWG. The existing nuclear turbine reached a measured 326 W during a legitimate grade-three charge and its original controls initiated cooldown. Snapshot, transfer and restart logs are under `build/aps05-native/`.
- **Pending functionality.** Resolve the misleading battery protection states when a 400 V PV/hybrid and container boot together under load. The separate wind and nuclear power paths still need voltage conversion and wiring into the common protected yard for complete utility acceptance. Full release qualification remains pending.
- **Known failures and limits.** After restart both loads returned at 400 V, but at a measured 452 V the bank reported OVERVOLTAGE and later REVERSE POLARITY in the same installation. The real diesel charge and battery discharge test passed before this replay. Audible equipment output was captured digitally, while the independent SCADA alarm and prolonged playback were not verified. Unsupported AWG approaches still need suitable support at the port.
- **Uncommitted work and active processes.** A focused PV and managed-bank reproduction in `ApsConversionCases.kt` is uncommitted. The dedicated regression is writing `build/aps05-native/pv-bank-reproduction.log`. The real clients and packaged world are saved and stopped. Developer server properties were restored.
- **Exact next action.** Check the new PV/400 V container case against the native restart transcript in `native-yard-after-restart.log` and `native-restart-pv-bms-diagnostics.log`. Trace the battery's open-port voltage during coupled solar/inverter solving, keep genuine protection behavior and rerun the acceptance on the saved yard.

## APS-05 native storage and protected overhead checkpoint

- **Branch and current checkpoint.** `feature/advanced-power-systems-v1`. Resolve with `git log -1 --format=%H -- docs/aps/CONTINUATION.md`.
- **Completed functionality.** The packaged build served two cabinet ways from the player-built hybrid and bank yard. The insulated AWG feed, two enclosed battery rails and eight-block overhead feeder use the existing wiring engines. The SCADA Monitor was bound to the hybrid, bank, cabinet and battery busway.
- **Source reuse decisions.** The source yard uses existing solar tracking, storage management and native overhead feed insulators. Power stays on the existing hybrid and circuit protection paths.
- **Tests passed.** The actual 400 V bank charged at 9.00 kW, then discharged at 113 W to support the 110 W load through an outage with zero live grid or PV input. Opening the protected overhead way cut the remote 30 W load while the neighboring load remained at 80 W. See `build/aps05-native/native-storage-transfer.log` and `native-overhead-branch.log`. The standalone archive inspection passed on the preceding code commit.
- **Pending functionality.** Complete the native ATS transfer on this same yard, then check the retained nuclear controls and wind. A single electrical installation with the nuclear and wind output feeding the common distribution remains open. Standalone production qualification remains pending.
- **Known failures and limits.** Prolonged WSL playback and the independent SCADA alarm remain unverified. Live cabinet audio was recorded earlier. A supported cable approach or the enclosed ducts is required at the elevated terminal.
- **Uncommitted work and active processes.** This checkpoint records accepted native measurements. The disposable packaged server and one client are active against `run/aps05-native-dev`. The ATS installation is in progress in the same world. The inspected archive is built from `16559a668e136be4f099fa82a4edd092e130de08`.
- **Exact next action.** Finish the ATS at `1248 96 1201`, with channel `APS05YARD` and the small diesel at `1248 96 1197`. Cycle the hybrid controller while measuring ATS output and the overhead load, then save the world.

## APS-05 enclosed storage connections checkpoint

- **Branch and current checkpoint.** `feature/advanced-power-systems-v1`. Resolve with `git log -1 --format=%H -- docs/aps/CONTINUATION.md`.
- **Completed functionality.** Enclosed busway reaches multiblock power terminals through the existing rigid connection checks. Two separated ducts can carry the floor hybrid's battery pair to an elevated 400 V container. The native yard has both duct rails in place.
- **Source reuse decisions.** The native busbar confirms the existing ghost load at its adjacent lower edge. The connection uses the same cable masks, resistance, thermal and removal lifecycle as the other busway joints.
- **Tests passed.** Twelve focused GameTests passed. The 400 V hybrid charged a bank over both enclosed ducts, transferred to the bank without grid backfeed and returned to utility. The cabinet test checked both the AWG route and its actual ghost-terminal joint. Survival cable removal returned the two paid pieces of 0.5 and 0.625 m to inventory. See `build/aps05-native/rigid-bank-regressions.log` and `native-paid-piece-refund.log`.
- **Pending functionality.** Replay the 400 V yard's live charge and outage on the packaged revision. Add the protected overhead branch and verify normal power delivery. The complete nuclear, wind and common-source yard verification remains open.
- **Known failures and limits.** The unsupported approaches to the upper hybrid let the voxel router lay wire with no matched electrical terminal. Those test routes were removed from the acceptance site. The supported cabinet layout passes. The real audio recording covers the industrial switch transients, with prolonged WSL playback still open.
- **Uncommitted work and active processes.** No tracked work pending. The packaged clients and the dedicated server saved and stopped. The native world remains in `run/aps05-native-dev`.
- **Exact next action.** Rebuild the clean JAR and reopen the paired rails at `1246 97 1201` and `1246 97 1207`. Wire the native 18 kW generator into the lower hybrid grid terminal using `build/aps05-native/native-hybrid-grid`. Verify charged energy and the 80 W battery outage load.

## APS-05 upper power terminals and renewable branch checkpoint

- **Branch and current checkpoint.** `feature/advanced-power-systems-v1`. Resolve with `git log -1 --format=%H -- docs/aps/CONTINUATION.md`.
- **Completed functionality.** Shared AWG spools can use elevated multiblock power ports through an ordinary right-click. The native 8/3 route consumed 6.5 m once across a wall and ceiling and connected to existing six-node 8/3. A native 400 V diesel-powered board supplied two ways, and the saved clock schedule switched just the 800 W way. A second native 400 V yard supplied 80 W from the official PV panel through a floor hybrid and industrial sub-main cabinet, with zero grid draw.
- **Source reuse decisions.** The power terminal change routes through the existing AWG carrier and the existing multiblock electrical node. It preserves overhead and unrelated ghost interactions.
- **Tests passed.** Nine focused GameTests passed after the terminal change. Real server right-clicks connected the cabinet's upper way and consumed 2.5 m of paid four-core cable. The 80 W native solar and clock tests used packaged Minecraft, native world contacts and actual menu clicks. Logs are in `build/aps05-native/`.
- **Pending functionality.** Verify the corrected ghost dispatch with both hybrid bank leads in the client, then charge and discharge the elevated LiFePO4 container. The combined nuclear and protected overhead route remains open. Full release qualification is pending.
- **Known failures and limits.** A packaged PC captured the native breaker sounds at its digital sink. The prolonged local WSL session later reported sound-pool exhaustion, and another startup failed to open the device. The capture remains evidence of the actual open/close playback. The independent SCADA alarm and prolonged playback remain open.
- **Uncommitted work and active processes.** No tracked work pending. Native clients and the dedicated server are stopped. The latest acceptance world is `run/aps05-native-dev`.
- **Exact next action.** Rebuild the current clean JAR. Resume the world and connect the bank at `1246 97 1207` to both elevated hybrid posts at `1246 97 1201` with paid cable, then power the hybrid grid input with a small diesel at `1246 96 1202` and observe the stored energy before and after switching.

## APS-05 feeder routing and equipment audio checkpoint

- **Branch and current checkpoint.** `feature/advanced-power-systems-v1`. Resolve this checkpoint with `git log -1 --format=%H -- docs/aps/CONTINUATION.md`.
- **Completed functionality.** Selected the existing 8/3, 6/3 and 4/3 stock for the shared voxel router. In the packaged client the eight-core spool routed from floor to wall, and the expanded transformer menu showed its title, ratings, oil and automatic setting. The packaged observer played the cabinet's real open and close sound through the WSL PulseAudio output stream.
- **Source reuse decisions.** The feeder change enables the existing descriptor and stock path. Native topology, color assignment, resistance and paid length stay authoritative. Installed six-node cable and existing service and overhead terminals retain their handlers.
- **Tests passed.** Eighteen native GameTests passed after the feeder change. The routed 8/3 sample paid one jacket length and carried independent 3 A and 5 A currents on two cores. The native eight-core angle retained eight cores with one paid jacket. The measured audio transients coincide with the board's real 3.20 kW to 0 W and back sequence. Records are in `build/aps05-native/`.
- **Pending functionality.** Confirm the corrected 8/3 wall-to-ceiling preview and topology in the packaged client, and inspect the final clean archive. The fully player-wired nuclear, renewable, storage, hybrid and overhead supply path remains open.
- **Known failures and limits.** The first four-core client pass found 8/3 using legacy segment placement. This checkpoint enables the shared router for new placements. Digital cabinet playback passed. Speaker output and the distinct SCADA alarm still lack a live playback check. Production qualification has yet to run.
- **Uncommitted work and active processes.** No tracked work is pending. The native world `run/aps05-native-dev` is saved and the real clients and dedicated server are stopped.
- **Exact next action.** Rebuild and launch the packaged JAR, verify the 8/3 route on the existing test ceiling at `1231 100 1213`, read the four core states and spool debit, then complete focused archive inspection.

## APS-05 multiplayer and restart checkpoint

- **Branch and current checkpoint.** `feature/advanced-power-systems-v1`. Resolve this checkpoint with `git log -1 --format=%H -- docs/aps/CONTINUATION.md`.
- **Completed functionality.** The corrected packaged client rendered the working distribution board and its compact readings, and displayed all five new inventory sprites. The native plant's saved operator identities, branch topology and operating 3.20 kW load returned after dedicated restart. The transformer menu width was increased to fit its actual title.
- **Source reuse decisions.** The donor cabinet, breaker, duct and regulator integrations remain in place. All wiring and paid debits in the diesel/ATS demonstration use native player tools.
- **Tests passed.** The final focused distribution and collision suite passed six GameTests and two JUnit cases. With effects disabled, a 23.9 kW load tripped and the nearby player's health remained at 20. Two real packaged clients confirmed an attempted SCADA close did not defeat the other player's lock. The owner's release and deliberate close restored the load. The unprivileged viewer did not receive the reactor row. See `build/aps05-native/`.
- **Pending functionality.** Confirm the widened transformer menu in the client and inspect the final clean archive. The all-source utility acceptance remains open, specifically the player-wired nuclear, renewable, industrial storage, hybrid and overhead input path feeding the verified distribution branch.
- **Known failures and limits.** Audible playback remains blocked by the host OpenAL startup failure. Full release qualification remains pending. The expected sole JEI exception is the qualified `nibble_memory_chip` acquisition gap.
- **Uncommitted work and active processes.** None at this commit. The packaged server saved and shut down and both clients exited. Local world `run/aps05-native-dev` remains available.
- **Exact next action.** Verify the focused native compatibility cases, reopen the transformer menu in the packaged client and record the final archive and production command.

## APS-05 player-wired transfer and live hazard checkpoint

- **Branch and current checkpoint.** `feature/advanced-power-systems-v1`. Resolve this checkpoint with `git log -1 --format=%H -- docs/aps/CONTINUATION.md`. The standalone verifier group is `70f3efde56c7795b3020ccc5ed116c09e2c2d29c`.
- **Completed functionality.** The player-wired Survival branch now includes native AWG mains and backup feeds, the 400 V ATS, industrial switchboard, enclosed ducts and a 3.20 kW programmable load. The two actual source transitions and native SCADA switching were observed. An authorized linker bound the qualified reactor to the monitor as a read-only row. Cabinet facing and readings layout corrections are part of this checkpoint.
- **Source reuse decisions.** The floor models use the donor control-side orientation, and the native wall mounts rotate their shallow cases against the supporting face. The native screen uses compact meter units to fit the current and pickup in each donor-style circuit row.
- **Tests passed.** The packaged APS archive audit and three focused packaged tests per electrical hazard profile passed. The live optional battery vent cloud and fault were observed at 115 °C with a lab heat trigger. A real 23.9 kW load opened one set of contacts and reduced the nearby player's health from 20 to 16.02 with damage enabled. The vanilla site chunk unloaded during travel and the cabinet topology and 3.20 kW load were recovered on return. The native evidence is under `build/aps05-native/`.
- **Pending functionality.** Reopen the exact corrected cabinet release resources, exercise the same contact fault with live hazards disabled, and retain the latest archive provenance. Complete utility-wide source wiring, full release qualification and audible playback remain open.
- **Known failures and limits.** Both native clients failed to open an OpenAL device, including forced PulseAudio. The first client inspection found the floor cabinet facing and measurement row width defects that this checkpoint corrects. The two packaged clients joined simultaneously. The remaining live multiplayer lockout replay should begin with the owner lock already fitted.
- **Uncommitted work and active processes.** None at this commit. The disposable packaged server saved and shut down. The local site uses the ATS at `1219 96 1201`, main board at `1222 96 1201` and SCADA at `1235 97 1190`.
- **Exact next action.** Build the clean checkpoint, verify the focused distribution tests, open `run/aps05-native-dev` with the packaged client and inspect the floor board, compact readout and transformer. Repeat the live contact check with defaults restored.

## APS-05 standalone verification checkpoint

- **Branch and current checkpoint.** `feature/advanced-power-systems-v1`. Resolve this checkpoint with `git log -1 --format=%H -- docs/aps/CONTINUATION.md`. The acquisition and renderer group is `fb49ebad390f9b5ef58673d1cb5551f3d20f3657`.
- **Completed functionality.** `bash tools/verify-sync-release.sh --advanced-power-systems-v1` selects the standalone APS profile with the existing V4 build, archive, native and reproducibility stages. The profile additionally verifies the pinned donor, all 1,039 registry records, APS assets and licenses, optional-mod configurations, packaged electrical hazard policy and the same-archive native utility evidence.
- **Source reuse decisions.** The verifier retains the qualified Nuclear Controls V4 infrastructure and compares the full historical golden and JEI diagnostics to its exact dedicated and packaged results. The native utility session opens a copy of the preceding candidate's native nuclear installation.
- **Tests passed.** Shell syntax and profile command-line parsing, and the strict exception comparator against both qualified V4 transcripts. The comparator found 611 descriptor assertions, 366 slot assertions and the one qualified JEI gap in each mode. No complete production qualification was repeated.
- **Pending functionality.** Finish the focused packaged hazard matrix and actual native client acceptance. The standalone gate requires the complete two-player utility and live effect records.
- **Known failures and limits.** A draft archive inspection rejected the dirty source marker as designed. The first native client did not have an OpenAL device. The complete player-wired utility evidence is still open.
- **Uncommitted work and active processes.** None at this commit. The disposable native save remains in `run/aps05-native-dev`.
- **Exact next action.** Rebuild the archive from this clean committed checkpoint, run the archive check and the two packaged electrical hazard cases in each profile, then resume the native Survival site and reopen the saved 3.2 kW branch.

## APS-05 native pathway and acquisition checkpoint

- **Branch and current checkpoint.** `feature/advanced-power-systems-v1`. Resolve this checkpoint with `git log -1 --format=%H -- docs/aps/CONTINUATION.md`. The distribution hardware group is `32bb8472a980e55376e4d2d903626d441e93b993`.
- **Completed functionality.** The renderer registration, configurable-service art, distinct inventory icons, reachable APS crafting materials, explicit recipe audit, and optional ComputerCraft board measurements are in this checkpoint. One native Survival client placed all four boards and the busway, wired two separate two-metre paid AWG routes, fueled the diesel and configured the 3.2 kW load through its native menu.
- **Source reuse decisions.** The board and sub-main cabinet bodies retain the donor meshes and texture atlases. The fixed 200 V badge triangles were removed where the native equipment covers more than one service voltage. Recipe patterns came from the donor and use obtainable destination stock.
- **Tests passed.** Seventeen focused native cases with both optional mods absent, including Nuclear Controls V4, and nine with CC: Tweaked. The recipe audit found zero clashes across 2,068 recipes; all 22 historical retirements passed. JEI reached all newly listed items and retains the single qualified `nibble_memory_chip` gap (993 listed, 2,549 acquisition paths). Native RCON measured 400 V, 8 A and 3.20 kW through the diesel, board, busway and paid AWG route.
- **Pending functionality.** Reopen the persisted distribution installation in the corrected native client, attempt the live hazard effects and multiplayer checks, then verify the standalone profile stages. The all-source player-wired utility acceptance remains open.
- **Known failures and limits.** The first native client lacked the renderer factory for the new boards. The factory is registered at this checkpoint. The host client failed to open an OpenAL device. No sound-playback pass is recorded.
- **Uncommitted work and active processes.** The standalone qualifier and test-plan changes are uncommitted. No game or Gradle process is active. The world is saved under `run/aps05-native-dev`; client and RCON evidence is under `build/aps05-native/`.
- **Exact next action.** Build the candidate from this revision, run the focused packaged electrical hazard matrix, then restart the disposable dedicated world for the graphical, multiplayer, persistence and effect checks.

## APS-05 distribution implementation checkpoint

- **Branch and current checkpoint.** `feature/advanced-power-systems-v1`. Resolve this checkpoint with `git log -1 --format=%H -- docs/aps/CONTINUATION.md`.
- **Completed functionality.** Four board profiles and the enclosed busway, native AWG and modular busbar connections, per-way switching, scheduling, lockout, alarms and telemetry. Modular transformers gained optional automatic tapping, shared switching and load-dependent sound. Existing native eight-core and four-core stock provides conduit routing.
- **Source reuse decisions.** Direct donor thermal-magnetic algorithm and regression, shared board and tap flows, and five donor models. Indexed conduit masks use native colored-core routing and the destination connection lifecycle.
- **Tests passed.** Two focused JUnit tests, datagen and 18 focused GameTests. Board isolation, refusal to reset a remote fault, scheduler and NBT passed. The enclosed board/busway installation supplied 9.998 A to a paid AWG feeder, dropped to zero after switching and retained native topology. Automatic tap reached +1 and 221.22 V. See `/tmp/eln-aps05-focused.log`.
- **Pending functionality.** Client graphical inspection, integrated player placement and multiplayer utility acceptance, native restart and outstanding hazard/audio observations. Standalone qualifier changes and detailed release test plan are uncommitted.
- **Known failures.** None in the focused run. Early development runs exposed a fixture teardown bug and missing test structure dimensions, both corrected before the passing run.
- **Uncommitted work and active processes.** Standalone qualifier and test plan. No active Gradle or game process. Disposable world `run/aps05-native-dev` is copied from the qualified native Nuclear Controls V4 world.
- **Exact next action.** Start the APS-05 dedicated server in that disposable world, place all four boards and the busway with the actual client, inspect menus and native paid connections, then complete the standalone qualification profile.

## APS-04 complete

- **Branch and current checkpoint.** `feature/advanced-power-systems-v1`. Resolve the completion commit with `git log -1 --format=%H -- docs/aps/CONTINUATION.md`. The generation and conversion code checkpoints are `95cf1a4da`, `851a26c00`, `052cdd242` and `043368ac9`. The completion checkpoint includes the native field-probe correction.
- **Completed functionality.** Permanent-magnet wind generation, official PV and managed-battery MPPT compatibility, three automated diesel sets, eight inverter profiles and two individually protected combiner cabinets. Installed native recipes and art, authorized controls, diagnostics, Grid Map and SCADA support. The integrated test installation combines wind, official solar, managed storage, a hybrid, utility, ATS, diesel and protected distribution.
- **Source reuse decisions.** Kept donor rotor, yaw and wake equations, diesel crank/idle/regulator and standby timing, inverter voltage-watt and reconnect control, combiner trip logic, recipes, test assertions and graphics. Preserved the native solar, converter, transfer and fuel accounting implementations. See [Code reuse](CODE_REUSE.md).
- **Tests passed.** Twenty focused GameTests with CC: Tweaked 1.122.0, 64 GameTests without CC: Tweaked or GuideME, and 19 targeted JUnit cases. The real client inspected the equipment and inventory art, reopened the saved hybrid in Self-use after a dedicated restart, and watched the microgrid serve a 320 W protected circuit through utility, DC backup, diesel and return to utility. The field diagnostic follow-up passed the seven affected GameTests. See [Test plan](TEST_PLAN.md).
- **Pending functionality.** APS-04 is implemented and verified. The integrated production qualification belongs to the release phase.
- **Known failures and limits.** The central inverter uses one paired PV input for combined strings. The hybrid's export mode uses PV work and the battery supports the local load. The microgrid demonstration uses controlled weather and metered fixture connections on selected links, with a native paid AWG wind segment. Live battery vent effects, player contact damage and audible playback remain unverified.
- **Uncommitted work and active processes.** None. The dedicated server saved and shut down. The disposable world is `run/aps04-native-dev`, F2 and RCON evidence is in `build/aps04-native/`, and the development JAR is `build/libs/eln-26.3-0.1.0-port.jar`.
- **Exact next action.** Wait for an explicit APS-05 assignment.

## APS-04 checkpoint 4

- **Branch and current checkpoint.** `feature/advanced-power-systems-v1`. Resolve this checkpoint with `git log -1 --format=%H -- docs/aps/CONTINUATION.md`. Diesel is at `052cdd242`, official solar at `851a26c00`, and wind at `95cf1a4da`.
- **Completed functionality.** Installed eight shared solar inverter profiles with native conversion, managed storage, ATS and generator channel, anti-islanding, operator lockout and telemetry. Added the protected combiner and recombiner with directional ghost terminals. Ported the meshes, textures and recipe progression. Corrected physical nameplates and backing based on the first native client inspection.
- **Source reuse decisions.** Kept the donor voltage-watt and reconnect control, per-string protection and rendering, equipment profiles, recipes and artwork. The native PV, regulated conversion and transfer solvers enforce accepted energy and preserve prior equipment. See [Code reuse](CODE_REUSE.md).
- **Tests passed.** Twenty focused GameTests passed with CC: Tweaked 1.122.0, including the complete microgrid transition test, APS-03 battery protection and busbar, and existing nuclear steam and authorization. The fixture uses a 230 V hybrid with a 48 V managed battery and converts the 400 V generator feed before the ATS. Evidence is in `/tmp/eln-aps04-final2-cc.log`.
- **Pending functionality.** Complete the optional-dependency absence run, dedicated restart, final native screenshots and local JAR.
- **Known failures and limits.** Carry forward live battery vent effects, contact damage and host audio verification. Dedicated client before the graphics fix confirmed placement and menu edits. The corrected artwork still needs a second inspection.
- **Uncommitted work and active processes.** Conversion source and assets are part of this checkpoint. The sequential optional-dependency absence run is writing `/tmp/eln-aps04-final-absent.log`. Dedicated server and client are stopped. Local world `run/aps04-native-dev` retains the gallery and the changed hybrid mode. F2 evidence is in `build/aps04-native/`.
- **Exact next action.** Confirm the optional-dependency absence run. Restart the dedicated server and open the saved hybrid, inspect the corrected face and wall variants, and run the accepted microgrid fixture in the actual client. Save and stop both processes, build the local development archive and record the evidence.

## APS-04 checkpoint 3

- **Branch and current checkpoint.** `feature/advanced-power-systems-v1`. Resolve this checkpoint with `git log -1 --format=%H -- docs/aps/CONTINUATION.md`. The official solar checkpoint is `851a26c00`.
- **Completed functionality.** Three native 400 V diesel generator profiles with automatic ATS and signal start, diesel fuel accounting, managed container charge and standby, padlock, telemetry, native menus and donor models.
- **Source reuse decisions.** Retained the donor crank, idle, regulator and charged-standby calculations. The native alternator bounds accepted work and the native tank processes actual fluid transactions. The BMS keeps a bounded trial current through coupled converters before deciding whether the accepted step needs a short-circuit trip.
- **Tests passed.** The ATS transferred 3.994 kW on utility loss and returned to mains. The dedicated battery charge case accepted 7.998 kW and completed standby on full charge. Both cases passed native persistence checks. See `/tmp/eln-aps04-integrated-test2.log` and `/tmp/eln-aps04-coupled-test2.log`.
- **Pending functionality.** Inverter and combiner checkpoint, optional dependency tests, native client views and integrated restart.
- **Known failures and limits.** Carry forward live battery vent effects, contact damage and host audio verification. Native device visuals are still pending.
- **Uncommitted work and active processes.** The remaining inverter and combiner sources and generated resources are in the worktree. The coupled GameTest run exited.
- **Exact next action.** Verify and commit grid-tie, off-grid, hybrid and combiner changes with the targeted storage, converter and optional-dependency checks, then run the dedicated client and restart fixture.

## APS-04 checkpoint 2

- **Branch and current checkpoint.** `feature/advanced-power-systems-v1`. Resolve this checkpoint with `git log -1 --format=%H -- docs/aps/CONTINUATION.md`. The wind checkpoint is `95cf1a4da`.
- **Completed functionality.** Added shared read-only MPPT telemetry and verified the existing official PV and MPPT against the APS-03 managed LiFePO4 battery.
- **Source reuse decisions.** The pinned official curve, tracker and charge limits already cover the donor's monocrystalline and MPPT behavior. The managed-battery case uses the existing native solver fixture.
- **Tests passed.** Eight focused native GameTests passed. The new test charged the battery at the 5 A default and measured 250.3 W input, 242.8 W controller output and 241.8 W into the battery. Evidence is in `/tmp/eln-aps04-solar-test.log`.
- **Pending functionality.** Diesel, inverters, combiners and integrated client demonstration.
- **Known failures and limits.** Live vent effects, contact damage, audio and the APS-04 client visuals still need verification.
- **Uncommitted work and active processes.** None. The solar GameTest JVM exited.
- **Exact next action.** Adapt the donor diesel start, regulator, idle and charging logic onto the native standby alternator, tank, ATS link and device menus. Donor transparent lookups 4608–4610 are occupied by the wire machines and need new free lookups.

## APS-04 checkpoint 1

- **Branch and current checkpoint.** `feature/advanced-power-systems-v1`. Resolve this checkpoint with `git log -1 --format=%H -- docs/aps/CONTINUATION.md`. APS-03 ended at `631c4e333322`.
- **Completed functionality.** Ported the permanent-magnet turbine, donor rotor and wake dynamics, native AWG mounting, telemetry, padlock, render assets and recipe.
- **Source reuse decisions.** Retained the donor aerodynamic, mechanical and directional wind calculations. Adapted electrical output to the native accepted-work solver and reused the existing wind mast. See [Code reuse](CODE_REUSE.md).
- **Tests passed.** Datagen, one extracted donor JUnit test and two focused native GameTests passed. The new case measured 240 W through a paid AWG metre and verified feathering, SCADA, isolation and native persistence. See `/tmp/eln-aps04-wind-test.log`.
- **Pending functionality.** Official solar and APS-03 battery compatibility, diesel automation, inverter and combiner coverage, and the integrated native client installation.
- **Known failures and limits.** Native APS-04 visual inspection is pending. Carry forward live vent effects, contact damage and audio verification.
- **Uncommitted work and active processes.** The next checkpoint has in-progress MPPT telemetry and a managed battery test in `MpptElement.java` and `MpptCases.java`. The wind verification processes exited.
- **Exact next action.** Run the focused managed-battery MPPT case and existing MPPT benchmarks. Preserve the existing official solar curve and add diesel profiles to the existing standby alternator and ATS path.

## APS-03 complete

- **Branch and current checkpoint.** `feature/advanced-power-systems-v1`. Resolve the completion commit with `git log -1 --format=%H -- docs/aps/CONTINUATION.md`. The native gameplay source is `04e8f5bb4` and the underlying donor logic checkpoint is `f01ef0287`.
- **Completed functionality.** Installed four standard 48 V chemistry batteries, four 400 V containers, four matching cell packs, the standalone BMS, and the shunt monitor. The banks use existing voxel cable, AWG and modular busbar connections. Protection, cooling, lockout, alarms and measured telemetry use the existing operator and field tools.
- **Source reuse decisions.** Kept the four donor curves, resistance and aging formulas, thermal values, protection and retry behavior, specialization multipliers, recipes, artwork and three original unit tests. The destination accounts for accepted electrical work at the solver boundary and measures real native circuit connectivity. [Code reuse](CODE_REUSE.md)
- **Tests passed.** Seven focused JUnit tests, 18 native GameTests with CC: Tweaked loaded and seven with both optional dependencies absent. The real client inspected all four battery and container models, both instrument menus and live SCADA and CraftOS. After a dedicated restart, the container still reported 6.99 MJ, 94% service life and isolation. [Test plan](TEST_PLAN.md)
- **Pending functionality.** APS-03 is complete. The integrated APS V1 production qualification belongs to its release phase.
- **Known failures and limits.** APS-02 live contact damage and audio remain unverified. The APS-03 client host could not start sound output. Battery venting and thermal recovery were verified headless.
- **Uncommitted work and active processes.** The test client and server exited after the local save. The ignored world is `run/aps03-native-dev`, and F2 evidence is under `/tmp/eln-aps03-smoke/`. The development archive is `build/libs/eln-26.3-0.1.0-port.jar`.
- **Exact next action.** Wait for an explicit APS-04 assignment.

## APS-03 checkpoint 2

- **Current commit.** Branch `feature/advanced-power-systems-v1`. The model and donor BMS are at `f01ef0287`. Resolve this checkpoint with `git log -1 --format=%H -- docs/aps/CONTINUATION.md`.
- **Completed functionality.** Registered the four standard batteries, four containers, four cell packs, BMS and shunt. Integrated accepted electrical work, native cabinets and terminals, fan and environmental cooling, worker lockout, storage displays, and APS-02 instrumentation. Datagen produced all 14 items and recipes.
- **Source reuse decisions.** Kept the donor footprint, artwork, shunt measurement and SOC signal, separate BMS contact logic, thermal response, and recipe progression. The native solver limits the battery before committing work and the native conductor graph supplies shunt measurements. [Code reuse](CODE_REUSE.md)
- **Tests passed.** Eighteen integrated GameTests passed with CC: Tweaked, including the new battery peripheral, native shunt and cooling, legacy batteries, AWG and busbar coverage. Seven passed with CC: Tweaked and GuideME absent. The parallel charge case used 3,250 J from its supply and accepted 2,040 J. Its separate discharge delivered 1,159 J for 1,190 J debited. The native container delivered 6.33 kW through the busbar and AWG. See `/tmp/eln-aps03-integrated-final-cc.log` and `/tmp/eln-aps03-final-optional-absent.log`.
- **Pending functionality.** Actual client visuals and dedicated restart, and packaging.
- **Known failures and limits.** Mixed-network teardown passes after removing the unused series branch from the standalone BMS. APS-02 live contact damage and audio remain unverified.
- **Uncommitted work and active processes.** Native equipment, registrations, tests and generated files are included in this checkpoint. No managed Minecraft test process remains.
- **Exact next action.** Start the matching dedicated server and client with CC: Tweaked available. Mount the standard equipment in the disposable `run/aps03-native-dev` world, inspect the models and menus, restart the dedicated server and reopen the saved bank.

## APS-03 checkpoint 1

- **Current commit.** Branch `feature/advanced-power-systems-v1`. Resolve the checkpoint with `git log -1 --format=%H -- docs/aps/CONTINUATION.md`. APS-02 ended at `4cdf014cd`.
- **Completed functionality.** Four shared chemistry curves, donor specialization multipliers, exact energy integration, aging and venting state, and the donor series BMS state machine with native save reads.
- **Source reuse decisions.** Kept the donor OCV curves, resistance, extra wear, runaway response, BMS hysteresis and five-second retry. Integrating the same curve exactly permits the destination's solver to debit accepted work. Existing batteries retain their own solver and saves. [Code reuse](CODE_REUSE.md)
- **Tests passed.** Seven focused JUnit cases in `/tmp/eln-aps03-model.log` passed, including the donor chemistry and BMS regressions, energy endpoints, variants and persistence.
- **Pending functionality.** Native terminals, management and shunt devices, inventory, telemetry, fan cooling, gameplay and visual verification.
- **Known failures and limits.** APS-02 live contact damage and audio remain unverified. No APS-03 client run yet.
- **Uncommitted work and active processes.** The draft `BatteryBankPort.kt` adapts the verified model to the native solver. The focused run exited.
- **Exact next action.** Wire the conservative source to transparent devices, register the donor standard batteries and container assets and run focused native charge and discharge cases.

## APS-02 complete

- **Branch and current checkpoint.** `feature/advanced-power-systems-v1`. Resolve the completion commit with `git log -1 --format=%H -- docs/aps/CONTINUATION.md`. The final gameplay source is `24e6b1069`.
- **Completed functionality.** The 16-device SCADA Monitor, Linker and Transmitter support manual links, wireless telemetry, alarms and authorized switching. Nuclear monitoring uses the existing reactor authorization and remains read-only. The native FE exporter follows receiver demand and accounts for committed withdrawals. CC: Tweaked is optional and uses the powered Console for granted switching. The field tools add circuit tracing, port markers, voltage drop, previews and diagnostics. Automation adds breaker schedules, bulk settings and alarm subscriptions. The Ledger and advancements introduce the tools, and fictional contact effects are configurable.
- **Source reuse decisions.** Reused donor SCADA models and workflow, FE demand estimator, dynamic peripheral dispatch, field diagnostics and automation logic. Native voxel conductors, equipment controls and interlocks, reactor authorization, transactional FE accounting and optional mod loading supply the integration. [Code reuse](CODE_REUSE.md)
- **Tests passed.** All 48 integrated focused GameTests passed with CC: Tweaked loaded, 10 passed with CC: Tweaked and GuideME absent, and 5 passed after the panel layout fix. Native multiplayer verified the SCADA links and relay switching, saved telemetry, alert toggle, FE readings, circuit trace, terminal and placement overlays, Ledger page, and Lua telemetry and refusal of an unauthorized switch. After restarting the saved world, the panel title and both bank labels fit their frame and Circuit 1 retained its close schedule at 00:00. F2 evidence is in `/tmp/eln-aps02-smoke/`. The local development archive is `build/libs/eln-26.3-0.1.0-port.jar`. [Test plan](TEST_PLAN.md)
- **Pending functionality.** APS-02 implementation and focused verification are complete. The integrated APS V1 qualification belongs to the release phase.
- **Known failures and limits.** Contact arc classification passed headless. Live contact damage and audio remain unverified. The client used manual Direct Connection to the loopback server.
- **Uncommitted work and active processes.** The focused and native verification processes exited after saving the disposable world. The world and its local RCON configuration are ignored by Git.
- **Exact next action.** Wait for an explicit APS-03 assignment.

## APS-02 checkpoint 6

- **Branch and current checkpoint.** `feature/advanced-power-systems-v1`. Resolve with `git log -1 --format=%H -- docs/aps/CONTINUATION.md`. Automation checkpoint `dffcbfa79` is the source used for the full native smoke.
- **Completed functionality.** Native smoke confirmed SCADA links survived a restart, the alert setting toggled, the panel saved a schedule, and CraftOS read the attached relay and failed to switch it directly. It also confirmed FE status, the traced circuit, cyan port, generator placement preview, and Ledger page. The smoke found the panel heading out of place. Its latest layout draws the heading inside the frame and clears pending route outlines on world unload.
- **Source reuse decisions.** The final visual cleanup uses the existing native GUI and outline submission hooks. [Code reuse](CODE_REUSE.md)
- **Tests passed.** All 48 integrated focused GameTests passed with CC: Tweaked. All 10 relevant cases passed with CC: Tweaked and GuideME absent, confirmed by the loaded mod list. Captures are in `/tmp/eln-aps02-smoke/` and the optional-absence log is `/tmp/eln-aps02-integrated-optional-absent.log`.
- **Pending functionality.** Phase functionality is implemented. Verify the adjusted panel heading on the saved world and package the final worktree.
- **Known failures and limits.** The first layout follow-up was interrupted during compilation. The retry writes `/tmp/eln-aps02-layout-final-retry.log`. Contact arc classification was tested headless and live contact damage remains unexercised.
- **Uncommitted work and active processes.** The visual changes are committed. The smoke client and server were shut down. Only the final focused layout retry may still be running.
- **Exact next action.** Check the layout retry. Launch the matching server and client with CC: Tweaked and reopen the resident panel using `/elnlab devicemenu 7988`. Confirm the title and saved schedule, stop the test processes, and build and audit the development JAR.

## APS-02 checkpoint 5

- **Branch and current checkpoint.** `feature/advanced-power-systems-v1`. Resolve with `git log -1 --format=%H -- docs/aps/CONTINUATION.md`. Field diagnostics checkpoint `a541ecb7d` precedes this automation group.
- **Completed functionality.** Installed breaker panel scheduling, safe bulk configuration on existing SCADA links, opt-in monitor alerts, and configurable fictional particles and damage on supported relay and breaker contacts.
- **Source reuse decisions.** Used the donor hour transitions, selective config copy, alarm rate limit and contact arc classification. Existing protected contacts, ATS tuning, voxel picks and device permissions remain the integration points. [Code reuse](CODE_REUSE.md)
- **Tests passed.** All 48 integrated focused GameTests passed with CC: Tweaked loaded. The new schedule runs the actual contact and keeps a trip latched, bulk copying changes relay pickup while keeping its trip, the alert toggle round trips, and the multiblock preview reports the same occupied native footprint. Log `/tmp/eln-aps02-integrated-with-cc.log`.
- **Pending functionality.** Phase implementation is present. Finish the no-optional-mod check, native desktop inspection of the final menus and overlays, and the final archive.
- **Known failures and limits.** Direct Lua or desktop checks are still pending for the integrated checkpoint. The optional contact hazard settings default off.
- **Uncommitted work and active processes.** Tracked automation changes are in this checkpoint. The integrated GameTest process has exited.
- **Exact next action.** Run the focused suite with CC: Tweaked absent and GuideME removed from the dev runtime. Start the loopback server and matching client from this checkpoint with CC: Tweaked available, reopen the saved APS-02 world and inspect SCADA, panel schedules, FE, circuit traces, placement and GuideME. Record results and stop both processes.

## APS-02 checkpoint 4

- **Branch and current checkpoint.** `feature/advanced-power-systems-v1`. Resolve with `git log -1 --format=%H -- docs/aps/CONTINUATION.md`. The CC: Tweaked checkpoint is `125ef3fc7`.
- **Completed functionality.** Added the six-second circuit outline, terminal marker, multiblock placement footprint, AWG segment measurements and SCADA part links, conventional cable drop estimates, optional Ledger content and guide advancements.
- **Source reuse decisions.** Retained the donor trigger, fade and diagnostic formulas. Traced actual conductor joints through the official voxel and overhead systems. Native click geometry and placement checks supply the overlays. [Code reuse](CODE_REUSE.md)
- **Tests passed.** All 19 focused native GameTests passed in `/tmp/eln-aps02-field-check1.log`. The native AWG branch test confirmed the trace follows its bend and junction and that a saved part reference carries measured drop. The final integrated check will include the added CC: Tweaked AWG slots and preview cases.
- **Pending functionality.** Breaker scheduling, bulk settings, alert subscriptions, contact arc effects, and native inspection of the final phase features.
- **Known failures and limits.** Field overlays have passed compile and headless topology checks. Desktop inspection is pending.
- **Uncommitted work and active processes.** Tracked field work is preserved in this checkpoint. The focused run exited. The breaker schedule and bulk settings drafts are under `/tmp/eln-aps02-automation/`.
- **Exact next action.** Integrate the per-branch schedule with the native panel, apply validated bulk settings through manual SCADA links, and add monitor subscriptions and configured contact effects. Verify before booting the final client.

## APS-02 checkpoint 3

- **Branch and current checkpoint.** `feature/advanced-power-systems-v1`. Resolve with `git log -1 --format=%H -- docs/aps/CONTINUATION.md`. The exporter checkpoint is `b818c3f20`.
- **Completed functionality.** The optional CC: Tweaked `eln` peripheral reads native measurements. An operator can grant or revoke a particular computer the currently bound Console contact. The console still requires power and the grant owner must be online in the same dimension with operator permission. The grant stays with the installed console.
- **Source reuse decisions.** Kept the donor dynamic peripheral methods and main-thread dispatch. Used the fork's voxel slots, typed SCADA snapshots, target references and local interlocks. [Code reuse](CODE_REUSE.md)
- **Tests passed.** Four cases passed with CC: Tweaked 1.122.0 actually loaded and four passed without it. The CC case verified published capabilities, typed values, wrong ID and absent owner rejection, an authorized powered contact, lockout, persistence and revocation. Logs are `/tmp/eln-aps02-cc-check2.log` and `/tmp/eln-aps02-cc-absent.log`.
- **Pending functionality.** Circuit highlights and port overlays, voltage-drop diagnostics, breaker schedules, bulk settings, alert notifications, placement previews, GuideME content and configurable in-game hazards. Desktop FE and ComputerCraft checks remain pending.
- **Known failures and limits.** CC: Tweaked 1.122.0 is a pre-release for Minecraft 26.3. The runtime test exercised the registered peripheral API and server grant logic. Direct Lua interaction on the desktop is pending.
- **Uncommitted work and active processes.** The SCADA, FE and CC code is committed. The optional dependency test processes have exited. Gameplay captures remain under `/tmp/eln-aps02-smoke/`.
- **Exact next action.** Integrate diagnostics on the native voxel cable readings and port geometry, then add the donor schedule, alerts and safe bulk settings to the installed equipment. Finish with focused integration tests and desktop checks.

## APS-02 checkpoint 2

- **Branch and current checkpoint.** `feature/advanced-power-systems-v1`. Resolve with `git log -1 --format=%H -- docs/aps/CONTINUATION.md`. The SCADA implementation is `ac25bb72a`.
- **Completed functionality.** Native SCADA inspection confirmed monitor and transmitter models, manual and radio links, and successful switching from both rows. The existing FE exporter now responds to committed FE demand, shows demand and reserve, and keeps its native registry, capability and save data.
- **Source reuse decisions.** Retained the donor's half-second demand following and bounded reserve. The destination Machine API accounts for electrical input. NeoForge transactions journal both the FE balance and the demand sample. [Code reuse](CODE_REUSE.md)
- **Tests passed.** The 17 SCADA GameTests and native client smoke passed without CC: Tweaked. The six exporter GameTests passed in `/tmp/eln-aps02-fe-check1.log`. After a receiver accepted all 83 FE it could store, measured line draw settled to 2.304 µW. The sustained receiver accepted 6,206 FE and left 0.4 J, accounting for 4,654.9 J of converted input. [Test plan](TEST_PLAN.md)
- **Pending functionality.** Optional CC: Tweaked implementation and gameplay checks, field diagnostics, scheduling, bulk settings, alarms, and guide and visual improvements. Native FE menu inspection remains pending.
- **Known failures and limits.** The RCON socket can close before returning the stop response. The world save and managed shutdown completed. The verified Modrinth archive for CC: Tweaked 1.122.0 targets NeoForge `[26.3.0.45-beta,26.4)`. It has not yet been loaded with the fork.
- **Uncommitted work and active processes.** The SCADA and FE changes are committed. Both game processes and the exporter GameTest run have exited. The APS-02 native world is `run/aps02-native-dev` and the captures are under `/tmp/eln-aps02-smoke/`. CC adapter drafts are under `/tmp/eln-aps02-cc/source/`.
- **Exact next action.** Adapt the donor ComputerCraft dynamic peripheral to native slots and the existing powered Console. Pin the verified compile artifact, register only when the mod is present, bind switching to an operator grant, and test with and without CC: Tweaked.

## APS-02 checkpoint 1

- **Branch and current checkpoint.** `feature/advanced-power-systems-v1`. Resolve with `git log -1 --format=%H -- docs/aps/CONTINUATION.md`. APS-01 ended at `cd4687884`.
- **Completed functionality.** Added the donor's 16-device SCADA Monitor, SCADA Linker, SCADA Transmitter, wireless telemetry, alarm rows, and authorized remote contacts. The existing Console shares loaded target lookup and local switching. Reactor readouts use native binding, operator and range checks and go only to authorized viewers.
- **Source reuse decisions.** Ported the donor linker, radio discovery, offline display, paged monitor controls, recipes, models and art. The 26.3 slot and menu APIs replace face-only references and public telemetry publication. [Code reuse](CODE_REUSE.md)
- **Tests passed.** `runClientData` generated three items, recipes and unlocks. All 17 cases in `runGameTestServer '-PelnGameTests=aps02_scada*,forkpatch_scada*,aps_console*'` passed. The monitor case tests manual and radio links, snapshot serialization, authorized switching, worker lock, trip, channel loss and save round trip. The reactor case tests owner and bystander access, stale identity and range. Logs are `/tmp/eln-aps02-scada-check{2,5}.log`.
- **Pending functionality.** Complete native SCADA inspection, FE interoperability, ComputerCraft and remaining field and automation improvements.
- **Known failures and limits.** Native desktop inspection is pending. CC: Tweaked 1.122.0 declares NeoForge `[26.3.0.45-beta,26.4)`. Its adapter and gameplay checks are pending.
- **Uncommitted work and active processes.** The SCADA group is committed. The GameTest process has exited. FE controller and test drafts are under `/tmp/eln-aps02-fe/`.
- **Exact next action.** Launch the loopback NeoForge server and client without CC: Tweaked, mount the monitor and transmitter, link a relay and operate it from the screen. Capture the graphical results, stop both game processes and integrate the prepared FE controller on the existing exporter.

## APS-01 complete

- **Branch and current checkpoint.** `feature/advanced-power-systems-v1`. Resolve the completion checkpoint with `git log -1 --format=%H -- docs/aps/CONTINUATION.md`. The final gameplay source is `d0c50c6d65704f30c9fa080daad828fe404c6b02`.
- **Completed functionality.** Implemented the relay and worker locks, ATS mode and timing controls, pole service and rated fuse replacement, the 120/240 V Fault Indicator Pole, field diagnostics and panel instruments, overhead Wire Snips behavior, warning signs, and typed telemetry and interlocked controls through the native Grid Control Console. The registry comparison preserved all 989 existing entries and added 14 free donor lookups. [Feature manifest](FEATURE_MANIFEST.md)
- **Source reuse decisions.** Ported donor protection, measurement, survey and field-tool behavior and compatible art. Retained the destination's ATS contacts, recloser and cutout hardware, fuse items, paid overhead span records, voxel mounting and console authorization. [Code reuse](CODE_REUSE.md)
- **Tests passed.** Datagen, 31 focused JUnit tests, 87 native integration GameTests and all 94 GameTests in the final focused follow-up. Native multiplayer confirmed relay and padlock controls, label persistence, the map and thermal overlays, the scope and indicator menus, ATS Auto-to-Mains switching with both contacts open on dead feeds, and upright placement of the warning sign. The local development archive is `build/libs/eln-26.3-0.1.0-port.jar`. [Test plan](TEST_PLAN.md)
- **Pending functionality.** APS-01 is complete. The integrated APS V1 release qualification belongs to its release phase.
- **Known failures and limits.** `mctest client start --connect` passes unsupported Quick Play arguments through Gradle. Manual Direct Connection worked against the loopback server. The host's unavailable OpenAL output leaves audio unverified.
- **Uncommitted work and active processes.** The worktree is clean and the native test client and server have exited. The disposable world and local RCON configuration remain under the ignored `run/` directory. F2 evidence is in `/tmp/eln-aps01-smoke/`.
- **Exact next action.** Wait for an explicit APS-02 assignment.

## APS-01 checkpoint 4

- **Branch and current checkpoint.** `feature/advanced-power-systems-v1`. Resolve this checkpoint with `git log -1 --format=%H -- docs/aps/CONTINUATION.md`. The preceding diagnostics checkpoint is `02e233c61e0571264d8f85bc14433cc90b144816`.
- **Completed functionality.** Real NeoForge multiplayer smoke confirmed relay close and worker lock, the camera's cable overlay, the map's pole lookup, label packet and server-side label persistence, and wall instrument rendering. Adjusted scope controls, the new fault pole's menu, ATS field placement and wall sign rotation for the native desktop.
- **Source reuse decisions.** Kept the donor's scope controls and warning sign model in the existing screens and render path. The fault pole now uses a compact native menu with its actual peak current and secondary measurements. [Code reuse](CODE_REUSE.md)
- **Tests passed.** The integrated checkpoint passed 31 focused JUnit tests and 87 native GameTests. The layout follow-up passed all 94 focused native GameTests. See `/tmp/eln-aps01-layout-final.log`. Native captures are in `/tmp/eln-aps01-smoke/` and the desktop joined the matching dev server over localhost.
- **Pending functionality.** The phase implementation is present. Reopen the corrected screens and mount a fresh warning sign in the saved native world.
- **Known failures and limits.** The first layout check still expected the inherited fault pole menu's width. The test now checks the compact menu for the new pole and the original menu for the existing variants. The native launcher needs manual Direct Connection and the desktop lacks working audio output.
- **Uncommitted work and active processes.** The layout work and its updated test are in this checkpoint. The local test world and runtime configuration are ignored.
- **Exact next action.** Start the loopback dedicated server with the existing local RCON configuration, launch the matching native client, and use Direct Connection to reopen the saved APS cabinets and mount a fresh warning sign. Record the results, stop the local processes and build the final development archive.

## APS-01 checkpoint 3

- **Branch and current checkpoint.** `feature/advanced-power-systems-v1`. Resolve this checkpoint with `git log -1 --format=%H -- docs/aps/CONTINUATION.md`. The protection checkpoint is `e514e76f09b5f2fa88b8c1f50fbf6512c51c4d4d`.
- **Completed functionality.** Added the two-channel Oscilloscope, panel voltmeter and ammeter, Thermal Camera, Label Gun, Grid Map and typed device snapshots and contact controls for the existing Grid Control Console. Audited 989 preserved lookup entries and 14 new entries across APS-01. The dev JAR exists and `mctest doctor` passed all hard checks.
- **Source reuse decisions.** Retained the donor scope trace and drawing math, panel meter movement, thermal sampling and palette, survey projection, and label cost and editing flow. Used the native voxel pick, paid span records, menu authorization and node save hooks. [Code reuse](CODE_REUSE.md)
- **Tests passed.** `runClientData`, 31 focused JUnit tests and 87 native GameTests passed. The last build produced `build/libs/eln-26.3-0.1.0-port.jar`. Logs at `/tmp/eln-aps01-checkpoint3-datagen.log` and `/tmp/eln-aps01-focused-final.log`. All 14 new item and recipe definitions parsed, and the packaged identifiers match the source registry.
- **Pending functionality.** APS-01 implementation is present. Finish the dedicated RCON and native client smoke run, and record the result. APS-02 requires a separate assignment.
- **Known failures and limits.** The current focused suite is green. Desktop controls and rendered client assets still need the smoke run. Optional companion integrations have no new APS dependencies.
- **Uncommitted work and active processes.** All tracked implementation is committed. The managed dev server is starting under `mctest`, with logs in `tools/mctest/.state/logs/server.log`. Local runtime state is ignored by Git.
- **Exact next action.** Wait for RCON readiness on localhost. Join a local dev client in the disposable `aps01-native-dev` world and inspect the mounted equipment and item screens. Stop APS dev processes after the checks and record their outcome.

## APS-01 checkpoint 2

- **Branch and current checkpoint.** `feature/advanced-power-systems-v1`. Resolve this checkpoint with `git log -1 --format=%H -- docs/aps/CONTINUATION.md`. Checkpoint 1 is `c180367fcf15437bef74411923c5fd66033749f9`.
- **Completed functionality.** Added the Overcurrent Protection Relay, padlock, Hook Stick and the 120/240 V Fault Indicator Pole. Existing ATS units now have manual source modes and configurable settings. Existing recloser and fuse cutout poles honor worker locks. Hook Stick refits those cutouts with their existing paid rated cartridges.
- **Source reuse decisions.** Reused the donor IEC trip curves, relay state transitions, lock ownership, cutout interaction and fault indication rules. Applied them to native transfer contacts, ATS control, pole variants and span data. [Code reuse](CODE_REUSE.md)
- **Tests passed.** `runClientData`, focused `:test --tests '*ForkPatchStandbyTest'` and 62 focused native GameTests passed with two Gradle workers. The live relay supplied 95.984 W into the normal 48 V fixture. It opened on the 470.59 A fault and rejected an ordinary close after tripping. The cutout case consumed one paid fuse and verified two independently owned locks. The indicator case exercised latching, reset and native save round trip. Logs are `/tmp/eln-aps01-checkpoint2-{datagen,junit,gametest}.log`.
- **Pending functionality.** Oscilloscope, panel meters, camera, Label Gun, Grid Map and shared telemetry and authorized control interfaces. Interactive native client verification is still pending.
- **Uncommitted work and active processes.** The second group is committed and its verification has exited. The next instrument group has drafts at `/tmp/eln-aps01-instruments/`.
- **Exact next action.** Integrate the prepared donor scope and panel meter ports. Connect the Label Gun, Grid Map and camera to native node and packet paths, then exercise those instruments and the shared telemetry and authorization checks.

## APS-01 checkpoint 1

- **Branch and current checkpoint.** `feature/advanced-power-systems-v1`. Resolve the hash of this record with `git log -1 --format=%H -- docs/aps/CONTINUATION.md`. The parent setup checkpoint was `16ed4ce669bf02ceb9370c7293f90a27d63fbf61`.
- **Completed functionality.** Compared the requested donor feature and registry lookups with the destination. Existing Wire Snips can now recover paid overhead spans. Ported the donor’s four mountable warning signs, their recipes, item art and models.
- **Source reuse decisions.** Kept the donor two-end and all-lines tool flow in the native Wire Snips and used native `GridLink` for release and refunds. Imported the donor warning sign variants, passive device behavior, recipe patterns and art. See [Code reuse](CODE_REUSE.md).
- **Tests passed.** `runClientData` succeeded. Focused `runGameTestServer '-PelnGameTests=aps_*,forkpatch_wire_snips*'` passed all 11 required tests with two Gradle workers. The two new cutter cases each refunded all 42 paid conductor metres once. The four sign variants passed the save round trip in the new sign case. Logs at `/tmp/eln-aps01-checkpoint1-datagen.log` and `/tmp/eln-aps01-checkpoint1-gametest.log`.
- **Pending functionality.** Relay, ATS improvements, padlock, pole protection interactions, fault indicator, Hook Stick, shared telemetry and controls, scope, panel meters, thermal camera, Label Gun and Grid Map foundations.
- **Known failures and limits.** Interactive client visuals have yet to be checked. The tests used the native headless server and the qualified baseline was reused.
- **Uncommitted work and active processes.** The first group is committed and its verification has exited. The next group has draft source outside the worktree at `/tmp/eln-aps01-protection/`.
- **Exact next action.** Integrate the extracted donor `OvercurrentRelayLogic` and padlock, adapt the ATS modes and settings, and extend the existing recloser and cutout controls with persisted lockout and Hook Stick access. Run focused protection tests before committing the next group.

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
