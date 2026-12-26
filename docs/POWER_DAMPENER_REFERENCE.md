# Power Dampener and Power Cuffs (v0.18.11)

Two items that switch powers off. The user's words: "all powers in a 100 by 100 or 50 by 50 block radius should be turned off", and for
Iron Man suits: "Weaken them". Package `dampener/`, client `client/dampener/`, config `projecthero_dampener.json`, tests `PowerDampenerGameTests`.

## 1. One answer: `PowersOff`

`PowersOff.off(player)` / `why(player)` (dampened, cuffed or both) is worked out at the start of every server tick, before any power ticks. Both items use it.
**A new hero needs nothing** as long as it follows the four rules in section 5.

| What | How it goes off | Where |
|---|---|---|
| Keys, flight keys, action packets | `PowerSuppression` is held on the player. Releases still pass, so held moves end | `AbilityRouter`, every `refuse(..)` |
| Packets that never asked `PowerSuppression` | dropped on arrival | `PowersOff.POWER_PACKETS`, `SquadKnockdownPayloadMixin` |
| Transformations | end once on the way in, through each power's own way out; stowed armour comes back | `TrialsGuard.toBase` + Ant-Man's size |
| Strength, speed, health, armour, size, reach, jump, step | the power's attribute modifiers stay but don't count. Health keeps its share of the bar | `DampenedAttribute`, `DampenedAttributeMixin` |
| Toughness, dodges, death saves, drain, on-hit and right-click hooks | registered through `PowerHooks`, which skips them | about 220 hooks in every hero package |
| Healing and good effects a power gives in its own tick | refused | `PowersOff.act`, `DampenedLivingMixin` |
| Hidden endless effects | taken off, handed back on leaving | `PowersOff.enter` / `leave` |
| Hero items' right-click | refused; the item still swings as a weapon | item tag `dampened_items` |
| Hits a power makes, also from outside onto somebody inside | refused | `DampenedTech.refusesHit` |
| Power projectiles in flight | fizzle at the edge | `DampenerFields.tick` |
| Passives read directly by a mixin or helper (wall climbing, webs, lava, hunger, stealth, phasing) | `PowersOff.off` asked on the spot | see section 4 |

Mastery, resources, unlocks, cooldowns, items and worn armour are never touched. Creative players are affected, spectators aren't.
Falling: whoever is in the air when the powers go floats down, with no fall damage until they land.

## 2. Values

**Machine** (`machine`)

| | Small | Large |
|---|---|---|
| Area, a cube round the machine | 50 x 50 x 50 | 100 x 100 x 100 |
| Health | 60 | 120 |
| One redstone dust | 60 s | 30 s |
| Recipe | 4 iron blocks, echo shard, 2 amethyst blocks, eye of ender, redstone block | two small ones, 4 netherite ingots, nether star, beacon, redstone block |

- A block of redstone is 9 dust; one stack of fuel; hoppers fill it; a comparator reads it.
- It can't be mined. A swing does the held item's damage (at most 15, twice a second), arrows and explosions their own.
- Not hit for 10 s: it mends 1 health every 3 s. Broken: a few iron ingots and amethyst shards (large: netherite scrap too).
- Anyone can switch it off. Only the owner (or an operator) picks it up: sneak + right-click with an empty hand, off and undamaged.
- Pistons don't move it. In an unloaded chunk it doesn't work and burns no fuel; it is saved with everything.
- Overlapping fields: you are off while at least one covers you. Finding them costs one short list check per player per tick.
- **Allowed in** the Overworld, Nether, End, Moon, Mars, the icy moon and Viltrum. **Refused in** worlds made for one story or fight: open space, the Trials,
  Galactus' orbit, Doom's throne, the Hulk's mind, the Ancestral Plane, Asta's heart, the Celestial council, the Rock of Eternity, the Speed Force.

**Cuffs** (`cuffs`): 2 s hold; target at or under 30% health (it may heal up to 20% more during the hold), knocked down, webbed up, heavily slowed (Slowness IV+), powerless or dampened; not squadmates while friendly
fire is off. Last 3 min of world time (also while offline). A friend frees in 3 s, the key at once, whoever put them on by sneaking and holding. 90 taps of Jump, five a second
at most: about 20 s. 10 s before the same player can be cuffed again. Death and freeing give the cuffs back; breaking out or running out breaks them.
Machines too: no key and no direct hit of a cuffed player works, not a suit's (their own or a sent one), Power Armour's or a gun's. The suit stays on.
Lead: pulls beyond 4 blocks, lets go at 14, on a dimension change, or when the leader is cuffed or down.

**Criminals** (`arrests`): crooks of a street crime and the Syndicate's thugs, gunmen and enforcers. The arrest counts for the crime like a defeat. Hand in within about 4 blocks of a City
Cop or Precinct Desk: 3 to 5 emeralds, 12 XP and the cuffs. Harmless in cuffs, and golems leave them alone. Nobody hands them in: gone after 5 min, cuffs dropped.

**Recipes**: Power Cuffs (2): 4 iron ingots, 2 chains, amethyst shard, redstone. Cuff Key: amethyst shard, 2 iron nuggets.

**Game rules**: `projectheroCuffsOnPlayers` (true), `projectheroPlaceDampeners` (everyone / ops / nobody), `projectheroPrisonCells` (false). In a cell (a shut room of at most 150 blocks inside a
running field) the clock stands still and breaking out takes five times as long.

## 3. Machines and villains

| | Rule |
|---|---|
| Iron Man suits (worn, lent, every Mark), Power Armour, Falcon's gear | stay on, can't fly, weapons at half damage |
| Suits in Sentry Mode, on their own or on pets | half damage while inside (a suited pet's bites and shoulder shots too); a follower walks instead of flying unless it is stuck; pets sink to the ground |
| Suits that are called or sent, and their flying parts | pass through as always, so none is lost or stuck |
| Repulsor Boots | don't fly |
| Punisher's guns, plain weapons, bows, tools | unchanged |
| Doom's Armour, Ant-Man, Cyborg, Blue Beetle, Max Steel | off like a power: there the machine **is** the power |
| Small villains and criminals (entity tag `dampened_villains`) | half damage, no special moves |
| Bosses, event bosses, ordinary monsters | don't care |

## 4. Checklist by hero

"All shared" means: keys, packets, numbers, hooks, healing and items of section 1 cover the whole kit. The last column is what needed its own line.

| Power | Form that ends | Extra checks |
|---|---|---|
| Thor, Stormbreaker, worthy borrowers | | storm passives (`ThorStorm`), hammer and axe right-click |
| Iron Man, Falcon, Power Armour | none, weakened | section 3 |
| Punisher | none | guns unchanged; his +6 bare-handed damage is off |
| Spider-Man, Spider Adhesion | | wall climbing, webs, stealth |
| Max Steel | Turbo modes | revive |
| Green Lantern | suit and constructs | ring's right-click |
| Wolverine | | armour-piercing claws |
| Titan Shifter | Titan | |
| All Might | Full Power | |
| Hulk | Hulk | |
| Moon Knight | suit | revive, alter passives |
| Super Soldier | | shield still blocks as a plain shield |
| Superman | | |
| Nova, Blue Beetle, Black Panther, Doom's Armour | suit | |
| Ghost Rider | Rider | |
| Cyborg | | tool shapes; he still never eats |
| Undead | | hunger |
| Saiyan (both paths) | every form, the Great Ape too | no-fall, hunger, toughness, hiding |
| The Spin, Tusk | | disguise |
| Stands | the Stand | stand mines |
| Starfire, Raven, Beast Boy, Doctor Fate | flight, soul self, animal, avatar | |
| Shazam | back to the child | combat passives |
| Vision, Adam Warlock | keep their look | phasing |
| Rogue, Gambit | | Gambit's team-ups |
| Viltrumite | flight, whoever is being carried is let go | the Blood can't be drunk inside |
| Shang-Chi, Arthur, Luffy, Asta | rings, stance, gears, black form | |
| Sentry and the Void | the Void, its takeover | |
| Silver Surfer | off the board | |
| Speedsters | | step-up, eating speed |
| Omnitrix (every alien) | the alien | |
| Miraculous, Dino Charge Rangers | back to normal | |
| The seven Quirks | their active forms | |
| Symbiote | the suit | revive |
| Ant-Man | back to normal size | |
| The mutations | toggles rest, come back on leaving | wind, lava, snow and speed passives |

**Exceptions, on purpose**: Cyborg still never gets hungry (his body, and it would starve him); a spider hero still isn't slowed by placed webs' collision shape;
a hero always in costume keeps the costume. Things already standing in the world (ice, conjured blocks, a parked vehicle) stay.

## 5. Adding a hero, a move or a mob

1. Register damage, death, attack and use hooks on `PowerHooks.*`, not on the Fabric events.
2. Tick from `AbilityRouter` / `ProjectHeroMod.powers(..)`; ask `PowerSuppression.refuse` in every packet receiver.
3. A transformation: add its turn-back to `TrialsGuard.BASE`. An entity package: add it to `DampenedTech.POWER_PACKAGES`.
4. An item with a power on right-click goes in the item tag `dampened_items`. A mixin that reads a power directly asks `PowersOff.off`.
5. A small villain goes in the entity tag `dampened_villains`; a boss never does.

`PowerDampenerGameTests.everyPowerGoesOffAndComesBack` runs every grantable hero and mutation through a field and compares their numbers before, inside and after.
