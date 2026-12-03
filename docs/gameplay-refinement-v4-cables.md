# Gameplay Refinement V4 cable architecture

The official reference is [`dc48f79343f609e4225c2624e5d84e020abed884`](https://github.com/Electrical-Age/ElectricalAge/tree/dc48f79343f609e4225c2624e5d84e020abed884), the local `upstream/develop` tip at integration. The V4 worktree starts from the qualified combined integration `6afbfdea2424a187f7b22e3ab32badb27dff1daa`.

## New standard and AWG cable routes

| Operation | Shared implementation |
| --- | --- |
| Click handling, route session, waypoints and held stock | `CablePlacer.ROUTE`, `RoutePlacer`, `KitSupply` |
| Hit selection and endpoints | `VoxelPick`, `CablePlacer`, `RouteView`, `Mimic` |
| Preview and validated placement | `RouteSync`, `ClientRoutePreview`, `RoutePreviewDriver`, `KitOutline`, `PlacementPreview` |
| Surfaces, corners, intersections and deliberate joins | `CableRouter`, `SurfaceRouter`, `RouteKind`, `JoinRun`, `Laying` |
| Shape, selection and rendering | `CablePart`, `CableHang`, `VoxelGeometry`, `VoxelNodeBlock`, `VoxelModel` |
| Live and stored connections | `CableNet`, `CableLinks`, `CableConnections`, `VoxelNode` |
| Client state, saves and chunk lifecycle | `VoxelPart`, `CablePart`, `VoxelNode`, `CableLinks` |
| Inventory debit, rollback and removal | `Laying`, `KitSupply`, `CableItems`, `VoxelNode` |

`CableSpec` supplies the profile to the kit, routing and part code. `UtilityCableDescriptor`, `UtilityCables` and `WirePhysics` retain the original registered items and describe conductor count, diameter, material, cross-section, resistance, electrical ratings, insulation and appearance. AWG parts keep their legacy wire IDs and paid lengths in the native part record. Stock is debited once for the routed centerline. Corner mesh fills carry zero additional debit. Creative geometry carries no refundable stock.

Multicore jackets share the route and geometry. Native conductors expose one load per core, and the common connector matches the core colors. A cable kit and an AWG spool can deliberately join through the same native join rules. Device endpoints continue through the existing terminal and pin interfaces.

Grid equipment still uses the existing overhead-span system through `GridElement`. To feed a modular busbar from a voxel run, connect the run to a cable-feed insulator and span overhead to another feed insulator mounted on the bar. The mounted insulator carries power into the existing rigid busbar connections.

## Removed player paths and compatibility code

| Implementation | Disposition |
| --- | --- |
| `AwgPlacementMode` and `AwgPlacementRadial` | Removed. Legacy item data may still carry the old mode flag, which has no effect on the new route. |
| `AwgRouteSpec` | Temporary adapter used only when a compatible spool begins on an existing `awg_cable` part. It calls the official router with the legacy layout and split transaction. A new native route cannot yet finish on a legacy part. |
| `AwgCablePart`, `AwgCableRun`, `AwgCableEdge` | Keep the original saved voxel format and legacy endpoint relationships, thermal and fault state, paid ledger, selection, and removal. Historical GameTests use the old placement methods to create and exercise fixtures. Ordinary placement does not expose those methods. |
| `AwgWireLength` | Preserves the old length record, converts spool meters to native lattice units, and preserves exact stock and refund precision. |
| `UtilityCableElement`, `UtilityCableRender`, `WireThermalLoad`, `WireThermalPhysics` | Keep pre-existing six-node elements, conductor matching, thermal state and tooling. The utility cable library also uses these for registered overhead and non-AWG service equipment. |
| `OutletWiring` and modular busbar pin interfaces | Preserve equipment-side terminal discovery and existing stored connections. Native AWG routes use the same interfaces as standard kits. |

In a legacy voxel save, two arms may share coordinates while retaining distinct attachment-face or corner channels. The old record also stores each arm's paid length, temperature, damage and fuse state. Reinterpreting those coordinates as native joins could connect unrelated conductors or lose paid ownership when a neighbor is unloaded. Existing legacy parts remain in that format. New routes started on ordinary surfaces, native cables or devices use `CablePart`.
