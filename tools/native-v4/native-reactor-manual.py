"""Check Manual sandbox recovery and progression on disposable copies of a native plant."""
import importlib
import json
import os
import time

v2 = importlib.import_module("native-reactor-utility-v2")
game = v2.game
GLASS = ("1201 96 1199", "1203 96 1195", "1203 96 1201")
SCENARIO = os.environ["ELN_RUV2_MANUAL"]


def capture(window, label):
    game.capture(game.builder, window, label)


def reading(path):
    return v2.data(path).split(": ", 1)[1].strip()


def wait_risk(threshold):
    deadline = time.monotonic() + 25
    while time.monotonic() < deadline:
        if int(reading("sandbox_sequence.progress")) >= threshold * 10:
            return
        time.sleep(.25)
    raise AssertionError(f"Instability did not reach {threshold}")


def glass_remaining():
    return sum("Test passed" in game.rcon(f"execute if block {at} minecraft:glass") for at in GLASS)


def protected(child, window, observer):
    v2.prepare_board(window)
    v2.control.wait_cooled(child)
    assert "remaining_work" not in v2.data("nuclear.active_charge")
    for at in GLASS:
        game.rcon(f"setblock {at} minecraft:glass")
    v2.open_board(window)
    v2.load_held(window, 1)
    v2.page(window, "overview")
    v2.press(window, "auto")
    assert reading("operator.manual") == "0b"
    capture(window, "auto-selected")
    v2.press(window, "manual")
    assert reading("operator.manual") == "1b"
    capture(window, "manual-selected")
    v2.page(window, "power")
    capture(window, "manual-selected-on-auto-tab")
    game.keys(window, ["{ESC}"])
    v2.open_board(window)
    capture(window, "manual-selected-after-reopen")
    game.keys(window, ["{ESC}"])

    game.rcon(f"gamemode survival {game.observer}")
    v2.open_board(observer, game.observer)
    game.capture(game.observer, observer, "read-only-mode")
    v2.press(observer, "auto", game.observer)
    assert reading("operator.manual") == "1b"
    current = reading("nuclear.state")
    game.keys(observer, ["{ESC}"])
    v2.control.physical("auto", observer, game.observer)
    v2.control.physical("start", observer, game.observer)
    assert reading("operator.manual") == "1b" and reading("nuclear.state") == current
    v2.RESULTS["observer_denied_mode_and_start"] = True

    v2.open_board(window)
    v2.press(window, "auto")
    v2.press(window, "start")
    game.wait_for(child, f"data get block {v2.REACTOR} nuclear.state", '"RUNNING"', 8)
    assert reading("nuclear.charge_capacity") == "432000"
    v2.RESULTS["rated_capacity_for_108000_ticks"] = int(reading("nuclear.charge_capacity"))
    v2.page(window, "fuel")
    capture(window, "auto-fuel-duration")
    game.rcon("setblock 1204 96 1196 minecraft:air")
    game.rcon("tick sprint 20000")
    game.wait_for(child, f"data get block {v2.REACTOR} operator.trip", '"COOLANT"', 150)
    game.rcon("tick sprint stop")
    assert reading("operator.manual") == "0b" and reading("operator.emergency") == "1b"
    assert "sandbox_damage" not in v2.data() and glass_remaining() == 3
    v2.page(window, "alarms")
    capture(window, "auto-protected-after-feed-disconnect")
    game.keys(window, ["{ESC}"])


def sandbox(child, window):
    assert reading("operator.trip") == '"COOLANT"' and glass_remaining() == 3
    v2.pair(window, 3, (1201.26, 96, 1195.7), (1201.26, 96.35, 1198.5))
    v2.open_board(window)
    v2.page(window, "equipment")
    v2.equipment_tab(window, 3)
    v2.press(window, "automatic_equipment")
    assert "automatic_operator" in game.rcon(f"data get block {v2.BOARD} equipment.turbine")
    v2.page(window, "overview")
    v2.press(window, "manual")
    assert reading("operator.manual") == "1b" and reading("operator.emergency") == "1b"
    v2.page(window, "equipment")
    capture(window, "sandbox-linked-automation-paused")
    v2.slide(window, "equipment", 50)
    v2.RESULTS["manual_turbine"] = game.rcon("eln describe 1201 96 1198 json")
    assert "Throttle (50%)" in v2.RESULTS["manual_turbine"]
    v2.page(window, "alarms")
    paid = reading("nuclear.active_charge")
    v2.press(window, "reset")
    assert reading("operator.emergency") == "0b" and reading("nuclear.active_charge") == paid
    v2.page(window, "fuel")
    if reading("operator.manual_refuel") == "0b":
        v2.press(window, "refuel")
    assert reading("operator.manual_refuel") == "1b"

    v2.page(window, "rods")
    v2.slide(window, "master", 0)
    v2.page(window, "overview")
    game.rcon("tick rate 4")
    v2.press(window, "start")
    game.wait_for(child, f"data get block {v2.REACTOR} nuclear.state", '"RUNNING"', 8)
    v2.press(window, "az5")
    assert reading("operator.trip") == '"EMERGENCY_BUTTON"' and reading("operator.emergency") == "1b"
    latched_charge = reading("nuclear.active_charge")
    v2.press(window, "auto")
    assert reading("operator.manual") == "1b" and reading("nuclear.active_charge") == latched_charge
    capture(window, "sandbox-az5-latched")
    game.rcon("tick rate 20")
    game.rcon("tick sprint 100")
    game.wait_for(child, "tick query", "Target tick rate: 20.0 per second", 8)
    v2.page(window, "alarms")
    v2.press(window, "reset")
    assert reading("operator.emergency") == "0b" and reading("nuclear.active_charge") == latched_charge
    v2.page(window, "rods")
    v2.slide(window, "master", 0)
    v2.page(window, "overview")
    game.rcon("tick rate 4")
    v2.press(window, "start")
    v2.page(window, "hazards")
    v2.press(window, "arm_hazards")
    wait_risk(36)
    assert reading("nuclear.state") == '"RUNNING"' and reading("nuclear.active_charge") != paid
    v2.page(window, "alarms")
    capture(window, "manual-sandbox-warning")
    v2.page(window, "overview")
    wait_risk(72)
    assert reading("nuclear.state") == '"RUNNING"' and int(reading("nuclear.damage")) > 0
    capture(window, "manual-sandbox-critical-damage")
    game.keys(window, ["{ESC}"])
    game.position(game.builder, (1198.5, 97, 1195.5), (1203.5, 97.8, 1198.5))
    game.wait_for(child, f"data get block {v2.REACTOR} nuclear.state", '"FAILED"', 25)
    capture(window, "meltdown-effects")
    game.rcon("tick rate 20")
    game.wait_for(child, f"data get block {v2.REACTOR} sandbox_blocks_removed", "block data: 2", 8)
    assert reading("last_shutdown.reason") == '"MELTDOWN"' and glass_remaining() == 1
    v2.open_board(window)
    capture(window, "permanently-damaged")
    assert reading("operator.manual") == "1b"
    game.keys(window, ["{ESC}"])
    v2.RESULTS.update(identity=reading("nuclear.binding.identity"), paid=reading("nuclear.active_charge"))


def restart(child, window):
    assert reading("nuclear.state") == '"FAILED"' and reading("nuclear.damage") == "100"
    assert reading("operator.manual") == "1b" and reading("operator.manual_refuel") == "1b"
    assert reading("sandbox_blocks_removed") == "2" and glass_remaining() == 1
    v2.open_board(window)
    capture(window, "permanent-damage-after-dedicated-restart")
    game.keys(window, ["{ESC}"])
    v2.RESULTS.update(identity=reading("nuclear.binding.identity"), paid=reading("nuclear.active_charge"))


def verify(child, window, observer):
    game.rcon("forceload add 1191 1190 1216 1209")
    if SCENARIO == "protected":
        protected(child, window, observer)
    elif SCENARIO == "sandbox":
        sandbox(child, window)
    elif SCENARIO == "restart":
        restart(child, window)
    else:
        raise ValueError(SCENARIO)
    v2.RESULTS["server_state"] = v2.data()
    game.rcon("save-all flush")
    (game.run / "manual-results.json").write_text(json.dumps(v2.RESULTS, indent=2) + "\n")


if __name__ == "__main__":
    if not game.resume:
        raise SystemExit("Use a disposable copy of a native plant with ELN_V4_RESUME_WORLD.")
    v2.SANDBOX = SCENARIO != "protected"
    if not v2.SANDBOX:
        config = game.server / "config/eln-synced.toml"
        config.write_text("[nuclear.hazards]\nenabled = true\n[nuclear.hazards.sandbox]\nenabled = false\n")
    v2.verify = verify
    v2.replay()
