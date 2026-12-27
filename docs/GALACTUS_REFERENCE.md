# Galactus: The Devourer Descends (raid v2, v0.17.2)

The endgame world event, rebuilt as a **three-stage super raid with five cutscenes** (design and the user's approval:
`docs/GALACTUS_RAID_V2.md`; the friend's notes: `docs/reference/galactus_revamp/friend_notes.png`). The duel with the Silver
Surfer happens at the Herald's Beacon; the three stages are fought **in orbit**, in a dimension of their own.

Code: `com.projecthero.mod.galactus` (event, config, items), `galactus.orbit` (the orbit, stages, the Devourer),
`galactus.cinematic` (scene timings, the hold), client `client.galactus` (sky, cutscene camera/HUD, renderers). Tuning:
`config/projecthero_galactus.json` (`GalactusConfig`, VersionedConfig **v4**: new `orbit`, `stage1`, `stage2`, `stage3`
sections; Nullifier 4 s; chest x1.5). Gametests: `GalactusGameTests`. Lang: `scratchpad/lang_galactus_raid_v2.js`. Item
icons: `scratchpad/gen_galactus_raid_v2_items.js`. Harness: `scratchpad/GalactusRaidHarness.v0172.java.txt`.

## 1. Flow (`GalactusEvent.Phase`)
| Phase | Where | What |
|---|---|---|
| ARRIVAL | overworld | **C1** (160 t): the beam turns violet, a star grows and falls -- the Herald streaks down from orbit (`GalactusScenes.heraldPos`), a sonic boom at t70, he pulls up over the beacon at t112, title |
| HERALD | overworld | the v0.16 Surfer duel (blast / dash / shield / lift, `BossThreat`); he can't be killed |
| KNEEL | overworld | at 10% he kneels (`SilverSurferEntity.holdTurn`: no auto-ally) -- 70 t |
| DEVOURER | overworld | **C2** (280 t): the sky darkens, a 230-block Galactus head rises over the horizon 105 blocks out, eyes ignite (t148 / t160), **the roar** (t172), the party levitates (t205) into violet light, warp streaks (t232), white-out, teleport |
| ASCENT | orbit | arrival sweep over the meteor field (70 t) |
| STAGE1 | orbit | **The Shattered Orbit** (`StageIslands`) |
| PULL | orbit | **C3** (200 t): the Worldship slides in; island rock flies onto its hull (t50 -> t130, block displays); Galactus moves to kneel over the Earth; the Surfer turns |
| STAGE2 | orbit | **The Feast** (`StageFeast`) |
| RISE | orbit | **C4** (180 t): he lets go of the Earth and rises to 100 blocks beside the deck, plants a hand on its rim (t132) |
| STAGE3 | orbit | **The Devourer** (`StageDevourer`); at 5% the finale (the Nullifier) |
| ENDING | orbit | **C5** (240 t): the Nullifier beam, his helmet cracks, he comes apart into stars (t120), the Worldship leaves, white-out; everyone falls home (HOME fade) and the beacon becomes the chest |
| CONSUMED | orbit | the loss (World Consumption 100%): the Earth drains grey, everyone home |

`/projecthero raid advance galactus` steps through every beat (works from the orbit too). `end` aborts (everyone home, the
instance wiped).

## 2. Cutscenes
`GalactusCinematics.play(players, scene, anchor, yaw, elapsed, bossId, extra)` sends `CinematicPayload` and **holds** the
players for the scene (sideways only -- the ascension's lift is real; unhurtable). The client (`GalactusCinematicClient`)
flies the camera per scene (`GalactusCinematicCameraMixin`), draws letterbox bars, subtitles, fades, the warp, and fires
`QuirkCameraFx` shakes / FOV punches on cue. **Hold Sneak** skips your own view. Timings live in `GalactusScenes` (both
sides). Late joiners and re-loggers mid-scene get the scene from where it is (`elapsed`).

**Who sees them (v0.17.5, the user: "right now only the player that starts it sees the cutscenes").** Before, C1 went
only to fighters inside the 80-block arena when it started and C2 only to fighters within 96 blocks, while the boss bar
(the participants) reaches 160 blocks, so friends a little way off were in the raid but saw nothing. Now:
- At the start every survival player within arena + 48 (the drawn border's reach) becomes a fighter and anyone past the
  arena wall is pulled inside it (as the wall would a moment later).
- C1 and C2 go to `GalactusEvent.sceneAudience`: every fighter in the overworld plus anyone else alive and not
  spectating within the participants' radius (`abandonRadius`, 160), creative onlookers included (they are held like the
  rest but never lifted). Everyone gets the same payload in the same tick, so the scenes run in step. Dead / respawning
  players are skipped.
- C2 lifts every fighter within arena + 48 (was arena + 16).
- Anyone entering the area or logging back in while C1 / C2 plays is caught up from where the scene is
  (`catchUpOverworldScene`, every framework tick; `sceneSent` remembers who has it). A fighter arriving in C2 before the
  lift goes up too.
- Orbit scenes (C3-C5) already went to every fighter up there (`orbitFighters`); Rift joiners and re-loggers are caught up.
- The hold is per player: a logout drops that player's hold only, the arena wall moving a held player moves the hold with
  them (`GalactusCinematics.moved`), and each client puts its own camera back when the scene ends.
Gametest: `GalactusRaidFixGameTests.theOpeningCutsceneReachesEveryoneInTheRaid`.

## 3. The orbit (`GalactusOrbit`)
- `projecthero:galactus_orbit`: void, fixed night, ambient light 0.55, effects id `projecthero:galactus_orbit` (no clouds,
  no weather). Sky: `GalactusOrbitSky` (Fabric sky renderer) -- violet-black wash, 4200 stars + 260 twinkling, two nebula
  bands, the sun, **the Earth** (lit sphere + clouds + blue rim, procedural textures made at start-up), a grey "consumed"
  Earth fading in with World Consumption, a violet feed ribbon in Stage 2 (`GalactusSkyPayload` stage 4).
- Instances: slot `n` at x = 20000 (n + 1), plane y 128; a region chunk ticket (not saved) keeps it loaded; `wipe` clears
  every non-air section of its 224x216x224 box and every non-player entity -- before building and after the raid.
- Saved data `projecthero_galactus_orbit`: per-player **return point** (set when first lifted) and **grave** (a death up
  there stashes the inventory -- the Nullifier drops on the deck instead, Cosmic Cells / parts vanish -- and returns it on
  respawn; keepInventory respected).
- A logout up there: back to the raid on login (`rejoinOrbit`), or home if it ended. Strays are swept home every 5 s.
- **Rules** (`OrbitRules`): Jump Boost II; fall 14 below the plane -> the Surfer catches you onto safe ground (5 damage);
  Stage 1 flyers (over 6 above the plane, or flying/elytra/board/levitation) get a red lock-on at 30 t and the beam at 50 t
  (12 damage, slammed down, grounded 5 s); gravity pads launch along an arc (`OrbitArena.launch`); no building or breaking.
- The beacon is a **Rift** while the fight is up there: right-click it to go up.

## 4. The Devourer (`DevourerEntity`, `GalactusRig`, `DevourerPartEntity`)
Our own `galactus` GeckoLib model at any height. Pose = synced numbers (height, lean, look, a target + weight per arm, eye
glow, charge, flags); **`GalactusRig.solve`** (two-bone IK, rest = arms straight down) is used by the server (where fists land,
where hit-boxes go) and the renderer (`DevourerRenderer`: bone rotations from inputs interpolated between ticks), so they
always agree. Render space: X mirrored, bone matrix Rz*Ry*Rx; a positive waist rotX tips back, so leaning forward is
negative. Eyes and the Planet Cracker sphere are additive billboards. Parts (head, chest, upper/fore/hand per arm) are
living hit-boxes resized to the skeleton every tick; they take no damage -- `onPartHit` hands every hit to the raid.

**v0.17.4 hit-box rules ("I can't hit the hand"):**
- `DevourerEntity.setParts(kinds)` puts out exactly those parts. **Stage 1** = `DevourerEntity.FISTS` (hands + forearms;
  only a stuck one feeds the Stagger bar, other hits get a grey "only a stuck fist" hint); **Stage 3** = all; off in the
  cutscenes and Stage 2. Before 0.17.4 Stage 1 never turned any part on, so the stuck fist had no hit-box at all (the
  v0.17.2 harness turned them on itself, which hid the bug).
- Parts are **`BigHitboxes.Big`**: vanilla area searches (`Level.getEntities(.., AABB, ..)`) only look in entity sections
  within 2 blocks of the search box, keyed by an entity's *position* (the bottom centre of its box), so a 23-block fist
  was missed by the crosshair pick, arrows and area powers unless you hit near its bottom middle.
  `LevelBigHitboxMixin` adds the Big entities from a per-level list (filled by the entity load/unload events on both
  sides; no static state).
- The client snaps parts to each server position (`lerpTo`), so the box doesn't trail the drawn fist.
- A part is only made in an entity-ticking chunk, and a part its Devourer no longer lists discards itself
  (`ownsPart`), so a hidden chunk can't pile up duplicates.
- **Low render distance ("he's invisible at RD 2"), `entity/GiantTracking`:** the Devourer, the Worldship and the old
  `galactus` entity are `GiantTracking.AlwaysTracked`. (1) Server: vanilla only sends an entity whose chunk is in the
  player's chunk view, within min(tracking range, view distance x 16); `TrackedEntityGiantMixin` drops both caps for
  marked giants (their own tracking range still applies). (2) Client ticking: `isAlwaysTicking()` is true on the client
  so he still interpolates/animates when his chunk isn't loaded there. (3) Client drawing: `LevelRendererGiantMixin`
  lets him past the "section compiled" check. (4) The raid keeps each giant's own chunk loaded and entity-ticking with
  a short refreshed ticket (`GiantTracking.keepLoaded`; C2's overworld Devourer and the Worldship's 150-block start are
  outside every other ticket), else he is never tracked at all or his pose changes are never sent.
- A hit that counts: `broadcastDamageEvent` on the Devourer (the whole model flashes red), an iron-golem thud and
  crit / spark particles where it struck.

**v0.17.5 hands ("make his hand model better please it looks really weird right now during the raid").** What was wrong:
the hand was a thin slab (6.4 x 13.5) with four fingers spread along 23 px (twice the palm's width, with gaps), one stick
thumb, and `DevourerRenderer` bent the fingers about **X** -- which, for fingers lined up front to back, swung the whole
row sideways, so a "fist" threw the finger blocks off the hand. Now (`galactusHand` in `scratchpad/gen_galactus_models.js`,
exported with `--hands-game`; preview sheet with `--hands <png>`):
- Palm 5.4 x 12.4 x 9.5 px (as wide as the four fingers), ink-lined pink back plate, knuckle guard, ribbed wrist band, thenar /
  hypothenar pads round the glowing palm emitter (the palm halo plate moved to the new palm face).
- Four fingers (index at the front, by the thumb) in three segments with plated backs: `fingers_n` (all four knuckle
  segments, curl axis = the knuckle line) > `fingertips_n` (the four middle segments) > `tip0_n`..`tip3_n` (each tip at
  its own joint). Segments overlap into their parent and get thinner outward, so no gaps or coplanar faces when bent.
  Thumb: `thumb_n` (rest rotation [-28, 0, 12 s] in the model) > `thumbtip_n`.
- A curl is a **Z** rotation toward the palm (s = -1 right, +1 left). Poses (degrees: knuckles, middles, tips, thumb x,
  thumb z, thumb tip), the same table in the generator (`GH_POSES`) and the renderer: relaxed 10/14/8/0/0/6, open
  2/3/2/-6/-8/0, grip 48/52/30/26/22/20, fist 92/100/64/74/30/-4.
- The client eases each hand (`DevourerEntity.handCur/handPrev`, interpolated per frame): fist while
  `FLAG_FIST_*` or `FLAG_STUCK_*`, open while the arm reaches (weight > 0), relaxed hanging, and a cupped grip while he
  holds someone (new `FLAG_GRIP_R/L`, set by the Grab on the catch, cleared on the throw -- the hand opens -- and in
  `rest`). Visual only: hit-boxes, the rig (`GalactusRig.LOWER` still lands on the fist's middle) and every attack are
  unchanged. Same geometry/texture size (2048 x 640); the old v0.16 `galactus.animation.json` clips still key
  `fingers_n` / `fingertips_n` / `thumb_n` (the tips stay straight there; that entity is never spawned).
- Note: `--game` would also rewrite `galactus.animation.json` from an older clip table (walk etc. missing), so use
  `--hands-game` for model-only changes. Stills, MP4 and frame sheet: `docs/screenshots/v0175/galactus_hands/`.

### 4b. His look (v0.18.11)

Rebuilt after the user's comic picture: magenta pink, sky blue and heavy black ink, no letter G, no purple. Everything is made by
`scratchpad/galactus_kirby.js` (shapes + paint); never edit the exported files by hand.

- `node scratchpad/gen_galactus_models.js --hands-game` writes `galactus` and `galactus_hand` (geometry + textures, never the clips).
  It also moves faces that share a plane apart (`K.flicker`) and leaves out faces buried in other boxes (`K.cull`).
- `node scratchpad/galactus_kirby_preview.js <out.png> front,side,face:smash` draws him without the game, in the raid's poses.
- `node scratchpad/gen_galactus_crest.js` writes the trophy block (his empty helmet), `--worldship-game` the Worldship's colours.
- Bones, pivots, arm lengths and the measured height (126.045 px) are the same as before, so `GalactusRig` and the hit boxes did
  not change. Only his eyes moved: 2.9 px from the middle (was 3.4), also in `DevourerRenderer.drawGlows`.

- `GalactusModelFit` measures boxes unrotated and leaves out `crest*` / `prong*` and what hangs under them: the crown, the horns
  and the cracks live there. Anything new above the helmet must too, or he shrinks.
- **Proportions** (measured on the user's picture, neck to belt = 1): belt to boot tops 1.5, belt to soles 2.3, skirt hem 1.04, head 0.98.
  He grew downward: the soles are at y = -16 (`GalactusRig.SOLE`, `SOLE` in `galactus_kirby.js`), the rig's floor line stays y = 0, so
  everything from the hips up is where the raid expects it. `DevourerRenderer.modelScale` therefore uses the rig's scale, not the
  measured height. The legs start at x = 12 and lean out 5.5 degrees (never posed in the raid), the skirt halves hang on `skirt_r` / `skirt_l`; the hands are 1.2 times bigger about the fist point, the head 1.07 about the neck.
- `DevourerRenderer.createVerticesOfQuad` tips every normal a little upward: the game's light made the pink a dull crimson.
- Extra bones set by `GalactusRenderers.MobModel.extras`: `yoke_r` / `yoke_l` (shoulder plates, they tip up when an arm is
  raised), `cracks` (FLAG_CRACKED) and `core_glow` (FLAG_CORE_OPEN). The two flags existed since v0.17.2 but were never drawn.
- GeckoLib negates x: the face a file calls `west` is drawn on json +X, and top/bottom read from the other corner. `geckoFaces` in
  the generator writes them that way for him and his hand (check: the palm light must be on the inside of his hand).
- The two glow passes draw only the bones in `GalactusRenderers.Mob.GLOWING`: add a bone there if it gets glowing paint.
- His eye flare and the Planet Cracker sphere are additive (`RenderType.energySwirl`), strength in the colour.
- Test: `scratchpad/galactus_v01811_run.sh studio|win` plays in the finished jar with the modpack's mods.

## 5. Stage 1: the Shattered Orbit (`StageIslands`)
11 islands (+1 per extra fighter, 19 max): the Anchor (r7, never smashed) + a hex ring of 6 + outer ring, 5-block gaps
(`OrbitIsland.field`; each island a pure function of its seed). Gravity pads: Anchor -> each outer island and back. Galactus
(180 blocks) stands 78 out, 125 below, **drifts round toward the party**, leans in to reach. Smash: the island glows red for
3 s (`windTicks` 60), the fist comes down (8 t), the island shatters into flying rock (14 damage + flung), **the fist stays
stuck 4 s** (its hit-box takes damage into the **Stagger** bar: 220 +80/extra, x1.25 each time), then rips free. 3 staggers
end the stage. After stagger 1: double smashes. After stagger 2: backhand sweeps along a row (10, 40 t warning). Islands
re-form after 20 s. Each stagger pays everyone who hit the fist a **Cosmic Shard** at the end.

## 6. Stage 2: the Feast (`StageFeast`)
The hull (`OrbitArena.hull`, r34). Galactus kneels over the Earth 118 out. 3 converters (+1 per two extra, max 5), each
shielded while its 2 Punishers live, **only killable by an overload**. Feed beams throw off a **Cosmic Cell** every 20 s
(2 loose/carried max). The **Carrier** glows, is slowed, can't fly, drops it to any 6+ hit; Punishers chase Carriers.
Right-click an unshielded converter with a cell: **overload** 6 s (Punishers within 7 stall it; he bolts it once at
+1.5 s), then its beam reverses into his chest, it blows apart and drops a Nullifier Part. Eye beams sweep the deck (Carriers
first), Punishers drop every 25 s (cap 4). World Consumption +4%/min per live converter; 100% = CONSUMED.

## 7. Stage 3: the Devourer (`StageDevourer`)
100 blocks, 50 out from the deck centre (drifts toward the party), 8000 health (+2000/extra) on the raid's boss bar.
Parts: head x2 (x3 while gagging), arms/hands x1, chest core x1.5 **sealed until both gauntlets break** (600 +150/extra damage
to one arm = limp 25 s). Moves (60 t cooldown, x0.8 after the helmet cracks at 50%): Hammer Fist (stuck 3 s, a hard hand
hit in the wind-up cancels it), Palm Sweep (6 cover pillars block it, 2 hits collapse one), Eye Beams, the Grab (grip
80 +30/extra on the hand; victim held at his face), **DEVOUR** (every 5th move: head down at the deck edge, vacuum 6 s,
pillars shelter you, head hits fill the choke 150 +60/extra -> a 6 s gag at x3), Meteor Rain, Punisher drops, **PLANET
CRACKER** (below 40%, then every 90 s: 12 s charge between his hands, break both hands (300 +100/extra) or everyone takes
70% of max health). Four shoulder pads launch onto his nearest shoulder. **Finale** at 5%: he kneels, hands on the rim; the
Surfer gives the **Ultimate Nullifier** to the top damage dealer; hold right-click 4 s on his head (`UltimateNullifierItem`);
he beams the holder every 3.5 s; a dropped / lost Nullifier comes back.

## 8. Rewards
The chest (`GalactusRewards`, x1.5), first-clear Power Cosmic, Cosmic Shards (4 + a beacon = a Herald's Beacon:
`heralds_beacon_from_shards`), and a chat line naming who used the Nullifier.

**One Board per raid (v0.17.5, the user: "only one person has a chance to get the silver surfer board").** Before, every
winner's first clear got a Silver Surfer's Board. Now a won raid makes **one** Board roll (`rewards.boardChance`, default 1.0,
which keeps the old odds) for **one** fighter: the winner still present (online, alive, not down) with the most damage on
Galactus (`damageBy`, the same tally that picks the Nullifier holder; a tie is broken at random) who has never had a
Board. A failed roll means nobody gets it that raid. The winner is told, the other fighters get a chat line naming them
(or, on a miss, that the Surfer kept it). Board history is the persistent `projecthero:galactus_board` attachment
(0 unset, 1 won, 2 cleared without it); a player with clears from before 0.17.5 counts as already having one (they got it
with their first clear). The Power Cosmic stays a first-clear item for everyone; the chest and shards are unchanged.
`firstClearItems: false` turns the Board off too. Gametest: `GalactusRaidFixGameTests.onlyTheTopDamageDealerGetsTheOneBoard`.

## 8b. Recovery rules (v0.17.4)
- A lost Devourer (chunk unload, /kill) mid-stage is re-made within a second where the stage puts him.
- Stage 2: if no converter is standing and the stage isn't won (one lost without being reversed), the missing ones drop in
  again after 5 s.
- A finale saved before the Nullifier was handed over still gets it after a restart (`finaleAt` isn't saved).
- `orbitActive()` counts PAUSED: a raid paused because nobody was up there resumes when a fighter logs back in up there
  (they used to be sent home) or rejoins.
- The orbit grave is taken in a late `ALLOW_DEATH` phase, after every other death hook, and not when a held Totem of
  Undying will fire: a cancelled death no longer leaves an empty inventory, and totems work in orbit.

## 9. Rules kept
Every boss on the shared threat table (`BossThreat` on the Devourer, the Surfer); static scratch in `GalactusRaidStatics`
(cleared by `ServerStateReset`); config versioned; GeckoLib for the boss only (islands/hull are blocks, debris is block
displays). `EventInstance.offsitePresent` keeps the overworld-anchored event running while everyone is in orbit. v0.16
saves load into KNEEL (the reveal). The v0.16 Galactus / pylon / weak point entities still exist (old worlds) but are never
spawned.
