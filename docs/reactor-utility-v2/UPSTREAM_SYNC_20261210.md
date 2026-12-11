# December 10 upstream synchronization

| Reference | Revision |
| --- | --- |
| Refinement starting revision | `01515f945728db9333bf0c603c303c201cca3b27` |
| Last focused Main Console package source | `08283e3a88c686141322338b3c7a04066ae75879` |
| Previous fully qualified production revision | `5fe4c8f534ab65f3971ad682fff51714d44262d5` |
| Merge base and prior upstream integration | `dc48f79343f609e4225c2624e5d84e020abed884` |
| Pinned official `develop` | `ad2dfe5ef72ad25b1584926fca953e7ff61221f2` |
| Merge commit | `ee15a2138` |

The single fetch of the official branch matched the independently checked tip. The change spans 130 incoming commits and 297 upstream files. Minecraft remains 26.3. NeoForge moves from 26.3.0.75-beta to 26.3.0.119. Trainmod 0.8.4 joins the optional runtime matrix. Kotlin and the MNA solver are unchanged by the upstream range. No high-voltage solver modernization is included.

Upstream provides slab overhang clearance, shared corner filling and cable rests, stock-conserving pipe kits and pipe benders, pressure tank railcars, condensate exchange and return in steam risers, and pressure-vessel wreck rendering. It retires the two hand-crafted alloy pipe kit recipes in favor of the pipe bender. Legacy pipe item and placed pipe identities remain available to saves.

The merge resolved 29 overlapping files. The common route specification, geometry, rest, fold and clearance rules follow upstream. AWG retains its cable descriptors, isolated conductors, authoritative splice behavior, and paid centerline length. Decorative geometry does not charge cable stock. Claims checks run before the debit. Cable port connections still use the shared compatible-mask connection path, including the fork's multicore connectors. Upstream wreck state and the fork's power-cord data use separate publication flags. The legacy large turbine keeps its original model parts, while official turbines use upstream shell parts. Registry tags, model lists, localization and recipe viewers combine both sides.

Both previous archives passed their recorded SHA-256 checks in the original refinement worktree. The Main Console archive retains `1bea128356ec609cc2f6ec7405cba7ff196fb39a6483f1f23307ef61335e859a`. The production archive retains `99210c364b4aec36f56dd184f70b2bdf9f4b6d4f068f6b3ff82764759e6e97da`. The original worktree, its logs and its archives remain in place.

## Standalone qualification

From Ubuntu on the established Minecraft acceptance desktop, run the following from a clean integration worktree after reviewing the focused results. The runtime export uses the pinned build's Gradle classpath. The previous NeoForge runtime belongs to the archived candidates. Keep the older fixture worktrees and native worlds at their established sibling paths.

```bash
cd "$HOME/projects/electrical-age-port/ElectricalAge-upstream-sync-20261210"
source "$HOME/.config/eln/java-env.sh"
export DISPLAY=:0 ELN_NATIVE_X11_CLICKS=1
bash tools/verify-reactor-utility-v2.sh --upstream-sync-20261210
```

The profile runs the existing production gates sequentially with two Gradle workers. It adds the focused shared routing and 96 wing hitbox combinations, fresh packaged runtime export, all 24 native console actions, observer rejection, dedicated restart and Trainmod compatibility. It retains the baseline comparator for the detailed historical exceptions. Qualification artifacts and individual exit codes are stored under `.gradle/eln-reactor-utility-refinement-v2/`. Focused integration logs are under `.gradle/eln-upstream-sync-20261210/`.
