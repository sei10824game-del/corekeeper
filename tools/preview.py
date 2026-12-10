#!/usr/bin/env python3
"""Software preview of a mob model/animation -> PNG contact sheet.
usage: preview.py <mob_id> [anim] [t0,t1,t2,...]   (anim default idle; t in ticks; use 'all' to render every attack anim at 5 key times)
Output: /tmp/ckprev/<mob>_<anim>.png  (open with the Read tool to look at it)."""
import json, math, os, sys
from PIL import Image, ImageDraw

ROOT = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources', 'ck', 'mobs')

def ease(n, x):
    x = max(0.0, min(1.0, x))
    if n == 'in': return x**3
    if n == 'out': return 1 - (1-x)**3
    if n == 'inout': return 4*x**3 if x < .5 else 1 - (-2*x+2)**3/2
    if n == 'sine': return -(math.cos(math.pi*x)-1)/2
    if n == 'quint_out': return 1 - (1-x)**5
    if n == 'expo_out': return 1.0 if x >= 1 else 1 - 2**(-10*x)
    if n == 'back': c1 = 1.70158; c3 = c1+1; return 1 + c3*(x-1)**3 + c1*(x-1)**2
    if n == 'bounce':
        n1, d1 = 7.5625, 2.75
        if x < 1/d1: return n1*x*x
        if x < 2/d1: x -= 1.5/d1; return n1*x*x+.75
        if x < 2.5/d1: x -= 2.25/d1; return n1*x*x+.9375
        x -= 2.625/d1; return n1*x*x+.984375
    if n == 'elastic': return x if x in (0, 1) else 2**(-10*x)*math.sin((x*10-.75)*(2*math.pi/3))+1
    if n == 'step': return 0.0 if x < 1 else 1.0
    return x

def sample(keys, t):
    if not keys: return None
    keys = sorted(keys, key=lambda k: k[0])
    if t <= keys[0][0]: return list(keys[0][1])
    for a, b in zip(keys, keys[1:]):
        if t < b[0]:
            f = ease(b[2] if len(b) > 2 else 'linear', (t-a[0])/max(1e-4, b[0]-a[0]))
            return [a[1][i] + (b[1][i]-a[1][i])*f for i in range(3)]
    return list(keys[-1][1])

def pose_at(mob, anim, t, w=1.0):
    """returns {part: dict(rot,pos,scale)} in vanilla space (y-down, radians)."""
    st = {}
    for p in mob['model']['parts']:
        st[p['name']] = {'rot': [math.radians(v) for v in p.get('rot', [0, 0, 0])], 'pos': [0, 0, 0], 'scale': [1, 1, 1]}
    def app(an, tt, ww, blend):
        for name, tr in an.get('tracks', {}).items():
            if name not in st: continue
            s = st[name]
            r = sample(tr.get('rot'), tt); q = sample(tr.get('pos'), tt); sc = sample(tr.get('scale'), tt)
            base = next(p for p in mob['model']['parts'] if p['name'] == name)
            if r:
                for i in range(3):
                    ini = math.radians(base.get('rot', [0, 0, 0])[i]); tgt = ini + math.radians(r[i])
                    s['rot'][i] = s['rot'][i] + (tgt - s['rot'][i])*ww if blend else s['rot'][i] + math.radians(r[i])
            if q:
                for i, sg in enumerate((1, -1, 1)):
                    tgt = q[i]*sg; s['pos'][i] = s['pos'][i] + (tgt - s['pos'][i])*ww if blend else s['pos'][i] + tgt
            if sc:
                for i in range(3): s['scale'][i] = s['scale'][i] + (sc[i]-s['scale'][i])*ww if blend else s['scale'][i]*(1+(sc[i]-1)*ww)
    anims = mob.get('anims', {})
    if 'idle' in anims and anim != 'idle': app(anims['idle'], 0, 1, False)
    if anim in anims: app(anims[anim], t if anims[anim].get('loop') else min(t, anims[anim].get('length', 20)), w, anim not in ('idle', 'walk'))
    return st

def mat_mul(a, b): return [[sum(a[i][k]*b[k][j] for k in range(4)) for j in range(4)] for i in range(4)]
def ident(): return [[1 if i == j else 0 for j in range(4)] for i in range(4)]
def trans(x, y, z): m = ident(); m[0][3] = x; m[1][3] = y; m[2][3] = z; return m
def scl(x, y, z): m = ident(); m[0][0] = x; m[1][1] = y; m[2][2] = z; return m
def rot_zyx(rx, ry, rz):
    cx, sx, cy, sy, cz, sz = math.cos(rx), math.sin(rx), math.cos(ry), math.sin(ry), math.cos(rz), math.sin(rz)
    Rx = [[1, 0, 0, 0], [0, cx, -sx, 0], [0, sx, cx, 0], [0, 0, 0, 1]]
    Ry = [[cy, 0, sy, 0], [0, 1, 0, 0], [-sy, 0, cy, 0], [0, 0, 0, 1]]
    Rz = [[cz, -sz, 0, 0], [sz, cz, 0, 0], [0, 0, 1, 0], [0, 0, 0, 1]]
    return mat_mul(Rz, mat_mul(Ry, Rx))
def ap(m, v): return [sum(m[i][k]*v[k] for k in range(3)) + m[i][3] for i in range(3)]

def hexc(s):
    s = s.lstrip('#'); return (int(s[0:2], 16), int(s[2:4], 16), int(s[4:6], 16))

def build_polys(mob, st, yaw, elev):
    parts = {p['name']: p for p in mob['model']['parts']}
    cache = {}
    def world(name):
        if name in cache: return cache[name]
        p = parts[name]; par = parts.get(p.get('parent'))
        if par is None: off = [p['pivot'][0], 24 - p['pivot'][1], p['pivot'][2]]; pm = ident()
        else: off = [p['pivot'][0]-par['pivot'][0], par['pivot'][1]-p['pivot'][1], p['pivot'][2]-par['pivot'][2]]; pm = world(p['parent'])
        s = st[name]
        m = mat_mul(pm, trans(off[0]+s['pos'][0], off[1]+s['pos'][1], off[2]+s['pos'][2]))
        m = mat_mul(m, rot_zyx(*s['rot'])); m = mat_mul(m, scl(*s['scale']))
        cache[name] = m; return m
    polys = []
    cy, sy_, ce, se = math.cos(math.radians(yaw)), math.sin(math.radians(yaw)), math.cos(math.radians(elev)), math.sin(math.radians(elev))
    light = (0.4, -0.7, -0.6)
    for name, p in parts.items():
        M = world(name)
        for c in p['cubes']:
            fx, fy, fz = c['from']; sx, sy, sz = c['size']; inf = c.get('inflate', 0)
            x0, x1 = fx-p['pivot'][0]-inf, fx-p['pivot'][0]+sx+inf
            y0, y1 = p['pivot'][1]-(fy+sy)-inf, p['pivot'][1]-fy+inf
            z0, z1 = fz-p['pivot'][2]-inf, fz-p['pivot'][2]+sz+inf
            V = {(i, j, k): ap(M, [(x0, x1)[i], (y0, y1)[j], (z0, z1)[k]]) for i in (0, 1) for j in (0, 1) for k in (0, 1)}
            faces = [((0, 0, 0), (0, 1, 0), (0, 1, 1), (0, 0, 1), (-1, 0, 0), .85), ((1, 0, 0), (1, 0, 1), (1, 1, 1), (1, 1, 0), (1, 0, 0), .85),
                     ((0, 0, 0), (1, 0, 0), (1, 1, 0), (0, 1, 0), (0, 0, -1), 1.0), ((0, 0, 1), (0, 1, 1), (1, 1, 1), (1, 0, 1), (0, 0, 1), .8),
                     ((0, 0, 0), (0, 0, 1), (1, 0, 1), (1, 0, 0), (0, -1, 0), 1.15), ((0, 1, 0), (1, 1, 0), (1, 1, 1), (0, 1, 1), (0, 1, 0), .6)]
            col = hexc(c.get('color', '#808080'))
            for f in faces:
                pts = []
                for idx in f[:4]:
                    X, Y, Z = V[idx]
                    # model->view: x right, y down; rotate around vertical axis, tilt
                    x2 = X*cy + Z*sy_; z2 = -X*sy_ + Z*cy; y2 = Y*ce - z2*se; z3 = Y*se + z2*ce
                    pts.append((x2, y2, z3))
                dep = sum(q[2] for q in pts)/4
                # backface cull via screen-space winding
                k = f[5]
                polys.append((dep, [(q[0], q[1]) for q in pts], tuple(min(255, int(ch*k)) for ch in col), c.get('glow', False)))
    return polys

def render(mob, st, size=200, yaw=35, elev=15):
    polys = build_polys(mob, st, yaw, elev); polys.sort(key=lambda p: -p[0])
    sc = size / 40.0 * (1.0 if mob.get('scale', 1) <= 3 else 0.5)
    im = Image.new('RGB', (size, size), (38, 40, 48)); d = ImageDraw.Draw(im)
    d.line([(0, size*0.82), (size, size*0.82)], fill=(70, 72, 80))
    scale = size / max(40.0, mob.get('height', 1)*16*mob.get('scale', 1)*1.5)
    for dep, pts, col, glow in polys:
        d.polygon([(size/2 + x*scale, size*0.82 + (y-24)*scale) for x, y in pts], fill=col, outline=tuple(int(c*.6) for c in col))
    return im

def main():
    mid = sys.argv[1]; mob = json.load(open(os.path.join(ROOT, mid + '.json')))
    anim = sys.argv[2] if len(sys.argv) > 2 else 'idle'
    os.makedirs('/tmp/ckprev', exist_ok=True)
    jobs = []
    if anim == 'all':
        for a in mob.get('attacks', []):
            if a.get('anim') in mob.get('anims', {}): jobs.append(a['anim'])
        jobs = list(dict.fromkeys(jobs)) or ['idle']
    else: jobs = [anim]
    rows = []
    for an in jobs:
        L = mob.get('anims', {}).get(an, {}).get('length', 20)
        ts = [float(x) for x in sys.argv[3].split(',')] if len(sys.argv) > 3 else [L*i/5 for i in range(6)]
        row = Image.new('RGB', (200*len(ts), 200 + 16)); dd = ImageDraw.Draw(row)
        for i, t in enumerate(ts):
            row.paste(render(mob, pose_at(mob, an, t)), (i*200, 16)); dd.text((i*200+4, 2), f'{an} t={t:.0f}', fill=(255, 255, 255))
        rows.append(row)
    sheet = Image.new('RGB', (max(r.width for r in rows), sum(r.height for r in rows)))
    y = 0
    for r in rows: sheet.paste(r, (0, y)); y += r.height
    out = f'/tmp/ckprev/{mid}_{anim}.png'; sheet.save(out); print(out)

if __name__ == '__main__': main()
