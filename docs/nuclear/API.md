# Nuclear gameplay contracts

The expansion's interfaces live under `mods.eln.nuclear`, outside the published EA API jar. The early-stage sections preserve the original design. The shipped contracts are in the Stage 04, Stage 06 and Stage 07 sections below.

## Registered today

| ID | Contract |
|---|---|
| Item `eln:nuclear_concentrate` | Reactor Concentrate, maximum 64 per slot. The default stack has grade 1. |
| Stack component `eln:nuclear_grade` | Integer 1, 2 or 3 in persistent and network data. Missing or invalid grading data on a grade-bearing item is unusable. The grade reader returns empty for ordinary items even if their stack has this component attached. |
| Recipe `eln:nuclear_concentrate` | One tungsten dust, one amethyst shard and one redstone dust yield one grade 1 concentrate. Its recipe-book entry unlocks from tungsten dust. |
| Blocks `eln:nuclear_ore`, `eln:deepslate_nuclear_ore` and item `eln:nuclear_raw_ore` | New Overworld ore veins yield raw ore. The existing powered macerator makes one grade 1 concentrate from one raw ore. |
| Device `eln:nuclear_centrifuge` | Transparent node 8300. Delivered EA energy upgrades a concentrate by one grade. The server owns its two slots, switch and component-bound paid work. |
| Device `eln:nuclear_rod_former` | Transparent node 8301. Delivered EA energy forms one rod from a blank and grade-bearing concentrate. |

`NuclearContent.registerMaterial` is the local declaration hook. Ungraded materials use the same stack and asset registration route and have no grade component. `NuclearGrade.read(ItemStack)` is the checked shared read for recipes, tooltips and future machines. A stack's normal prototype carries the default grade, so saving a grade 1 stack need not write an explicit component override. Explicit removals stay unusable. Do not infer grade from names, lore, custom model data, counts or stack order. Grade is a discrete rank and has no percentage or material-composition interpretation.

Nuclear English strings live in `NuclearLang.java` and the generated `src/generated/resources/assets/eln/lang/en_us.json`. Hand-authored recipes and corresponding unlocks live in `src/main/resources/data/eln/recipe/` and `advancement/recipes/misc/`. Use `{"neoforge:ingredient_type":"neoforge:components","items":"eln:nuclear_concentrate","components":{"eln:nuclear_grade":1}}` for an exact item and grade match, changing the item and grade for the recipe. The default partial match allows unrelated display components. Specify the grade in all graded recipe results so the data make preservation explicit. A recipe that reads graded inputs must preserve the grade and reject absent grades and mixed graded inputs.

## Queue A materials and recipes

| Item | Recipe or role |
|---|---|
| `eln:nuclear_rod_blank` | Ungraded. One `eln:alloy_plate` and one `minecraft:iron_nugget` yield two blanks. A blank carries no fuel budget. |
| `eln:nuclear_fuel_rod` | Grade-bearing. One blank and one concentrate of the matching grade yield one rod of that grade. |
| `eln:nuclear_fuel_assembly` | Grade-bearing. Two fuel rods of the same grade and one `eln:alloy_plate` yield one assembly of that grade. |
| `eln:nuclear_ore`, `eln:nuclear_raw_ore` | Stage 03 adds the ore, block item and raw drop together with loot and worldgen. Raw ore is ungraded. |

The hand recipes are shaped as a single row for the assembly (rod, plate, rod) and shapeless for blanks and single rods. Recipe IDs are `eln:nuclear_rod_blank`, `eln:nuclear_fuel_rod_grade_1` through `_3`, and `eln:nuclear_fuel_assembly_grade_1` through `_3`. These fixed-grade recipes use the same yield for each grade. The centrifuge provides survival access to grades 2 and 3.

## Future runtime and save contract

The Stage 04 foundation registers `eln:nuclear_reactor` and `eln:nuclear_spent_assembly`. Reserve `eln:nuclear_control_panel` and `eln:nuclear_annunciator` for linked devices. The reactor uses native block-entity registration. Use `eln:nuclear_contamination` for the proposed level saved-data key.

- Only the server decides lifecycle, grade upgrades, paid work, heat, item consumption, exposure and world changes. Vanilla inventory or menu actions present intent. Start requires a valid formed, loaded and cooled reactor, an authorized open menu and a usable active charge or an acceptable fuel assembly. The control panel can request stop while the reactor is running. Check ownership, distance, same dimension, reactor identity and menu/session on every control action.
- The centrifuge upgrades one concentrate by one grade per completed operation, up to grade 3. Validate source and output first, account for delivered (not requested) EA joules, store work bound to the operation's input, then commit consume and produce together. A blocked output, input swap, cancellation or repeat packet cannot produce fuel or preserve unearned work. Forming and assembly preserve grade.
- The server-side reactor origin owns the fuel queue, one consumed assembly's active budget and the spent output. Move exactly one assembly from inventory into the active charge when starting a new charge. Resume a partial charge from its existing budget. Store grade and remaining integer game work units in the active charge. Per loaded server tick, subtract no more than the available budget and post no more than the corresponding native heat. Book residual heat from the same finite budget. A spent charge yields at most one spent assembly. If the output is full, keep one saved pending output and refuse another burn. Restarting, reconnecting, breaking and invalidating the footprint must not reissue the consumed assembly or the spent output.
- `OFF`, `RUNNING`, `COOLDOWN`, `DAMAGED` and `FAILED` are named, stable saved state strings. Stop or unload disables active heat immediately. Residual heat persists through shutdown and the next loaded cooldown. A reload always requires deliberate rearming. A dry controller under active or residual heat accumulates damage with a bounded per-tick change. Damage remains after cooling. Higher grade increases game heat potential, direct-inventory exposure and cooling demand. Running out of water with the reactor cold causes no damage.
- Store versioned controller fields under one `nuclear` compound in the owning element's NBT. Version 1 adds `version`, `state`, `damage`, `residual_work`, `active_charge` (grade and remaining work), `pending_spent` and the controller binding identity. Use the native inventory, thermal and vessel serialization for those systems. Missing new state loads cold and off; unknown/corrupt active state resolves to a disabled recovery state and cannot award fuel or heat. Do not rewrite old EA keys or infer fuel from a previously rendered state.
- Control and annunciator bindings include the position and stable controller identity, and are resolved afresh in loaded chunks of the same world. Use a first-layout range cap of 64 blocks and at most one control action per player per 4 ticks. State changes publish promptly, numeric telemetry at most once per 10 ticks. World access, inventory ticking and fluid transfers do not force chunks or simulate an offline backlog.
- Direct player inventory exposure uses a bounded scan at the configured game-tick interval. Keep the top-level slot scope explicit in tooltips. Do not recursively traverse arbitrary modded containers. The controller's failure latches once, independently of whether world effects are enabled.
- The original future-stage proposal included optional owned-block damage, marker expiry and cleanup before any change in defaults. See the [Stage 06 server adapter](#stage-06-server-adapter) for the shipped switches, marker size and retention contract. The [Stage 07 integration plan](STAGE07_INTEGRATION.md#roadmap-disposition) records remaining policy decisions.

All work, exposure and damage units in the expansion are fictional. At the solver boundary use EA's existing native joules, watts and fluid quantities. Separate heat generation, residual reserve, measured shell transfer, condensation, venting and unavoidable modeled losses in the accounting. Grade steps, processing cost, coolant demand and failure tuning must be established against in-game balances.

## Stage 03 powered rod former

`RodFormerRecipe` is the internal material contract. Its slot constants identify the blank at 0, concentrate at 1 and output at 2. It accepts a real blank and a real concentrate of any supported grade. `assemble` yields one fresh fuel rod with the same grade. Item components participate in binding the work to its inputs. The output uses the normal rod's components plus the checked grade. Stage 03 retains hand forming as described in the [survival progression decision](ARCHITECTURE.md#stage-03-survival-progression).

Queue B supplies the following server-side pieces.

- `RodFormerInventory(TransparentNodeElement host)` uses the three slot constants, the existing 64-item inventory limit and the standard transparent-node inventory. Any face may insert the valid item for either input slot and extract only output. Menu slots will reuse the same item predicates.
- `RodFormerWork()` uses `COST_JOULES = 80_000` as a first fictional game balance. `RodFormerWork(double costJoules)` validates a finite positive work cost. The installed device will choose its cost when it creates the work state.
- `tick(Container inventory, boolean enabled, double maxRequest, DoubleUnaryOperator takeJoules)` runs once on the server thread after the EA machine books delivered energy. Compare both input identities and full component maps independently using count-one copies. Changing counts alone preserves work while each input remains present. Removing or changing either bound input cancels that work. Disable, lack of delivered energy or output backpressure pauses a valid operation.
- Check the real inputs, full product components and available output capacity against both the item and inventory limits before asking for energy. Ask for at most the unpaid remainder and the supplied per-tick maximum. Ignore nonpositive and nonfinite requests or deliveries and deliveries above the request. Recheck both inputs and output after the energy callback. When fully paid and still valid, consume exactly one of each input, publish one rod and clear the operation before another tick can commit. If only output became blocked, retain paid work and commit once after space returns.
- `paidJoules()` reports work in progress. `write(CompoundTag tag)` and `read(CompoundTag tag)` manage the operation's own compound. Use `version` integer 1, `blank` and `concentrate` registry-aware stack tags (via `Utils.saveItem` and `loadItem`), and double fields `cost` and `paid`. Write only a valid paid operation. A subsequent write with no work clears those keys. Restore only a known version, two valid bound inputs, the same configured cost and finite `0 < paid <= cost`. Revalidate against the actual inventory on the first tick before any commit. The owning element will persist the inventory and enabled switch separately.

The registered element uses a 230 V, 2 kW EA consumer with `Brownout.SLOW`, left and right power flanks and the standard machine switch. It requests only the per-tick rated limit or the smaller unpaid remainder. The synced config `nuclear.rodFormerJoules` defaults to 80,000 and accepts 1 through 1,000,000,000. Changing that cost clears an operation paid at the old cost. The element saves its switch, inventory and versioned work under the existing node, with the work compound at `rodFormerWork`. The standard sided item capability and inventory menu share the item rules. JEI's nuclear processing category uses the live grade transforms and configured energy cost when it builds its rows.

`RodFormerDisplay` publishes the state's ordinal, paid progress fraction and measured draw after the standard node header. `RodFormerRender` uses the same snapshot for the model and the registered screen, and the normal menu synchronizes all three inventory slots. The [asset contract](ASSETS.md#stage-03v-rod-former-handoff) defines the presentation. The dedicated GameTests cover both the work contract and the placed machine.

## Reactor save values

The later controller can use `NuclearReactorState.parseSavedName(String)` for the five exact stable names above and `NuclearActiveCharge(int grade, int remainingWork)` for an immutable active charge. The charge accepts only a checked grade and positive integer work. Its `write(CompoundTag)` and static `read(CompoundTag)` use exact NBT integer fields `grade` and `remaining_work` in the active charge compound. Invalid data returns an empty `Optional`. The controller will own recovery, distinguish a missing field from a corrupt one and handle pending spent output separately.

## Stage 04 programming interfaces

| Interface | Contract |
|---|---|
| `NuclearReactorFootprint(origin, front)` | `cells()` is an immutable list of 27 world positions including the controller. `at(x,y,z)` uses the EA front-XN transform. `waterInlet()` and `steamOutlet()` supply an occupied position and outward EA face. `recognize(probe)` returns `FORMED`, `SUSPENDED` for unavailable cells, or `INVALID` for any confirmed mismatch. |
| `NuclearReactorContent` | Registers controller block, kit, controller block-entity and menu as `eln:nuclear_reactor` in their respective registries. The reservation and reservation block-entity use `eln:nuclear_reactor_fragment`. `eln:nuclear_spent_assembly` is an ungraded item. The registered block-entity types and menu are available through `CONTROLLER_TYPE`, `FRAGMENT_TYPE` and `MENU` for the client wiring. |
| `NuclearReactorBinding.CODEC` | Round-trips the fields `dimension`, `position` and `identity`. Use `NuclearReactorController.resolve(level, binding)` for exact UUID lookup in the supplied loaded dimension. There is no coordinate-only fallback. |
| `NuclearReactorControls.read(level, access, binding)` | Read-only status query for an access point within 64 blocks, in the same level and in a loaded chunk. A failed lookup returns an unavailable snapshot with no numeric readings. |
| `NuclearReactorMenu.open(player, access, binding, witness)` | Opens a server session for the placer or a gamemaster who can interact at the access position and is within 8 blocks. A linked panel supplies a live `AccessPoint` witness that rechecks the panel and its binding. The local witness requires the access position to be the controller origin. Each open generates a new session UUID. A linked menu exposes controls only. The local controller menu also carries inventory slots. |
| `NuclearReactorControls.Request` | `eln:nuclear_reactor_action` carries the menu ID, session UUID, and action byte. IDs 0 and 1 mean `START` and `STOP`. Handling requires the open menu, same current controller instance, current witness and an authorized player. At most one valid intent reaches the machine per player per four server ticks. |
| `NuclearReactorStatus` | Publishes `formed`, `available`, stable `state`, remaining integer work, shell kelvin, water fraction, outward water vapour in EA steam mB/s, and damage from 0 to 100. State and availability changes publish promptly. Numeric samples publish at most once per 10 loaded ticks. On an availability change readings can be zero until the next sample. The update tag carries only `status`. |

### Placement, ownership and inventory

Normal item use checks all cells for loaded chunks, world bounds, permissions, reservations, entities and empty space. All nine bottom cells require sturdy support. NeoForge's multiblock placement event can cancel the provisionally created blocks and the item decrement together. Every placed fragment records the controller UUID. A known mismatch invalidates the formation even if another cell is unloaded. A replacement at the same position receives a new UUID. A dismantled controller releases its kit when broken and drops its surviving inventory. A partially spent charge has already consumed its source item. An undelivered spent result drops once if the controller itself is broken.

Menu and sided automation share fuel slot `0` and spent slot `1`. Only the Stage 03 assembly item carrying a checked grade can enter the fuel slot. Face-based automation inserts into fuel and extracts only spent assemblies while the structure is available. The menu may recover existing stacks from a loaded dismantled controller. Stock Minecraft slot synchronization supplies contents to menu viewers. The tracking snapshot supplies status and is independent of viewer inventory.

### Work, save and solver bridge

A fresh grade-`g` assembly carries `4 × g × reactorFuelDurationTicks` fictional work. A loaded running tick spends up to `4 × g` work, retaining up to `g` in the existing 180-work reserve. The integer ledger carries hundredths of a work unit between ticks and credits heat only for paid whole units. Each released heat work unit adds 500 EA joules to the shell. A cooldown tick releases up to 3 reserve units. See [balance and duration](../aps/BALANCE.md#reactor-fuel-duration) for the grades and default.

An explicit Start requires water fraction at least `0.10 + 0.05 × g`, shell at or under 333.15 K, and no pending spent item. Automatic continuation can use a warm vessel and the same residual reserve when permission remains active and water and inventory conditions allow. The server thread performs spent deposit and fresh withdrawal through the same slot journals as native item automation. A dry active tick or heated cooldown can increase the fictional damage counter. Damage survives cooling and the controller latches `FAILED` at 100.

Save format 1 lives under `nuclear` with `version`, `state`, `damage`, `residual_work`, `active_charge`, `pending_spent`, `formed` and `binding`. Additional fields record the active `charge_capacity`, `fractional_work`, optional `carried_residual` and `completed_cycles`. A legacy active charge retains its exact work and uses the original `2400 × grade` capacity. The player UUID, fuel and spent stacks, operator settings and native shell/vessel fields have separate storage. A restored operating session is disarmed, and its reserve drains only after the loaded structure reconnects. A corrupt work record latches a zero-work recovery state. A blocked output retains one pending spent result and prevents another charge from loading while blocked. The owner clears this flag only on successful output delivery or dismantle drop.

`GhostPortHost.portsAt` is implemented by the fragment block entity. The pipe lookup uses its loaded, matching controller and the same EA centred flange convention as existing fluid devices. The isolated intake stub transfers only its measured water and the associated enthalpy. The native steam check valve allows the vessel to feed its dome stub and prevents downstream fluid from reaching the vessel. The measured wall exchange comes out of the EA shell load once. The server drops both ports and the shell load from the simulation during suspension. No offline backlog is simulated.

The controller, item, menu and packet are registered on both distributions. The client screen, in-world menu activation, separate panel and annunciator blocks, player exposure and world effects follow this foundation. The [asset contract](ASSETS.md#stage-04-terra-handoff) specifies how to wire the presentation.

### Native fixture conventions

- On Minecraft 26.3, `CompoundTag.getString/getInt/getDouble/getBoolean` return `Optional`. Use `.orElseThrow()` when testing a required key, `keySet()` for field names and standalone `put*` calls for mutations. Check exact NBT types with `instanceof IntTag`, `ByteTag` and the other tag classes when numeric coercion would hide a bad save. For a native block entity, start from `saveWithFullMetadata(registries)` before calling `BlockEntity.loadStatic` so the type ID is present.
- A bare valid path is a valid `Identifier` with the default namespace. Use a space or uppercase character for a malformed identifier test. Use `BlockPos.MutableBlockPos` for mutation and `.immutable()` for an owned copy. `TestContext.at` takes three coordinates. `ChunkPos` takes two chunk coordinates, and a temporary forced ticket uses the matched `addTicketWithRadius` and `removeTicketWithRadius` calls.
- Allow server ticks for formation before testing capabilities or requests. Place through normal kit use and assert an available baseline. Test a known good action before drawing conclusions from a refusal. A single bucket deposits 0.0675 native kg into the reactor, about 0.034 of its rated liquid fill before phase equilibrium. Use the startup threshold for the selected grade and give each action enough time to reach the handler outside the rate window. Expect immediate flags and separately timed numeric samples.
- Mutate active fluid nodes through `EaUnits.add` so the fixture books enthalpy and expands legacy mixture aliases. A raw `addMass` of crude oil stores an alias that the normal persistence pass converts to its component species. Use a registered individual species when testing exact native save and reload. `NuclearReactorCases` demonstrates real pipe access, raw bucket results, exact vessel save checks and the 0.1% aggregate water tolerance used for the closed test fixture.

## Stage 05I panels and client interaction

- Sneak-use a control console or annunciator item on the controller block as its owner or a gamemaster. The item stores the existing dimension, origin and UUID under `reactor_target` in its custom data. Place the linked device within 64 blocks in the same dimension. Break the device and link its item again to change the target. The loose device drops as an unlinked item.
- `eln:nuclear_control_panel` and `eln:nuclear_annunciator` share the native `eln:nuclear_panel` block-entity type. Each saves its target under `target`. Each polls loaded status on the server and publishes the existing `status` snapshot from its own block entity. A client can see that status outside the target's tracking range. Missing or stale targets clear the numbers without requesting a chunk load.
- Empty-hand use opens the owner menu at the controller or the slotless remote menu from the console case. The new session records its access position and current controller instance. A read-only console view can remain open while a target disappears. Control is enabled for players with a live authorized session. Reopening establishes a fresh session after target reload. The annunciator reports its state in the action bar and has no menu.
- Menu actions use the existing session request. The world console's Start and Stop use their native block interaction hit and share the controller authorization and rate limit with menu actions. The client plays button motion locally. The lamps and readings follow published server status.
- Housing shapes use Terra's authored cell table packaged under `assets/eln/model/nuclearreactor/`. The owner's renderer draws the entire assembly with rotated footprint bounds. Fragment update tags carry the cell offset and active pipe face, so the client's pipe preview can target the same centred flange as the server.

## Stage 06 programming contracts

Stage 06 uses a fictional exposure meter, protective equipment and containment. A point is an invented game score between 0 and 1,000. The game clock supplies the only timebase. The contracts below define the first data and test tasks. They reserve neither registry entries nor artwork.

| Surface | Contract |
|---|---|
| Exposure | A checked integer score, saved with version 1. A server sampler later applies a bounded change to online survival/adventure players at a fixed game-tick interval. Reset or clamp corrupt owner state at the load boundary. The pure value and codec reject values outside their domain. Player sync is a copy for presentation. |
| Source | An immutable `NuclearReactorBinding`, a strength from 0 to 1,000 and a radius up to 8 blocks. A local sample uses Manhattan distance, is zero outside the radius, and cannot read or create chunks. Use loaded source cells only. Cross-dimension matching happens before a sample reaches this value object. Sources do not spread. |
| Protection | A validated rating removes up to its value in points from the current incoming sample. Prevent a negative result. Equipment lookup, stacking rules, maintenance and damage belong to the later server adapter. Protection can never increase exposure. |
| Detector | A read-only sample with a nonnegative server tick, checked points and an explicit available flag. Unavailable carries zero points. A client can discard samples from an older tick. Packets are presentation only. Codecs are independent of channel registration in the first slice. |
| Waste | A sealed container's sole input accepts the exact existing spent assembly. The release path transfers only existing stacks, with native inventory size/predicate/transaction rules. Start with a shared stack predicate. The physical container, its appearance and acquisition follow the art handoff. |
| Failure | A receipt keyed by the reactor UUID with the game tick that latched it. Sol owns the loaded-only world application: mark receipt, attach one bounded hazard marker, and persist both in the same per-level saved record before later ticks can reconsider it. A repaired or reloaded controller cannot emit a second event for the same UUID. An administrator can disable creation of new markers. Effects stay within loaded cells and never request tickets. The first contract has no destructive world operation. |
| Configuration | Validate interval and caps before a server configuration can be applied. Configuration and scenario adapters may use smaller bounds. The documented hard ceilings apply even to malformed saves or packets. |

### Verified Minecraft 26.3 examples for local tasks

The snippets below match the working calls in `ReactorBindingDimensionTest`, `NuclearReactorCases` and the native menu. Use explicit preconditions and a valid control before each refusal path.

```java
var address = new NuclearReactorBinding(
    Identifier.fromNamespaceAndPath("minecraft", "overworld"),
    new BlockPos(-12, 63, 8), UUID.fromString("00000000-0000-0000-0000-000000000123"));
var tag = (CompoundTag) NuclearReactorBinding.CODEC.encodeStart(NbtOps.INSTANCE, address).getOrThrow();
assertEquals("minecraft:overworld", tag.getString("dimension").orElseThrow());
assertEquals(address, NuclearReactorBinding.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow());
var invalid = tag.copy();
invalid.putString("dimension", "Invalid Dimension");
assertTrue(NuclearReactorBinding.CODEC.parse(NbtOps.INSTANCE, invalid).result().isEmpty());
```

```java
var saved = panel.saveWithFullMetadata(ctx.level().registryAccess());
var restored = (NuclearPanelEntity) BlockEntity.loadStatic(pos, panel.getBlockState(),
    saved, ctx.level().registryAccess());
ctx.check("round trip keeps the binding", restored != null && panel.target().equals(restored.target()), "");
```

`CompoundTag.putInt/putString` are mutations. `getInt/getString/getBoolean` return `Optional` and `keySet()` enumerates keys. `CompoundTag.get(String)` returns a nullable `Tag`. `BlockPos.MutableBlockPos#set(int,int,int)` mutates, while `BlockPos.immutable()` returns an owned position. A bare identifier can be valid in the default namespace. For a packet round trip use `new RegistryFriendlyByteBuf(Unpooled.buffer(), ctx.level().registryAccess())` and release it in `finally`. A GameTest uses `ctx.at(int,int,int)`; it must place its real supports before the device and wait for the initial server tick. Exclude unrelated failures using the existing case gates. A retry should include the exact failing compiler signature or named assertion and its observed values.

Sol owns world sampling, saved-data ownership, registration, compatibility and failure scheduling. Terra owns the equipment and containment appearance. Qwen handles reviewed text-only value classes, codecs and tests. Items requiring new artwork will follow a Terra handoff.

### Stage 06 server adapter

`ElnConfig.nuclearHazards()` reads the existing synced server configuration under `nuclear.hazards`. Both `enabled` and `failureMarkers` default to false. The interval is 5–200 ticks, exposure cap is 1–1,000 points and radius cap is 0–8 blocks. Only online survival and adventure players receive automatic samples. Sampling follows advancing world ticks, including an explicit vanilla tick step. A frozen world clock cannot repeat its last sample. Login, reload and configuration changes accrue no backlog.

The native player attachment `eln:nuclear_exposure` stores the versioned `NuclearExposure` value. An invalid saved value resolves to zero. The normal player save and death copy preserve valid points. The server sends a checked play-phase update directly to the owner when the score changes and restores that view on login, respawn and dimension change. Initial entity tracking carries no exposure. `NuclearHazards.applySample(ServerPlayer, NuclearHazardSettings)` implements one authoritative sample and is available to dedicated fixtures. Production uses the normal server tick.

`NuclearHazards.reading(ServerLevel, BlockPos, NuclearHazardSettings)` returns read-only ambient points and the current nonnegative level tick. Disabled sampling or an unavailable cell produces an unavailable zero reading. A loaded, enabled cell with no source produces an available zero. The sampler uses the existing set of connected reactor owners and resolves their current bindings with loaded-only chunk lookups. RUNNING contributes 4 + 4 × grade points at the origin, COOLDOWN contributes 2, and other reactor states contribute zero ambient points. Each source falls off by the documented Manhattan rule. The ambient sum and accumulated exposure are capped by the server setting.

The highest exact carried rod or fresh assembly contributes 2 × grade. A spent assembly contributes 6, and the rest of the player inventory contributes zero. One equipped item tagged `eln:nuclear_protective_gear` gives a 6-point rating. Additional equipped copies do not stack. The sample applies protection once, then adds the remaining points or decays the stored score by one if the protected remainder is zero. This slice uses the stored score for presentation.

A loaded reactor entering FAILED can register one 24-point marker through `NuclearHazards.recordFailure(ServerLevel, NuclearReactorBinding, NuclearHazardSettings)`. Creation requires both settings and the current failed owner. A per-level `SavedDataType` at `eln:nuclear_contamination` serializes the receipt and marker radius in one version-1 record. Its 4,096-entry cap preserves the earlier receipts when saturated. A receipt keeps its original UUID and tick on duplicate requests. Existing markers remain sampleable when new markers are disabled. The sampler reads only their loaded source cells, applies the current radius cap, and never requests a ticket.

### Stage 07Q supporting equipment

The registered equipment IDs are `eln:nuclear_dosimeter`, `eln:nuclear_protective_vest` and `eln:nuclear_waste_locker`. All three have creative entries, survival recipes and recipe unlocks.

- The dosimeter reports the ambient reading at the holder's feet on normal use. It reports unavailable explicitly and uses the native item cooldown for 20 ticks. It uses the server action bar, and a client preview or unrelated packet cannot change the reading or player exposure. Keep the accumulated player exposure attachment separate from the ambient number shown by the tool.
- The vest occupies the chest slot. Only its equipped stack counts toward the existing tag-driven 6-point rating. It uses native equippable stack data. The current protection contract has no additional wear, custom packet or maintenance slot.
- The locker is one floor-supported native block with one stored stack under its block entity. Its logical inventory has no fluid or power ports. It accepts only valid spent assemblies through manual and native item automation paths. Automated transfer uses the existing WorldlyContainer transaction adapter. Save, reload, break and extraction transfer or drop only the exact stored stack. Loaded identity guards menu validity and cached automation; a replacement at the same coordinates has its own inventory and witnesses.
- A reduced or cleared fictional marker may keep its receipt as a tombstone so the same failed identity cannot recreate that marker. Gameplay removal, if implemented, is a loaded-only server action; receipt retention is part of the saved-data contract.

Stage 08 adds no registry IDs, packet identifiers or save fields. The loaded plant fixtures exercise the existing interfaces and leave the ownership and persistence contracts above in place.

## V4 operator controls

The existing `nuclear` work tag, vessel tag and two inventory slots keep their V3 meanings. The additive `operator` save stores manual or automatic selection, four actual and requested bank positions, demand and limit, auxiliary setting, inventory permission switches, latch, stop reason and lifetime paid work. A missing operator tag defaults to fully inserted rods and the compact console's automatic path. Loading never restores a running request or an armed external signal.

The work owner spends integer units of the same grade-specific charge. The controls provide a bounded percentage of the existing per-tick budget. A fractional carry prevents a sub-unit request from getting lost during continuous operation. Shutdown clears that carry and leaves the existing residual and pending spent assembly accounting intact. Cooldown continues through the existing fluid and shell solver.

A board or remote stores its installation UUID and a `NuclearReactorBinding`. The six board cells also share a facing and cell index. Session commands are accepted only when the current menu, session token, board instance, port of access and reactor binding still match. Physical commands enter through server-validated block use. AZ-5 bypasses the ordinary operator rate limit and latches inside the authoritative reactor. Operator snapshots include independently raised alarms and native process readings. Linked instruments hold the last server snapshot for presentation and clear the readings when the source becomes unavailable.

The board's rear auxiliary socket publishes a native redstone signal. The existing Redstone-to-Voltage Converter provides an ELN signal to compatible equipment. No remote panel owns a second valve, pump, electrical or fluid simulation.
