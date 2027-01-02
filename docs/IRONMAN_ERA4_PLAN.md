# Iron Man Era IV: Nanotech, Mk XVI to Mk XX (approved 2026-12-27)

> **2026-12-28: the Mk XVI is no longer a nanotech suit.** It is real plates with integrity and has its own moves: `docs/EXTREMIS_PLAN.md`. What this page says about the Mk XVI is history; `EraFour.nano(id)` is the four suits that are made of nanites, `EraFour.is(id)` all five.

## The user's words (these win)
- "I want to add more iron man armours but the last 5 suits should all be nanotechnology, what should the last 5 suits be? I want them to jave issues tho in the beginning, the first few armours should be fully nanotech snd like run out of nanites faster bc of this and rhe next armours should use like energy shields instead of fully nanite shields so that it uses less nanites, build and idea and a system for this please"
- "These suits should be S tier so make them have 80% damage shrug please"
- "Yes, plan the moves", then, to the move list below: "Yes, build them"

Everything else here is the coordinator's proposal that the user said yes to. Numbers are untested: tune them in test fights and list what changed.

## The nanite system
One Nanites bar in place of integrity. The whole suit and its weapons are made of it.
- Forming something BORROWS nanites (a blade about 80, a shield about 150); they come back when it folds away. "Uses" in the tables = gone for good.
- Hits destroy nanites. A nanite shield loses about 1 per damage blocked; what was in a shield that breaks is lost.
- The suit patches its own holes while it has nanites to spare.
- Below 60%: the biggest weapons won't form. Below 30%: arms and legs go bare (visible). 0%: only the chest unit and one repulsor hand are left.
- Refill: slowly by itself out of combat, faster on a Suit Platform, at once with a Nanite Canister, crafted from the existing Nanite Sample (dropped in the Ultron event).
- An empty suit is never lost: it stays in its unit and regrows.

| Suit | Nanites | Shield | Empty after a hard fight of about | Shrug cost | Suit-up |
|---|---|---|---|---|---|
| XVI Extremis | 1000 | all nanites | 1.5 min | 1 nanite per 2 damage stopped | about 4 s |
| XVII Bleeding Edge | 1200 | all nanites | 2.5 min | 1 per 2 | in between |
| XVIII Endo-Sym | 1400 | half nanites, half energy | 4 min | 1 per 3 | in between |
| XIX Model Prime | 1400 | energy | 6 min | 1 per 4 | in between |
| XX Godkiller | 1600 | energy | 8 min | 1 per 4 | about 1.5 s |

Early suits run out of nanites, later ones have to watch their energy (an empty reactor drops shields and blades).

## Armour and Resistance (2026-12-28, replaces the 80% shrug)
User: "remove its resistance and stuff and do what I say here. they all have diamond level armour ... mark 13, 14, 16, 17, 18 and 19 should have res 3 (60% damage shrug). Mark 20 should have res 4 (80% damage shrug)".
Diamond armour (3/8/6/3, toughness 2 a piece, no knockback resistance) and Resistance III with the whole suit on, IV in the Mk XX. All suits: `ironman/suit/SuitDefence`, the one table.
What is stopped costs nanites (one stops 2.2 / 2.6 / 2.6 / 3.5 / 4). Below 30% nanites, or while the Mk XVIII's Swarm is out: one level less; below 30% the legs and boots give no armour either. At 0%: nothing.
One player's own level (an upgrade): `SuitDefence.change`.

## The five
- XVI Extremis, the prototype. Wastes nanites on everything.
- XVII Bleeding Edge, the walking arsenal. Hits hardest but empties itself doing it.
- XVIII Endo-Sym, a living suit (redone 2026-12-31, see its own part below). Lost nanites still crawl back.
- XIX Model Prime, the smart one. Energy shield and blades; nanites only make the suit. Reshapes itself for water, space, fire, stealth.
- XX Godkiller, the final suit. Its shield stores what it blocks and fires it back; absorbs lightning. Huge power use, hardest to craft.

All live in a chest unit like the Mk XII's (`NanoUnit`). Each needs the suit before it to craft. No Sentry Mode, so no C call, no Legion squad, no House Party, no sending to friends or pets.

## Keys the same on all five
R repulsor, hold R charged, Shift+R barrage of 10, Z arm rocket, Shift+Z Unibeam, V use weapon, Shift+hold V weapon wheel, hold C Reactor Overload.
H exactly as now: tap = helmet, hold = fold into the chest; with no suit on, tap = grow back. No new H or N abilities.

| Mk | R | Hold R | Shift+R | Z | Unibeam per 0.5 s |
|---|---|---|---|---|---|
| XIV now | 20 | 22 x2 | 13 x10 | 23 | 20 |
| XVI | 22 | 24 x2 | 14 x10 | 25 | 22 |
| XVII, XVIII | 24 | 26 x2 | 15 x10 | 27 | 24 |
| XIX | 26 | 28 x2 | 16 x10 | 29 | 26 |
| XX | 28 | 30 x2 | 17 x10 | 32 | 28 |

(S) = special move.

### XVI Extremis
| Key | Move | Damage |
|---|---|---|
| G | Nano Blade: the arm becomes a blade | 30 |
| Shift+G | Battering Ram: both arms join into a ram, big knockback, uses 20 | 40 |
| X | Nano Boosters: 16-block dash | 20 |
| Shift+X | Grapple Line: pulls you to a wall, or an enemy to you | 10 |
| C (S) | Extremis Surge: heals 6 hearts, then faster and 25% stronger for 8 s, uses 200 | - |
| Shift+C | Nanite Spikes out of the ground around you, uses 40 | 28 |
| V | Nano Shield (stops 150), Foot Clamps (nothing can move you) | - |

### XVII Bleeding Edge
| Key | Move | Damage |
|---|---|---|
| G | Twin Hammers | 36 |
| Shift+G (S) | Full Arsenal: every weapon fires for 4 s, uses 350 | about 130 in all |
| X | Wing Blades: fly 18 blocks through enemies | 26 |
| Shift+X | Booster Pack: double flight speed for 4 s | - |
| C | Shoulder Cannons: two exploding shots | 30 each |
| Shift+C | Impaler: long lance that breaks shields | 44 |
| V | Nano Shield (stops 200), Razor Darts 6 x5, Chain Whip 24 | |

Added for 0.18.11 (user: "they need more attacking moves and also more weapons in the weapon wheel"; `BleedingEdgeArsenal`, the held keys in `EraFourHold`). None breaks blocks:

| Key | Move | Damage | Cooldown | Energy | Nanites lent |
|---|---|---|---|---|---|
| Hold G | Giant Gloves: left, right, uppercut that throws | 14, 14, 30 | 7 s | 24 | 180 |
| Hold Z | Missile Rack: ten seeking missiles from both shoulders | 7 each, 3 next to it | 10 s | 26 | 120 |
| V | Arm Cannon: hold to charge (1.5 s) | 14 to 44, 40% round it | 5 s | 20 | 100 |
| V | Gatling Arms: held, 5 s at most | 3, ten a second | 4 s | 7 a second | 80 |
| V | Energy Sword: a cut (5 blocks) whose edge flies 14 blocks on | 26 + 14 | 3.5 s | 14 | 60 |
| V | Taser Lines: stuns 2 s, jumps to three more | 12, then 7 | 8 s | 16 | 40 |
| V | Saw Discs: out 14 blocks and back | 9 each way, two discs | 5.5 s | 14 | 60 |
| V | Rail Lance: through a line of 48 blocks and raised shields | 42 | 10 s | 30 | 150, needs 60% |
| V | Sonic Cannon: cone of 12 blocks, throws back, slows | 18 | 7 s | 18 | 80 |

### XVIII Endo-Sym, the living suit (redone 2026-12-31, "Build it")
**Made** at the Workbench as one 6-minute job (`FabricatorRecipes.oneJob`): blueprint, filled Symbiote Vial (empty one back), AI Core, 8 Nanite Samples. The item `endo_sym_suit` flows out of the bench and stands beside its maker (`EndoSymItem`, `EndoSymSuit.born`). Who has built one and lost it: 2 Nanite Samples, 1 Stark Circuit, 16 iron. Old four-piece suits stay valid and become the living suit when they come off.

**Alive** (`ironman/endosym`): not worn, it is one attachment (`ENDO_SYM_HOME`: pieces, dimension, place) and a body (`EndoSymEntity`) wherever that place is loaded, so it can't be lost or doubled. Always callable from the suit menu, no Micro-Repeaters, no platform. It flies as liquid metal (`EndoSymPath`), goes thin through soft blocks, doors, fences and gaps, breaks and opens nothing, seeps through walls after 3 s without a way. Catches a falling owner. Dead owner: it stands where they fell, 25% worse (`SuitAfterDeath`).
**Home, to a mate, from anywhere** (v0.18.12, user): `callFrom` fetches it off a platform or out of a container in any dimension (`offRack`, `StorageCall.takeWhole`), with no gear and no charge. `sendHome` flies the body to a platform (`dock`) and `rack`s it: until that tick the attachment stays the truth, so nothing is lost if the flight breaks off; out of sight it is racked at once. `give` flies it to a squad mate (`to`), and `given` turns it into an ordinary lent `mark_18` sentry round them (`IronManSentryEntity.flowedOnto`); off them `backFrom` makes it the living suit again. Worn: it flows off first, `NEXT` says what then. Never to somebody with Extremis (they would lose it), never to pets.
**Look**: suit-up 3.6 s, off 3.0 s, half that in a fight: pixels on one texture per player (`EndoFlow`), only the tendrils are models. Each client works it out itself from contact point, start and seed (`EndoSymClip`). No glint. Folding helmet = open hood in its own colours (`EndoHood`). Lights blue when calm, red in a fight (`EndoTint`).
**Always**: mends 0.4% a second (0.8% with Extremis), sonic booms, fire, EMPs and jamming do nothing. **Weak**: 14 or more on the chest reactor from the front shorts it 2.5 s, at most every 20 s.
**Spare metal** 0 to 100 (`ENDO_SYM_METAL`): starts at 40 and never fills by itself. Iron ingot 8, a kill 6, 5% of the damage dealt to hostile targets (2 a hit at most), Living Jaws 12 (20 from armour or machines), what Tune In stops. The HUD row shows each gain for a moment, in green ("+8").

| Key | Move | Numbers |
|---|---|---|
| R, hold R | Repulsor Blast, Double Repulsor | as before |
| Shift+R | Repulsor Threads | up to 6 enemies, 14 blocks, held 3 s, 12 each |
| G | Rocket Elbow | 30 through armour |
| Hold G | Living Jaws (v0.18.12, was Claw Frenzy) | 10 blocks: bite 24, drag, rip 21 through armour, 12 beside it; +12 metal +50 nanites, 20 and 90 from armour or a machine; 9 s, a miss 1.5 s |
| Shift+G | Inside Out | 40 from within, machines 80, 12 round it |
| X, Shift+X | Slipstream, Splash Step | 18, 24 |
| Z, hold Z | Shoulder Rockets, Arm Tasers | 6 x (8 + 4); 4 every 5 ticks on 3 enemies, 4 s |
| Shift+Z | Unibeam | as before |
| C, hold C | Tune In, Reactor Overload | stops 70% of the last kind of energy that hit it |
| Shift+C | Liquid Spikes | 34 |
| V wheel | Hybrid Shield, Living Shell, Silver Double, Hulkbuster Form, Cannon Arms, Liquid Lash, Living Blade, Tendril Grab, Smother, Liquid Hammer | `EndoSymMoves`, `EndoSymArsenal` |

**Hulkbuster Form** (`EndoSymBuster`, model from `scratchpad/v01811/endo_sym/gen_buster.js`): needs 35 spare metal and uses 2.2 a second, 1.5 times as big, fists +9, reach +1.5, 20% slower, cooldown 30 s after it ends. R stays, G is a slam for 36. The player's body is never drawn in it. Weaker than the Mk X and XV on purpose.

### XIX Model Prime
| Key | Move | Damage |
|---|---|---|
| G | Energy Blades: three-hit combo | 20, 20, 34 |
| Shift+G (S) | Prime Strike: changes with the form | about 60 |
| X | Phase Dash: 14 blocks, two charges | 22 |
| Shift+X | Skyhook: shoot up, then dive down | 36 |
| C | Shield Throw: bounces between 5 enemies | 30 |
| Shift+C | Light Cage: holds an enemy 3 s, then bursts | 32 |
| V | Energy Shield (stops 300), Forms: Water, Space, Fire, Stealth | - |

Added for 0.18.11 (user: "they need more attacking moves and also more weapons in the weapon wheel"; `ModelPrimeArsenal`, the held keys in `EraFourHold`). None breaks blocks:

| Key | Move | Damage | Cooldown | Energy | Nanites lent |
|---|---|---|---|---|---|
| Hold G | Hulkbuster Fists: two slams, circle of 5 blocks in front | 22, 36 | 8.5 s | 26 | 180 |
| Hold Z | Gun Arm: eight heavy pulse shots | 9 each, 4 next to it | 9.5 s | 24 | 100 |
| V | Hulkbuster Form: punches 80% harder, 25% slower on foot | - | 0.5 s | 8 a second | - |
| V | Pulse Bolts: two, stronger the further they fly | 8 to 24 each | 4.5 s | 14 | 40 |
| V | Energy Lance: a line of 7 blocks, through raised shields | 40 | 6 s | 18 | 80 |
| V | Light Bow: hold to draw (1 s), a full shot goes through a line, half the force each time | 12 to 38 | 3.5 s | 14 | 40 |
| V | Tri-Beam: held, 3 s at most, each hand can take its own enemy | 2.5 x3, four times a second | 11 s | 16 a second | - |
Changes form by itself where it needs to; the wheel picks one by hand.

### XX Godkiller
| Key | Move | Damage |
|---|---|---|
| G | Titan Fist: a giant energy fist | 48 |
| Shift+G (S) | Godkiller Beam: fires back what the shield stored | 60 to 200 |
| X | Warp Step: teleport 24 blocks | - |
| Shift+X | Meteor Dive: crash down on a wide area | 50 |
| C | Energy Greatsword: a sweep that sends a wave forward | 44 |
| Shift+C | Judgement: five lightning strikes, stronger after absorbing lightning | 36 each |
| V | Godshield (stops 400, stores half), Gravity Anchor (pins an enemy, only slows bosses) | - |

Added for 0.18.11 (user: "they need more attacking moves and also more weapons in the weapon wheel"; `GodkillerArsenal`, the held keys in `EraFourHold`). None breaks blocks:

| Key | Move | Damage | Cooldown | Energy | Nanites lent |
|---|---|---|---|---|---|
| Hold G | Celestial Stomp: a giant leg of energy, circle of 6 blocks | 48 | 13 s | 44 | 200 |
| Hold Z | Eight Reactors: one shot after the other at up to eight enemies | 14 each | 14 s | 44 | 160 |
| V | Orbital Cannon: a mark, 2 s later a beam from Mars, circle of 5 blocks | 70 | 35 s | 80 | - |
| V | Giant Hands: copy his punches for 10 s, 7 blocks | 9 a punch | 30 s | 40 | 150 meanwhile |
| V | Star Lance: thrown through a line of 48 blocks | 48 | 9.5 s | 34 | 120 |
| V | Gravity Crush: circle of 4 blocks, 2 s | 11 x3, 18 | 14 s | 36 | - |
| V | Chain Lightning: jumps to six more, 15% weaker each time | 30 | 8.5 s | 32 | - |
| V | Shock Ring: 12 blocks round him | 28 | 10 s | 30 | - |
| V | Meteor Rain: seven meteors round one spot | 22, 16 next to it | 31 s | 70 | 200, needs 60% |
| V | Reactor Overdrive: 8 s of 40% more damage, then energy comes back at a third for 12 s | - | 35 s | 40 | - |

Promised to the user: apart from the arm rocket, which already breaks blocks, none of these moves breaks blocks.

## Looks
The Mk XIV already wears the Bleeding Edge skin (PlanetMinecraft "Iron Man, Model 37"), so the XVII gets a different one. The user was told: "If you have skins you like for any of the five, send them, otherwise I'll look for some and show you first." They have sent none so far.

## Order
1. Nanite system and the XVI, playable in the modpack before the rest. 2. XVII to XX, one at a time, each copied when done. 3. Skins as picked by the user, balance, films.

## As built (v0.18.11)
Code: `ironman/suit/EraFour` (numbers per suit), `ironman/nanite/Nanites` (the pool, borrowing, what a hit costs in one place), `nanite/EraFourUnit` (chest unit), `nanite/NaniteForm` (what is formed, synced),
`ironman/ability/era1/EraFour*` (one class a suit, `EraFourCommon` for what they share); client `ironman/nanite/*`. Tests: `IronManNanitesGameTests` (the system, on the Mk XVII), `IronManExtremisGameTests` (the Mk XVI), `IronManEraFourMovesGameTests` (Mk XVII to XX).
Chosen while building, not asked:
- Suit-up **and** suit-down seconds 3.5 / 2.5 / 2.0 / 1.5 / 1.0 (half that in a fight or falling); reactor 2400 / 2600 / 2800 / 3000 / 3600; melee 10 / 11 / 11 / 12 / 13; armour of the Mk XIV on all five.
- The Mk XVI wastes 1.5 nanites a second in a fight. A nanite never "stops" more than there are nanites: an empty suit stops nothing.
- Full Arsenal: up to 4 enemies, 16 volleys of 8. Shoulder Cannons: 30 on what they hit, 15 around it, no blocks broken.
- Below 60% these don't form: the special weapons marked "big" in the code (Impaler and the like).
- Lightning can't hurt the Mk XX: it gives 400 energy, 40 to the Godshield's store, and Judgement hits half as hard again.
- The Workbench cost rises with every suit; each piece also needs Nanite Samples (1 to 3).
Measured in the game (90 s each; a script stood in the fight using a move every second and never dodged; the wearer was healed, only the suit counts):

| Suit | Plan | Three Viltrumite soldiers | Thragg |
|---|---|---|---|
| XVI | 1.5 min | 65 to 75 s | 65 to 70 s |
| XVII | 2.5 min | 19% left after 90 s (about 1 min 50 s) | 75 to 90 s |
| XVIII | 4 min | 76% left (about 6 min) | 60% left (about 4 min) |
| XIX | 6 min | 87% left (about 11 min) | 70% left (about 5 min) |
| XX | 8 min | 90% left (about 15 min) | 83% left (about 9 min) |

(The minutes for XVIII to XX are worked out from the first 90 s, not played to the end.) The reactor of the Mk XX is empty after about 90 s of nonstop moves, long before its nanites: meant that way.
Changed after the first measurement (XVI was empty after about 60 s, XVII after about 65 s): a nanite shield loses 1 nanite per 2 damage it stops (the plan: 1 per 1) and what is left in it comes back when it breaks;
one nanite stops 2.5 damage on the Mk XVI and 3 on the Mk XVII (the plan: 2).

### Suit-up
Each suit has its own, see "Five suit-ups" below. The Mk XII keeps its own (`docs/MK12_NANOTECH_DESIGN.md`).
A suit under 30% grows only its helmet, chest and right arm; an empty one only the right arm, and its unit stays open to see on the chest. The eyes and lights take the colours of the suit's glow mask.
Being hurt half-way does not speed it up (it does for the Mk XII): it is short enough.

### What it costs a frame
Whole frame in ms, average / slowest 5%, one run a suit on 2026-12-28, lowest graphics (`cost` in the film harness). All these are the same scene, so read them against "wearing" of the same row.

| Suit | Wearing | G | Shift+G | C | Shift+C | V shield | Bare limbs |
|---|---|---|---|---|---|---|---|
| XVI | 8.2 / 12.4 | 7.8 / 11.5 | 8.2 / 13.1 | 7.7 / 11.4 | 7.8 / 12.7 | 7.9 / 13.9 | 8.4 / 14.5 |
| XVII | 9.8 / 13.2 | 9.1 / 13.7 | 8.0 / 11.6 | 8.0 / 13.0 | 8.4 / 13.3 | 8.0 / 12.1 | 9.0 / 13.7 |
| XVIII | 7.1 / 10.3 | 7.1 / 9.9 | 7.1 / 9.9 | 7.2 / 9.8 | 7.3 / 10.0 | 7.8 / 10.9 | 8.6 / 11.8 |

Formed weapons and shields cost nothing clear. Bare limbs cost the Mk XVIII about 1.5 ms, the other two nothing clear. Single frames of 20 to 50 ms came up everywhere, one of 354 ms while only wearing the Mk XVII; not explained.
Suit coming off / going on, in another scene without mobs (don't compare with the table): XVI 2.7 / 3.3, XVII 3.0 / 4.3, XVIII 2.3 / 4.0 on average, slowest 5% at most 8.9.

**The five suit-ups, old against new** (2026-12-28, `eracost`: one game, old and new in turn, three rounds each, lowest graphics, nothing else in the world), whole frame in ms, average / slowest 5% / slowest 1%:

| Suit | Off, old | Off, new | On, old | On, new |
|---|---|---|---|---|
| XVI | 3.2 / 5.0 / 7.1 | 3.1 / 5.1 / 7.9 | 3.2 / 5.3 / 7.2 | 3.0 / 5.2 / 7.5 |
| XVII | 2.9 / 4.5 / 5.7 | 3.0 / 5.3 / 7.6 | 3.2 / 5.3 / 7.3 | 3.2 / 5.7 / 9.1 |
| XVIII | 2.9 / 4.6 / 5.5 | 3.2 / 6.1 / 8.9 | 3.2 / 5.5 / 8.7 | 3.3 / 5.8 / 8.0 |
| XIX | 3.1 / 4.8 / 6.6 | 3.6 / 6.7 / 10.5 | 3.4 / 6.2 / 10.6 | 3.7 / 6.5 / 8.3 |
| XX | 2.8 / 4.5 / 5.8 | 3.2 / 5.4 / 7.4 | 3.3 / 5.1 / 7.5 | 3.6 / 6.1 / 10.2 |

On average the new ones cost from 0.2 ms less to 0.5 ms more a frame, but the slowest frames of a suit-down are up to 2 ms (5%) and 4 ms (1%) slower. Worst single frame: old 31 ms, new 28 ms.
The first time a suit is used after a start (`erafirst`, one time each, 8 s after it went on): worst frame 12-31 ms off, 14-27 ms on; just wearing it before that 16-32 ms. In an earlier run, with only 1-2 s in the suit before the first suit-down, that was up to 72 ms.
"Old" is the four-second Mk XII drawing played at each suit's length. Not measured: normal graphics, shaders, the user's modpack, two players at once.

Not measured: the Mk XIX and XX (the run was stopped), swarms on their own, normal graphics, shaders, a second player.

## Skins (the user's choice)
The user picked skin A for all five ("All A"), then gave their own for two: the Mk XVII wears "Iron Man Model 37 - Bleeding Edge Armor", the Mk XX "Iron Man Model 63" (red, gold and grey with white lights; it is no longer the black and gold suit). XVI, XVIII and XIX keep A. Sources are in `scratchpad/v0177/make_im_suits.js`. Don't swap them.
Colours that follow a skin by hand: `NaniteLooks` (chest unit, formed weapons, the hot colour), `IronManFlightLook.thrustColour`, the shield styles in `IronManArmoury`. Icons: `im_suit_icons.js`; damage: `make_im_battle_damage.js`.

## Chest units (built 2026-12-28; the user: "yes build the new chest units")
- Six units after the films and comics, one per suit, the Mk XII's too. Shapes: `client/ironman/nano/NanoUnits` (what each is based on: `scratchpad/v01811/nanotech_era/previews_v2/UNITS.md`).
- **Never on a finished suit** (the user, the same day: "the nano chest units shjouldnt show up when the armour is equipped"). The unit shows while the suit is packed away in it and during the suit-up and suit-down. As the breastplate closes the unit sinks into it, and the reactor painted on the skin lights up in its place (`NanoPainter.unit` and `lights`); a suit-down does the same backwards. The finished suit shows only its painted reactor and glow mask, on players, stands, standing suits and the HUD figure.
- Every one of the six skins has a reactor of its own there. The glow on the finished suit used to lie a hair behind the armour and was never seen (every Iron Man suit; put right on these six in `IronManSuitGlowLayer`). The Mk XVIII's was painted without light; `make_im_suits.js` (`lamp`) puts it in the glow mask, and the battle damage follows it.
- One exception: a suit so low on nanites that it has no breastplate left still shows the unit, on the bare chest.

## Five suit-ups (built 2026-12-28; the user: "every one of them should have a different suit up")
- The unit rides up on the breastplate and sinks into it in the last moments, as the eyes light up; the suit-down starts with it coming out again (`EraPainter.sunk`). The painted reactor under it stays dark until then.
As in the approved previews (`scratchpad/v01811/nanotech_era/previews_v2`, `EraPreview.java`): XVI veins, gold skin, red armour that swells out (3.5 s); XVII a tap and a dark wave, helmet last (2.5 s); XVIII liquid silver (2 s);
XIX hexagons that turn over (1.5 s); XX a gold pulse, the plates slam on, their gold lights last (1 s). Taking one off is the same backwards.
- `client/ironman/nano/EraSurface`: the body in quarter skin pixels and when each changes in which suit, worked out once per game in the background with the preview's own maths and random numbers. `EraPainter`: the drawing. `EraMesh`: the picture.
- Almost everything is pixels of one picture (256 x 256, and as much again for the light on it) on the suit's two layers. Filled on the nanotech's own thread, handed to the graphics card in one go. Loose pieces only for a moment: the crest of the XVII's wave, the hexagons turning just now, the XX's 148 plates.
- The clock is still the Mk XII's 0..4 s (`NanoShow`); `EraPainter.seconds` turns it into the suit's own and lets a suit-down run back. The lengths stand in `EraFour` (server) and `EraPainter.LONG`: change both.
- The wearer's skin is swapped for a copy without the clothes layer on the parts the clip draws; the clip draws the clothes itself until they are covered.
- Poses, the view from inside (`NanoView.eraScales`) and the sounds (`NanoSounds.eras`) are per suit. Each suit's clip is rehearsed once in the background when it is first worn or carried.
