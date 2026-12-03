"""Mount and connect outlets with two packaged Minecraft clients."""
import math
import os
import re
import subprocess
import time
import traceback

from native_session import (
    capture, children, install, keys, launch, minecraft_windows, rcon, server, start_client,
    stop_server, wait_for,
)


def breaker_panel(name, window):
    rcon("forceload add 1068 1008 1122 1026")
    rcon("fill 1068 95 1008 1122 95 1026 minecraft:stone")
    rcon(f"gamemode survival {name}")
    rcon(f"item replace entity {name} hotbar.8 with eln:twelve_circuit_american_breaker_panel")
    rcon(f"tp {name} 1071.5 96 1014.5 0 12")
    capture(name, window, "breaker-held", ["9"])
    keys(window, ["q"])
    drop = 'execute positioned 1071.5 96 1014.5 if entity @e[type=minecraft:item,distance=..6]'
    wait_for(child, drop, "Test passed", 10)
    rcon(f"tp {name} 1071.5 96 1014.1 0 37")
    capture(name, window, "breaker-dropped")
    rcon(f"item replace entity {name} hotbar.8 with eln:twelve_circuit_american_breaker_panel")
    capture(name, window, "breaker-inventory", ["e"])
    keys(window, ["{ESC}"])
    rcon(f"gamemode creative {name}")
    capture(name, window, "breaker-creative", [
        "e", "CLICK:601,82,left", "twelve circuit"])
    capture(name, window, "breaker-jei", [
        "CLICK:469,125,left", "^a", "{BACKSPACE}", "CLICK:737,452,left", "twelve circuit"])
    keys(window, ["CLICK:737,452,left", "^a", "{BACKSPACE}"])
    keys(window, ["{ESC}"])
    rcon(f"gamemode survival {name}")

def place_surface_outlets(name, window, observer, observer_window):
    rcon("forceload add 1068 1008 1122 1026")
    rcon("fill 1068 96 1008 1122 102 1026 minecraft:air")
    rcon("fill 1068 95 1008 1122 95 1026 minecraft:stone")
    rcon(f"gamemode survival {name}")
    keys(observer_window, ["{ESC}"])
    directions = (
        ("north", (0, 0, -1)), ("south", (0, 0, 1)), ("east", (1, 0, 0)),
        ("west", (-1, 0, 0)), ("up", (0, 1, 0)), ("down", (0, -1, 0)),
    )
    pairs = []

    def camera(point, x, z):
        dx, dy, dz = point[0] - x, point[1] - 97.62, point[2] - z
        yaw = math.degrees(math.atan2(-dx, dz))
        pitch = math.degrees(math.atan2(-dy, math.hypot(dx, dz)))
        return f"tp {name} {x:.4f} 96 {z:.4f} {yaw:.4f} {pitch:.4f}"

    for index, (facing, vector) in enumerate(directions):
        x, z = 1073 + index * 8, 1018
        dx, dy, dz = vector
        y = 95 if dy == 1 else 99 if dy == -1 else 97
        rcon(f"setblock {x} {y} {z} minecraft:stone")
        point = (x + .5 + .5 * dx, y + .5 + .5 * dy, z + .5 + .5 * dz)
        eye_x = point[0] + 2.25 * dx
        eye_z = point[2] + 2.25 * dz if not dy else point[2] - 2
        pose = camera(point, eye_x, eye_z)
        rcon(f"item replace entity {name} hotbar.8 with eln:200_v_workshop_outlet")
        rcon(pose)
        keys(window, ["9", "USE"])
        support = f"execute if block {x} {y} {z} minecraft:stone"
        outlet = f"execute if block {x + dx} {y + dy} {z + dz} eln:200_v_workshop_outlet[facing={facing},recessed=false]"
        for command in [support, outlet]:
            assert "Test passed" in rcon(command), command
            pairs.append((command, "Test passed"))
        machine_x, machine_z = x + 3, z + 4
        floor = camera((machine_x + .5, 96, machine_z + .5), machine_x + .5, machine_z - 1.5)
        machine = camera((machine_x + .5, 96.5, machine_z + .5), machine_x + .5, machine_z - 1.5)
        rcon(f"item replace entity {name} hotbar.8 with eln:fabricator")
        rcon(floor)
        keys(window, ["9", "USE"])
        assert "Test passed" in rcon(f"execute if block {machine_x} 96 {machine_z} eln:fabricator")
        rcon(f"item replace entity {name} hotbar.8 with eln:200_v_workshop_cord")
        if index == 0:
            capture(name, window, "held-plug", ["9"])
            capture(name, window, "inventory-plug", ["e"])
            keys(window, ["{ESC}"])
        rcon(pose)
        keys(window, ["9", "USE"])
        assert "cordSelection" in rcon(f'data get entity {name} SelectedItem.components."minecraft:custom_data"')
        rcon(machine)
        keys(window, ["USE"])
        assert "Test failed" in rcon(f"execute if items entity {name} weapon.mainhand eln:200_v_workshop_cord")
        rcon(pose)
        capture(name, window, f"connected-{facing}")
        if index == 4:
            rcon(pose.replace(name, observer))
            capture(observer, observer_window, "floor-outlet-cord-multiplayer")
    return pairs

install(server)
child = launch(server, ["net.neoforged.fml.startup.Server", "--nogui"], "2G", 3)
placement_error = None
try:
    wait_for(child, "list", "players online", 120)
    rcon("forceload add 986 990 1011 1000")
    pairs = [
        ("data get block 1001 91 990 waste.stack", "soak-gamma"),
        ("data get block 1003 91 998 spent", "eln:nuclear_spent_assembly"),
        ("data get block 999 91 998 target", "1003, 91, 998"),
        ("data get block 999 91 1000 target", "1003, 91, 998"),
    ]
    for command, expected in pairs:
        value=rcon(command)
        assert expected in value, value
    windows_before = minecraft_windows()
    start_client("Stage08A")
    time.sleep(4)
    a, = minecraft_windows() - windows_before
    icon_only = os.environ.get("ELN_NATIVE_V4_ICON_ONLY") == "1"
    if not icon_only:
        start_client("Stage08C")
        time.sleep(4)
        b, = minecraft_windows() - windows_before - {a}
        assert all(name in rcon("list") for name in ("Stage08A","Stage08C"))
        rcon("tp Stage08A 998.5 91 990.15 -82.2 23.5")
        rcon("tp Stage08C 998.5 91 990.85 -97.8 23.5")
        for name, window in (("Stage08A", a), ("Stage08C", b)):
            rcon(f"item replace entity {name} hotbar.8 with minecraft:air")
            capture(name, window, "locker", ["9", "USE"])
    if os.environ.get("ELN_NATIVE_CABLES") == "1":
        try:
            if icon_only:
                stock_position = "1071.5 96 1014.5 0 12"
                rcon("forceload add 1068 1008 1122 1026")
                rcon("fill 1068 95 1008 1122 95 1026 minecraft:stone")
                rcon(f"tp Stage08A {stock_position}")
                rcon("item replace entity Stage08A hotbar.8 with eln:200_v_workshop_cord")
                capture("Stage08A", a, "held-workshop-plug", ["9"])
            else:
                keys(a, ["{ESC}"])
                pairs.extend(place_surface_outlets("Stage08A", a, "Stage08C", b))
            breaker_panel("Stage08A", a)
        except (AssertionError, OSError, RuntimeError, subprocess.SubprocessError) as error:
            placement_error = error
            traceback.print_exc()
            try:
                capture("Stage08A", a, "placement-error")
            except (OSError, RuntimeError, subprocess.SubprocessError):
                traceback.print_exc()
    rcon("save-all flush")
    for command, expected in pairs:
        value=rcon(command)
        assert expected in value, value
finally:
    for c in children:
        if c.poll() is None:
            c.terminate()
    for c in children:
        try:
            c.wait(timeout=15)
        except subprocess.TimeoutExpired:
            c.kill()
            c.wait(timeout=5)
    stop_server(child, "Dedicated server")

reopened = launch(server, ["net.neoforged.fml.startup.Server", "--nogui"], "2G", 3, "reopen")
try:
    wait_for(reopened, "list", "players online", 120)
    wait_for(reopened, pairs[0][0], pairs[0][1], 20)
    for command, expected in pairs:
        value = rcon(command)
        assert expected in value, value
    rcon("save-all flush")
finally:
    stop_server(reopened, "Reopened dedicated server")

if placement_error is not None:
    raise placement_error
