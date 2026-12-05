# Tusk (Johnny Joestar), Acts 1-4 -- design (v0.18.2)

The user's rules: all four Acts; Acts 2-4 unlock with **Tusk XP from fighting** (hits with Tusk); using an Act's move switches to
that Act (no Act key); Act 4 only fires while riding a horse. The player is crippled like Johnny: "make him slow on foot as he can
crawl around, give him a leap ability and he can still jump 1 block gaps and he can run but hes still not very fast, hes also
basically 1 block tall since hes crawling, make him fast on the horse aswell". Tusk is a small spinning Stand at the shoulder,
not a humanoid puncher.

Sources: jojowiki.com/Tusk, All-Star Battle R and Eyes of Heaven move lists, YBA / AUT guides.

## Canon
| Act | Stats (Pow/Spd/Rng/Per/Pre/Pot) | Look | Power |
|---|---|---|---|
| 1 | E/E/E/B/E/A | small axolotl-like creature, round body, drooping ears | spins and fires his nails (~10 m); they grow back |
| 2 | D/D/D/C/C/A | bigger, mechanical, helmet head, pincer arms | Golden Rectangle nails; each shot leaves a hole that chases the target |
| 3 | D/D/D/D/C/A | humanoid limbs, blade crest | shoots himself and travels inside the hole |
| 4 | A/B/C/A/B/E | broad humanoid, a curtain of oval plates | infinite rotation, only with a horse's power (Golden Spin) |
Horse: Slow Dancer. ASBR: Johnny starts in Act 1 and moves up; Act 4 only mounted.

## Crippled body (always, while you hold Tusk)
- `TuskBody`: on foot you are held in the crawl pose (`TuskCrawlPoseMixin`, the vanilla 0.6 x 0.6 box: you fit 1-block gaps).
  Not while riding, swimming in water, flying or gliding. Others see it too (`projecthero:tusk_crippled`, synced to everyone).
- Crawl: 1.7 b/s (a walking player does 4.3). Run (sprint key): 3.0 b/s. The client lets you sprint while crawling
  (`TuskCrawlSprintMixin`), the server sets the speeds by attribute.
- Jumps keep their height and add a small forward push, so a 1-block gap is crossed from a crawl.
- **X: Leap** -- Tusk spins you off the ground: about 7 blocks forward and 2 up, no fall damage from it. 6 Stamina, 2.5 s.
- On a horse (any tamed horse, donkey, mule...): the horse runs 50% faster while you ride it.

## Tusk XP and the Acts
- Every hit a Tusk nail, hole or rotation lands on a creature or player gives Tusk XP equal to the damage (at least 1), a kill +10.
- Act 2 at 150 XP, Act 3 at 400, Act 4 at 800 (shown on the HUD and the Stand Menu with a bar to the next Act).
- A locked move says what it needs. A move from another Act switches Tusk to it (a flash and "ACT 2!").

## Nails
Ten nails (the HUD counts them). Each shot uses one; one grows back every 1.5 s. Shift+V regrows them all.

## Keys
| Key | Act | Move | Numbers |
|---|---|---|---|
| R | 1 | **Nail Shot** -- one spinning nail | 6 damage, 1 nail, 0.3 s |
| Shift+R | 1 | **Nail Volley** -- every nail left (up to 5), fanned | 5 each, 8 Stamina, 4 s |
| G | 2 | **Golden Rectangle Nail** -- leaves a spinning hole where it hits | 10 damage; the hole chases the nearest enemy 16 blocks for 6 s, 3 damage every 0.5 s on contact. 10 Stamina, 3 s |
| Shift+G | 2 | **Hole Hunt** -- every hole of yours locks on the creature you aim at and moves twice as fast (none out: one opens at your feet) | 8 Stamina, 5 s |
| X | - | **Leap** | above |
| Shift+X | 3 | **Wormhole Travel** -- shoot yourself, come out of the hole up to 14 blocks along your look, through walls | 15 Stamina, 8 s |
| Z | 3 | **Wormhole Shot** -- the nail goes into a hole by you and comes out next to the creature you aim at (32 blocks, no line of sight) | 14 damage, 14 Stamina, 5 s |
| Shift+Z | 4 | **Infinite Rotation** -- mounted only: the Golden Spin nail | the target spins: 5 damage every 0.5 s for 10 s through armour, Slowness II; bosses take at most 8% a hit. 30 Stamina, 40 s |
| V | - | **Call Slow Dancer** -- your horse comes to you (teleports beside you); if it is gone, a new tamed, saddled one | 10 s |
| Shift+V | - | **Regrow Nails** | 20 Stamina, 20 s |
| C | - | (none) | |

## Look
`client/stand/TuskRender`: a small player-model Stand at the right shoulder (Act 1 0.32x, Act 2 0.42x, Act 3 0.52x; Act 4 0.85x,
floating behind-right), wearing an Act skin (`textures/entity/stand/tusk_act1..4.png`, from
`scratchpad/stands_v0182/gen_tusk_skins.js`: pink / cream Act 1 with drooping ears, pink-and-gold mechanical Act 2, magenta Act 3
with a crest, gold Act 4 with plate rows and pink stars), slowly spinning, a spinning nail on its finger. Holes: dark spinning discs
with a gold rim (Stand users only). Nails: small spinning pink-white spikes (everyone sees them: they are Johnny's nails).
