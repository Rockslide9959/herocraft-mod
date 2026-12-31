# Shang-Chi (v0.18.11)

Hero-Tier Primary power `shang_chi`, Marvel section. A kung fu fighter with the Ten Rings, five on each bare forearm.

User: "make the ring shoots off his arms with these moves and stuff and then return to his arms after, make it look really good and
really cool", "swing with the rings, use them as stilts and grappling hooks", "a ring construct wheel".

## The rule that everything hangs on

There are **exactly ten rings, and each one is always somewhere**: on an arm, flying, part of a construct, hanging in the world, or on its
way back. No ring is an entity. `RingsState` (attachment, synced to everyone, not saved) holds ten `Ring` records and the `RingShape`s
they make. The server only says what a ring is doing and since when; every client draws the flight from that by itself.

- `Rings.take` picks rings that are on the arms and reserves them, `form` / `shoot` / `place` sends them out, `end` / `recall` brings them home.
- A ring that can't fly home (blocks in the way twice over, or more than `MAX_HOME` blocks) comes back as a *ghost*: it burns out where it is
  and forms again on the arm. Death, dimension change, log-out: `Rings.reset`, all ten on the arms at once.
- Fewer rings on the arms = weaker punches (`ShangChi.armWeight`, 55% with none).

## Files

| Where | What |
|---|---|
| `shangchi/ShangTable` | Every number. Balance here |
| `shangchi/ShangMoves` | Keys, combo, every move |
| `shangchi/RingConstructs` | The Ring Wheel's constructs |
| `shangchi/rings/` | The ring state, paths and where a hook can hold |
| `shangchi/KungFu` | His moves without the rings, on the same keys |
| `shangchi/item/TenRingsItem` | Right-click = the rings (needs the kung fu) |
| `shangchi/item/ShangOutfitItem` | The two craftable outfits and the set bonus |
| `shangchi/temple/` | The temple, its master, `KungFuFoe` (what both teachers share), `MasterTrial` |
| `shangchi/dojo/` | The martial artist, his dojo and three lessons |
| `client/shangchi/RingFlight`, `RingShapes` | Where each ring is this frame: the flight, the overshoot, the place in a shape |
| `client/shangchi/RingMesh`, `RingTexture` | The ring model; its own mipmaps, or the engraving glitters from afar |
| `shangchi/RingColour`, `client/shangchi/RingInk` | His ring colour (N), saved in `ShangState`; `RingInk` turns it into light |
| `client/shangchi/RingFire` | The energy: molten strands or lightning, the ball, hits, the light on the ground |
| `client/shangchi/RingColourScreen` | The N menu |
| `client/shangchi/RingWorld` | Draws the rings that are out, their trails, the palm's shock |
| `shangchi/RingSky`, `client/shangchi/SkyRings` | Holding up the other Earth: the rings go up and come home; the huge paths they race along |
| `client/shangchi/DragonBody`, `DragonMesh` | The Great Protector: its line, and its body |
| `client/shangchi/ShangClips`, `ShangPose` | The kung fu: key poses for hands and feet, straight limbs pointed there |
| `client/shangchi/ShangFp` | First person arms, kicks and the rings on them |
| `client/shangchi/ShangMoveClient` | Swing, pull, steps, platform and stilts movement (his own client moves him) |
| `scratchpad/shangchi/` | Texture scripts, `lang.js`, the film harness (`play.sh`, `film.js`) |

## Two steps (user, 2026-12-26)

1. The **martial artist** teaches the kung fu (`ShangChi.grant`): `ShangState.hasPower`, no rings. As strong as a Super Soldier; the numbers
   come straight from `SuperSoldierConfig`.
2. The **temple master** gives the Ten Rings (`giveRings`): `ShangState.rings`. They add damage, reach and an active shield, never health,
   armour or regeneration.

How much of a hit he takes (user, 2026-12-26: "remove all damage resistances besides given him level 1 resistance and upon getting the rings he
gets 30% damage shrug instead of resistance level 1"): without the rings only an ambient Resistance I (20% less). From the moment they are his
(`hasRings`, not `ringed`: put away, dropped or sealed counts too) 30% less (`ShangTable.RINGS_TAKEN`) and no Resistance of ours, never both; a
potion's or a beacon's stays. The guard, the Ring Shield and the counter are moves and unchanged. `resistanceFirstThenThirtyPercentWithTheRings`
holds the numbers.

Saves from before this have no `rings` key and keep the rings. `ShangChi.ringed` = has them and they are not sealed (a trial).

Outfits (user, 2026-12-26), only for him; without them his own skin. Both are the clothes of a skin the user picked, cut out by
`scratchpad/shangchi/make_suit.js` with no face, hair or skin (the wearer's own outer layer is put back on bare arms and ankles by `ShangBareSkin`):

- **Four pieces** (headband, robe, trousers, boots), netherite's numbers. All four: ring moves x1.15 (`ShangOutfitItem.ringDamage`), rings home x1.30
  (`ringReturn`). They kept the first outfit's ids. The old 15% less damage is gone.
- **Film suit** (top, trousers), diamond's numbers, no bonus. The trousers reach the ankle, unless boots of a costume are worn below them.

## Moves without rings (`KungFu`)

| Key | Move | Damage |
|---|---|---|
| R / hold | Combo / Chain Punches | 5, 6, 8, 10 / 2 each |
| Shift+R | Leg Sweep | 8 |
| G / Shift+G | Crescent Kick / Shoulder Throw | 12 / 15 |
| hold Z / Shift+Z | Iron Palm / Hundred Fists | 8 to 22 / 10 x 3 + 20 |
| X / Shift+X | Dash / Flying Kick | 5 / 12 |
| C / Shift+C | Counter / Push Palm (far back, little damage) | 14 / 3 |
| hold V | Guard (60% less from the front) | |

## Moves with the Ten Rings

| Key | Move | Numbers |
|---|---|---|
| R | Ring Combo: every blow shoves that arm's rings on ahead, the last a double palm with a ring blast | 13 / 15 / 18 / 21, blast 14 |
| hold R | Ring Shots, one after another | 7 each, 24 blocks |
| Shift+R / Shift+hold R | Ring Whip / Whip Storm | 17, 7 blocks / 6 a turn, 4 s |
| G / hold G | Ring Throw, all ten / Ring Volley | 13 out, 8 back / 8 each, 28 blocks |
| Shift+G | Ring Grab, then a kick | 24, 20 blocks |
| Z / hold Z | Ring Kick / Dragon Palm, all ten on the right arm | 20 / 14 to 44 over 2 s |
| Shift+Z / Shift+hold Z | The Great Protector / Twin Beams (joins `BeamClash`) | 60, 50 s cooldown / 4 five times a second, 3 s |
| X / hold X | Ring Launch, once in the air until he lands / Swing | 10 / |
| Shift+X / Shift+hold X | Ring Steps / Grapple | 24, 3 s / 40 blocks |
| C / hold C | Counter / Ring Shield, a dome, also while riding | 26 / 70% less from every side, 8 s |
| Shift+C / Shift+hold C | Ring Slam / Ring Burst | 19 / 28, 8 beside it |
| V / hold V | Make the chosen construct, again to end or fire it / Ring Wheel, which only chooses | |
| H / Shift+hold H | Rings on or off / drop them in a heap | |
| right-click | Fetch: items he looks at, only when right-click has nothing else to do | 100 blocks |
| look up + right-click | Hold Up the Sky: only on the Incursion's last day, all ten (`RingSky`, `docs/INCURSION_REFERENCE.md`) | |
| N | Ring colour | 12 colours, three bars, a hex box |

A press made up to 7 ticks early in the combo is kept, so tapping fast gives all four hits. `ShangMoves.push` *replaces* the blow's own
knockback; otherwise the first two hits throw the target out of reach of the rest.

There are no styles any more (user, 2026-12-26): one kit.

**Fighting stance:** from a move until two seconds after the last one, then it eases away (`ShangPose.stance`). The rings coming and going
and a fetch don't bring it up. At ease his first-person arm *is* vanilla's (`ShangFp.vanilla`), so nothing looks different.

**Tap or hold** is settled per key in `ShangMoves` (`tap`, `hold`, `letGo`); `ShangAbilityManager.idsOf` gives a key's four moves
{tap, Shift, held, Shift held}, and HUD, move list and tests all read them from there.

**On the arm every ring fits snugly** (user: "whether you have regular body or thin arms"). `RingFit` measures how thick the arm is where each ring sits,
from the model parts and texture pixels really drawn on that player: the arm (wide or thin, each with its own middle), the skin's outer layer when
it is switched on, a costume's or the outfit's sleeve, vanilla and GeckoLib armour. Where a sleeve's texture is empty it doesn't count, so under an
iron chestplate the rings sit on the bare forearm. The hole is a true rounded rectangle (`RingMesh.outline`), a hair (0.07 px) off the arm; a
ring opens only while it passes over the hand. Never scale the rings to fit armour, and never ask the local player: whoever draws a new kind of
sleeve calls `RingFit.note` while drawing it. In first person the armour doesn't count, because the game doesn't draw it there.

**No ring is ever wider than one block** (user), growing included, and also in the sky against the other
Earth (user, 2026-12-31: "his rings dont grow to be huge they just spin really fast in huge circles"): `SkyRings` draws ten bright heads racing
along huge paths, the trail of light makes the circle. `RingPaths.fit` is the one limit, and everything that draws a ring goes
through it. Big things are energy loops with small rings racing along them. `RingWorld.widest` keeps the widest one drawn, for the film
harness to print.

**Rings that fly home together never look like one** (user, 2026-12-27: "they kinda fly inside one another and only look like 1 ring"). All of a
wearer's returning rings are flown together by `RingHome.Flock` (`shangchi/rings/RingHome`, drawn by `RingFlight` and the Temple Master's
`MasterCourt`):
- a loose string: each ring keeps a beat behind the one before it, measured in ticks to the hand (`BEAT`, `GAP`), so the string is long on the
  open way and closes up at the finger tips. Who is nearer goes first, from one spot the ring that sits furthest up the arm;
- a lane of its own beside the way (`LANE`), all slowly winding round each other; rings from one spot fan out first. The lanes close up before the
  hand, beside blocks and beside him; in a tunnel only the string is left. One ring alone flies as it always did;
- a ring lets another pass that comes by on another way; rings for the far hand go round in front of the near hand's; and `keepOff` makes sure
  there is always air between two (`AIR`), whatever happens. Each ring tumbles in its own time.
The server knows nothing of this: its times, hits and ring counts are unchanged, and measured in the game the last of ten is home no later
than it was. `RingHome` uses nothing of a client, so `ringsNeverFlyHomeInsideOneAnother` flies the real thing at 20, 60, 144 and uneven frame rates.

**The heap** (`RingHeaps`): where it lies is in his own save (`ShangState.pile*`), and in a level attachment so others see it while he is
online. It stays through death, a restart and a change of dimension; H calls the rings from anywhere.

**Fetch** never takes an item that is reserved for somebody else (`ItemEntityPickupAccessor`).

Constructs: stilts, platform, cage, giant wheel, saw, gauntlets, bridge, launcher, drill, cannon, hammer, sentries (six rings, 12 s), storm.
`RingConstructs.IDS` is the order on the wheel.

**Lower stilts give rings back** (user, 2026-12-27: "then they get some rings back on their arms so that they can still fight a little bit"). By the
height he chose, never by the ground or a ceiling: 5 blocks and more all ten, under 5 eight, under 4 six, under 3 four (two a leg); the others are on
his arms, as many on each. His client sends the height (`ShangActionPayload.HEIGHT`), the server limits it and counts (`RingConstructs.stiltsTick`,
`Rings.resize`): two leave 0.25 below the step and join again exactly at it, so nothing flutters. On the way up they join two and two as soon as
they are free; what a move has out comes home first, and the stilts stand on what they have meanwhile. `val` of the shape is how many it should be.
R stomps only while that is ten; lower down it is the combo and the ring shots, and every other move goes by the rings on his arms as always.
X (launch, swing, pull, steps) takes him off the stilts.

Bosses (`#c:bosses`, or 150 health and more) take the damage and are never pulled, caged or thrown (`ShangChi.canHold`).

## One colour (user, 2026-12-26)

"change the colour of your rings in an N menu", "they stay the colour you choose and the colours just glow when they are active".
Everything about the rings asks `RingInk.of(player)` for its colour; nothing may have one of its own (textures are white or grey and
tinted). The engraving always shows the colour (`ring_ink`), and active only adds light on top (`ring_glow`, `ring_points`).

- **Warm** colours (red to yellow) burn: uneven molten strands, embers, flames; brighter means more golden, then white.
- **Cool** colours and white crackle: branching lightning, arcs over the ground where they hit. `RingInk.cool` decides.
- Look after the film's last fight (the user's video; reference only, never in the repo): strands through a chain of rings, soft smears
  behind fast ones, bright points along the rim, the rings circling a growing ball of energy for the Dragon Palm.
- The server only sends *where* something is hit (`ShangFlashPayload`); the flash is drawn by each client.
- The temple master's rings are blue, like Wenwu's.

## Traps

- **JOML 1.10.5 `Quaternionf.getEulerAnglesZYX` is wrong past 90 degrees** (the pitch comes out near 0 instead of 180), which turned his
  body upside down in the middle of a spin. `ShangPose.angles` does it by hand.
- Trails use `EyeBeamRenderType.GLOW` (translucent). Additive ones turn white against a bright sky.
- A ribbon right in front of the camera fills the screen: `RingWorld.ribbon` thins and fades it.
- The dragon is not a beam, so it does not report to `BeamClash`.
- Film dummies need under 150 health, or he can't grab them.

## The Temple of the Ten Rings (`shangchi/temple/`)

`ten_rings_temple`, bamboo jungle only, spacing 16 / separation 6, Tier 2 locator. One procedural piece on the Coral Temple's
`TempleCanvas`: `RingTempleBuilder` draws gate, walls, the yin-yang circle with ten gold studs, the hall and the pedestal.

- `TempleMaster` is the boss and the trial in one: who fights, who asked, and the way home all live in the entity. `MasterTrial` only keeps
  a map from player to master (for the packet filter, the death hook and the block rules); `ServerStateReset` clears it through `ShangChi`.
- Right-click tells the rules, right-click again starts. More people can join. Everyone who fought and has no rings yet gets them.
- Only who has the kung fu may fight. In there it is the base kit: his own rings are sealed, other powers, suits and gadgets are off
  (`PowerSuppression.suppress` every tick; `MasterTrial.blocksPayload` lets only Shang-Chi's own packets through).
- Nothing can be lost: `ALLOW_DEATH` in a phase before every other power's, so no totem and no "cheat death" is spent. Healed, at the gate.
- 1250 health, 250 a phase (user, 2026-12-27; it was 600). One in a world from before is raised when he loads. One hit takes at most 20, projectiles half. At least 35% of each of his blows gets through any armour (not a shield).
- Five phases (the user's design), a fifth of his health each. Nobody is hurt during a change (`Trial.scene`), and everyone gets 35% of their health back.
  1. The court: combos, palm, leaps, counter, whip (jump it), shots, the ring shield.
  2. Ten pillars (`CourtBlock`, `LOOK` 1/2), 9 to 14 high, one ring lifts each. TOPPLE (lit strip, 30 ticks of warning), HURL (a piece of a
     pillar at a marked place), PERCH (up on one, shots, dive). A pillar that fell grows again after 11 seconds.
  3. One punch, and everyone is in the clearing (`MasterArena`). Energy wheels in lit lanes, QUAKE (rings of light along the ground, jump
     them), and the dragon with its stones: 24 damage in the open, none behind a stone. Then 90 ticks worn out.
  4. Seven pieces of earth in the sky, each carried by an energy ring; pads at their edges throw you to the next. Pieces go as he is hurt, and
     he breaks them himself (SMASH, 50 ticks of warning). A fall costs 4 health, never the fight.
  5. The middle piece alone, a storm round it: the closing wall, two arms of lightning or marked bolts, QUAKE with three waves.
- **`MasterArena`** (`projecthero:ring_realm`, an empty datapack world): a slot per fight, 2000 apart, built in small steps from phase 2 on. The
  clearing stays, the pieces are made whole for each fight. Return places are saved; whoever is in there without a fight is sent home (join, every
  second). On the test server, which has no datapack worlds, it is far out in the Overworld.
- From phase 3 on **another entity** fights in there (never saved); the one at home is `AWAY`, not drawn, and hears how it ended (`back`). So a
  crash or restart leaves him waiting at home.
- **Cutscenes** (six: one per phase, one for the end). `MasterScenes` (server) only says which one plays, where and with whom, holds everyone on the
  marks where the scene ends, and lets them skip one they have seen (`ShangState.scenes`; all of them must want to). The fight waits a fixed number of
  ticks and never for a client. Whoever has no client that knows the scenes (gametest players) gets the short change without one; a test
  asks for them with `MasterScenes.always`. The third is handed over to the other world halfway (`SKY`, payload `extra` = -1).
- The picture is the client's alone: `MasterStage` (clock, camera, black bars, line, skip), `MasterScene` and the six `Scene…` classes in seconds and
  in local coordinates (middle of the floor = 0, +z = to the pedestal), `Stage` (figures, rings, light, dust), `Mime` (poses, straight limbs),
  `StageWorld` (blocks only this client sees changed; always put back), `PieceMesh` (a whole piece of the sky as one thing). The camera and
  the figures must use the same moment (`MasterStage.frame`), or the body slips out of the view in fast flight.
- The fight's own rings (`MasterCourt`) are not drawn while a scene plays: there are ten rings, never more.
- The third scene (`ScenePunch`) starts with all ten rings gathering on his right arm (`tenOnOne`), then the punch; his own PALM in the fight does the same.
- After the last scene the screen stays dark until the player is home (`MasterStage.covered`), so "Loading terrain" is never seen.
- **His rings obey the arm rule too (user):** they leave over the end of the hand and come home round blocks to the fingertips, then slide down the
  forearm into place (`MasterCourt` with the player's `RingHome` and `RingWay`). `TempleMasterRenderer` hands over the arms' real places. His two-handed
  ball is `ShangAnim.BALL_HOLD`, the palm charge `PALM_HOLD`.
- `ShangComfort`: "Hide Lightning Flashes" on, or Distortion Effects under 50%: no stark pictures, a quarter of the camera shake.
- What moves (storm, arms, pads, stones in the air) is a function of the game time and `PHASE`/`SINCE`/`OMENS`: nothing more to sync.
- **The ring rule (user):** no metal ring wider than about one block (`EnergyRing.METAL` 0.5 radius). Bigger things are an energy ring: small
  rings race round until their trails close into one band (`EnergyRing` on both sides, `RingBand` draws it). `EnergyRing.LAPS` is the one number for the speed.
- **The court heals itself.** A changed place is a `CourtBlock` whose block entity remembers what was there and puts it back as soon as no
  fight holds it: end of fight, crash, restart, unloaded chunk.
- Beaten he yields, rests a day (24000 ticks) and can be fought again, so everybody on a server can earn the rings.
- `skipTo(phase)` is for tests and the film.
- The rings on the pedestal and on his arms are drawn by `TempleMasterRenderer`; there is no ring entity here either.

## The dojo (`shangchi/dojo/`)

One piece (`DojoBuilder`), two structures: `martial_dojo` alone in friendly biomes, `village_dojo` with the villages' own placement (same salt
and spacing) at 0.4 of them, on a free side of the village. Lone dojos keep 12 chunks away from where villages can start.
Only the lone one is on the Tier 2 locator: working out a village takes the game seconds, and a search asks on the server's own thread.

Right-click says what the next lesson is, right-click again begins it. How far a player is lives with the player (`ShangAttachments.LESSONS`).

- **Focus**: posts light up for this player only (block update packets), hit them in the same order; 3, 4, 5.
- **Balance**: nine poles in order, then the bell. Falling puts you back at the start.
- **Spar**: 80 health, at most 8 a hit, no powers. Won: `ShangChi.grant`. Lost: healed, again whenever they like.

Several players can do the first two at once; the spar has the ring to itself. Posts and poles are repaired when a lesson begins.

## Straight limbs (the user's rule, 2026-12-26)

No bent arms or legs in any of his animations, first or third person; the temple's master follows it too. `ShangPose` turns limbs only at
the shoulder and hip: a key's hand or foot is where the limb points. A hand keyed close to the shoulder becomes an arm swung down and back
(the wind-up), and a low stance becomes a wide one (`stand`), so the feet stay on the ground. `apply` clears every `JointedLimbs` joint, so
shared poses can't bend him either. `RingMesh`'s faces must stay wound outwards: the ember glow (`RenderType.eyes`) culls back faces.
