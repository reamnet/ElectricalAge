# Reactor and Utility Refinement V2

## Reactor operation

Use the [existing plant setup](../nuclear/PLAYER_GUIDE.md#build-and-operate-a-plant) for the coolant feed, steam line, relief, turbine and electrical load. Start moves one assembly from the input slot into the internal paid reserve. That assembly is still in use until its work reaches zero and it yields a spent assembly.

At rated output a fresh assembly lasts 90 minutes at 20 ticks per second. Half output gives about 180 minutes and quarter output about 360 minutes. A full stack of 64 supplies 96 hours at rated output with continuous coolant and usable spent capacity. The server setting `nuclear.reactorFuelDurationTicks` in `config/eln-synced.toml` defaults to `108000` and accepts 1–2,160,000 game ticks. It applies when an assembly enters the reserve. Already loaded assemblies keep their exact paid work and original capacity, including partially used assemblies from existing saves.

**Auto Refuel** defaults to ON in Auto mode and OFF in Manual mode. Set each preference on the **Fuel** tab. After one authorized Start, Auto Refuel deposits one spent assembly per completed cycle and loads the next available fresh assembly. An empty input is allowed while the active assembly finishes. The board then shows **Waiting for fuel**. **Waiting for spent output** means the output slot needs space. With Auto Refuel armed, the reactor resumes after the interruption clears and any coolant requirement is met. With Auto Refuel OFF, each completed charge requires a new Start. A live low-coolant protection trip requires deliberate reset and restart.

The **Fuel** tab shows the internal charge percentage and paid work, fresh count, spent count and capacity, loading and extraction settings, measured work consumption, completed cycles, last successful automatic load, and the last stop reason. Estimates use recent paid work at the measured fraction of rated output. Supply time includes the available fresh stack at that same fraction. A dash means the reactor is idle or the server has too little production history to estimate runtime. Read-only reactor monitoring is available through the existing authorized SCADA link.

In Manual, **Load held assembly** moves one assembly from the operator's main hand into the reactor. **Take spent assembly** moves one spent assembly into the operator's inventory. The existing fuel and waste authorization switches also apply to these actions. Rods shows the actual bank positions alongside their targets. Use the master control to adjust the banks together. Auto shows whether the board is positioning the banks, tracking demand, limited by water or steam pressure, or holding at zero demand.

The board header shows the server's operating mode and sandbox setting. The Overview and Auto tabs mark the selected mode with a check and grey out its button. **Alarms** lists active warnings separately from reset blockers. Overview shows whether Start is available, while the operating mode indicator shows a protection trip, an AZ-5 latch or permanent damage.

**History** keeps the eight latest server-timestamped groups of alarm changes. The `+` and `−` columns mark alarms raised and cleared. Acknowledge changes how active alarms are displayed. Stop cancels operating permission. AZ-5 and latched protection faults also require an eligible Fault Reset. Press Start again to resume the remaining paid charge. A chunk reload or server restart preserves the selected mode, charge, inventories and refuel settings and requires a new Start.

## Linked equipment

Open **Equip.**, choose Water valve, Pump, Steam valve or Turbine, and press **Link**. Use a SCADA Linker on the corresponding installed fitting or device within 30 seconds. Link commissioning requires the board installer and reactor operator permissions. The board verifies the installed equipment identity and the native pipe path when operating it.

Use the slider or the plus and minus buttons. A two-position valve uses the buttons for fully open and fully closed. The requested setting belongs to the destination equipment, and the measured readout shows opening or drive and, where available, power. Pump power measures input. Turbine power measures electrical or shaft output according to the linked turbine. A connected signal or pressure regulator retains control. The steam turbine's controls use its existing throttle and governor. Adjusting the throttle affects real steam admission and output under the connected electrical or shaft load.

**Native automatic** commissions pumps and water valves to keep the feed available during generation and residual cooldown. While idle it refills below 75% and pauses at 95%. It fully opens the linked ordinary steam valve and returns the turbine to full available throttle with its native governor. Automatic writes require the commissioning operator to be online in the same level and authorized at the reactor and equipment. Unlink or set a manual value to leave automatic operation. Set the equipment locally to resume control after unlinking. Pressure and safety valves keep their existing independent functions.

**Load bank** controls a Programmable Load Bank connected to the linked electrical turbine's output. Set its nominal voltage and maximum test load in the bank's native menu before linking. The board adjusts a share of that commissioned load. In automatic mode it follows the reactor's measured generation setting. The bank still applies its own voltage, temperature and wired inhibit conditions. Read actual watts on Equip.

## Optional fictional meltdown sandbox

Stop the server and edit its `config/eln-synced.toml`. Set the following entries in their existing tables, then restart and select **Manual** on the board.

```toml
[nuclear.hazards]
enabled = true

[nuclear.hazards.sandbox]
enabled = true
blastEffects = false
blockDamageLimit = 0
```

The board displays **MANUAL SANDBOX**. Low water warns the player while still allowing Start and operation. Withdrawing rods while coolant is depleted, steam pressure is high, or the rod banks are very uneven raises fictional instability. The Overview displays instability and chassis damage. Warnings escalate with sound, steam and smoke. Sustained critical instability darkens the chassis and can trigger a one-time meltdown with permanent chassis failure. Cooling down or correcting the condition reduces instability. Chassis damage persists until an eligible Fault Reset or, after a meltdown, chassis replacement. Dismantling a failed chassis salvages its available inventory.

In Manual sandbox, use the board's manual equipment controls or the linked devices' own controls. The board pauses commissioned automatic adjustments until you leave Manual sandbox. Independent device controls, AZ-5, Stop, authorization, and fuel and spent capacity still apply. Enable **Auto Refuel** on the Fuel tab if you want it in Manual. If a protected coolant trip was already latched when you switch to Manual sandbox, use Fault Reset once eligible, then press Start. Auto uses its protections even on a server with the sandbox enabled. With the sandbox off, Manual also uses the normal protections.

Set `nuclear.hazards.sandbox.blastEffects = true` for a cosmetic explosion with sound. `blockDamageLimit` independently controls decoration removal and accepts 0–8. The effect can remove only blocks in the `eln:nuclear_sandbox_breakable` tag inside its small loaded area. The default tag includes glass, glass panes and tinted glass. Removal uses the nearby reactor owner's build permissions and NeoForge break checks. Decorations removed by the effect drop no items. The sandbox has no blast knockback, entity damage, fire or chunk-loading effect. Set `nuclear.hazards.failureMarkers = true` separately if the world should also retain a fictional hazard marker after failure.

Gamemasters can inspect effective configuration with `/eln reactorSandbox status`, and inspect a loaded controller with `/eln reactorSandbox status <x> <y> <z>`. Use the reported reactor identity with `/eln reactorSandbox clearMarker <identity>` to clear its fictional marker in a testing world. This clears the marker while retaining its receipt and chassis condition.

## Pole-mounted Fault Indicator

Craft the indicator from an Iron Plate, Redstone Lamp and Electrical Probe Chip. On an existing compatible overhead distribution pole, select **Service L1**, **Service L2** or **Service 240 V** in the pole's menu. Use the item on the pole. The selected circuit and clicked side determine what it monitors and how it mounts. Each pole holds one indicator. The indicator observes current through existing overhead spans on that conductor. The pole's native links and terminals continue to carry power.

Open the pole's **Fault indicator** page for the measured circuit, voltage and latched peak fault reading. A newly detected fault flashes, a manual acknowledgement steadies the lamp, and Reset clears its memory once pickup has passed. A dead circuit reports **De-energized**. The installer or a gamemaster can acknowledge, reset or remove it. Removing a paid indicator returns one item. Label the pole with the existing Label Gun and collect it with the SCADA Linker to read its circuit, voltage and alarm in the Monitor. The corresponding read-only fields also use the existing ComputerCraft SCADA telemetry adapter.

Already placed standalone Fault Indicator Poles keep their existing identity and behavior. Obtain the attachable item through its new recipe, or craft it from a recovered standalone pole kit. To retain an installed legacy pole's links, leave it in place and mount a new indicator elsewhere on the same supported circuit.
