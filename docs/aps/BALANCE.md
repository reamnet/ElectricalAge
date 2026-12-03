# Advanced Power Systems V1 balance

Compare each APS device against the destination equipment it complements. Keep measured output and nominal ratings distinct when evaluating a loaded network.

## Destination reference points

| Area | Existing reference | Comparison for assigned features |
| --- | --- | --- |
| Generation, turbine output and fuel use | The Large Generator is rated 108 kW at 3,200 V and 200 rad/s. The documented native six-furnace run ended at 3.67 kW shaft power and 1.367 kW electrical load. [Large steam station](../forkpatch-port/large-steam-station-progress.md) | Compare sustained output, input flow or fuel per useful kWh, startup and required build. Measure equivalent loaded circuits. |
| Cable and distribution limits | Native AWG spools share the voxel cable system. Existing small copper and aluminum busbars have 180 A and 144 A continuous ratings. [Voxel cables](../voxel-cables.md) · [Substations and busbars](../modular-substation-commissioning.md) | Look up the candidate’s actual wire, terminal and breaker ratings. Check continuous current and behavior under overload. |
| Storage and discharge | The Four Cell Plug-in UPS supplies 120 V or 240 V at up to 3 kW total, subject to the actual cell discharge limits. Its charging stage is limited to 20 A and 3 kW. [Compact UPS](../forkpatch-port/compact-ups.md) | Compare usable energy, cell charge and discharge limits, autonomy under a representative load, and conversion losses. |
| Machine demand and crafting | The native content and generated recipes define equipment demand and crafting progression. [Content](../content.md) | Compare sustained and startup demand for the relevant native machines, plus component cost and recipe unlocks. |
| Nuclear construction and output | Nuclear steam production requires a reactor, fuel processing, water and steam infrastructure, and a turbine for electrical output. Fuel grade changes heat and fluid demand. [Nuclear player guide](../nuclear/PLAYER_GUIDE.md) | Compare the full installed plant cost, fuel logistics and sustained electricity at a measured load. |

## APS ratings and progression

| Feature | Donor ratings and recipe | Native comparison | Selected ratings and recipe | Energy and progression evidence |
| --- | --- | --- | --- | --- |
| Overcurrent Protection Relay | Pickup tracks the inserted cable. Optional inverse-time, instantaneous and reclose paths. | Existing electrical breaker and rated relays cover simpler protection and switching. | Built-in contacts, 480 V maximum closure, 40 A maximum configured pickup and up to three recloses. Recipe uses the existing breaker and probe chip. | Passive contact. The loaded 48 V case delivered 95.984 W and the 470.59 A case tripped instantly. |
| Automatic Transfer Switch | Adjustable tolerance and delay, selectable forced feed. | Native ATS has generator requests, voltage windows, source stabilization and physical break-before-make. | Keep defaults and source validation. Accept 5–20% tolerance, 0.25–30 s failure delay and 0.25–120 s return delay. | Both contacts open during transfer and padlock. Existing generation and fuel checks passed. |
| Fault Indicator Pole | 20 A reference, catches over 40 A, reports the peak and resets after 30 healthy seconds. Donor nominal line is 12.8 kV. | Native 120/240 V secondary poles and insulated service spans. | Keep pickup and reset timing on native service spans. Add a lamp and probe chip to a secondary pole. | Read-only measurement. No electrical load or generation is added. |
| Cutout field service | One generic fuse is consumed to restore a blown cutout. | Native cutouts accept existing cartridges rated from 1–200 A. | Keep the existing choices and costs. Hook Stick costs rubber and two sticks. | A replacement consumes one actual cartridge in survival. Cycling an intact cartridge is free. |
| Oscilloscope and panel meters | Two scope taps and a 120-point trace. Panel meter ranges include 12.8 kV and 1,000 A. | Existing probe chips, multimeter and functional data loggers. | Scope retains 6–300 s trace windows. The voltmeter's scales are 48–3,200 V. The ammeter has a 1 mΩ shunt and 5–200 A scales. | Scope and voltage meter are high-impedance taps. Ammeter measurement uses a physical series resistor with passive loss. |
| Field diagnostics | Donor camera searches 24 blocks. Grid Map surveys within 512 blocks. Label Gun uses paper. | Native probes, paid overhead records and player items. | Same ranges, bounded to 64 visible thermal samples and 256 loaded grid points. A new nonempty label uses one paper. | All three are observational or cosmetic. They neither add power nor consume conductor stock. |

Record input work, useful output, stored energy and losses as applicable. Verify conservation through startup, steady running, faults, interruptions and reload. Apply the voltage qualification requirements in the [development rules](DEVELOPMENT_RULES.md).

## APS-02 Forge Energy export

The exporter follows accepted demand over 0.5 seconds. Its no-receiver reserve is up to 250 J, bounded by the configured input limit. At rest with the reserve charged it draws no sustained electrical power. A receiving block or pull consumer can use only available buffered energy. The original FE conversion stays at 4/3 FE per joule by default. Whole FE transfers are debited at that ratio and fractions stay in the reserve. Native line losses remain in the electrical network. The exporter charges no additional conversion loss.
