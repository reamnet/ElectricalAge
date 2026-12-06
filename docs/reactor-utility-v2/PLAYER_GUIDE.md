# Reactor and Utility Refinement V2

## Reactor operation

Use the [existing plant setup](../nuclear/PLAYER_GUIDE.md#build-and-operate-a-plant) for the coolant feed, steam line, relief, turbine and electrical load. Start moves one assembly from the input slot into the internal paid reserve. That assembly is still in use until its work reaches zero and it yields a spent assembly.

At rated output a fresh assembly lasts 90 minutes at 20 ticks per second. Half output gives about 180 minutes and quarter output about 360 minutes. A full stack of 64 supplies 96 hours at rated output with continuous coolant and usable spent capacity. The server setting `nuclear.reactorFuelDurationTicks` in `config/eln-synced.toml` defaults to `108000` and accepts 1–2,160,000 game ticks. It applies when an assembly enters the reserve. Already loaded assemblies keep their exact paid work and original capacity, including partially used assemblies from existing saves.

**Auto Refuel** defaults to ON in Auto mode and OFF in Manual mode. Set each preference on the **Fuel** tab. After one authorized Start, Auto Refuel deposits one spent assembly per completed cycle and loads the next available fresh assembly. An empty input is allowed while the active assembly finishes. The board then shows **Waiting for fuel**. **Waiting for spent output** means the output slot needs space. With Auto Refuel armed, the reactor resumes after the interruption clears and any coolant requirement is met. With Auto Refuel OFF, each completed charge requires a new Start. A live low-coolant protection trip requires deliberate reset and restart.

The **Fuel** tab shows the internal charge percentage and paid work, fresh count, spent count and capacity, loading and extraction settings, measured work consumption, completed cycles, last successful automatic load, and the last stop reason. Estimates use recent paid work at the measured fraction of rated output. Supply time includes the available fresh stack at that same fraction. A dash means the reactor is idle or the server has too little production history to estimate runtime. Read-only reactor monitoring is available through the existing authorized SCADA link.

In Manual, **Load held assembly** moves one assembly from the operator's main hand into the reactor. **Take spent assembly** moves one spent assembly into the operator's inventory. The existing fuel and waste authorization switches also apply to these actions. Rods shows the actual bank positions alongside their targets. Use the master control to adjust the banks together. Auto shows whether the board is positioning the banks, tracking demand, limited by water or steam pressure, or holding at zero demand.

The board shows the server's operating mode. Open **Hazards** for the effective sandbox settings and current fictional stage. The Overview and Auto tabs mark the selected mode with a check and grey out its button. **Alarms** lists active warnings separately from reset blockers. Overview shows whether Start is available, while the operating mode indicator shows a protection trip, an AZ-5 latch or permanent damage.

**History** keeps the eight latest server-timestamped groups of alarm changes. The `+` and `−` columns mark alarms raised and cleared. Acknowledge changes how active alarms are displayed. Stop cancels operating permission. AZ-5 and latched protection faults also require an eligible Fault Reset. Press Start again to resume the remaining paid charge. A chunk reload or server restart preserves the selected mode, charge, inventories and refuel settings and requires a new Start.

## Linked equipment

Open **Equip.**, choose Water valve, Pump, Steam valve or Turbine, and press **Link**. Use a SCADA Linker on the corresponding installed fitting or device within 30 seconds. Link commissioning requires the board installer and reactor operator permissions. The board verifies the installed equipment identity and the native pipe path when operating it.

Use the slider or the plus and minus buttons. A two-position valve uses the buttons for fully open and fully closed. The requested setting belongs to the destination equipment, and the measured readout shows opening or drive and, where available, power. Pump power measures input. Turbine power measures electrical or shaft output according to the linked turbine. A connected signal or pressure regulator retains control. The steam turbine's controls use its existing throttle and governor. Adjusting the throttle affects real steam admission and output under the connected electrical or shaft load.

**Native automatic** commissions pumps and water valves to keep the feed available during generation and residual cooldown. While idle it refills below 75% and pauses at 95%. It fully opens the linked ordinary steam valve and returns the turbine to full available throttle with its native governor. Automatic writes require the commissioning operator to be online in the same level and authorized at the reactor and equipment. Unlink or set a manual value to leave automatic operation. Set the equipment locally to resume control after unlinking. Pressure and safety valves keep their existing independent functions.

**Load bank** controls a Programmable Load Bank connected to the linked electrical turbine's output. Set its nominal voltage and maximum test load in the bank's native menu before linking. The board adjusts a share of that commissioned load. In automatic mode it follows the reactor's measured generation setting. The bank still applies its own voltage, temperature and wired inhibit conditions. Read actual watts on Equip.

## Reactor Fluid Control Module

Craft one module on a crafting table. The recipe uses three Alloy Plates, one Glass Pane, two Redstone Dust, two Iron Plates and one Reactor Control Console.

```text
P G P
R C R
I P I
```

Place the cabinet with its face toward you. Fit a **Pipe Throttle Valve** or **Control Valve** in each native line. Leave the control valve's signal input unwired if the module should drive it. Use the water and steam channels independently. Pressure and safety valves retain their own controls.

1. Open the module by clicking its upper face or sneak-use it with an empty hand. In **Local**, choose **Link valve** under Water In. Touch the installed inlet valve with a SCADA Linker within 30 seconds and 64 blocks. Repeat for Steam Out.
2. Click the inlet and outlet switches on the front of the cabinet to toggle them independently. The front minus and plus areas adjust the preset by five points. The GUI sets the preset from 0 to 100%. **CLOSED** commands 0% while keeping the preset for the next **OPEN**.
3. The displays use native valve flow in grams per second. Water In reports liquid-water mass flow through its valve. Steam Out reports water-vapour mass flow through its valve. Each shows the measured magnitude. **Req** is the commanded opening after applying the switch. **Actual** is the opening at the actuator. A wired control input can take over the actual opening. Green means open, red means closed, and amber means unavailable, disconnected, or externally controlled.
4. To operate it from the Advanced Reactor Control Board, select **Remote** on the module. Open **Fluid controls** on the bound board and select **Link module**, then touch the module with the SCADA Linker. The board checks that each valve belongs to the corresponding reactor fluid circuit. Readings remain visible in Local while the module rejects board commands. The module installer or a gamemaster selects Local or Remote. The board installer with reactor and module authorization can commission the remote link.
5. Install additional modules for other valve pairs and use them locally or link a board to each. Each module stores its own valve identities, presets, switch positions and control mode. Collect any authorized module with the existing SCADA Linker and transfer it to a SCADA Monitor for read-only position, flow, availability, connection, mode and alarm readings.

The existing **Equip.** commands and hardwired signals can also change valve positions. Give one control system responsibility for each valve during normal operation, and use **Req** and **Actual** to identify an override. Selecting a control mode or loading a saved world leaves the valves at their native settings.

## Optional fictional meltdown sandbox

Use a disposable world for destructive gameplay. Edit the existing tables in the dedicated server's `config/eln-synced.toml` and restart. For a local world use the game's `config/eln-synced.toml`. These are the default values.

```toml
[nuclear.hazards]
enabled = false
failureMarkers = false
intervalTicks = 20
pointCap = 1000
radiusCap = 8

[nuclear.hazards.sandbox]
enabled = false
reactorDamage = false
instability = false
meltdown = false
blastEffects = false
blockDamageLimit = 0
destroyHousing = false
debrisCount = 0
contaminationTicks = 0
entityDamage = 0
```

Set `nuclear.hazards.enabled` and `nuclear.hazards.sandbox.enabled` to `true` for Manual Sandbox. In this mode low water warns while allowing paid operation. The board pauses its commissioned automatic equipment adjustments until you leave Manual Sandbox. Auto continues to use its protections. With the sandbox disabled, Manual also uses the ordinary protections. AZ-5, deliberate Stop, spent capacity, ownership and the paid fuel ledger apply in every mode.

Set `instability` to `true` to make the fictional event control available. An authorized operator selects **Manual**, opens **Hazards**, then presses **Arm instability**. The event advances from Normal through Instability Warning, Escalating Damage, Critical Instability, Meltdown and Terminal Destruction. Intensity starts at 25%. Adjust it from 0% to 100%. Zero pauses the game clock before Meltdown. The sequence uses its own saved game clock, so a reactor can be stopped, out of fuel or in AZ-5 while an armed event continues. Removing the chassis or disabling the sandbox prevents further progression. Chunk eviction suspends the clock until the reactor is loaded again.

Enable `reactorDamage` for persistent visible wear. Enable `meltdown` as well to permit the last two stages and permanently fail the chassis. The Hazards page shows effective settings, current stage, percent complete and damage. During progression the chassis and board give warning cues with red lamps, steam, smoke and escalating alarm sounds. A terminal event leaves a failed chassis as salvageable remains. Pause the event before using Fault Reset on recoverable chassis damage. The other reset requirements still apply.

- `blastEffects = true` adds an explosion particle burst and sound. The burst has no fire or blast knockback.
- `blockDamageLimit` accepts 0–8. Only loaded blocks tagged `eln:nuclear_sandbox_breakable` can be removed without drops in the bounded three-block search. The tag starts with glass, glass panes and tinted glass.
- `destroyHousing = true` removes the chassis roof and leaves the lower failed structure. Terrain and roof removal require the placing owner nearby with build permission and allowed NeoForge break checks.
- `debrisCount` accepts 0–8 pieces per event. Collect Fictional Reactor Debris and put it in a Waste Locker. Break and replace the failed chassis to recommission the reactor. Dismantling returns the recoverable reactor inventory once. The failed kit cannot be recovered.
- `contaminationTicks` accepts 0–12,000 game ticks. A temporary zone stays within the configured `radiusCap` (maximum 8) and expires in game time. It uses the existing dosimeter, exposure and protective equipment. Use a Waste Locker for the picked-up debris.
- `entityDamage` accepts 0–8 damage points and applies once to up to 32 nearby living entities within four blocks. An entity that takes damage receives a short Weakness effect.

Gamemasters can inspect effective settings with `/eln reactorSandbox status` and a loaded reactor's stage and terminal receipt with `/eln reactorSandbox status <x> <y> <z>`. Use `/eln reactorSandbox exposure <x> <y> <z>` to see the existing dosimeter sample at a loaded position. To clean a zone before expiration, use `/eln reactorSandbox clearMarker <identity>` with the reported identity. Cleanup leaves the failed chassis and its one-time event receipt. The separate `failureMarkers` setting continues to govern the legacy marker mechanic for ordinary failures.

## Pole-mounted Fault Indicator

Craft the indicator from an Iron Plate, Redstone Lamp and Electrical Probe Chip. On an existing compatible overhead distribution pole, select **Service L1**, **Service L2** or **Service 240 V** in the pole's menu. Use the item on the pole. The selected circuit and clicked side determine what it monitors and how it mounts. Each pole holds one indicator. The indicator observes current through existing overhead spans on that conductor. The pole's native links and terminals continue to carry power.

Open the pole's **Fault indicator** page for the measured circuit, voltage and latched peak fault reading. A newly detected fault flashes, a manual acknowledgement steadies the lamp, and Reset clears its memory once pickup has passed. A dead circuit reports **De-energized**. The installer or a gamemaster can acknowledge, reset or remove it. Removing a paid indicator returns one item. Label the pole with the existing Label Gun and collect it with the SCADA Linker to read its circuit, voltage and alarm in the Monitor. The corresponding read-only fields also use the existing ComputerCraft SCADA telemetry adapter.

Already placed standalone Fault Indicator Poles keep their existing identity and behavior. Obtain the attachable item through its new recipe, or craft it from a recovered standalone pole kit. To retain an installed legacy pole's links, leave it in place and mount a new indicator elsewhere on the same supported circuit.
