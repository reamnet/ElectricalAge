"""Exercise Reactor and Utility V2 on a packaged Minecraft server and native clients."""
import importlib
import hashlib
import json
import os
import re
import time

import native_session as game

control = importlib.import_module("native-nuclear-controls")
plant = control.plant
REACTOR = game.packed(plant.reactor)
BOARD = game.packed(control.BOARD)
TAB = {}
tab_x = 134
for tab, width in zip(("main", "rods", "manual", "auto", "supply", "alarms", "fuel", "history", "equipment"),
                      (28, 27, 39, 29, 36, 38, 32, 28, 32), strict=True):
    TAB[tab] = tab_x + width
    tab_x += 2 * (width + 1)
SANDBOX = os.environ.get("ELN_RUV2_SANDBOX") == "1"
RESTART = os.environ.get("ELN_RUV2_RESTART") == "1"
EQUIPMENT = os.environ.get("ELN_RUV2_EQUIPMENT") == "1"
RESULTS = {"jar_sha256": hashlib.sha256(game.archive.read_bytes()).hexdigest()}


def click(window, x, y):
    game.keys(window, [f"CLICK:{x},{y},left"])


def page(window, name):
    click(window, TAB[name], 95)


def open_board(window, actor=game.builder):
    game.stock(actor, 4, "minecraft:air")
    control.physical("menu", window, actor)


def data(path=None):
    return game.rcon(f"data get block {REACTOR}" + (f" {path}" if path else ""))


def load_held(window, grade):
    page(window, "manual")
    click(window, 582, 335)
    game.stock(game.builder, 4, f"eln:nuclear_fuel_assembly[eln:nuclear_grade={grade}] 2")
    click(window, 282, 335)
    assert "eln:nuclear_fuel_assembly" in data("fuel")
    hand = game.rcon(f"data get entity {game.builder} SelectedItem")
    assert 'count: 1' in hand and 'eln:nuclear_fuel_assembly' in hand, hand


def generate(child, window, grade):
    control.wait_cooled(child)
    open_board(window)
    load_held(window, grade)
    page(window, "main")
    click(window, 191, 370)
    game.wait_for(child, f"data get block {REACTOR} nuclear", '"RUNNING"', 8)
    game.capture(game.builder, window, f"grade-{grade}-started")
    measured = []
    start = time.monotonic()
    while time.monotonic() - start < 100:
        report = json.loads(game.rcon(f"eln describe {game.packed(plant.heater)} json"))["reports"][0]
        electrical = report["electrical"]["load"]["section"]
        watts = abs(electrical["u"]["num"] * electrical["i"]["num"])
        state = data()
        measured.append({"seconds": round(time.monotonic() - start, 2), "load_w": watts, "server_state": state})
        if 'state: "RUNNING"' not in state:
            assert 'trip: "CHARGE_COMPLETE"' in state and "damage: 0" in state
            assert 'reason: "CHARGE_COMPLETE"' in state and 'id: "eln:nuclear_spent_assembly"' in state
            break
        time.sleep(.35)
    else:
        raise AssertionError(f"Grade {grade} did not complete")
    positive = [sample for sample in measured if sample["load_w"] > 10]
    assert len(positive) >= 2 and positive[-1]["seconds"] - positive[0]["seconds"] > 4, measured
    RESULTS[f"grade_{grade}"] = measured
    page(window, "auto")
    game.capture(game.builder, window, f"grade-{grade}-shutdown")
    game.keys(window, ["{ESC}"])


def prepare_board(window):
    check = game.rcon(f"execute if block {BOARD} eln:nuclear_advanced_board[facing=west,cell=1]")
    if "Test passed" not in check:
        game.rcon("fill 1193 95 1202 1210 95 1210 minecraft:stone")
        control.bound_device(window, "nuclear_advanced_board", control.BOARD)


def emergency(child, window, observer):
    control.wait_cooled(child)
    open_board(window)
    load_held(window, 3)
    game.keys(window, ["{ESC}"])
    if observer:
        game.stock(game.observer, 4, "minecraft:air")
        control.physical("start", observer, game.observer)
        assert '"RUNNING"' not in data("nuclear")
        RESULTS["observer_denied_start"] = True
    open_board(window)
    click(window, 191, 370)
    game.wait_for(child, f"data get block {REACTOR} nuclear", '"RUNNING"', 8)
    time.sleep(4)
    click(window, 674, 426)
    page(window, "alarms")
    game.capture(game.builder, window, "az5-reset-blockers")
    tripped = data()
    assert 'reason: "EMERGENCY_BUTTON"' in tripped and "emergency: 1b" in tripped, tripped
    charge = data("nuclear.active_charge")
    click(window, 214, 372)
    assert "emergency: 1b" in data("operator")
    page(window, "history")
    game.capture(game.builder, window, "alarm-history")
    control.wait_cooled(child)
    page(window, "alarms")
    game.capture(game.builder, window, "az5-reset-eligible")
    click(window, 394, 372)
    assert "emergency: 0b" in data("operator") and data("nuclear.active_charge") == charge
    page(window, "main")
    click(window, 191, 370)
    game.wait_for(child, f"data get block {REACTOR} nuclear", '"RUNNING"', 8)
    click(window, 303, 370)
    stopped = data()
    assert 'reason: "OPERATOR_STOP"' in stopped and 'state: "RUNNING"' not in stopped
    RESULTS["emergency_stop"] = tripped
    RESULTS["restart_then_stop"] = stopped
    game.keys(window, ["{ESC}"])


def pair(window, index, feet, point):
    open_board(window)
    page(window, "equipment")
    click(window, 196 + 118 * index, 172)
    click(window, 220, 360)
    game.stock(game.builder, 7, "eln:scada_linker")
    game.use(game.builder, window, feet, point, ["7", "USE"])
    role = ("inlet", "pump", "outlet", "turbine", "load")[index]
    assert "id:" in game.rcon(f"data get block {BOARD} equipment.{role}"), f"Board did not receive the {role} field link"


def pump(window):
    pair(window, 1, (1205.5, 96, 1193.6), (1205.5, 96.35, 1196.1))
    open_board(window)
    page(window, "equipment")
    click(window, 314, 172)
    click(window, 430, 310)
    report = game.rcon("eln describe 1205 96 1196 json")
    speed = re.search(r"Speed: ([0-9.]+)%", report)
    assert speed is not None and 30 < float(speed[1]) < 70, report
    game.capture(game.builder, window, "pump-commanded-and-measured")
    click(window, 651, 310)
    click(window, 594, 360)
    game.capture(game.builder, window, "pump-automatic")
    game.rcon(f"data get block {BOARD} equipment")
    RESULTS["pump_manual"] = report
    game.keys(window, ["{ESC}"])


def valves_and_turbine(window):
    game.rcon("setblock 1202 99 1197 minecraft:stone")
    for role, pos, feet, hit in (
        (0, (1204, 96, 1196), (1204.5, 96, 1194.2), (1204.5, 96.75, 1196.42)),
        (2, (1202, 99, 1198), (1202.5, 100, 1197.65), (1202.45, 99.25, 1198.5)),
    ):
        inspect = f"elnlab inspect {game.packed(pos)}"
        if "valve {" not in game.rcon(inspect):
            game.stock(game.builder, 8, "eln:pipe_throttle_valve")
            game.use(game.builder, window, feet, hit, ["8", "USE"])
        pair(window, role, feet, hit)
        open_board(window)
        page(window, "equipment")
        click(window, 196 + 118 * role, 172)
        click(window, 430, 310)
        reading = game.rcon(inspect)
        assert "setting:0.5" in reading, reading
        RESULTS[f"valve_{role}"] = reading
        game.capture(game.builder, window, f"native-valve-{role}-50-percent")
        click(window, 651, 310)
        game.keys(window, ["{ESC}"])

    pair(window, 3, (1201.26, 96, 1195.7), (1201.26, 96.35, 1198.5))
    open_board(window)
    page(window, "equipment")
    click(window, 550, 172)
    click(window, 430, 310)
    reading = game.rcon("eln describe 1201 96 1198 json")
    assert "Throttle (50%)" in reading, reading
    RESULTS["turbine"] = reading
    game.capture(game.builder, window, "turbine-native-throttle")
    click(window, 651, 310)
    game.keys(window, ["{ESC}"])


def load_bank(child, window):
    feet = (1200.5, 96, 1195.6)
    hit = (1200.5, 96.35, 1198.15)
    describe = "eln describe 1200 96 1198 json"
    if "programmable_load_bank" not in game.rcon(describe):
        game.stock(game.builder, 8, "eln:programmable_load_bank")
        game.use(game.builder, window, feet, game.hit((1200, 95, 1198), dy=1), ["8", "USE"])
    game.stock(game.builder, 4, "minecraft:air")
    game.use(game.builder, window, feet, hit, ["4", "USE"])
    game.keys(window, ["CLICK:360,122,left", "^a", "50", "CLICK:728,122,left", "^a", "600", "CLICK:192,195,left"])
    game.keys(window, ["{ESC}"])
    pair(window, 4, feet, hit)
    open_board(window)
    page(window, "equipment")
    click(window, 669, 172)
    click(window, 430, 310)
    game.capture(game.builder, window, "native-load-request")
    page(window, "main")
    control.wait_cooled(child)
    click(window, 191, 370)
    game.wait_for(child, f"data get block {REACTOR} nuclear", '"RUNNING"', 8)
    deadline = time.monotonic() + 25
    while time.monotonic() < deadline:
        bank = json.loads(game.rcon(describe))["reports"][0]["electrical"]["industrial_input"]["section"]
        volts, amps = abs(bank["u"]["num"]), abs(bank["i"]["num"])
        if volts > 8 and amps > 0:
            equivalent_watts = 50 ** 2 * amps / volts
            if 285 <= equivalent_watts <= 315:
                break
        time.sleep(.5)
    else:
        raise AssertionError(f"Expected 300 W nominal load at 50 V from the 50% command, measured {bank}")
    RESULTS["load_bank_half"] = {"volts": volts, "amps": amps, "equivalent_watts": equivalent_watts}
    click(window, 303, 370)
    game.keys(window, ["{ESC}"])
    game.use(game.builder, window, feet, hit, ["4", "USE"])
    game.capture(game.builder, window, "native-load-confirmed")
    game.keys(window, ["{ESC}"])


def pole(window, observer):
    pos = (1210, 96, 1205)
    at = game.packed(pos)
    feet = (1210.5, 96, 1202.4)
    touch = (1210.5, 96.6, 1205.5)
    game.stock(game.builder, 7, "eln:120_240v_secondary_utility_pole")
    game.use(game.builder, window, feet, game.hit((1210, 95, 1205), dy=1), ["7", "USE"])
    assert "120_240v_secondary_utility_pole" in game.rcon(f"eln describe {at} json")
    game.stock(game.builder, 4, "minecraft:air")
    game.use(game.builder, window, feet, touch, ["4", "USE"])
    click(window, 432, 108)
    game.keys(window, ["{ESC}"])
    game.stock(game.builder, 7, "eln:fault_indicator 2")
    game.use(game.builder, window, feet, touch, ["7", "USE", "USE"])
    paid = game.rcon(f"data get entity {game.builder} SelectedItem")
    assert "count: 1" in paid and "eln:fault_indicator" in paid, paid
    installed = game.rcon(f"eln describe {at} json")
    assert "De-energized" in installed and "Service L1" in installed, installed
    if observer:
        game.stock(game.observer, 4, "minecraft:air")
        game.use(game.observer, observer, feet, touch, ["4", "USE"])
        click(observer, 540, 404)
        click(observer, 553, 188)
        assert "Monitored circuit" in game.rcon(f"eln describe {at} json")
        game.keys(observer, ["{ESC}"])
        game.rcon(f"tp {game.observer} 1198 96 1201")
    game.use(game.builder, window, feet, touch, ["4", "USE"])
    click(window, 540, 404)
    game.capture(game.builder, window, "mounted-fault-indicator")
    click(window, 553, 188)
    assert "Monitored circuit" not in game.rcon(f"eln describe {at} json")
    count = game.rcon(f"clear {game.builder} eln:fault_indicator 0")
    assert "2 matching" in count, count
    game.keys(window, ["{ESC}"])
    RESULTS["pole_attachment"] = installed


def chunk_round_trip(child, observer):
    before = data("nuclear.active_charge")
    assert "remaining_work" in before
    game.rcon("forceload remove 1191 1190 1216 1209")
    game.rcon(f"tp {game.builder} 1700 100 1700")
    if observer:
        game.rcon(f"tp {game.observer} 1702 100 1700")
    game.wait_for(child, f"execute if loaded {REACTOR}", "Test failed", 45)
    game.rcon("forceload add 1191 1190 1216 1209")
    game.wait_for(child, f"data get block {REACTOR} nuclear", "binding", 15)
    assert data("nuclear.active_charge") == before
    RESULTS["evicted_charge"] = before
    RESULTS["reactor_identity"] = data("nuclear.binding.identity")
    RESULTS["equipment_links"] = game.rcon(f"data get block {BOARD} equipment")


def sandbox(child, window):
    control.wait_cooled(child)
    glass = [(1201, 96, 1199), (1203, 96, 1195), (1203, 96, 1201)]
    # Match the other terrain scaffolding. Granting vanilla glass to this client triggers recipe-book decoding errors.
    for position in glass:
        game.rcon(f"setblock {game.packed(position)} minecraft:glass")
        game.check_block(position, "minecraft:glass")
    open_board(window)
    load_held(window, 3)
    page(window, "main")
    click(window, 413, 370)
    page(window, "rods")
    click(window, 421, 181)
    click(window, 421, 229)
    page(window, "main")
    click(window, 191, 370)
    click(window, 663, 48)
    click(window, 255, 373)
    game.capture(game.builder, window, "sandbox-warning")
    game.wait_for(child, f"data get block {REACTOR} nuclear", '"FAILED"', 25)
    failed = data()
    assert 'reason: "MELTDOWN"' in failed and "sandbox_damage: 1b" in failed, failed
    assert "sandbox_blocks_removed: 2" in failed, failed
    assert sum("Test passed" in game.rcon(f"execute if block {game.packed(at)} minecraft:glass") for at in glass) == 1
    game.capture(game.builder, window, "sandbox-failed-chassis")
    status = game.rcon(f"eln reactorSandbox status {REACTOR}")
    identity = re.search(r"Identity ([0-9a-f-]{36})", status)
    assert identity and "Cleared the reactor" in game.rcon(f"eln reactorSandbox clearMarker {identity[1]}")
    assert "No active marker" in game.rcon(f"eln reactorSandbox clearMarker {identity[1]}")
    assert "sandbox_damage: 1b" in data()
    RESULTS["sandbox"] = failed
    game.keys(window, ["{ESC}"])


def verify(child, window, observer):
    if RESTART:
        RESULTS["evicted_charge"] = data("nuclear.active_charge")
        RESULTS["reactor_identity"] = data("nuclear.binding.identity")
        RESULTS["equipment_links"] = game.rcon(f"data get block {BOARD} equipment")
        assert 'state: "RUNNING"' not in data("nuclear")
        game.rcon(f"tp {game.builder} 1194 96 1203")
        open_board(window)
        game.capture(game.builder, window, "dedicated-restart-retained-board")
        game.keys(window, ["{ESC}"])
    elif SANDBOX:
        prepare_board(window)
        sandbox(child, window)
    elif EQUIPMENT:
        prepare_board(window)
        valves_and_turbine(window)
        load_bank(child, window)
        chunk_round_trip(child, observer)
    else:
        prepare_board(window)
        if os.environ.get("ELN_RUV2_SKIP_GRADES") != "1":
            open_board(window)
            click(window, 303, 370)
            if "automatic_refuel: 0b" not in data("operator"):
                page(window, "fuel")
                click(window, 282, 372)
                assert "automatic_refuel: 0b" in data("operator")
            game.keys(window, ["{ESC}"])
            for grade in range(1, 4):
                generate(child, window, grade)
            open_board(window)
            page(window, "fuel")
            click(window, 282, 372)
            assert "automatic_refuel: 1b" in data("operator")
            game.keys(window, ["{ESC}"])
        emergency(child, window, observer)
        pump(window)
        valves_and_turbine(window)
        load_bank(child, window)
        pole(window, observer)
        chunk_round_trip(child, observer)
    game.rcon("save-all flush")
    (game.run / "reactor-utility-results.json").write_text(json.dumps(RESULTS, indent=2) + "\n")


def replay(sandbox_settings=None, second_client=None):
    game.install(game.server)
    if SANDBOX or sandbox_settings is not None:
        config = game.server / "config/eln-synced.toml"
        config.write_text(sandbox_settings if sandbox_settings is not None else
                          "[nuclear.hazards]\nenabled = true\n[nuclear.hazards.sandbox]\nenabled = true\n"
                          "instability = true\nreactorDamage = true\nmeltdown = true\nblastEffects = true\n"
                          "blockDamageLimit = 2\ncontaminationTicks = 1200\n")
    child = game.launch(game.server, ["net.neoforged.fml.startup.Server", "--nogui"], "2G", 2)
    try:
        game.wait_for(child, "list", "players online", 120)
        before = game.minecraft_windows()
        game.start_client(game.builder)
        window, = game.minecraft_windows() - before
        observer = None
        open_observer = second_client if second_client is not None else not (SANDBOX or RESTART or EQUIPMENT)
        if open_observer:
            game.start_client(game.observer)
            observer, = game.minecraft_windows() - before - {window}
        verify(child, window, observer)
    finally:
        for client in game.children:
            if client.poll() is None:
                client.terminate()
                client.wait(timeout=15)
        game.stop_server(child, "reactor utility")


if __name__ == "__main__":
    if not SANDBOX and not RESTART and not EQUIPMENT:
        game.configure_fuel_duration(600)
    if game.resume:
        replay()
    else:
        if SANDBOX:
            raise SystemExit("Use a copy of the native acceptance world for the sandbox rehearsal.")
        plant.run_reactor(verify)
