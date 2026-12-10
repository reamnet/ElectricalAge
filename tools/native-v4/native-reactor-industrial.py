"""Commission the 400 V plant with a Survival client and sample its solved electrical circuits."""
import importlib
import json
import re
import statistics
import time

v2 = importlib.import_module("native-reactor-utility-v2")
game = v2.game
plant = v2.plant
LOAD = (1200, 96, 1198)
HOPPER = "1202 97 1197"


def describe(pos):
    reply = game.rcon(f"eln describe {game.packed(pos)} json")
    assert reply.startswith("{"), f"Expected a native device at {pos}: {reply}"
    return json.loads(reply)["reports"][0]


def circuit(report, terminal):
    reading = report["electrical"][terminal]["section"]
    return abs(reading["u"]["num"] * reading["i"]["num"])


def set_load(window, watts):
    game.stock(game.builder, 4, "minecraft:air")
    game.use(game.builder, window, (1200.5, 96, 1195.6), (1200.5, 96.35, 1198.15), ["4", "USE"])
    game.keys(window, ["CLICK:360,122,left", "^a", "400", "CLICK:728,122,left", "^a", str(watts),
                       "CLICK:192,195,left", "{ESC}"])


def place(window, item, pos, feet):
    game.stock(game.builder, 8, f"eln:{item}")
    game.use(game.builder, window, feet, game.hit((pos[0], pos[1] - 1, pos[2]), dy=1), ["8", "USE"])
    game.check_block(pos, f"eln:{item}")


def install(window):
    # Remove obsolete facilities only on the disposable copy. New equipment and pipe runs use the ordinary player tools.
    for position in (plant.turbine, plant.heater, plant.pump, plant.source, LOAD):
        game.rcon(f"setblock {game.packed(position)} minecraft:air")
    game.rcon("fill 1201 99 1198 1204 99 1198 minecraft:air")
    game.rcon("fill 1201 97 1198 1201 98 1198 minecraft:air")
    for position in ("1204 96 1196", "1204 97 1196", "1205 97 1196", "1205 98 1196"):
        game.rcon(f"setblock {position} minecraft:air")
    game.rcon(f"setblock {game.packed(plant.pump)} minecraft:water")
    game.rcon("setblock 1205 97 1195 minecraft:stone")
    place(window, "reactor_feed_pump", plant.pump, (1205.5, 98, 1195.8))
    game.check_block(plant.pump, "eln:reactor_feed_pump[waterlogged=true]")
    game.rcon("setblock 1205 97 1195 minecraft:air")
    game.rcon("fill 1206 95 1195 1210 95 1197 minecraft:stone")
    game.rcon("setblock 1204 97 1196 minecraft:stone")
    place(window, "small_diesel_generator", plant.source, (1204.45, 98, 1196.5))
    game.rcon("setblock 1204 97 1196 minecraft:air")
    assert describe(plant.source)["id"]["front"]["text"] == "xn"
    game.stock(game.builder, 8, "eln:diesel_bucket")
    game.use(game.builder, window, (1208.7, 96, 1196.5), game.hit(plant.source, dx=1), ["8", "USE"])
    for _ in range(2):
        game.stock(game.builder, 8, "eln:diesel_bucket")
        game.keys(window, ["USE"])
    game.stock(game.builder, 4, "minecraft:air")
    game.use(game.builder, window, (1208.7, 96, 1196.5), game.hit(plant.source, dx=1), ["4", "USE"])
    v2.click(window, 400, 176)
    game.capture(game.builder, window, "feed-diesel")
    game.keys(window, ["{ESC}"])

    place(window, "industrial_steam_turbine", plant.turbine, (1200.05, 96, 1198.5))
    place(window, "programmable_load_bank", LOAD, (1200.5, 96, 1195.6))
    game.stock(game.builder, 2, "eln:pipe_kit_large_alloy")
    game.rcon("setblock 1205 97 1194 minecraft:stone")
    game.use(game.builder, window, (1205.5, 98, 1194.8), (1205.5, 96.95, 1196.5), ["2", "USE"])
    game.use(game.builder, window, (1204.5, 96, 1194.3), game.hit(plant.water, dz=-1), ["USE"])
    game.rcon("setblock 1205 97 1194 minecraft:air")
    game.check_block((1204, 96, 1196), "eln:voxel_node")
    assert "tier:2" in game.rcon("elnlab inspect 1204 96 1196")
    game.rcon("setblock 1204 99 1196 minecraft:stone")
    game.rcon("setblock 1201 98 1196 minecraft:stone")
    game.use(game.builder, window, (1204.5, 100, 1196.8), game.hit(plant.steam, dy=1), ["2", "USE"])
    game.use(game.builder, window, (1201.5, 99, 1196.8), game.hit(plant.turbine, dy=1), ["USE"])
    game.rcon("setblock 1204 99 1196 minecraft:air")
    game.rcon("setblock 1201 98 1196 minecraft:air")
    game.check_block((1201, 97, 1198), "eln:voxel_node")
    assert "tier:2" in game.rcon("elnlab inspect 1201 97 1198")
    # Commission the relief before the first charge. Upgrades to the old pipe run displaced its fitting.
    relief = "1203 99 1198"
    game.rcon("setblock 1203 99 1197 minecraft:stone")
    game.stock(game.builder, 8, "eln:pipe_safety_valve")
    feet = (1203.5, 100, 1197.75)
    game.use(game.builder, window, feet, (1203.5, 99.5, 1198.5), ["8", "USE"])
    assert "safety_valve" in game.rcon(f"elnlab inspect {relief}")
    game.stock(game.builder, 4, "minecraft:air")
    game.use(game.builder, window, feet, (1203.5, 99.82, 1198.5), ["4", "USE"])
    game.capture(game.builder, window, "industrial-pressure-relief", ["CLICK:427,243,left"])
    game.keys(window, ["{ESC}"])
    assert "set:1200000.0d" in game.rcon(f"elnlab inspect {relief}")
    game.rcon("setblock 1203 99 1197 minecraft:air")
    game.rcon("time set noon")
    game.position(game.builder, (1198.2, 97, 1195.4), (1203.9, 98.8, 1198.3))
    game.capture(game.builder, window, "industrial-plant", ["4"])


def sprint(child, ticks):
    if ticks <= 0:
        return
    game.rcon(f"tick sprint {ticks}")
    game.wait_for(child, "tick query", "running normally", 60)


def save_results():
    (game.run / "industrial-results.json").write_text(json.dumps(v2.RESULTS, indent=2) + "\n")


def spent_count(reading):
    match = re.search(r"\bcount: (\d+)", reading)
    return int(match[1]) if match else 0


def measure_grade(child, window, grade):
    grade_path = f"data get block {v2.REACTOR} nuclear.active_charge.grade"
    game.wait_for(child, grade_path, f": {grade}", 170)
    game.wait_for(child, f"data get block {v2.REACTOR} nuclear.active_charge", "remaining_work", 5)
    sprint(child, 1_100)
    game.capture(game.builder, window, f"industrial-grade-{grade}-overview")
    measurements = []
    start = time.monotonic()
    for _ in range(15):
        generation = describe(plant.turbine)
        load = circuit(describe(LOAD), "industrial_input")
        pump = describe(plant.pump)
        pump_load = circuit(pump, "load")
        reactor = v2.data("nuclear")
        assert f"grade: {grade}" in reactor and 'state: "RUNNING"' in reactor, reactor
        gross = circuit(generation, "load")
        measurements.append({"elapsed_s": time.monotonic() - start,
                             "load_w": load, "gross_w": gross, "feed_w": pump_load, "net_w": gross - pump_load,
                             "turbine": generation, "pump": pump, "reactor": reactor})
        time.sleep(1)
    average = statistics.mean(sample["net_w"] for sample in measurements)
    assert average > (8_000, 18_000, 32_000)[grade - 1], average
    v2.RESULTS[f"industrial_grade_{grade}"] = {
        "gross_w_average": statistics.mean(sample["gross_w"] for sample in measurements),
        "net_w_average": average,
        "load_w_average": statistics.mean(sample["load_w"] for sample in measurements),
        "samples": measurements,
    }
    save_results()
    if grade < 3:
        # Match the next grade before accelerating the charge exchange.
        game.keys(window, ["{ESC}"])
        set_load(window, (grade + 1) * 15_000)
        v2.open_board(window)
        remaining = v2.data("nuclear.active_charge.remaining_work")
        match = re.search(r": (\d+)\s*$", remaining)
        assert match, remaining
        sprint(child, int(match[1]) // (4 * grade) - 25)


def verify(child, window, observer):
    game.rcon("forceload add 1191 1190 1216 1209")
    game.rcon("time set noon")
    game.rcon("weather clear")
    game.rcon(f"gamemode survival {game.builder}")
    v2.prepare_board(window)
    assert "remaining_work" not in v2.data("nuclear.active_charge")
    v2.control.wait_cooled(child)
    install(window)
    set_load(window, 15_000)
    game.rcon(f"setblock {HOPPER} minecraft:hopper[facing=east]")
    for slot in range(3):
        game.rcon(f"item replace block {HOPPER} container.{slot} with eln:nuclear_fuel_assembly[eln:nuclear_grade={slot + 1}]")
    game.wait_for(child, f"data get block {v2.REACTOR} fuel", "nuclear_fuel_assembly", 25)
    game.wait_for(child, f"data get block {v2.REACTOR} reactor_vessel.vesselW", "d", 10)
    v2.open_board(window)
    v2.click(window, 570, 370)
    v2.page(window, "fuel")
    game.capture(game.builder, window, "industrial-fuel-stock")
    v2.page(window, "main")
    v2.control.wait_cooled(child)
    initial_spent = spent_count(v2.data("spent"))
    v2.click(window, 191, 370)
    for grade in range(1, 4):
        measure_grade(child, window, grade)
    spent = v2.data("spent")
    assert 'id: "eln:nuclear_spent_assembly"' in spent and spent_count(spent) == initial_spent + 2, spent
    v2.RESULTS["automatic_exchange"] = {"spent_before": initial_spent, "spent_after": spent_count(spent)}
    save_results()
    v2.click(window, 413, 370)
    v2.page(window, "manual")
    v2.click(window, 352, 230)
    game.capture(game.builder, window, "manual-quarter-request")
    sprint(child, 700)
    quarter = circuit(describe(LOAD), "industrial_input")
    v2.page(window, "rods")
    v2.click(window, 417, 371)
    game.capture(game.builder, window, "manual-full-request")
    sprint(child, 700)
    full = circuit(describe(LOAD), "industrial_input")
    assert full > 1.5 * quarter, (quarter, full)
    v2.RESULTS["manual"] = {"quarter_w": quarter, "full_w": full}
    for page in ("auto", "supply", "alarms", "fuel", "history", "equipment"):
        v2.page(window, page)
        game.capture(game.builder, window, f"board-{page}")
    v2.page(window, "main")
    v2.click(window, 303, 370)
    assert 'reason: "OPERATOR_STOP"' in v2.data("last_shutdown")
    game.rcon("save-all flush")
    save_results()


if __name__ == "__main__":
    if not game.resume:
        raise SystemExit("Set ELN_V4_RESUME_WORLD to a disposable copy of a native plant with an empty charge.")
    # Leave time for the solved circuits and client telemetry to settle even on a slow desktop.
    game.configure_fuel_duration(7200)
    v2.verify = verify
    v2.replay(second_client=False)
