# Part damage for normal Iron Man suits (proposal)

Your rule: **weaker, never off.** Nothing here is built yet. All numbers are picks and easy to change.

## The steps

| Colour | Part has left | What it does |
|---|---|---|
| Blue | 85% or more | Nothing |
| Yellow | 60 to 85% | Nothing, just a sign |
| Orange | 34 to 60% | 15% weaker |
| Red | Under 34% | 30% weaker. It never gets worse than this |

## What each part lowers

| Part | Gets weaker | Both at red |
|---|---|---|
| Arm | Damage of what that arm fires or punches. Two-handed moves use the average of both arms | 30% less damage |
| Leg | Running and flight speed. Each leg counts for half: 7.5% at orange, 15% at red | 30% slower |
| Chest | Unibeam damage, and how fast power comes back | |
| Helmet | Lock-on range only | |

Example, Mark III: a repulsor shot does 14. From a red arm it does about 10. Shots take turns between the arms, so with one red arm every second shot is weaker. Lock-on goes from 70 blocks to 49 with a red helmet.

Shoulder rockets and other weapons that aren't on an arm stay at full damage.

## How hits are shared

- The suit's armour number stays the real one. The parts only split it up:
  helmet 10%, chest 30%, each arm 15%, each leg 15%. Added up they are always the armour number.
- Every hit lands on **one random part**. Not where it struck: on the Hulkbuster that hit the head and chest too much.
- If a part has nothing left, the rest of the hit goes to another part.
- In a quick calculation the first part went red at about 65% armour. At 50% about two parts were red.

## Repair

- Everything that repairs a suit today also repairs its parts, **the worst part first**:
  the Suit Repair Kit (half the armour), the Gantry and Suit Platform (10 minutes for a full repair), and iron in the suitcase.
- No new items and no new keys. A fully repaired suit has every part blue.

## With the rules you have now

- Suits lose armour exactly as fast as now.
- At 0 armour the suit still shuts down as it does now. That comes from the whole suit, never from one part.
- Both Hulkbusters keep their own part rules, and Veronica still brings the new parts.
- Nanotech suits follow the same steps. Their parts get better when the nanites repair the suit.

## What the HUD shows

- The colour of each part, all the time.
- A short warning when a part turns red, such as "LEFT ARM 30% WEAKER". Low power has its own warning beside it.

## What it takes to build

- Save the six parts with the suit, so they stay with it when it's taken off, stored or sent out.
- Share hits and repairs over the parts (`IronManDamage`, `IronManEnergy`).
- Tell every weapon which arm it fires from. This is the biggest job: most suits have their own weapons.
- Slow flight and running (`DirectionalFlight`), shorten lock-on (`IronManHighlight`).
- Update the Guidebook and add tests.
