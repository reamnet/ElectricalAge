"""Replay fuel cycling on a copied player-built reactor plant in a native client."""
import importlib
import json
import os
import re
import time

v2 = importlib.import_module("native-reactor-utility-v2")
game = v2.game
FUEL_HOPPER = "1202 97 1197"
SPENT_CHEST = "1203 94 1198"
BASELINE = os.environ.get("ELN_RUV2_FUEL_BASELINE") == "1"
RESTART = v2.RESTART


def count(output):
    return sum(map(int, re.findall(r"count: (\d+)", output)))


def add_fuel(amount):
    game.rcon(f"item replace block {FUEL_HOPPER} container.0 with eln:nuclear_fuel_assembly[eln:nuclear_grade=2] {amount}")


def snapshot():
    state = v2.data()
    heater = json.loads(game.rcon(f"eln describe {game.packed(v2.plant.heater)} json"))["reports"][0]
    section = heater["electrical"]["load"]["section"]
    return {"server_state": state, "load_w": abs(section["u"]["num"] * section["i"]["num"])}


def collect(child, finish):
    samples = []
    for _ in range(240):
        assert child.poll() is None, "The dedicated server stopped"
        samples.append(snapshot())
        if finish(samples[-1]["server_state"]):
            return samples
        time.sleep(.45)
    raise AssertionError("Timed out waiting for the reactor fuel transition")


def verify(child, window, observer):
    game.rcon("forceload add 1191 1190 1216 1209")
    game.rcon(f"gamemode survival {game.builder}")
    if RESTART:
        v2.RESULTS.update(evicted_charge=v2.data("nuclear.active_charge"),
                          evicted_capacity=v2.data("nuclear.charge_capacity"),
                          evicted_fuel=v2.data("fuel"),
                          reactor_identity=v2.data("nuclear.binding.identity"),
                          equipment_links=game.rcon(f"data get block {v2.BOARD} equipment"),
                          post_restart=v2.data())
        assert 'state: "RUNNING"' not in v2.RESULTS["post_restart"]
        v2.open_board(window)
        v2.page(window, "fuel")
        game.capture(game.builder, window, "fuel-after-dedicated-restart")
        return
    v2.prepare_board(window)
    v2.control.wait_cooled(child)
    if 'fuel_wait:' in v2.data("nuclear"):
        v2.control.physical("stop", window)
    assert "remaining_work" not in v2.data("nuclear.active_charge")
    assert count(v2.data("fuel")) == 0
    game.rcon(f"setblock {FUEL_HOPPER} minecraft:hopper[facing=east]")
    chest_before = 0
    if not BASELINE:
        game.rcon(f"setblock {SPENT_CHEST} minecraft:chest")
        game.rcon("setblock 1203 95 1198 minecraft:hopper[facing=down]")
        time.sleep(1)
        chest_before = count(game.rcon(f"data get block {SPENT_CHEST} Items"))
    spent_before = count(v2.data("spent"))
    add_fuel(3)
    game.wait_for(child, f"data get block {v2.REACTOR} fuel", "count: 3", 12)
    v2.control.physical("start", window)
    game.wait_for(child, f"data get block {v2.REACTOR} nuclear", '"RUNNING"', 8)
    v2.RESULTS["loaded"] = snapshot()
    assert count(v2.data("fuel")) == 2
    assert count(v2.data("spent")) == spent_before
    v2.open_board(window)
    if not BASELINE:
        v2.page(window, "fuel")
    game.capture(game.builder, window, "fuel-assembly-running")
    if BASELINE:
        samples = collect(child, lambda state: 'reason: "CHARGE_COMPLETE"' in state)
        assert count(v2.data("fuel")) == 2 and count(v2.data("spent")) == spent_before + 1
    else:
        samples = collect(child, lambda state: 'fuel_wait: "WAITING_FOR_FUEL"' in state)
        assert any('completed_cycles: 1L' in s["server_state"] and 'state: "RUNNING"' in s["server_state"] for s in samples)
        assert any('completed_cycles: 2L' in s["server_state"] and 'state: "RUNNING"' in s["server_state"] for s in samples)
        assert 'completed_cycles: 3L' in samples[-1]["server_state"] and 'damage: 0' in samples[-1]["server_state"]
        game.wait_for(child, f"data get block {SPENT_CHEST} Items", f"count: {chest_before + spent_before + 3}", 12)
        assert count(v2.data("spent")) == 0
        v2.RESULTS["spent_chest"] = game.rcon(f"data get block {SPENT_CHEST} Items")
    assert max(s["load_w"] for s in samples) > 10
    v2.RESULTS["samples"] = samples
    game.capture(game.builder, window, "fuel-supply-interrupted")
    if BASELINE:
        return

    add_fuel(2)
    game.wait_for(child, f"data get block {v2.REACTOR} nuclear", '"RUNNING"', 12)
    v2.RESULTS["recovered"] = snapshot()
    game.capture(game.builder, window, "fuel-resumed-without-start")
    v2.click(window, 674, 426)
    game.wait_for(child, f"data get block {v2.REACTOR} last_shutdown", 'reason: "EMERGENCY_BUTTON"', 8)
    charge = v2.data("nuclear.active_charge")
    v2.page(window, "alarms")
    game.capture(game.builder, window, "fuel-az5-reset-conditions")
    v2.control.wait_cooled(child)
    assert charge == v2.data("nuclear.active_charge") and "emergency: 1b" in v2.data("operator")
    v2.click(window, 394, 372)
    assert "emergency: 0b" in v2.data("operator") and charge == v2.data("nuclear.active_charge")
    v2.RESULTS["reset"] = snapshot()
    assert 'state: "RUNNING"' not in v2.RESULTS["reset"]["server_state"]
    v2.page(window, "main")
    v2.click(window, 191, 370)
    game.wait_for(child, f"data get block {v2.REACTOR} nuclear", '"RUNNING"', 8)
    v2.click(window, 303, 370)
    assert 'reason: "OPERATOR_STOP"' in v2.data("last_shutdown")
    game.keys(window, ["{ESC}"])
    capacity = v2.data("nuclear.charge_capacity")
    fuel = v2.data("fuel")
    v2.chunk_round_trip(child, observer)
    assert v2.data("nuclear.charge_capacity") == capacity and v2.data("fuel") == fuel
    v2.RESULTS.update(evicted_capacity=capacity, evicted_fuel=fuel)


if __name__ == "__main__":
    if not BASELINE and not RESTART:
        game.configure_fuel_duration(600)
    # Keep startup, teardown, and the packaged runtime shared with the V2 native replay.
    def report(child, window, observer):
        verify(child, window, observer)
        game.rcon("save-all flush")
        (game.run / "fuel-results.json").write_text(json.dumps(v2.RESULTS, indent=2) + "\n")

    v2.EQUIPMENT = True
    v2.verify = report
    if game.resume:
        v2.replay()
    else:
        v2.plant.run_reactor(report)
