# Arthur Pendragon -- design (v0.18.2; form and moveset v0.18.5)

Requested 2026-12-05 for update v0.18.2. Arthur Pendragon as the **Prototype Saber** (Fate/Prototype, Fate/Prototype: Fragments of
Sky Silver, Fate/Grand Order): the King of Knights with **Excalibur Proto**, the sword sealed by the thirteen **Restraints of the
Round Table**. Hero-Tier **Primary** power, Guidebook section **Other Heroes** (Fate). The skill list came from the user's Discord;
the user picked **"Seals open in big fights"** and left the rest to me.

House rules: H = power selector only (no H/N moves, no H/N HUD boxes; v0.18.5 the user assigned H to the form, v0.18.7 N to the uniform); X = movement, V = utility/mode, the other keys attack.
Beams call `BeamClash.report(...)` every live tick and their renderer checks `BeamClashClient.hides(entity)`.

## Lore used

- **Excalibur Proto** is locked behind **13 Seals** (the Restraints of the Round Table) set by Arthur and his knights so the sword
  is never misused. Each seal is approved by one knight when its condition holds (Bedivere's: *the wielder fights someone stronger
  than himself*; Arthur's own: *a battle to save the world*). The sword works with some seals closed, but **more than half** must
  be open to unleash its real light, and all thirteen for the full release.
- **Invisible Air**: the blade is wrapped in compressed wind that bends the light, hiding it and its length; released, the wind
  becomes **Strike Air**, a hammer of air.
- **Mana Burst**: mana pushed out through the body and the blade for speed and force. **Sign of the Red Dragon**: his dragon's
  heart floods him with mana for one decisive blow.
- **Rhongomyniad**: the Holy Lance, a pillar of light that pins the world in place.
- Class skills **Magic Resistance** and **Riding**; personal skills **Charisma**, **Instinct (Intuition)**, **Gigantic Beast
  Hunt** (he slew giants and beasts), **Dazzling Journey** (taken here as the shining leap of a knight-errant on the road).

Sources: TYPE-MOON wiki pages on Saber (Fate/Prototype) and Excalibur Proto; TV Tropes "Fate/Prototype Servants" (13 seals, more
than seven needed for its full potential, Bedivere's condition). There is no official list of all thirteen conditions, so the
knight names and lines below are ours.

## The 13 Seals -- "open in big fights" (the user's rule)

A **big fight** is any of these, checked twice a second:

- he is a participant of an active `event/` raid or world event (`EventManager.forPlayer`), or stands inside one's radius
  (`EventManager.at`);
- a vanilla raid is running where he stands;
- a **boss** is near: a living thing within 48 blocks that has the `c:bosses` tag or 150+ max health (every raid / world boss
  in the mod is 150+) and is hostile or hunting a player.

The fight **lingers 30 seconds** after the last check that found one (so a boss stepping out of range doesn't slam the seals).

How the seals open:

1. The moment a big fight starts, **Seal I (Arthur -- "a battle to save the world")** opens.
2. After that, **Resolve** builds and every **40 Resolve** opens the next seal, one by one up to XIII:
   - +1 a second just for being in the fight;
   - +0.5 per point of health his moves take off (x2 against a boss; Excalibur's own beam builds none), so roughly 120 damage to a boss opens Seal VII and 480 all thirteen;
   - +1.5 per point of damage he takes.
3. **Sign of the Red Dragon** (C) opens one more seal on the spot when it lands in a big fight.

When the fight ends the seals **close again, one a second** (the HUD shows them going out), and Resolve is lost.

| Seal | Knight | Approves "..." |
|---|---|---|
| I | Arthur | a battle to save the world |
| II | Bedivere | a battle against one stronger than thyself |
| III | Gareth | a battle for the people |
| IV | Gawain | a battle in the light of the sun |
| V | Kay | a battle not fought alone |
| VI | Tristan | a battle that will be sung of |
| VII | Lancelot | a battle against an enemy of the realm |
| VIII | Lamorak | a battle that asks for courage |
| IX | Gaheris | a battle for a sworn oath |
| X | Agravain | a battle with a just cause |
| XI | Percival | a battle against the inhuman |
| XII | Mordred | a battle without regret |
| XIII | Galahad | a battle with a pure heart |

**Weakness**: outside big fights no seal is open. **Excalibur** (Shift+Z) needs **7 open seals** and is refused otherwise ("The
Seals hold"); **Rhongomyniad** fires short and weak; the Red Dragon strike opens nothing. At **13 seals** Excalibur is the **Full
Release** (wider, longer, harder).

HUD: the 13 Seals as a row of 13 small seal pips (lit gold when open, a white flash when one breaks, red-dark when closed), with
the Resolve toward the next seal as a **Hairline** under them; the mana bar is a **Meter**.

## Getting it -- the Sword in the Stone

- A new block, **the Sword in the Stone** (Caliburn's stone): a mossy stone with the sword standing in it. It generates **rarely
  on the surface of plains, meadows, sunflower plains, flower / birch / plain forests and cherry groves** (about one per 200
  chunks in those biomes).
- **Right-click it with an empty hand** and the sword comes out: a pillar of light, a bell, and you are **Arthur Pendragon**. The
  stone stays, empty, as a marker.
- **v0.18.7: the Trial of the Stone** (user: "you need to beat a minigame to pull it out of the stone"; `StoneTrial`,
  client `StoneTrialClient`). Right-click with an empty hand: you grip the hilt (two-handed pose, seen by everyone) and a
  **Worthiness** bar (plain Meter) shows a gold zone and a marker sweeping back and forth. Right-click (the use key) while the
  marker is in the gold: the sword rises a step out of the stone (block state `rise` 0-2), the stone cracks, a chime rings.
  **3 hits in a row** win (the old pull: pillar of light, bell, Caliburn). Gold zone 26% / 19% / 13% of the bar, the marker's
  round trip 50 / 40 / 32 ticks (the last gold is about 0.1 s wide). A **miss**: the sword sinks back with a dull clang, "The sword does not move. Not yet.", and that
  player waits **10 s**. Walking more than 3.5 blocks off, taking damage, changing dimension or 30 s with no press lets go (no
  wait). One player per stone at a time ("Someone else is trying the sword."). The server judges every press: the client sends the
  marker it saw, and it counts only if the server's own marker matched it (within 0.08) in the last 6 ticks and it lies in the
  gold. Primary replacement, the unique-powers gamerule and "serums never" are unchanged (checked when the trial starts and again at
  the pull). `/projecthero power grant arthur` skips the trial. Risen models come from `scratchpad/arthur/gen_stone_rise.js`.
- Like every Hero-Tier power it **replaces your Primary**. With the unique-powers gamerule on, the sword won't move for a second
  player while someone is Arthur. **Random serums never give it.**
- Testing: `/projecthero power grant arthur <player>`, `/projecthero power tune arthur (mana <0-100> | seals <0-13> |
  cooldowns)`. The stone is in the creative tab.

## Excalibur -- the item

- Given when the power is granted: **Excalibur**, a sword (12 attack damage, 1.6 speed), unbreakable, no enchanting needed.
- It is **his alone**: if it leaves his inventory (dropped, thrown) the item vanishes and **comes back to his inventory** within a
  second; on death it isn't dropped and is back on respawn. Anyone else who somehow holds one loses it. Only one at a time.
- **v0.18.5 look**: a 3D model after the user's reference art (`scratchpad/arthur/gen_excalibur.js`): a long cream-white blade with
  an engraved inscription, a navy panel with a gold frame and cross at its base, a wide gold crossguard rising outward with a navy
  inlay line, a navy grip and a gold pommel. The GUI shows a flat icon rendered from the model (`ExcaliburRender`,
  `ExcaliburItemRenderMixin`).
- **Invisible Air** (V): while on, the whole sword is a colourless copy at **5% opacity** -- it reads as invisible. Vanilla item render
  types discard anything under 10% alpha, so that model is drawn with `entity_no_outline` (no cut-off). The inventory icon is a
  faded colourless one so it can still be found. A sword move fired while he holds something else switches his
  hotbar to Excalibur first (if it's on the hotbar).

## Passives

| | |
|---|---|
| Health | 40 (+20) |
| Damage taken | 15% off every hit; **v0.18.7: in the form 80% off** instead (a 20 hit lands as 4; `ArthurConfig.FORM_DAMAGE_RESIST`, in `ArthurDamage.reduced`, once per hit) |
| Armour (v0.18.7) | in the form only: 20 armour + 8 toughness, a full diamond set (`Arthur.reconcile`, attribute modifiers `arthur_form_armour` / `arthur_form_toughness`, on with H, off with H, revoke) |
| Magic Resistance | 50% off magic, indirect magic, dragon breath, sonic boom and lightning; harmful effects wear off twice as fast |
| Riding | on any mount: the mount gets Speed II, Jump Boost II and Resistance II and takes no fall damage; his hits +25% from the saddle |
| Gigantic Beast Hunt | +35% damage to bosses and big creatures (c:bosses, 100+ max health, or 2.5+ blocks tall) |
| Instinct | a warning tick (sound + HUD flash) when a projectile is coming at him; once every 12 s he sidesteps a projectile hit entirely |

## Mana

0..100 mana pays for the moves; refills 4 a second (6 while seals are open). Shown as a **Meter**.

## The moves

| Key | Move | What it does |
|---|---|---|
| Left click | **Knight's Combo** (v0.18.5, was R) | With Excalibur in hand in the form (aimed at a block it mines as usual): 4 hits -- a wide cut, a return cut, a rising cut (100-degree arc, reach 4, 5 with Invisible Air), then a lunging thrust (40 degrees, +1.5 reach, knock-back): 9 / 9 / 11 / 15 (+2 each with Invisible Air). Sprinting into the first hit lunges him forward (+2 reach). 0.4 s between hits, 1 s after the thrust; a missed beat (1.2 s) restarts. Free. |
| Right click | **Knight's Guard / Instinct Parry** (v0.18.5, was G) | Hold: 60% off hits from a 120-degree arc in front, at a walk (the BLOCK use pose); breaks after taking 30 raw (drains 4/s), then 3 s before it rises. Raising it opens the parry window, 0.25 s (0.5 s from 10 seals): the next melee or projectile hit is cancelled and he ripostes (16 + 1 s stagger, within 6 blocks). 10 mana when it lands, then 4 s; 1 s after a window that caught nothing. |
| R | **Strike Air** (v0.18.5, was Shift+R) | Releases the wind: a 10-block cone (13 from 5 seals), 14 damage and a huge shove (with Invisible Air on; it then can't be raised for 10 s), or a weaker 8-damage gust without it. 20 mana, 8 s. |
| Shift+R | **Wind Blade** (v0.18.5) | A crescent of compressed air flies 18 blocks (1.5 a tick) down his look, 10 to everything on its line once, stopped by walls. 2 charges (3 from 5 seals), one back every 5 s, 0.4 s between throws. 12 mana. |
| G | **Mana Burst Smash** (v0.18.5, was Shift+G) | On the ground: a mana-thrown leap, then a slam on landing; in the air: slams straight down. 4-block shockwave, 14 damage and a knock-up. 25 mana, 10 s. |
| Shift+G | **Giant-Slayer** (v0.18.5) | 0.8 s wind-up (slowed, light climbing the raised blade), then one cleave down a 3.5-block line: 24, x1.5 to bosses and big creatures before Gigantic Beast Hunt (about 48), stripping their Resistance and Absorption. From 10 seals a wave of light runs on to 10 blocks for half. 30 mana, 18 s. |
| X | **Mana Burst Thrust** | An 8-block mana dash with the blade forward; 8 to everything he passes. On a mount, the mount dashes. 15 mana, 3 s. |
| Shift+X | **Dazzling Journey** | A shining leap forward and up, gliding (slow fall) with a gold trail; while airborne in it every projectile misses (v0.18.5); the next landing within 4 s crashes for 10 in 3 blocks. 20 mana, 8 s. |
| Z | **Rhongomyniad** | 0.75 s charge, then the Holy Lance: a held pillar of white-gold light (2 s) that pierces everything on its line, 5 + 0.8 per open seal every quarter second, and a pillar of light erupts where it ends (10 + 1 per seal around it). Outside a big fight: 24 blocks long; in one: 40. BeamClash. 35 mana, 25 s. |
| Shift+Z | **Excalibur** | Needs **7+ seals**. 1.5 s raising the sword as light gathers, then a huge golden beam held for 3 s: 6 + 1.5 per seal per hit (every 5 ticks per target), 64 blocks, 2.5 wide; **Full Release at 13 seals**: 96 blocks, 4 wide, +25%. BeamClash. 60 mana, 60 s. |
| C | **Sign of the Red Dragon** | 1 s mana flood (red-gold swirl, slowed), then one decisive strike on the target he looks at within 6 blocks (or a wave 8 blocks ahead): 30 + 3 per open seal. In a big fight it opens one more seal. 50 mana, 45 s. |
| Shift+C | **Mana Burst** | A mana explosion around him (5 blocks, 10 damage, knockback) that leaves him in Mana Burst for 8 s: Speed II, Haste II, +30% to his moves. 30 mana, 20 s. |
| V | **Invisible Air** | Wind sheath on / off (free). On: blade hidden, +2 damage, +1 reach. |
| Shift+V | **Charisma -- Rally** | Squadmates and every non-hostile player within 16 blocks get Strength I, Resistance I and Regeneration I for 15 s; he gets Regeneration I. 25 mana, 40 s. |

**Seal milestones (v0.18.5, the user's pick):** 3 Blade of Light (combo +15%, gold trail), 5 Gale (Wind Blade's 3rd charge, Strike Air
13 blocks), 7 Excalibur (and a faint armour glow), 10 Holy Swordsman (Giant-Slayer's wave of light, parry window doubled), 13 Full Release
(every move +20% in `Arthur.bonus`, mana x2, gold armour glow). Each is announced once as the seals climb (`ArthurMoves.milestones`).

Bonuses stack on every move's damage: Invisible Air (sword moves), Mana Burst (+30%), Riding (+25% mounted), Gigantic Beast Hunt
(+35% on big targets). Boss threat: every hit is his own player damage, so bosses' shared threat table sees him.

## Look

- **v0.18.5: the form (H).** Plain H transforms him into Arthur Pendragon and back (Shift+H still opens the power wheel); drawing
  the sword transforms him at once. Every move needs the form; the passives, mana, Seals and Excalibur stay with him either way, and
  the HUD only shows in the form. The 1.5 s transform: the knight's armour forms texel by texel from the soles up behind a glowing
  gold line, with a ring of wind and gold motes climbing him, three plate clanks and a bell (it dissolves from the head down when he
  changes back). The lore fits: his armour is woven from mana, called up for battle and dismissed.
- **Skin** (v0.18.5, replaced v0.18.7): "[Kari] F/GO - Arthur Pendragon" from PlanetMinecraft (borrowed, ships publicly; the user
  picked it) replaced the player's skin through `getTextureLocation`.
- **v0.18.7: the uniform (N)** (user: "remove the normal skin parts of the model so that the player can just toggle the Arthur armour
  by pressing N. Remove the option from the I menu ... Equipping the armour shouldnt add any armour value or damage resistance. When
  in the Arthur form players shouldnt be able to equip armour if the Arthur uniform is turned on"). The same skin with its head
  (face and hair, base and hat layers) cleared is now the **uniform**: `textures/entity/arthur/form_slim.png` (slim arms) and
  `form.png` (wide), from `scratchpad/arthur/make_arthur_form.js`. `ArthurFormRender` draws both of its layers on the body, arms
  and legs a hair over the player's OWN skin (no texture swap any more); the player's jacket / sleeves / trousers are hidden under it,
  their hat layer (hair) stays (`PlayerModelMixin`, `showsWearerHat`); the first-person gauntlet is drawn over their own arm.
  - **N** switches it on / off (`ArthurActionPayload.TOGGLE_UNIFORM`, `Arthur.toggleUniform`; action-bar line, a clank and gold
    motes; never refused by power suppression; works out of the form too and applies at the next change). `ArthurState.uniformOff`
    is saved under the old `skin_hidden` key, so anyone who had hidden the skin keeps the uniform off; synced to everyone, kept
    through revoke / re-grant. The I-page **Arthur Skin** button and its lang keys are gone.
  - **It is only a look**: no armour, toughness or resistance; the form gives the diamond armour and the 80% shrug either way.
  - **The armour rule**: in the form with the uniform on, `TransformArmourLock` (source `arthur`, `Arthur.uniformShows`) refuses
    armour in every slot (inventory clicks, shift-click, number keys, right-click, dispensers) and moves worn pieces into the
    inventory (dropped at his feet, no despawn, if it's full); turning the uniform off or leaving the form puts them back on. With
    the uniform off the form wears armour as usual (and it shows).
  - Off: no knight's armour, waist cloth, transform or seal glow. The HUD gets an "Armour off (N)" tag; the hold-key move list shows
    H (change back) and N (Armour: On / Off). Excalibur, the beams, the moves and the server's transform wind / sounds are unchanged.
- **v0.18.7: the tabard skirt** (user: "arthur waist skirt thing is only on the one side of his leg, it should be on both sides ... make
  it look like the reference image", a Saber figure). `ArthurWaistClothLayer` now hangs three panels from under the belt to the
  ankles: a 5 px front panel down the middle (white sigil near the hem) and a left and a right panel, each from the side of the hip
  (x 4.36, clear of a leg swinging forward) round to the middle of the back, meeting at a narrow back split; the legs show through
  the two front splits. All royal blue with gold edges (white piping inside the side panels) and silver faulds (hip plates) along
  the top, in the uniform's own colours (`waist_cloth.png`, `make_arthur_form.js`). Each panel is its own cloth simulation; a leg
  swinging back pushes out its own side's back half; the elytra rule now hides both side panels. Part of the N uniform as before.
- **v0.18.7: the Alt move list never covers the HUD** (user: "fix all the known issues"). In small windows (854x480, GUI 427x240) the
  list was too tall for the room above the HUD tags and was clamped to the top of the screen, over them. `MoveListOverlay.draw` has an
  overload taking the HUD's left edge: when the list doesn't fit above, it goes beside the HUD on its left (re-wrapped to the room
  there, never under 100 px), kept above the hotbar / hearts / food rows where it would cross them. Arthur's HUD uses it; the other
  HUDs keep the old call (same as before) until they move over.
- **v0.18.7: hide the skin** (replaced the same day by the uniform above): an I-page Shown / Hidden button.
- **v0.18.7: the Fate unlock order** (user's pick). `ArthurState.swordStage`: CALIBURN -> BROKEN -> EXCALIBUR -> AVALON.
  Saves from before have no stage and load as EXCALIBUR (they keep their sword). `/projecthero power grant arthur` and the stone
  give CALIBURN; `/projecthero power tune arthur stage <caliburn | broken | excalibur | avalon>` jumps there for testing.
  - **Caliburn** (`ArthurItems.CaliburnItem`, a gold-tier `ExcaliburItem`: 9 attack, unbreakable, his alone, comes back like
    Excalibur; combo and guard the same; flat 32x32 handheld from `scratchpad/arthur/gen_caliburn.js`). Locked
    (`ArthurConfig.CALIBURN_LOCKED`, greyed on the HUD, refused with a line): the Excalibur beam (Shift+Z), the Sign of the Red
    Dragon (C) and Giant-Slayer (Shift+G). His move damage x0.75 (`Arthur.bonus`). It never sees 7 Seals.
  - **The break**: the 5th Seal opening (`ArthurSeals.openSeal` -> `Arthur.breakCaliburn`): shards of the item, gold dust, a
    flash, item-break + glass + anvil, a title, a chat line; Caliburn Fragments in its slot. BROKEN: no sword, every move refused,
    passives stay. Lost fragments come back (none on him and none lying within 48 blocks).
  - **The Lady of the Lake**: fragments lying in water that's part of at least 25 connected water-source surface blocks (5x5;
    `Arthur.lakeSurface`, checked twice a second, within 48 blocks). They sink; a `LadyHandEntity` (visual only, never saved,
    `LadyHandRenderer`: a samite-sleeved arm on `lady_hand.png` holding the real Excalibur model) rises over 2 s, holds the
    sword up, and at 3.1 s the sword flies to him in a gold trail (`swordDueAt` hands it over, so an unloaded scene can't lose
    it); a title; it sinks.
  - **Avalon**: the first Full Release (13 Seals) on the EXCALIBUR stage. Passive: +1 health every 2 s while hurt. Once per 10
    minutes a killing blow (`ALLOW_DEATH`, not /kill or the void) is turned aside: 10 health, untouchable 4 s (`ALLOW_DAMAGE`
    refuses every hit), a totem-like burst. HUD tag: Avalon ready / Avalon m:ss / Untouchable s. It runs before the squad
    knockdown (that one is in the LATE phase), so a ready Avalon saves him first.
- (v0.18.2, replaced) **Suit**: a painted second-skin knight armour and a long deep blue cape (`scratchpad/arthur/make_arthur_suit.js`
  still paints Excalibur and the stone; its suit/cape outputs are unused).
- **Excalibur**: a JSON handheld model (32x32 texture): gold cross-guard, blue grip, silver blade with a blue fuller; with Invisible
  Air, an animated translucent swirl of wind in the blade's shape.
- **Beams**: Excalibur is a thick gold-white column with a soft gold glow; Rhongomyniad a narrower white-blue lance with a vertical
  pillar at its end. Both hidden while locked in a beam clash.

## Files

`src/main/java/com/projecthero/mod/arthur/` (Arthur, ArthurMod, ArthurConfig, ArthurAbilityManager, ArthurMoves, ArthurSeals,
ArthurDamage, ArthurItems, ExcaliburItem, SwordInStoneBlock, data/ArthurState, data/ArthurAttachments) and
`src/client/java/com/projecthero/mod/client/arthur/` (ArthurClient, ArthurHud, ArthurFormRender, ArthurWaistClothLayer, ArthurBeamRenderer, ExcaliburRender; v0.18.5)
plus `ArthurFirstPersonArmMixin`, `ArthurComboAttackMixin` and `ExcaliburItemRenderMixin`. Gametests: `ArthurGameTests`.
