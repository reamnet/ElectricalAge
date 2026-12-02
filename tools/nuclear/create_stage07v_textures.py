#!/usr/bin/env python3
"""Reproduce the Stage 07 equipment pixel textures (Pillow)."""
from pathlib import Path
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[2] / 'src/main/resources/assets/eln/textures'
def save(im, path):
    p = ROOT / path
    p.parent.mkdir(parents=True, exist_ok=True)
    im.save(p, optimize=False)
def icon(name, paint):
    im = Image.new('RGBA', (16, 16))
    paint(ImageDraw.Draw(im))
    save(im, 'item/' + name + '.png')
def meter(d):
    d.polygon([(5,1),(10,1),(12,3),(12,12),(10,14),(5,14),(3,12),(3,3)], fill='#26333a')
    d.rectangle((4,3,11,12), fill='#617b83')
    d.rectangle((5,4,10,7), fill='#182d30')
    d.line((6,6,7,5,8,6,9,5), fill='#a9d19b')
    d.rectangle((5,9,10,10), fill='#34474d')
    d.point((6,9), fill='#e5c475'); d.point((9,9), fill='#d3dcd5')
    d.line((5,13,10,13), fill='#9caa9f')
def vest(d):
    d.polygon([(4,2),(6,2),(7,4),(9,4),(10,2),(12,2),(14,5),(12,7),(12,14),(4,14),(4,7),(2,5)], fill='#26353b')
    d.polygon([(4,3),(6,3),(7,5),(9,5),(10,3),(12,3),(13,5),(11,6),(11,13),(5,13),(5,6),(3,5)], fill='#647982')
    d.rectangle((6,6,10,12), fill='#405a60')
    d.line((6,8,10,8), fill='#a8b8ae'); d.line((7,10,9,10), fill='#d7b65c')
def locker(d):
    d.polygon([(2,4),(8,1),(14,4),(14,13),(8,15),(2,13)], fill='#25343c')
    d.polygon([(3,4),(8,2),(13,4),(8,6)], fill='#99a8a3')
    d.polygon([(3,5),(8,7),(8,14),(3,12)], fill='#58727a')
    d.polygon([(9,7),(13,5),(13,12),(9,14)], fill='#405b65')
    d.line((4,6,7,7,7,12,4,11,4,6), fill='#a7b4a9')
    d.rectangle((5,8,6,10), fill='#e0bc64')
    d.line((2,13,8,15,14,13), fill='#869592')
icon('nuclear_dosimeter', meter)
icon('nuclear_protective_vest', vest)
icon('nuclear_waste_locker', locker)
swatch = Image.new('RGBA', (16, 16), '#58727a')
d = ImageDraw.Draw(swatch)
for y in range(16):
    for x in range(16):
        if (x*13+y*7)%17 == 0: d.point((x,y), fill='#687f81')
save(swatch, 'block/nuclear_waste_locker.png')
# Vanilla armor outer layer: body and both mirrored arm UV islands; head/legs remain transparent.
im = Image.new('RGBA', (64,32)); d = ImageDraw.Draw(im)
# body top/bottom, side/front/back, including edges
for rect, col in [((20,16,35,19),'#667d82'), ((16,20,39,31),'#526d73'),
                  ((44,16,51,19),'#718488'), ((40,20,55,31),'#526d73')]: d.rectangle(rect, fill=col)
# Front and back chest panels and non-color-coded straps.
d.rectangle((20,20,27,31), fill='#40585d'); d.rectangle((32,20,39,31), fill='#40585d')
for x in (21,26,33,38): d.line((x,20,x,30), fill='#91a19b')
d.line((22,25,25,25), fill='#dbba63'); d.line((34,25,37,25), fill='#dbba63')
# Shoulder/arm bands wrap the four sides of the reused arm island.
d.rectangle((40,23,55,24), fill='#9baba1')
d.rectangle((40,28,55,29), fill='#334b50')
save(im, 'entity/equipment/humanoid/nuclear_protective_vest.png')
