# Rogue moveset rework (v0.18.5 proposal)

Status: **approved 2026-12-12 with the recommended answers (4 psyches, no whispers, no struggle). Built in v0.18.5.**
Current kit: `docs/MUTANTS_REFERENCE.md` (Rogue section), numbers in `RogueConfig`.

## What she is (the research, short)

- **Skin contact steals** powers, memories and life force. Longer contact = more taken and a worse state for the victim
  (her first kiss, Cody, left him in a coma; in the first X-Men film draining Logan nearly killed her).
- **The gloves** and long sleeves are how she lives with it. She can fight normally with them on.
- **Ms. Marvel:** she held on too long and kept Carol Danvers' flight, super strength and near-invulnerability for good,
  plus Carol's psyche living in her head. That is her Awakened step here.
- **The psyches:** what she absorbs leaves voices and memories behind; the strong ones fight her for control.
- **Borrowed powers:** in the comics, the '90s cartoon / X-Men '97 and Evolution she borrows from the team: Wolverine's claws
  and healing, Gambit's kinetic charge, Iceman's ice, Storm's weather, Nightcrawler's teleport, Colossus's steel. Later
  comics let her call up powers she absorbed before.
- **How she fights:** a Southern brawler. Haymakers, grabs, throwing heavy things (Sentinel parts, cars) and the flying
  punch, fist first through the target.
- **The cartoon look:** when she absorbs, the victim's image flashes over her.

## The new rules

### Gloves (V)
- **Gloves on:** a plain super-strong brawler. Punches and moves do full damage, nothing is absorbed, no meters fill.
  G becomes a **Grapple Throw** instead of a drain. Friends are safe around her.
- **Gloves off:** every skin-contact hit fills that target's **Absorb Meter**, heals her a little (1.5 per punch, as now)
  and **slows the target for 1 s** (Discord idea). Friends, pets and villagers touching her still lose 1 a second down to 4
  (as now).

### Absorb Meter (per target, Discord idea)
- Each living thing she touches bare-handed gets its own meter, 0 to 100, shown above it (only to her) and on her HUD.
- Fills: bare punch +12, each R hit +15 (third +25), G drain +50 a second, X dive +20, Shift+Z aura +60.
- It drains back 5 a second after 5 s without contact.
- **Each time it fills:** she takes one of that target's moves (below), the flash plays, and the meter resets.
- **The more she takes, the more it hurts** (Discord idea). The 1st, 2nd and 3rd fill on the same target in 2 minutes deal
  an extra 4 / 8 / 12 damage. A robbed player hits at 80% / 70% / 60% for 10 s (now: always 80%). After 3 fills that target
  gives nothing more for 2 minutes.
- Every permanent psyche she keeps makes every meter fill **10% slower** (down to 60%). A crowded head (Discord idea).

### What she takes (keeps the current steal list)
- The pool is what `RogueSteal` already gives: one move per Hero-Tier power, Mutation, mob trait and boss. Change:
  a target with **more than one power** (a player with a Hero-Tier power and Mutations, a boss with strength and an attack)
  now gives a **random one per fill** instead of always the first. On a Total Drain she **chooses** (Discord option 3: both).
- **Borrowed slots:** up to **3** borrowed moves at once (now: 1), each for 60 s (as now). A 4th replaces the oldest.
- Boss moves keep their one use and the boss strength boost.
- **v0.18.7: technology gives nothing.** Powers that live in a suit or gadget (Iron Man, Max Steel, Cyborg, Blue Beetle, the
  Punisher, the five Power Rangers, the Omnitrix: `RogueSteal.TECH`) are left out of the pool. The meter still fills, hurts,
  weakens and takes memories, and a Total Drain still knocks them out, but she gets no move ("Iron Man is technology: there's
  nothing in them to take"). A Mutation on the same player is still hers. Magic items and Black Panther stay stealable.
  Moves already borrowed or kept from these before v0.18.7 keep working.

### Memories (simple version of the Discord idea)
Each fill also takes memories:
- **From a player:** their last 5 notable moments from the past 10 minutes, shown in chat and on the wheel's Memories page:
  advancements earned, structures entered (village, stronghold, Ancient City, the mod's raids and cities), bosses or
  players killed, deaths and dimension changes. No coordinates, just "entered a Stronghold 3 minutes ago".
- **From a mob:** a glimpse. Every other mob of that kind within 48 blocks glows for her for 10 s.
- **From a boss:** it glows for her for 20 s, and she sees who it is targeting (its threat-table top).

### Total Drain: the Ms. Marvel moment (permanent absorption, Discord idea)
- Hold G on a target at **25% health or less** and keep draining for **4 s** without being knocked loose (a hit over 6 breaks it,
  as now). Gloves must be off.
- The target is **knocked out, not killed:** left at 1 health. A mob or boss lies stunned for 10 s (its powers and AI off).
  A player is left at 1 health with Slowness and Weakness for 30 s and no powers for 60 s, and can't be Total Drained by her
  again for 20 minutes. Players only where PvP is on.
- She keeps one of its moves **permanently** as a **psyche**: the psyche wheel opens and she picks from its pool.
- A long 2 s flash: the victim's ghost steps into her.
- **The Awakening:** her first Total Drain of a boss, after 10 kinds of mob, is the Ms. Marvel moment and Awakens her
  (flight, strength, toughness). Same goal as now ("grab a boss at 25%"), now the full drain instead of any grab.
- Up to **4 permanent psyches** (question 1). She can let one go from the wheel.

### The flash (the cartoon visual, Discord idea)
On every meter fill a see-through, tinted copy of the drained body (players with their own skin, mobs and bosses with their
model, scaled down to her size) flashes over Rogue for 0.6 s with a heartbeat sound. Total Drain: 2 s, it walks into her and
her screen edges tint the psyche's colour.

## The keys

Damage is in health points (2 = one heart). **Draining Touch** numbers used to be 80% of Awakened ones for R, X and Z. v0.18.7: the
Awakened numbers were raised to match the A-tier powers Shazam and Vision (user: "Rogues awakened damage should match abilities like
Shazam and Vision"); Draining Touch kept its old numbers, now set on their own.

| Key | Draining Touch | Awakened | Damage / cooldown | From |
|---|---|---|---|---|
| Left click | Brawler punches. Bare: +1.5 damage, heal 1.5, meter +12, 1 s slow | Same, stronger body | vanilla + melee bonus 5 / 12 | Brawler style; Discord touch slow |
| **R** | **Southern Haymaker**: 3-hit combo, third hit launches | Third hit sends them flying 8 blocks and breaks their guard | 6.4 / 6.4 / 11.2 → 17 / 17 / 19 (v0.18.7, was 8 / 8 / 14); 2 s | Current kit (kept); Southern brawler |
| **G** | **Draining Grab**: hold to drain (up to 4 s), heals her, meter +50/s; release throws. On a target at 25% or less: **Total Drain**. Gloves on: **Grapple Throw** (grab and slam, no drain) | Same, drains 25% faster, throw goes twice as far | drain 10 over 2 s (as now); Grapple Throw 8 → 15 (v0.18.7, was 10 both); 12 s | Skin contact, Ms. Marvel; Discord gloves toggle + permanent absorb |
| **Z** | **Ground Slam**: grab and slam them into the ground | **Meteor Slam**: carry them up and dive them into the ground | 12 → 24 + 15 around (v0.18.7, was + 10); 16 s | Current kit (kept); Ms. Marvel strength |
| **Shift+Z (ult)** | **Life-Force Nova**: gloves come off, 3 s aura drains everything within 6 blocks, heals her half of it, every meter +60, all slowed | **Everyone at Once**: she rises glowing every psyche's colour, fires all her borrowed and permanent moves at the target area at 75% power over 2.5 s, then a flying-punch dive with a 6-block shockwave | Nova 18 over 3 s; Everyone: each move ×0.75 then 50 + 18 around (v0.18.7, was 40 + 12); 90 s / 120 s | The psyches all at once (comics); life-force drain |
| **X** | **Power Dive**: low charging dash, fist first | **Flying Punch**: 20-block flight dash fist first, goes through up to 3 targets, huge knockback | 9.6 → 19 (v0.18.7, was 16); 6 s / 5 s | The iconic flying punch; current kit |
| **Shift+X** | **Brawler Roll**: 4-block dodge, 0.4 s untouchable, next punch within 2 s +4 | **Liftoff**: launch 12 blocks straight up into flight, shockwave knocks nearby up | roll –; liftoff 14 around (v0.18.7, was 8); 4 s / 8 s | Brawler style; Ms. Marvel flight |
| **C** | **Psyche Strike**: use the selected borrowed or permanent move | Same | the move's own damage and cooldown (current list) | Borrowed powers (current C, kept) |
| **Shift+C** | **Wrecking Throw**: tear up the block in front (or throw who she's holding) and hurl it | Bigger chunk, 3-block splash | 10 → 16 to everything within 3 blocks (v0.18.7, was 14); 8 s | Throwing Sentinel parts and cars (cartoon, films) |
| **V** | **Gloves** on / off | Same | 0.5 s | The gloves; Discord toggle |
| **Shift+V** | **Psyche wheel** (Green Lantern style): pick the move C uses from 3 borrowed + up to 4 permanent; Memories page in the middle; Shift-click to let a psyche go | Same | – | The psyches; Discord selection menu |
| Space ×2 | – | Flight on / off (as now, 17 / 45 / 65) | – | Ms. Marvel |
| H | Power selector only | | | Rule |

### What changes from the current kit
- **Kept:** R combo, G drain (now held), Z slams, X dive, V gloves, C stolen move, the whole steal list, Awakened body and
  flight, the Gambit duo.
- **New:** Shift+Z ultimate, Shift+X, Shift+C, Shift+V wheel, per-target Absorb Meter, 3 borrowed slots, permanent
  psyches, memories, Total Drain, Grapple Throw with gloves on, the flash.
- **Changed:** stealing now comes from filling a meter instead of any damaging drain; Awakening needs a Total Drain of a
  boss; robbed players get weaker with each fill (80 / 70 / 60%).

### Discord ideas used
- Used: gloves toggle, per-target meter that fills with contact, "both" (random per fill, chosen on Total Drain), more
  taken = more hurt, touch slows, memory absorption (as a simple log), permanent absorption that knocks out instead of
  killing and slows future absorbing, a selection menu for psyches, the silhouette flash.
- Simplified: the "headspace replay" became the notable-moments log.
- Left for a question: recent whispers in memories, and the struggle minigame.

## Questions for the user

1. **How many permanent psyches can she keep?** 4 (recommended) / 3 / no limit.
2. **Should a player's memories include their recent whispers (/msg)?** No, only notable moments (recommended) / Yes.
3. **Should strong psyches fight back?** No, the slower meters are the only cost (recommended) / Yes: using a permanent
   psyche builds Strain, and at full she must win a short key-tap struggle or lose control for 3 s.

## Build notes (stage 2)
- New state: borrowed list (3), permanent psyches, selected psyche, Total Drain cooldowns per victim. Per-target meters live
  in a server map keyed by target UUID, cleared in `RogueMoves.clearSessionState` (already called from `ServerStateReset`).
- Memories: a small per-player ring buffer of notable events (server-side, cleared on stop).
- Flash: a client renderer drawing the victim's model translucent and tinted (the Arthur Invisible Air copy trick).
- HUD, Guidebook, move list, tooltips, lang; Rogue moves to Rebalance IN_PROGRESS; gametests for the meter, fills, the
  3-slot rule, Total Drain knock-out and the Awakening trigger.
- ReleaseGate stays as it is.
