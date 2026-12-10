#!/usr/bin/env python3
"""Compact generator for the remaining mobs: archetype models + per-attack bespoke animations. Writes src/main/resources/ck/mobs/<id>.json.
Run: python3 tools/mobgen.py   (skips ids that already exist unless FORCE=1)"""
import json, os, sys
OUT = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources', 'ck', 'mobs')
R = lambda *a: [round(x) if abs(x - round(x)) < 1e-6 else round(x, 2) for x in a]
def cube(f, s, c, c2=None, pat=None, glow=False, faces=None):
    d = {'from': [round(v) for v in f], 'size': [max(1, round(v)) for v in s], 'color': c}
    if c2: d['color2'] = c2
    if pat: d['pattern'] = pat
    if glow: d['glow'] = True
    if faces: d['faces'] = faces
    return d
def part(name, pivot, cubes, parent=None, rot=None):
    d = {'name': name, 'pivot': [round(v) for v in pivot], 'cubes': cubes}
    if parent: d['parent'] = parent
    if rot: d['rot'] = rot
    return d
def eyes(col, y, x1, x2, w=2, h=1):
    return {'front': [{'x': x1, 'y': y, 'w': w, 'h': h, 'c': col, 'glow': True}, {'x': x2, 'y': y, 'w': w, 'h': h, 'c': col, 'glow': True}]}
def K(*keys): return [[t, v] + ([e] if e else []) for (t, v, *e_) in keys for e in [e_[0] if e_ else None]]
def trk(rot=None, pos=None, scale=None):
    d = {}
    if rot: d['rot'] = K(*rot)
    if pos: d['pos'] = K(*pos)
    if scale: d['scale'] = K(*scale)
    return d
Z = [0, 0, 0]

# ---------------- archetype: BIPED ----------------
def biped(k, c, extras=(), eye='#ffdd55', arm_len=12, hands=None, head_big=1.0):
    S = lambda v: v * k
    h = round(8 * k * head_big)
    P = []
    P.append(part('body', [0, S(12), 0], [cube([-S(4), S(12), -S(2), ], [S(8), S(12), S(4)], c['cloth'], c.get('cloth2'), c.get('pat'))]))
    P.append(part('head', [0, S(24), 0], [cube([-h / 2, S(24), -h / 2], [h, h, h], c['skin'], c.get('skin2'), None, False, eyes(eye, round(h * .45), round(h * .2), round(h * .6), max(1, round(h * .2)))), ], 'body'))
    for side, sx in (('r', -1), ('l', 1)):
        P.append(part('arm_' + side, [sx * S(5), S(22), 0], [cube([sx * S(5) - S(1.5) if sx < 0 else S(3.5), S(22) - S(arm_len) / k * k * 0 - S(arm_len), -S(1.5)], [S(3), S(arm_len), S(3)], c['skin'], c.get('skin2'))], 'body'))
        P.append(part('leg_' + side, [sx * S(2), S(12), 0], [cube([sx * S(2) - S(2), 0, -S(2)], [S(4), S(12), S(4)], c.get('legs', c['cloth2'] or c['cloth']))], None))
    for (par, cb) in extras:
        for p_ in P:
            if p_['name'] == par: p_['cubes'].append(cb)
    return P
BIPED_PARTS = ['body', 'head', 'arm_r', 'arm_l', 'leg_r', 'leg_l']
def biped_base(k):
    return {'idle': {'length': 40, 'loop': True, 'tracks': {'body': trk(pos=[(0, Z), (20, [0, 0.5 * k, 0], 'sine'), (40, Z, 'sine')]), 'arm_r': trk(rot=[(0, Z), (20, [4, 0, 6], 'sine'), (40, Z, 'sine')]), 'arm_l': trk(rot=[(0, Z), (20, [4, 0, -6], 'sine'), (40, Z, 'sine')]), 'head': trk(rot=[(0, Z), (20, [-3, 0, 0], 'sine'), (40, Z, 'sine')])}},
            'walk': {'length': 20, 'loop': True, 'tracks': {'leg_r': trk(rot=[(0, [38, 0, 0]), (10, [-38, 0, 0], 'sine'), (20, [38, 0, 0], 'sine')]), 'leg_l': trk(rot=[(0, [-38, 0, 0]), (10, [38, 0, 0], 'sine'), (20, [-38, 0, 0], 'sine')]), 'arm_r': trk(rot=[(0, [-30, 0, 0]), (10, [30, 0, 0], 'sine'), (20, [-30, 0, 0], 'sine')]), 'arm_l': trk(rot=[(0, [30, 0, 0]), (10, [-30, 0, 0], 'sine'), (20, [30, 0, 0], 'sine')]), 'body': trk(pos=[(0, Z), (5, [0, k * .6, 0], 'sine'), (10, Z, 'sine'), (15, [0, k * .6, 0], 'sine'), (20, Z, 'sine')])}},
            'death': {'length': 30, 'tracks': {'body': trk(rot=[(0, Z), (12, [-20, 0, 0], 'out'), (30, [-90, 0, 0], 'bounce')], pos=[(0, Z), (30, [0, -12 * k, 0], 'in')]), 'head': trk(rot=[(0, Z), (30, [-30, 0, 15], 'out')]), 'arm_r': trk(rot=[(0, Z), (14, [-70, 0, 30], 'out'), (30, [20, 0, 50], 'inout')]), 'arm_l': trk(rot=[(0, Z), (14, [-50, 0, -30], 'out'), (30, [20, 0, -50], 'inout')])}}}

# attack animation builders (biped). each returns (anim, duration, strike_tick)
def A_slash(k):  # overhead chop: coil back, whip down, hold, recover
    return ({'length': 24, 'tracks': {'arm_r': trk(rot=[(0, Z), (8, [-165, 0, 15], 'out'), (11, [-10, 0, -5], 'back'), (14, [-10, 0, -5]), (24, Z, 'inout')]), 'arm_l': trk(rot=[(0, Z), (8, [-40, 0, -25], 'out'), (24, Z, 'inout')]), 'body': trk(rot=[(0, Z), (8, [-14, 8, 0], 'out'), (11, [24, -10, 0], 'in'), (24, Z, 'inout')], pos=[(8, Z), (11, [0, -k, 3 * k], 'in'), (24, Z, 'inout')]), 'head': trk(rot=[(0, Z), (8, [-14, 0, 0], 'out'), (11, [16, 0, 0]), (24, Z, 'inout')]), 'leg_r': trk(rot=[(0, Z), (8, [-12, 0, 0]), (11, [28, 0, 0], 'in'), (24, Z, 'inout')]), 'leg_l': trk(rot=[(0, Z), (8, [14, 0, 0]), (11, [-16, 0, 0]), (24, Z, 'inout')])}}, 24, 11)
def A_sweep(k):  # horizontal wide swing
    return ({'length': 26, 'tracks': {'arm_r': trk(rot=[(0, Z), (8, [-90, 70, 0], 'out'), (12, [-90, -80, 0], 'in'), (15, [-90, -90, 0]), (26, Z, 'inout')]), 'arm_l': trk(rot=[(0, Z), (8, [-60, 40, 0], 'out'), (12, [-60, -40, 0], 'in'), (26, Z, 'inout')]), 'body': trk(rot=[(0, Z), (8, [0, 60, 0], 'out'), (12, [0, -70, 0], 'in'), (15, [0, -70, 0]), (26, Z, 'inout')]), 'head': trk(rot=[(0, Z), (8, [0, -30, 0], 'out'), (12, [0, 35, 0], 'in'), (26, Z, 'inout')])}}, 26, 12)
def A_slam(k):
    return ({'length': 34, 'tracks': {'arm_r': trk(rot=[(0, Z), (12, [-175, 0, 10], 'out'), (16, [-20, 0, 0], 'in'), (20, [-20, 0, 0]), (34, Z, 'inout')]), 'arm_l': trk(rot=[(0, Z), (12, [-175, 0, -10], 'out'), (16, [-20, 0, 0], 'in'), (20, [-20, 0, 0]), (34, Z, 'inout')]), 'body': trk(rot=[(0, Z), (12, [-20, 0, 0], 'out'), (16, [30, 0, 0], 'in'), (20, [28, 0, 0]), (34, Z, 'inout')], pos=[(0, Z), (12, [0, 3 * k, 0], 'out'), (16, [0, -2 * k, 2 * k], 'in'), (34, Z, 'inout')], scale=[(0, [1, 1, 1]), (12, [1.05, .92, 1.05], 'out'), (16, [.95, 1.08, .95], 'in'), (34, [1, 1, 1], 'inout')]), 'head': trk(rot=[(12, [-20, 0, 0], 'out'), (16, [25, 0, 0], 'in'), (34, Z, 'inout')]), 'leg_r': trk(rot=[(0, Z), (12, [-20, 0, 0]), (16, [20, 0, 0]), (34, Z, 'inout')]), 'leg_l': trk(rot=[(0, Z), (12, [-20, 0, 0]), (16, [20, 0, 0]), (34, Z, 'inout')])}}, 34, 16)
def A_stab(k):
    return ({'length': 22, 'tracks': {'arm_r': trk(rot=[(0, Z), (7, [-70, 15, 0], 'out'), (10, [-92, 0, 0], 'expo_out'), (14, [-92, 0, 0]), (22, Z, 'inout')], pos=[(7, Z), (10, [0, 0, -5 * k], 'expo_out'), (14, [0, 0, -5 * k]), (22, Z, 'inout')]), 'arm_l': trk(rot=[(0, Z), (7, [-30, 0, -30], 'out'), (22, Z, 'inout')]), 'body': trk(rot=[(0, Z), (7, [-8, 20, 0], 'out'), (10, [14, -20, 0], 'in'), (22, Z, 'inout')], pos=[(7, Z), (10, [0, 0, -3 * k], 'in'), (22, Z, 'inout')]), 'leg_r': trk(rot=[(0, Z), (7, [18, 0, 0]), (10, [-30, 0, 0]), (22, Z, 'inout')]), 'leg_l': trk(rot=[(0, Z), (7, [-14, 0, 0]), (10, [24, 0, 0]), (22, Z, 'inout')])}}, 22, 10)
def A_cast(k):  # both arms gather then thrust, head tilts back
    return ({'length': 28, 'tracks': {'arm_r': trk(rot=[(0, Z), (10, [-120, 0, 40], 'out'), (14, [-90, 0, 0], 'back'), (20, [-90, 0, 0]), (28, Z, 'inout')]), 'arm_l': trk(rot=[(0, Z), (10, [-120, 0, -40], 'out'), (14, [-90, 0, 0], 'back'), (20, [-90, 0, 0]), (28, Z, 'inout')]), 'body': trk(rot=[(0, Z), (10, [-16, 0, 0], 'out'), (14, [8, 0, 0], 'in'), (28, Z, 'inout')], pos=[(0, Z), (10, [0, 2 * k, 0], 'out'), (28, Z, 'inout')]), 'head': trk(rot=[(0, Z), (10, [-25, 0, 0], 'out'), (14, [10, 0, 0], 'in'), (28, Z, 'inout')])}}, 28, 14)
def A_shoot(k):  # one-arm aim, recoil
    return ({'length': 22, 'tracks': {'arm_r': trk(rot=[(0, Z), (6, [-85, -8, 0], 'out'), (10, [-100, -8, 0], 'expo_out'), (14, [-85, -8, 0], 'out'), (22, Z, 'inout')]), 'arm_l': trk(rot=[(0, Z), (6, [-70, 25, 0], 'out'), (22, Z, 'inout')]), 'body': trk(rot=[(0, Z), (6, [0, 18, 0], 'out'), (10, [-6, 18, 0], 'in'), (22, Z, 'inout')], pos=[(10, Z), (11, [0, 0, 2 * k], 'out'), (22, Z, 'inout')]), 'head': trk(rot=[(0, Z), (6, [0, -18, 0], 'out'), (22, Z, 'inout')])}}, 22, 10)
def A_leap(k):
    return ({'length': 40, 'tracks': {'body': trk(rot=[(0, Z), (8, [22, 0, 0], 'out'), (12, [-25, 0, 0], 'out'), (24, [30, 0, 0], 'in'), (28, [14, 0, 0]), (40, Z, 'inout')], pos=[(0, Z), (8, [0, -4 * k, 0], 'out'), (12, [0, 6 * k, -2 * k], 'out'), (24, [0, 2 * k, 0]), (27, [0, -3 * k, 0], 'in'), (40, Z, 'inout')], scale=[(0, [1, 1, 1]), (8, [1.08, .8, 1.08], 'out'), (12, [.92, 1.15, .92], 'out'), (27, [1.1, .8, 1.1], 'in'), (40, [1, 1, 1], 'inout')]), 'leg_r': trk(rot=[(0, Z), (8, [-50, 0, 0], 'out'), (12, [30, 0, 0], 'out'), (27, [-40, 0, 0]), (40, Z, 'inout')]), 'leg_l': trk(rot=[(0, Z), (8, [-50, 0, 0], 'out'), (12, [30, 0, 0], 'out'), (27, [-40, 0, 0]), (40, Z, 'inout')]), 'arm_r': trk(rot=[(0, Z), (8, [40, 0, 20], 'out'), (12, [-150, 0, 25], 'out'), (27, [-40, 0, 5], 'in'), (40, Z, 'inout')]), 'arm_l': trk(rot=[(0, Z), (8, [40, 0, -20], 'out'), (12, [-150, 0, -25], 'out'), (27, [-40, 0, -5], 'in'), (40, Z, 'inout')])}}, 40, 27)
def A_charge(k):
    return ({'length': 40, 'tracks': {'body': trk(rot=[(0, Z), (10, [-16, 0, 0], 'out'), (14, [32, 0, 0], 'in'), (34, [32, 0, 0]), (40, Z, 'inout')], pos=[(0, Z), (10, [0, -k, 2 * k], 'out'), (14, [0, -2 * k, -2 * k], 'in'), (34, [0, -2 * k, -2 * k]), (40, Z, 'inout')]), 'head': trk(rot=[(0, Z), (10, [-20, 0, 0], 'out'), (14, [20, 0, 0], 'in'), (40, Z, 'inout')]), 'arm_r': trk(rot=[(0, Z), (10, [30, 0, 40], 'out'), (14, [-95, 0, 8], 'in'), (34, [-95, 0, 8]), (40, Z, 'inout')]), 'arm_l': trk(rot=[(0, Z), (10, [30, 0, -40], 'out'), (14, [-95, 0, -8], 'in'), (34, [-95, 0, -8]), (40, Z, 'inout')]), 'leg_r': trk(rot=[(0, [0, 0, 0]), (14, [50, 0, 0]), (18, [-50, 0, 0], 'sine'), (22, [50, 0, 0], 'sine'), (26, [-50, 0, 0], 'sine'), (30, [50, 0, 0], 'sine'), (34, [-50, 0, 0], 'sine'), (40, Z, 'inout')]), 'leg_l': trk(rot=[(0, [0, 0, 0]), (14, [-50, 0, 0]), (18, [50, 0, 0], 'sine'), (22, [-50, 0, 0], 'sine'), (26, [50, 0, 0], 'sine'), (30, [-50, 0, 0], 'sine'), (34, [50, 0, 0], 'sine'), (40, Z, 'inout')])}}, 40, 14)
def A_spin(k):
    return ({'length': 36, 'tracks': {'body': trk(rot=[(0, Z), (8, [0, -40, 0], 'out'), (28, [0, 720, 0], 'inout'), (36, [0, 720, 0], 'out')], pos=[(8, Z), (10, [0, 1.5 * k, 0]), (28, [0, 1.5 * k, 0]), (36, Z, 'inout')]), 'arm_r': trk(rot=[(0, Z), (8, [-90, 0, 80], 'out'), (28, [-90, 0, 80]), (36, Z, 'inout')]), 'arm_l': trk(rot=[(0, Z), (8, [-90, 0, -80], 'out'), (28, [-90, 0, -80]), (36, Z, 'inout')]), 'leg_r': trk(rot=[(8, Z), (12, [-25, 0, 20]), (28, [-25, 0, 20]), (36, Z, 'inout')]), 'leg_l': trk(rot=[(8, Z), (12, [-25, 0, -20]), (28, [-25, 0, -20]), (36, Z, 'inout')])}}, 36, 10)
def A_roar(k):
    return ({'length': 36, 'tracks': {'body': trk(rot=[(0, Z), (14, [-28, 0, 0], 'out'), (18, [10, 0, 0], 'in'), (30, [6, 0, 0]), (36, Z, 'inout')], scale=[(0, [1, 1, 1]), (14, [1.1, 1.1, 1.1], 'out'), (18, [.96, .96, .96], 'in'), (36, [1, 1, 1], 'inout')]), 'head': trk(rot=[(0, Z), (14, [-45, 0, 0], 'out'), (18, [15, 0, 0], 'in'), (30, [15, 0, 0]), (36, Z, 'inout')]), 'arm_r': trk(rot=[(0, Z), (14, [-40, 0, 80], 'out'), (18, [-20, 0, 55], 'in'), (36, Z, 'inout')]), 'arm_l': trk(rot=[(0, Z), (14, [-40, 0, -80], 'out'), (18, [-20, 0, -55], 'in'), (36, Z, 'inout')])}}, 36, 18)
def A_throw(k):
    return ({'length': 24, 'tracks': {'arm_r': trk(rot=[(0, Z), (8, [-150, 0, 30], 'out'), (11, [-30, 0, -5], 'expo_out'), (14, [-30, 0, -5]), (24, Z, 'inout')]), 'body': trk(rot=[(0, Z), (8, [-12, 35, 0], 'out'), (11, [14, -30, 0], 'in'), (24, Z, 'inout')]), 'arm_l': trk(rot=[(0, Z), (8, [-60, 0, -40], 'out'), (24, Z, 'inout')]), 'head': trk(rot=[(0, Z), (8, [0, -20, 0]), (11, [8, 15, 0]), (24, Z, 'inout')])}}, 24, 11)
BIP = {'slash': A_slash, 'sweep': A_sweep, 'slam': A_slam, 'stab': A_stab, 'cast': A_cast, 'shoot': A_shoot, 'leap': A_leap, 'charge': A_charge, 'spin': A_spin, 'roar': A_roar, 'throw': A_throw}

# ---------------- attack event builders ----------------
def tele_circle(t, r, col='#ff3322'): return [{'from': max(0, t - 8), 'to': t - 1, 'every': 2, 'do': 'telegraph', 'shape': 'circle', 'radius': r, 'color': col}]
def tele_cone(t, r, arc, col='#ff3322'): return [{'from': max(0, t - 6), 'to': t - 1, 'every': 2, 'do': 'telegraph', 'shape': 'cone', 'radius': r, 'arc': arc, 'color': col}]
def fx(p):  # hit-extras
    d = {}
    for kk in ('effect', 'dur', 'amp', 'fire', 'kb', 'kb_up', 'effects'):
        if kk in p: d[kk] = p[kk]
    return d
def E(kind, t, p):
    dm = p.get('dmg', 1.0); col = p.get('color', '#ff5533'); rng = p.get('range', 2.6); P = p.get('particle', 'minecraft:crit')
    if kind == 'slash': return tele_cone(t, rng, 80) + [dict({'t': t, 'do': 'melee', 'range': rng, 'arc': 90, 'dmg': dm, 'kb': .6, 'particle': P, 'n': 8, 'hit_sound': 'minecraft:entity.player.attack_sweep'}, **fx(p)), {'t': t - 1, 'do': 'move', 'dir': 'facing', 'speed': .35}]
    if kind == 'sweep': return tele_cone(t, rng, 200) + [dict({'t': t, 'do': 'melee', 'range': rng, 'arc': 200, 'dmg': dm, 'kb': .8, 'particle': 'minecraft:sweep_attack', 'n': 1, 'hit_sound': 'minecraft:entity.player.attack_sweep'}, **fx(p))]
    if kind == 'stab': return tele_cone(t, rng, 30) + [dict({'t': t, 'do': 'line', 'length': rng, 'width': 1.1, 'dmg': dm, 'kb': .5, 'particle': P, 'step': .5}, **fx(p)), {'t': t - 1, 'do': 'move', 'dir': 'facing', 'speed': .4}]
    if kind == 'slam': r = p.get('radius', 3.5); return tele_circle(t, r) + [dict({'t': t, 'do': 'aoe', 'radius': r, 'dmg': dm, 'kb': .9, 'kb_up': .5, 'particle': 'minecraft:poof', 'n': 28, 'sound': 'minecraft:entity.generic.explode', 'vol': .6}, **fx(p)), {'t': t, 'do': 'particles', 'particle': 'minecraft:explosion', 'ahead': 1.5, 'n': 1}]
    if kind == 'spin': return [{'from': t, 'to': t + 16, 'every': 4, 'do': 'melee', 'range': rng, 'arc': 360, 'dmg': dm * .7, 'rehit': True, 'kb': .5, 'particle': 'minecraft:sweep_attack', 'n': 1}] if not p else [dict({'from': t, 'to': t + 16, 'every': 4, 'do': 'melee', 'range': rng, 'arc': 360, 'dmg': dm * .7, 'rehit': True, 'kb': .5, 'particle': 'minecraft:sweep_attack', 'n': 1}, **fx(p))]
    if kind in ('cast', 'shoot', 'throw'):
        if p.get('no_proj'): return []
        pr = {'t': t, 'do': 'projectile', 'count': p.get('count', 1), 'spread': p.get('spread', 12), 'speed': p.get('speed', .9), 'aim': 'target', 'dmg': dm, 'color': col, 'style': p.get('style', 'orb'), 'size': p.get('size', .4), 'life': 50, 'trail': p.get('trail', 'dust'), 'py': p.get('py', 1.4), 'sound': p.get('sound', 'minecraft:entity.blaze.shoot')}
        pr.update(fx(p))
        if 'on_hit' in p: pr['on_hit'] = p['on_hit']
        if p.get('homing'): pr['homing'] = p['homing']
        if p.get('lob'): pr.update({'lob': True, 'flight': 22, 'gravity': .04})
        ev = [pr]
        for extra in p.get('burst', []): ev.append(dict(pr, t=t + extra))
        return ev
    if kind == 'leap': return [{'t': 12, 'do': 'move', 'leap_to_target': True, 'flight': 15}, {'t': 25, 'do': 'aoe', 'radius': p.get('radius', 3), 'dmg': dm, 'kb': .9, 'kb_up': .5, 'particle': 'minecraft:poof', 'n': 20}] + tele_circle(12, p.get('radius', 3))
    if kind == 'charge': return [{'from': 4, 'to': 13, 'every': 3, 'do': 'telegraph', 'shape': 'line', 'length': 9, 'width': 2, 'color': '#ff3322'}, {'from': 14, 'to': 33, 'every': 1, 'do': 'move', 'dir': 'facing', 'speed': .75, 'hit': True, 'hit_r': .9, 'dmg': dm, 'kb': 1.0, 'kb_up': .35, 'rehit': False}, {'from': 14, 'to': 33, 'every': 4, 'do': 'particles', 'particle': 'minecraft:poof', 'n': 4}]
    if kind == 'roar': return [{'t': 18, 'do': 'aoe', 'radius': p.get('radius', 7), 'dmg': dm * .3, 'kb': 1.2, 'kb_up': .3, 'particle': 'minecraft:cloud', 'n': 36, 'sound': p.get('sound', 'minecraft:entity.ravager.roar'), 'effect': 'minecraft:slowness', 'dur': 60, 'amp': 0}] + p.get('extra', [])
    if kind == 'summon': return [{'t': 14, 'do': 'summon', 'mob': p['mob'], 'count': p.get('count', 2), 'radius': 3, 'max_alive': p.get('max', 6), 'lifetime': p.get('life', 900)}, {'t': 14, 'do': 'particles', 'particle': 'minecraft:witch', 'n': 20, 'spread': 1.5}]
    raise KeyError(kind)

def atk_biped(k, spec):
    out = []; anims = {}
    for sp in spec:
        kind, name = sp[0], sp[1]; p = dict(sp[2]) if len(sp) > 2 else {}
        base = p.pop('anim', 'roar' if kind == 'summon' else kind)
        an, dur, strike = BIP[base](k)
        if kind in ('summon', 'roar'): pass
        evs = E(kind, strike if kind != 'summon' else 14, p) if kind not in ('leap', 'charge') else E(kind, strike, p)
        if kind == 'summon': an, dur, strike = BIP['roar'](k)
        evs = evs + p.get('more', [])
        anims[name] = an
        a = {'id': name, 'anim': name, 'duration': dur, 'cooldown': p.get('cd', 60), 'min_range': p.get('min', 0), 'max_range': p.get('max', {'slash': 3, 'sweep': 3.2, 'stab': 4, 'slam': 4.5, 'spin': 3.4, 'cast': 16, 'shoot': 18, 'throw': 14, 'leap': 12, 'charge': 14, 'roar': 12, 'summon': 14}[kind]), 'weight': p.get('w', 3), 'events': evs}
        if kind in ('leap', 'charge', 'spin'): a['stop_move'] = False
        for kk in ('phase_min', 'phase_max', 'on_phase', 'hp_below', 'need_los'):
            if kk in p: a[kk] = p[kk]
        if kind == 'charge': a['face_until'] = 13
        if kind == 'leap': a['face_until'] = 11
        out.append(a)
    return out, anims

def mob_biped(id, en, ja, k, colors, attacks, hp, dmg, speed=.25, extras=(), eye='#ffdd55', boss=False, spawn=None, drops=(), cat='normal', phase=(), wiki='', sounds=None, xp=None, **kw):
    parts = biped(k, colors, extras, eye)
    atk, an = atk_biped(k, attacks)
    anims = biped_base(k); anims.update(an)
    if boss: anims['spawn'] = {'length': 40, 'tracks': {'body': trk(scale=[(0, [.2, .2, .2]), (30, [1.1, 1.1, 1.1], 'out'), (40, [1, 1, 1], 'inout')])}}
    d = {'name_en': en, 'name_ja': ja, 'category': 'boss' if boss else cat, 'movement': kw.pop('movement', 'ground'), 'wiki': wiki, 'health': hp, 'damage': dmg, 'speed': speed, 'width': round(.35 * k * 1.4, 2), 'height': round(32 * k / 16 * 1.02, 2), 'boss': boss, 'xp': xp or (200 if boss else 6 + hp // 8), 'armor': kw.pop('armor', 0), 'model': {'head': 'head', 'parts': parts}, 'anims': anims, 'attacks': atk, 'drops': list(drops), 'sounds': sounds or {'hurt': 'minecraft:entity.zombie.hurt', 'death': 'minecraft:entity.zombie.death'}}
    if phase: d['phase_hp'] = list(phase)
    if spawn: d['spawn'] = spawn
    if boss: d['no_knockback'] = True; d['follow_range'] = 48
    d.update(kw)
    return d

def write(id, d):
    p = os.path.join(OUT, id + '.json')
    if os.path.exists(p) and not os.environ.get('FORCE'): return False
    json.dump(d, open(p, 'w', encoding='utf-8'), ensure_ascii=False, separators=(',', ':')); return True
