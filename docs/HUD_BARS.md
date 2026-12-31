# HUD bars

v0.18.2 (user: "for every bar in the mod I'd prefer if it were Minecraft style"). Every bar is drawn with the game's own
sprites. **Never draw a bar with `g.fill`.**

| Use | For |
|---|---|
| `VanillaHud.meter` / `Stack.meter` | A labelled row above the ability keys. Nearest of the game's seven boss-bar colours |
| `VanillaBars.bar / hairline / gauge` | Any other bar, in its exact colour (the white boss bar, tinted). 5 px tall from `y`; a Hairline uses rows `y+1..y+3` |
| `VanillaBars.segments` | Two or more colours end to end (Beam Clash, squad health and its trail) |
| `VanillaBars.gradient` | A colour that changes along the bar |
| `VanillaBars.vertical`, `steps`, `notches`, `withText`, `locator` | Upright bar, dividers, ten-part notches, text over it, the strip behind a compass |
| `BarText.of` (main source set) | A bar inside text: messages over the hotbar, info pages. Font `projecthero:vanilla_bar` |
| `ServerBossEvent` / `EventBossBar` | Boss and event health, at the top of the screen |

The style names stay: **Slab** and **Meter** (plain boss bar), **Gauge** (ten-part), **Hairline** (its middle three rows).

## What changed in v0.18.2

"Box" = flat coloured rectangles in a drawn border.

| Bar | File (`client/`) | Was | Now |
|---|---|---|---|
| One For All timer, Smash charge | `allmight/OneForAllClientKit` | Box, 1 px line | Meter, Hairline |
| Beam Clash tug | `beamclash/BeamClashClient` | Two-colour box | Two-colour Meter |
| Beast Boy fever | `beastboy/BeastBoyHud` | Box | Meter |
| Ancestral Plane: shades, path, waking | `blackpanther/plane/AncestralPlaneClient` | Pips, line, box | Meter with steps, Hairline, Meter |
| Doctor Fate Dominion | `doctorfate/DoctorFateHud` | Ten drawn cells | Gauge, gold over blue |
| Fate: bargain timer, library anger, will test rails, Tower Dominion | `doctorfate/Fate*` | Boxes and lines | Hairline, Gauge, upright bars, Meter |
| Flash target health | `flash/FlashSuitHud` | 2 px line | Hairline |
| Brazier relight | `frostgiant/FrostBlizzardClient` | Box | Meter |
| Green Lantern scan, Willpower rank | `greenlantern/recon/GreenLanternReconClient`, `gui/GreenLanternConstructMenuScreen` | Box | Meter |
| Bifrost and Boom Tube recharge | `gui/BifrostScreen` | Striped box | Striped Meter |
| Guidebook chapter line, Rebalance bar | `gui/HeroPackGuideScreen` | Line, box | Hairline; Meter in the chapter |
| Hulk Smash charge, warning, taken over | `gui/HulkHud`, `hulk/HulkRampageClient` | Boxes | Meters |
| Iron Man gauges, slabs, hairlines (visor, Sentry, drone, suit call, platform, gantry, fold hold) | `gui/IronManGui` and its callers | Boxes | Meter, Meter with text, Hairline |
| Hulkbuster part integrity | `gui/IronManVisorHud` | 2 px line | Hairline |
| Contagion saturation, hijack, capture, Vision hold | `ultron/contagion/ContagionHud` | 3 px line | Hairline |
| Spider-Man pin cue, struggle | `gui/SpiderHud`, `spider/SpiderStruggleClient` | Line, box | Hairline, Meter |
| Stark Workbench stats, job, grid arrow | `gui/StarkWorkbenchScreen` | Boxes, drawn arrow | Meters, the villager trade arrow |
| Symbiote bonding; will-power and progress in the mind trial | `gui/SymbioteHud`, `symbiote/trial/TrialClient` | Boxes | Meter; Gauge and Hairline |
| Squad health, squad compass strip | `gui/SquadScreen`, `gui/SquadLocatorBarHud` | Box, line | Meter with steps, empty XP bar |
| Ladybug ping strip | `miraculous/ladybug/LadybugGlowClient` | Line | Empty XP bar |
| Omnitrix extraction | `omnitrix/OmnitrixHud` | Box | Meter |
| Power Armour screens, sealing, Core Charger flame | `powerarmour/*` | Boxes, drawn flame | Meters, the furnace flame |
| Quirk meters: Dark Shadow (and darkness), Engine (heat, momentum, burst, turbo), Erasure, Explosion, Hellflame, Overhaul, Zero Gravity | `quirk/*` | Each kit's own box | The shared banded Meter (`QuirkHud.drawBands`), Hairlines |
| Sentry Light (both scenes) | `sentry/LetItOutScreen`, `sentry/ShameRoomsScreen` | Box | Gauge |
| Sorting Station progress | `sorter/SortingStationScreen` | Box | Meter |
| Rocket fuel, Elder trust | `space/rocket/RocketScreen`, `space/village/ElderScreen` | Box, squares | Meter, Meter with steps |
| Spin quest progress | `spin/quest/QuestScreen` | Box | Meter |
| Stand grades, Tusk XP | `stand/StandMenuScreen` | Squares, box | Meter with steps, Meter |
| Starfire mood, charge | `starfire/StarfireHud` | Boxes | Shaded Meter with the needle, Meter |
| Thor Valor | `thoracquire/ValorHud` | Box | Meter |
| Adamantium Chamber pools and stages | `wolverine/chamber/ChamberScreen` | Boxes | Meter, Hairlines |
| Text bars: Mother Box, Khonshu ritual, Valkyrie, calling Carnage, Omnitrix / Quirk / Speed Force / Green Lantern info pages | `BarText` callers | Block and pipe characters | A boss bar in the text |

Gone with the old drawings: Zero Gravity's sloshing edge, the tube joining Hellflame's bulb to its bar, and the Willpower bar's bright tip.

## Not bars, left as they were

- Counters: Titan charge pips, Beast Boy chain links, Haymaker and Super Regeneration pips, strike and streak dots, Resonance
  pips, Alien X turn squares, threat pips, pod squares, Explosion arm icons and bank pips, Engine gear cells, Black Panther wounds.
- Figures and dials: Titan silhouette, Undead body, Hulkbuster limbs, compasses, reticles, rings, wheels, Hellflame's bulb.
- Minigame playing fields: Fate's will band, Sentry's sun shaft, the Chamber trace.
- Controls: scrollbars, colour pickers, the blueprint slider. Cutscene letterbox bars.
- `VanillaHud`'s own cooldown sweep, durability and hold fills inside a key slot (they copy the hotbar's).

## Not sure about

- The Stark Workbench's 3D hologram shows stat and progress bars drawn in the world, as part of the hologram.
- The red cooldown strip on Green Lantern's wheel.
- The oxygen machines' store tank and pipes.

## Mars and Saiyan

Built by other sessions. Checked on 2026-12-08: neither `space/mars/**` nor `SaiyanHud` has a custom-drawn bar left.
