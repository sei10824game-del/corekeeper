#!/usr/bin/env python3
"""Generates lang, item models/textures, spawn-egg models and biome modifiers from src/main/resources/ck/**.json."""
import json, glob, os, math, sys
from PIL import Image

ROOT = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources')
CK = os.path.join(ROOT, 'ck'); AS = os.path.join(ROOT, 'assets', 'corekeeper'); DT = os.path.join(ROOT, 'data', 'corekeeper')

def jload(p):
    with open(p, encoding='utf-8') as f: return json.load(f)
def jdump(p, o):
    os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, 'w', encoding='utf-8') as f: json.dump(o, f, ensure_ascii=False, indent=1)

def hexc(s, a=255):
    s = s.lstrip('#'); return (int(s[0:2], 16), int(s[2:4], 16), int(s[4:6], 16), a)
def shade(c, k): return (max(0, min(255, int(c[0]*k))), max(0, min(255, int(c[1]*k))), max(0, min(255, int(c[2]*k))), c[3])

class Canvas:
    def __init__(s): s.img = Image.new('RGBA', (16, 16), (0, 0, 0, 0)); s.px = s.img.load()
    def set(s, x, y, c):
        x, y = int(round(x)), int(round(y))
        if 0 <= x < 16 and 0 <= y < 16: s.px[x, y] = c
    def line(s, x0, y0, x1, y1, c, w=1):
        n = int(max(abs(x1-x0), abs(y1-y0)) * 2) + 1
        for i in range(n+1):
            t = i / n; x = x0 + (x1-x0)*t; y = y0 + (y1-y0)*t
            s.set(x, y, c)
            if w > 1:
                s.set(x+1, y, c); 
    def rect(s, x, y, w, h, c):
        for j in range(h):
            for i in range(w): s.set(x+i, y+j, c)
    def disc(s, cx, cy, r, c):
        for y in range(16):
            for x in range(16):
                if (x-cx)**2 + (y-cy)**2 <= r*r: s.set(x, y, c)
    def outline(s):
        src = s.img.copy(); sp = src.load()
        for y in range(16):
            for x in range(16):
                if sp[x, y][3] == 0:
                    for dx, dy in ((1,0),(-1,0),(0,1),(0,-1)):
                        nx, ny = x+dx, y+dy
                        if 0 <= nx < 16 and 0 <= ny < 16 and sp[nx, ny][3] > 0:
                            s.px[x, y] = (24, 20, 28, 255); break

def draw_weapon(w):
    pal = (w.get('palette') or []) + ['#c8ccd4', '#ffffff', '#6b4a2b', '#d4a017', '#44aaff'][len(w.get('palette') or []):]
    blade, hi, grip, guard, gem = [hexc(p) for p in pal[:5]]
    dark = shade(blade, 0.7)
    kind = w.get('kind', 'sword'); look = w.get('look', 'straight')
    c = Canvas()
    def blade_line(x0, y0, x1, y1, thick=1):
        c.line(x0, y0, x1, y1, blade)
        if thick > 1: c.line(x0+1, y0, x1+1, y1, blade); c.line(x0, y0+1, x1, y1+1, dark) if False else None
        c.line(x0-1, y0-1, x1-1, y1-1, hi) if thick == 1 else c.line(x0, y0-1, x1, y1-1, hi)
    if kind in ('sword', 'dagger', 'cleaver', 'katana', 'rapier', 'claw'):
        L = {'dagger': 6, 'sword': 9, 'cleaver': 8, 'katana': 10, 'rapier': 11, 'claw': 5}[kind]
        thick = 2 if look in ('broad', 'crystal') or kind == 'cleaver' else 1
        c.line(3, 12, 3+L, 12-L, grip) if False else None
        c.line(2, 13, 4, 11, grip); c.set(1, 14, shade(grip, .7))
        c.line(4, 9, 6, 11, guard) if kind != 'katana' else c.line(4, 10, 5, 11, guard)
        blade_line(5, 10, 5+L, 10-L, thick)
        if look == 'curved': 
            for i in range(L): c.set(5+i+ (1 if i > L//2 else 0), 10-i, blade)
        if look == 'serrated':
            for i in range(1, L, 2): c.set(5+i+1, 10-i, dark)
        if look == 'crystal': c.line(5, 10, 5+L, 10-L, gem); c.line(6, 10, 6+L-1, 10-L+1, hi)
        if kind == 'claw':
            for o in (-2, 0, 2): c.line(4+o//2, 11, 9+o, 5+abs(o)//2, blade)
    elif kind in ('axe', 'hatchet'):
        c.line(3, 13, 11, 5, grip); c.set(2, 14, shade(grip, .7))
        for (x, y) in [(9,3),(10,3),(11,4),(12,5),(10,4),(11,5),(9,4),(10,5),(8,4),(9,5)]: c.set(x, y, blade)
        c.set(12, 6, blade); c.set(8, 3, hi); c.set(9, 3, hi); c.set(10, 3, hi); c.set(11, 4, hi)
        if look == 'double': 
            for (x, y) in [(5,7),(6,8),(5,8),(6,9),(7,9),(4,8)]: c.set(x, y, blade)
    elif kind in ('hammer', 'mace'):
        c.line(3, 13, 11, 5, grip); c.set(2, 14, shade(grip, .7))
        c.rect(9, 2, 5, 4, blade); c.rect(9, 2, 5, 1, hi); c.rect(9, 5, 5, 1, dark); c.set(11, 3, gem) if look == 'crystal' else None
    elif kind == 'spear':
        c.line(2, 14, 11, 5, grip); c.line(11, 5, 14, 2, blade); c.set(12, 3, hi); c.set(11, 4, blade); c.set(12, 5, blade); c.set(10, 3, blade); c.set(13, 3, blade); c.set(13, 1, blade) if look == 'trident' else None
        c.set(13, 2, hi)
    elif kind in ('bow', 'longbow'):
        for i in range(12): 
            a = i / 11 * math.pi; c.set(11 + 3*math.sin(a) - 2, 2 + i, grip)
        c.line(12, 2, 12, 13, hi); c.set(5, 8, blade)
        c.line(4, 8, 10, 8, blade); c.set(11, 8, hi)
    elif kind == 'crossbow':
        c.line(3, 13, 12, 4, grip); c.line(7, 4, 13, 10, blade); c.line(8, 7, 9, 8, hi)
    elif kind in ('gun', 'blaster', 'cannon'):
        c.rect(3, 6, 10, 3, blade); c.rect(3, 6, 10, 1, hi); c.rect(4, 9, 2, 4, grip); c.rect(12, 5, 2, 5, dark); c.set(8, 7, gem)
    elif kind in ('wand', 'staff', 'scepter', 'tome'):
        if kind == 'tome':
            c.rect(3, 3, 10, 11, grip); c.rect(4, 4, 8, 9, shade(grip, 1.3)); c.disc(8, 8, 2, gem); c.set(8, 8, hi)
        else:
            c.line(2, 14, 11, 5, grip); c.set(1, 15, shade(grip, .7))
            c.disc(12, 4, 2.2 if kind != 'wand' else 1.5, gem); c.set(11, 3, hi); c.set(12, 3, hi)
            c.line(10, 6, 12, 8, guard) if False else None
            c.set(10, 5, guard); c.set(11, 6, guard)
    elif kind == 'whip':
        c.line(2, 14, 5, 11, grip)
        pts = [(5,11),(6,9),(8,8),(10,8),(12,7),(13,5),(12,3),(10,2),(9,3)]
        for a, b in zip(pts, pts[1:]): c.line(a[0], a[1], b[0], b[1], blade)
        c.set(9, 3, hi)
    elif kind in ('scythe', 'sickle'):
        c.line(3, 14, 11, 4, grip)
        for (x, y) in [(10,3),(11,2),(12,2),(13,3),(13,4),(12,5),(11,4)]: c.set(x, y, blade)
        c.set(12, 3, hi); c.set(11, 2, hi)
    elif kind in ('boomerang', 'chakram'):
        for i in range(10):
            a = math.radians(30 + i * 24); c.set(8 + 5*math.cos(a), 8 + 5*math.sin(a), blade)
        c.disc(8, 8, 1.2, gem); c.set(5, 4, hi)
    elif kind in ('shield', 'gauntlet', 'fist'):
        c.rect(4, 3, 8, 9, blade); c.rect(5, 4, 6, 7, shade(blade, 1.15)); c.disc(8, 7, 1.5, gem); c.rect(4, 3, 8, 1, hi)
    else:  # generic fallback: sword
        c.line(2, 13, 4, 11, grip); c.line(4, 9, 6, 11, guard); c.line(5, 10, 13, 2, blade); c.line(4, 9, 12, 1, hi)
    c.outline()
    return c.img

def main():
    mobs = {}; weapons = {}
    for p in sorted(glob.glob(os.path.join(CK, 'mobs', '*.json'))): mobs[os.path.basename(p)[:-5]] = jload(p)
    for p in sorted(glob.glob(os.path.join(CK, 'weapons', '*.json'))): weapons[os.path.basename(p)[:-5]] = jload(p)
    en = {'itemGroup.corekeeper': 'Core Keeper'}; ja = dict(en); ja['itemGroup.corekeeper'] = 'Core Keeper'
    for i, m in mobs.items():
        en[f'entity.corekeeper.{i}'] = m.get('name_en', i); ja[f'entity.corekeeper.{i}'] = m.get('name_ja', m.get('name_en', i))
        en[f'item.corekeeper.{i}_spawn_egg'] = m.get('name_en', i) + ' Spawn Egg'; ja[f'item.corekeeper.{i}_spawn_egg'] = m.get('name_ja', m.get('name_en', i)) + ' スポーンエッグ'
        jdump(os.path.join(AS, 'models', 'item', f'{i}_spawn_egg.json'), {'parent': 'minecraft:item/template_spawn_egg'})
        sp = m.get('spawn')
        if sp:
            b = sp.get('biomes') or '#minecraft:is_overworld'
            groups = [b] if isinstance(b, str) else ([[x for x in b if not x.startswith('#')]] if any(not x.startswith('#') for x in b) else []) + [x for x in b if x.startswith('#')]
            for gi, g in enumerate(groups):
                if g == []: continue
                jdump(os.path.join(DT, 'forge', 'biome_modifier', f'{i}.json' if gi == 0 else f'{i}_{gi}.json'), {'type': 'forge:add_spawns', 'biomes': g,
                      'spawners': {'type': f'corekeeper:{i}', 'weight': sp.get('weight', 10), 'minCount': sp.get('min', 1), 'maxCount': sp.get('max', 2)}})
    tex_dir = os.path.join(AS, 'textures', 'item'); os.makedirs(tex_dir, exist_ok=True)
    for i, w in weapons.items():
        en[f'item.corekeeper.{i}'] = w.get('name_en', i); ja[f'item.corekeeper.{i}'] = w.get('name_ja', w.get('name_en', i))
        en[f'item.corekeeper.{i}.desc'] = w.get('desc_en', ''); ja[f'item.corekeeper.{i}.desc'] = w.get('desc_ja', w.get('desc_en', ''))
        jdump(os.path.join(AS, 'models', 'item', f'{i}.json'), {'parent': 'minecraft:item/handheld', 'textures': {'layer0': f'corekeeper:item/{i}'}})
        draw_weapon(w).save(os.path.join(tex_dir, f'{i}.png'))
    en['entity.corekeeper.projectile'] = 'Projectile'; en['entity.corekeeper.zone'] = 'Zone'
    jdump(os.path.join(AS, 'lang', 'en_us.json'), en); jdump(os.path.join(AS, 'lang', 'ja_jp.json'), ja)
    print(f'{len(mobs)} mobs, {len(weapons)} weapons')

if __name__ == '__main__': main()
