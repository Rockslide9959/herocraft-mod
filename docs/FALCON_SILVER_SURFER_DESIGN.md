# Falcon & Silver Surfer — design (for approval, nothing built yet)

Both follow the house rules: R / G / Z / C are attacks, X is movement, V is utility, every key has a Shift move (12 each),
no H / N moves, ONE Primary power, a framed HUD with a meter, and guide + I-menu pages.

---

## FALCON (Sam Wilson) — craftable gear

**The gear** (you're Falcon while wearing all of it; take it off and you're not):
| Piece | Slot | Recipe idea |
|---|---|---|
| **EXO-7 Wing Pack** | chest | Elytra + 2 Netherite Scrap + 4 Iron Ingots + 2 Phantom Membranes |
| **Falcon Goggles** | head | 2 Glass Panes + 2 Leather + Redstone + Gold Ingot |
| **Flight Suit** (legs + boots) | legs / feet | Leather + Iron + Red / Grey Dye |
| **Redwing** (drone) | item, spawned by the pack | Comes with the Wing Pack |

Wearing it shows the **Planet Minecraft "The Falcon (Original Avengers)" skin** as a suit model over your own skin (the Ladybug / Nova overlay technique), plus real 3D wings on your back: folded when you walk, spreading when you fly.

**Meter: Thrust** (fuel for boosts, missiles and the Redwing). It refills while you glide or stand on the ground.

**Flight — the fun part (a physics wingsuit, not hover flight):**
- **Take off:** double-tap Space. The wings snap open with a jet burst.
- **Glide with momentum:** dive (look down) to gain speed, pull up to trade that speed for height. Going too slow makes you stall and drop.
- **Hold Sprint:** the jet packs burn Thrust for speed. **Space:** a wing-flap climb burst.
- **Banking:** the camera tilts into turns. Skim the ground for a speed bonus.
- **Landing:** a hero landing with a dust ring (no fall damage while geared).

**Moveset:**
| Key | Move | Shift + key |
|---|---|---|
| **R** | **Wrist Guns:** hold for twin SMG bursts from the wrist launchers (fast, low damage) | **Micro-Missile Volley:** 4 wing-mounted missiles lock onto up to 4 targets in your crosshair cone |
| **G** | **Wing Slash:** the steel wings cut in an arc (in the air it's a diving slash that carries you through the target) | **Wing Shield:** fold the wings in front of you to block projectiles; let go to bash and knock back |
| **X** | **Afterburner:** a directional jet burst (on the ground it's a boosted leap that becomes flight) | **Barrel Roll:** a spinning evade with brief invulnerability that also reflects arrows |
| **Z** | **Redwing — Strike:** your drone flies to the target and peppers it with lasers (it follows you otherwise) | **Redwing — Bombing Run:** the drone dives on the aimed area and drops micro-bombs plus an EMP that stuns |
| **V** | **Tactical Goggles:** marks every enemy within 60 blocks through walls, with zoom and distance readouts (toggle) | **Lift & Carry:** grab an ally or mob in front of you and fly with them (drop to throw) |
| **C** | **Dive Bomb:** from height, fold the wings and plunge; damage and shockwave scale with your speed | **Talon Drop:** snatch an enemy, rocket straight up, and let go at the top |

Passives: no fall damage in the gear, +20% sprint speed, and Redwing auto-scans for enemies as you fly.

---

## SILVER SURFER (Norrin Radd) — the Power Cosmic

**Getting it:** right-click the **Silver Surfer Board** (Galactus's reward). The Power Cosmic floods in with a flash and the board bonds to you. You become the Surfer: the **Silver Surfer player model** (the same skin the Galactus event's Surfer uses), chrome sheen and glow included. One Primary power, as always.

**Meter: Power Cosmic.** It refills fast under open sky and slowly underground or indoors.

**Flight — the fastest in the game:**
- **Double-tap Space:** the board flies up under your feet and you surf it. There's a lean / crouch pose, and the board banks into turns.
- **Cruise:** 60 blocks/s. **Hold Sprint:** 110 blocks/s.
- **Light-Speed (Shift+X):** a few seconds at **150 blocks/s**, faster than anything else in the mod. Kryptonian boost is 55 blocks/s, and Super Speed's Overdrive sprint is 120 on the ground.
- A silver streak and cosmic sparkle trail follow you, plus a sonic-boom ring when you break into Light-Speed.

**Moveset:**
| Key | Move | Shift + key |
|---|---|---|
| **R** | **Power Cosmic Blast:** a hand-blast bolt (hold to channel a beam) | **Cosmic Barrage:** 8 homing orbs of cosmic energy |
| **G** | **Board Strike:** throw the board as a spinning boomerang that chains through enemies and comes back (in flight it's a ram charge) | **Transmutation:** turn the target to solid silver (frozen 5 s); the next hit shatters it for bonus damage. Bosses are only slowed |
| **X** | **Cosmic Dash:** a 30-block blink-dash along your aim, leaving a silver streak (hits what it passes) | **Light-Speed:** the 150 blocks/s burst (needs the board) |
| **Z** | **Cosmic Barrier:** hold up a shimmering shield that blocks and reflects projectiles | **Molecular Phase:** go intangible for 4 s (walk through walls on your own level, can't be hit) |
| **V** | **Cosmic Awareness:** see every creature within 100 blocks and nearby ores through walls (toggle) | **Healing Touch:** heal yourself and allies around you, and cure poison, wither and the like |
| **C** | **Cosmic Nova:** a huge expanding detonation of Power Cosmic around you | **Herald's Meteor Storm:** call meteors down on the aimed area for 5 s |

Passives: immune to fall, fire, drowning and suffocation, no hunger drain, Regeneration I, and you breathe anywhere.

---

## Questions before I build
1. **Falcon skin:** I need to download the skin PNG from planetminecraft.com (the page you linked) to build the suit. OK to download it?
2. **Where the Surfer board comes from:** Galactus's reward only, or also craftable (late-game)?
3. **Falcon gear:** need the full set for the powers, or just the Wing Pack?

### v0.18.7 -- S-tier toughness (Silver Surfer)
The Surfer is one of the five S-tier powers; he took 90% less until v0.18.11, when the user lowered it to the same 80% as the others (and his Regeneration II to I). See `HERO_TOUGHNESS_REFERENCE.md`.

## v0.18.7 S tier: natural diamond armour

Natural 20 armour / 8 toughness through the shared `combat/HeroNaturalArmour`; any armour item of this power is cosmetic (0 armour) apart from a +30% refill of its own meter. Per-power table: `docs/HERO_TOUGHNESS_REFERENCE.md` ("S tier: natural diamond armour, cosmetic suits").

## v0.18.8 -- Silver Surfer revamp (user-approved, built)

S-tier damage like Thor / Kryptonian / Adam Warlock: moves 22-30, the ultimate's finale 60, no single hit over 60. Boss cap
`BOSS_MAX_FRACTION_PER_HIT` 0.08 unchanged. Toughness unchanged (90% less, natural diamond armour, no fall). Melee +14 (was +10).
Power Cosmic refill a flat **4 a second everywhere** (the sky 6 / covered 1.5 split and its sky cache are gone). Costs about 40% lower.

| Key | Move | Damage | Cost | Cooldown |
|---|---|---|---|---|
| R tap / hold | Bolt / Cosmic Beam | 24 / 4.5 every 5 ticks (18 a second) | 2 / 5 a second | 0.6 s / 1.5 s |
| Shift+R | Cosmic Barrage | 6 orbs x 22 | 15 | 10 s |
| G tap | Board Strike (in flight: ram) | 26 chain x5 (ram 28) | 8 | 6 s |
| **hold G** | **Board Orbit (new)**: the thrown-board entity circles him 5 s (r 2.6, ~1.4 turns/s) | 22, each target once per 10 ticks; no knockback, enemies within 7 drawn in to the ring (user follow-up: "pull them in"; bosses never pulled) | 15 | 10 s |
| Shift+G | Transmutation | shatter +24, bosses 22 (slowed only) | 18 | 18 s |
| X / Shift+X | Cosmic Dash / Light-Speed | 22 / 22 | 8 / 20 | 4 s / 20 s |
| V / Shift+V | Awareness / Healing Touch | -- | 0.25 a second / 18 | 1 s / 25 s |
| **Z tap** (was C) | Cosmic Nova | 28 centre / 22 edge | 25 | 25 s |
| **hold Z (new)** | Gravity Well: a point on his aim (the creature hit, or the block) drags non-bosses within 9 for 3 s, then collapses | 30 to all within 9 (bosses take it, never pulled) | 25 | 20 s |
| **Shift+Z** (was Shift+C) | Herald's Meteor Storm + **giant meteor finale** on the centre | 22 each, finale 60 (r 5) | 35 | 40 s |
| **C hold** (was Z) | Cosmic Barrier, reflects; **letting go (or it breaking) fires what it soaked forward** (12-block cone) | soaked hits as they came in, max 30 | 2 a second | 6 s (12 s broken) |
| **Shift+C hold** (was Shift+Z) | Molecular Phase (v0.18.11: flies through blocks as Ghostfreak does, `PHASE_FLIGHT_REFERENCE.md`) | -- | 18 + 2 a second | 16 s |

Sprint-surf 0.5 a second. Hold G / hold Z go off at 8 ticks held (`HOLD_TICKS`), the taps fire on release (like R).
New static maps (`WELLS`, `G_HELD`, `Z_HELD`, `BARRIER_SOAK`) are cleared in `SilverSurferAbilities.clearSessionState`
(reached from `ServerStateReset`); Board Orbit's hit times live on the board entity.
