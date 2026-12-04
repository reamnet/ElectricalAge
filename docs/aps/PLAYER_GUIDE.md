# Advanced Power Systems V1 player guide

## Recover overhead wire

Right-click one pole with Wire Snips, then right-click the pole at the other end. The span comes down and survival players receive its paid wire. Both endpoints must be loaded and accessible. Sneak-right-click a pole to recover all spans attached to it. If several spans share the same pair of endpoints, the two-click action leaves them in place. Right-click in air to open the existing inventory wire-cutting menu.

## Mount warning signs

Craft an iron plate with yellow dye for a High Voltage Sign, orange for an Arc Flash Sign, white for an Authorized Personnel Only Sign, or red for a Lockout Sign. Each craft yields four signs. Mount a sign on a supported face like other six-node fixtures. The signs are passive markers.

For equipment available in the current baseline, see [voxel wiring](../voxel-cables.md), [substation commissioning](../modular-substation-commissioning.md), [compact UPS operation](../forkpatch-port/compact-ups.md) and the [nuclear player guide](../nuclear/PLAYER_GUIDE.md).

## Protect and service a circuit

- Mount the Overcurrent Protection Relay in series. Supply and load use opposite terminals. The left signal reports closed, waiting to reclose, or open. A high signal on the right opens the relay. Configure pickup, trip curve, time multiplier, instantaneous threshold and optional reclose attempts in the menu. A pickup of zero uses the 40 A default.
- Use a Lockout Padlock on a supported relay, ATS, recloser, cutout or gang switch before service. Every worker removes their own lock. Removing a lock never closes the pole or relay contacts. An enabled ATS resumes source validation once the last lock is removed.
- Use the Hook Stick at a cutout pole. On a multi-phase pole, select the output in the pole menu or aim at the cutout. An intact cartridge can open and close repeatedly. A blown or missing fuse takes a rated spare from your inventory. Its actual rating becomes the circuit's fuse rating.
- Use the Fault Indicator Pole on the 120/240 V secondary. It flashes after current above 40 A passes it and shows the peak in inspection. Sneak-use with an empty hand to clear it, or wait for more than 30 seconds of healthy voltage.
- The ATS menu retains the enable control and adds Auto, Mains, Backup and Off selections. Manual modes verify input voltage. Tolerance, transfer delay and return delay apply to its voltage and timing conditions. The output opens before a different feed connects.

## Diagnose a network

- Attach an Oscilloscope to two voltage points. Front is the yellow channel and back is the blue channel. The screen on the case shows the latest trace. Use the menu to change the time base, hold a trace or clear it. Use a current probe's output to plot current.
- Attach the Panel Voltmeter to the line at its front. Wire the Panel Ammeter in series between its front and back. Use either meter with an empty hand to change full scale.
- Hold the Thermal Camera in the main hand. Color markers indicate the visible hot loads around you, with the current temperature scale at the right.
- Right-click in air with a Label Gun to edit its text, then use it on a machine or voxel-mounted device. A changed nonempty label costs one paper. Save empty text and use the gun again to remove a label for free.
- Right-click in air with a Grid Map for a north-up survey of nearby loaded poles, leads and grid equipment. Hover a point for its name. Faults on supported protection devices are marked on the map.
- Use the existing Grid Control Console to read compatible devices and to operate supported contacts. For a transparent device, use its block coordinate. For a mounted device, use its block coordinate and the element slot plus one in the circuit field. Console power, range, the player's interaction permissions, and the device's local locks and trips still apply.

## Set up a SCADA station

Mount a SCADA Monitor in the control room. Use a SCADA Linker on equipment, then use it on the monitor to transfer the links. Each monitor can show 16 devices. Use the arrows to change pages, the ellipsis to see more readings, and the arrow beside a switch to select a different contact. The × button removes a manual link. Labels made with the Label Gun appear with the device name.

Place a SCADA Transmitter within two blocks of the equipment to publish up to eight devices. Set its channel to match the monitor, within 256 blocks in the same dimension. Channel names are case-sensitive. Blank disables wireless discovery. A lost sender's devices appear offline for five minutes. Manual links stay in the list while equipment is unloaded or missing.

The monitor marks alarms in red. Switching respects the equipment's local interlocks and the player's access permissions. A cutout needs an intact cartridge, and a tripped relay or breaker needs its local reset. An authorized reactor operator can link a formed reactor within 64 blocks to see its instrument readings. Reactor links offer read-only status to authorized viewers.

## Supply a Forge Energy device

Wire Electrical Age power into the front of an existing exporter. Connect the Forge Energy receiver to its back. The input slider caps the electrical draw. The exporter builds a small reserve to start a receiver and then follows the amount that the receiver actually takes. The menu shows input watts, receiver demand and the reserve in FE.

## ComputerCraft peripherals

With CC: Tweaked 1.122.0 installed, connect a computer or wired modem to an Electrical Age device. The `eln` peripheral exposes `getParts()`, `getInfo([slot])`, `getValues([slot])` and `getActions([slot])`. Whole-block equipment uses `block`. Wall slots use their face names. Off-center voxel equipment uses names such as `slot_6`.

To allow switching, bind a supported circuit in a powered Grid Control Console. An operator within eight blocks can run `/eln automation grant <x> <y> <z> <computer id>`. The grant applies to that circuit and computer. While the grant owner is online in the same dimension with operator permission, the computer can run `call("setClosed", true)` to close the contact or pass `false` to open it. Local locks and trips remain authoritative. `/eln automation revoke <x> <y> <z>` removes the grant.

## Trace cables and preview placement

Sneak-use an electrical cable with an empty hand to outline its connected conductors for six seconds. A multimeter reads the voltage drop across a selected AWG segment. The SCADA Linker can collect that segment by its saved part ID. CC: Tweaked identifies the same part as `wire_<id>`.

While routing wire, a cyan marker shows the aimed device terminal. Holding a multiblock machine shows its footprint in green when it fits and red when a placement check fails. The Electrical Engineer's Ledger includes a SCADA and field diagnostics page when GuideME is installed.

## Schedule circuits and watch alarms

In an American breaker panel, select a branch and set its **Close at** and **Open at** Minecraft clock hours. Shift-click a time to step back. **Never** disables that action. Open takes priority when both hours match. The schedule runs while the panel is loaded and a tripped breaker still needs a local reset.

Sneak-use the SCADA Linker on a relay, ATS, or breaker panel to copy its supported settings. Sneak-use a monitor to apply them to its accessible manual links of the same device type. This copies relay protection settings, ATS timing and tolerance, or panel schedules. Sneak-use in air to clear the linker.

Use **Alerts** on the monitor to receive new alarm messages while online. Login again and re-enable alerts to resume after a reconnect. Servers can turn on fictional contact sparks and flashes under `electricalHazards.contactArcEffects`, and enable their optional entity effects with `electricalHazards.contactArcDamage`. Both default off.

## Choose a battery chemistry

All four standard batteries use 48 V. Lead-acid is the low-cost choice and wears faster near empty. Nickel-cadmium supplies short bursts and holds up best in the cold. Lithium-ion stores the most energy and needs more thermal headroom. LiFePO4 offers the longest service life, a flat voltage curve, and the highest standard power rating.

Ordinary batteries and containers start discharged. Connect a suitable regulated charger to the labeled positive and negative terminals. A lit terminal marker can help identify the actual connection. A 48 V source without charging headroom will stop before full as cell voltage rises. The storage terminal is bidirectional, so the same connection serves loads and chargers. In a single-conductor installation, configure the grounded return in the battery menu and connect the system's return to the same reference.

## Install an industrial container and protect it

Craft nine matching batteries into each cell pack. Build a container from three same-chemistry packs, the Battery Management System, cable and iron plates. Discharge useful energy before turning batteries into crafting components. Reserve a floor footprint four blocks long and two blocks high. The charged 400 V container can share an appropriately rated native AWG line or attach to modular busbars. Use suitable voltage conversion for equipment at other ratings. A container can feed a compatible UPS through its electrical input and an ATS programmed for its bus voltage. It does not replace the UPS's internal cells.

Built-in protection blocks charging at full charge, keeps a low-charge reserve, limits current, and isolates the container during a short or overtemperature. Remove the fault and allow the five-second overcurrent retry. A hot bank reconnects below its reset temperature. A vented bank stays isolated until cooled with a water bucket. Adjacent water, ice and a powered fan blowing toward the battery improve cooling. Fictional vent particles and a hiss can be enabled through `electricalHazards.batteryVentEffects`.

Place a standalone Battery Management System in series on the positive lead when the installation needs a separate protective contact. Aim its front toward the batteries. Use its menu to set nominal voltage and the current limit. A Lockout Padlock on an advanced battery or container isolates it for service. Remove your lock and explicitly re-enable it after work is complete.

## Monitor a battery bank

Put the Battery Shunt Monitor in series with its front facing the batteries and its back facing the charger or loads. Its screen shows state of charge, stored energy, charge and discharge power, hottest battery temperature, faults and estimated runtime under the current draw. The signal output reports state of charge. An empty or unwired monitor shows no bank instead of an old reading. If runtime is blank, apply a stable load and check that the monitor can see the bank on its front circuit.

Use the SCADA Linker, Transmitter or existing Console for the same live equipment readings. An authorized SCADA or Console command can isolate or enable an advanced battery while local thermal, current and worker-lock protections remain in force. ComputerCraft exposes the readings via the optional `eln` peripheral. The Grid Map marks named storage devices and the Thermal Camera reads the banks' actual thermal loads.

## Permanent-magnet wind generation

Place the mast with sky exposure and clearance around the rotor. Higher, unobstructed sites receive stronger wind. Nearby upwind permanent-magnet turbines reduce the effective wind, so leave room between rotors. Connect a rated 48 V circuit to a base terminal and use the wrench to turn the terminal orientation. Use the SCADA Linker to monitor electrical power, terminal voltage, wind, rotor speed, blade pitch and winding temperature. Feathering limits output during strong wind. An installed worker padlock blocks a remote close.

Use a large official panel and an MPPT charge controller to charge a 48 V managed battery. Connect both PV wires to the panel terminals and both battery wires to the charge terminals. Select voltage and current limits for the connected chemistry. The controller starts at a 5 A current limit. SCADA reports measured PV voltage, input and charging power, conversion loss and controller state.

## Diesel backup

Fuel a diesel set with diesel or a compatible registered diesel blend. In Auto, match its wireless start channel to a 400 V ATS, or feed the left signal terminal with native signal cable. The front is the power terminal and the right is the running signal. The engine consumes fuel while cranking, ramps to voltage, supplies the load and cools down after the ATS withdraws its request. Wire utility and generator to separate ATS inputs of the same rating. Padlock the generator before work. Check the menu for empty fuel, overload and reverse-power faults.

Battery charging mode dedicates the front and the rear floor terminal to the positive and negative terminals of a 400 V managed container. It starts when the connected bank is low and stands by after charging. Use the rear terminal on the last block of the engine cabinet. In this mode keep utility and other active sources away from the charging circuit.

## Solar inverters and string protection

Use a grid-tie unit to feed an energized bus at its selected voltage. Wire the differential PV pair to the left and rear input terminals. Connect the grid or isolated output at the right. Keep each PV string below 600 V open-circuit, including cold-weather rise. The grid-tie waits for a stable utility reference, then backs off as voltage rises. The off-grid unit forms an isolated 230 V load circuit, and its short DC link can only store enough energy to smooth solver steps.

Use the 230 V managed hybrid with a 48 V bank, or the 400 V hybrid with a 400 V container. Floor units use PV positive at lower left, PV return at the lower rear, grid at the lower front and load at lower right. The upper block carries bank positive on the left and bank negative on the right. The wall unit puts PV positive and load on the upper left and right, utility on the upper front top edge, and bank positive and negative on the bottom and top edges of its lower front face. Its PV return is on the lower left toward the mounting wall. The cabinet waits for a stable supply before returning to the grid. Its separate battery and load circuits carry only protected, accounted work.

A String Combiner Box protects three positive PV wires independently. Keep their negative returns on a compatible return bus. The Recombiner takes two inputs at its left block and two at the right extension. The output is on the front of the left block. A dark breaker lamp and lowered handle indicate an open circuit. Correct overload or reverse feeding before resetting a tripped string with an empty hand. SCADA shows each string's current and trip status. Use the field multimeter or Thermal Camera to diagnose an output that sags under load.

Backup mode keeps the managed bank available during normal service. Self-use prioritizes the DC bus until it needs utility assistance. Off-grid mode keeps utility isolated. Export PV mode can feed the utility from active solar once a live bus is stable. Stored battery energy stays available for the isolated load when utility fails. The verified 230 V installation puts the turbine and managed battery on the hybrid’s 48 V side. Use a separate one-way converter to step the diesel’s 400 V output down to 230 V before it reaches the ATS backup input. Both ATS inputs must match the 230 V utility class. Use SCADA to compare PV production, battery input and output, generator fuel and transfer state during a simulated outage.

## Industrial distribution

Mount the Breaker Box and Sub-Main Board against a vertical wall. Mount the Sub-Main Cabinet or Main Distribution Board on the floor and leave the block above clear. From the front, the feeder is on the left and way 1 is on the right. On a wall unit, way 2 exits above and way 3 below along the wall plane. On a floor cabinet, way 2 leaves the front, way 3 leaves the back and, on the Main Distribution Board, way 4 leaves the upper right. Use a cable kit or AWG spool through the ordinary placement preview.

Open the menu and choose an incomer or way to view its measured voltage, current and rating. Open the circuit before adjusting its protection or adding a load that still needs configuration. Isolate the incomer and remove its supply before changing service voltage. Select a way to name it or set its open and close hours on the Minecraft clock. A tripped breaker takes a local reset. A padlock isolates the board. Once the last worker removes a lock, deliberately close the incomer to return it to service. SCADA can switch authorized healthy circuits through the existing monitor or console. For ComputerCraft writes, use the existing Grid Control Console and grant the computer the addressed circuit. Direct peripherals report measurements.

Place Enclosed Copper Busway sections face to face to form straight runs, corners and junctions. Use the modular transformer’s compatible sockets or the cabinet's accessible side entries. The busway accepts paid AWG at floor-edge terminations. Brush neighboring runs with different colors when they must stay isolated. Protect the duct at or below 125 A, and choose a lower breaker rating when the attached cable requires it. The Thermal Camera reports conductor heat and SCADA reports the bar's actual current and voltage.

An enclosed duct can meet each upper battery terminal on a floor hybrid inverter. Mount the industrial container at the same height as those terminals. Run two separate duct paths to the corresponding container posts. Keep the positive and return ducts apart or use different colors. For an AWG route, support the approach at the terminal edge and confirm the live connection before putting the bank in service.

Use the existing eight-core AWG stock for separate low-current control or branch circuits. Choose four-core 8/3, 6/3 or 4/3 for the higher-current feeder options. Match each conductor's existing color at compatible taps and use the placement preview to check each routing surface and crossing. A junction is intentional when the route meets a compatible conductor at the selected connection point.

A modular transformer can regulate its secondary with **Tap control: Automatic**. The tap changes at most once every five simulation seconds outside the regulation band. Inspect the oil temperature and each active winding with SCADA. A unit at the tap limit needs a suitable nameplate setting or a lighter load. After protection trips, correct the network condition and use a local reset.

In the 400 V test yard, the ATS and industrial cabinet feed an overhead line through the modular transformer's primary and secondary. Separate one-way boost converters allow the low-voltage wind and steam turbines to feed the same receiving bay while the cabinet way is open. Set their targets below the normal 400 V supply and select windings, cable and protection for the source current and converted voltage. Mount long overhead spans where the direct path between their insulators clears the other equipment. Check the current on the open way and on each source branch before returning to normal service.
