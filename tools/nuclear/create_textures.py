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
