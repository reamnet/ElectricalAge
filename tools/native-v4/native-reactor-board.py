"""Capture the reactor console on disposable copies of player-built Minecraft plants."""
import importlib
import json
import os
import subprocess
import time
from pathlib import Path

v2 = importlib.import_module("native-reactor-utility-v2")
industrial = importlib.import_module("native-reactor-industrial")
fluid = importlib.import_module("native-reactor-destruction-fluid")
game = v2.game
scenario = os.environ.get("ELN_REACTOR_BOARD_SCENARIO", "console")
report = dict(v2.RESULTS, scenario=scenario)
test_settings = """[nuclear.hazards]
enabled = true
[nuclear.hazards.sandbox]
enabled = true
reactorDamage = true
instability = true
meltdown = true
blastEffects = true
debrisCount = 2
contaminationTicks = 100
"""


def capture(window, name, actor=game.builder):
    if os.environ.get("ELN_NATIVE_X11_CLICKS") == "1":
        game.keys(window, [])
        active = subprocess.check_output(["xdotool", "getactivewindow"], text=True).strip()
        subprocess.run(["xdotool", "mousemove", "--window", active, "110", "440"], check=True)
    game.capture(actor, window, name)


def reactor_fields():
    return {key: v2.data(key).split(": ", 1)[-1].strip() for key in (
        "nuclear.active_charge", "nuclear.binding.identity", "operator.manual", "operator.emergency",
        "operator.targets", "sandbox_sequence",
    )}


def board_fields():
    return {key: game.rcon(f"data get block {v2.BOARD} {key}").split(": ", 1)[-1].strip()
            for key in ("identity", "target.identity", "equipment")}


def link_industrial_meters(window):
    targets = (
        (3, "turbine", (1201.5, 96, 1195.75), (1201.5, 96.68, 1198.12)),
        (4, "load", (1200.5, 96, 1195.6), (1200.5, 96.35, 1198.15)),
    )
    for role, name, feet, point in targets:
        v2.open_board(window)
        v2.page(window, "equipment")
        v2.equipment_tab(window, role)
        capture(window, f"commission-{name}")
        v2.press(window, "link_equipment")
        game.capture(game.builder, window, f"pairing-{name}")
        game.stock(game.builder, 7, "eln:scada_linker")
        game.use(game.builder, window, feet, point, ["7", "USE"])
        if "id:" not in game.rcon(f"data get block {v2.BOARD} equipment.{name}"):
            game.capture(game.builder, window, f"unlinked-{name}")
            game.keys(window, ["{ESC}"])
            return False
    return True


def new_board(window):
    place = (1189, 96, 1204)
    game.rcon("fill 1186 95 1201 1191 95 1207 minecraft:stone")
    game.rcon("fill 1186 96 1201 1191 99 1207 minecraft:air")
    game.stock(game.builder, 5, "eln:nuclear_advanced_board")
    game.use(game.builder, window, (1187.0, 96, 1204.5), game.hit((1189, 95, 1204), dy=1), ["5"])
    game.capture(game.builder, window, "placement-preview")
    game.keys(window, ["USE"])
    game.check_block(place, "eln:nuclear_advanced_board[facing=west,cell=1]")
    for cell in range(6):
        game.check_block((1189, 96 + cell // 3, 1203 + cell % 3), f"eln:nuclear_advanced_board[facing=west,cell={cell}]")
    game.stock(game.builder, 4, "minecraft:air")
    game.use(game.builder, window, (1186.5, 96, 1204.5), (1189.2, 97, 1204.5), ["4", "USE"])
    capture(window, "unlinked-overview")
    game.keys(window, ["{ESC}"])
    assert "Found no elements" in game.rcon("data get block 1189 96 1204 target")


def console(child, window, observer):
    new_board(window)
    assert "grade: 3" in v2.data("nuclear.active_charge")
    v2.control.wait_cooled(child)
    report["linked_industrial_meters"] = link_industrial_meters(window)
    game.rcon(f"tp {game.builder} 1191 96 1200")
    before = reactor_fields()
    v2.open_board(observer, game.observer)
    capture(observer, "read-only-overview", game.observer)
    v2.press(observer, "auto", game.observer)
    v2.press(observer, "start", game.observer)
    assert reactor_fields() == before
    game.keys(observer, ["{ESC}"])
    v2.control.physical("start", observer, game.observer)
    assert '"RUNNING"' not in v2.data("nuclear.state")
    game.rcon(f"tp {game.observer} 1193 96 1208")
    report["observer_denied"] = True

    v2.open_board(window)
    v2.press(window, "auto")
    game.wait_for(child, f"data get block {v2.REACTOR} operator.manual", "0b", 8)
    capture(window, "auto-selected")
    v2.page(window, "power")
    v2.slide(window, "demand", 65)
    assert v2.control.value("demand") == 65
    v2.page(window, "overview")
    v2.press(window, "start")
    game.wait_for(child, f"data get block {v2.REACTOR} nuclear.state", '"RUNNING"', 10)
    deadline = time.monotonic() + 45
    while time.monotonic() < deadline:
        watts = industrial.circuit(industrial.describe(industrial.LOAD), "industrial_input")
        if watts > 5_000:
            break
        time.sleep(.5)
    else:
        raise AssertionError(f"Expected measured electrical load, got {watts} W")
    report["load_w_before_manual"] = watts
    capture(window, "running-overview")
    for page in ("power", "fuel", "fluids", "equipment", "history"):
        v2.page(window, page)
        capture(window, "running-" + page)
    v2.page(window, "overview")
    v2.press(window, "manual")
    game.wait_for(child, f"data get block {v2.REACTOR} operator.manual", "1b", 8)
    capture(window, "manual-selected")
    v2.page(window, "rods")
    v2.slide(window, "master", 25)
    assert all(abs(target - 25) <= 1 for target in v2.control.targets())
    v2.slide(window, "bank_a", 45)
    targets = v2.control.targets()
    assert abs(targets[0] - 45) <= 1 and all(abs(target - 25) <= 1 for target in targets[1:])
    capture(window, "manual-rods")
    game.keys(window, ["{ESC}"])
    game.position(game.builder, (1193.0, 96, 1203.5), (1196.2, 96.98, 1203.5))
    game.capture(game.builder, window, "board-running-front", ["{F1}"])
    game.keys(window, ["{F1}"])

    v2.open_board(window)
    v2.press(window, "az5")
    game.wait_for(child, f"data get block {v2.REACTOR} operator.emergency", "1b", 8)
    assert 'reason: "EMERGENCY_BUTTON"' in v2.data("last_shutdown")
    capture(window, "trip-overview")
    v2.page(window, "alarms")
    capture(window, "trip-alarms")
    v2.press(window, "acknowledge")
    assert v2.control.value("emergency") == 1
    v2.page(window, "history")
    capture(window, "trip-history")
    v2.page(window, "hazards")
    capture(window, "sandbox-availability")
    game.rcon("tick rate 5")
    v2.page(window, "rods")
    v2.press(window, "overdrive")
    game.wait_for(child, f"data get block {v2.REACTOR} sandbox_sequence", "intensity: 25", 8)
    v2.page(window, "hazards")
    capture(window, "sandbox-armed")
    v2.press(window, "arm_hazards")
    game.wait_for(child, f"data get block {v2.REACTOR} sandbox_sequence", "intensity: 0", 8)
    capture(window, "sandbox-paused")
    game.rcon("tick rate 20")
    game.keys(window, ["{ESC}"])
    report["reactor"] = reactor_fields()
    report["board"] = board_fields()
    assert "grade: 3" in report["reactor"]["nuclear.active_charge"]
    assert report["reactor"]["operator.emergency"] == "1b"
    assert "blast" not in v2.data("sandbox_receipt")


def restart(window):
    prior = json.loads(Path(os.environ["ELN_REACTOR_BOARD_PRIOR"]).read_text())
    assert prior["jar_sha256"] == report["jar_sha256"]
    assert reactor_fields() == prior["reactor"]
    assert board_fields() == prior["board"]
    assert '"RUNNING"' not in v2.data("nuclear.state")
    v2.open_board(window)
    capture(window, "restored-trip")
    v2.page(window, "alarms")
    capture(window, "restored-alarms")
    v2.page(window, "hazards")
    capture(window, "restored-sandbox")
    game.keys(window, ["{ESC}"])
    report["persisted"] = True


def fluid_restart(child, window):
    prior = json.loads(Path(os.environ["ELN_REACTOR_BOARD_PRIOR"]).read_text())["fluid"]
    assert fluid.module_data("settings") == prior["saved_module"]
    assert game.rcon(f"data get block {v2.BOARD} fluid_module").strip() == prior["saved_board_link"]
    v2.open_board(window)
    v2.page(window, "module")
    capture(window, "restored-module")
    v2.slide(window, "water", 100)
    fluid.valve_settings(1, 1)
    v2.page(window, "overview")
    v2.control.wait_cooled(child)
    v2.press(window, "start")
    game.wait_for(child, f"data get block {v2.REACTOR} nuclear.state", '"RUNNING"', 10)
    report["both_flows"] = fluid.wait_flows(child)
    v2.page(window, "module")
    capture(window, "restored-module-flowing")
    v2.press(window, "steam_closed")
    fluid.valve_settings(1, 0)
    capture(window, "restored-steam-closed")
    v2.press(window, "steam_open")
    fluid.valve_settings(1, 1)
    v2.page(window, "overview")
    v2.press(window, "stop")
    v2.page(window, "hazards")
    capture(window, "sandbox-disabled")
    game.keys(window, ["{ESC}"])
    report["persisted"] = True


def verify(child, window, observer):
    game.rcon("forceload add 1185 1190 1216 1209")
    game.rcon("time set noon")
    game.rcon("weather clear")
    game.rcon(f"gamemode survival {game.builder}")
    if observer:
        game.rcon(f"gamemode survival {game.observer}")
    if scenario == "console":
        console(child, window, observer)
    elif scenario == "restart":
        restart(window)
    elif scenario == "fluid":
        fluid.fluid(child, window, observer)
        report["fluid"] = fluid.REPORT
        v2.open_board(window)
        v2.page(window, "hazards")
        capture(window, "sandbox-disabled")
        game.keys(window, ["{ESC}"])
    elif scenario == "fluid-restart":
        fluid_restart(child, window)
    else:
        raise ValueError(scenario)
    game.rcon("save-all flush")
    (game.run / "board-results.json").write_text(json.dumps(report, indent=2) + "\n")


if __name__ == "__main__":
    if not game.resume:
        raise SystemExit("Set ELN_V4_RESUME_WORLD to a retained native plant; the harness uses a disposable copy.")
    v2.verify = verify
    v2.replay(sandbox_settings=test_settings if scenario in ("console", "restart") else None,
              second_client=scenario in ("console", "fluid"))
