# The Viltrumite power (`viltrumitepower/`, v0.18.11)

What Viltrumite Blood gives. A Hero-Tier Primary power, key `viltrumite`, Guidebook page under Marvel. A close-range flier: no beams, no gadgets, no
suit, no change to the player's skin, armour stays on (`NOT_LOCKED`).

## Getting it

Thragg gives the Blood to everyone who fought him. Hold it for 2 s (`ViltrumiteBloodItem`). Somebody with a power is warned first; sneaking and using it
again within 10 s goes through. Nothing is used up unless the power is given. `/projecthero power grant viltrumite <player>` works too.

The awakening (8 s, no damage) is an original scene: the blood burns, the heartbeat speeds up, the player is thrown off the ground and catches
themself in the air. The camera shows it from the front and goes back afterwards. Nothing can hurt them during it.

## Moves

| Key | Move | Damage | Cooldown |
|---|---|---|---|
| R | Brutal Combo | 11 / 11 / 13 / 24 | 3 s |
| Shift+R | Punch Rush | 7 x 3, 11 | 7 s |
| G | Grab; carrying: R beats (5), G throws (22), Shift+G slams (30, wave 12). Boss: headbutt 20 | | 8 s |
| Shift+G | Drag | 8 x 3, 14 | 10 s |
| Z | Hammer Fist | 26 | 6 s |
| Shift+Z | Thunderclap | 18 | 9 s |
| X | Dash Strike | 18 | 3 s |
| Shift+X | Flyby | 3 x 8, 14 | 11 s |
| C (hold) | Clash: 70% less from the front, answers a melee hit in the first 0.5 s | 20 | 6 s |
| Shift+C | Skyfall | 70, wave 30 | 75 s |
| V / Shift+V | Relentless (+15% dealt, +25% taken, no healing) / Challenge | | - / 20 s |

**Momentum**: 5 s of flight above 36 b/s fills it; +30% sprint speed and +60% on the next blow when full. **Last Stand**: below 25% health, 8 s, +25%
dealt, 30% less taken, every 90 s. No move breaks a block.

## Next to Superman

| | Viltrumite | Superman |
|---|---|---|
| Health | 36 | 40 |
| Share of a hit taken | 25% | 20% |
| Natural armour | 20 / 8 | 20 / 8 |
| Fist | 13 | 15 |
| Combo, damage a second with its cooldown | 59 in 3.9 s = 15.1 (Relentless 17.4) | 66 in 3.9 s = 16.9 (sun-powered 19.4) |
| Hardest ordinary blow | Slam 30; 50 at most with every bonus (would be 69) | 44 charged, 50.6 sun-powered |
| Ultimate | 70 + 30, 75 s; 100 at most with every bonus (would be 161) | 120, 90 s (never sun-powered: it spends the sun) |
| Flight cruise / sprint / boost (b/s) | 20 / 55 / 75, full Momentum 20 / 71.5 / 97.5 | 20 / 65 / 100 |
| Healing | 2.9 a second after 5 s of calm, 0.25 in a fight | 0.4 always |
| Ranged | none | Heat Vision, Freeze Breath |

Momentum (x1.6), Relentless (x1.15) and Last Stand (x1.25) multiply, x2.3 together, so `VpTable.blow` limits a blow: `SKYFALL_MAX` 100, `BLOW_MAX` 50.
The Skyfall wave gets no Momentum (43 at most).

A boss (300+ health) loses at most 8% of its health to a blow and is never carried or launched. Ordinary Viltrumites (250) can be carried, by this
power's own rule (`VpMoves.canHold`); the shared limit is 200.

## Code

`ViltrumitePower` state, granting, healing, awakening. `VpFlight` flags and Momentum. `VpMoves` the keys, one `Flight` at a time, `Hold`, `THROWN`.
`VpAnim` clip lengths and hit ticks. Client: `VpClips` (keys), `VpPose` (third person, everyone sees it; uses `ShangPose.key` for the straight
limbs), `VpFp` (first person), `VpHud`. Server maps are cleared in `ServerStateReset`.

## Films

`docs/screenshots/v0.18.11/viltrumite_power/`: the awakening, every move in third and first person, and 20-second fights with Anissa and two soldiers (scripted player, netherite armour without a helmet).
Film tools: `scratchpad/ViltrumiteFilmHarness.v01811.java.txt`.

## With the Viltrumite armour

The armour and the Regent's Cuirass are for players without powers (`armor/PowerlessArmour`), so this power takes them off and refuses them. Checked in a real game with the modpack jar (`scratchpad/vp_armour_check_v01811.sh`, 12 steps): drinking the Blood with the set on (also with a full inventory: it drops at your feet), right-click, shift-click, number keys, dragging, log out and in, a save with the set on, losing the power.
