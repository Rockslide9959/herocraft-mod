# No armour while transformed (`armor/TransformArmourLock`)

One rule for every power: while a power has a suit, armour or a new body on the player, no other armour can be put on. Armour that was
on goes into the inventory (marked with its slot, `STOWED_FROM`) and back on when the player changes back. Since v0.18.2; v0.18.11 added
the Sentry and everything below it (user, about the Sentry: "Every power that transforms and wears armour shouldnt be able to put armour
on"). The Space Suit, elytra, pumpkins and heads are never blocked.

**Adding a power:** register it in `TransformArmourLockSources.registerAll`, add it to `LOCKED_BY` (or to `NOT_LOCKED` with the reason),
add `projecthero.armour_lock.power.<id>` and its Guidebook line (`GUIDE_PAGES` / `GUIDE_LINES`). `TransformArmourLockPowersGameTests.everyHeroIsDecided`
fails until that is done. Whole bodies are registered first and suits made of armour items last: the first match decides which pieces may stay on.

## Added in v0.18.11

| Source | Locked while | Own pieces that stay |
|---|---|---|
| `the_void`, `sentry` | Void form or takeover; the suit of light is on (or coming apart) | the old wearable Sentry Suit |
| `cyborg`, `vision` | always, except while the hologram is up (H / V) | none |
| `asta` | Devil Union only | none |
| `raven` | Trigon's Wrath (15 s) | none |
| `dark_shadow` | Black Ankh | none |
| `thor` | any piece of Thor's Armour is worn | Thor's Armour |
| `flash` | the suit is out of a ring worn on the finger; pieces put on by hand are ordinary armour | Flash Suit |
| `ant_man` | the full set is on | Ant-Man suits |
| `iron_man` | Tony Stark in a full suit | Iron Man armour |

`ThorArmor.equip`, `FlashRing.suitUp` and `AntManSuitUp.unpack` put displaced armour away with `stowInto`, so it goes back on too. Armour an
Iron Man suit-up displaces stays in the inventory. A packed Flash Ring goes on the finger, not in the chest slot, when a chestplate is waiting for it.

The marks are cleared on death in the last `ALLOW_DEATH` phase, so a death something else stops keeps them.

## Left alone

`NOT_LOCKED` has every one with its reason: crafted suits put on by hand (Spider-Man, Captain America, Superman, Falcon, Wolverine, Punisher,
Gambit, Rogue, Adam Warlock, Undead, Gyro, Quirk costumes), power-ups without a costume (Super Saiyan forms, Luffy's gears, Starfire's
Radiance, Asta's Base and Black Forms), Stands, and the Silver Surfer, who has an older rule of his own (no armour ever).
