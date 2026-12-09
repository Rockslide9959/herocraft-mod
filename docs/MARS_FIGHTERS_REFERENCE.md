# Mars fighters: the ten matches, Uthgra'vuul and the gladiator gear (v0.18.2)

Code: `space/mars/fighters` (main and client). The arena, the prison and the rules are mars-trials' (`space/mars/trials`, API in `space/mars/api`).
Test a match: `/marstrials capture <you>`, `/marstrials match <you> <n>`, `/marstrials start <you>`.

## How it fits together

- `Matches` holds the ten `FighterMatch`es. `FighterMatch` has what they share: waves through the gates, scaling, who targets whom, the rules against
  fighting from the air, bringing strays back.
- `TrialMob` is the base of every fighter. `Gladiator` (player model) plays `FighterClips`; `TrialBeast` has a GeckoLib body; `GiantFighter` adds
  hit boxes that follow the animation on the server (`BodyRig`, `BodyPose`, `FighterPart`), the shared threat table and one-blast-one-hit.
- Nothing is saved: giants, parts, shots and chariots are `noSave`, and any fighter whose match stops calling it for 5 s removes itself.

## Scaling

On top of the arena's (10% easier per loss, more or tougher enemies per player, 1.6x for champions):
- A team of heroes meets up to 2x health and 1.4x damage (`FighterMatch.power`); half of that for people with a minor power.
- A wave wiped out within 3 s makes the next one 2.2x as big, within 7 s 1.5x.
- More than 40 blocks away: 40% damage. In the air and out of reach: 35%. After 5 s in the air comes a warning, after 7.5 s chains pull you down.
- Outsiders do no damage. Enemies find invisible players.

## The fighters

| Match | Enemy | Health | Damage | Trick |
|---|---|---|---|---|
| 1 | Dust Hound | 22 | 5 | circles, then lunges; they take turns |
| 2 | Recruit / Guard | 34 / 60 | 6 / 8 | shield wall takes 15% from the front, turns slowly; breaks when the captain dies |
| 3 | Crystal Crawler | 45 | 9 | armoured; a spike under it flips it over |
| 4 | Urgh, Sylith, Omna, Skarr | 170, 95, 100, 95 | 13, 10, 6, 10 | tank, archer, healer, blade; the last one gives up |
| 5 | Gorehorn | 520 | 17 | hide takes 40%; a rammed pillar stuns it 7 s at 150% |
| 6 | Dust Wraith | 48 | 12 | only solid while striking |
| 7 | War Chariot | 90 + crew | 10 ram | stalls on pillars, right-click to take it |
| 8 | Cinderguard | 60 | 12 | lava rises, pillars sink; falling in puts you back on a pillar |
| 9 | Phobos, Deimos | 280 each | 12, 10 | both down within 10 s |
| 10 | Uthgra'vuul (Kharak in code) | 2600 | 17 | below |

Measured with a bot that never dodges, in Protection III diamond with Sharpness IV (damage taken): 1: 13, 2: 46, 3: 23, 5: 38, 6: 36, 7: 38, 8: 44, 9: 44 to 49.
Against Uthgra'vuul it gets him to 53%. Replay: `bash scratchpad/mars_fighters/client.sh m5` (f5 films, t5 is a team of four, g5 a very strong one, `edge`, `looks`).

## Uthgra'vuul - The Unchallenged (`KharakEntity`)

Four weapons until 55% health (one breaks every 11.25%), then rage until 24%, then the Pit. `setHealth` and `hurt` stop at the next step, so nothing is
skipped; `/kill` works. A grab lets go after 1.2% of his health in damage.

## Gear

- Crimsonite gladiator armour: Star Alloy's numbers (3/8/6/3, toughness 2.5). Full set: sealed suit, Glory (+3% melee per melee hit, 10 at most, 5 s),
  Second Wind (below 25% health: 12 health, every 90 s).
- Cleaver 10 damage, 1.5 speed, Reap 120% within 4 blocks (6 s). Spear 9, 1.3, +1.25 reach, thrown 140%, 70% on the way back. Maul 14, 0.75, slam 100%
  within 5 blocks (9 s). Shield 7, blocks, charge (5 s).
- First win: the set and a weapon. Every win: a weapon you don't carry yet. Harder Trials: 8 Crimsonite Ingots too.
- The title: `GladiatorGear.TITLE`, `/champion` toggles it.

## Assets

`scratchpad/mars_fighters`: `assets.js` (GeckoLib bodies and clips), `people.js` (skins, 3D parts, `FighterClips`), `gear.js` (armour and weapon meshes),
`items.js` (icons, models, tags, text), `client.sh` + `harness_body.java.txt` (a bot that plays the matches: `looks`, `m3` = match 3 in diamond, `g3` = strong).
All sounds are Minecraft's own.
