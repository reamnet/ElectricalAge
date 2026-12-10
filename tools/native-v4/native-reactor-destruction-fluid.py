"""Replay the module and opt-in fictional hazard on copied packaged-server worlds."""
import importlib
import json
import os
import re
import time

v2 = importlib.import_module("native-reactor-utility-v2")
game = v2.game
scenario = os.environ.get("ELN_RUV2_DESTRUCTION", "active")
MODULE = (1194, 96, 1206)
AT = game.packed(MODULE)
FEET = (1194.5, 96, 1203.75)
FRONT = (1194.5, 96.78, 1206.125)
WATER = (1194.705, 96.32, 1206.125)
STEAM = (1194.295, 96.32, 1206.125)
VALVES = (
    ((1204, 96, 1196), (1204.5, 96, 1194.2), (1204.5, 96.75, 1196.42)),
    ((1202, 99, 1198), (1202.5, 100, 1197.65), (1202.45, 99.25, 1198.5)),
)
GLASS = ("1201 96 1199", "1203 96 1195", "1203 96 1201")
REPORT = dict(v2.RESULTS, scenario=scenario)


def use(window, point, actor=game.builder):
    game.stock(actor, 4, "minecraft:air")
    game.use(actor, window, FEET, point, ["4", "USE"])


def board_page(window, hazard=False, actor=game.builder):
    v2.open_board(window, actor)
    v2.page(window, "hazards" if hazard else "module", actor)


def module_data(key):
    return game.rcon(f"data get block {AT} {key}").strip()


def readings():
    reply = game.rcon(f"elnlab inspect {AT}")
    assert "Reactor Fluid Control Module" in reply, reply
    channels = re.findall(r"(inlet|outlet):\s*\[I;\s*(\d+),\s*(\d+),\s*(\d+),\s*(\d+),\s*(\d+)\]", reply)
    assert len(channels) == 2, reply
    return {key: dict(zip(("status", "setting", "open", "actual", "grams"), map(int, values), strict=True))
            for key, *values in channels}


def snap(window, name, actor=game.builder):
    game.capture(actor, window, name)


def valve_settings(*expected):
    for valve, desired in zip(VALVES, expected, strict=True):
        reply = game.rcon(f"elnlab inspect {game.packed(valve[0])}")
        values = re.findall(r"\bsetting:([0-9.]+)d?[,}]", reply)
        assert values and abs(float(values[0]) - desired) <= .015, (desired, reply)


def install(window):
    game.rcon("setblock 1194 95 1206 minecraft:stone")
    game.rcon("setblock 1194 96 1206 minecraft:air")
    game.stock(game.builder, 5, "eln:nuclear_fluid_module")
    game.use(game.builder, window, FEET, game.hit((1194, 95, 1206), dy=1), ["5", "USE"])
    game.check_block(MODULE, "eln:nuclear_fluid_module[facing=north]")
    game.stock(game.builder, 4, "minecraft:air")
    game.use(game.builder, window, (1194.5, 96, 1204.5), FRONT, ["4"])
    snap(window, "module-placed-unlinked")
    for channel, (position, feet, hit) in enumerate(VALVES):
        if "valve {" not in game.rcon(f"elnlab inspect {game.packed(position)}"):
            game.stock(game.builder, 8, "eln:pipe_throttle_valve")
            game.use(game.builder, window, feet, hit, ["8", "USE"])
        use(window, FRONT)
        v2.click(window, 208 + 300 * channel, 351)
        game.stock(game.builder, 7, "eln:scada_linker")
        game.use(game.builder, window, feet, hit, ["7", "USE"])
        assert "id:" in module_data("equipment." + ("inlet" if channel == 0 else "outlet"))


def wait_flows(child):
    end = time.monotonic() + 22
    while child.poll() is None and time.monotonic() < end:
        this = readings()
        if this["inlet"]["grams"] > 0 and this["outlet"]["grams"] > 0:
            return this
        time.sleep(.25)
    raise AssertionError(f"No simultaneous native water and steam flow: {this}")


def fluid(child, window, observer):
    install(window)
    # Commission the two native valve switches and prove their states are independent.
    use(window, WATER)
    valve_settings(0, 1)
    snap(window, "physical-inlet-closed")
    use(window, WATER)
    use(window, STEAM)
    valve_settings(1, 0)
    snap(window, "physical-steam-closed")
    use(window, STEAM)
    valve_settings(1, 1)
    if observer is not None:
        game.rcon(f"gamemode survival {game.observer}")
        game.rcon(f"tp {game.builder} 1191 96 1200")
        use(observer, WATER, game.observer)
        valve_settings(1, 1)
        use(observer, FRONT, game.observer)
        snap(observer, "module-read-only", game.observer)
        v2.click(observer, 387, 190)
        assert module_data("remote").endswith("0b")
        game.keys(observer, ["{ESC}"])
        game.rcon(f"tp {game.observer} 1193 96 1208")
        REPORT["observer_denied"] = True
    use(window, FRONT)
    snap(window, "module-local-selected")
    v2.click(window, 282, 309)
    valve_settings(.5, 1)
    first = readings()
    assert first["inlet"]["setting"] == first["inlet"]["actual"] == 50
    sock = module_data("settings")
    game.keys(window, ["{ESC}"])
    use(window, FRONT)
    assert module_data("settings") == sock
    snap(window, "module-reopened-with-setting")
    v2.click(window, 343, 138)
    assert module_data("remote").endswith("1b")
    snap(window, "module-remote-selected")
    game.keys(window, ["{ESC}"])
    board_page(window)
    v2.press(window, "link_module")
    game.use(game.builder, window, FEET, FRONT, ["7", "USE"])
    assert "identity:" in game.rcon(f"data get block {v2.BOARD} fluid_module")
    board_page(window)
    v2.slide(window, "steam", 50)
    valve_settings(.5, .5)
    snap(window, "board-fluid-remote-requested-and-actual")
    v2.slide(window, "steam", 100)
    v2.slide(window, "water", 100)
    valve_settings(1, 1)
    game.keys(window, ["{ESC}"])

    v2.control.wait_cooled(child)
    v2.open_board(window)
    v2.press(window, "auto")
    snap(window, "auto-selected")
    v2.press(window, "manual")
    assert v2.data("operator.manual").strip().endswith("1b")
    snap(window, "manual-selected")
    v2.press(window, "auto")
    v2.load_held(window, 3)
    v2.page(window, "overview")
    v2.press(window, "start")
    game.wait_for(child, f"data get block {v2.REACTOR} nuclear.state", '"RUNNING"', 10)
    REPORT["both_flows"] = wait_flows(child)
    v2.page(window, "module")
    snap(window, "board-fluid-flowing")
    v2.press(window, "steam_closed")
    valve_settings(1, 0)
    shut = readings()
    assert shut["outlet"]["grams"] == 0 and shut["outlet"]["actual"] == 0, shut
    snap(window, "board-steam-flow-stopped")
    v2.press(window, "steam_open")
    valve_settings(1, 1)
    v2.slide(window, "water", 50)
    valve_settings(.5, 1)
    REPORT["saved_module"] = module_data("settings")
    REPORT["saved_board_link"] = game.rcon(f"data get block {v2.BOARD} fluid_module").strip()
    game.keys(window, ["{ESC}"])
    v2.open_board(window)
    v2.press(window, "stop")
    assert 'reason: "OPERATOR_STOP"' in v2.data("last_shutdown")
    game.keys(window, ["{ESC}"])


def hazard(child, window, observer):
    for at in GLASS:
        game.rcon(f"setblock {at} minecraft:glass")
    v2.open_board(window)
    v2.press(window, "manual")
    assert "1b" in v2.data("operator.manual")
    game.keys(window, ["{ESC}"])
    if observer is not None:
        game.rcon(f"tp {game.builder} 1191 96 1200")
        v2.open_board(observer, game.observer)
        v2.page(observer, "hazards", game.observer)
        v2.press(observer, "arm_hazards", game.observer)
        assert "Found no elements" in v2.data("sandbox_sequence")
        snap(observer, "hazard-read-only", game.observer)
        game.keys(observer, ["{ESC}"])
        game.rcon(f"tp {game.observer} 1193 96 1208")
    board_page(window, hazard=True)
    snap(window, "hazard-settings")
    if scenario == "disabled":
        v2.page(window, "rods")
        v2.press(window, "overdrive")
        snap(window, "manual-sandbox-disabled")
        assert "Found no elements" in v2.data("sandbox_sequence")
        assert v2.data("nuclear.damage").split(": ")[-1].strip() == "0"
        assert "Found no elements" in v2.data("sandbox_receipt")
        assert all("Test passed" in game.rcon(f"execute if block {at} minecraft:glass") for at in GLASS)
        return
    game.rcon('summon minecraft:pig 1204.5 96 1201 {NoAI:1b,Tags:["eln_v2_effect_fixture"]}')
    v2.page(window, "rods")
    snap(window, "manual-sandbox-overdrive")
    v2.press(window, "overdrive")
    game.rcon("tick rate 5")
    game.wait_for(child, f"data get block {v2.REACTOR} sandbox_sequence", "intensity: 25", 10)
    v2.page(window, "hazards")
    snap(window, "hazards-sandbox-armed")
    v2.press(window, "arm_hazards")
    game.wait_for(child, f"data get block {v2.REACTOR} sandbox_sequence", "intensity: 0", 10)
    v2.press(window, "arm_hazards")
    snap(window, "instability-warning")
    game.rcon("tick rate 20")
    deadline = time.monotonic() + 20
    while time.monotonic() < deadline:
        status = game.rcon(f"eln reactorSandbox status {v2.REACTOR}")
        if "CRITICAL" in status:
            break
        time.sleep(.15)
    else:
        raise AssertionError(status)
    game.rcon("tick rate 5")
    snap(window, "critical-damage")
    game.keys(window, ["{ESC}"])
    game.position(game.builder, (1198.65, 97, 1195.25), (1202.5, 98, 1198.3))
    game.wait_for(child, f"eln reactorSandbox status {v2.REACTOR}", "stage MELTDOWN", 15)
    snap(window, "meltdown-smoke")
    game.wait_for(child, f"data get block {v2.REACTOR} nuclear.state", '"FAILED"', 12)
    snap(window, "terminal-blast")
    game.rcon("tick rate 20")
    receipt = v2.data("sandbox_receipt").strip()
    assert "blast: 1b" in receipt and "debris: 4" in receipt and "contamination: 1b" in receipt and "entities: 1" in receipt, receipt
    assert 'reason: "MELTDOWN"' in v2.data("last_shutdown")
    assert v2.data("breached_housing").strip().endswith("1b")
    assert "8.0f" in game.rcon("data get entity @e[tag=eln_v2_effect_fixture,limit=1] Health")
    debris = game.rcon('execute as @e[type=minecraft:item,x=1203,y=98,z=1198,distance=..10] run data get entity @s Item')
    assert sum(int(count) for count in re.findall(r'count: (\d+), id: "eln:nuclear_sandbox_debris"', debris)) == 4, debris
    assert v2.data("sandbox_blocks_removed").strip().endswith("2")
    assert sum("Test passed" in game.rcon(f"execute if block {at} minecraft:glass") for at in GLASS) == 1
    snap(window, "breached-remains")
    REPORT["terminal_receipt"] = receipt
    REPORT["contamination"] = game.rcon(f"eln reactorSandbox exposure {v2.REACTOR}").strip()
    assert "24 points" in REPORT["contamination"]
    assert "0 points" in game.rcon("eln reactorSandbox exposure 1203 96 1210")
    assert v2.data("sandbox_receipt").strip() == receipt
    board_page(window, hazard=True)
    snap(window, "terminal-board")
    game.keys(window, ["{ESC}"])


def restart(child, window):
    assert module_data("remote").endswith("1b")
    saved = readings()
    assert saved["inlet"]["setting"] == saved["inlet"]["actual"] == 50 and saved["outlet"]["actual"] == 100, saved
    assert '"FAILED"' in v2.data("nuclear.state")
    REPORT["terminal_receipt"] = v2.data("sandbox_receipt").strip()
    REPORT["saved_module"] = module_data("settings")
    REPORT["saved_board_link"] = game.rcon(f"data get block {v2.BOARD} fluid_module").strip()
    use(window, FRONT)
    snap(window, "module-after-dedicated-restart")
    game.keys(window, ["{ESC}"])
    identity = re.search(r"Identity ([0-9a-f-]{36})", game.rcon(f"eln reactorSandbox status {v2.REACTOR}"))
    assert identity
    assert "24 points" in game.rcon(f"eln reactorSandbox exposure {v2.REACTOR}")
    game.rcon(f"gamemode survival {game.builder}")
    game.rcon(f"item replace entity {game.builder} armor.chest with eln:nuclear_protective_vest")
    game.stock(game.builder, 8, "eln:nuclear_dosimeter")
    # The saved heater covers the controller's only exposed face. Clear that test equipment for the player access check.
    game.rcon(f"setblock {game.packed(v2.plant.heater)} minecraft:air")
    game.use(game.builder, window, (1202.35, 96, 1198.5), game.hit((1203, 96, 1198), dx=-1), ["8", "SHIFT_USE"])
    snap(window, "dosimeter-cleanup")
    game.wait_for(child, f"eln reactorSandbox exposure {v2.REACTOR}", "0 points", 10)
    assert "No active marker" in game.rcon(f"eln reactorSandbox clearMarker {identity[1]}")
    assert "0 points" in game.rcon(f"eln reactorSandbox exposure {v2.REACTOR}")
    assert v2.data("sandbox_receipt").strip() == REPORT["terminal_receipt"]
    # Keep the held break on the chassis from also mining the disposable world's foundation.
    game.rcon("setblock 1203 95 1198 minecraft:bedrock")
    game.stock(game.builder, 8, "minecraft:diamond_pickaxe")
    game.keys(window, ["8"])
    # This client's attack binding is G. Allow the Survival break to finish without changing the pregenerated options.
    script = game.run / "hold-attack.ps1"
    script.write_text((game.qualified / "window-input.ps1").read_text().replace(
        "Start-Sleep -Milliseconds 2600", "Start-Sleep -Milliseconds 7500"))
    game.powershell(script, {
        "ELN_NUCLEAR_PLAYER": window, "ELN_NUCLEAR_CLICK": "",
        "ELN_NUCLEAR_SEQUENCE": json.dumps(["ATTACK"]),
    })
    game.check_block((1203, 96, 1198), "minecraft:air")
    game.position(game.builder, (1199.5, 96, 1196.5), (1203.5, 97.5, 1198.5))
    snap(window, "chassis-cleaned")
    game.rcon("setblock 1203 95 1198 minecraft:stone")
    game.stock(game.builder, 9, "eln:nuclear_reactor")
    game.use(game.builder, window, (1202.35, 96, 1198.5), game.hit((1203, 95, 1198), dy=1), ["9", "USE"])
    game.check_block((1203, 96, 1198), "eln:nuclear_reactor[facing=west]")
    assert v2.data("nuclear.damage").split(": ")[-1].strip() == "0"
    assert "Found no elements" in v2.data("sandbox_receipt")
    assert identity[1] not in game.rcon(f"eln reactorSandbox status {v2.REACTOR}")
    snap(window, "replacement-chassis")
    REPORT["marker_cleared_once"] = True


def verify(child, window, observer):
    game.rcon("forceload add 1191 1190 1216 1209")
    game.rcon("time set noon")
    game.rcon("weather clear")
    if scenario == "active":
        fluid(child, window, observer)
        hazard(child, window, observer)
        saved = module_data("settings")
        game.rcon("forceload remove 1191 1190 1216 1209")
        game.rcon(f"tp {game.builder} 1700 100 1700")
        game.rcon(f"tp {game.observer} 1702 100 1700")
        game.wait_for(child, f"execute if loaded {AT}", "Test failed", 45)
        game.rcon("forceload add 1191 1190 1216 1209")
        assert module_data("settings") == saved
        REPORT["eviction"] = True
    elif scenario == "disabled":
        hazard(child, window, observer)
    elif scenario == "restart":
        restart(child, window)
    else:
        raise ValueError(scenario)
    game.rcon("save-all flush")
    (game.run / "destruction-fluid-results.json").write_text(json.dumps(REPORT, indent=2) + "\n")


if __name__ == "__main__":
    if not game.resume:
        raise SystemExit("Set ELN_V4_RESUME_WORLD to an existing native plant. The runner copies the world.")
    v2.verify = verify
    if scenario == "disabled":
        settings = "[nuclear.hazards]\nenabled = false\n"
    else:
        settings = ("[nuclear.hazards]\nenabled = true\n[nuclear.hazards.sandbox]\n"
                    "enabled = true\nreactorDamage = true\ninstability = true\nmeltdown = true\n"
                    "blastEffects = true\nblockDamageLimit = 2\ndestroyHousing = true\n"
                    "debrisCount = 4\ncontaminationTicks = 12000\nentityDamage = 2\n")
    v2.replay(settings, second_client=scenario == "active")
