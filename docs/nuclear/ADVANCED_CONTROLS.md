# Advanced Reactor Control Board

The board operates an Electrical Age reactor with the existing three-block-square housing. Its rod banks, stability meter, trips and fuel work are fictional game mechanics.

## Build the plant and control room

Use the [reactor construction and piping instructions](PLAYER_GUIDE.md#craft-and-place-the-reactor) for the housing. The bottom front controller accepts the existing reactor kit layout. Feed the side **WATER IN** flange using a powered native ELN pump and pipe. Run the top **STEAM OUT** flange to a native steam turbine, add a relief valve and connect an electrical load to the turbine. The plant uses the same fuel and waste hatches as V3.

```text
 Powered pump ─── native water pipe ─── WATER IN
                                         REACTOR ─── fuel in / spent out
                                         STEAM OUT
                                             │
                  steam relief ─── native steam pipe ─── turbine ─── load

                      same dimension and within 64 blocks
              ┌──────────────────────────────────────────┐
              │  Reactor controls   Rod banks   Protection │
              └──────────────────────────────────────────┘
                         ■               ■       ■ floor
```

Craft the Advanced Reactor Control Board with two Reactor Control Consoles, an advanced machine block, alloy and iron plates, a glass pane and redstone. Search JEI for the exact pattern. Allow three blocks across and two blocks high over three solid floor blocks. The cabinet is about one block deep. Stand in front of the center foundation block when placing the kit. The preview follows the cabinet orientation and highlights obstructed space. Leave enough floor space to stand back and see the whole front. Breaking any loaded cell dismantles the cabinet and refunds one kit in survival.

![A placed Advanced Reactor Control Board with the remote emergency station, monitor and rod panel](screenshots/advanced-control-room.png)

## Link equipment

1. Hold the board kit and sneak-use the reactor housing, a hatch or the front controller. The action bar reports the reactor address.
2. Place the kit in the control room within 64 blocks of that controller in the same dimension.
3. Right-click **VIEW** or the panel casing to open the GUI. Check the link status, coordinates and short reactor identity.
4. To relink a placed device, sneak-use a bound operator kit on it. To clear a binding, sneak-use an installed device with an empty main hand. Sneak-use a bound kit into empty air to clear its stored reactor address.

The Reactor Rod Position Panel, Reactor Alarm Panel, Reactor Power Meter, Remote AZ-5 Emergency Station and Reactor Monitoring Screen use this linking procedure. Each occupies one block over a solid floor. They share the reactor's current readings. The remote emergency station can stop the reactor from its physical red button or its screen. Replacing a reactor generates a new identity, so relink the instruments even if the new reactor occupies the same coordinates.

The reactor owner and server gamemasters can operate linked equipment. The device installer or a gamemaster can change its binding. Other players can open its read-only screen. All controls check the active reactor identity, the loaded device and the player's distance on the server.

## Physical controls and GUI

Aim at a control to see its label. Right-click the front face of the control. Each physical output step or rod adjustment changes its target by ten percentage points.

| Section | Controls | Instruments |
| --- | --- | --- |
| Reactor operation | Start, Stop, Manual, Auto, Demand −/+, Limit −/+, Fuel loading, Spent extraction, View | Actual and requested output, water, temperature, Auto, Run and Link lamps |
| Rod banks | Raise and lower each of A, B, C and D, raise or lower all banks, hold motion | Four individual sliders, a master indicator, Move, Hold and Cool lamps |
| Protection | AZ-5, Reset, Acknowledge, Lamp test | Pressure, steam flow, fuel charge, stability, water, steam, fuel, waste, Trip, Critical and Fault lamps |

Use **Main** for the state, output, demand, water, fuel work and startup controls. Use **Rods** for one-percentage-point bank targets and the common target. **Manual** has demand, limit, inventory permissions and the wired auxiliary output. **Auto** shows the controller mode and last shutdown reason. **Supply** reports the native steam pressure, steam flow and coolant intake. **Alarms** lists concurrent conditions and exposes acknowledge, reset and lamp test. **Fuel** shows inventory, runtime estimates and cycle history and sets Auto Refuel for the selected mode. The AZ-5 control is available on every page of the board.

The output gauge reports the rate of spending the active fictional charge as a percentage of its grade's maximum work rate. The turbine's native tools report delivered electrical power. Inserting a rod bank to 100% closes that bank completely. 0% is fully raised. Actual positions move by at most five percentage points per server step. **Hold** stops each bank where it is. The four bank indicators use actual positions, and the master indicator shows their average. Unavailable instruments park their display or show an offline label.

![Rods tab with four actual positions and five target sliders](screenshots/advanced-rod-banks.png)

## Manual and automatic operation

Load a valid fuel assembly through **FUEL RODS IN**. Wait for enough water and make space in the spent output. The board shows **Standby** when it can accept Start. Select **Manual**, adjust the banks, then press **Start**. Raise them evenly for predictable operation. Request and limit cap the output the rod positions allow. The two inventory switches govern loading and spent extraction through the reactor's menu and sided automation. Closing fuel loading leaves any already paid charge available. The waste switch leaves pending and stored spent assemblies intact.

Select **Auto**, set the requested output and output limit, and press **Start**. Auto moves the four banks together. It reduces the requested rate when the native water reserve approaches its start threshold or pressure rises in the steam outlet. Auto Refuel defaults to ON in Auto and can be enabled separately in Manual. With it armed, the reactor delivers each spent assembly and loads the next available fresh one. A fuel or output wait clears automatically when supplies permit. Low coolant during active advanced operation still trips protection. Select **Manual** to take over the current banks, or press **Stop** to end operating permission.

Compact consoles and the reactor menu still provide Start and Stop. A reactor from an existing V3 save begins with automatic selected and valid default settings. A world restart or reactor chunk reload preserves the paid charge and requires a deliberate Start.

### Wired auxiliary controls

The brass socket at the back of the board's bottom center cell is a variable redstone output. Route it to an ELN **Redstone-to-Voltage Converter**, then run an ELN signal cable to the pin on a compatible device such as a control valve actuator. The **Auxiliary** slider in Manual sets the redstone signal from 0 to 15. Read the actual signal below the slider. Stop, Auto, AZ-5 and a lost link clear the signal. After loading a save, change the slider to re-enable the saved setting. Keep mandatory coolant feeds available through shutdown.

![Overview while the automatic controller delivers the requested game output](screenshots/advanced-automatic.png)

## AZ-5, alarms and faults

**Stop** cancels work, requests full insertion and enters cooldown. **AZ-5** immediately cancels new work, commands full insertion and latches an emergency shutdown. The native vessel can still provide steam from accounted heat during cooldown. Neither Start nor Auto will bypass the latch. To reset an eligible trip, wait for cooldown and full insertion, restore water and press **Fault reset**. Start again explicitly. Disconnecting or restarting the server leaves the latch and paid charge intact.

![Emergency latch showing zero actual output and a retained paid charge](screenshots/advanced-emergency.png)

The optional existing **nuclear.hazards.enabled** setting adds fictional instability when manual operation holds a large difference across banks while producing substantial paid output. The stability meter can fall into warning and critical warning. Continuing can trip and permanently damage the chassis. Replace a permanently failed chassis. **failureMarkers** enables the existing optional bounded contamination marker when hazards are enabled. The default leaves these additional fictional consequences disabled. The existing dosimeter, vest and waste locker retain their earlier functions.

| Reading or symptom | Check |
| --- | --- |
| Unlinked | Bind a kit at the reactor and install it or relink the device. |
| Unavailable | Load the reactor and all six board cells. Confirm the reactor has the same identity. |
| Out of range | Move the device within 64 blocks in the same dimension. |
| Start refused | Check ownership, the latch, water, remaining cooldown, valid fuel and spent output space. |
| Banks do not move | Select Manual before using the bank controls. Check for an emergency latch. |
| Steam but little electrical output | Inspect the native turbine, pipe path, relief setting and electrical load. |
| Spent assembly stays inside | Enable spent extraction, use **WASTE FUEL OUT** and check inventory space. |
| Critical or fault lamp | Open Alarms, use AZ-5 if work is active, and check the trip and reset status. |

The [V3 player guide](PLAYER_GUIDE.md) also covers fuel processing, pipe construction, protective equipment and the server's hazard settings.
