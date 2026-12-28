# The Miraculous -- core reference (v0.16.6)

Four Hero-Tier powers share one core: **Ladybug** (Tikki, the Earrings), **Cat Noir** (Plagg, the Ring), **Rena Rouge**
(Trixx, the Necklace) and **Hawk Moth** (Nooroo, the Brooch). Each is its own Hero-Tier key (`ladybug`, `cat_noir`,
`rena_rouge`, `hawk_moth`) and takes the one Primary slot like every other hero; all four share one synced state
(`MiraculousState`, attachment `projecthero:miraculous_state`). The kits (the six keys) are documented per hero:
`MIRACULOUS_LADYBUG.md`, `MIRACULOUS_CAT_NOIR.md`, `MIRACULOUS_RENA_ROUGE.md`, `MIRACULOUS_HAWK_MOTH.md`.

Code: `com.projecthero.mod.miraculous` (server: `Miraculous` API, `KwamiCompanion`, `MiraculousPhrases`,
`MiraculousDamage`, `MiraculousStats`, `MiraculousCommand`, `entity/KwamiEntity`, `item/*`) and
`com.projecthero.mod.client.miraculous` (`MiraculousClient`, `MiraculousHud`, `MiraculousPose`, `MiraculousFx`,
`MiraculousJewelLayer`, `KwamiRenderer`). Every tunable is a static final in `MiraculousConfig`. Assets are generated
by `gen_kwami_game.js` (session scratchpad copy; see "Assets").

## Getting a Miraculous

| | Ladybug | Cat Noir | Rena Rouge | Hawk Moth | Carapace | Pegasus | Viperion (v0.16.7) |
|---|---|---|---|---|---|---|---|
| Kwami | Tikki | Plagg | Trixx | Nooroo | Wayzz | Kaalki | Sass |
| Jewel (item) | `ladybug_earrings` | `cat_ring` | `fox_necklace` | `butterfly_brooch` | `turtle_bracelet` | `horseshoe_glasses` | `snake_bracelet` |
| Where | the Miraculous Box | the Miraculous Box | the Miraculous Box | stronghold library chests 1 in 6, ancient city chests 1 in 10 (never in the box) | the Miraculous Box | the Miraculous Box | the Miraculous Box |
| Food | cookie (vanilla) | `camembert` | `macaron` | honey bottle (vanilla; the bottle comes back) | dried kelp (vanilla) | sugar (vanilla) | egg (vanilla; not thrown while he is hungry) |
| Transform | `Tikki, spots on!` | `Plagg, claws out!` | `Trixx, let's pounce!` | `Nooroo, dark wings rise!` | `Wayzz, shell on!` | `Kaalki, full gallop!` | `Sass, scales slither!` |
| Detransform | `Spots off!` | `Claws in!` | `Let's rest!` | `Dark wings fall!` | `Shell off!` | `Dismount!` | `Scales rest!` |
| Colour | `0xE0242C` | `0x7EE23A` | `0xEE7C24` | `0x9A5CD6` | `0x3FAE5A` | `0xE6C276` | `0x2FB7B0` |

- **The Miraculous Box** (`miraculous_box`, a GeckoLib item: three 60-degree slabs make the hexagon, black lacquer with
  red trim, a Greek-key band and the red emblem on top): jungle temple chests 1 in 8, woodland mansion chests 1 in 6.
  Right-click: a chime and a red/gold burst, the box is used up, ONE random jewel of the five (Earrings, Ring, Necklace,
  Turtle Bracelet, Horseshoe Glasses, v0.16.7 the Snake Bracelet; never the Brooch). With
  `projectheroUniquePowers` on it prefers a Kwami nobody holds (and not the one you already hold).
- **A jewel**: right-click -> `Miraculous.grant`. Refused (jewel kept) when you already hold that Kwami, or by
  `UniquePowers.refuse` (asked BEFORE the jewel is used). Used up on success.
- **`Miraculous.grant(player, kwami)`** itself plays the welcome, so every path gets it (jewel, `/projecthero power grant`,
  random serums, the spawn calling): the Kwami pops out of the jewel in front of the player's face, waves, and says
  three lines in chat (`[Tikki] ...`, `message.projecthero.miraculous.intro.<id>.1..3`) that name the phrases.
- Revoking (commands, another Primary) gives no jewel back.
- Recipes: Camembert = milk bucket + wheat + brown mushroom (shapeless, the bucket comes back); 4 macarons = 2 sugar +
  egg + wheat (shapeless; v0.16.6 user: no pink dye).

## Transforming (spoken, not H)

The holder types the phrase in chat (`ServerMessageEvents.ALLOW_CHAT_MESSAGE`). v0.16.7 (user): chat is global, so a
phrase (transform OR detransform, with or without the Kwami's name) never goes out under the player's own name: the
normal line is cancelled and `MiraculousShowExtras.speakPhrase` broadcasts instead, to everyone, a chat-style line from
the HERO in the Kwami's colour (`chat.type.text` with `projecthero.hero_tier.<key>`), keeping the player's own wording --
`<Ladybug> Tikki, spots on!`. Then the transformation / detransformation runs as before. Other chat is untouched.
`MiraculousPhrases.match` is lenient: case, punctuation, extra spaces and curly / straight apostrophes are ignored, and
the detransformation phrase may start with the Kwami's name. Only the holder's own Kwami's phrases count. **H does not
transform** (`MiraculousClient.ownsH` is false); `Miraculous.toggleForm` / the `MiraculousActionPayload` stay for
commands and tests. Debounce: `TOGGLE_COOLDOWN` (20 ticks) after a change, and a transformation can't be undone before
its `TRANSFORM_TICKS` (40) are over.

The sequence (all clients play it from the synced `formChangeAt`):
1. tick 0: the Kwami spins and shrinks into the jewel (`into_jewel`, 12 ticks, it flies to the jewel's spot), then it
   is removed; sounds: enchanting table + amethyst chime + illusioner mirror.
2. ticks 0-30: three ribbons of the hero's colour spiral up round the player (dust + end-rod sparkles + sparks),
   tightening as they rise; tick 14 a beacon chime. Pose (`MiraculousPose`, before the kit's pose): arms sweep out and
   up, head back.
3. tick 30: the flash -- `FLASH` particle, a burst, level-up + firework twinkle + amethyst, and a short full-screen
   tinted flash for the holder (HUD). The pose drops into a hero landing (fist forward, arm back, stride, head down),
   then eases back over 10 ticks after tick 40.
4. The kit reveals its suit by `formChangeAt` progress over `TRANSFORM_TICKS`; moves wait for `Miraculous.canAct`.

Detransforming: a flash and a burst in the hero's colour, the Kwami pops out in front of the face, **tired**.

## The countdown and the hungry Kwami

- The kit calls `Miraculous.startCountdown` when its Shift+Z special really fires: 3 minutes (`COUNTDOWN_TICKS`). A
  soft note-block chime for the holder at each minute mark, a pling every second of the last 10; at 0 the forced
  detransformation (`message.projecthero.miraculous.time_up`).
- **After EVERY detransformation** (the phrase, the countdown, death while transformed) the Kwami is tired and
  **hungry**; transforming is refused (`message.projecthero.miraculous.hungry`, naming the food) until it is fed.
- Feeding: right-click the Kwami with its food, or use (eat / drink) the food while it is hungry and you are
  detransformed (`UseItemCallback`) -- the Kwami eats instead (eat clip, crumbs, nibbling sounds, a burp, a happy line).
  Feeding a Kwami that isn't hungry: it still eats one and you get Regeneration I for 5 s. Not while it is still eating.

## The Kwami entity

`KwamiEntity` (GeckoLib, one type `projecthero:kwami`, variant + owner synced, never saved). `KwamiCompanion` keeps one
per detransformed holder and re-creates it the tick it goes missing (login, respawn, dimension change, chunk unload,
anything that removed it).
- Follows everywhere: both sides run the same follow from the owner's position, so it glides smoothly (the server's
  position packets are ignored while the client knows the owner). The owner's own movement is added first, then it eases
  to its anchor over the right shoulder (eye height - 0.3), so sprinting, elytra and riding keep it beside you; no
  physics (caves, water); more than 16 blocks away and it snaps back. Standing still 5 s, it drifts round in front of
  you. It looks where you look (at you while waving / eating).
- Can't die: no damage of any kind, fire immune, ignores explosions, no portals; `/kill` and the void send it back to
  the owner. No loot, no XP.
- Clips (`animations/miraculous/kwami.animation.json`, `animation.kwami.<id>.<clip>`): `idle` (float, bob, sway; 4.8 s),
  `wave` (arm out to the side -- the big head would hide a raised arm), `eat` (paws to the mouth, nibbling), `tired`
  (droops and sinks), `into_jewel` (spin + shrink, held), `pop_out` (scale up with a spin). Nooroo's two pairs of wings
  flutter in every clip.
- Rigs: the user-approved concept models (`gen_kwami_models.js`, `gen_nooroo_concept.js`), drawn at 0.56 scale (~0.6
  blocks tall).

## The worn jewel

`MiraculousJewelLayer` (registered after the kits' suit layers), every viewer, whenever the power is held:
earrings on the ear sides of the head (black; red with black spots transformed), the Cat Ring on the right hand's
finger through the shared `HandRing` (also first person, `GreenLanternRingHandMixin`; silver; black with a glowing
green paw print transformed; `RingPlacement` id `cat_ring`), the fox-tail necklace on the chest, the butterfly brooch at
the collar (darker violet transformed), the Turtle Bracelet round the LEFT wrist (a dark green cord, three jade beads a
face and a turtle-shell bead on the outer face; bright green transformed; fits wide and slim arms), the Horseshoe
Glasses on the face (two horseshoe frames with nail holes, an arched bridge, temples along the head; silver-grey -- hidden
while transformed, v0.16.7: the Pegasus suit's own goggles, painted on its skin, take their place). Lifted further off the body while transformed so they sit on the suits.

## Shared passives (while transformed)

`MiraculousStats`: +14 armour, +8 toughness, +12 max health, +11 melee (v0.17.7 City tier; was +12 / +6 / +10 / +7), Regeneration I (topped up when low, removed on detransform if it is ours), +25% speed, +35% jump. `MiraculousDamage`
(`ALLOW_DAMAGE`): no fall damage; every other hit goes through the kit's `KwamiKit.modifyIncomingDamage` (0 cancels,
a changed amount is cancelled and re-issued once). `/kill` and the void are never touched.

## v0.17.7 City tier

> **v0.18.11 (user: old strengths back):** what this pass lowered is back at its value from before it and the limit of 30 a hit is gone; the raised numbers stay.
> Current numbers: [OLD_STRENGTHS_V01811.md](OLD_STRENGTHS_V01811.md). The tables below are history.

Every Miraculous holder is **City** tier (melee 11-14, abilities 11-15, ultimate 25-30; `hero/PowerRank`). Numbers live in each
kit's own Config; `MiraculousConfig.MAX_HIT` (30) is applied in every kit's hit helper (`CatNoirCombat.strike`,
`RenaRougeCombat.strike`, `CarapaceCombat.strike`, `PegasusCombat.strike`, `QueenBeeMoves.hit` + Venom, `RyukoMoves.hit`,
`ViperionMoves.hit`, `MultimouseMoves.hit`, the Lucky Charm TNT) before the boss cap. Bare fist 12 (+11).
Toughness: +14 armour / +8 toughness (vanilla maths: ~46% off a 10-damage hit, was ~37%), +12 max health.

| Hero | Hit: before -> after |
|---|---|
| Ladybug | Yo-yo Strike 10 -> 13; Ricochet 7 -> 11 each; Lasso Fling landing 8 -> 11; Lucky Charm TNT 100 -> 30 (15 at the edge) |
| Cat Noir | Baton Strike 9 -> 12 x3; Low Sweep 6 -> 11; Extend 14; Throw 12 -> 13; Spin 8 -> 11; Pounce 12 -> 13; **Cataclysm 2000 -> 30, burn 100/s -> 2/s x10** (v0.18.3: back to 2000 + 100/s x20, no boss caps, past MAX_HIT) |
| Rena Rouge | Flute Strike 9 -> 12; Sweep 7 -> 11; Throw 10 -> 12 |
| Carapace | Shield Bash 12 -> 13; Shield Throw 10 -> 11 each; Shield Slam 10 -> 12 |
| Pegasus | Horseshoe Throw 12 -> 13; Volley 7 -> 11 each; Hoof Kick 14; Gallop Trample 10 -> 12 |
| Queen Bee | Top Strike 7/7/9 -> 12/12/14; Throw 14; Spinning Shield 4 -> 5 every 0.5 s; Tangle 6 -> 11; Dive 17 -> 15; Sting 13; Volley 6 -> 11 each; **Venom 40 -> 28** (bosses: min(28, 8%), was the full 8%) |
| Viperion | Lyre Strike 9 -> 12; Sweep 12; Sonic Chord 10 -> 12; Resonance 4 -> 11; Venom Strike 6 -> 11; Constrict 2.5 -> 3.5 every 0.5 s |
| Ryuko | Blade Combo 8/8/11 -> 12/12/14; Lunge 12 -> 13; element strikes 8/10/12 -> 11/12/14, chain 8 -> 11; bursts 10/8/12 -> 12/11/14; Slide 4 -> 11; Blink 6 -> 11; Throw 14; Storm Guard shock 6 -> 11; Riposte 15; Dragon Form touch 9 a second (unchanged) |
| Multimouse | Rope Lash 8 -> 12 x3; Lasso 6 -> 11; Twirl 4 -> 5 every 0.5 s; Trip 6 -> 11; Mouse Trap 8 -> 11; Multitude recombine 2 -> 2.5 a copy (25 with all ten) |
| Hawk Moth | Cane Strike 9 -> 12 x3; Cane Sword 14 |

Unchanged on purpose: utility specials (Mirage, Shelter, Second Chance, Voyage, Rise Akuma), summons (Rena's foxes 6, Mouse
Swarm 2, Multitude copies 3, akumas / Champions), the Lucky Charm sword (11) and bow (Power V).

## HUD

`MiraculousHud` (bottom-right, the mono style): hero name, the countdown's mm:ss, five jewel spots in the hero's colour
(one goes out per minute, the last blinks), six key boxes R G Z X C V from the kit's `idsOf` (cooldown fill, lit while
`kit.active`), dimmed while detransformed; Left-Alt shows the move names (`projecthero.miraculous.ability.<id>`).
Detransformed and fed: a gray hint with the phrase; hungry: "Tikki is hungry: feed her cookies" (wrapped to the box
row's width).

## Commands

- `/projecthero power grant <player> ladybug | cat_noir | rena_rouge | hawk_moth | carapace | pegasus | viperion` (and `revoke`).
- `/projecthero power tune miraculous kwami` (info) `| feed | toggle | countdown <seconds>`.

## Guide

Six chapters (`CH_LADYBUG` 42 .. `CH_HAWK_MOTH` 45, `CH_CARAPACE` 46, `CH_PEGASUS` 47, `CHAPTER_POWER_BASE` 48): tier line, body, the box, the jewel,
the Kwami, transforming, the countdown, feeding, the passives, and a controls table built from the kit's `idsOf`
(R / Shift+R / G / Shift+G / X / Shift+X / Z / Shift+Z / V / Shift+V / C / Shift+C, names + `.desc`).

v0.16.7: Viperion's chapter `CH_VIPERION` (56) sits after the Quirks (49-55), so `CHAPTER_POWER_BASE` is 57; it adds a
`second_chance` section after the passives.

## Viperion (v0.16.7)

Kit: see `MIRACULOUS_VIPERION.md`. The Snake Bracelet is on the RIGHT wrist; Shift+Z = Second Chance (a checkpoint you
can rewind to three times in 90 s; starts the countdown).

## Ladybug

Kit: see `MIRACULOUS_LADYBUG.md`.

| Key | Move | Shift version |
|---|---|---|
| R / G / X / Z / V / C | see the kit doc | Shift+Z = Lucky Charm (starts the countdown) |

## Cat Noir

Kit: see `MIRACULOUS_CAT_NOIR.md`.

| Key | Move | Shift version |
|---|---|---|
| R / G / X / Z / V / C | see the kit doc | Shift+Z = Cataclysm (starts the countdown) |

## Rena Rouge

Kit: see `MIRACULOUS_RENA_ROUGE.md` (the kit build fills it in).

| Key | Move | Shift version |
|---|---|---|
| R / G / X / Z / V / C | see the kit doc | Shift+Z = Mirage (starts the countdown) |

## Hawk Moth

Kit: see `MIRACULOUS_HAWK_MOTH.md` (the kit build fills it in).

| Key | Move | Shift version |
|---|---|---|
| R / G / X / Z / V / C | see the kit doc | Shift+Z = the special (starts the countdown) |

## Assets

`gen_kwami_game.js --out src/main/resources --nooroo <nooroo assets dir>` writes the four rigs + textures, all 24
clips, the box's geo / texture, and the JSON element models + hand-painted 16 x 16 textures of the jewels and foods.
v0.16.6: Wayzz and Kaalki come from `gen_wayzz_kaalki_concept.js` (concept sheets + rigs in
`scratchpad/concepts_wayzz_kaalki/`) and `gen_wayzz_kaalki_game.js --out src/main/resources` (their rigs, their 12 clips
added to `kwami.animation.json` with the same clip code, and the Turtle Bracelet / Horseshoe Glasses item models).

## Tests

`MiraculousCoreGameTests`: grant / revoke per Kwami, one Primary, the phrases, stats on / off, the countdown's forced
detransformation, hungry refusal + feeding, the snack, death leaves it hungry, half fall damage (none after a movement move), box + jewel, the Brooch
never in the box, unique powers refuse before the jewel is used, every grant path plays the welcome, Nooroo returns the
bottle, the Kwami follows / snaps back / can't die / is re-created / goes into the jewel. `MiraculousTurtleHorseGameTests`:
Carapace / Pegasus grant + revoke, their phrases, dried kelp / sugar, the box giving both new jewels (and the jewels
granting), their own guide chapters.
