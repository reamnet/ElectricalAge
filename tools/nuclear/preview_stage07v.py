#!/usr/bin/env python3
"""Draw pixel and UV layout studies; these do not substitute for native rendering."""
from pathlib import Path
from PIL import Image, ImageDraw
root = Path(__file__).resolve().parents[2]
tex = root/'src/main/resources/assets/eln/textures'
out = root/'build/nuclear-stage07v'; out.mkdir(parents=True, exist_ok=True)
resampling = Image.Resampling.NEAREST
canvas = Image.new('RGB',(600,240),'#292f35'); d=ImageDraw.Draw(canvas)
for i,name in enumerate(('nuclear_dosimeter','nuclear_protective_vest','nuclear_waste_locker')):
    im=Image.open(tex/'item'/f'{name}.png')
    canvas.paste(im.resize((160,160),resampling),(20+i*195,35),im.resize((160,160),resampling))
    d.text((20+i*195,205),name,fill='white')
canvas.save(out/'items.png')
layer=Image.open(tex/'entity/equipment/humanoid/nuclear_protective_vest.png')
canvas=Image.new('RGB',(720,360),'#292f35'); d=ImageDraw.Draw(canvas)
# Orthographic UV studies of front and back with native 8x12 body and mirrored 4x12 arm faces.
for col,(label,body,arm) in enumerate((('front', (20,20,28,32),(44,20,48,32)),('back',(32,20,40,32),(52,20,56,32)))):
    for row,(model,aw) in enumerate((('regular',4),('slim',3))):
        scale=8; ox=25+col*350; oy=40+row*155
        d.text((ox,oy-20),f'{model} {label} (UV study)',fill='white')
        b=layer.crop(body).resize((64,96),resampling); a=layer.crop(arm).resize((aw*scale,96),resampling)
        canvas.paste(b,(ox+40,oy),b); canvas.paste(a,(ox+40-aw*scale,oy),a)
        a=a.transpose(Image.Transpose.FLIP_LEFT_RIGHT); canvas.paste(a,(ox+104,oy),a)
canvas.save(out/'vest-uv-study.png')
# Standard EA slot and inventory frame positions, shown at integral GUI scales.
canvas=Image.new('RGB',(176,136),'#c6c6c6'); d=ImageDraw.Draw(canvas)
d.rectangle((0,0,175,135),outline='#555555',width=2); d.text((8,6),'Waste Locker',fill='#303030')
def slot(x,y):
 d.rectangle((x,y,x+17,y+17),fill='#8b8b8b'); d.line((x,y+17,x+17,y+17),fill='white'); d.line((x+17,y,x+17,y+17),fill='white'); d.rectangle((x+1,y+1,x+16,y+16),outline='#373737')
slot(79,22)
for y in (51,69,87,109):
 for x in range(7,169,18): slot(x,y)
canvas.resize((704,544),resampling).save(out/'locker-gui.png')
