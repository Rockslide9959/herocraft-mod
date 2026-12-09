# Saiyan transformed moveset: proposal (v0.18.2, NOT built yet)

Waiting on the user's OK before any code. The form drains stay as they are.

**How damage works:** each move has a fixed range, written "lo to hi". The form's **Power %** puts the hit inside that range
(damage = lo + (hi − lo) × Power). The Power values are: Base 0, Kaioken 15/25/35, SSJ 30, Full Power 35, SSJ2 45, SSJ3 60, SSJ4 65, God 70,
Blue 80, Blue Kaioken 90, UI Sign 75, Mastered UI 100, Great Ape 50, Golden Ape 65.

**The rule:** each form swaps **one key, G (the Ki Blast Volley)**, for its own signature move. H, N and X never change. Kamehameha
(Shift+G), Saiyan Rush (R) and the punch combo (left click) stay. Where a form already had its signature move built into another key
(the SSJ3 Dragon Fist at the end of Rush, the SSJ4 10x Kamehameha on Shift+G), the move goes to G and the old key goes back to normal,
so nothing appears twice.

## The base kit (every form unless the tables below say otherwise)

| Key | Move | What it does | Damage | Cooldown |
|---|---|---|---|---|
| Left click | Punch Combo | 4 punches and kicks, then a spinning kick that knocks back | 7–14 each, finisher 11–22 | none |
| R | Saiyan Rush | Dash 6 blocks into a 4-hit combo, the last hit knocks back | 20–40 total | 4 s |
| Shift+R | Meteor Strike | Kick them 8 up, vanish, slam them back down | 18–36 | 10 s |
| G | Ki Blast Volley | 6 homing blasts in 1.5 s | 4–8 each | 6 s |
| Shift+G | Kamehameha | Hold up to 3 s; size, range and damage grow; clashes | 30–60 full | 18 s |
| X | Instant Transmission (hold: travel menu) | Teleport up to 100 blocks or behind a target | – | 8 s |
| Shift+X | Afterimage | 5-block dodge; the image draws mobs for 3 s | – | 6 s |
| Z | Spirit Bomb | Hold up to 6 s gathering life, then throw | 100–200 full (half with no life) | 60 s |
| Shift+Z | Solar Flare | Blinds and stuns everyone within 10 blocks for 3 s | – | 20 s |
| V | Charge Ki | Hold: 12.5 Ki a second (30% faster in a full outfit) | – | – |
| Shift+V | Destructo Disc | A disc thrown 40 blocks that cuts through everyone | 14–28 | 10 s |
| C | Kiai Burst | Shout: hits within 5 blocks, knockback, kills projectiles | 10–20 | 8 s |
| Shift+C | Earth Breaker | Leap and punch the ground, 7-block blast | 16–32 | 12 s |

## Every form, every key

**Bold** marks a change from the base kit. **G (NEW)** is the proposed signature move. Moves without a damage figure are the same
as in the base kit, scaled by that form's Power.

| Form | Click | R | Shift+R | G | Shift+G | X / Shift+X | Z / Shift+Z | V / Shift+V | C / Shift+C | Passives already in |
|---|---|---|---|---|---|---|---|---|---|---|
| Base | Combo | Rush | Meteor | Ki Volley | Kamehameha | IT / Afterimage | Spirit Bomb / Flare | Charge / Disc | Kiai / Breaker | Ki regen 4/s |
| Kaioken I–III | Combo | **Rush, 6 hits, 30% shorter cooldown** (as now) | Meteor | **G (NEW): Kaioken Attack** | Kamehameha | same | same | same | same | 10/20/30% faster |
| Super Saiyan | Combo | Rush | Meteor | **G (NEW): Meteor Smash** | Kamehameha | same | same | same | same | 50% KB resist, faster blasts |
| Full Power SSJ | Combo | Rush | Meteor | **G (NEW): Meteor Smash** | Kamehameha | same | same | same | same | + Ki refills in form |
| SSJ2 | Combo | Rush | Meteor | **G (NEW): Lightning Strike** | Kamehameha | same | same | same | same | melee chain lightning, 15% crit |
| SSJ3 | Combo | **Rush back to the normal 4 hits** (Dragon Fist moves to G) | Meteor | **G (NEW): Dragon Fist** | Kamehameha | same | same | same | same | – |
| SSJ4 | Combo | Rush (clawing, as now) | Meteor | **G (NEW): 10x Kamehameha** | **Kamehameha back to normal** (10x moves to G) | same | same | same | same | +8 armour, heals near foes |
| SS God | Combo | Rush | Meteor | **G (NEW): God Ki Pulse** | Kamehameha | same | same | same | same | ignores 40% armour, heal 1/1.25 s, hidden 16+ blocks |
| SS Blue | Combo | Rush | Meteor | **G (NEW): Final Flash** | God Kamehameha (as now) | same | same | same | same | blasts pierce, −15% cooldowns |
| Blue Kaioken | Combo | Rush | Meteor | **G (NEW): Blue Kaioken Rush** | God Kamehameha | same | same | same | same | −40% cooldowns, 30% faster, no healing |
| UI Sign | Combo | Rush | Meteor | **G (NEW): Auto-Counter** | Kamehameha | same | same | same | same | dodges 85% of melee and projectiles |
| Mastered UI | Combo | Rush (8 hits, as now) | Meteor | **G (NEW): Auto-Counter (Mastered)** | Kamehameha | same | same | same | **Kiai = Silver Dragon Flash** (as now) | dodges 95%, punches back |
| Great Ape | Stomp | Stomp (×3 chain) | – | – | Mouth Blast (hold) | Leap / – | – / – | Chest Beat / – | Ground Pound / – | own kit, no change proposed |
| Golden Great Ape | Stomp | Stomp | – | – | Mouth Blast | Leap / – | – / – | Chest Beat / – | Ground Pound / – | own kit, no change proposed |

## The new signature moves (all on G, replacing the Ki Blast Volley in that form)

| Form | Move | What it does | Range | At that form | Cooldown |
|---|---|---|---|---|---|
| Kaioken I–III | **Kaioken Attack** | A red streak: dash 10 blocks straight through every enemy in the line, hitting each once | 22–44 | 25 / 28 / 30 | 10 s |
| SSJ, Full Power | **Meteor Smash** | Leap at the targeted enemy (up to 12 blocks), double-fist hammer down, small shockwave (3 blocks, half damage) | 26–52 | 34 / 35 | 12 s |
| SSJ2 | **Lightning Strike** | Points up: a bolt hits the targeted enemy (up to 24 blocks), then jumps to 3 more within 5 blocks at half damage | 28–56 | 41 (20 chained) | 12 s |
| SSJ3 | **Dragon Fist** | Dash punch; a golden dragon bursts out and pierces everyone along 16 blocks | 40–80 | 64 | 20 s |
| SSJ4 | **10x Kamehameha** | Fires straight away at full size, no charge: a red beam 40 blocks long that clashes with other beams | 45–90 | 74 | 25 s |
| SS God | **God Ki Pulse** | A crimson ring out to 8 blocks: hurts enemies, heals you and nearby allies 4 health | 20–40 | 34 | 15 s |
| SS Blue | **Final Flash** | Arms spread then thrust forward; hold up to 2 s; a huge blue-gold beam 50 blocks long that clashes | 45–90 full | 81 full | 25 s |
| Blue Kaioken | **Blue Kaioken Rush** | Three blink-strikes, jumping between up to 3 enemies within 12 blocks (the same one again if alone) | 14–28 each | 27 ×3 | 12 s |
| UI Sign | **Auto-Counter** | 3 s stance: every hit or projectile aimed at you is dodged and answered with a strike (up to 5) | 16–32 each | 28 | 15 s |
| Mastered UI | **Auto-Counter (Mastered)** | The same, 4 s and up to 8 counters | 16–32 each | 32 | 15 s |

How they're built, for when the user says yes:

- The new beams (10x Kamehameha, Final Flash) call `BeamClash.report` every live tick, and their renderers check `BeamClashClient.hides`.
- The HUD move boxes and the wheel descriptions show the form's G move. Each new move gets a Guidebook line on its form's page and a
  wrapped tooltip.
- Ki: none of these cost Ki (moves never do; only forms do).

## Questions for the user

1. Is G (the Ki Blast Volley) the right key to swap? The other option is Shift+C (Earth Breaker).
2. SSJ3 and SSJ4: should the Dragon Fist and the 10x Kamehameha *move* to G (as proposed), or stay where they are as well?
3. Mastered UI: Auto-Counter on G as proposed, or the Silver Dragon Flash moved to G with Kiai back to normal?
