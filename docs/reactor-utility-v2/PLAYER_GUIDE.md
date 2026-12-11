# Reactor and Utility Refinement V2

## Survival fuel progression

1. Mine Uranium Ore or Deepslate Uranium Ore with an iron-tier pickaxe or better. Run the raw ore through a powered Electrical Age Macerator. The alternative crafting recipe uses Tungsten Dust, an Amethyst Shard and Redstone Dust. Each path produces Grade 1 concentrate.
2. For higher grades, craft the Nuclear Centrifuge from five Alloy Plates, two Redstone Dust, an Advanced Machine Block and an Advanced Electrical Motor. Supply 230 V and switch it on. One pass upgrades Grade 1 to Grade 2. Put that output through again to obtain Grade 3.
3. Craft one Alloy Plate with one Iron Nugget for two rod blanks. Form one rod from a blank and concentrate of the desired grade. Use either the crafting grid or a powered 230 V Nuclear Rod Former. The former uses six Alloy Plates, an Advanced Machine Block, an Advanced Electrical Motor and one Redstone Dust.
4. Craft two rods of the same grade with an Alloy Plate between them. All three assemblies fit the same housing. Inspect the grade in the item tooltip before loading.

JEI lists the inputs for the crafting table and the powered recipes for the Macerator, Centrifuge and Rod Former. Hoppers can feed the processing inputs and take finished outputs. Send Grade 2 concentrate back through the Centrifuge for Grade 3. At the reactor, point an input hopper into the blue fuel hatch and use a hopper on the output to send spent assemblies to a chest or Waste Locker. Different grades occupy separate stacks. A hopper can queue these stacks and feed the next grade when the reactor's input slot empties.

Click the Rod Former's solid frame to open its inventory. If a processor stays idle, check its switch, the 230 V feed, the input item grades, and clearance in the output slot. The centrifuge needs its Grade 2 output moved back into the input for the second pass.

## Industrial plant

Use the 400 V Reactor Feed Pump, short Large Alloy Pipe runs and the 400 V Industrial Steam Turbine. The new turbine is rated at 64 kW with its native governor and a matched load. The feed pump uses up to 1.6 kW at nominal voltage. Power its initial water fill from a separate source. Fit a 12 bar pipe relief valve and leave the water and steam channels open before starting. The turbine's built-in 14 bar relief protects the inlet during a pressure surge. The turbine meter shows when it vents, and the board reports a steam limit.

Use a **230 V Pipe Bender** to make the Large Alloy Pipe run. Feed it Alloy Plates and select **XL** with the **Light** wall. Existing Large Alloy Pipe kits keep their material and convert to the equivalent setting when carried.

| Fuel grade | Small-plant thermal rating | Industrial thermal rating |
| --- | ---: | ---: |
| 1 | 40 kW | 200 kW |
| 2 | 80 kW | 400 kW |
| 3 | 120 kW | 600 kW |

The 48 V and 230 V Steam Turbines retain their 1 kW and 4 kW ratings. On the compact plant, the reactor's steam outlet has a 20 bar backup relief. It vents excess vapor into the atmosphere. Fit the normal 12 bar pipe relief for the working steam line. A compatible industrial steam train selects the higher rating when a fresh assembly loads. A charge that was already loaded retains its original rating and remaining energy after an upgrade. Use the board's rated thermal reading to confirm the selected profile.

Start with a Programmable Load Bank at 400 V. The dedicated test used 15 kW for Grade 1, 30 kW for Grade 2 and 45 kW for Grade 3 as load settings. Increase the load in steps while watching electrical watts and voltage. Use the turbine's nameplate and measured current to size conductors and breakers. A full 64 kW at 400 V is 160 A. A smaller load can reach its setpoint before the reactor reaches full thermal power. [Measured plant balance](../aps/BALANCE.md#industrial-reactor-generation)

## Advanced Reactor Control Board

### Main Console

The **Advanced Reactor Main Console** extends the compact board with a power wing and a services wing. It occupies five blocks across and two blocks high. One kit places the ten cells. Craft it with an Advanced Reactor Control Board, two Advanced Machine Blocks, two Alloy Plates, one Glass Pane, two Iron Plates and one Redstone Dust.

```text
P G P
A B A
I R I
```

Sneak-use the new kit on a reactor housing or hatch to store its address. Place it on the middle of five solid floor blocks with the full space above clear. Face the middle of the installation from the side where you want to operate it. The preview shows the footprint. Click either wing's panel, the center face, or the **SCREEN** key to open it. The complete installation uses one owner and one reactor link. Breaking an owned section dismantles the console and refunds one kit in Survival. An unloaded section pauses access until the console is available again. Use the kit's usual sneak-use binding on an installed face to relink it.

The existing three-wide board keeps its own footprint, saved link and recipe. It can monitor the same reactor from another location. Crafting the upgrade uses a board item. Bind the resulting kit to the desired reactor before placement.

The Main Console opens on **Dashboard** when the GUI viewport is at least 426 × 236 logical pixels. At higher GUI scales with less room it opens the compact pages. Reduce Minecraft's GUI Scale to recover the full dashboard. The dashboard has three columns and a permanent operation bar.

| Dashboard area | Readings and controls |
| --- | --- |
| Power and fuel | Requested, actual and rated heat; gross turbine, net plant and linked load watts; grade, fuel percentage, assembly runtime, queued assemblies, spent space, cycles and automatic refueling. Load a held assembly, take spent fuel, and switch refueling, feeding or extraction. A dash indicates an unavailable measurement. |
| Rods and output | The teal bars and **Act** values show measured insertion. The amber marks and **Cmd** sliders show the bank targets. Manual enables bank and master adjustment and Hold. Auto enables the demand slider. The shared output limit applies in both modes. |
| Fluids and protection | Water reserve and intake, steam outflow, and linked module mode and openings. The two valve buttons use the cabinet's remembered presets and require a ready, authorized Remote module. Read the active alarm count and reset state, acknowledge alarms, reset an eligible fault, or test the lamps. With the sandbox enabled, read the event stage, progress, wear, meltdown and blast settings. Overdrive and its intensity control appear here, with more effect details on **Hazards**. |
| Operation bar | Start, Stop, Manual, Auto and AZ-5 stay together. The status line shows the first current interlock or output limit. The line above shows the last stop. Hover for the full reason and server command feedback. A trip needs Fault reset when eligible and then a separate Start. |

The secondary tabs give the full limit and alarm lists, extended fuel estimates, equipment linking, full valve readouts, hazard settings and history. The physical power wing meters requested heat, actual heat, attributable net electricity and linked load. The services wing meters water reserve and intake and reports steam activity, alarms or event progress.

#### Physical control wings

Stand in front of the cabinet and use the engraved cap. The center desk retains reactor Start, Stop, mode, rods, demand, limit and safety controls. The two upper screens and the center **SCREEN** key open the dashboard. Open **Wing controls** on the Dashboard for a clickable copy of the two lower wings and their live settings. **Plant overview** returns to the main readings. **Fluids** still handles commissioning and precise valve or equipment adjustments.

| Row from the top | Left wing | Right wing |
| --- | --- | --- |
| 1 | **Water Open** and **Water Close** switch the water inlet. | **Pump −5%** and **Pump +5%** change the commissioned pump speed. |
| 2 | **Water −5%** and **Water +5%** adjust the water setting. | **Turbine −5%** and **Turbine +5%** change the commissioned turbine throttle. |
| 3 | **Steam Open** and **Steam Close** switch the steam outlet. | **Load −5%** and **Load +5%** change the Programmable Load Bank request as a percentage of its commissioned ceiling. |
| 4 | **Steam −5%** and **Steam +5%** adjust the steam setting. | **Equip. Auto** hands the available pump, turbine and load to board automation. **Equip. Manual** releases them at their current settings. |
| 5 | **Load Fuel** transfers one held assembly to the reserve. **Take Spent** transfers one spent assembly to your inventory when extraction is enabled. | **Arm Event** starts or resumes the fictional sandbox event at 25% intensity. **Pause Event** stops progression while the stage still permits a pause. |
| 6 | **Auto Refuel** toggles refueling for the selected reactor mode. **Spent Extract** toggles the reactor's extraction permission. | **Event −5%** and **Event +5%** change the armed event's intensity. |

The blue water and copper steam buttons use an authorized linked module in **Remote**. Closing one valve preserves its own preset. Adjust that preset while closed, then reopen to apply it. With no module linked, the wing controls separately commissioned native inlet and outlet valves. Direct Open and Close use 100% and 0%. A native two-position valve accepts only the switches. The five-point keys clamp to 0–100%. The bottom strips show commanded and actual percentages for water, steam, pump, turbine and load. A dash indicates an unavailable measurement.

The grey equipment keys require commissioned, connected equipment and permission at the equipment itself. A setting adjustment puts that device under manual board control. Equipment Auto and Manual apply to the available pump, turbine and load independently of the reactor's mode. A wired signal or native regulator keeps its existing authority. In Manual Sandbox, automatic equipment management is blocked. The amber event group requires the server's sandbox and instability options. Select Manual Sandbox before arming. Lowering intensity from 5% to 0% pauses the event when the stage allows it. The red guarded **AZ-5** remains on the center desk.

Selected keys have a lit indicator. An accepted click depresses the cap and flashes its lamp. Dimmed caps indicate unavailable actions. A rejected physical click reports its reason above the hotbar. The Dashboard also shows disabled reasons on hover. Existing Main Consoles gain the controls in place and keep their links.

### Compact board and detail pages

The board uses three solid floor blocks and a two-block-high, three-block-wide space. Sneak-use its kit on the reactor housing or a hatch to copy the address before placing it. Press **SCREEN** or use the face away from a button to open the menu. **Linked reactor at** and its coordinates confirm the address. **Unlinked** calls for binding. A stored but unavailable address can indicate range, a different level, or an unloaded or missing reactor. Access appears in the upper right. Read-only viewers can inspect every tab.

| Physical section | What it tells you |
| --- | --- |
| **Operations** | **HEAT** and **REQ** needles show measured and requested heat as fractions of rated heat. The display shows operating state and gross turbine electricity. **AUTO**, **RUN** and **LINK** are independent. **LOAD** and **EXTRACT** toggle the fuel and spent-assembly gates. |
| **Rod insertion** | The four scales show actual bank positions. The master scale shows their mean. Use bank or master buttons for 10-point steps. **MOVE** indicates travel toward a target. **HOLD** copies the actual insertion into the commanded setting. |
| **Protection** | The right display shows the active grade, fuel percentage and water reserve or spent blockage. **WATER**, **STEAM**, **FUEL** and **SPACE** indicate water readiness, steam flow, fuel availability and spent capacity. **EVENT** flashes while Overdrive is active. **TRIP** indicates a latch and **RST OK** indicates fault-reset eligibility. The brass rails mark **AZ-5**. |

| Menu tab | Use it to |
| --- | --- |
| **Overview** | Check link, access, running state, selected mode, active grade, heat and turbine output. Check water, steam, fuel, spent space, alarms, sandbox and reset status at a glance. Read **Last stop** and **Status** before using Start, Stop, Manual or Auto. |
| **Rods** | Compare **Act** (actual insertion) and **Cmd** (commanded insertion) by bank. The teal bar shows actual insertion and the amber tick shows the target. Adjust the master, hold the rods, or set the Manual rear redstone signal. The Overdrive shortcut appears when the sandbox is available or an event is retained. |
| **Power** | Compare requested, actual and rated heat with gross turbine, net plant, and the linked load-bank measurement. Read the active limits beside the power readings. Set Auto demand and the shared output ceiling here. |
| **Fuel** | Check the active assembly, remaining paid work, fuel and spent capacity, Auto Refuel state, estimated assembly and supply runtime and completed cycles. Load a held assembly, take spent fuel, or change the loading, extraction and Auto Refuel switches. |
| **Fluids** | **Reactor circuit** shows the pipe connections, water reserve and minimum, measured intake and steam outflow, shell temperature and both pressure readings. **Fluid module** shows the paired cabinet and its requested and actual valve positions. **Equipment** commissions and controls individual devices. |
| **Alarms** | Review active and acknowledged alarms, the last stop, reset eligibility and individual blockers. Use Acknowledge, Fault reset or Lamp test. |
| **Hazards** | Check the optional sandbox, event stage, progression, intensity, chassis damage and each enabled effect. Arm or disarm Overdrive when eligible. |
| **History** | Read up to eight alarm changes with game ticks, lifetime paid work and current stability. |

The active tab has a teal outline. The selected operating mode has a check and its button is inactive. Hover over a disabled command for its reason. The red **AZ-5** button stays in the same position on each tab.

## Reactor operation

The [original plant setup](../nuclear/PLAYER_GUIDE.md#connect-water-and-steam) shows the coolant and steam port locations. Start moves one assembly from the input slot into the internal paid reserve. That assembly is still in use until its work reaches zero and it yields a spent assembly.

At rated output a fresh assembly lasts 90 minutes at 20 ticks per second. Half output gives about 180 minutes and quarter output about 360 minutes. A full stack of 64 supplies 96 hours at rated output with continuous coolant and usable spent capacity. The server setting `nuclear.reactorFuelDurationTicks` in `config/eln-synced.toml` defaults to `108000` and accepts 1–2,160,000 game ticks. It applies when an assembly enters the reserve. Already loaded assemblies keep their exact paid work and original capacity, including partially used assemblies from existing saves.

**Auto Refuel** defaults to ON in Auto mode and OFF in Manual mode. Set each preference on the **Fuel** tab. After one authorized Start, Auto Refuel deposits one spent assembly per completed cycle and loads the next available fresh assembly. An empty input is allowed while the active assembly finishes. The board then shows **Waiting for fuel**. **Waiting for spent output** means the output slot needs space. With Auto Refuel armed, the reactor resumes after the interruption clears and any coolant requirement is met. With Auto Refuel OFF, each completed charge requires a new Start. A live low-coolant protection trip requires deliberate reset and restart.

Fuel estimates use recent paid work at the measured fraction of rated output. Supply time includes the available fresh stack at that same fraction. A dash means the reactor is idle or the server has too little production history to estimate runtime. Read-only reactor monitoring is available through the existing authorized SCADA link.

In **Manual**, move the master control toward 0% insertion to increase output. Moving it toward 100% insertion reduces output. The four banks on **Rods** let you adjust each command independently and see each actual position. The **Hold** control copies actual positions into the targets. **Auto** uses its own saved demand and adjusts the banks automatically. The output ceiling applies in both modes.

**Load held assembly** moves one assembly from your main hand into the reactor. **Take spent assembly** moves one spent assembly into your inventory. The fuel and waste authorization switches also govern these actions.

If **Heat transfer** appears on **Power**, check the steam path and electrical load. Protected industrial operation reduces fuel use while the hottest part of the reactor exceeds its operating range, and resumes as it sheds heat. A dash in the turbine or net readout means the server cannot attribute that measurement to this reactor. Use individual equipment meters for shared steam systems or shaft generators. **Linked load** requires a linked and connected Programmable Load Bank. While stopped, independently powered feed equipment can make net plant power negative.

If Start is unavailable, read **Status** and **Last stop** on Overview, then check **Alarms** for interlocks. Acknowledging marks alarms as seen and leaves the fault latch set. Stop cancels operating permission. AZ-5 and latched protection faults require an eligible Fault reset. Press Start again to resume the remaining paid charge. A chunk reload or server restart preserves the selected mode, charge, inventories and refuel settings and requires a new Start.

## Linked equipment

Open **Fluids → Equipment**, choose Water in, Pump, Steam out, Turbine or Load bank, and press **Link**. Use a SCADA Linker on the corresponding installed fitting or device within 30 seconds. Link commissioning requires the board installer and reactor operator permissions. The board verifies the installed equipment identity and the native pipe path when operating it.

Use the slider or the plus and minus buttons. A two-position valve uses the buttons for fully open and fully closed. The requested setting belongs to the destination equipment, and the measured readout shows opening or drive and, where available, power. Pump power measures input. Turbine power measures electrical or shaft output according to the linked turbine. A connected signal or pressure regulator retains control. The steam turbine's controls use its existing throttle and governor. Adjusting the throttle affects real steam admission and output under the connected electrical or shaft load.

**Native automatic** commissions pumps and water valves to keep the feed available during generation and residual cooldown. While idle it refills below 75% and pauses at 95%. It fully opens the linked ordinary steam valve and returns the turbine to full available throttle with its native governor. Automatic writes require the commissioning operator to be online in the same level and authorized at the reactor and equipment. Unlink or set a manual value to leave automatic operation. Set the equipment locally to resume control after unlinking. Pressure and safety valves keep their existing independent functions.

**Load bank** controls a Programmable Load Bank connected to the linked electrical turbine's output. Set its nominal voltage and maximum test load in the bank's native menu before linking. The board adjusts a share of that commissioned load. In automatic mode it follows the reactor's measured generation setting. The bank still applies its own voltage, temperature and wired inhibit conditions. Read its measured watts in **Equipment** or **Power**.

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
4. To operate it from the Advanced Reactor Control Board, select **Remote** on the module. Open **Fluids → Fluid module** on the bound board and select **Link module**, then touch the module with the SCADA Linker. The board checks that each valve belongs to the corresponding reactor fluid circuit. Readings remain visible in Local while the module rejects board commands. The module installer or a gamemaster selects Local or Remote. The board installer with reactor and module authorization can commission the remote link.
5. Install additional modules for other valve pairs and use them locally or link a board to each. Each module stores its own valve identities, presets, switch positions and control mode. Collect any authorized module with the existing SCADA Linker and transfer it to a SCADA Monitor for read-only position, flow, availability, connection, mode and alarm readings.

The **Equipment** commands and hardwired signals can also change valve positions. Give one control system responsibility for each valve during normal operation, and use **Req** and **Actual** to identify an override. Selecting a control mode or loading a saved world leaves the valves at their native settings.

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
blastVisualRadius = 3
blockDamageLimit = 0
destroyHousing = false
debrisCount = 0
contaminationTicks = 0
entityDamage = 0
```

Set `nuclear.hazards.enabled` and `nuclear.hazards.sandbox.enabled` to `true` for Manual Sandbox. In this mode low water warns while allowing paid operation. The board pauses its commissioned automatic equipment adjustments until you leave Manual Sandbox. Auto continues to use its protections. With the sandbox disabled, Manual also uses the ordinary protections. AZ-5, deliberate Stop, spent capacity, ownership and the paid fuel ledger apply in every mode.

Set `instability` to `true` to make **Sandbox Overdrive** available. Select **Manual** on **Overview** and press **Sandbox Overdrive** on **Rods** or **Hazards**. The button arms the event at 25% intensity. Press **Disarm Overdrive** to pause the event before Meltdown, or adjust the intensity on **Hazards**. The event advances from Normal through Instability Warning, Escalating Damage, Critical Instability, Meltdown and Terminal Destruction. The sequence uses its own saved game clock, so a reactor can be stopped, out of fuel or in AZ-5 while an armed event continues. Removing the chassis or disabling the sandbox prevents further progression. Chunk eviction suspends the clock until the reactor is loaded again.

Enable `reactorDamage` for persistent visible wear. Enable `meltdown` as well to permit the last two stages and permanently fail the chassis. The Hazards page shows effective settings, current stage, percent complete and damage. During progression the chassis and board give warning cues with red lamps, steam, smoke and escalating alarm sounds. A terminal event leaves a failed chassis as salvageable remains. Pause the event before using Fault Reset on recoverable chassis damage. The other reset requirements still apply.

This disposable-world setup enables the full sequence, caps decoration loss at two blocks, and lets a contamination zone expire after two minutes at 20 TPS. Edit the existing tables in place.

```toml
[nuclear.hazards]
enabled = true
failureMarkers = false
intervalTicks = 20
pointCap = 1000
radiusCap = 8

[nuclear.hazards.sandbox]
enabled = true
reactorDamage = true
instability = true
meltdown = true
blastEffects = true
blastVisualRadius = 3
blockDamageLimit = 2
destroyHousing = true
debrisCount = 4
contaminationTicks = 2400
entityDamage = 2
```

- `blastEffects = true` adds Minecraft's explosion presentation, smoke and sound. `blastVisualRadius` accepts 1–4 blocks. Block and entity effects use the settings below.
- `blockDamageLimit` accepts 0–8. Only loaded blocks tagged `eln:nuclear_sandbox_breakable` can be removed without drops in the bounded three-block search. The tag starts with glass, glass panes and tinted glass.
- `destroyHousing = true` removes the chassis roof and leaves the lower failed structure. Terrain and roof removal require the placing owner nearby with build permission and allowed NeoForge break checks.
- `debrisCount` accepts 0–8 pieces per event. Collect Fictional Reactor Debris and put it in a Waste Locker. Break and replace the failed chassis to recommission the reactor. Dismantling returns the recoverable reactor inventory once. The failed kit cannot be recovered.
- `contaminationTicks` accepts 0–12,000 game ticks. A temporary zone stays within `radiusCap` (maximum 8) and expires in game time. For early cleanup, the reactor owner can wear a Protective Vest and sneak-use a Dosimeter on the failed controller at the lower center of the front face. Leave room to reach it when installing surrounding equipment. Use a Waste Locker for debris left at the site.
- `entityDamage` accepts 0–8 damage points and applies once to up to 32 nearby living entities within four blocks. An entity that takes damage receives a short Weakness effect.

Gamemasters can inspect effective settings with `/eln reactorSandbox status` and a loaded reactor's stage and terminal receipt with `/eln reactorSandbox status <x> <y> <z>`. Use `/eln reactorSandbox exposure <x> <y> <z>` to see the existing dosimeter sample at a loaded position. To clean a zone before expiration, use `/eln reactorSandbox clearMarker <identity>` with the reported identity. Cleanup leaves the failed chassis and its one-time event receipt. The separate `failureMarkers` setting continues to govern the legacy marker mechanic for ordinary failures.

## Pole-mounted Fault Indicator

Craft the indicator from an Iron Plate, Redstone Lamp and Electrical Probe Chip. On an existing compatible overhead distribution pole, select **Service L1**, **Service L2** or **Service 240 V** in the pole's menu. Use the item on the pole. The selected circuit and clicked side determine what it monitors and how it mounts. Each pole holds one indicator. The indicator observes current through existing overhead spans on that conductor. The pole's native links and terminals continue to carry power.

Open the pole's **Fault indicator** page for the measured circuit, voltage and latched peak fault reading. A newly detected fault flashes, a manual acknowledgement steadies the lamp, and Reset clears its memory once pickup has passed. A dead circuit reports **De-energized**. The installer or a gamemaster can acknowledge, reset or remove it. Removing a paid indicator returns one item. Label the pole with the existing Label Gun and collect it with the SCADA Linker to read its circuit, voltage and alarm in the Monitor. The corresponding read-only fields also use the existing ComputerCraft SCADA telemetry adapter.

Already placed standalone Fault Indicator Poles keep their existing identity and behavior. Obtain the attachable item through its new recipe, or craft it from a recovered standalone pole kit. To retain an installed legacy pole's links, leave it in place and mount a new indicator elsewhere on the same supported circuit.
