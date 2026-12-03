"""Build a reactor plant through native multiplayer use and measure fluid transfer."""
import json
import re
import subprocess
import time

from native_session import (
    builder, capture, check_block, children, hit, install, keys, launch, minecraft_windows,
    observer, packed, position, rcon, resume, run, server, start_client, stock, stop_server,
    use, wait_for,
)


def gauge(pos):
    reply = rcon(f"data get block {packed(pos)} reactor_vessel.vesselW")
    return float(re.search(r"([-+0-9.]+(?:[eE][-+]?[0-9]+)?)d\s*$", reply).group(1))


reactor = (1203, 96, 1198)
water = (1204, 96, 1197)
steam = (1204, 98, 1198)
pump = (1205, 96, 1196)
source = (1206, 96, 1196)
turbine = (1201, 96, 1198)
heater = (1202, 96, 1198)
console = (1199, 96, 1198)
annunciator = (1199, 96, 1200)


def take_spent(window):
    rcon(f"clear {builder} eln:nuclear_spent_assembly")
    stock(builder, 4, "minecraft:air")
    use(builder, window, (1200.5,96,1199.5), (1203.0,97.5,1199.5), ["4", "USE"])
    capture(builder, window, "dedicated-waste-hatch", ["CLICK:376,226,shiftleft"])
    assert rcon(f"data get block {packed(reactor)} spent").strip().endswith(": {}")
    assert "eln:nuclear_spent_assembly" in rcon(f"data get entity {builder} Inventory")
    keys(window, ["{ESC}"])


def run_reactor(control_room=None):
    install(server)
    child = launch(server, ["net.neoforged.fml.startup.Server", "--nogui"], "2G", 3)
    try:
        wait_for(child, "list", "players online", 120)
        rcon("forceload add 1191 1190 1216 1209")
        if not resume:
            rcon("fill 1191 96 1190 1216 104 1209 minecraft:air")
            rcon("fill 1191 95 1190 1216 95 1209 minecraft:stone")
        windows_before = minecraft_windows()
        start_client(builder)
        time.sleep(4)
        a, = minecraft_windows() - windows_before
        if not resume:
            start_client(observer)
            time.sleep(4)
            b, = minecraft_windows() - windows_before - {a}
        rcon(f"gamemode survival {builder}")
        if resume and "eln:nuclear_spent_assembly" in rcon(f"data get block {packed(reactor)} spent"):
            assert 'RUNNING' not in rcon(f"data get block {packed(reactor)} nuclear")
            for panel in (console, annunciator):
                assert "[I;" in rcon(f"data get block {packed(panel)} target.identity")
            take_spent(a)
            rcon("save-all flush")
            return
        if not resume:
            stock(builder, 9, "eln:nuclear_reactor")
            use(builder, a, (1200.5, 96, 1198.5), hit((1203, 95, 1198), dy=1), ["9", "USE"])
            check_block(reactor, "eln:nuclear_reactor[facing=west]")
            assert gauge(reactor) == 0.0
            position(builder, (1199.2, 96, 1196.3), hit((1203, 97, 1198), dx=-1))
            capture(builder, a, "new-reactor-front")

            for slot, item, panel in [(5, "eln:nuclear_control_panel", console), (3, "eln:nuclear_annunciator", annunciator)]:
                stock(builder, slot, item)
                use(builder, a, (1200.5, 96, 1198.5), hit(reactor, dx=-1), [str(slot), "SHIFT_USE"])
                use(builder, a, (1196.5, 96, panel[2] + .5), hit((panel[0], 95, panel[2]), dy=1), ["USE"])
                check_block(panel, item)
                assert "[I;" in rcon(f"data get block {packed(panel)} target.identity")
            stock(builder, 4, "minecraft:air")
            use(builder, a, (1196.5, 96, 1200.5), hit(annunciator, dx=-1), ["4", "SHIFT_USE"])
            assert "Found no elements" in rcon(f"data get block {packed(annunciator)} target")
            stock(builder, 3, "eln:nuclear_annunciator")
            use(builder, a, (1200.5, 96, 1198.5), hit(reactor, dx=-1), ["3", "SHIFT_USE"])
            use(builder, a, (1196.5, 96, 1200.5), hit(annunciator, dx=-1), ["3", "SHIFT_USE"])
            assert "[I;" in rcon(f"data get block {packed(annunciator)} target.identity")
            capture(builder, a, "annunciator-relinked")

        if "Test passed" not in rcon(f"execute if block {packed(pump)} eln:50v_submersible_pump[waterlogged=true]"):
            rcon("setblock 1205 97 1195 minecraft:stone")
            rcon(f"setblock {packed(pump)} minecraft:water")
            stock(builder, 8, "eln:50v_submersible_pump")
            check_block(pump, "minecraft:water[level=0]")
            use(builder, a, (1205.5, 98, 1195.8), hit((1205,95,1196), dy=1), ["8", "USE"])
            capture(builder, a, "native-pump-placement")
            check_block(pump, "eln:50v_submersible_pump")
            check_block(pump, "eln:50v_submersible_pump[waterlogged=true]")
            rcon("setblock 1205 97 1195 minecraft:air")
        if "Test passed" not in rcon(f"execute if block {packed(source)} eln:six_node"):
            stock(builder, 8, "eln:electrical_source")
            use(builder, a, (1206.5, 96, 1194.5), hit((1206,95,1196), dy=1), ["8", "USE"])
        check_block(source, "eln:six_node")
        stock(builder, 8, "minecraft:air")
        use(builder, a, (1206.5, 96, 1194.5), (1206.5,96.1,1196.5), ["8", "USE"])
        capture(builder, a, "pump-source-settings", ["CLICK:332,268,left", "^a", "48", "CLICK:568,269,left"])
        keys(a, ["{ESC}"])
        rcon("eln describe 1206 96 1196 json")
        rcon("eln describe 1205 96 1196 json")

        stock(builder, 2, "eln:pipe_kit_alloy")
        rcon("setblock 1205 97 1194 minecraft:stone")
        use(builder, a, (1205.5, 98, 1194.8), (1205.5,96.95,1196.5), ["2", "USE"])
        capture(builder, a, "pump-native-pipe-start")
        use(builder, a, (1204.5, 96, 1194.3), hit(water, dz=-1), ["USE"])
        capture(builder, a, "water-pipe-connected")
        rcon("setblock 1205 97 1194 minecraft:air")
        check_block((1204,96,1196), "eln:voxel_node")
        for elapsed in range(8):
            mass = gauge(reactor)
            if mass > .32:
                break
            time.sleep(10)
        assert mass > .32, "empty reactor did not reach grade-one start water with the normal pump"
        stock(builder, 4, "minecraft:air")
        use(builder, a, (1200.5, 96, 1198.5), hit(reactor, dx=-1), ["4", "USE"])
        capture(builder, a, "reactor-pump-water-gui")
        keys(a, ["{ESC}"])

        turbine_state = f"execute if block {packed(turbine)} eln:50v_steam_turbine"
        if "Test passed" in rcon(turbine_state):
            report = rcon(f"eln describe {packed(turbine)} json")
            if '"front":{"text":"xn"}' not in report:
                rcon(f"gamemode creative {builder}")
                stock(builder, 8, "minecraft:air")
                use(builder, a, (1201.5,96,1196.4), (1201.5,96.45,1198.3), ["8", "ATTACK"])
                rcon(f"gamemode survival {builder}")
                check_block(turbine, "minecraft:air")
        if "Test passed" not in rcon(turbine_state):
            stock(builder, 7, "eln:50v_steam_turbine")
            use(builder, a, (1200.05,96,1198.5), hit((1201,95,1198), dy=1), ["7", "USE"])
        check_block(turbine, "eln:50v_steam_turbine")
        assert '"front":{"text":"xn"}' in rcon(f"eln describe {packed(turbine)} json")

        stock(builder, 7, "eln:50v_electric_heater")
        use(builder, a, (1202.5,96,1195.5), hit((1202,95,1198), dy=1), ["7", "USE"])
        check_block(heater, "eln:50v_electric_heater")
        assert '"front":{"text":"zn"}' in rcon(f"eln describe {packed(heater)} json")
        rcon("setblock 1204 99 1196 minecraft:stone")
        rcon("setblock 1201 98 1196 minecraft:stone")
        use(builder, a, (1204.5, 100, 1196.8), hit(steam,dy=1), ["2", "USE"])
        capture(builder, a, "steam-roof-flange")
        use(builder, a, (1201.5, 99, 1196.8), hit(turbine,dy=1), ["USE"])
        rcon("setblock 1204 99 1196 minecraft:air")
        rcon("setblock 1201 98 1196 minecraft:air")
        check_block((1204,99,1198), "eln:voxel_node")
        check_block((1201,97,1198), "eln:voxel_node")
        stock(builder, 7, "eln:pipe_safety_valve")
        rcon("setblock 1203 99 1197 minecraft:stone")
        use(builder, a, (1203.5, 100, 1197.75), (1203.5,99.5,1198.5), ["7", "USE"])
        assert "safety_valve" in rcon("elnlab inspect 1203 99 1198"), "native relief not installed"
        capture(builder, a, "steam-pipe-vent")
        stock(builder, 4, "minecraft:air")
        use(builder, a, (1203.5,100,1197.75), (1203.5,99.82,1198.5), ["4", "USE"])
        capture(builder, a, "steam-relief-settings", ["CLICK:427,243,left"])
        keys(a, ["{ESC}"])
        assert "set:1200000.0d" in rcon("elnlab inspect 1203 99 1198")
        rcon("setblock 1203 99 1197 minecraft:air")

        for _ in range(10):
            if gauge(reactor) > 1.2:
                break
            time.sleep(10)
        else:
            raise AssertionError("the native pump did not keep filling the reactor")
        stock(builder, 6, "eln:nuclear_fuel_assembly")
        stock(builder, 4, "minecraft:air")
        use(builder, a, (1200.5, 96, 1197.5), (1203.0,97.5,1197.5), ["4", "USE"])
        capture(builder, a, "dedicated-fuel-hatch", ["CLICK:468,412,shiftleft"])
        assert "eln:nuclear_fuel_assembly" in rcon(f"data get block {packed(reactor)} fuel")
        keys(a, ["{ESC}"])
        if not resume:
            rcon(f"gamemode survival {observer}")
            stock(observer, 4, "minecraft:air")
            use(observer, b, (1196.5,96,1198.3125), (1199.06,96.4375,1198.3125), ["4", "USE"])
            capture(observer, b, "unauthorized-console-start")
            assert 'RUNNING' not in rcon(f"data get block {packed(reactor)} nuclear")
            assert "eln:nuclear_fuel_assembly" in rcon(f"data get block {packed(reactor)} fuel")
            rcon(f"tp {observer} 1197 96 1202")
        position(builder, (1196.5, 96, 1198.3125), (1199.06,96.4375,1198.3125))
        capture(builder, a, "linked-console-before-start", ["4"])
        keys(a, ["USE"])
        state = f"data get block {packed(reactor)} nuclear"
        wait_for(child, state, '"RUNNING"', 8)
        rcon(state)
        use(builder, a, (1200.5, 96, 1197.5), (1203.0,97.5,1197.5), ["4", "USE"])
        capture(builder, a, "plant-running")
        samples = []
        for _ in range(14):
            turbine_report = json.loads(rcon(f"eln describe {packed(turbine)} json"))
            samples.append(turbine_report)
            if "eln:nuclear_spent_assembly" in rcon(f"data get block {packed(reactor)} spent"):
                break
            time.sleep(4)
        (run / "turbine-readouts.json").write_text(json.dumps(samples, indent=2) + "\n")
        assert "eln:nuclear_spent_assembly" in rcon(f"data get block {packed(reactor)} spent")
        loads = [sample["reports"][0]["electrical"]["load"]["section"] for sample in samples]
        generated = max(abs(load["u"]["num"] * load["i"]["num"]) for load in loads)
        assert generated > 0.1, generated
        print(f"Native turbine produced {generated:.3f} W", flush=True)
        keys(a, ["{ESC}"])
        take_spent(a)
        if control_room is not None:
            control_room(child, a, b)
        rcon("save-all flush")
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
        stop_server(child, "Dedicated server")


if __name__ == "__main__":
    run_reactor()
