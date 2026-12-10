from mobgen import *
import mobgen
def rep(*pairs): return pairs
def _gen_attacks(table, k, spec, defaults):
    out = []; anims = {}
    for sp in spec:
        kind, name = sp[0], sp[1]; p = dict(sp[2]) if len(sp) > 2 else {}
        base = p.pop('anim', {'summon': 'roar', 'bite': 'slash', 'lunge': 'slash', 'burst': 'slam'}.get(kind, kind))
        an, dur, strike = table[base](k)
        ek = {'bite': 'slash', 'lunge': 'slash', 'burst': 'slam', 'whip': 'sweep'}.get(kind, kind)
        if kind == 'summon': strike = 14
        evs = E(ek, strike, p) + p.get('more', [])
        anims[name] = an
        a = {'id': name, 'anim': name, 'duration': dur, 'cooldown': p.get('cd', 60), 'min_range': p.get('min', 0), 'max_range': p.get('max', defaults.get(ek, 8)), 'weight': p.get('w', 3), 'events': evs}
        if ek in ('leap', 'charge', 'spin'): a['stop_move'] = False
        for kk in ('phase_min', 'phase_max', 'on_phase', 'hp_below', 'need_los'):
            if kk in p: a[kk] = p[kk]
        if ek == 'charge': a['face_until'] = 13
        out.append(a)
    return out, anims
DEF = {'slash': 3, 'sweep': 3.4, 'stab': 4, 'slam': 4.5, 'spin': 3.4, 'cast': 16, 'shoot': 18, 'throw': 14, 'leap': 12, 'charge': 14, 'roar': 12, 'summon': 14}
def finish(id, en, ja, parts, base_anims, table, k, spec, hp, dmg, w, h, speed=.25, boss=False, spawn=None, drops=(), phase=(), wiki='', sounds=None, movement='ground', **kw):
    atk, an = _gen_attacks(table, k, spec, DEF)
    anims = dict(base_anims); anims.update(an)
    if boss: anims['spawn'] = {'length': 40, 'tracks': {parts[0]['name']: trk(scale=[(0, [.2, .2, .2]), (30, [1.1, 1.1, 1.1], 'out'), (40, [1, 1, 1], 'inout')])}}
    d = {'name_en': en, 'name_ja': ja, 'category': 'boss' if boss else kw.pop('cat', 'normal'), 'movement': movement, 'wiki': wiki, 'health': hp, 'damage': dmg, 'speed': speed, 'width': w, 'height': h, 'boss': boss, 'xp': 250 if boss else 6 + int(hp) // 8, 'model': {'head': kw.pop('head', 'head'), 'parts': parts}, 'anims': anims, 'attacks': atk, 'drops': list(drops), 'sounds': sounds or {'hurt': 'minecraft:entity.spider.hurt', 'death': 'minecraft:entity.spider.death'}}
    if phase: d['phase_hp'] = list(phase)
    if spawn: d['spawn'] = spawn
    if boss: d['no_knockback'] = True; d['follow_range'] = 56
    d.update(kw); write(id, d)

# ---------------- WORM ----------------
def worm(k, n, r, c, head_extra=(), eye='#ffee66', seg_extra=None):
    r = round(r * k); P = []
    P.append(part('head', [0, r, -0], [cube([-r * .6, 0, -r * 1.3], [r * 1.2, r * 1.2, r * 1.4], c['head'], c.get('head2'), None, False, eyes(eye, round(r * .6), 1, max(2, round(r * .8)), 1, 1)), cube([-r * .4, 0, -r * 1.55], [r * .8, r * .4, r * .4], c['mouth'])] + list(head_extra)))
    prev = 'head'; z = 0
    for i in range(1, n + 1):
        sr = max(2, round(r * (1.0 - .6 * i / (n + 1)) ))
        P.append(part(f'seg{i}', [0, r, z + r * .2], [cube([-sr / 2 * 1.2, 0, z + r * .1], [sr * 1.2, sr * 1.1, r * 1.3], c['body'], c.get('body2'), 'stripe')] + ([seg_extra(i, sr, z)] if seg_extra else []), prev))
        prev = f'seg{i}'; z += r * 1.2
    return P
def worm_base(k, n):
    segs = {f'seg{i}': trk(rot=[(0, [0, 12, 0]), (10, [0, -12, 0], 'sine'), (20, [0, 12, 0], 'sine')]) for i in range(1, n + 1)}
    idle = {f'seg{i}': trk(rot=[(0, [0, 4, 0]), (20, [0, -4, 0], 'sine'), (40, [0, 4, 0], 'sine')]) for i in range(1, n + 1)}
    idle['head'] = trk(rot=[(0, Z), (20, [-6, 0, 0], 'sine'), (40, Z, 'sine')])
    walk = dict(segs); walk['head'] = trk(rot=[(0, [0, -8, 0]), (10, [0, 8, 0], 'sine'), (20, [0, -8, 0], 'sine')])
    death = {'head': trk(rot=[(0, Z), (30, [40, 0, 0], 'out')], pos=[(0, Z), (30, [0, -3 * k, 0], 'bounce')])}
    for i in range(1, n + 1): death[f'seg{i}'] = trk(rot=[(0, Z), (10 + i * 3, [0, 30 * (-1) ** i, 0], 'out'), (30, [0, 50 * (-1) ** i, 0])])
    return {'idle': {'length': 40, 'loop': True, 'tracks': idle}, 'walk': {'length': 20, 'loop': True, 'tracks': walk}, 'death': {'length': 30, 'tracks': death}}
def worm_table(n):
    def segs(f): return {f'seg{i}': f(i) for i in range(1, n + 1)}
    def bite(k): return ({'length': 22, 'tracks': dict({'head': trk(rot=[(0, Z), (8, [-40, 0, 0], 'out'), (11, [34, 0, 0], 'in'), (14, [34, 0, 0]), (22, Z, 'inout')], pos=[(8, Z), (11, [0, -1 * k, -7 * k], 'in'), (14, [0, -1 * k, -7 * k]), (22, Z, 'inout')], scale=[(8, [1, 1, 1]), (11, [1.12, .9, 1.2], 'in'), (22, [1, 1, 1], 'inout')])}, **segs(lambda i: trk(rot=[(0, Z), (8, [-14, 0, 0], 'out'), (11, [12, 0, 0], 'in'), (22, Z, 'inout')])))}, 22, 11)
    def slam(k): return ({'length': 36, 'tracks': dict({'head': trk(rot=[(0, Z), (14, [-70, 0, 0], 'out'), (18, [50, 0, 0], 'in'), (22, [50, 0, 0]), (36, Z, 'inout')], pos=[(0, Z), (14, [0, 8 * k, 4 * k], 'out'), (18, [0, -1 * k, -8 * k], 'in'), (36, Z, 'inout')]), }, **segs(lambda i: trk(rot=[(0, Z), (14, [-30, 0, 0], 'out'), (18, [20, 0, 0], 'in'), (36, Z, 'inout')], pos=[(14, Z), (14 + i, [0, 3 * k, 0], 'out'), (18 + i, [0, -k, 0], 'in'), (36, Z, 'inout')])))}, 36, 18)
    def cast(k): return ({'length': 26, 'tracks': dict({'head': trk(rot=[(0, Z), (10, [-45, 0, 0], 'out'), (13, [18, 0, 0], 'in'), (26, Z, 'inout')], scale=[(0, [1, 1, 1]), (10, [1.2, 1.2, 1.2], 'out'), (13, [.9, .9, 1.1], 'in'), (26, [1, 1, 1], 'inout')])}, **segs(lambda i: trk(rot=[(0, Z), (10, [-10, 0, 0], 'out'), (13, [8, 0, 0]), (26, Z, 'inout')])))}, 26, 13)
    def sweep(k): return ({'length': 28, 'tracks': dict({'head': trk(rot=[(0, Z), (8, [0, 50, 0], 'out'), (12, [0, -60, 0], 'in'), (28, Z, 'inout')])}, **segs(lambda i: trk(rot=[(0, Z), (8, [0, 35, 0], 'out'), (12, [0, -45, 0], 'in'), (28, Z, 'inout')])))}, 28, 12)
    def charge(k): return ({'length': 40, 'tracks': dict({'head': trk(rot=[(0, Z), (10, [-15, 0, 0], 'out'), (14, [14, 0, 0], 'in'), (34, [14, 0, 0]), (40, Z, 'inout')], pos=[(0, Z), (10, [0, 0, 3 * k], 'out'), (14, [0, -k, -3 * k], 'in'), (40, Z, 'inout')])}, **segs(lambda i: trk(rot=[(0, Z), (14, [0, 16, 0]), (18, [0, -16, 0], 'sine'), (22, [0, 16, 0], 'sine'), (26, [0, -16, 0], 'sine'), (30, [0, 16, 0], 'sine'), (34, [0, -16, 0], 'sine'), (40, Z, 'inout')])))}, 40, 14)
    def roar(k): return ({'length': 36, 'tracks': dict({'head': trk(rot=[(0, Z), (14, [-60, 0, 0], 'out'), (18, [10, 0, 0], 'in'), (30, [10, 0, 0]), (36, Z, 'inout')], pos=[(0, Z), (14, [0, 6 * k, 0], 'out'), (36, Z, 'inout')], scale=[(14, [1, 1, 1]), (18, [1.2, 1.2, 1.2], 'out'), (36, [1, 1, 1], 'inout')])}, **segs(lambda i: trk(rot=[(0, Z), (14, [-20, 0, 0], 'out'), (36, Z, 'inout')])))}, 36, 18)
    def leap(k): return ({'length': 40, 'tracks': dict({'head': trk(rot=[(0, Z), (8, [20, 0, 0], 'out'), (12, [-30, 0, 0], 'out'), (27, [35, 0, 0], 'in'), (40, Z, 'inout')], pos=[(8, Z), (12, [0, 6 * k, -2 * k], 'out'), (27, [0, -k, 0], 'in'), (40, Z, 'inout')])}, **segs(lambda i: trk(rot=[(8, Z), (12, [-20, 0, 0]), (27, [15, 0, 0]), (40, Z, 'inout')])))}, 40, 27)
    return {'slash': bite, 'slam': slam, 'cast': cast, 'shoot': cast, 'throw': cast, 'sweep': sweep, 'charge': charge, 'roar': roar, 'leap': leap, 'spin': sweep, 'stab': bite}

# ---------------- FLIER ----------------
def flier(k, c, eye='#ffee66', extras=(), wing_len=14):
    S = lambda v: round(v * k)
    P = [part('body', [0, S(10), 0], [cube([-S(3), S(6), -S(4)], [S(6), S(6), S(9)], c['body'], c.get('body2'), c.get('pat', 'stripe'))]),
         part('head', [0, S(10), -S(4)], [cube([-S(2.5), S(7), -S(8)], [S(5), S(5), S(5)], c['head'], None, None, False, eyes(eye, S(2), 1, S(3), 1, 1))], 'body'),
         part('tail', [0, S(9), S(5)], [cube([-S(1.5), S(7), S(5)], [S(3), S(3), S(7)], c['body2'] or c['body'])], 'body')]
    for s, sx in (('r', -1), ('l', 1)):
        P.append(part('wing_' + s, [sx * S(3), S(12), 0], [cube([sx * S(3) if sx > 0 else -S(3) - S(wing_len), S(12), -S(3)], [S(wing_len), 1, S(8)], c['wing'], c.get('wing2'), 'gradient', c.get('wglow', False))], 'body'))
    for par, cb in extras:
        for p_ in P:
            if p_['name'] == par: p_['cubes'].append(cb)
    return P
def flier_base(k):
    fl = lambda a: {'wing_r': trk(rot=[(0, [0, 0, -a]), (4, [0, 0, a], 'sine'), (8, [0, 0, -a], 'sine')]), 'wing_l': trk(rot=[(0, [0, 0, a]), (4, [0, 0, -a], 'sine'), (8, [0, 0, a], 'sine')])}
    idle = fl(28); idle['body'] = trk(pos=[(0, Z), (8, [0, k, 0], 'sine'), (16, Z, 'sine')], rot=[(0, [4, 0, 0]), (8, [-4, 0, 0], 'sine'), (16, [4, 0, 0], 'sine')]); idle['tail'] = trk(rot=[(0, [10, 0, 0]), (8, [-10, 0, 0], 'sine'), (16, [10, 0, 0], 'sine')])
    walk = fl(32); walk['body'] = trk(rot=[(0, [14, 0, 0])])
    return {'idle': {'length': 8, 'loop': True, 'tracks': idle}, 'walk': {'length': 8, 'loop': True, 'tracks': walk}, 'death': {'length': 26, 'tracks': {'body': trk(rot=[(0, Z), (26, [80, 0, 40], 'in')], pos=[(0, Z), (26, [0, -10 * k, 0], 'in')]), 'wing_r': trk(rot=[(0, Z), (26, [0, 0, 70], 'out')]), 'wing_l': trk(rot=[(0, Z), (26, [0, 0, -70], 'out')])}}}
def flier_table():
    def dive(k): return ({'length': 36, 'tracks': {'body': trk(rot=[(0, Z), (12, [-35, 0, 0], 'out'), (16, [70, 0, 0], 'in'), (22, [70, 0, 0]), (36, Z, 'inout')], pos=[(0, Z), (12, [0, 5 * k, 3 * k], 'out'), (16, [0, -3 * k, -6 * k], 'in'), (36, Z, 'inout')]), 'wing_r': trk(rot=[(0, [0, 0, 0]), (12, [0, 0, -60], 'out'), (16, [0, 0, 15], 'in'), (36, Z, 'inout')]), 'wing_l': trk(rot=[(0, Z), (12, [0, 0, 60], 'out'), (16, [0, 0, -15], 'in'), (36, Z, 'inout')]), 'head': trk(rot=[(12, Z), (16, [-30, 0, 0]), (36, Z, 'inout')]), 'tail': trk(rot=[(0, Z), (12, [30, 0, 0], 'out'), (16, [-30, 0, 0], 'in'), (36, Z, 'inout')])}}, 36, 16)
    def spit(k): return ({'length': 26, 'tracks': {'body': trk(rot=[(0, Z), (10, [-30, 0, 0], 'out'), (13, [12, 0, 0], 'in'), (26, Z, 'inout')]), 'head': trk(rot=[(0, Z), (10, [-40, 0, 0], 'out'), (13, [20, 0, 0], 'in'), (26, Z, 'inout')], scale=[(10, [1, 1, 1]), (10.1, [1.2, 1.2, 1.2]), (13, [.9, .9, 1.1]), (26, [1, 1, 1], 'inout')]), 'wing_r': trk(rot=[(0, Z), (10, [0, 0, -50], 'out'), (26, Z, 'inout')]), 'wing_l': trk(rot=[(0, Z), (10, [0, 0, 50], 'out'), (26, Z, 'inout')]), 'tail': trk(rot=[(10, [25, 0, 0]), (13, [-15, 0, 0]), (26, Z)])}}, 26, 13)
    def spin(k): return ({'length': 34, 'tracks': {'body': trk(rot=[(0, Z), (8, [0, -30, 0], 'out'), (26, [0, 720, 0], 'inout'), (34, [0, 720, 0])], pos=[(8, Z), (10, [0, 2 * k, 0]), (28, [0, 2 * k, 0]), (34, Z, 'inout')]), 'wing_r': trk(rot=[(0, Z), (8, [0, 0, -25], 'out'), (26, [0, 0, -25]), (34, Z, 'inout')]), 'wing_l': trk(rot=[(0, Z), (8, [0, 0, 25], 'out'), (26, [0, 0, 25]), (34, Z, 'inout')])}}, 34, 10)
    def roar(k): return ({'length': 34, 'tracks': {'body': trk(rot=[(0, Z), (14, [-40, 0, 0], 'out'), (18, [10, 0, 0], 'in'), (34, Z, 'inout')], scale=[(14, [1, 1, 1]), (18, [1.12, 1.12, 1.12], 'out'), (34, [1, 1, 1], 'inout')]), 'head': trk(rot=[(0, Z), (14, [-30, 0, 0], 'out'), (34, Z, 'inout')]), 'wing_r': trk(rot=[(0, Z), (14, [0, 0, -75], 'out'), (18, [0, 0, 20], 'in'), (34, Z, 'inout')]), 'wing_l': trk(rot=[(0, Z), (14, [0, 0, 75], 'out'), (18, [0, 0, -20], 'in'), (34, Z, 'inout')])}}, 34, 18)
    def sweep(k): return ({'length': 26, 'tracks': {'body': trk(rot=[(0, Z), (8, [0, 50, 10], 'out'), (12, [0, -60, -10], 'in'), (26, Z, 'inout')]), 'wing_r': trk(rot=[(0, Z), (8, [0, 0, 30], 'out'), (12, [0, 0, -40], 'in'), (26, Z, 'inout')]), 'wing_l': trk(rot=[(0, Z), (8, [0, 0, -30], 'out'), (12, [0, 0, 40], 'in'), (26, Z, 'inout')]), 'tail': trk(rot=[(0, Z), (8, [0, 40, 0]), (12, [0, -60, 0]), (26, Z)])}}, 26, 12)
    t = {'slash': sweep, 'sweep': sweep, 'slam': dive, 'cast': spit, 'shoot': spit, 'throw': spit, 'spin': spin, 'roar': roar, 'charge': dive, 'leap': dive, 'stab': dive}
    return t

# ---------------- BUG (4 legs, shelled) ----------------
def bug(k, c, eye='#ffee66', extras=(), mand=True):
    S = lambda v: round(v * k)
    P = [part('body', [0, S(5), 0], [cube([-S(4), S(3), -S(5)], [S(8), S(5), S(10)], c['body'], c.get('body2'), c.get('pat', 'none')), cube([-S(3.5), S(8), -S(4)], [S(7), S(2), S(8)], c.get('shell', c['body']), c.get('shell2'), 'stripe')]),
         part('head', [0, S(6), -S(5)], [cube([-S(2.5), S(3), -S(9)], [S(5), S(4), S(4)], c['head'], None, None, False, eyes(eye, S(2), 0, S(3), 1, 1))] + ([cube([-S(2.5), S(3), -S(11)], [1, S(1), S(2)], c['mand']), cube([S(1.5), S(3), -S(11)], [1, S(1), S(2)], c['mand'])] if mand else []), 'body')]
    for s, sx in (('r', -1), ('l', 1)):
        for j, z in ((1, -S(3)), (2, S(3))):
            P.append(part(f'leg_{s}{j}', [sx * S(4), S(4), z], [cube([sx * S(4) if sx > 0 else -S(4) - S(5), S(3.5), z - 1], [S(5), 1, 2], c['leg']), cube([sx * S(8) if sx > 0 else -S(8) - 1, 0, z - 1], [1, S(4), 2], c['leg'])], 'body'))
    for par, cb in extras:
        for p_ in P:
            if p_['name'] == par: p_['cubes'].append(cb)
    return P
BUGL = ['leg_r1', 'leg_r2', 'leg_l1', 'leg_l2']
def bug_base(k):
    w = {'leg_r1': trk(rot=[(0, [0, 25, 0]), (6, [0, -25, 0], 'sine'), (12, [0, 25, 0], 'sine')]), 'leg_l2': trk(rot=[(0, [0, 25, 0]), (6, [0, -25, 0], 'sine'), (12, [0, 25, 0], 'sine')]), 'leg_l1': trk(rot=[(0, [0, -25, 0]), (6, [0, 25, 0], 'sine'), (12, [0, -25, 0], 'sine')]), 'leg_r2': trk(rot=[(0, [0, -25, 0]), (6, [0, 25, 0], 'sine'), (12, [0, -25, 0], 'sine')]), 'body': trk(pos=[(0, Z), (3, [0, .5 * k, 0], 'sine'), (6, Z, 'sine'), (9, [0, .5 * k, 0], 'sine'), (12, Z, 'sine')])}
    idle = {'head': trk(rot=[(0, Z), (20, [-8, 6, 0], 'sine'), (40, Z, 'sine')]), 'body': trk(scale=[(0, [1, 1, 1]), (20, [1, 1.04, 1], 'sine'), (40, [1, 1, 1], 'sine')])}
    return {'idle': {'length': 40, 'loop': True, 'tracks': idle}, 'walk': {'length': 12, 'loop': True, 'tracks': w}, 'death': {'length': 26, 'tracks': {'body': trk(rot=[(0, Z), (10, [0, 0, 20], 'out'), (26, [0, 0, 180], 'bounce')], pos=[(26, Z), (26, [0, 1 * k, 0])]), **{l: trk(rot=[(0, Z), (14, [0, 0, 40 if 'l' in l[4] else -40], 'out')]) for l in BUGL}}}}
def bug_table():
    legs_up = lambda a: {l: trk(rot=[(0, Z), (8, [0, 0, a], 'out'), (24, Z, 'inout')]) for l in BUGL}
    def bite(k): return ({'length': 22, 'tracks': {'head': trk(rot=[(0, Z), (7, [-30, 0, 0], 'out'), (10, [26, 0, 0], 'in'), (22, Z, 'inout')], pos=[(7, Z), (10, [0, -k, -4 * k], 'in'), (22, Z, 'inout')]), 'body': trk(rot=[(0, Z), (7, [-18, 0, 0], 'out'), (10, [14, 0, 0], 'in'), (22, Z, 'inout')], pos=[(7, Z), (10, [0, 0, -3 * k], 'in'), (22, Z, 'inout')]), **{l: trk(rot=[(0, Z), (7, [0, 0, 15 if l[4] == 'l' else -15]), (10, Z), (22, Z)]) for l in BUGL}}}, 22, 10)
    def slam(k): return ({'length': 32, 'tracks': {'body': trk(rot=[(0, Z), (12, [-45, 0, 0], 'out'), (16, [20, 0, 0], 'in'), (32, Z, 'inout')], pos=[(0, Z), (12, [0, 3 * k, 3 * k], 'out'), (16, [0, -k, -2 * k], 'in'), (32, Z, 'inout')], scale=[(12, [1, 1, 1]), (16, [1.1, .85, 1.1], 'in'), (32, [1, 1, 1], 'inout')]), 'head': trk(rot=[(12, [-20, 0, 0]), (16, [30, 0, 0]), (32, Z, 'inout')]), 'leg_r1': trk(rot=[(12, [0, 0, 60], 'out'), (16, [0, 0, -20]), (32, Z)]), 'leg_l1': trk(rot=[(12, [0, 0, -60], 'out'), (16, [0, 0, 20]), (32, Z)])}}, 32, 16)
    def spin(k): return ({'length': 34, 'tracks': {'body': trk(rot=[(0, Z), (8, [0, -30, 0], 'out'), (26, [0, 720, 0], 'inout'), (34, [0, 720, 0])]), **legs_up(30)}}, 34, 10)
    def leap(k): return ({'length': 40, 'tracks': {'body': trk(rot=[(0, Z), (8, [18, 0, 0], 'out'), (12, [-25, 0, 0], 'out'), (27, [25, 0, 0], 'in'), (40, Z, 'inout')], pos=[(8, [0, -2 * k, 0]), (12, [0, 5 * k, 0], 'out'), (27, [0, -k, 0], 'in'), (40, Z, 'inout')], scale=[(8, [1.1, .8, 1.1], 'out'), (12, [.9, 1.15, .9], 'out'), (27, [1.1, .85, 1.1], 'in'), (40, [1, 1, 1], 'inout')]), **{l: trk(rot=[(8, [0, 0, -40 if 'r' in l[4] else 40]), (12, Z), (40, Z)]) for l in BUGL}}}, 40, 27)
    def charge(k): return ({'length': 40, 'tracks': {'body': trk(rot=[(0, Z), (10, [-14, 0, 0], 'out'), (14, [14, 0, 0], 'in'), (34, [14, 0, 0]), (40, Z, 'inout')], pos=[(0, Z), (10, [0, -k, 2 * k], 'out'), (14, [0, 0, -2 * k], 'in'), (40, Z, 'inout')]), 'head': trk(rot=[(10, [-12, 0, 0]), (14, [18, 0, 0]), (40, Z)]), **{l: trk(rot=[(14, [0, 30, 0]), (17, [0, -30, 0], 'sine'), (20, [0, 30, 0], 'sine'), (23, [0, -30, 0], 'sine'), (26, [0, 30, 0], 'sine'), (29, [0, -30, 0], 'sine'), (34, [0, 30, 0], 'sine'), (40, Z)]) for l in BUGL}}}, 40, 14)
    def cast(k): return ({'length': 26, 'tracks': {'head': trk(rot=[(0, Z), (10, [-42, 0, 0], 'out'), (13, [18, 0, 0], 'in'), (26, Z, 'inout')], scale=[(10, [1, 1, 1]), (10.1, [1.2, 1.2, 1.2]), (13, [.9, .9, 1.2]), (26, [1, 1, 1], 'inout')]), 'body': trk(rot=[(0, Z), (10, [-14, 0, 0], 'out'), (13, [8, 0, 0], 'in'), (26, Z, 'inout')]), **legs_up(10)}}, 26, 13)
    def roar(k): return ({'length': 34, 'tracks': {'body': trk(rot=[(0, Z), (14, [-30, 0, 0], 'out'), (18, [6, 0, 0], 'in'), (34, Z, 'inout')], scale=[(14, [1, 1, 1]), (18, [1.1, 1.1, 1.1], 'out'), (34, [1, 1, 1], 'inout')]), 'head': trk(rot=[(0, Z), (14, [-30, 0, 0], 'out'), (34, Z, 'inout')]), **legs_up(40)}}, 34, 18)
    return {'slash': bite, 'sweep': bite, 'stab': bite, 'slam': slam, 'spin': spin, 'leap': leap, 'charge': charge, 'cast': cast, 'shoot': cast, 'throw': cast, 'roar': roar}

# ---------------- STATIC (plant/egg/turret/tentacle) ----------------
def static(k, c, n=4, eye='#ffee66', core_size=8, extras=()):
    S = lambda v: round(v * k); cs = S(core_size)
    P = [part('base', [0, 0, 0], [cube([-S(5), 0, -S(5)], [S(10), S(3), S(10)], c['base'], c.get('base2'), 'checker')]),
         part('head', [0, S(3), 0], [cube([-cs / 2, S(3), -cs / 2], [cs, cs, cs], c['core'], c.get('core2'), None, c.get('glow', False), eyes(eye, round(cs * .5), 1, max(2, round(cs * .6)), 2, 2))], 'base')]
    import math
    for i in range(n):
        a = i * 2 * math.pi / n; x = math.cos(a) * cs * .5; z = math.sin(a) * cs * .5
        P.append(part(f't{i+1}', [x, S(3) + cs * .5, z], [cube([x - 1, S(3) + cs * .5, z - 1], [2, S(8), 2], c['tendril'], c.get('tendril2'))], 'head', [0, round(-math.degrees(a)), 0]))
    for par, cb in extras:
        for p_ in P:
            if p_['name'] == par: p_['cubes'].append(cb)
    return P
def static_base(k, n):
    idle = {'head': trk(scale=[(0, [1, 1, 1]), (20, [1.06, .94, 1.06], 'sine'), (40, [1, 1, 1], 'sine')], pos=[(0, Z), (20, [0, k * .6, 0], 'sine'), (40, Z, 'sine')])}
    for i in range(1, n + 1): idle[f't{i}'] = trk(rot=[(0, [10, 0, 0]), (20, [-14, 0, 8 * (-1) ** i], 'sine'), (40, [10, 0, 0], 'sine')])
    return {'idle': {'length': 40, 'loop': True, 'tracks': idle}, 'walk': {'length': 40, 'loop': True, 'tracks': idle}, 'death': {'length': 24, 'tracks': {'head': trk(scale=[(0, [1, 1, 1]), (6, [1.25, 1.25, 1.25], 'out'), (24, [.1, .1, .1], 'in')]), **{f't{i}': trk(rot=[(0, Z), (24, [80, 0, 30 * (-1) ** i], 'out')]) for i in range(1, n + 1)}}}}
def static_table(n):
    T = lambda f: {f't{i}': f(i) for i in range(1, n + 1)}
    def lash(k): return ({'length': 26, 'tracks': {'head': trk(rot=[(0, Z), (8, [-12, 20, 0], 'out'), (12, [14, -20, 0], 'in'), (26, Z, 'inout')]), **T(lambda i: trk(rot=[(0, Z), (8, [-60, 40 * (-1) ** i, 0], 'out'), (12, [70, -40 * (-1) ** i, 0], 'in'), (26, Z, 'inout')]))}}, 26, 12)
    def slam(k): return ({'length': 34, 'tracks': {'head': trk(rot=[(0, Z), (14, [-20, 0, 0], 'out'), (18, [20, 0, 0], 'in'), (34, Z, 'inout')], pos=[(14, [0, 2 * k, 0]), (18, [0, -k, 0]), (34, Z)]), **T(lambda i: trk(rot=[(0, Z), (14, [-150, 0, 0], 'out'), (18, [60, 0, 0], 'in'), (34, Z, 'inout')]))}}, 34, 18)
    def cast(k): return ({'length': 26, 'tracks': {'head': trk(scale=[(0, [1, 1, 1]), (10, [1.3, 1.3, 1.3], 'out'), (13, [.85, .85, 1.2], 'in'), (26, [1, 1, 1], 'inout')], rot=[(0, Z), (10, [-14, 0, 0], 'out'), (13, [8, 0, 0]), (26, Z)]), **T(lambda i: trk(rot=[(0, Z), (10, [-50, 0, 20 * (-1) ** i], 'out'), (26, Z, 'inout')]))}}, 26, 13)
    def roar(k): return ({'length': 34, 'tracks': {'head': trk(scale=[(0, [1, 1, 1]), (14, [1.4, 1.4, 1.4], 'out'), (18, [.9, .9, .9], 'in'), (34, [1, 1, 1], 'inout')]), **T(lambda i: trk(rot=[(0, Z), (14, [-90, 0, 0], 'out'), (34, Z, 'inout')]))}}, 34, 18)
    return {'slash': lash, 'sweep': lash, 'stab': lash, 'slam': slam, 'cast': cast, 'shoot': cast, 'throw': cast, 'roar': roar, 'spin': lash, 'leap': slam, 'charge': slam}
