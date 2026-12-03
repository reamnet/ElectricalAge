"""Measure movement of real multiplayer clients around powered ELN fans."""
import re
import time

import native_session as native
rcon, stock, use, keys = native.rcon, native.stock, native.use, native.keys
builder, observer = native.builder, native.observer
models = (
    ("compact_desktop_box_fan", 1250, 120),
    ("classic_box_fan", 1260, 120),
    ("metal_shop_box_fan", 1270, 120),
    ("industrial_five_block_fan", 1283, 240),
)
floor_y, fan_z = 96, 1270


def source_voltage(window, x, voltage):
    stock(builder, 8, "minecraft:air")
    use(builder, window, (x + .5, floor_y, fan_z + 3.4),
        (x + .5, floor_y + .07, fan_z + 1.5), ["8", "USE"])
    keys(window, ["CLICK:332,268,left", "^a", str(voltage), "CLICK:568,269,left", "{ESC}"])


def read_z(player):
    reply = rcon(f"data get entity {player} Pos[2]")
    match = re.search(r"([-+0-9.]+(?:[eE][-+]?[0-9]+)?)d\s*$", reply)
    assert match, reply
    return float(match.group(1))


def set_position(player, x, z, yaw):
    rcon(f"tp {player} {x:.3f} {floor_y} {z:.3f} {yaw} 0")


def travel(player, x, duration=1.0):
    initial = fan_z - .43
    set_position(player, x, initial, 180)
    time.sleep(duration)
    return initial - read_z(player)


def layout(window):
    for command in ("forceload add 1246 1256 1290 1279",
        "fill 1246 96 1256 1290 101 1279 minecraft:air",
        "fill 1246 95 1256 1290 95 1279 minecraft:smooth_stone"):
        rcon(command)
    for model, x, volts in models:
        stock(builder, 9, "eln:" + model)
        use(builder, window, (x + .5, floor_y, fan_z - 2),
            (x + .5, floor_y, fan_z + .5), ["9", "USE"])
        native.check_block((x, floor_y, fan_z), "eln:" + model)
        stock(builder, 8, "eln:electrical_source")
        use(builder, window, (x + .5, floor_y, fan_z + 3.4),
            (x + .5, floor_y, fan_z + 1.5), ["8", "USE"])
        native.check_block((x, floor_y, fan_z + 1), "eln:six_node")
        source_voltage(window, x, volts)
        rcon(f"eln describe {x} {floor_y} {fan_z} json")
    time.sleep(12)


def walk(window, x):
    controls = native.run / "fan-movement-input.ps1"
    if not controls.exists():
        base = (native.qualified / "window-input.ps1").read_text()
        pressed = """} elseif ($action -eq 'WALK') {
            [ElnClientInput]::keybd_event(0x57,0x11,0,[UIntPtr]::Zero)
            Start-Sleep -Milliseconds 600
            [ElnClientInput]::keybd_event(0x57,0x11,2,[UIntPtr]::Zero)
        } elseif ($action -eq 'ATTACK') {"""
        controls.write_text(base.replace("} elseif ($action -eq 'ATTACK') {", pressed, 1))
    initial = fan_z - .43
    set_position(builder, x, initial, 90)
    native.powershell(controls, {
        "ELN_NUCLEAR_PLAYER": window, "ELN_NUCLEAR_CLICK": "",
        "ELN_NUCLEAR_SEQUENCE": '["WALK"]',
    })
    return initial - read_z(builder)


def measure(a, b):
    results = [travel(builder, x + .5) for _, x, _ in models]
    print("standing compact, classic, shop and industrial, blocks:", results, flush=True)
    assert 0.02 < results[0] < results[1] < results[2] < results[3], results
    x = models[-1][1]
    native.position(observer, (1286.4, 96, 1265.0), (1283.5, 98.2, 1270.5))
    native.capture(observer, b, "industrial-fan")
    set_position(builder, x, fan_z - .43, 180)
    set_position(observer, x + 1, fan_z - .43, 180)
    time.sleep(1)
    assert fan_z - read_z(observer) > .70 and fan_z - read_z(builder) > .70
    rcon(f"fill {x-3} 96 {fan_z-2} {x+3} 100 {fan_z-2} minecraft:glass")
    set_position(builder, x + .5, fan_z - 2.7, 180)
    time.sleep(1)
    assert abs(read_z(builder) - (fan_z - 2.7)) < .04
    rcon(f"fill {x-3} 96 {fan_z-2} {x+3} 100 {fan_z-2} minecraft:air")
    powered_walk = walk(a, x + .5)
    source_voltage(a, x, 0)
    assert abs(travel(builder, x + .5)) < .04
    unpowered_walk = walk(a, x + .5)
    print("walking industrial fan on and off, axial blocks:", powered_walk, unpowered_walk, flush=True)
    assert powered_walk > .15 and abs(unpowered_walk) < .04
    source_voltage(a, x, models[-1][2])
    time.sleep(13)
    assert travel(builder, x + .5) > .15
    rcon("save-all flush")


def launch_server(name):
    process = native.launch(native.server, ["net.neoforged.fml.startup.Server", "--nogui"], "2G", 3, name)
    try:
        native.wait_for(process, "list", "players online", 120)
    except (OSError, RuntimeError):
        if process.poll() is None:
            process.terminate()
            process.wait(timeout=15)
        raise
    return process


def main():
    native.install(native.server)
    server = launch_server("launch")
    try:
        existing = native.minecraft_windows()
        native.start_client(builder)
        time.sleep(4)
        a, = native.minecraft_windows() - existing
        native.start_client(observer)
        time.sleep(4)
        b, = native.minecraft_windows() - existing - {a}
        for player in (builder, observer):
            rcon(f"gamemode survival {player}")
        layout(a)
        measure(a,b)
        native.stop_server(server, "Fan server")
        server = launch_server("restart")
        for item, x, _ in models:
            native.check_block((x, floor_y, fan_z), "eln:" + item)
            rcon(f"eln describe {x} {floor_y} {fan_z} json")
    finally:
        for process in native.children:
            if process.poll() is None:
                process.terminate()
        for process in native.children:
            try:
                process.wait(timeout=15)
            except native.subprocess.TimeoutExpired:
                process.kill()
                process.wait(timeout=5)
        native.stop_server(server, "Fan server")


if __name__ == "__main__":
    main()
