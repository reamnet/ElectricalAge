"""Place native standard and AWG cables with two packaged Minecraft clients."""
import math
import os
import subprocess
import time
import traceback

from native_session import (
    capture, children, install, keys, launch, minecraft_windows, rcon, resume, server, start_client,
    stop_server, wait_for,
)


def verify_checks(checks):
    for command, expected in checks:
        answer = rcon(command)
        matched = expected(answer) if callable(expected) else expected in answer
        assert matched, answer


def lay_cables_and_busbar(name, builder_window, observer, observer_window):
    for command in (
        "forceload add 1030 1016 1046 1023",
        "fill 1030 96 1016 1046 102 1023 minecraft:air",
        "fill 1030 95 1016 1046 95 1023 minecraft:stone",
        f"gamemode survival {name}",
    ):
        rcon(command)
    keys(builder_window, ["{ESC}"])
    keys(observer_window, ["{ESC}"])
    for z, item, balance in (
        (1018, 'copper_10_awg_cable_600v[minecraft:custom_data={utilityLengthMeters:12.125d,utilityLengthUid:"sync-live-awg",utilityLegacyPlacement:1b}]', '9.125d'),
        (1021, 'cable_kit_lv[minecraft:custom_data={kitLen:96}]', 'kitLen: 48'),
    ):
        rcon(f"item replace entity {name} hotbar.8 with eln:{item}")
        rcon(f"tp {name} 1032.5 96 {z - 1.5} 0 39.0")
        keys(builder_window, ["9", "USE"])
        rcon(f"tp {name} 1035.5 96 {z - 1.5} 0 39.0")
        time.sleep(2)
        capture(name, builder_window, f"cable-preview-{z}")
        keys(builder_window, ["USE"])
        time.sleep(2)
        keys(builder_window, ["USE"])
        test = rcon(f"execute if block 1033 96 {z} eln:voxel_node")
        assert "Test passed" in test, test
        data = rcon(f"data get entity {name} SelectedItem.components.\"minecraft:custom_data\"")
        assert balance in data, data
    rcon(f"item replace entity {name} hotbar.8 with eln:small_copper_busbar")
    rcon(f"tp {name} 1038.5 96 1016.5 0 39.0")
    keys(builder_window, ["9", "USE"])
    test = rcon("execute if block 1038 96 1018 eln:small_copper_busbar")
    assert "Test passed" in test, test
    rcon(f"gamemode spectator {observer}")
    rcon(f"tp {observer} 1035.5 99 1016.5 0 38")
    capture(observer, observer_window, "cables-and-busbar")
    native_awg = "elnlab inspect 1033 96 1018"
    native_standard = "elnlab inspect 1033 96 1021"
    awg = rcon(native_awg)
    standard = rcon(native_standard)
    assert "  cable {" in awg and "wire:2203" in awg and "paid:16" in awg and "j:[[" in awg, awg
    assert "  cable {" in standard and "mm2:4" in standard and "j:[[" in standard, standard
    return [
        (native_awg, "wire:2203"),
        (native_standard, "mm2:4"),
        ("execute if block 1033 96 1018 eln:voxel_node", "Test passed"),
        ("execute if block 1033 96 1021 eln:voxel_node", "Test passed"),
        ("execute if block 1038 96 1018 eln:small_copper_busbar", "Test passed"),
    ]

def extend_orientation_matrix(name, window, observer):
    rcon("forceload add 1050 1023 1082 1044")
    if not resume:
        rcon("fill 1050 96 1023 1082 101 1044 minecraft:air")
        rcon("fill 1050 95 1023 1082 95 1044 minecraft:stone")
        rcon("fill 1052 96 1027 1075 101 1027 minecraft:stone")
        rcon("fill 1052 100 1034 1064 100 1040 minecraft:stone")

    def point(target, feet):
        dx,dy,dz = target[0]-feet[0], target[1]-feet[1]-1.62,target[2]-feet[2]
        yaw = math.degrees(math.atan2(-dx,dz))
        pitch = math.degrees(math.atan2(-dy,math.hypot(dx,dz)))
        rcon(f"tp {name} {feet[0]:.4f} {feet[1]:.4f} {feet[2]:.4f} {yaw:.4f} {pitch:.4f}")

    options = (
        ("standard-wall-horizontal", "cable_kit_lv", (1054.5,97.5,1027), (1057.5,97.5,1027),
         (1054.5,96,1024.6), (1057.5,96,1024.6), (1055,97,1026), "mm2:4"),
        ("thin-copper-wall-horizontal", "copper_18_awg_cable_300v", (1054.5,99.5,1027), (1057.5,99.5,1027),
         (1054.5,96,1024.6), (1057.5,96,1024.6), (1055,99,1026), "wire:"),
        ("standard-wall-vertical", "cable_kit_lv", (1061.5,96.5,1027), (1061.5,99.5,1027),
         (1061.5,96,1024.6), (1061.5,96,1024.6), (1061,98,1026), "mm2:4"),
        ("thick-aluminum-wall-vertical", "aluminum_4_0_awg_cable_1000v", (1067.5,96.5,1027), (1067.5,99.5,1027),
         (1067.5,96,1024.6), (1067.5,96,1024.6), (1067,98,1026), "wire:"),
        ("standard-ceiling", "cable_kit_lv", (1054.5,100,1036.5), (1057.5,100,1036.5),
         (1054.5,96,1034.6), (1057.5,96,1034.6), (1055,99,1036), "mm2:4"),
        ("multicore-ceiling", "copper_2c_18_awg_cable_300v", (1054.5,100,1039.5), (1057.5,100,1039.5),
         (1054.5,96,1037.6), (1057.5,96,1037.6), (1055,99,1039), "wire:"),
    )
    checked = []
    for label, item, start, end, first, last, inspection, witness in options:
        inspect = "elnlab inspect " + " ".join(map(str, inspection))
        if resume:
            assert witness in rcon(inspect)
            checked.append((inspect, witness))
            continue
        data = "kitLen:96" if item == "cable_kit_lv" else f'utilityLengthMeters:12.125d,utilityLengthUid:"{label}"'
        rcon(f"item replace entity {name} hotbar.8 with eln:{item}[minecraft:custom_data={{{data}}}]")
        point(start, first)
        keys(window, ["9", "USE"])
        point(end, last)
        time.sleep(1.0)
        capture(name, window, label + "-preview")
        keys(window, ["USE", "USE"])
        time.sleep(2)
        answer = rcon(inspect)
        assert "  cable {" in answer and witness in answer and "j:[[" in answer, answer
        stock = rcon(f'data get entity {name} SelectedItem.components."minecraft:custom_data"')
        assert ("kitLen: 48" if item == "cable_kit_lv" else "9.125d") in stock, stock
        checked.append((inspect, witness))
    if os.environ.get("ELN_NATIVE_V4_CORNERS") == "1":
        def route(label, item, start, end, first, last, expected, witness="  cable {"):
            data = "kitLen:256" if item == "cable_kit_lv" else f'utilityLengthMeters:16.0d,utilityLengthUid:"{label}"'
            rcon(f"item replace entity {name} hotbar.8 with eln:{item}[minecraft:custom_data={{{data}}}]")
            point(start, first)
            keys(window, ["9", "USE"])
            point(end, last)
            capture(name, window, label + "-preview")
            keys(window, ["USE"])
            time.sleep(2)
            keys(window, ["USE"])
            wait_for(child, expected, witness, 20)
            answer = rcon(expected)
            assert "  cable {" in answer and "j:[[" in answer, answer
            checked.append((expected, "  cable {"))
            return answer

        if not resume:
            for label, item, x in (
                ("official-inside-corner", "cable_kit_lv", 1072.5),
                ("awg-inside-corner", "copper_10_awg_cable_600v", 1074.5),
            ):
                route(label, item, (x,96,1024.5), (x,98.5,1027),
                      (x,96,1023.2), (x,96,1024.6), f"elnlab inspect {int(x)} 96 1026")
            rcon("fill 1078 96 1029 1080 101 1032 minecraft:stone")
            for label, item, y in (
                ("official-outside-corner", "cable_kit_lv", 97.5),
                ("awg-outside-corner", "copper_10_awg_cable_600v", 99.5),
            ):
                route(label, item, (1079.5,y,1029), (1081,y,1031.5),
                      (1079.5,96,1027.5), (1082.6,96,1031.5), f"elnlab inspect 1081 {int(y)} 1029")


        crossing = "elnlab inspect 1076 96 1039"
        if not resume or "  cable {" not in rcon(crossing):
            route("standard-crossing-east", "cable_kit_lv", (1071.5,96,1039.5), (1080.5,96,1039.5),
                  (1071.5,96,1038), (1080.5,96,1038), crossing)

        # Two routes share the center voxel cell on its opposing floor and ceiling faces.
        rcon("fill 1076 97 1036 1076 97 1042 minecraft:stone")
        for z in (1036, 1042):
            rcon(f"setblock 1075 95 {z} minecraft:air")
            rcon(f"setblock 1075 94 {z} minecraft:stone")
        disjoint = route("copper-crossing-ceiling", "copper_18_awg_cable_300v",
              (1076.5,97,1036.5), (1076.5,97,1042.5),
              (1075.5,95,1036.5), (1075.5,95,1042.5), crossing, "wire:")
        assert disjoint.count("  cable {") == 2 and "[I;2," not in disjoint, disjoint
        assert "face:0" in disjoint and "face:1" in disjoint, disjoint
        splice = route("copper-intentional-splice", "copper_18_awg_cable_300v",
              (1074.5,96.035,1039.5), (1074.5,96,1042.5),
              (1074.5,96,1038), (1074.5,96,1041), "elnlab inspect 1074 96 1039", "[I;2,")
        assert "[I;2," in splice, splice

        stock = 'eln:copper_10_awg_cable_600v[minecraft:custom_data={utilityLengthMeters:0.5d,utilityLengthUid:"refused"}]'
        rcon(f"item replace entity {name} hotbar.8 with {stock}")
        point((1071.5,96,1044.5), (1071.5,96,1042.5))
        keys(window, ["9", "USE"])
        point((1075.5,96,1044.5), (1075.5,96,1042.5))
        capture(name, window, "insufficient-awg-stock-preview")
        keys(window, ["USE", "USE"])
        assert "Test passed" in rcon("execute if block 1073 96 1044 minecraft:air")
        assert "utilityLengthMeters: 0.5d" in rcon(f'data get entity {name} SelectedItem.components."minecraft:custom_data"')

    rcon("save-all flush")
    rcon("forceload remove 1050 1023 1082 1044")
    for player in (name, observer):
        rcon(f"tp {player} 3000 102 3000")
    eviction = "execute if loaded 1055 97 1026"
    for _ in range(4):
        if "Test failed" in rcon(eviction):
            break
        time.sleep(15)
    else:
        raise AssertionError("player route fixture did not evict")
    rcon("forceload add 1050 1023 1082 1044")
    for inspect, expected in checked:
        assert expected in rcon(inspect)
    return checked


install(server)
child = launch(server, ["net.neoforged.fml.startup.Server", "--nogui"], "2G", 3)
placement_error = None
try:
    wait_for(child, "list", "players online", 120)
    rcon("difficulty peaceful")
    rcon("forceload add 986 990 1011 1000")
    pairs = [
        ("data get block 1001 91 990 waste.stack", "soak-gamma"),
        ("data get block 1003 91 998 spent", "eln:nuclear_spent_assembly"),
        ("data get block 999 91 998 target", "1003, 91, 998"),
        ("data get block 999 91 1000 target", "1003, 91, 998"),
    ]
    verify_checks(pairs)
    windows_before = minecraft_windows()
    start_client("Stage08A")
    time.sleep(4)
    a, = minecraft_windows() - windows_before
    start_client("Stage08C")
    time.sleep(4)
    b, = minecraft_windows() - windows_before - {a}
    assert all(name in rcon("list") for name in ("Stage08A","Stage08C"))
    rcon("tp Stage08A 998.5 91 990.15 -82.2 23.5")
    rcon("tp Stage08C 998.5 91 990.85 -97.8 23.5")
    for name, window in (("Stage08A", a), ("Stage08C", b)):
        rcon(f"item replace entity {name} hotbar.8 with minecraft:air")
        capture(name, window, "locker", ["9", "USE"])
    if os.environ.get("ELN_NATIVE_CABLES") == "1" or os.environ.get("ELN_NATIVE_V4_DEVICES") == "1":
        try:
            if os.environ.get("ELN_NATIVE_CABLES") == "1":
                if resume:
                    keys(a, ["{ESC}"])
                    keys(b, ["{ESC}"])
                else:
                    pairs.extend(lay_cables_and_busbar("Stage08A", a, "Stage08C", b))
                if os.environ.get("ELN_NATIVE_V4_ORIENTATIONS") == "1":
                    pairs.extend(extend_orientation_matrix("Stage08A", a, "Stage08C"))
            if os.environ.get("ELN_NATIVE_V4_DEVICES") == "1":
                from native_awg_devices import verify_devices

                if os.environ.get("ELN_NATIVE_CABLES") != "1":
                    keys(a, ["{ESC}"])
                pairs.extend(verify_devices("Stage08A", a))
        except (AssertionError, OSError, RuntimeError, subprocess.SubprocessError) as error:
            placement_error = error
            traceback.print_exc()
            try:
                capture("Stage08A", a, "placement-error")
            except (OSError, RuntimeError, subprocess.SubprocessError):
                traceback.print_exc()
    rcon("save-all flush")
    verify_checks(pairs)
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
    time.sleep(2)
    verify_checks(pairs)
    if os.environ.get("ELN_NATIVE_CABLES") == "1" and placement_error is None:
        windows_before = minecraft_windows()
        cutter = start_client("Stage08A", "Stage08A-reopened")
        try:
            time.sleep(4)
            window, = minecraft_windows() - windows_before
            rcon("gamemode survival Stage08A")
            rcon("clear Stage08A eln:copper_10_awg_cable_600v")
            rcon("item replace entity Stage08A hotbar.8 with minecraft:shears")
            rcon("tp Stage08A 1033.5 96 1016.5 0 39")
            time.sleep(5)
            capture("Stage08A-reopened", window, "before-paid-cut", ["9"])
            keys(window, ["ATTACK"])
            assert "Test passed" in rcon("execute if block 1033 96 1018 minecraft:air")
            assert "Test passed" in rcon("execute if block 1033 95 1018 minecraft:stone")
            assert "Test passed" in rcon("execute if block 1034 96 1018 eln:voxel_node")
            rcon("tp Stage08A 1033.5 96 1018.5")
            time.sleep(2)
            inventory = rcon("data get entity Stage08A Inventory")
            assert inventory.count("eln:copper_10_awg_cable_600v") == 1 and "utilityLengthMeters: 1.0d" in inventory, inventory
            capture("Stage08A-reopened", window, "after-paid-cut")
        finally:
            if cutter.poll() is None:
                cutter.terminate()
            cutter.wait(timeout=15)
    rcon("save-all flush")
finally:
    stop_server(reopened, "Reopened dedicated server")

if placement_error is not None:
    raise placement_error
