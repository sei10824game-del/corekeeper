#!/usr/bin/env python3
"""Validate mob/weapon JSON: python3 tools/validate.py [ids...]. Exit 1 on error."""
import json, glob, os, sys, re
ROOT = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources', 'ck')
DO = {'melee','aoe','line','projectile','move','teleport','summon','zone','effect_self','heal','invuln','burrow','particles','telegraph','sound','explode','lightning','pull','launch','face','set_target_here'}
MOVEMENT = {'ground','fly','hover','swim'}
KINDS = {'sword','dagger','cleaver','katana','rapier','claw','axe','hatchet','hammer','mace','spear','bow','longbow','crossbow','gun','blaster','cannon','wand','staff','scepter','tome','whip','scythe','sickle','boomerang','chakram','shield','gauntlet','fist'}
errs = []
def err(f, m): errs.append(f'{os.path.basename(f)}: {m}')
HEX = re.compile(r'^#[0-9a-fA-F]{6}$')

def check_events(f, evs, where, dur=None):
    if not isinstance(evs, list): return err(f, f'{where}: events must be a list')
    for i, e in enumerate(evs):
        w = f'{where}[{i}]'
        if e.get('do') not in DO: err(f, f'{w}: unknown do={e.get("do")}'); continue
        if 't' not in e and 'from' not in e: err(f, f'{w}: needs "t" or "from"')
        if dur is not None:
            tt = e.get('t', e.get('from', 0)); 
            if tt >= dur: err(f, f'{w}: tick {tt} >= duration {dur}')
        for k in ('color',):
            if k in e and not HEX.match(str(e[k])): err(f, f'{w}: bad color {e[k]}')
        for sub in ('on_hit', 'on_tick', 'events'):
            if sub in e:
                for j, s2 in enumerate(e[sub]):
                    if s2.get('do') not in DO: err(f, f'{w}.{sub}[{j}]: unknown do={s2.get("do")}')
                    if sub == 'on_tick' and 't' not in s2 and 'from' not in s2: err(f, f'{w}.on_tick[{j}] needs t/from')
        if e['do'] == 'summon' and 'mob' not in e: err(f, f'{w}: summon needs mob')

def val_mob(f, m):
    if not m.get('name_en'): err(f, 'name_en required')
    if m.get('movement', 'ground') not in MOVEMENT: err(f, 'movement must be one of ' + ','.join(MOVEMENT))
    parts = m.get('model', {}).get('parts', [])
    if not parts: err(f, 'model.parts empty'); return
    names = [p['name'] for p in parts]
    if len(set(names)) != len(names): err(f, 'duplicate part names')
    for p in parts:
        if p.get('parent') and p['parent'] not in names: err(f, f'part {p["name"]}: parent {p["parent"]} missing')
        if not p.get('cubes'): err(f, f'part {p["name"]}: no cubes (use an empty-pivot part only if it has children... add a tiny cube)') if False else None
        for c in p.get('cubes', []):
            if not HEX.match(c.get('color', '#808080')): err(f, f'part {p["name"]}: bad color')
            if len(c.get('from', [])) != 3 or len(c.get('size', [])) != 3: err(f, f'part {p["name"]}: cube needs from[3] size[3]')
            elif any(s <= 0 for s in c['size']): err(f, f'part {p["name"]}: non-positive size')
    total = sum(len(p.get('cubes', [])) for p in parts)
    if total > 120: err(f, f'too many cubes ({total}) > 120')
    for an, a in m.get('anims', {}).items():
        for part, tr in a.get('tracks', {}).items():
            if part not in names: err(f, f'anim {an}: unknown part {part}')
            for ch in ('rot', 'pos', 'scale'):
                for k in tr.get(ch, []) or []:
                    if not (isinstance(k, list) and len(k) >= 2 and isinstance(k[1], list) and len(k[1]) == 3): err(f, f'anim {an}.{part}.{ch}: bad keyframe {k}'); break
    ids = set()
    for a in m.get('attacks', []):
        if not a.get('id'): err(f, 'attack without id'); continue
        if a['id'] in ids: err(f, f'dup attack id {a["id"]}')
        ids.add(a['id'])
        if a.get('anim') and a['anim'] not in m.get('anims', {}): err(f, f'attack {a["id"]}: anim {a["anim"]} not defined')
        if not a.get('anim'): err(f, f'attack {a["id"]}: anim required (every attack needs its own animation)')
        if not a.get('events'): err(f, f'attack {a["id"]}: no events')
        else: check_events(f, a['events'], f'attack {a["id"]}', a.get('duration', 20))
        if a.get('anim') in m.get('anims', {}) and m['anims'][a['anim']].get('length', 20) > a.get('duration', 20) + 2: err(f, f'attack {a["id"]}: anim longer than duration')
    if not m.get('attacks') and m.get('category') != 'passive': err(f, 'no attacks')
    for k in ('idle', 'walk'):
        if k not in m.get('anims', {}) and m.get('movement') != 'none': err(f, f'anim "{k}" missing')
    check_events(f, m.get('passive', []), 'passive'); 
    for e in m.get('passive', []):
        pass

def val_weapon(f, w):
    if not w.get('name_en'): err(f, 'name_en required')
    if w.get('kind', 'sword') not in KINDS: err(f, 'kind must be one of ' + ','.join(sorted(KINDS)))
    for k in ('swing_events', 'use_events', 'hit_events'): check_events(f, w.get(k, []), k)
    if not (w.get('swing_events') or w.get('use_events') or w.get('hit_events')) and w.get('kind') in ('bow','crossbow','gun','blaster','wand','staff','tome','boomerang'): err(f, 'ranged/magic weapon needs events')

def main():
    only = set(sys.argv[1:])
    for kind, fn in (('mobs', val_mob), ('weapons', val_weapon)):
        for f in sorted(glob.glob(os.path.join(ROOT, kind, '*.json'))):
            if only and os.path.basename(f)[:-5] not in only: continue
            try: d = json.load(open(f, encoding='utf-8'))
            except Exception as ex: err(f, f'invalid JSON: {ex}'); continue
            fn(f, d)
    for e in errs: print('ERR', e)
    print(f'{len(errs)} errors'); sys.exit(1 if errs else 0)
main()
