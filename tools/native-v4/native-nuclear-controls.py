"""Operate the packaged advanced control room through two native Minecraft clients."""
import importlib.util
import json
from pathlib import Path
import re
import subprocess
import time

from native_session import (
    builder, observer, capture, check_block, children, hit, keys, launch, minecraft_windows,
    install, packed, position, rcon, resume, run, server, start_client, stock, stop_server, use, wait_for,
)

spec = importlib.util.spec_from_file_location("reactor_v4", Path(__file__).with_name("native-reactor-v4.py"))
plant = importlib.util.module_from_spec(spec)
spec.loader.exec_module(plant)

BOARD = (1196, 96, 1203)
EMERGENCY = (1196, 96, 1205)
LEGACY = (1003, 91, 998)
LEGACY_IDENTITY = "[I; -1123650139, -890484000, -1113293547, -414597827]"
STATIONS = [
    ("nuclear_rod_panel", (1196, 96, 1207)),
    ("nuclear_alarm_panel", (1196, 96, 1208)),
    ("nuclear_power_meter", (1196, 96, 1209)),
    ("nuclear_monitor", (1198, 96, 1206)),
]
ORIENTATIONS = [
    ((1196, 96, 1194), "east", (2.45, 0)),
    ((1202, 96, 1192), "south", (0, 2.45)),
    ((1208, 96, 1204), "north", (0, -2.45)),
]
CONTROLS = {
    "start": (8, -13), "stop": (8, -9), "manual": (8, -5), "auto": (8, -1),
    "a_up": (16, 1.4), "master_up": (8, 3), "az5": (13, 25),
    "reset": (8, 19), "menu": (16, -2),
}


def data(pos, key):
    return f"data get block {packed(pos)} {key}"


def value(key):
    output = rcon(data(plant.reactor, f"operator.{key}"))
    match = re.search(r": (-?\d+)[bL]?\s*$", output)
    assert match, output
    return int(match[1])


def targets():
    encoded = value("targets")
    return [(encoded >> (bank * 7)) & 127 for bank in range(4)]


def bound_device(window, name, pos, facing="west", offset=(-2.45, 0), linked=True):
    target = f"eln:{name}"
    stock(builder, 5, target)
    if linked:
        # The fuel hatch is unobstructed by the heat load in front of the bottom center cell.
        use(builder, window, (1200.5, 96, 1197.5), (1203.0, 97.5, 1197.5), ["5", "SHIFT_USE"])
        if "reactor_target" not in rcon(f"data get entity {builder} SelectedItem"):
            capture(builder, window, "board-link-failure")
            raise AssertionError("The installation kit did not copy the controller address")
    use(builder, window, (pos[0] + .5 + offset[0], pos[1], pos[2] + .5 + offset[1]),
        hit((pos[0], pos[1] - 1, pos[2]), dy=1), ["5", "USE"])
    check_block(pos, f"{target}[facing={facing},cell=1]")
    if linked:
        assert "[I;" in rcon(data(pos, "target.identity"))


def physical(name, window, actor=builder):
    y, z = CONTROLS[name]
    point = (BOARD[0] + .105, BOARD[1] + y / 16, BOARD[2] + z / 16)
    feet = (BOARD[0] - 2.45, BOARD[1], point[2] + (-.35 if actor == builder else .55))
    use(actor, window, feet, point, ["4", "USE"])


def probe_legacy(child):
    """Read the existing reactor in the original Nuclear V3 acceptance world."""
    x, _, z = LEGACY
    rcon(f"forceload add {x} {z}")
    try:
        check_block(LEGACY, "eln:nuclear_reactor")
        wait_for(child, data(LEGACY, "operator.targets"), "211366500", 10)
        identity = rcon(data(LEGACY, "nuclear.binding.identity")).replace(" ", "")
        assert LEGACY_IDENTITY.replace(" ", "") in identity
        assert '"OFF"' in rcon(data(LEGACY, "nuclear.state"))
        assert "eln:nuclear_spent_assembly" in rcon(data(LEGACY, "spent"))
        print("V3 world reactor, original identity and stored spent assembly verified", flush=True)
    finally:
        rcon(f"forceload remove {x} {z}")


def native_room(child, a, b, installed=False):
    if b is None:
        raise AssertionError("An observer client is required")
    rcon(f"gamemode survival {observer}")
    probe_legacy(child)
    rcon("time set 1000")
    rcon("weather clear")
    rcon("fill 1193 95 1202 1210 95 1210 minecraft:stone")
    rcon("fill 1194 95 1192 1204 95 1195 minecraft:stone")
    stock(builder, 4, "minecraft:air")
    stock(observer, 4, "minecraft:air")
    if installed:
        check_block(BOARD, "eln:nuclear_advanced_board[facing=west,cell=1]")
        check_block(EMERGENCY, "eln:nuclear_emergency_station[facing=west,cell=1]")
    else:
        for pos, facing, offset in ORIENTATIONS:
            bound_device(a, "nuclear_advanced_board", pos, facing, offset)
            lateral = (0, 1) if facing == "east" else (1, 0)
            for row in range(2):
                for column in range(3):
                    test = (pos[0] + (column - 1) * lateral[0], pos[1] + row, pos[2] + (column - 1) * lateral[1])
                    check_block(test, f"eln:nuclear_advanced_board[facing={facing}]")
            x, y, z = pos
            position(builder, (x + .5 + offset[0] * 1.45, y, z + .5 + offset[1] * 1.45),
                     (x + .5, y + 1, z + .5))
            capture(builder, a, f"board-{facing}")
        bound_device(a, "nuclear_advanced_board", BOARD)
        bound_device(a, "nuclear_emergency_station", EMERGENCY)
        for device, pos in STATIONS:
            bound_device(a, device, pos)
    identity = rcon(data(BOARD, "identity")).partition(": ")[2].strip()
    reactor_id = rcon(data(BOARD, "target.identity")).partition(": ")[2].strip()
    assert identity.startswith("[I;") and reactor_id.startswith("[I;")
    (run / "saved-identities.json").write_text(json.dumps({"board": identity, "target": reactor_id}, indent=2) + "\n")

    position(builder, (1192.2, 96, 1205.8), (1196.15, 96.95, 1204.45))
    capture(builder, a, "operator-room")
    physical("stop", a)
    assert targets() == [100, 100, 100, 100]
    physical("manual", a)
    assert value("manual") == 1
    physical("a_up", a)
    assert targets() == [90, 100, 100, 100]
    physical("master_up", a)
    assert targets() == [80, 90, 90, 90]
    for _ in range(4):
        physical("master_up", a)
    assert targets() == [40, 50, 50, 50]
    physical("menu", a)
    capture(builder, a, "manual-overview")
    capture(builder, a, "manual-rods-page", ["CLICK:220,99,left"])
    keys(a, ["CLICK:555,176,left"])
    assert targets()[0] != 40 and targets()[1:] == [50, 50, 50]
    capture(builder, a, "manual-adjusted-bank")
    keys(a, ["{ESC}"])

    stock(builder, 6, "eln:nuclear_fuel_assembly")
    use(builder, a, (1200.5, 96, 1197.5), (1203.0, 97.5, 1197.5), ["4", "USE"])
    capture(builder, a, "advanced-fuel-loading", ["CLICK:468,412,shiftleft"])
    keys(a, ["{ESC}"])
    assert "eln:nuclear_fuel_assembly" in rcon(data(plant.reactor, "fuel"))
    physical("start", b, observer)
    capture(observer, b, "unauthorized-board-start")
    assert '"RUNNING"' not in rcon(data(plant.reactor, "nuclear"))
    physical("start", a)
    wait_for(child, data(plant.reactor, "nuclear.state"), '"RUNNING"', 8)
    physical("auto", a)
    assert value("manual") == 0 and value("advanced_automatic") == 1
    before = value("generated_work")
    wait_for(child, data(plant.reactor, "nuclear.state"), '"RUNNING"', 8)
    physical("menu", a)
    capture(builder, a, "automatic-overview")
    physical("menu", b, observer)
    capture(observer, b, "observer-automatic-overview")
    assert value("generated_work") > before
    (run / "operating-tick-rate.txt").write_text(rcon("tick query"), encoding="utf-8")
    keys(b, ["{ESC}"])
    keys(a, ["{ESC}"])
    physical("az5", a)
    assert value("emergency") == 1 and targets() == [100, 100, 100, 100]
    paid = value("generated_work")
    physical("start", a)
    assert value("generated_work") == paid
    physical("menu", a)
    capture(builder, a, "emergency-shutdown-overview")
    keys(a, ["{ESC}"])

    # Cool using the native plant. Repeated clicks are explicit attempts, never an automatic reset.
    for _ in range(18):
        physical("reset", a)
        if not value("emergency"):
            break
        time.sleep(3)
    else:
        raise AssertionError("The main-board reset never became eligible")
    assert value("generated_work") == paid
    physical("start", a)
    wait_for(child, data(plant.reactor, "nuclear.state"), '"RUNNING"', 8)
    point = (EMERGENCY[0] + .14, EMERGENCY[1] + .63, EMERGENCY[2] + .5)
    use(builder, a, (EMERGENCY[0] - 2.5, 96, point[2]), point, ["4", "USE"])
    assert value("emergency") == 1
    capture(builder, a, "remote-az5")
    rcon("save-all flush")


def check_restart():
    child = launch(server, ["net.neoforged.fml.startup.Server", "--nogui"], "2G", 2, "restart")
    try:
        wait_for(child, "list", "players online", 120)
        expected = json.loads((run / "saved-identities.json").read_text())
        wait_for(child, data(plant.reactor, "operator.emergency"), "1b", 12)
        assert '"RUNNING"' not in rcon(data(plant.reactor, "nuclear.state"))
        assert expected["board"] in rcon(data(BOARD, "identity"))
        assert expected["target"] in rcon(data(BOARD, "target.identity"))
        assert expected["target"] in rcon(data(EMERGENCY, "target.identity"))
        remaining = rcon(data(plant.reactor, "nuclear.active_charge"))
        prior = minecraft_windows()
        client = start_client(builder, "restart-client")
        try:
            time.sleep(4)
            window, = minecraft_windows() - prior
            physical("menu", window)
            capture("restart-client", window, "emergency-latch-after-restart")
            assert value("emergency") == 1
            assert remaining == rcon(data(plant.reactor, "nuclear.active_charge"))
        finally:
            client.terminate()
            client.wait(timeout=20)
    finally:
        stop_server(child, "Restarted dedicated server")


def resume_control_room():
    """Continue from a captured plant save while developing the independent controls phase."""
    install(server)
    child = launch(server, ["net.neoforged.fml.startup.Server", "--nogui"], "2G", 3)
    try:
        wait_for(child, "list", "players online", 120)
        before = minecraft_windows()
        start_client(builder)
        time.sleep(4)
        a, = minecraft_windows() - before
        start_client(observer)
        time.sleep(4)
        b, = minecraft_windows() - before - {a}
        check_block(plant.reactor, "eln:nuclear_reactor")
        check_block(plant.turbine, "eln:50v_steam_turbine")
        installed = "Test passed" in rcon(f"execute if block {packed(BOARD)} eln:nuclear_advanced_board")
        native_room(child, a, b, installed=installed)
    finally:
        for client in children:
            if client.poll() is None:
                client.terminate()
        for client in children:
            try:
                client.wait(timeout=15)
            except subprocess.TimeoutExpired:
                client.kill()
                client.wait(timeout=5)
        stop_server(child, "Development dedicated server")


if __name__ == "__main__":
    if resume:
        resume_control_room()
    else:
        plant.run_reactor(native_room)
    check_restart()
