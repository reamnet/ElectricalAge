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

## Reactor fuel duration

The old paid reserve was 2,400 work per grade at 4 work per grade per tick, so it exhausted after 600 full-output ticks. V2 changed the default capacity to 108,000 rated ticks. The small-plant profile releases 500 fictional EA joules per paid work unit. The industrial profile releases 2,500 J per unit on charges started with a compatible turbine circuit. A partially paid charge retains its profile. The cooldown reserve retains its established 500 J per work unit in either profile.

| Fuel grade | Rated work per tick | Small-plant / industrial thermal rating | Default work | Small-plant / industrial heat budget |
| --- | ---: | ---: | ---: | ---: |
| 1 | 4 | 40 / 200 kW | 432,000 | 216 / 1,080 MJ |
| 2 | 8 | 80 / 400 kW | 864,000 | 432 / 2,160 MJ |
| 3 | 12 | 120 / 600 kW | 1,296,000 | 648 / 3,240 MJ |

Work capacity is rated work per tick times `nuclear.reactorFuelDurationTicks`. At its default of 108,000 ticks and 20 TPS, each grade provides 90 minutes at rated output, 180 minutes at half output, and 360 minutes at quarter output. A stack of 64 provides 96 rated hours when automation can keep fuel and waste moving. These are heat budgets at the reactor. Actual electrical output and runtime depend on the turbine, load, demand and native fluid conditions.

## Industrial reactor generation

The original measured plants used the 1 kW 48 V Steam Turbine and peaked at 0.392, 1.145 and 1.090 kW at the heater in the early Grade 1–3 replay. The paired 230 V Steam Turbine remains rated at 4 kW. Restricted reactor ports, the starter turbine and its load concealed much of the change in heat as the operator moved the rods. The new direct-drive turbine is rated at 64 kW and 400 V. Its existing conversion model takes 70% of the native steam expansion work, with exhaust and speed-dependent shaft losses. The industrial nozzle admits progressively as the inlet pressurizes. In the initial test the fully open large nozzle held the Grade 1 inlet near 2.28 bar and delivered about 5.99 kW. The pressure-dependent admission raised it to about 4.42 bar and 10.79 kW.

These dedicated GameTests use the native reactor, Large Alloy Pipe, 400 V Feed Pump, turbine and resistive loads. Each point averages the final 30 game seconds after 60 seconds of warmup. Net subtracts the separately metered feed pump. It excludes the fuel cost of the separate power source.

| Grade | Resistive load at 400 V | Gross | Feed pump | Net | APS diesel rating |
| --- | ---: | ---: | ---: | ---: | ---: |
| 1 | 15 kW | 10.79 kW | 1.60 kW | 9.19 kW | 8 kW |
| 2 | 30 kW | 27.47 kW | 1.60 kW | 25.88 kW | 18 kW |
| 3 | 45 kW | 47.07 kW | 1.60 kW | 45.47 kW | 32 kW |

The reactor debits fuel before depositing heat. It transfers heat once through the native fluid solver, where steam expansion debits fluid work before the turbine makes electrical output. The industrial generator's electrical offer is capped by both the nameplate and available shaft energy. Use the measured turbine and pump terminals to compare loads on a shared electrical or steam system. A boiler, another reactor or a shaft train sharing the steam circuit prevents attributing direct electrical output to one reactor.

In the player-built loop, a short Grade 3 inlet surge exceeded the turbine's casing rating with the steam line's 12 bar relief installed. The industrial turbine now has its own 14 bar inlet relief. It uses the native pressure regulator to release fluid and enthalpy in the same solve. The protected controller also watches pressure at the source vessel and reduces fuel work as the hottest reactor reading rises from 650 K to 750 K. The steam outlet gauge can read below the pressure in the source vessel. Both pressures are under Fluids → Reactor circuit. Normal steady inlet pressure in the dedicated benchmark was 4.42–6.37 bar. The turbine nameplate, conversion efficiency, electrical limits and 25 bar casing-failure rule are unchanged.

The packaged Survival replay used the same three load-bank settings. Each grade averaged 15 live terminal samples over about 81 seconds. The feed pump drew 1.60 kW throughout. One Start carried the installation through both grade exchanges. The spent inventory increased by exactly two.

| Grade | Gross turbine | Measured net | Delivered to load |
| --- | ---: | ---: | ---: |
| 1 | 11.06 kW | 9.46 kW | 11.04 kW |
| 2 | 28.04 kW | 26.44 kW | 27.91 kW |
| 3 | 46.00 kW | 44.40 kW | 45.45 kW |

At the same Grade 3 load, the client set the master to 76% insertion and measured 8.65 kW at the load after settling. With the banks commanded back to 0%, the first sample after the adjustment was 13.97 kW and a later sample reached 35.43 kW. The server recorded rod travel and the higher request before the turbine and electrical circuit settled.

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

## APS-03 advanced storage

Standard batteries use the native 48 V class. Industrial containers use the native 400 V class. Capacity is nominal from a fresh cell at full charge and before terminal losses or the low-charge reserve. Rated durations are capacity divided by the power ceiling. Charge and discharge share the ceiling.

| Chemistry | Donor battery kWh / W | Selected battery kWh / W | Battery minutes | Donor container kWh / kW | Selected container kWh / kW | Container minutes | Donor rated efficiency / life multiple |
| --- | --- | --- | --- | --- | --- | --- | --- |
| Lead-acid | 0.0600 / 375 | 0.0600 / 375 | 9.6 | 1.782 / 5.346 | 1.782 / 4.5 | 23.8 | 90% / 1.5× |
| Nickel-cadmium | 0.0447 / 500 | 0.0447 / 500 | 5.4 | 1.327 / 13.266 | 1.327 / 8 | 10.0 | 93% / 4× |
| Lithium-ion | 0.1000 / 500 | 0.1150 / 500 | 13.8 | 2.970 / 11.138 | 3.416 / 6 | 34.2 | 97% / 2× |
| LiFePO4 | 0.1000 / 750 | 0.1000 / 750 | 8.0 | 2.970 / 17.820 | 2.970 / 9 | 19.8 | 97% / 6× |

Lithium-ion holds 15% more energy than LiFePO4 so its longer runtime comes with lower permitted power, lower service life and the donor's venting and heat behavior. Nickel-cadmium retains the lowest cold resistance penalty and Lead-acid retains the greatest deep-discharge wear. The efficiency figures size the donor's internal resistance at rated current. Actual losses are based on solved current and can rise with cold cells or current limiting.

The largest bank is 22.5 A at nominal voltage. The copper 8 AWG 600 V recipe stock is rated for 40 A. Select gauge for the complete feeder, including parallel banks. The existing small copper and aluminum busbars are rated for 180 A and 144 A respectively. A bank consumes 27 batteries to craft. Its ceiling stays below the existing 10 kW Programmable UPS, and it stores less than the existing 16–64 kWh LiFePO4 storage classes. The existing 108 kW Large Generator can charge several banks through appropriate voltage conversion. A bank supplies finite stored work and requires a generator or other source to recharge. The future hybrid inverter should read the bank's actual voltage and power limits.

The standard lead-acid recipe adds a Machine Block to the donor pattern. The legacy Cost Oriented Battery retains its cheaper starter recipe, initial charge and float behavior. Nickel-cadmium uses iron and redstone. The two lithium chemistries use an Advanced Chip and the donor's lapis-dust fallback, with coal for lithium-ion and iron for LiFePO4. The large enclosure also consumes a separate BMS, two 8 AWG cable items and three iron plates. At nominal current, mild temperature and middle charge, the default aging factor gives a nominal half-life of 30, 80, 40 and 120 simulated hours respectively. Hot, cold and deep cycling change those lifetimes.

## APS-04 generation and conversion

| Equipment | Reference | Destination selection |
| --- | --- | --- |
| Permanent-Magnet Wind Turbine | Donor 1 kW, 50 V class with 10 m/s rated wind and 25 m/s cut-out | 1 kW, 48 V nominal at 10 m/s rated wind, 58.4 V open-circuit ceiling, 20.83 A delivered limit. Draw only work the rotor can supply. Uses the donor advanced motor, alloy, iron and advanced machine block recipe. The existing 160 W compact wind turbine retains its lower crafting tier. |
| Official PV and MPPT | Donor monocrystalline 598 W before configured scaling, with its maximum near 80% of open circuit. The native fixed and rotating 2×3 panels are nominally 1.44 kW, 90 V MPP and 111 V open circuit before configured scaling. | Keep the official PV solver and its charge limits. The monitored 48 V LiFePO4 case accepted 241.8 W from the native advanced controller at its 5 A default. The controller converted 250.3 W input to 242.8 W output at its existing 97% rating. |
| Diesel sets | Small 10 kW / 800 V, medium 25 kW / 800 V, large 60 kW / 3.2 kV. Donor idle consumes the equivalent of 8% of rated output and higher tiers gain 3.25/3 and 3.5/3 in fuel efficiency. | 8, 18 and 32 kW at 400 V, or 20, 45 and 80 A nominal. Capacities 8, 16 and 32 buckets. Efficiencies 32%, 34.67% and 37.33% of configured diesel heat. Full-load use is about 4.26, 3.93 and 3.65 buckets per kWh. Uses the donor compact generator and advanced chip pattern with compatible native cable and busbar material. The medium and large recipe each require two engines from the previous tier. |
| Grid-tie / off-grid inverters | 200 V grid-tie and off-grid at 4 kW inferred from a 20 A output. 800 V grid-tie at 10 kW inferred from 12.5 A. | 230 V 4 kW grid-tie and isolated 4 kW off-grid. 400 V 10 kW grid-tie. The native PV DC link takes 98% before the 97% inverter stage. Combined stage ceiling is 95.06% before cable loss. |
| Hybrid cabinets | Donor 200 V 8 kW and 800 V 40 kW, each with corresponding bank assumptions. | 230 V 6 kW with a 48 V bank, or 400 V 15 kW with a 400 V bank. Floor and wall sharing one rating. From a connected bank the actual current and storage caps govern output (750 W for a single LiFePO4 battery and 9 kW for a single LiFePO4 container). Uses the donor MPPT, BMS, ATS, control and chassis progression. |
| Central and string equipment | Donor central 60 kW at 3.2 kV. String box 3 × 8 A, recombiner 4 × 24 A. | Central rated 24 kW on the established 3,200 V generator/feeder class. The string box is 3 × 16 A and the recombiner is 4 × 48 A to accommodate the native 16 A large-panel strings. Select a feeder and busbar for combined current. All new PV inputs are at most 600 V. |

The 300 W 48 V and 1.5 kW 230 V fuel generators remain low-cost sources. Existing 240 V gasoline standby begins at 10 kW, with larger tiers retained. Its native tank converts 25% of registered fuel heat. A 4 kW resistive load on the 400 V diesel ATS case drew about 3.994 kW. The engine delivered 24.18 kJ and its tank debited 30.23 kJ of available electrical work including cranking and idle. The existing 160 W wind turbine and 20 kW 3.2 kV utility wind turbine cover different sites and progression. The Large Generator is rated 108 kW at 3.2 kV when its turbine and fuel train can sustain the required shaft work. Nuclear electrical output depends on grade, steam production, turbine and load. Refer to the qualified full-plant references for measured sustained operation. [Native steam station](../forkpatch-port/large-steam-station-progress.md) · [Nuclear verification](../nuclear/TEST_PLAN.md)

The integrated fixture compares sources at a common protected load of 320 W. Wind delivered 750 W at its terminal and 721 W reached the 48 V battery through the paid feeder and wiring loss. The diesel uses a separate native one-way step-down for the 230 V installation. Its distinct 400 V ATS benchmark compares an equal 40 Ω load at the generator and utility terminals. The 400 V hybrid's managed charge benchmark reached 8.9996 kW at the LiFePO4 terminals and remained within the existing 9 kW cap.

The APS-05 coupled PV check adds 0.10 Ω of series impedance to the 400 V hybrid's PV charging stage, with that winding loss booked as heat. The added impedance stabilizes the parallel controlled DC ports. At 25 A it accounts for at most 62.5 W in this resistor. Direct AC charging uses its prior separate path. The nameplates, battery limits and converter efficiency ceilings are unchanged.

## APS-05 industrial distribution

Currents below are per conducting path. Board service is single bus voltage. Use the existing American panel for two 120 V legs and 240 V split-phase loads.

| Equipment | Donor comparison | Native service | Branch settings | Incomer settings and coordination |
| --- | --- | --- | --- | --- |
| Industrial Breaker Box | 50 V model, eight 2–20 A breakers | 48, 120, 230 V (default 48 V) | Three ways, 2–20 A, default 16 A | 16–40 A, default 16 A. Way magnetic 0 s, incomer 0.1 s. |
| Industrial Sub-Main Board | 50, 200, 800 V. The 200 V donor used three ways up to 80 A and incomer up to 240 A | 120, 230, 240, 400 V (default 230 V) | Three ways, 10–40 A, default 16 A | 32–80 A, default 32 A. Magnetic 0.1/0.2 s. |
| Industrial Sub-Main Cabinet | Cabinet shared the wall board's settings | 230, 240, 400 V (default 400 V) | Three ways, 16–63 A, default 16 A | 50–125 A, default 50 A. Magnetic 0.1/0.2 s. |
| Industrial Main Distribution Board | 200 V donor four 80 A ways and 320 A incomer. The 800 V donor used 50 A ways and 200 A incomer | 230, 240, 400 V (default 400 V) | Four ways, 25–100 A, default 25 A | 80–180 A, default 80 A. Magnetic 0.3/0.4 s. |
| Enclosed Copper Busway | Donor 800 V enclosure and arm fittings | 800 V maximum, 125 A continuous | Native 60 mm² copper substrate. Conductor retains native temperature-dependent resistance. | 105 °C enclosure limit, upstream protection still required. |
| Voxel conduits | Eight power circuits or four higher-current feeders | Existing 8C 18/20 AWG and native four-core feeder stock | 8C 18 AWG 7 A and 8C 20 AWG 5 A, both 300 V. Copper 8/3, 6/3 and 4/3 are rated 40, 60 and 80 A at 600 V. | Color-coded circuits retain native resistance, thermal physics, stock and routing. |
| Modular transformer adjustment | Donor automatic ±8 steps of 1.25%, 1.5% band, 5 s delay | Existing native nameplate voltage and winding ratings | Native ±4 steps. Automatic mode is off by default and requires live output. | Existing winding overcurrent, overvoltage and oil protection keep priority. |

A 400 V cabinet at a 50 A incomer can serve 20 kW before voltage drop and losses. The largest 400 V main incomer can distribute 72 kW, which is throughput supplied by connected equipment. The 4.5–9 kW battery container capability, generator fuel consumption and nuclear sustained limits are unchanged. Choose breaker settings from the smallest protected conductor or load. The board's maximum switch setting is higher than some supported AWG feeder ratings.

The recipe audit replaced unreachable compatibility-cable ingredients with obtainable AWG stock in the affected panel meters, diesel sets, solar converters, combiner and cabinet progression. The substitutions change crafting inputs. The electrical nameplates, wire curves and registry entries stay at their qualified values.
