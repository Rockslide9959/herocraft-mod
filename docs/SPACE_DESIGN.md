# Space travel: the Moon, Mars, a ringed giant and the asteroid belt (v0.17.7)

The user asked for this on 2026-11-30: "add the moon to the game please, make it accessible when you go above y level 10k in survival
please, make it a seamless transition from earth to space and then players can fly to different planets, make this really well please".

Their answers:
- Who can go: **anyone who can fly that high**. Without **life support** you run out of air and freeze, so other players need an oxygen item.
- Places: **the Moon, Mars, a ringed giant with icy moons, and the asteroid belt**.
- Contents: **new ores and resources, structures, mobs, and one boss**.
- The Mark 8 Space moveset stays as it is.

## 1. Leaving Earth

Altitude is the overworld player's Y.

| Y | What the player sees and feels |
|---|---|
| 320 (build limit) to 2,000 | Fog thins. The sky blue darkens toward deep navy, and clouds fall away below. |
| 2,000 to 6,000 | The sky turns black. Stars fade in during daytime too, and the sun goes white and harsh. The horizon starts to curve: a large textured Earth disc grows under the world edge. |
| 6,000 to 10,000 | Near-black sky with full stars. The Earth curve fills the view below, and the Moon and planets are visible as discs. Air thins: the oxygen system starts at Y 3,000 for players without life support. |
| 10,000 | Seamless hand-off into `projecthero:space`. There's no loading screen if it can be avoided: the sky before and after must match, and position and velocity carry over. |

- Above the build limit nothing generates, but entities can exist there and flight works.
- The overworld sky changes come from mixins on the sky, fog and cloud renderers, driven by camera Y. Below 320 the game looks exactly like vanilla.
- **Back to Earth:** fly down in space toward the Earth sphere, below the space dimension's lower band. You arrive in the overworld at Y 10,000 over the matching X/Z, scaled 1:1 relative to Earth's position in space, and fall or fly down.

## 2. The `projecthero:space` dimension

- **Sky:** pure black with a custom sky renderer, a dense star field, the Milky Way band, and the sun as a hard white disc with a glare halo.
- **Gravity:** none. Fliers fly as normal. Non-fliers drift with their momentum and can push off blocks.
- **Earth:** a huge rendered sphere "below", textured from a day/night Earth texture, with an atmosphere rim glow and slow rotation. The Moon orbits it.
- **Planets:** rendered at fixed space coordinates as big lit spheres, sized by distance so they grow as you fly toward them:
  - **The Moon:** close to Earth, grey and cratered.
  - **Mars:** further out, red with polar caps.
  - **The ringed giant:** a banded gas giant with a ring disc you can see edge-on. You can't land on it.
  - **Its icy moons:** one landable, white and blue.
- **Asteroid belt:** generated in the space dimension itself as a band of floating rock asteroids between Mars and the ringed giant, with ores inside.
  - The ringed giant's rings are a thin walkable band of ice and rock chunks generated around it.
  - The giant itself is a rendered sphere with an impassable "storm" boundary that pushes you back with a message.
- **Distances:** far enough that the Escape Velocity speed (75 b/s) feels like travel, short enough that a slow flier (about 15 b/s) reaches the Moon in about a minute and Mars in a few minutes. Tune this and report it.
- **Landing:** fly into a landable body's atmosphere radius and you hand off seamlessly into that planet's surface dimension, arriving high in its sky above the matching spot and falling or flying down.
- **Leaving a planet:** fly above its ceiling (about Y 1,000 on the surface) and you're back in space just outside that planet, heading away.
- **HUD while in space:**
  - a compact nav readout: nearest body, distance, and a direction marker for each body;
  - altitude on Earth;
  - an oxygen bar when it applies.

  Wrap all of it per the TooltipWrap rule and keep it small.

## 3. The surface dimensions

| Dimension | Gravity | Look | Air |
|---|---|---|---|
| `projecthero:moon` | 0.17 × | Grey regolith and moon rock, big craters, rilles, dark maria plains, Earth hanging in the black sky with phases | none |
| `projecthero:mars` | 0.38 × | Red sand and rock, canyons, mesas, dunes, polar ice, dust storms (dusty haze, reduced visibility), a pink-butterscotch sky, a small sun | thin, unbreathable |
| `projecthero:icy_moon` | 0.13 × | Ice plains, crevasses, cryo geysers, the ringed giant filling the sky | none |

- **Gravity:** lower jump gravity, slower falls and a lower fall-damage multiplier. Apply it to all entities, items and projectiles where practical.
- **Sky:** each dimension has its own sky renderer: no clouds, a correct sun size, and the right planets or Earth in the sky. Day length is your choice; report it.
- **Weather:** dust storms on Mars, geyser vents on the icy moon.

## 4. Air and cold

- **Oxygen bar:** without life support it drains, starting thin above Y 3,000 on Earth and fully in space and on every planet. It refills in breathable air or from an oxygen item.
- **Empty:** suffocation damage plus cold (freezing visuals and slowness).
- **Life support (immune):**
  - Iron Man Mark 8 Space and every sealed Iron Man suit with its helmet closed. Era I suits get a limited reserve, for example 60 s, shown on the HUD.
  - Kryptonian, Nova, Green Lantern (ring aura), Silver Surfer, Symbiote host, and other powers that plausibly survive space. The implementer audits the power list and reports it.
- **Items:**
  - **Space Helmet:** sealed glass dome helmet, which can go over other armour as a cosmetic layer or occupy the head slot.
  - **Oxygen Tank:** a back item or trinket-like slot; if neither exists, inventory use is fine.
  - Crafted from early-to-mid materials, plus a recipe that refills tanks with Helium-3 / ice.
  - Show both in the Guidebook.

## 5. Resources

| Item / block | Where | Use |
|---|---|---|
| Regolith, Moon Rock (+ bricks / polished / slabs / stairs) | Moon | building |
| Helium-3 Ore → Helium-3 Canister | Moon (maria) | Iron Man reactor fuel: refills suit energy, plus an energy cap boost item |
| Martian Sand / Rock (+ building set), Martian Iron Ore | Mars | building; Martian Iron → strong alloy for suits and tools |
| Red Crystal (Ares Crystal) | Mars caves | power gem / beacon-like charm |
| Cryo Ice, Frozen Methane | icy moon | coolant (refills oxygen, cools Hulkbuster/suit heat), Cryo tools |
| Meteoric Iron Ore, Stardust | asteroids | high-tier alloy ("Star Alloy") used in space gear and a top suit upgrade |

Every new item and block gets a texture, lang, JEI and Guidebook entry. Recipes are balanced against the existing ones.

## 6. Structures (with loot tables)

- **Moon:** Abandoned Lunar Base (domes, corridors, airlock, labs, loot, a Helium-3 extractor).
- **Mars:** Martian Ruins (ancient temple / obelisk fields, Ares Crystal loot), plus the boss arena (below).
- **Icy moon:** Crashed Alien Ship half-buried in ice (alien tech loot).
- **Asteroid belt:** a hollowed Pirate Outpost asteroid (loot, mob spawner room).

## 7. Mobs (player models with detailed skins, per the design rules)

| Mob | Where | Behaviour |
|---|---|---|
| Lunar Drone Sentinels (humanoid robots, player model) | Moon: Dark Plains and round the base (the other three regions: v0.18.2, see SPACE_REFERENCE) | ranged |
| Martian Raiders (humanoid aliens) | Mars | melee packs; dust-storm ambushes |
| Cryo Stalkers (ice-armoured humanoids) | icy moon | freeze hits |
| Space Pirates (jetpack humanoids) | asteroid belt | fly in space, ranged |

## 8. Boss: the Ares Colossus (Mars)

- A huge ancient Martian war machine with a custom GeckoLib body, since bosses may have one, sleeping in the Martian Ruins arena.
- It uses the **shared threat table** and switches targets.
- Three phases: ground slams and crystal beams, a dust storm with summoned Raiders, then a core-exposed frenzy. It has a boss bar.
- New beams call `BeamClash.report` every live tick, and their renderers check `BeamClashClient.hides`.
- Drops: Ares Crystal Core and boss loot.

## 9. Engineering rules

- **Gametest limitation:** GameTestServer has **no datapack dimensions**. Test transitions and gravity logic through pure functions / mock positions, and the dimension behaviour through a real client harness.
- **Static state:** every static collection holding worlds or entities is cleared in `diagnostics/ServerStateReset`.
- **Visual checks:** film everything visual in a low-graphics client (MP4 + frame sheet), per CLAUDE.md.
- **Performance:** the sky renderers and spheres must stay cheap; test at low graphics.

## Cubes (2026-12-01)

The user asked: "Space: make the planets cubes please". Every body (the Earth, the Moon, Mars, the giant, the icy moon, Phobos and
Deimos) is now a Minecraft-style cube with pixel-textured faces, lit per face by the sun, turning slowly. The Earth keeps city
lights, clouds (now blocky) and an atmosphere glow (a cube-shaped shell); the giant keeps its flat ring. Landing zones and the
storm became matching cubes that turn with the planet; see SPACE_REFERENCE "The space frame".
