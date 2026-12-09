# The Trials of Mars: kidnapping, prison, arena (v0.18.2)

The design is `MARS_TRIALS_DESIGN.md`. This is how `space/mars/trials` works. All sounds are vanilla ones, pitched and layered.

## The place (`trials/place`)

- Its own dimension (`projecthero:trials`), one slot per team, 4096 blocks apart. `TrialsPlan` has every size and spot, local to the slot.
- `ArenaShape` is the great shape as a pure function; `TrialsDetail` adds the hand-built parts (statues, ruler's box, balcony, prison).
- Chunks are never saved (`TrialsChunkSaveMixin`), so a slot is as new after every crash. That is also why barrels, campfires and item
  frames don't open there: what went in would be gone.
- `TrialsWorld.allows` is asked for every block change (`TrialsSetBlockMixin`). In a match, powers may fill air; after it all is undone.

## The rules

- `TrialsData` (saved) is the truth about who is held. `Trials.tick` checks every member every tick and `place` puts strays back.
- `TrialsGuard.STATE`: hunted, out cold, prisoner, fighter, fallen. The collar (out cold, prisoner, fallen) suppresses powers and drops the
  mod's key packets. Powers stand themselves down on the dimension change, as with any portal; nothing of theirs is stored or restored here.
- A captive can't change dimension or die (`TrialsPlayerMixin`). A "death" ends in `Trials.beaten`.
- Going creative and leaving the dimension frees an operator.

## The kidnapping (`Abduction`)

Whoever walks in on a kidnapping before the black (a squadmate within 50 blocks, or anyone in the forbidden places there) joins that team. One clock per group: OMEN, ATTACK, PULSE, LOAD (waits until every client has drawn the cell, 10 s at most), DRAG, WAKE. Everybody is a
saved member from the first tick. A squadmate who arrives later gets a short version of their own. Clients only draw the stage
(`client/space/mars/trials/TrialsScene`).

Forbidden: the cities (`MarsCities`, their wells below Y -40 too), deep caverns (the great sinkholes, `MarsSinks`, lead down to them), and the ground over a city (`city_surface`: within `CITY_R` = 235 of its middle and no higher than `CITY_HIGH` = 40 over the terrain; drums 50 further out).

At the PULSE, for a late squadmate, at the start and end of every match and on leaving, `TrialsGuard.toBase` (one `step(...)` line per power in `BASE`) turns everybody back through each power's own code: Saiyan (Great Ape first), Shazam, Sentry's takeover and controlled Void, Omnitrix, Max Steel, Miraculous and Rangers, Stands, Symbiote, Moon Knight, Black Panther, Ghost Rider, Green Lantern, Beast Boy, Blue Beetle, Nova, Quirks, Hulk, Titan, All Might, plus every dimension-change handler. Armour-only suits stay on.

`MarsTrialsMod.KIDNAPPING` is the master switch (on since 2026-12-08), `projectheroMarsKidnapping` the gamerule. Peaceful turns it off too.

## Matches (`ArenaRun`)

The lift leaves when everybody online stands on it. Once half the team has waited there for a minute, the guards fetch the others.

The bars are vanilla boss bars, two per team (`TrialsBars`): the match (`TrialMatch.progress`, so bosses need no bar of their own) and the crowd. No custom-drawn bars anywhere in the Trials (user).

It is the `TrialArena` and `TrialHazards` the match code sees. Crowd bar per match: 20 for damage, up to 15 for tricks (`cheer`), 10 when
nobody went down. Marks per win: 10 + 3 x match. The crowd is drawn from buffers built once (`TrialsArenaFx`).

## Commands

`/trials`, `/trials join`. Ops: `/marstrials capture | free | match | start | win | lose | champion | reset | info`.

Match 8 (Sinking): a Cinderguard a second (`CinderguardEntity.MELT` = 20 ticks) in the drawn or real lava dies to `GENERIC_KILL`, credited to its last attacker, so it counts and drops loot.
