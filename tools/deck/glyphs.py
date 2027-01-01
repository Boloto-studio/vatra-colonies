"""Draws the Steam Deck button pictures: one colour for inside text (a font), and a coloured set for hints and menus.
Run: python3 tools/deck/glyphs.py   (needs Pillow). Order = PadButton in the mod."""
import json, os
from PIL import Image
RES = os.path.join(os.path.dirname(__file__), '../../src/main/resources/assets/')
NAMES = 'A B X Y L1 R1 L2 R2 L3 R3 L4 L5 R4 R5 UP DOWN LEFT RIGHT VIEW MENU LPAD RPAD LSTICK RSTICK DPAD STEAM'.split()
W, H, FIRST = 17, 11, 0xF6D0
F = {'A':'.#. #.# ### #.# #.#','B':'##. #.# ##. #.# ##.','X':'#.# #.# .#. #.# #.#','Y':'#.# #.# .#. .#. .#.','L':'#.. #.. #.. #.. ###','R':'##. #.# ##. #.# #.#',
     '1':'.#. ##. .#. .#. ###','2':'##. ..# .#. #.. ###','3':'##. ..# .#. ..# ##.','4':'#.# #.# ### ..# ..#','5':'### #.. ##. ..# ##.'}
CREAM=(255,255,255,255)

def disc(w=11, h=11, r=4):
    s=set()
    for y in range(h):
        for x in range(w):
            dx=max(r-x, x-(w-1-r), 0); dy=max(r-y, y-(h-1-r), 0)
            if dx*dx+dy*dy <= (r+.35)**2: s.add((x,y))
    return s
def box(w,h,cut=1):
    return {(x,y) for x in range(w) for y in range(h) if not any(a+b<cut for a in (x,w-1-x) for b in (y,h-1-y))}
def put(s, t, x0, y0):
    out=set()
    for ch in t:
        for y,row in enumerate(F[ch].split()):
            for x,c in enumerate(row):
                if c=='#': out.add((x0+x,y0+y))
        x0+=4
    return out
def rect(x0,y0,x1,y1): return {(x,y) for x in range(x0,x1+1) for y in range(y0,y1+1)}

def shape(n):
    """-> (body, marks on it, colour of the coloured one)"""
    if n in 'ABXY': return disc(), put(0,n,4,3), {'A':'green','B':'red','X':'blue','Y':'gold'}[n]
    if n in ('L1','R1'):
        b={(x,y) for x,y in box(15,9,2)}; return {(x,y+1) for x,y in b}, put(0,n,4,3), 'leather'
    if n in ('L2','R2'):
        b=box(15,11,1)-{(0,0),(1,0),(2,0),(0,1),(1,1),(0,2)}-{(14,0),(13,0),(12,0),(14,1),(13,1),(14,2)}; return b, put(0,n,4,4), 'leather'
    if n in ('L4','L5','R4','R5'):
        b={(x,y) for x,y in box(15,11,1)}; cut={(0,y) for y in (3,7)}|{(14,y) for y in (3,7)}
        return b-cut, put(0,n,4,3), 'wood'
    if n in ('L3','R3'):   # a stick pressed down: a ring with an arrow under the letter
        b=disc(); return b, put(0,n[0],4,1)|{(3,7),(4,7),(5,7),(6,7),(7,7),(4,8),(5,8),(6,8),(5,9)}, 'iron'
    if n in ('LSTICK','RSTICK'): return disc(), put(0,n[0],4,3), 'iron'
    if n in ('LPAD','RPAD'): return box(11,11,1), put(0,n[0],4,3)|{(2,2),(8,2),(2,8),(8,8)}, 'iron'
    if n in ('UP','DOWN','LEFT','RIGHT','DPAD'):
        b=rect(3,0,7,10)|rect(0,3,10,7)
        arm={'UP':rect(4,1,6,4),'DOWN':rect(4,6,6,9),'LEFT':rect(1,4,4,6),'RIGHT':rect(6,4,9,6)}
        dots={(5,1),(4,2),(5,2),(6,2),(5,9),(4,8),(5,8),(6,8),(1,5),(2,4),(2,5),(2,6),(9,5),(8,4),(8,5),(8,6)}
        return b, arm.get(n, dots), 'iron'
    if n=='VIEW': return {(x,y) for x,y in disc(11,11,4)}, (rect(2,3,6,6)-rect(3,4,5,5))|(rect(5,5,8,8)-rect(6,6,7,7)), 'iron'
    if n=='MENU': return disc(), rect(3,3,7,3)|rect(3,5,7,5)|rect(3,7,7,7), 'iron'
    return disc(), rect(4,4,6,6), 'iron'

C={'green':('#182F1C','#4C6C52','#7F9D72','#34503C'),'red':('#600016','#93171D','#CC443B','#7D0D19'),'blue':('#16283F','#3E5F86','#7C9FC4','#2C4566'),'gold':('#512D16','#B8852F','#F0C25A','#8A5A22'),
   'leather':('#1C0400','#683F23','#936946','#45230F'),'wood':('#280902','#845937','#AD8854','#6D4327'),'iron':('#1C1613','#4F4E4E','#848484','#363434')}
def rgb(h): return tuple(int(h[i:i+2],16) for i in (1,3,5))+(255,)

font=Image.new('RGBA',(W*13,H*2)); col=Image.new('RGBA',(19*13,13*2))
for i,n in enumerate(NAMES):
    body,mark,colour=shape(n); ox,oy=i%13*W,i//13*H
    # the letter goes right through the body, so it can be read on any ground and in any colour
    solid=body-mark
    if n in ('UP','DOWN','LEFT','RIGHT'): # the other way round: only the pressed arm is filled
        solid=mark|{(x,y) for x,y in body if any((x+a,y+b) not in body for a in (-1,0,1) for b in (-1,0,1))}
    for x,y in solid: font.putpixel((ox+x,oy+y),CREAM)
    edge,mid,light,dark=map(rgb,C[colour]); ox,oy=i%13*19+1,i//13*13+1
    for x,y in body:
        for a,b in ((1,0),(-1,0),(0,1),(0,-1)):
            if (x+a,y+b) not in body: col.putpixel((ox+x+a,oy+y+b),edge)
    for x,y in body:
        col.putpixel((ox+x,oy+y), light if (x,y-1) not in body else dark if (x,y+1) not in body else mid)
    for x,y in mark:
        col.putpixel((ox+x,oy+y),rgb('#FFF0D8'))
        if (x,y+1) in body and (x,y+1) not in mark: col.putpixel((ox+x,oy+y+1),edge if y<9 else dark)
gui=RES+'vatracolonies/textures/gui/deck/'; os.makedirs(gui,exist_ok=True); os.makedirs(RES+'vatracolonies/textures/font',exist_ok=True); os.makedirs(RES+'minecraft/font',exist_ok=True)
font.save(RES+'vatracolonies/textures/font/deck.png'); col.save(gui+'buttons.png')
chars=[chr(FIRST+i) if i<len(NAMES) else '\0' for i in range(26)]
json.dump({'providers':[{'type':'bitmap','file':'vatracolonies:font/deck.png','height':H,'ascent':9,'chars':[''.join(chars[:13]),''.join(chars[13:])]}]},open(RES+'minecraft/font/default.json','w'),indent=2)
# a pointer, for windows that can only be used with one
cur=Image.new('RGBA',(13,16)); P=['#............','##...........','#o#..........','#oo#.........','#ooo#........','#oooo#.......','#ooooo#......','#oooooo#.....','#ooooooo#....','#oooooooo#...','#ooooo####...','#oo#oo#......','#o#.#oo#.....','##..#oo#.....','.....#oo#....','.....###.....']
for y,r in enumerate(P):
    for x,c in enumerate(r):
        if c!='.': cur.putpixel((x,y),rgb('#280902') if c=='#' else rgb('#F0C25A') if x<2 or y>10 else rgb('#FFE9A8'))
cur.save(gui+'pointer.png')
# the settings page's tab
ic=Image.new('RGBA',(16,16)); D='#280902'
for (x0,y0,x1,y1,c) in ((0,4,15,12,D),(1,3,14,13,D),(1,4,14,12,'#4F4E4E'),(1,4,14,4,'#848484'),(1,12,14,12,'#363434'),(4,5,11,10,D),(5,6,10,9,'#3E5F86'),(5,6,7,6,'#7C9FC4'),(2,6,2,7,'#FFE9A8'),(13,6,13,7,'#FFE9A8'),(2,9,2,10,'#848484'),(13,9,13,10,'#F0C25A')):
    for x in range(x0,x1+1):
        for y in range(y0,y1+1): ic.putpixel((x,y),rgb(c))
ic.save(RES+'vatracolonies/textures/gui/menus/icon_deck.png')
