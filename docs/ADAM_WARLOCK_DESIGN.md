# Adam Warlock (Hero-Tier Primary power, v0.18.2)

Marvel's Adam Warlock: the artificial "perfect being" grown in a cocoon by the Enclave (comics) / the Sovereign (GotG Vol. 3),
first seen in Fantastic Four #66-67 (1967) where he is only called **"Him"**. Bearer of the Soul Gem, which is bonded to him and
feeds on him when he leans on it. His dark future self, **the Magus**, is the corruption he fears.

Package `com.projecthero.mod.adamwarlock` (client `client/adamwarlock`), built on Vision's layout (one state attachment, one API
class, one config class, a moves class, a key router). Numbers on **Thor's level** (Cosmic revamp: melee ~24, abilities 22-30,
ultimates 45-60, no single hit over 60), all in `AdamWarlockConfig`.

## Research -> kit

| Canon power (Discord suggestion) | In game |
|---|---|
| Superhuman strength, speed, agility, reflexes, stamina, durability | Passives: 40 health, 75% off every hit, +20 melee (fists 21), +20% walk speed, 0.35 knockback resistance, no fall damage; G Cosmic Strike |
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

- **Cosmic Energy** (Meter, yellow, 0-100): +4 a second; +25% of every hit taken (before his resistance); fire / lightning /
  magic / explosion hits are cut a further 50% and refill 50% of the hit. Halved refill while Strained.
- **Soul Strain** (Gauge, green -> yellow -> red -> purple, 0-100). Only the three Soul Gem moves raise it. It falls 5 a second once
  no Soul Gem move has been used for 3 s.
  - 50+ **Strained**: Cosmic Energy refills at half speed.
  - 85+ **The Magus stirs**: 1 health a second drained (never below 1), Weakness I, a purple edge on the screen, his suit darkens.
  - 100 **Soul Overload**: 8 health lost (never below 1), the Soul Gem moves locked for 15 s, strain drops to 60.

## Keys (H = power selector only, nothing on N)

| Key | Move | Numbers |
|---|---|---|
| 2x Space | Flight | shared directional flight, Kryptonian handling, 22 b/s, 40 sprinting, free |
| R | Quantum Blast | a bolt of cosmic energy from the hand, 40 blocks: 24 to the first creature, 12 to others within 2.5. 10 energy, 1.5 s |
| Shift+R (hold) | Soul Gem Beam | green beam from the Soul Gem on his brow, 32 blocks: 24 every 5 ticks (EyeBeamHits), heals him 1 per hit, up to 5 s. 8 energy to start + 10/s, Soul Strain +12/s, 3 s cooldown after. BeamClash |
| G | Cosmic Strike | 5-block power punch: 26 and a launch. 8 energy, 1.5 s |
| Shift+G | Transmutation | look at a block (8 blocks): every block within 1 of it changes one step (table below). Look at a creature: 30 health or less -> turned to gold (dies, drops 2-5 gold nuggets, no other loot); bigger or a boss -> 28 armour-ignoring and Slowness III 3 s. 15 energy, 3 s |
| Z | Cosmic Nova | burst within 7: 28 and a knock-up. 25 energy, 8 s |
| Shift+Z | Soul Gem Judgement (ultimate) | hover 2 s while green tethers drain every enemy within 16 (8 every 5 ticks, he heals 25% of it), then 55 to all of them. A non-boss left at 15% health or less has its soul taken (dies). 100 energy, Soul Strain +50, 2 min |
| X | Quantum Step | blink up to 32 blocks to where you look (onto the surface, never inside blocks). 10 energy, 3 s |
| Shift+X | Quantum Portal | a linked pair of golden portals, one in front of you and one where you look (48 blocks), for 15 s. Anything that steps into one comes out of the other (1 s per-creature cooldown). 25 energy, 20 s |
| C | Telepathic Assault | 12-block cone: 16 damage; mobs forget you and turn on each other for 6 s (Slowness I); players get Nausea and Slowness 3 s; bosses only take 22. 20 energy, 10 s |
| Shift+C | Soul Siphon | the Soul Gem tears at one creature (16 blocks): 26 armour-ignoring, he heals half of it, +10 energy back. Soul Strain +20. 6 s |
| V | Cosmic Awareness | everything living within 48 is outlined for 10 s (only you see it), and chat counts hostiles and players. 10 energy, 15 s |
| Shift+V | Quantum Cocoon | sealed in the cocoon for 4 s: untouchable, can't move or act, heals half his health, clears bad effects, Soul Strain -40. 30 energy, 60 s |

Kills by the Soul Gem moves give +8 Cosmic Energy (the gem keeps the soul).

**Cocoon death save**: a hit that would kill him (not /kill or the void) -> health 1, sealed in the cocoon for 6 s (untouchable,
can't move), heals to full over it, Soul Strain to 0, bad effects cleared; it bursts open for 12 within 5. Cooldown 5 minutes,
shown on the HUD.

### Transmutation table (never bedrock / unbreakable blocks / block entities / protected spots)
Kept non-economic (no ores, no gold from blocks). Table: cobblestone -> stone, stone -> stone bricks, dirt / grass / podzol / mycelium -> sand,
sand -> glass, gravel -> clay, netherrack -> magma block, water -> ice, ice -> packed ice, lava -> obsidian, leaves -> moss block,
logs -> stripped logs. Anything else is left alone. Obeys the mod's block-damage rules (`mayBuild` / spawn protection).

## Look

User round 2 (2026-12-05): the suit is the user's PlanetMinecraft skin
(https://www.planetminecraft.com/skin/adam-warlock-marvel-comics-6291996/, `scratchpad/adam_warlock/pmc_adam_warlock_skin.png`):
black suit, red shoulders, gloves and boots, wide + slim (`make_adam_warlock_pmc.js`). The cape painted down its back is taken off
the skin (back and sides repainted as the black suit) and drawn as the `FlowingCapeLayer` cloth cape instead. The head is the
player's own, hair included, tinted slightly gold like Beast Boy's green (`AdamWarlockGoldTintLayer`), with the green Soul Gem on
the brow (glow layer). The cocoon is a golden egg drawn around the player (render layer), pulsing.

## Not in this update (backlog)

- The **Magus** as a boss (his evil future self), maybe spawned by a player who sits at max Soul Strain too long.
- Soul World: Soul Gem kills sent to a pocket dimension you can visit.
- The Infinity Watch / other Infinity Stones combining with the Soul Gem.
