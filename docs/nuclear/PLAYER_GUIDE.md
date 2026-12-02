# Nuclear Expansion V3 player guide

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

## Build and operate a plant

The reactor kit places a 3 × 3 × 3 housing from its front-bottom-centre position. Clear the footprint and work from the front, leaving room at the side water intake and the top steam port. Add water through the outward face of the side intake with a bucket, or connect a powered Electrical Age water feed. Connect the top outlet through Electrical Age pipe to a compatible steam turbine, and connect the turbine output to a load in its voltage tier. The control panel and annunciator are optional to the local controller and can be bound to the same reactor. Use a panel item on the reactor controller while sneaking to bind it, then place it.

Prime the water feed, leave room for the spent output and use Start on the controller or linked control panel. It consumes one assembly. Stop ends active work and lets the reactor cool. After cooldown and with adequate water, Start resumes a partially used assembly. A finished charge yields one spent assembly. Collect it from the output or move it with item automation. A full output holds the next completed result pending and prevents another charge. Each charge requires a new Start. Reloading an active plant preserves the paid work and requires another Start.

Electrical Age's existing turbine and pipe limits apply. A short pressurized route can trip the turbine even while the attached load is within its voltage tier. Fit the existing safety valve to the top of the steam pipe with air above it, and use a powered water feed for sustained operation. The qualification plant uses a 12-bar setting on the in-game valve, a prefilled reactor, a separate supply for the water pump and a 48 V turbine connected to a 48 V heater. Its measured output depends on that load. Stronger grades leave the attached device's rating unchanged.

## Detector, vest and locker

- Use the handheld **dosimeter** to see ambient fictional points at your position. It distinguishes a quiet area from an unavailable reading and has a brief shared cooldown between hands. The reading does not include your equipment, inventory sources or stored player score.
- Equip the **protective vest** in the chest slot to absorb up to six incoming points per sample. The effect applies once per player while equipped. The vest uses the normal Minecraft equipment slot.
- Use the front latch of the **waste locker** to open its one-slot inventory. It accepts spent assemblies only and supports hoppers. Stored stacks retain their components. Ordinary block removal releases the stored stack once.

Craft the equipment before the first burn if you plan to enable the optional points system. The dosimeter uses copper, glass, redstone and a power resistor. The vest uses a leather tunic and two alloy plates. The locker uses a chest, a lever and three alloy plates.

## Server settings and limits

The authoritative settings live in `config/eln-synced.toml`. `[nuclear.hazards]` defaults to `enabled = false` and `failureMarkers = false`. The first switch enables sampling and dosimeter readings. Both switches must be on to create new failure markers. Turning off marker creation preserves existing markers. The optional interval, point cap and block radius keys are `intervalTicks`, `pointCap` and `radiusCap`. Their defaults are 20, 1,000 and 8 respectively.

Scores are sampled for online survival and adventure players and sent to the owner only. The equipment and stored state still work with the points system disabled. There is currently no player or operator tool for clearing markers and no automatic expiry. The score is a fictional gameplay value. The expansion uses the existing simulation and does not force-load the plant or accrue offline fuel work.

For distribution, retain the artwork attribution, the license notices and access to the source revision used to build the JAR. The code and artwork have different terms. [Licensing and attribution](../../LICENSE.md)
