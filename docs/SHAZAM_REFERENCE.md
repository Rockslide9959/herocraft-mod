# Shazam -- reference

Billy Batson's power (`com.projecthero.mod.shazam`, client `client/shazam`). First built in v0.17.3 (design notes in
`docs/FATE_SHAZAM_DESIGN.md`, the Shazam section). This file covers the **v0.17.7 Planet-tier kit**; how the power is first obtained
(the Wizard, the Rock of Eternity) is documented by its own work and is not changed here.

User (v0.17.7): "can you rebalance shazam please hes A tier, and give him better moves aswell please, he needs more moves aswell give
him hold moves". "A" is the user's old name for **Planet** (`PowerRank.PLANET`).

## The word and the flight (unchanged)

Type just "Shazam" in chat: magic lightning strikes, he transforms (or turns back), the bolt deals 12 within 3 blocks and refills the
Lightning bar. 4 s between words. Double-tap Space in the air to fly. H is the power selector only; N is Billy's size
(v0.18.2, below).

## v0.18.2: the collar, the smoke, Billy's size

User (2026-12-07): "Remove this gap from the shazam suit please. Add smoke to his transformation aswell please like how it is in the
movies please. Also if player presses N they can choose whether to be regular minecraft player sized or child sized". Films and stills:
`docs/screenshots/v0.18.2/shazam/`; harness `scratchpad/shazam/ShazamTouchHarness.v0182.java.txt` (hook `touch_harness_hook.js`,
films `touch_films.sh`).

- **The collar**: the suit texture's neck was cut out, so the wearer's own shirt showed there. `make_shazam_suit.js` fills it in (a gold
  band across the top of the white V, white inside the collar, red at the back) and prints any other hole; only the hands are clear.
- **The smoke** (`ShazamFx.smoke` -> `ShazamFxPayload.SMOKE` -> `client/shazam/ShazamSmokeFx`): billboard geometry, not particles, so the
  particle setting doesn't matter. Sent before the state changes, and the core puffs are full size from the first frame, so the swap is
  never seen. It follows him for 5 ticks, rolls out to about 3.5 blocks, shows him again from about tick 18-24 and is gone at 46. Lit by
  the strike, then three flickers with arcs. His own first person: a screen veil that parts from the middle, gone in 16 ticks;
  bystanders standing in it see out by 22. His bolts (`ShazamBoltFx`) are now drawn after the smoke: they write depth and cut holes in it.
- **The transform clip** (user, 2026-12-08: "make this sound effect play when shazam players transform"): `ShazamSounds.TRANSFORM`,
  `sounds/shazam/transform.ogg` (mono, 4.9 s; only end silence trimmed; original `docs/reference/shazam/shazam_transform_source.mp3`).
  Starts on the strike's tick, champion and family alike: the shout lands with the bolt, the thunder peaks about 1.6 s later as the smoke
  thins; the transformation is never delayed. Bound to the player, heard to 32 blocks. While transforming, the vanilla thunder is dropped
  and the crack and smoke whoosh are soft. Turning back and the ultimate keep the vanilla sounds.
- **Billy's size** (`ShazamSize`, `ShazamState.child`): N as the untransformed champion switches regular (the default) / child (x0.7, 1.26
  blocks; head drawn x1.2). Not family members, not with a mutation selected, not in Power Armour / Falcon gear / an active Symbiote
  suit (they swallow N). A dormant Symbiote's Predator Vision gives N up to it. Saved, kept through death, gone with the power. A
  multiplier on `Attributes.SCALE` with its own id, so it stacks with other size changes. Growing is checked first: up to 0.2 blocks
  aside to clear a wall; N refused ("No room to grow here") where he can't stand; the word grows him lying down under a low ceiling and
  is refused (`Spoken.NO_ROOM`) only where a grown body doesn't fit at all. The lost-power case uses the same check, best effort.

## v0.18.2: the hood, no other armour, Resistance I

User (2026-12-09): "Add hood for shazam, make it white with gold accents on the edge, make N toggle the hood / make it so that shazam
cant wear other armour while transformed please, if hes wearing armour while not transformed and transforms his armour shouldn't get
deleted and should be there when he detransforms again / give him resistance 1". Shazam moved to `Rebalance.IN_PROGRESS`.

- **The hood** (`ShazamHood`, `ShazamState.hood`, drawn in `ShazamSuitLayer`): N while transformed, champion or family (Billy's N
  stays his size). Down by default; saved in the synced state, so it is kept through transforms, death and relogs and every player sees
  it. v0.18.11 (user: "just a second skin layer please"; it was a box, 8x9x8 inflated 0.75): painted like Moon Knight's hood, on two layers
  the shape of the skin's own head layers (cloth at 0.25, the hood with its corners and hem cut away at 0.6). The wearer's own hat layer
  is hidden while it is up (`hidesHat`, `PlayerModelMixin`).
  Texture `shazam_hood.png` from `scratchpad/shazam/make_shazam_hood.js`: five steps from near white to blue-grey, folds from the brow
  over the top and down the back, a thin broken gold line round the face. HUD: a wrapped grey "N: hood up / down" line under the keys (no key box).
- **No other armour** (`ShazamArmour`): the word puts the four armour slots (an Elytra too, it is the chest slot) into
  `ModAttachments.SHAZAM_ARMOUR` (persistent, copied through death, server only, not synced) in the same tick the slots empty, so a
  logout, server stop or crash keeps it. Every turn-back gives it back exactly (the word, `forceUntransform` -- family time, journey,
  the Trials kidnapping -- `revoke`, the respawn); `forceUntransform` is safe to call at any time. Dying while transformed puts it back
  on in `ALLOW_DEATH`, so it drops or is kept like any armour. A taken slot sends the stack to the inventory, a full inventory drops it.
  The tick gives back anything still stored once he isn't transformed. While transformed, anything in an armour slot (right-click,
  inventory, dispenser, hotkey) comes off on the next tick into the inventory ("Shazam can't wear armour").
- **Resistance I** while transformed: ambient, no particles, 3 s refreshed; never replaces a stronger or visible Resistance; only his own
  invisible one is removed when he turns back.

## Planet tier

| Range | Planet | Shazam |
|---|---|---|
| Melee | 16-19 | fist 17 (+16 melee), combo 17 / 17 / 19 |
| Abilities | 16-20 | 16-20 (see the kit) |
| Ultimate | 32-40 | Thunderstrike 40 |

- **`ShazamConfig.MAX_HIT` = 40** (`PowerRank.PLANET.ultimateMax`). Every hit whose source is a transformed Shazam goes through
  `ShazamCombat.enter` at the top of `LivingEntity#hurt` (`mixin.LivingEntityShazamHitMixin`): Wisdom's crit, then the 40 cap, then
  the boss cap. That covers his moves, his bare fists and anything else that names him as the attacker.
- **Bosses** (`ShazamCombat.isBoss`: max health 300+, or a Titan / Wither / Dragon) take at most 6% of their max health per hit
  (300 HP -> 18) and are never lifted, launched or knocked about.
- **Toughness**: netherite-level -- armour +20, toughness +12, knockback resistance 0.4 (attribute modifiers in `Shazam.reconcile`;
  the old flat 35% cut in `ShazamDamage` is gone). Magic still hurts him 50% more. 40 health (+20), +40% speed, no hunger drain, fear
  immunity, unchanged.
- **Flight**: 20 b/s cruising, 65 sprinting, 100 boosted (`FLIGHT_SPEEDS.md`).
- **Family** members get half of every hit and half the health / melee bonus, and no ultimate.

## The kit (S-H-A-Z-A-M)

Keys: `ShazamAbilityManager`. Tap vs hold: on a key with a hold move the plain press waits; released before 8 ticks it is the tap
(fired on the release, the HoldTap / Spider-Man convention), still down at 8 ticks the hold move starts and the release ends it. Shift
at key-down fires the Shift move at once. X has no hold move, so it fires on the press. Every plain, Shift and hold move has its own
cooldown id.

| Key | Move | Damage | Cost | Cooldown |
|---|---|---|---|---|
| R | **Hercules Combo** -- jab, cross, hook finisher (knocks back); next punch within 24 ticks | 17 / 17 / 19 | free | 5 ticks between, 16 after the finisher |
| Shift+R | **Herculean Uppercut** -- launches (vy 1.25) | 18 | 10 | 4 s |
| Hold R | **Haymaker of Hercules** -- charges 1.5 s after the hold starts, auto-throws at 3 s; shockwave round the impact | 16 -> 20, shockwave 16 within 3.5 | 15 | 6 s |
| G | **Lightning of Zeus** -- bolt from the sky on the aimed target (40 blocks), chains to 2 more within 8 (aimed at nothing: 18 within 2 of the look point) | 18, chain 16 | 20 | 2.5 s |
| Shift+G | **Thunderhead Slam** -- 7-tick windup on the ground; in the air he dives first; a bolt onto him and a ring | 18 within 5 | 25 | 7 s |
| Hold G | **Zeus's Wrath** -- a beam from both hands (22 blocks), up to 5 s; `BeamClash.report` every live tick, no drain / damage while locked | 16 every 5 ticks | 4 a pulse | 6 s after |
| C | **Mercury Blitz** -- 14-block dash through up to 3 enemies in the path | 16 each | 10 | 3.5 s |
| Shift+C | **Thunderclap** -- shockwave cone (8 blocks, 45 degrees), heavy knockback, glass with mob griefing | 16 | 15 | 5 s |
| Hold C | **Mercury Rush** -- a hop beside the nearest enemy within 10 every 5 ticks (prefers a new one), 5 hits at most | 16 a hit | 6 a hit | 10 s (only if it hit) |
| Z | **Atlas Quake** -- 5-tick windup, a stomp that cracks the ground; Slowness II 2 s, knock up | 19 within 5 | 20 | 6 s |
| Hold Z | **Titan's Grip** -- grab (5 blocks), held overhead while the key is down (4 s max), hurled on the release; 20 on landing / a wall (or when the 2 s flight ends); a boss takes 20 (capped) but isn't lifted | 20 | 15 | 6 s |
| Shift+Z | **ULTIMATE "SHAZAM!" Thunderstrike** -- needs a full bar, spends it all; shout ("SHAZAM!" subtitle to players within 32), rise 16 ticks, colossal bolt onto him, release at 24 ticks; then **8 s thunder-charged**: every hit he lands arcs to the nearest other enemy within 8 (once every 4 ticks; a chain never chains) | 40 within 8, chain 16 | 100 | 90 s |
| X | **Mercury Dash** (12 blocks); while flying **Mercury Burst** (flight x1.6 for 2 s + a kick along the look) | -- | free | 25 ticks / 3 s |
| Shift+X | **Sonic Leap** -- vy 2.2 + forward 1.0, into flight after 12 ticks, no fall damage | -- | free | 3 s |
| V | **Wisdom of Solomon** -- enemies within 30 glow 10 s and take his hits as crits x1.25 (never past 40); the old health / weakness labels and tool hint stay | x1.25 | free | 20 s |
| Shift+V | **Courage of Achilles** -- Resistance II 8 s and knockback resistance 1.0 | -- | 20 | 30 s |
| Hold V | **Share the Power** (champion only; was Shift+V) | -- | -- | 10 min |

Removed from the v0.17.3 kit: Lightning Hand, Call the Lightning, Hercules Punch, Atlas Lift, Zeus Storm, Eternity Strike, Thunder
Tackle, Achilles Stand (their ideas live on in Lightning of Zeus, Titan's Grip, the Thunderstrike, Mercury Blitz and Courage).
`ShazamState.standUntil` now times Courage and `eternityStart` the Thunderstrike (old saves load fine; `stormUntil` is unused).

## Animations and effects

- **Synced state** (`ShazamState`): `anim` + `animStart` (a body clip, `ShazamAnim.*`), `hold` + `holdStart` (the hold move running),
  `thunderUntil`, `boostUntil`.
- **Third person** (`client/shazam/ShazamPose`, hooked by `client/mixin/ShazamPoseMixin` at priority 1500): the clip technique of
  `SuperSoldierPose` / `ThorKitPose` -- wind-up, a snap through the strike, follow-through, recovery faded back into vanilla; twist,
  hip lean, crouch. Clips: COMBO_1 / 2 / 3, UPPERCUT, HAYMAKER, ZEUS_CALL (aimed), SLAM (held raised during the dive), BLITZ, CLAP,
  RUSH_A / B, QUAKE (knee up, stomp), HURL, SHOVE (Titan's Grip on a boss), ULT (crossed arms, the shout with arms to the sky, spread
  and crackling at the bolt, flung out at the release), LEAP (fist up, held in the air), DASH, WISDOM (fingers to the temple, a sweep),
  COURAGE (fists to the chest, planted). Held poses: the Haymaker's cocked fist (trembling more as it charges), Zeus's Wrath's both
  arms along the aim, Titan's Grip's arms overhead. Left-handed players play them mirrored.
- **First person** (`client/mixin/ItemInHandRendererShazamMixin`): both empty hands play the move (jab / cross / hook, uppercut, cocked
  Haymaker, the hand raised to call the lightning, Wrath held out, hands overhead, the ultimate's raise and fling).
- **Sprint-flight pose** (v0.17.7, user: "when shazam sprint flies make it so that he puts both his hands in front of him and make it
  so that you see the hands going in front of you in first person"). Sprint-flying = `Shazam.isFlying`, airborne, and the shared
  flight's FAST tier (`FlightPoseHelper.tier`: sprinting, moving forward). `ShazamPose.clientTick` (from `ShazamClient`, every player
  in view) moves a per-player 0..1 blend by 1/5 a tick, smoothstepped when read (`ShazamPose.sprintFlight`): about 5 ticks in and 5
  out, never a snap. The Shazam Family share the state, so they get it too. Visual only.
  - Third person (`ShazamPose.flightPose`, applied first in `apply`): the body is already flat from the shared flight lean, so both
    arms go to xRot -PI + 0.1 (straight ahead, just under the head line), angled in 0.2 rad so the fists close up in front of the face,
    with a faint wind tremble; legs together, trailing straight back (30% of the flight scissor kept). A move clip or held pose is
    blended on top of it afterwards, so a move always wins while it plays and fades back into the flight pose. Symmetric, so it is its
    own mirror for left-handed players. Normal (non-sprint) flight is unchanged.
  - First person (`ShazamPose.firstPersonFlight`): both fists up in front of the camera toward the middle of the screen
    (`FP_FLIGHT`: in 0.22, up 0.42, forward 0.5, turned in 14 degrees), the off hand rising from below, the bare main arm moving over
    from its rest. **A held item is put away** for it: over the first half of the blend vanilla's equip dip lowers the item out of
    view (`@ModifyVariable` on `renderArmWithItem`'s equip progress), then both bare fists rise in its place; the reverse on the way
    out. A move's first-person hands still win over the flight hands.
  - v0.18.11: the blend, pose and hands live in `client/flight/FistsForwardFlight`, shared with the Kryptonian; Shazam looks the same.
- **Lightning** (`ShazamBoltFx`, gold-and-white): new IMPACT kind (a white-hot flash disc with gold spokes and crackle, on every punch);
  the Mercury blur is now gold and white (was red); held effects drawn every frame from the synced state -- Zeus's Wrath's two
  braiding bolts from the palms with a hot core, palm knots and a flare at the end (skipped while `BeamClashClient.hides` the owner),
  the Haymaker's gathering glow and in-drawn sparks, arcs up the arms under Titan's Grip. AURA on the Thunderhead windup, Courage and
  the 8 s thunder charge.
- **QuirkFx** layered on top: standing shock rings on punches, ground rings / crack decals / block shards on slams, gold light
  ribbons (uppercut, hurled creature, Mercury Burst), a soft 60-block wave for Wisdom.
- **Screen shake**: `TitanShakePayload` round the impact (finisher 0.3, Haymaker 0.45-0.95, slams 0.8-1.25, ultimate 1.0).
- **Sounds** (vanilla, layered): thunder, trident thunder, lightning impact, wind charge burst / throw, mace smash air / ground / heavy,
  breeze inhale / jump, beacon on / off for the Wrath, netherite equip for Courage, the SHAZAM word sound on the ultimate.

### v0.17.7 animation pass

User: "go through shazams animations please, some of the poses and vfx and things are either broken or dont match up". Visual only,
no numbers changed. Films (before / after, MP4 + frame sheets): `docs/screenshots/v0177/shazam_anim_audit/`; harness
`scratchpad/shazam/ShazamAnimHarness.v0177.java.txt` (hook: `anim_harness_hook.js`, flag `run/szanim.flag`).

- **Shoulders follow the lean.** `ShazamPose.write` used to place the arm pivots after `HipBend` and overwrite its shoulder shift,
  so every leaning clip (slam, blitz, dash, hurl, shove, the ultimate) hung the arms several pixels behind the torso. The twist now
  places the shoulders first and the hip bend carries them.
- **No snaps at clip ends.** The crosshair aim (Lightning of Zeus, Zeus's Wrath) is weighted with the clip; the leg channel no longer
  ends on 1.3x the walk swing; arm yaw is read relative to the body turn (vanilla's attack turn was counted twice); a clip fading
  over a crouch lands on vanilla's 0.5 lean.
- **Held poses blend both ways.** They blend in over 4 ticks from when the hold actually began (the Haymaker's `holdStart` is the
  key-down tick, so it used to snap into the cocked fist), and a hold that ends without its own clip (Zeus's Wrath let go or run
  dry) fades out over 5 ticks (`ShazamPose.HOLDS`, client-only, by UUID), in third and first person.
- **Strikes land on the hit.** The server hits on the press, so the strike keyframes moved earlier to meet the impact flash: jab /
  cross 1.3, hook 2.8, uppercut 2.5, Haymaker release 1.5, Thunderclap 2.8, shove 2, Zeus point 3.5 (hand raised as the bolt
  falls), Wisdom sweep 4.5, Courage plant 4. The first-person tables moved with them.
- **Lightning from the real hands.** `ShazamHands` records the posed fists and shoulders each frame from the suit layer; Zeus's
  Wrath's stream, the Haymaker's gathering glow (was a fixed point by the hip) and Titan's Grip's arcs (now shoulder to fist on both
  arms) start there. First person keeps a camera-relative estimate, now pushed out past the fists and thinner, so the Wrath no
  longer whites out the view.
- **Cape rides the torso.** Since v0.18.11 the cape is cloth pinned to his posed torso and sliding over his back
  (`CapeFabrics.SHAZAM`, `docs/CAPE_PHYSICS_REFERENCE.md`), so every twist, lean and crouch of a move carries it. Length unchanged
  (torso-long).

## HUD and Guidebook

`ShazamHud`: the key strip shows plain / Shift cooldowns, a running hold move lights its key; tags for Courage, Thunder-charged,
Burst, Haymaker charge %, Zeus's Wrath, Titan's Grip. The Left-Alt move list adds "Hold: ..." per key. The Guidebook / I menu chapter
(`HeroPackGuide.SHAZAM_CONTROLS`) lists every plain, Shift and hold move with its description, and the Planet badge shows under the
tier line (`PowerRank.ofGuideKey`).

## Tests

`ShazamKitGameTests` (new): keys and the Planet badge, every number inside Planet, the 40 cap, the combo, the uppercut and Shift's own
cooldown, the Haymaker charging and releasing through the real key path (and a quick tap being the combo), Lightning of Zeus' chain,
the Thunderhead windup, Zeus's Wrath pulsing while held and stopping on release, Mercury Blitz' three-in-a-line, Mercury Rush's five
hops, Atlas Quake, Titan's Grip holding and hurling, the Thunderstrike and its chain buff, no ultimate for the family, Wisdom's crit and
its cap, Courage, Sonic Leap into flight and Mercury Burst, the boss cap (no launch, no lift). `ShazamGameTests` lost its old move
tests and checks the new passives (17 fist, netherite toughness, magic x1.5) and the family's half damage.
