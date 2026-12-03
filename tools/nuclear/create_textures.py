#!/usr/bin/env python3
"""Draw the nuclear material pixel art; rerun to reproduce the checked-in PNGs."""
from pathlib import Path
from PIL import Image, ImageDraw
import random

ROOT = Path(__file__).resolve().parents[2] / 'src/main/resources/assets/eln/textures'

def save(image, folder, name):
    dest = ROOT / folder / (name + '.png')
    dest.parent.mkdir(parents=True, exist_ok=True)
    image.save(dest, optimize=False)

def ore(name, base, seed):
    rng = random.Random(seed)
    image = Image.new('RGBA', (16, 16))
    pixels = image.load()
    for y in range(16):
        for x in range(16):
            v = rng.randrange(-12, 13)
            pixels[x, y] = tuple(max(0, min(255, c + v)) for c in base) + (255,)
    d = ImageDraw.Draw(image)
    for x, y in [(1, 2), (9, 1), (5, 6), (12, 9), (2, 12), (8, 13)]:
        d.polygon([(x,y+1),(x+2,y),(x+3,y+1),(x+2,y+3),(x,y+3)], fill='#303b2b')
        d.polygon([(x+1,y+1),(x+2,y+1),(x+2,y+2),(x+1,y+2)], fill='#8cad55')
        d.point((x+1,y+1), fill='#bad58a')
    save(image, 'block', name)

ore('nuclear_ore', (124,124,124), 482)
ore('deepslate_nuclear_ore', (65,65,69), 914)

def icon(name, draw, size=16):
    image = Image.new('RGBA', (size, size))
    draw(ImageDraw.Draw(image))
    save(image, 'item', name)

def chunk(d):
    d.polygon([(3,10),(4,6),(7,4),(10,5),(13,8),(12,12),(8,13),(4,12)], fill='#303c2a')
    d.polygon([(4,9),(6,6),(9,6),(11,8),(10,11),(6,12)], fill='#718f4d')
    d.line([(5,8),(7,6),(9,7)], fill='#b8cd8a', width=1)

def concentrate(d):
    d.polygon([(3,11),(5,8),(7,9),(8,5),(10,7),(12,8),(13,12),(3,12)], fill='#35462c')
    d.polygon([(4,10),(6,9),(8,10),(9,7),(11,9),(12,11),(5,11)], fill='#8aaa52')
    d.point((9,8),fill='#d4e5a6')

def rod(d, fuel):
    d.line([(4,12),(12,4)], fill='#292d32', width=4)
    d.line([(4,11),(11,4)], fill='#aeb8b7', width=2)
    d.line([(6,10),(10,6)], fill='#73954c' if fuel else '#d3dad8', width=1)
    d.line([(3,12),(5,13)], fill='#5b6467', width=1)
    d.line([(11,3),(13,4)], fill='#5b6467', width=1)

def assembly(d):
    for offset in (0,3,6):
        d.line([(3+offset,12),(9+offset,3)], fill='#292f30', width=3)
        d.line([(3+offset,11),(9+offset,3)], fill='#9aab9a', width=1)
    d.line([(3,11),(10,14)], fill='#4d5656', width=2)
    d.line([(8,4),(14,7)], fill='#4d5656', width=2)
    d.line([(4,11),(10,13)], fill='#a9b8ad', width=1)

icon('nuclear_raw_ore', chunk)
icon('nuclear_concentrate', concentrate)
icon('nuclear_rod_blank', lambda d: rod(d,False))
icon('nuclear_fuel_rod', lambda d: rod(d,True))
icon('nuclear_fuel_assembly', assembly)

def centrifuge(d):
    # Isometric blue cabinet and metal chamber, with a lid and small control lamps.
    d.polygon([(2,9),(8,6),(14,9),(14,13),(8,15),(2,13)], fill='#273541')
    d.polygon([(3,9),(8,7),(13,9),(8,11)], fill='#7891a1')
    d.polygon([(3,10),(8,12),(8,14),(3,12)], fill='#315879')
    d.polygon([(8,12),(13,10),(13,12),(8,14)], fill='#244760')
    d.polygon([(5,4),(8,3),(11,4),(11,8),(8,9),(5,8)], fill='#777f80')
    d.polygon([(5,4),(8,3),(11,4),(8,5)], fill='#b9c0b7')
    d.line([(5,8),(8,9),(11,8)], fill='#303b3c', width=1)
    d.point((10,12), fill='#e0b64e')
    d.point((12,11), fill='#91b568')

icon('nuclear_centrifuge', centrifuge)

def rod_former(d):
    # Open-front press, two uprights, suspended ram and the green fictional blank.
    d.polygon([(1,11),(8,8),(15,11),(15,13),(8,15),(1,13)], fill='#202d36')
    d.polygon([(2,11),(8,9),(14,11),(8,13)], fill='#788a8d')
    d.polygon([(2,12),(8,14),(8,15),(2,13)], fill='#315879')
    d.polygon([(8,14),(14,12),(14,13),(8,15)], fill='#244760')
    d.polygon([(3,5),(5,4),(5,11),(3,12)], fill='#34434a')
    d.polygon([(11,4),(13,5),(13,12),(11,11)], fill='#35464e')
    d.polygon([(3,4),(8,2),(13,4),(8,6)], fill='#3b515a')
    d.polygon([(4,4),(8,3),(12,4),(8,5)], fill='#a4b4b0')
    d.line([(8,5),(8,8)], fill='#c2c9bb', width=2)
    d.line([(7,8),(9,8)], fill='#d2a749', width=2)
    d.line([(8,9),(8,11)], fill='#92ac63', width=1)
    d.point((3,10), fill='#76cc79')
    d.point((4,10), fill='#edb746')

icon('nuclear_rod_former', rod_former)

# Stage 05: inventory silhouettes, matching the blue industrial equipment palette.
def reactor(d):
    d.polygon([(2,9),(16,3),(30,9),(30,23),(16,30),(2,24)],fill='#25323a')
    d.polygon([(3,9),(16,4),(29,9),(16,15)],fill='#9ba9a8')
    d.polygon([(3,10),(15,15),(15,28),(3,23)],fill='#4c697a')
    d.polygon([(17,15),(29,10),(29,23),(17,28)],fill='#3b5667')
    for x in (4, 9, 14):
        y = 11 + (x-4)//2
        d.line((x,y,x,y+12),fill='#858f94',width=1)
    for x in (17, 23, 28):
        y = 15 - (x-17)//2
        d.line((x,y,x,y+11),fill='#687c86',width=1)
    d.ellipse((13,6,20,10),fill='#384148',outline='#d1a16e')
    d.ellipse((15,7,18,8),fill='#392d26')
    d.polygon([(4,14),(7,15),(7,20),(4,19)],fill='#5b98b8')
    d.polygon([(10,17),(13,18),(13,23),(10,22)],fill='#bf7843')
    d.line((5,17,6,17),fill='#c6d2cd')
    d.line((11,20,12,20),fill='#e2c9a6')
    d.polygon([(20,18),(25,16),(25,21),(20,23)],fill='#26343b')
    d.line((21,20,24,19),fill='#7d9092')

def controller_body(d):
    d.polygon([(5,6),(18,3),(26,7),(26,25),(17,29),(5,26)],fill='#242f36')
    d.polygon([(6,6),(18,4),(25,7),(14,10)],fill='#aab4b2')
    d.polygon([(6,8),(14,11),(14,27),(6,25)],fill='#3a5667')
    d.polygon([(15,11),(25,8),(25,24),(15,27)],fill='#4e758b')
    d.line((16,25,24,22),fill='#99a8aa',width=2)
    d.line((7,9,7,23),fill='#607985',width=1)
    d.polygon([(16,12),(24,10),(24,20),(16,23)],fill='#25333a')

def console(d):
    controller_body(d)
    d.line((17,13,23,11),fill='#aababc',width=1)
    d.rectangle((19,14,21,15),fill='#dfb459')
    d.rectangle((17,18,19,20),fill='#80bd7e')
    d.rectangle((21,16,23,18),fill='#cf644c')

def annunciator(d):
    controller_body(d)
    for x,y,color in [(16,16,'#7fc89f'),(18,15,'#dba650'),(20,14,'#d5604d'),(22,13,'#d5dcd1')]:
        d.rectangle((x,y,x+1,y+2),fill=color)
    d.line((17,20,23,18),fill='#677f87',width=1)

def spent(d):
    d.polygon([(4,2),(11,2),(12,4),(12,12),(10,14),(4,14),(3,12),(3,4)],fill='#28343a')
    for x in (5,7,9,11): d.line((x,4,x,12),fill='#6d7970')
    d.rectangle((4,2,11,3),fill='#a5aaa0'); d.rectangle((4,12,11,13),fill='#a5aaa0')
    d.line((4,8,11,8),fill='#d9a849',width=2); d.line((5,7,7,9),fill='#2c3030'); d.line((9,7,11,9),fill='#2c3030')
for name, painter in [('nuclear_reactor',reactor),('nuclear_control_panel',console),('nuclear_annunciator',annunciator)]:
    icon(name,painter,32)
icon('nuclear_spent_assembly',spent)
