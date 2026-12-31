"""Makes textures/gui/storage/craft_small.png: the workbench with a 2x2 drawing, for citizens who can't learn 3x3 yet."""
from PIL import Image
T='src/main/resources/assets/vatracolonies/textures/gui/storage/'; O=60
im=Image.open(T+'craft.png').convert('RGBA'); cell=im.crop((O+31,O+18,O+46,O+33)); ink=im.getpixel((O+29,O+25))
def clean(x0,y0,x1,y1):
    for y in range(y0,y1):
        for x in range(x0,x1): im.putpixel((O+x,O+y),cell.getpixel(((x-x0)%15,(y-y0)%15)))
clean(66,16,84,72); clean(29,53,84,72)
for y in range(16,53): im.putpixel((O+65,O+y),ink)
for x in range(29,66): im.putpixel((O+x,O+52),ink)
im.save(T+'craft_small.png')
