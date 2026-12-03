"""Native terminal, breaker panel and rigid busbar routes shared by the cable scenarios."""
import json
import time

from native_session import capture, check_block, keys, packed, position, rcon, stock, use


def verify_devices(player, window):
    rcon("forceload add 1090 1037 1108 1057")
    rcon("fill 1090 96 1037 1108 101 1057 minecraft:air")
    rcon("fill 1090 95 1037 1108 95 1057 minecraft:stone")
    rcon("fill 1092 96 1046 1100 100 1046 minecraft:stone")
    rcon(f"gamemode survival {player}")
    checks = []

    def place(item, cell, target, feet, expected=None):
        stock(player, 8, "eln:" + item)
        use(player, window, feet, target, ["8", "USE"])
        check_block(cell, "eln:" + (expected or item))

    def power(cell, face, feet, voltage):
        place("electrical_source", cell, face, feet, "six_node")
        stock(player, 8, "minecraft:air")
        use(player, window, feet, (face[0], face[1] + .09, face[2] - .09), ["8", "USE"])
        keys(window, ["CLICK:332,268,left", "^a", str(voltage), "CLICK:568,269,left", "{ESC}"])

    def lay(item, label, start, end, first, last, terminal):
        stock(player, 9, "eln:" + item)
        use(player, window, first, start, ["9", "USE"])
        position(player, last, end)
        capture(player, window, f"{label}-preview")
        keys(window, ["USE"])
        time.sleep(3)
        command = "elnlab inspect " + packed(terminal)
        answer = rcon(command)
        joint = "[I;4," if "[I;4," in answer else "[I;260,"
        assert "  cable {" in answer and joint in answer, answer
        checks.append((command, joint))

    def voltage(cell, minimum):
        command = "eln describe " + packed(cell) + " json"

        def powered(reply):
            report = json.loads(reply)["reports"][0]
            readings = [fields["section"]["u"]["num"] for fields in report["electrical"].values()]
            return bool(readings) and max(readings) > minimum

        reply = rcon(command)
        assert powered(reply), reply
        checks.append((command, powered))

    for item, z in (("cable_kit_mv", 1039), ("copper_10_awg_cable_600v", 1042)):
        power((1094,96,z), (1094.5,96,z+.5), (1094.5,96,z-1.5), 200)
        place("200_v_workshop_outlet", (1098,96,z), (1098.5,96,z+.5), (1098.5,96,z-1.5))
        lay(item, f"{item}-workshop-outlet",
            (1095.24,96,z+.5), (1097.76,96,z+.5),
            (1095.24,96,z-1.5), (1097.76,96,z-1.5), (1097,96,z))
        voltage((1098,96,z), 199)

    power((1094,97,1045), (1094.5,97.5,1046), (1094.5,96,1043.5), 120)
    place("twelve_circuit_american_breaker_panel", (1098,97,1045),
          (1098.5,97.5,1046), (1098.5,96,1043.5))
    lay("copper_10_awg_cable_600v", "awg-breaker-panel",
        (1095.24,97.5,1046), (1097.76,97.5,1046),
        (1095.24,96,1043.5), (1097.76,96,1043.5), (1097,97,1045))
    voltage((1098,97,1045), 119)

    z = 1052
    power((1094,96,z), (1094.5,96,z+.5), (1094.5,96,z-1.5), 48)
    place("800_v_cable_feed_insulator", (1098,96,z), (1098.5,96,z+.5), (1098.5,96,z-1.5))
    lay("copper_10_awg_cable_600v", "awg-grid-feed",
        (1095.24,96,z+.5), (1097.76,96,z+.5),
        (1095.24,96,z-1.5), (1097.76,96,z-1.5), (1097,96,z))
    voltage((1098,96,z), 47)

    for x in (1103, 1104):
        place("small_copper_busbar", (x,96,z), (x+.5,96,z+.5), (x+.5,96,z-1.5))
    place("800_v_cable_feed_insulator", (1102,96,z),
          (1103.43,96.5,z+.5), (1101.5,96,z+.5))
    stock(player, 7, 'eln:overhead_cable[minecraft:custom_data={mm2:4,blocks:16}]')
    use(player, window, (1098.5,96,z-1.5), (1098.5,96.2,z+.5), ["7", "USE"])
    use(player, window, (1101,96,z+.5), (1102.75,96.5,z+.5), ["USE"])
    voltage((1104,96,z), 47)
    capture(player, window, "awg-fed-rigid-busbar")
    return checks
