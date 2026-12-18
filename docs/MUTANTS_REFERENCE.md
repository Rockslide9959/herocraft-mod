# Mutants (v0.18.2)

Design: `MUTANTS_DESIGN.md`. Wolverine: `WOLVERINE_REFERENCE.md`.

## The X-Gene
`com.projecthero.mod.mutant`

- **Dormant X-Gene**: crafted from a Regeneration potion, a Strength potion, a Fermented Spider Eye, a Golden Apple and a Glass Bottle (`XGeneRecipe`, any order, longer and stronger potions count). Drinking it works half the time; otherwise a minute of sickness and no power.
- **Awakened X-Gene**: a Dormant one smelted for 10 minutes. Always works.
- `Mutants` is the pool. A Mutant power registers itself with `Mutants.register(new Mutant(key, holds, grant, burst, colour))`. Every Mutant has the same chance, never the one you already are.
- `MutantAwakening` is the scene: folding over (14), the burst (72), done (112 ticks). Untouchable meanwhile. `burst` is the power's own server-side particles and sounds; `MutantAwakeningClient.register` / `registerPose` add client-side drawing and the pose afterwards.
- `MutantClip` (client) holds third-person clips with elbows, knees and a squat.

The Bone Claw Serum has no recipe any more. The item still works.

## Rogue
`com.projecthero.mod.rogue`. All numbers are in `RogueConfig`.

| Class | What |
|---|---|
| `Rogue` | The API: grant, revoke, awaken, hits, body attributes, the tick |
| `RogueState` | Synced state. No default value is created for other players: read it through `Rogue.peek` |
| `RogueMoves` | The keys. `state.move` is what plays; the client animates from it |
| `RogueSteal` | Who gives what, holding and using it |
| `RogueStolenList` | Every stolen move. `RogueStolenMoves` has the shapes (ray, cone, burst, lunge, channel) |
| `RogueDamage`, `RogueWeakenedMixin` | Her toughness, bare punches, a robbed player's weaker hits |
| `RogueAbsorb` (v0.18.5) | The per-target Absorb Meter, fills, Total Drain |
| `RogueMemories`, `RogueMemoryAdvancementMixin` (v0.18.5) | Every player's log of notable moments; what a fill shows her |
| `RogueNet` (v0.18.5) | Meter, flash, glimpse and wheel packets |
| client `RoguePose`, `RogueHud` | Third- and first-person animation, HUD |
| client `RogueFx`, `RoguePsycheWheelScreen`, `RogueGlimpseGlowMixin` (v0.18.5) | Meters over heads, the flash silhouette, the psyche wheel, glimpse glow |

**Two steps.** The `kinds` drained and `awakened` stay on the player when the power is lost.

| | Draining Touch | Awakened |
|---|---|---|
| Extra health | 10 | 20 |
| Melee | +5 | +12 |
| Damage taken | -20% | -60% |
| Fall damage | -50% | none |
| R | 6.4 / 6.4 / 11.2 | 17 / 17 / 19; third hit launches, drops a shield |
| G gloves on | Grapple Throw 8 | Grapple Throw 15 |
| Z | Ground Slam, 12 | Meteor Slam, 24 plus 15 around it |
| Shift+Z | Life-Force Nova | Everyone at Once, dive 50 plus 18 around |
| X | Power Dive 9.6 | Flying Punch 19, 20 blocks |
| Shift+X | Brawler Roll | Liftoff, 14 around |
| Shift+C | Wrecking Throw 10 | Wrecking Throw 16 |
| Flight | no | 17 / 45 / 65 |

She awakens after filling the meters of 10 kinds of mob, then **Totally Drains** a boss (25% health or less). Anything with 150 or more max health, or on the mod's boss list, counts as a boss.

**Moves (v0.18.5 rework, `docs/ROGUE_MOVESET_PROPOSAL.md`; v0.18.7 Awakened damage raised to the A-tier powers Shazam / Vision, Draining Touch unchanged; each number is `{Draining Touch, Awakened}` in `RogueConfig`):** R 6.4, 6.4, 11.2 / Awakened 17, 17, 19 (2 s). G held up to 4 s: 2.5 a pulse (every 10 ticks, 8 Awakened), heals 2.5, meter +25 a pulse; let go to throw; gloves on it is Grapple Throw (8 / 15). Z Ground Slam 12 / Meteor Slam 24 + 15 within 4 blocks (16 s). Shift+Z Nova 3 s aura 3 per half second, 6 blocks (90 s) / Everyone at Once: every held move at 75% then a 50 + 18 dive (120 s). X 9.6 / Flying Punch 19 (6 s / 5 s), through 3. Shift+X roll 0.4 s untouchable, +4 next hit (4 s) / Liftoff 14 around, then flight (8 s). C the selected stolen move. Shift+C Wrecking Throw, the Geokinesis boulder with the aimed block, 10 / 16 within 3 blocks (8 s), or throws whoever she holds. V gloves. Shift+V psyche wheel.

**Gloves off:** +1.5 damage and 1.5 healing per punch; every touch slows 1 s and fills the target's meter. Squadmates, her pets and villagers touching her lose 1 a second, never below 4 health. This ignores squad friendly fire on purpose, but not creative mode or a server without PvP. Grabbing and stealing follow the normal friendly fire rules (`HeroTargets.canHarm`). **Gloves on:** no absorbing at all.

**Absorb Meter:** per target, 0-100. Punch 12, R 15/15/25, G 25 a pulse, X 20, Nova 60 over 3 s, all times `RogueAbsorb.rate` (10% slower per psyche, floor 60%). Drains 5/s after 5 s. A fill: random move from `RogueSteal.pool` (technology left out, v0.18.7), extra 4/8/12 damage, a robbed player hits at 80/70/60% for 10 s, memories, the flash, and it counts as a drained kind. Three fills per 2 minutes per target.

**Stealing:** up to 3 borrowed moves for 60 s each (the oldest goes), `RogueState.selected` picks C. Up to 4 permanent psyches (they stay with the player like the awakening). A psyche boss move has no use limit but a 30 s cooldown.

**Total Drain:** G held the full 4 s, gloves off, on a target at 25% or less (`canTotalDrain`). Nothing of hers may take it below 1 health meanwhile. Knocked out: 1 health; a mob suppressed + Slowness X 10 s; a player Slowness III + Weakness II 30 s, no powers 60 s, not again by her for 20 minutes. One move from its pool becomes a psyche: one choice is kept at once, several open the wheel (`RogueState.offer`, 60 s).

**Memories:** `RogueMemories` logs advancements (mixin), structures (polled every 2 s, only while a Rogue is online), deaths, kills of players and bosses, dimension changes. A fill on a player shows the last 5 of the past 10 minutes; a mob makes its kind within 48 blocks glow for her 10 s; a boss glows 20 s and shows its target.

**With Gambit:** `GambitDuo.rogue` is set in `RogueMod`; see `GAMBIT_REFERENCE.md`.

**Commands:** `/projecthero power tune rogue awaken | cooldowns | steal <id>`.

**Technology gives nothing (v0.18.7, the user's rule):** `RogueSteal.TECH` = Iron Man, Max Steel, Cyborg, Blue Beetle, the Punisher, the five Rangers, the Omnitrix. The power is in the suit or gadget, not the person, so `RogueSteal.pool` leaves them out. The meter still fills, hurts, weakens (`WEAKENED_FACTORS`) and takes memories; a Total Drain still knocks them out. A non-tech power on the same player (a Mutation) is still taken. All tech and nothing else: no move, no fallback, a grey `message.projecthero.rogue.tech`. Magic items (Green Lantern, the Miraculous, Doctor Fate, Arthur) and Black Panther stay stealable. Their `hero(...)` lines stay in `RogueStolenList` so moves borrowed or kept as psyches before v0.18.7 keep working; only new ones stop.

**Adding a Hero-Tier power?** Give it a `hero("<key>", ...)` line in `RogueStolenList` and a name `projecthero.rogue.stolen.hero.<key>`, or put its key in `RogueSteal.TECH` if the power is a suit or gadget. `RogueGameTests` fails if it is neither.

### Players: Hero-Tier
<!-- hero -->
| Power | Stolen move |
|---|---|
| The Power of Thor | Chain Lightning |
| Tony Stark (Iron Man) | nothing: technology (was Repulsor Blast) |
| Spider-Man | Web Yank |
| The Punisher | nothing: technology (was Burst Fire) |
| Wolverine | Claw Flurry |
| Rogue | Southern Haymaker |
| Gambit | Kinetic Card |
| The Hulk | Thunderclap |
| Moon Knight | Crescent Darts |
| Super Soldier | Shield Charge |
| Nova | Nova Blast |
| Ghost Rider | Hellfire |
| Silver Surfer | Cosmic Blast |
| Black Panther | Vibranium Knife |
| Vision | Mind Stone Beam |
| Adam Warlock | Quantum Blast |
| Sentry & the Void | Solar Flare |
| The Symbiote | Symbiote Tendril |
| Green Lantern | Hard-Light Blast |
| Kryptonian | Heat Vision |
| Speed Force Speedster | Lightning Throw |
| Cyborg | nothing: technology (was Sonic Cannon) |
| Blue Beetle | nothing: technology (was Plasma Cannon) |
| Starfire | Starbolts |
| Raven | Dark Bolt |
| Beast Boy | Beast Pounce |
| Shazam | Living Lightning |
| Doctor Fate | Bolt of Fate |
| Max Steel | nothing: technology (was Turbo Cannon) |
| Titan Shifter | Titan Stomp |
| One For All | Detroit Smash |
| Undead (Undead) | Blood Bullet |
| Saiyan | Kamehameha |
| Spin | Golden Spin |
| Arthur Pendragon | Excalibur Beam |
| Omnitrix | nothing: technology (was Pyro Blast) |
| Stand (Star Platinum) | Stand Barrage |
| Stand (The World) | Time Crawl |
| Stand (Tusk) | Nail Shot |
| Stand (Mandom) | Rewind |
| Ladybug | Yo-yo Strike |
| Cat Noir | Cataclysm |
| Rena Rouge | Flute Throw |
| Hawk Moth | Butterfly Swarm |
| Carapace | Shield Throw |
| Pegasus | Horseshoes |
| Viperion | Lyre Blast |
| Multimouse | Mouse Flurry |
| Queen Bee | Venom Sting |
| Ryuko | Lightning Dragon |
| Red Ranger | nothing: technology (was T-Rex Zord) |
| Black Ranger | nothing: technology (was Para Zord) |
| Blue Ranger | nothing: technology (was Stego Zord) |
| Green Ranger | nothing: technology (was Raptor Zord) |
| Pink Ranger | nothing: technology (was Tricera Zord) |
| Hellflame (Endeavor) | Hellflame |
| Overhaul (Overhaul) | Overhaul |
| Engine (Ingenium) | Recipro Burst |
| Dark Shadow (Tsukuyomi) | Dark Shadow |
| Erasure (Eraser Head) | Erasure |
| Explosion (Ground Zero) | Explosion |
| Zero Gravity (Uravity) | Zero Gravity |

### Players: Mutations
<!-- power -->
| Mutation | Stolen move |
|---|---|
| super strength | Ground Pound |
| laser vision | Laser Vision |
| flight | Sky Rush |
| super speed | Speed Flurry |
| geokinesis | Earth Spikes |
| crystalkinesis | Crystal Spikes |
| electrokinesis | Chain Shock |
| pyrokinesis | Fire Bolt |
| cryokinesis | Frost Breath |
| telekinesis | Telekinetic Lift |
| teleportation | Blink |
| super regeneration | Regeneration |
| sonic scream | Sonic Scream |
| invisibility light manipulation | Invisibility |
| spider climbing adhesion | Web Yank |
| elasticity | Stretch Punch |
| density manipulation | Iron Skin |
| shadow manipulation | Shadow Strike |
| energy absorption | Energy Burst |
| shockwave manipulation | Shockwave |
| plant manipulation chlorokinesis | Thorns |
| gravity manipulation | Gravity Crush |
| wind manipulation | Wind Blade |
| water manipulation | Tidal Wave |
| magnetic manipulation | Magnetic Pull |
| size manipulation | Giant Stomp |

### Mobs
Hostile mobs without a trait of their own give Strength (her hits do 15% more), peaceful ones Vigour (heals 6). Ultron and Sentinel machines give Laser, Frost Giants Frost Breath, Darkseid's troops Fireballs, criminals and the Syndicate a Gunshot.

<!-- mob -->
| Trait | From |
|---|---|
| Strength |  |
| Vigour |  |
| Teleport | enderman, endermite |
| Fireballs | blaze |
| Ghast Fireball | ghast |
| Explosion | creeper |
| Arrow Volley | skeleton, stray, bogged, pillager, skeleton horse |
| Gunshot |  |
| Laser | guardian, elder guardian |
| Venom Spit | spider, cave spider, bee, pufferfish |
| Ink Cloud | squid, glow squid |
| Slime Bounce | slime, magma cube, rabbit, frog |
| Fling | iron golem, hoglin, zoglin, polar bear |
| Charge | ravager, goat, phantom, vex, camel, wolf |
| Levitation | shulker |
| Evoker Fangs | evoker |
| Witch's Brew | witch |
| Wind Blast | breeze |
| Frost Breath | snow golem |
| Trident | drowned |
| Wither Touch | wither skeleton |
| Swiftness | horse, donkey, mule, zombie horse, ocelot, cat, fox, silverfish |
| Hard Shell | turtle, armadillo |
| Swimming | dolphin, cod, salmon, tropical fish, tadpole |
| Feather Fall | chicken, parrot, allay |
| Heatproof | strider |
| Echolocation | bat |
| Regrowth | axolotl |

### Bosses
All her hits do 25% more for the minute, and she gets the attack once. Ultron, Sentinel and Darkseid bosses give the beam, Frost Giant bosses the freeze, the Wither, Dragon and Warden their own, every other boss the earthquake.

<!-- boss -->
| Attack | |
|---|---|
| Earthquake |  |
| Annihilation Beam |  |
| Deep Freeze |  |
| Wither Blast |  |
| Dragon's Breath |  |
| Sonic Boom |  |

### Not the real thing
- The World slows everyone within 10 blocks for 3 s. A real time stop belongs to the Stand.
- The Panther knife, flute, shield, horseshoes, Zords and Tidal Wave are the powers' own projectiles and do their own damage.

## Suit
Anyone can craft and wear it; it grants nothing. The icons come from `scratchpad/mutants/rogue_suit.js`.

**v0.18.7 suit v2 (user: use the PlanetMinecraft skin, no normal skin or hair):** the suit is "Anna Marie - Rogue" (planetminecraft.com/skin/anna-marie-rogue, file 12680623, slim; borrowed, ships publicly), drawn as a costume skin over the wearer's own skin by `QuirkCostume` (`RogueItems.texture(slim, bare)` -> `textures/entity/rogue/suit_{wide,slim}{,_bare}.png`), not by GeckoLib (the pieces give no `createGeoRenderer`, and `QuirkSuitArmourMixin` skips the vanilla layer). `scratchpad/rogue/make_rogue_suit_v2.js` clears the head (face, hair, white streak, both layers) and every other hair or skin texel, fills the jacket's back and shoulders from its side face where her hair hung, widens the arms for Steve players, and drops the gloves (arm rows 6 and down, the hand face) for the `_bare` pair. The head piece draws nothing and leaves your hat layer showing. First person: `QuirkFirstPersonArmMixin` draws the sleeve; `PlayerRendererHandMixin` skips the GeckoLib one. The old v0.18.2 painted geo (`geo/rogue.geo.json`, `textures/armor/rogue.png`) is only still registered as the set's visual; its 3D hair, headband and glove cuffs no longer draw.
