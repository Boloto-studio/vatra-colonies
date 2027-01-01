#!/usr/bin/env python3
"""Plays the Steam Deck's controls for tests. The game has to run with -Dvatra.deck.test=/tmp/vatra-pad (a pipe made with mkfifo).
  pad.py serve              feeds the pipe 250 times a second until stopped
  pad.py DO [DO ...]        one after another, for example: A  hold:R2:800  L:0,1:1500  R:.5,0:300  wait:400  LPAD@.5,.5:600  gyro:0,30,0:500  touch
Names: A B X Y L1 R1 L2 R2 L3 R3 L4 L5 R4 R5 UP DOWN LEFT RIGHT VIEW MENU LPAD RPAD STEAM DOTS. down:NAME and up:NAME hold something meanwhile."""
import os, socket, struct, sys, threading, time
PIPE, SOCK = '/tmp/vatra-pad', '/tmp/vatra-pad.sock'
BIT = dict(A=7,B=5,X=6,Y=4,L1=3,R1=2,L3=22,R3=26,L4=41,L5=15,R4=42,R5=16,UP=8,DOWN=11,LEFT=10,RIGHT=9,VIEW=12,MENU=14,LPAD=17,RPAD=18,STEAM=13,DOTS=50)
s = dict(bits=0, l=(0,0), r=(0,0), lp=None, rp=None, lt=0, rt=0, gyro=(0,0,0), finger=False)
def i(v): return max(-32767, min(32767, int(v*32767)))
def report(n):
    b = s['bits']
    if s['lt'] > .9: b |= 2
    if s['rt'] > .9: b |= 1
    if s['lp']: b |= 1 << 19
    if s['rp']: b |= 1 << 20
    if s['l'] != (0,0): b |= 1 << 46
    if s['r'] != (0,0) or s.get('thumb'): b |= 1 << 47
    lp, rp = s['lp'] or (0,0), s['rp'] or (0,0)
    return struct.pack('<BBBBIQ4h3h3h4hHH4hHH4x', 1,0,9,64,n,b, i(lp[0]),i(lp[1]),i(rp[0]),i(rp[1]), 0,15000,6500, *[int(g*16.384) for g in s['gyro']], 0,0,0,0, int(s['lt']*32767),int(s['rt']*32767), i(s['l'][0]),i(s['l'][1]),i(s['r'][0]),i(s['r'][1]), 0,0)
def feed():
    n = 0
    while True:
        try:
            with open(PIPE,'wb',buffering=0) as f:
                while True:
                    f.write(report(n)); n += 1
                    if s['finger']: f.write(struct.pack('<BBBB60x',1,0,0xF0,1))
                    time.sleep(.004)
        except (BrokenPipeError, FileNotFoundError): time.sleep(.5)
def xy(t): return tuple(float(v) for v in t.split(','))
def do(c):
    p = c.split(':'); k = p[0]
    if k == 'wait': time.sleep(float(p[1])/1000); return
    if k in ('down','up','hold'):
        if k != 'up': put(p[1],True)
        if k == 'hold': time.sleep(float(p[2])/1000)
        if k != 'down': put(p[1],False)
        return
    if k in ('finger','thumb'): s[k] = p[1] == '1'; return
    if k in ('L','R'): s[k.lower()] = xy(p[1]); time.sleep(float(p[2])/1000); s[k.lower()] = (0,0); time.sleep(.03); return
    if k == 'keep': s[p[1].lower()] = xy(p[2]); return
    if k == 'gyro': s['gyro'] = xy(p[1]); time.sleep(float(p[2])/1000); s['gyro'] = (0,0,0); return
    if k in ('SL','SR'):                       # slide a finger over a trackpad: SR:x0,y0:x1,y1:ms
        a,b = xy(p[1]),xy(p[2]); w = 'lp' if k=='SL' else 'rp'; n = int(float(p[3])/8)
        for j in range(n+1): s[w] = tuple(a[m]+(b[m]-a[m])*j/n for m in (0,1)); time.sleep(.008)
        s[w] = None; return
    put(k,True); time.sleep(.07); put(k,False); time.sleep(.07)
def put(k,on):
    if k == 'L2': s['lt'] = 1.0 if on else 0
    elif k == 'R2': s['rt'] = 1.0 if on else 0
    elif on: s['bits'] |= 1 << BIT[k]
    else: s['bits'] &= ~(1 << BIT[k])
if __name__ == '__main__':
    if sys.argv[1] == 'serve':
        if os.path.exists(SOCK): os.remove(SOCK)
        threading.Thread(target=feed, daemon=True).start()
        u = socket.socket(socket.AF_UNIX); u.bind(SOCK); u.listen(1)
        while True:
            c,_ = u.accept()
            for each in c.makefile().readline().split(): do(each)
            c.sendall(b'done'); c.close()
    u = socket.socket(socket.AF_UNIX); u.connect(SOCK); u.sendall((' '.join(sys.argv[1:])+'\n').encode()); u.recv(8)
