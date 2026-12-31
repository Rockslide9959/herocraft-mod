# Extremis (Tony Stark upgrade + Mk XVI), v0.18.11

## The user's words (these win)
- "in the comics the armour works when tony injects the extremis serum into his bloodstream which stores the inner lining of the suit and then the outer layer flies to him from wherever it is stored"
- "How about when he uses extremis he presses N to put on the inner suit and then holds N to summon the crafted extremis armour and then extremis armour flies faster towards him and works better with the extremis armour is stronger with the virus than any other suit?"
- "we also need a better extremis armour kit please, look at the image the extremis armour can do these things, keep the base iron man kit but incorporate these thigns too please" (reference/kit_*.png)
- "I like this idea but also add more things to its weapon wheel please, give it 10 things to choose from but make them good please"
- "make the inner layer look like this please and again Holding N calls the extremis armour to you"
- "Show me previews of the inner lining coming out of the players bones and forming on the body and then going back inside the body and then also the outer layer flying onto the player please in all those little pieces like in the image please"
- "Dont make it hard to render please, make the inner lining and stuff just get drawn onto the player or whatever instead of using heavy models that kill performance, still make it look really good please"
- "So build the moveset and stuff so long and then generate me previews of the suitups so long so i can yes or no it at the same time please"
- "by the way I dont like the glint you put on suitups sometimes so remove that if you were going to incorporate it"
- "I really really like this, when extremis is in the players system add an extremis tab to the stark Shift+N menu where you can change the colour of the inner lining please, also give the inner lining a double jump"
- "Also make it so that player can start the house party protocol with the extremis upgrade"
**No glint**: no light sweep, shine, sparkle, snap flash or enchantment shimmer on the inner suit or the plates. Eyes, reactor and orange veins may light up plainly.
N is assigned by the user here (allowed by the no-H/N rule). Shift+N stays the Stark Gear slot.
Everything below was proposed by the coordinator and shown to the user, who said "I like this idea" and asked to build it. Numbers are open.

## 1. The serum
Stark Workbench, once the whole Mk XV is built: Nether Star, enchanted golden apple, Nanite Samples (Ultron event). Injected once: he collapses, a cocoon closes round him, he breaks out with glowing orange veins (about 10 s, untouchable, skippable). An upgrade of the Tony Stark power: saved, survives death, lost only with the power. Then: heals slowly out of fights.

## 2. The inner suit (undersheath)
Tap N: out of the skin / back in, about 1 s, usable in under a second in a fight. Look: matte gold all over the body as in reference/undersheath_*.png: it starts as small patches with jagged puzzle-like edges and grows together; finished it has fine seams and small studs (reference/plates_flying_on.png); the face stays free, the neck is covered up to the jaw. Light protection, R a weak repulsor, X a repulsor dash, Space in the air a double jump. Its colour is picked on the Extremis page (Shift+N). No flight. No armour slots, never an item.

## 3. The Extremis armour (Mk XVI, id `mark_16`)
- Real plates instead of nanites: integrity like other suits, looks unchanged (skin A). Same strength class as now. Mk XVII becomes the first nanotech suit (texts, lore).
- Keys since 2026-12-31 (user: "H is the suit on your body, N is all your other suits", see IRONMAN_REFERENCE "Holding H"): with the inner suit out, **tap H** calls it; **hold N** is the Armour menu (also a press of N in a suit); sending it back is Send home on its card there.
- Tap H (inner suit out): it flies to him from wherever it is stored (platform, standing, chest and other containers, inventory), inner suit first if it isn't out. Send home in the menu: the plates fly back where they came from (no room: nearest platform, else inventory), inner suit stays until tap N.
- H stays as it is for every other suit.
- Can be worn without the virus:
| | without | with the virus |
|---|---|---|
| Resistance | III (60%) | IV (80%) |
| Damage | normal | +25% |
| Flies to him | normal | about 3x faster |
| Heals him, also in a fight | no | yes |
| Repairs itself: 1% every 3.5 s, up to 60% | no | yes |
| Flight | fast | fastest of all his suits |
Diamond armour values, as all suits now.

## 4. Kit
| Key | Move |
|---|---|
| R / hold R / Shift+R | Repulsor Blast, Charged, Barrage (base) |
| G | Interface Blade: slash; on a machine (Doombots, drones, Ultron's bots...) it hacks it to fight for him for a while |
| Shift+G | Sonic Blast: cone, hurts and stuns |
| Z | Arm Rocket (base) |
| Hold Z | Smart Bombs: six small ones, each finds its own target |
| Shift+Z | Unibeam (base) |
| C | Nanosprites: a choking cloud, enemies can't attack for a few seconds; doesn't kill |
| Hold C | Reactor Overload (base) |
| Shift+C | Full-Form Repulsor: from the whole body in every direction |
| X | Hyper Burst: huge burst of speed |
| Shift+X | Mach 3 Punch: pulls an enemy in with magnets, then one massive punch |
| V / hold Shift+V | use the picked weapon / weapon wheel (as the nanotech suits) |

Wheel, each with its own cooldown:
1. Cloak: invisible, mobs can't sense him (Spider-Sense neither); first hit out of it hurts more
2. Gravity Grips: walk on walls and ceilings until switched off (reuse the Spider-Man adhesion engine)
3. Magnetic Pulse: tap throws away, hold pulls in; strongest on metal
4. Repulsor Shield: held; letting go blasts back part of what it blocked
5. Plate Storm: plates fly off, spin round him and cut everyone near, lock back on
6. Armour Split (virus): the outer armour steps off and fights beside him for 15 s, he fights in the inner suit
7. EMP Burst: shuts down machines, drones, Iron Man suits, breaks energy shields
8. Laser Array: lasers from both wrists sweep the front
9. Speed of Thought (virus): everything round him slowed for 4 s, he isn't
10. Mind Link (virus): see through one of his standing suits and fight with it from far away; his body stays, a hit pulls him back
Plate Storm and Armour Split leave only the inner suit's protection meanwhile.

## 5. Weakness
Power dampeners and EMPs cut the link: inner suit back in, no calling with N, no virus bonuses until it is over.

## 6. Suit-ups: LOOK APPROVED (2026-12-28)
The user: "I really really like this". Built from the approved previews (`claude/extremis-previews-abaa81`), without any glint.

---

# As built

## Part 1: the Mk XVI is plates (`EraFourExtremis`, `MachineHack`)
- `EraFour.is` = the five Era IV suits, `EraFour.nano` = the four made of nanites. `EraThree.standing` / `EraThree.sentry` = every plate suit with the Era III Sentry Mode, the Mk XVI among them.
- 2200 integrity, wear 0.6 per point the wearer takes, 2400 energy, Resistance III. No repair of its own (that is the virus). Old suits keep their share: 40% nanites = 40% integrity. One still folded in the chest unit is handed back.
- Sentry Mode: reach 32, Repulsor Blast 22 every 1.5 s, four rockets of 12 every 5 s.

| Key | Move | Numbers (my picks) |
|---|---|---|
| G | Interface Blade | 32, reach 5, 2 s, 14 energy. A machine it touches is hacked for 15 s, three at most: shots of 9 every 0.8 s, 24 blocks |
| hold G | Vibro Rush | seven cuts of 6 and one of 18 that throws, 8 s, 26 energy; hacks nothing. A tap goes off when the key is let go (`EraFourHold`) |
| Shift+G | Sonic Blast | 30, cone 12 blocks / 35° each side, stun 2.5 s (boss, player: slowed 1 s), 9 s, 28 energy |
| hold Z (0.5 s) | Smart Bombs | 6 x 13, 30 blocks, 10 s, 32 energy, no block damage |
| X | Hyper Burst | 30 blocks at 3 a tick, 24 to everyone passed, 5 s, 18 energy |
| Shift+X | Mach 3 Punch | 24 blocks, 55, 12 s, 34 energy; he flies to a boss |
| C | Nanosprites | radius 5, 6 s; no attacks for 4 s (boss, player 1.5 s, once a cloud); 1 damage a second, never kills; 17 s, 30 energy |
| Shift+C | Full-Form Repulsor | 44, radius 9, 0.5 s charge, 16 s, 45 energy |

- Hacked: the machine's own mind is off (`setNoAi`) and `MachineHack` moves and fires it, the same for every kind (Ultron's bots, Doombots, Sentinels, spider bots, Stark drones). `HeroTargets.ownerOf` names the hacker, so nobody on his side shoots it. Bosses, structures, shield carriers and anything over 4 blocks tall can't be hacked. A tag gives it its mind back if it is unloaded meanwhile.
- Move visuals: `ArsenalEntity` kinds SONIC, SPRITES, NOVA, MAGNET.

## Part 2: the wheel (`ExtremisArsenal`)

| Weapon | Numbers (my picks) |
|---|---|
| Cloak | on/off, 4 energy a second; nothing targets him, a boss sees him within 6 blocks, Spider-Sense feels nothing; the first hit out of it x1.6; any attack shows him; 10 s |
| Gravity Grips | on/off, 1 energy a second; walls and ceilings by the Spider-Man adhesion engine (`SpiderClimb.Profile.GRIPS`) |
| Magnetic Pulse | tap: 12 within 10 blocks, metal 22 within 16 and thrown further; hold: pulls for up to 1.5 s, not bosses; 8 s, 24 energy |
| Repulsor Shield | 150; half of what it stopped (60 at most) goes back out of his front, 10 blocks, 45° each side |
| Plate Storm | 8 s, radius 4, 8 every 0.5 s; meanwhile Resistance I and half the armour; 25 s, 40 energy |
| EMP Burst | radius 14, 10, machines 40 and stunned 6 s; breaks shields, jams Iron Man suits, cuts another player's link to the virus; 22 s, 40 energy |
| Laser Array | 60° each side, 18 blocks, 26 once each, 9 s, 28 energy; clashes with beams |
| Satellite Strike | marks the spot he looks at (64 blocks), 55 within 4 blocks after 1.5 s; 28 s, 60 energy |
| Deflector Dish | held for up to 4 s, 10 energy a second, 9 s: shots from the front fly where he looks, beams and blasts from afar go back as bolts of 30 at most; a blow over 60 closes it; no help against punches |
| Speed of Thought | needs the virus: `SuperSpeedTimeSlow` for 4 s of his own time; 45 s, 60 energy |

## Part 3: the serum (`ironman/extremis`)
- `TonyStarkState.extremis`: saved with the power, survives death, gone with `TonyStark.revoke`. Set in the first tick of the scene, so nothing that ends it early costs him the serum.
- Recipe: Nether Star, Enchanted Golden Apple, 6 Nanite Samples, laid in the Workbench by hand; `StarkWorkbench.EXTREMIS_TECH` = the whole Mk XV built.
- Scene `extremis_injection`: 10 s, skippable. He kneels, a crust of slabs closes over him from the ground up, glows through its cracks, bursts; orange veins on his skin fade at the end. `ExtremisSceneFx`; the slabs are worked out once.
- `Extremis.active` = has it, no dampener or cuffs, no EMP in the last 8 s (Mk XII Blackout, the EMP Burst, Ultron Prime's Network Override). Only then:
  - 1 health every 2 s out of fights; in the Mk XVI 1 every second, in a fight every 2 s
  - the Mk XVI: Resistance IV (not while its plates are out), damage x1.25, flight x1.6 (32 / 86 / 125)
  - it mends itself while worn: 1% of its integrity every 3.5 s, in a fight or not, only below 60% and never past it (the user's numbers, 2026-12-31; it was 30 a second, 8 in a fight). The rest is the Suit Platform's or iron's work

## Part 4: N (`ExtremisCall`, `Undersheath`)
- N reaches the server as both edges of slot 8; held 9 ticks (0.45 s) is a hold. Without the virus N does nothing new; Shift+N stays Stark Gear.
- **Tap: the inner suit.** Out in 1.2 s, in in 1.0 s, 0.7 s in a fight. +10 armour, Resistance I, softens a fall. R: weak repulsor, 9 damage, 24 blocks, 0.8 s. X: repulsor dash, about 7 blocks, 2 s. Space in the air: one more jump (about 2 blocks), once until he stands, swims or climbs; nothing from before it counts as a fall; not with an elytra on. An attachment, never an item, no armour slot.
- **Hold: the Mk XVI.** From where it stands, from a platform or out of his pack, with every called suit's own flight at 3x the pace. Out of a chest or barrel through `StorageCall`, and back into the same one (`BOXED`; after a restart on the way it stands beside it).
- **Hold again:** it flies back where it stood (place, facing and mode); called off a platform it goes to one; no way back: into his pack. The inner suit stays.
- **Armour Split** (wheel): the armour steps off and fights beside him for 15 s, then comes back on; tap H calls it back early; 45 s, 40 energy.
- **The look** (client `ironman/extremis`): `SheathPictures` = the 48 painted pictures of the inner suit, slim arms cut from the wide ones, repainted once per colour (one a tick, dropped after 5 minutes unused); `UndersheathView` draws one more of his own model with the right picture; `PressedSkins` = his skin with jacket, sleeves and trousers painted flat, so nothing sticks through.
- **The plates** (`ExtremisPlates` on the server, `PlatePieces` + `ExtremisSuitUp` on the client): 77 pieces, 3 s on, 1.7 s off (half as long again without the virus). The four items are worn from the first to the last tick; the pieces that have shut are pixels of one 64x64 picture, the flying ones are meshes built once. Armour Split and suit swaps keep their old way.
- **Frame time** (measured in a game, 12 players in view, 7 rounds in turns, low graphics): nothing on 9.34 ms, inner suit 9.54 ms, armour on 11.84 ms, plates flying 14.23 ms (typical frame). So about 0.02 ms a player for the inner suit, and 0.2 ms a player more than the worn armour for the 3 seconds the plates fly.
- **The Extremis page** (`ExtremisTab` in `StarkGearScreen`): 8 ready colours, three bars, a hex number, back to gold, the list of what the virus gives, and the House Party button. `Undersheath.COLOUR`: saved, copied on death, synced; checked by the server.
- **House Party** (`HouseParty.mayStart` / `mayHold`): the virus counts as the gear. A cut link blocks the start only. The Mk XVI comes like every other suit when nobody wears it.

## Part 5: Mind Link (`MindLink`, on the old Remote Pilot)
- Wheel, needs the virus, 40 energy, 30 s. The standing suit he looks at, else the nearest one, up to 252 blocks. One whose land is not loaded is loaded first ("Reaching for your suit...", up to 8 s, nothing paid if it is not there). No Hulkbusters, no suit that is fallen, broken, lent or on an errand.
- The `IronManSentryEntity` becomes an `IronManDroneEntity` with `mind()` set, with the same four stacks; `standUp()` is the only way back and makes it the same suit again, which flies back to its spot, mode or saved order.
- Kit: that suit's own Repulsor Blast (click or R), three rockets (G, 16 each, 5 s), Unibeam (Z, 45, 10 s). It takes damage 1:1, as when it stands guard.
- **Range 256 blocks** (`RemoteEyes`), whatever the view distance: one ticket per pilot keeps 6 chunks round the suit loaded (creatures live within 4), and he is sent that land, its creatures, sounds, sparks and explosions as if he stood there. Monsters near the suit don't vanish; new ones don't appear far from his body. The suit waits at the edge of land that is still loading. The ticket goes with the link, in every way it can end; only then a short one (10 s) lets the suit set off for its spot. His own client holds his body still while the land under it is not there.
- Tried in a game (view distance 2 and 6): 232 to 246 blocks out, all four shots hit, monsters stay, his body does not move; about 200 to 400 more chunks loaded on the server while linked, gone within a second after it; a server tick of 2 to 6 ms, 25 to 32 ms for a moment while another game was running beside it. His own land is back on screen within half a second.
- His body stays in the armour it wears, with nothing extra. The link breaks on: V or C, any hit on him, death, another dimension, logging out, a dampener or EMP, too far away, or the suit breaking (then it stays where it broke). After a restart the suit stands there again.

## Part 6: it comes and goes in pieces (2026-12-31, the user: "it needs to break up into all its pieces first and then travel to the player")
- H in the inner suit calls it, Send home in the Armour menu (N) sends it back. A called Mk XVI is a suit flight of twelve parts (`MicroRepeaterCall`, `SuitFlight`), with or without Micro-Repeaters on: `MicroRepeaterCall.may`. `MicroRepeaterSchedule.plates(suitId)` = quicker timings; `SuitFlight.plates` = 1.5 times the pace, and no part waits for another (the user, later that day: "make the pieces fly to the player as soon as it breaks off", "as soon as a piece gets to the player make that piece attach itself unless its the faceplate"): the first comes off at once, also off a platform, each sets off a tick after it comes off, and goes straight on when it arrives, in any order, several at a time (`MicroRepeaterCall.anyPart`). Only the faceplate waits, until the helmet is shut. What is left of the suit stays where it stands.
- **Drawn plate by plate** (client `PlateFlight`): each of the 77 plates of `PlatePieces` belongs to one of the twelve parts, comes off in its own moment, flies behind its part on the very same way (up to 3.2 ticks late, at most 0.26 beside it) and shuts on the moving body. Every plate is drawn once a frame, in the world, and each stretch starts from where the last one left it; the standing suit's exact pose comes from the armour's own renderer. No sparks, no glint. Its lights go out in the first 6 ticks and come on when a piece of armour is whole. A small light behind the parts only beyond about 26 blocks.
- **Back the same way**: `IronManSentryEntity.homeInParts`. The land there is loaded first (up to 10 s, the armour stays on so long). Out of his pack, and where there is no room to stand, it keeps the clip of `ExtremisPlates`.
- **Half a suit works** (`SuitParts`, one table, for every suit that comes in parts): gauntlet = repulsors, blade, rockets; both = Sonic Blast; chest = its own weapons; helmet = Speed of Thought, Mind Link; both boots = Hyper Burst; the whole suit = Full-Form Repulsor, Cloak, Plate Storm, Split. A press says what is missing.
- **In mid-air**: one boot and one gauntlet, and he flies by himself (`MicroRepeaterCall.falls`: coming down with nothing within 3 blocks under him, or 6 blocks down already; once a call), in Creative too on Creative's own flight (`IronManFlight.caught`), unless he is flying already; unsteady until all four are on. For every suit called in parts. Order in a fall: boot, gauntlet, boot, gauntlet.
- **Through the land**: parts fit a gap of one block, look for a way round, and only then break what is in `#projecthero:suit_can_break` (never without `mobGriefing`, the terrain setting and the right to build there). Shut in: they wait. The very last resort glides straight through in plain sight (`SuitFlight.glide`), no more turning up somewhere else.
- **Regeneration I** at all times, hidden (no particles, no icon), also with the link cut; off only while his powers are off.

## Part 7: every suit (2026-12-31, the user: "every single one") (`EveryMark`)
- **Mk I to V**: the plates way of part 6 (`MicroRepeaterCall`), from a platform, a standing suit (`StandingSuitEntity`), a chest; out of the pack straight on. No Gantry.
- **Hulkbuster I**: its own pods without the Uplink: up into an orbit slot (`HulkbusterOrbit.open`), then built round him. **Hulkbuster V2** and **Mk XVII to XX**: `SuitCarrierEntity` holds the real stacks: it comes apart (V2: the approved suit-down; nano: into its chest unit), flies, and is built on him or on the platform. Saved, so a stopped server loses nothing.
- `SuitSpots` (saved) notes where standing and carried suits are, for calls from land that isn't loaded.
- **Send home** goes to a free platform, the worn suit too; with none it stays where it is. The Mk XVI falls back to where it came from. Shut in: a Mk I to V stays on, with a line saying so.
- Limits: charge for the trip, only the Mk XIII from another dimension, nothing while the link is cut.

## Test fights (2026-12-28, measured in a game)
A script stood in the fight, used a move every second and never dodged; the wearer was healed all the time, so this shows the suit, not whether a player survives.

| Fight | Integrity left | Reactor left | Blows that would have killed the wearer |
|---|---|---|---|
| Three Viltrumite soldiers, 90 s, no virus | 96% (2118 of 2200) | 49% (1185 of 2400) | none |
| Thragg, 90 s, no virus | 93% (2041) | 54% (1304) | 1 |
| Thragg, 45 s, with the virus | 99% (2183, repairs itself) | 74% (1776) | 1 |

So the plates hold far longer than the nanites of the Mk XVII; what ends a fight in this suit is the wearer's own health, or the reactor after about 3 minutes of moves without a break.
The shield on the wheel is the same shared weapon the other suits have, so it is called Energy Shield there too (the plan: Repulsor Shield); what it stops comes back out as a blast only here.
