# Mars and the Trials of Mars (v0.18.2)

## The user's words

- "what if we did a gladiator style thing for mars? a huge underground arena and everything. My idea is that players can explore the surface and find a few ores and stuff, find the sand worm thing and the mars rover and stuff like that, but if players find anything underground they get attacked and stolen basically and put into a prison, players then only have 1 way of getting out which is by participating in the martians gladiator games(that needs a better name). Players will have to fight up to 10 matches against enemies of increasing difficulty and then eventually end up fighting Martians Champion. One thing that needs to work well is the players getting kidnapped and put into the prison, it should work whether theres 1 player or a full team and it should be seamless as if players participate in a gladiator fight then they need to fight together"
- After seeing the plan below: "okay add the surrender option then, also keep gear i think thats fair, keep this in the 0.18.2 version of the mod please / build this really cool mars idea / I want the underground mars villages to be huge, like really huge / The underground arena should also be really really really big / Be careful with sounds, dont add anything too ai generated, try to stick to regular minecraft sounds as far as possible and only make good sounding sounds if u need to"

Everything below is the plan the user approved, plus details the coordinator filled in (marked *filled in*; change those if they don't work, and report it).

## 1. The surface (mars-surface, mars-worm-rover)

- Regions: **Crimson Dunes** (giant dunes, sand that moves as you walk), **Olympus** (a huge climbable volcano with lava inside and the best ores), **Crystal Canyons** (walls full of glowing red crystal). Today's plains, mesas, canyons and polar caps stay.
- Ores: Martian Iron, Ares Crystals, and new **Crimsonite** for gladiator gear.
- **Mars Rover**: find a wreck, repair it. 2 seats, storage, air inside.
- **Sandworm**: optional boss in the dunes, about 60 blocks long, drawn to noise. A craftable Thumper calls it (*filled in*). It bursts up under you, and is only hurt in its mouth and the soft gaps between its plates.
- Clues to what's below: old chains, claw marks, drums.
- The Martian Ruins and the Ares Colossus stay as they are.
- Mars chunks people already visited keep their old ground.

## 2. The kidnapping (mars-trials)

- **Trigger:** Martian tunnels, vaults, sealed doors, the cities, or the deepest caverns. Normal mining near the surface is safe. Players get a fair warning first.
- **Sequence:** lights die, drums, glowing eyes; Martians attack with nets for about 20 s (you can fight, you can't win); a pulse shuts off everyone's powers and knocks the whole group out together; you see yourself dragged through tunnels; black; you wake in a cell. Loading is hidden behind the black screen. The drag scene can be skipped (*filled in*; a group moves on together).
- **Who:** solo, just you. Squad: everyone in it within about 50 blocks, at the same moment. Squadmates elsewhere on Mars are asked whether they want to be captured too; if they come later they join before the next match. Strangers caught together become one team until they're out (no friendly fire between them).
- Strangers only count if they're underground in the forbidden area too; never drag in a passer-by on the surface (*filled in*).
- **Every team gets its own prison and arena.**
- Players who won are free for good and never kidnapped again. Creative and spectator players are never taken.

## 3. The prison (mars-trials)

- Cells, a mess hall with free food, a training yard, alien prisoners who give tips. Air. No breaking or placing blocks. A collar blocks powers until you're in the arena.
- Players keep all items and armour, in the prison and in the arena.
- Wins earn **Marks**, spent in the prison on potions, repairs and upgrades.
- A match starts when the whole team stands on the lift. Offline players are skipped.
- **Surrender:** frees you but wipes your match progress and Marks. You lose no items. Each player decides for themself, with a clear confirm, at any time outside a running match (*filled in*: in a running match it counts once the match ends). You come out on the surface, above where you were caught, with some air. You can be kidnapped again later.

## 4. The matches (framework: mars-trials; fights: mars-fighters)

| # | Fight |
|---|---|
| 1 | Dust Hounds: a fast pack |
| 2 | Recruits: Martian soldiers with spears and shields |
| 3 | Crystal Crawlers, with spikes rising from the floor |
| 4 | The Prisoners: four aliens, each with a different fighting style |
| 5 | Gorehorn: a giant beast you trick into ramming pillars |
| 6 | The Storm: Dust Wraiths in a blinding sandstorm |
| 7 | Chariots: enemies on war rovers, which you can steal |
| 8 | The Sinking Floor: fight while lava rises |
| 9 | The Twins: kill both within 10 s or one revives the other |
| 10 | Uthgra'vuul - The Unchallenged |

- Teams always fight together; enemies scale with the number of players.
- Squadmates can pick each other up (`SquadKnockdown`; make it work for a team of strangers too). A player who dies watches from the stands and is back for the next match.
- Losing (whole team down): wake in the cell with all items and retry that match. Each loss makes it 10% easier, up to 50%.
- **Crowd bar:** fighting well fills it; a full bar lets the team skip a match. 10 matches at most, about 7 at best. Uthgra'vuul can't be skipped.
- Everyone is healed and their powers are ready at the start of each match (*filled in*).

## 5. Uthgra'vuul - The Unchallenged (mars-fighters)

A four-armed giant about 5 blocks tall (GeckoLib body; every boss uses the shared threat table and switches targets).
1. **Four weapons:** sword, spear, hammer, shield. Break them one at a time.
2. **Rage:** he rips off his armour, leaps around, throws pillars.
3. **The Pit:** the floor collapses and it ends in the dark below, with the crowd silent. He's bare-handed. Players keep their powers and weapons.

## 6. Winning

Freedom, never kidnapped again, the cities open for trading, a set of Crimsonite gladiator armour, one of Uthgra'vuul's weapons, the Champion's title. Champions can come back any time for a harder version, entered by choice, and leave it whenever they like.

## 7. The cities (mars-city)

"I want the underground mars villages to be huge, like really huge." Several exist, spread over Mars. Before you're free, setting foot in one gets you taken. After, Martians live, work, trade and watch the games there.

## 8. Sizes (*filled in*; go bigger if it runs well)

- City cavern: at least 350 blocks across and 100 high, full of streets, towers, bridges and homes cut into the walls.
- Arena: fighting floor about 160 across, stands to about 320 across, about 130 high, with many thousands of spectators drawn cheaply (not as entities). Giant powers (Way Big, the Titans, the Great Ape) must fit and be able to fight.

## 9. Who owns what

| Session | Package / files | Gives the others |
|---|---|---|
| mars-trials | `space/mars/trials`, the pocket dimension and its generator, prison, arena, kidnapping, HUD | the API below |
| mars-fighters | `space/mars/fighters` | matches 1-10 registered with the API, Uthgra'vuul, gladiator armour and Uthgra'vuul's weapons |
| mars-city | `space/mars/city` | `MarsUnderground.forbidden`, Martian townsfolk |
| mars-surface | `space/mars/surface`, the Mars parts of `PlanetChunkGenerator`, Mars biomes | regions, Crimsonite ore and ingot, clues |
| mars-worm-rover | `space/mars/worm`, `space/mars/rover` | Sandworm, Thumper, Rover; a war-rover base class for match 7 |

API package `com.projecthero.mod.space.mars.api`. **mars-trials pushes it to master as its first commit, as compiling stubs**; the others start on models and content and pull it:
- `MarsFreedom.isFree(Player)`: has won the Trials.
- `MarsUnderground.forbidden(ServerLevel, BlockPos)`: standing here gets you taken. Zones are registered by mars-city (cities, tunnels, vaults) and mars-trials (deepest caverns).
- `TrialMatches.register(int number, TrialMatch)`: start, tick, finished, cleanup, scaling by team size and by losses; plus hooks for arena hazards (spikes, pillars, storm, rising lava, collapsing floor).
- `TrialRewards`: what a champion gets; mars-fighters registers the items.

Each session registers its own content from one `initialize()` called in `SpaceMod`. Message the owning session about anything crossing a line.

## 10. Rules for all five

- `version=` stays 0.18.2. Never tag a release.
- **Sounds:** vanilla Minecraft sounds (pitched, layered). No synth scripts. If something truly can't work with vanilla, use the best stand-in and list it. No downloads.
- Regular mobs use player models with detailed skins (3D parts on top are fine); animals and bosses may use GeckoLib bodies. Skin quality: at least that of the new Moon mobs (`docs/screenshots/v0.18.2/moon/mob_redesign/`).
- Put big structures in the chunk generator (pure functions of position, like `MoonMaw`), not thousands of `setBlock` calls on the server thread. Check frame rate and generation time.
- Any static collection holding worlds, entities or block states is cleared in `ServerStateReset`.
- Text wraps. Guidebook, tooltips, creative tab, JEI, advancements and docs are updated for everything added.
- Merge `en_us.json` and `sounds.json` key by key; many files are CRLF. Pull master before pushing and before building a jar, so nobody's work drops out.
- Compile, push, let CI run the tests. Don't run the full gametest suite locally. Gametests for the rules that matter. `GameTestServer` has no datapack dimensions.
- Check for the user's Minecraft (`javaw.exe`) before every client and jar copy; if it's open, stay code-only. Never `-PforceModpackCopy`. Run `node scratchpad/low_graphics_options.js run/options.txt` before each client. Self-driving, time-limited, self-closing clients, one at a time across all sessions: check whether another is running and wait for it.
- Copy to the modpack (`./gradlew copyToModpack`, also goes to Drive) as each playable part finishes. A half-built part must never trap a player: the kidnapping stays off until prison, matches 1-10 and surrender all work, and mars-trials switches it on.
- Send an early picture of every big model and place as soon as it exists, so the user can steer. Don't wait for an answer.
- Films: MP4 plus frame sheet, never a GIF, in `docs/screenshots/v0.18.2/mars/`.
- Keep going without asking "continue?". Report commits, choices, changed numbers, what wasn't tested, and film paths.
