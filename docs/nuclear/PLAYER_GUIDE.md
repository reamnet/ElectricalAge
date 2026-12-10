# Nuclear Expansion V3 player guide

The [Advanced Reactor Control Board guide](ADVANCED_CONTROLS.md) covers V4 operation and distributed instruments.

This expansion adds fictional fuels, powered processing, a steam-producing multiblock and equipment for Electrical Age on Minecraft 26.3. All fuel grades, work, exposure and failure markers are Minecraft game mechanics.

## Install

Use Minecraft 26.3, Java 25 and NeoForge 26.3.0.75-beta, the qualified loader version. Put the Electrical Age `eln-26.3-0.1.0-port.jar` in `mods/` on the server and on each client. Use the same build on both sides. The archive includes its Kotlin and Commons Math libraries. GuideME is optional for the Electrical Engineer's Ledger. JEI is optional for browsing crafting, ore acquisition and powered processing recipes. Use the NeoForge build of JEI and its MezzConfig dependency. [JEI 31.12.0.65 for NeoForge](https://modrinth.com/mod/jei/version/3B1tTT57)

Back up your world and server configuration before upgrading. The earlier Nuclear Expansion stages use the same registry IDs and save records. Generated nuclear ore appears in eligible new Overworld chunks. Explore new terrain in an existing world, or use the grade-1 crafting alternative. Keep a pre-upgrade copy if you need to return to a build that predates these blocks and items.

## Fuel and machines

1. Mine Uranium Ore or Deepslate Uranium Ore with an iron-tier pickaxe or better. The ordinary drop is Raw Uranium Ore. Process it in a powered Electrical Age macerator to make grade-1 concentrate. The crafting table also makes grade-1 concentrate from tungsten dust, amethyst and redstone.
2. Use the powered 230 V centrifuge to upgrade concentrate from grade 1 to grade 2, then from grade 2 to grade 3. Each pass advances one grade and consumes paid machine work. Check its switch, input, power and output space if a job does not advance.
3. Craft rod blanks from an alloy plate and an iron nugget. Pair one blank with a concentrate in a crafting grid or the powered 230 V rod former. A formed rod retains the concentrate's grade.
4. Craft an alloy plate between two rods of the same grade to make one assembly. Grade 1 is the entry path and needs no centrifuge pass. Grade 2 trades one pass per rod for higher heat in the same charge window. Grade 3 costs two passes per rod and puts the highest demand on the in-game water and steam connections. Electrical output still depends on the connected turbine and load.

The recipe book unlocks crafting recipes as you acquire their materials. JEI also lists the ore sources, maceration, grade upgrades and powered rod forming. Machine outputs retain their grades in native containers, including during automation.

## Craft and place the reactor

The Reactor Kit uses four alloy plates, four iron plates and an Advanced Machine Block.

```text
Alloy     Iron       Alloy
Iron      Machine    Iron
Alloy     Iron       Alloy
```

Build a solid 3 × 3 foundation and clear three full blocks of height above it. Stand outside the front edge, face the foundation, and use the kit on the top of the front middle block. The controller sits at the bottom middle of the front face, facing you. The other 26 cells form the housing. Leave the front aisle, left side and roof accessible before placing it.

```text
                         STEAM OUT
                   roof, center cell ↑
                           │
 Back row            [ ■ ][ ■ ][ ■ ]
 Middle row  ← WATER [ ■ ][ ■ ][ ■ ]
 Front row           [ F ][ C ][ W ]
                           ↓
                    Stand on this side

 F  FUEL RODS IN on the middle tier, front left
 C  Controller on the bottom tier, front center
 W  WASTE FUEL OUT on the middle tier, front right
```

| Label | Cell relative to the front bottom center | Open face |
| --- | --- | --- |
| WATER IN | One block back, one block left, bottom tier | Left |
| STEAM OUT | One block back, centered, roof tier | Up |
| FUEL RODS IN | Front left, middle tier | Front |
| WASTE FUEL OUT | Front right, middle tier | Front |

All positions rotate with the housing. Left and right in the diagram are from the player's viewpoint when standing in front.

## Connect water and steam

1. Place a native Electrical Age **Submersible Pump** in a water source. Supply the pump at its rated voltage through a left or right power terminal. The pump's top outlet feeds the reactor, and the horizontal front terminal accepts an optional speed signal.
2. Hold an Electrical Age Pipe Kit. Use it on the pump's top flange to start the route, then use it on the center of the blue **WATER IN** flange. The route should end at the flange face. Allow the powered pump time to fill the empty reactor. The controller's percentage shows how much liquid water is in the vessel.
3. Start another pipe route at the copper-ringed **STEAM OUT** on the roof and finish it at a compatible steam turbine's inlet. Connect the turbine's electrical output to a load in its voltage tier. Install a native pressure safety valve on the steam line with room to vent.
4. In the tested 48 V example, a separately powered pump feeds the left port, the steam valve is set to 12 in-game bar, and the turbine supplies a 48 V heater. The turbine and pipe pressure protections remain active. Leaving the steam branch open to an appropriate load and relief valve helps the plant complete a charge.

```text
Minecraft water source → powered submersible pump → WATER IN
STEAM OUT → native pipe with safety valve → turbine → rated electrical load
```

A water bucket can also fill the designated intake face. The pump supplies water continuously through the pipe and can fill the reactor from empty on its own.

## Load fuel and remove spent assemblies

Use the bottom-center controller or right-click either labeled front hatch to open the local menu. The **FUEL RODS IN** hatch and Fuel slot accept a graded **Reactor Fuel Assembly**, made from two matching rods and an alloy plate. Place individual rods in the crafting recipe to make the assembly first.

Point an input hopper into the blue fuel hatch. The orange **WASTE FUEL OUT** hatch exposes its output to sided item automation, and a hopper directly below the original front-bottom controller can also pull spent assemblies. The Advanced Reactor Control Board's fuel loading and spent extraction switches govern these transfers. An assembly committed by Start stays in the reactor's paid charge. If spent storage is full, keep the output clear to accept the completed assembly and resume fuel cycling. Take spent assemblies from the Spent slot or move them to a Waste Locker.

## Link a console or annunciator

- Hold the device item and sneak-use it on the reactor's bottom-center controller. The status message and the item's tooltip identify the target. Place the device within 64 blocks in the same dimension.
- The **Reactor Control Console** provides a screen and separately labeled Start and Stop buttons. The reactor owner or a gamemaster can operate it. Other players can see public operating state.
- Use the **Reactor Annunciator** to read its current state. It shares the console's binding workflow and has its own status lamps.
- The three-wide **Advanced Reactor Control Board** collects operating controls, live reactor telemetry, equipment links and protection on one station. [Advanced board layout and indicators](../reactor-utility-v2/PLAYER_GUIDE.md#advanced-reactor-control-board)
- To unlink an installed device, sneak-use it with an empty hand. To relink in place, program another item of the same type on the desired controller and sneak-use the bound item on the installed device. The device stays in place and the held item remains available. The installer or a server gamemaster controls link changes. On older linked panels that have no installer record, the linked reactor's owner can also manage the link. To clear a held item's binding, sneak-use it while looking into air.
- An installed link survives a save and restart. Replacing a reactor creates a new identity, so an old link will show that the reactor is unavailable until you bind it again. A different dimension, a target more than 64 blocks away, and an unlinked device have distinct messages.

## Start, stop and read the display

Use **Start** from the local controller or an authorized linked console when there is an assembly, sufficient water and room for spent fuel. The reactor commits one assembly for up to 90 minutes of rated operation at 20 TPS. Start resumes a partially used charge after cooldown and with adequate water. Stop ends active work and leaves a brief stopping indication before cooldown. A finished charge yields one spent assembly. With Auto Refuel enabled, the reactor loads another assembly and keeps running, or waits for normal fuel and output availability. Reload preserves paid work, pending waste and settings, and requires a deliberate restart. See the [V2 reactor guide](../reactor-utility-v2/PLAYER_GUIDE.md#reactor-operation) for the control board, duration setting and runtime estimates.

| Display | Meaning |
| --- | --- |
| Unformed | The complete housing is missing. |
| Unavailable | Part of the housing is unloaded or a linked target cannot be read. |
| Offline | The housing is available and waiting for fuel, enough water or a cool shell. |
| Ready to start | An assembly or a partially used charge is ready and the reactor meets its start conditions. |
| Running | Paid work is being spent. |
| Stopping / Cooldown | Active work has ended and the housing is releasing residual heat. |
| Spent output blocked | Remove spent assemblies to make room for the pending result. |
| Faulted | The reactor has recorded damage. Check water, cooldown and the damage reading before operating again. |

## Troubleshoot

| Symptom | Check in the world |
| --- | --- |
| Water stays at zero | The pump must be in a water source, powered at its rated voltage and connected from its top flange. Follow the pipe to the blue side port on the lowest tier. Look for the pipe ending at the face center. |
| Water rises slowly or Start is rejected | Let the feed run while the reactor is offline. Grade 1 needs 15% water, grade 2 needs 20%, and grade 3 needs 25%. Check the assembly and the spent slot as well. |
| A pipe ends in the wrong place | From the front identify the left side and roof as shown above. Remove the failed end and route the kit to the centered flange. Clicking an ordinary housing face can create a route waypoint. |
| The turbine produces no power | Check that the steam line leaves the roof flange, enters the turbine's intended inlet, and has an allowed pressure and electrical load. Confirm that the control screen reports steam output while running. |
| The remote shows unavailable or out of range | Check the installation distance and dimension, and allow all chunks of the reactor footprint to load. If the housing was rebuilt at the same position, bind to the new controller. |
| Start remains unavailable after a restart | Cool the reactor if required and check the water and spent gauges. Use Start again when the display is ready. |

## Detector, vest and locker

- Use the handheld **dosimeter** to see ambient fictional points at your position. It distinguishes a quiet area from an unavailable reading and has a brief shared cooldown between hands. The reading does not include your equipment, inventory sources or stored player score.
- Equip the **protective vest** in the chest slot to absorb up to six incoming points per sample. The effect applies once per player while equipped. The vest uses the normal Minecraft equipment slot.
- Use the front latch of the **waste locker** to open its one-slot inventory. It accepts spent assemblies only and supports hoppers. Stored stacks retain their components. Ordinary block removal releases the stored stack once.

Craft the equipment before the first burn if you plan to enable the optional points system. The dosimeter uses copper, glass, redstone and a power resistor. The vest uses a leather tunic and two alloy plates. The locker uses a chest, a lever and three alloy plates.

## Server settings and limits

The authoritative settings live in `config/eln-synced.toml`. `[nuclear.hazards]` defaults to `enabled = false` and `failureMarkers = false`. The first switch enables sampling and dosimeter readings. Both switches must be on to create new failure markers. Turning off marker creation preserves existing markers. The optional interval, point cap and block radius keys are `intervalTicks`, `pointCap` and `radiusCap`. Their defaults are 20, 1,000 and 8 respectively.

Scores are sampled for online survival and adventure players and sent to the owner only. The equipment and stored state still work with the points system disabled. There is currently no player or operator tool for clearing markers and no automatic expiry. The score is a fictional gameplay value. The expansion uses the existing simulation and does not force-load the plant or accrue offline fuel work.

For distribution, retain the artwork attribution, the license notices and access to the source revision used to build the JAR. The code and artwork have different terms. [Licensing and attribution](../../LICENSE.md)
