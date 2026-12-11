# Core Keeper Mobs & Weapons — data schema (Forge 1.20.1)

Everything is data. **Mobs** = `src/main/resources/ck/mobs/<id>.json`, **weapons** = `src/main/resources/ck/weapons/<id>.json`.
`<id>` = lowercase_snake_case file name (this becomes `corekeeper:<id>`). Never edit Java; if you need a behaviour the event vocabulary lacks, approximate with existing events and append a line to `tools/requests.md`.

Tools (run from repo root, they are fast; do NOT run gradle, other agents share the tree):
- `python3 tools/validate.py <id> ...`  schema/reference check (must print `0 errors` for your files)
- `python3 tools/preview.py <mob_id> <anim|all> [t0,t1,..]` renders a contact sheet to `/tmp/ckprev/<mob>_<anim>.png`; **open it with the Read tool and LOOK at it**. Iterate until windup / strike / recovery clearly read. Use `all` to see every attack anim.
- `python3 tools/gen_assets.py` regenerates lang / item textures (weapons) — run after adding weapons, then view `src/main/resources/assets/corekeeper/textures/item/<id>.png`.

## Fidelity rules (the user's hard requirements)
1. Research the REAL Core Keeper enemy/weapon (Core Keeper Wiki on fandom: core-keeper.fandom.com, wiki.gg, Steam guides…). Reproduce **every** attack/ability/phase/passive of the original, its behaviour (burrowing, summoning, projectile patterns, charge, telegraphs, shields…), its role, rough size, colours/look, drops, home biome, relative strength. Put what you learned in the `wiki` field (short notes).
2. Models must be **original blocky designs** built from boxes that read as the creature (silhouette, colours, glowing eyes/crystals via `glow`). Do not reproduce sprites; build 3D equivalents.
3. **Every attack gets its own bespoke animation** (`anim`), never a generic arm swing: anticipation (wind-up, body coils, parts pull back, 4–10 ticks), strike (fast, with overshoot easing `back`/`out`), hold/impact (1–3 ticks freeze), recovery (slow `inout`). Use secondary motion (tail, head, jaw, legs, cloak, crystals follow-through with delayed keys), squash/stretch via `scale`, whole-body `pos` hops/lunges. Walk and idle must be alive (breathing/bobbing, leg cycles, wing flaps). Add `death` (20–40 ticks, collapse/shrink/explode apart) and for bosses `spawn` anim too.
4. Attack timeline events must match the animation: the damage tick = the strike keyframe of the anim. Use `telegraph` before heavy hits (like the game's red warning areas).

## Coordinates (model)
Authoring space is **Y-up, feet at y=0, 16 px = 1 block, front = −Z, entity's right side = −X** (same as Blockbench/vanilla). `from` = cube min corner (absolute, in px), `size` = [x,y,z] px (use integers ≥1 for crisp textures). `pivot` = rotation origin of the part (absolute px). Child parts (`parent`) move/rotate with the parent. Sibling limbs: use mirror by writing both sides (x negative = right).
Rotation values (degrees) follow vanilla: `rot x` positive tips the top **backwards**/limb swings back, negative = limb raised forward/up (zombie arms ≈ −90); `y` turns left(+)/right(−); `z` rolls.
Hitbox = `width`,`height` (blocks, NOT scaled by model; `scale` multiplies both model and hitbox, keep `scale` 1 and author at real size). Reference: zombie = 6 wide×12… i.e. a 1.8-block creature ≈ 29 px tall. Bosses may be 3–8 blocks tall (50–130 px).
≤ 120 cubes per mob. Part named by `model.head` (default `"head"`) automatically looks at the player.

## Mob JSON
```json
{
 "name_en":"Larva","name_ja":"ラーバ","category":"normal|elite|miniboss|boss","movement":"ground|fly|hover|swim",
 "wiki":"short research notes", 
 "health":24,"armor":0,"damage":4,"speed":0.22,"knockback_resist":0,"follow_range":32,
 "width":1.0,"height":0.7,"boss":false,"fire_immune":false,"no_knockback":false,"water_breathing":false,
 "neutral":false,"docile":false,   // neutral = attacks only after being hurt; docile = never targets (category "passive", no attacks)
 "xp":5,"global_cooldown":10,"hover_height":0,"keep_distance":[min,max],
 "phase_hp":[0.66,0.33],
 "model":{"head":"head","parts":[PART...]},
 "anims":{"idle":ANIM,"walk":ANIM,"death":ANIM,"spawn":ANIM,"<attack anim>":ANIM},
 "attacks":[ATTACK...],
 "passive":[ {"every":40,"do":"aoe",...} ],            // always-on events every N ticks (auras, regen, summons)
 "on_death":[events],  "on_spawn":[],
 "drops":[{"item":"minecraft:string","min":0,"max":2,"chance":1.0}],
 "spawn":{"biomes":"#minecraft:is_overworld","weight":10,"min":1,"max":3,"place":"ground|fly|water","any_light":false,"min_y":-64,"max_y":320},   // omit for bosses / summon-only
 "sounds":{"hurt":"minecraft:...","death":"...","ambient":"..."},
 "egg_bg":"#rrggbb","egg_fg":"#rrggbb"
}
```
Balance (Minecraft scale, player 20 HP; `damage` is the base for all `dmg` multipliers): early cave mobs 16–40 HP, dmg 3–5; mid 60–140 HP, dmg 5–8; late 160–400 HP, dmg 8–14; elite/miniboss 200–500; bosses 600–3000 HP (set `boss:true`, dmg 8–16, `phase_hp` thresholds, `armor` 4–15). `speed` 0.2 slow … 0.3 fast (zombie 0.23). Fliers: `movement:"fly"` (free 3D), `"hover"` (fly but keeps `hover_height` above target), `"swim"`.
Biome tags allowed: `#minecraft:is_overworld,is_nether,is_end,is_ocean,is_deep_ocean,is_river,is_beach,is_mountain,is_badlands,is_forest,is_jungle,is_taiga,is_savanna,is_hill`, `#forge:is_desert,is_swamp,is_snowy,is_dry,is_wet,is_cold,is_underground`; or a list of ids like `["minecraft:lush_caves","minecraft:dripstone_caves"]`. Map Core Keeper biomes sensibly (Dirt/Clay caves→ overworld caves, Forest of Yore/Nature→lush caves/forest, Azeos' Wilderness→ mountain/taiga, Sunken Sea→ocean, Desert of Beginnings→desert, Molten Quarry→ nether, Shimmering Frontier→ end/crystal). Only regular mobs spawn naturally; bosses: no `spawn` (spawn egg only).

### PART
`{"name":"body","parent":null,"pivot":[0,12,0],"rot":[0,0,0],"cubes":[CUBE...]}` — a part with only children may have a 1×1×1 cube (or none).
### CUBE
`{"from":[-4,12,-2],"size":[8,12,4],"color":"#7a4a2a","color2":"#5a3418","pattern":"none|stripe|spots|gradient|checker|scales","inflate":0,"glow":false,"faces":{"front":[{"x":1,"y":1,"w":2,"h":1,"c":"#ffe080","glow":true}], "back":[], "left":[], "right":[], "top":[], "bottom":[]}}`
Face rect coords are pixels inside that face (front = the −Z face, x grows toward the entity's left). Use `faces` for eyes, mouths, teeth, crystals, runes, stitches, markings; `glow` cubes/rects render fullbright. Texture is auto-painted with shading + noise; give cubes distinct `color`/`color2`/`pattern` so shells, flesh, metal, moss, bone look different.
### ANIM
`{"length":22,"loop":false,"blend":3,"tracks":{"<part>":{"rot":[[tick,[x,y,z],"ease"],...],"pos":[...px...],"scale":[...multiplier...]}}}`
Keyframe = `[tick,[x,y,z],ease]`; ease applies to the segment *arriving* at that key. Eases: `linear,in,out,inout,sine,quint_out,expo_out,back,bounce,elastic,step`. `idle`/`walk` are additive on top of the base pose and loop (walk cycle = one stride cycle; `loop:true`). Attack/death/spawn anims **override** the listed parts (blend in/out over `blend` ticks) — so list every part you want posed during the attack; unlisted parts keep idle/walk motion. `pos` is in px, Y-up (+y raises the part).
### ATTACK
```json
{"id":"slam","anim":"slam","duration":30,"cooldown":80,"min_range":0,"max_range":6,"weight":3,
 "phase_min":0,"phase_max":99,"hp_below":1.0,"hp_above":0,"on_phase":-1,"need_los":false,"stop_move":true,"face_until":10,
 "events":[ EVENT... ]}
```
The mob picks randomly (by `weight`) among attacks whose cooldown is 0, range fits (distance edge-to-edge), phase/hp fit. `on_phase:N` = forced interrupt attack the moment phase N starts (roar/transform/summon). `duration` ≥ anim length. `stop_move:false` for attacks that move (use `move` events). The mob faces the target until `face_until` tick (default = first event tick), then the direction is locked (so dodging works).
### EVENTS (shared by mob attacks, passive, on_death, weapons, projectiles, zones)
Any event may carry `"chance":0.0-1.0`. Timing: `"t":N` (once at tick N) or `"from":a,"to":b,"every":k`. Position: `"at":"self|target|locked"` (locked = target position when the attack began), `"ahead":blocks` forward, `"side":blocks` right, `"dy":blocks`. Damage: `"dmg":x` = multiplier of the mob's `damage` (weapon: of weapon damage) or `"dmg_abs":hp`; `"kb":0.4,"kb_up":0.2` knockback; `"effect":"minecraft:poison","dur":100,"amp":0` (or `"effects":[{...}]`); `"fire":secs`; `"rehit":true` (bypass i-frames for multi-hit spins); `"heal_pct":0.5` (lifesteal of dealt dmg).
| do | params |
|---|---|
| `melee` | `range`,`arc`(deg, 360=all around),`height`,`max_targets`, hit params, `particle`+`n`+`color`+`spread`, `hit_sound` |
| `aoe` | `radius`,`inner`(ring hole),`height`, hit params, `particle`(ring),`n`,`sound` |
| `line` | `length`,`width`,`aim`(toward target), hit params, `particle`,`step` (beam / charge path / sweeping laser) |
| `projectile` | `count`,`spread`(deg between shots),`speed`,`aim`(`target|facing|look|up|down|ring|random|sky_target`),`lob`+`flight`+`gravity` (arc onto target),`homing`(0-1),`gravity`,`drag`,`life`,`pierce`,`bounce`,`size`,`color`,`style`(`orb|shard|bolt|arrow|blob|none`),`trail`(particle id),`py`(spawn height),`inaccuracy`,`rot`,`spin`(ring patterns),`area`/`height` for `sky_target` rain, hit params for direct hit, `on_hit`:[events at impact, e.g. aoe/zone/summon], `on_tick`:[events while flying], `sound` |
| `move` | `dir`(`facing|target|away|left|right|up`),`speed`,`vy`,`leap_to_target`+`flight` (jump onto target), `hit`+`hit_r` (damaging dash) + hit params, `stop_on_hit` (end the lunge once it lands a hit); use in sequences (`from..to`) for charges/lunges |
| `teleport` | `to`(`behind_target|near_target|random|target`),`dist`,`particle` |
| `summon` | `mob`(`corekeeper:id` or vanilla id),`count`,`radius`,`max_alive`,`lifetime`(ticks) |
| `zone` | `radius`,`dur`,`delay`(arming time, shows telegraph ring),`every`,`color`,`visual`(`ring|fill|none`),`events`:[events run at the zone each interval, e.g. `{"do":"aoe","dmg":0.4,"effect":"minecraft:poison"}`] — poison pools, fire patches, delayed spikes |
| `effect_self` | `effect`,`dur`,`amp` (buff: speed, resistance…) |
| `heal` `invuln` `burrow` | `amount` / `ticks` / `on:true|false` (burrowed mobs are invisible+invulnerable and dig-particles; use `move` events to travel underground, then `burrow on:false` + `aoe` to erupt) |
| `particles` | `particle`(`minecraft:id` or `dust`+`color`+`psize`),`n`,`spread`,`spread_y`,`pspeed`, position params |
| `telegraph` | `shape`(`circle|cone|line`),`radius`,`arc`,`length`,`width`,`color` — draw each tick with `from/to` before a heavy hit |
| `sound` | `id`,`vol`,`pitch`,position params |
| `explode` `lightning` `pull` `launch` `face` `set_target_here` | explosion (`power`,no block damage) / bolt+aoe at `at` / suck victims toward `at` (`radius`,`strength`) / knock victims up (`vy`) / re-aim at target now / re-lock target position |

Compose richer behaviour from these: e.g. a spin = `melee arc:360` every 4 ticks over `from:8,to:36`; a charge = `telegraph` then `move speed:1.2 hit:true` every tick; a burrow ambush = `burrow on:true`, `move dir:target` for 40 ticks, `burrow on:false`, `aoe` + `launch`; a laser = `telegraph line` for 20 ticks then `line` hits every 2 ticks while the `face` event re-aims; a bullet-hell ring = `projectile aim:ring count:12 spin:15` every 6 ticks.
Particles/sounds: pick vanilla ids that fit (sculk, soul_fire_flame, spore_blossom_air, dust with color, explosion, sweep_attack, crit, flame, lava, poof, witch, electric_spark, glow, squid_ink, cloud, ...). Colour projectiles/pools to match the creature.

## Weapon JSON
```json
{"name_en":"Copper Sword","name_ja":"銅の剣","kind":"sword","look":"straight|broad|curved|serrated|crystal|double|trident","rarity":"common|uncommon|rare|epic",
 "damage":5,"speed":1.8,"reach":0,"durability":300,"enchantability":10,"use_cooldown":20,
 "palette":["blade","highlight","grip","guard","gem"],           // 5 hex colours -> drives the 16x16 sprite
 "desc_en":"...","desc_ja":"...","wiki":"research notes",
 "swing_events":[...],   // run on every (charged) left-click swing, incl. misses
 "hit_events":[...],     // run when the weapon damages an entity (ctx.target = victim)
 "use_events":[...]      // run on right-click (cooldown = use_cooldown ticks): specials, shots, casts, summons
}
```
`kind`: sword dagger cleaver katana rapier claw axe hatchet hammer mace spear bow longbow crossbow gun blaster cannon wand staff scepter tome whip scythe sickle boomerang chakram shield gauntlet fist. `damage` = vanilla attack damage shown on the item (wood 4, stone 5, iron 6, diamond 7, netherite 8; late-game CK weapons up to 16); `speed` = attacks/sec (sword 1.6, axe 1.0, dagger 2.4+). `reach` extra blocks (spear 1.5, whip 2.5, scythe 1). `dmg` multipliers inside weapon events are relative to weapon `damage`. For ranged/magic weapons put the shot in `use_events` (right-click), and give a left-click `swing_events` flourish or melee bash; projectiles use `aim:"look"`. Reproduce the REAL weapon's signature mechanics (e.g. piercing thrust, boomerang return = projectile with `bounce`/homing back, chain lightning, ricochet, burning DoT, lifesteal, summons with `lifetime`, charged shots via multi-tick timelines). Weapons execute server-side as timelines from the holder (multi-tick events allowed).
