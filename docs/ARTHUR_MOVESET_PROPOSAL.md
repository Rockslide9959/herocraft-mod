# Arthur Pendragon: moveset proposal (v0.18.5, APPROVED 2026-12-11 and BUILT; see ARTHUR_PENDRAGON_DESIGN.md for the final numbers)

Stage 2 of finishing Arthur. The user approved it as written (with the seal milestones) and asked for the new Excalibur look; the open
questions went with the recommended answers: right click is guard/parry, Giant-Slayer strips Resistance and Absorption, no Avalon.

House rules: **H** selects the power and toggles the form (never an ability), **no N** (v0.18.7: the user gave N to the uniform on / off), **X = movement**, **V = utility/mode**,
**R/G/Z/C (+Shift) = attacks**, **left click = the sword combo**. Every move needs the form. Numbers are starting points for the
Rebalance pass. Seals, Resolve, mana, Excalibur the item and the passives work as they do now (`docs/ARTHUR_PENDRAGON_DESIGN.md`).

Lore sources: TYPE-MOON wiki (Arthur Pendragon, Artoria Pendragon). His skills: Magic Resistance A, Riding B, Mana Burst A, which
FGO upgrades to Sign of the Red Dragon; Instinct A ("essentially predicting the future"), upgraded to Dazzling Journey EX; Giant
Beast Hunt A, upgraded to Holy Swordsman (Planet) A+; Charisma B. Noble Phantasms: Excalibur Proto (13 Seals, needs 7 to say its
name) and Invisible Air. Rhongomyniad is Artoria's lance, already in his kit and kept.

## The moves

| Key | Move | What it does | Damage / cost / cooldown (rough) | Lore |
|---|---|---|---|---|
| Left click (Excalibur in hand) | **Knight's Combo** | A 4-hit chain: a wide cut, a return cut, a rising cut, then a lunging thrust that knocks back. Sprinting into the first hit makes it a 3-block lunge. Keep clicking in rhythm; a missed beat restarts the chain. | 9 / 9 / 11 / 15 (+2 each with Invisible Air, +1 reach). Free. | His swordsmanship; Invisible Air hides the blade's length |
| Right click, hold | **Knight's Guard** | Raises the blade: 60% off hits from the front, and he slows to a walk. | Free; breaks after taking 30 damage, then 3 s before it can rise again | Swordsmanship |
| Right click, tap just before a hit | **Instinct Parry** | The hit is cancelled and he answers with a riposte, plus a 1 s stagger. Works on projectiles too (he cuts them out of the air). | 16 riposte. 10 mana. 0.25 s window, 4 s cooldown | Instinct A: "predicting the future" |
| R | **Strike Air** | Releases the wind round the blade as a 10-block hammer of air: 14 and a huge shove. The wind is spent for 10 s, so Invisible Air drops. Without Invisible Air it is a weaker gust. | 14 (gust 8). 20 mana, 8 s | Invisible Air / Strike Air |
| Shift+R | **Wind Blade** (new) | Swings a crescent of compressed air that flies 18 blocks, cutting through everything on its line. Holds up to 2 charges. | 10 per target. 12 mana, 5 s per charge | Invisible Air used as a weapon; the sword's ranged light |
| G | **Mana Burst Smash** | On the ground: a mana-thrown leap, then a slam where he lands. In the air: slams straight down. 4-block shockwave and a knock-up. | 14. 25 mana, 10 s | Mana Burst |
| Shift+G | **Giant-Slayer** (new) | 0.8 s overhead wind-up as light runs up the blade, then one cleaving blow in a 3-block line. Double damage to bosses and big creatures; strips Resistance and Absorption from what it hits. | 24 (48 to giants). 30 mana, 18 s | Giant Beast Hunt, upgraded to Holy Swordsman (Planet) |
| Z | **Rhongomyniad** | 0.75 s charge, then the Holy Lance: a held pillar of white light (2 s) that pierces its line and ends in a pillar of light. 24 blocks long outside a big fight, 40 in one. BeamClash. | 5 + 0.8 per Seal, every 0.25 s; the pillar 10 + 1 per Seal. 35 mana, 25 s | Rhongomyniad |
| Shift+Z | **Excalibur** | Needs 7+ Seals. 1.5 s raising the sword, then the golden beam, held for 3 s, 64 blocks. **Full Release** at 13 Seals: 96 blocks, wider, +25%. BeamClash. | 6 + 1.5 per Seal per hit. 60 mana, 60 s | Excalibur Proto, 13 Seals |
| C | **Sign of the Red Dragon** | A 1 s flood of dragon mana (slowed, red-gold swirl), then one decisive strike on the target he looks at within 6 blocks (or a wave ahead). In a big fight it breaks one more Seal. | 30 + 3 per Seal. 50 mana, 45 s | Sign of the Red Dragon (Mana Burst upgrade) |
| Shift+C | **Mana Burst** | A mana explosion round him (5 blocks, knockback), then 8 s of Speed II, Haste II and +30% to his moves. | 10. 30 mana, 20 s | Mana Burst A |
| X | **Mana Burst Thrust** | An 8-block mana dash with the blade forward, hitting everything he passes. On a mount, the mount dashes. | 8. 15 mana, 3 s | Mana Burst, Riding |
| Shift+X | **Dazzling Journey** | A shining leap forward and up, gliding with a gold trail. While airborne, Instinct is always on (the next projectile is dodged), and the landing within 4 s crashes for damage in 3 blocks. | 10 on landing. 20 mana, 8 s | Dazzling Journey EX (Instinct upgrade) |
| V | **Invisible Air** | The wind sheath on or off: the blade is hidden, +2 damage and +1 reach on sword moves. | Free | Invisible Air |
| Shift+V | **Charisma: Rally** | Squadmates and friendly players within 16 blocks get Strength I, Resistance I and Regeneration I for 15 s; he gets Regeneration I. | 25 mana, 40 s | Charisma B |

## The 13 Seals: milestones (the user picked this on 2026-12-11)

How the seals open and close stays the same: only in big fights, Seal I at the start, Resolve opens the rest one by one, Red Dragon
breaks one more, and they close one a second 30 s after the fight. New: the open-seal count also upgrades the rest of the kit as it
climbs (the HUD pips flash at each milestone and a line says what it unlocked):

| Open seals | Milestone | Effect |
|---|---|---|
| 3 | **Blade of Light** | The Knight's Combo leaves a gold light trail and hits +15% |
| 5 | **Gale** | Wind Blade gets a 3rd charge, and Strike Air's cone grows to 13 blocks |
| 7 | **Excalibur** | Excalibur (Shift+Z) can fire (as now); his armour starts to glow faintly |
| 10 | **Holy Swordsman** | Giant-Slayer also releases a wave of light 10 blocks ahead (half its damage); the Instinct Parry window doubles |
| 13 | **Full Release** | A Full Release state while all 13 stay open: the armour glows gold, every move does +20%, mana refills twice as fast, and Excalibur is the Full Release (as now) |

These stack on the moves' existing per-seal scaling (Rhongomyniad, Excalibur, Red Dragon), which is unchanged.

## Passives (unchanged)

40 health; 15% off every hit (the mana-woven armour); **Magic Resistance** (50% off magic, harmful effects wear off twice as fast);
**Riding** (mount buffs, +25% from the saddle); **Gigantic Beast Hunt** (+35% to bosses and big creatures); **Instinct** (a warning
when a projectile comes at him, and a free sidestep every 12 s).

## What changes from the current kit

| Was | Becomes | Why |
|---|---|---|
| R: Excalibur Slash, a 3-hit combo on a key | **Left click: Knight's Combo**, 4 hits with a sprint lunge | You asked for the combo on left click; R is free for an attack |
| G: Instinct Counter, a 0.6 s stance on a key | **Right click: Knight's Guard (hold) / Instinct Parry (tap)** | Blocking and parrying belong on the sword's own button; G is free |
| Shift+R: Strike Air | **R: Strike Air** | Moves up to plain R, his signature wind move |
| Shift+G: Mana Burst Smash | **G: Mana Burst Smash** | Moves up to plain G |
| (none) | **Shift+R: Wind Blade** | A ranged option between the combo and the beams |
| (none) | **Shift+G: Giant-Slayer** | Gives Holy Swordsman / Gigantic Beast Hunt an active move for boss fights |
| Shift+X: Dazzling Journey | Same key, plus Instinct always on while airborne | Matches the FGO upgrade from Instinct |
| Z, Shift+Z, C, Shift+C, X, V, Shift+V | Unchanged | They work and they fit |
| The 13 Seals only power Excalibur, Rhongomyniad, Red Dragon | **Seal milestones at 3 / 5 / 7 / 10 / 13** upgrade the rest of the kit | The user picked milestones |

## Questions for the user

1. Right click as **guard/parry**, which replaces the separate G stance: OK? (The alternative is to keep Instinct Counter on G
   and leave right click alone.)
2. **Giant-Slayer** strips Resistance and Absorption from what it hits. Keep that, or make it plain damage?
3. Should anything be added for **Avalon** (Artoria's sheath, an automatic death save)? It's hers in the lore, not his, so I left
   it out.
