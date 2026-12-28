# Old strengths (v0.18.11)

User: "the powers that were nerfed into power tiers should go back to their old strengths please". Everything the v0.17.7 tier
pass lowered is back at its value from before it; what the pass raised keeps the higher value. The per-hit limits that came with
the tiers (20 / 30 and Power Armour's 10 / 10 / 20) are gone; boss caps stay. This table wins over any older one in `docs/`.
Tests: `OldStrengthV01811GameTests`.

Saved configs: Titan Shifter v9, Spider-Man v14 and Dark Shadow v4 move only numbers still at a tier value
(`VersionedConfig.resetIfStill`). `HeroConfig.mutationMaxHit`, `mutationMaxDamageReduction` and `mutationMaxBonusHealth` are gone.

## Punisher

| Move | Before the tiers | With the tiers | Now |
|---|---|---|---|
| Breach Kick | 15 | 10 | 15 |
| Pistol Shift+V | 18 | 10 | 18 |
| Shotgun, a pellet (body / head) | 3 / 4.5 | 1.6 / 2.4 | 3 / 4.5, no falloff |
| Shotgun V, a pellet | 15 | 1.65 | 15 |
| Shotgun Shift+V, a pellet | 10 | 2.5 | 10 |
| Sniper (body / head) | 28 / 40 | 10 / 15 | 28 / 40 |
| Steady Shot (sniper headshot) | 80 | 20 | 80 |
| Frag Grenade fragments | 12 | 10 | 12 |
| Frag Grenade blast, right next to it | about 23, hurt you too | none | about 23, never you or your side |
| Warzone, a missile | 30 | 18 | 30 |
| Bow and crossbow arrows | x2 | x1.5 | x2 |
| Vest toughness, a piece | 3 | 2 | 3 |
| Most damage in one hit | no limit | 20 | no limit |

## Power Armour

| Move | Before the tiers | With the tiers | Now |
|---|---|---|---|
| Servo Punch (tap / full charge) | 8 / 16 | 7 / 10 | 8 / 16 |
| Power Fist | x1.5 | x1.25 | x1.5 |
| Shoulder Charge | 9 | 8 | 9 |
| Tesla Coil | 9 | 8 | 9 |
| Piledriver | 14 | 9 | 14 |
| Rail Cannon | 28 | 15 | 28 |
| Core Overload | 24 | 16 | 24 |
| Iron suit (armour / toughness / damage) | 15 / 1 / x1.00 | 12 / 0 / x1.00 | 15 / 1 / x1.00 |
| Gold suit | 11 / 0 / x0.95 | 10 / 0 / x0.95 | 11 / 0 / x0.95 |
| Hero Alloy suit | 17 / 2 / x1.15 | 14 / 1 / x1.05 | 17 / 2 / x1.15 |
| Diamond suit | 20 / 5 / x1.30 | 16 / 2 / x1.10 | 20 / 5 / x1.30 |
| Netherite suit | 22 / 8 / x1.45 | 18 / 4 / x1.15 | 22 / 8 / x1.45 |
| Vibranium suit | 24 / 10 / x1.60 | 19 / 6 / x1.20 | 24 / 10 / x1.60 |
| Celestial suit | 26 / 12 / x1.80 | 20 / 8 / x1.25 | 26 / 12 / x1.80 |
| Most damage in one hit | no limit | 10 / 10 / 20 | no limit |

## Miraculous

| Move | Before the tiers | With the tiers | Now |
|---|---|---|---|
| Lucky Charm TNT | 100 | 30 | 100 |
| Queen Bee: Stinger Dive | 17 | 15 | 17 |
| Queen Bee: Venom | 40 | 28 | 40 |
| Queen Bee: Venom on a boss | 8% of its health | 28 at most | 8% of its health |
| All holders: most damage in one hit | no limit | 30 | no limit |

## Spider-Man

| Move | Before the tiers | With the tiers | Now |
|---|---|---|---|
| Web Blossom | 40 | 28 | 40 |
| Sprint punch, bare hands | 13 | 14 | 15 |
| Webbed (+40% / +60%), Perfect Dodge and ambush bonuses | no limit | 30 at most | no limit |

## Spin

| Move | Before the tiers | With the tiers | Now |
|---|---|---|---|
| Golden Spin, Perfect | 70 | 24 | 70 |
| Riding bonus x1.3 | no limit | 30 at most | no limit |

## Max Steel

| Move | Before the tiers | With the tiers | Now |
|---|---|---|---|
| Turbo Blast (tap / full charge) | 15 / 34 | 12 / 22 | 15 / 34 |
| Full charge burst | 17 | 11 | 17 |
| Turbo Cannon | 16 to 45 | 15 to 28 | 16 to 45 |

## Undead

| Move | Before the tiers | With the tiers | Now |
|---|---|---|---|
| Arm Bullet | 20 | 15 | 20 |
| Head Bullet | 18 | 15 | 18 |
| Great Crescent Moon | 18 | 15 | 18 |
| Dead Blade | 22 | 15 | 22 |
| Blood Whirlwind | 25 | 15 | 25 |
| Combustion Punch | 22 | 15 | 22 |
| Vortex Bullet | 18 | 15 | 18 |
| Unluck Meteor (centre) | 40 | 30 | 40 (25 at the edge) |
| Rib Shotgun, a spike (7) | 6 | 2 | 6 |
| Katana Great Crescent | 24 | 15 | 24 |
| Katana Crimson Flash | 16 | 15 | 16 |

## Titan Shifter

| Move | Before the tiers | With the tiers | Now |
|---|---|---|---|
| Attack Titan (health / armour / toughness) | 500 / 25 / 8 | 400 / 16 / 6 | 500 / 25 / 8 |
| Armoured Titan | 800 / 35 / 14 | 640 / 18 / 8 | 800 / 35 / 14 |
| Female Titan | 450 / 20 / 6 | 360 / 14 / 4 | 450 / 20 / 6 |
| Beast Titan | 600 / 22 / 6 | 480 / 15 / 4 | 600 / 22 / 6 |
| Armoured Titan: plates take off / damage | 35% / x1.1 | 25% / x1.0 | 35% / x1.1 |
| Punch | 20 | 13, later 16 | 20 |
| Heavy Punch | 35 | 14, later 18 | 35 |
| Titan Kick | 30 | 14, later 17 | 30 |
| Heavy Smash | 50 | 15, later 18 | 50 |
| Stomp | 25 | 13, later 16 | 25 |
| Leap landing | 20 | 12, later 15 | 20 |
| Bite | 26 | 15, later 18 | 26 |
| Uppercut | 38 | 15, later 18 | 38 |
| Dropkick | 32 | 15, later 18 | 32 |
| Plated Elbow | 30 | 14, later 17 | 30 |
| Ground Pound | 55 | 15, later 18 | 55 |
| Shoulder Charge | 40 | 28, later 30 | 40 |
| Roundhouse | 34 | 14, later 17 | 34 |
| Axe Kick | 42 | 15, later 18 | 42 |
| Sweep Kick | 24 | 12, later 15 | 24 |
| Rock Scatter | 18 | 12, later 15 | 18 |
| Boulder Throw | 45 | 28, later 30 | 45 |
| Boulder Volley, a boulder | 20 | 13, later 15 | 20 |

## Quirks

| Move | Before the tiers | With the tiers | Now |
|---|---|---|---|
| All kits: most damage in one hit | no limit | 30 | no limit |
| Dark Shadow: grab slam | 9 | 8.5 | 9 |
| Dark Shadow: Sunshine Ankh | 10 | 8.5 | 10 |
| Dark Shadow: Toss | 12 | 8 | 12 |
| Dark Shadow: Rampage finisher | 11 | 8.5 | 11 |
| Engine: Recipro Kick (standing / 40 blocks a second) | 5 / 27 | 11 / 14 | 11 / 27 |
| Engine: charged kick, most | 42 | 15 | 42 |
| Engine: Bowl (standing / fast) | 3 / 17 | 8 / 14 | 8 / 17 |
| Engine: Rising Kick (standing / fast) | 10 / 26 | 11 / 15 | 11 / 26 |
| Engine: Extend Kick (standing / fast) | 14 / 32 | 12 / 15 | 14 / 32 |
| Engine: Axe Kick (standing / fast) | 12 / 24 | 11 / 15 | 12 / 24 |
| Engine: Turbo Strike | 18 | 10 | 18 |
| Engine: Recipro Burst kicks, per block a second | +0.4 | +0.075 | +0.4 |
| Engine: Recipro Burst mach kick | 35 | 26 | 35 |
| Explosion: AP Pierce | 8 to 22 | 11 to 15 | 11 to 22 |
| Explosion: Howitzer Impact | 30 | 15 | 30 |
| Explosion: Gauntlet Grenade | 28 | 15 | 28 |
| Explosion: ultimate, last blast | 40 | 30 | 40 |
| Hellflame: Jet Burn | 16 | 15 | 16 |
| Hellflame: Vanishing Fist | 16 | 15 | 16 |
| Hellflame: Cool Down (0 / 60 Heat) | 4 / 14.8 | 6 / 15 | 6 / 15.6 |
| Hellflame: Prominence Burn (pass / blast) | 20 / 45 | 15 / 23 | 20 / 45 |
| Overhaul: Disassemble | 18 | 15 | 18 |
| Overhaul: Thorn Forest | 16 | 15 | 16 |
| Zero Gravity: Gravity Bomb | 20 | 15 | 20 |

## Symbiote

| Move | Before the tiers | With the tiers | Now |
|---|---|---|---|
| Tendril Strike | 15 | 12 | 15 |
| Tendril Slam | 22 | 15 | 22 |
| Impaling Spear | 14 to 26 | 11 to 15 | 14 to 26 |
| Dive Bomb | 12 to 24 | 11 to 15 | 12 to 24 |
| Maw Bite | 18 | 15 | 18 |
| Devour bite on a boss | 30 | 15 | 30 |
| Blade Cleave | 16 | 14 | 16 |
| Monster form: health | +100% | +16 | +100% |
| Monster form: Claw Swipe | 24 | 15 | 24 |
| Monster form: Devour bite on a boss | 35 | 30 | 35 |
| Most damage in one punch | no limit | 30 | no limit |

## Falcon

| Move | Before the tiers | With the tiers | Now |
|---|---|---|---|
| Dive Bomb | 6 to 18 | 11 to 15 | 11 to 18 |

## Beast Boy

| Move | Before the tiers | With the tiers | Now |
|---|---|---|---|
| The Beast: swipe, full chain | 28 | 26.6 | 28 |
| T-Rex Bite | 18 | 14 | 18 |
| Rhino Charge | 16 | 15 | 16 |
| Most damage in one hit | no limit | 30 | no limit |

## Mutations: all of them

| Move | Before the tiers | With the tiers | Now |
|---|---|---|---|
| Most damage in one hit | no limit | 30 | no limit |
| Most damage taken off by stacked mutations | no limit | 50% | no limit |
| Size: extra health as a giant | +20 | +16 | +20 |

## Mutations: Super Strength

| Move | Before the tiers | With the tiers | Now |
|---|---|---|---|
| Charged Punch, bare hands | 26 | 15 | 26 |
| Haymaker, third blow | 22 | 14 | 22 |
| Ground Slam | 20 | 13 | 20 |
| Ground Slam from the air | 20 to 34 | 13 to 15 | 20 to 34 |
| Power Leap landing | 7 to 22 | 11 to 15 | 11 to 22 |
| Thrown block | 19 | 14 | 19 |
| Rip & Hurl (hit / around it) | 26 / 14 | 15 / 12 | 26 / 14 |

## Mutations: Laser Vision

| Move | Before the tiers | With the tiers | Now |
|---|---|---|---|
| Piercing Blast | 29 | 15 | 29 |
| Sweeping Arc | 14.4 | 13 | 14.4 |

## Mutations: Flight

| Move | Before the tiers | With the tiers | Now |
|---|---|---|---|
| Dive Bomb | 12 to 30 | 11 to 15 | 12 to 30 |
| Sonic Boom | 16 | 15 | 16 |

## Mutations: Super Speed

| Move | Before the tiers | With the tiers | Now |
|---|---|---|---|
| Blitz | 20 | 15 | 20 |
| Mach Punch | 20 | 15 | 20 |
| Speed Sweep | 15 | 14 | 15 |
| Lightning Throw (hit / arc) | 24 / 12 | 15 / 11 | 24 / 12 |

## Mutations: Geokinesis

| Move | Before the tiers | With the tiers | Now |
|---|---|---|---|
| Boulder | 26 | 15 | 26 |
| Earth Spikes | 18 | 15 | 18 |
| Fissure | 16 | 15 | 16 |

## Mutations: Pyrokinesis

| Move | Before the tiers | With the tiers | Now |
|---|---|---|---|
| Meteor | 16 to 30 | 11 to 15 | 16 to 30 |
| Inferno, full Heat | 30 | 15 | 30 |
| Blue Flame | 24 | 15 | 24 |
| Flame Serpent | 18 | 15 | 18 |
| Phoenix Dive | 20 | 15 | 20 |

## Mutations: Cryokinesis

| Move | Before the tiers | With the tiers | Now |
|---|---|---|---|
| Glacier Spikes | 16 | 15 | 16 |
| Shatter (normal / frozen) | 20 / 40 | 15 / 30 | 20 / 40 |
| Ice Javelin | 18 | 15 | 18 |

## Mutations: Elasticity

| Move | Before the tiers | With the tiers | Now |
|---|---|---|---|
| Stretch Punch | 12 to 24 | 11 to 15 | 12 to 24 |
| Hurled into a wall | 16 | 15 | 16 |
| Hammer Fist | 20 to 34 | 12 to 15 | 20 to 34 |
| Spring Stomp | 20 | 15 | 20 |
| Rubber Shield, damage taken off | 60% | 50% | 60% |

## Mutations: Plants, Wind and Water

| Move | Before the tiers | With the tiers | Now |
|---|---|---|---|
| Vine Lash, extra on a boss | +4 | +3 | +4 |
| Overgrowth (normal / living ground) | 30 / 36 | 25 / 30 | 30 / 36 |
| Cyclone Blade | 22 | 15 | 22 |
| Downburst | 18 | 15 | 18 |
| Water Dragon | 20 | 15 | 20 |

## Mutations: combos

| Move | Before the tiers | With the tiers | Now |
|---|---|---|---|
| Boulder Barrage, a boulder | 22 | 15 | 22 |
| Thunder Sprint | 18 | 15 | 18 |
| Glacier Flood | 16 | 15 | 16 |
| Comet Dash | 16 | 15 | 16 |

## Mutations: Teleportation

| Move | Before the tiers | With the tiers | Now |
|---|---|---|---|
| Ambush, first hit after a jump | x2 | x2, 30 at most | x2 |

## Left alone

- **Black Panther, Super Soldier and the Vibranium Shield**: You set these numbers yourself after the tiers.
- **Thor and Shazam**: You chose to keep them as they are.
- **Cat Noir's Cataclysm**: It was already back to 2000 plus the burn.
- **Spin's Ball Breaker**: 150 is your own later number.
- **Everything the tiers made stronger**: It keeps today's higher number: bare fists, Miraculous suits, most small hits, Falcon's bombs, Symbiote's Ground Pound and Leap, and so on.
- **Max Steel's newer modes**: They came with your revamp, not with the tiers.
- **Titan Shifter's Titan Arm, Steam Burst, Crystal Blade and Fastball**: Today's numbers are higher than the old ones.
- **Limits on bosses**: A hit can still only take a set share of a boss's health. Those rules are older than the tiers.
