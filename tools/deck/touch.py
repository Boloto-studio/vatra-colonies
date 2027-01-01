#!/usr/bin/env python3
"""A made-up touchscreen for tests (Linux uinput, no root needed on a Steam Deck).
  touch.py 'tap X Y' 'hold X Y MS' 'drag X1 Y1 X2 Y2 MS [REST_MS]' 'twice X Y' 'wait MS'   in pixels of a 1280x800 screen
Tell the game that it is a finger with: pad.py finger:1"""
import fcntl, os, struct, sys, time
W, H = 1280, 800
EV_SYN, EV_KEY, EV_ABS, TOUCH = 0, 1, 3, 0x14a
X, Y, SLOT, MX, MY, ID = 0, 1, 0x2f, 0x35, 0x36, 0x39
f = os.open('/dev/uinput', os.O_WRONLY)
def io(n, v): fcntl.ioctl(f, 0x40045500 | n, v)
for e in (EV_SYN, EV_KEY, EV_ABS): io(100, e)
io(101, TOUCH); io(110, 1)                                   # a screen, not a pad
size = dict([(X, W-1), (Y, H-1), (SLOT, 1), (MX, W-1), (MY, H-1), (ID, 65535)])
for a in size: io(103, a)
amax = [size.get(a, 0) for a in range(64)]
os.write(f, struct.pack('80sHHHHi', b'Vatra test touchscreen', 3, 0x1, 0x1, 1, 0) + struct.pack('64i', *amax) + bytes(3*256))
fcntl.ioctl(f, 0x5501); time.sleep(1.2)
def ev(t, c, v): os.write(f, struct.pack('llHHi', 0, 0, t, c, v))
n = 0
def panel(x, y): return W-1-round(y*1.6), round(x/1.6)   # the Deck's panel is built in upright
def down(x, y):
    global n; n += 1; x, y = panel(x, y)
    ev(3, SLOT, 0); ev(3, ID, n); ev(3, MX, x); ev(3, MY, y); ev(1, TOUCH, 1); ev(3, X, x); ev(3, Y, y); ev(0, 0, 0)
def move(x, y):
    x, y = panel(x, y)
    ev(3, MX, x); ev(3, MY, y); ev(3, X, x); ev(3, Y, y); ev(0, 0, 0)
def up(): ev(3, ID, -1); ev(1, TOUCH, 0); ev(0, 0, 0)
for c in sys.argv[1:]:
    p = c.split(); v = [int(a) for a in p[1:]]
    if p[0] == 'wait': time.sleep(v[0]/1000)
    elif p[0] == 'tap': down(*v); time.sleep(.07); up(); time.sleep(.1)
    elif p[0] == 'twice':
        for _ in 'ab': down(*v); time.sleep(.06); up(); time.sleep(.09)
    elif p[0] == 'hold': down(*v[:2]); time.sleep(v[2]/1000); up()
    elif p[0] == 'drag':
        down(*v[:2]); time.sleep((v[5] if len(v) > 5 else 30)/1000); k = max(2, v[4]//12)
        for j in range(1, k+1): move(v[0]+(v[2]-v[0])*j//k, v[1]+(v[3]-v[1])*j//k); time.sleep(.012)
        time.sleep(.15); up()
time.sleep(.3); fcntl.ioctl(f, 0x5502)
