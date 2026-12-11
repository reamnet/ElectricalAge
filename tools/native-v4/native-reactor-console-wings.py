"""Exercise the Main Console's in-world lower controls on retained plant copies."""
import importlib
import json
import math
import os
import re
import time
from pathlib import Path

main = importlib.import_module("native-reactor-main-console")
v2, game, fluid, industrial = main.v2, main.game, main.fluid, main.industrial
scenario = os.environ["ELN_CONSOLE_WING_SCENARIO"]
report = dict(v2.RESULTS, scenario=scenario, physical={})
roles = ("pump", "turbine", "load")


def press(window, y, z, actor=game.builder, slot=4, origin=main.POS, facing="west"):
    x, base, center = origin
    side = z / 16 - .5
    dx, dz = {"west": (-.41, side), "east": (.41, -side), "north": (-side, -.41), "south": (side, .41)}[facing]
    fx, fz = {"west": (-2.04, 0), "east": (2.04, 0), "north": (0, -2.04), "south": (0, 2.04)}[facing]
    point = (x + .5 + dx, base + y / 16, center + .5 + dz)
    game.use(actor, window, (point[0] + fx, base, point[2] + fz), point, [str(slot), "USE"])
    time.sleep(.35)


def key(window, row, right=False, **kwargs):
    y = 14.35 - (row % 6) * 1.98
    z = (-24 if row < 6 else 40) + (3.79 if right else -3.79)
    press(window, y, z, **kwargs)


def number(path):
    value = v2.data(path)
    match = re.search(r": (-?\d+)b?$", value.strip())
    assert match, value
    return int(match[1])


def count(value):
    match = re.search(r"\bcount: (\d+)", value)
    return int(match[1]) if match else 0


def valve_click(window, row, right, tag, requested, actual):
    key(window, row, right)
    values = fluid.readings()
    assert tuple(values[role]["setting"] for role in ("inlet", "outlet")) == requested, values
    assert tuple(values[role]["actual"] for role in ("inlet", "outlet")) == actual, values
    fluid.valve_settings(*(value / 100 for value in actual))
    report["physical"][tag] = values


def capture_cabinet(window):
    # F1 gives an uninterrupted front view of the five-cell desk and the lower engravings.
    for label, feet, aim in (
        ("full-console", (1184.2, 96, 1204.5), (1189.15, 97.04, 1204.5)),
        ("bottom-left-wing", (1187.91, 96, 1202.50), (1189.18, 96.69, 1202.50)),
        ("bottom-right-wing", (1187.91, 96, 1206.50), (1189.18, 96.69, 1206.50)),
    ):
        game.position(game.builder, feet, aim)
        game.capture(game.builder, window, label, ["{F1}"])
        game.keys(window, ["{F1}"])


def link_pump(window):
    main.open_console(window, wing=1)
    main.dash_click(window, v2.TABS["fluids"], 42)
    v2.page(window, "equipment")
    v2.equipment_tab(window, 1)
    v2.press(window, "link_equipment")
    game.stock(game.builder, 7, "eln:scada_linker")
    game.use(game.builder, window, (1205.5, 96, 1193.6), (1205.5, 96.35, 1196.1), ["7", "USE"])
    assert "id:" in main.field("equipment.pump")


def observe(window, observer):
    game.rcon(f"tp {game.builder} 1192 96 1201")
    game.stock(game.observer, 4, "minecraft:air")
    before = fluid.readings()
    key(observer, 0, True, actor=game.observer)
    assert [(v["setting"], v["open"]) for v in before.values()] == [
        (v["setting"], v["open"]) for v in fluid.readings().values()]
    game.capture(game.observer, observer, "observer-denied-water-close")
    report["observer_denied"] = True
    game.rcon(f"tp {game.observer} 1192 96 1207")


def capture_dashboard(window, exercise_valves=False):
    main.open_console(window, wing=1)
    main.dash_click(window, 379, 42)
    if exercise_valves:
        main.dash_click(window, 40, 96)
        fluid.valve_settings(.95, 1)
        main.dash_click(window, 110, 96)
        fluid.valve_settings(1, 1)
        report["dashboard_valve_steps"] = [95, 100]
    main.capture(window, "dashboard-wing-controls")
    game.keys(window, ["{ESC}"])


def rotated_console_clicks(window):
    orientations = (
        ((1184, 96, 1191), "east", (2.45, 0)),
        ((1192, 96, 1213), "north", (0, -2.45)),
        ((1206, 96, 1213), "south", (0, 2.45)),
    )
    game.rcon("tick rate 5")
    try:
        for origin, facing, offset in orientations:
            x, y, z = origin
            game.rcon(f"fill {x - 3} {y - 1} {z - 3} {x + 3} {y - 1} {z + 3} minecraft:stone")
            v2.control.bound_device(window, "nuclear_main_console", origin, facing, offset)
            before = number("operator.manual_refuel")
            key(window, 5, origin=origin, facing=facing)
            assert number("operator.manual_refuel") == 1 - before
            key(window, 10, origin=origin, facing=facing)
            assert number("sandbox_sequence.intensity") == 25
            key(window, 10, True, origin=origin, facing=facing)
            assert number("sandbox_sequence.intensity") == 0
            report.setdefault("new_console_orientations", []).append(facing)
    finally:
        game.rcon("tick rate 20")


def run_fluid_fuel_event(child, window, observer):
    assert "identity:" in main.field("fluid_module")
    assert fluid.module_data("remote").endswith("1b")
    # The old placement already retains its owner and module after being opened by the updated JAR.
    game.stock(game.builder, 4, "minecraft:air")
    observe(window, observer)
    key(window, 6)  # A linked reactor without a pump commissioned on this board.
    game.capture(game.builder, window, "missing-pump-refusal")
    valve_click(window, 0, True, "water_close", (100, 100), (0, 100))
    valve_click(window, 1, False, "water_minus_5", (95, 100), (0, 100))
    valve_click(window, 0, False, "water_open", (95, 100), (95, 100))
    valve_click(window, 1, True, "water_plus_5", (100, 100), (100, 100))
    valve_click(window, 2, True, "steam_close", (100, 100), (100, 0))
    valve_click(window, 3, False, "steam_minus_5", (100, 95), (100, 0))
    valve_click(window, 2, False, "steam_open", (100, 95), (100, 95))
    valve_click(window, 3, True, "steam_plus_5", (100, 100), (100, 100))

    # With the stopped reactor's existing charge retained, transfer its stock through the real inventory action.
    queued = count(v2.data("fuel"))
    game.stock(game.builder, 8, "eln:nuclear_fuel_assembly[eln:nuclear_grade=3] 2")
    key(window, 4, slot=8)
    assert count(v2.data("fuel")) == queued + 1
    held = game.rcon(f"data get entity {game.builder} SelectedItem")
    assert count(held) == 1 and "nuclear_fuel_assembly" in held
    report["physical"]["load_fuel"] = held
    spent = count(v2.data("spent"))
    assert spent > 0 and number("operator.waste_extraction") == 1
    key(window, 4, True)
    assert count(v2.data("spent")) == spent - 1
    report["physical"]["take_spent"] = {"before": spent, "after": spent - 1}
    key(window, 5, True)
    assert number("operator.waste_extraction") == 0
    report["physical"]["spent_extract"] = 0
    key(window, 5, True)
    assert number("operator.waste_extraction") == 1

    press(window, 8, -1)
    assert number("operator.manual") == 0
    auto, manual = number("operator.automatic_refuel"), number("operator.manual_refuel")
    key(window, 5)
    assert number("operator.automatic_refuel") == 1 - auto and number("operator.manual_refuel") == manual
    report["physical"]["auto_refuel"] = {"automatic": 1 - auto, "manual": manual}
    press(window, 8, -5)
    assert number("operator.manual") == 1
    key(window, 5)
    assert number("operator.manual_refuel") == 1 - manual

    game.rcon("tick rate 5")
    try:
        for row, right, tag, expected in (
            (10, False, "arm_event", 25), (11, False, "event_minus_5", 20),
            (11, True, "event_plus_5", 25), (10, True, "pause_event", 0),
        ):
            key(window, row, right)
            assert number("sandbox_sequence.intensity") == expected
            report["physical"][tag] = expected
    finally:
        game.rcon("tick rate 20")
    assert number("sandbox_sequence.progress") > 0
    assert '"RUNNING"' not in v2.data("nuclear.state")
    rotated_console_clicks(window)
    capture_dashboard(window, exercise_valves=True)
    capture_cabinet(window)
    report["module"] = fluid.module_data("settings")


def pump_value():
    raw = game.rcon("eln describe 1205 96 1196 json")
    match = re.search(r"Speed: ([0-9.]+)%", raw)
    assert match, raw
    return round(float(match[1]))


def turbine_value():
    raw = game.rcon("eln describe 1201 96 1198 json")
    match = re.search(r"Throttle \(([0-9.]+)%\)", raw)
    assert match, raw
    return round(float(match[1]))


def load_value():
    sample = industrial.describe(industrial.LOAD)["electrical"]["industrial_input"]["section"]
    volts, amps = abs(sample["u"]["num"]), abs(sample["i"]["num"])
    return 400 ** 2 * amps / volts if volts > 5 else 0


def soon(read, expected, tolerance=0, seconds=12):
    deadline = time.monotonic() + seconds
    while time.monotonic() < deadline:
        actual = read()
        if math.isclose(actual, expected, abs_tol=tolerance):
            return actual
        time.sleep(.3)
    raise AssertionError((read.__name__, expected, actual))


def supply_water(window):
    source = v2.plant.source
    feet, face = (1208.7, 96, 1196.5), game.hit(source, dx=1)
    for _ in range(2):
        game.stock(game.builder, 8, "eln:diesel_bucket")
        game.use(game.builder, window, feet, face, ["8", "USE"])
    deadline = time.monotonic() + 10
    while time.monotonic() < deadline:
        watts = industrial.circuit(industrial.describe(v2.plant.pump), "load")
        if watts >= 500:
            return watts
        time.sleep(.5)
    raise AssertionError(f"The retained feed pump received only {watts} W after player refueling")


def run_auxiliary(child, window):
    v2.control.wait_cooled(child)
    link_pump(window)
    press(window, 8, 19)  # Reset the AZ-5 retained by the prior acceptance world.
    assert number("operator.emergency") == 0
    press(window, 8, -1)
    assert number("operator.manual") == 0
    for row, role, read in ((6, "pump", pump_value), (7, "turbine", turbine_value)):
        initial = read()
        assert 5 <= initial <= 100
        key(window, row)
        report["physical"][role + "_minus_5"] = soon(read, initial - 5)
        key(window, row, True)
        report["physical"][role + "_plus_5"] = soon(read, initial)

    # Replenish the separate diesel supply consumed by the retained installation's cooldown.
    report["pump_supply_w"] = supply_water(window)
    # A short load-setpoint test needs far less heat than the previous industrial benchmark.
    for _ in range(4):
        press(window, 12, -13)
    assert number("operator.demand") == 27
    press(window, 8, -13)
    game.wait_for(child, f"data get block {v2.REACTOR} nuclear.state", '"RUNNING"', 10)
    soon(load_value, 45000, tolerance=350, seconds=50)
    key(window, 8)
    report["physical"]["load_minus_5"] = soon(load_value, 42750, tolerance=350)
    key(window, 8, True)
    report["physical"]["load_plus_5"] = soon(load_value, 45000, tolerance=350)
    # Prove operator Stop before waiting on screenshots or equipment-ownership changes.
    press(window, 8, -9)
    game.wait_for(child, f"data get block {v2.REACTOR} last_shutdown", 'reason: "OPERATOR_STOP"', 8)
    game.capture(game.builder, window, "protected-stop")
    key(window, 9)
    auto = [main.field("equipment." + role) for role in roles]
    assert all("automatic_operator:" in link for link in auto), auto
    report["physical"]["equipment_auto"] = auto
    key(window, 9, True)
    manual = [main.field("equipment." + role) for role in roles]
    assert all("automatic_operator:" not in link for link in manual), manual
    assert number("operator.manual") == 0
    report["physical"]["equipment_manual"] = manual
    capture_dashboard(window)
    capture_cabinet(window)
    report["equipment"] = {"pump": pump_value(), "turbine": turbine_value()}


def reload(window):
    previous = json.loads(Path(os.environ["ELN_CONSOLE_WING_PRIOR"]).read_text())
    assert previous["jar_sha256"] == report["jar_sha256"]
    assert previous["console"] == main.console_fields()
    assert previous["compact"] == main.field("identity", main.OLD_BOARD)
    if "module" in previous:
        assert previous["module"] == fluid.module_data("settings")
        progress = number("sandbox_sequence.progress")
        report["retained_event_progress"] = progress
    if "equipment" in previous:
        assert previous["equipment"] == {"pump": pump_value(), "turbine": turbine_value()}
    assert '"RUNNING"' not in v2.data("nuclear.state")
    capture_dashboard(window)
    report["persisted"] = True


def verify(child, window, observer):
    game.rcon("forceload add 1184 1190 1216 1209")
    game.rcon("time set noon")
    game.rcon("weather clear")
    game.rcon(f"gamemode survival {game.builder}")
    game.stock(game.builder, 4, "minecraft:air")
    game.check_block(main.POS, f"{main.ID}[facing=west,cell=1]")
    game.wait_for(child, f"execute if block {main.OLD_BOARD} eln:nuclear_advanced_board", "Test passed", 5)
    if scenario == "fluids":
        run_fluid_fuel_event(child, window, observer)
    elif scenario == "auxiliary":
        run_auxiliary(child, window)
    elif scenario == "restart":
        reload(window)
    else:
        raise ValueError(scenario)
    report["console"] = main.console_fields()
    report["compact"] = main.field("identity", main.OLD_BOARD)
    game.rcon("save-all flush")
    (game.run / "wing-results.json").write_text(json.dumps(report, indent=2) + "\n")


if __name__ == "__main__":
    assert game.resume, "Use a retained native, player-built plant"
    v2.verify = verify
    # The event stays independent of the plant throughout this disposable enabled-world check.
    config = main.baseline.test_settings.replace("meltdown = true", "meltdown = false")
    v2.replay(sandbox_settings=config if scenario in ("fluids", "restart") else None,
              second_client=scenario == "fluids")
