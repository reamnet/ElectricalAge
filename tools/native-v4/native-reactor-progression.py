"""Craft and process a Grade 3 assembly in the packaged Survival client."""
import importlib
import json
import re

v2 = importlib.import_module("native-reactor-utility-v2")
game = v2.game


def inventory():
    return game.rcon(f"data get entity {game.builder} Inventory")


def has_grade(item, grade):
    return re.search(rf'\{{[^{{}}]*"eln:nuclear_grade": {grade}\}}[^{{}}]*id: "eln:{item}"|'
                     rf'id: "eln:{item}"[^{{}}]*\{{[^{{}}]*"eln:nuclear_grade": {grade}\}}', inventory()) is not None


def craft(window, pattern, materials, output, hotbar=None, input_hotbar=None):
    for slot, item in enumerate(materials):
        if item is not None:
            game.rcon(f"item replace entity {game.builder} inventory.{slot} with {item}")
    actions = []
    for key in sorted(set(pattern) - {"."}):
        source = f"{288 + 36 * input_hotbar},376" if key == "0" and input_hotbar is not None else f"{288 + 36 * int(key)},260"
        actions.append(f"CLICK:{source},left")
        for index, value in enumerate(pattern):
            if value == key:
                actions.append(f"CLICK:{332 + index % 3 * 36},{126 + index // 3 * 36},right")
        actions.append(f"CLICK:{source},left")
    game.keys(window, actions)
    game.capture(game.builder, window, f"craft-{output}")
    actions = ["CLICK:520,162,shiftleft"] if hotbar is None else ["CLICK:520,162,left", f"CLICK:{288 + hotbar * 36},376,left"]
    game.keys(window, actions)
    assert f'"eln:{output}"' in inventory()


def sprint(child, ticks):
    game.rcon(f"tick sprint {ticks}")
    game.wait_for(child, "tick query", "running normally", 90)


def place(window, pos, feet, hotbar, block):
    game.use(game.builder, window, feet, game.hit((pos[0], pos[1] - 1, pos[2]), dy=1), [str(hotbar), "USE"])
    game.check_block(pos, block)


def open_processor(window, pos):
    game.use(game.builder, window, (pos[0] + .5, pos[1], pos[2] - 1.6), game.hit(pos, dz=-1), ["4", "USE"])


def processing(child, window):
    player = game.builder
    centrifuge, former, generator = (1008, 93, 991), (1010, 93, 991), (1009, 93, 991)
    game.rcon("fill 1006 92 986 1012 92 994 minecraft:stone")
    game.rcon("fill 1006 93 986 1012 95 994 minecraft:air")
    place(window, centrifuge, (1008.5, 93, 989.4), 6, "eln:nuclear_centrifuge")
    place(window, former, (1010.5, 93, 989.4), 7, "eln:nuclear_rod_former")
    game.stock(player, 8, "eln:200v_fuel_generator")
    place(window, generator, (1011.2, 93, 989.9), 8, "eln:200v_fuel_generator")
    game.stock(player, 8, "eln:gasoline_bucket")
    game.use(player, window, (1009.5, 93, 988.8), game.hit(generator, dz=-1), ["8", "USE"])
    game.use(player, window, (1009.5, 93, 988.8), game.hit(generator, dz=-1), ["4", "USE"])
    open_processor(window, centrifuge)
    game.keys(window, ["CLICK:360,401,shiftleft"])
    sprint(child, 5200)
    game.capture(player, window, "centrifuge-grade-two")
    game.keys(window, ["CLICK:504,193,left", "CLICK:360,193,left"])
    sprint(child, 5200)
    game.capture(player, window, "centrifuge-grade-three")
    game.keys(window, ["CLICK:504,193,left", "CLICK:324,401,left", "{ESC}"])
    assert has_grade("nuclear_concentrate", 3)


def form_and_craft(child, window):
    player = game.builder
    # Aim at the Rod Former's lower frame. Its press opening has no pickable surface.
    game.use(player, window, (1010.5, 93, 989.4), (1010.5, 93.17, 991.1), ["4", "USE"])
    game.keys(window, ["CLICK:324,401,shiftleft", "CLICK:576,401,shiftleft"])
    sprint(child, 5200)
    game.capture(player, window, "rod-former-grade-three")
    game.keys(window, ["CLICK:548,193,left", "CLICK:288,401,left", "{ESC}"])
    assert has_grade("nuclear_fuel_rod", 3)
    game.use(player, window, (997.5, 91, 984.5), (997.5, 91.75, 986.5), ["4", "USE"])
    craft(window, "010......", (None, "eln:alloy_plate"), "nuclear_fuel_assembly", input_hotbar=0)
    assert has_grade("nuclear_fuel_assembly", 3)
    game.keys(window, ["{ESC}"])


def verify(child, window, observer):
    player = game.builder
    game.rcon(f"gamemode survival {player}")
    game.rcon("forceload add 980 980 1010 1005")
    game.stock(player, 4, "minecraft:air")
    if game.resume:
        assert has_grade("nuclear_concentrate", 3)
        assert '"eln:nuclear_rod_blank"' in inventory()
        return finish(child, window)
    # The earlier native progression site supplies the working 48 V raw-ore macerator.
    game.stock(player, 5, "eln:nuclear_raw_ore 2")
    game.use(player, window, (985.5, 91, 1002.5), (983.5, 91.8, 1002.5), ["4", "USE"])
    game.keys(window, ["CLICK:433,364,shiftleft"])
    sprint(child, 2800)
    game.capture(player, window, "macerated-grade-one")
    game.keys(window, ["CLICK:432,146,left", "CLICK:360,364,left", "{ESC}"])
    assert "eln:nuclear_concentrate" in inventory()

    # Craft the processors and rod blanks from ordinary crafting ingredients.
    for slot in (1, 2, 6, 7, 9):
        game.stock(player, slot, "minecraft:air")
    game.use(player, window, (997.5, 91, 984.5), (997.5, 91.75, 986.5), ["4", "USE"])
    v2.click(window, 440, 162)
    craft(window, "000121030", ("eln:alloy_plate 16", "minecraft:redstone 2", "eln:advanced_machine_block",
                                "eln:advanced_electrical_motor"), "nuclear_centrifuge", 5)
    craft(window, "010020030", ("eln:alloy_plate 16", "minecraft:redstone", "eln:advanced_machine_block",
                                "eln:advanced_electrical_motor"), "nuclear_rod_former", 6)
    craft(window, "01.......", ("eln:alloy_plate 16", "minecraft:iron_nugget"), "nuclear_rod_blank", 8)
    game.keys(window, ["{ESC}"])
    processing(child, window)
    finish(child, window)


def finish(child, window):
    form_and_craft(child, window)
    v2.RESULTS["crafted_grade_three_inventory"] = inventory()
    game.rcon("save-all flush")
    (game.run / "progression-results.json").write_text(json.dumps(v2.RESULTS, indent=2) + "\n")


if __name__ == "__main__":
    v2.verify = verify
    v2.replay(second_client=False)
