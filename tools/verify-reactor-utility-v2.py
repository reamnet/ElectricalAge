#!/usr/bin/env python3
"""Inspect, launch, and verify a packaged Reactor and Utility Refinement V2 candidate."""
import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import sys
from zipfile import ZipFile

APS = "74c545dee0fe2e801458bd49ebc7cd18f4271dfb"
APS_HASH = "b572c52b08516b59e26379d1ddef70a3d3df137418565e131ed5bdc35da6eb24"
RETIRED_RECIPES = {
    "data/eln/recipe/fault_indicator_pole.json",
    "data/eln/advancement/recipes/misc/fault_indicator_pole.json",
}


def digest(path):
    with Path(path).open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()


def verify_archive(candidate, prior):
    assert digest(prior) == APS_HASH, "APS input checksum mismatch"
    revision = subprocess.check_output(["git", "rev-parse", "HEAD"], text=True).strip()
    subprocess.run(["git", "merge-base", "--is-ancestor", APS, revision], check=True)
    with ZipFile(candidate) as jar, ZipFile(prior) as aps:
        assert jar.testzip() is None and len(jar.namelist()) == len(set(jar.namelist()))
        assert f"commit={revision[:12]}\n".encode() in jar.read("eln-build.properties")
        assert f"commit={APS[:12]}\n".encode() in aps.read("eln-build.properties")
        before = json.loads(aps.read("eln-ids.json"))
        after = json.loads(jar.read("eln-ids.json"))
        source = json.loads(Path("src/main/resources/eln-ids.json").read_text())
        assert after == source and all(after.get(key) == value for key, value in before.items())
        additions = {"eln:shared_item@7897", "eln:transparent_node@5340", "eln:transparent_node@5344"}
        sync_upstream = os.environ.get("ELN_RUV2_UPSTREAM")
        retired = RETIRED_RECIPES
        if sync_upstream:
            assert digest(prior) == APS_HASH
            subprocess.run(["git", "merge-base", "--is-ancestor", sync_upstream, revision], check=True)
            previous = "dc48f79343f609e4225c2624e5d84e020abed884"
            old_ids, new_ids = [
                json.loads(subprocess.check_output(["git", "show", f"{commit}:src/main/resources/eln-ids.json"]))
                for commit in (previous, sync_upstream)
            ]
            upstream_additions = set(new_ids) - set(old_ids)
            assert all(after.get(key) == new_ids[key] for key in upstream_additions)
            additions |= upstream_additions
            retired |= {"data/eln/recipe/pipe_kit_alloy.json", "data/eln/recipe/pipe_kit_large_alloy.json"}
            custom = json.loads(subprocess.check_output([
                "git", "show", "01515f945728db9333bf0c603c303c201cca3b27:src/main/resources/eln-ids.json"
            ]))
            assert all(after.get(key) == value for key, value in custom.items())
        assert set(after) - set(before) == additions
        paths = set(jar.namelist())
        protected = {name for name in aps.namelist() if re.match(r"(?:data/eln/|assets/eln/(?:items|blockstates)/)", name)}
        assert protected - paths == retired, sorted(protected - paths)
        assert not retired & paths
        for path in ("assets/eln/items/fault_indicator.json", "assets/eln/items/fault_indicator_pole.json",
                     "data/eln/recipe/fault_indicator.json", "data/eln/recipe/recover_fault_indicator.json",
                     "data/eln/tags/block/nuclear_sandbox_breakable.json", "META-INF/neoforge.mods.toml",
                     "assets/eln/items/industrial_steam_turbine.json", "assets/eln/items/reactor_feed_pump.json",
                     "data/eln/recipe/400v_industrial_steam_turbine.json", "data/eln/recipe/400v_reactor_feed_pump.json"):
            assert jar.read(path), path
        if sync_upstream:
            model = "assets/eln/model/nuclear_main_console"
            obj = jar.read(f"{model}/nuclear_main_console.obj")
            origins = jar.read(f"{model}/nuclear_main_console.txt")
            assert jar.read(f"{model}/tex.png").startswith(b"\x89PNG\r\n\x1a\n")
            wing_parts = (
                "water_open water_close water_up water_down steam_open steam_close steam_up steam_down "
                "load_fuel take_spent auto_refuel spent_extract pump_up pump_down turbine_up turbine_down "
                "load_up load_down equipment_auto equipment_manual event_arm event_pause event_up event_down"
            ).split()
            assert all(f"control_{part}".encode() in obj and f"control_{part}".encode() in origins for part in wing_parts)
        assert not any(name.startswith(("world/", "run/", "logs/")) or name.endswith("server.properties") for name in paths)
        licenses = sorted(name for name in aps.namelist() if not name.endswith("/")
                          and name.startswith(("assets/eln/licenses/", "META-INF/licenses/")))
        for path in licenses:
            assert jar.read(path) == aps.read(path)
    print(f"Source {revision}")
    print(f"Preserved {len(before)} APS registry identities, including the standalone fault pole")
    print(f"Preserved {len(licenses)} bundled license and attribution files byte for byte")
    print(f"Archive size {Path(candidate).stat().st_size} bytes")
    print(f"Archive {candidate}\nSHA-256 {digest(candidate)}")


def packaged(candidate, fixtures, output, selection, sandbox, *companions):
    output.mkdir()
    mods = output / "mods"
    mods.mkdir()
    shutil.copyfile(candidate, mods / "eln.jar")
    for companion in map(Path, companions):
        shutil.copyfile(companion, mods / companion.name)
    config = output / "config"
    config.mkdir()
    enabled = "true" if sandbox in ("on", "effects-off") else "false"
    effects = "true" if sandbox == "on" else "false"
    amount = 2 if sandbox == "on" else 0
    (config / "eln-synced.toml").write_text(
        f"[nuclear.hazards]\nenabled = {enabled}\nfailureMarkers = {enabled}\n"
        f"[nuclear.hazards.sandbox]\nenabled = {enabled}\nreactorDamage = {enabled}\n"
        f"instability = {enabled}\nmeltdown = {enabled}\nblastEffects = {effects}\n"
        f"blockDamageLimit = {amount}\ndebrisCount = {amount}\ncontaminationTicks = {amount * 50}\n"
    )
    runtime = Path(os.environ.get("ELN_PACKAGE_RUNTIME", fixtures / "build/nuclear-queue-b/package-runtime.json"))
    args = json.loads(runtime.read_text())
    assert all(Path(path).is_file() and "/build/classes/" not in path and "/build/resources/" not in path
               for path in args[args.index("-cp") + 1].split(os.pathsep))
    args = [arg for arg in args if not arg.startswith("-XX:ActiveProcessorCount=")]
    args[1:1] = ["-XX:ActiveProcessorCount=2", "-Dneoforge.enableGameTest=true", "-Dneoforge.enabledGameTestNamespaces=eln",
                 f"-Deln.gametests={selection}", f"-Deln.golden={Path('golden/1.12').resolve()}"]
    program = output / "program.txt"
    program.write_text("net.neoforged.fml.startup.GameTestServer\n")
    return subprocess.call(args + ["@" + str(program.resolve())], cwd=output)


def verify_evidence(candidate, native, sandbox, restart):
    sha = digest(candidate)
    reports = [json.loads((directory / "reactor-utility-results.json").read_text()) for directory in (native, sandbox, restart)]
    assert all(report["jar_sha256"] == sha for report in reports)
    general, hazard, restored = reports
    for grade in range(1, 4):
        samples = general[f"grade_{grade}"]
        assert len([sample for sample in samples if sample["load_w"] > 10]) >= 2
        assert 'reason: "CHARGE_COMPLETE"' in samples[-1]["server_state"]
    assert general["observer_denied_start"] and 'reason: "EMERGENCY_BUTTON"' in general["emergency_stop"]
    assert 'reason: "OPERATOR_STOP"' in general["restart_then_stop"] and general["pump_manual"]
    assert all("setting:0.5" in general[f"valve_{role}"] for role in (0, 2))
    assert "Throttle (50%)" in general["turbine"]
    load = general["load_bank_half"]
    assert load["volts"] > 8 and 285 <= load["equivalent_watts"] <= 315
    assert "De-energized" in general["pole_attachment"]
    for key in ("evicted_charge", "reactor_identity", "equipment_links"):
        assert general[key] == restored[key], key
    assert 'reason: "MELTDOWN"' in hazard["sandbox"]
    for directory, captures in (
        (native, ("az5-reset-blockers", "az5-reset-eligible", "pump-commanded-and-measured", "mounted-fault-indicator",
                  "native-valve-0-50-percent", "native-valve-2-50-percent", "turbine-native-throttle", "native-load-confirmed")),
        (sandbox, ("sandbox-failed-chassis",)),
        (restart, ("dedicated-restart-retained-board",)),
    ):
        for name in captures:
            assert any(path.read_bytes().startswith(b"\x89PNG\r\n\x1a\n") for path in directory.glob(f"*-{name}.png")), name
    print(f"Native reactor, pump, AZ-5, multiplayer and sandbox evidence matches {sha}")


def verify_fuel_evidence(candidate, native, restart):
    sha = digest(candidate)
    active, restored = (
        json.loads((directory / "fuel-results.json").read_text()) for directory in (native, restart)
    )
    assert active["jar_sha256"] == restored["jar_sha256"] == sha
    samples = active["samples"]
    for cycles in (1, 2):
        assert any(f"completed_cycles: {cycles}L" in sample["server_state"]
                   and 'state: "RUNNING"' in sample["server_state"]
                   and sample["load_w"] > 10 for sample in samples)
    assert 'fuel_wait: "WAITING_FOR_FUEL"' in samples[-1]["server_state"]
    assert 'completed_cycles: 3L' in samples[-1]["server_state"]
    assert "eln:nuclear_spent_assembly" in active["spent_chest"]
    assert 'state: "RUNNING"' in active["recovered"]["server_state"]
    assert 'state: "RUNNING"' not in active["reset"]["server_state"]
    assert 'reason: "EMERGENCY_BUTTON"' in active["reset"]["server_state"]
    for key in ("evicted_charge", "evicted_capacity", "evicted_fuel", "reactor_identity", "equipment_links"):
        assert active[key] == restored[key], key
    for directory, captures in (
        (native, ("fuel-assembly-running", "fuel-supply-interrupted", "fuel-resumed-without-start", "fuel-az5-reset-conditions")),
        (restart, ("fuel-after-dedicated-restart",)),
    ):
        for name in captures:
            assert any(path.read_bytes().startswith(b"\x89PNG\r\n\x1a\n") for path in directory.glob(f"*-{name}.png")), name
    print(f"Native fuel cycling, interruption, extraction, AZ-5 and dedicated restart match {sha}")


def verify_destruction_fluid_evidence(candidate, native, restart, disabled):
    sha = hashlib.sha256(candidate.read_bytes()).hexdigest()
    active, restored, off = [
        json.loads((folder / "destruction-fluid-results.json").read_text())
        for folder in (native, restart, disabled)
    ]
    assert all(report["jar_sha256"] == sha for report in (active, restored, off))
    assert active["scenario"] == "active" and restored["scenario"] == "restart" and off["scenario"] == "disabled"
    assert active["observer_denied"] and active["eviction"] and restored["marker_cleared_once"]
    assert all(active["both_flows"][side]["grams"] > 0 for side in ("inlet", "outlet"))
    for key in ("terminal_receipt", "saved_module", "saved_board_link"):
        assert active[key] == restored[key], key
    for folder, names in (
        (native, ("module-local-selected", "module-remote-selected", "board-fluid-flowing", "critical-damage", "terminal-blast")),
        (restart, ("module-after-dedicated-restart", "chassis-cleaned")),
        (disabled, ("hazard-settings",)),
    ):
        for name in names:
            assert any(path.read_bytes().startswith(b"\x89PNG\r\n\x1a\n") for path in folder.glob(f"*-{name}.png")), name
    print(f"Native fluid module and fictional hazard evidence matches {sha}")



WING_ACTIONS = {
    "water_open", "water_close", "water_minus_5", "water_plus_5",
    "steam_open", "steam_close", "steam_minus_5", "steam_plus_5",
    "load_fuel", "take_spent", "auto_refuel", "spent_extract",
    "pump_minus_5", "pump_plus_5", "turbine_minus_5", "turbine_plus_5",
    "load_minus_5", "load_plus_5", "equipment_auto", "equipment_manual",
    "arm_event", "pause_event", "event_minus_5", "event_plus_5",
}


def verify_wings_evidence(candidate, results):
    expected = digest(candidate)
    actions = set()
    for phase in ("fluids", "auxiliary"):
        path = results / f"wings-{phase}"
        current = json.loads((path / "wing-results.json").read_text())
        restored = json.loads((results / f"wings-{phase}-restart/wing-results.json").read_text())
        assert current["jar_sha256"] == restored["jar_sha256"] == expected
        assert restored["persisted"] and restored["console"] == current["console"]
        actions.update(current["physical"])
        for shot in ("full-console", "bottom-left-wing", "bottom-right-wing", "dashboard-wing-controls"):
            assert (path / f"Stage08A-{shot}.png").read_bytes().startswith(b"\x89PNG\r\n\x1a\n")
        if phase == "fluids":
            assert current["observer_denied"] and current["dashboard_valve_steps"] == [95, 100]
            assert sorted(current["new_console_orientations"]) == ["east", "north", "south"]
    assert actions == WING_ACTIONS, (WING_ACTIONS - actions, actions - WING_ACTIONS)
    print(f"All 24 physical controls, dashboard, four orientations and dedicated restart verified for {expected}")


if __name__ == "__main__":
    action, *args = sys.argv[1:]
    if action == "wings-evidence":
        verify_wings_evidence(*map(Path, args))
        sys.exit(0)
    if action == "archive":
        verify_archive(*map(Path, args))
    elif action == "packaged":
        raise SystemExit(packaged(*map(Path, args[:3]), *args[3:]))
    elif action == "evidence":
        verify_evidence(*map(Path, args))
    elif action == "destruction-fluid-evidence":
        verify_destruction_fluid_evidence(*map(Path, args))
    elif action == "fuel-evidence":
        verify_fuel_evidence(*map(Path, args))
    else:
        raise SystemExit("Expected archive, packaged or evidence")
