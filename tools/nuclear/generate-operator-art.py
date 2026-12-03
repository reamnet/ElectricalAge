#!/usr/bin/env python3
"""Generate inventory sprites and the small cabinet models used outside the GUI."""
import binascii
import json
from pathlib import Path
import struct
import zlib

ASSETS = Path(__file__).resolve().parents[2] / "src/main/resources/assets/eln"
DEVICES = ("advanced_board", "rod_panel", "alarm_panel", "power_meter", "emergency_station", "monitor")
COLORS = {
    "steel": (99, 118, 117), "edge": (46, 63, 66), "back": (35, 46, 51),
    "green": (122, 188, 145), "cream": (222, 204, 162), "red": (214, 69, 62),
    "amber": (226, 157, 74), "glass": (68, 112, 103),
}


def png(path, pixels):
    def chunk(kind, data):
        return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", binascii.crc32(kind + data))

    height, width = len(pixels), len(pixels[0])
    rows = b"".join(b"\0" + bytes(value for pixel in row for value in pixel) for row in pixels)
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(b"\x89PNG\r\n\x1a\n" +
                     chunk(b"IHDR", struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0)) +
                     chunk(b"IDAT", zlib.compress(rows, 9)) + chunk(b"IEND", b""))


def json_file(path, value):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(value, indent=2) + "\n", encoding="utf-8")


def layout(device):
    """Cabinet details in 16×16 front elevation, also used as raised parts in the held model."""
    if device == "advanced_board":
        return [(2, 4, 5, 7, "cream"), (10, 4, 13, 7, "cream"),
                (6, 4, 7, 8, "green"), (8, 4, 9, 8, "green"),
                (2, 9, 4, 10, "green"), (2, 11, 4, 12, "amber"),
                (6, 9, 7, 10, "cream"), (8, 9, 9, 10, "cream"),
                (11, 9, 14, 12, "red"), (5, 11, 10, 12, "edge")]
    if device == "rod_panel":
        return [(x, 4, x + 1, 11, "green") for x in (3, 6, 9, 12)]
    if device == "alarm_panel":
        return [(x, y, x + 2, y + 2, color) for y in (5, 9)
                for x, color in ((3, "red"), (7, "amber"), (11, "green"))]
    if device == "power_meter":
        return [(3, 4, 7, 9, "cream"), (9, 4, 13, 9, "cream"), (6, 11, 10, 12, "green")]
    if device == "emergency_station":
        return [(3, 5, 13, 10, "red"), (7, 11, 9, 12, "amber")]
    return [(3, 4, 13, 10, "glass"), (4, 11, 6, 12, "green"),
            (7, 11, 9, 12, "amber"), (10, 11, 12, 12, "red")]


def sprite(identifier, details):
    pixels = [[(0, 0, 0, 0) for _ in range(16)] for _ in range(16)]

    def rect(x0, y0, x1, y1, color):
        base = COLORS[color]
        for y in range(y0, y1):
            for x in range(x0, x1):
                shade = 10 if y == y0 else (-15 if y == y1 - 1 else (x * 7 + y * 3) % 7 - 3)
                pixels[y][x] = (*[max(0, min(255, c + shade)) for c in base], 255)

    rect(1, 2, 15, 14, "back")
    rect(1, 2, 15, 3, "steel")
    rect(2, 3, 14, 13, "edge")
    for detail in details:
        rect(*detail)
    rect(1, 13, 15, 15, "steel")
    png(ASSETS / f"textures/item/{identifier}.png", pixels)


def models(identifier, details):
    directions = ("down", "up", "north", "south", "east", "west")

    def element(start, end, color):
        return {"from": start, "to": end, "faces": {face: {"texture": f"#{color}"} for face in directions}}

    front = [element([x0, 16 - y1, 3], [x1, 16 - y0, 4.5], color) for x0, y0, x1, y1, color in details]
    elements = [element([1, 1, 4.5], [15, 13, 12], "edge"),
                element([1.5, 12, 4.3], [14.5, 14, 12.5], "steel"),
                element([.5, 1, 4], [15.5, 3, 13], "back"), *front]
    textures = {name: f"eln:block/nuclear_controls/{name}" for name in COLORS}
    json_file(ASSETS / f"models/item/{identifier}_3d.json", {
        "parent": "minecraft:block/block", "textures": {"particle": textures["steel"], **textures}, "elements": elements,
    })
    json_file(ASSETS / f"models/item/{identifier}.json", {
        "parent": "minecraft:item/generated", "textures": {"layer0": f"eln:item/{identifier}"},
    })
    json_file(ASSETS / f"items/{identifier}.json", {"model": {
        "type": "minecraft:select", "property": "minecraft:display_context",
        "cases": [{"when": "gui", "model": {"type": "minecraft:model", "model": f"eln:item/{identifier}"}}],
        "fallback": {"type": "minecraft:model", "model": f"eln:item/{identifier}_3d"},
    }})


def main():
    for material, color in COLORS.items():
        png(ASSETS / f"textures/block/nuclear_controls/{material}.png",
            [[(*[max(0, min(255, c + (x * 13 + y * 7) % 9 - 4)) for c in color], 255)
              for x in range(16)] for y in range(16)])
    for device in DEVICES:
        identifier = f"nuclear_{device}"
        details = layout(device)
        sprite(identifier, details)
        models(identifier, details)


if __name__ == "__main__":
    main()
