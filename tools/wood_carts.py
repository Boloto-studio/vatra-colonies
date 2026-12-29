#!/usr/bin/env python3
"""Icons, recipes, models and names of the carts in WoodCarts.java. Needs the pack's mods folder; run it again after adding a wood there.
python3 tools/wood_carts.py MODS_FOLDER"""
import glob, io, json, re, sys, zipfile
from pathlib import Path
from PIL import Image

mods, out = Path(sys.argv[1]), Path(__file__).parent.parent / 'src/main/resources'
java = (Path(__file__).parent.parent / 'src/main/java/studio/boloto/vatracolonies/carts/WoodCarts.java').read_text()
woods = re.findall(r'"(\w+)"', re.search(r'WOODS = List.of\((.*?)\)', java)[1])
carts, plenty = (zipfile.ZipFile(glob.glob(str(mods / p))[0]) for p in ('astikorcartsredux-*.jar', 'BiomesOPlenty-*.jar'))
picture = lambda z, path: Image.open(io.BytesIO(z.read(path))).convert('RGBA')
light = lambda c: .3 * c[0] + .59 * c[1] + .11 * c[2]
OAK = [(103, 80, 44), (126, 98, 55), (150, 116, 65), (159, 132, 77), (175, 143, 85), (184, 148, 95), (194, 157, 98)]


def recolour(colour, planks):
    """The colour as far between dark and light in the new planks as it was in oak."""
    l, steps = light(colour), [light(c) for c in OAK]
    if l <= steps[0]:
        return tuple(round(v * l / steps[0]) for v in planks[0])
    for i in range(6):
        if l <= steps[i + 1]:
            t = (l - steps[i]) / (steps[i + 1] - steps[i])
            return tuple(round(a + (b - a) * t) for a, b in zip(planks[i], planks[i + 1]))
    return planks[6]


def write(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2) + '\n')


names = {}
for wood in woods:
    colours = sorted({p[:3] for p in picture(plenty, f'assets/biomesoplenty/textures/block/{wood}_planks.png').getdata()}, key=light)
    planks = [colours[round(i * (len(colours) - 1) / 6)] for i in range(7)]
    for kind in ('supply_cart', 'hand_cart', 'animal_cart'):
        oak, spruce = (picture(carts, f'assets/astikorcartsredux/textures/item/{w}_{kind}.png') for w in ('oak', 'spruce'))
        icon = oak.copy()
        for x in range(oak.width):
            for y in range(oak.height):
                p = oak.getpixel((x, y))
                if p != spruce.getpixel((x, y)):
                    icon.putpixel((x, y), recolour(p[:3], planks) + (p[3],))
        name = f'{wood}_{kind}'
        (out / 'assets/vatracolonies/textures/item').mkdir(parents=True, exist_ok=True)
        icon.save(out / f'assets/vatracolonies/textures/item/{name}.png')
        write(out / f'assets/vatracolonies/models/item/{name}.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'vatracolonies:item/{name}'}})
        recipe = json.loads(carts.read(f'data/astikorcartsredux/recipes/oak_{kind}.json'))
        text = json.dumps(recipe).replace('minecraft:oak_planks', f'biomesoplenty:{wood}_planks').replace(f'astikorcartsredux:oak_{kind}', f'vatracolonies:{name}')
        write(out / f'data/vatracolonies/recipes/carts/{name}.json', {'conditions': [{'type': 'forge:mod_loaded', 'modid': m} for m in ('astikorcartsredux', 'biomesoplenty')], **json.loads(text)})
        names[f'item.vatracolonies.{name}'] = name.replace('_', ' ').title()

lang = out / 'assets/vatracolonies/lang/en_us.json'
s = lang.read_text()
s = re.sub(r'\n *"item\.vatracolonies\.\w+_cart": "[^"]*",', '', s)
lang.write_text(s.replace('{', '{\n' + '\n'.join(f'  {json.dumps(k)}: {json.dumps(v)},' for k, v in names.items()), 1))
json.loads(lang.read_text())
print(len(names), 'carts')
