# Saiyan design (v0.17.3)

The core numbers live in `saiyan/SaiyanConfig.java` (its header table is the reference for Ki, Rage, Super Saiyan, Kaioken,
Zenkai, the stronger-foe bonus and flight); the moves in `saiyan/kit/SaiyanKitConfig.java`. This doc covers what was added
after the revamp: the hero landing, the tail, the hair being stashed, and the secret Ultra Instinct.

## Keys (unchanged rules)

H = the transformation key the power already had (selector-only rule: no new H/N abilities were added). X = movement, V = utility/mode.
Ultra Instinct uses the **same H press** as Super Saiyan: Base -> (H at full Rage) Super Saiyan -> (H again, once unlocked) Ultra Instinct.

## Hero landing (tester note)

`HeroLandingStyle.SAIYAN` (id 40, FIST pose, CRATER element, 18-tick hold), registered on `Saiyan::isFlying`. The shared system
gives the shockwave, crack, dust, thud and shake; `saiyan/SaiyanLanding` adds a Ki flash + fast shockwave + vertical ring,
scorch/crack crater, block chunks, a dust wall and gold Ki motes. Base: white core, gold edge. Super Saiyan: full gold, x1.6
size, a second slow golden wave, a rising aura column, sparks, the transform-burst sound, a gold vignette and a 25% heavier shake.

## Tail

User (round 2): "make it smooth and round like Spider-Monkey's tail and give it the same reaction rules".
`client/saiyan/SaiyanTailRenderer` (drawn from `SaiyanLayer`, so never in first person; ticked for every Saiyan in view from
`SaiyanVisualsClient`). Physics = Spidermonkey's spring chain, now shared as `client/render/SpringTail`: 7 world-space links
(Spidermonkey's lengths x0.9, about 17 px) from the lower back (body bone (0, 10.6, 2.0) px), springing toward the shared
`MONKEY_IDLE` / `MONKEY_WALK` rest shapes (low out behind, curling up into a hook; trailing and swaying with the walk cycle when
moving, slow idle sway standing), lagging and swinging on turns, loose and streaming when falling fast, gliding or flying
(Spidermonkey's web-swing rule), kept 3.1 px behind the back and legs and out of blocks. Crouching leans the root with the body
(Spidermonkey's rule; the old waist wrap is gone). Mesh = `client/render/TubeMesh`: a Catmull-Rom curve through the links,
4 samples per link, 10-sided rings with real normals, rounded tip; radius 1.1 px at the root -> 0.6 px -> a fuller 0.82 px tip,
plus a soft fixed fur mottle in the vertex colours and a lighter tip tuft (no translucent shell: it read as a grey outline). Colour eases over ~1 s:
Base brown `#6B4423`, Super Saiyan gold `#FFCF3A`, Ultra Instinct silver `#CDD6E2`, Kaioken red `#C0352C`; transformed tails glow.
Footage: `docs/screenshots/v0173/saiyan_tail_v2/`.

## Hair (stashed)

User: "remove the Super Saiyan hair from the mod for now, keep it stashed". Files and restore steps: `scratchpad/saiyan_hair_stash/README.md`.

## Ultra Instinct (secret)

Code: `saiyan/SaiyanUltraInstinct.java`. Saved in the synced `SaiyanState.abilityReadyAt` map (`ui_unlocked`, `ui_since`,
`ui_until`, `ui_lock`) because the state's record codec is at its 16-field limit.

**Unlock (once, permanent).** In a fight with a *stronger foe* (a boss, or 1.5x his max health; the existing 10 s window), be at
or below 25% max health (10 of 40) for 10 s in total and take at least 5 hits while there, without dying. Healing above 40%,
the stronger-foe window lapsing, or dying resets the count. On unlock: a silver flash and two chat lines (the second tells him
to press H as a Super Saiyan). The Guidebook only carries the hint "Beyond anger": a Saiyan pushed to the edge by a far stronger
enemy who keeps standing can find a calm beyond anger.

**Entering.** H while a Super Saiyan, unlocked, not exhausted, with 50+ Ki. Plays the transformation burst again in silver.

**The form (30 s max).**
- Silver aura (palette `#8C9CB8 / #E8F0FF / #FFFFFF`), silver tail, silver Ki colour, HUD title "Ultra Instinct" with its clock.
- +40% movement speed (and +40% flight speed) on top of Super Saiyan's; +25% damage on top of Super Saiyan's +35%.
- **Auto-dodge**: 60% of melee hits and 75% of projectiles are sidestepped, at most one every 6 ticks. He steps 1.6 blocks
  (fallback 0.96) perpendicular to the attack line onto the free side; a silver afterimage (the kit's GHOST effect) stays where
  he stood; a dodged projectile is removed. Explosions, fire, falls and invulnerability-bypassing damage can't be dodged.
- **Counter**: any hit he lands within 2 s of a dodge deals +50% more (on top of everything else).
- **Cost**: 3 Ki a second and no Ki regen. Ends at 0 Ki or after 30 s; Super Saiyan's own 3-minute timer is held while it runs.

**After.** Super Saiyan ends with it (its normal 60 s lockout and Rage reset), Slowness II + Weakness I for 10 s, and no Ultra
Instinct for 3 minutes. Death ends it quietly and still starts the 3-minute lockout.

**Op command (testing; not in the Guidebook):** `/projecthero power tune saiyan ultra` unlocks it, transforms and enters it.

Tests: `SaiyanUltraInstinctGameTests` (landing style, unlock count steps / reset, entry rules + Ki drain step, the dodge
chances via a forced roll, the counter, undodgeable damage, the end).

## v0.17.4: 3D flame aura, first-person rework, Dragon Ball sounds

User: "improve the first person animations for the ability please. the aura still looks 2d, can you recreate this style of aura
as a 3d aura that actually shows up around the player please". Look picked: the classic DBZ flame.

**Aura** (`client/saiyan/aura/SaiyanAuraRenderer`), replacing v0.17.3's viewer-facing sheets. A closed, slightly oval surface of
revolution round the body (28 columns x 14 rows; narrow at the feet, widest at the chest, closing over the head into a crown of
flame points: alternate columns rise into tall tips that jump to a new height every ~2.5 ticks). Thin ridges climb every column
out of step, so the outline boils with thorns travelling up. Each vertex is lit by how edge-on the surface is to the viewer
(1 - |N.V|, sharpened): bright and near-white at the silhouette, almost clear where you look through it, so the middle stays
hollow from any angle, top-down included (a bright ring of flame round the player). Layers: an alpha-blended colour wash on the
outer shell (daylight), the additive outer shell, a tighter white-hot core shell, flame tongues (two crossed ribbons each, one
along the shell and one out of it, so they have volume from every side; born low, rising, flaring out at the feet, curling in
over the head; dimmed where you look through the middle), embers all round, and (unchanged) the charge streaks, ground glow and
transformation burst. Colours: Super Saiyan gold, Kaioken red (eased over any form), Ultra Instinct silver, a Base charge white.
**First person**: the layer never runs for the local player then, so `renderFirstPerson` (WorldRenderEvents.AFTER_ENTITIES)
draws the same flame in his model space at 55% strength, faded out within ~0.75 blocks of the eyes (no streaks or burst).

**First-person arms** (`client/saiyan/kit/SaiyanKitPose`, first-person half rewritten): every strike winds up, snaps past its
target, settles and recoils, with the other fist up in a guard that pulls back against it (two-handed clips). Kicks swing the
arms for balance; the Meteor Smash hangs at the top before the hammer and rings on impact; the Explosive Wave's crossed arms
strain before they fling open; the Dragon Rush / Ki Rain volleys snap out fast, draw back slower and land a little off-line each
time. Kamehameha: the hands reach forward, sweep back and lock into the cupped hold (overshoot), tremble harder as it fills; the
fire thrusts out, overshoots, rocks back and fights the push, then sags. New clips: Spirit Bomb (dip, arms rise to the top
corners, sway and shake as it grows, throw with follow-through), power-up V (fists to the chest, then driven down to clench at
the hips, straining, a surge every ~1.5 s, easing out on release) and the transformation (fists clenched in and shaking, thrown
down and out on the burst).

**Sounds**: the user's Dragon Ball clips in local test builds only (git-ignored), the old synthesised / vanilla set in public
builds; see `SaiyanSounds` and `docs/SAIYAN_DBZ_SOUND_MAP.md`. Every move has its own sound event now.
Footage: `docs/screenshots/v0174/saiyan/`.

## v0.18.2: Great Ape and Golden Great Ape (`saiyan/ape`, `client/saiyan/ape`)

The form rules decide when he changes and for how long; `SaiyanApe` (through `SaiyanApeBridge`) is the body and the moves.
`SaiyanApe.ENABLED` switches the moon on. He stays the player at 3x (1.8 x 5.4 hitbox, about 6 blocks drawn), like the Hulk.

- **Change** (72 ticks, rooted, unhurt): four heartbeats with red eyes, three surges of growth, a roar. No room for the full body
  within 1.25 blocks refuses it; a roof built over him stops the growth until it is gone. **Shrinking back** takes 26 ticks.
- **Body**: knockback immune, +25% speed, +50% jump, 2-block steps, +3.5 reach. No items, doors or riding. Leaves and plants in his
  way break when the terrain setting and mobGriefing allow. Death, logout, another dimension or spectator ends it at once.
- **R Stomp Combo** right, left, both (10-20 a hit; radius 3.5, last one 5). **C Ground Pound** (16-32, radius 9, throws them up).
  **Shift+G Mouth Blast**, hold up to 2 s (30-60 over 5 pulses, a tap does 60%; range 48; clashes with other beams). **X Leap**
  (10-20 where he lands, radius 4.5). **V Chest Beat** (Slowness II and Weakness for 3 s, radius 12). Ranges are 0-100% Power.
- **Golden**: the Mouth Blast is gold and explodes where it ends (12-24 more, radius 5, a small crater).
- **Tail**: a sword or axe hit of 10+ while he is an ape cuts it off (`SaiyanApe.onTailCut`) and ends the form.

Model, textures and clips are generated: `node scratchpad/v0182/saiyan_ape/write.js` (`ape.js` the rig, `paint.js` the fur,
`anims.js` the clips). Films: `sh scratchpad/v0182/saiyan_ape/film.sh`, in `docs/screenshots/v0.18.2/saiyan_ape/`.

## v0.18.2: looks (auras, tail colours, hair previews)

User: "the auras need to be upgraded to look better", "ssg and ssb should have a much more flame like aura that flows like fire", the tail
"by default is brown but changes colour with the form". Visuals only.

- **Look ids**: `saiyan/SaiyanLook` (one per form, ids = `SaiyanForm.key`; holds the tail colour). A form wears `SaiyanForm.look()`.
  Kaioken I-III is a level burning red outside whatever look is on; Super Saiyan Blue Kaioken has it built in.
- **Aura numbers**: `client/saiyan/aura/SaiyanAuraStyle`, one per look (colours, tongue shapes, height, speed, sway, bolts, embers).
  Base: white, only when charging. Super Saiyan: sharp gold that closes over the head; Full Power paler and calmer; 2 tighter, faster, with
  lightning; 3 huge, more lightning. 4: heavy crimson. God and Blue: loose real fire. Ultra Instinct: thin slow wisps, silver when mastered.
- **How it burns**: `SaiyanFlame` (replaces v0.17.4's shell). Each tongue is a streakline: every point on it is fire that left the body some
  ticks ago, has climbed since and stayed where the body was then, so running, turning and flying drag it out by themselves. Painted
  16-frame tongues (`aura_flames.png`, from `scratchpad/saiyan_aura_v2/FlameTex.java`) in three layers.
- **Seeing through it**: fire in front of the body is faded; in first person only soft licks at the edges of the view show.
- **Cost**: fewer tongues far away and in a crowd. 12 charging Saiyans ran at 41 fps against 42 for the same 12 players without auras.
- **Tail**: eases to `SaiyanLook.tailColor` (brown, reds, golds, crimson, God red, blue, blue-grey, silver). Shape and physics unchanged.
- **Hair**: previews only, in `scratchpad/saiyan_hair_v2` (README has the steps to add it).

Test harness: `node scratchpad/saiyan_aura_v2/harness.js install`, `bash scratchpad/saiyan_aura_v2/run.sh "stills angles films fp fpall crowd"`,
`node scratchpad/saiyan_aura_v2/films.js`, then `harness.js remove`. Footage: `docs/screenshots/v0.18.2/saiyan_looks/`.
