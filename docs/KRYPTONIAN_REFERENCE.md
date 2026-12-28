# The Kryptonian (Hero-Tier power)

Package `com.projecthero.mod.kryptonian` (+ client `com.projecthero.mod.client.kryptonian`). Hero-Tier key `kryptonian`.
Added in v0.14.8. Every number is a static final in `KryptonianConfig`.

## Architecture

| Class | Role |
|---|---|
| `data/KryptonianState` | The one attachment (`projecthero:kryptonian_state`): persistent, `copyOnDeath`, synced to all. `hasPower`, `solar`, `flying`, `weakened`, `depoweredUntil`, `xray` (v0.14.16 toggle), `heatVision`, `breathing`, `lastDrain`, `animId/animStart`, `flareChargeStart`, `abilityReadyAt`. |
| `Kryptonian` | The API: state access, `grant` (claims the ONE Primary slot), `revoke`, `reconcile` (fixed-id transient modifiers from `empowered()`), the per-tick body (Solar Energy once a second, sun healing / feeding, fire + air), lifecycle. |
| `KryptonianDamage` | ALLOW_DAMAGE: /kill + void pass; weakened/burnt out = full damage; falls, fly-into-wall, fire, lava, hot floor, drowning, freezing, suffocation, cactus/berry, starving = none; everything else x0.2 (cancel-and-reissue); v0.14.16: a carried creature deals no damage and takes none from the carry, a set-down one no fall damage. AFTER_DAMAGE: melee knockback. |
| `Kryptonite` | Every 10 ticks: ore/block within a 5-block cube (chunk-section palette pre-check), shard item entities or anyone holding one within 6, a shard in his own inventory. Sets `weakened`; lingers 2 s. Weakness II + Slowness II, 1 magic dmg/s, -5 solar/s. |
| `KryptonianFlight` | Server half of flight: `mayfly/flying`, lands on ground contact (10-tick lift-off grace) or when the client drops vanilla flight, trail particles, sonic boom (position-delta speed >= 1.5 b/t, re-arms under 0.9). |
| `KryptonianAbilities` | The twelve moves (v0.14.16); one `begin()` gate (power, kryptonite, burn-out, cooldown, solar); per-player sessions for held / multi-tick moves; `clear()` / `clearSessionState()`. |
| `KryptonianAbilityManager` | Slot dispatch; Shift read server-side (`isShiftKeyDown`). `idsOf(slot)` = [plain, shift] for the HUD. |
| `KryptonianCombat` | Targets (never self, squad-mates, creative players; players only with PvP), boss cap (8% max HP, no knockback), cone, radial, crater (needs `abilityTerrainDamage`, hardness <= 5, no block entities), shake. |
| `worldgen/KryptoniteCrater{Structure,Piece}` | v0.14.13: the rare world-generated crater (Meteor Core + ore), placed like Mjolnir's crater (`structure_set/kryptonite_crater.json`, spacing 100 / separation 40 / frequency 0.5). |
| `meteor/MeteorManager` | (v0.14.13: no nightly roll any more) `summonNear`, `launch`, scheduled impacts, `impact` (crater + core + ore). |
| `meteor/KryptoniteMeteorEntity` | The fireball: moves along a straight line, particles, never saved. Purely visual. |
| `item/*`, `block/*` | Kryptonite ore / block, Meteor Core, Kryptonite Shard, Kryptonian Crystal. |
| `KryptonianMod` | One `initialize()` from `ProjectHeroMod`: items, damage, payload + receiver, JOIN / AFTER_RESPAWN / AFTER_DEATH / world change / DISCONNECT hooks, meteor tick. `clearSessionState()` from `ServerStateReset`. |
| `KryptonianCommand` | `/projecthero meteor [here]`, `/projecthero kryptonian solar <n>` (op). |

Client: `KryptonianHud` (mono style; every bar is the Meter style since v0.18.11, the user's pick, Hairline before), `flight/DirectionalFlight` + `mixin/DirectionalFlightTravelMixin`
(v0.14.16 shared directional flight, local player), `KryptonianBeamRenderer` (heat vision; since v0.17.5 drawn by the shared `eyebeam/EyeBeamFx` look, see `EYE_BEAMS_REFERENCE.md`),
`KryptonianPose` (from `HumanoidModelMixin`; flight pose since v0.18.11: see below), `mixin/KryptonianXRayGlowMixin` (per-viewer outlines),
`KryptoniteMeteorRenderer` (a tumbling 2x kryptonite-ore block + vanilla fire overlay). `FlightPoseHelper` counts
Kryptonian flight as hero flight (body lean); the double-tap is in `ProjectHeroModClient.handleDoubleJump`.

## Passives (always on while `empowered`)

40 max HP (+20), 15 fist damage (+14), knockback resistance 1.0, +40% speed, +0.5 step, +1 reach, ~4-block jump,
safe-fall 1000, 80% damage reduction, the immunities above, no air loss, fire cleared. Sun: `DIRECT` (day, sky at the
eyes, no rain) heals 1 HP / 10 ticks, feeds 1 food / 10 s. (v0.14.16: the 1 HP / 40 ticks shade trickle is gone.)

**Regeneration III (v0.14.16)** replaces v0.14.15's permanent Regeneration I: `Kryptonian.tickRegeneration` (every
tick) adds one infinite, ambient, particle-less Regeneration (amplifier 2) while empowered AND health < max AND solar > 0,
and removes it the tick any of those stops being true. `tickSolar` charges 1 solar a second while our instance is on.
An old save's infinite ambient amplifier-0 instance is cleared by `reconcile`. A potion's Regeneration is left alone.

Solar Energy per second (v0.14.18, +50%): DIRECT 6, SHADE (day, no direct sun) 1.5, NIGHT 0.75, DARK (underground, Nether, End) 0.375.
**v0.14.16:** max 100 (saved values above are clamped on join and in `tickSolar`); `KryptonianState.lastDrain` is set
by every drain (`spendSolar` with a cost > 0, flight 0.1/s, Regeneration III 1/s, kryptonite 5/s, the Solar Flare).
**v0.14.17:** the refill delay is gone (`SOLAR_REGEN_DELAY` / `solarRegenPaused` removed): every second `tickSolar` adds
the sun's rate minus the running drains (flight, Regeneration III); `lastDrain` is now informational only. Gametests pin
the rate per player with `Kryptonian.setSolarGainForTests`. Flying with an empty bar drops him
(`flight_no_solar`), and the take-off payload is refused on an empty bar (`KryptonianMod`). HUD: the Solar bar is
always the plain gold (green near kryptonite).

## Moves (v0.14.16 layout)

| Key | Move | Numbers | Cost | Cooldown |
|---|---|---|---|---|
| R (tap) | Punch Combo (v0.18.11; was one 32-damage punch) | 12, 12, 14 and an uppercut for 28 to the aimed target (6 blocks, with a step in); half to others in a 4-block 90-deg cone. 6 ticks between blows, 20 ticks to go on | 5 for the whole combo | 3 s after the uppercut, 0.75 s per blow if it lapses |
| R (hold) | Charged Punch (v0.18.11) | 24 to 44 (6 to 20 ticks held), launch 2.5 to 5 b/t, 6 to 12 in 3 blocks round it | 8 | 4 s |
| Shift+R | Thunderclap | 20-block 80-deg cone, up to 20 dmg (50% at the far end), knockback 3.0 + 0.4 up, Slowness VII + Weakness II 2 s | 5 | 8 s |
| G | Heat Vision (hold) | 32 blocks from the eyes; 4 dmg every 5 ticks (burst), 5 s fire; sets blocks alight every second (terrain damage on); no time limit (v0.17.5: ends on key-up or when Solar runs out); needs 1 to open | 1/s (0.5 per 10 ticks from age 0) | 3 s after release |
| Shift+G | Ground Pound (id `ground_slam`) | grounded: slam now (75%); airborne: dive at 2.6 b/t, slam on landing (75% -> 100% after 20 ticks of dive). 30 dmg in 7 blocks, lift 1.0; 2.5-block crater (30 blocks max) | 10 | 8 s |
| Z | Freeze Breath (hold) | 12-block 60-deg cone, 5 dmg every 5 ticks, frozen + Slowness IV 6 s; source water -> frosted ice, fire out; max 6 s; `breathing` flag drives the pose | 1/s | 4 s after release |
| Shift+Z | SOLAR FLARE | needs a FULL 100, spends all of it at the start; 40-tick charge; 120 in 12 blocks (falloff to 60%), knockback 3.5, lift 1.0, 8 s fire; 4-block crater (80 max); then **powerless 30 s** (`depoweredUntil`: `empowered()` false = no moves / flight / Regeneration / damage reduction / passives / solar) with Slowness IV, Weakness IV and Blindness for the first 6 s; X-Ray switched off | 100 | 90 s |
| X | Super Dash | 28 blocks at 2 b/t along the look (flat-ish on foot), 20 dmg + 2.5 knockback to everything within 1.8; resumes flight if flying; 24-tick cap. Nothing in flight (v0.18.2) | 3 | 3 s |
| Shift+X | Sonic Uppercut (`SonicUppercut`, v0.18.11; was Sky Launch) | shoots 24 blocks along his look at 2.2 b/t (on foot never downward), scoops up everyone within 1.1 (max 8, carried in front of the fist), at the end 26 to each once + launched 1.7 b/t, shockwave 10 in 4.5 blocks for the rest; ends flying (if he has solar). Bosses / wider than 4.5: the 26 in passing, not carried | 6 | 8 s |
| C | Super-Speed Barrage | 8 hits, one every 3 ticks, into a 4.5-block 70-deg cone: 3 each (targets' motion damped, "pinned"), the 8th a 12-dmg haymaker, knockback 2.8 + 0.5 up | 5 | 6 s |
| Shift+C | Meteor Strike | grounded: launched 12 blocks up, dive at the apex (or after 30 ticks); airborne/flying: dive at once. Dive target = looked-at block below him (48 range), else the ground 16 blocks ahead; 3 b/t; impact on ground / wall / water / within 1.2 / after 60 ticks: 28 in 6 blocks (falloff), knockback 2.2, lift 1.1, 4 s fire, 2.5-block crater (24 max) | 10 | 12 s |
| V | X-Ray Vision (toggle) | `KryptonianState.xray`; living things within 48 outlined via `mixin/KryptonianXRayGlowMixin` on `Minecraft#shouldEntityAppearGlowing` (owner's client only) + topped-up ambient Night Vision; off on kryptonite / Solar Flare / revoke / respawn | free | none |
| Shift+V | Pick Up / Set Down | pick up (6 blocks, width <= 4.5, not bosses / riders / squad-mates / already carried), no time limit; held at eye + 2.2 + width/2 along the look (pitch-limited so it never sinks into his feet), half the gap closed per tick (snap beyond 8), faces him, navigation / target cleared, creepers defused. Carried: its damage to anyone and its in-wall / cramming / fall damage are vetoed (`KryptonianDamage`). Shift+V again: set down on the first free floor in front (ahead, +1, +2, -0.5, own column; 64 blocks down), zero velocity, 30 s fall-damage immunity (`SAFE_LANDING`). V or attacking it (`AttackEntityCallback`): throw 3.0 b/t -> 24 to it, 18 in 3 blocks | free | 4 s from a throw, 1 s from a set-down |

Key-repeat: `KryptonianAbilityManager` ignores a "pressed" for a slot still held (no release since, within 25 ticks), so
a held V cannot flicker X-Ray. Bosses (max HP >= 300 or `TitanCombat.isBoss`) take at most 8% of max HP per hit and are
never knocked back.


## The v0.18.11 moves (`KryptonianMoves`)

The user: "revamp superman a bit to make him have more moves basically and also make him more fun to play". Everything pays through
`KryptonianAbilities.begin`, so kryptonite, the Solar Flare burn-out, cooldowns and an empty bar stop all of it. `idsFor(player, slot)` /
`holdId(player, slot)` say what a key does right now (HUD, move list).

| Key | Move | Numbers | Cost | Cooldown |
|---|---|---|---|---|
| R in flight | Flying Punch | lunge 16 blocks at 2.6 b/t, 30 and a launch of 3.0, 8 in 3 blocks round it; flight carries on | 5 | 4 s |
| C in flight | Fast Passes | up to 5 passes at 2.6 b/t through enemies within 24 blocks (the one he looks at first): 9 each, 16 for the last | 10 (nothing without a target) | 10 s |
| R holding | Pummel | 5 every 6 ticks while held, at most 8 a hold | 0.5 each | none |
| G holding | Point-Blank Heat Vision | 5 every 4 ticks for 20 ticks, 4 s fire | 4 | 8 s |
| X holding | Sky Slam | 14 blocks up, 34 to it and up to 14 in 5 blocks, small crater (terrain damage on) | 8 | 12 s |

| Z (tap, up to 6 ticks) | Gust (`KryptonianFeats`) | 14-block 70-deg cone, 6 dmg, knockback 3.2 falling to half, lift 0.35, puts out fires on them | 3 | 4 s |
| Z (hold) | Freeze Breath, now freezing | as above, and every hit adds one shared `FrostStacks` layer (5 = frozen solid, never bosses); any punch shatters the ice: +16 (8 to a player), once per freeze | 1/s | 4 s |
| R in Heat Vision | Heat Sweep | the beams swing 100 deg in 10 ticks, 14 blocks, 14 dmg + 5 s fire, each target once; the beam's own damage pauses meanwhile | 6 | 6 s |
| Shift+V, nobody to grab | Heavy Throw | `KryptonianChunkEntity` (the Hulk's chunk look), held up to 60 s, thrown at 2.6 b/t: 26 in 4 blocks, knockback 1.6 | 8 | 8 s after it leaves his hands |
| passive | Sun power | above 75 Solar Energy: x1.15 on every move (before the boss cap) and on bare fists; nothing shows on his body (the gold glow was removed, user 2026-12-26) | | |
| passive | High sun | flying at Y 200+ in the Overworld by day with open sky: 15 Solar Energy a second (rain ignored) | | |

- **Tap or hold:** R and Z are decided when the key comes up (tap) or once it has been down long enough (hold), never both. V acts at once. While
  carrying, V always hurls.
- **The hold:** peaceful until the first blow, then `GRAB_FIGHT_TICKS` (4 s) and it slips free. A held player breaks out with 6 taps of
  Sneak at any time (8 s before he can grab again). Let go on death, logout, dimension change, a teleport of either (his > 20 blocks in
  a tick, a held player's > 8 from the hold spot), kryptonite and burn-out.
- **Carrying in flight:** the server moves the creature by his own movement first, then closes the gap, and every client pins it to his
  hands (`KryptonianPose.tickCarried`), so it no longer trails behind at speed.
- **The chunk** digs a pit only with terrain damage on, where he may build, outside every structure, guarded crater and running event;
  never containers, unbreakable or very hard blocks; no drops. It is never saved and falls apart when nobody holds it. C, Shift+R, Shift+G,
  Shift+Z, Shift+C and Shift+X drop it first.
- **Sonic Uppercut** carries with collision (`SonicUppercut.slide`, server and clients), so nobody is pushed into a block; one that ends up more
  than 3 blocks behind its place is behind a wall: it takes its blow there and is let go. Every creature takes one blow, and its fall is
  harmless. The ids and direction are synced (`KryptonianState.scoop`, session only). Hitting a wall ends it early with the blow. Whoever or
  whatever he holds is let go first.
- **Removed 2026-12-26 (user):** Sky Launch, the Moonshot (hold Shift+X) and Super Speed (hold V). Their cooldowns are dropped from old saves
  (`KryptonianState.RETIRED`). From the Moon he flies home himself: above the sky limit into space, then down to Earth.
- **Bosses** take the damage (8% of max HP a hit at most) and are never launched, lifted or grabbed.

### Damage a second on one target (raw, before armour)

| | Old | New | For comparison |
|---|---|---|---|
| R | 32 (+12 splash) every 3 s = 10.7 | combo 66 every 3.9 s = 16.9; charged 44 every 5 s = 8.8 | Sentry's R: 22 every 0.4 s = 55 |
| Bare fists | 30 | 30 (34.5 sun-powered) | Thor's Mjolnir 22 a swing |
| G | 16 | 16; with the sweep every 6 s about 17 | Sentry's gaze 16 |
| Z | 20 (breath) | 20; gust 6 every 4 s = 1.5; one shatter +16 a freeze | |
| Shift+V, no target | -- | chunk 26 every 8 s = 3.3 | the Hulk's boulder |
| All of it, sun-powered | -- | x1.15 (combo 19.4, charged 10.1) | |
| R in flight | 10.7 | 30 every 4 s = 7.5 | |
| C in flight | barrage 33 every 6 s = 5.5 | 52 every 10 s = 5.2 | |
| Shift+X | 8 every 6 s = 1.3 | 26 every 8 s = 3.3 to everyone on the way | |
| A whole hold (R, G, X) | 24 (the throw) | up to 99 in 4 s, then 12 s for the slam | Sentry's Sunfall 34 every 7 s, ultimate 150 |

## Flight

Double-tap jump in the air -> `KryptonianActionPayload.TOGGLE_FLIGHT`. Client model (v0.14.16: the shared
`client/flight/DirectionalFlight`, numbers in `flight/DirectionalFlightModel#kryptonian`): W / S fly forward / backward
along the look (20 / 65 / 100 b/s cruise / sprint / boost, see `FLIGHT_SPEEDS.md`), turning around at the old brake rate (0.35 of the gap/tick),
A/D strafe (70%), Space/Sneak 0.6 b/t vertical, coast to a hover (0.08). Big outside pushes (> 0.6 b/t off the model, or
any server velocity packet) are adopted. Dash and Slam stop flight while they
run (the server launches him) and Dash restores it; the Sonic Uppercut always ends in flight.

## The Kryptonite Meteor

**v0.14.13:** the nightly meteor described below is gone -- the meteor is now the rare world-generated
`KryptoniteCraterStructure`. The falling-meteor code remains only for the operator command `/projecthero meteor`.

Overworld dusk (day time 13000-14000, once per day): 20% chance (guaranteed on the 6th meteor-less night) to schedule
one 400-8400 ticks later near a random online player, 80-200 blocks away (up to 8 tries for dry land). Chat line to
the whole Overworld + direction/distance to that player. Fall 100 ticks from ~140 above. Impact (scheduled by game time,
independent of the entity): `explode` power 3 with `ExplosionInteraction.NONE`, bowl radius 4 x 2.8 deep + the column
above cleared (never block entities, unbreakable blocks, fluids), floor scorched (magma / blackstone / basalt / coarse
dirt), some fire, **one Meteor Core** at the centre (loot: exactly one Kryptonian Crystal, never itself) and up to 10
kryptonite ore around it. Static state (pending impacts, roll day, pity counter) is dropped by `ServerStateReset`; a
meteor in flight at shutdown never lands.

## The Superman Suit (v0.14.9)

A craftable four-piece armour set from the user's `superman.bbmodel` (`3d minecraft models/kryptonian/`) that **only a
Kryptonian can wear**. No powers of its own.

**v0.17.7 (user: "Make the superman boots apart of the leggings, similar to how you made the sentry suit, and then remove the
superman boots item"):** two pieces now, chestplate + leggings (the helmet went in v0.14.10). The leggings draw the boot bones too
(`SuperheroArmorRenderer.applyBoneVisibilityBySlot`, LEGS pass, `SupermanSuitItem` only). Armour chest 7 + leggings 8 = 15 (the
boots' 3 moved into the leggings), no toughness; solar bonus +25% per piece (`SOLAR_BONUS_PER_PIECE = 0.5 / PIECES`), full suit
still +50%. The `superman_suit_boots` item, recipe, model, icon and lang key are gone. Old saves: `item/LegacyItemIds` (run by
`LegacyItemIdMixin` / `LegacyItemIdDefaultedMixin`, the v0.15.6 Iron Man rename redirect) loads `superman_suit_boots` as
`superman_suit_leggings`; if that pair is still worn in the feet slot, `SupermanSuit.fixMisplacedPieces` (from `tick`) moves it to the
legs slot if free, else into the inventory / drops it. `piecesWorn` only counts a piece in its own slot. The notes below predate this.

| What | Where |
|---|---|
| Material, items, the wear rule, the pop-off tick, the dispenser behaviour | `SupermanSuit` (items registered from `KryptonianItems.initialize`, creative tab after the meteor blocks) |
| Item (right-click refusal, tooltips) | `item/SupermanSuitItem` (`SuperheroArmorItem`, set id `superman`) |
| Armour-slot / shift-click / creative-screen refusal | `mixin/LivingEntitySupermanSuitMixin`: a non-Kryptonian player's `getEquipmentSlotForItem` for a suit piece is `MAINHAND`, so `ArmorSlot.mayPlace` says no; both sides (the power is synced) |
| The cape | client `kryptonian/SupermanCapeLayer` -- since v0.14.21 a thin subclass of the shared `render/FlowingCapeLayer` (Thor's cape uses the same), registered in `KryptonianClient` via `FlowingCapeLayer.register`; when it shows: `SupermanSuit.wearsCape` |
| Assets / recipes | `scratchpad/gen_superman_suit.js` (re-runnable); lang `scratchpad/lang_v0149_kryptonian.js` |

- **Stats:** netherite: 3 / 6 / 8 / 3 armour, toughness 3.0, knockback resistance 0.1 (per piece), enchantability 15,
  durability x37 (netherite), fire-resistant item, repaired with diamonds. Leather equip sound (it is cloth).
- **Recipes** (shaped; never kryptonite): Helmet `BDB / G G` (B blue wool, D diamond, G gold ingot); Chestplate
  `R R / DSD / BBB` (R red wool, S gold block); Leggings `GRG / B B / D D`; Boots `R R / D D`. 7 diamonds for the set.
- **Kryptonians only:** armour slots / shift-click / hotbar swap / creative screen refused (mixin above); right-click
  refused with an action-bar line; dispensers fit it only onto a Kryptonian (or an armour stand) with that slot free,
  otherwise shoot it out (vanilla's armour dispense would have put it in a non-Kryptonian's main hand). Anything that
  still gets it onto a non-Kryptonian (commands, losing the power while wearing it) is caught by `SupermanSuit.tick`
  (top of `Kryptonian.tick`, every player every tick): the piece goes into the inventory, or drops at his feet if it
  is full, with "The Superman Suit slips off". Mobs are not policed (only players can be Kryptonians).
- **Model:** `geo/superman.geo.json` = `moon_knight.geo.json`'s skin rig (base +0.3, layers +0.3 over the model's
  0.5 / 0.25) plus boot cubes (bottom 4 px of each leg, 0.35 / 0.6). The skin has **no head art**, so the helmet is
  invisible (tooltip says so): the wearer's face shows.
- **The painted cape removed:** the skin painted a flat red cape with a yellow shield on the second layer -- the whole
  Body Layer (uv 16,32: back face, side-face edges, top face's back edge + shoulder straps, bottom edge) and the back of
  both leg layers (uv 0,32 / 0,48: back face, the column either side, the top face's back row). The generator clears
  those pixels, so the blue base layer shows through. What is left on layer 2: the arm bands and the red boot cuffs.
- **The real cape** (`textures/entity/superman_cape.png`, 64x48, the removed cape's red 168,17,53 and gold 251,171,52;
  left half outside with the shield (v0.18.11: the chest's S, see below), stamped mirrored because the cape's u runs from the wearer's right; right half the
  lining). Since v0.18.11 it is simulated cloth (`CapeFabrics.SUPERMAN`: broad, light and lively, 1.25 blocks), with a collar strip
  over the shoulders. It answers his real movement in every state (walking, flying any way, boosting, stopping, falling), with no
  flight code of its own. See `docs/CAPE_PHYSICS_REFERENCE.md`. Shows whenever the Superman chestplate is worn (not when invisible).

### v0.18.11: the Black Superman Suit, and the chest S on both capes

- **Black Superman Suit** (user's pick): `black_superman_suit_chestplate` / `_leggings`, the same `SupermanSuitItem` with `black() == true`
  (set id `superman_black`). Only the look differs. Every rule asks for the class, so the wear rule, the sun, the full-suit bonus, the
  hero name and dispensers need nothing extra, and the two suits mix freely. The cape goes with the chestplate (`SupermanSuit.isBlack`).
- **Skin:** "DCEU Superman Black Suit Henry Cavill" by JosephTheOne, https://www.planetminecraft.com/skin/dceu-superman-black-suit/, kept
  unmodified in `docs/reference/kryptonian/`. No head art and no painted cape, so it is used pixel for pixel on `superman.geo.json`.
- **Getting it:** suit piece + black dye; back with red or blue dye. `SupermanSuitDyeRecipe` (JSON type `projecthero:superman_suit_dye`,
  the fields of a shapeless recipe) keeps every component: wear, enchantments, name.
- **The S on the capes** is read off that suit's own chest (both skin layers) by `scratchpad/gen_superman_capes.js`, 2 texels a pixel,
  stamped mirrored so it reads right from behind. The red cape has one texel of darker cloth round it, or the red edge melts into the
  cape; the black cape has the dark silver of the chest and black between. Rerun the script after changing a suit texture.
- Test pictures and film: `scratchpad/superman_black/` (harness), `docs/screenshots/v0.18.11/superman_black/`.

## Wiring checklist used

ModAttachments, HeroTiers (hasHeroTier, HERO_KEYS, holdsHero, revokeHero, hasIncompatibleWith), PowerGrants (key +
grant), AbilityRouter (branch + serverTick), HeroCommand (revoke + error text), ProjectHeroCommand, ProjectHeroMod
(one `KryptonianMod.initialize()`), ServerStateReset, ModCreativeTab, HeroIdentity + SquadScreen colour,
PowerInfoScreen, HeroPackGuide (CH_KRYPTONIAN, CHAPTER_POWER_BASE +1, `HeroPackGameTests` count), client mixins json,
FlightPoseHelper, HumanoidModelMixin, ProjectHeroModClient (init + double-tap), lang via
`scratchpad/lang_v0148_kryptonian.js`, assets/data via `scratchpad/gen_kryptonian.js`.

## v0.18.7 S tier: natural diamond armour

Natural 20 armour / 8 toughness through the shared `combat/HeroNaturalArmour`; any armour item of this power is cosmetic (0 armour) apart from a +30% refill of its own meter. Per-power table: `docs/HERO_TOUGHNESS_REFERENCE.md` ("S tier: natural diamond armour, cosmetic suits").

## v0.18.11: the Heat Vision look and Shazam's flight

- **Heat Vision** looks like the user's reference video: `EYE_BEAMS_REFERENCE.md`, "the solid beam". Damage, range, cost and keys unchanged.
- **Flight** (user: "give him the same flying animations as shazam"): sprint-flying puts both fists out in front, body flat, and in first
  person both fists rise into view. `client/flight/FistsForwardFlight` holds the blend, the pose and the first-person hands, moved out of
  `ShazamPose` unchanged; each power has its own instance. The old one-fist-forward pose is gone, cruising included. Hover, cruise,
  backwards, sideways, take-off, boost and landing already came from the same shared lean and `FlightFeel.KRYPTONIAN` as Shazam's.
- First person: `mixin/ItemInHandRendererKryptonianMixin` (a held item dips away, then the fists rise; a move lowers the fists).
- Moves are applied after the flight pose, so they win and blend back; the held Freeze Breath pose now eases in and out over 3 ticks.
- Harness: `scratchpad/SupermanFilmHarness.v01811.java.txt`, films `scratchpad/superman_film_v01811.js`, in `docs/screenshots/v0.18.11/superman/`.
