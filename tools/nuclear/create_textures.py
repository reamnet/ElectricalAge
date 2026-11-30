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

def icon(name, draw):
    image = Image.new('RGBA', (16,16))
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
    d.polygon([(1,5),(7,2),(14,5),(14,12),(8,15),(1,12)], fill='#202c35')
    d.polygon([(2,5),(7,3),(13,5),(8,7)], fill='#a1b0ae')
    d.polygon([(2,6),(7,8),(7,14),(2,12)], fill='#41627a')
    d.polygon([(8,8),(13,6),(13,12),(8,14)], fill='#305069')
    d.line([(3,7),(3,12)],fill='#8c9da0'); d.line([(6,8),(6,13)],fill='#8c9da0')
    d.line([(9,8),(9,13)],fill='#85999c'); d.line([(12,7),(12,12)],fill='#85999c')
    d.rectangle((3,9,5,11),fill='#26363d'); d.point((4,10),fill='#e5ba53')
    d.line([(9,4),(11,5)],fill='#d6ded3')
def console(d):
    d.polygon([(3,4),(9,2),(13,4),(13,13),(7,15),(3,13)],fill='#26343d')
    d.polygon([(4,5),(9,3),(12,5),(7,7)],fill='#9faeab')
    d.polygon([(4,6),(7,8),(7,14),(4,12)],fill='#466c85')
    d.polygon([(8,8),(12,6),(12,12),(8,14)],fill='#31536a')
    d.rectangle((4,7,6,11),fill='#26343b'); d.point((5,8),fill='#e5bd55'); d.point((5,10),fill='#79c46f'); d.point((6,10),fill='#dc6350')
def annunciator(d):
    d.rectangle((3,2,12,14),fill='#26343d'); d.rectangle((4,3,11,13),fill='#486b80')
    d.rectangle((4,5,11,10),fill='#202e35');
    for x,c in [(5,'#80c77c'),(7,'#d6b655'),(9,'#d65e4f'),(11,'#ccd1c3')]: d.point((x,7),fill=c)
    d.line((4,12,11,12),fill='#a1aeaa')
def spent(d):
    d.polygon([(4,2),(11,2),(12,4),(12,12),(10,14),(4,14),(3,12),(3,4)],fill='#28343a')
    for x in (5,7,9,11): d.line((x,4,x,12),fill='#6d7970')
    d.rectangle((4,2,11,3),fill='#a5aaa0'); d.rectangle((4,12,11,13),fill='#a5aaa0')
    d.line((4,8,11,8),fill='#d9a849',width=2); d.line((5,7,7,9),fill='#2c3030'); d.line((9,7,11,9),fill='#2c3030')
for name, painter in [('nuclear_reactor',reactor),('nuclear_control_panel',console),('nuclear_annunciator',annunciator),('nuclear_spent_assembly',spent)]:
    icon(name,painter)
