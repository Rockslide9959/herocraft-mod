# Adam Warlock (Hero-Tier Primary power, v0.18.2)

Marvel's Adam Warlock: the artificial "perfect being" grown in a cocoon by the Enclave (comics) / the Sovereign (GotG Vol. 3),
first seen in Fantastic Four #66-67 (1967) where he is only called **"Him"**. Bearer of the Soul Gem, which is bonded to him and
feeds on him when he leans on it. His dark future self, **the Magus**, is the corruption he fears.

Package `com.projecthero.mod.adamwarlock` (client `client/adamwarlock`), built on Vision's layout (one state attachment, one API
class, one config class, a moves class, a key router). All numbers in `AdamWarlockConfig`.

**v0.18.7 rework** (user: "Give him 60% damage shrug and diamond level Armour naturally. The armour should be craftable and make him
regen cosmic energy 30% faster and not give any added armour bonuses", plus real VFX for the portals, the blast and the cocoon). The
first pass put his damage in the A tier with Cyborg and Shazam; then the user changed it: "Adam warlock should scale to S tier
abilities. I was mistaken before. Give him 70% damage shrug and S tier damage like superman and Thor". So now the **S tier**: every move
set against Thor's and the Kryptonian's (Superman's) move of the same role, about their average; no single hit over 60 (Thor's cap).

| Role | Thor | Kryptonian | Adam Warlock before | **Now** |
|---|---|---|---|---|
| Melee bonus | +11 | +14 | +20 (fists 21) | **+12 (a punch lands 13**, the user's number) |
| Light ranged (R Quantum Blast) | hurled Mjolnir 22, Palm 22 | thrown 24, punch wave 12 | 24, splash 12 | **22, splash 11** |
| Beam (Shift+R Soul Gem Beam, a hit every 5 ticks) | laser about 16 a second | Heat Vision 4 a pulse = 16 a second | 24 a pulse (96 a second) | **5 a pulse (20 a second)**; it also costs Soul Strain |
| Strong hit (G Cosmic Strike) | Lightning Strike 26 | Strike 28, Punch 32 | 26 | **28** |
| Heavy, armour-ignoring (Shift+G on a big creature) | Execute 28 | Strike 28 | 28 | **26** (ignores armour) |
| AoE (Z Cosmic Nova) | Thunderclap 26 | Slam 30, Clap 20 | 28 | **28** |
| Ultimate (Shift+Z Judgement) | God of Thunder 100 | Solar Flare 120 | drain 8 x8 then 55 | **drain 8 x8 then 60** (124 in all; 60 is the single-hit cap) |
| Debuff hit (C Telepathic Assault) | Storm Call strike 22 | | 16 / bosses 22 | **16 / bosses 22** |
| Soul Siphon (armour-ignoring, heals half) | | | 26 | **24** |
| Cocoon death-save burst | | | 12 | **12** |

Cooldowns and energy costs are unchanged.

## Research -> kit

| Canon power (Discord suggestion) | In game |
|---|---|
| Superhuman strength, speed, agility, reflexes, stamina, durability | Passives: 40 health, 70% off every hit (v0.18.7), diamond-level armour 20 / 8 from the power, +12 melee (a punch lands 13), +20% walk speed, 0.35 knockback resistance, no fall damage, heals 1 health every 50 ticks (Regeneration I's rate; v0.18.7, was every 40); G Cosmic Strike |
| Evolutionary Quantum Cocoon regeneration | Shift+V Quantum Cocoon (heal half, cleanse, clears Soul Strain); the cocoon death save |
| Biological immortality | The **Cocoon death save** (lethal hit -> golden cocoon, back at full health, 5 min cooldown); no hunger, no poison/wither |
| Cosmic energy absorption and manipulation | The **Cosmic Energy** Meter: refills on its own and from hits taken; fire, lightning, magic and explosions are cut a further 50% and refill it |
| Cosmic energy blasts | R Quantum Blast; Z Cosmic Nova |
| Matter manipulation and transmutation | Shift+G Transmutation (blocks in a small area change into related blocks; small creatures turn to gold) |
| Cosmic awareness | V Cosmic Awareness (every creature and player within 48 outlined for you only, a count in chat) |
| Quantum magic and cosmic sorcery | Portals, transmutation and the Nova are his quantum magic; Shift+Z Soul Gem Judgement |
| Teleportation and portal creation | X Quantum Step (blink to where you look); Shift+X Quantum Portal (a linked pair: here and where you look) |
| Telepathy and psychic resistance | C Telepathic Assault (confuses mobs into fighting each other, stuns); passive immunity to Nausea, Blindness and Darkness |
| Soul Gem (MCU/comics) | Shift+R Soul Gem Beam, Shift+C Soul Siphon, Shift+Z Soul Gem Judgement |

Weaknesses: the **Soul Strain** meter (the Soul Gem's symbiotic toll) and the **Magus** stage at high strain.

## Getting it

**Sovereign Birthing Pod** (craftable, Epic): Gold Block / Emerald / Gold Block, Echo Shard / Nether Star / Echo Shard,
Gold Block / Emerald / Gold Block. Right-click to use: you are sealed in the golden cocoon for 5 s and come out as Adam Warlock
(Thor-level cost: a Wither kill and an Ancient City trip). Takes the Primary slot; unique-powers aware; never from random serums.
Operators: `/projecthero power grant adam_warlock <player>`.

## Bars (HUD bottom-right, like Vision's)

- **Cosmic Energy** (Meter, yellow, 0-100): +4 a second (every refill x1.3 in the full armour set, v0.18.7); +25% of every hit taken (before his resistance); fire / lightning /
  magic / explosion hits are cut a further 50% and refill 50% of the hit. Halved refill while Strained.
- **Soul Strain** (Gauge, green -> yellow -> red -> purple, 0-100). Only the three Soul Gem moves raise it. It falls 5 a second once
  no Soul Gem move has been used for 3 s.
  - 50+ **Strained**: Cosmic Energy refills at half speed.
  - 85+ **The Magus stirs**: 1 health a second drained (never below 1), Weakness I, a purple edge on the screen, his suit darkens.
  - 100 **Soul Overload**: 8 health lost (never below 1), the Soul Gem moves locked for 15 s, strain drops to 60.

## Keys (H = power selector only, nothing on N)

| Key | Move | Numbers |
|---|---|---|
| 2x Space | Flight | shared directional flight, Kryptonian handling, 18 / 55 / 80 b/s, free |
| R | Quantum Blast | a bolt of cosmic energy from the hand, 40 blocks: 22 to the first creature, 11 to others within 2.5. 10 energy, 1.5 s |
| Shift+R (hold) | Soul Gem Beam | green beam from the Soul Gem on his brow, 32 blocks: 5 every 5 ticks (EyeBeamHits), heals him 1 per hit, up to 5 s. 8 energy to start + 10/s, Soul Strain +12/s, 3 s cooldown after. BeamClash |
| G | Cosmic Strike | 5-block power punch: 28 and a launch. 8 energy, 1.5 s |
| Shift+G | Transmutation | look at a block (8 blocks): every block within 1 of it changes one step (table below). Look at a creature: 30 health or less -> turned to gold (dies, drops 2-5 gold nuggets, no other loot); bigger or a boss -> 26 armour-ignoring and Slowness III 3 s. 15 energy, 3 s |
| Z | Cosmic Nova | burst within 7: 28 and a knock-up. 25 energy, 8 s |
| Shift+Z | Soul Gem Judgement (ultimate) | hover 2 s while green tethers drain every enemy within 16 (8 every 5 ticks, he heals 25% of it), then 60 to all of them. A non-boss left at 15% health or less has its soul taken (dies). 100 energy, Soul Strain +50, 2 min |
| X | Quantum Step | blink up to 32 blocks to where you look (onto the surface, never inside blocks). 10 energy, 3 s |
| Shift+X | Quantum Portal | a linked pair of golden portals, one in front of you and one where you look (48 blocks), for 15 s. Anything that steps into one comes out of the other (1 s per-creature cooldown). 25 energy, 20 s |
| C | Telepathic Assault | 12-block cone: 16 damage; mobs forget you and turn on each other for 6 s (Slowness I); players get Nausea and Slowness 3 s; bosses only take 22. 20 energy, 10 s |
| Shift+C | Soul Siphon | the Soul Gem tears at one creature (16 blocks): 24 armour-ignoring, he heals half of it, +10 energy back. Soul Strain +20. 6 s |
| V | Cosmic Awareness | everything living within 48 is outlined for 10 s (only you see it), and chat counts hostiles and players. 10 energy, 15 s |
| Shift+V | Quantum Cocoon | sealed in the cocoon for 4 s: untouchable, can't move or act, heals half his health, clears bad effects, Soul Strain -40. 30 energy, 60 s |

Kills by the Soul Gem moves give +8 Cosmic Energy (the gem keeps the soul).

**Cocoon death save**: a hit that would kill him (not /kill or the void) -> health 1, sealed in the cocoon for 6 s (untouchable,
can't move), heals to full over it, Soul Strain to 0, bad effects cleared; it bursts open for 10 within 5. Cooldown 5 minutes,
shown on the HUD.

### Transmutation table (never bedrock / unbreakable blocks / block entities / protected spots)
Kept non-economic (no ores, no gold from blocks). Table: cobblestone -> stone, stone -> stone bricks, dirt / grass / podzol / mycelium -> sand,
sand -> glass, gravel -> clay, netherrack -> magma block, water -> ice, ice -> packed ice, lava -> obsidian, leaves -> moss block,
logs -> stripped logs. Anything else is left alone. Obeys the mod's block-damage rules (`mayBuild` / spawn protection).

## Look

User round 2 (2026-12-05): the suit is the user's PlanetMinecraft skin
(https://www.planetminecraft.com/skin/adam-warlock-marvel-comics-6291996/, `scratchpad/adam_warlock/pmc_adam_warlock_skin.png`):
black suit, red shoulders, gloves and boots, wide + slim (`make_adam_warlock_pmc.js`). v0.18.7: worn as the craftable armour (below). The cape painted down its back is taken off
the skin (back and sides repainted as the black suit) and drawn as the `FlowingCapeLayer` cloth cape instead. The head is the
player's own, hair included, tinted slightly gold like Beast Boy's green (`AdamWarlockGoldTintLayer`), with the green Soul Gem on
the brow (glow layer). The cocoon is a golden egg drawn around the player (render layer), pulsing.

## v0.18.7: damage taken

70% off every hit (`DAMAGE_RESIST = 0.70`, the user's pick; not one of the 80% S-tier seven), one base cut a hit in his own `AdamWarlockDamage` listener
(it also feeds the Cosmic Energy bar and runs the cocoon rules, so he is not on `HeroToughness.registerTier`), vanilla's difficulty
scaling undone once through `HeroToughness.preDifficulty`. **Kept** his extra 50% off fire, lightning, magic and explosions (it is his
cosmic-energy absorption, his one canon resistance; 85% on those hits in all, still under Thor/Kryptonian on everything else).
Natural armour: the shared `combat.HeroNaturalArmour` pair (20 armour / 8 toughness, a full diamond set; registered as `adam_warlock`, one pair that never stacks with another power's) while he holds the power, gone with it.

## v0.18.7: the Adam Warlock armour (a look)

`adamwarlock/item/AdamWarlockSuitItem`: four pieces, crafted (recipe advancements unlock them; JEI shows them):

| Piece | Recipe | Draws |
|---|---|---|
| Soul Gem Circlet (helmet) | Gold Ingot, Emerald, Gold Ingot / Gold Ingot, -, Gold Ingot | the Soul Gem (and, on someone without the power, a gold head) |
| Sovereign Tunic (chest) | Red Wool, -, Red Wool / Black Wool, Echo Shard, Black Wool / Black Wool, Gold Ingot, Black Wool | the suit's body, arms, gloves and the cloth cape |
| Sovereign Leggings | Black Wool, Gold Ingot, Black Wool / Black Wool, -, Black Wool x2 | the legs down to the boot line (`suit_legs.png`) |
| Sovereign Boots | Red Wool, -, Red Wool / Gold Ingot, -, Gold Ingot | the red boots (`suit_boots.png`) |

0 armour, 0 toughness, 0 knockback resistance, no durability, not enchantable; the vanilla armour layer never draws it. Full set on
Adam Warlock: every Cosmic Energy refill x1.3 (`AdamWarlock.energyMult`: the passive refill, absorbed hits, Soul Siphon, soul kills).
**His look without it**: his own skin, tinted a soft gold all over (v0.18.7, user: "make the gold tint apply to his entire body inlcuding the players outer layer of their skin and also make the gold tint a bit less bright or bold": every part and the outer layers, at half the v0.18.2 strength, `AdamWarlockGoldTintLayer.strength = 0.5`; first-person arm too), and the Soul Gem (those are the power's). The tint sits under the suit pieces. The suit and cape come only
from the armour. Anyone else can wear the pieces as a look (the Circlet gives them the gold head and gem too).

## v0.18.7: the effects

- **Quantum Portal** (`client/adamwarlock/AdamWarlockFx`): each end a standing oval disc drawn in the eye beams' glow/additive render
  types, double-sided: a darker heart, three turning spiral arms (the two ends turn opposite ways), a bright rim and a soft halo. Opens
  with an overshoot over 12 ticks, shrinks shut over its last 12; sparks drift off the rim. When something goes through, the server
  sends `AdamWarlockFxPayload.PORTAL_PASS` and both ends ripple out from the heart and flare. Both ends always share one colour, the
  caster's (one of four golds, `AdamWarlock.portalColour`). The server's own particle ring is down to a few portal motes.
- **Quantum Blast**: `AdamWarlockFxPayload.BLAST` (hand -> impact). A flash in the palm, a white-hot core with a gold glow and a
  tapering 6-block trail flying 10 blocks a tick, a head flare, then a light burst and a golden splash ring on the ground the size of
  the splash (2.5), sparks. The hit itself is still instant (hitscan).
- **Cocoon** (`AdamWarlockCocoonLayer`, rebuilt): a smooth procedural chrysalis instead of the stacked noisy boxes. An egg shell (fuller
  at the base) in 8 ribbed gores, and 8 pointed petals over it, offset half a gore, their tips curling out. The petals fold up around
  him as it closes (the shell rises from the feet), the seams and veins glow with a slow lub-dub heartbeat, and in the burst the petals
  swing open outward on a hinge near the base while the shell flares and fades. Painted smooth (`cocoon_petal.png` gradient, vein and
  rim; `cocoon_glow.png` additive), `scratchpad/adam_warlock/make_adam_warlock_rework.js`.

## Not in this update (backlog)

- The **Magus** as a boss (his evil future self), maybe spawned by a player who sits at max Soul Strain too long.
- Soul World: Soul Gem kills sent to a pocket dimension you can visit.
- The Infinity Watch / other Infinity Stones combining with the Soul Gem.
