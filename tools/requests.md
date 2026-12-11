- [weapons/heavy melee] Event param `"chance":0.0-1.0` (run the event only with that probability). Needed for CK on-hit procs: knockback chance (anchor_axe, *_club), Pandorium Axe random condition (pick 1 of 4 at 12.5% each), crit chance. Currently approximated as always-on, weaker effects.
- [weapons/heavy melee] Hold-to-charge right-click (release fires `use_events` scaled by charge time) for Wide Slash (axes) / Hazard Trail (clubs, 2/4/6 segments by 0.5/1.0/1.5 s). Currently a fixed full-charge timeline after click.
- [slimes] `slippery` status effect (Blue Slime hit = 6 s ice-like sliding movement); approximated with extra knockback.
- [king_slime] terrain: break non-indestructible blocks in path + fill pits/liquids; leash to spawn point (return & regen 15%/5 s if target >25 blocks away); aggro radius 6 at full HP / 20 when hurt.
- [crystal_snail] follow a fixed tunnel track and break walls on it; shell mined by pickaxe regrows (approximated with slow self-heal).

Done: `"neutral":true` (fight back only after being hurt), `"docile":true` (never targets), move `"stop_on_hit":true` (ends the lunge on hit; used by all slime leaps).
