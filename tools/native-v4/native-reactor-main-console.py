"""Exercise the large reactor console in packaged native Minecraft."""
import importlib
import json
import os
import subprocess
import time
from pathlib import Path

v2 = importlib.import_module("native-reactor-utility-v2")
baseline = importlib.import_module("native-reactor-board")
industrial = importlib.import_module("native-reactor-industrial")
fluid = importlib.import_module("native-reactor-destruction-fluid")
game = v2.game
scenario = os.environ.get("ELN_MAIN_CONSOLE_SCENARIO", "console")
POS = (1189, 96, 1204)
AT = game.packed(POS)
ID = "eln:nuclear_main_console"
OLD_BOARD = v2.BOARD
REPORT = dict(v2.RESULTS, scenario=scenario)


def dash_click(window, x, y, actor=game.builder):
    scale = 1 if actor == game.observer else 2
    v2.click(window, (864 - 424 * scale) // 2 + x * scale, (486 - 234 * scale) // 2 + y * scale)


def capture(window, name, actor=game.builder):
    if os.environ.get("ELN_NATIVE_X11_CLICKS") == "1":
        game.keys(window, [])
        active = subprocess.check_output(["xdotool", "getactivewindow"], text=True).strip()
        subprocess.run(["xdotool", "mousemove", "--window", active, "6", "240"], check=True)
    game.capture(actor, window, name)


def open_console(window, actor=game.builder, wing=0):
    game.stock(actor, 4, "minecraft:air")
    z = 1204.5 + wing * 2
    game.use(actor, window, (1186.45, 96, z), (1189.23, 97.10, z), ["4", "USE"])


def field(path, pos=AT):
    return game.rcon(f"data get block {pos} {path}").split(": ", 1)[-1].strip()


def console_fields():
    return {key: field(key) for key in ("identity", "installer", "target.identity", "equipment", "fluid_module")}


def form_console(window):
    game.rcon("fill 1184 95 1201 1191 95 1207 minecraft:stone")
    game.rcon("fill 1184 96 1201 1191 99 1207 minecraft:air")
    game.stock(game.builder, 5, ID)
    feet = (1187, 96, 1204.5)
    ground = game.hit((1189, 95, 1204), dy=1)
    game.use(game.builder, window, feet, ground, ["5"])
    game.capture(game.builder, window, "five-wide-placement-preview")
    game.keys(window, ["USE"])
    offsets = [(-1, 0), (0, 0), (1, 0), (-1, 1), (0, 1), (1, 1), (-2, 0), (2, 0), (-2, 1), (2, 1)]
    for cell, (dz, dy) in enumerate(offsets):
        game.check_block((1189, 96 + dy, 1204 + dz), f"{ID}[facing=west,cell={cell}]")
    open_console(window, wing=-1)
    capture(window, "unlinked-left-wing-dashboard")
    game.keys(window, ["{ESC}"])
    game.stock(game.builder, 5, ID)
    game.use(game.builder, window, (1200.5, 96, 1197.5), (1203.0, 97.5, 1197.5), ["5", "SHIFT_USE"])
    assert "reactor_target" in game.rcon(f"data get entity {game.builder} SelectedItem")
    game.use(game.builder, window, (1186.45, 96, 1206.5), (1189.23, 97.1, 1206.5), ["5", "SHIFT_USE"])
    assert field("target.identity") == field("nuclear.binding.identity", v2.REACTOR)
    assert "Test passed" in game.rcon(f"execute if block {OLD_BOARD} eln:nuclear_advanced_board")
    REPORT["cells"] = len(offsets)


def pair_equipment(window):
    for index, role, feet, point in (
        (3, "turbine", (1201.5, 96, 1195.75), (1201.5, 96.68, 1198.12)),
        (4, "load", (1200.5, 96, 1195.6), (1200.5, 96.35, 1198.15)),
    ):
        open_console(window, wing=1)
        dash_click(window, v2.TABS["fluids"], 42)
        v2.page(window, "equipment")
        v2.equipment_tab(window, index)
        v2.press(window, "link_equipment")
        game.stock(game.builder, 7, "eln:scada_linker")
        game.use(game.builder, window, feet, point, ["7", "USE"])
        assert "id:" in field(f"equipment.{role}")


def observe(window, observer):
    if observer is None:
        return
    before = baseline.reactor_fields()
    game.rcon(f"tp {game.builder} 1192 96 1201")
    open_console(observer, game.observer, -1)
    capture(observer, "observer-dashboard", game.observer)
    dash_click(observer, 28, 219, game.observer)
    dash_click(observer, 177, 219, game.observer)
    dash_click(observer, 240, 72, game.observer)
    assert baseline.reactor_fields() == before
    game.keys(observer, ["{ESC}"])
    game.rcon(f"tp {game.observer} 1193 96 1208")
    REPORT["observer_denied"] = True


def run_console(child, window, observer):
    form_console(window)
    v2.control.wait_cooled(child)
    pair_equipment(window)
    observe(window, observer)
    open_console(window, wing=1)
    dash_click(window, 177, 219)
    game.wait_for(child, f"data get block {v2.REACTOR} operator.manual", "0b", 8)
    dash_click(window, 187, 183)
    assert 55 <= v2.control.value("demand") <= 75
    dash_click(window, 28, 219)
    game.wait_for(child, f"data get block {v2.REACTOR} nuclear.state", '"RUNNING"', 10)
    deadline = time.monotonic() + 45
    while time.monotonic() < deadline:
        watts = industrial.circuit(industrial.describe(industrial.LOAD), "industrial_input")
        if watts > 5000:
            break
        time.sleep(.5)
    else:
        raise AssertionError(f"Expected live electrical load, measured {watts} W")
    REPORT["detected_load_w"] = watts
    capture(window, "running-dashboard")
    game.keys(window, ["{ESC}"])
    game.position(game.builder, (1184.2, 96, 1204.5), (1189.15, 97.04, 1204.5))
    game.capture(game.builder, window, "main-console-in-world", ["{F1}"])
    game.keys(window, ["{F1}"])
    open_console(window)
    dash_click(window, 127, 219)
    game.wait_for(child, f"data get block {v2.REACTOR} operator.manual", "1b", 8)
    dash_click(window, 169, 151)
    dash_click(window, 244, 73)
    targets = v2.control.targets()
    assert 52 <= targets[0] <= 66 and all(20 <= x <= 32 for x in targets[1:]), targets
    capture(window, "manual-dashboard")
    dash_click(window, 389, 219)
    game.wait_for(child, f"data get block {v2.REACTOR} operator.emergency", "1b", 8)
    assert 'reason: "EMERGENCY_BUTTON"' in v2.data("last_shutdown")
    capture(window, "tripped-dashboard")
    dash_click(window, 301, 194)
    assert v2.control.value("emergency") == 1
    game.rcon("tick rate 5")
    dash_click(window, 314, 174)
    game.wait_for(child, f"data get block {v2.REACTOR} sandbox_sequence", "intensity: 25", 8)
    capture(window, "armed-warning-dashboard")
    dash_click(window, 314, 174)
    game.wait_for(child, f"data get block {v2.REACTOR} sandbox_sequence", "intensity: 0", 8)
    game.rcon("tick rate 20")
    game.keys(window, ["{ESC}"])
    REPORT["console"] = console_fields()
    REPORT["saved_reactor"] = baseline.reactor_fields()
    REPORT["compact_identity"] = field("identity", OLD_BOARD)


def run_fluids(child, window):
    form_console(window)
    open_console(window, wing=-1)
    dash_click(window, v2.TABS["fluids"], 42)
    v2.page(window, "module")
    v2.press(window, "link_module")
    game.stock(game.builder, 7, "eln:scada_linker")
    game.use(game.builder, window, fluid.FEET, fluid.FRONT, ["7", "USE"])
    assert "identity:" in field("fluid_module")
    v2.control.wait_cooled(child)
    open_console(window)
    dash_click(window, 177, 219)
    dash_click(window, 28, 219)
    game.wait_for(child, f"data get block {v2.REACTOR} nuclear.state", '"RUNNING"', 10)
    REPORT["both_flows"] = fluid.wait_flows(child)
    capture(window, "fluid-dashboard")
    dash_click(window, 383, 109)
    fluid.valve_settings(1, 0)
    capture(window, "steam-closed-dashboard")
    dash_click(window, 383, 109)
    fluid.valve_settings(1, 1)
    dash_click(window, 28 + 46, 219)
    assert 'reason: "OPERATOR_STOP"' in v2.data("last_shutdown")
    capture(window, "stopped-dashboard")
    game.keys(window, ["{ESC}"])
    REPORT["console"] = console_fields()


def restart(window):
    prior = json.loads(Path(os.environ["ELN_MAIN_CONSOLE_PRIOR"]).read_text())
    assert REPORT["jar_sha256"] == prior["jar_sha256"]
    assert console_fields() == prior["console"]
    assert baseline.reactor_fields() == prior["saved_reactor"]
    assert field("identity", OLD_BOARD) == prior["compact_identity"]
    assert '"RUNNING"' not in v2.data("nuclear.state")
    open_console(window, wing=1)
    capture(window, "restored-dashboard")
    game.keys(window, ["{ESC}"])
    REPORT["persisted"] = True


def verify(child, window, observer):
    game.rcon("forceload add 1184 1190 1216 1209")
    game.rcon("time set noon")
    game.rcon("weather clear")
    game.rcon(f"gamemode survival {game.builder}")
    if observer:
        game.rcon(f"gamemode survival {game.observer}")
    if scenario == "console":
        run_console(child, window, observer)
    elif scenario == "fluids":
        run_fluids(child, window)
    elif scenario == "restart":
        restart(window)
    else:
        raise ValueError(scenario)
    game.rcon("save-all flush")
    (game.run / "main-console-results.json").write_text(json.dumps(REPORT, indent=2) + "\n")


if __name__ == "__main__":
    if not game.resume:
        raise SystemExit("Use ELN_V4_RESUME_WORLD to supply a retained plant. The harness runs on a disposable copy.")
    v2.verify = verify
    v2.replay(sandbox_settings=baseline.test_settings if scenario != "fluids" else None, second_client=scenario == "console")
