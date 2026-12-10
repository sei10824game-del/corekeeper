import json, os
OUT = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources', 'ck', 'weapons')
T = [('copper', 'Copper', '銅の', '#c9794a', '#f0b080', 1, 4.0), ('tin', 'Tin', 'スズの', '#b8c4d0', '#f0f8ff', 1, 4.5), ('iron', 'Iron', '鉄の', '#a0a8b4', '#e8eef4', 2, 5.5), ('scarlet', 'Scarlet', '緋色の', '#d83a3a', '#ff9a8a', 3, 7.0), ('octarine', 'Octarine', 'オクタリンの', '#5a7ae8', '#b8c8ff', 4, 8.5), ('galaxite', 'Galaxite', 'ギャラクサイトの', '#9a5ae0', '#d8b0ff', 5, 10.0), ('solarite', 'Solarite', 'ソラライトの', '#f0c040', '#fff0a0', 6, 12.0)]
RAR = ['common', 'common', 'common', 'uncommon', 'rare', 'rare', 'epic']
def w(id, d):
    if os.path.exists(os.path.join(OUT, id + '.json')) and not os.environ.get('FORCE'): return
    json.dump(d, open(os.path.join(OUT, id + '.json'), 'w', encoding='utf-8'), ensure_ascii=False, separators=(',', ':'))
def pal(c, hi, gem='#44aaff', grip='#6b4a2b'): return [c, hi, grip, '#d4a017', gem]
def proj(t, color, dm, **x): return dict({'t': t, 'do': 'projectile', 'aim': 'look', 'dmg': dm, 'color': color, 'style': 'orb', 'life': 40, 'speed': 1.3, 'py': 1.5, 'trail': 'dust', 'sound': 'minecraft:entity.blaze.shoot'}, **x)
for i, (tid, en, ja, c, hi, tier, dmg) in enumerate(T):
    r = RAR[i]
    # SPEARS: long reach thrust, right-click = piercing lunge
    w(f'{tid}_spear', {'name_en': f'{en} Spear', 'name_ja': f'{ja}ヤリ', 'kind': 'spear', 'rarity': r, 'damage': dmg - .5, 'speed': 1.3, 'reach': 1.5, 'durability': 250 + 120 * tier, 'palette': pal(c, hi),
        'desc_en': 'Long reach thrust. Right-click: lunging pierce.', 'desc_ja': 'リーチの長い突き。右クリックで突進突き。', 'use_cooldown': 50,
        'swing_events': [{'t': 0, 'do': 'particles', 'particle': 'minecraft:crit', 'at': 'self', 'ahead': 2.5, 'dy': 1.2, 'n': 3, 'spread': .1}],
        'use_events': [{'t': 0, 'do': 'move', 'dir': 'facing', 'speed': .9, 'hit': False}, {'t': 2, 'do': 'line', 'length': 4.5, 'width': 1.2, 'dmg': 1.4, 'kb': .6, 'particle': 'minecraft:crit', 'step': .5}, {'t': 3, 'do': 'sound', 'id': 'minecraft:item.trident.throw'}]})
    # WHIPS
    if i >= 1 and i != 6:
        w(f'{tid}_whip', {'name_en': f'{en} Whip', 'name_ja': f'{ja}ムチ', 'kind': 'whip', 'rarity': r, 'damage': dmg - 1.5, 'speed': 1.7, 'reach': 2.5, 'durability': 220 + 100 * tier, 'palette': pal(c, hi, '#aa6633', '#4a3020'),
            'desc_en': 'Wide-reaching lash. Right-click: cracking sweep.', 'desc_ja': '広範囲を打つムチ。右クリックで薙ぎ払い。', 'use_cooldown': 45,
            'swing_events': [{'t': 1, 'do': 'particles', 'particle': 'minecraft:sweep_attack', 'at': 'self', 'ahead': 2.5, 'dy': 1.1, 'n': 1}],
            'use_events': [{'from': 0, 'to': 6, 'every': 2, 'do': 'melee', 'range': 5, 'arc': 220, 'dmg': .8, 'kb': .6, 'particle': 'minecraft:crit', 'n': 4, 'rehit': True}, {'t': 0, 'do': 'sound', 'id': 'minecraft:entity.player.attack_sweep'}]})
    # SCYTHES
    if i in (2, 3, 4, 5):
        w(f'{tid}_scythe', {'name_en': f'{en} Scythe', 'name_ja': f'{ja}大鎌', 'kind': 'scythe', 'rarity': r, 'damage': dmg + .5, 'speed': 1.1, 'reach': 1.0, 'durability': 300 + 120 * tier, 'palette': pal(c, hi, '#88ffaa'),
            'desc_en': 'Sweeping reaper. Right-click: whirling reap.', 'desc_ja': '広く刈り取る大鎌。右クリックで回転斬り。', 'use_cooldown': 60,
            'hit_events': [{'t': 0, 'do': 'aoe', 'at': 'target', 'radius': 2.2, 'dmg': .4, 'kb': .3, 'particle': 'minecraft:crit', 'n': 8}],
            'use_events': [{'from': 0, 'to': 12, 'every': 3, 'do': 'melee', 'range': 4, 'arc': 360, 'dmg': .9, 'rehit': True, 'kb': .5, 'particle': 'minecraft:sweep_attack', 'n': 1}]})
    # WANDS (magic bolt)
    if i != 0:
        col = ['#ffd060', '#c8e0ff', '#ff5a4a', '#6a8aff', '#c080ff', '#ffe060'][i - 1]
        w(f'{tid}_wand', {'name_en': f'{en} Wand', 'name_ja': f'{ja}ワンド', 'kind': 'wand', 'rarity': r, 'damage': dmg - 2, 'speed': 2.0, 'durability': 200 + 90 * tier, 'palette': pal('#6b4a2b', hi, col),
            'desc_en': 'Fires a magic bolt.', 'desc_ja': '魔法の弾を放つ。', 'use_cooldown': 14,
            'use_events': [proj(0, col, 1.6 + tier * .1, speed=1.5, trail='minecraft:end_rod', style='bolt', size=.3)]})
    # STAFFS (heavy magic: burst or area)
    if i in (2, 3, 4, 5):
        col = ['#ff8a3a', '#ff4a8a', '#5a8aff', '#b060ff'][i - 2]
        w(f'{tid}_staff', {'name_en': f'{en} Staff', 'name_ja': f'{ja}ステッフ', 'kind': 'staff', 'rarity': r, 'damage': dmg - 1, 'speed': 1.3, 'durability': 260 + 100 * tier, 'palette': pal('#6b4a2b', hi, col),
            'desc_en': 'Casts an exploding orb.', 'desc_ja': '爆発する魔弾を放つ。', 'use_cooldown': 36,
            'use_events': [proj(0, col, 1.3, speed=1.0, size=.6, on_hit=[{'do': 'aoe', 'radius': 3, 'dmg': 1.4, 'kb': .8, 'particle': 'minecraft:explosion', 'n': 3}])]})
    # TOMES
    if i in (3, 4, 5, 6):
        col = ['#ff5a5a', '#5a8aff', '#c080ff', '#ffe060'][i - 3]
        w(f'{tid}_tome', {'name_en': f'{en} Tome', 'name_ja': f'{ja}魔導書', 'kind': 'tome', 'rarity': r, 'damage': dmg - 2, 'speed': 1.5, 'durability': 240 + 90 * tier, 'palette': pal('#4a2a5a', hi, col, '#4a2a5a'),
            'desc_en': 'Casts a fan of seeking runes.', 'desc_ja': '追尾するルーンを扇状に放つ。', 'use_cooldown': 40,
            'use_events': [proj(0, col, .9, count=3 + tier // 3, spread=14, homing=.08, speed=1.0, style='shard', size=.3)]})
# SUMMONS
for id, en, ja, mob, col in [('larva_staff', 'Larva Staff', 'ラーバのステッフ', 'corekeeper:larva', '#d9c28a'), ('slime_staff', 'Slime Staff', 'スライムのステッフ', 'corekeeper:orange_slime', '#ff9a3a'), ('caveling_staff', 'Caveling Staff', 'ケイブリングのステッフ', 'corekeeper:caveling', '#a98b64'), ('void_staff', 'Void Staff', 'ヴォイドのステッフ', 'corekeeper:void_larva', '#aa44ff'), ('scarab_staff', 'Scarab Staff', 'スカラベのステッフ', 'corekeeper:gold_scarab', '#ffd84a')]:
    w(id, {'name_en': en, 'name_ja': ja, 'kind': 'staff', 'rarity': 'rare', 'damage': 4, 'speed': 1.6, 'durability': 400, 'palette': pal('#6b4a2b', '#ffffff', col),
           'desc_en': 'Summons allies that fight for you for a while.', 'desc_ja': '一定時間味方を召喚する。', 'use_cooldown': 100,
           'use_events': [{'t': 0, 'do': 'summon', 'mob': mob, 'count': 2, 'radius': 2, 'max_alive': 4, 'lifetime': 1200}, {'t': 0, 'do': 'particles', 'particle': 'minecraft:witch', 'n': 20, 'spread': 1.2, 'at': 'self', 'ahead': 1.5}]})
# SWORD gaps
for tid, en, ja, c, hi, tier, dmg in T:
    pass
print('weapons ok')
