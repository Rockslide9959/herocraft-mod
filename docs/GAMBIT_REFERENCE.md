# Gambit (v0.18.2, reworked v0.18.7)

The third Mutant (`docs/MUTANTS_DESIGN.md` sections 3 to 5 are the original plan). Package `com.projecthero.mod.gambit`, client in `client/gambit`. All numbers are in `GambitConfig`. Damage is in health points (2 = one heart).

## v0.18.7 rework (user)
"Gambits abilities when hes not using his kinetic charged objects powers should be the same as super soldier but the moves when he isnt using his powers should he slightly higher than super soldier. He shouldnt always have the Gambit armour equipped, it should be craftable and diamond level snd give him 30% increased charge Regeneration. Also every move should have a shift variant if they dont have one. Also he should have resistance level 1. Dont lock any moves for master mold or whatever let him have access to all his abilities all the time"

- **Body = Super Soldier's**, read from `SuperSoldierConfig` so the two never drift: +50% speed, +10 max health, jump apex 2.4 blocks, +3 safe fall, +0.2 knockback resistance, +15% attack speed, 30% less damage from everything (falls included; was 10% less, falls 75% less), Resistance I, Regeneration I, Speed I (Super Soldier's own `passiveResistance` / `passiveEffect`), 1 HP / 2 s after 5 s out of combat, Poison and Nausea shrugged off. His punch is **5.75** under the shared melee rule (Super Soldier 5).
- **Kept:** the dodge, Kinetic Charge, Lucky Draw, the vault's invulnerability and soft landing.
- **The suit** was never put on him by code (checked: grant, respawn, the X-Gene scene); it is crafted. Now diamond-level (see The suit).
- **Royal Flush** is open for every Gambit from the start. `GambitRoyalFlush` and the `gambit_royal_flush` attachment stay so old saves load; a Master Mold kill still writes it down, quietly. The `royal_flush <true|false>` command is gone.
- **Every key has a Shift move** (below). Gambit is in the Guidebook's In progress list (`Rebalance.IN_PROGRESS`).

### Damage before / after (free moves vs the Super Soldier move they match)

| Move | Before | After | Super Soldier's match |
|---|---|---|---|
| Punch | 5 | 5.75 | punch 5 (+15%) |
| R tap Charged Card | 7 | 8 | Combo Strike's 2nd hit 7 (+14%) |
| G Bo Staff 1, 2 | 7, 7 | 8, 8 | Combo Strike's 2nd hit 7 (+14%) |
| G Bo Staff 3 | 12 | 14 | Flying Kick 12 (+17%) |
| G blast splash | 6 | 7 | |
| Shift+R Piercing Card | new | 11.5 each, 3 through | Uppercut 10 (+15%) |
| Shift+G Staff Sweep | new | 12.5 all round | Spinning Roundhouse 11 (+14%) |
| Charge moves raised so they stay above the free ones | | | |
| R hold fan | 6 a card, 18 max | 7 a card, 21 max | |
| X vault cards | 6 | 7 | |
| V item | 14 | 16 | |
| V block | 18 | 20 | |

## The power
- Hero-Tier Primary, key `gambit`. Comes from the X-Gene only (never from random serums) or `/projecthero power grant`.
- **Dodging** (`GambitDamage`): while moving, 45% of attacks miss him; only 20% when the attacker is within 4 blocks. Standing still: none. Explosions, fire, magic and the void can't be dodged. Nothing hits him during the vault. The Mars Trials collar turns dodging off.
- **Kinetic Charge** 0 to 100: 1.3 per block moved on his own feet (teleports and riding give nothing), 12 per dodge; x1.3 for all of it in the full suit (`Gambit.chargeMultiplier`). Starts at 50 on a grant, at least 50 after a respawn. No trickle while standing still.
- **Lucky Draw:** every tenth card (R, Z, Shift+R, Shift+Z and the vault's cards) is an Ace: double damage, gold glow. Royal Flush and Ace of Spades cards aren't counted.

| Key | Move | Numbers | Charge | Cooldown |
|---|---|---|---|---|
| R tap | Charged Card | 8 | 0 | 0.45 s |
| R hold 0.4 s | Fan of five | 7 each, at most 21 on one target | 12 | 1.5 s |
| Shift+R tap | Piercing Card | 11.5 to each of up to 3 in a line, slower card | 0 | 1.5 s (shared) |
| Shift+R hold 0.4 s | Card Volley | 3 cards 3 ticks apart, homing on what he aims at, 8 each | 12 | 1.5 s (shared) |
| G | Bo Staff | 8, 8, 14; the third blasts 3 blocks (7 to those it missed) | 0 | 0.45 s, 1.2 s after the third |
| Shift+G | Staff Sweep | a full spin, 12.5 to everyone within 4 blocks, knockback 1.0 | 0 | 5 s |
| Z | 52 Pickup | 2 a card, at most 36 on one target, Aces included | 45 | 14 s |
| Shift+Z | House of Cards | 24 cards in a ring all round him, 4 each, at most 12 on one target | 30 | 10 s |
| X | Cajun Vault | the way he's moving; 4 cards left behind, 7 each | 10 | 5 s |
| Shift+X | Back Vault | straight back from his look, cards left in front | 10 | the vault's 5 s |
| V | Charge Object, item | 16 in 3 blocks, half at the edge | 10 | 3 s |
| Shift+V (or nothing to throw) | Charge Object, block | 20 in 3.5 blocks after 1.5 s | 15 | 5 s |
| C | Royal Flush | 6, 7, 8, 9, 10 = 40; half splash | 60 | 45 s |
| Shift+C | Ace of Spades | charged 14 ticks over his head, 30 on the hit, half (15) within 3.2 blocks | 35 | 20 s |

- Ids: `GambitAbilityManager` (`shiftFor(slot)`, `cooldownKey(id)`: Back Vault runs on the vault's cooldown, Charge Block on Charge Object's, both Shift+R moves on `piercing_card`). R is press-and-release; whether Shift was down at the press decides the release.
- New card modes in `GambitCardEntity`: `PIERCE` (goes through `PIERCE_TARGETS`, each creature once) and `BIG` (the Ace of Spades: flies and goes off like a Royal Flush card, light homing).
- **V picks** the held item if it stacks and isn't a treasure (rarity Rare or better, Nether Star); otherwise, or with Shift, the block he's looking at (16 blocks). One item leaves the stack when the throw leaves his hand, never before.
- **The charged block** is checked when charged and again when it goes off (`ExplosionTerrain.canBreak`: build rights, spawn protection, containers, unbreakable and very hard blocks). With mobGriefing or the mod's grief setting off it still blasts, but the block stays. Only that one block breaks, and it drops. If the block changed in between, the charge fizzles.
- Players have a hurt window that would swallow a volley, so card damage on a player waits for it to end and lands in one sum (`GambitMoves.Owed`).

## The suit
Four pieces (`GambitSuitItem`): head piece, trench coat, trousers, boots. **Diamond-level** since v0.18.7: vanilla diamond's armour (3 / 8 / 6 / 3), toughness 2, knockback resistance and enchantability, diamond durability (x33), repaired with diamonds. Crafted (recipe book, JEI; unlocked by leather or a diamond):

| Piece | Pattern | |
|---|---|---|
| Head piece | `LPL` / `D D` | L leather, P pink dye, B black dye, D diamond |
| Trench coat | `D D` / `PBP` / `DLD` | |
| Trousers | `DLD` / `P B` / `D D` | |
| Boots | `L L` / `D D` | 12 diamonds for the set, half of a diamond set's |

Anyone can wear it; only Gambit gets the **full-set +30% Kinetic Charge** (all four pieces). The HUD shows "Suit +30%" while it's on. Never put on him by the power.

### Suit v2 (v0.18.7): over your own skin, a coat that flows
User: "remove the regular skin from the gambit armour so players can see their skin underneath: https://www.planetminecraft.com/skin/gambit-mcu/ Also make his trenchcoat a trenchcoat model but not the same trenchcoat model from the current model, make it flowy and stuff similar to what u did with arthurs outfit".

- **The look** is the user's PlanetMinecraft pick, "Gambit | MCU" by outofspace2 (borrowed, ships publicly; source noted on `GambitSuitItem.texture`). `scratchpad/gambit/make_gambit_suit_v2.js` turns `scratchpad/gambit/gambit_mcu_pmc.png` (64x64, wide) into `suit_wide.png` and `suit_slim.png` (an inner arm column dropped) and paints `coat.png`.
- **Your own skin shows:** `QuirkCostume` draws the suit as a layer over the wearer's skin (as before), but the suit now has **no head at all** (face, ears, eyes and the skin's brown hair gone) and no bare skin (the knuckles). Per piece: *head piece* = only the skin's **navy cowl**, flat on both head layers as the skin has it, the face, ears, eyes and hair transparent so the wearer's face shows (a first try drew the cowl as a 3D shell; removed, user: "for the gambit helmet just have the helmet skin on the had without the regular skin. remove this weird model"). The cowl has hat-layer pixels, so the wearer's own hat layer is hidden under it. *Trench coat* = the coat body, purple shirt and sleeves (flat) plus the 3D collar, lapels, cuffs and skirt. *Trousers / boots* = the skin's grey trousers and boots; the coat skirt the skin had painted on the thighs is repainted as trousers, since a painted skirt would ride up the leg with each step.
- **The new trench coat** (`GambitSuitLayer`, replacing the v0.18.2 box coat, hair, cowl pieces and knee/shin plates): a turned collar at the back of the neck and two wide lapels on the open front; a leather cuff above each glove (the only part drawn in first person); and the **skirt**, two long panels from the waist (body y 11.4) to just above the ankles (10.6 px), each wrapping from the open front round the hip to the back, where they part (the **split tails**). Each panel is a damped double pendulum per player (Arthur's waist-cloth idea): it trails when walking, streams back sprinting, swings out away from a turn, lifts while falling, breathes in the wind, flutters with speed, and the two tails have their own wind phase so they sway apart. Collision: each strip is marched down row by row and a row that would enter a posed leg or arm (box + trouser/sleeve layer + 0.32) slides along that limb's face instead, the rows below hanging on from there: a leg swinging forward carries the front flap, crouching and sprinting stay clear, a horizontal thigh (sitting, riding) lays the cloth over it to the knee. Not drawn while sleeping or gliding. Per-player sims cleared on disconnect.
- Stats unchanged from the rework (diamond-level, full set +30% charge for Gambit).

## With Rogue
`GambitDuo`: same squad, within 16 blocks, both deal 10% more. `GambitDuo.rogue` is the test for "is Rogue"; Rogue's power sets it.

## HUD
`GambitHud`: Ace countdown, Suit +30%, Rogue +10% tags; the Kinetic Meter; six key boxes that show the Shift move's cooldown and cost while Shift is held. Left-Alt lists each key's move and its Shift move (R also "Shift+hold: Card Volley").

## The look
- Poses: `GambitPose`, key-framed in ticks; the hit ticks are the ones in `GambitConfig`. v0.18.7 clips: `PIERCE` (overarm at 6), `VOLLEY` (three flicks), `SWEEP` (staff out flat + a whole-body 360 in `flip`), `RING` (deck to the chest, arms flung wide at 8), `ACE` (card held high, thrown at 14); the Back Vault is the vault clip with its flip the other way. First-person clips for each. Own mixins: `GambitPoseMixin`, `GambitArmMixin`, `GambitHandsMixin`, `GambitHeldItemMixin`.
- The staff, held cards (incl. the glowing Piercing Card and the growing Ace of Spades) and the hovering Royal Flush: `GambitPropsLayer`; cards in the air, charged item, charged block: `GambitRenderers`.
- Every texture is painted by `scratchpad/gambit/make_gambit_textures.js` (the suit and coat since v0.18.7 by `make_gambit_suit_v2.js`); lang, recipes, recipe unlocks and models come from `scratchpad/gambit/gambit_data.js` (run it after changing any of them).
- Sounds are vanilla ones, pitched and layered.

## Commands
`/projecthero power tune gambit charge <0-100> | cooldowns`

## Filming
`node scratchpad/gambit/gambit_harness.js install`, `scratchpad/gambit/run_client.ps1 -Segments "staff,vault"` (empty = all), `node scratchpad/gambit/gambit_film.js`, then `gambit_harness.js remove`.
