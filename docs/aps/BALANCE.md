# Advanced Power Systems V1 balance

No APS ratings or recipes have been selected. Compare each assigned device against the destination equipment it would complement before selecting ratings and progression. Keep measured output and nominal ratings distinct when evaluating a loaded network.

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

Record input work, useful output, stored energy and losses as applicable. Verify conservation through startup, steady running, faults, interruptions and reload. Apply the voltage qualification requirements in the [development rules](DEVELOPMENT_RULES.md).
