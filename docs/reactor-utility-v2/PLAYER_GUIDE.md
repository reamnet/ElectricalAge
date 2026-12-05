# Reactor and Utility Refinement V2

## Reactor operation

Use the [existing plant setup](../nuclear/PLAYER_GUIDE.md#build-and-operate-a-plant) for the coolant feed, steam line, relief, turbine and electrical load. Each Start commits one fuel assembly if the reactor has no paid work left. The board's Main page shows the amount of paid work still available. A completed charge delivers one spent assembly and enters cooldown. Read **Last stop** on Auto or Alarms to distinguish a completed charge, a protection stop, the operator's Stop command, AZ-5 or an unavailable reactor structure.

In Manual, **Load held assembly** moves one assembly from the operator's main hand into the reactor. **Take spent assembly** moves one spent assembly into the operator's inventory. The existing fuel and waste authorization switches also apply to these actions. Rods shows the actual bank positions alongside their targets. Use the master control to adjust the banks together. Auto shows whether the board is positioning the banks, tracking demand, limited by water or steam pressure, or holding at zero demand.

**Alarms** shows all current protections and every reset blocker, including the protection hold, rod insertion, shell temperature, water reserve, residual cooldown, and permanent damage. **History** keeps the eight latest server-timestamped groups of alarm changes. The `+` and `−` columns mark alarms raised and cleared. Acknowledge changes how active alarms are displayed. Fault Reset clears eligible recoverable faults. Press Start again to resume the remaining paid charge. A chunk reload or server restart requires a new Start.

## Linked equipment

Open **Equip.**, choose Water valve, Pump, Steam valve or Turbine, and press **Link**. Use a SCADA Linker on the corresponding installed fitting or device within 30 seconds. Link commissioning requires the board installer and reactor operator permissions. The board verifies the installed equipment identity and the native pipe path when operating it.

Use the slider or the plus and minus buttons. A two-position valve uses the buttons for fully open and fully closed. The requested setting belongs to the destination equipment, and the measured readout shows opening or drive and, where available, power. Pump power measures input. Turbine power measures electrical or shaft output according to the linked turbine. A connected signal or pressure regulator retains control. The steam turbine's controls use its existing throttle and governor. Adjusting the throttle affects real steam admission and output under the connected electrical or shaft load.

**Native automatic** commissions pumps and water valves to keep the feed available during generation and residual cooldown. While idle it refills below 75% and pauses at 95%. It fully opens the linked ordinary steam valve and returns the turbine to full available throttle with its native governor. Automatic writes require the commissioning operator to be online in the same level and authorized at the reactor and equipment. Unlink or set a manual value to leave automatic operation. Set the equipment locally to resume control after unlinking. Pressure and safety valves keep their existing independent functions.

**Load bank** controls a Programmable Load Bank connected to the linked electrical turbine's output. Set its nominal voltage and maximum test load in the bank's native menu before linking. The board adjusts a share of that commissioned load. In automatic mode it follows the reactor's measured generation setting. The bank still applies its own voltage, temperature and wired inhibit conditions. Read actual watts on Equip.

## Optional fictional meltdown sandbox

Stop the dedicated server to edit its local synced configuration. Set both `nuclear.hazards.enabled` and `nuclear.hazards.sandbox.enabled` to enable the additional sandbox rules. Existing fictional stability warnings follow deliberately uneven game rod banks under load. The reactor emits escalating warning sounds, steam and smoke. Sustained instability can trigger a one-time meltdown and irreparably damage that installed chassis. Dismantle it to retrieve its available inventory and install a replacement kit.

Set `nuclear.hazards.sandbox.blastEffects` to enable the cosmetic blast. `blockDamageLimit` defaults to zero and accepts 0–8. The effect can remove only blocks in the `eln:nuclear_sandbox_breakable` tag inside its small loaded area. The default tag includes glass, glass panes and tinted glass. Removal uses the nearby reactor owner's build permissions and NeoForge break checks. Decorations removed by the effect drop no items. The sandbox has no blast knockback, entity damage, fire or chunk-loading effect.

Gamemasters can inspect effective configuration with `/eln reactorSandbox status`, and inspect a loaded controller with `/eln reactorSandbox status <x> <y> <z>`. Use the reported reactor identity with `/eln reactorSandbox clearMarker <identity>` to clear its fictional marker in a testing world. This clears the marker while retaining its receipt and chassis condition.

## Pole-mounted Fault Indicator

Craft the indicator from an Iron Plate, Redstone Lamp and Electrical Probe Chip. On an existing compatible overhead distribution pole, select **Service L1**, **Service L2** or **Service 240 V** in the pole's menu. Use the item on the pole. The selected circuit and clicked side determine what it monitors and how it mounts. Each pole holds one indicator. The indicator observes current through existing overhead spans on that conductor. The pole's native links and terminals continue to carry power.

Open the pole's **Fault indicator** page for the measured circuit, voltage and latched peak fault reading. A newly detected fault flashes, a manual acknowledgement steadies the lamp, and Reset clears its memory once pickup has passed. A dead circuit reports **De-energized**. The installer or a gamemaster can acknowledge, reset or remove it. Removing a paid indicator returns one item. Label the pole with the existing Label Gun and collect it with the SCADA Linker to read its circuit, voltage and alarm in the Monitor. The corresponding read-only fields also use the existing ComputerCraft SCADA telemetry adapter.

Already placed standalone Fault Indicator Poles keep their existing identity and behavior. Obtain the attachable item through its new recipe, or craft it from a recovered standalone pole kit. To retain an installed legacy pole's links, leave it in place and mount a new indicator elsewhere on the same supported circuit.
