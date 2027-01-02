# Iron Man / Tony Stark — Content Reference

Hero-Tier power built around the permanent **Tony Stark** power. A normal player cannot craft Iron
Man armour and wear it — they must first become Tony Stark by creating and activating an **Arc
Reactor**. After that they gain access to the **Stark Fabricator** and the Iron Man suit progression.

All power/energy/progression checks are **server-authoritative** (`com.projecthero.mod.ironman.*`). A
modified client cannot tell the server it has Tony Stark or unlimited suit energy.

---

## 1. The Tony Stark power

| | |
|---|---|
| Display name | Tony Stark |
| Internal id | `tony_stark` (stored as a flag, not a registry entry) |
| Tier | Hero Tier (peer of Thor — **not** one of the 27 experimental mutations) |
| Storage | `TonyStarkState` attachment `projecthero:tony_stark_state` — `persistent` + `copyOnDeath` + synced target-only, mirroring `ExperimentalState` |
| Survives | logout, server restart, world reload, dimension change, and death (like Thor's worthiness) |

`TonyStarkState` fields: `hasPower`, `techLevel` (0–5), `builtSuits`, `activeSuit`, per-suit
`suitEnergy` / `suitIntegrity`, Iron Man `abilityReadyAt` cooldowns, transient suit-up transition
state.

## 2. Arc Reactor activation

Right-click the Arc Reactor item (`com.projecthero.mod.ironman.item.ArcReactorItem`):

* **server checks** `TonyStark.hasPower(player)`;
* if not owned → `TonyStark.grant()`: sets `hasPower`, tech level 0, gives a **Blank Blueprint** ("changes 21"),
  plays `BEACON_ACTIVATE` + `CONDUIT_ACTIVATE`, blue-white `END_ROD` / `ELECTRIC_SPARK` particles,
  3-second Glowing (illumination), message **"Tony Stark power acquired."**, and consumes **one** Arc
  Reactor;
* if already owned → **"You already possess the Tony Stark power."**, reactor **not** consumed.

## 3. Recipes

**Arc Reactor** (normal crafting table):

```
B L B     B = Iron Block       L = Lapis Lazuli
A D R     A = Amethyst Shard   D = Diamond
B C B     R = Redstone Block   C = Copper Block   -> 1x Arc Reactor Mk1
```

v0.18.7 (user): moved from a day-one craft (4 iron ingots + 4 copper ingots round a redstone block) to a mid-game one,
so Iron Man is harder to get. Only this recipe changed (the Ultron Beacon still takes an Arc Reactor). Test:
`IronManEraOneCoreGameTests.theArcReactorMk1TakesTheMidGameRecipe` crafts the new grid and checks the old one no longer does.

**Reactor Core** — the machine power core (so the player's original Arc Reactor stays specifically
the thing that unlocked Tony Stark):

```
G R G     G = Glowstone
R D R     R = Redstone Block
G R G     D = Diamond                  -> 1x Reactor Core
```

**Stark Fabricator**:

```
I D I     I = Iron Block   D = Diamond
P C P     P = Piston       C = Crafting Table
I R I     R = Reactor Core              -> 1x Stark Fabricator
```

**Iron Man Suit Platform**: `III / R C R / III` (I = Iron Block, R = Reactor Core, C = Chain).

**Basic components** (normal table): `copper_wiring`, `metal_plating`, `basic_circuit`,
`mechanical_parts` — shapeless from copper/iron/redstone/quartz.

**Blank Blueprint** (`2 paper + basic_circuit + redstone`) is the only craftable blueprint — see
"changes 21". Right-click it to stamp it into a specific mark's blueprint, gated on the linear
build-the-previous-suit progression. (Pre-"changes 21": each mark had its own blueprint recipe.)

### 3a. v0.14.21 recipe cost pass (current recipes)

User request: "redo the Iron Man crafting recipes ... so that it's not that expensive." Every suit from
the Mark 2 up now costs roughly **half** the raw materials (46-55% less), and the order of the build
ladder is now also the order of cost. Every component's crafting-table JSON and its Fabricator recipe
are identical (same inputs, same yield) — gametest `componentTableRecipesMirrorTheFabricator` enforces it.

**Components** (table *and* Fabricator; bold = changed):

| component | inputs | yield |
|---|---|---|
| `copper_wiring` (table) | 1 copper + 1 redstone | 6 |
| `metal_plating` (table) | 3 iron in a row (v0.15.21; was 2 iron shapeless, which shadowed shears) | **6** |
| `basic_circuit` (table) | 1 copper_wiring + 1 redstone + 1 quartz | **4** (was 3) |
| `mechanical_parts` (table) | 1 iron + 1 redstone + 1 copper_wiring | **4** (was 3) |
| `titanium_gold_alloy` | 3 gold + 3 iron + 1 metal_plating | **3** (was 2) |
| `titanium_gold_plate` | 2 titanium_gold_alloy + 1 metal_plating | 3 |
| `servo_motor` | **1** mechanical_parts (was 2) + 1 copper_wiring + 1 redstone | 2 |
| `micro_thruster` | 1 servo_motor + **1** metal_plating (was 2) + 1 blaze_powder | 2 |
| `stark_circuit` | 2 basic_circuit + 1 gold + 1 redstone | **3** (was 2) |
| `repulsor` | 1 stark_circuit + **1** redstone_block (was 2) + 1 diamond | 2 |
| `flight_stabilizer` | **1** servo_motor (was 2) + 1 micro_thruster + 1 amethyst_shard | 2 |
| `targeting_module` | 1 basic_circuit + 1 stark_circuit + 1 ender_eye | 2 |
| `suit_computer` | **1** stark_circuit (was 2) + 1 targeting_module + 1 amethyst_shard | 1 |
| `advanced_arc_reactor` | **2** titanium_gold_plate (was 3) + 2 stark_circuit + **4 diamonds (was a diamond block)** + **1** glowstone (Fabricator had 2, table 3) | 1 |
| `missile_module` | **1** stark_circuit (was 2) + **2** gunpowder (was 4) + 1 servo_motor + 2 metal_plating | 2 |

Several table recipes changed shape (`repulsor` is now a D/R/C column, `flight_stabilizer` and
`suit_computer` shapeless, `advanced_arc_reactor` `PGP / DSD / DSD`, `missile_module` `GCG / MSM`).
Fabricator energy/time eased on the dearest parts (`advanced_arc_reactor` 4 000 → 2 500 energy,
160 → 120 t; `suit_computer` 1 200 → 800, 100 → 80 t; `repulsor` 800 → 600; `flight_stabilizer`
600 → 500; `missile_module` 700 → 600).

**Mark 1** (table): built from Metal Plating instead of iron ingots — same shapes. Helmet `PBP / P P`
(+ basic_circuit), chestplate `P P / PMP / PPP` (+ mechanical_parts), leggings `PCP / P P / P P`
(+ copper_wiring), boots `P P / P P`. ~11 iron for the suit (was ~22).

**Mark 2** (Fabricator, metal plating): helmet 5 plating, 1 servo, 1 targeting module, 2 Stark
circuits (Suit Computer dropped); chestplate 6 plating, 2 servos, 1 repulsor, 1 flight stabiliser, 2
circuits; leggings 6 plating, 2 servos, 1 circuit, 1 stabiliser; boots 5 plating, 1 micro thruster, 1
repulsor, 1 stabiliser, 1 servo.

**Mark III → VII** (Fabricator, `FabricatorRecipes.armorSet(suit, timeTier, costTier, signature)`),
with `e = (costTier + 1) / 2` and `S` = the mark's signature component:

| piece | inputs |
|---|---|
| helmet | (4+e) Ti-Au plate, 1 servo, 1 targeting module, 1 Stark circuit, 1 suit computer, 1 S |
| chestplate | (6+costTier) plate, 2 servo, 1 repulsor, 1 flight stabiliser, 1 advanced arc reactor, 2 Stark circuit, 2 S |
| leggings | (5+e) plate, 2 servo, 1 Stark circuit, 1 flight stabiliser, 1 S |
| boots | (4+e) plate, 1 micro thruster, 1 repulsor, 1 flight stabiliser, 1 servo, 1 S |

| mark | costTier | signature S |
|---|---|---|
| III | 0 | Stark circuit |
| 4 | 1 | servo motor |
| V | 2 | micro thruster |
| 6 | 3 | flight stabiliser |
| VII | 4 | missile module |

Duplicate inputs (S = an item the piece already lists) are folded into one input by
`FabricatorRecipes.merged` — previously the Mark III/4/6 pieces listed Stark circuits twice, which
`FabricationRecipe.matches` checked independently against the whole tray (so a tray one short still
matched).

**Raw cost per suit** (components fully expanded; "weight" = iron 1, copper 0.5, redstone 0.25, gold 2,
quartz 0.5, diamond 8, blaze powder 2, amethyst 1, ender eye 4, glowstone 1.5, gunpowder 0.5):

| mark | before | after | cut |
|---|---|---|---|
| Mark 1 | 22 iron, ~1 redstone — **22.5** | 11 iron, ~1 redstone — **11.2** | 50% |
| Mark 2 | 24 iron, 7 gold, 57 redstone, 1.5 diamond, 1 ender eye … — **78.7** | 13 iron, 2 gold, 19 redstone, 1 diamond, 0.5 ender eye … — **37.0** | 53% |
| Mark III | 56 iron, 43 gold, 61 redstone, 10.5 diamond, 2 glowstone … — **258.5** | 22 iron, 19 gold, 23 redstone, 5 diamond, 1 glowstone … — **117.1** | 55% |
| Mark 4 | same as III — **258.5** | 26 iron, 20 gold, 24 redstone, 5 diamond — **123.5** | 52% |
| Mark V | 60 iron, 40 gold, 59 redstone, 10.5 diamond — **261.3** | 28 iron, 20 gold, 22 redstone, 5 diamond — **131.2** | 50% |
| Mark 6 | same as III — **258.5** | 31 iron, 23 gold, 23 redstone, 5 diamond, 5 amethyst — **140.1** | 46% |
| Mark VII | 60 iron, 43 gold, 63 redstone, 10.5 diamond, 10 gunpowder — **268.4** | 34 iron, 25 gold, 24 redstone, 5 diamond, 5 gunpowder — **143.5** | 47% |

The biggest single cut is the chestplate (~143 → ~65-75): its Advanced Arc Reactor used to cost a
whole diamond block. Gametest `suitRawCostRisesWithTheMarkAndStaysCheap` recomputes this from the live
recipes and asserts Mark 1 ≤ 2 ≤ III ≤ 4 ≤ V ≤ 6 ≤ VII and every Fabricator suit < 160.

**Fabricator pacing:** an armour piece still costs the whole 50 000 buffer, but
`StarkFabricatorBlockEntity.SELF_RECHARGE_SECONDS` is now **150** (was 300) — 10 minutes of waiting per
suit instead of 20.

## 4. Stark Fabricator

`StarkFabricatorBlock` (BaseEntityBlock) + `StarkFabricatorBlockEntity` + `StarkFabricatorMenu` +
`StarkWorkbenchScreen`. **v0.18.11: it builds from raw materials**, see "Suits from raw materials" at the end; where the
notes below differ (nine inputs, one output, inputs consumed on completion), that section is right.

* **Access:** right-click without the Tony Stark power → **"You don't understand Stark technology."**
  and the interface does not open. `StarkFabricatorMenu.stillValid()` re-checks the power every tick,
  so it refuses a non-Tony-Stark player even if the screen were forced open.
* **Automation guard:** only a player **with the Tony Stark power within 6 blocks** can start a job, which blocks
  hopper/other automation by a non-Stark player. v0.18.11 (user: "Yes, keep crafting"): a started job goes on with nobody near while
  its chunk ticks; it loads no chunks and never catches up. Credit (`TonyStark.recordSuitPiece`) goes to who pressed Fabricate
  (saved `Starter`), away too; offline: `WorkbenchCredits` (overworld saved data) hands it over at the next join. A job without a
  name: the nearest Tony Stark in range, else whoever takes the piece out (`Unclaimed`). A chat line tells a starter who is not in range.
* **Energy (v0.17.2: removed).** The Workbench has no charge any more — no buffer, no cost, no gauge, and
  a Reactor Core / Arc Reactor is never inserted as fuel (an old save's `Energy` tag is ignored). The
  §3a / "changes 22" pacing notes below are history.
* **Fabricate button (v0.17.2).** Nothing starts by itself: a job starts only when the operator presses
  FABRICATE (`StarkFabricatorMenu.clickMenuButton`: `BUILD_BASE + suit*10 + piece` loads the blueprint +
  parts from the inventory then starts; `FABRICATE_BUTTON` starts what the grid makes; `CANCEL_BUTTON`
  stops it). `StarkFabricatorBlockEntity.tryStart` validates server-side (Tony Stark power, within 6
  blocks, nothing running, `StarkWorkbench.blocker` = recipe complete + blueprint + output room). Inputs
  are consumed on **completion** only, so Cancel, or a job whose inputs / blueprint / piece change
  mid-build (it cancels itself), loses nothing.
* **Fabrication time:** every recipe has a `timeTicks`; higher-tier = longer (servo motor 40t,
  repulsor 80t, helmet ~160t, chestplate ~240t). Progress, length and the selected piece sync via 3
  `ContainerData` ints; the desk's hologram job (suit, job item, progress, advancing, completion counter)
  via the block entity update tag. The real piece assembles on the desk and in the screen preview
  (`client/render/workbench/WorkbenchBuildFx`, per-face fly-in hooked into `SuperheroArmorRenderer`).
* **Blueprint gating ("changes 21"):** armour is only produced via the selected-piece path, which
  needs the matching mark's blueprint in the slot. Recipes are all `requiredTechLevel 0` now — the
  Blank Blueprint progression is the sole gate (previously also gated on operator tech level + blueprint tier).

## 5. Stark components

Basic (normal table): Copper Wiring, Metal Plating, Basic Circuit, Mechanical Parts.

Advanced (Stark Fabricator **or**, since "changes 22", a normal table — see §17p): Titanium-Gold
Alloy, Titanium-Gold Plate, Servo Motor, Micro Thruster, Repulsor, Flight Stabilizer, Targeting
Module, Stark Circuit, Suit Computer, Advanced Arc Reactor, Missile Module. Plus the Reactor Core
(table only). Modular Armor Controller / Nanotech Matrix are registered but recipe-less (no consumer).

## 6. Fabricator recipes

All in code — `com.projecthero.mod.ironman.fabricator.FabricatorRecipes` (call `all()` for the full
list). Categories: 13 advanced components, 4 later-mark blueprints (`mark_v/vii/42/50_blueprint`),
and 20 armour pieces (helmet/chest/legs/boots × 5 marks), tech-gated + blueprint-gated. Building a
mark's **chestplate** calls `TonyStark.markBuilt()` which advances the technology tree.

## 7. Iron Man armour restriction

`com.projecthero.mod.ironman.IronManArmor`:

* `canOperate(player)` = `TonyStark.hasPower(player)` — the single gate for every capability;
* `enforce(player)` runs every server tick: any Iron Man piece worn by a player **without** the power
  is moved back to their inventory (or dropped if full) with **"Stark armor rejects unauthorized
  user."** + a rejection sound. The item is never destroyed. Covers shift-click, right-click equip,
  inventory drag, and anything an external mod does to armour slots — the next tick undoes it;
* abilities/flight/HUD/energy all re-check `canOperate` server-side regardless, so even a force-held
  piece grants nothing;
* `wornSuitId`, `wornPieces`, `wearingFullSuit`, `hasHelmet`, `hasChestplate` support partial-armour
  logic (Mark 42).

## 8. Technology progression storage

"changes 21": the linear gate is now **build the whole previous mark's suit**, tracked in
`TonyStarkState.builtSuits` (bare suit id once complete + `suitId/piece` markers per piece; use
`TonyStark.builtSuitIds` / `hasFabricatedFullSuit`). `TonyStark.recordSuitPiece` records each piece
(Fabricator completion or `IronManArmorItem.onCraftedBy` for the Mark 1); the fourth promotes the
mark. `techLevel` (0 = Tony Stark, 1 = Mark III, 2 = Mark V, 3 = Mark VII) still advances alongside it
for the suit-up / summon gates, but no longer gates the Fabricator. Blueprints come only from stamping
a Blank Blueprint (`TonyStark.stampBlueprint`).

## 9. Suit summoning

v0.14.21: `IronManSuitCall` is the one call path (the legacy `IronManSuitSummonManager` is gone; `/ironman suit` →
`IronManSuitCall.commandCall`, `/ironman part` → `IronManSuitCall.callPiece`). Behaviour by `SummonType`:

* `FLYING_SET` — each missing piece (the **real stack**) leaves the platform / pack in an `IronManSuitPartEntity`
  courier that curves in and clamps on (`IronManSuitUpManager.receivePart(player, stack)`);
* `TRACKING_POD` (Mark VII) — an `IronManDeliveryPodEntity` carries the set, lands behind the player and fires the
  pieces out as couriers;
* `SUITCASE_ITEM` (Mark V) — no entities, the suit unfolds from the Mark V Suitcase.

`IronManSuitPartEntity` carries the real `ItemStack` (synced + saved in NBT; the type is no longer `noSave`). On owner
logout / dimension change / timeout it drops that stack, never destroys it. See §17u.

## 10. Suit-up / suit-down

`IronManSuitUpManager` — one implementation, `SuitUpType` selects the stage order + timing:
`MECHANICAL_REMOTE` (Marks 1-6 except V), `SUITCASE_MOVIE` (V), `REMOTE_AUTOMATED` (VII). (v0.14.21: the unused
`SUITCASE` / `MODULAR` / `NANOTECH` types are gone.) Equipping moves the real stacks between inventory / case and armour
slots server-side, one piece per stage tick; every viewer animates it from the synced `IronManSuitFx` attachment
(piece lock-on / release clocks, body pose, faceplate swing). Suit-down folds the suit back into the inventory (or the
Mark V Suitcase). See §17u.

## 11. Suit energy (REMOVED in v0.16.1 -- see "v0.16.1 comic rework" at the end)

`IronManEnergy` over `TonyStarkState.suitEnergy` / `suitIntegrity`, keyed by suit id. Capacity /
recharge / per-ability cost numbers come from the `IronManSuit` definition. Powers flight,
repulsors, Unibeam, missiles, HUD. At zero energy those shut down; the `ArmorMaterial` defense
remains.

The suit's own Arc Reactor tops the pool up **every tick** (`energyRecharge` is per-tick) — it is a
generator, never a battery, and never fully runs out. It does not keep up with sustained use, so a
hard fight or a long flight still drains the suit and you land / dock at a Suit Platform to recover.

| Mark | Pool | Regen | Full refill (idle) | Flight net drain | Flight time (from full) |
|---|---|---|---|---|---|
| III | 10,000 | 40 /s | ~4 min | −20 /s | ~8 min |
| V | 7,000 | 32 /s | ~4 min | −38 /s | ~3 min |
| VII | 14,000 | 52 /s | ~4.5 min | −16 /s | ~15 min |
| XLII | 15,000 | 52 /s | ~5 min | −16 /s | ~16 min |
| L | 20,000 | 68 /s | ~5 min | −8 /s | ~41 min |

Repulsor 120 · Charged Repulsor up to ~360 · Unibeam 1,500 · missile volley ~250 · each hit taken
drains `damage × 18`.

## 12. Iron Man HUD

`IronManHud` (client) — shown only with the Tony Stark power **and** a valid Iron Man helmet worn.
Removing the helmet drops the readout; without one the small suit panel (`SentryPanel`, below) shows instead.

**v0.18.11, remade in v0.18.12 -- the HUD starts up after a suit-up** (user: "watch this video and remake the iron man hud flying in please, i dont
like the way it looks right now"; the video is the Mark II test flight of the first film). `HudFlyIn`. Until v0.18.12 the HUD's parts themselves flew in,
blown up, tilted and trailed: gone. Now every real part is drawn in its own place and only uncovered; what flies is drawn for the start-up alone.
- The film (times in the clip): 0:07 dark, his eyes light; 0:07.8 a goggle-shaped line round the eyes grows past the face; 0:08.5 pieces rush in from
  all sides and make a segmented dial round one eye, turning; 0:09.5 a large arc sweeps round; 0:10 empty frames, then what is in them; 0:10.5 a row
  of little dials along the bottom; 0:11 scales at the sides; from inside (0:12.5) a ring larger than the screen shrinks onto what he looks at.
- Order here (seconds): dark 0, goggle line .08, the view opens inside it .32-.75, rings .72, rim .95, side scales 1.05, heading strip 1.35, frames
  1.3 / 1.5 (landed .6 later), figure 1.9, bars 2.1 + .12 each (filling, numbers counting up), keys 2.2 + .08 each, parts / notes 2.4, the rings fold
  into the reticle 2.3-2.75, pills 2.45, meters and target card 2.6, scales gone 2.65-3.1; over at 3.3. The view is darker (55%) until 1.5, clear at 2.4. `scratchpad/v01812/iron_hud/preview.js` draws all of this outside the game with the same numbers: change both.
- `lids` (black, goggle line, the dimming; first person only), `stage` (rings, scales; the Mark I has only rings), `panel` (the perspective frames of the
  figure, the bars and the keys, with the bars' backing) exist only while it plays, but the frames' lines stay as borders, calmer (`BORDERS` 0.75, user; 0 = none). `piece(g, kind, i, box, atOnce, draw)` uncovers what `draw` draws, by kind
  (`Way`), and just runs it when nothing plays. **A new part of the HUD goes through `piece`**; the box must hold all of it (WIPE cuts at the box), and
  whoever sets the draw colour sets its alpha to `HudFlyIn.alpha()`.
- The same suit on again within a minute of its display being on (`AGAIN`) runs the same thing 2.6 times as fast: 1.3 s (`QUICK`).
- When: `sense` arms it while no helmet is on, a suit-up has the helmet dark, or another Mark's helmet comes on; `tick` starts it when the helmet
  is shut, sealed and lit (at most 80 ticks later). Never on H, a relog, a respawn or a change of dimension (40 ticks of grace for a new body), nor
  for the suit left on under a Hulkbuster that comes off. In a Gantry or attache film `IronManFilmVisor` holds its dark plate until it takes over.
- Warnings (integrity under 35%, brownout, overheated, overload, the altitude line) are there at once; 0 integrity stops it.

**v0.18.12 -- suits somebody else wears** (user: remove the old "Iron Man: Mk VIII, 100%" line): in a suit only the list by the keys shows them
(`HudSuits`: a player wears it, same dimension), without a helmet only the suit panel below (one suit, a pet too). A suit on a pet, and a worn
suit's integrity, no longer show on the HUD while you wear a helmet; the Armour menu has both.

**v0.18.11 -- the suit panel** (`SentryPanel`; user: "maybe just acronyms and percentages", then picked "One line" of three): top right,
as wide as what is in it, 13 high, no bars: the suit's face, `DEF` (or the wearer's name), `I 100%`, `P 100%`, `H` while H does something, on a
dark plate over a thin line: cyan its mode, orange defending itself or no way in, red not powered, green worn. Values amber under 60%, red under
30%. P only for a suit that runs on it while it stands (the Sentry Age and later) or one somebody wears. A second small line only for NO WAY IN,
OUT OF POWER (CHARGING), BROKEN: NEEDS IRON, DESTROYED, POWERED DOWN, the Mk XII's cloak and Shift+H for a lent suit; a parked Hulkbuster's little body only with a part broken.
No suit standing but one H can bring: its face and H (`IRON_MAN_H_SUIT`, `IronManSuitCall.nextSuit`; a plain helmet when H opens the list).
- `SuitFace`: the real helmet from the front, drawn once into a picture (`HudDoll.picture`), cut out, averaged to the exact screen pixels, kept.

**v0.17.7 -- concept "A · JARVIS visor (movie look)"** (the user's pick; current layout). Code: `IronManHud` (data, rows,
pills, key column) + `IronManVisorHud` (drawing) + `IronManUiLayout.VISOR_*` (numbers).

* **Visor** (faceplate closed, Mark II and up; `IronManVisorHud.visorArcs`): curved dark edges top and bottom, since v0.18.11 one
  even dark up to the rim (25% in the middle, 75% in the corners; Cyborg keeps the old fade) (2 px at the
  middle, ~1/7 of the screen in the corners, so the hotbar stays clear) with a faint cyan rim, thin cyan side arcs bowing in
  at mid-height. Rims blink red while the suit is offline. Mark I keeps its heavier amber eye-slit band (`retroVisor`).
* **Telemetry strip** (`telemetry`): ALT, heading (`HDG 274° W`) and SPD laid along a shallow arc across the top centre,
  a thin cyan arc under them with a gold centre notch; the clock and X / Z are added on the outside only when the strip
  still fits `visorArcMaxWidth` (min(320, screen - 2 x 108)). With boss bars on screen it drops under them
  (`visorArcTop` = 19 x bars + 2). Not on Mark I.
* **Reticle** (`reticle`): four short faint arcs round the crosshair + two side ticks. Target card (`IronManTargetScanner`)
  unchanged beside the crosshair, its health bar now a Meter boss bar.
* **Top-left block** (`topLeft`, from `HUD_X/HUD_Y` = 6,6; gone with the faceplate open since v0.18.12): a 36 x 54 holographic frame
  (scanlines, a slow sweep, floor ring, corner brackets) holding a **live paper doll** of the player (the inventory-screen
  entity render, turned 28 degrees, fixed 1.8-block frame so crouch / flight poses don't zoom; the Hulkbuster is drawn as
  its own body via `HulkbusterDisplay.preview`). Beside it: the suit's mark **bold** + its comic name dim ("**Mk VII**
  Silver Centurion", the comic name ellipsized / dropped first), then the **Meter** rows `[bar] Integrity (82%)` and
  `[bar] Reactor (64%)`: one bar length for both, up to 124 px (`VISOR_BAR_MAX`), at least 48 on one line, otherwise
  (narrow screen / boss bar) the words go under the bar. Integrity cyan, amber under 60%, red under 30% (its value blinks
  pale red under 35%); reactor gold (orange LOW POWER, blinking red BROWNOUT). Mark I: amber. Hulkbuster: a `Parts  HD TR
  LA RA LL RL` line, each in its own health colour (broken: blinking red, struck through). Then a dim notes line (Hull x/y,
  Power x/y, abs %, +regen / GANTRY / BOOST drain, at most two lines).
* **Status pills** under the block (dark wash, coloured left edge, flowed with `flowChips`): CRITICAL, BROWNOUT / LOW POWER,
  VISOR OPEN, HIGHLIGHT ON/OFF (+ Mark I timer), SCAN, the wheel binding, BLADES, MISSILES xN ready, PHOENIX mm:ss.
* **Width rules**: the rows stop at screen/2 - 12 (no boss bar) or clear of the boss bars (screen/2 - 95) and the dropped
  telemetry strip; the name line also stops short of the telemetry strip (its backing is stepped: narrow name line, wide
  rows from `VISOR_ROWS_TOP` = 17 px down, under the strip's arc). The strip adds heading, then ALT + SPD, then clock + X / Z
  only while it stays clear of the name (no boss) or the one-line rows (boss). On a screen too narrow for the block beside a
  boss bar (e.g. 320 x 240) the block moves under the boss bars and the strip is left off. Everything else wraps / ellipsizes.
  Screenshots: `docs/screenshots/v0177/ironman_hud/` (harness `scratchpad/IronManHudHarness.v0177.java.txt`).
* **Bottom-right key column** unchanged in place (`VanillaHud.Stack`): the six keys, then every contextual bar as a Meter
  with its words after it (`Stack.meterAfter`, one bar length 40-72 px for the column): Air, Heat, Sink, Flight, Overload /
  Laser, Missiles (reload). INTEGRITY / REACTOR, the suit name and the tags moved top-left. The altitude warning and the
  Left-Alt move list stay. `VanillaHud.secondaryOwnsHud()` still returns first.

**v0.14.21 helmet-HUD redesign** (history -- superseded by the v0.17.3 column and the v0.17.7 visor above):

* **Visor** — while the faceplate is *closed* (`IRON_MAN_FACEPLATE_OPEN` false): a faint edge vignette,
  thin cyan corner brackets (blink red while offline) and two tiny reticle ticks. Faceplate open = no
  frame + a VISOR OPEN chip.
* **Top-left block** (`IronManUiLayout.HUD_X/HUD_Y` = 6,6, 150 px wide): suit name (bold) + small
  `ALT / SPD` right-aligned; **EN** and **INT** Gauge bars (label + exact values on the line above a 3 px
  bar) — values keep the house format `76,67% (7667 / 10000)` (`IronManUiLayout.pct/amount`, comma
  decimals); one dim clock / day / X Z line; then *contextual* Gauges only while relevant: AIR (tank not
  full), HEAT (> 0.5), FLIGHT burst, OVERLOADED SYSTEMS / Wrist Laser timer, MISSILES reload; the Mark II
  ceiling warning / SYSTEMS FROZEN, a blinking **SUIT CRITICAL** banner (< 35%) and the wrapped SUIT
  OFFLINE line.
* **Status chips** (flow-wrapped inside the block, `IronManUiLayout.flowChips`): mob highlight ON/OFF,
  entity SCAN range (Mark VII), weapon-wheel binding (`X: …`), BLADES, MISSILES xN (ready), VISOR OPEN,
  PHOENIX mm:ss.
* **Ability strip** (`IronManUiLayout.abilityStrip`): six 26×22 slots R G X Z V C centred above the hotbar
  (bottom edge 52 px above the screen bottom, clear of hotbar / XP / hearts / armour). Each reads the worn
  suit's `abilityInSlot()`: an item icon per ability (`IronManHud.icon`), the bound key, a cooldown sweep
  (dark cover shrinking from the top; total = the remaining time the first time a new ready-at was seen)
  + whole seconds. Gold rim = active toggle (highlight, blades, flight burst); gold corner notch = the
  Mark VII weapon-wheel slot (shows the bound ability's icon); red tint = systems offline. **Hold Left Alt**
  to list the slot names above the strip.
* Target name + distance sits just under the crosshair (full HUD, visor closed). The dead
  `drawReticle` (needed TARGETING_MODE, which no suit binds any more) is gone.
* **Mark I** keeps its stripped-down retro HUD (`minimalHud`): amber palette, ten-cell segmented bars, a
  heavier eye-slit visor band, no telemetry / chips except its mob-highlight timer, plus the flamethrower HEAT.

Shared drawing kit: `client/gui/IronManGui` (palette, Slab / Gauge / Hairline bars, panels with corner
brackets, chips, ring sectors, `StarkButton`, rotating 3D suit preview on a client-only invisible armour
stand). All layout numbers are in the common `ironman/ui/IronManUiLayout` so `IronManUiV01421GameTests`
can prove every string and card fits a 320×240 scaled screen (GUI scale 4).

## 12b. Iron Man screens (v0.14.21 redesign)

| Screen | Layout |
|---|---|
| **Call Armour** `IronManSuitCallScreen` | Scrollable grid of 150×72 cards (2 columns at 320 wide). Card = rotating 3D preview of the mark, name, CHARGE / INTEGRITY Slab bars with the exact values inside and % on the label line, location (in your pack / platform N m away / on its way). Built suits the server did not list are shown greyed ("out of reach here") and cannot be picked. Mouse wheel scrolls, arrows move focus, Enter / Space calls, Esc cancels. Same `IronManCallSuitPayload`. |
| **Suit Platform** `IronManSuitPlatformScreen` | Textured 176×202 panel (`textures/gui/iron_man_suit_platform.png`). Left: holo well with the stored suit turning in 3D. Stored mark name over the four armour slots (empty ones show the vanilla armour silhouettes); RES plate (exact reserve, hover for x / 50000). Full-width CHARGE and INTEGRITY Slabs with exact values; styled Deploy (gold) / Retrieve buttons. Slot coordinates unchanged. |
| **Stark Fabricator** `StarkFabricatorScreen` | Textured 200×236 panel (`textures/gui/stark_fabricator.png`, replaces the unused 176×186 placeholder; the old 248 px panel overflowed a 240 px GUI-scale-4 screen, so the player inventory moved up: `StarkFabricatorMenu` rows y 156, hotbar y 214). Vertical energy gauge (gradient, lit top edge), progress arrow + full-width bar with a travelling glow, one status line (Fabricating n% / Ready / Not enough energy / Components missing / Idle) + exact energy. Real piece tabs (44×18 hit areas showing the suit's own piece icon; the name is in the tooltip and the checklist header). Checklist box: each input of the selected piece as a small icon + green ✓ count or red have/need (hover for the item name). View more modal restyled (bracket panel, ✓/✗ per component, still scrollable, Esc closes). Empty blueprint / output slots have tooltips. |
| **Blank Blueprint** `BlankBlueprintScreen` | Progression track Mark I → Mark VII: helmet-icon nodes on one line, lit up to the last unlocked mark, labels alternating above / below. Unlocked = click to stamp; locked = greyed + padlock, tooltip "… build the whole Mark X first". Arrows + Enter work. Same payloads. |
| **Mark VII weapon wheel** `IronManWeaponWheelScreen` | Six real ring wedges (triangle-fan sectors), hover lifts + brightens, bound option gold rim, an item icon per wedge (+ BOUND / glow ON-OFF), centre disc reads the hovered (else bound) option's name + a one-line description. Hit-test `IronManUiLayout.wheelSector` keeps the "changes 17" half-sector offset. |

Lang: `scratchpad/lang_v01421_ironman_ui.js`. Textures: `scratchpad/gen_v01421_ironman_gui.js`
(hand-rolled PNG via `scratchpad/pnglib.js`).

Notes from the in-client check (`scratchpad/IronManUiDebugHarness.v01421.java.txt`, GUI scale 4 at
1280×960 and GUI scale 2; harness removed from the source tree afterwards):

* The HUD text block is drawn in two passes (measure, then a soft dark backdrop + the text) — without
  the backdrop the dim labels vanished against a bright sky.
* The ability strip sits where vanilla shows the held-item name for ~2 s after a hotbar switch and, while
  chat is fresh, under the chat box — both are vanilla overlays and only transient.
* Found and fixed while testing: `FabricatorRecipes.all()` built its shared list lazily from whichever
  thread asked first; the integrated server and the Fabricator screen racing on it crashed the client
  with a `ConcurrentModificationException`. It is now built once under a lock and published read-only.
* Mark IV / VI / II nodes and cards use each suit's own item icons; empty Suit Platform slots show the
  vanilla armour silhouettes (block-atlas sprites).

## 13. Abilities (stale -- see "v0.16.1 comic rework")

Router priority (`AbilityRouter`): **Thor → Iron Man → experimental power**. Iron Man takes the six
universal slots when `TonyStark.hasPower && wearing an Iron Man suit`. The ability that fires is
`activeSuit + slot -> ability id` from the suit definition, so each mark can have its own layout.

Default Mark set (all five marks, tuned per suit):

| Slot | Key | Ability |
|---|---|---|
| 1 | R | Repulsor Blast — tap for a raycast shot; **hold ≥ 2 s then release** for a Charged Repulsor (1.6× dmg, 2.5× energy, breaks ~3 blocks in a line only when shot *at* a block, nothing when shot at a mob) |
| 2 | G | Repulsor Barrier — hold to keep a frontal shield up (absorbs ~80% of damage + deflects projectiles), drains energy while held, release for a 6 s cooldown |
| 3 | X | Micro-Missiles — homing volley at nearby hostiles |
| 4 | Z | Unibeam — Arc Reactor chest beam, 5 s channel, heavy damage, light block-break (Laser-Vision-ultimate style: ≤1 soft block / ~0.5 s), reduced particles, **30 s cd** |
| 5 | V | Targeting Mode — highlights nearby hostiles, HUD assist, **2 s cd** |
| 6 | C | Suit Toggle — suit-down when worn; **Call Armour picker** when unarmoured |

The helmet also passively highlights nearby hostiles (client-only outline) whenever the worn suit has energy.

**Flight:** double-tap jump in the air while wearing a suit with boots (mirrors Thor). **Sneak +**
double-tap jump on the ground with the power but no suit worn → summon your most-developed suit (the
sneak is "changes 22": without it, two ordinary jumps inside 7 ticks called your armour in).
Double-tap jump in the air wearing a bare **Repulsor** in the boots slot flies at half the Mark 2's
speed — no suit and no Tony Stark power needed ("changes 22").

## 13b. v0.14.27 — Mark 1 / Mark 2 kits, Mark III stats, shared moves

All numbers are `IronManSuit` builder data (`IronManSuits`), so the spec sheet (`IronManSuitInfoScreen`) reads them.

**Defence.** *(v0.15.3: `integritySplit` is gone -- every hit lands in full and the suit loses 75% of the damage taken as
integrity; see "v0.15.3" at the end.)* ~~`integritySplit(0.5f)`: while integrity holds it absorbs 50% of every hit and the
wearer takes the other 50% (`IronManDamage.mitigateSplit`); with integrity at 0 the wearer takes the whole hit.~~
`arrowFireImmune()`: arrows (`AbstractArrow` direct entity) and anything tagged `is_fire` (fire, lava, magma…) do
nothing — no health, no integrity. All three are diamond-level armour (`IronManArmorMaterials`).
Resistance I now comes from the **chestplate** alone (powered), not the full suit (`IronManPassives`).

| | Mark 1 | Mark 2 | Mark III |
|---|---|---|---|
| Energy / regen | 500 / 2 per s (halved during the flight burst) | 1250 / 3 per s | 2000 / 5 per s |
| Integrity | 750 | 1000 | 1000 |
| Resistance I (chestplate) | – | yes | yes |
| Melee bonus | +6 | +6 | +7 |
| Underwater | can't breathe | can't breathe (air tank removed) | breathes (`waterBreathing()`) |
| Auto-feed | no (`noAutoFeed()`) | no | yes |
| Targeting (lock-on / auto-aim) | – | yes (`targeting()`) | yes |

**Mark 1 kit.**
* **R Strong Punch** — 15 dmg, 10 energy, 1 s cd.
* **G Flamethrower** — 8 dmg/s + burning, 6 energy/s; heat +5/s to a 100 ceiling; after 3 s idle the heat seeps away at
  5/s (`flamethrowerTuning(100, 5, 5, 60, 6, 8)`).
* **X Flight Burst** — 20 s, 50 energy on activation, no per-second drain; flies at 8 blocks/s, no sprint flight
  (`flightCruise(8)`, `noSprintFlight()`); can't sink below 0.5 blocks over the ground (`hoverFloor(0.5)`, enforced in
  the client's `DirectionalFlight` via `DirectionalFlightModel.hoverFloorY`); remaining seconds drawn on the X key box;
  **X again switches it off**; energy regen is halved while it runs. **Shift+X** throws the wearer far along the look
  (50 energy) and switches the burst on 3 s later (`flight_burst_pending_at` timer in `abilityReadyAt`).
* **Z Rocket** — 30 dmg, 100 energy, 10 s cd. **V** Mob Highlight (10 energy, 20 s). **C** store suit.

**Mark 2 kit.**
* **R Repulsor** — tap: 1 s spin-up then 10 dmg, 10 energy, 1 s cd. Hold 1 s + release: Charged, 18 dmg, 50 energy, 3 s
  cd. **Shift+R**: repulsor dash (15 dmg, 50 energy, 8 s cd).
* **G Sonic Clap** — 15 dmg, 50 energy, 8 s cd. **Z Unibeam** — 6 s, 20 per damage tick, 300 energy, 20 s cd.
* **X Flares** — 10 s cd. **Shift+X** on the ground lights the looked-at block like flint and steel (1 energy); while
  flying it gives a 30 s supersonic boost (50 energy). **V** Mob Highlight (same as Mark 1). **C** store suit.

**Mark III R** — tap 15 dmg / 10 energy / 1 s cd (no spin-up); hold 1 s: 20 dmg / 50 energy / 3 s cd; Shift+R dash
(20 dmg, 50 energy, 8 s cd). Its other slots are Mark III's own kit.

**Shared moves** (`com.projecthero.mod.ironman.ability`, each checks the chestplate, its own cooldown and energy):
* `IronManDash.start(player, damage, energyCost, cooldownTicks)` — 10 blocks over 10 ticks along the look; every
  enemy within 4 blocks of the path is hit once, with a repulsor beam to it. Pose `IronManAbilityFx.DASH`.
* `IronManSonicClap.fire(player, damage, energyCost, cooldownTicks)` — 12-block, 60° cone, damage + knockback, sonic
  boom particles + expanding rings. Pose `IronManAbilityFx.SONIC_CLAP`.
* `IronManFlares.fire(player, advanced, cooldownTicks)` — 25 energy; hostiles within 8 blocks in front get Blindness +
  Slowness IV for 8 s. `advanced`: a homing flare flies to each (max 8), knocks it back, sets it alight for 3 s and burns
  it for 5 every 0.5 s for those 3 s.
* `IronManFlares.supersonicBoost(player, durationTicks, energyCost)` — double flight speed (cruise, climb and ceiling)
  for the duration; the timer is `<suit>/supersonic_boost` in the synced `abilityReadyAt` map, read by the client's
  `DirectionalFlight`.
Dash and homing-flare/burn state is static server state cleared in `ServerStateReset`.

**Mob highlight** stays strictly per-viewer: `EntityGlowMixin` decides each outline from the *viewing* client's own
`TonyStarkState`; no server `GLOWING` effect is ever applied, so nobody else sees it.

### Target filter and "no helmet, no display" (v0.18.12, user)

* `IronManTargetFilter` is the one answer to "whom does a WORN suit go for": outline (`IronManHighlight.outlines`), lock-on
  (`IronManTargeting`) and every weapon that picks its own target (`picks` / `around`; missiles that seek in flight need
  `IronManMissileEntity.withFilter()`). New seeking weapons of a worn suit must use it. Sentries, drones, traps, domes, flares and the
  JARVIS scan stay on `HeroTargets.isHostile`.
* The choice is per player, saved (`IRON_MAN_TARGET_FILTER`, an int: preset + custom ticks << 3) and told to its owner only.
* Kinds: friend (never), fight (always, except Off), hostile (+ bosses, + whoever hunts you or your squad), neutral, animal, villager,
  player. The client guesses from the type (`guess`); the server sends the wearer alone every exception (`IronManTargetKindsPayload`,
  checked every 10 ticks). Players are always an exception, so a squad mate never flashes up; invisible and cloaked ones are not sent.
* A harmable creature right under the crosshair that the filter leaves out means NO lock, so a shot goes where it is aimed.
* `IronManHighlight.decision` is `true` or `null`, never `false`: it can't take another power's outline away.
* Changing it: `IronManTargetingClient` (wheel + scroll, Left Alt + scroll, unbound key), `IronManTargetingScreen` (from the I page,
  the Armour menu and the Stark Gear screen; `TargetingButton` is the control in the last two: click = next preset, second button = the page).
* The display needs a helmet in front of the eyes: `IronManFaceplate.displayUp` (either side) and `HudFlyIn.up` (client: also shut, lit and
  not starting up). HUD, outlines, private marks, brackets and lock-on all ask these. `OPEN_FACEPLATE_HIDES_DISPLAY` is the switch for an
  open faceplate; a folded-away helmet always counts as none. Coming back runs the quick start-up. This replaces the flickering HUD of a
  Hulkbuster without its head.

Tests: `IronManV01427Mark12GameTests`.

## 14. Suit definitions (stale -- see "v0.16.1 comic rework")

`com.projecthero.mod.ironman.suit.IronManSuits`: `MARK_III`, `MARK_V`, `MARK_VII`, `MARK_42`,
`MARK_50`. Each `IronManSuit` carries id, tech level, mark number, energy capacity/recharge/flight
cost, flight speed/accel, repulsor & Unibeam & missile numbers, the 6 ability ids, `SuitUpType`,
`SummonType`, required blueprint. Adding Mark I/II/IV/VI/VIII/Hulkbuster/War Machine/… later is one
new `IronManSuits` entry + a recipe set.

## 15. Suit Platform

`IronManSuitPlatformBlock` + BE: right-click with an Iron Man piece to store it; right-click empty-handed (Tony
Stark) to open the GUI and DEPLOY the stored suit onto you; sneak-right-click to retrieve your worn suit back onto the
platform. v0.14.21: deploy and retrieve are animated, server-timed sequences (§17u). **v0.15.1: Deploy is the 8 s
robotic-arm suit-up** (see "Suit Platform robotic arms" below); **v0.15.3: Retrieve is the same arms sequence played
backwards** (8 s, helmet first; see "v0.15.3").
`IronManSuitPlatformBlock` + BE + `IronManSuitPlatformMenu` / `IronManSuitPlatformScreen`: right-click
opens the platform screen (four armour slots, charge / integrity / reserve readouts, Deploy and Retrieve
buttons — see §12b for the v0.14.21 layout); the block renderer shows the stored suit turning on the pad.
Deploy puts the stored suit on you; Retrieve pulls your worn suit back onto the platform. The platform
recharges / repairs the stored suit from its own reserve (Reactor Cores + trickle, max 50,000).

## 15b. Stark Sorting Station (v0.14.16, Tidy v0.14.20, repack / supplies v0.14.21)

`com.projecthero.mod.ironman.sorter`: a 54-slot station block + the Sorter Bot (non-Mob flying GeckoLib entity,
never saved). Containers = every chest / trapped chest / barrel within 10 blocks (a double chest is one target).
`SortPlan` decides what each container holds (1-3 containers: 4 coarse groups; 4+: up to 13 fine categories; a
chest keeps the theme it mostly already has). Items in transit always belong to the station BE (`carried`), so a
lost/unloaded bot or a broken station never loses or duplicates anything. The screen has two buttons (vanilla
`clickMenuButton` ids):

| Button | Id | What it does |
|---|---|---|
| **Sort** | 0 | Empties the station: files its stacks into the containers (up to 3 stacks a trip, station -> chest -> station), only ever into the stack's own category's containers (v0.14.21: no "anywhere with room" fallback). A full category adopts a spare container, else gets a chest placed from the supply; otherwise the stack stays in the station and the chest shortfall is reported. When the station is done the bot runs the same chest-to-chest pass as Tidy (`beginFinishingPass`) with the Sort's plan, so a Sort leaves the room tidy. |
| **Tidy** | 1 | Re-sorts the containers themselves (for jumbled chests). The plan is built from the containers' current contents only; every stack in a container that is not one of its category's containers is carried chest -> chest (up to 4 stacks a trip, no trip home in between) to one that is, the identical item's chest first. Split stacks are merged in every chest the bot opens, plus one compact-only visit to any other chest with split stacks. The station's own store is untouched. |

Tidy rules: only ever moves a stack to one of its **own** category's containers (no "anywhere with room" fallback);
if those are full, or its category has no container, it stays put and the end report counts it ("N stacks stayed
put"). The pickup is simulated against the destination first, so a full destination leaves the items in the source
chest. A destination broken mid-trip -> the load goes home into the station (dropped on top if the station is full).
Only one job at a time: Tidy during a Sort (or Sort during a Tidy) just reports the running job. Nothing to do ->
"The chests are already tidy." (bot not launched); only full destinations -> "N stacks are in the wrong chest, but
their category's chests are full". A trip cap (2 x stacks + 2 x containers + 16) ends the job if players keep
reshuffling chests while it runs. GameTests: `StarkSorterGameTests` (`sorterTidy*`).

### v0.14.21: repack, strict homes, spares, signs and chests

- **Repack** (`Stash.repack`): every container the bot opens (pickup, deposit, or a "service" visit) is rewritten:
  partial stacks of the identical item (`isSameItemSameComponents`) merged, everything moved to the front with no
  gaps, then a stable sort -- stacks that belong in that container first, then `SortCategory` ordinal, then
  registry id, then fullest first (`SortPlan.orderFor` / `Stash.ORDER`). A packed container repacks to itself,
  so Tidy is idempotent. `Stash.Sim` simulates against the repacked layout and deposits repack before inserting.
- **Weights** are packed slots per category (merged per distinct item), invariant under moving/merging stacks, so
  re-planning the same items always merges buckets the same way.
- **Assignment**: each bucket first gets the container holding the most of it (`hits`, then share). A leftover
  container only joins a bucket whose items need more slots than its containers have (majority bucket, then last
  designation, then biggest shortfall); otherwise it is a **spare** (`SortPlan.spares`): its contents are carried
  home and it is adopted (`adoptSpare`) by the first category that fills up. So a chest holding one lone stack of
  iron is consolidated into the Ores chest, while a genuine overflow chest keeps its share.
- **Designations** (container key -> categories) are saved in the station NBT when a job ends and passed to the next
  `SortPlan.build` as hints: they decide which *empty* container a bucket gets, so emptied chests keep their job.
- **Supply**: 6 slots (`SUPPLY_SLOTS`) beside the store -- 3 for signs (`#minecraft:signs` with a wall-sign block;
  no hanging signs), 3 for chests (`minecraft:chest`). Saved under `Supply`, dropped when the station breaks,
  shift-click routes signs/chests there first.
- **Labels** (`SorterSupply`): a waxed wall sign, front text `[Stark]` + the bucket's short sign names
  (`sort_category.*.sign` / `sort_group.*.sign`, max 3 lines, "+N more"). Placed in an air block on the
  container's front, then outer sides, then back (`canSurvive` checked); one per double chest. A chest with any
  wall sign attached (or a standing sign on top) counts as labelled; only signs whose first line is `[Stark]` are
  re-written (category changed, or "Spare"). Player signs are never touched.
- **New chests** (`SorterSupply.chestSpot`): air, within 10 blocks and the scan filter, solid ground (or on top of
  a container), nothing solid above (lid), not in front of a container or the station, not the dock. Preference:
  continuing the row of the category's own chests, any managed row, on top of a container, beside the station
  (also used when Sort finds no containers at all). Always a single chest facing like its neighbour.
- **Needs** (`computeNeeds` / `refreshNeeds`): chests = overflow slots (station stacks + misplaced stacks
  simulated into their homes) minus spare free slots, /27; signs = unlabelled non-spare containers with a free face
  + needed chests; plus containers with no free face. Recomputed on menu open, when the store/supply changes and
  every 40 ticks while viewed; synced in data slots 5-9; shown in the supply column ("Add 3 signs") and sent in
  chat on every button press and at the end of a job.
- GameTests: `sorterTidyRepacksAGappyChest` (the user's screenshot), `sorterRepackIsStableAndConserves`,
  `sorterTidyConsolidatesALoneStack`, `sorterOverflowChestIsAllowed`, `sorterNeverFilesIntoAnotherCategorysChest`,
  `sorterTidyIsIdempotent`, `sorterSortThenTidyIsStable`, `sorterLabelsChestsWithSigns`,
  `sorterReportsMissingSigns`, `sorterPlacesAChestFromTheSupply`, `sorterPlacesAFirstChestBesideTheStation`.

### v0.18.7: Search and fetch

- **Search tab** (title row, `SortingStationLayout.searchTab`): swaps the store for a search view drawn over the same
  area -- a search box, the **1 / 16 / Stack** amount toggles, and a 9 x 5 result grid (mouse-wheel scroll, thin
  scrollbar in the gap before the divider). The store slots are `SortingStationMenu.StoreSlot`s whose `isActive()` is
  false while the view is open (client-only flag), so they are neither drawn nor clickable. The supply column's needs
  area shows the **fetch queue** and the last fetch note instead; the band status reads "Fetching Iron Ingot x16...".
- **Index** (`SorterIndex.build`, server only): every item in the `SortPlan.scan` containers (same 10-block set the
  bot sorts into) grouped by item + components, with chest total, station total ("In station") and up to 6 spots
  (station first, then biggest piles; a container's custom name if it has one, else Chest / Double chest / Barrel +
  coordinates; "+N more"). Capped at 1500 items. `SortPlan.scan` now skips positions in unloaded chunks and the index
  skips a double chest with an unloaded half, so it never loads a chunk. Cached for 10 ticks per station.
- **Packets** (`SorterNet`): `SyncPayload` S2C (index + queue + note), `RequestPayload` C2S (on screen open, on
  switching to Search, every 5 s while searching), `FetchPayload` C2S (item prototype + mode 0-3). The server
  checks the player's open menu is this station's and `stillValid` (`SorterNet.stationFor`) and the mode is in range;
  the client never reads a chest. Pushed to every viewer when the queue changes or a load lands.
- **Matching** (client): case-insensitive substring of the display name; `@word` = mod id or mod name, `#word` = any
  item tag id containing it. Words combine (AND).
- **Fetch** (`SortingStationBlockEntity.enqueueFetch`): click = the toggle's amount (default a stack), Shift-click =
  all. The amount is capped at what the chests hold when queued. One queue per station, max 8 jobs
  (`MAX_FETCH_QUEUE`). Idle station -> a **fetch-only job** (`fetchOnly`) launches the bot; during a Sort or Tidy the
  bot checks the queue first at every `FETCH` phase, so a fetch cuts in between trips. A Sort/Tidy press during a
  fetch-only job is refused ("busy fetching"); a fetch queued while a job is wrapping up gets its own trip from
  `finish()`.
- **Bot**: `FETCH` -> `GRAB_LEG` (to the nearest container holding the item) -> `GRAB` (lid opens, `collectFetch`
  moves up to the remaining amount, at most 4 stacks and never more than `roomFor` the station can take, chest ->
  `carried`) -> `HOMEBOUND` (`deliverFetch`: `carried` -> `items`) -> `FETCH` ... several chests in turn for "all".
  Same custody as sorting: nothing is copied; a lost bot's `carried` goes into the station (where it was headed);
  breaking the station drops `carried`. Fetched slots are marked (`fetchedSlots`) so a Sort running alongside never
  files them back; the marks clear when the job ends (a later Sort does file them, as it empties the station).
- **Station full**: only what fits is fetched; the job ends with "Station full: fetched 23 of 64 Iron Ingot."
  (chat). Item gone from the chests meanwhile -> "Only found N of M". Success -> "Fetched 16 Iron Ingot." on the
  action bar. Fetch jobs are not saved (like sort jobs); a reload returns anything in transit to the station.
- GameTests: `sorterSearchCountsAcrossTwoChests`, `sorterFetchSixteenMovesExactlySixteen`,
  `sorterFetchAllEmptiesBothChests`, `sorterFetchIntoAFullStationIsPartial`, `sorterFetchReturnsCargoWhenTheBotIsLost`,
  `sorterFetchedGoodsSurviveARunningSort`; layout `sortingStationSearchViewFits`.
- **Iron Man suits** use the same queue for their errands (v0.18.11, `SentryFetch`, 15's FETCH); tests in `IronManSorterFetchGameTests`.
## 15c. Block models: Fabricator + Suit Platform (v0.14.21)

All assets come from `scratchpad/gen_v01421_ironman_blocks.js` (re-run it after any change; with a directory argument
it also renders orthographic previews). Models are authored in block pixels with the **front on the north side**;
both blocks now have a `facing` blockstate (front faces the player who placed it) and model-matched, facing-rotated
hit boxes (`IronManBlockShapes`). Old placed blocks load as `facing=north`.

* **Stark Fabricator** — hybrid. The static workbench is a JSON model (`models/block/stark_fabricator.json`, one 64x64
  atlas `textures/block/stark_fabricator.png`, also the particle texture): gunmetal cabinet with panel seams, a red
  Stark plate with an arc-reactor eye on the front, red/gold side bands, a cyan light strip under the gold-edged
  worktop, a dark-glass work plate, a parts tray, an arm turret, and a rear gantry with a tilted display. On top, a
  **GeckoLib rig** (`StarkFabricatorBlockEntity` is a `GeoBlockEntity`, client `StarkFabricatorRenderer`;
  `geo/stark_fabricator.geo.json`, `animations/stark_fabricator.animation.json`,
  `textures/machine/stark_fabricator_rig.png` + `_glowmask`) draws the red/gold robotic welding arm, a holographic
  Iron Man helmet with scan rings over the plate, and emissive overlays for the light strips and display.
  * `working` blockstate: set by the server while a fabrication is in progress (10-tick linger so queued pieces do
    not flicker). Idle = arm parked over the tray, slow hologram; working = arm swings over the plate and welds in
    strokes (IK-solved in the generator), hologram spins, scan ring sweeps, a pulse runs along the front strip,
    electric sparks at the emitter (`animateTick`), light level 7 -> 10.
  * The item model is a separate JSON (`models/item/stark_fabricator.json`) = the body plus the arm in its parked
    pose, so the inventory icon shows the arm too.
* **Iron Man Suit Platform** — JSON only (`textures/block/iron_man_suit_platform.png`): an octagonal floor plate (pixel
  octagon) with a cyan light ring and core on a gold-trimmed base, and a 1.75-block rear gantry (posts with cyan
  inner strips, a light-striped back spine with a Stark crest, shoulder clamps, a red/gold header with an overhead
  lift emitter). The racked suit stands at `IronManSuitPlatformRenderer.DISPLAY_Y_OFFSET` (0.2 blocks, clear of the
  plate); the generator's `SUIT_Y_OFFSET` must match. The hit box is the plate + the gantry's lower block; the gantry
  above one block high is visual only.

## 16. Commands (op 2)

```
/ironman power grant|revoke [player]
/ironman tech <0-3> [player]                                 # v0.14.21: 3 = Mark VII, the highest any suit needs
/ironman energy <suitId> <amount> [player]
/ironman suit <suitId> [player]                              # put a suit on through the real call / suit-up path
/ironman part <suitId> <helmet|chestplate|leggings|boots>    # fly one piece in (pack, else nearest loaded platform)
/ironman status [player]
```

## 17. Creative mode

All Iron Man items are in the existing **Superheroes** creative tab (Arc Reactor, Stark Fabricator,
Suit Platform, Reactor Core, Mark V Suitcase, blueprints, all components, all 5 marks × 4 pieces).
Grabbing armour from creative does **not** grant Tony Stark — use `/ironman power grant`.

## Calling / recalling a suit — the exact steps

**Requirements:** the Tony Stark power, and the suit's four pieces existing somewhere you can reach —
your inventory, or an Iron Man Suit Platform within ~60 blocks in a loaded chunk. (You also need to
have developed the suit — fabricate its **chestplate** at least once — OR simply be holding its
pieces.)

**Store a suit on a platform**
1. Place an **Iron Man Suit Platform**.
2. Right-click it with each armour piece in hand (or right-click empty-handed to open its GUI and
   drag the four pieces into the H / C / L / B slots).

**Recall it to your body — two ways:**
- **From anywhere nearby:** press **C** (the suit-toggle key) with an empty-ish context, *or*
  double-tap the jump key while standing on the ground. The pieces launch off the platform / out of
  your inventory and fly to you like Mjolnir, assembling boots→legs→chest→helmet. The HUD shows
  `CALL ARMOUR [C]` when this is available.
- **Standing at the platform:** right-click it empty-handed → the GUI opens → click **DEPLOY**. This
  also tops the suit's energy up from the platform's charge and repairs it to 100% integrity.

**Take it back off:** press **C** while wearing it (folds back into your inventory), or sneak +
right-click the platform (pulls the worn suit straight onto it).

If **C does nothing:** you either don't have the Tony Stark power, haven't fabricated/obtained the
suit, or the pieces aren't within ~60 blocks. Check with `/superhero status`.

## 17u. v0.14.21 flight revamp (look and feel only)

Speeds and energy drain are **unchanged** (`flight.DirectionalFlightModel#ironMan`, `IronManFlight.flightCostPerTick`;
`DirectionalFlightGameTests.everyFlightKeepsItsSpeeds` + the new `ironManFlightTickKeepsItsDrain`). Everything below is
client-side, driven only by state every client already has for every player it can see (synced `IRON_MAN_FLYING` /
`REPULSOR_BOOTS_FLYING`, the synced sprint flag, worn boots, the synced `TonyStarkState.supersonicUntil`, and the
interpolated position), so other players in multiplayer see the same thing. The pure numbers live in common code,
`ironman/IronManFlightLook` (jet profile per state, hard/soft landing rule, timings, sound curves), and are gametested
(`DirectionalFlightGameTests.ironManFlightLookJetsAndLandings`).

**Server.** `IronManFlight.tick` no longer sends the feet-centre FLAME / END_ROD particles every tick nor the supersonic
CLOUD puff; `setFlying` no longer plays BREEZE_JUMP / BREEZE_LAND. `RepulsorBoots` likewise. All of it is client FX now.

**Poses** (`client/ironman/IronManFlightPose`, hooked into `HumanoidModelMixin#projecthero$ironManFlightPose` right after
the generic flight pose, before the move poses). The body lean still comes from `FlightPoseHelper` (hover 0 / slow 25 /
sprint 90 / back -12 deg); Iron Man is no longer in its `heroOnly` arms-pinned branch nor Thor's arm raise. Limbs are
eased per tick by tier weights (0.22/tick) and an in/out blend (0.25/tick), interpolated across the partial tick:

| State | Arms | Legs |
|---|---|---|
| hover | a little out from the body, hands (repulsors) down; small stabilising micro-motion | slightly apart, gentle sway |
| slow forward | angled back, palms back | trailing |
| sprint (with the 90 deg lean) | tight back along the sides, palms back -- the classic pose | together, fine flutter |
| backward | thrown forward, palms out, braking | forward |
| take-off (first 8 ticks) | brief crouch: knees tucked, arms pulled back, released into the flight pose | |
| hard landing | three-point superhero landing: right knee + right fist down, left foot planted, left arm swept back, head bowed then lifting; ~0.55 s hold (`LANDING_IN 2 / HOLD_END 13 / END 19` ticks) | |

Hard vs soft landing (`IronManFlightLook.isHardLanding`, evaluated when the flight flag drops, over the last 8 ticks of
position deltas because the flag arrives after touch-down): grounded **and** (descent >= 0.45 b/t **or** speed >= 0.7
b/t with descent >= 0.12 b/t). A plain Sneak descent (0.375 b/t) is soft; switching off mid-air is never a landing.
During the landing `FlightPoseHelper` snaps the lean upright (x0.35 per tick) so the kneeling pose isn't tipped over.
**Mark 1** keeps no lean and gets its own clunky upright stance (arms stiffly out for balance, heavy sway + servo
jitter). **Repulsor Boots** wearers only get straight legs (so the boot jets line up) -- no arm pose, no landing pose.

**Thruster FX** (`client/IronManFlightFxClient`). Nozzle positions are rederived from the model each tick / frame: yaw
`180 - bodyYaw`, entity scale (Mark 1 1.25), the lean, `scale(-1,-1,1)`, 0.9375, `translate(0,-1.501,0)`, then the limb
pivot + the exact rotations `IronManFlightPose.targets` poses it with, then the hand end (px (-/+1, 11), the suit's
dilated arm) / boot sole (px (0, 13); 12.3 for bare boots). The jet points along the limb's +Y. Per nozzle:
* particles every tick (boots FLAME, palms ELECTRIC_SPARK; sprint / supersonic add END_ROD sparkle / SMOKE; Mark 1 boots
  are smoky orange rockets and it has no palm jets), spread back along the tick's path at speed so trails stay
  continuous;
* at render (`WorldRenderEvents.AFTER_ENTITIES`, `RenderType.lightning()` additive, fullbright): a camera-facing glow
  billboard + a wider halo, and a tapering jet ribbon (`BeamDraw.segment`) whose length follows
  `IronManFlightLook.jetLength` (hover 0.32 / forward 0.55 / back 0.45 / sprint 1.05 / supersonic 1.6 blocks x scale).
Your own palm particles are skipped in first person (they sit under the camera), and nothing is billboarded for yourself
in first person.

**Take-off burst**: a downward blast from every nozzle, a POOF + block-dust ring on the ground below (if within 4
blocks), `ironman_takeoff` (breeze wind burst, pitched down) + `ironman_takeoff_kick` (firework launch). **Hard
landing**: POOF + block-debris ring, an EXPLOSION puff, a ground shock ring (expanding additive annulus, 3.4 blocks),
`ironman_land_impact` (mace heavy smash) + `ironman_land_boom` -- no block damage. **Soft landing / switched off
mid-air**: `ironman_power_down`. **Supersonic engage**: a shockwave ring across the flight direction (5 blocks), a CLOUD
ring, `ironman_sonic_boom` (warden sonic boom, pitched down) + boom; then while supersonic a CLOUD vapour collar every
tick and a faint additive vapour-cone mesh around the body.

**Thruster loop** (`client/sound/IronManThrusterSoundInstance`): three looping instances per flier (own and others),
started by `IronManFlightFxClient` once it sees the flier airborne, each following the player, fading in over 8 ticks and
out over 6 (then stopping itself): `ironman_thruster_roar` (fire loop, volume 0.35-0.9 / pitch 0.7-1.35 with speed),
`ironman_thruster_whine` (breeze whirl, strongest hovering; silent on the Mark 1) and `ironman_thruster_wind` (elytra
loop, silent hovering, swelling in with speed). Bare Repulsor Boots play at 60 %. No ffmpeg / oggenc on the dev machine,
so every event re-pitches vanilla sound files in `sounds.json` (added by `scratchpad/lang_v01421_ironman_flight.js`,
which also adds the five `subtitles.projecthero.ironman_*` keys). The events are client-only (never registered) -- the
SoundManager resolves them by id.
## 17u. v0.14.21 revamp — suit-up & fixes

### The synced clock: `IronManSuitFx`

`com.projecthero.mod.ironman.suit.IronManSuitFx` — attachment `projecthero:iron_man_suit_fx`, synced to **every**
viewer, never persisted (`ModAttachments.IRON_MAN_SUIT_FX`). The persisted `TonyStarkState.CODEC` is untouched (it was
at the 16-field record limit; nested since round two, see 17v). Fields: one start tick per armour slot + an "assembling" bit mask (lock-on vs release),
a reveal `style` (plates / from-case), the body-pose clock (`poseStart`, `poseTicks`, `poseKind`) and `faceplateAt`.
Written only server-side (`markPiece`, `startPose`, `endPose`, `faceplateMoved`). A stale clock is ignored outside its
window, so it can never hide a piece equipped some other way later.

### Timeline (ticks)

| Sequence | Stages (piece reaches / leaves the body) | Per-piece animation | Total |
|---|---|---|---|
| Inventory suit-up, Marks 1-6 / VII (`MECHANICAL_REMOTE` 50, `REMOTE_AUTOMATED` 45) | boots 15%, legs 35%, chest 60%, helmet 85% of the stage timeline | lock-on 12 | timeline + 12, then the 10-tick faceplate beat |
| Mark V from the case (`SUITCASE_MOVIE` 80) | chest 10%, legs 45%, boots 60%, helmet 85% | lock-on 12, radial from the case in the right hand | 92 + beat |
| Suit-down (any) | helmet 10%, chest 35%, legs 60%, boots 80% (Mark V: helmet, boots, legs, chest) | release 10, **then** the piece leaves the slot | timeline + 10 |
| Suit Platform deploy (v0.15.1 robotic arms) | arms unfold 0-20; per piece a 120/n window (n = 4: 30): grip at 30%, **on the body at 75%** (43 / 73 / 103 / 133), let go at 88%; arms fold 140-160 (boots, legs, chest, helmet) | carried in a clamp (BER), fitted whole (no build-on) | **160 (8 s)**, then the faceplate closes / suit online |
| Suit Platform retrieve (v0.15.3 robotic arms) | the deploy backwards: jaws close at `clampTick` = 160 - letGo, **off the body at `removeTick` = 160 - equip** (27 / 57 / 87 / 117 for helmet, chest, legs, boots), set on the rack at 160 - lift | carried in a clamp (BER draws deploy frame 160 - t) | **160 (8 s)** |
| Courier | launch stagger 16 per piece; curved flight, decelerating over the last 3.5 blocks | lock-on 12 on arrival | distance-dependent |
| Mark VII pod | descend 40 → open 10 → one piece every 8 (as couriers) → close 10 → ascend 30 | lock-on 12 per piece | ~125 for 4 pieces |

### What each animation does

* **Build-on reveal** (`client.ironman.IronManSuitReveal`, hooked in `SuperheroArmorRenderer.getRenderType`): while a
  piece's lock-on clock runs it is drawn with an `ArmorSweepReveal` frame restricted to that piece's bones — the plates
  sweep up the limb behind a white-hot edge (`0xFFFFF4D6`) and an orange spark trail (`0xFFFF9A2E`); the release plays it
  backwards. The Mark V case style spreads each piece outward from the right hand instead (radial sweep). Built lazily
  per (mark geometry, texture, piece).
* **GeckoLib clips** (`IronManArmorItem.registerControllers`, controller `suit`): `suit_lock_on` (0.6 s — helmet drops
  in and the faceplate swings shut, chest/back plates slide in from front/back, shoulders and gauntlets swing in, thigh
  plates/knees/boots snap home, the arc reactor pops on) and `suit_release` (0.5 s — the reverse, plates popping outward)
  are new clips in `crimson_vanguard.animation.json` (generated by `scratchpad/gen_v01421_ironman_suitup.js`). The old
  `assemble` / `disassemble` clips were authored as one 1.8 s / 1.4 s whole-suit shot with 14-28 px travel (and
  `disassemble`'s helmet keyframes are out of order), which reads wrong per piece, so they stay unused. `helmet_open` /
  `helmet_close` are wired as-is for the H faceplate (verified: every mark's `faceplate` bone has the same pivot and
  cube as crimson_vanguard's). The controller is driven purely by the synced clock (no trigger packets, no stack ids):
  armour without a GeckoLib stack id is keyed per (wearer entity id, slot), so each wearer animates independently.
* **Faceplate** (H): the helmet stays visible while the visor swings (`helmet_open`, 10 ticks), then retracts as
  before; closing shows the helmet and swings the visor down (`helmet_close`). The suit-up's last beat closes it too.
* **Body pose** (`client.ironman.IronManSuitUpPose`, one self-contained `HumanoidModelMixin` TAIL injection): suit-up —
  arms out and slightly raised, chest lifted; receive (couriers / pod inbound) — arms wider, chin up; Mark V — right arm
  holds the case forward, left arm out; suit-down — arms ease out then drop; faceplate close — head dips and returns
  (open — tips back). Eased in 6 / out 10 ticks.
* **Couriers** (`IronManSuitPartEntity` + `IronManSuitPartRenderer`): quadratic Bezier bowed up and to one side
  (alternating per entity id), accelerating out of launch and decelerating to a crawl; over the last 40% of the curve
  the tumble stops, the piece turns to the owner's body yaw and grows from 85% to full size, arriving exactly on its
  slot; then the clamp (sparks + `ironman_clamp`) and the lock-on reveal.
* **Suit Platform** (`IronManSuitPlatformBlockEntity` sequence + `IronManSuitPlatformRenderer`): the rack stops
  spinning and turns to face the player. Deploy and (v0.15.3) retrieve both use the robotic arms: see below.

### Stark Gantry (v0.15.4) -- replaces the Suit Platform robotic arms

* **Block**: `stark_gantry_floor` (`ironman.gantry.StarkGantryFloorBlock` + BE, crafted 8 at a time: Metal Plating / Piston /
  Metal Plating, Mechanical Parts / Basic Circuit / Mechanical Parts, Metal Plating / Piston / Metal Plating). A gantry is any
  complete 5x5 of them (`StarkGantry.findCentre`: the complete 5x5 containing the tile underfoot whose centre is nearest).
  `OPEN` blockstate = the tile shows an empty pit; panels / lift pad / masts / elevator are drawn by the centre BE's renderer.
* **H** as Tony Stark on the floor (no Shift; `GantryClient.wantsH`, first branch of the H chain) -> `StarkGantryActionPayload.OPEN`
  -> `StarkGantryMenuPayload`: unsuited, every suit racked on a Suit Platform within 20 blocks of the floor's edge (yours or
  unowned, nearest first); suited, "Remove armour" racked on the platform it came from, else the nearest in range with room.
* **v0.18.11 -- the film version** (user: "remake the gantry animations to match more what happens in the video"). Replaces every
  timetable, beat and texel build described for the gantry below and under "v0.17.7 Stark Gantry third arm"; the block, menu,
  range, swap, cancelling and no-loss rules still hold, and so do the three masts, four hatches and both lifts.
  * **Timetable:** `gantry.GantryTimeline`, pure functions of (ticks since start, `Plan(mask, dome, up)`), read by the server, the
    renderer, the plates and the tests. Off is **its own table**, not the reverse. On 172 ticks (Hydro 190): boots + leg shells from
    40, back / inner frame / arm rings / chest plate from 54, helmet halves + faceplate from 96, fold away 132. Off 156 (Hydro 170):
    dome, face + helmet 40, rings + chest 56, legs 94, 116 the lift comes down, he steps `STEP` (1 block) forward out of the boots
    and they sink. In a swap he stays on the lift, the boots sink from under him and the next suit starts at once.
  * **Stacks:** `Plan.equipTick` / `removeTick(slot, swap)`: a piece is on the body from the tick its first plate shows to the tick its
    last plate is under the floor (on: feet, legs, chest, head; off: head, chest, legs, feet). The arms carry **the worn piece's own
    plates**, moved by `GantryTimeline.carry`, so nothing is drawn twice and there is no cargo model.
  * **Client:** `IronManGantryPlates` (every plate's way, on the suitcase's `IronManPlates` + `IronManInnerFrame`),
    `StarkGantryRenderer` (which arm does what: `Task`; the rings, bolts, pads). First person holds the arms further round to the
    front (`armsRound`) so the rings and the closing plates are in view; the rings use the same pose.
  * **Gotcha:** `IronManGantryBuild` (the texel build) is only used by the other portable forms now; an incomplete set in a gantry
    also goes through the plates.
  * Films: `docs/screenshots/v0.18.11/ironman_film_suitups/gantry_*`; harness `scratchpad/v01811/suitup_harness.js`.
* **v0.18.11 round 2** (user: "the arms bend the wrong way inside the player. Slow the whole thing down a bit ... more of the floor opens up for
  arms to come out of and pieces to be grabbed from the open floor ... how the floor opens to match how it opens in the movie"). Where it differs
  from the notes above, this holds.
  * **Arms:** all posing is in common code, `gantry.GantryArms` (renderer and test use the same). Cause of the bend: the elbow's pole was worked
    out each frame from the target back to the mast, so it swung through the wearer as the target passed him. Now each arm has one fixed
    pole (side arms out, rear arm up, front arm forward) and arcs round him between jobs. `GantryArms.clearance` = distance from the links to his
    suited body; worst 0.096 blocks (side arms), 0.052 (rear), 0.2 (front), walk-off 0.049. Test: `theArmsNeverBendIntoTheWearer`.
    Filming found what the links alone did not show: waiting jaws hang open outside his hands (`jawClearance`), and the arm rings stop high on
    the upper arm (`RING_TOP`; further in, their bars were in his face), then slide back off over the hand by `RING_CLEAR`.
  * **First person:** the visor over his own eyes follows `GantryTimeline.visor`, 0 while the faceplate is off him. `face` is only how the
    plate hangs: it hangs shut on its tray, which had left the view black for most of the sequence.
  * **Length:** on 225 ticks (Hydro 253), off 194 (220); lead-in and outro 44.
  * **Pit:** all 8 tiles round the lift open (`GantryTimeline.RING`, `panel(i, t, plan)`, 1.6 ticks apart). A panel is a whole slab:
    unlocks and lifts, slides out a block, stands tilted (`slab(k)`); closing is the reverse, each dropping flush with a clunk. In the film the
    closing panels slide in level and then drop; the tilt is from its workshop shots. The open block model is only the pit's bottom plate.
    Taking off, the front panel shuts first so he can step out onto it. The walk-off strip's tiles use the same panel, going right and left in turn, and get steel sides (`drawWalls`), or raw dirt shows.
  * **Parts in the pit:** pieces whose real stacks are in the floor are drawn by an armour stand (`be.pitStand`, client only) at the wearer's
    place with `IronManPlates.stand = IronManGantryPlates.standing`, i.e. the same choreography, so nothing jumps when the stack moves onto him.
    `GantryTimeline.carry` never returns null now; `stowed` = on its tray (`TRAYS`, `PARK`). The arm rings and sleeves stand there too.
  * **Helmet crowns** (all wearers, not just the gantry): on Mk III, IV, VI, VII, IX, XI and XII the skin paints the middle of the hat layer's top
    but nothing round its upper edge, so it hung half a pixel over the head as loose dashes. `scratchpad/v01811/lay_crown.js` moves that paint
    onto the head's own top (suit, lights and battle damage); both texture generators run it.
  * **Sounds:** each fires on one exact tick, within a tick of its movement (measured); the panels' clunk is 0.6, as the old floor.
* **v0.18.11, 2026-12-31 -- the solid-piece films** (user: "Use all the new iron man preview suitup animations in game please"). This is
  what runs now; it replaces the timetables, arms' work, rings and plate choreography described above (the block, menu, swap, saving,
  the walk-off and every way of stopping are as they were).
  * **Shared engine:** `gantry.SuitFilm` (common code). A suit is cut into boxes (`Piece`), each with a `Place`: hidden, home, moving in
    its limb's space, or loose in the wearer's frame (x right, y up from the floor, z back, pixels). The boxes share out all of a part, so a
    finished suit is exactly the plain armour. Client: `SuitFilmPlates` cuts the armour's own quads along the boxes (any Mark, any
    texture) and puts dark steel behind a piece that is off the body; a closed helmet's front is the faceplate piece.
  * **Gantry:** `GantryFilm` = the film in seconds (-0.75 .. 14.5, the Hydro's dome 1.7 more): panels, lift, trays, sledges that push the boots
    on, and which arm carries which piece when. `GantryTimeline.Plan` maps ticks to it: on at 0.05 s a tick (305 ticks, about 15 s), off
    backwards at 0.17 (110 ticks, 5.5 s, the helmet at its own 0.05). A partial suit skips the stretches it has nothing in. `GantryArms.arms(Moment)` poses the four arms.
    A swap hands over at `GantryFilm.HAND_OVER` with the lift up (`held`).
  * **Arms carry everything** (user: "some pieces just appear on the player or float onto the player ... the gantry arms need to fully suitup the
    player"). A piece is on its tray, in an arm's jaws, hanging on the piece in the jaws (`Part.on`, unfolds with `about` / `slid`), on a boot
    sledge, or locked on him; the arm lets go only when everything on it has shut (`free`). Test `everyPieceIsHeldByAnArm`. Who brings what:
    boots = the two sledges; gauntlet + its three cuff rings, upper arm (front + back) + shoulder cap, chest half, helmet half = the side arm
    of that side; front halves of both shins, of both thighs, belt, belly plates = the front arm; back halves of both shins, of both thighs,
    upper back, lower back, faceplate, the Hydro's dome = the rear arm.
  * **All arms at once** (user: "there should never be a point where the arms are standing still"): the jobs overlap, an arm goes from the
    piece it has locked straight to the next tray, comes up only for its first piece and folds away after its last (`GantryFilm.shifts`; more than
    `GAP` without a piece, in a partial suit, and it goes down in between). Test `noArmStandsStill`: at most 1 tick with empty jaws, at most 7
    while it presses a piece home. New jobs: check elbows, clearance and the distance between the arms (`theArmsNeverBendIntoTheWearer`).
  * **Inner frame** (user: "i wanted to still see some underarmour"): `GantryFilm.FRAME`, pieces of the same film (`Part.frame`) on trays of
    their own, so arms bring them like the plates. Side arms: the leg's frame (front + back half), then the arm's four
    bands (run together, slid on over the hand, drawn out to the shoulder) before the gauntlet; rear arm: spine with the back ribs; front
    arm: breast and belly ribs. In sight about 1 to 2.5 s on legs and arms, up to 7 s on the body. They are no part of the armour stack, so they have no stack
    tick. `Part.strips` = when the plates over each strip are home (it sinks under the first, is gone after the last). Client:
    `IronManGantryFrame`, tinted per suit (`metal`). The ring that ran up round him is gone (user: "doesnt seem to do anything").
  * **Old helmet moments kept** (user: "i prefer the old way that the helmet was put onto the players head ... so please use the old way"), Gantry
    and suitcase, on and off, tick for tick: `GantryFilm.headTick` / `AttacheFilm.helmet`. The films have no solid pieces for the head
    (`Frame.pieces` null); `SuitFilmPlates.Solid.rest` moves those plates one by one.
  * **Suitcase** (Mk III, V, VI, each in its own colours): `suit.AttacheFilm` = -0.7 .. 10.49 s in 130 ticks (6.5 s); off is the same film backwards in 64
    ticks and 20 more to pick the case up (4.2 s). The leg plates start 10 ticks after the arm plates (`ARMS_FROM`, `LEGS_FROM`; user). Right-click again (a held button does not count) or H: `EraOneAttache.skip`, on and off.
  * **H at the Gantry** (`StarkGantry.skip`, on, off and in a swap): every stack goes to its place that tick and the clock jumps to
    `Plan.packsUp()`, so the floor still shuts properly. Not in the first `CANCEL_GRACE` ticks (the tap that opened the menu).
  * **Taken off by hand, or thrown out at 0 integrity into the pack** (`suit.SuitShed`, synced attachment, a `SuitFilm`): only a picture. The
    stacks are in the pack from the first tick; the plates come loose, run round him and fold away into his back, helmet first, 0.75 s a piece,
    1.35 s a suit. `IronManHandEquip.tick` starts it when a worn piece turns up in the pack or on the cursor, so stepping out, a stand or a
    platform never does. Drawn by `SuitShedLayer` on an armour stand in the player's pose. Not for nanotech, Mk XII, XVI and the Hulkbusters.
  * **Eject of the Mk I, II, IV:** `StandingSuitEntity.burstOpen` flings the back panels open and shuts them one by one, boots last.
    The walk-off, the Hulkbuster V2 and the crate climb-out keep their own films.
  * **First person:** he holds his arms in front of him instead of out to the sides (`IronManGantryPlates.armsRound`); pose, pieces and
    arms all take that same number, so they stay together.
  * No sparks, light sweep or flash: eyes and reactor just light up (user rule).
* **v0.18.12, 2027-01-02 -- the Gantry builds itself by sliding** (user: "make the armour building further onto the player look different i dont
  like that it flaps onto the player please and keep the current helmet suitup please"; picked "Sliding" out of three preview films). Replaces
  "who brings what", the order and the unfolding plates in the entry above; the engine, the floor, the helmet and the suitcase are untouched.
  * **No hinges.** `Part.about` is gone. An arm sets one solid piece in place; the rows stacked under it (`GantryFilm.down`, `Part.run`) run down the
    limb one after another, `ROW` 0.27 s each, and each stays behind in its place. A row is never drawn above the edge it comes out from
    (`Place.top`) and goes ahead with a thin steel edge (`SuitFilmPlates.LIP`). Test `thePlatesSlideAndNeverFlap`.
  * **Order** (user; film seconds, left side 0.12 later): boots 1.3, inner frame on the legs 1.85, body 3.2, arms 3.5, hips 4.5 then down the legs to
    6.2, chest 5.6 then down to the hips, gauntlets 7.15, shoulders 8.5 then down the arms, back 8.7 then down, helmet from 10.35 (its own old
    ticks). The reactor lights after the faceplate (13 s).
  * **Who brings what:** side arms = boot fronts, arm frame, chest halves, gauntlets, shoulders, helmet halves; front and rear arm = the front and back
    half of the leg frame, body frame and hips; rear arm also the back, faceplate and dome. The heels are pushed on by the one sledge behind him.
  * **Hips** cover the top of both legs and the bottom of the body, so they are parts of two stacks: `Part.lead(plan)` hands the belt to the arm itself
    when the suit has no leggings.
  * **His arms** are held out at 88 degrees, let down by a third (`lowered`) for the shoulders, down before the helmet. Held out, the joints move
    out up to 1 pixel (`shoulders`) so that they don't turn into his chest; model, plates and robot arms all use that number.
  * **Taking it off** is the same film backwards: each row runs back up under the piece it came from (our pick).
* **v0.18.11 -- the walk-off** (film 2:24-2:36; approved plan). `gantry.WalkOff` + `MODE_WALK` on the centre tile.
  * **Strip:** `WalkOff.STRIP` = 4 floor tiles in a line from the middle of a side (tiles 3-6 from the centre; 1 and 2 are the gantry's
    own), 2 blocks of clear air over them. Remove Suit walks when he faces such a line (`StarkGantry.walksOff`), else it runs on the
    spot; a longer line works, only the first 4 count. Swap is always on the spot.
  * **Stages:** one per tile, begun when he is `due(s)` along (helmet, sleeves, chest plate, back + frame, leg shells, boots), at
    least `GAP` 7 ticks apart. Each has its own clock: grip 5, loose 8, under the floor 17, tile shut 23. The arms come out of the
    tile he has just **left**, so they never stand in his way. The boots clamp him (pace almost 0) for 8 ticks, then stay as he
    steps out; leaving them (0.5 block, any way) starts the sink.
  * **Stacks:** slot -> floor in one tick when the last plate is under (`State.off`); racked at the end by the ordinary flush.
    Stopped early, a part already loose in the arms counts as off, anything else stays worn. The chestplate is one item, so it only
    counts from the back stage on.
  * **Ends early:** sneak, a hit (hurt clock or integrity drop), more than 0.95 off the line, more than about 2 tiles back from the
    furthest one reached, a broken tile, logout, death, dimension, unload. One tile back, or standing still, only waits.
  * **Pace:** `WalkOff.pace` recomputes one transient modifier so he always walks at 0.038 (about 12 ticks a tile), no jump, no sprint;
    `releaseStrayFreeze` lifts it if it is ever left behind. His look is free; every client holds the walker's *body* to the strip
    (`IronManWalkOff.faceAlong`), since plates are carried in the body's frame.
  * **Client:** `IronManWalkOff` (plates, frame, skin, visor, arm pose), `StarkGantryRenderer.renderWalk`. `clientSequenceOf` returns null
    for a walk -- use `clientWalkOf`.
* **Timetable** (v0.17.7: three arms, 176 ticks -- see "v0.17.7 Stark Gantry third arm") `gantry.GantryTimeline`: 200 ticks; lead-in 0-40 (lift +0.5 by 14, hatches 3-15, masts 14-32, unfold 30-40), 30
  ticks per piece (elevator up 0-28%, grip 26-36%, carry 36-75%, **on the body at 75%**: 63 / 93 / 123 / 153), outro = lead-in
  mirrored. Taking off is the same timetable backwards (`frame = 200 - t`; off the body at 47 / 77 / 107 / 137, helmet first).
* **No loss / no dupe**: equip moves the whole suit platform -> floor buffer in one tick, then each piece buffer -> slot in one
  tick; unequip slot -> buffer, then buffer -> platform at the end. Any stop (sneak, death, logout, stray, tile broken, chunk
  unload) flushes the buffer to that player's platform, else inventory, else drops it; the buffer + owner are saved with the
  centre tile and flushed when it reloads. Wearer held by the old `platform_suit_up_freeze` modifier, facing lock
  (`GantryClient` + `EntityTurnLockMixin`), the client rides the lift (local no-gravity), immune while equipping.

### Suit Platform robotic arms (v0.15.1) -- REMOVED in v0.15.4 (kept for history)

* **Timetable**: `fabricator.PlatformDeployTimeline` (pure; shared by server, BER and gametests). `TOTAL` = 160 ticks
  however many pieces are racked: `LEAD` 20 (arms unfold), one 120/n-tick window per piece, `OUTRO` 20 (arms fold).
  Within a window: reach the rack (0-22%), jaws close (22-30%), carry to the body (30-75%; the real stack moves rack ->
  armour slot in the one tick at 75%, via `IronManSuitUpManager.receivePart(player, stack, false)` -- no plate build-on,
  the piece arrives whole), both arms hold while the clamps lock (75-88%, sparks), let go and pull back (88-100%).
  Order boots, leggings, chestplate, helmet; the right arm carries pieces 0 / 2, the left 1 / 3, the other one braces.
* **Stance**: on deploy the player is teleported to the block in front of the open side (`deployStance()`), facing
  out, if it has room and a floor (else they stay put; the arms reach what they can and the piece covers the rest). A
  transient `projecthero:platform_suit_up_freeze` modifier zeroes MOVEMENT_SPEED + JUMP_STRENGTH for the whole sequence
  (never saved; `releaseStrayFreeze` in `IronManSuitUpManager.tick` lifts any lock left with no suit-up running).
  **Sneak** (after 10 ticks) cancels; walking/being moved > 6.5 blocks away still cancels. The Deploy button closes the
  screen. Pose: `IronManSuitFx.POSE_PLATFORM` (arms out, head following the work up the body; `poseVariant` = n - 1).
* **Faceplate / online**: the helmet goes on with the faceplate raised; at 160 the hold is released, the suit-up
  finishes next tick and the usual `faceplateClose` beat (seal + power-up + "online") plays. Abilities and flight stay
  locked (`IronManSuitUpManager.assembling`) until then.
* **Arms** (client only, `IronManSuitPlatformRenderer`): two code-built ModelPart chains on the gantry posts -- post
  bracket, shoulder hub, upper arm with hydraulic ram + full-bright cyan status lamp, elbow, forearm, wrist, palm and two
  sideways jaws. Two-bone IK with a pole vector per frame (folded rest = elbow hanging down the post; working = elbow
  up). Texture `textures/block/suit_platform_arm.png` from `scratchpad/gen_v0151_platform_arms.js` (texOffs must match
  the renderer). The carried piece is an armour stand drawn between the jaws, growing 62% -> 100% and turning from the
  rack heading to the wearer's body yaw, posed arms-out to match the wearer; it lingers 5 ticks on the body after the
  hand-over to cover the worn piece's sync.
* **Mark VII pod** (`IronManDeliveryPodEntity`, GeckoLib `geo/iron_man_delivery_pod.geo.json`, clips `fly` / `open` /
  `close`): red-and-gold capsule with a clamshell front, glowing interior ribs and thrusters (glowmask). Comes in from
  26 blocks up (or straight off a loaded platform), tracks and lands 2.4 blocks behind the player (mid-air ok), opens,
  fires the pieces onto the player as couriers, closes and flies away.
* **Mark V suitcase** (`MarkVSuitcaseItem` is now a `GeoItem`; `client.ironman.MarkVSuitcaseRenderer` /
  `MarkVSuitcaseLayer`; `ItemInHandLayerSuitcaseMixin`): a red / silver / gold 3D briefcase when held or dropped (the
  inventory keeps the flat sprite via the `item/mark_v_suitcase_icon` model). During a case suit-up it springs open in
  the right hand (front shell drops, side panels swing out, handle folds, core glows), the suit spreads out of it, and
  it shrinks into the gauntlet at the end; folding, it grows open out of the gauntlet and snaps shut. Posed
  procedurally from the synced clock; the ordinary right-hand held-item draw is skipped for that window.

### Item identity (bug fix)

The real `ItemStack` (enchantments, names, every component, charge stamps) now travels end to end: inventory suit-up /
suit-down; couriers (`receivePart(player, stack)`; the stack is synced, saved in the entity's NBT, and the stack dropped
on failure); platform deploy / retrieve / calls (`takePieceStack`); death recovery (dock or `StarkSuitReturnQueue`,
whose `Pending` record now carries `stacks`, encoded with registry ops; older records still rebuild fresh pieces);
Protocol Phoenix (it uses the same paths); and the Mark V case, which now stores the four real stacks in the vanilla
`minecraft:container` component (`SuitcaseContents`). A case with no component (crafted / creative / pre-0.14.21) still
unfolds a fresh Mark V; an *emptied* modern case never does. The fold hands the (empty) case over first and puts each
piece into it in the tick it leaves the body; the unfold takes each piece out of the case in its stage tick and uses
the case up when it is empty — so case + body always hold the whole suit (no loss on logout, no dupe).

### Suit Platform safety

Server-timed; a piece moves between rack and body in exactly one tick. The sequence stops where it is if the player
goes more than 6.5 blocks from the rack, sneaks during a deploy (v0.15.1), logs out, dies, loses the power, or the block is broken (`onRemove` aborts
it, then the contents drop as before). While it runs the player's suit-up state is held (no other suit-up / -down /
call can start over it) and calls cannot take pieces off the rack. The sequence itself is never written to disk.

### Sounds

No OGG encoder exists in the build environment (`ffmpeg` / `oggenc` / `sox` not found), so like `DarkseidSounds` the
new events (`IronManSounds`: `ironman_servo`, `_clamp`, `_release`, `_faceplate_seal`, `_faceplate_open`, `_power_up`,
`_thruster`, `_pod_land`, `_case_unfold`) are layered, re-pitched vanilla files in `sounds.json` (piston, crafter,
netherite armour-equip, lodestone lock, vault eject/insert, iron trapdoor, beacon power, firework launch, breeze charge,
mace smash, heavy core). Swap in real audio by pointing an event at `projecthero:ironman/<name>`.

### Other fixes / cleanup

* Client: the airborne double-tap that toggles Iron Man flight now `return`s instead of also falling through to the
  Green Lantern ring-flight check.
* Beams: `IronManAbilities.broadcastBeam` sends to `IronManBeamRecipients.recipients` — the shooter, their trackers,
  and every player whose eyes are within 128 blocks of the beam segment (a far target used to never see the beam).
* Removed: `IronManSuitSummonManager`; `SuitUpType.SUITCASE/MODULAR/NANOTECH` and the nanotech branches;
  `SummonType.NANOTECH_ONBOARD/FLYING_MODULAR`; the unbound `TARGETING_MODE` ability (the `targetingUntil` field stayed
  only because `IronManHud` still reads it); the vestigial `IronManSuit` fields `energyRecharge`, `repulsorEnergyCost`,
  `unibeamEnergyCost`, `damageReduction` (builder: `energy(capacity, flightCost)`, `repulsor(damage)`,
  `unibeam(damage)`); stale Mark 42 / 50 comments; `/ironman tech` is now 0-3.
* `modular_armor_controller` / `nanotech_matrix` stay registered (old worlds) but are off the creative tab and tagged
  `c:hidden_from_recipe_viewers`.
* GameTests: `IronManSuitUpV01421GameTests`.

## 17v. v0.14.21 round two — glow, blades, gauntlets, boots, Homing Missiles, save format

Assets: `scratchpad/gen_v01421_ironman_round2.js` (idempotent; re-run after repainting a mark). Lang:
`scratchpad/lang_v01421_ironman_round2.js`. GameTests: `IronManRound2GameTests`.

**Glowing suit details** (`client/ironman/IronManSuitGlowLayer`, added to `SuperheroArmorRenderer`). Every mark has
`textures/armor/<mark>_glowmask.png` (64x64), generated from the mark's own cyan texels (eye slits, arc reactor, soles,
Mark V palms) plus white texels inside a cyan cluster (Mark 2's eye cores), plus the palm repulsor (centre 2x2 of the
base-arm "down" rect: right (49-50, 17-18), left (41-42, 49-50)) for marks 2..VII. Mark 1 has no cyan: only its white
reactor dot glows, at 55%. The layer re-renders the piece in `RenderType.eyes(glowmask)` (additive, fullbright, so the
mask's transparent texels are written as rgb 0). It is deliberately **not** GeckoLib's `AutoGlowingGeoLayer`, which cuts
the glow texels out of the base texture in GPU memory -- the same `mark_*.png` is sampled by the first-person arm, the
`ArmorSweepReveal` copies and item previews. Reveal: a piece whose lock-on / release clock is running does not glow;
its lights come on once it is locked in. Open faceplate / slot visibility apply to the glow pass too (same bone pass).

**Mark V blades.** `geo/mark_v.geo.json` has `right_blade` / `left_blade` bones (children of the arm bones: red housing
on the outer side of the gauntlet, a silver blade, a tapered tip; pivot at the top) textured from a blade swatch painted
into the unused top-left 8x8 of `mark_v.png`. `SuperheroArmorRenderer#renderRecursively` hides / Y-scales them each
frame from `client/ironman/IronManBladeClient` -- one value per player, stepped per client tick from the synced
`IRON_MAN_BLADES` flag by `ironman/IronManBladeLook` (6 ticks each way, smoothstep, interpolated over the partial
tick). The first-person gauntlet draws the same blade. Gameplay (`IronManBlade`: +4 melee, no block placing, retract on
shutdown) is unchanged; the old server particle line along the look vector is gone.

**Per-mark first-person gauntlets** (`client/ironman/IronManFirstPersonGauntlets`, called from
`SuperheroFirstPersonArm` for the seven marks; other sets keep the shared arm). Drawn in the vanilla arm's animated
space with `client/ironman/IronManBoxes` (vanilla box-UV layout, UV size independent of geometry) from the mark's own
texture panels (base arm, arm shell, shoulder, gauntlet, a trim strip). Mark 1: oversized boxy gauntlet, thick cuff,
slab shoulder, rivets, knuckle bar. Mark 2: slim smooth gauntlet with an end cap, domed shoulder. Mark III: outer
forearm plate, knuckle plate, two-tier shoulder; Mark 4 adds a wrist ring and splits the forearm plate. Mark V: slim
with the blade-housing ridge (+ blade). Mark 6: forearm fins, stepped shoulder. Mark VII: three bands, wrist missile
pod, swept shoulder flap. Marks 2..VII: fullbright palm repulsor (`textures/misc/repulsor_palm_glow.png`) on the palm
and the fist end, lit once the chestplate's reveal is done. The FP arm follows the chest build-on reveal texture.

**Repulsor Boots worn model** (`client/ironman/RepulsorBootsLayer`, a player feature layer). A Repulsor in the boots
slot shows a silver shell, red ankle ring and side pods, toe cap with a gold stripe, heel thruster and dark nozzle sole
on each foot (`textures/armor/repulsor_boots.png`, 8x8 material swatches). While `REPULSOR_BOOTS_FLYING` the soles
light up (flickering fullbright glow). The sole bottom is leg-local y `RepulsorBootsLayer.SOLE_Y` = 12.6 px and
`IronManFlightFxClient` now puts the bare-boots jet nozzles at `SOLE_Y + 0.1` (was 12.3), so the jets leave the soles.

**Homing Missiles** (Mark VII weapon wheel, **added** as a 7th wedge after Micro-Missiles -- nothing replaced; the wheel
screen and hit-test are generic over the sector count). `IronManAbilities.HOMING_MISSILES`: 4 missiles
(`HOMING_MISSILE_COUNT`), launched one per 4 ticks through the same volley ticker as Micro-Missiles, same energy
(`missileEnergyCost` x the suit multiplier), own 8 s cooldown (`mark_vii/homing_missiles`, which the HUD strip reads;
icon = target block). Lock-on (`homingTarget`): the living thing directly under the crosshair within 30 blocks with a
clear line, if `HeroTargets.canHarm` allows it (an aimed shot); otherwise the `HeroTargets.isHostile` mob closest to the
crosshair inside a 30-degree cone within 30 blocks (`HOMING_RANGE`, `HOMING_CONE_DEG`). Each missile fans out a little,
then steers hard onto the lock (`IronManMissileEntity.withTarget`, turn 0.35/tick after 4 ticks, speed >= 1.1); if the
lock dies it falls back to the old mild nearest-hostile homing. With no lock it still fires (action bar says so).
Micro-Missiles stay dumb-fire (their wheel description, which wrongly said "homing", now says so). Wedge labels fit a
1/7 wedge at every tested GUI size (`IronManRound2GameTests.homingMissilesIsAWheelOption`).

**`TonyStarkState` save format.** The persisted `CODEC` is now
`Codec.withAlternative(NESTED_CODEC, LEGACY_FLAT_CODEC)`: it always writes
`{core:{has_power, tech_level, built_suits, active_suit}, suit:{energy, integrity, air, mob_highlight_on,
weapon_wheel_choice}, cooldowns:{ability_ready_at, timed_flight_until, wrist_laser_until, overload_until,
phoenix_ready_at}, misc:{flamethrower_heat, wrist_laser_spent}}` and reads that or, failing it, the old flat 16-field
shape. `core` is the one required group -- that is what makes an old flat save fail the nested decoder and fall back.
Add new persisted fields to a group with room (each is far below the 16-field limit) or a new optional group.
`SYNC_CODEC` wraps `CODEC` unchanged; `IronManSuitFx` is untouched. The dead `targetingUntil` / `targetingActive`
(and the two resets in `IronManSuitTicker`) are removed.

Not verifiable by gametest (rendering): the glow at night, the blade geometry in third / first person, the per-mark
gauntlet shapes and palm glow, and the boots model + jet alignment.

## 17w. v0.14.21 self-assembly + faceplate lift

Iron Man no longer reuses the Thor-style sweep (Thor / Green Lantern / Flash still use `ArmorSweepReveal`).

* **Timing**: `IronManSuitFx.LOCK_TICKS` 12 -> **18**, `RELEASE_TICKS` 10 -> **14**. Every server sequence (inventory,
  case, platform, couriers, pod) reads the constants, so an item still enters its slot when its lock-on starts and leaves
  it when its release ends. All of them go through `IronManSuitFx.markPiece`, so they all get the assembly.
* **Timetable** (`ironman/suit/IronManAssemblyPlan`, pure, gametested): each piece's bones fly in group by group.
  Chest: arc reactor, chest plate (+ base chest), waist + back panel, shoulders, upper arms, gauntlets. Legs: thighs,
  thigh plates, knees. Boots: right then left (tiles bottom-up from the reactor). Helmet: shell, brow, faceplate last.
  A group starts at `g*(END-MOTION)/(G-1)` (MOTION 0.36, END 0.9) and eases in on an easeOutBack curve: about 5% past
  home, then it settles exactly at 82% of its motion (`SNAP`). Every bone is home by 90% of the window. The release is
  the same timetable backwards (last in, first out): each bone eases out of its lock, then accelerates away and shrinks.
  The Mark V case (`STYLE_CASE`) has bones emerge from the right hand (`CASE_HAND`): right arm first, then the torso,
  then the left arm.
* **Motion** (`client/ironman/IronManAssemblyClient.apply`, called from `SuperheroArmorRenderer#renderRecursively`
  inside a pose push, before GeckoLib applies the bone): each bone flies in from 3-8 px out along its own direction,
  with a 10-35 deg tilt and 0.6-0.8 scale, all hashed from the bone name so every viewer sees the same thing.
  Snap FX: 3 electric sparks at the bone's world position (pose matrix + camera position) and a quiet, high
  `ironman_clamp` click (at most one per 2 ticks per player). The faceplate snap adds a white sparkle; when the chest
  completes, the arc reactor gets a cyan burst and a glow flare.
* **Smoothness** (user report: "stuttering in and out of existence"):
  * Everything reads `gameTime + partialTick`, and both curves are continuous (gametested at 1/1000 steps).
  * `IronManSuitReveal.progress` clamps the drawn progress to be monotonic per clock.
  * `IronManSuitFx.pieceAge` treats a client clock up to 20 ticks behind the start as "just started". It used to read
    as "no clock", which drew the whole piece for a frame.
  * A finished release keeps the piece gone for 20 ticks while the empty slot syncs (`RELEASE_HOLD_TICKS`).
  * An Iron Man item that reaches a slot before its clock stays hidden for up to 3 client ticks (`AWAIT_CLOCK_TICKS`).
  * The tiles only ever turn on once per lock-on, and a bone is never hidden again once it has appeared.
* **Tiles** (`client/ironman/IronManAssemblyReveal`): 40 frames per (geometry, texture, piece, style). 2x2-texel tiles
  flip on in a scattered order, outward from the reactor (or from the case hand), during the bone's motion. Each tile
  shows a white-hot seam for one frame and a cyan tint for two. A texel shared by two bones (the faceplate's north face
  uses the helmet shell's north UV) flips on with the later one.
* **Glow** (`IronManSuitGlowLayer`) works per bone: a bone stays dark until it has snapped (`IronManAssemblyClient.glowPass`).
  In the glow pass the helmet's front stays dark until the faceplate is on, so no eyes glow over a bare face. The chest
  and the eyes flash with extra additive passes. Mark V blades stay hidden until the chest is complete, in both third
  and first person. First-person gauntlets fly in on the `right/left_gauntlet` timetable.
* The GeckoLib `suit` controller (the `suit_lock_on`, `suit_release`, `helmet_open` and `helmet_close` triggers) is gone,
  leaving one procedural system. The clips stay in the animation file, unused.
* **Faceplate (H)**: the helmet no longer retracts.
  * The `faceplate` bone rotates about its own top-front edge (`IronManFaceplateLook.HINGE` = (0, 32.1, -4.92), the
    same in all seven marks). That edge never moves, so the plate stays attached at every angle. It is a sibling of
    `helmet` under `armorHead`, so it follows the head.
  * It swings out, up and over the top (never through the head) and lands flat on the crown at 270 deg, just above the
    brow. It then bounces back 9 deg and settles. The swing takes 10 ticks, eased per player on the client from
    `IRON_MAN_FACEPLATE_OPEN`, and the plate stays up while the faceplate is open.
  * The helmet shell and brow stay on. While the plate is up, the helmet bone's NORTH quads are skipped
    (`SuperheroArmorRenderer#createVerticesOfQuad`), so the face and hat layer show. The front can't be masked in the
    texture because the faceplate and brow reuse the shell's front UV.
  * The eyes are dark while it is up, and sealing it flashes them white. Night-vision rules are unchanged (server side).
* GameTests: `IronManSuitUpV01421GameTests.assemblyTimetableIsOrderedAndFinishesInsideTheWindow` and
  `faceplateLiftEasesUpSettlesAndStaysRaised`. The screenshot harness is `scratchpad/AssemblyHarness.v01421.java.txt`
  (+ `AssemblyHarnessCameraMixin.v01421.java.txt`). It freezes the server tick and writes the clock directly; an
  unfrozen harness world strips the test suit.

## 17t. v0.11.13 (Mark 1 / Mark 2 rebalance)

*(Note: this reference doc's changelog sections skip a large gap between v0.6.2 below and here --
several released versions of Iron Man changes through v0.11.12 were never backfilled into this file.
The per-mark stat table in §17l is stale for the same reason; treat it as a historical snapshot, not
current numbers. `IronManSuits.java` is the source of truth for current per-mark stats.)*

**Mark 2 rebuilt into a real second-tier suit, not just a cheap Mark 1 clone.** All explicit user
request:
* **Diamond-level armour** (`IronManArmorMaterials.MARK_2`): defense/toughness now identical to Mark 1
  / vanilla Diamond (boots 3, leggings 6, chestplate 8, helmet 3, toughness 2.0), still iron-repaired.
* **Integrity 420 → 1500**, **worn energy regen 1.0 → 12/s**, **new worn armour regen 5/s** (Mark 2 had
  none before), **Suit Platform regen now its own flat override (24 energy/s + 15 integrity/s)**
  instead of the generic 0.1%-of-pool formula every non-Mark-1 suit still uses.
* **New standing Resistance I** (`IronManSuit.resistanceAmplifier`) while a full, powered Mark 2 suit
  is worn -- refreshed every tick in `IronManPassives`, same pattern as the helmet's Night Vision.
* **Damage model matches Mark 1's now** (`IronManDamage.mitigateMark2`, new): the wearer takes the
  **full** raw hit, and the plating separately bleeds **80%** of that same amount off integrity, in
  parallel -- not a 100-vs-80 split of one pool. No fire/projectile immunity carve-out (that stayed
  Mark-1-only).
* **A real Charged Repulsor** added to R (`repulsorSlot`, `chargedRepulsor`): a quick tap still does
  the existing forced 1 s spin-up then an ordinary blast (now **20** energy, down from the shared 80),
  but holding the key >= 2 s before releasing instead fires a Charged Repulsor directly (**50** energy)
  -- no separate windup needed, the hold itself is the charge. The windup also gained a periodic
  rising-pitch hum (`tickRepulsorWindup`), not just a single blip when it starts.
* **Rocket (G)** now costs its own **50** energy (was the shared 300) and its blast **actually breaks
  blocks** (see below).
* **Unibeam (Z)** now costs its own flat **300** total per channel (was the shared 700).
* **Mob Highlight (V)** now drains **1 energy/sec** while toggled on (`tickMark2MobHighlightDrain`,
  ticked from `IronManSuitTicker`) -- auto-clears if the helmet comes off or energy runs dry. Was
  free and indefinite before, like every non-Mark-1 suit.
* **Custom Fabricator recipe** (`FabricatorRecipes.mark2ArmorSet`, replacing the shared `armorSet`
  generator entirely): built from the basic `METAL_PLATING` instead of the advanced
  `TITANIUM_GOLD_PLATE` every other mark uses -- Helmet (6 plate/2 servo motor/1 targeting module/3
  Stark circuit/1 suit computer), Chestplate (6 plate/4 servo motor/1 repulsor/1 flight
  stabilizer/4 Stark circuit), Leggings (6 plate/4 servo motor/2 Stark circuit/1 flight stabilizer),
  Boots (6 plate/2 micro thruster/2 repulsor/1 flight stabilizer/2 servo motor/1 Stark circuit). The
  Stark Fabricator's "View more" info panel and the ingredient list it shows are both fully dynamic off
  these definitions, so no separate menu/UI text needed updating.

**Mark 1 changes**, also explicit user request:
* **Damage model changed from a 50/50 reduction to a full-hit-plus-parallel-integrity-cost model**
  (`IronManDamage.mitigateMark1`): the wearer now takes the **full** raw hit (was halved), and the
  plating separately bleeds **80%** of that same amount off integrity (was 50%), in parallel. Fire/
  projectile immunity is unchanged.
* **Rocket (Z)**: damage 15 → **25**, energy cost 300 → **100**, cooldown 20 s → **25 s**, and the
  blast now **breaks blocks** (see below). The flamethrower's 2.5-dmg-every-half-second cadence was
  already exactly that (vanilla hit-invulnerability naturally throttles a per-tick `hurt()` call to
  roughly twice a second) -- no code change needed there, just confirmed by reading `AbilityHelpers.hurt`.
* **HUD heat-bar bug fixed**: the HEAT gauge had silently stopped showing for Mark 1 -- root cause was
  the v0.11.12 "minimal HUD" strip-down (`IronManHud`'s `minimalHud = "mark_1".equals(suitId)`) gating
  the heat bar behind `!minimalHud`, which hides it specifically for the ONE suit that has the
  Flamethrower bound to a slot at all. `minimalHud` is meant to hide altitude/speed/clock/target-
  readout/Phoenix status, not this suit's own core ability feedback -- the gate was simply removed from
  that one bar. It still only shows while heat is actually above ~0 (building up while firing, or
  venting back down afterwards), same as before.

**Shared change**: `IronManMissileEntity` gained an opt-in `withBreaksBlocks()` (a TNT-style
`Level.ExplosionInteraction.MOB` blast, gated on `HeroConfig.abilityTerrainDamage` like every other
terrain effect in the mod) -- used by the Mark 1/2 Rocket only; Micro-Missiles is untouched and still
never damages terrain.

`./gradlew build` green, **288** gametests pass (6 new: Mark 2 diamond armour, Mark 2 Resistance,
Mark 2 Unibeam cost, Mark 2 Charged Repulsor cost, Mark 2 mob-highlight drain, Mark 2 rocket cost; the
old `rocketAbilityDealsFifteenDamage` was renamed `mark1RocketCostsOneHundredEnergy` and now also
checks the energy spent). NOT in-world playtested. The damage-split arithmetic itself is verified by
code review only, same long-standing limitation as every other Iron Man mitigation change in this
file -- see the comment block above the "---- Mark 1 / Mark 2 ----" gametest section for why a mock
`ServerPlayer` never reaches `player.hurt()` through Fabric's `ALLOW_DAMAGE` event.

## 17s. v0.6.2 (platform regen → flat 0.1%/s)

**Suit Platform regen is now a flat 0.1% of the mark's pool per second**, for both energy and armour.
`IronManEnergy.PLATFORM_FRACTION_PER_SECOND` = 0.001. `platformEnergyPerSecond(suit)` =
`suit.energyCapacity() * 0.001`; `platformIntegrityPerSecond(suit)` = `suit.maxIntegrity() * 0.001`.
A full refill or repair of any mark takes ~1000 s (~16.7 min) regardless of pool size. This replaces
the "changes 22" / v0.6.1 model (3x → 5x the worn Arc Reactor).

`IronManEnergy.PLATFORM_REGEN_MULTIPLIER` and `IronManSuit.platformArmorRegenPerSecond()` /
`.platformArmorRegen(...)` (the Mark 1/2 platform-only fallback) are **removed** — the flat fraction
gives every mark, prototypes included, a positive rate directly.

## 17r. v0.6.1 (platform + early-mark recharge buff)

**Suit Platform regen bumped from 3x to 5x the worn passive regen** — superseded by 17s above.

**Mark 1 / Mark 2 worn recharge nudged up.** `energyRegen` Mark 1 `0.5 → 0.7`/s, Mark 2 `0.75 → 1.0`/s
(`IronManSuits`). Small quality-of-life buff for the prototype suits; the per-mark progression is
unchanged in shape (III still 1.5/s, VII still 3.0/s).

## 17q. v0.6.0 ("changes 22" follow-up)

**Suit Platform regen is now 3x the worn Arc Reactor.** `IronManEnergy.PLATFORM_REGEN_MULTIPLIER` =
3.0. `platformEnergyPerSecond(suit)` = `suit.energyRegenPerSecond() * 3`;
`platformIntegrityPerSecond(suit)` = `suit.armorRegenPerSecond() * 3`, falling back to a new per-mark
`IronManSuit.platformArmorRegenPerSecond()` when the mark has no worn self-repair at all (Mark 1 =
0.05/s, Mark 2 = 0.07/s — otherwise they would have come out at 3 × 0). The old flat
`PLATFORM_{ENERGY,INTEGRITY}_FRACTION_PER_SECOND = 1.5%/s` constants are gone.

*Deploy no longer force-repairs.* `IronManSuitPlatformBlockEntity.deployTo` used to
`setIntegrity(max)` on the way out, which made the repair rate — whatever it was set to — purely
cosmetic: any wrecked suit came off the rack in perfect condition. It now hands over the integrity
the rack has actually restored.

**Flamethrowers set fire to what they are sprayed at.** The surface-fire code had been present and
dead the whole time: it was gated on `HeroConfig.abilityFireSpread`, which defaults to `false`. That
flag exists for *incidental* fire (an Inferno fireball's trail, a Flame Dash wake), so both
flamethrowers — `IronManAbilities.flamethrowerFireOk` and Pyrokinesis's new `streamFireOk` /
`placeStreamFire` — now depend only on `abilityTerrainDamage` (`AbilityHelpers.canGrief`). The fire
is still a `TempBlocks` placement, so it is temporary and only ever replaces air.

**Mark 1 flamethrower heat capacity = 300** — `flamethrowerHeat(0.6f)` against the shared 500 base,
about 7.9 s of stream before it overheats. The Mark VII's 1.5× bar is untouched.

**Fire barely wears the armour.** `IronManDamage` special-cases `DamageTypeTags.IS_FIRE`: integrity
bleed ×0.05 and energy cost ×0.10. The wearer's own damage share is unchanged, so the suit protects
them exactly as well as before. Burning is a 1-damage tick twice a second that never stops until you
leave the flames, so the flat 90%-to-integrity rule was charging ~1.8 integrity/second for standing
in a campfire — thirty seconds alight cost a Mark 1 nearly a fifth of its entire pool.

**Stark Fabricator recharges itself, and one armour piece costs the whole buffer.**
`StarkFabricatorBlockEntity.selfRecharge` refills `FabricatorRecipes.MAX_ENERGY` (50 000) over
`SELF_RECHARGE_SECONDS` = 300 s, every tick, with no operator and no fuel. Every armour recipe's
`energyCost` is now `MAX_ENERGY`, so building a piece drains the machine flat and the next one cannot
start until it has charged all the way back up. Reactor Cores / Arc Reactors in an input slot still
work — they are now a way to skip part of that wait rather than the only power source. Component
recipes are unchanged and still cheap, so the whole tree is not paced by the recharge.

**Component costs eased.** Ingredient lists are untouched; the yields went up, on *both* routes (the
§17p table recipes and the Fabricator), so neither is cheaper than the other:

| component | was | now |
|---|---|---|
| `titanium_gold_alloy` | 1 | **2** |
| `titanium_gold_plate` | 2 | **3** |
| `servo_motor`, `micro_thruster`, `stark_circuit`, `repulsor`, `flight_stabilizer`, `targeting_module`, `missile_module` | 1 | **2** |
| `suit_computer` | 1 | 1, but 3 → **2** stark circuits |
| `advanced_arc_reactor` | 1 | 1, but 4 → **3** plates and 4 → **2** glowstone |
| `metal_plating` / `copper_wiring` / `basic_circuit` / `mechanical_parts` (table) | 2 / 4 / 2 / 2 | **3 / 6 / 3 / 3** |

A full suit needs 30 plates, 12 servo motors and 10 Stark circuits, so at one-per-run the components,
not the suit, were the entire build.

**Component textures redrawn** — `scratchpad/gen_changes22_textures.js`. The originals were all
~110-byte flat rounded squares in slightly different greys and golds, i.e. genuinely
indistinguishable in a nine-slot Fabricator tray. All 18 are now separated on three axes at once:
silhouette (disc / cylinder / flat plate / stacked sheets / board / missile rack / cone / gyroscope
…), hue, and the placement of a single bright accent.

**The accidental suit summon is fixed.** The *ground* half of the double-tap-jump gesture
(`Project HeroModClient.handleDoubleJump`) fired on any two jump presses inside 7 ticks — which is just
running, or mashing jump to get moving after a knockback. That is the "an armour gets called to me
when I get hit" report. It now requires **sneak + double-tap jump**. (A double-tap that fires nothing
also leaves the timer at 0, so in a rapid string of jumps *every* tap counted as a double-tap.) The
airborne flight half was always safe — ordinary movement never puts two jump presses in the air
inside the window — and is unchanged. `C` remains the ordinary way to call the armour.

**The Repulsor is wearable and fireable.** `IronManItems.REPULSOR` is now a
`RepulsorItem extends ArmorItem` (`Type.BOOTS`, material `IronManArmorMaterials.REPULSOR_BOOTS` —
1 armour point, **empty layer list** so nothing is drawn over the player). Same item id, same stack
size, same recipes, same role as a Fabricator component.

* *Flight* — `RepulsorBoots`, deliberately its own system with its own `REPULSOR_BOOTS_FLYING`
  attachment rather than another branch inside `IronManFlight`. Suit flight is defined entirely in
  terms of a worn `IronManSuit` (its speed, acceleration, drain multiplier, altitude ceiling,
  manual-flight flag, per-tick energy spend, integrity failure and systems lockout); none of that
  exists for a pair of boots. Exactly half the Mark 2's numbers: speed 0.5, acceleration 0.04, capped
  at 15 m/s. Airborne double-tap jump toggles it, it lands itself on ground contact, and
  `clearStale` takes the ability bit back if the boots come off mid-air. No energy cost and no Tony
  Stark power required.
* *Blast* — right-click and hold. After `WINDUP_TICKS` = 20 (the Mark 2's own `repulsorWindup(20)`,
  with the same spark-and-rising-hum spin-up) it calls `IronManAbilities.fireHandRepulsor`, which
  routes into the very same `fireRepulsor` the suits use at the Mark 2's damage — so it is literally
  the Mark 2's shot, beam, knockback and glass-breaking. 8-tick item cooldown afterwards, matching
  the Mark 2's post-shot cooldown. Deliberately **no durability**: durability would force the max
  stack size to 1, and the armour recipes consume Repulsors two and four at a time.

**Zombie Raid / Gravebound HUD moved to the bottom-right** (`RaidHud`) — see
`docs/ZOMBIE_RAID_REFERENCE.md`.

## 17o. v0.4.13 ("changes 21")

**Blank Blueprint progression.** Mark blueprints are no longer crafted or fabricated individually.
The one craftable blueprint is `IronManItems.BLANK_BLUEPRINT` (`projecthero:blank_blueprint`,
`2 paper + basic_circuit + redstone`, no Tony Stark gate). Right-click it (`BlankBlueprintItem.use`,
sneak or not) → server sends `IronManBlueprintPickerPayload` → client opens `BlankBlueprintScreen`
listing every mark with a blueprint in progression order. Pick → `IronManBlueprintChoicePayload` →
`TonyStark.stampBlueprint` re-validates, consumes one blank, hands over that mark's blueprint.

*Linear gate:* `IronManItems.MARK_ORDER` = `mark_1, mark_2, mark_iii, mark_4, mark_v, mark_6,
mark_vii, mark_8` (v0.15.9: + the Mark 8). A mark's blueprint unlocks only once **every piece of the previous mark** is built
(`IronManItems.prerequisiteSuit`). Piece tracking piggybacks on `TonyStarkState.builtSuits`: it now
holds both the bare suit id (a fully-built mark, what `hasBuilt` / suit-up / summon read — filter with
`TonyStark.builtSuitIds`) **and** per-piece markers `suitId + "/" + pieceName`. `TonyStark.recordSuitPiece`
adds a marker on every Stark Fabricator armour completion and (for the table-built Mark 1)
`IronManArmorItem.onCraftedBy`; the fourth marker promotes the bare id in and advances `techLevel`.
Kept as one set so the persistence codec stays at its 16-field ceiling. `markBuilt` still exists as
the "whole suit at once" convenience for commands/tests.

*Tech-level gate removed from the Fabricator.* Every component and armour recipe in
`FabricatorRecipes` is now `requiredTechLevel 0` — the Blank Blueprint chain (which mark's blueprint
sits in the slot) is the sole progression gate. This also fixes a latent dead-end: components were
tech-1 and armour tech-1..3, but the only way to raise tech was to fabricate a chestplate, which
needed those very components. Armour is produced **only** via the selected-piece path (which requires
the matching mark's blueprint in the slot); the fallback loop in `find()` never returns armour.
`armorSet`'s per-mark int is now `timeTier` (fabrication-time scaling only). Removed:
`mark_v_blueprint` / `mark_vii_blueprint` Fabricator recipes, `modular_armor_controller` /
`nanotech_matrix` recipes (their Mark 42/50 consumers are gone), all `data/projecthero/recipe/
mark_{1,2,4,6,iii}_blueprint.json`.

`TonyStark.grant` now hands a **Blank Blueprint** instead of the Mark III Blueprint.

**Mob highlight follows the helmet.** `IronManSuitTicker.tick` drops the `mobHighlightOn` toggle the
instant an Iron Man helmet is no longer worn (`suitId == null || !IronManArmor.hasHelmet`), not just
when the whole suit powers down — so docking a suit into a Suit Platform, or pulling only the helmet,
turns it off immediately.

**Stark Fabricator screen widened + wraps.** `imageWidth 176 → 200`, `imageHeight 222 → 248`, player
inventory pushed to `y+164` (menu slot coords match). The status line (`idle_hint` / `pick_piece` /
`fabricating`) is now `font.split`-wrapped to the panel width instead of overflowing the right edge;
the energy gauge moved to the right margin and the piece/`View more` button band moved down so it no
longer collides with the inventory label.

## 17p. v0.4.14 ("changes 22")

**Every advanced Stark component now has a normal crafting-table recipe**, in addition to its Stark
Fabricator recipe. Goal: every Iron Man armour set is fully survival-obtainable *and* discoverable in
a recipe viewer (JEI/EMI never saw the in-code `FabricatorRecipes`, so servo motors / suit computers
/ etc. looked uncraftable). New `data/projecthero/recipe/*.json` (all `category: misc`, no Tony Stark
gate — components were always "deliberately open" per §on `IronManCrafting`):

| component | table recipe |
|---|---|
| `titanium_gold_alloy` | shaped: 3 gold + 3 iron + 1 metal_plating |
| `titanium_gold_plate` (×2) | shapeless: 2 titanium_gold_alloy + 1 metal_plating |
| `servo_motor` | shapeless: 2 mechanical_parts + 1 copper_wiring + 1 redstone |
| `micro_thruster` | shapeless: 1 servo_motor + 2 metal_plating + 1 blaze_powder |
| `stark_circuit` | shapeless: 2 basic_circuit + 1 gold_ingot + 1 redstone |
| `repulsor` | shaped: 2 redstone_block + 1 diamond + 1 stark_circuit |
| `flight_stabilizer` | shaped: 1 amethyst_shard + 2 servo_motor + 1 micro_thruster |
| `targeting_module` | shapeless: 1 basic_circuit + 1 stark_circuit + 1 ender_eye |
| `suit_computer` | shaped: 3 stark_circuit + 1 targeting_module + 1 amethyst_shard |
| `advanced_arc_reactor` | shaped: 4 titanium_gold_plate + 2 glowstone + 2 stark_circuit + 1 diamond_block |
| `missile_module` | shaped: 2 stark_circuit + 4 gunpowder + 1 servo_motor + 2 metal_plating |

Ingredient lists mirror the `FabricatorRecipes` entries (with `advanced_arc_reactor` trimmed from
`4 plate + 2 circuit + 1 diamond_block + 4 glowstone` = 11 items to fit a 3×3). The Fabricator
recipes are unchanged and still valid — the table is just a second route.

*What still needs the Stark Fabricator:* the Mark 2 / III / 4 / V / 6 / VII **armour pieces**
themselves (only the Mark 1 is table-craftable, by design — the Fabricator + Blank Blueprint chain is
the intended progression gate). `modular_armor_controller` / `nanotech_matrix` stay recipe-less —
dead items with no consumer since the Mark 42/50 removal.

**Full survival chain (verified):** Arc Reactor (table) → Tony Stark power → Reactor Core (table) →
Stark Fabricator + Suit Platform (table) → charge the Fabricator with Reactor Cores/Arc Reactors →
basic + advanced components (table) → Blank Blueprint (table), stamp Mark 1 → build all 4 Mark 1
pieces (table) → Mark 2 blueprint unlocks → fabricate Mark 2 … linear through Mark VII.

## 17n. v0.4.12 ("changes 20")

**No suit is craftable without the Tony Stark power.** The Fabricator and the suit platform already
refused to run for a player failing `TonyStark.hasPower`, but the four Mark 1 pieces ship as plain
`minecraft:crafting_shaped` recipes, so anyone with iron and a basic circuit could build the starter
suit at a workbench — and then only discover it was useless when `IronManArmor.enforce` ejected it.
`com.projecthero.mod.ironman.IronManCrafting` is the policy (`requiresTonyStark` = any
`IronManArmorItem` or the Mark V suitcase) and `mixin.CraftingMenuMixin` enforces it by blanking the
result slot.

The mixin targets `CraftingMenu.slotChangedCraftingGrid`, the single static helper vanilla routes
**both** grids through — the 3×3 table and the player's 2×2 inventory grid — so one injection covers
hand-placed, shift-click and recipe-book crafts. It is server-only, so the gate is authoritative. It
injects at TAIL (vanilla has already resolved the recipe, so the check is a plain "is this a suit?"
question about a finished stack) and therefore has to repeat vanilla's client resync —
`setRemoteSlot` + a fresh `ClientboundContainerSetSlotPacket` — or the client would keep showing a
phantom suit in a slot the server considers empty. A throttled action-bar message
(`message.projecthero.ironman.craft_requires_tony_stark`, once per 60 ticks) explains the empty slot.

**Deliberately still open:** the Arc Reactor (it is what *grants* the power — gating it would make the
whole tree unreachable), the components, the blueprints and the suit platform block.

**Faceplate now actually reveals the wearer's skin.** "changes 19" hid only the geo's `faceplate`
bone, but `crimson_vanguard`'s `helmet` bone is two complete 8×8×8 boxes around the head (inflate 0.2
and 0.45), each with its own north face, while `faceplate` is just a thin 0.45-deep slab in front of
them. Hiding the slab peeled off the outer visor and left two solid helmet walls over the face, so
pressing **H** looked like it did nothing. `SuperheroArmorRenderer.setHelmetHidden` now hides the
`helmet` shell *and* the `faceplate` visor together, i.e. the helmet retracts.

Both bones are named explicitly rather than hiding their shared `armorHead` parent: GeckoLib's
`GeoBone.setHidden` only suppresses that bone's *own* cubes (children need `setChildrenHidden`), and
`armorHead` is a cubeless container bone, so hiding it would have done nothing.

`PlayerModelMixin` also stops suppressing the skin's second layer (`model.hat`) while the helmet is
retracted — that suppression exists to stop the overlay fringing through the fitted suit shell, and
with no shell on the head it was stripping the wearer's hair/hat off the face the toggle just exposed.

**Tests:** `ironManSuitIsNotCraftableWithoutTonyStark` (drives a real `CraftingMenu` through the
mixin, before and after `TonyStark.grant`), `ironManCraftingGateCoversSuitsOnly`,
`ironManFaceplateOnlyOpensWhileArmored`. 107 gametests total.

---

## 17m. v0.4.10 ("changes 19")

**Protocol Phoenix cooldown 5 min → 20 min** (`ProtocolPhoenix.COOLDOWN_TICKS = 1200 * 20`).

**Helmet faceplate** (`com.projecthero.mod.ironman.IronManFaceplate`) — pressing **H** while wearing any
Iron Man armour opens/closes the visor, revealing the pilot's face. `ModAttachments.IRON_MAN_FACEPLATE_OPEN`
(synced to all, non-persistent). Client H handler (`Project HeroModClient.handlePowerSelect`) sends
`IronManActionPayload.TOGGLE_FACEPLATE` instead of opening the power wheel when an IM piece is worn.
`SuperheroArmorRenderer.applyBoneVisibilityBySlot(HEAD)` hides the geo's helmet bones while open (see
"changes 20" -- hiding `faceplate` alone left the helmet shell covering the face).
`IronManSuitTicker` calls `IronManFaceplate.reconcile` each tick so it closes when the armour comes off.

**C auto-equips an inventory suit** — `IronManSuitCall.autoEquipInventorySuit`: plain **C** while
unarmoured, when a whole suit's four pieces are in your inventory, puts it straight on (prefers the
last active suit, then highest tech). **Sneak + C** (or no complete suit in the pack) still opens the
call-armour picker. Wired in `AbilityRouter` (the SLOT_6 intercept) and `IronManAbilityManager`.

**Stark Fabricator "View more" is a proper modal** (`StarkFabricatorScreen.renderInfoOverlay`) — the
screenshot bug was `GuiGraphics.fill` drawing *behind* the item icons (which render at a high Z). Now:
pushed to Z 400 (above icons), a **fully opaque** frame, the screen dimmed behind it, header + `[x]`,
and the body is **scissored + scrollable** (mouse wheel; a scrollbar appears when needed) so content
can never spill past the frame. Any click closes it. `imageHeight` was already bumped to 222 in
"changes 18" so the piece buttons no longer overlap the output slot.

**Only the Mark 1 is table-craftable** — deleted `data/projecthero/recipe/iron_man_mark_{2,iii,4,6}_*.json`;
added Fabricator armour recipes for `mark_2` / `mark_4` / `mark_6` in `FabricatorRecipes.armorSet` (all
tech 0, so their existing tier-0 blueprints gate them, not a tech level). New
`FabricatorRecipes.hasArmorRecipes(suitId)` (true for everything except `mark_1`) drives the
Fabricator's per-piece picker visibility.

**Mark 5 Blade ability** (`com.projecthero.mod.ironman.IronManBlade`, `IronManAbilities.BLADE`) —
replaces Flare in slot 3 (X). Toggle: press X to extend energy blades from both gauntlets, X again to
retract. While extended: **+4 melee** (fixed-id transient `ATTACK_DAMAGE` modifier, reconciled each
tick in `IronManBlade.tick`), **cannot place blocks** (`Project HeroMod`'s `UseBlockCallback` vetoes a
`BlockItem` use, read via the synced `ModAttachments.IRON_MAN_BLADES` so it fires client-side too),
and bright `ENCHANTED_HIT`/`END_ROD` blade FX from both gauntlets. Retracts on suit shutdown / power
loss / overload / zero energy. HUD shows `GAUNTLET BLADES ENGAGED (+4 melee)`. (Blades are an FX
representation, not new model geometry — a follow-up if the user wants real cubes.)

**Mark 7 texture** rebuilt cleanly (`scratchpad/gen_changes19.js`): reconstructed from the untouched
`mark_iii.png` + the silver-forearm pixels from `mark_6.png`, then **only true-red pixels** dimmed
(× 0.55 R, red clearly dominant + both other channels low). Gold, silver and blue are exactly as
before — the "changes 18" script had over-dimmed the gold.

`./gradlew build` green (**104** gametests), `runClient` boot clean. New tests:
`changes19FaceplateAndBlades`, `changes19CallAndFabricatorRecipes`; updated `markVRedefinedAsMovieMarkFive`,
`mark1And2AreRegisteredAndCraftableAtTechZero`.

## 17l. v0.4.9 ("changes 18")

**Per-mark stat rebalance** (`IronManSuits`). New `IronManSuit` fields + builders:
`energyRegen(perSecond)` (worn Arc Reactor trickle, now a flat per-mark figure via
`IronManEnergy.tickRecharge` — the old 0.1%-of-capacity fraction is gone), `armorRegen(perSecond)`
(worn self-repair of integrity — **new**: Mark III+ now slowly self-repair while worn, via
`IronManEnergy.tickArmorRegen`, called next to every `tickRecharge`; Mark 1/2 = 0, platform only),
`flightDrain(multiplier)` (scales the new tiered flight cost).

| Mark | Integrity | Energy cap | Energy regen /s | Armour regen /s | Melee (`strength`) | Flight drain × |
|---|---|---|---|---|---|---|
| 1 (`mark_1`)   | 300 | 3000  | 0.5 | – | 4 | 0.55 (also `flight(0.75,0.055)` = 25% slower) |
| 2 (`mark_2`)   | 420 | 4500  | 0.75 | – | 5 | 0.9 |
| 3 (`mark_iii`) | 600 | 7500  | 1.5 | 0.03 | 6 | 1.0 |
| 4 (`mark_4`)   | 700 | 8500  | 1.8 | 0.04 | 6 | 1.05 |
| 5 (`mark_v`)   | 550 | 8000  | 1.6 | 0.03 | 5 | 0.90 |
| 6 (`mark_6`)   | 800 | 10500 | 2.6 | 0.05 | 7 | 1.1 |
| 7 (`mark_vii`) | 950 | 12000 | 3.0 | 0.06 | 7 | 1.15 |

**Tiered flight energy cost** (`IronManFlight.flightCostPerTick`): hover **10/s**, walk-flight (holding
a movement key) **20/s**, sprint-flight **30/s**, supersonic **45/s** — each × the mark's
`flightDrainMultiplier()`. This *replaces* `flightEnergyCost` + `energyCostMultiplier` for flight
(`SUPERSONIC_FLIGHT_COST_MULTIPLIER` is now vestigial).

**Suit Platform regen ×5**: `IronManEnergy.PLATFORM_ENERGY/INTEGRITY_FRACTION_PER_SECOND` 0.003 →
**0.015** (1.5%/s each).

**Ability energy costs** (`IronManAbilities`): repulsor **80** (was 50), charged repulsor **250** (was
100) and now **3× the damage** (`CHARGED_REPULSOR_DAMAGE_MULTIPLIER`, was ×1.6), unibeam **700**
total (was 500), rocket **300** (was 400), repulsor shield **40/s** (`BARRIER_ENERGY_PER_TICK` 8 → 2),
wrist laser **500** (was 400).

**Micro-Missiles fire one at a time** (`IronManAbilities.tickMicroMissiles`, ticked from
`IronManSuitTicker`): one press pays the whole volley up front and arms
`TonyStarkState.pendingMissiles` (transient, in `copy()`); a missile launches every
`MICRO_MISSILE_STAGGER_TICKS` (4) along the *current* look vector, so each lands and blasts on its own
i-frame window instead of the salvo hitting once for 8 damage. Cleared by `shutDownAllSystems`.

**Night Vision now clears the instant the helmet comes off** — `IronManSuitTicker.clearHelmetNightVision`
(called from `applyHelmetOptics` when the helmet is missing, and from the no-suit / no-power early
returns). Our optic is the only ambient, no-icon, ≤400-tick Night Vision so it never nukes a potion/beacon one.

**Mob highlight** (`EntityGlowMixin.projecthero$ironManHighlightDecision`): while the viewer wears an Iron
Man helmet the mixin now takes an **authoritative yes/no** for every enemy (or, for Mark 6/7's
coloured glow, every living entity) inside the suit's `targetScanRange` — returning `false` kills a
stale outline the frame the toggle goes off. Still purely per-viewer (client-only, no server GLOWING).

**HUD** shows the in-game clock + day count (`TIME hh:mm   DAY n`) under the coordinate line.

**Arc reactor** on the bare chest sits ~0.08 higher (`ArcReactorLayer` translate 0.30 → 0.22).

**Flying suit pieces render the 3D model** — `IronManSuitPartRenderer` now equips the piece on a
reusable invisible client `ArmorStand` and renders that (same trick as `IronManSuitPlatformRenderer`),
so a courier looks exactly like the worn GeckoLib suit instead of a spinning inventory sprite.

**Stark Fabricator per-piece picker** — a suit blueprint (`BlueprintItem.suitId()`, wired for every
mark) in the blueprint slot shows a button column (Helmet / Chest / Legs / Boots) on the right of the
`StarkFabricatorScreen`; picking one (`StarkFabricatorMenu.clickMenuButton` 1–4 →
`StarkFabricatorBlockEntity.setSelectedPiece`, synced as ContainerData index 4) makes that piece's
armour recipe the only armour recipe `FabricatorRecipes.find(container, tech, selectedPiece)`
considers, and the 3×3 grid shows its components as greyed **ghost** stacks in the blanks. A **View
more** button opens a panel listing every component in words plus the finished suit's stats. (Only
`SUIT_IDS` — mark_iii/v/vii — have Fabricator armour recipes, so the picker only shows for those.)

**Power Suppressor** (`com.projecthero.mod.item.PowerSuppressorItem`, `ModItems.POWER_SUPPRESSOR`) — a
survival-craftable item (`AAA / ESE / AAA` = 6 amethyst shard + 2 echo shard + fermented spider eye).
**Sneak + use** permanently strips **every** power at once: `TonyStark.revoke`, the full
`/heropower revoke all` teardown for experimental powers, and `Worthiness.setScore(0)`. Refuses while
an Iron Man suit is worn; a plain (non-sneak) use just prints the confirm hint. In the Superheroes tab.

**Mark 7 texture** (`textures/armor/mark_vii.png`) regenerated with the red pulled down (× 0.60 R on
red-dominant pixels) — `scratchpad/gen_changes18.js` (hand-rolled PNG codec; also emits
`power_suppressor.png`).

`./gradlew build` green (102 gametests), `runClient` resource reload clean. New/updated tests:
`microMissilesFireOneAtATime`, `changes18SuitTuning`, `powerSuppressorStripsEverything`;
`markThreeIntegrityPoolIsFifteenHundred`, `ironManSuitGrantsStrengthProRata`,
`markFourIsRegisteredWithWristLaser`, `markVRedefinedAsMovieMarkFive`,
`wornReactorTrickleIsTenthOfAPercent`, `markSixAndSevenAreConfigured`,
`repulsorEnergyCostsAreFlatFiftyAndHundred`, `supersonicFlightRework`,
`suitAutoRecoversToPlatformOnDeath`, `carriedOnlySuitIsRecoveredOnDeathToo`.

## 17k. v0.4.8 ("changes 17")

**Protocol Phoenix** — a passive emergency-resurrection ability on the Tony Stark power
(`com.projecthero.mod.ironman.ProtocolPhoenix`). Fired from `ServerLivingEntityEvents.ALLOW_DEATH`
(before `recoverSuitOnDeath`): if a Tony Stark player would die, is **not** already in a complete
suit, and Phoenix is off its **5-minute** cooldown (`TonyStarkState.phoenixReadyAt`, in the synced
CODEC), the death is cancelled Totem-of-Undying style (`level.broadcastEntityEvent(player,(byte)35)`
+ `TOTEM_USE`). The player enters an incapacitated state (`TonyStarkState.phoenixEmergencyUntil`,
**transient** — server-authoritative, client driven by action-bar messages): invulnerable
(`IronManDamage` returns false), Slowness 251 / Blindness / Weakness / mining-fatigue refreshed every
tick, pinned in place, jump/attack/break/place/use/interact all vetoed via Fabric interaction
callbacks + an `AbilityRouter` guard (`ProtocolPhoenix.incapacitated`). `selectBestSuit` reuses
`IronManSuitCall.assemblableSuits` (= the C-key picker's `gather`) filtered to ≥25% energy / ≥10%
integrity and ranked mark → integrity% → energy% → sum; inventory suit → `beginSuitUp`, platform suit
→ `IronManSuitCall.execute`. On the full suit equipping: end the state, restore to **5 hearts**, drain
**20% of max energy** + **10% of max integrity**. 30 s failsafe (extends while a suit-up / pending
call is genuinely in progress) → `failSafe` releases the player alive at ≤3 hearts. Cooldown starts on
activation and survives death/relog/dimension/armour-drop. HUD shows `PHOENIX: mm:ss` / `PHOENIX:
READY`. `clearEmergency` on JOIN / AFTER_RESPAWN.

**Mark XLII & Mark L removed** — suit defs, armour items, materials, blueprints, Fabricator recipes,
creative entries, textures and lang all gone. `SUIT_IDS` = `mark_iii/mark_v/mark_vii`; tech tree tops
at Mark VII (tech 3). 7 suits total.

**New `IronManSuit` fields ("changes 17"):** `airTankSeconds` (0 = none), `helmetNightVision`
(default true, `.noHelmetNightVision()`), `fallDamageFraction` (0 = immune; Mark 1 = 0.20),
`waterMoveMultiplier` (Mark 1 = 0.5), `ceilingFreeze` (Mark 2), `flamethrowerHeatMultiplier`
(Mark 7 = 1.5), `coloredEntityGlow` (Mark 6 & 7).

* **Night vision** — every helmet **except Mark 1's** grants ambient Night Vision while worn
  (`IronManSuitTicker.applyHelmetOptics`).
* **Air tanks** (`IronManAirTank`, ticked from `IronManSuitTicker`; `TonyStarkState.suitAir` 0..1 in
  the CODEC): Mark 2 = 120 s, Mark III/IV = 180 s, Mark VI = 300 s, Mark VII = 420 s. Drains while
  `isUnderWater()` (holds `setAirSupply(max)`), refills **3×** as fast out of water. HUD `AIR` bar
  when below full.
* **Mark 1** — heavy prototype: **80% (not 100%)** fall-damage reduction with boots
  (`IronManDamage` fall branch reads `fallDamageFraction()`), **can't breathe underwater** (no
  tank), **50% slower in water** (Slowness III while a full suit is worn + `isInWater()`).
* **Mark 2** — hitting the Y150 ceiling now also gives **Freeze for 4 s** + a hard systems lockout
  (`IronManSuitTicker`, `TonyStarkState.ceilingFreezeUntil` / `wasAboveCeiling`, `setTicksFrozen`).
* **Mark 6 / Mark 7 "coloured entity glow"** — the highlight toggle now outlines **every** nearby
  entity, coloured by type in `EntityGlowMixin` (new `getTeamColor` `@Inject`): hostile **red**,
  player **yellow**, else **blue**. Every other mark's toggle stays hostiles-only, default colour.
  Mark 7's old always-on `passiveHighlight(50)` is gone — it's a **weapon-wheel toggle** now.
* **Mark 7 model** — `textures/armor/mark_vii.png` regenerated = `mark_iii` + silver forearms only
  (no knee line, no triangular reactor — unlike Mark 6). `scratchpad/imglib.js` (hand-rolled PNG
  RGBA codec) + a 2-rect blit from `mark_6.png`.
* **Mark 7 weapon wheel** — 6 sectors now: the 5 X-bindings **+ an "Entity Glow" toggle**
  (`IronManAbilities.ENTITY_GLOW_TOGGLE` / `WEAPON_WHEEL_SECTORS`; `ModNetworking` special-cases it →
  `toggleEntityGlowFromWheel`). **Mouse hit-test fixed** — `IronManWeaponWheelScreen` adds
  `+ π/sectors` to the hover angle so each drawn box sits in the middle of its own wedge (was half a
  wedge off).
* **Mark 7 supersonic flight reworked** — `SUPERSONIC_TICKS` 5 s → **20 s**; **early cancel** on a
  second press; **10 s cooldown starts on end** not activation (`IronManAbilities.endSupersonic`,
  called on re-press / 20 s timer in `IronManFlight.tick` / `shutDownAllSystems`); burns **3×** flight
  energy (`SUPERSONIC_FLIGHT_COST_MULTIPLIER`); disengage message `supersonic_offline`.
* **Mark 7 flamethrower heat bar** — the weapon-wheel flamethrower now shows the HUD `HEAT` bar
  (gated on `suit.hasWeaponWheel()` too), and its ceiling is **1.5×** the base
  (`IronManAbilities.flamethrowerMaxHeat(suit)`).
* **Sprint-fly hand particles** — `IronManFlightFxClient` reworked with an end-to-end derivation of
  where the hand actually renders (arms-straight-down + `PlayerRendererMixin`'s `Axis.XP(-lean)` about
  the feet): `hand = feet + right·±0.32 + up·(0.74·cos lean) + forward·(0.74·sin lean)`, ×
  `player.getScale()`.
* **Low-suit alert** — `IronManHud` blinks `SUIT CRITICAL — FIND COVER AND REPAIR THE ARMOUR` while
  energy% or integrity% is under **35%**.
* **Creative** — a dedicated **Iron Man** tab (`ModCreativeTab.IRON_MAN`, key `projecthero:iron_man`)
  holding *everything* Iron Man: Arc Reactor, the Stark Fabricator + Suit Platform blocks, the
  reactor core + Mark V Suitcase, every blueprint, every component (basic → advanced), and all the
  armour pieces Mark I → II → III → … via `IronManItems.armorPiecesByMark()` (sorts
  `IronManSuits.all()` by `markNumber()`). **v0.6.19:** none of this appears in the main Superheroes
  tab any more — the Iron Man tab is the only place to find it. (Superseded the old armour-only "Iron
  Man Armour" tab.) The C-key call picker (`IronManSuitCall.gather`) still uses the same mark order.

`./gradlew build` green (**104** gametests), `runClient` boot clean. New tests:
`markOneIsAHeavyPrototype`, `airTanksAreConfigured`, `supersonicFlightRework`,
`protocolPhoenixCooldownState`; updated `ironManSuitsAndRecipesRegistered` (9→7),
`markThreeIntegrityPoolIsFifteenHundred`, `advancedMarksCarryMobHighlightInsteadOfTargeting`,
`markSixAndSevenAreConfigured`.

## 17j. v0.4.7 ("changes 16")

**Suit Platform display is authoritative now.** `IronManSuitPlatformBlockEntity` implements
`getUpdateTag` + `getUpdatePacket`, and `afterContentsChanged()` calls `sendBlockUpdated`, so the
Hall-of-Armor render always matches what is really racked -- it used to only refresh when the GUI was
opened (menu slot sync), so a called-away suit stayed on show and a full platform read empty after a
relog. `store()` routes through `afterContentsChanged()` too.

**Suit Platform renders the armour model, not item icons.** `IronManSuitPlatformRenderer` now puts
the four stored pieces on an invisible, slowly-rotating client `ArmorStand` above the platform (one
reusable stand per BE in a `WeakHashMap`), so the GeckoLib suit shows exactly as it does when worn.

**Charge rates are percentage-based ("changes 16"):**
* Worn Arc Reactor trickle = **0.1% of the suit's energy capacity / second**
  (`IronManEnergy.WORN_TRICKLE_FRACTION_PER_SECOND`); never touches integrity.
* Suit Platform = **0.3% of energy capacity / second** + **0.3% of max integrity / second**
  (`SUIT_ENERGY_FRACTION_PER_TICK` / `SUIT_INTEGRITY_FRACTION_PER_TICK`, mirroring
  `IronManEnergy.PLATFORM_*_FRACTION_PER_SECOND`). Integrity still repairs **only** on a platform.

**Per-suit energy cost multiplier.** `IronManSuit.energyCostMultiplier()` (default 1.0) scales every
ability + flight spend, via new `IronManAbilities.pay()` / `canPay()` helpers and inline factors in
the per-tick drains (barrier / unibeam / flamethrower / flight). Mark 6 & 7 = 0.6.

**Per-suit flight speed cap.** `IronManSuit.maxFlightSpeedMps()` (0 = uncapped) -- `IronManFlight.tick`
clamps horizontal velocity to it. Mark 6 & 7 = 30 m/s (with `flight(1.7, 0.14)` so they can reach it).

**Mark 4:**
* Overload lockout **15 s &rarr; 30 s** (`OVERLOAD_TICKS`).
* Overloaded suit can no longer fire a repulsor: the overload guard in `IronManAbilities.trigger`
  now blocks **both** key edges (a blocked press used to still leave a release that fired the shot).
* HUD overload readout is a label line + a full-width `wideBar` below it -- the long
  "OVERLOADED SYSTEMS" text and the bar no longer overlap. Same treatment for the wrist-laser timer.

**New suit -- Mark VI (`mark_6`):** tech-0 craftable primitive (in `PRIMITIVE_SUIT_IDS`). Mark 4's
loadout **minus the wrist laser** (= Mark III's ability set). Integrity **450**, energy **14,000**,
360-degree Repulsor Shield (`IronManSuit.fullBodyShield()` -- `IronManDamage` skips the frontal-arc
gate, `tickBarrier` draws a sphere), 30 m/s flight, 0.6x energy cost. Grey-accented + silver-forearm +
knee-line + **triangular arc reactor** texture (repaint at the geo's reactor UV [22,21]). New material
`IronManArmorMaterials.MARK_6`, blueprint `MARK_6_BLUEPRINT`, four normal-table recipes.

**Mark VII redefined as the movie Mark 7** (kept id `mark_vii` + `MARK_VII_BLUEPRINT` + Fabricator
tech-3 slot, so the III&rarr;V&rarr;VII&rarr;XLII&rarr;L tree is intact). Now: integrity **550**,
energy **15,000**, 7 total unarmed damage (`strength(6)`), full-body shield, 30 m/s flight, 0.6x
energy cost, and:
* **Passive entity highlight** -- `IronManSuit.passiveHighlight(50.0)`. `EntityGlowMixin` outlines
  *every* living entity within 50 blocks whenever the suit is powered -- no V toggle, no hostile-only
  filter.
* **Weapon wheel** -- slot 5 (V) = `IronManAbilities.WEAPON_WHEEL` (sends `IronManWeaponWheelPayload`
  S2C with `""` &rarr; opens `IronManWeaponWheelScreen`, a radial menu); slot 3 (X) =
  `WEAPON_WHEEL_SLOT`, which dispatches to whatever `TonyStarkState.weaponWheelChoice` (synced,
  default `micro_missiles`) holds. Options: **micro missiles / flamethrower / wrist laser / rocket /
  supersonic flight** (`WEAPON_WHEEL_OPTIONS`). Picking sends `IronManWeaponWheelPayload(id)` C2S,
  re-validated in `ModNetworking`.
* **Supersonic flight** (`SUPERSONIC_FLIGHT`) -- a 5 s burst: strong forward drive along the look
  vector, speed cap raised to 80 m/s (`supersonicSpeedCap` read in `IronManFlight.tick`), 300 energy,
  12 s cooldown. `TonyStarkState.supersonicUntil` (transient).

The one-shot wrist laser now reloads on **any** platform dock (was gated on `hasWristLaser()`), so a
Mark 7 that bound it on the wheel reloads too.

Gametests updated: suit count 8&rarr;9, `markThreeIntegrityPoolIsFifteenHundred` (mark_6=450,
mark_vii=550), `advancedMarksCarryMobHighlight...` drops mark_vii, `wornReactorTrickle...` renamed to
`...IsTenthOfAPercent`. New: `markSixAndSevenAreConfigured`, `cheapSuitSpendsLessEnergy`,
`overloadedSuitCannotFireRepulsor`. **95 gametests pass**, `./gradlew build` green, `runClient`
resource reload clean (BER + weapon-wheel screen not eyeballed in a running client).

## 17i. v0.4.6 ("changes 15")

**Charge rates rebalanced.** Worn Arc Reactor trickle is now **0.5 energy/second** (`IronManEnergy
.WORN_TRICKLE_PER_TICK` = 0.025/tick) and never touches integrity. A Suit Platform now gives a docked
suit **5 energy/second** (`SUIT_ENERGY_REFILL_PER_TICK` 0.25/tick) and **2 integrity/second**
(`SUIT_INTEGRITY_REFILL_PER_TICK` 0.10/tick). `IronManEnergy.PLATFORM_REFILL_PER_TICK` mirrors the
platform energy figure (0.25).

**"Not enough energy" now names the cost.** `IronManAbilities.noEnergy(player, required)` shows
`message.projecthero.ironman.not_enough_energy` -- "Not enough suit energy -- this ability needs N" --
wherever a spend is refused for a known cost (repulsor, charged repulsor, shield, missiles, unibeam,
punch, rocket, flare, timed flight, wrist laser).

**Calling a suit over other armour** now visibly stows that armour: `IronManSuitUpManager.evictSlot`
routes a non-Iron-Man piece to the main inventory (hotbar only as a fallback, ground only if truly
full) and messages `armour_stowed` / `armour_dropped` as each Iron Man piece arrives.

**Blueprints for every craftable mark.** New `MARK_1_BLUEPRINT` / `MARK_2_BLUEPRINT` /
`MARK_4_BLUEPRINT` items (tier 0 -- collectible + Fabricator-enabling, **not** a gate on the
normal-table armour recipe), craftable `2 paper + basic_circuit + redstone` like the Mark III
blueprint. All in the creative tab. Pattern to keep: **every new mark gets a blueprint item + a
blueprint recipe + (for craftable marks) four normal-table armour recipes**, wired through
`IronManItems` + `data/projecthero/recipe/`.

**Mark 1 flight burst (X):** ends on a **13 s cooldown** (`IronManAbilities.TIMED_FLIGHT_COOLDOWN_TICKS`
+ new `endTimedFlight`, called from `IronManFlight` on both timer-expiry and early landing, and from
`IronManSuitTicker.shutDownAllSystems`). `TonyStarkState.timedFlightUntil` is now **synced** (moved
out of the transient block, into the CODEC) so the HUD draws a `FLIGHT` remaining bar.

**Mark 2 texture** regenerated brighter -- blacks -> mid grey, greys -> cool silver, crimson dulled
to steel; the movie Mark II silver look. (`scratchpad/gen_changes15.js` over `armor/mark_iii.png`.)

**Mark 3 (mark_iii):** `strength(9 -> 5)` -- **6 total unarmed damage** (5 + vanilla's base 1).

**New suit -- Mark IV (`mark_4`):** tech 0 craftable primitive (in `PRIMITIVE_SUIT_IDS`), integrity
**400**, energy **13,000**, Mark III's exact ability layout. Grey-accented recolour of the Mark III
armour + item textures (`gen_changes15.js`). New `IronManArmorMaterials.MARK_4`. Recipes:
`data/projecthero/recipe/iron_man_mark_4_*` (iron + basic circuits, diamond in the chest) + a blueprint.
* **Wrist laser (sneak + V):** `IronManSuit.wristLaser()` flag + `IronManAbilities.WRIST_LASER`.
  Sneaking and pressing the V (mob-highlight) slot fires a thin, terrain-carving **red** beam (beam
  `kind 3` in `IronManBeamClient`) -- `WRIST_LASER_DAMAGE_PER_TICK` 10 gated by i-frames to ~20/s --
  for `WRIST_LASER_TICKS` (4 s). Plain V still toggles the highlight. **One shot per charge:**
  `TonyStarkState.wristLaserSpent` (a synced set of suit ids), cleared only when that suit is docked
  back on a Suit Platform (`IronManSuitPlatformBlockEntity.serverTick`). Firing it **overloads** the
  armour: `TonyStarkState.overloadUntil` = now + `OVERLOAD_TICKS` (15 s), during which
  `IronManSuitTicker` treats the suit as depleted (everything offline) and the HUD shows an
  `OVERLOADED SYSTEMS` bar. HUD slot-5 label becomes `Mob Highlight / Wrist Laser`.

**Mark V redefined as the movie Mark 5.** Same id (`mark_v`), same `MARK_V_BLUEPRINT` /
`MARK_V_SUITCASE` items, still Fabricator-buildable at tech 2 -- but the suit itself is now: integrity
**250**, energy **6,000**, flight drains 10/s, **Mark 2's ability set** (R windup-repulsor / G Rocket
/ X Flare / Z Unibeam 0.7x / V highlight / C store), and `SuitUpType.SUITCASE_MOVIE`. Texture is the
Mark III recoloured -- **gold/yellow -> silver, reds kept**.
* **Sneak + C (or right-click the Mark V Suitcase while wearing it):** `beginSuitDownToCase` -- folds
  the four pieces away and hands over one `MARK_V_SUITCASE` stamped with the suit's live charge
  (`TonyStarkState.transitionToCase`).
* **Right-click the Mark V Suitcase unarmoured:** `beginSuitUpFromCase` -- consumes the case, loads
  its charge, and builds the suit around the player over ~4 s **chest -> legs -> feet -> helmet**
  (`SuitUpType.SUITCASE_MOVIE` thresholds in `IronManSuitUpManager.stageThreshold`;
  `TonyStarkState.transitionFromCase` materialises the pieces since there is nothing in the pack).

Gametests: `ironManSuitsAndRecipesRegistered` (7 -> 8), `markThreeIntegrityPoolIsFifteenHundred`
(mark_4 = 400, mark_v = 250), `ironManSuitGrantsStrengthProRata` (+9 -> +5),
`repulsorEnergyCostsAreFlatFiftyAndHundred` (mark_v -> mark_iii, since mark_v now has the windup).
New: `markFourIsRegisteredWithWristLaser`, `markVRedefinedAsMovieMarkFive`,
`markOneFlightBurstGoesOnCooldown`, `abilityWithoutEnergyIsRefusedCleanly`,
`wornReactorTrickleIsHalfPerSecond`. **92 gametests pass**, `./gradlew build` green, `runClient`
resource reload clean.

## 17h. v0.4.5 ("changes 14")

**Integrity split now protects a partial suit.** `IronManDamage` gated the 90%-to-integrity /
10%-to-player split on `wearingFullSuit`; it now only needs the **chestplate** (the core that houses
the arc reactor + plating). A 10-damage hit still puts 9 on integrity and 1 through to the player.
The split math was already correct -- the change is that it now engages with the common
helmet+chest loadout, not just all four pieces.

**HUD shows the real numbers.** ENERGY / INTEGRITY (and the new Mark 1 HEAT bar) now read
`76,67%  (7667 / 10000)` -- percentage *and* the true current/max values.

**Per-suit target-scan range.** New `IronManSuit.targetScanRange()` (default 34). Mark 1 / Mark 2 =
**30 blocks**, Mark III = **70 blocks**. Drives the mob-highlight outline in `EntityGlowMixin`.

**Worn Arc Reactor recharge is now a trickle.** `IronManEnergy.tickRecharge` = a flat **0.25
energy/tick (5/s)** -- exactly 10% of the Suit Platform's 50/s -- so you have to dock at a platform
for a real recharge. (`IronManEnergy.PLATFORM_REFILL_PER_TICK` = 2.5 mirrors the platform constant.)

**Per-mark condition pools:** Mark 1 = **200**, Mark 2 = **200**, Mark III = **300** (was 1500).
Death-crash integrity damage is now **50% of that suit's own max** (was a flat 250), so a small suit
isn't near-totalled by one death.

**Marks 1-3 are all survival-craftable at a normal table.** Mark 1 / Mark 2 recipes already
existed; added `data/projecthero/recipe/iron_man_mark_3_{helmet,chestplate,leggings,boots}.json`
(metal plating + basic circuits + diamonds, netherite ingot in the chestplate). The Fabricator
path still exists and is still the only thing that advances the tech tree.

**Mark 1:**
* Integrity 200.
* **Flight burst (X) fixed.** `IronManFlight.tick` checked "touched the ground -> land" *before* the
  timed-flight branch, so activating it while standing on the floor ended it the next tick. The
  timed burst now runs before that rule (like Pyrokinesis / Geokinesis timed self-flight), survives
  ground contact, force-lands only on the timer, and pops the player up ~0.6 on activation.
* **Rocket (Z)** no longer auto-tracks -- fires straight down the crosshair, 3.0-radius AoE blast,
  70% splash.
* **Flamethrower (G)** gained a heat gauge (`TonyStarkState.flamethrowerHeat`, 0..500, synced),
  identical model to Pyrokinesis's flamethrower: climbs ~1.9/tick while held (~13 s to overheat),
  vents ~1/tick idle, overheat cuts it out until it drops below 480. Still drains suit energy too.
  Shown as a `HEAT` bar on the HUD.

**Mark 2:**
* Integrity 200.
* Flight now drains **10 energy/second** in the air (`flightEnergyCost` 3.0 -> 0.5/tick).
* **Rocket (G)** is dumb-fire + AoE, same as Mark 1's.

**Mark 3:**
* Integrity 300.
* **Micro-Missiles (X)** fire **4 dumb-fire missiles** in a tight spread, 8 direct damage each,
  2.0-radius AoE blast, 60% splash -- no auto-tracking. (`IronManMissileEntity` homing is now
  opt-in via `withHoming()`, which nothing currently calls.)

## 17g. v0.4.4 ("changes 13")

**Armour render bug fixed for good — z-fighting, not culling.** The shared `crimson_vanguard.geo.json`
shipped most of its cubes (torso, arms, head shell, ...) at the *exact* dimensions of the vanilla
player skin box with **zero `inflate`**, so the GeckoLib shell and the player's own body surface were
coincident. Which of the two won the depth test is view-angle dependent, so plates flickered out at
certain camera angles in both the inventory doll and third person. Fix: a flat **`inflate += 0.2`** on
every one of the 28 cubes (a Node script over the JSON), lifting the shell ~0.0125 blocks clear of the
skin while preserving the artist's relative plate/shell layering (every cube moved by the same amount).
Rule now in `docs/ARMOR_MODELS.md`: **a suit cube must never sit coincident with the vanilla skin box
(inflate 0) — it will z-fight and vanish at angles.**

**Suit Platform refill rates are now flat 50/s.** `IronManSuitPlatformBlockEntity.SUIT_REFILL_PER_TICK`
= 2.5 (both energy and integrity), replacing the old "fill in 5 minutes" derivation. The Reactor-Core
buffer is still drawn on first as fuel for the energy share.

**Flat ability energy costs (every mark).** `IronManAbilities` constants replace the per-suit fields:
`REPULSOR_ENERGY` 50, `CHARGED_REPULSOR_ENERGY` 100, `UNIBEAM_ENERGY` 500 (spread over the 5 s channel).
`IronManSuit.repulsorEnergyCost` / `unibeamEnergyCost` are now vestigial. Unibeam damage dropped to
**10/tick** (`UNIBEAM_DAMAGE_PER_TICK`), still ×`unibeamDamageMultiplier` (Mark 2 = 0.7).

**Mob highlight is a per-viewer toggle on every mark — no passive highlight, no Targeting Mode.**
`EntityGlowMixin` now paints hostiles only while `TonyStarkState.mobHighlightOn` is set (client-only
outline, the wearer's screen only). All five advanced marks swapped slot 5 `TARGETING_MODE` →
`MOB_HIGHLIGHT_TOGGLE`. `IronManSuitTicker.shutDownAllSystems` calls `IronManAbilities.clearMobHighlight`
so the toggle can't stay latched with the suit off / unpowered — the wearer must deliberately re-enable
it. `toggleMobHighlight` now requires the helmet.

**Repulsor Shield (slot 2 / G, formerly "Repulsor Barrier"):** `BARRIER_DAMAGE_MULT` 0.2 → **0.1**
(blocks 90%), and `IronManDamage.isFrontal` gates it to the **180° arc the player faces** — a hit from
behind passes straight through to the ordinary suit mitigation. Sourceless damage counts as frontal.

**Per-suit max integrity.** `IronManSuit.maxIntegrity()` (default 500) — **Mark III = 1500**. Resolve a
specific suit's ceiling with `IronManEnergy.maxIntegrity(suitId)`; the `MAX_INTEGRITY` constant is now
only the fallback for no-suit-id contexts (codec defaults). `stackIntegrity` gained a `suitId` param.
The platform menu's ContainerData now sends integrity as a **0..100 %** (the screen can't divide by a
fixed constant any more). Death-crash damage stays a flat 250 (`MAX_INTEGRITY * 0.5`).

**Mark 1:** `IronManSuit.manualFlight()` = false — `IronManFlight.toggle` refuses to start flight from
the double-tap-jump gesture (message `no_manual_flight`); the Mark 1 flies **only** via its X
timed-flight ability, which calls `setFlying` directly.

**Mark 2:** no Charged Repulsor variant and no hold semantics — `repulsorSlot` short-circuits for any
suit with `repulsorWindupTicks() > 0`: a single press commits to the 1 s spin-up
(`tickRepulsorWindup`) then an ordinary blast. HUD shows "Repulsor (1s charge)".

**HUD:** added a `MOB HIGHLIGHT ON/OFF` line and a `MISSILES x{n}` / `MISSILES reload {s}s` line.

`./gradlew build` green, gametests pass. New tests: `mark1CannotStartRepulsorFlightFromDoubleJump`,
`repulsorEnergyCostsAreFlatFiftyAndHundred`, `markThreeIntegrityPoolIsFifteenHundred`,
`advancedMarksCarryMobHighlightInsteadOfTargeting`, `mobHighlightClearsWhenSuitLosesPower`.

## 17f. v0.4.3 ("changes 12")

**Render bug fixed: GeckoLib armour rendered helmet/chest/boots but never the leg plates, and the
inventory-doll preview looked half-armoured too.** Root cause: `GeoArmorRenderer.applyBoneVisibilityBySlot`
decides which bones to show by copying the visibility flag off whichever vanilla `HumanoidModel`
instance it was handed as `original` for that render pass -- and for the LEGS slot specifically,
vanilla hands it a *different* model instance (the slimmer "inner" armour model leggings use, distinct
from the one HEAD/CHEST/FEET get), whose own flags aren't reliably the "worn and visible" state
GeckoLib assumes. `SuperheroArmorRenderer` now overrides `applyBoneVisibilityBySlot` to show each
slot's own bones unconditionally instead of trusting a borrowed model's flags -- fixes LEGS (and the
inventory doll, which goes through the same code) without touching the three slots that already worked.

**Suit storage now goes to the main inventory, never the hotbar.** `IronManSuitUpManager.beginSuitDown`
counts free main-inventory slots (9..35) up front and refuses -- with `"No space to store suit"`, no
side effects at all -- if there isn't one free slot per piece being stored. The staged removal in
`tick()` places each piece via a new `addToMainInventoryOnly` instead of `Inventory.add` (which also
fills the hotbar).

**Recharge/repair timing overhauled.** A worn suit's own Arc Reactor now takes a flat **10 minutes**
to trickle-charge it from empty to full (`IronManEnergy.tickRecharge` derives the per-tick amount from
`energyCapacity / 12000 ticks` instead of the old per-suit `energyRecharge` constant -- that field is
now vestigial). Integrity still never repairs while worn, only on a Suit Platform. A **Suit Platform**
now fills **both** energy and integrity in a flat **5 minutes** (`IronManSuitPlatformBlockEntity`'s
`FULL_REPAIR_TICKS` drives both; the Reactor-Core buffer is still drawn on as "fuel" first, but running
it dry no longer slows the guaranteed rate below target).

**Integrity damage model replaced.** `IronManDamage` no longer scales incoming damage by a per-suit
`damageReduction` multiplier (that field is now vestigial). While integrity is intact, the suit absorbs
**90%** of every hit (the wearer takes 10%); absorbing bleeds integrity by 90% of the raw hit and
drains a little energy. Once integrity fails, there's nothing left to absorb with, but the raw plating
still helps a little -- the wearer now takes a flat **80%** instead of the old "100%, raw defense
only". A suit with failed integrity also refreshes Slowness II + Weakness II on its wearer every tick
(`IronManSuitTicker.tickIntegrityFailure`) -- "life-support and stabilisers failing" -- clearing on its
own the instant integrity is repaired or the suit comes off, since it's a short refreshed duration
rather than an explicit add/remove that could clobber an unrelated effect.

**Death recovery now also reaches a suit that was only ever carried, never worn.** `IronManSuitCall
.recoverSuitOnDeath` was rewritten to scan every Iron Man piece the dying player has -- worn *or*
sitting in the pack -- grouped by suit id, and runs the platform-recovery flow independently per suit
(so carrying two different marks at once recovers both, each to whichever platform actually holds
that mark). The crash damage is now a flat **50% of MAX integrity** (250 points) subtracted, not a
proportional 35% of whatever integrity was left -- consistent with how integrity damage is expressed
everywhere else in this system (an absolute amount, not a fraction of current). No platform for a given
mark -- its pieces are stamped in place and left exactly where they are, dropping the same way the rest
of a dead player's stuff always does.

**Iron Man HUD gained a coordinate readout**, and (Mark 2 only) an altitude-ceiling warning band and a
"SYSTEMS FROZEN" readout once actually locked out.

**Two new suits, both non-Fabricator** (`IronManItems.PRIMITIVE_SUIT_IDS`, tech level 0 -- craftable at
a normal table the moment a player has the Tony Stark power, same as the Arc Reactor itself; see
`data/projecthero/recipe/iron_man_mark_{1,2}_*.json`):

* **Mark I** -- grey texture (`textures/armor/mark_1.png`, a desaturated `crimson_vanguard.png`,
  generated the same way Mjolnir's textures were verified this session -- no hand-painted art), 25%
  bigger (`Attributes.SCALE` while a full suit is worn -- `IronManSuit.scale()`, applied in
  `IronManPassives`), never applies the sprint lean pose (`IronManSuit.noFlightLean()`, checked in
  `FlightPoseHelper`). Integrity 500 (already the shared global cap, no new plumbing needed), energy
  3000, +4 unarmed damage (on top of vanilla's base 1 = 5 total, via the existing `strengthBonus`
  mechanic). Abilities: **R** Strong Punch (new, melee-range, 12 dmg + knockback) / **G** Flamethrower
  (new -- the same stream/fire-catching/hit-cone mechanic as Pyrokinesis's flamethrower ability, ported
  into `IronManAbilities.tickFlamethrower`, but fuelled by suit energy instead of a heat gauge) /
  **X** a one-press 20-second guaranteed flight burst (new `TIMED_FLIGHT` ability -- flat activation
  cost, no per-tick drain, force-lands exactly at the timer; the normal double-tap-jump toggle still
  works too for ordinary energy-metered flight) / **Z** Rocket (new -- single `IronManMissileEntity`,
  15 dmg, 20 s cooldown) / **V** a real mob-highlight on/off toggle / **C** Suit Store.
* **Mark II** -- grey texture, normal size, +4 unarmed damage, integrity 500, energy 4500. Freezes all
  systems and force-lands above **Y150** (`IronManSuit.altitudeCeiling()`, enforced in
  `IronManSuitTicker.tick`, `IronManAbilities.trigger` and `IronManFlight.toggle`), with a HUD warning
  band starting 20 blocks below the ceiling. Abilities: **R** Repulsor Blast with a forced 1-second
  spin-up before an ordinary tap fires (new `IronManSuit.repulsorWindupTicks()` +
  `IronManAbilities.tickRepulsorWindup`; the existing hold-2s-for-Charged-Repulsor upgrade is
  untouched) / **G** Rocket / **X** Flare (new -- a bright burst that blinds nearby hostiles for 3 s,
  10 s cooldown) / **Z** Unibeam at 70% of Mark III's per-tick damage (new
  `IronManSuit.unibeamDamageMultiplier()`) / **V** mob-highlight toggle / **C** Suit Store.

**Two bugs fixed in passing while touching this code:**
* The Iron Man HUD's six ability lines were reading a **hardcoded** id list
  (repulsor/barrier/missiles/unibeam/targeting/toggle) instead of the worn suit's own
  `abilityInSlot(...)` table -- harmless for the original five marks (which all share that layout) but
  would have shown the wrong names/cooldowns entirely for Mark 1 / Mark 2.
* Micro-Missiles never actually used each suit's own `missileDamage()` -- every mark's volley dealt the
  entity's hardcoded default (8 direct / 4 splash) regardless of the builder value (7..12 across marks).
  `IronManMissileEntity` now takes a `withDamage(direct, splash)` override (also used by Rocket), and
  Micro-Missiles passes `suit.missileDamage()` through.

Regression coverage: 12 new gametests covering suit-store space-checking, the depleted-integrity
debuff, carried-only-suit death recovery, both new suits' registration/stats/scale, the windup
repulsor, the altitude lockout, Rocket, and the mob-highlight toggle. The 90%/10% and 80%/20% damage
split itself is **not** gametest-covered -- confirmed by direct instrumentation that
`player.hurt(...)` never reaches Fabric's `ALLOW_DAMAGE` event at all for a GameTest mock
`ServerPlayer` (it fires reliably for every other entity in the suite), a pre-existing harness gap the
old `damageReduction` mitigation was never covered by either. 82 game tests pass.

## 17e. v0.4.2 — launch fix + Iron Man durability pass

The client would not reach the title screen at all: `PlayerModelMixin` `@Shadow`-ed `hat`, which is
declared on the SUPERclass `HumanoidModel`, and Mixin resolves `@Shadow` fields only against the
target class itself — so the mixin threw `InvalidMixinException` while `LayerDefinitions.createRoots`
was loading `PlayerModel` during the very first resource reload, taking the whole game down. The
overlay parts are all public, so the mixin now reaches them with a plain cast instead. Nothing else
about the GeckoLib armour system changed.

Alongside that, a pass over the Iron Man system for the ways it could silently eat a player's items:

* **Suit-up no longer destroys the suit if it is interrupted.** `beginSuitUp` used to pull all four
  pieces out of the inventory up front and re-create them per stage. The transition fields are
  transient, so a logout / death / crash during those ~2 seconds left the armour in neither the
  inventory nor a slot — gone. It now only *reserves* the pieces; each one moves from the pack onto
  the body in the tick its stage fires. As a bonus the stack you carried is the stack you wear, so
  its charge, enchantments and custom name survive being put on.
* **Suiting up no longer deletes the armour you were already wearing.** `setItemSlot` overwrites; a
  new `evictSlot` hands the old piece back to the inventory (dropping only if it will not fit).
* **Dying in a partial suit no longer deletes your other armour.** The "fly itself home to an
  unloaded platform" path blanked all four armour slots; it now clears only the slots the Iron Man
  suit actually occupies.
* **Breaking a Suit Platform or Stark Fabricator drops its contents.** Their loot tables only ever
  dropped the block, so mining a platform holding a finished Mark 50 destroyed the suit. Both blocks
  now override `onRemove`.
* **A Suit Platform holds one mark.** Mixing marks made every "the stored suit" reading (energy,
  integrity, the registry entry the call system reads) describe whichever piece sat in the lowest
  slot, and deploying deleted the odd one out. `canPlaceItem` / `store` now refuse a foreign mark,
  and `deployTo` empties only the slots it actually handed over — so an older mixed rack from a
  previous save still can't lose anything.
* **Micro-missiles respect the mod's PvP rule.** In-flight homing and the blast targeted any living
  thing, so a volley on a peaceful server steered itself into the nearest bystander. Both now use
  the same enemy test as every other ability (`AbilityHelpers.enemiesAround`).
* **Repulsor muzzle / barrier disc survive looking straight up or down.** `look.cross(UP)` collapses
  to the zero vector there, which put the muzzle back on the eye position and flattened the shield
  disc to a single point — exactly the angles a flying Iron Man looks at most. A new `rightOf` falls
  back to body yaw.
* **`beginSuitDown`** no longer NPEs on an unknown suit id, and `IronManSuitCall`'s static
  pending-call map is cleared on `SERVER_STOPPED`, so a single-player session cannot carry a
  countdown — pointed at a `GlobalPos` in the world you just left — into the next world you open.

Regression coverage added: `interruptedSuitUpKeepsThePiecesInTheInventory`,
`suitUpEvictsOrdinaryArmourInsteadOfDeletingIt`, `deathRecoveryOnlyTakesTheIronManPieces`,
`breakingASuitPlatformDropsTheSuitItHeld`, `aSuitPlatformRefusesToMixMarks`. 71 game tests pass.

**Still outstanding (unchanged this pass, deliberately):** every armour set — Thor and all five
marks — still renders with the same `crimson_vanguard` placeholder texture, because the six files in
`assets/projecthero/textures/armor/` are byte-identical copies of it. See §18 and `docs/ARMOR_MODELS.md`.

## 17d. v0.3.7 ("changes 9" + follow-ups)

* **Ability layout** — Charged Repulsor moved onto **hold-R** (2 s), freeing slot 2 for the new
  **Repulsor Barrier** (`G`). Unibeam nerfed (30 s cd, ≤1 block/0.5 s, fewer particles, beam VFX every
  other tick). Targeting Mode cd → 2 s. Charged Repulsor block-break is now a ≤3-block line, only when
  shot at a block, never at a mob.
* **Helmet threat highlight** — `EntityGlowMixin` gains an Iron Man branch: a powered helmet paints
  nearby `Enemy` mobs with a client-only outline (no server GLOWING effect).
* **Flight animation** — `IRON_MAN_FLYING` now feeds `FlightPoseHelper` as an arms-at-sides lean pose,
  same as experimental Hero Flight.
* **Suit charge travels with the armour** — new `ModDataComponents.SUIT_ENERGY` / `SUIT_INTEGRITY`
  float components, stamped on unequip / store, read on equip / deploy. Absent = full (a fresh suit
  ships charged). The Suit Platform actively pours its Reactor-Core buffer + free trickle into the
  stored suit's carried charge and repairs its integrity, and the (now taller) Platform screen shows
  the armour's **real** SUIT CHARGE + INTEGRITY bars, not zero.
* **Call Armour picker** (`C` unarmoured) — server sends `IronManSuitListPayload` of every
  assemblable suit (fully in inventory, or on a bound Suit Platform of yours in this dimension — even
  an unloaded chunk, via `StarkPlatformRegistry` SavedData), the client opens `IronManSuitCallScreen`,
  the choice comes back as `IronManCallSuitPayload` to `IronManSuitCall.execute`. Inventory suit →
  immediate staged suit-up. Platform suit → the platform's chunk is force-loaded once (packet-handler
  context) so its block entity removes the pieces, charge transfers, couriers fly in near the player.
  Platforms auto-bind to their placer (and adopt a nearby Tony Stark player if placed by command).
  Double-tap-jump-on-ground → `IronManSuitCall.callBest` (same gather, no picker). This replaces the
  old `summonBest`-on-C path and its "Mark L is not developed yet" misfire.
* **Mark III** — repainted `mark_iii_layer_{1,2}` as the classic MCU Mark III (deep red / brushed
  gold faceplate·hands·boots·hips, blue eyes + arc reactor), plus a slim custom armour model via
  Fabric `ArmorRenderer` (`IronManArmorModels`, `CubeDeformation` 0.55/0.4 vs vanilla 1.0/0.5) so it
  stops reading as bulky. Mark III only; the other suits keep the standard model.

**Follow-ups (same version line):**

* Suit Platform screen redrawn with fixed non-overlapping bands (no more RESERVE-over-DEPLOY).
* **Call Armour on `C` always works unarmoured** — `AbilityRouter` routes `C` → the picker for any
  Tony Stark player who is unarmoured and not holding Mjolnir, ahead of Thor's context and regardless
  of whether a suit has been "developed" or a piece is carried. (Hold Mjolnir and `C` stays Thor's.)
* **Repulsor Barrier is hold-to-maintain** — hold `G` and the shield stays up as long as you hold it,
  draining energy; release (or run dry) and it drops with a 6 s cooldown.
* **All suit systems cut out the moment the suit comes off or the power drops** — targeting mode,
  the barrier, the Unibeam channel, the charged-repulsor spin-up, flight: one switch.
* **The suit only makes you wait when it's coming from an unloaded chunk.** A loaded Suit Platform =
  the armour flies straight off it to you. An unloaded one = a travel delay scaled to the real
  distance ("ETA 12s") *then* it flies in and self-assembles at the usual pace. Pieces stay on the
  platform until it actually launches, so nothing is lost if the server restarts mid-wait.
* ~~**Suit worn on death auto-recovers**~~ (removed in v0.15.11, confirmed v0.15.19; since v0.18.11 the suit stays where they died, see "The suit somebody dies in stays there"; from v0.15.19 to then it dropped like
  vanilla armour on death -- see "v0.15.19" at the end) — the onboard AI flies the armour to your nearest Suit
  Platform, crash-damaged (integrity drops to ~35% of what it was). Repair it there. No platform to
  reach → the pieces just drop (with their charge intact). Off under keepInventory.
* Sprint-flying vents repulsor exhaust from the **hands** (drawn client-side so it tracks the pose).
* **First person shows the gauntlet** — a chunky armoured forearm is drawn over the first-person hand
  while you wear an Iron Man chestplate, tracking every swing/place animation.

## 17c. v0.3.3 ("changes 8")

* **Slot layout** (all marks): `R` Repulsor Blast (10 dmg, breaks glass) · `G` Charged Repulsor
  (16 dmg Mk III, breaks soft blocks) · `X` Micro-Missiles (8 dmg each, homing, own no-terrain
  explosion) · `Z` Unibeam (channels 5 s, 25 dmg/tick, carves a tunnel) · `V` Targeting Mode ·
  `C` Store Suit / **Call Armour**.
* **Calling the armour** — with the Tony Stark power and a developed suit, press `C` (or double-tap
  jump on the ground) while unarmoured: the pieces fly to you like Mjolnir and assemble. The HUD
  shows a `CALL ARMOUR [C]` prompt. Wearing a suit, `C` stores it.
* **Suit strength** (`IronManPassives`) — a worn suit adds a large ATTACK_DAMAGE bonus, pro-rata to
  how many pieces you have on: Mark III +9, V +7, VII +13, XLII +15, L +20 for a full suit. Full
  suits also add attack knockback, knockback resistance, reach and mining speed.
* **Arc Reactor on the model** — a glowing reactor renders on your chest while you have the power and
  aren't wearing an Iron Man chestplate.
* **Remove the reactor** — `/superhero arcreactor remove` (survival, no op needed): lose the Tony
  Stark power, get an Arc Reactor item back. Also `/superhero worthiness` and `/superhero status`.
* HUD energy/integrity now show a 2-decimal percentage (`76,67%`); the Fabricator and Suit Platform
  GUIs show it too, and the Platform GUI was relaid out so the charge line no longer overlaps the
  slots. Both blocks are `noOcclusion` (fixed neighbouring blocks rendering invisible).

## 17b. v0.3.1 additions

* **Charging is now discoverable.** Stark Fabricator: drop a **Reactor Core** (+8 000) or **Arc
  Reactor** (+25 000) into *any* input slot and it is consumed into the buffer next tick — or
  right-click the block with one in hand. Suit Platform: right-click it with a Reactor Core to fill
  its charge buffer; deploying the stored suit transfers that charge to the suit **and repairs
  integrity to 100**. Suits also trickle-charge from their own Arc Reactor while worn. GUI energy
  readout fixed (it was overflowing 16-bit sync → `-15536`).
* **Suit-up / suit-down is staged.** Pieces equip/remove one body region at a time from a per-player
  timer (`IronManSuitUpManager.tick`) with a particle burst + clunk per stage — boots → legs → torso
  → helmet → faceplate-close. Mark 50 spreads from the chest outward with nanite particles and is
  faster. Suit-down retracts helmet-first. No custom rendering needed — vanilla armour rendering
  shows the pieces appearing.
* **Repulsor / Unibeam beams render in first *and* third person** via a server→client
  `IronManBeamPayload` that draws a client particle line (`IronManBeamClient`). Repulsors fire from a
  gauntlet offset, the Unibeam from the chest.
* **Charged Repulsor is a real HOLD ability** — hold slot 2 to spin up (visible charge particles),
  release to fire; damage and energy cost scale with hold time up to ~3.4×.
* **Suit integrity + damage mitigation** (`IronManDamage`): a full powered suit scales incoming
  damage by the suit's `damageReduction` (Mark III ×0.72 … Mark 50 ×0.45), each hit bleeds integrity
  and drains energy, and at zero integrity mitigation stops (raw `ArmorMaterial` defense only). Iron
  Man **boots alone** give strong fall-damage protection (partial armour).
* **HUD polish** — crosshair `TARGET name + distance`, a corner-bracket reticle while Targeting Mode
  is active, live `MISSILES` count / reload timer, `ALT` / `SPD` readout, "SUIT OFFLINE" at zero
  energy or integrity.
* **Suit Platform GUI** (`IronManSuitPlatformMenu` / `Screen`) — 4 armour slots, charge readout,
  **DEPLOY** / **RETRIEVE** buttons. Right-click the platform empty-handed to open it. A
  `BlockEntityRenderer` displays the stored pieces as a slowly rotating floating stack (a basic Hall
  of Armor — full mannequin is still a follow-up).
* **Partial / modular summons** — `/ironman part <suit> <helmet|chestplate|leggings|boots>` flies a
  single piece in as its own courier entity (Mark 42 modular calling).
* **Custom block models** — the Stark Fabricator and Suit Platform are custom models (v0.14.21 remodel: see
  section 15c), not `cube_all`. Item/armour textures are proper red/gold procedural art.

## 18. Placeholder assets to replace

Generated by `scratchpad/gen_ironman.js` (flat solid-colour PNGs):

* `assets/projecthero/textures/item/` — `reactor_core.png`, `arc_reactor.png`, `repulsor.png`,
  `mark_v_suitcase.png` (v0.14.21: all Iron Man item sprites, one sprite per blueprint, the missile entity
  texture and the Mark III-VII skin repaint now come from `scratchpad/gen_v01421_ironman_textures.js`;
  the unused `stark_component.png`, `blueprint.png` and `iron_man_mark_{iii,v,vii}.png` were deleted)
* `assets/projecthero/textures/block/` — `stark_fabricator.png`, `iron_man_suit_platform.png`
* `assets/projecthero/textures/models/armor/mark_{iii,v,vii,42,50}_layer_{1,2}.png`
* ~~`assets/projecthero/textures/gui/stark_fabricator.png` (176×186)~~ — replaced in v0.14.21 by real
  256×256 GUI sheets `stark_fabricator.png` (200×236 panel) and `iron_man_suit_platform.png` (176×202),
  generated by `scratchpad/gen_v01421_ironman_gui.js`
* Models are all `item/generated` / `block/cube_all`. Replace freely; no code change needed.
* Custom sounds: none added — suit-up/abilities layer real vanilla sounds.
* Custom entity/block models and staged nanotech formation rendering: not yet — see the roadmap in
  the implementation report.

## 19. v0.14.22 changes

* **C / Sneak+C (unarmoured):** (v0.18.11: this moved to **H** -- see "The H key" at the end) plain C puts on whatever armour is in the inventory -- a complete set first
  (last active suit, then highest tech level), then a packed Mark V suitcase, then the partial set with the most
  pieces (`IronManSuitCall.autoEquipInventorySuit`). Sneak + C always opens the Call Armour picker; with no armour
  in the inventory plain C opens it too.
* **No durability:** suit pieces have no `max_damage` (stack size stays 1), so vanilla never wears them down;
  Integrity is the only damage model. Old saves' leftover damage values are ignored.
* **Faceplate (H):** `IronManFaceplateLook.RAISED_DEG` 270 -> 90 (settle 9 -> 6): the plate swings up level with
  the brow and stays in view instead of folding onto the crown.
* **Mark 1:** max energy 3000 -> 1000; Strong Punch 20 -> 25 energy; Flamethrower 2.5 -> 5 damage per tick (Mark VII
  keeps 2.5; same hit-cooldown delivery) and the stream now starts at the main-arm wrist
  (`IronManAbilities.flamethrowerNozzle`); Rocket 25 -> 30 damage (splash 21), cooldown 25 s -> 10 s; Timed Flight
  activation 20 -> 30 and 1.0 -> 1.5 energy/s.

## v0.14.26

- **Target scanner** (`client/ironman/IronManTargetScanner`): Mark II+ helmets, visor closed, show name / health / armour / distance / threat of the crosshair target out to 100 blocks (Mark II: 25). Replaces the old one-line readout.
- **Mark III targeting** (`ironman/IronManTargeting`): server-side lock (10° cone, 18° keep, 100 blocks, line of sight), synced to the wearer by `IronManLockPayload`. Repulsor / Unibeam / rocket aim at the lock and micro-missiles home onto it. Reticle drawn client-side.
- **Spec sheet**: the I key opens `IronManSuitInfoScreen` while any Iron Man piece is worn (otherwise the usual Power Info screen).
- **Attack poses + ability models**: `IronManAbilityFx` (server) sends `IronManPosePayload(playerId, anim, ticks)`; `IronManAbilityPose` poses the model (HumanoidModelMixin, after the flight pose); `IronManAbilityVisuals` draws beams (replacing the particle lines), the hex shield, the flame cone and the punch shockwave.
- **HUD** goes dark with the faceplate lifted.
- **Auto-feed** (`IronManAutoFeed`): cooked food from the inventory every 2 s when it won't be wasted.
- **Flight**: boots alone can't sprint-fly (client `DirectionalFlight` + server energy tier).
- **Stats**: Mark II 1250 energy / 600 integrity; Mark III 1500 / 2000. Worn self-repair x0.4 (`WORN_REGEN_SCALE`), platform integrity repair x0.5 (`PLATFORM_INTEGRITY_SCALE`); a Suit Platform with reserve repairs x4, burning 2 reserve per extra integrity point.
- **Stark Furnace / Smelter / Smoker** (`ironman/furnace`): vanilla furnace screens and recipes, fixed cook times 50 / 20 / 20 ticks via `AbstractFurnaceBlockEntityStarkMixin`.

## v0.14.27 -- Mark III kit

The Mark III now has its own six keys (`ironman/ability/IronManMark3`, wired from `IronManAbilities.trigger`; the Repulsor Barrier (G) and Micro-Missiles (X) bindings are gone -- Mark 4 / Mark 6 keep the classic layout).

| Key | Ability | Numbers |
|---|---|---|
| R | Repulsor (shared, see the shared-moves notes) | |
| G | Fire the weapon picked on the Mark III wheel (`mk3_arsenal`) | see below |
| Sneak+G | Sonic Clap (`IronManSonicClap`) | 20 dmg, 50 energy, 8 s cd |
| X | Flares (`IronManFlares.fire(player, true, ..)`: homing, knockback, fire) -- while flying also a 25 s supersonic boost (`IronManFlares.supersonicBoost`, free) | 10 s cd |
| Sneak+X | JARVIS scan (`IronManJarvisScan`) | 20 energy, 3 s cd |
| Z | Unibeam, fires for as long as Z is held (`mk3_unibeam`) | 20 dmg per damage tick (i-frame paced, ~every 0.5 s), 80 energy/s, 20 s cd from release or running dry |
| V | Mark III weapon wheel (`IronManWeaponWheelScreen(true)`, opened by `IronManWeaponWheelPayload("mk3")`) | |
| Sneak+V | Energy Shield toggle | blocks ALL damage (not bypasses-invulnerability), 10 energy/s, 10% of each blocked hit paid in energy, drops at 0 energy; hex shield model + BARRIER pose |
| C | Store suit | |

**Weapon wheel (G):** Rockets (`mk3_rockets`) -- one AoE rocket, 35 dmg (splash 24.5, radius 3, breaks blocks only where griefing is on, like every rocket), 100 energy, 10 s cd. Miniguns (`mk3_minigun`) -- HOLD G, up to 5 s of shoulder fire: hit-scan on the crosshair (or the Mark III lock) out to 48 blocks, 10 dmg every 0.5 s on its own counter (`hurtBurst`), tracer beams (`IronManBeamPayload` kind 4) + crossbow rattle, `IronManAbilityFx.MINIGUN` (20) pose; 5 energy/s; 15 s cd once it stops (release, 5 s up, energy out). Micro-Missiles (`mk3_micro_missiles`) -- 4 homing missiles from alternating shoulders, 3 ticks apart, 25 dmg each, each locked on (lock -> crosshair target -> the n-th nearest hostile), 150 energy, 12 s cd. Cooldowns are per weapon (`mark_iii/mk3_*`), and the G HUD box shows the picked weapon's icon / cooldown.

**State:** the weapon pick and the shield flag live in the synced, saved `TonyStarkState.abilityReadyAt` map under `mark_iii/mk3_weapon_choice` (0/1/2) and `mark_iii/mk3_shield_on` -- no codec change. The minigun / Unibeam hold and the missile volley are a server-only per-player map (`IronManMark3.clearSessionState`, in `ServerStateReset`). `IronManSuitTicker` ticks them while the suit is powered and `shutDownAllSystems` stops them. The shield is applied first in `IronManDamage` (`IronManMark3.absorb`).

**JARVIS scan** (chat lines prefixed `[JARVIS]`, chat-wrapped, plus an action-bar summary): 48-block radius -- hostile count + the main threat (highest health + 4x attack: name, HP, distance, compass direction), passive / neutral counts, bosses (vanilla bosses or 150+ max health), other players (hero identity via `HeroIdentity`, HP, distance), the structure you stand in, diamond / emerald / ancient-debris counts within 8 blocks, biome, time, weather and suit energy / integrity %. `IronManJarvisScan.scan` returns a `Report` for tests.

Spec sheet (`IronManSuitInfoScreen`) shows Mark III Rockets / Miniguns / Micro-Missiles rows and the 20 Unibeam figure instead of the old missile line. Tests: `IronManV01427Mark3GameTests`.

## v0.14.29 -- Mark 4 rework (agent A)

The Mark 4 (`mark_4`) now runs the whole Mark III kit (`IronManMark3`). The old Repulsor Barrier / Micro-Missiles / Mob Highlight layout and the one-shot wrist laser are gone.

**Stats:** 3000 energy, 5 energy/s regen; 1750 integrity, 3 integrity/s worn regen (`armorRegen(7.5)` x `WORN_REGEN_SCALE` 0.4); integrity takes 50% of every hit (`integritySplit(0.5)`); arrows and fire do nothing, not even to integrity (`arrowFireImmune`); diamond armour (3/6/8/3, toughness 2, `IronManArmorMaterials.MARK_4`); +7 melee; breathes underwater (`waterBreathing`, no air tank); auto-feeds; `.targeting()` lock-on / auto-aim (HUD lock bracket via `IronManTargeting.hasTargeting`). Flight unchanged (1.05 / 0.09, drain x1.05). No Resistance effect (not in the spec).

**Kit tuning:** `IronManMark3.Tuning` per kit suit -- Mark III +0 dmg / -0 ticks, Mark 4 +2 dmg / -40 ticks (never below 0); energy costs identical. Helpers: `IronManMark3.isKitSuit`, `damageFor`, `cooldownFor`.

| Move | Mark III | Mark 4 |
|---|---|---|
| R tap | 15 dmg, 1 s cd | 17 dmg, no cd |
| R hold 1 s (charged) | 20 dmg, 3 s cd | 22 dmg, 1 s cd |
| Shift+R dash | 20 dmg, 8 s cd | 22 dmg, 6 s cd |
| G Rockets | 35 dmg, 10 s cd | 37 dmg, 8 s cd |
| G Miniguns | 10 dmg / 0.5 s, 15 s cd | 12 dmg / 0.5 s, 13 s cd |
| G Micro-Missiles | 4 x 25 dmg, 12 s cd | 4 x 27 dmg, 10 s cd |
| Sneak+G Sonic Clap | 20 dmg, 8 s cd | 22 dmg, 6 s cd |
| X Flares | 5 burn dmg / 0.5 s, 10 s cd | 7 burn dmg / 0.5 s, 8 s cd |
| Sneak+X JARVIS | 3 s cd | 1 s cd |
| Z Unibeam (held) | 20 per damage tick, 20 s cd | 22 per damage tick, 18 s cd |
| V wheel / Sneak+V shield | -- | same |

**State keys:** each kit suit keeps its own weapon pick (`<suit>/mk3_weapon_choice`), shield flag (`<suit>/mk3_shield_on`) and cooldowns (`<suit>/mk3_*`). The server-only hold map remembers which suit started the minigun / Unibeam / volley, so a mid-hold suit swap stops it with the cooldown on the original suit. The wheel-open payload is still `"mk3"` for the Mark III and `"mk3:mark_4"` for the Mark 4 (`IronManMark3.openWheelPayload` / `wheelSuit`); the client screen is `IronManWeaponWheelScreen(String kitSuit)` ("Mark 4 Arsenal", rocket line quotes 37). `IronManFlares.fire(.., burnDamage)` is a new overload; the old one keeps 5.

Displays: the spec sheet shows the Mark 4's +2 figures; the Fabricator "View more" armour-regen line now shows the real worn rate (listed x 0.4) for every suit. Tests: the `markFour*` methods in `IronManV01427Mark3GameTests`.

## v0.14.29 -- Mark 5 (suitcase suit) rework

**Stats** (`IronManSuits.MARK_V`): 2500 energy (+5/s), 800 integrity (+2/s worn -- `armorRegen(5)` x `WORN_REGEN_SCALE` 0.4), integrity soaks 50% of every hit (`integritySplit(0.5)`), immune to arrows + fire (`arrowFireImmune`), diamond-level plates (`IronManArmorMaterials.MARK_V` 3/6/8/3, toughness 2), +6 melee, water breathing, auto-feed on, lock-on / auto-aim (`targeting()`).

**Kit:** the Mark 2's -- R repulsor (tap fires the moment it is released: no `repulsorWindup`; hold 1 s = charged; Shift+R dash), G Sonic Clap, X Flares (Shift+X: supersonic boost in flight / ignite on the ground), Z channelled Unibeam -- with **V = gauntlet Blades** (replaces the Mob Highlight toggle) and C = store.

**Suitcase only.** C (`SUIT_TOGGLE`) while wearing it always folds it into the Mark V Suitcase (`IronManSuitUpManager.beginSuitDownToCase`, 4 s, `IronManMk5Suitcase.DOWN_TICKS`). The pieces stay in their slots (hidden once taken apart -- `IronManSuitFx.pieceAge` holds a `STYLE_MK5` release) until the last tick, when `packIntoCase` moves all of them (energy / integrity stamped, every component kept, in `SuitcaseContents`) into a fresh case in one go, and `placeSuitcase` puts it in the empty main hand, else the first free hotbar slot, else the first free inventory slot, else drops it at the feet. Suiting up again is right-click the case only (`beginSuitUpFromCase`, 6 s, `UP_TICKS`): `beginSuitUp` refuses any `SUITCASE_ITEM` suit, and `IronManSuitCall.gather` (picker / double-tap call / Protocol Phoenix) and `autoEquipInventorySuit` skip it. Loose Mark 5 pieces (fresh from the Fabricator) can still be equipped by hand; C then packs them into a case.

**Animation** (`IronManMk5Suitcase`, pure data shared by server, client and tests): pose `POSE_MK5_UP` / `POSE_MK5_DOWN` (35/36), style `STYLE_MK5` (35). Up: 0-20 the closed case held out in both hands (`MarkVSuitcaseLayer.renderMk5`, both held items hidden by `ItemInHandLayerSuitcaseMixin`), then it is pulled onto the chest, opens and shrinks into the chestplate while the arms go out to the side; each piece builds on with the base-halves + pixel-shell visual over its own window -- chest (torso) 20-40, arms 40-60, legs 60-76, boots 72-86, helmet 86-104, faceplate 104-116. The per-bone sub-windows are `boneWindow` / `remapStep` (`IronManAssemblyReveal.buildTexture(..., mk5)` ranks each step's texels on its own; `IronManAssemblyClient.apply` hides a bone until its step starts). Down is the reverse (faceplate/head 1-21, boots 18-28, legs 26-40, arms then chest 40-66) and ends with the case growing out of the chest and pushed out in front in both hands. Tests: `IronManMk5V01429GameTests`.
## v0.14.29 -- Remote Pilot (agent E)

Mark 42-style remote piloting. A Tony Stark player who is **not** wearing a suit opens the Call Armour picker (C / Sneak+C) and presses the small **PILOT** button across the bottom of a suit card's preview (`client/gui/IronManDroneCardButton`, a two-line hook in `IronManSuitCallScreen`). Shown only for full suits in the pack (`SOURCE_INVENTORY`) or on a platform (`SOURCE_PLATFORM`) with charge > 0. No new keybinds.

- **Deploy** (`ironman/drone/IronManDrones.deploy`, C2S `IronManDroneDeployPayload`): fully re-validated (power, not suited / mid-suit-up, one drone per player, whole set present, charge > 0). The four real stacks leave the pack -- or the nearest loaded platform of the player's within ~88 blocks holding the whole set -- and live **only** in the `IronManDroneEntity` (saved with it). Energy / integrity come from the chestplate stack. Spawns 1.5 blocks in front of the player (or on the platform).
- **Piloting**: S2C `IronManDroneLinkPayload` puts the client camera on the drone (`client/ironman/IronManDroneClient`). At client-tick start the movement / jump / sneak / sprint / attack / use / R..C keys are read from GLFW, then forced up and drained, so nothing else acts on them; the camera not being the player also stops vanilla moving the real body. The mouse still turns the player, and that look is the aim (`IronManDroneEntity.clientView` makes the camera follow it per frame). C2S `IronManDroneInputPayload` every tick; the server moves the drone (collides with blocks). WASD fly along the look, Jump / Sneak up / down, Sprint = x1.8 boost, LMB / RMB / R fire the suit's tap repulsor (its own `repulsorDamage`, `repulsorTapEnergy`, cooldown >= 6 ticks, 32-block hit-scan, `IronManBeamPayload` kind 0, damage credited to the owner via `AbilityHelpers.hurt`). Cruise 0.55 x `flightSpeed` blocks/tick.
- **Energy**: 3/s link upkeep + 5/s while thrusting (10/s boosting) + each shot. At 0 the link drops and the suit falls as its four pieces.
- **Damage**: anything hitting the drone costs 2 integrity per point (the owner's own hits are ignored; fire-immune). At 0 integrity it drops the four pieces where it is (stamped: current energy, 0 integrity).
- **Link ends** on C, any damage to the pilot's body (`AFTER_DAMAGE`), more than 96 blocks away (`MAX_RANGE`, shortened by `effectiveRange` on servers whose view / simulation distance is below 8 chunks so the drone stays tracked and ticking; the HUD shows the enforced range and warns from 5/6 of it), or energy out. The drone then flies home (`RETURNING`, climbs over what it bumps into) and docks into the pack (pieces that do not fit land at the player's feet). Stuck for 3 s: it lands as pieces where it is. 20 s cap, then it docks anyway.
- **Owner logs out / dies / changes dimension**: the pieces go back onto the platform they came off, else the nearest of the owner's platforms with room (`StarkPlatformRegistry.nearestDockFor`), else they drop. A drone loaded from disk never keeps its link; it gives its owner 10 s to show up, then does the same. `/kill` and falling out of the world also drop / dock the pieces -- never deleted.
- **HUD**: slim top-centre REMOTE LINK panel (suit name + live dot, CHARGE / INTEGRITY Hairlines, range Hairline, blinking SIGNAL WEAK), faint visor brackets, wrapped controls hint above the hotbar. Hand rendering is off while piloting.
- **Rendering** (`client/ironman/IronManDroneRenderer`): the real GeckoLib armour on an invisible client armour stand (platform-renderer trick); leans into its flight, helmet follows the aim pitch, right arm forward for 0.5 s after a shot.
- **State**: `IronManDrones.DRONES` (owner -> drone) is cleared in `ServerStateReset` and per player on disconnect. Tests: `IronManDroneV01429GameTests`.

## v0.14.29 (agent F) -- stagger combo, battle damage, JARVIS

**Repulsor -> melee combo** (`ironman/IronManCombo.java`, every mark). A repulsor hit (tap, charged, the Shift+R dash, the hand repulsor; on the Mark 1, which has no repulsor, the Strong Punch and the flamethrower) marks the target **Staggered** for 3 s: Slowness II for 1.5 s and a rotating electric-spark ring. The next vanilla melee punch an Iron Man wearer lands on it consumes the mark and adds `max(3, 0.5 x suit strengthBonus)` damage (Mark 1/2 +3, Mark III +3.5, ...) with an explosion / spark / crit burst and an anvil-crack sound. A punch followed by a repulsor hit within 1.5 s gives that repulsor +0.8 knockback. Hooks: one line each in `IronManAbilities.fireRepulsor` / `strongPunch` / `tickFlamethrower` (Mark 1 only), `IronManDash.hitAround`; the melee swing is detected via `PlayerAttackComboMixin` (HEAD/RETURN of `Player.attack`) + `AFTER_DAMAGE`, because ability hits share the `playerAttack` damage source. Registered from `IronManDamage.initialize`; cleared in `ServerStateReset`.

**Visible battle damage** (`client/ironman/IronManBattleDamage.java`, from the synced `TonyStarkState.suitIntegrity`, works for every mark incl. other players):
- < 60% integrity: occasional electric sparks from shoulders / arms / chest / legs (fewer, behind the camera, in first person).
- < 35%: the armour is drawn with a generated damaged copy of its own texture (`dynamic/ironman_battle_damage/*`, built once per texture and level): value-noise scorch blotches + dark cracks with a bright bevel, three cumulative steps at 35% / 20% / 8%. Glowmask texels are excluded so the eyes / reactor look identical; base PNGs and glowmasks are untouched. Mid-build reveal textures are left alone. Smoke puffs (large smoke under 20%) and the glow layer flickers off on random 2-tick slots (`IronManSuitGlowLayer` early-return).
- The closed visor HUD gets glass cracks: 2 under 35%, 4 under 20%, 6 under 8% (`renderVisorCracks`, called right after `visor(...)` in `IronManHud`).

**JARVIS** (`ironman/JarvisDialogue.java` server, `client/ironman/JarvisClient.java`, payload `IronManJarvisPayload`). Edge-triggered every 5 ticks from `IronManSuitTicker.tick`: suit online (full suit, no transition), energy < 25% / < 10%, integrity < 35%, first target lock, faceplate up/down (1 in 3), Protocol Phoenix firing, going under water, Mark 2 within 20 blocks of its icing ceiling, suit stored. Per-line cooldowns (20-90 s) plus a 3 s per-player gap that urgent lines (energy 10%, integrity, Phoenix, ceiling) skip. The first look at a player is a baseline (logging in suited is silent). Mark 1 gets only crude amber `SYSTEM` lines (power on / low power / power critical / hull damage). The client types the line into a wrapped speech box (max 220 px) above the hotbar for 4.5 s with a soft chime. `/jarvis on|off` (client command) mutes it, saved in `config/projecthero_client.json`; default on. Lang keys `message.projecthero.ironman.jarvis.*`.

Tests: `IronManV01429ComboJarvisGameTests`.
## v0.14.29 -- Mark 6 / Mark 7 kits + the orbital drop (agent C)

Both suits got their own kit classes (`ironman/ability/IronManMark6`, `IronManMark7`, wired from `IronManAbilities.trigger`) plus a shared held-beam helper (`IronManHeldBeam`). Every energy figure below is a base cost -- both suits keep their 0.6 cost multiplier. Pools, regen, flight drain and the 30 m/s flight cap are unchanged; both now also get Resistance I, the targeting system (lock-on / auto-aim) and indefinite water breathing (the 5 / 7 minute air tanks are gone).

**Mark 6** -- built round the film's new-element arc reactor:

| Key | Ability | Numbers |
|---|---|---|
| R | Repulsor (builder data) | tap 17 dmg / 10 energy / 1 s cd; hold 1 s = 26 dmg / 50 energy / 3 s cd |
| Sneak+R | Repulsor dash | 22 dmg, 50 energy, 8 s cd |
| G | HOLD: the 360-degree Repulsor Shield (`mk6_shield` -> the shared barrier; its HUD box reads the `repulsor_barrier` cooldown via `IronManMark6.hudCooldownId`) | as before (90% of every hit blocked, 40 energy/s, 6 s cd) |
| Sneak+G | Sonic Clap | 22 dmg, 50 energy, 8 s cd |
| X | **Arc Reactor Surge** (`mk6_surge`) | 10 s: x1.5 damage dealt (every hit the wearer is the attacker of -- repulsors, beam, missiles, melee), x1.5 flight speed + ceiling (client `DirectionalFlight`), +50% walk speed (transient `MOVEMENT_SPEED` modifier `projecthero:mk6_surge_speed`). 250 energy to start, then 150 energy/s; ends on X again, timer, empty suit, chestplate off or suit shutdown; 40 s cd from the end. Cyan reactor glow + sparks on the chest, eye glints for other viewers (never in the wearer's camera), SURGE meter + seconds on the X box |
| Sneak+X | Flares (advanced) | 10 s cd |
| Z | Unibeam, held (`mk6_unibeam`) | 24 per damage tick (i-frame paced), 90 energy/s, 30 blocks, 18 s cd from release |
| V | Shoulder Barrage (`mk6_barrage`) | 6 homing micro-missiles from alternating shoulders, 3 ticks apart, 20 dmg (8 splash) each, spread over lock -> crosshair -> nearest hostiles; 180 energy, 14 s cd |
| Sneak+V | Coloured entity highlight (`IronManAbilities.toggleEntityGlowFromWheel`) | |

The surge's damage boost is an `ALLOW_DAMAGE` cancel-and-reissue (`IronManMark6.initialize`, registered from `IronManDamage.initialize`). The timer is `TonyStarkState.abilityReadyAt["mark_6/mk6_surge_until"]` (synced -- the client flight and HUD read it; no codec change).

**Mark 7** -- R tap 20 / hold 1 s 30 (10 / 50 energy), Sneak+R dash 25; G HOLD 360 shield (`mk7_shield`), Sneak+G Flares (10 s cd); Z held Unibeam (`mk7_unibeam`) 28 per damage tick, 100 energy/s, 32 blocks, 15 s cd; melee +8; scan range 80. The 7-wedge wheel on V still re-binds X; every wheel weapon was retuned to hit at least as hard as the Mark III's equivalent (gametest `markSevenWheelHitsAsHardAsTheMarkThree`):

| Wheel pick (X) | Numbers |
|---|---|
| Micro-Missiles | 6 x 26 dmg (builder `missiles(6, 26, 160)`), 160 energy, 8 s cd (shared code) |
| Homing Missiles | 4 x 26 dmg, locked, 160 energy, 8 s cd (shared code) |
| Flamethrower | 12 dmg/s + burning, 5 energy/s, heat +38/s to 750, vents 20/s (builder `flamethrowerTuning`) |
| Wrist Laser | Mark 7 version (`IronManMark7`): 3 s beam, 15 per damage tick, carves soft blocks (griefing only), 150 energy, 20 s cd -- no systems overload and no one-shot-until-docked rule (those stay the Mark 4's) |
| Rocket | Mark 7 version: 40 dmg (28 splash, radius 3.5), 120 energy, 10 s cd |
| Supersonic / Entity glow | unchanged |

`IronManAbilities.dispatchWheelChoice` hands the Rocket / Wrist Laser picks to `IronManMark7.fireWheel` for this suit only.

**Orbital drop** (`IronManDeliveryPodEntity`): a sky call (`TRACKING_POD`, no loaded platform nearby) starts the pod 70 blocks above and 6 behind the owner (26 when they have no sky overhead); a loaded platform still launches it straight off the rack. It homes every tick -- its step is the owner's measured velocity (position delta, not the unreliable server delta movement) plus 1.2 -> 5 blocks/tick toward them (+0.25/tick) -- with a server flame / smoke trail and a denser client trail interpolated between ticks (visible to 256 blocks).
* Owner on the ground: it lands 2.4 blocks behind them with a flash / dust ring / boom (no block damage), then opens and fires the couriers as before.
* Owner airborne (`!onGround && !inWater && !passenger`): it matches them 1.3 blocks behind, brakes the fall (max 0.35 down, pushed to the client via `hurtMarked`), and clamps the pieces straight on (`IronManSuitUpManager.receivePart`) one every 3 ticks, boots first (cargo is sorted boots -> helmet); any worn piece already makes them fall-immune.
* Can't reach (still descending after 120 ticks, owner in another dimension, pod older than 600 ticks): `giveUp` puts the remaining pieces in the owner's pack, clears the pod's waiting transition and starts the ordinary staged suit-up (keeping the suit's charge). Offline / dead owner: cargo dropped at the pod, as before. While it carries cargo the pod keeps the owner's suit-up transition from timing out.
* Pack call while airborne: `IronManSuitCall.orbitalDrop` -- C (`autoEquipInventorySuit`) or the picker with the whole Mark 7 in the pack, while airborne, sends it by pod instead of the 12 s staged build (charge kept from the chestplate stamp). On the ground it builds normally.

**Models:** unchanged. `geo/mark_6` / `mark_vii` and their textures already come from `mark6_3d_model_pack` / `mark7_3d_model_pack` (converted v0.4.x; textures = the user-approved v0.14.21 repaint whose recorded pre-repaint hash for `mark_6` is exactly the pack's `mark6_skin.png`, and for `mark_vii` the pack skin with its black-as-transparent alpha restored -- see `docs/ARMOR_MODELS.md`).

Tests: `IronManV01429Mk67GameTests` (surge damage / drain / expiry / cooldown, shield / beam / barrage, Mark 7 rocket / laser / beam, orbital catch, airborne pack call, fallback); updated asserts in `HeroPackGameTests` (Mark 6 layout, air tanks -> water breathing, tap repulsor energy) and `IronManSuitUpV01421GameTests` (pod search box reaches the sky).
## v0.14.29 (agent D) -- suit calls through unloaded chunks, send-home for repair, compare panel

**Unloaded chunks.** Every flow that reaches a Suit Platform the player is nowhere near now goes through `ironman/suit/IronManChunkTickets`: `loadPlatform` puts a 100-tick `projecthero_suit_call` region ticket (level 33, no neighbour generation) on the platform's chunk and loads it synchronously, so the block entity itself takes / racks the real stacks and the change is saved when the chunk unloads again. The ticket expires on its own; nothing static to reset. `StarkPlatformRegistry` (unchanged, SavedData) is still what the picker reads for unloaded platforms -- it survives chunk unloads and restarts.

* **Far call** (Sneak+C picker / quick call / `/ironman suit`): the travel countdown is unchanged (3-30 s by distance); on arrival `tickPending` loads the platform via the ticket. Protocol Phoenix's countdown is a flat 2 s (`PHOENIX_DELAY`).
* **Loaded platform**: pieces fly straight off the rack only if the rack is entity-ticking and within 64 blocks (`STRAIGHT_FLIGHT_RANGE`); otherwise they come in from 26 blocks around the player like a far call. Same for the Mark 7 pod.
* **No more frozen couriers**: `IronManSuitPartEntity.spawn` never launches from a non-entity-ticking chunk, a courier whose next step would leave entity-ticking chunks clamps on at once, and the pod never steps into one (it snaps to its landing point). A send-home suit treats a dock that is loaded but not entity-ticking as out of reach. (An entity that steps into such a chunk freezes and is saved there with its stack.)
* **Deposits**: send-home (`queueHome`) and death recovery to an unloaded platform rack the stacks immediately with `IronManPlatformReturn.depositNow`; `StarkSuitReturnQueue` is only the fallback (platform gone / dimension absent). Its sweep also loads through the ticket now.
* Cross-dimension calls are still not offered (the registry is filtered by dimension, as before).

**Send home for repair.** Sneak+C *while suited* (any mark except the suitcase Mark 5, which keeps its fold) opens the Call Armour picker with a gold "send home, Nm" card for the worn suit (plus any carried pieces). Picking it takes the suit off (charge + integrity stamped on the stacks), it builds itself in front of the player and flies home -- to the platform it was last called off (each piece carries a `projecthero_home_platform` custom-data stamp written by `deliver`, cleared when it leaves again), else the nearest platform with room. The platform repairs it at the flat 5/s (10/s before v0.15.20). Plain C is unchanged (suit-down to the pack).

**Compare panel.** The picker's grid now shares the screen with a 150 px panel on the right (`ironman/ui/IronManSuitCompare`): hovered / focused card vs the worn suit, else a right-click-pinned card (gold border), else the last active suit. Rows: Energy (capacity), Integrity (max), Charge %, Condition %, Melee bonus, Regen (energy/s), Repair (worn self-repair/s), Flight (top speed in b/s from `DirectionalFlightModel.ironManSuit`), green / orange where better / worse, then the hovered suit's key abilities word-wrapped. Fits 320x240 and 426x240.

Tests: `IronManV01429CallGameTests` -- call from a platform in a verified-unloaded chunk ~700 blocks away (player isolated in its own force-loaded chunk so no other test's unowned platform answers) (listed with its charge, nothing leaves until arrival, suit on, platform + registry empty, exactly 4 pieces, home stamp, own platform preferred over a nearer one), worn suit sent home into an unloaded platform (racked at once, nothing on the queue, integrity kept), Protocol Phoenix from an unloaded platform, compare-panel layout / text widths.

## v0.15.3 -- damage / regen / faceplate / flight rules, platform arms retrieve + facing lock

All explicit user requests, every mark (1-7).

* **Immune while suiting up.** `IronManDamage.suitUpImmune` = Tony Stark power + `IronManSuitUpManager.assembling`
  (transition held with `transitionUp`). Every path that puts a suit on over time holds that state for exactly as long as
  it runs: the C piece-by-piece build, the Mark 5 suitcase, a called suit's courier pieces, the Mark 7 pod, the Suit
  Platform's arms deploy. `onAllowDamage` cancels every hit while it holds except `GENERIC_KILL` / `FELL_OUT_OF_WORLD`.
  Ends the tick the suit comes online or the suit-up is cancelled. Suit-downs / retrieves give no immunity.
* **No worn integrity regen.** `IronManSuit.armorRegenPerSecond` / `.armorRegen(..)`, `IronManEnergy.tickArmorRegen` and
  `WORN_REGEN_SCALE` are removed; the spec sheet "Self-repair (worn)" row, the Fabricator "Armour regen / s" stat and the
  Call Armour compare panel's "Repair" row are gone (lang keys deleted). Repair = a Suit Platform (flat 5 integrity/s since v0.15.20, was 10,
  `REGEN_INTEGRITY_PER_SECOND`; v0.18.11: 4 minutes, 10 for the two Hulkbusters and for any suit after a House Party) or creative, unchanged.
* **Integrity = 75% of the damage taken; hits land in full.** `integritySplit` / `mitigateSplit`, the 90/10 and 80/20
  splits and the per-hit energy cost are removed. `ALLOW_DAMAGE` now only *cancels* (Phoenix, suit-up, falls,
  bulletproof, the Mark III-line Energy Shield, arrows + fire on a powered Mark 1-5) or *reduces* (the Repulsor Shield's
  90% frontal block, kept). Everything else lands untouched. `AFTER_DAMAGE` -> `IronManDamage.onDamageTaken(player,
  source, taken)`: with that suit's chestplate on (powered or not) integrity loses `taken x IronManEnergy.INTEGRITY_PER_DAMAGE
  (0.75)` (fire / lava x `FIRE_INTEGRITY_MULTIPLIER` 0.05, kept), as an exact float (10 -> 7.5, fractions accumulate).
  `taken` is the damage that actually landed (after armour points / Resistance), so a barrier-reduced hit wears only
  what got through. At 0 integrity nothing more comes off, and the Slowness II + Weakness II failure effects still apply.
* **Faceplate auto-close.** `IronManFaceplate.autoClose`: an open faceplate shuts (same `helmet_close` swing via
  `IronManSuitFx.faceplateMoved` + `FACEPLATE_SEAL` sound, no chat line) on `IronManFlight.setFlying(true)` (double-tap or
  the Mark 1 burst), on any Iron Man ability key press through `IronManAbilityManager.handle` (not C = store suit), and on
  any landed hit (`onDamageTaken`, taken > 0). Never during a suit-up (the platform deploy holds it open on purpose).
* **Flight energy.** Every mark flies at a flat **3 energy/s** (`IronManSuit.DEFAULT_FLIGHT_DRAIN_PER_SECOND`, the builder
  default for `flatFlightDrainPerSecond`; the per-mark 2/s and 1/s overrides and the Mark 6 / 7 tiered drain are gone --
  the tiered code only runs for a suit that sets the flat drain to 0, none does). The Mark 1 X burst drains the same
  3/s (`IronManAbilities.TIMED_FLIGHT_DRAIN_PER_SECOND`, was 0). `IronManEnergy.regenPerSecond` halves the worn regen
  (`FLIGHT_REGEN_SCALE` 0.5) while `IronManFlight.isFlying` or the Mark 1 burst runs. Net: Mark 1 -2/s, Mark 2 -1.5/s,
  Mark 3 / 4 / 5 -0.5/s, Mark 6 -1.7/s, Mark 7 -1.5/s. Not configurable: there is no Iron Man config file; these were
  never configurable (builder data / constants), so no VersionedConfig migration was needed.
* **Suit Platform retrieve with the arms.** `PlatformDeployTimeline.retrieveFrame(t) = TOTAL - t`, `clampTick`,
  `removeTick`, `rackTick`. `retrieveFrom` lists the slots in deploy order; `tickRetrieve` holds the wearer (stance snap +
  `setFrozen`), lifts the faceplate when the jaws close on the helmet, moves each real stack armour slot -> rack in one
  tick at `removeTick` (charge stamped on; helmet first), sneak cancels after `CANCEL_GRACE`; `endSequence` unfreezes and
  shuts a faceplate the retrieve lifted if the helmet is still on. Pose `IronManSuitFx.POSE_PLATFORM_OFF` (7) = the deploy
  pose run backwards. The renderer draws the deploy frame `TOTAL - t` (the old v0.14.21 fly-home arc is gone); the piece in
  the clamp before it comes off is the wearer's own stack. `SEQ_STEP` / `SEQ_FLIGHT` / `retrieveReleaseTick` /
  `retrieveMoveTick` removed.
* **Back to the platform.** Deploy and retrieve both compute `seqYaw` = `awayYaw` (the open side's heading on the stance,
  else straight away from the platform centre), push it to the client once (`connection.teleport`) and re-assert body +
  head + yaw on the server every tick (`lockFacing`). `seqYaw` is synced in the BE update tag; the wearer's client
  (`client.ironman.PlatformFacingLock`, END_CLIENT_TICK, active while the synced pose is POSE_PLATFORM / _OFF and a platform
  within reach names them) holds the same heading and `mixin.EntityTurnLockMixin` zeroes mouse yaw (pitch still works),
  so nothing jitters. Released with the sequence (end or cancel). The arms already assumed this facing (v0.15.1 snapped to
  it once), so no target changes were needed.

Tests: `IronManV0153GameTests` (immunity through a real C suit-up and a platform deploy, none on retrieve; no regen on all 7
marks; faceplate closes on take-off / ability / damage; 10 -> 7.5 + full hit on all 7 marks, fraction accumulation, fire
rate, zero floor; 3/s drain + halved regen per tick on all 7 marks; retrieve timetable; live retrieve order / stance /
yaw held / faceplate / racked; deploy yaw held; sneak-cancel mid retrieve). Updated: `IronManV01430GameTests` (3/s),
`V01422GameTests` (burst drain 3), `HeroPackGameTests` / `IronManMk5V01429` / `IronManV01427Mark12` / `IronManV01427Mark3`
(regen + split asserts removed; Mark 1 real-hurt test now asserts the full 10 lands + 7.5 integrity), `IronManV01427Mark3` Mark 4 hit test (lands + 15 integrity via AFTER_DAMAGE), `DirectionalFlightGameTests` (Mark 6 flat 3/s), `IronManSuitUpV01421` retrieve timeout 200 -> 300.

## v0.15.4 -- private highlight + Mark 6 / Mark 7 rework

**The mob highlight is private to the wearer (explicit user request, asked for repeatedly).** `ironman.IronManHighlight`
holds the whole decision and its class javadoc states the rule. Leak paths found and closed:
* `EntityGlowMixin` hooks `Entity#isCurrentlyGlowing`, which vanilla also calls on the **server** thread
  (`LivingEntity#updateGlowingStatus` sets shared flag 6, synced to every tracking player). In single-player / LAN the
  integrated server shares the host's JVM, so the hook answered for server entities with the host's view and every
  guest / squad mate saw the outlines. Now `IronManHighlight.mayDecide(entity)` (client-side entities only) gates the whole
  mixin -- Iron Man and every other sense (Spider-Sense, Predator Vision, Ring Scan, Wolverine, Titan Roar, Thermal /
  Echolocation / Magnetic / Shadow) -- plus the Iron Man colour hook.
* `TonyStarkState` is synced to all players (others render battle damage / flight poses from it). `SYNC_CODEC` now sends
  `TonyStarkState.forSync(s)` (highlight masked off); the wearer alone gets the real value through the `targetOnly`
  attachment `ModAttachments.IRON_MAN_HIGHLIGHT_ON`, mirrored every tick by `IronManSuitTicker.mirrorPrivateHighlight`.
  The HUD chip / V box, the wheel and `IronManHighlight.outlines` (client side) read that attachment.
* `TonyStark.activationFx` no longer gives the new owner 3 s of vanilla `GLOWING`.
* Checked and already private: the targeting lock (`IronManLockPayload`, wearer only), JARVIS scan (chat to the wearer),
  flares (Blindness / Slowness only). No Iron Man code applies `GLOWING` / `setGlowingTag` any more.
Tests: `IronManHighlightPrivacyGameTests` (a suited owner + a squad-mate mock player: after the auto highlight,
targeting lock, JARVIS scan and flares the zombie / cow have no Glowing effect, no glowing tag, no shared flag 6; the
mate's captured packets hold no lock payload and no glowing entity data while the owner's do hold the lock; the
all-players sync masks the highlight), `IronManRound2.syncCodecStillRoundTrips`.

**Mark 6 / Mark 7 modern kit** (`IronManMark6`, shared; `IronManMark7` only adds its Z):

| | Mark 6 | Mark 7 |
|---|---|---|
| Energy | 4000, +5/s | 4500, +5/s |
| Integrity | 2500, repairs 1/s worn | 2750, repairs 1/s worn |
| Passives | Resistance II (chestplate), Regeneration I below full HP (3 energy/s while applied), +7 melee, auto-feed, water breathing, targeting | same |
| R / Shift+R | Repulsor 17 (26 charged) / Dash 22 | 20 (30) / 25 |
| G / Shift+G | wheel weapon / Sonic Clap 22 | wheel weapon / Sonic Clap 24 |
| X / Shift+X | Flares (in the air: 20 s supersonic boost instead) / JARVIS scan | same |
| Z / Shift+Z | Unibeam hold (24) / -- | **red laser** hold (22, 70 e/s, 10 s cd) / Unibeam hold (28) |
| V / Shift+V | hold-V wheel (pick on release) / hold the 360-degree energy shield | same |
| C | store suit | store suit (orbital drop unchanged) |

Wheel (`IronManMark6.WEAPONS`, per-suit pick in `<suit>/mk6_weapon_choice`): Shoulder Barrage (6 homing, 20 / 22),
Micro-Missiles (shared volley, 6 x 22 / 6 x 26), Wrist Laser (3 s, 13 / 15 per hit, no overload), Flamethrower (shared,
builder heat), Rocket (36 / 40). The Arc Reactor Surge, the old G hold-shield and the Mark 7's Sneak+V / wheel highlight
toggle are gone (the highlight is automatic from the Mark 3 up). New builder data: `wornIntegrityRegen`,
`hurtRegeneration` (`IronManEnergy.tickRecharge` / `IronManMark6.tickRegeneration`; only the kit's own ambient
Regeneration is ever removed). `IronManHeldBeam.Spec` gained `beamKind` + `laser` (wrist origin, lock-first precise
hit); beam kind 5 = the solid red laser in `IronManAbilityVisuals`. S2C wheel payload `mk6:<suit>` opens
`IronManWeaponWheelScreen.modern`. Tests: `IronManMk67V0154GameTests`; the v0.14.29 Mark 6 / 7 kit tests were removed
from `IronManV01429Mk67GameTests` (orbital-drop tests kept); HeroPack / Round2 / V0153 updated for the new pools.

## v0.15.9 -- Mark 8

The user's red/gold skin model (`scratchpad/mark8_skin.png` -> `scratchpad/gen_v0159_mark8_model.js`):
`textures/armor/mark_8.png` is the skin pixel for pixel, `mark_8_glowmask.png` = its #b9d4e3 light texels (eye slits,
chest reactor, palms, boot soles), `geo/mark_8.geo.json` = the shared skin rig (`mark_vii.geo.json`, identifier renamed).
Suit id and item ids are both `mark_8` (`iron_man_mark_8_*`, `mark_8_blueprint`).

* `IronManSuits.MARK_8` (tech 3, mark 8): 5000 energy at 5/s, 3000 integrity (no worn repair -- v0.15.9 user rule; platform docking repairs), Regeneration I while
  hurt (3 e/s), Resistance II, +8 melee, water breathing, auto-feed, x0.6 ability cost -- the Mark 7's rules. Kit = the
  Mark 7's (`IronManMark6.MARK_8_TUNING` = the Mark 7 numbers; `IronManMark7.isLaserSuit` / `MARK_8_RED_LASER` /
  `MARK_8_BEAM` with their own `mark_8/...` cooldowns). C = Sentry Mode (separate v0.15.9 work).
* `SummonType.FLYING_SET` + `SuitUpType.MECHANICAL_REMOTE`: a Stark Glasses call (`StarkGear.GLASSES_MIN_MARK` = 8) flies
  the pieces in from the platform -- no pod; the Colantotte Bracelets stay Mark 7 only. Protocol Phoenix (Mark 7+) ranks
  by mark, so it picks a Mark 8 over a Mark 7.
* Progression: `MARK_ORDER` ends `mark_vii, mark_8` (the Mark 8 Blueprint unlocks once the whole Mark 7 is built);
  `FabricatorRecipes.armorSet("mark_8", 3, 5, SUIT_COMPUTER)` -- one cost tier above the Mark 7 (+1 plate per piece) with
  a Suit Computer as the signature part. Material `IronManArmorMaterials.MARK_8` = the Mark 7's.
* Lists naming every mark: `SuperheroArmorVisuals`, `IronManSuitGlowLayer.MARKS`, `IronManFirstPersonGauntlets.DESIGNS`,
  `HeroPackGuide` (progression step + Mark 8 section), wheel title `mk8_title`. Everything else (call picker, gantry,
  platform, Sorter, HUD, JARVIS, suit-up FX, Phoenix) keys off the suit definition generically.

Tests: `IronManMark8V0159GameTests`.


## v0.15.12: Vibranium Plating and the Ultron Uprising

The Ultron Uprising (`docs/ULTRON_REFERENCE.md`) pays **Vibranium Plating**. Smithing table, no template: an unplated
Iron Man armour piece + a plating = +2 armour and +1 toughness on that slot (`ultron/item/VibraniumPlating`, component
`projecthero:vibranium_plated`, extra attribute modifiers on the stack). Tooltip line and an I-key spec-sheet row
("Vibranium plating n / 4"). Iron Man armour only. JARVIS has five Ultron lines (`JarvisDialogue.speak`), the
lock-on targets Ultron's drones and relay pylons, and Ultron's hits wear a worn suit's hull 10% harder.
Tests: `UltronV01512GameTests`.

## v0.15.19: hand-built suit-down for Marks 2-7, death drops, landing ends every flight

* **Marks 2-7 C suit-down = by hand, like the Mark 1** (explicit user request). `IronManSuitRemoval.kindFor` maps
  `mark_2 / mark_iii / mark_4 / mark_6 / mark_vii` to the new `KIND_WORKSHOP` (code 5 on `transitionManual`, style /
  pose 72: `IronManSuitFx.STYLE_WORKSHOP_OFF` / `POSE_WORKSHOP_OFF`). Same order and beats as the Mark 1 removal
  (helmet -> chestplate -> greaves -> boots, ~20 s for a full suit), but in the workshop build's style: the **wrench**
  (`PROP_WRENCH`, ratchet clicks) instead of the hammer -- faceplate pushed up, neck bolt ratcheted, helmet lifted off;
  gauntlet clamp popped, gauntlet bolt ratcheted, reactor twisted out (`EV_POWER_DOWN`), chestplate hauled overhead;
  hip bolts ratcheted, greaves popped open and pulled off; ankle bolts ratcheted, step out of the boots. Each plate is
  pulled (`EV_PULL`: the real stack goes to the main inventory that tick via `removeForSuitDown`, unchanged), held,
  dropped to the left and vanishes (`IronManManualSuitUpLayer.renderHandRemoval` / `renderDroppedPlates`, now for both
  by-hand kinds). Synced through the pose clock + variant, so every viewer sees it. The Mark 5 keeps its suitcase fold,
  the Mark 8+ the reverse build, the gantry / platform removals are untouched. The v0.15.15 retract (`KIND_SLEEK`, pose
  71) is no longer chosen for any mark but its code and texel wave are kept.
* **Death = vanilla drop.** The "changes 10" death recovery (suit flies home to a platform) has been gone since v0.15.11;
  v0.15.19 adds `IronManV01519GameTests.aWornSuitDropsLikeArmourOnDeath` (a real `ServerPlayer.die`: the four real
  pieces land as ordinary item entities at the death spot and stay there) and `keepInventoryKeepsTheSuit`. Iron Man
  items have no despawn-on-drop rule. `StarkSuitReturnQueue` stays for send-home / Sentry / suit-part returns, and still
  delivers any record an older version wrote (old death returns included), so existing worlds lose nothing.
* **Touching the floor ends every hero flight** (explicit user request). Shared rule `flight.FlightLanding`: on the
  ground, past a 10-tick take-off grace, and not rising (`getKnownMovement().y <= 0`; on the server that is the client's
  last reported movement). Each system ends the flight through its own off path: Iron Man (every mark; the Mark 1 Flight
  Burst too, via `endTimedFlight` + `setFlying(false)`, the landing slam still fires), Repulsor Boots, Nova, Kryptonian,
  Green Lantern (they already landed; now with the rising check), Thor (rising check added to its cooldown grace), Max
  Steel Turbo Flight (`exitToBase`, as re-pressing the key), the Flight-power `HeroFlight` and `TimedSelfFlight`.
  Creative flight is never touched. Take-off ticks live in `FlightLanding` (cleared by `ServerStateReset`).

Tests: `IronManV01519GameTests`, `IronManV01515GameTests.marksTwoToSevenComeOffByHandPieceByPiece`,
`DirectionalFlightGameTests.ironManFlightTickKeepsItsDrain` (grace then landing).

## v0.15.20 -- platform repair rate, welding arms, HUD coordinates

* **Suit Platform rates.** A racked suit repairs a flat **5 integrity/s** (`IronManSuitPlatformBlockEntity.REGEN_INTEGRITY_PER_SECOND`, was 10) and charges at the suit's **own passive Arc Reactor rate** (`IronManEnergy.platformEnergyPerSecond` = `IronManSuit.energyRegenPerSecond()`: Mark 1 2/s, Mark 2 3/s, Mark 3+ 5/s; never the halved in-flight rate). The flat `REGEN_ENERGY_PER_SECOND` constant is gone. The platform screen's REGEN plate shows the stored suit's own energy rate (a dash when empty), and its tooltip gives both rates.
* **Welding arms.** While the racked suit is below max integrity the block entity's synced `repairing` flag is on (sent with `sendBlockUpdated` only when it flips). `IronManSuitPlatformRenderer.renderWelding` then raises two small gantry arms (`StarkGantryRenderer.drawWeldingArm`, the same parts and two-bone IK at 0.55 scale) out of the pad's front corners over `REPAIR_ARM_TICKS` (14). They turn with the rack, sweep their torch tips up and down the suit's front out of step, draw an additive white-hot tip with a seam that cools to orange behind it, and throw electric sparks, small flames and the odd puff of smoke. The server plays a quiet fire-hiss every 9 ticks, plus a chain clink now and then. Once the suit is whole the arms sink back into the pad.
* **HUD coordinates.** The clock line (`hud.projecthero.ironman.clock_pos`) now reads `HH:MM  DAY n  X x  Y y  Z z`. The HUD block widens to fit it (capped at the screen width) instead of clipping it to the fixed 150 px, which used to cut Z off once X reached three digits.

## v0.16.1 comic rework

**Explicit user design, supersedes every earlier energy / kit / per-mark stat section above** (sections 11, 13, 13b, 14,
the v0.14.27-v0.15.9 kit tables and every "energy" figure are history now). The models are placeholders: each suit
still points at its existing geo / texture; the new **Mark 1 V2** uses `geo/mark_1.geo.json` with a gold copy of the
Mark 1 texture (`textures/armor/mark_1_v2.png`, generated by `scratchpad/gen_v0161_ironman_comic_assets.js`).

### Progression (linear, Blank Blueprint / Fabricator as before)

`IronManItems.MARK_ORDER` = Mark 1 (`mark_1`, crafting table) -> **Mark 1 V2** (`mark_1_v2`, NEW: each piece = the
Mark 1 piece + gold ingots + **Gilded Plating** at the Fabricator, `FabricatorRecipes.mark1V2Upgrade`) -> Mark 2
(`mark_2`) -> Mark 3 (`mark_iii`) -> Mark 4 **HYDRO** (`mark_4`) -> Mark 5 **STEALTH** (`mark_v`) -> Mark 6 **SILVER
CENTURION** (`mark_6`) -> Mark 7 **SPACE** (`mark_vii`) -> Mark 8 **HULKBUSTER** (`mark_8`). Existing item ids are kept
(worlds keep their suits); display names changed. New signature components (Fabricator, also in the creative tab):
Gilded Plating (V2: 3 gold + 2 metal plating -> 2), Pressure Hull (Mark 4: titanium-gold plate + 4 prismarine shards +
nautilus shell -> 2), Stealth Coating (Mark 5: 2 black dye + echo shard + phantom membrane + metal plating -> 2),
Thermal Shielding (Mark 7: titanium-gold plate + 2 magma cream + blue ice -> 2), Hydraulic Frame (Mark 8: 2 servo
motors + 2 pistons + iron block -> 1). The Mark 1 V2 has `markNumber` 1 (`IronManSuits.byMark(1)` stays the Mark 1);
sorting uses `IronManSuit.progressionIndex()`.

### No suit energy

`IronManEnergy` is an inert shim (energy / stackEnergy always `FULL` = 1000, spend / has always succeed, set / add
no-ops, `IronManSuit.energyCapacity()` = `FULL`). Old saves' `suit_energy` map and the stacks' `SUIT_ENERGY` component
are read and ignored (`stampStack` now removes the component). Abilities run on cooldowns only, flight is unlimited
(Mark 1: no sustained flight -- hops and glide), the HUD has no EN bar, platforms / gantries only repair, calls (Mark 7
pod, Mark 8, Phoenix) cost nothing, Sentry Mode and the Remote Pilot drone run until their integrity is gone. The
Fabricator's own machine energy is unchanged. Converted drains:
* `UltronConfig.hijacker.ironManEnergyDrain` -> `ironManIntegrityDrain` (0.05 of max integrity) + `ironManLockoutTicks`
  (40): a latch tears 5% of the hull off and locks the suit out 2 s.
* `ContagionConfig.assimilation.empEnergyDrain` -> `empLockoutTicks` (60): a Proximity Mine EMP locks the suit out 3 s.
* The lockout is `IronManIntegrity.lockout` = the synced `overloadUntil` timer (no flight, no abilities while it runs).
Both keys belong to the unreleased v0.16.1 Ultron content, so they merge in from defaults (no VersionedConfig bump).

### Integrity is the resource (`IronManDamage.absorb`, `IronManIntegrity`)

While the worn suit (chestplate on) has integrity it absorbs `IronManSuit.absorbShare()` of every hit: that part is
removed from the hit the wearer takes and comes off integrity 1:1 (a hit bigger than what is left lands the rest).
Falls, starvation, drowning, suffocation, cramming, the border and /kill are never absorbed. Ultron's hits wear the
absorbed share 10% harder (`UltronCombat.drainSuit`). At 0 the suit is **disabled**: no flight, no abilities (the
Hulkbuster's Replacement Pod is the one exception), Slowness IV + Weakness II, a dark visor HUD ("SUIT DISABLED"),
battle damage kept; it absorbs nothing until repaired. Repair: Suit Platform / Stark Gantry (5/s); the Mark 6 (8/s) and
Mark 7 (15/s) also self-repair after 10 s without taking or dealing damage (`IronManIntegrity.OUT_OF_COMBAT_TICKS`,
applied once a second); the Hulkbuster never self-repairs (Replacement Pod: +30%). Shared rules kept: fall immunity,
bulletproof vs the mod's guns, 0.175 knockback resistance per piece (Hulkbuster 0.25 = immune), Vibranium Plating I/II,
the Firewall Chip. Outgoing: Hydro x1.5 while its wearer is in water, Hulkbuster x1.5 on bosses (`KryptonianCombat.isBoss`)
and the Hulk, JARVIS-scanned targets +25%, Marked Shot x1.5 for 3 hits (`IronManComicState.outgoingMultiplier`).

### Stats

| Mark | H/C/L/B, toughness | Integrity | Absorb | Flight (sprint) | Melee | Specials |
|---|---|---|---|---|---|---|
| Mark 1 | 3/8/6/3, 2 | 600 | 20% | none: hop + glide | +6 | walk -10%, sinks / slow in water, 1.25x, no night vision |
| Mark 1 V2 | 3/8/6/3, 2 | 750 | 25% | 12 (18) | +6 | ices up above Y 320 |
| Mark 2 | 3/8/6/3, 2.5 | 1000 | 30% | 18 (28) | +7 | lock-on, water breathing, Briefcase, ices above Y 320 |
| Mark 3 | 3/8/6/3, 3 | 1400 | 35% | 20 (32) | +8 | lock-on, water breathing, auto-feed |
| Mark 4 Hydro | 4/9/7/3, 3 | 1800 | 40% | 14 (22) | +8 | swims ~3x (Dolphin's Grace + water efficiency), Conduit Power vision, water breathing, x1.5 in water |
| Mark 5 Stealth | 3/8/6/3, 3 | 1100 | 30% | 20 (34) | +7 | silent: no steps / swim sounds (`IronManStealthMixin` / `StepMixin`), no vibrations (`IronManStealthVibrationMixin`) |
| Mark 6 Centurion | 4/9/7/4, 3.5 | 2200 | 45% | 22 (38) | +9 | Resistance I, self-repair 8/s |
| Mark 7 Space | 4/9/7/4, 4 | 2600 | 50% | 24 (44) | +9 | fire / lava / freeze immune, no ceiling, self-repair 15/s, pod + bracelets |
| Mark 8 Hulkbuster | 5/10/8/5, 5 | 4500 | 60% | 10 hover | +16 | x1.45 (~3 blocks), knockback immune, x1.5 vs bosses / Hulk, Sentry Mode |

All but the Mark 1 and Mark 7 have an altitude ceiling at Y 320 (the V2 / Mark 2 ice up there). Water breathing and
lock-on from the Mark 2 up, auto-feed from the Mark 3 up, Haste as before.

### Controls (tap / Shift; every move has its own cooldown, `IronManComicKit`)

Damage = what lands per hit / bolt / missile; cooldown in seconds.

| Mark | R | G | X | Z | V |
|---|---|---|---|---|---|
| 1 | Iron Punch 15 (1) / Ground Pound 12 (8) | Flamethrower 8/s held / Smoke Screen (14) | Rocket-Boot Hop (2) / Glide 10 s (4) | Shoulder Rocket 30 (8) / Cluster Rocket 3x12 (14) | Electromagnet (8) / Magnetic Repel 4 (8) |
| 1 V2 | Palm Repulsor 12 (1) / Dash 14 (7) | Magnet Pull 4 (6) / Magnet Push 6 (6) | Rocket Skates (10) / Skate Spin-Kick 14 (6) | Chest Lamp Flash (10) / Searchlight (12) | Oil Slick (12) / Ignite Slick 6 (10) |
| 2 | Repulsor 11, hold 1 s = charged 20 / Dash 16 (8) | Tractor Beam (hold, release throws) 8 (9) / Pressor Blast 10 (7) | Flares (10) / Supersonic Boost (25) | Unibeam 26 (12) / Unibeam Flash 8 + stun (10) | Mob Highlight (1) / JARVIS Scan +25% (15) |
| 3 | Rapid Repulsors 3x9 (1.5) / Dash 19 (8) | Pulse Bolts 8, 3rd stack pops 20 (1.5) / Sonic Clap 20 (8) | Micro-missiles 4x18 (10) / Missile Barrage 8x16 (18) | Triangular Unibeam 32 (12) / Unibeam Sweep 22 (14) | Energy Shield 75% 6 s (16) / Shield Bash 18 (8) |
| 4 Hydro | Sonar Pulse 6 + stun (10) / Sonar Mark (14) | Torpedo 30 (6) / Depth Charge 28 (12) | Propeller Dash 16 (6) / Whirlpool 3/s (16) | Headlamp Beam 14 (5) / Floodlight (14) | Ballast Anchor 10 (12) / Pressure Crush 24 (14) |
| 5 Stealth | Silenced Repulsor 14, x2 unaware (1) / Silent Takedown 45 unaware (12) | Chameleon Cloak 10 s (25) / Light-Bend Blink (6) | Sensor Jammer (14) / EMP Pulse (18) | Low-Glow Shot 26 (4) / Marked Shot (14) | Holo-Decoy (18) / Decoy Swap (10) |
| 6 Centurion | Repulsor 17 (0.5) / Dash 22 (7) | Pulse Bolts 10 (1.2) / Pulse Storm 8x8 (12) | Ricochet 20 through 4 (6) / Chameleon Effect 6 s (20) | Heavy Tri-Unibeam 40 (12) / Overcharge 75 (25) | Energy Shield 80% 6 s (15) / Overload Burst 30 (14) |
| 7 Space | Repulsor 20 (0.5) / Dash 25 (7) | Vacuum Micro-missiles 6x20 (10) / Orbital Strike 12x18 (22) | Flight Boost (toggle, 1) / Meteor Dive 15 + 1.5/block, max 80 (10) | Solar Beam 30, x1.5 in sun (10) / Solar Flare 22 (16) | Gravity Tether (12) / Zero-G Field (20) |
| 8 Hulkbuster | Punch Combo 26 + 26 + 38 in one clip (2) / Rocket Fist 45 (8) | Pile-Driver 40 (10) / Earthquake Stomp 32 (14) | Grab & Pound 2x20 (12) / Grab & Throw 18+18 (10) | Chest Mega-Beam 5 x 18 (20) / Missile Swarm 10x18 (18) | Hydraulic Brace 70% 5 s (25) / Replacement Pod +30% (180) |

C: build / store (Mark 2: fold into the Briefcase; Mark 8: Sentry Mode); Sneak+C picker / send home (Mark 8, as before);
H faceplate. Code: `IronManComicKit` (data), `IronManComicRouter` (press picks tap / Shift and remembers it for the
release; cooldown + disabled checks), `IronManComicMoves` (every move), `IronManComicState` (shields / brace / cloak /
holds / glide / dive / channels, world areas -- smoke, oil slick, whirlpool, zero-G, decoy, jam field -- and delayed
follow-ups, all static and cleared in `ServerStateReset` + on disconnect), `IronManComicFx` (aim, beams, cones,
missiles, particles). Reused: `IronManDash`, `IronManSonicClap`, `IronManFlares` (fire + supersonic boost),
`IronManGroundPound.pound`, `IronManAbilities.strongPunch / flamethrowerKey / repulsorSlot / toggleMobHighlight`,
`IronManJarvisScan.run`, `IronManMissileEntity` (+ `withCluster`, `withVacuum`, `withTorpedo`). The old kit classes
(`IronManMark3`, `IronManMark6`, `IronManMark7`, the Mark 1 timed flight / wrist laser paths) are unreachable now but
kept. New poses `IronManAbilityFx.COMIC_*` (80-91, `IronManAbilityPose`), new beam kinds 6-11 (pulse violet, light,
tractor teal, solar gold, stealth thin cyan, mega white-blue). The Searchlight / Sonar / JARVIS scan / Marked Shot
outlines go to the wearer alone (`IronManComicMarkPayload` -> `IronManHighlight` client marks; nothing is set on the
entities -- the private-highlight rule).

### Delivery remap

* The **Briefcase** (the old Mark V Suitcase item, id `mark_v_suitcase` kept) carries the **Mark 2**
  (`IronManSuitUpManager.BRIEFCASE_SUIT`; Mark 2 = `SUITCASE_ITEM` / `SUITCASE_MOVIE`). A case packed before v0.16.1
  still holding Mark 5 pieces hands them back as loose armour on right-click and stays, empty, as the Mark 2's case.
  Platform / menu suitcase hooks key off `BRIEFCASE_SUIT`.
* The **Mark 5 Stealth** is an ordinary suit (C puts it on / takes it off by hand in the workshop style).
* The **Mark 7 Space** keeps the orbital pod and the Colantotte Bracelets.
* The **Mark 8 Hulkbuster** keeps Sentry Mode and the Stark Glasses call (Mark 8+); a call always drops it in from the
  sky (orbital drop) instead of off the platform.

### HUD / screens

HUD: integrity is the main Gauge (`INTEGRITY abs n%`); no EN bar; a disabled suit shows a near-black visor with a
flickering "SUIT DISABLED"; each key box shows the tap move (the Shift move while Shift is held, gold border + arrow),
its cooldown, and a thin red line on top while the other variant cools down; Left Alt lists "[R] tap / Shift: ...".
The I-key spec sheet, the Fabricator "View more" panel, the Call Armour cards / compare panel (Absorb, Self-repair rows
replace Energy / Charge / Regen), the Suit Platform screen (repair rate, integrity + absorb bars) and the Gantry menu
show the comic stats and moves (`ironman.ui.IronManComicText`).

Tests: `IronManComicV0161GameTests`.

### Models, the Hulkbuster body, costs (v0.16.1, second pass)

* **Suit skins.** (v0.17.7: the Mk I / III / IV Hydro / VI / VII Centurion and the Hulkbuster body now wear PlanetMinecraft
  skins -- see "v0.17.7 suit look" at the end; do NOT re-run the install script below for those, it would put the old art back.)
  The user-approved 64x64 skins + glowmasks (main checkout `scratchpad/concepts_ironman/skins/`) are the
  armour textures of the Mark 1 V2, 2, 3, Hydro, Stealth, Centurion and Space (`scratchpad/install_ironman_comic_skins.js`,
  repeatable). Every Iron Man geo already is the skin-layout rig (`mark_vii.geo.json`: base cubes +0.25, outer layer +0.5,
  helmet outer +0.75, `faceplate` its own bone on the helmet front, thigh + boot split), so they drop straight in; the
  Mark 5 geo was rebuilt from that rig without the old blade bones. The Mark 1 keeps its model and texture. Suit `.name`
  keys are the short "Mark n" (HUD header, call cards, blueprint track); the comic name is in `.comic` (spec sheet
  "Armour" row) and on the armour items. The blueprint track node is 20 px (min spacing 32) so nine marks fit 320 px.
* **Hulkbuster body.** While the full Mark 8 is worn the player is drawn as the segmented GeckoLib body
  (`geo/ironman/hulkbuster_body.geo.json`, `textures/armor/hulkbuster_body.png` + glowmask,
  `animations/ironman/hulkbuster_body.animation.json`; generator `scratchpad/gen_hulkbuster_body.js`, solid gauntlet fists
  -- no separate finger / thumb cubes) instead of the player + armour (`PlayerRendererHulkbusterMixin`,
  `client.ironman.IronManHulkbusterRenderer / Animatable / Model`), at model scale 1 (~2.9 blocks; GeckoLib's 1.45x scale
  attribute is divided back out). `head` follows the look, `flinch` jolts on a hit (both never keyed). Each Mark 8 move
  sends an `HB_*` pose (`IronManAbilityFx.HB_PUNCH` .. `HB_REPLACEMENT_POD`) that plays its clip; the damage lands on the
  clip's strike ticks from `scratchpad/hulkbuster_anim_timing.json` (the "hit" ticks include the 4-tick transition):
  punch combo 10 / 20 / 30, rocket fist launch 16 + return 40 (`HulkbusterFistEntity`, drawn as the body's `forearm_r` +
  `hand_r` by `HulkbusterFistRenderer` while the clip hides the arm), pile driver 20, earthquake 16 (then the wave rolls
  on), grab seize 10 -> pound clip at 16 (hits +14 / +24) or throw clip at 16 (release +14), chest beam pulses every 7
  ticks from 14 to 42, missile swarm from 16 one a tick, replacement pod clamp 20, brace held. Locomotion: jet_hover in
  flight, land after a fall, jump going up, run / walk / idle. A Mark 8 Sentry is the same body (sentry_idle open,
  sentry_close closing; `IronManHulkbusterSentryRenderer`). First person shows the body's own huge forearms / fists
  (`IronManHulkbusterFirstPerson`, `ItemInHandRendererHulkbusterMixin`).
* **Costs** (raw units, `IronManRecipeCostV01421GameTests`, strictly rising again): Mark 1 34.7 < Mark 1 V2 52.1 (the Mark
  1 pieces counted at full cost + one Gilded Plating a piece, 1 gold in the chest, a micro-thruster in the boots) < Mark 2
  55.2 (+2 titanium-gold plates a piece) < Mark 3 117.1 < Hydro 135.5 (Pressure Hull: metal plating + 4 prismarine +
  nautilus) < Stealth 139.0 (Stealth Coating: 2 black dye + echo shard + phantom membrane + 2 metal plating + amethyst) <
  Centurion 140.1 < Space 148.6 < Hulkbuster 163.1. The five signature parts are Fabricator-only (no crafting-table JSON).
* Comic statuses (shield, brace, cloak, glide, holds...) end when another suit comes on without a tick in between.

## v0.16.7 Era I core (the Gantry Age) -- plan: docs/IRONMAN_ERA1_PLAN.md

* **Suits / order.** `IronManItems.MARK_ORDER` = mark_1 (Mk I Cave-Forged) -> mark_1_v2 (Mk II Golden Avenger) -> mark_iii
  (Mk III Classic) -> mark_4 (Mk IV Hydro) -> mark_v (Mk V Stealth) -> mark_2 (Mk VI Suitcase) -> mark_6 (Mk VII Silver
  Centurion) -> mark_vii (Mk VIII Space) -> mark_8 (Hulkbuster I Bruiser); `FabricatorRecipes.ARMOR_BUILD_ORDER` follows.
  Item / suit ids unchanged. Lang: `.name` = the full name, `.comic` = the subtitle, `.short` = "Mk I" (blueprint track).
  Era I stats live in `IronManSuits` (integrity / absorb / melee per the plan table, `energy(cap)` + `energyRegen`); only
  the Mk III, Mk IV and Mk V have `manualFlight` (v0.16.7 (user): the Hydro and the Stealth fly too); Mk I scale 1.0; Mk IV land walk -25% + lower jumps (v0.17.7, see "Mark 4 Hydro moveset"). `IronManSuit.eraOne()`.
* **Costs.** The Mk VI Suitcase (mark_2) is now an `armorSet` (cost tier 3, micro-thruster signature, ~140.3) so it costs
  more than the Mk V Stealth (139.0); Centurion / Space / Hulkbuster moved one tier up (~142.4 / ~157.7 / ~165.4).
  Arc Reactor Mk1 recipe: 4 iron, 4 copper, a redstone block (v0.18.7: replaced, see section 3 -- 4 iron blocks, lapis, amethyst, diamond, redstone block, copper block).
* **Energy (Era I only).** `IronManEnergy` is real for `IronManEraOne.SUITS` (later suits keep the always-full shim):
  `energy` / `stackEnergy` / `setEnergy` / `drain` / `drainRunning` / `brownedOut`; `stampStack` keeps `SUIT_ENERGY` on Era I
  stacks; `spend` / `has` stay no-ops for every suit (legacy helpers reused by Era I moves never double-charge). Router:
  `IronManEraOne.canPay` on the press ("LOW POWER"), `pay` (kit `energyCost`) on the edge the move goes off. Held / toggled
  moves call `IronManEraOne.drainTick(player, suit, moveId)` every tick (false = stop). Worn: `tickRecharge` = the Mk III's
  flight drain (2/s, sprint 4/s, `flightDrainTick`, every Era I flier) + once a second `rechargeStep` (own regen; standing on a complete
  Gantry floor +50/s and a 5/s repair). Brownout at 0 (`TonyStarkState.brownout`, saved in the misc group): no moves /
  flight / hover (the ticker treats it like a lockout), armour + absorb still work, back at 10%.
* **Gantry-only** (`ability.era1.EraOneGantry`): `IronManSuitUpManager.beginSuitUp` / `beginSuitDown`,
  `IronManSuitCall.execute` / `commandCall` / `callPiece`, the `gather` listing (calls, glasses picker, Phoenix,
  auto-equip) and send-home of a worn suit all refuse an Era I suit ("Era I suits suit up in a Stark Gantry"); plain C with
  only Era I armour in the pack says so. Hand / shift-click / dispenser equipping was already blocked for all Iron Man
  armour. A Suit Platform repairs (5/s) and fast-charges (+50/s) an Era I suit only with a complete Gantry floor within 20
  blocks (`IronManSuitPlatformBlockEntity.gantryInRange`, cached 1 s, synced as `GantryNear`); otherwise it only trickles
  the suit's own regen and the platform screen says why.
* **Emergency eject** (`ability.era1.EraOneEject`) (v0.18.11: this moved to **H** -- see "The H key" at the end): Shift+C (routed by `IronManAbilityManager` before the overload /
  ceiling locks) held 3 s -> the wearer is shot out of the back (`EraOneEject.launch`: 0.85 back + 0.55 up, fall-safe
  until landing -- fall damage cancelled in `ALLOW_DAMAGE`, fall distance reset) and the empty suit stands on its own
  (`crate.SuitCrateFoldEntity`, the real stacks stamped with integrity + energy, saved; drawn by `SuitCrateFoldRenderer`
  on an invisible ArmorStand like Sentry Mode, back panels open, lights on) for 1 s, then folds for 1 s (arms in, head
  down, plates shrink while the crate's walls swing up off the ground and the lid slams; clanks + sparks) into a
  **Suit Crate block** (`crate.SuitCrateBlock` + `SuitCrateBlockEntity`, nearest free spot, front facing the suit's way).
  Block: right-click = name / integrity / energy on the action bar; iron ingot = +4% max integrity each (capped, the one
  repair outside a Gantry); Shift+right-click (any hand, caught by `SuitCrateBlocks`' `UseBlockCallback`) = the 30 s
  Mark 1 cave hand build for any crated suit (`crate.CrateSuitUp` -> `IronManManualSuitUp.startFromCrate`; pieces come out
  of the crate as each is fitted, the crate opens, and is removed when it ends empty; death leaves the rest in it).
  Breaking drops the **Suit Crate** item (`item.SuitCrateItem`, now its `BlockItem`; `minecraft:container` slots 0 helmet
  .. 3 boots, Slowness I while carried; loot table `copy_components`; creative breaks drop it too unless empty); placing
  it puts the block back. The item still works on a Gantry floor (not sneaking) -> `StarkGantry.beginEquipFromCrate`
  (normal gantry build; an interrupted one re-crates what is left, floor BE `ToCrate`) and on a Suit Platform in a
  Gantry's range -> `SuitCrateItem.rackOn`. `IronManItems.SUIT_CRATE` is assigned in `initialize()` (not a static final):
  `IronManItems` is first loaded inside the registry bootstrap (legacy-id mixin) and a block registered that early gets
  no block-state ids. Tests: `SuitCrateBlockGameTests`.
* **HUD.** Era I: INTEGRITY (red-gold) + REACTOR (cyan; LOW POWER below 20%, flashing BROWNOUT) thin bars and one label
  line right above the key boxes; the C box shows its tap move, and with Shift the EJECT box (crate icon, fills during
  the hold) plus a centred eject bar. Spec sheet / platform screen / gantry menu show the reactor again for Era I suits.
* Tests: `IronManEraOneCoreGameTests`.

## v0.17.7 -- the I-key suit page and Mark 1 numbers

* **I in a suit** (`client/gui/IronManSuitInfoScreen`) is now a full power-style page, built from the suit's data by
  `ironman/ui/IronManSuitPage` (main source set, pure `Component` lines; callers wrap with a hanging indent): the era line
  and a short intro, the live **Status** (pieces, integrity, reactor, plating, firewall, platform repair -- screen only),
  **Suit Stats** (`IronManComicText.stats` + Haste, walk speed, size, Resistance, ceiling, scanner, highlight range,
  targeting, night vision, air, nutrient feed), **Keys & Moves** (every tap / Shift move with damage, cooldown, energy or
  energy/s and "hold" straight from `IronManComicKit`, the description under it; C's hold moves on the Mk VII / Hulkbuster
  from `IronManComicMoves` constants; Shift+C = eject / fold), **Passives** (shared rules with the suit's numbers + a
  per-suit line), **Getting the Suit**, **Putting It On & Taking It Off**, **HUD** and **Tips**. Per-suit lang:
  `projecthero.ironman_page.<suit>.lore / .passive / .obtain / .wear / .tips` (+ `.hud` for the suits in
  `IronManSuitPage.HUD_EXTRA`). Era II moves got their own `projecthero.guide.iron_man.comic.<id>` descriptions.
* **Guidebook:** each suit section of the Iron Man chapter is `IronManSuitPage.guide(suit)` (the same page minus the live
  status); the old `.body` paragraphs are only used for sections without a kit. **Unsuited Tony Stark** (I with no suit)
  gets `IronManSuitPage.unsuited()` above the chapter: how to get and wear a first suit and every suit with how you get it.
* **Mark 1** (`EraOneMk1Moves`): Iron Fist `IRON_FIST_DAMAGE` 12 (was 18); Haymaker `HAYMAKER_DAMAGE` 15 (was 36) and
  slightly AoE -- everything else within `HAYMAKER_SPLASH_RADIUS` 3 of the impact (`around`, so never the player,
  squadmates or pets) takes the same hit (x the charge share) and is shoved away from it (`HAYMAKER_SPLASH_KNOCK`), with a
  ground ring. Tests: `EraOneMk12GameTests` (`mkOneHaymakerSplashesFifteenWithinThreeBlocks`: a mob 2 blocks from the
  target takes 15, one 5 blocks away nothing).
## v0.17.7 -- Mark 1 moveset (user-approved)

The Mk I Cave-Forged (`mark_1`) kit was rebuilt (supersedes the Haymaker note above). Every number is a named constant in
`ability/era1/EraOneMk1Moves`; the kit row is `IronManComicKit` `kit6("mark_1", ...)`; running state is `EraOneMk12State`.

| Key | Move (id) | Numbers | Energy | Icon |
|---|---|---|---|---|
| R | Iron Fist (`e1mk1_iron_fist`) | 12, knockback 2.4; cd 1.5 s | 10 | piston |
| Shift+R | Gauntlet Smash (`e1mk1_gauntlet_smash`, HOLD) | wind-up 1 s (early = x0.5..1), 15 to the target (driven down `GAUNTLET_SMASH_SLAM_VY`, 1.5 s stagger at full), 10 to everything else within 3 blocks of it; cd 8 s | 20 | anvil |
| G | Flamethrower (`e1mk1_flamethrower`, HOLD) | 6-block 30-degree cone, 8/s + 4 s burning; every 10 ticks `meltAlong` turns snow blocks / ice / frosted ice to water (air in an ultra-warm dimension), snow layers / powder snow to air and burns cobwebs (up to 6 blocks a pass); fire blocks, packed and blue ice untouched | 5/s | fire charge |
| Shift+G | Arm Rocket (`e1mk1_arm_rocket`) | `IronManMissileEntity.withExactBlast()` at 1.6 b/t: 16 to what it strikes (round 3, was 14), exactly 8 to everything else whose centre is within 3 blocks of the blast; round 4: plus a blocks-only explosion (power 2.2, mobGriefing + terrain damage, see "Iron Man round 4"); cd 6 s | 15 | TNT |
| X | Rocket Jump (`e1mk1_rocket_jump`) | 1.18 b/t up (~8 blocks), fall-safe; cd 3 s | 5 | firework rocket |
| Shift+X | Rocket Leap (`e1mk1_rocket_leap`) | `leapVelocity(look, onGround)` = `ballisticLaunch(look, 14)` with the look pitch (on the ground a downward look is flattened to level); fall-safe; cd 6 s | 10 | feather |
| Z | Scrap Shotgun (`e1mk1_scrap_shotgun`) | 5 pellets (centre + diamond) x 4 out to 8; mobs up to 2 tall / 1.5 wide shoved 1.1 once; cd 5 s | 10 | iron nugget |
| Shift+Z | Fire Nova (`e1mk1_fire_nova`) | 20 + 10 s burning (round 3, was 10 + 5 s) to everything within 5 (box distance from the chest), shoved 0.6; ring of fire particles rolls out over 8 ticks (`novaTick`); never lights blocks; cd 14 s | 25 | blaze powder |
| V | Iron Shell (`e1mk1_iron_shell`) | 4 s: hits x0.4, projectile hits 0, knockback resistance +1, speed / jump -100% (the old Brace modifier ids), `bounce()` every tick turns incoming projectiles back (owner unchanged); cd 16 s | 25 | iron block |
| Shift+V | Scrap Mine (`e1mk1_scrap_mine`; round 2, replaced Scrap Repair) | `entity.ScrapMineEntity` set 1 block ahead: arms after 1 s, first hostile within 1.6 sets it off, 12 to everything within 3, no block damage; 2 out max, fizzles after 30 s; cd 10 s | 20 | heavy pressure plate |
| C | Smoke Screen (`e1mk1_smoke_screen`, HOLD, kit cd 0) | tap (released under 1 s): 6 s cloud r 5 (round 2: much thicker, hides you from mobs -- see "Mark 2 round 2"); own cd 14 s (`SMOKE_COOLDOWN_TICKS`) | 15 (`SMOKE_ENERGY`) | campfire |
| hold C | Reactor Overload (`e1mk1_reactor_overload` cooldown key) | held 1 s (`OVERLOAD_HOLD_TICKS`): fires right then from `cHoldTick` (the release after does nothing); next hit within 10 s x2 or 3 s of double flame; own cd 20 s | 50 | -- |
| Shift+C | Emergency Eject | round 2: leaves the suit STANDING (see "Mark 1 round 2") | -- | suit crate |

* **C key:** the kit move is HOLD with no cooldown / energy and is in `IronManComicMoves.skipsEnergyGate`, so the router never
  blocks the press; `smokeOrOverload` checks and pays each half itself (`cooledDown`, `IronManEraOne.canPayAmount / payAmount`) and
  always returns false to the router. The HUD C cell fills over the 1 s hold and shows the overload's cooldown on its lower bar; the
  Alt move list row reads "Smoke Screen / hold: Reactor Overload" (`hud.projecthero.ironman.era1.mk1_c_move`). The I page / guide
  (`IronManSuitPage`) lists the hold line with the overload's own numbers.
* **Passives:** walk -10%, `fireImmune()` (fire / lava do nothing with the full suit, like the Mk IX), knockback resistance
  `KNOCKBACK_RESISTANCE` 0.6 (`IronManPassives`), melee +8.
* **Removed:** Fire Wall (its `EraOneMk12State` wall list / tick / `fireWalls()`), Magnetic Repel; the Haymaker / Scrap Burst / Brace
  ids became `gauntlet_smash` / `scrap_shotgun` / `iron_shell` (old cooldown keys just expire; `e1mk1_reactor_overload` stays a
  registered handler).
* **Poses** (`IronManAbilityFx.MK1_*` 141-148, client `IronManAbilityPose`, ring FX in `IronManAbilityVisuals`): smash wind-up (held),
  Gauntlet Smash (overhead -> hammered down, hunched; ground crack rings + 8 crack lines), Arm Rocket (right forearm on the aim, left
  hand bracing, kick), Scrap Shotgun (both palms, big recoil), Fire Nova (curl, fling open; fire rings to 5 + heat column), Iron Shell
  (held: low wide stance, forearms crossed; steel rings), Scrap Repair (left forearm across, right fist hammering), Overload charge
  (held: hand on the reactor; rings shrinking into the chest). Rocket Leap keeps `COMIC_LAUNCH`, smoke / overload `COMIC_FLARE`.
* **First person:** `client.ironman.IronManMk1FirstPerson` + `mixin.ItemInHandRendererIronManMk1Mixin` move both empty hands for the
  MK1_* poses (Black Panther pattern), only in the Mk I with an empty main hand.
* **Tests:** `EraOneMk12GameTests` (flame + melt, fist, smash 15 / splash 10 within 3 / none at 5, arm rocket 14 + 8, rocket jump,
  leap follows pitch, scrap shotgun 5 x 4, fire nova 10 within 5 + burning, iron shell bounce, scrap repair, smoke, tap C vs hold C,
  overload, passives).

## v0.17.7 -- Mark 2 moveset (user-approved)

The Mk II Golden Avenger (`mark_1_v2`) kit was rebuilt the way the Mk I was. Every number is a named constant in
`ability/era1/EraOneMk2Moves`; the kit row is `IronManComicKit` `kit6("mark_1_v2", ...)`; running state is the new
`EraOneMk2State` (its own map, server tick, disconnect / join / `SERVER_STOPPING` hooks, `ServerStateReset`). The Mk II's old
running bits (hover, timed skates, shield, glare, pound, charge) left `EraOneMk12State`; the armed overload x2 stays there (shared).

| Key | Move (id) | Numbers | Energy | Icon |
|---|---|---|---|---|
| R | Repulsor (`e1mk2_repulsor`) | 12; cd 1 s | 8 | glowstone dust |
| Shift+R | Charged Repulsor (`e1mk2_charged_repulsor`, HOLD) | 24 after 1 s (early x0.5..1, 3 s auto-fires); `chargedBolt` hits the first `CHARGED_PIERCE` 2 on the line; cd 6 s; round 2: from BOTH palms | 20 | glowstone |
| G | Golden Uppercut (`e1mk2_gold_uppercut`) | 14, thrown up 1.1; cd 5 s | 12 | golden sword |
| Shift+G | Skate Charge (`e1mk2_skate_charge`) | 15; `skateChargeBlocks` 10 (14 with skates), 1.6 b/t, path hits by the charge's own clock (not the client's position), knocked aside 1.3; fall-safe; cd 7 s | 15 | golden horse armour |
| ~~X~~ Shift+hold X 2 s (round 2) | Jet Skates (`e1mk2_jet_skates`, toggle) | modifiers `e1mk2_skates_speed` +0.6 (ADD_MULTIPLIED_BASE), `_jump` +0.35, `_step` +0.5; auto-fold: reactor dry / water / flying (and suit off / eject); no cooldown | 1/s | golden boots |
| ~~Shift+X~~ X (round 2) | Boot Jets (`e1mk2_boot_jets`) | superseded by "Mark 2 round 2" (was 1.02 b/t up, glide 50 ticks) | 10 | firework rocket |
| Z | Chest Searchlight (`e1mk2_searchlight`, toggle) | 24-block beam, light blocks (level 15) at the end + every 8 blocks (max 3), 20-degree cone, Glowing 40 ticks (re-scanned every 5), lose-target once per mob per 100 ticks; no cooldown | 1/s | lantern |
| Shift+Z | Image Reproducer (`e1mk2_image_reproducer`) | 2 `IronManHoloDecoyEntity` for 120 ticks, 2 blocks either side; lure every 5 ticks within 16; cd 15 s | 20 | armour stand |
| V | Magnetic Pull (`e1mk2_magnetic_pull`) | 14 blocks (unchanged); cd 6 s | 8 | lodestone |
| Shift+V | Reverse Magnetism (`e1mk2_reverse_magnetism`) | 10 within 5, shove 1.8 / lift 0.5, items pushed; `deflect` (r 3.5) every tick + projectile damage 0 for 60 ticks; cd 10 s | 20 | shield |
| C | Ground Pound (`e1mk2_ground_pound`, HOLD, kit cd 0) | tap: in the air (`airborne`: gap >= 1.2) dive at -2.2 and 16 within 4 on landing; on the ground (round 3) a launch up first (`POUND_LAUNCH_VY` 0.92, ~5 blocks), then the same dive + 16 within 4 (was 10 within 3); own cd 8 s (`POUND_COOLDOWN_TICKS`) | 15 (`POUND_ENERGY`) | anvil |
| hold C | Reactor Overload (`e1mk2_reactor_overload` cooldown key) | held 1 s: `EraOneMk1Moves.reactorOverload` right then from `cHoldTick`; own cd 20 s | 50 | -- |
| Shift+C | Emergency Eject | unchanged (another branch) | -- | suit crate |

* **How the toggles sync:** the skates ARE their speed modifier (`EraOneMk2Moves.skatesOn(player)` checks it on either side; the
  speed attribute and its modifiers reach every tracking client) -- that drives the HUD and the skate model. The searchlight is a
  `mark_1_v2/e1mk2_searchlight_on` = MAX flag in the synced `TonyStarkState.abilityReadyAt` (like the Mk VIII Flight Boost);
  both are cleared on join when no state is running (a crash can't strand them).
* **Searchlight light blocks** follow the Mk IV headlamp rules (only into air / a water source, only removed while still a light
  block, taken down on toggle-off / suit-off / death / logout / dimension change / server stop) but are set with
  `Block.UPDATE_CLIENTS` (no neighbour updates) and only the cells that changed are touched.
* **Holograms** (`entity.IronManHoloDecoyEntity`, `noSave`, invulnerable, no goals): owner UUID + lifetime synced; the client
  (`client.ironman.IronManHoloDecoyRenderer`) draws the owner's player model + skin washed gold, translucent, fullbright, with a
  faint outer shell, flickering in and over its last second. Vanish = gold burst, mobs on it lose their target.
* **HUD:** X box lit + a small gold SKATES tag while the skates are out, Z box lit while the searchlight is on; C fills over the 1 s
  hold, the overload's cooldown on its lower bar; Alt row "Ground Pound / hold: Reactor Overload". I page / Guidebook list the hold
  line with the overload's own numbers and the tap's own cooldown / energy (`IronManSuitPage`).
* **Poses** (`IronManAbilityFx.MK2_*` 160-171, client `IronManMk2Pose` via `IronManAbilityPose`): charge wind-up (held), charged
  blast, skate charge tuck, boot-jet crouch + launch, glide, searchlight flick, image reproducer, reverse magnetism, pound dive (held),
  pound slam, overload charge (held), skates heel click; plus a crouched skating stride while moving on the skates with no move playing.
  The skates themselves: `IronManMk2SkatesLayer` (sole plate, 3 wheels, rail, heel jet glow; folds out over 4 ticks).
* **First person:** `client.ironman.IronManMk2FirstPerson` + `mixin.ItemInHandRendererIronManMk2Mixin` (the Mk I's pattern).
* **Tests:** `EraOneMk12GameTests` (repulsor 12, charged 24, pierces 2, uppercut 14, skate charge 15 + 10/14 blocks, skates on/off +
  auto-fold dry / water, boot jets glide + fall-safe, searchlight light + glow + one-time target loss, decoys pull aggro and vanish,
  pull, reverse magnetism 10 + deflect, ground pound 10 ground / 16 air, hold C overload, passives).

## v0.17.7 -- Mark 2 round 2 (X keys, skating, two-handed Charged Repulsor) + Mk I Smoke Screen

User: "Mark 2: Give the X and Shift+X better traversal moves, you can keep the current launch and glide ability and then make the
skate ability shift+hold X for 2 seconds please, make the skating animations better please / make the charged repulsor shoot a
repulsor blast from both hands" and "Mark 1: add more smoke to the smoke screen ability please, also make it so that you cant get
targeted by mobs when inside the smoke please". Every number is a named constant in `EraOneMk2Moves` / `EraOneMk1Smoke`.

| Key | Move (id) | Numbers | Energy | Icon |
|---|---|---|---|---|
| X (tap) | Boot Jets (`e1mk2_boot_jets`, kit cd 0 / energy 0, in `skipsEnergyGate`) | `BOOT_JETS_VY` 1.18 b/t (~8 blocks); apex = vy <= 0 or the rise's predicted length (`riseTicks`); glide `BOOT_JETS_GLIDE_TICKS` 80: velocity turns `GLIDE_TURN` 0.2 a tick toward the look at `GLIDE_SPEED` 0.5, fall held to `GLIDE_FALL` -0.12; pitch 25..70 deg down blends to `DIVE_SPEED` 0.85 / `DIVE_FALL` -0.5 (`EraOneMk2State.glideVelocity`); one mid-air re-boost per launch: `REBOOST_VY` 0.85 + `REBOOST_KICK` 0.45 along the look, the glide restarts at the new top; fall-safe until landing; own cd `BOOT_JETS_COOLDOWN_TICKS` 4 s (the re-boost leaves it alone) | 10 (`BOOT_JETS_ENERGY`), re-boost 5 | firework rocket |
| Shift+X (tap) | Magnetic Swing (`e1mk2_magnetic_swing`, HOLD, kit cd 0 / energy 0, in `skipsEnergyGate`) | a tether onto the block on the look within `SWING_RANGE` 20, at least `SWING_MIN_ABOVE` 1.5 above the feet (none: "nothing to latch onto", no cooldown / cost); a pendulum on the server's own velocity: gravity 0.08, the flat look pumps along the arc (`SWING_PUMP` 0.07), the rope reels in 0.25 a tick for 8 ticks (min 2.5), outward motion removed at the rope, a stretched rope pulled back in, cap 1.6 b/t; first tug `SWING_YANK` 0.6 toward the anchor (+0.45 up off the ground); lets go on the rising forward arc after 8 ticks, on landing / water, or at `SWING_MAX_TICKS` 50, with x1.25 + 0.35 lift; fall-safe until landing; own cd `SWING_COOLDOWN_TICKS` 5 s | 10 (`SWING_ENERGY`) | chain |
| Shift + hold X 2 s | Jet Skates toggle (`e1mk2_jet_skates` stays registered off-kit for the 1/s drain and an old binding) | `SKATES_HOLD_TICKS` 40: toggles AT the 2 s mark from the `EraOneMk2State` tick (`xHoldTick`, held pose `MK2_SKATES_HOLD`); the release after does nothing; released sooner = the swing. Same modifiers / auto-fold as before | 1/s | golden boots |

* **Why the Magnetic Swing:** the Shift+G Skate Charge already is the fast low dash along the ground, so a Jet Slide would have
  been a second one. The swing uses the Golden Avenger's magnetism (Magnetic Pull / Reverse Magnetism), gives the suit a way to
  gain height and clear gaps without flight, and chains into X (Boot Jets) and C (Ground Pound) in the air.
* **Tap vs hold:** the router remembers the press per slot, so the release always reaches `swingOrSkates`; the press only marks
  the time (`xDownAt`), the tick toggles the skates at 40 and sets `xHoldDone`, the release fires the swing only when the hold
  never completed. Shift being let go mid-hold does not matter (the press decided the move). Gametest helper `shiftXForTests`.
* **HUD:** the X cell fills over the 2 s while Shift+X is held (from 4 ticks in, so a quick swing never flashes it; client
  `mk2XHeldSince`); the Alt list X row reads "Boot Jets | Magnetic Swing / hold 2 s: Jet Skates"
  (`hud.projecthero.ironman.e1mk2.x_shift_move`). I page / Guidebook: the X key lists Boot Jets, Magnetic Swing and a
  "[Shift+hold X, 2 s] Jet Skates" line (`projecthero.ironman_page.move.shift_hold_s`), with the moves' own cooldown / energy.
* **Skating animation** (`IronManMk2Pose.skating`): `stridePhase` = walk position x `STRIDE_RATE` 0.32, `pushOf(ph, leg)` = a
  quick push-off (out over 45% of the leg's half-cycle, drawn back in by 75%) then a glide. The pushing leg extends out to its side
  and back, the gliding leg stays bent under the hips; arms swing counter to the legs; weight shifts over the gliding leg (small
  torso roll about the hips, `roll`, + yaw); a glide pose when coasting; the body leans into turns (eased per player from the
  body yaw rate); from 0.28 b/t (full at 0.5) a deep crouch-tuck with both arms swept back behind and shorter strokes. Fold-out
  (`IronManMk2SkatesLayer`, `SKATES_FOLD_TICKS` 6): plate slides out first, then the wheels drop with a small overshoot, then the
  rail and heel jet. Every viewer's client throws sparks, a gold mote, a heel flame and a chain-step scrape + soft jet puff from the
  pushing foot at each push's full extension (`clientTick`); the server keeps only a faint gold wake (the old every-2-tick sparks
  and minecart / thruster loops are gone). First person (`IronManMk2FirstPerson.applySway`): the main hand bobs with the stride
  and drops away in the tuck; vanilla's punch swing stays (`moveWeight` only counts real moves).
* **Two-handed Charged Repulsor:** `chargedPalms` = both palms (0.6 ahead, 0.35 down, `CHARGED_PALM_SPREAD` 0.35 either side),
  worked out here rather than from the shared palm helper so it is always both hands. The wind-up sparks on both; the hit line runs
  from between them (one hit of 24, pierce 2, unchanged); each palm draws its own `BEAM_CHARGED` beam to where the bolt stops
  (two converging beams) with a muzzle flash. Poses: `MK2_CHARGING` both palms out side by side (third and first person),
  `MK2_CHARGED_BLAST` already both.
* **New poses:** `MK2_SKATES_HOLD` 172 (held, crouched, hand at the boot), `MK2_SWING` 173 (held, arm up at the anchor),
  `MK2_SWING_RELEASE` 174 (tuck then open); `isMkTwoPose` covers 160..174.
* **Mk I Smoke Screen** (`ability/era1/EraOneMk1Smoke`; replaced the comic SMOKE area and the old 16-block re-drop in
  `EraOneMk12State`): a big opening burst, then every tick 5 spots across the r 5 disc (uniform) of large smoke + campfire cosy
  smoke up to `HEIGHT` 4, cloud puffs every 2 ticks, signal-smoke plumes every 5, wisps drifting downwind (a random wind per
  cloud); thins over the last second. Still 6 s / r 5 / 14 s / 15 energy.
  * **Hidden:** `EraOneMk1Smoke.hidden(target)` = a player inside a live cloud (disc r 5, -1..+4 high) that is theirs or a
    squadmate's (`SquadManager.sameSquad`). `mixin.IronManSmokeMobMixin` (`@ModifyVariable` on `Mob.setTarget` HEAD, the
    `IronManMk5MobMixin` pattern) turns the target away (a mob keeps another target it already has). Each tick every mob within
    `DROP_RANGE` 32 already on a hidden player drops them (target, path, brain `ATTACK_TARGET`). Projectiles already fired keep
    flying. **Bosses:** `BossThreat` switches through `setTarget`, so a boss loses you too and the threat table picks someone
    else (or no one) while you are in the smoke; step out and you are fair game at once. Mobs inside are blinded (2 s, every 0.5 s).
  * Static clouds (dimension keys + positions only) cleared in `ServerStateReset`.
* **Tests** (`EraOneMk12GameTests`): Boot Jets on X (vy, own cd + 10 energy, glide slow fall, fall-safe), re-boost once per launch
  (5 energy, cd untouched, third press refused), glide steering / dive (`glideVelocity`), Magnetic Swing (no anchor = refused with
  no cooldown; real press + quick release = swinging, cd, 10 energy, fall-safe, lets go, landing ends it), Shift+hold X toggles
  the skates at 2 s and the release is not a swing (and held again folds them), Charged Repulsor palms (two, side by side, ahead)
  + 24 / pierce 2, Smoke Screen hides you from a zombie (drops you, can't re-target in the smoke, blinded, re-targets once you step
  out); the skates / skate-charge tests use the new hold.

## v0.17.7 -- Mark 3 moveset (user-approved)

The Mk III Classic (`mark_iii`) kit was rebuilt after the comics' Model 02 era (red and gold, light, true flight, repulsors,
magnetic tricks, the briefcase fold, recharging from electricity). Every number is a named constant in
`ability/era1/EraOneMk3Moves`; the kit row is `IronManComicKit` `kit6("mark_iii", ...)` (it reads those constants); running state is
`EraOneMk34State.P` (Mk III block) + `EraOneMk34State.SLICKS`.

| Key | Move (id) | Numbers | Energy | Icon |
|---|---|---|---|---|
| R | Repulsor Blast (`e1mk3_repulsor`; round 3 rename, was Repulsor Ray) | 12 to the first thing in 40 (aim assist); cd 1 s | 8 | glowstone dust |
| Shift+R | Repulsor Blast Barrage (`e1mk3_repulsor_barrage`, HOLD) | the press fires shot 1, then one every 4 ticks from the other palm while held, 5 shots x 5; release stops it; cd 6 s (from the press) | 4 a shot (shot 1 by the router, 2-5 in `tickBarrage`) | glowstone |
| G | Servo Punch (`e1mk3_servo_punch`) | 14, reach 4, knockback 1.4; airborne (`!onGround`): a target within 7 of the look is flown at (1.1 b/t, fall-safe), none = a 0.9 b/t lunge | 10 | sticky piston |
| Shift+G | Dive Strike (`e1mk3_dive_strike`) | airborne: flight off, driven at 2.2 b/t to the ground under the aim (aiming up = straight down), slam on touchdown / within 1.2 / 2 s: 16 within 4; grounded: a 0.6 hop, slam on landing (>= 6 ticks): 16 within 3; fall-safe; cd 8 s | 20 | mace |
| X | Jet Boost (`e1mk3_jet_boost`) | not flying: `jetBoostVelocity(look, onGround)` = `ballisticLaunch` 8 blocks with the pitch (grounded: never down); flying: `FLIGHT_BOOST_KEY` 1.5 s at x1.8 (client `DirectionalFlight` via `flightBoostMultiplier`) + a 1.2 kick; fall-safe; cd 3 s | 8 | firework rocket |
| ~~Shift+X~~ | ~~Hover Lock~~ (`e1mk3_hover_lock`, removed in round 3 -- see "Iron Man round 3") | air only; holds the spot (server teleports back past 0.4, client `DirectionalFlight` zeroes the motion while the synced `HOVER_FLAG_KEY` is up -- refreshed every 10 ticks to 30 ahead so a stale one dies); repulsor shots x1.2 (`REPULSOR_SHOT` ThreadLocal); ends on toggle, a hit of 8+ before armour (`AFTER_DAMAGE`), empty reactor, suit off; cd 1 s | 1/s | phantom membrane |
| Z | Oil Slick (`e1mk3_oil_slick`; round 3: HOLD spray + oil reserve, see "Iron Man round 3"; the original:) | a 4 x 4 patch on the ground 3 ahead (looked for 8 down), 6 s, particles only; mobs in it (`canHarm`): Slowness III refreshed + slipping (motion kept x1.18 up to 0.3 b/t); lit by a repulsor shot crossing it (`igniteAlong`, up to 1.6 above) or any fire (fire / soul fire / lava / lit campfire in it, a burning mob or projectile -- checked every 5 ticks): 8 every second + 2 s burning for the rest of its life; cd 12 s | 15 | ink sac |
| ~~Shift+Z~~ | ~~Radar Pulse~~ (`e1mk3_radar_pulse`, removed in round 3) | every mob within 32 privately marked 6 s (`IronManComicMarkPayload`, never glow flags); the closest `HeroTargets.isHostile` mob marked 6 s: x1.25 from this wearer (`outgoingMultiplier`); synced `RADAR_FLAG_KEY` lights the HUD Z box; cd 15 s | 15 | recovery compass |
| ~~V~~ | ~~Magnetic Grapple~~ (`e1mk3_magnetic_grapple`, removed in round 3) | a mob on the look within 24: <= 1.2 wide, <= 2.4 tall, not a boss (`KryptonianCombat.isBoss`) / player -> pulled to 1.6 in front of you (1.1 b/t, max 1.5 s), else "too heavy" (no cooldown); else a block within 24: you are pulled to 0.6 short of it (1.3 b/t, eased, stops within 1.6, max 1.5 s), fall-safe; tractor-beam line drawn while it pulls; cd 6 s | 8 | tripwire hook |
| Shift+V | Power Tap (`e1mk3_power_tap`) | channel 3 s standing still (0.35 drift cancels, no cooldown then): +40% of the reactor if a redstone block / lit redstone torch / lightning rod / powered block (`hasNeighborSignal`) is within 2 at the end, +10% otherwise; in `skipsEnergyGate` (free, works browned out); cd 20 s from the end | 0 | lightning rod |
| C | Turbo Ram (`e1mk3_turbo_ram`, HOLD, kit cd 0) | tap (released under 1 s): along the aim (grounded: level) 10 blocks in the air / 6 on the ground, wall-clipped, 1.25 b/t by its own clock (Mk II Skate Charge pattern): 15 to everything within 1.3 of the path once, knocked aside + up; fall-safe; own cd 7 s (`TURBO_RAM_COOLDOWN_TICKS`) | 15 | iron chestplate |
| hold C | Reactor Overload (`e1mk3_reactor_overload` cooldown key) | held 1 s: `EraOneMk1Moves.reactorOverload` (the shared x2 in `EraOneMk12State`); own cd 20 s | 50 | -- |
| Shift+C | Attache Fold (hold 0.5 s, then it plays by itself) | see below | -- | stark attache |

* **Passives:** full flight as before (2 / sprint 4 en/s), absorbs 38%, melee +8. New: rain (`isRainingAt` at the eyes or feet) +1%
  of the reactor every 2 s; a lightning bolt within 8 blocks +15% (each bolt once). Every Mk III wearer gets state each tick
  (`EraOneMk34State.serverTick`) so this runs without a move being used.
* **Attache Fold** (`ability/era1/EraOneAttache`, `EraOneAttache.ATTACHE_FOLD` = `mark_iii`; `EraOneEject.ejectSuit` hands off to
  it): the Shift+C fold hold (then a 3 s fold animation) packs the suit (`EraOneEject.packSuit`, stamped integrity / energy) into a `stark_attache` item
  (`item.StarkAttacheItem`): the four stacks in `minecraft:container` (`SuitcaseContents`), owner UUID + suit id in custom data
  (`projecthero_attache`). It goes into an empty main hand, else the inventory, else drops. No launch out of the back. Right-click
  (owner only -- my call: not any Tony Stark, so a squadmate cannot walk off with your suit; Tony Stark power; no Iron Man armour on):
  a 3 s unfold (`UNFOLD_TICKS`; round 4: no "Unfolding... x%" action-bar text any more); sneaking, switching item (another hotbar slot), death, logout or a
  dimension change cancels. The case's integrity / energy go live at the start (`loadFromStack` + `setActiveSuit`); each piece
  leaves the case for its slot at its form frame (`PortableForm.pieceOnAt`: boots 14, legs 18, chest 30, helmet 48), so a piece is
  always in exactly one place; at 60 the emptied case is cleared from the hand. A cancel takes the worn pieces back off (stamped)
  into the case they came from (else another of the owner's cases with room, else a fresh case to the inventory / feet) -- before
  the death drops (`ALLOW_DEATH`) and before the logout save (`DISCONNECT`). Held still (`setFrozen`; `releaseStrayFreeze` skips
  an unfolding player) and abilities locked (`PortableDeploy.running` includes `EraOneAttache.unfolding`); the armour slots are
  locked (`IronManHandEquip.locked`: `unfolding` + `foldAnimating`) through both the unfold and the fold animation. JEI info page
  (`item.projecthero.stark_attache.jei`); creative tab after the Suit Crate.
* **v0.18.11 -- the film version** (user: "the suitcase suitups and suitdowns can be changed please and made better according to the
  video": the Monaco suitcase suit). Replaces every picture described under "Attache animations" below (the texel build, folding
  faces, chest halves); the triggers, packing, cancelling and locks there still hold.
  * **Timetable:** `suit/AttacheFilm` (pure numbers, read by the server, the plates, the prop and the tests). Up 78 ticks: case thrown
    down 2-7, flips open by 12, boots close 15 / 18, bends to the handles 27, chest unit clamps on 38 (the case halves become the
    shoulders), inner frame out 39-50, reactor flash 50, coloured plates from 51 (chest outward), helmet from behind the neck 61,
    faceplate 70-74. Down 76, its own staging: face 1, helmet 4, plates open 9 (hands and feet first), frame withdraws 24, chest
    unit pulled off 36 and set down 46, boots open 45, steps out 49, halves flip shut 56-62, picks it up 66. Pieces go on at
    boots 14, chest 50, legs 54, helmet 60.
  * **Plates:** `client/ironman/IronManPlates` cuts the worn armour's own quads into hinged plates with a thickness; a
    `Choreo` places each one (`AttachePlates` here). `SuperheroArmorRenderer` hands it every quad. Any skin, any damage texture,
    nothing baked. `IronManInnerFrame` draws the silver skeleton on the player's body parts (texture from
    `scratchpad/v01811/gen_inner_frame.js`). Both are reusable by other sequences.
  * **Case, chest unit:** `client/ironman/AttacheFilmProp`; `Mk3AttacheProp` is now only its drawing helpers.
  * **First person:** `IronManFilmVisor` (the view bends down with him via `mixin.IronManFilmCameraMixin`, arms held up in front so the
    plates close in view, the helmet's sides and faceplate shut over the screen, the display wakes). The HUD, the highlight and
    J.A.R.V.I.S. wait for the faceplate (`AttacheFilm.visorOff`). Gotcha: a NaN camera (the clock's last frame) hangs the game in
    `Frustum.offsetToFullyIncludeCameraCube`; `lean` returns null then.
  * Films: `docs/screenshots/v0.18.11/ironman_film_suitups/suitcase_*`; harness `scratchpad/v01811/suitup_harness.js`.
* **Attache animations** (user: "add an animation for the armour folding into the suitcase ... make a 3d model ... an animation
  for the armour folding back onto the players body"). Both ride the Era II portable framework through two VISUAL-ONLY forms,
  `PortableForms.MK3_ATTACHE_UNFOLD` / `MK3_ATTACHE_FOLD` (`registerVisual`: they get pose kinds, so the synced `IronManSuitFx` clock
  with `STYLE_PORTABLE`, the per-texel build, the body pose keys, the skin overlay, the full-body first person and the prop pass all
  work; `byId` / `byItem` / `byStack` / `all()` never return them, so C, Shift+C, the platform and packing never treat the Mk III as
  portable). The texel cache key is suit + prop id (two forms of one suit).
  * **Round 2 (user):** "make it work similar to the other suit folds where player shifts and holds C for like 1 or 2 seconds and
    then the animation happens instead of the player having to hold c ... make it so that when putting on the armour the suit
    starts unfolding from the chest ... and do the same for the reverse ... the suitcase position is wrong, please fix it".
  * **Trigger:** Shift+C on the Mk III is held for the Era II fold hold (`PortableDeploy.FOLD_HOLD_TICKS`, 10 ticks; my call: the
    same constant as the other suits' folds -- `EraOneEject.holdTicks(suit)` gives it for attache suits, the 3 s eject for the
    rest). The HUD shows the same fold-hold Gauge as the Era II suits (`IronManFoldHoldBar`, case icon, "FOLD INTO STARK ATTACHE
    CASE") and the C cell fills over the same time. Releasing before it fills does nothing. When it fills, `EraOneEject.tick` calls
    `EraOneAttache.beginFold`: the 3 s fold (`FOLD_TICKS` 60) then plays by itself -- C / Shift no longer matter, a fresh Shift+C is
    ignored (`EraOneEject.key` refuses while `foldAnimating`). The wearer is held still (`setFrozen`; `releaseStrayFreeze` skips
    a folding player), abilities locked (`PortableDeploy.running` includes `foldAnimating`), armour slots locked
    (`IronManHandEquip.locked`). At frame 0 `fold` packs the pieces into the case (main hand if empty, else inventory, else the
    feet) and the clock runs `FOLD_END_HOLD` 10 more ticks. Death / logout / a dimension change call `abortFold`: nothing has
    moved yet, so the suit simply stays worn (dropped / saved like any armour) -- no dupes.
  * **Chest-out timetable** (`PortableForm.Direction.CHEST_OUT`, `IronManGantryBuild.chestOutStageOf`; replaces WRAP / STOW). Both
    forms share ONE beats / stages / pose table; the unfold plays it forwards, the fold the exact same frames backwards. No slide
    plates (`gantryStages` is false for the scheme): every texel builds in order out from the arc reactor -- the torso radially
    from the chest plate (front centre, y 20) to the back corners, the arms shoulder -> fingers, the legs / trousers / boots hips ->
    soles, the helmet up from the neck (back a touch before the face), the faceplate down from the brow. Frames (unfold): case in
    the right hand 0-3, raised to the chest 3-11 (both hands on it), pressed on 11-13 as the arc reactor lights behind the seam,
    split 12-16 with each half swinging round its outer edge to lie along a torso side, the halves sink in 16-22; torso 13-26,
    arms 21-33 (gauntlets 28-35), legs 22-38 (boots 31-38), helmet 38-50, faceplate 49-55 (seal sound), power-up at 60. Pieces go
    on at `pieceOnAt`: chest 13, legs + boots 22, helmet 38. Fold = the reverse: faceplate lifts, the helmet folds down into the
    neck, hands / feet fold in, the limbs collapse toward the body, the torso shrinks into the reactor, the halves swing out of the
    torso sides, close in front of the chest and the right hand takes the case down to the side. Sounds in step on the server
    (`EraOneAttache.step` / `foldFx`).
  * **Prop** (`client.ironman.Mk3AttacheProp`, body pass for both forms -- it draws the same picture for a frame either way):
    held case, hand -> chest blend, the opening (`drawOpening`: halves = the `stark_attache_half_neg / _pos` models), the arc glow,
    plates flying out of the chest to whatever is building (`chestChips` / `buildSpot`; the fold flies them back in), and the
    folding faces. First person, unfold only: frames 0-11 are drawn by the world pass from your first-person hand up to the chest
    point (the body's hand is out of view), then the body pass takes over. The fold never hides the vanilla first-person held item
    (`firstPersonHidesHeld`).
  * **Folding faces** (`Mk3AttacheProp.drawPanels`; user follow-up: "it should look like the model faces itself are folding and
    unfolding"): hinged origami chains of thin red / dark-red / gold plates (gold hinge pin on each leading edge) ride each part's
    stage window, rooted on its chest side: torso bands start at the arc reactor and wrap round the sides to the back (JACKET),
    arms shoulder -> fingers (R/L_SLEEVE), legs hips -> soles (PANTS), helmet up from the nape over the top and down the face plus
    each side (HELMET). A chain arrives as a zig-zag stack at its root, each hinge swings ~170 degrees open in turn so the plates
    lie flat along the part while the texels build underneath, then they sink into the armour over 5 frames; the fold plays it
    backwards. Head chains are not drawn from your own eyes.
  * **3D case:** `models/item/stark_attache.json` -- a real json item model (hand, ground, frame, GUI all 3D): two halves split
    down the middle (0.1 px seam), gold corner guards, front latches, foot studs, a two-post handle; 64 x 32 texture; plus the half
    models `stark_attache_half_neg / _pos` (no handle). All generated by `scratchpad/v0177/gen_stark_attache_model.js
    <assets/projecthero>` (keep `Mk3AttacheProp`'s constants in step). **Held like a briefcase (round 2):** third person
    `rotation [72, 90, 0]`, `translation [1, -3.3, -3.4]`, scale 0.75 (both hands; the left is mirrored by vanilla): the handle in
    the fist, the case hanging straight down along the leg with its long side vertical and its broad face out to the side, a pixel
    out from the leg. In the third-person item frame +y is forward along the arm, +z up toward the shoulder, +x outward; rx 72
    rather than 90 cancels the vanilla holding-an-item arm pitch (18 degrees forward) so it hangs plumb. First person: see the json.
  * **Tests:** `EraOneMk3AttacheAnimGameTests` (visual-only forms, chest-out order + the fold = the same windows; unfold stage by
    stage: nothing on at 8, the chest at 17, + legs and boots at 30, all at 46, done + case used up + free at 65; sneaking mid-unfold
    puts all four back, no dupe, unfolds again; switching hotbar slot restores the same case; the fold hold: released early = nothing,
    completed = the fold plays with both keys released, a press mid-fold changes nothing, packs at the end, the clock runs the end
    beat then stops; `abortFold` leaves the suit on, once). `EraOneMk3GameTests` attache test: not the FULL suit at 1.5 s.
  * Films / stills: `docs/screenshots/v0177/ironman_mk3_attache2` (round 2); the first round's are in `ironman_mk3_attache`.
* **Attache case onto a Suit Platform** (v0.17.7 user: "the player should drop the armour on the floor and arms from the suit
  platform should pick up with armour, unfold it and place the parts 1 by 1"). Right-click (not sneaking) a Suit Platform with a
  `stark_attache` -> `IronManSuitPlatformBlock.rackAttache` -> `IronManSuitPlatformBlockEntity.storeAttache`. The four stamped
  stacks move onto the rack and the case is used up IN THAT TICK (saved with the BE, dropped with it if the block breaks -- no
  loss / dupe); the rack stays `locked()` (`intaking()`) until the animation ends, so it can't be called, deployed, gantried or
  emptied meanwhile. Refusals (action bar, nothing moves): busy (packing / unpacking / intaking), already holds a suit, someone
  else's case, empty case, or the player is mid fold / unfold. Timetable `fabricator.PlatformAttacheIntake` (114 ticks, 5.7 s):
  set down on the pad front 0-10, arms rise and grip 10-22, lift to chest height 22-34, split open (halves swing 90 degrees,
  the suit glowing inside) 34-44, each arm stands its half on a front pad corner 44-54, then four 12-tick windows (boots,
  legs, chest, helmet; arm +1 boots / chest, -1 legs / helmet): reach into the half, grip, carry it up (the carried piece grows
  40% -> 100%), clamp on at 75% (`placeAt`: server sparks, clamp + weld hiss), let go; 102-114 the halves close and sink into the
  pad, arms fold away. The BE saves the intake's AGE (`IntakeAge`), resolved against the clock on first use, so a chunk unloaded
  mid-way resumes where it was; the client gets the same age in the update tag. Renderer: `IronManSuitPlatformRenderer.renderIntake`
  in the FACING frame (not the spin frame -- the FACING-frame gotcha), the welding arms (`StarkGantryRenderer.drawWeldingArm`),
  the case via `client.ironman.AttacheCaseRender` (the prop's models), the rack showing only `placed` slots. Tests:
  `IronManAttachePlatformGameTests`. Films: `docs/screenshots/v0177/attache_platform/`.
* **Mk V case colours** (v0.17.7 user: "match the colours of the mark 5 suitcase to the mark 5 itself, match the colours in the
  animation aswell"). Same item, picked by the case's suit id: `StarkAttacheItem.isMk5` -> client item property
  `projecthero:attache_mk5` -> override `item/stark_attache_mk5` (held, dropped, framed, GUI). `textures/item/stark_attache_mk5.png`
  and the three `stark_attache_mk5*` models come from `gen_stark_attache_model.js` (the Mk III art recoloured from
  `armor/mark_v.png` + glowmask: red body -> gunmetal navy, gold -> steel blue, arc blue -> the Mk V red glow). `Mk3AttacheProp`
  draws every frame (case, halves, handle, arc light, chest chips, origami panels) from `tex()` / `stack()` per player
  (`mk5For`: the worn suit, else the case in hand); the HUD Shift+C icon and the platform intake follow it too. The Mk III stays red-gold.
* **C key:** `e1mk3_turbo_ram` is HOLD with no kit cooldown / energy and in `IronManComicMoves.skipsEnergyGate`; `ramOrOverload`
  checks and pays each half itself and always returns false to the router (Mk I / Mk II pattern). HUD: the C cell fills over the hold,
  the overload's cooldown rides the lower bar, the Alt row reads "Turbo Ram / hold: Reactor Overload"; the Shift+C cell shows the
  attache case and "Fold", Alt row `hud.projecthero.ironman.e1mk3.attache_move`. X lit (blue wash) while the Hover Lock is on, Z lit
  (red wash) while the radar mark is up.
* **I page / guide** (`IronManSuitPage`, built from the kit): the hold-C overload line; `TAP_LIKE_HOLDS` has the ram; Shift+C reads
  `projecthero.ironman_page.move.attache(.desc)`; Mk III lore / passive / wear / tips rewritten.
* **Poses** (`IronManAbilityFx.MK3_*` 180-194, `isMkThreePose`; client `IronManMk3Pose` via `IronManAbilityPose`, FX
  `IronManMk3Visuals` via `IronManAbilityVisuals`): repulsor snap, barrage (alternating kicks), servo wind-up + straight right,
  flying punch, dive (held) / three-point slam (ground shock rings to 4), oil hop-spray, radar (fingers to the temple, sweep rings),
  jet boost lean (thruster cone), hover lock (held, stabiliser rings), grapple throw + haul, power tap crouch (held, arcs), turbo ram
  shoulder (shock cone), overload charge (held, the Mk I rings), attache (held).
* **First person:** `client.ironman.IronManMk3FirstPerson` + `mixin.ItemInHandRendererIronManMk3Mixin` (the Mk I's pattern), Mk III
  worn + empty main hand.
* **Removed** (kit rows, handlers, lang): Twin Volley, Unibeam, Unibeam Sweep, Flight Boost (the id `e1mk3_flight_boost_on` stays the
  flying Jet Boost's flag), Barrel Roll (+ its i-frames hook in `IronManComicState`), Mini-Missiles, Missile Barrage, Tractor Beam /
  Throw, Targeting HUD (+ its crits). Old cooldown keys simply expire; a stale binding resolves by slot to the new move.
* **Tests:** `EraOneMk3GameTests` (kit table + energy, repulsor 12, barrage 5 x 5 + paid per shot, barrage stops on release, servo 14
  + flying punch, dive 16 within 3 on the ground / within 4 from the air, oil slows + a repulsor lights it for 8/s, any fire lights it,
  radar marks the closest hostile + x1.25, jet boost follows pitch + flying x1.8, hover lock holds position + x1.2 + air only,
  grapple to a block / yanks a cow / refuses an iron golem, power tap +40% at redstone / +10% elsewhere browned out / cancelled by
  moving, turbo ram 15 along the path, hold-C overload, attache fold -> case with integrity -> owner-only unfold -> worn, no dupe, rain
  + lightning top-up). `EraOneMk34GameTests` keeps the Mk IV and the 22-move name / description check.

## v0.17.7 -- Iron Man round 3 (Repulsor Blast names, Mk I / Mk II numbers, Mk III Hover Strike / Magnetic Pull / Unibeam / oil)

User: "also change all the repulsor blast ability names to repulsor blast please / Iron Man: Arm rocket: increase damage to 16. Fire
Nova: increase damage to 20, targets stay on fire for 10 seconds / mark 1: remove climb percent for mark 1 and mark 2 suit entry
please / mark 2: ground pound: if ground pound is used on the floor then make it launch the player up and then slam down doing the
ground pound please / Mark 3: make hover lock a movement attack ability please; make magnetic grapple the magnetic pull ability please;
make radar pulse a unibeam ability please; increase oil slicks radius please and make it so that player holds Z to spray oil down,
give the oil a model/vfx that looks like oil on the ground please, when shot at by repulsor blast is creates an explosion followed by
the oil remaining on fire and setting mobs on fire, mobs in the fire oil take 8 damage per second please, player has oil reserves in
this armour, max 100 oil, drains 5 oil per second when spraying oil, oil recharges 3 oil per second please". Every number is a
named constant (`EraOneMk1Moves`, `EraOneMk2Moves`, `EraOneMk3Moves`).

* **Repulsor Blast names** (lang only, ids unchanged): Mk II `e1mk2_repulsor` Repulsor -> **Repulsor Blast**, `e1mk2_charged_repulsor`
  -> **Charged Repulsor Blast**; Mk III `e1mk3_repulsor` Repulsor Ray -> **Repulsor Blast**, `e1mk3_repulsor_barrage` Repulsor Barrage ->
  **Repulsor Blast Barrage**; Mk VI `mk2_repulsor` -> **Repulsor Blast (hold: Charged)**; Mk VII / Mk VIII `mk6_repulsor` / `mk7_repulsor`
  -> **Repulsor Blast**; `mk6_ricochet` -> **Ricochet Repulsor Blast**; the legacy keys too (`mk1v2_palm_repulsor` -> Repulsor Blast,
  `mk3_rapid_repulsors` -> Rapid Repulsor Blasts, `mk5_silenced_repulsor` -> Silenced Repulsor Blast, the shared slot names
  `hud.projecthero.ironman.ability.repulsor_blast*` / `charged_repulsor`, the I-screen `screen.projecthero.ironman_info.repulsor` /
  `charged_repulsor`). The I page, Guidebook, HUD and Alt list all read these.
* **Mk I:** Arm Rocket `ARM_ROCKET_DAMAGE` 16 (was 14; splash 8 unchanged). Fire Nova `FIRE_NOVA_DAMAGE` 20 (was 10),
  `FIRE_NOVA_FIRE_TICKS` 200 = 10 s of burning (was 5 s).
* **Mk I / Mk II standing-suit entry:** the "Climbing in: x%" action-bar readout is gone (`StandingSuitEntity.tickEntry`, lang
  `message.projecthero.ironman.standing_suit.progress` removed). The "Mk I -- Integrity 64%" readout over a standing suit stays (it
  was already hidden while someone climbs in).
* **Mk II Ground Pound on the floor:** C tapped on the ground now launches you up (`POUND_LAUNCH_VY` 0.92 b/t, ~5 blocks; boot-jet
  pose, flame + cloud) and at the top (the rise's predicted length `EraOneMk2State.riseTicks`, the motion turning down, or
  `POUND_LAUNCH_MAX_TICKS` 20) starts the normal dive at -2.2 and pounds on landing: 16 within 4 (`POUND_AIR_*`), fall-safe
  throughout (`Rt.poundLaunching`, cleared with the rest). `POUND_GROUND_DAMAGE` / `_RADIUS` are no longer used.
* **Mk III Shift+X Hover Strike** (`e1mk3_hover_strike`, replaces the Hover Lock toggle): rise at `HOVER_STRIKE_RISE_VY` 0.45 easing
  to a stop over `HOVER_STRIKE_HOVER_TICKS` 10 (0.5 s) while the suit locks onto the aim (`target` within `HOVER_STRIKE_LOCK_RANGE`
  16, else the aim point); then a jet-dive along the line to where the target is NOW, at `HOVER_STRIKE_SPEED` 1.6 b/t by its own clock
  (Turbo Ram pattern), `HOVER_STRIKE_OVERSHOOT` 1.5 past it, at most `HOVER_STRIKE_BLOCKS` 14, wall-clipped: `HOVER_STRIKE_DAMAGE`
  14 to everything within `HOVER_STRIKE_WIDTH` 1.4 of the path, each once, knocked on along it (1.1) and up (0.4). From the ground or
  the air; fall-safe; cd 6 s, 15 energy. Poses: `MK3_HOVER_STRIKE` (189, the old Hover Lock id: stabiliser stance + a red lock ring out
  on the aim), then `MK3_FLYING_PUNCH`. The Hover Lock's synced flag, its +20% repulsor bonus (`REPULSOR_SHOT`), the big-hit
  knock-out hook and the client `DirectionalFlight` freeze are gone.
* **Mk III V Magnetic Pull** (`e1mk3_magnetic_pull`, replaces the Magnetic Grapple): every harmable mob (not bosses -- `KryptonianCombat.isBoss`
  -- not players) and every loose item within `MAG_PULL_RANGE` 14 inside a `MAG_PULL_CONE_DEG` 30-degree half-angle cone round the aim
  is yanked toward a spot `MAG_PULL_TO` 2 in front of you: `min(2.2, 0.35 + 0.12 x distance)` x (1 - knockback resistance, max 0.8) +
  0.3 lift, navigation stopped (the Mk II pull's formula, cone-aimed). No self-pull. Nothing in the cone = "Nothing to pull", no
  cooldown. Tractor beams to the first 6 + spark lines, field rings; cd 6 s, 8 energy. Pose `MK3_MAGNETIC_PULL` (190): both palms
  out on the aim, then hauled back to the chest (third + first person, in-rolling field rings).
* **Mk III Shift+Z Unibeam** (`e1mk3_unibeam`, replaces the Radar Pulse and its private marks / x1.25 / HUD flag): a 2 s
  (`UNIBEAM_TICKS` 40) chest beam from the arc reactor along the aim (lock-assisted), `UNIBEAM_RANGE` 24, `UNIBEAM_WIDTH` 1.0, pierces:
  **12 (`UNIBEAM_DAMAGE`) to everything on it every 0.25 s** (`UNIBEAM_PULSE_TICKS` 5; my pick over one big hit: 8 pulses = 96 on a
  target that stays in it), first pulse with the press; cd 15 s, 30 energy. **Beam clash:** `BeamClash.report(p, from, dir, 24, 1.4,
  0xBFEFFF)` every live tick; while `BeamClash.locked` the timer slides and nothing is dealt. New beam kind 16 (`BEAM_MK3_UNIBEAM`, a
  thick flickering white-blue beam, re-sent every 2 ticks); `IronManBeamClient` skips kinds 16 and 11 while
  `BeamClashClient.hidesFrom(start)` (owner-less beams). Sounds: Unibeam charge, beam crackle per pulse, beacon hum, Unibeam end. Pose
  `MK3_UNIBEAM` (187, the old Radar id): chest thrust out, arms swept back and down, shuddering; first person both hands drop away low;
  flaring reactor rings.
* **Mk III Z Oil Slick, reworked** (`e1mk3_oil_slick`, now HOLD, kit cooldown / energy 0, in `skipsEnergyGate` -- it runs on oil):
  * **Oil reserve:** `OIL_MAX` 100, `OIL_DRAIN_PER_SECOND` 5 while spraying, `OIL_RECHARGE_PER_SECOND` 3 whenever not spraying (worn
    and working). Server value in `EraOneMk34State.P.oil`; the whole number is synced in `TonyStarkState.abilityReadyAt` under
    `mark_iii/e1mk3_oil_level` (absent = full, written only when the whole number changes; saved, so it survives a relog). A press with
    under `OIL_MIN_TO_SPRAY` 1 is refused ("Oil reserve empty"); running dry mid-spray stops it.
  * **Spray** (round 4 changed the reach, rate, puddle sizes, trail and stream -- see "Iron Man round 4"): while held, a falling stream of dark drops from the palm nozzle to where the look meets the ground, kept
    `OIL_SPRAY_AHEAD_MIN` 1.5 .. `_MAX` 5 ahead (looked for `OIL_MAX_DROP` 8 down); every `OIL_SPRAY_EVERY_TICKS` 4 a squirt lands there:
    it feeds the wearer's puddle whose centre is within `OIL_MERGE_DISTANCE` 1.25 (radius +`OIL_PATCH_GROW` 0.1 up to
    `OIL_PATCH_MAX_RADIUS` 3 = 6 across, life reset) or lays a new round puddle of `OIL_PATCH_RADIUS` 2.5 (was a 4x4 square). Walking
    lays a trail. Puddles last `OIL_PUDDLE_TICKS` 20 s from their last squirt, at most `OIL_MAX_PUDDLES` 32 per wearer (oldest first).
    Pose `MK3_OIL_SLICK` (held): the right palm aimed down ahead with a wobble, left arm out, leaning over it.
  * **On the oil** (unchanged rules): Slowness III + slipping, never the wearer / squadmates / pets (`HeroTargets.canHarm`), once per mob a
    tick however many puddles overlap.
  * **Repulsor Blast ignites it:** any Mk III Repulsor Blast / Barrage shot whose path crosses unlit oil (up to 1.6 above it), or whose
    hit mob stands in it (`igniteUnder`), lights every puddle it touched and sets off ONE explosion where it first met the oil:
    `OIL_EXPLOSION_DAMAGE` 10 (fire) to everything within `OIL_EXPLOSION_RADIUS` 3 (`around`: never the wearer / squad / pets), shove,
    explosion emitter + flames + smoke + explode sound, no block damage. Any fire touching unlit oil (fire / lava blocks, a lit campfire,
    a burning mob or projectile) still lights it, without the explosion.
  * **Burning oil:** stays lit for the rest of its life; every mob standing in it takes `OIL_BURN_DAMAGE` 8 once a second
    (`OIL_BURN_NEXT` per entity id, so overlapping puddles still burn once) and is set alight for `OIL_FIRE_TICKS` 4 s; fire runs on into
    any touching puddle (edges within `OIL_SPREAD_GAP` 0.3) after `OIL_SPREAD_TICKS` 4.
  * **The look** (round 4 replaced it with one continuous surface -- see "Iron Man round 4") (`client.ironman.IronManOilRenderer`, from the new S2C `network.IronManOilPayload`: every puddle within 96 blocks every
    5 ticks or on a change, one empty list when the last goes): a flat decal 0.018 above the ground (never blocks): near-black glossy
    core, a translucent dark-brown rim, a ragged slowly breathing edge seeded per puddle, three patchy rainbow oil-film bands drifting
    and hue-shifting, a sliding glint; scaled by the light level so it does not glow at night. Burning: scorched redder pool, a
    flickering orange glow (additive) and client flames / embers / smoke / lava pops on top of the server's fire. The last second
    fades out.
  * Clean-up: puddles go with their owner on logout (`forget`), the spray stops on death / suit off (inactive tick), and
    `SLICKS`, `OIL_BURN_NEXT`, `OIL_SEEN` are cleared in `ServerStateReset` (`EraOneMk34State.clearSessionState`).
* **HUD:** a fourth top-left Meter row **"Oil (x%)"** under Reactor on the Mk III only while the reserve is below full (oil amber, red
  under 15%); the Z cell glows brown while Z is held with oil left. The Hover Lock (X) and radar (Z) lit cells are gone. I page /
  Guidebook: the Z line reads "hold, 8 damage, no cooldown, no energy, 5 oil/s (reserve 100, refills 3/s)" (`move.oil`), a Mk III
  HUD paragraph (`mark_iii.hud`, `HUD_EXTRA`), passive / tips rewritten.
* **Tests:** `EraOneMk12GameTests` (Arm Rocket 16 + splash 8, Fire Nova 20 + 10 s burning, the climb-in percent key is gone, Mk II floor
  pound launches at 0.92 then 16 within 4 with no fall damage, air pound 16), `EraOneMk3GameTests` (kit table with the new ids /
  numbers; oil spray 5/s, lays oil ahead with no blocks, grows to <= 3, refills 3/s, caps at 100; refuses at 0, stops when dry;
  Slowness III, Repulsor Blast = 12 + explosion 10 then 8/s + set alight, never the wearer; fire lights it and spreads to a touching
  puddle but not a far one; Unibeam 12 per pulse, pierces, 96 over 2 s, nothing aside, reports to BeamClash, cd; Hover Strike rises,
  hovers 0.5 s, dives at the target for 14, nothing off the path; Magnetic Pull yanks a cow + an item in the cone, not a husk behind,
  refuses with nothing in the cone, never a boss), `IronManEraOneCoreGameTests` drain test uses the Mk II searchlight's 1/s id.

## v0.17.7 -- Mark 1 round 2 (HUD, Heat, Scrap Mine, standing eject)

User: "remove the cave forged from the HUD ... remove abs 30% ... make the bars ... a normal length ... Add a heat bar ... change the
eject ability ... the suit stays standing as the suit model ... right clicks they manually open up each piece in the back and then
step inside, the entire process should take 10 seconds ... right click the armour with iron in order to repair it ... replace the
shift+V ability". Coordinator follow-up: the Mk II (`mark_1_v2`) gets the same standing eject.

* **HUD** (`IronManHud.topLeft`): the Mk I name line is just "**Mk I**" (no comic subtitle; other suits keep theirs); the Mk I notes
  line drops "abs 30%" (other suits keep it); the top-left Meter bars are 72 px for EVERY suit (`IronManUiLayout.VISOR_BAR_MAX`, was
  124; min 40, was 48) -- the key column's Meter length.
* **Heat** (`ability/era1/EraOneMk1Heat`, worn Mk I only; ticked from `IronManSuitTicker`): 0..100, flamethrower +10/s, standing in
  fire / soul fire / a lit campfire +8/s, lava +20/s (they add), cools 12/s once nothing has heated it for 1 s. At 100 the suit
  OVERHEATS: the flamethrower cuts out (`flameTick`) and refuses to light (`flamethrower` press) until the heat is down to 50; nothing
  else is locked and it takes no damage (still fire / lava immune). The value is the synced `TonyStarkState.flamethrowerHeat` (the old
  Mark 1 gauge, unified -- the shared vent skips a worn Mk I); the lock and the last-heated tick are `abilityReadyAt` entries
  `mark_1/e1mk1_overheat` / `mark_1/e1mk1_heated`. HUD: a third Meter row "Heat (x%)" under Reactor only while heat > 0
  (`EraOneMk1Heat.showsBar`), amber / orange from 60% / red from 85% / blinking red + an OVERHEATED pill while locked; the bottom-right
  column no longer draws the old heat meter for the Mk I. Steams above 60%.
* **Shift+V Scrap Mine** (`e1mk1_scrap_mine`, replaced Scrap Repair; `entity.ScrapMineEntity` + client `ScrapMineRenderer`): crouch
  and set a scrap mine 1 block ahead (a heavy pressure plate with an iron charge and a red light, vanilla block models). Arms after 1 s
  (click); armed it blinks / ticks; the first hostile (`HeroTargets.isHostile`) within 1.6 blocks sets it off: 12 to everything within
  3 blocks (`IronManComicAccess.around`: never the owner, squadmates or pets), shoved 0.8, shrapnel / fire / smoke, no block damage.
  At most 2 per owner (a third retires the oldest); fizzles after 30 s or when the owner is gone; never saved. cd 10 s, 20 energy.
  Pose `IronManAbilityFx.MK1_SCRAP_MINE` (147, the old Scrap Repair id): bent over, right hand setting it down, left arm out; first
  person: the right hand reaches down out of view. Scrap Repair's handler, kit row, lang, disabled-suit exception and test are gone.
* **Standing eject** (`EraOneEject.STANDING_EJECT` = `mark_1`, `mark_1_v2` -- one line to add a suit; `standsAfterEject`): Shift+C
  (3 s) shoots the wearer out of the back as before, but the suit is left as a `crate.StandingSuitEntity` (client
  `StandingSuitRenderer`: the real GeckoLib pieces on an invisible armour stand, lights off, battle damage from its integrity, a
  "Mk I -- Integrity 64%" readout within 8 blocks). Holds the four stamped stacks + owner; saved (survives relog / restart).
  * Right-click, empty hand (owner, Tony Stark, no Iron Man armour on): 10 s entry (`ENTRY_TICKS` 200). The player rides the stand
    (stood, not sat -- `HumanoidModelMixin`) 1 block behind it; each back panel is opened by hand in turn -- helmet, chest, legs,
    boots, 30 ticks apiece (arm swing, lever click, iron trapdoor + chain clank, sparks) -- drawn per piece through
    `IronManSentryClient.openDegBySlot` (`SuperheroArmorRenderer` back doors); ticks 120-160 they step forward into it; 160-200 the
    panels shut boots first (trapdoor + clamp); at 200 the suit is worn with the stand's integrity / energy (`loadFromStack`) and
    the stand is gone. Action-bar progress. Sneaking (dismounting), dying or logging out cancels; the panels swing shut.
  * Right-click with iron (owner or a squadmate of an online owner): ingot +150, iron block +1350, capped; one item per click,
    refused at full / mid-entry; sparks, anvil + smithing sounds, the new integrity on the action bar.
  * Sneak + right-click: REMOVED 2026-12-01 (user: "i dont want that to happen") -- it packed the suit into a Suit Crate item; now it
    only shows the suit's state (`info`), on every standing suit (Mk I, Mk II, Mk IV). `/kill` / falling out of the
    world: dropped as a Suit Crate item. Hits do nothing. The stacks only ever leave once (`emptied`), so nothing dupes.
  * Every other Era I suit still folds into its Suit Crate block (`SuitCrateFoldEntity`, unchanged).
* **I page / guide**: Shift+C reads `projecthero.ironman_page.move.eject_stand.desc` for the standing suits; the Mk I HUD section adds
  `mark_1.hud` (Heat); the Era I eject guide section and the Mk I tips mention the standing suit, Heat and the mine.
* **Tests** (`EraOneMk12GameTests`): Scrap Repair gone + Shift+V is the mine; heat rules (step sizes, hidden at 0, 100 lock, 50
  release); flame / fire heat + overheat cuts the stream and blocks relighting; mine arms then bursts 12 within 3 (none past); 2-mine
  cap; Mk I eject leaves a standing suit (not a crate) with the integrity; iron repairs; 10 s climb in restores the suit; pack +
  owner-only; the Mk II's standing eject + climb in.

## v0.17.7 suit look -- PlanetMinecraft skins worn skin-tight

User: "Use these skins for the iron man suits ... Mark 4 Hydro armour: ... just put the glass helmet over the skin please".
Generator (repeatable, every texture + glowmask + rig + preview): `node scratchpad/v0177/make_im_suits.js`; the six originals,
untouched, are `scratchpad/v0177/im_skins/<name>_original.png` (all Steve = wide arms; page / file URLs in the script header).
Borrowed skins ship publicly (CLAUDE.md); sources are noted in the script and `client.ironman.IronManSkinSuits`.

| User's name | Suit (id) | PMC skin |
|---|---|---|
| mark 1 | Mk I Cave-Forged (`mark_1`) | Iron Man Model 1 |
| mark 3 | Mk III Classic (`mark_iii`) | Iron Man Model 4 |
| Mark 4 Hydro armour | Mk IV Hydro (`mark_4`) | Iron Man Model 8 - Hydro Armor + a glass dome |
| mark 2 | Mk II Golden Avenger (`mark_1_v2`, Mk I rig) | none: the Mk I skin recoloured in the Mk III skin's golds (round 2) |
| mark 6 | Mk VI Suitcase (`mark_2` -- the Mk VI since the Era I renames) | Iron Man Model 9 - Neo Classic Armor (round 2; was Model 16 - Renaissance) |
| Stealth Armour | Mk V Stealth (`mark_v`) | "Iron Man - Model 6 \|\| Stealth Suit" (URL `iron-man-model-10-marvel-inspired-skin`), Alex skin widened (round 2) |
| Mark 7 Silver Centurion | Mk VII Silver Centurion (`mark_6`) | Iron Man Model 7 - Silver Centurion |
| Hulkbuster | the Hulkbuster body (`hulkbuster_body.png`) | Iron Man Model 13 |
| Mk VIII Space | Mk VIII Space (`mark_vii`) | Iron Man Model 45 - Deep Space Armor (Mk VIII / Mk IX round) |
| Mk IX Inferno ("nether armour") | Mk IX Inferno (`mark_9`) | Iron Man Model 42 (Mk VIII / Mk IX round) |

* **Mk VIII / Mk IX skins (v0.17.7, user picked both).** Originals, untouched: `im_skins/mark_vii_deepspace_original.png`
  (https://www.planetminecraft.com/skin/iron-man-model-45-deep-space-armor/, file 19463811) and `im_skins/mark_9_model42_original.png`
  (https://www.planetminecraft.com/skin/iron-man-model-42-6824167/, file 19463781 "model-42-revamp"); both Steve (wide arms), fetched
  in a browser tab (Cloudflare). Both suits left the LAYERED Era II concept rig and are ordinary skin suits now: `make_im_suits.js`
  rewrites `geo/mark_vii` / `geo/mark_9` to the skin-tight rig (exact skin head + hat, thin plate drawn only while lifted), they joined
  `IronManSkinSuits.SETS` (slim-wearer arm squeeze, skin-head / plate rules), first person uses `SKIN_ARM`, and `PLATE_SETS` in
  `make_im_battle_damage.js` (re-run: only the `mark_vii` / `mark_9` atlases changed). Their lights sit all over the skin, so the
  glow test runs on the whole skin (`anywhere`): Mk VIII = the cream eyes, reactor, soles, four back thrusters and the arm-side lights;
  Mk IX = every red-ringed pink light (eyes, reactor, body / arm / leg sides) mapped to **lava orange** (ring 255,92,18, core
  255,196,110; palms 255,150,50 -- the Mk IX's lights stay orange, `IronManSuitGlowLayer.ORANGE_GLOW`). The 16 px item icons were
  hand-drawn (`icons_v0167.js`) at the time; since the "Suit item icons" note below they are cut from the textures. Previews: `ironman_suits/mark_vii_original_vs_suit.png`,
  `mark_9_original_vs_suit.png`, `ironman_faceplates/mark_vii_faceplate.png` / `mark_9_faceplate.png`, refreshed sheets; in-game
  stills (front / back / side, slim, faceplate closed / lifted, first person, night, dark room) in
  `docs/screenshots/v0177/skins_space_inferno/` (harness `scratchpad/IronManPmcSuits3Harness.v0177.java.txt`, installed with
  `im_suits_harness.js`). Gametests: `mark_vii` / `mark_9` joined `SKIN_TIGHT` (`IronManRound2GameTests`) and `PLATE_SETS`
  (`IronManBattleDamageV01515GameTests`).

* **Skins round 2 (v0.17.7, user: "Stealth Armour model: <PMC link> Make it regular arm player model please / make the mark 2
  armour have the same armour model as the mark 1 armour but have it made of the same golds as the mark 3 armour please / make
  this skin the mark 6 armour please instead: <PMC link>").** All three come out of `make_im_suits.js` like the rest (originals
  `im_skins/mark_v_stealth_original.png` and `mark_2_neoclassic_original.png`, untouched; the old Renaissance original is kept but
  unused). Then `make_im_battle_damage.js` was re-run (only `mark_v`, `mark_1_v2`, `mark_2` atlases changed; it is deterministic).
  * *Mk V Stealth* (`mark_v`): the PMC skin is an **Alex (slim, 3 px arms)** skin; "regular arm player model" = `slimToWide`
    turns every 3-wide arm face (front / back / top / bottom, base + sleeve layer) into 4 by duplicating its middle column (the
    edge columns carry the outlines), the 4-deep side faces just move. From there it is an ordinary skin suit: same skin-tight rig
    (`geo/mark_v.geo.json` rewritten: `skin_head` + `skin_hat`, thin lifted plate from u 56-63 / 24-31, v 0-7), joined
    `IronManSkinSuits.SETS` (so a slim wearer gets the arms squeezed like every other skin suit, and the skin-head / plate rules
    apply) and first person uses `SKIN_ARM`. Its lights are **red** (the skin paints lenses, reactor, soles, palms and two back
    thruster lights pure red, `redLight`), so its glowmask takes red texels instead of white / cream, adds the body's back face as
    a light area, and its palm repulsors are red. Active Camo is untouched: it hides the whole armour layer for an invisible
    wearer (`HumanoidArmorLayerMixin`) and draws the faint first-person ghost through the normal arm path, neither of which reads
    the texture's colours.
  * *Mk II* (`mark_1_v2`): still `geo/mark_1.geo.json`; its texture is now generated (`goldRecolour`) from `mark1_original.png`
    + `mark3_original.png`: the Mk III's golds (saturated hue 28-55 degrees, ~700 texels) sorted by luminance into a 24-step ramp,
    and every Mk I texel placed on that ramp by the RANK of its luminance, so dark greys -> deep gold / bronze, mid -> gold,
    highlights -> bright gold, and every rivet / seam / scrap mark keeps its light-dark pattern. The black eye slits and the Mk
    I's lights (its reactor) are kept; its glowmask = exactly the Mk I's lights + palm repulsors (so the gold highlights never
    glow). Same alpha as the Mk I texture everywhere (gametest).
  * *Mk VI* (`mark_2`): the Neo Classic skin, same treatment as before (white eyes, reactor and soles glow). The portable form,
    the suitcase reveal and every build path read `textures/armor/mark_2.png`, so they show the new skin with no code change.
  * Gametest `IronManRound2GameTests.ironManSkinsRound2` (Mk V wide arm columns + red glow, Mk II layout + gold); `mark_v` added
    to `SKIN_TIGHT` there and to `PLATE_SETS` in `IronManBattleDamageV01515GameTests`.
  * Previews: `docs/screenshots/v0177/ironman_suits/` (`mark_v_original_slim.png`, `mark_v_original_vs_suit.png`,
    `mark_1_v2_mk1_gold_mk3.png`, the refreshed sheets) and `docs/screenshots/v0177/ironman_suits2/`.

* **Rendering stays the GeckoLib armour path** (`SuperheroArmorRenderer`), so the per-piece slots, the self-assembly / per-texel
  build, the Stark Gantry part textures, retract, Sentry back doors, the Mark 7 bracelet wrap, battle damage and the glow layer
  all keep working unchanged -- they derive everything from `geo/<set>.geo.json` + `textures/armor/<set>.png`, which the script
  rewrites in place. The rigs are now skin-tight: base layer 0.05 px over the body, outer layer at vanilla's overlay inflation
  (hat 0.5, jacket / sleeves / trousers 0.25), legs moved 0.1 px out (GeckoLib draws leg bones at x +/-2, vanilla at +/-1.9),
  thigh = leg rows 0-7 (leggings), boot = rows 8-11 (boots), every animation bone / pivot kept. The wearer's own outer layer is
  hidden under worn pieces as before (`PlayerModelMixin`). `mark_1_v2` (Mk II) shares the Mk I rig, so it got thin too (its
  texture: the Mk I skin in the Mk III's golds since skins round 2, below).
* **Faceplates (round 2, user: "you broke the faceplates ... they look flat, theyre missing the mat, they are bigger than the
  players head ... use the head model exactly as how it is on the skin, only make it a thin strip like this when the player lifts
  up the mask").** The first pass merged the hat front onto the face and drew it as one 9 x 9 plate -- never again:
  * *Closed* = the skin's head exactly: `helmet` = cube `skin_head` (8x8x8 +0.05, all six faces) + cube `skin_hat` (+0.5,
    vanilla's hat inflation, all six faces); their FRONT faces are the face (u 8-15 / u 40-47, v 8-15), the hat front keeps the
    skin's own texels. Nothing larger than head + hat layer.
  * *Lifted* = the `faceplate` bone, a thin 8 x 8 x 0.5 plate whose top-front edge is `IronManFaceplateLook.HINGE` (origin
    -4, 24.1, -4.92), textured from free head-box corners the script paints: u 56-63, v 0-7 = face front with the hat front
    composited over it (front, edges), u 24-31, v 0-7 = the same darkened (its inside). `SuperheroArmorRenderer` draws it only
    while `IronManSkinSuits.plateLifted` (eased lift > 0) and skips the helmet's north faces for exactly that time, so the two
    never show together (no z-fighting) and closing ends on the exact skin head. Never drawn on a non-player (Sentry stand,
    crate, workbench). Same swing / timing / sounds; at 90 degrees it is a thin strip level with the brow, the face open below.
  * *Build reveals:* `IronManAssemblyReveal.collect` counts the north faces of `skin_*` helmet cubes as the `faceplate` bone,
    so the face texels (both layers) still go on last in the self-assembly, gantry, Mk 5 and portable schemes, the faceplate
    snap sparks / click still fire, and the retract takes the face first as before.
  * Glow: the eye rows of BOTH face layers (u 8-15 and u 40-47, v 10-13) may glow, so a light sits on whichever layer the skin
    paints it. Gametest: `IronManRound2GameTests.ironManGeoIsJustTheSkinModel` (`skinHelmetIsTheSkinHead`).
  * Offline 3D close-ups (original skin head | closed | lifted, front / 3/4 / side): `node scratchpad/v0177/im_faceplate_preview.js`
    -> `docs/screenshots/v0177/ironman_faceplates/`.
* **Slim wearers:** one wide texture per suit. `SuperheroArmorRenderer.slimSymbioteArm` now also covers these sets: a slim
  player's arm cubes are narrowed by a pixel on the outer side with the 4-texel faces squeezed (not cropped), so every texture
  derived from the suit texture stays aligned. First person: `IronManFirstPersonGauntlets.SKIN_ARM` (0.05 / 0.25) and
  `SKIN_ARM_SLIM` (3 px wide) for a slim wearer.
* **Glow:** `<set>_glowmask.png` = the skin's own white / cream texels (never the gold / silver plating) on the eye rows of the
  face, the chest front (arc reactor) and the boot soles, plus a 2x2 palm repulsor on each glove's underside (not the Mk I).
  The Mk III, Hydro and Centurion skins paint their eye slits BLACK, so their eyes do not glow (faithful to the skins).
* **Mk IV Hydro glass helmet:** the PMC skin's head + hat layer as on every suit, plus one more cube on the `helmet` bone: a
  10 x 9.6 x 10 box (half a pixel clear of the hat layer, open at the neck) textured from the skin's free corner (u 56-63, v
  16-23 sides: light-blue tint, a diagonal reflection streak, brighter rim; v 24-31 top: soft highlight). The Hydro is drawn
  with `RenderType.entityTranslucent` (`SuperheroArmorRenderer.getRenderType`, `IronManSkinSuits.GLASS_HELMET`) so the glass
  is see-through; its front is left out with the helmet's front while H lifts it. The old pauldrons and the old dome texture
  are gone. The cube is named `glass_dome` (`IronManAssemblyPlan.DOME_CUBE`) so the builds can put it on last (next bullet).
* **Hydro dome goes on last (user: "make the gantry put on the helmet, then the faceplate and then put the bowl over the
  helmet after please").** `IronManAssemblyReveal.collect` labels the dome cube's texels (u 56-63, v 16-31, never shared with
  anything else) as their own part, `glass_dome`, instead of `helmet`:
  * *Stark Gantry:* new carried stage `GantryTimeline.DOME` (16, `STAGES` = 17, piece HEAD). It exists only in a plan made
    with `dome` -- `GantryTimeline.plan(slots, suitId)` / `plan(mask, true)`, `hasDome(suitId)` = `DOME_SUIT` "mark_4";
    `StarkGantryFloorBlockEntity.plan()` passes its synced `suit`, so server and client agree. Order on: helmet, faceplate
    1 s later, dome 1 s after that (`PIECE_GAP`; whichever arm is free, the other braces), gripped at the crown
    (`partPoint` 0, 33, 0) and lowered over the sealed helmet; the whole sequence is one beat (20 ticks) longer. The real
    helmet stack still goes on at the helmet's fit (`firstStage(HEAD)` = HELMET); the dome stage only reveals texels.
    While the arm carries it the clamp stand draws only the dome (`IronManGantryBuild.solo`), and until its fit the worn
    helmet's dome texels are transparent, so it never shows during the helmet / faceplate steps. Fit: glass place + amethyst
    chime + a soft fire-extinguish hiss (`domeSounds`). Off = the same timetable backwards: the dome lifts off first (hiss,
    lighter clink), then the faceplate (visor dark from there), then the helmet. Every non-Hydro plan is unchanged
    (`FULL.count()` = `STAGES - 1`); portable forms never use `DOME` (`IronManGantryBuild.domeFallback` would time a dome
    texel with the end of the faceplate if one ever did).
  * *Other ways on (kept consistent, dome last):* the 3 s build-on (`buildTimes`) gives the dome no dark under-plate and
    ranks its texels after every other helmet texel, crown first; the fly-in reveal (`timeTable`) plates it over
    `IronManAssemblyPlan.DOME_FROM`-`DOME_TO` (0.88-0.97, after the faceplate's last tile at 0.82), crown first
    (`domeOrder`). The C retract / Mark 5 schemes are not Hydro paths and treat it as helmet.
  * Gametest: `IronManGantryV0154GameTests.hydroDomeIsTheLastGantryPart`. Not filmed yet (the user's game was running);
    a film belongs in `docs/screenshots/v0177/ironman_hydro_gantry/`.
* **Hulkbuster:** its body (`geo/ironman/hulkbuster_body.geo.json`) is already a player-shaped rig at Hulkbuster scale whose
  segments (arm / forearm / fist 6+4+2 rows, thigh / shin / foot 6+4+2, both layers) map straight onto the 64x64 skin layout,
  so the PMC skin replaced `hulkbuster_body.png` as-is (the joint-cap palette strip u 56-59, v 16-19 kept); size, rig,
  animations, parts, crate / pod deployment, Sentry, first-person fists and battle damage are unchanged and all read that
  texture. New `hulkbuster_body_glowmask.png` (eyes, reactor, soles, palms). `mark_8.png` / `geo/mark_8.geo.json` (the old
  player-size Mark 8, never drawn) are left alone for the asset gametest.
* Previews: `docs/screenshots/v0177/ironman_suits/`.

## v0.17.7 battle damage redesign

User: "make the damage states of the armour look better please, the scratches and broken parts need to look better, they look
low quality right now". Tier thresholds / logic unchanged (`IronManDamageTiers`: 45 / 40 / ... / 5 %, sparks 25%, smoke 15%,
lens flicker 30%, the wrecked effects 5%).

* **Pre-generated, not procedural any more.** `scratchpad/v0177/make_im_battle_damage.js` derives the nine tiers of every suit
  (`mark_1`, `mark_1_v2`, `mark_iii`, `mark_4`, `mark_v`, `mark_2`, `mark_6`, `mark_vii`, `mark_9`, `mark_8`, `hulkbuster_body`)
  from its CURRENT texture + glowmask: **re-run it after any re-skin** (deterministic per suit id). Writes
  `textures/armor/damage/<set>.png` (the suit at 2x = 128 px, tiers 1-9 stacked: 128 x 1152), `<set>_glow.png` (glowmask per
  tier, lights on) and `<set>_hot.png` (what still glows with the lights flickered off). `IronManBattleDamage` slices them into
  one `DynamicTexture` per tier (the old 4x value-noise generator, `Damage`, is gone). A missing atlas logs a warning and the
  suit renders clean.
* **Placement:** on the skin's real box faces (head / body / arms / legs, base + outer layer), around 17 fixed impact sites per
  suit weighted to where hits land (chest front 1.6, arm outer sides / fronts / shoulders ~1, helmet front 1 / sides 0.75, backs
  ~0.5, legs <= 0.45, soles 0); sites keep 6 px apart. Glowmask texels (lenses, reactor, palms) on either layer are never painted.
* **Look:** colours always come from the texel underneath (bare metal = the paint's luminance as steel with 20% of its hue;
  shadows = the paint darkened); light from the top left (recesses dark on the top-left wall, lit on the bottom-right). Each
  site grows with the tiers: chips + a scuff + the first scratch (its tier) -> the rest of a grazing set of 2-3 scratch strokes
  (bright core, shadow line on the lower-right) -> a dent + a scorch that spreads -> 2-3 cracks out of the dent (dark interior,
  lit lower-right wall, walking along plate seams) -> from tier 6 a broken-off plate (outer layer cleared, base painted as the
  dark ribbed under-suit with an inner strut on big holes; jagged outline that follows the plate it sits on and grows each
  tier; bright torn lip on the light side, dark broken paint on the far side, scorched surround). Plus worn bare-metal plate
  edges (more every tier), a few loose scratches / dents, long seam cracks (tier 5+) and a little grime per tier.
* **Deep tiers:** tier 7+ runs of the hole rims and the hot cracks glow orange (in `_hot`, so they keep glowing while the
  lights flicker off); tier 8+ exposed wiring across the bigger holes; tier 9 electric (cyan) cracks, sparking wire ends and the
  reactor's light leaking through the chest holes. Lenses / reactor (tier 4+): dimmer each tier, a crack line across the eyes
  (tier 4, a second at 8) and the reactor (tier 6), dead texels from tier 6 (the glass darkens where it died). Particles
  (sparks / smoke / arcs) unchanged.
* **Faceplates:** the PMC suits' lifted-plate corner (u 56-63 / 24-31, v 0-7) is re-composited from the DAMAGED face + hat
  front every tier, so the plate and the closed head show the same damage; Era II faceplates sample the face texels directly.
  Helmet base-layer texels stay opaque at every tier (holes show the under-suit, never the wearer's head).
* Gametests (`IronManBattleDamageV01515GameTests`): `battleDamageTexturesExistForEverySuitAndOnlyGetWorse` (three atlases at a
  whole multiple of the suit size, each tier further from the clean suit than the last, opaque helmet base) and
  `damagedFaceplateMatchesTheClosedHead`.
* Previews (offline -- the user's game was running): `docs/screenshots/v0177/ironman_damage/` -- `old_vs_new_<set>.png`
  (100 / 66 / 33 / 10 %, front + back), `old_vs_new_all_tiers_small.png`, `new_all_suits_all_tiers.png`,
  `new_glow_at_night.png`, `new_faceplate_closed_vs_lifted.png`. `--old <dir>` takes the old look as rendered by a standalone
  copy of the old generator.

## v0.17.7 -- Era I armour (Mk I / Mk II / Mk III integrity model + the helmet overlay)

> Superseded for the numbers by "v0.17.7 -- one armour system for every suit" below (every suit is on this model now; the
> Mk I / II / III pools are 600 / 700 / 900, repair 10/s, iron +100 / +900). The helmet overlay is unchanged.

User: "make it diamond level armour and give the player resistance 1 while wearing the armour, increase armour integrity to
4000 and suit takes 100% of the damage that the player takes" (Mk I), "similar ... increase armour integrity" (Mk II, Mk III),
and "make the mark 1 and mark 2 armour cover the players vision slightly ... like a pumpkin".

* **New model, `IronManSuit.mirrorsDamage()`** (builder `.mirrorsDamage()`: absorb share 0 + Resistance I) on `mark_1`,
  `mark_1_v2`, `mark_iii`. The suit absorbs NOTHING: `IronManDamage.absorb` returns the hit untouched for them, the wearer
  takes it normally, and `IronManDamage.wearHull(player, source, taken)` takes exactly `taken` off integrity (never below 0;
  at 0 the usual disabled rules via the shared `onIntegrityFailed`). `taken` is the FINAL damage: `LivingEntityIronManHullMixin`
  reads the return of `LivingEntity.getDamageAfterMagicAbsorb` (inside `actuallyHurt`, LivingEntity's and Player's) -- after
  armour, toughness, Resistance and Protection; absorption hearts count as damage taken. Same `absorbable` exclusions (falls,
  starving, drowning, suffocating, cramming, the border, /kill). `IronManDamage.hullShare(suit)` = 1 for these suits (the
  JARVIS scan prediction and Ultron's +10% hull drain use it). Every other suit keeps its absorb share.
* **Numbers:** armour diamond = 3/8/6/3, toughness 2 a piece = **20 armour / 8 toughness** (Mk I / Mk II were already; the
  Mk III's toughness 3 -> 2 in `IronManArmorMaterials`). **Resistance I** with the WHOLE suit on (`IronManPassives`: an
  infinite ambient effect, added only when there is no Resistance at least as strong, removed the tick a piece comes off /
  the suit ejects; a stronger potion is never touched). **Max integrity Mk I 4000 (was 700), Mk II 4500 (850), Mk III 5000
  (1400).**
* **Repairs:** Gantry / Suit-Platform-in-Gantry-range repair **25/s** for these three (`IronManEnergy.MIRROR_SUIT_REPAIR_PER_SECOND`
  via `platformIntegrityPerSecond`; 5/s for everything else); standing suit iron **ingot +400, block +3600** (was 150 / 1350;
  `StandingSuitEntity.INGOT_REPAIR`); the Suit Crate's iron ingot is already 4% of max (now 160 / 180 / 200).
* **Old saves -- scaled proportionally** (a half-wrecked suit stays half-wrecked): stacks now carry
  `ModDataComponents.SUIT_INTEGRITY_MAX` (the max when stamped); a stack without it is read against
  `IronManEnergy.LEGACY_MAX_INTEGRITY` (700 / 850 / 1400) by `stackIntegrity`. The worn pool: `TonyStarkState.hullScaled`
  (misc group, `hull_scaled`) lists the suit ids already on the new scale -- `IronManEnergy.migrateHull` (every tick from
  `IronManSuitTicker`, a no-op once done) scales an unmarked entry once; any `setIntegrity` marks it.
* **UI:** HUD notes drop "abs %" for these suits; stats rows (I page, Guidebook, Workbench) show Plates "20 / t8  (3/8/6/3)"
  (`IronManComicText.armour`, all suits now lead with the totals), "Absorbs of each hit: None -- the suit takes the damage
  you take", "Resistance (full suit): I"; the first passive bullet is `projecthero.ironman_page.passive.mirror` (armour /
  toughness / Resistance / max integrity / "5 damage to you = 5 integrity").
* **Helmet overlay** (`client/ironman/IronManVisorOverlay` + `client/mixin/IronManVisorOverlayMixin`, TAIL of
  `Gui.renderCameraOverlays`, i.e. with vanilla's pumpkin blur -- over the world, under the crosshair / hotbar / JARVIS HUD):
  first person, Mk I or Mk II helmet on, faded out as the faceplate lifts (gone by half lift,
  `IronManAssemblyClient.lift`). `textures/misc/mk1_visor.png` (grey scrap iron, narrow rough-cut eye slit, welded seams,
  rivets) and `mk2_visor.png` (polished gold, wider smooth eye-shaped slit, bright bevel), 512x256 stretched over the
  screen, both with the centre open and a soft gap at the bottom centre for the hotbar / hearts; generated by
  `scratchpad/gen_ironman_era1_visor_v0177.js`. The Mk III has none.
* **Tests:** `IronManEraOneArmourGameTests` (diamond 20 / 8 + pools + other suits unchanged, Resistance I on / off / potion
  kept, `wearHull` 5 -> -5 and floors at 0, a real `hurt` = health lost == integrity lost, old stacks / pools scaled once);
  updated absorb tables in `IronManComicV0161`, `IronManEraOneCore`, `IronManV01427Mark12`, `IronManV0153`, `HeroPack`,
  `EraOneMk12`.

## v0.17.7 -- equip like regular armour, suit melee, random repulsor arm

User: "make it so that youre able to put on the armours as if they were regular armour please, like you can put them in the
armour slot, right click them to equip them and just able to equip them like regular armour please", "change the armours melee
hits ... these melee hits should get added with on top of swords aswell", "when shooting with the repulsors make it a 50% chance
for which arm the player shoots with please". Supersedes the v0.14.30 / v0.14.31 "no hand equipping / removal" rules and the
Era I "Gantry-only" note for HAND equipping (C / calls / auto-equip still refuse Era I suits as before).

* **Equip like vanilla armour** (`IronManHandEquip`, `mixin/IronManArmorSlotMixin`, `IronManArmorItem.use`). Every Iron Man
  piece (all ten suits, Hulkbuster included) goes into / out of the armour slots by drag, shift-click and hot-key swap; a plain
  right-click equips it (vanilla `ArmorItem.use` swap with the worn piece); dispensers fit it (`IronManHandEquip.DISPENSE` =
  `ArmorItem.dispenseArmor`). Packing loose pieces into a portable form (Mk VI briefcase, Mk VII / VIII packs, Mk IX heat case,
  Hulkbuster orbit) moved from right-click to **Shift + right-click**. Rules kept: only Tony Stark wears them (right-click by
  anyone else: "Stark armor rejects unauthorized user."; anything forced into a slot is handed back by `IronManArmor.enforce` as
  before). `IronManHandEquip.locked(player)` = a managed suit-up / suit-down / fold is running (`transitionSuit` set, synced;
  or a Hulkbuster crate fold): the armour slots refuse placing and taking (survival), right-click equip fails and dispensers just
  drop the piece -- so a hand can never race a Gantry / courier / case build into a dupe or a lost piece.
* **Activation.** Every system already keys off the worn pieces, so a suit finished by hand is online exactly like a Gantry fit
  (kit, HUD, flight, passives, melee, Resistance). `IronManHandEquip.tick` (from `IronManSuitTicker` right after `enforce`;
  per-player last-worn suit ids, cleared on logout / server stop) adds the suit's charge: when the first piece of a suit goes on
  outside a managed path (those set the active suit before their first piece lands), it loads the integrity / Era I energy the
  pieces carry (the most worn stamped piece; an unstamped piece leaves the saved pool alone) and marks the active suit; when the
  last Iron Man piece comes off it clears the active suit (in place, like the C suit-down). Every 10 ticks the worn pieces are
  re-stamped with the live integrity / energy when it moved (>= 0.5 integrity / 1% energy), so a piece pulled off by hand carries
  the suit's real condition to the pack, a chest, a rack or another player.
* **Suit melee** (user's numbers, by display name; `IronManSuit.strengthBonus` is now the suit's MeleeBonus N):

  | id | display | melee N |
  |---|---|---|
  | `mark_1` | Mk I Cave-Forged | 6 |
  | `mark_1_v2` | Mk II Golden Avenger | 6 |
  | `mark_iii` | Mk III Classic | 7 |
  | `mark_4` | Mk IV Hydro | 6 |
  | `mark_v` | Mk V Stealth | 6 |
  | `mark_2` | Mk VI Suitcase | 8 |
  | `mark_6` | Mk VII Silver Centurion | 9 |
  | `mark_vii` | Mk VIII Space | 7 |
  | `mark_9` | Mk IX Inferno | 7 |
  | `mark_8` | Hulkbuster (the 10th suit, "Mark 10"; there is no Mk X) | 15 |

  `IronManPassives` sets the one suit modifier `iron_man_strength` (already registered with `MeleeBonus`) to N - 1 with the
  full suit (a share with fewer pieces), so a bare punch = N and a sword / axe / tool = its damage + N (MeleeBonus' weapon
  top-up). No other suit melee modifier existed; the Mk I's Iron Fist / Gauntlet Smash and every kit move keep their own
  numbers. UI: stats row "Melee: N a punch; a weapon or tool +N" (`screen.projecthero.ironman_comic.melee_value`), Call Armour
  compare shows N, I page / Guidebook passive line `projecthero.ironman_page.passive.strength` (punch N, weapon + N, Haste).
* **Alternating repulsor arm** (`ability/RepulsorArm`; was a 50/50 pick, then user: "instead of making a 50% chance for which
  hand shoots a repulsor just make it alternating hands please"): every single-hand repulsor shot ALTERNATES palms per player on
  the server -- right, left, right... (`pick`; the first shot after joining / a server start is the right hand; UUID -> last hand,
  cleared in `ServerStateReset`), and the beam origin (`palm(p, left)`), the muzzle particles and the synced pose follow it -- the left-hand variants
  are their own pose ids (`IronManAbilityFx.REPULSOR_LEFT` 12, `MK3_REPULSOR_LEFT` 195, inside `isMkThreePose`), so the existing
  pose payload carries the hand and every viewer sees the same arm (client: `IronManAbilityPose`, `IronManMk3Pose`,
  `IronManMk3FirstPerson`, `IronManMk3Visuals`). Covers the shared palm repulsor (`IronManComicFx.repulsor`: Mk II, Mk VII
  Centurion, Mk VIII Space, legacy kits), the Mk VI's tap repulsor (`IronManAbilities.fireRepulsor`, alternateHand), the Mk III
  Repulsor Ray, the Centurion's Pulse Bolts and Ricochet and the old Stealth silenced repulsor. Two-handed moves (Unibeam,
  charged repulsors, Palm Cannon), the alternating Mk III barrage and the Repulsor gadget item keep their own hands.
  `RepulsorArm.reset(p)` (tests / harness) forgets a player's last hand so the next shot is the right one.
* Tests: `IronManEquipMeleeV0177GameTests` (alternating arm right / left / right, per player, + palms / poses, equip by hand activates + adopts the pieces'
  integrity, removal deactivates with exactly four pieces and the stamped integrity, right-click swap / non-Stark refusal /
  locked slots, dispenser fit, the melee table, bare = N and diamond sword = 7 + N for Mk I / III / VI / VII / Hulkbuster 15);
  `IronManV01430` hand tests inverted; melee numbers updated in `IronManEraOneCore`, `IronManMark8V0159`, `IronManMk67V0154`,
  `EraOneMk12`, `HeroPack`; the portable-form pack tests sneak. Films: `docs/screenshots/v0177/ironman_misc/`.

## v0.17.7 -- Mark 4 Hydro moveset (user-approved)

The Mk IV Hydro (`mark_4`) kit was rebuilt (the torpedo / sonic pulse / ballast / depth charge / mine / whirlpool / bubble shield /
headlamps kit is gone: kit rows, handlers, lang, the Charge / Mine / Light state; old cooldown keys just expire, a stale binding
resolves by slot). Every number is a named constant in `ability/era1/EraOneMk4Moves`; the kit row is `IronManComicKit`
`kit6("mark_4", ...)` (it reads those constants); running state is `EraOneMk34State.P` (Mk IV block). The old x1.5 damage in water
(`IronManDamage.HYDRO_WATER_MULT`) is removed -- the moves deal the user's numbers (my call: the table numbers are the user's).

| Key | Move (id) | Numbers | Energy | Icon |
|---|---|---|---|---|
| R | Repulsor Blast (`e1mk4_air_blast`) | 12 to the first thing on the aim (32 blocks, width 0.8), shoved 1.3 along the shot; alternating hands (`RepulsorArm`); cd 1 s | 8 | wind charge |
| Shift+R | Pressure Cannon (`e1mk4_pressure_cannon`, HOLD) | the press commits (cd 6 s + energy), charge `CANNON_CHARGE_TICKS` 20; the release (or 3 s) fires: 22 x `cannonShare` (0.5..1) to everything on a 20-block line (width 1.1, pierces), knock 2.4 x share + 0.4 lift; a small recoil | 20 | breeze rod |
| G | Underwater Missile (`e1mk4_underwater_missile`, round 2) | `entity.HydroTorpedoEntity`: 1.8 b/t straight in water, 1.1 b/t + 0.035/t drop in air; 23 to what it strikes (round 3, was 16), exactly 12 within 3 (was 8), a block blast of power 2.5; cd 5 s | 15 | firework rocket |
| Shift+G | Whirlpool (`e1mk4_whirlpool`, round 2) | a vortex at the aimed creature / block (16; on the ground in air) for 5 s: drag 0.3 b/t (0.45 underwater) + spin 0.3 within 5 (7 underwater), 3 every 0.5 s, bosses x0.2; cd 14 s | 20 | conduit |
| X | Hydro Jets (`e1mk4_hydro_jets`) | land: `ballisticLaunch` 6 blocks along the aim (grounded: never down); underwater: a 16-block dash at 1.6 b/t by its own clock, wall-clipped, ends leaving the water; fall-safe; cd 3 s | 8 | nautilus shell |
| Shift+X | Depth Dive (`e1mk4_depth_dive`) | rocket along the aim at 1.8 b/t (re-applied each tick, max 2 s); leaving the water going up = a breach launch (1.2 up, then ballistic); on impact (ground / wall) 15 within 3 (round 3, was 12), shoved; fall-safe; cd 8 s | 15 | trident |
| Z | Harpoon (`e1mk4_harpoon`, round 2) | a shot along the aim, hit or miss: 2 b/t, 24 blocks of cable; sticks into a creature (20) or a block and waits; Z again reels (light mob to you 1.1 b/t; you to a boss / big mob / block 1.3 b/t; max 1.5 s); lets go after 6 s or past 32; kit cd 0 -- its own 6 s from when it is back | 10 | fishing rod |
| Shift+Z | Abyssal Crush (`e1mk4_abyssal_crush`, ULTIMATE) | charge 1 s (held pose, water rings closing in), then 60 within 2 falling linearly to 20 at the edge (round 2; was 30 / 10) (8; 12 underwater or in rain, decided at the press) + Slowness III 4 s, shoved; wet / rain: everything (not bosses) is dragged toward you during the charge; cd 90 s | 60 | heart of the sea |
| V | Ink Screen (`e1mk4_ink_screen`) | a 6 s ink cloud r 5 (7 underwater, a ball not a disc): `EraOneMk1Smoke.spawnInk` -- the Mk I smoke rules (`hidden` + `IronManSmokeMobMixin`: mobs can't target you / squadmates inside, mobs on you drop you, mobs inside blinded); round 3: much more ink + the Smoke Bomb effect (every mob inside blinded and loses any target, bosses excepted); cd 14 s | 15 | ink sac |
| Shift+V | Tractor Beam (`e1mk4_tractor_beam`, TOGGLE) | see below; 4 energy a second, no time limit; cd 10 s from the release | 4/s | lead |
| C | Sonar Ping (`e1mk4_sonar_ping`, HOLD, kit cd 0) | tap: every mob within 32 privately outlined 6 s (`privateMark`), ores (`c:ores`) within 16 shown with private forced particles 4 times over 3 s; own cd 12 s | 10 (`SONAR_ENERGY`) | echo shard |
| hold C | Reactor Overload (`e1mk4_reactor_overload` cooldown key) | held 1 s: the shared Mk I overload (x2 next hit); own cd 20 s | 50 | -- |
| Shift+C | Emergency Eject | unchanged | -- | suit crate |

* **Energy (my picks, Mk I scale):** the user's list exactly -- Repulsor 8, Pressure Cannon 20, Eel Lash 12, Eel Discharge 20, Harpoon
  10, Abyssal Crush 60, Hydro Jets 8, Depth Dive 15, Ink 15, Tractor 4/s, Sonar 10, Overload 50.
* **Tractor Beam** (user follow-up: "work on items, players and squadmates and enemies, 30 block range, ... controls the distance
  with scroll wheel, no time limit it just drains energy"): Shift+V latches onto the first `tractorable` entity on the look within
  `TRACTOR_RANGE` 30 (items; any living thing `HeroTargets.canHarm` allows -- so other players only with PvP on -- plus squadmates
  always; never invulnerable / creative players; bosses allowed but move at `TRACTOR_BOSS_FACTOR` 0.2). Nothing = "Nothing in the
  tractor beam", no cooldown. Held: every tick the target's velocity = (eye + look x distance - target) x 0.35, capped 1.6 b/t; mob
  navigation stopped; fall distance reset. The hold distance starts at the latch distance; the client scroll wheel
  (`client.ironman.IronManMk4TractorClient` + `mixin.IronManTractorScrollMixin`, only while latched -- the hotbar does not move)
  steps it 1 block a notch and sends `network.IronManTractorDistancePayload`; the server clamps 2..30 and eases toward it (x0.25 a
  tick). Synced as `mark_4/e1mk4_tractor_dist` (tenths) in `TonyStarkState.abilityReadyAt` (absent = off). Lets go on Shift+V,
  the target dying / leaving / > 32 away, line of sight lost for over 1 s, the reactor running dry (`drainTick`), suit off.
  Held players: `IronManTractorFlightKickMixin` lifts the fly-kick limit and they take no fall damage while held and 3 s after
  (`EraOneMk34State.TRACTOR_FALL_GRACE`, cleared in `ServerStateReset`). **BeamClash:** `BeamClash.report(p, eye, look, distance,
  0.8, 0x7FFFE8)` every live tick; while `locked` nothing moves. Beam kind 19, hidden by `IronManBeamClient` while
  `BeamClashClient.hidesFrom(start)`. The server action bar reads "Tractor Beam: 12 m" every 0.5 s; the HUD V cell glows aqua with
  a small "12m" tag.
* **Passives:** `IronManPassives` (replaces the old Slowness I): on land, not flying, `iron_man_hydro_land_walk` -25%
  (ADD_MULTIPLIED_TOTAL) and `iron_man_hydro_land_jump` -8% jump strength (~1.06 blocks: a block still clears); in water while
  sprint-swimming `iron_man_hydro_swim_speed` +50% on top of water efficiency 1 + Dolphin's Grace. **Seabed walking**:
  `mixin.LivingEntityHydroWalkMixin` (common, both sides) -- while `EraOneMk4Moves.walksUnderwater` (full Mk IV, in water, not
  swimming / flying / riding) `travel` takes its land branch in water (land gravity and friction: no drag, no float) and a held jump
  is a normal `jumpFromGround` off the seabed (`jumpInLiquid` cancelled). Sprint = vanilla swimming (fast). **Flight underwater**
  x1.6 (`waterFlightMultiplier`, one factor in `DirectionalFlight`'s suit model next to the Mk III boost). **Vision**: with
  the eyes in water (`clearWaterVision`) `FogRendererMixin` pushes the water fog to 85-100% of the render distance and
  `BeastBoyWaterVisionMixin` gives full water vision at once (bright water, with the suit's Conduit Power). Unlimited air (water
  breathing, `IronManAirTank`). **Faceplate sealed**: `IronManFaceplate.sealed` -- the client no longer sends the faceplate toggle
  in the Mk IV, so H falls through to its normal power-selector job; the server still refuses ("sealed under its glass dome").
* **The air look** (user: "a clear rippling shockwave ... no glowing beam"): beam kinds 17 (Repulsor Blast) / 21 (Pressure Cannon),
  drawn by `client.ironman.IronManMk4Visuals` ONLY in the translucent pass (never the additive one): a train of pale low-alpha
  rings rolling from the palm to the hit point, widening and thinning, each with a thinner wobbling ring inside it (haze), then a
  wide pop where it landed; the cannon's train is denser and opens into a cone. Server: `GUST` / `SMALL_GUST` / `GUST_EMITTER_*`
  particles, a pitched-up `WIND_CHARGE_BURST` (cannon: `BREEZE_WIND_CHARGE_BURST` low); underwater a bubble trail and bubble
  columns instead of the gust. No repulsor sparks / flash for kinds 17-21 (`IronManBeamClient`). Other kinds: 18 eel arc (jagged
  blue-white lightning re-rolled every tick), 19 tractor (steady aqua beam + a slow spiral of rings), 20 harpoon cable (a thin dark
  sagging line, no glow, a steel head).
* **Poses** (`IronManAbilityFx.MK4_*` 200-216, `isMkFourPose`; client `IronManMk4Pose` via `IronManAbilityPose`, FX
  `IronManMk4Visuals` via `IronManAbilityVisuals`): flat-palm air shove (either hand), cannon charge (held, palms cupped at the hip)
  / two-palm blast, eel whip, discharge fling, harpoon shot / hand-over-hand reel (held), crush charge (held) / two-fist slam, jets
  lean, torpedo dive (held) / one-knee slam, ink (forearm across the face), tractor (held, palm locked out), sonar (fingers to the
  dome), overload charge (held, the Mk I rings). **First person:** `IronManMk4FirstPerson` + `mixin.ItemInHandRendererIronManMk4Mixin`.
* **HUD / pages:** kit icons in the key boxes; C fills over the 1 s hold with the overload's cooldown on the lower bar, Alt row
  "Sonar Ping / hold: Reactor Overload"; V glows while the tractor holds. I page / Guidebook (`IronManSuitPage`, from the kit):
  Sonar Ping with its own cooldown / energy (`TAP_LIKE_HOLDS`), the hold-C line, the tractor's "toggle, 30-block reach, scroll 2-30
  blocks" and 10 s cooldown, `mark_4.hud` (`HUD_EXTRA`), lore / passive / tips rewritten.
* **Tests:** `EraOneMk4GameTests` (kit table + energy + old ids gone; land walk / jump modifiers, none flying or in water, swim
  boost; seabed walking runs `travel` -- land gravity in water with the suit, vanilla drag without, a full seabed jump; clear vision,
  Conduit Power, unlimited air, faster water flight, sealed faceplate; Repulsor 12 + shove + hand; Pressure Cannon charge, 22 pierce,
  nothing aside, knockback; Eel Lash 10 + 2 x 6, only two arcs on land, underwater arcs to a mob in water; Discharge 14 within 5, 10
  underwater; Harpoon reels a husk in, a ravager reels you, a block pulls you; Abyssal Crush 30 + falloff + Slowness III + cd,
  underwater drag; Hydro Jets land boost / water dash; Depth Dive 12 within 3; Ink Screen hides you + blinds; Tractor latch, clamp
  2..30, drain, BeamClash report, release + cd, items, squadmates, out-of-range release, held-player grace; Sonar marks + ores;
  hold-C overload x2; the area moves run in batches of their own). `EraOneMk34GameTests` keeps the 22-move name / description check.
* **Films:** `docs/screenshots/v0177/ironman_mk4/` (MP4 + frame sheet each: air blast, Pressure Cannon, Eel Lash on land + underwater,
  Eel Discharge underwater, Harpoon, Abyssal Crush, Tractor Beam, Sonar Ping, seabed walking, first-person clear water, Hydro Jets
  and Ink Screen underwater; harness `scratchpad/IronManMk4Harness.v0177.java.txt` + `scratchpad/v0177/im_mk4_*.js`, removed).

## v0.17.7 -- Mark 4 Hydro round 2 (user)

User: "I was wrong about the eel stuff, basically the hydro armour is supposed to have an eel like electric field that harms
creatures that get close or touch him; replace his eel abilities with an underwater missle that destroys blocks please and another
ability; [harpoon fires untargeted, Z again chooses to reel]; [underwater movement completely changed]; increase pressure cannon
damage to 15 [then: "make pressure cannons damage 22 again"]; increase harpoon damage to 20; increase abyssal crush damage to 60".
Every number is a named constant in `EraOneMk4Moves` (supersedes the G / Shift+G / Z / Shift+Z rows and the movement passives
above).

* **Eel Field (passive, `tickEelField`):** every tick while the full Mk IV is worn, working and not browned out: everything
  `around` allows (never you, squadmates, pets, armour stands; item frames are not living) whose box comes within
  `EEL_FIELD_RADIUS` 2 of the chest (`EEL_FIELD_WATER_RADIUS` 3.5 underwater) takes `EEL_FIELD_DAMAGE` 4 (6 underwater) every
  `EEL_FIELD_INTERVAL_TICKS` 10 on its own clock (`EraOneMk34State.P.eelNext`, entity id -> next tick); a fresh touch (none for 3 s)
  stuns 0.5 s; a beam-18 arc from the chest (at most 6 drawn a pulse), sparks (+ bubbles), `REPULSOR_ZAP` + a fizz; a faint spark
  haze round the suit always. No energy. Every Mk IV wearer gets state (`EraOneMk34State.serverTick`). Gametests switch it off in
  the move tests (`eelFieldForTests`).
* **G Underwater Missile:** `entity.HydroTorpedoEntity` (its own type `iron_man_hydro_torpedo`, a subclass of the suit missile drawn
  by `IronManMissileRenderer`; not saved): `accelerationPower` 0, `MISSILE_WATER_SPEED` 1.8 b/t straight in water with a bubble
  trail, `MISSILE_AIR_SPEED` 1.1 + `MISSILE_AIR_GRAVITY` 0.035 a tick in air, off by itself after 80 ticks. Impact (contact fuse /
  block): 16 to the creature, exactly 8 to everything else whose centre is within 3 (shoved 0.6, 1.1 underwater), then
  `level.explode` power `MISSILE_BLOCK_POWER` 2.5 with `HydroTorpedoEntity.BLAST` (no entity damage / knockback; water never soaks
  it up, liquids are left alone) only when `AbilityHelpers.canGrief()` and `mobGriefing`; underwater the holes with water above /
  beside refill with water (top down). Bubble burst underwater, spray + smoke in air.
* **Shift+G Whirlpool (my design):** picked over a depth charge (overlaps the missile) or a sonic wave (overlaps the cannon): it
  groups mobs for the missile / crush and plays to the suit's water theme. Centre = first creature / block on the aim within 16
  (a block hit is backed 0.5 off its face), else 16 out; outside water it drops to the ground (a water spout). 5 s; everything
  within 5 (7 if it opened in water, 3D underwater) is dragged in (0.3 / 0.45 b/t), swung counter-clockwise (0.3) and lifted a
  little in the middle, bosses x0.2, 3 every 10 ticks. Spiral of bubbles (spray + cloud in air), rings at its foot, bubble columns,
  whirlpool sounds. Pose `MK4_WHIRLPOOL` 205 (was the discharge), missile pose `MK4_MISSILE` 204 (was the eel lash).
* **Z Harpoon:** phases 4 flying / 5 stuck in a creature / 6 stuck in a block / 1-3 reeling. The press fires regardless of a target
  (true = the router pays 10; it is in `skipsEnergyGate` and checks its own cooldown + energy) and flies `HARPOON_SPEED` 2 b/t,
  first step at once; it sticks into the first creature (20 damage) or block; 24 blocks with nothing = it winds back. While stuck:
  the cable is drawn, nothing is pulled, the action bar says "Harpoon attached -- Z: reel in", the HUD Z box glows blue with REEL
  (synced `mark_4/e1mk4_harpoon_state` 1 / 2 / 3). Z again reels (the old reel code). Z while flying pulls it back. Lets go after
  `HARPOON_ATTACH_TICKS` 6 s or past `HARPOON_SNAP_RANGE` 32 or the target dying; the 6 s cooldown starts whenever it is back.
* **Numbers:** Harpoon 20, Abyssal Crush 60 -> 20 at the edge (3:1 kept), Pressure Cannon stays 22 (the user asked for 15 in the
  round, then reverted it).
* **Underwater movement** (full Mk IV in water): `mixin.PlayerHydroNoSwimMixin` (Player.updateSwimming) -- never swimming (no swim
  pose / sprint-swim). `LivingEntityHydroWalkMixin`: the land branch in water as before, gravity x `UNDERWATER_GRAVITY_FACTOR` 0.4
  (wrapping `getGravity` in `travel`), the fall capped at `UNDERWATER_MAX_FALL_SPEED` 0.5 b/t (TAIL), the seabed jump x
  `UNDERWATER_JUMP_MULTIPLIER` 1 (measured ~2.5 blocks). The old +50% sprint-swim modifier is only ever removed now. **Flying
  underwater** (`DirectionalFlight`, the Mk IV in water): `EraOneMk4Moves.waterFlightTune` = the suit's handling at 15 b/s cruise,
  35 sprinting, 55 boosted (the old x1.6 is gone). **Hydro Boost:** `client.ironman.IronManMk4HydroClient` sees two presses of the
  physical sprint key within 7 ticks while sprint-flying underwater and sends `IronManActionPayload.Action.HYDRO_BOOST`;
  `requestWaterBoost` re-checks (full suit, power, flying, sprinting, wet, not browned out / disabled) and sets the synced
  `mark_4/e1mk4_water_boost`; `tickBoost` clears it when the sprint flight underwater stops (sprint off, landed, flight off, out of
  the water, suit off). No time limit, no extra drain (the normal sprint-flight drain). Look: a bubble ring as it kicks in, a thick
  bubble wake, the local FOV kick (x1.15 then x1.07, via `IronManSpaceBoostFovMixin`), HUD "HYDRO BOOST" tag (the boost tag slot).
  The server's move check allows it (2.75 b/t is far under the limit); water resets fall distance.
* **Pages:** lang key by key (eel keys removed; missile / whirlpool names + descriptions; harpoon / crush / special / guide body /
  lore / passive / tips / hud rewritten); the I page / Guidebook / Alt list come from the kit; the harpoon's 6 s cooldown on the
  page via `IronManSuitPage`.
* **Tests:** `EraOneMk4GameTests` -- kit table with the new numbers and the eel ids gone; never swims; seabed with 40% gravity;
  jump height and slow fall measured (`travel`); underwater flight 15 / 35 / 55 measured through `DirectionalFlightModel`; boost
  needs sprint flight and ends with it; Eel Field pulses (4 per 0.5 s within 2, nothing at 4.8, never a squadmate; 6 at 3 blocks
  underwater); missile 16 + 8 splash, blocks break only with mobGriefing, underwater too with the holes refilled; Whirlpool drags /
  spins / 3 per 0.5 s; harpoon misses and winds back with the cooldown after, sticks for 20 and waits, Z reels, 6 s release, a
  ravager reels you; Crush 60.

## v0.17.7 -- Mark 5 Stealth moveset (user-approved)

The Mk V Stealth (`mark_v`) is rebuilt as an infiltrator: weak repulsors, ambush power, quiet everything. Every number is a named
constant in `ability/era1/EraOneMk5Moves`; the kit row is `IronManComicKit` `kit6("mark_v", ...)` (it reads those constants);
running state is `EraOneMk5Stealth` (players by UUID; stunned mobs; darts / jammer fields as positions + dimension keys -- all cleared
by `clearSessionState`, already called from `ServerStateReset`). Key table: `docs/IRONMAN_ERA1_PLAN.md` "Mk V Stealth".

* **Energy (my picks, Mk I scale):** Air 4, Blast 8, Takedown 10, Darts 10, Decoy 15, Phantom 50, Dash 8, Camo 2/s, Scan 10,
  Jammer 20, Smoke 10, Overload 50.
* **Ambush** (`EraOneMk5Stealth.ambushMultiplier`, multiplied in `IronManComicState.outgoingMultiplier` next to the shared overload):
  a suited wearer's hit on a `Mob` whose `getTarget()` is not him (read at `ALLOW_DAMAGE`, before revenge targeting) is x2, once per
  mob id per `AMBUSH_REARM_TICKS` (10 s; my call so the camo cannot make every hit an ambush). `withoutAmbush` switches it off for
  the Takedown (its own x2) and the Phantom Strike.
* **Half detection range:** `mixin.IronManMk5VisibilityMixin` scales `getVisibilityPercent` by `DETECTION_FACTOR` 0.5 for a suited
  wearer looked at by a mob (vanilla's `TargetingConditions` multiplies the range by it). Revenge targeting is untouched.
* **Active Camo:** as before (ambient Invisibility refreshed each tick, armour layers hidden by `HumanoidArmorLayerMixin`), but
  `refusesTarget` now lets a mob within `CAMO_NOTICE_RANGE` 2 take the wearer, and the 5-tick shake keeps those. **What breaks it**
  (`breakCamo`, 5 s, then it comes back while still on): the Repulsor Blast, the end of a Phantom Strike, Reactor Overload, and a hit
  taken of `CAMO_BIG_HIT` 6+ (`AFTER_DAMAGE`). Everything else -- Air Repulsor, Takedown, Darts, Decoy, Dash, Scan, Jammer, Smoke,
  plain melee -- keeps it (the old "any hit given or taken" rule is gone). Synced `mark_v/e1mk5_camo_on` = `Long.MAX_VALUE` lights
  the HUD X box (cyan wash + CAMO tag).
* **Air Repulsor:** a hit-scan along `EraOneMk34Access.along` (no beam broadcast), `RepulsorArm.pick` hand (alternating); FX are clear ripple rings
  drawn only in the translucent pass (`IronManMk5Visuals`, no additive glow) + a few pale dust motes; breeze shot sound, quiet.
* **Repulsor Blast:** `EraOneMk34Access.beam` with `BEAM_REPULSOR` + `IronManSounds.REPULSOR_BLAST` (the user's clip).
* **Silent Takedown:** target within 3.5 (lock / crosshair, else a 35-degree cone); `behind` (> ~105 degrees off the body facing) or
  `unaware` = 28; behind also `freeze` 40 ticks (the old sleeper's no-AI / no-target hold, `IronManMk5MobMixin`), never bosses.
* **Silenced Darts:** no entity type -- virtual darts stepped in `EraOneMk5Stealth.tickDarts` (2.5 b/t, block clip, first harmable
  thing within 0.3 of the segment, a faint dust trail, quiet arrow-hit tick). `hurtBurst` ignores i-frames so all three land.
* **Holo Decoy:** `IronManHoloDecoyEntity.spawnWalking` -- the Mk II entity with a synced `STYLE` (`STYLE_STEALTH`) and a server-side
  walk (`move(SELF, dir x 0.05)` each tick, facing the walk); `IronManHoloDecoyRenderer` draws style 1 with the Mk V suit skin
  (`textures/armor/mark_v.png`, wide model) keeping its own shading with a cyan cast + a faint shimmering shell; cyan particles.
  One stealth decoy per wearer (a new one vanishes the old). The Mk II's gold decoy is unchanged.
* **Phantom Strike:** `phantomTargets` = live marks within 40 (else hostile mobs within 16), nearest 5. `startPhantom` stores home +
  rotation; each step `besideSpot` tries behind, the diagonals, the sides, then the front (`fit` = no block collision, nudged up to
  1 block) -- none fits = skipped; teleport facing the target, 20 via `withoutAmbush`, dust afterimage + reverse portal. Last hit ->
  home `PHANTOM_RETURN_TICKS` later (if the body still fits there), invisibility dropped, `breakCamo`. Nothing to strike = refused.
* **Shadow Dash:** destination = furthest fitting spot along the aim (grounded: never downward), covered by server teleports over
  `DASH_TICKS` 4 (mobs never collide with players for `noCollision`, nothing is hit or pushed). Iron Man armour already takes no fall damage.
* **Surveillance Scan:** `privateMark` all mobs 8 s + the 5 nearest `HeroTargets.isHostile` 15 s; marks are entity UUIDs in the state;
  every 10 ticks a small red dust chevron over each, sent with `sendParticles(player, ...)` to the wearer alone; synced
  `mark_v/e1mk5_marks` = live count for the HUD V box tag ("x3"). The sweep ring is the wearer's only (server particles + client ring).
* **Signal Jammer:** a field at the cast spot. Every tick: hostile (`Enemy`), non-boss mobs inside lose their target / brain
  ATTACK_TARGET; `refusesTarget` refuses any target for them, and refuses the owner / squadmates standing inside for any hostile;
  projectiles owned by a non-boss `Mob` inside are discarded with a fizzle. Bosses: only their target is cleared once when it goes up
  (the shared threat table may re-pick); they are never jammed and their shots never fizzle. Static particle shell, beacon hum.
* **C key:** `e1mk5_smoke_pellet` HOLD, no kit cd / energy, in `IronManComicMoves.skipsEnergyGate`; `smokeOrOverload` / `cHoldTick`
  (ticked by `EraOneMk5Stealth`) -- tap = `EraOneMk1Smoke.spawn` r 3 for 5 s (hidden inside: `IronManSmokeMobMixin`), hold 1 s =
  `EraOneMk1Moves.reactorOverload` + `breakCamo`. HUD: the C cell fills over the hold, the overload cd on its lower bar, Alt row
  "Smoke Pellet / hold: Reactor Overload". Shift+C (eject) unchanged.
* **Poses** `IronManAbilityFx.MK5_*` 240-253 (`isMkFivePose`): client `IronManMk5Pose` (third person), `IronManMk5FirstPerson` +
  `mixin.ItemInHandRendererIronManMk5Mixin` (empty main hand, not while invisible -- the camo's faint arm stays the gauntlet layer's),
  `IronManMk5Visuals` (ripples, dash streak, camo sweep, decoy shimmer, private scan ring, jammer static, Blast muzzle ring; a
  camouflaged wearer's FX at a third for others); the overload charge draws like the Mk I's.
* **I page / Guidebook** (`IronManSuitPage`, built from the kit): the hold-C overload line, the pellet's own cd / energy, `TAP_LIKE_HOLDS`;
  passive / HUD / tips rewritten.
* **Removed:** Silenced Dart, Sleeper Dart, Shadow Strike, Light-Bend Blink, EMP, Radar, Thermal Vision, Silent Running (kit rows,
  handlers, lang, the EMP / sleep freeze modes).
* **Tests:** `EraOneMk5GameTests` (kit + energy + removed ids, ambush x2 only on unaware and only once, half detection via
  `TargetingConditions`, Air Repulsor 6 keeps camo / Repulsor Blast 8 breaks it, Takedown 14 / 28 behind + stun / 28 unaware no
  stun, Darts 3 x 4 + Slowness II + Weakness, decoy pulls aggro and walks while you stay put, Phantom Strike 20 to the 5 marked of 7
  and home (own batch: the Scan's 40 blocks reach neighbouring tests), Shadow Dash through a mob keeping camo, camo drain / 2-block
  notice / small vs big hit / overload breaks / dry ends, Jammer clears + refuses targets and fizzles a skeleton's arrow, Smoke Pellet
  hides + hold-C overload with separate cooldowns). Vindicators (0 armour) so the numbers are exact.

### Mark 5 cloak/suitcase (v0.17.7, user)

* **Numbers:** Repulsor Blast cooldown 3 s -> **1 s** (`BLAST_COOLDOWN_TICKS` 20), Silent Takedown 14 -> **15** (30 from behind /
  unaware), Silenced Darts 4 -> **8 a dart** (the user wrote "increase dart cooldown to 8 damage each dart": read as damage; the
  8 s cooldown is unchanged).
* **Red Repulsor Blast:** its own beam kind `EraOneMk5Moves.BEAM_RED_REPULSOR` (22) -- `IronManAbilityVisuals.drawBeam` red bolt
  (0xFF2A1E glow, pink-red core, red flare ring), red dust sparks in `IronManBeamClient`, red server muzzle dust, a red muzzle ring +
  palm flare in `IronManMk5Visuals`, and the Mk V's first-person palm glow is red (`IronManFirstPersonGauntlets`, a big red flare on
  the firing palm for 6 ticks). Third-person palm glow is the shared glowmask (eyes / reactor / palms together), left as it is.
* **Shift + hold C = a two-option picker** (v0.18.11: this moved to **H** -- see "The H key" at the end) (`client/ironman/IronManMk5CPicker`, steering via `mixin.IronManMk5PickerMouseMixin`):
  hold `EraOneMk5Cloak.PICK_HOLD_TICKS` (10, 0.5 s; the C cell fills, tag PICK), mouse left = Suitcase, right = Cloak, release C or
  click to pick (centre = nothing). Text is wrapped to the boxes with `Font.split`. The choice goes up as
  `IronManActionPayload.MK5_SUITCASE / MK5_CLOAK / MK5_DECLOAK`; `EraOneMk5Cloak.choose` re-checks (Mk V worn, alive, not
  suiting up / folding / unfolding). `EraOneEject.key` ignores a Mk V Shift+C press, so the old 3 s eject never starts on the Mk V
  (`EraOneMk5Cloak.ownsShiftC`). Plain C / hold C (Smoke Pellet / Reactor Overload) are untouched -- the router only sends
  Shift+C to the eject path.
* **Suitcase** = the Mk III's fold, not a fork: `mark_v` is in `EraOneAttache.ATTACHE_FOLD`, the pick calls `beginFold` (3 s fold
  animation, the case into the hand), right-click the case unfolds it the same way. The only Mk V-specific line is the "Mk V
  online" message at the end of the unfold.
* **Cloak:** synced, non-persistent attachments `IRON_MAN_MK5_CLOAKED` (all viewers) and `IRON_MAN_MK5_CLOAK_TAKEN` (wearer, HUD).
  Not drawn while cloaked: the armour layer (`HumanoidArmorLayerMixin`, so the glow layer goes too), the first-person gauntlet
  (`PlayerRendererHandMixin`), battle-damage sparks; `IronManSkinOverlay.bare` returns true so the hat / jacket / sleeve / trouser
  layers show. HUD: only a `CLOAKED x / 20` chip and the key column (no visor, telemetry, paper doll, scanner). Still worn = still
  protects; keys still work and do not decloak. **Breaks** at `BREAK_DAMAGE` **20** damage taken -- each hit's full size, summed, counted
  in `IronManDamage.onAllowDamage` before the suit soaks its share (`EraOneMk5Cloak.onIncoming`; hits inside the hurt cooldown and
  things the suit is immune to, like falls, don't count; `AFTER_DAMAGE` would only see the 85% reissue and nothing for a fully
  soaked hit), then `RECLOAK_COOLDOWN_TICKS` 10 s before it can go up again (cooldown key
  `mark_v/e1mk5_cloak`). Shift + hold C while cloaked decloaks at once (no picker, no wait). Ends quietly if the Mk V comes off, is
  disabled, or folds. Reveal FX: server shimmer dust / sparks / reverse portal + mirror-move and chime sounds, and the client
  `IronManMk5CloakClient` draws a refracting band sweeping down the body (cloak) or up it (decloak) when the synced flag flips.
  Flight jets are not hidden by the cloak (flight code is owned elsewhere).
* **Tests** (`EraOneMk5GameTests`): kit numbers updated, `repulsorBlastIsRedWithAOneSecondCooldown`,
  `shiftCOnTheMkVNeverStartsTheEject`, `cloakHidesTheSuitButKeepsItOnAndDecloaksByHand`, `cloakFailsAtTwentyDamageTaken`,
  `cloakCountsFullHitsThroughTheDamageHook`, `cloakEndsWhenTheMkVComesOff`, `suitcaseFoldsTheMkVIntoTheAttacheCase`. Films:
  `docs/screenshots/v0177/ironman_mk5_cloak/` (harness `scratchpad/IronManMk5CloakHarness.v0177.java.txt`,
  `scratchpad/v0177/im_mk5_cloak_harness.js` / `im_mk5_cloak_films.js`). The suitcase fold draws the Mk III's red-gold case prop
  (the same item).
## v0.17.7 -- Mark 3 flight (animations, thrusters, reactive repulsors)

User: "Improve the flying animations for the mark 3 armour, make it look cool and immersive similar to how shazams feels, also make
the vfx for the flight look better please, make the repulsor beams reactive to how the player flies". Look only: speeds, drain and
the kit are unchanged. User follow-up: "dont give it the same flying animations as shazam i just said i wanted the same immersive feel, players arms should be down next to them when doing repulsor flight" -- so the arms stay DOWN at the sides in every state (only small angle changes), nothing is raised forward, in third or first person. (Superseded: every suit flies with this model since "Mark 3 flight for every suit" below.) Mk III (`mark_iii`) only -- every other suit keeps the v0.14.21 / v0.16.7 flight look; the switch is
`Mk3FlightLook.appliesTo(suitId)` (a suit opting in would get this model in its own `IronManFlightLook` colour / style).

**Where.** Pure numbers in common `ironman/Mk3FlightLook` (lean, bank, camera roll, pose envelopes, per-nozzle thrust; gametest
`EraOneMk3GameTests.mk3FlightLookReactsToMotion`). Per-player client state in `client/ironman/IronManMk3Flight` (ticked from
`IronManFlightPose.tick`, keyed by UUID, trimmed to the players present and cleared with `IronManFlightPose.clear`). Everything is
derived from state every client has for every flier (synced `IRON_MAN_FLYING`, worn boots, sprint flag, yaw / pitch, interpolated
position, the synced `TonyStarkState` Jet Boost timer), so other players see the same flight.

**Body.** A continuous model instead of `IronManFlightPose`'s four tiers: body-frame velocity (forward / right / up, eased 0.35/t),
acceleration (eased 0.25/t, a 0.08 b/t change = full) and yaw rate drive eased pose weights (hover, sprint, brake, flare, launch,
boost). The lean goes in through `IronManFlightPose.bootsLean` (so `FlightPoseHelper.lean`, the head levelling, the cape and the
jet positions all follow it; `FlightPoseHelper` drives no tier lean for a Mk III flier), the bank through `bootsRoll` (applied
before the lean by `PlayerRendererMixin`, mirrored by the nozzle chain), the hover bob through `bootsBob` (now also in the nozzle
chain). While Mk III-flying the body follows the look (`LivingEntityRepulsorFlightMixin`, as the Repulsor Boots), so a strafe is a
banked slide rather than a crabwise twist.

| State | Body | Arms | Legs |
|---|---|---|---|
| hover | upright, slow bob (0.045), leans up to 9 deg with a drift | down, a little out and back, palms to the ground; drifting / pushing forward swings them back, climbing tucks them straight down, sinking flares them | slightly apart, slow sway |
| cruise | 22-38 deg with speed, +-path pitch | swept back along the body, palms aft | trailing |
| sprint | flat (88 deg) along the path: a dive tips him past 90, a climb stands him up (12..168) | tucked back at the sides, palms aft, fine wind flutter | together, flutter |
| turn / slide | banks with the yaw rate (full at 9 deg/tick) and the slide: up to 16 deg hovering, 48 flat out | outer arm flares out (its palm pushing), inner tucks in | outer leg out a touch |
| take-off launch (first 12 ticks) | snapped upright | driven straight down, palms down | locked together (no knee tuck -- the v0.15.1 user note still stands) |
| brake (slowing hard / flying backward) | thrown back to -22 deg | still low at the sides, swung a little forward so the palms tilt forward | swung forward |
| landing flare (sinking within 3.2 of the ground) | stood up (-12 deg) | down and out, palms pushing at the ground | forward, apart |

The shared superhero landing (`IronManFlightPose.applyLanding`) still plays on a hard touch-down; the Mk III lean snaps upright
for it like the tier lean. Ability poses still override the flight arms while they play.

**Reactive repulsors** (`Mk3FlightLook.thrust`, eased 0.3/t per nozzle, read by `IronManMk3Flight.thrust`): 1 = an ordinary jet,
0.18..2.2. Boots and palms both steady hovering (palms 0.85, the stabilisers), with a small idle trim flicker and the odd micro-burst;
accelerating forward both grow (the palms now point back with the swept arms); braking the palms blaze (x2) and the boots back off;
turning / strafing the outer hand burns up to 45% harder and the inner one backs off (boots 22%); climbing everything harder,
sinking softer; the launch, the landing flare and the X Jet Boost are full blast. The jets point wherever the posed limbs point (the
nozzles are rederived from `IronManFlightPose.targets`, which now returns the Mk III limbs), so direction and strength come out of
the same motion.

**Thrusters** (round 4: every particle in this paragraph -- puffs, heat-haze puffs, contrail / vortices, burst vapour, ground
wash, water wake -- was removed; the drawn jets, glows, shimmer, shock diamonds, trail ribbons and rings stay; see "Iron Man round
4") (`IronManFlightFxClient.emitMk3` / `renderMk3Jets`, Mk III only, its own suit colour): per nozzle a white-hot core
(longer with thrust) in a two-layer tinted flame cone whose length and brightness follow the thrust and stretch with speed, a
wobbling heat-shimmer sheath, shock diamonds strung along a jet burning past 1.1, a nozzle glow that swells with thrust; a light
trail ribbon along the last 12 ticks of each boot's (and, fast, each palm's) real positions -- it curves through turns and
stretches with speed; heat-haze puffs off hard-burning boots; a faint vapour contrail off the boots (and wingtip vortices off the
hands flat out) above 0.85 b/t. Bursts: the take-off ring (shared), the sprint
boost (shared) and the X Jet Boost (sprint burst + a wide white and a tight tinted ring + vapour flung out). The ground wash
scales with the average thrust (a launch / flare blasts the ground, a light hover barely stirs it); skimming water above 0.35 b/t
throws a wake to both sides. LOD: past 40 blocks particles every other tick at half count and no contrail / haze; past 64 no
trail ribbons or shimmer; vanilla's particle setting still thins the puffs.

**First person** (`ItemInHandRendererIronManMk3Mixin` -> `IronManMk3Flight.firstPerson`, main hand empty, a move still wins):
no hands thrust out in front -- only the gauntlet tips (with their palm glow) low in the two bottom corners (the off hand rises in
as the flight blends in): hovering a slow trim, flat out swept back and down further, braking tilted a touch (still low), the
launch drives them down out of view, turning the outer hand pushes out. (A fists-forward variant was filmed first and dropped on
the user's correction.) The body pose skips the arms in the first-person hand pass (`IronManFlightPose
.firstPersonHand`). Camera: a gentle roll with the bank (18%, at most 6 deg; first person only; off with the flight menu's camera
roll setting, `FlightSettings.cameraRoll`, via `PhysicsFlight.cameraRoll`), and an FOV kick when the X Jet Boost fires (x1.14 for
5 ticks, x1.07 while it runs; `IronManSpaceBoostFovMixin`).

Films: `docs/screenshots/v0177/ironman_mk3_flight/` (harness `scratchpad/IronManMk3FlightHarness.v0177.java.txt`, installer /
encoder `scratchpad/v0177/im_mk3_flight_*.js`).

## v0.17.7 -- Iron Man round 4 (no flight particles, Mk I rocket breaks blocks, Mk III unfold text, oil spray rework)

User: "Iron Man: remove the particle effects from the repulsor flights please / mark 1: make the rocket destroy blocks / Mark 3:
remove the unfolding percentage please; make the oil spray power better, when player sprint flies and sprays oil the trail it
makes isn't connected, please fix that; the oil also has disconnects in it, please fix that" (with a screenshot of the round 3
oil: overlapping dark discs with gaps between them and bright green / purple / orange bands across them).

* **Repulsor flight particles off, every suit** (`client.IronManFlightFxClient`): removed the thrust / white-hot core puffs out of
  every nozzle, the exhaust trail puffs, the Mk I rocket boots' flames / smoke / sparks / end rods, the Mk III's reactive puffs,
  heat-haze puffs, vapour contrail and wingtip vortices (`emitJets`, `emitRocket`, `emitMk3` gone), the supersonic vapour cone
  (`vapourCone`), the cloud bursts of the supersonic boom / Mk VIII Flight Boost, the take-off ignition puffs and its dust / block
  ring, the sprint boost burst puffs, the Mk III Jet Boost's flung vapour, the hover ground wash (dust puffs, block bits, water
  spray / sparks, the Mk III water wake), water-jet bubbles and the carried Thruster Pack's puffs (`packPuffs`). **Kept** (drawn
  geometry, not particles): the jet cones / cores / nozzle glows (`renderJets`, `renderRocket`, `renderPack`), the Mk III flame
  cones, shimmer sheath, shock diamonds and light-trail ribbons (`renderMk3Jets`; the trail history is still recorded each tick by
  `recordMk3Trail`), the ignition flashes, every shock ring (take-off, boost, Jet Boost, sonic booms, the faint hover ripple) and
  all the sounds. Not flight, so unchanged: the landing impact / fall touchdown dust (`landingImpact`, `fallTouchdown`, the
  server's `IronManLandingSlam`) and every ability's own FX (Mk II Boot Jets, Hover Strike, repulsor blasts ...).
  `IronManThrusterParticleClient` / the two particle types stay registered (unused by flight now). Also off: vanilla's sprint
  block-crack particles, which fire from the block under a sprinting player even off the ground (skimming the floor in sprint
  flight kicked up dirt) -- `mixin.IronManFlightSprintParticleMixin` returns false from `Entity.canSpawnSprintParticle` while the
  synced `IRON_MAN_FLYING` flag is up.
* **Mk I Arm Rocket breaks blocks** (`IronManMissileEntity.exactDetonate` -> `breakBlocksExactly`): after the exact 16 / 8, a
  vanilla explosion at the impact, power `EXACT_BLOCK_POWER` 2.2 (TNT 4, creeper 3), `ExplosionInteraction.MOB` (blocks drop
  like any mob blast), damage calculator `BlocksOnly`: no entity damage, no knockback (items lying there survive), blocks under
  the server's spawn protection kept for a player who could not build there. Skipped entirely when `AbilityHelpers.canGrief()`
  (`HeroConfig.abilityTerrainDamage`) is off or the `mobGriefing` gamerule is off. The damage numbers are unchanged.
* **Mk III unfold:** the "Unfolding... x%" action-bar readout is gone (`EraOneAttache` unfold step, lang
  `message.projecthero.ironman.e1mk3.unfolding` removed). The fold never had one (its hold Gauge stays); "Mk III online" /
  "Unfold stopped" stay.
* **Oil spray, stronger** (`EraOneMk3Moves`, shared geometry in common `ironman.Mk3OilSpray`): lands up to `OIL_SPRAY_AHEAD_MAX` 7
  ahead (was 5), measured from your real height above the ground (so it lands where you look while flying low), ground looked for
  `OIL_MAX_DROP` 12 down (was 8); a squirt every `OIL_SPRAY_EVERY_TICKS` 2 (was 4); new puddles `OIL_PATCH_RADIUS` 2.25, growing
  `OIL_PATCH_GROW` 0.25 a squirt (was 0.1) to 3. Reserve unchanged (100, -5/s, +3/s).
* **Connected trail** (`squirt`): each squirt oils the whole path from the last squirt's landing (`P.oilLastLand`), a puddle every
  `OIL_TRAIL_SPACING` 1 block (`Mk3OilSpray.trail`), each on the ground under its point; a jump over `OIL_TRAIL_MAX_GAP` 16, a
  pause over `OIL_TRAIL_MAX_TICKS` 6, a fresh press or no floor under the stream starts a new strip. A squirt within
  `OIL_MERGE_DISTANCE` 0.75 of one of your puddle centres grows that puddle instead. `OIL_MAX_PUDDLES` 192 per wearer (was 32);
  `IronManOilPayload.MAX` 384 (nearest first over it). Server particles trimmed for strips: no sheen dust, burning puddles throw a
  few flames every 4 ticks (staggered by id), one fire crackle and one ignite sound a tick at most, a lighter ignite burst, 4 smoke
  puffs when one dries. Fire still runs along touching puddles (so a lit strip burns end to end).
* **One continuous oil surface** (`client.ironman.IronManOilRenderer`, rewritten): puddles at the same ground height share a 1/3
  block grid; each adds `exp(4 x (edge - distance))` into the grid points it reaches (its edge: the real radius with a slight
  per-id wobble, mean = radius, plus a fixed world-space wobble); the field is `ln(sum) / 4` -- a smooth union -- and the cover a
  0.4-block soft edge round field 0. So overlaps melt into one blob: no seams, no double darkening, one consistent soft irregular
  edge. Grid points without floor exactly at that height (a ledge, a step face, inside a block; all four touching blocks must
  agree) are dropped, so oil never hangs in the air. Rebuilt only when the puddle list changes (else only the expiries are
  pushed) or every 2 s (light); each frame just recolours it. **Look:** dark glossy black-brown (near black and more opaque
  inside, thinner and browner at the rim), a faint smooth thin-film rainbow (low alpha, mostly at the thin edges, hue drifting
  with world position, view angle and time), a Fresnel sky reflection at grazing angles and a small sun / moon highlight, all
  scaled by the light. Burning: scorched redder under a flickering additive glow, flames / smoke / lava spread over the burning
  grid points (capped 40 a tick). The last second fades. The old three rainbow bands and sliding glint are gone.
* **Spray stream** (same renderer): every player in the synced `MK3_OIL_SLICK` pose gets a thin dark curved stream (a quadratic
  curve from the palm nozzle -- the server's palm point -- along the look to `Mk3OilSpray.landing`, the same spot the server
  oils), droplets running down it and fanning out toward the ground, and drops hopping at the landing. **Ghosts:** the server's
  puddles reach a client a few ticks late (several blocks at sprint-flight speed), so every client also lays short-lived (16
  ticks) discs of the new-puddle size along each stream's landing path itself (`tickGhosts`, same `Mk3OilSpray` maths), merged into
  the same surface -- the slick starts right where the stream hits. Drawn geometry; the
  server now sends only one splatter particle every 2 ticks at the landing (the old 9-a-tick particle stream is gone).
* **Tests:** `EraOneMk12GameTests.mkOneArmRocketBreaksBlocksWithMobGriefing` / `mkOneArmRocketKeepsBlocksWithoutMobGriefing` (own
  batches; a dirt wall, the gamerule restored), `EraOneMk3GameTests.oilTrailStaysConnectedAtSprintFlightSpeed` (squirts 3.2
  apart -> puddles <= 1.5 apart, all on the floor, every point of the path inside a puddle), `attacheUnfoldShowsNoPercentage`;
  the spray test aims 22 degrees down (the 7-block reach would land past its floor).
* Films: `docs/screenshots/v0177/ironman_round4/` (harness `scratchpad/IronManRound4Harness.v0177.java.txt`, built from the round 3
  one by `scratchpad/v0177/im_round4_harness.js build` with `im_round4_plan.java.txt`; encoder `im_round4_films.js`).

## v0.17.7 -- Mark 6 (Mk VI Suitcase) moveset (user-approved)

The "Mark 6" is the Mk VI Suitcase (`mark_2`, an Era II suit with the briefcase portable form). User: an upgraded Mk III -- no
cooldowns on the main weapons (energy instead), better flight; "change the flight boost to double tap ctrl please while sprinting
similar to the mark 4 armour please". Every number is a named constant in `ability/era1/EraTwoMk6Moves` (registered through
`IronManEraOne`, so the router dispatches it like the Era I kits); the kit row is `IronManComicKit` `kit6("mark_2", ...)`; running
state is the class's own UUID map (`ServerStateReset`, logout).

| Key | Move (id) | Numbers | Energy | Icon |
|---|---|---|---|---|
| R | Repulsor Blast (`e2mk6_repulsor`) | 14 to the first thing (40 blocks), alternating hands (`RepulsorArm`); NO cooldown -- a 3-tick fire-rate floor (`REPULSOR_MIN_INTERVAL_TICKS`, ~6.7 a second) against macro spam | 6 a shot | glowstone dust |
| Shift+R | Charged Repulsor Blast (`e2mk6_charged_repulsor`, HOLD) | 1 s charge -> 28 from BOTH palms (Mk II palms), pierces 2; early release x0.5..1, a 3 s hold fires itself; cd 3 s (from the press) | 20 | glowstone |
| G | Wrist Lasers (`e2mk6_wrist_lasers`, HOLD) | twin thin red lasers from both wrists along the aim (28 blocks), sweepable: 6 to everything on the line every 0.25 s while held; NO cooldown; `BeamClash.report` every live tick (no damage while locked); beam kind 22 (hidden in a clash) | 4 / s | redstone |
| Shift+G | Laser Slice (`e2mk6_laser_slice`) | 18 to everything within 6 in the 120-degree arc in front (level, within 2.5 up/down), knocked out; drawn laser arcs; cd 6 s | 15 | shears |
| Z | Unibeam (`e2mk6_unibeam`, HOLD) | the chest beam (32 blocks, width 1, pierces): 14 every 0.25 s for as long as it is held / the reactor lasts; NO cooldown; BeamClash (beam kind 16, the Mk III's) | 10 / s | beacon |
| Shift+Z | Repulsor Overcharge (`e2mk6_overcharge`, ULTIMATE) | 40 to everything within 8, thrown 1.8; then 6 s of x2 on every hit you deal (synced `e2mk6_overcharge_until`: HUD timer, reactor / eyes glow); cd 90 s | 50 | end crystal |
| X | Jet Boost (`e2mk6_jet_boost`) | not flying: `ballisticLaunch` 10 blocks along the aim (grounded: never down); flying: a 1.6 kick + 1 s at x1.5 flight speed (`e2mk6_jet_kick`); cd 2 s | 8 | firework rocket |
| Shift+X | Barrel Roll Dodge (`e2mk6_barrel_roll`) | air: thrown sideways 1.4 b/t (forward motion x0.6 kept); ground: a 1.0 sidestep + 0.2 hop; sides alternate (the strafe key wins when the server knows it); 0.3 s of i-frames (`ALLOW_DAMAGE` cancels everything but the bypasses); cd 3 s | 8 | feather |
| V | Mini Rockets (`e2mk6_mini_rockets`) | 4 shoulder rockets x 8 (exact blast, no splash, no terrain, through the hurt cooldown), each locked to a target round-robin: Targeting marks first (nearest the crosshair), then hostiles in a 25-degree cone within 32, then the lock; none = straight; NO cooldown -- a 10-tick volley floor | 12 a volley | firework star |
| Shift+V | Targeting System (`e2mk6_targeting`) | every hostile within 32 marked 8 s (private outlines, `IronManComicMarkPayload`); rockets and repulsor shots (R and the charged) home onto a mark within 20 degrees of the crosshair; synced count `e2mk6_marks`; cd 12 s | 10 | spyglass |
| C | Turbo Ram (`e2mk6_turbo_ram`, HOLD, kit cd 0) | tap: 12 blocks in the air / 8 on the ground at 1.6 b/t (the Mk III's 10 / 6 at 1.25): 18 to everything on the path once, knocked aside; own cd 5 s | 15 | iron chestplate |
| hold C | Reactor Overload (`e2mk6_reactor_overload` cooldown key) | held 1 s: the shared x2 next hit (`EraOneMk1Moves.reactorOverload`); own cd 20 s | 50 | -- |
| Shift+C | the briefcase fold (hold 1.5 s) | unchanged (`PortableDeploy`) | -- | -- |

* **Passives:** flight 25 b/s cruise / 40 sprinting (the Mk III's 20 / 32 +25%), acceleration 0.11 (Mk III 0.08: quicker take-off,
  tighter turns); reactor 1400, +6 a second (was 2.5) to feed the no-cooldown weapons; melee 8 (MeleeBonus); absorbs 30%.
* **Flight Boost:** two presses of the physical sprint key (Left Ctrl) within 7 ticks while the Mk VI sprint-flies
  (`client.ironman.IronManMk6Client`, the Mk IV Hydro Boost's gesture) send `IronManActionPayload.MK6_FLIGHT_BOOST`; the server
  re-checks (worn, flying, sprinting, powered) and sets `mark_2/e2mk6_flight_boost` = MAX. `DirectionalFlight` multiplies the sprint
  flight by x1.6 (`flightSpeedMultiplier`) = **64 b/s**; no time limit; it drains 10 a second instead of the sprint flight's 4
  (`IronManEnergy.flightDrainTick`); it ends the tick sprint-flight stops (sprint let go, landed, flight off, suit down). Look: an FOV
  kick (x1.18 then x1.09, `IronManSpaceBoostFovMixin`), long drawn flame jets off the boots and palms and a fading ribbon trail (no
  particles), the HUD "BOOST" tag under the crosshair. It also feeds the shared flight look's boost weight.
* **Overcharge vs Reactor Overload (my call):** they do not multiply -- x2 is the cap. While overcharged the armed overload is not
  spent; it waits for the first hit after the window (`IronManComicState.outgoingMultiplier`).
* **HUD:** BOOST tag; an "Overcharge (s)" Meter in the bottom-right column and "x2" on the Z box while it runs; the G box glows red
  while the Wrist Lasers fire, the Z box blue while the Unibeam does; the V box shows the live mark count; the C box fills over the
  hold, the overload's cooldown on its lower bar; Alt row "Turbo Ram / hold: Reactor Overload".
* **I page / Guidebook** (`IronManSuitPage`, built from the kit): "no cooldown, 6 energy, up to 6.7 a second" for R (and "up to 2
  a second" for the rockets), "hold, 6 damage, no cooldown, 4 energy/s" for the lasers, "1 s charge, pierces 2" on the charged
  shot; the hold-C overload line; `TAP_LIKE_HOLDS` has the ram; `mark_2` in `HUD_EXTRA`; lore / passive / hud / tips rewritten.
* **Poses** (`IronManAbilityFx.MK6_*` 260-274, `isMkSixPose`; client `IronManMk6Pose` via `IronManAbilityPose`, FX `IronManMk6Visuals`
  via `IronManAbilityVisuals`, first person `IronManMk6FirstPerson` + `mixin.ItemInHandRendererIronManMk6Mixin`): palm snap either hand,
  two-palm charge / blast, both forearms levelled for the lasers, the full-turn Laser Slice spin, chest-out Unibeam, the Overcharge
  clench-and-fling (ground shock rings to 8), thrusters-back Jet Boost, the tucked Barrel Roll (spiral), squared-shoulder rockets,
  fingers-to-temple Targeting (sweep ring, own view), shoulder ram, overload charge (the Mk I rings). The user's repulsor sound for R.
* **Removed** (kit rows, handlers, lang): the shared repulsor slot (tap / hold charged), Dash, Tractor Beam, Pressor Blast, Flares,
  Supersonic Boost, the round Unibeam, Unibeam Flash, Wrist Laser (tap), JARVIS Scan, Mob Highlight. Old cooldown keys expire; a stale
  binding resolves by slot to the new move.
* **Tests:** `IronManMk6SuitcaseGameTests` (kit table + numbers, R 14 no cooldown + floor + drains, refusals on an empty / short
  reactor, charged 28 pierces 2, Wrist Lasers 6 / 0.25 s + drain + BeamClash, Laser Slice 18 in the arc only, Unibeam 14 / 0.25 s +
  BeamClash + no time limit, Overcharge 40 + x2 (not x4, the overload kept armed) + the window closing, Jet Boost + flying kick,
  Barrel Roll i-frames, Targeting marks + rockets 4 x 8 homing onto the marks + the volley floor, Turbo Ram 18, hold-C overload,
  faster than the Mk III, the boost at 64 b/s ending with sprint flight and draining 10/s). `IronManEraTwoEnergyGameTests`,
  `IronManComicV0161GameTests`, `IronManV01511GameTests`, `SpeedsV01515GameTests` updated for the new kit / speeds.
* **Films:** `docs/screenshots/v0177/ironman_mk6/` (MP4 + frame sheet per move, the Flight Boost and a first-person clip; harness
  `scratchpad/IronManMk6Harness.v0177.java.txt`, built by `scratchpad/v0177/im_mk6_harness.js build` from the all-suits flight harness +
  `im_mk6_plan.java.txt`; encoder `im_mk6_films.js`). Rockets launch toward their own target (close marks are not overshot).

## v0.17.7 -- Mark 3 flight for every suit

User: "Give the mark 3s improved flight to every iron man armour please". Every suit now flies with the Mk III flight model of
"Mark 3 flight" above (arms down at the sides in every state, the continuous hover / cruise / sprint / bank / climb-dive / launch /
brake / landing-flare poses, smooth blending, the reactive per-thruster strengths, the drawn thrusters and light trails, the
first-person palm glow low in the corners, the gentle bank camera roll behind the flight menu's camera-roll setting, an FOV kick on
boosts), each suit in its OWN thruster style and colour (`IronManFlightLook.style` / `thrustColour` / `jetScale`). Look only:
no speed, drain, key or ability changed. Still no flight particles (round 4); the Mk IV Hydro Boost's bubble wake stays.

**The switch.** `Mk3FlightLook.appliesTo(suitId)` is true for every suit (null = bare Repulsor Boots, which keep their own v0.15.9
pose); `wears` / `flying` cover any suit's boots, so `FlightPoseHelper` drives no tier lean for any suit flier and
`LivingEntityRepulsorFlightMixin` turns every suit flier's body with the look. `IronManFlightPose.targets` hands every non-boots
flier to `IronManMk3Flight.targets` (the old four tiers are only a fallback before a state exists).

**Per-suit tuning** (`Mk3FlightLook.tuning(suitId)` -> `Tuning(cruise, sprint, sprintPose, lean, bank, limbs)`):

| Suit | cruise / sprint (b/t) the poses are normalised to | sprint pose | lean / bank / limbs |
|---|---|---|---|
| Mk III `mark_iii` | 1.0 / 1.6 (its own numbers, unchanged) | yes | 1 / 1 / 1 |
| Every other flying suit (`mark_2` Mk VI, `mark_4` Mk IV, `mark_v` Mk V, `mark_6` Mk VII, `mark_vii` Mk VIII, `mark_9` Mk IX) | its own `flightSpeeds` / 20 (e.g. Mk VIII 1.2 / 2.2) | its `sprintFlight()` | 1 / 1 / 1 |
| Hulkbuster `mark_8` | 0.75 / 1.25 (15 / 25 b/s since the arms fix below; was 0.5 / 0.5) | no | 0.5 / 0.55 / 0.6 |
| Mk I `mark_1` (rocket hops) | 0.4 / 0.8 | no | 0.6 / 0.7 / 1 |
| Mk II `mark_1_v2` (boot-jet glide) | 0.6 / 0.9 | no (a fast dive out of a glide still lies him out) | 1 / 0.9 / 1 |

**Boosts** drive the boost weight (full blast, flat out) for whichever suit has them: the Mk III X Jet Boost
(`EraOneMk3Moves.flightBoostMultiplier`), the supersonic boost (`IronManFlares.boosting`), the supersonic burst
(`TonyStarkState.supersonicUntil`), the Mk VIII Flight Boost (`IronManSpaceBoost.boosting`) and the Mk IV Hydro Boost
(`EraOneMk4Moves.waterBoosting`). The Jet Boost burst (white + tinted ring, `jetBoostBurst`) fires for the Jet Boost and the
supersonic boost; the other boosts keep their own bursts. FOV kick: `IronManMk3Flight.fovFactor` for the Jet Boost, the supersonic
boost and the supersonic burst (x1.14 for 5 ticks, x1.07 while it runs); the Mk VIII and Mk IV keep their own kicks (no double kick).

**Thrusters** (`IronManFlightFxClient.renderMk3Jets`, now `ThrusterStyle`-aware; `renderJets` is left for bare Repulsor Boots):
REPULSOR (Mk VI, Mk VII ice blue, Mk VIII, Mk IX fiery orange, Hulkbuster) and HYDRO (Mk IV aqua; dimmed underwater with no trail or
diamonds, where its bubble wake is `IronManMk4HydroClient`'s) exactly as the Mk III; AIR (Mk V) a clear reactive air jet (length /
alpha follow the thrust) and the faintest pale trail -- no flame, core, glow or diamonds, still near-silent; ROCKET (Mk I) fire-coloured
cones x1.15 with a hot yellow-white core and fire-coloured light trails, no shock diamonds, dark once the rocket stops burning. The
Mk VIII Flight Boost keeps its two back thrusters (`renderBackThrusters`, shared with `renderJets`). Light-trail history is recorded
for every suit flier (`recordMk3Trail`). The ground ripple follows the average thrust for every suit.

**Hulkbuster** (a GeckoLib body, no player model): the lean, bank and hover bob turn the whole body about its hips in the body's
frame before the GeckoLib render (`IronManHulkbusterRenderer.flightTilt`, hip height 1.0 x scale); the locators are captured
relative to the render origin set before it, so its jets (boots, palms and the back pack, which now burns with the boots) follow the
tilted body. The limbs: `IronManMk3Flight.hulkbusterOffsets` = the shared flight limb targets minus a still hover's, x tuning limbs
0.6 x the flight blend, added over its hover clip in `IronManHulkbusterModel.setCustomAnimations` on `arm_r` / `arm_l` /
`thigh_r` / `thigh_l` (vanilla -> GeckoLib: x and y rotations flip sign, z stays). Jets sized by its scale x `jetScale` 1.3. Its own
first-person arms stay (`firstPersonWeight` is 0 for it).

**Hulkbuster flight arms fix + speed (v0.17.7, user: "fix the arms in the flying animations please"; "15 b/s cruise and 25 sprint").**
* The bug: the arm offsets went on `shoulder_r` / `shoulder_l`, which the `jet_hover` clip never keys. GeckoLib clears its
  "bone changed" marks at the END of `AnimationProcessor.tickAnimation`, before `setCustomAnimations`, so a bone we touch there and no
  clip keys is never reset next frame -- the relative `getRot() - offset` piled up every frame and the arms windmilled round (raised
  overhead, thrown forward, a T-pose hovering; any offset at all, even the hover's micro-trims, made them drift). Rule for every GeckoLib
  model here: a RELATIVE change in `setCustomAnimations` only on a bone every playing clip keys; a bone no clip keys must be set
  absolutely (like `head` / `flinch`).
* The fix: the offsets go on `arm_r` / `arm_l` (same pivot as the shoulders, keyed by every Hulkbuster clip), so they are fresh each
  frame. On top, flying brings the arms to the Mk III's "down at the sides, a touch back" (`IronManMk3Flight.HB_ARM_IN` 0.15 rad in,
  `HB_ARM_BACK` 0.12 back, x blend) and straightens the clip's 32-degree forearm bend (`HB_FOREARM_HOVER` 0.35, +`HB_FOREARM_MOVING` 0.18
  once moving, on `forearm_*`; `hulkbusterOffsets` now writes 14 values, [12] / [13] the forearms). The palm / boot locators follow the
  bones, so the jets stay in the hands. First person is untouched (its own forearm renderer).
* Speed: `mark_8` `flightSpeeds(15, 25)`, `maxFlightSpeed(25)`, sprint flight on (no more `noSprintFlight`; still `noFlightLean`, no
  sprint boost). `Mk3FlightLook.tuning` Hulkbuster = `Tuning(0.75, 1.25, false, 0.5, 0.55, 0.6)` (never laid flat; the cruise pose
  flat out). The I-menu page now shows "15 cruising, 25 sprinting" (`passive.flight`), the compare panel 25; Guidebook text updated.
  Tests: `SpeedsV01515GameTests` / `IronManV01511GameTests` expect 15 / 25.
* Films: `docs/screenshots/v0177/hulkbuster_flight/` -- `before_*` (the windmilling arms) and `after_*`, side and front for launch /
  climb / hover / cruise / sprint / bank / brake / dive / landing, plus first person (`*_fp`); MP4 + frame sheet each. Harness
  `scratchpad/HulkbusterFlightHarness.v0177.java.txt`, installer `scratchpad/v0177/hb_flight_harness.js`, encoder
  `scratchpad/v0177/hb_flight_films.js before|after`. (The before films already fly the new speeds.)

**Mk I / Mk II air moves** (no sustained flight, mechanics untouched): `IronManFlightPose.Anim.airMove` -- the flight pose and the
drawn thrusters play without the flight flag (no take-off burst, landing event, thruster loop or ground ripple; the moves keep their
own sounds and server FX). Mk I: from 2 ticks into its `COMIC_LAUNCH` pose (Rocket Jump / Rocket Leap) until it lands / touches water
(cap 100 ticks); the launch envelope drives the arms straight down; `airBurn` 1 for 14 ticks, fading to 0 by 20 (ballistic: boots
dark). Mk II: its `MK2_BOOT_JETS` pose past the 3-tick crouch (launch, mid-air re-boost -- which replays the launch -- and the Ground
Pound's launch) and its `MK2_GLIDE`, until it lands; burn 1 launching, 0.7 gliding; boots only (`bootsOnly`). The ability poses fade
out under the flight blend (`IronManFlightPose.airMoveBlend`, read by `IronManAbilityPose.apply`; `IronManMk2FirstPerson` hands
first person over past half blend). An air move never bobs.

**First person** (`ItemInHandRendererIronManMk3Mixin`): the flight hands for every suit but the Hulkbuster; another suit's own
first-person move (Mk I / II / IV / V) or the Centurion blade wins over them.

* **Tests:** `EraOneMk3GameTests.everySuitFliesWithTheMk3Look` (every registered suit applies, bare boots do not; the Mk III keeps
  1.0 / 1.6; the Mk VIII is normalised to 24 / 44 b/s; the Hulkbuster stays heavy; no sprint pose for the Mk I / Mk II).
* Films: not filmed this round -- the user's game was running, so code only. Harness ready: `scratchpad/IronManFlightAllHarness.v0177.java.txt`
  (take-off -> hover -> sprint with a bank -> brake for Mk VI / Mk IV / Mk V / Mk VII / Mk VIII / Mk IX / Hulkbuster, the Mk II boot
  jets + glide + re-boost, the Mk I rocket jump + leap, a first-person Mk VII), installer `scratchpad/v0177/im_flight_all_harness.js`,
  encoder `scratchpad/v0177/im_flight_all_films.js` -> `docs/screenshots/v0177/ironman_flight_all/`.

## v0.17.7 -- Mk VII Silver Centurion moveset (user-approved, from the comics)

The Mk VII Silver Centurion (`mark_6`, an Era II suit -- it keeps its backpack fold on Shift+C and is NOT in
`IronManEraOne.SUITS`) is off the shared comic kit and has its own move class like Marks 1-5: `ability/era1/EraOneMk7Moves`
(handlers registered through `IronManEraOne.register`, ids `e2mk7_*`, every number a named constant there). The kit row is
`IronManComicKit` `kit6("mark_6", ...)` (reads those constants). The old comic kit (`mk6_*`: pulse storm, ricochet, heavy Unibeam /
overcharge, C Energy Shield / Overload Burst, V Deploy Blades / Shift+V Blade Whirl) is gone from the kit, `IronManComicMoves` and
the lang; old cooldown keys expire, a stale binding resolves by slot. User's rule: hits harder than the Mk VI (Repulsor 14 /
Laser Slice 18 / Overcharge 40) and drains more -- energy costs are about 1.5x the Mk III / Mk VI equivalents, flight included.

| Key | Move (id) | Numbers | Energy |
|---|---|---|---|
| R | Repulsor Blast (`e2mk7_repulsor`) | 17 to the first thing on the aim (40 blocks), shoved; alternating hands (`RepulsorArm`); cd 0.5 s | 12 |
| Shift+R | Pulse Bolt (`e2mk7_pulse_bolt`) | a virtual plasma bolt (no entity) at 1 b/t, out to 42 blocks: `pulseDamage` 10 at point blank growing linearly to 28 at 30 blocks travelled (capped); cd 2 s | 15 |
| G | Tri-Beam Unibeam (`e2mk7_tri_beam`, HOLD) | the press pays 15 and lights it; 22 to everything on the line (width 1, pierces) every 10 ticks; 30 energy a second; lets go at 5 s / dry reactor; cd 8 s from the release. `BeamClash.report` every live tick, nothing hit while `locked`; beam kind 30 (`BEAM_TRI`) | 15 + 30/s |
| Shift+G | Energy Redirect (`e2mk7_energy_redirect`) | fires the whole Absorb bar as one piercing blast (kind 1): damage = what is stored (max 50), empties it; refused on an empty bar (no cost); cd 4 s | 15 |
| X | Afterburner Dash (`e2mk7_afterburner_dash`) | 1.9 b/t along the look for 8 ticks (grounded: never down); the first thing rammed takes 22 + a shove and ends the dash; cd 4 s | 18 |
| Shift+X | Chameleon Effect (`e2mk7_chameleon`) | the comic cloak (`EraOneMk34Access.cloak`: Invisibility each tick -- armour hidden by `HumanoidArmorLayerMixin` -- mobs within 32 drop you each tick, any hit you land ends it) for 10 s, plus a standing hologram of the suit where you vanished for 8 s (`IronManHoloDecoyEntity.STYLE_CENTURION`, the mark_6 skin with a silver-white cast; it lures hostiles); cd 25 s | 30 |
| Z | Pressor Burst (`e2mk7_pressor_burst`) | 7-block 40-degree cone: 15 + shove 2.6 / lift 0.5; cd 5 s | 15 |
| Shift+Z | Pulse Barrage (`e2mk7_pulse_barrage`) | 6 pulse bolts fanned 5 degrees apart from alternating palms, each the Pulse Bolt scaling x0.6 (6 .. 16.8); cd 10 s | 30 |
| V | Weapon module (`e2mk7_module`) | deploy / retract the equipped module; deploy pays 15 (router), then 1.5 a second while out (`drainTick`, retracts on a dry reactor); retract free; cd 1 s | 15 + 1.5/s |
| Shift+V | Cycle module (`e2mk7_module_cycle`) | Blades -> Energy Shield -> Tractor Beam; a deployed module swaps in place for free; action-bar toast "Weapon module: X"; cd 0.5 s | -- |
| C | Sentry Mode (`e2mk7_sentry`, HOLD, kit cd 0, skips the energy gate like the Era I C keys) | tap: `IronManSentryEntity.deploy` -- step out, the suit stays powered (see below) | free |
| hold C | Reactor Overload (`e2mk7_reactor_overload`) | held 1 s: the shared Era I overload (next hit x2); own cd 20 s | 75 |
| Shift+C | fold into the Mk VII Backpack | unchanged (Era II) | -- |

**Right-click with a module out** (client `IronManMk7Client` sends `network.CenturionActionPayload` USE_DOWN / USE_UP while the use key
is held and the synced module-out flag is set; `EraOneMk7Moves.useKey`):
* **Blades** (`IronManCenturionBlades`, now the module's hooks `deploy` / `retract` / `whirl`; the melee sweep 6 within 2.5 and the
  +6 melee are unchanged): right-click = Blade Whirl (`e2mk7_blade_whirl`, 16 x2 within 4.5, cd 7 s, 30 energy).
  `IronManBlade.tick` keeps them out only while the Blades module is the deployed one (no drain there any more).
* **Energy Shield**: held past 5 ticks = raised (`e2mk7_shield_block`, 4 energy a second): 80% of a frontal hit (source position
  within 90 degrees of the flat look) is blocked and the blocked share fills the Absorb bar; a release before it rose = Shield
  Bash (`e2mk7_shield_bash`, 16 + shove 1.6 to the first thing within 3.5, cd 3 s, 15 energy). Drawn as a hexagonal light pane over
  the left forearm (`client.ironman.IronManMk7Visuals`, pose `MK7_SHIELD_BLOCK`).
* **Tractor Beam**: the shared Mk IV beam (`EraOneMk4Moves.tractorKey` / `tickTractorFor`, with its struggle-out and its 10 s
  cooldown from the release, under the module's own move id `e2mk7_tractor`): `tractorGrab` latches on the press, the new
  `tractorThrow` lets go and flings it along the look at 1.8 b/t (bosses x0.2) on the release; `tickTractorForSuit` drives it from
  the Mk VII's tick. The scroll distance works in the Mk VII too (`IronManMk4TractorClient`). 6 energy a second while it holds.

**Passives:**
* **Energy Absorption** (`EraOneMk7Moves.incomingFactor`, called by `IronManDamage.onAllowDamage` after the comic factors): `energyDamage`
  = fire / explosion / lightning tags, magic, indirect magic, dragon breath, sonic boom, the mod's `omega_beam` / `sentry_light` /
  `shazam_lightning` / `alien_fire` types, any attacker that reported a beam to BeamClash within 2 ticks, and a suited Tony Stark hitting
  from beyond 4.5 blocks without a projectile entity (repulsors). x0.5; everything blocked (and the shield's 80%) fills the **Absorb**
  bar, max 50, synced `mark_6/e2mk7_absorb` (tenths).
* **Radar Stealth**: `radarHides` in `EraOneMk5Stealth.refusesTarget` (the `Mob.setTarget` hook) refuses a hostile (`Enemy`), non-boss
  mob more than 16 blocks away; every 10 ticks such mobs already on him drop him. Bosses keep the shared threat table (my call).
* **Flight**: `IronManSuits` 20 b/s, 40 sprinting (max 40). **Afterburner** = the shared per-suit sprint boost
  (`IronManSprintBoost.register("mark_6", 60)`: double-tap sprint while sprint-flying via `IronManSprintBoostClient`; its flight
  multiplier, the Mk III boost weight / FOV kick and the HUD tag, which reads AFTERBURNER in the Mk VII). Drain
  (`IronManEnergy.flightDrainTick` -> `EraOneMk7Moves.flightDrainPerSecond`): the Mk III's x1.5 (3/s, 6/s sprinting), 10/s while
  the Afterburner runs.
* Melee 9 (unchanged `.strength(9)`), Resistance I, self-repair 8/s as before.

**Sentry Mode** (the shared `IronManSentryEntity`; `centurion()` = suit id mark_6): C tap steps out (the front-opens walk-out, v0.18.11); it
stays powered (eyes / reactor lit by the renderer while powered, a light block) and runs `tickCenturion` instead of the shared idle:
* **Stay** (`REGULAR`): holds its spot, shoots the nearest visible hostile within 20 of itself.
* **Defense** (`DEFENSIVE`): the shared follow, and fights: whoever hurt the owner lately, else what the owner attacked
  (`getLastHurtMob`), else the hostile nearest the owner within 16; it stands in front of the owner (`blockSpot`).
* v0.18.11: Follow is gone, and both modes changed: see "Standing suits" at the end.
* Guns: a Repulsor Blast (17, credited to the owner, drawn as the sentry's repulsor beam) every 1.5 s, a full Pulse Bolt every 4 s at
  a target past 8 blocks, a punch up close. Never the owner / squad / pets (`HeroTargets.isHostile` + `AbilityHelpers.hurt`). No
  auto-defend switching for the Centurion (the owner picks). The boss threat table is not used (it does not fit a player-owned
  sentry).
* **Controls (my picks)** (v0.18.11: this moved to **H** and has no 64-block limit any more -- see "The H key" at the end): Sneak + right-click the suit switches Stay <-> Defense (the shared control); plain right-click walks
  you back in (the shared step-in, like the Mk I / II standing suit's right-click entry). Unsuited with your Centurion sentry within
  64 blocks: **C** cycles its mode remotely, **Sneak+C** calls it back -- within 5 blocks it opens and you step back into it, further it switches
  to Follow and comes to you ("Sneak+C again when it is close"). Without such a sentry C / Sneak+C do their usual things (the
  backpack, the bracelets, the glasses picker). Mode names on the action bar: `message.projecthero.ironman.sentry.mode.stay /
  defense / follow`.

**Poses** `IronManAbilityFx.MK7_*` 290-303 (`isMkSevenPose`; 260-274 are the Mk VI's): client `IronManMk7Pose` (hard palm
snaps, the lobbed pulse bolt, the braced Tri-Beam chest thrust, palms-together redirect, two-palm pressor, barrage sweep, shoulder-first
dash, chameleon hand sweep, module flourish, raised forearm / bash, tractor throw, the Mk I-style overload charge); FX
`IronManMk7Visuals` (the Tri-Beam: a core plus three beams on a turning triangle, the triangle's rim at the chest; the arm shield).
The tractor hold reuses the Mk IV's `MK4_TRACTOR` pose. No new first-person hands (the Centurion blade hands are unchanged).

**HUD / pages:** concept A HUD (`IronManHud`): an ice-blue **Absorb** Meter row under Reactor (always shown in the Mk VII, white when
full); the V box shows the equipped module's icon (sword / shield / lead) with a BLADES / SHIELD / TRACTOR tag, lit while it is out (an
ice wash while the shield is raised); the C box fills over the 1 s hold with the overload's cooldown on its lower bar; Alt row
"Sentry Mode / hold: Reactor Overload"; AFTERBURNER tag. I page / Guidebook (`IronManSuitPage`, from the kit): the hold-C overload, an
"[Unsuited: C] Sentry Modes" line and the four right-click module moves with their stats; lore / passive / hud / tips / guide body /
the spec-sheet special rewritten. JEI: an info page on the four Mk VII pieces (`projecthero.jei.ironman_mark_6*`).

**Tests:** `IronManCenturionGameTests` (kit numbers above the Mk VI and >= 1.5x the Mk III costs; flight 20 / 40 and the 3 / 6 / 10
drains; Repulsor 17; Pulse Bolt ~10 at 3 blocks, ~25 after 26 blocks, barrage 60%; Tri-Beam 2 x 22 in 11 ticks + its drain +
BeamClash report + cooldown on release; fire halved filling the bar, punches not, cap 50, Redirect 50 and empty-bar refusal; module
cycle / deploy / swap in place / stow; shield 0.2 frontal + fill, nothing from behind; Radar Stealth; sentry Stay holds and shoots,
Follow follows, Defense targets the owner's attacker with its block spot between). Updated: `IronManEraTwoEnergyGameTests`,
`IronManComicV0161GameTests`, `IronManEraOneCoreGameTests`, `IronManMk9KitGameTests`, `IronManV01511GameTests`,
`IronManBackpackFormGameTests`.
## v0.17.7 -- Mark 4 eject + round 3

User request: the Mk IV gets the Mk II's ejection + standing / sentry system, with its glass dome coming off first; Underwater
Missile 23, Depth Dive 15; Ink Screen with much more ink and the Smoke Bomb's effect.

* **Eject (Shift+C, hold 3 s) -- the same system, not a fork.** `EraOneEject.STANDING_EJECT` now holds `mark_4` as well as the Mk I /
  Mk II, so the empty suit is a `crate.StandingSuitEntity` (right-click to open the back panels and climb in over 10 s, iron repairs
  +400 / +3600, never lost; sneak + right-click packed it into a Suit Crate until 2026-12-01, removed by the user). The repair amounts are the shared ones (25% of the Mk IV's
  1600 per ingot).
* **The dome comes off first.** `EraOneEject.DOMED` = `GantryTimeline.DOME_SUIT` (`mark_4`). When the hold completes, `tick` calls
  `startDomeEject` instead of `ejectSuit`: the suit is still worn, every running system is shut down, and for `DOME_OFF_TICKS` (20, 1 s)
  the dome unseals (air hiss, glass knock, release click, a puff of bubbles) and the wearer's hands push it up and back (pose
  `IronManAbilityFx.MK4_DOME_OFF` = 230, sent for 24 ticks so it never flashes shut before the suit comes off; first person: both
  hands rise out of the top of the view). Then `ejectSuit` runs as for the Mk I / Mk II -- shot out of the back, the suit left
  standing. Nothing fires while the dome moves (`domeBusy`, checked in `IronManAbilityManager.handle`); a second hold can't start.
* **Back in: the dome goes on last.** `StandingSuitEntity.finishEntry` calls `EraOneEject.startDomeOn` once the suit is worn again:
  pose `MK4_DOME_ON` (231) for `DOME_ON_TICKS` (20) -- the hands reach back over the head and draw the dome over and down -- then a
  glass clink, an amethyst chime and the seal hissing shut. The whole climb in is 10 s + 1 s for the Mk IV.
* **How the dome is drawn (the suit's own model and texture).** The dome is the `glass_dome` cube on the `helmet` bone of
  `geo/mark_4.geo.json` (`IronManAssemblyPlan.DOME_CUBE`); the geo is unchanged. `SuperheroArmorRenderer.renderCubesOfBone`, for a
  domed suit's helmet bone with the dome open, takes that cube out of the bone's list for the normal pass (so the back doors and
  everything else draw as usual), puts it back, and draws it once more moved by `client.ironman.IronManMk4DomeClient.apply`: up
  `DOME_LIFT_PX` (2.5 px) over the first 30% of the move, then swung back `DOME_OPEN_DEG` (110 deg) on a hinge along the back of its rim
  (y 23.4, z +5), so it hangs open behind the head like a canopy. The amount: on a player, from the pose clock (`EraOneEject.domeOpenAt`);
  on the standing suit, `StandingSuitEntity.domeOpen()` = 1 (open the whole time it stands; `StandingSuitRenderer` sets
  `IronManMk4DomeClient.standOpen`). The glow pass re-renders through the same hook, so it matches.
* **Underwater Missile 23** direct (was 16); the splash scaled with it: 8 x 23 / 16 = 11.5 -> **12** within 3. **Depth Dive 15**
  within 3 (was 12). The kit reads the constants, so the I-menu, HUD and JEI numbers follow; lang lines updated key by key.
* **Ink Screen.** Much more ink (`EraOneMk1Smoke.INK_BURST_PUFFS` 100, doubled underwater, was 40; `INK_PUFFS_PER_TICK` 12 / `INK_WET_PUFFS_PER_TICK`
  18, were 5 / 8; bigger ink blots, squid ink on every puff, a second ring). It keeps the Mk I smoke rules (you and your squad can't be
  targeted inside, mobs on you drop you) and adds the **Smoke Bomb** effect (`gear.SmokeCloudEntity.blind`): every `SMOKE_BOMB_EVERY` (3)
  ticks every mob inside is blinded 3 s and loses whatever it was after -- goal target, brain attack memory, anger, last attacker --
  even when that was not you; bosses (over 100 max health / `c:bosses`) keep their target, the Smoke Bomb rule. Squadmates' and your
  pets are left alone (`IronManComicAccess.around`).
* Lang: `projecthero.ironman_page.move.eject_stand_dome.desc` (new, the Mk IV's Shift+C line on the I page), the Guidebook eject body,
  and the missile / dive / ink guide lines. Gametests (`EraOneMk4GameTests`): `ejectLiftsTheDomeOffThenLeavesTheSuitStanding`,
  `climbingBackInSealsTheDomeOnAfterwards`, `inkScreenHasTheSmokeBombEffect`, the renamed missile / dive tests and the kit table. The
  Suit Crate fold test (`SuitCrateBlockGameTests`) moved from the Mk IV to the Mk V, the last Era I suit that still folds into a crate.
* Films: `docs/screenshots/v0177/ironman_mk4_eject/` (MP4 + frame sheet each): `eject_side` (dome lifts + swings back, then out of the back), `standing_front` / `standing_back` (the dome hanging open), `climb_in_dome_on`, `dome_on_close`, `eject_fp`. Harness: `scratchpad/IronManMk4EjectHarness.v0177.java.txt`, `scratchpad/v0177/im_mk4_eject_harness.js` / `im_mk4_eject_films.js`. Seen in the films (the shared stand system, not new): for a frame or two after the climb in finishes the wearer shows without armour (the stand is gone before the worn armour syncs), and at the eject the first-person camera is briefly inside the stand.
## v0.17.7 -- Mark 2/3 round + tractor struggle

User's numbers, exact. Every figure is a named constant (`EraOneMk2Moves`, `EraOneMk3Moves`, `EraOneMk4Moves`) and reaches the kit
table, the I page (`IronManSuitPage`), the Guidebook and `en_us.json` from there.

**Tractor struggle (Mk IV Shift+V, Mk III V).** A player held by a tractor beam struggles out with the Spider-Man cocoon minigame:
mash the strafe keys (A / D) one after the other, the same bar under the crosshair, same tuning (`SpiderManConfig.struggle`).
`SpiderStruggle` grew a `Hold` registry (`registerHold`, `held`, `keepAlive`): the beam registers one (`EraOneMk4Moves.hooks`);
while it holds a player it sends a keep-alive every 5 ticks (`SpiderStruggleSyncPayload` good = 3, `HELD_KEEPALIVE`), so the
client (`SpiderStruggleClient`) shows the bar and takes the keys without a cocoon. At full the beam lets go
(`tractorStruggledFree`): an END_ROD / spark burst, a chain-break sound, the player thrown 0.6 clear, the wearer told
("... struggled out of your tractor beam") and the beam's 10 s cooldown starts. Holders are found per call
(`EraOneMk34State.tractorHolder`), nothing new is stored.

**Mark 2.**
* Charged Repulsor Blast: two hits, 12 + 12 (`CHARGED_HITS` 2, `CHARGED_DAMAGE` 24 split). The right palm's bolt lands on release
  (no knockback), the left palm's 4 ticks later (`CHARGED_SECOND_DELAY_TICKS`) on the same targets wherever they are, with the
  knockback; the hurt cooldown is cleared for it so it always lands. Still pierces one enemy (hits two). Early release scales both.
* Ground Pound 20 (`POUND_AIR_DAMAGE`; the unused ground value set to 20 too).

**Mark 3.**
* Flight 15 b/s, sprint 30 (`IronManSuits.MARK_III`, cap 30); the flight look's normalising `Mk3FlightLook.CRUISE / SPRINT`
  follow (0.75 / 1.5 b/t). **Flight Boost:** double-tap sprint while sprint-flying = 45 b/s, no time limit, ends with the sprint
  flight. Generic per suit: `IronManSprintBoost.register(suitId, bps)` (Mk III registers 45 in `EraOneMk3Moves.init`), client
  `IronManSprintBoostClient` (double tap -> `IronManActionPayload.Action.SPRINT_BOOST`, FOV kick), `DirectionalFlight` multiplies by
  `IronManSprintBoost.multiplier`, the Mk III flight look gets the boost weight, the HUD shows "FLIGHT BOOST" (the Hydro Boost tag
  slot), the I page a Flight Boost passive. Another suit gets it with one `register` call.
* Repulsor Barrage 10 shots of 7, one every 3 ticks (1.5 s); 2 energy a shot so the whole barrage still costs 20.
* Servo Punch 15, Dive Strike 20, Hover Strike 16, Unibeam 20 a damage tick (every 0.25 s).
* Oil Slick hits its own wearer too: Slowness III, the slip and the burning (8 a second + set alight, plain fire damage) like
  anyone else; creative / spectator wearers are left alone.
* V is now the Mk IV's **Tractor Beam** (`e1mk3_tractor_beam`, replaces Magnetic Pull): the same code
  (`EraOneMk4Moves.tractorKey(p, suit, moveId)` / `tickTractorFor`, the state remembers which suit and move latched it), the same
  range / scroll distance / 4 energy a second / 10 s cooldown from the release, its own cooldown key, the HUD V box and scroll
  wheel, the Mk IV pose and first-person hands. Magnetic Pull's code and constants are gone.

* **Tests:** `EraOneMk12GameTests` (charged 12 then 12 a few ticks later, Ground Pound 20), `EraOneMk3GameTests` (kit table numbers,
  10 x 7 barrage, 15 / 20 / 16 / 20, `mk3TractorBeamIsTheMk4BeamOnV`, `oilSlowsAndBurnsItsOwnWearerToo`,
  `mk3FlightIsFifteenThirtyAndTheSprintBoostFortyFive`), `EraOneMk4GameTests.aPlayerInTheTractorBeamStrugglesFree`,
  speed tables in `IronManV01511GameTests` / `SpeedsV01515GameTests`.
* Films: `docs/screenshots/v0177/ironman_mk2_mk3_round/` (MP4 + frame sheet each): `mk3_tractor`, `mk3_flight_boost`,
  `mk3_boost_first_person` (the FLIGHT BOOST tag), `mk2_charged_double`. The struggle bar itself is not filmed (it shows on the held
  player's screen; one client is the wearer). Harness: `scratchpad/IronManRound5Harness.v0177.java.txt`, installer
  `scratchpad/v0177/im_round5_harness.js`, encoder `scratchpad/v0177/im_round5_films.js`.
* **Films:** `docs/screenshots/v0177/ironman_centurion/` (MP4 + frame sheet each: repulsor, pulse_bolt, tri_beam, energy_redirect,
  pressor_burst, pulse_barrage, afterburner_dash, chameleon, module_blades, module_shield, module_tractor, sentry_stay, sentry_defense;
  `hud_shield_absorb.png`); harness `scratchpad/v0177/im_mk7_harness.js` + `im_mk7_plan.java.txt`, encoder `im_mk7_films.js` (removed after the run).

## v0.17.7 -- standing suit fixes + the Mk IV dome falls off forwards

User: "when ejecting from the suit make the bowl on the head fall off the player forwards instead and then it gets put back on when
going back inside the armour", plus the two standing-suit glitches seen in the Mk IV eject films. This replaces the lift-and-swing-back
hinge from "Mark 4 eject + round 3" (`DOME_LIFT_PX` / `DOME_OPEN_DEG` / `domeOpenAt` / `StandingSuitEntity.domeOpen` are gone).

* **Glitch A (armourless frame after the climb in).** Root cause: `StandingSuitEntity.finishEntry` equipped the armour and discarded
  the stand in the same tick. The removal packet goes out at once; the wearer's own armour reaches their client through the inventory
  menu sync (and other players' through the equipment broadcast) slightly later, so a client could draw a frame with neither. Fix:
  the stand is **handed over** instead (`HANDOVER` synced, `handedOver()`): `emptied`, not pickable, never saved (`shouldBeSaved`), and
  discarded `HANDOVER_TICKS` (5) later, so its removal always arrives after the armour. Client side, `StandingSuitRenderer` keeps
  drawing a handed-over stand until the wearer (`entererId`) shows that suit's chestplate, and not a frame longer, so exactly one suit
  is on screen whichever packet lands first.
* **Glitch B (first-person camera inside the stand at the eject).** The stand spawns where the wearer stood and the launch takes a tick
  or two to carry the client out. Fix: `StandingSuitRenderer.cameraInside` skips drawing it while a first-person camera is inside
  its body (`CAMERA_CLEAR` 0.55 horizontally, within its height). It's the general rule, so it also covers walking through it and the
  last steps of a first-person climb in.
* **The dome falls off forwards** (`EraOneEject`): Shift+C hold done -> `startDomeEject` (suit still worn, moves locked, pose
  `MK4_DOME_OFF`: both hands push the dome forwards). Over `DOME_RELEASE_TICK` (6) the dome tips forwards `DOME_TIP_DEG` (35) on its
  front rim (`domeTipAt`, drawn by `IronManMk4DomeClient.apply`). Then it lets go: a `crate.GlassDomeEntity` (`GlassDomeEntity.fallFrom`,
  starting from exactly that tipped pose on the head, `headCentre`) drops off the front with a little drift, rolls onto its face
  (`LYING_PITCH` 90), gives one or two small glass bounces and settles about a block in front. At `DOME_OFF_TICKS` (20) `ejectSuit`
  shoots the wearer out and the new stand adopts the dome (`StandingSuitEntity.adoptFallenDome`).
* **The dome is never an item.** The helmet stack keeps its dome. `GlassDomeEntity` only draws the `glass_dome` cube of
  `mark_4.geo.json` elsewhere (client `GlassDomeRenderer`: the helmet stack on an invisible armour stand with
  `IronManMk4DomeClient.domeOnly`, so `SuperheroArmorRenderer` draws just that cube at the player-model scale). The geo and texture are
  unchanged. It is not saved: the stand remembers where its dome lies (`DomeAhead/Side/Up` in its NBT) and lays a fresh one there
  when it loads, or when an eject skipped the dome move (`ensureDome`). It goes with the stand on any removal (packed into a crate,
  dropped, unloaded), and discards itself if its stand is gone or the eject never came (`UNCLAIMED_TICKS`).
* **The worn / standing helmet hides its dome** whenever it is somewhere else: `IronManMk4DomeClient.open` returns `HIDDEN` while a
  dome entity is `carriedFor` that player (falling off, or rising back on and not yet `seated`). A standing Mk IV always draws its
  helmet without the dome (`standOpen = HIDDEN`).
* **Back on after the climb in.** `finishEntry` hands the suit over, then `dome.beginRise(p)` and `EraOneEject.startDomeOn` (pose
  `MK4_DOME_ON`: the hands come up from low in front and press the dome on overhead). Over `DOME_ON_TICKS` (20) the client flies the
  dome from the ground in a small arc to the wearer's live head pose (`headCentre` with no tip). The frame it is seated it stops
  drawing and the helmet draws its own dome again, because both read the same `seated` clock. Then the server discards it, and the
  glass clink, amethyst chime and seal hiss play as before. Neither dome pose touches the head rotation, so the dome's start / seat
  poses match the head exactly.
* Gametests: `EraOneMk4GameTests.ejectTipsTheDomeOffForwardsThenLeavesTheSuitStanding` (still worn when it lets go, off the FRONT,
  no item, adopted by the stand, lying in front, settles on its face, gone when the stand is packed) and
  `climbingBackInPutsTheDomeBackOnAfterwards` (an eject without the dome move still lays it, it stays down during the climb in, then
  rises bound to the wearer and is gone once sealed). `EraOneMk12GameTests.climbInHandsTheSuitOverBeforeTheStandGoes`: worn the same
  tick the climb in ends while the stand is still alive and handed over, can't be packed or saved, and is gone `HANDOVER_TICKS` later
  with no drop. The existing "the stand is gone" checks wait the extra `HANDOVER_TICKS`.
  For its first 10 ticks (the launch) the berth is wider (`LAUNCH_CLEAR` 1.0) and the integrity readout waits 1 s, so the
  first-person view never fills with the back of the helmet or a huge readout while the wearer flies clear.
* Films: `docs/screenshots/v0177/standing_suit_fixes/` (MP4 + frame sheet each): `eject_fp_mk1` (every rendered frame) / `eject_fp_mk1_ticks`
  / `eject_fp_mk4`, `dome_falls_off_side`, `standing_dome_on_ground`, `climb_in_dome_back_on`, `handover_close_mk4` / `handover_close_mk1`
  (every rendered frame across the hand-over: the stand, then the worn suit, never neither) / `handover_close_mk4_ticks`. Harness:
  `scratchpad/StandingSuitFixHarness.v0177.java.txt`, `scratchpad/v0177/standfix_harness.js` / `standfix_films.js`. Still there and not
  new: during the step-in (entry ticks 160-200) the wearer's own skin draws over the open stand, because the skin-tight suits
  overlap at the same size.

## v0.17.7 -- Mk VIII Space moveset (user-approved, from the comics' Space Armour)

The Mk VIII Space (`mark_vii`, an Era II suit -- it keeps its Thruster Pack fold on Shift+C) is off the shared comic kit and has its own
move class like the Mk VI / Mk VII: `ability/era1/EraTwoMk8Moves` (handlers registered through `IronManEraOne`, ids `e2mk8_*`, every number
a named constant there; running state is the class's own UUID maps / position lists, cleared by `ServerStateReset` and on logout). The kit
row is `IronManComicKit` `kit6("mark_vii", ...)` (reads those constants); the seven wheel weapons and the overload are registered there too,
outside the kit, for their names / icons / energy / cooldowns. Removed: the old comic moves (`mk7_repulsor`, `mk7_dash`,
`mk7_vacuum_missiles`, `mk7_orbital_strike`, `mk7_flight_boost`, `mk7_meteor_dive`, `mk7_solar_beam`, `mk7_solar_flare`,
`mk7_gravity_tether`, `mk7_singularity`, `mk7_zero_g_field`) from the kit, `IronManComicMoves` (and the comic dive tick in
`IronManComicState`) and the lang; the `IronManSpaceBoost` Flight Boost toggle is deleted (Escape Velocity is the shared sprint boost; a
stale synced `mk7_flight_boost_on` flag is cleared off old saves). Old cooldown keys expire, a stale binding resolves by slot.

| Key | Move (id) | Numbers | Energy |
|---|---|---|---|
| R | Repulsor Blast (`e2mk8_repulsor`) | 16 to the first thing on the aim (40 blocks), shoved; alternating hands (`RepulsorArm`); cd 0.5 s | 10 |
| Shift+R | Solar Lance (`e2mk8_solar_lance`, HOLD) | a thin gold beam from one palm (36 blocks, pierces): 10 every 0.5 s, 15 in sunlight; no cooldown; `BeamClash.report` every live tick (nothing hit while locked); beam kind 31 | 5 + 6/s |
| G | Unibeam (`e2mk8_unibeam`, HOLD) | the chest beam (40 blocks, width 1, pierces): 18 every 0.5 s, x1.5 in sunlight; lets go at 5 s / dry reactor; cd 8 s from the release; BeamClash; beam kind 32 | 15 + 20/s |
| Shift+G | Solar Flare (`e2mk8_solar_flare`) | 15 + Blindness 3 s to everything within 8; non-boss mobs on you drop you; cd 10 s | 20 |
| X | Thruster Dash (`e2mk8_thruster_dash`) | 1.7 b/t along the look for 8 ticks (grounded: never down); cd 3 s | 10 |
| Shift+X | Meteor Dive (`e2mk8_meteor_dive`) | from 4+ blocks up only: launched straight down; on landing 15 + 1.5 a block fallen (max 60) within 5, shockwave rings, a radius-2 crater only with `mobGriefing` + the mod's terrain switch (`AbilityHelpers.canGrief`); cd 10 s | 20 |
| Z | Fire Weapon (`e2mk8_weapon`, HOLD, kit cd 0, skips the energy gate) | fires the weapon-wheel pick (below); each weapon checks and pays its own | -- |
| Shift+Z | Solar Supernova (`e2mk8_supernova`, HOLD, ULTIMATE) | hold 1.5 s (you hover in place; a gold aura grows and brightens, synced `mark_vii/e2mk8_nova_at`), let go: 50 within 12 (x1.5 in sunlight), shove 2.5 / lift 0.8, flash + shockwave rings; held 5 s it goes off by itself; let go before 1.5 s = fizzle (free); cd 90 s | 60 (on the blast) |
| V | Gravity Tether (`e2mk8_gravity_tether`) | the shared Mk IV tractor beam (`EraOneMk4Moves.tractorKey` / `tickTractorForSuit`, its scroll distance, struggle-out and 10 s cooldown from the release) under this id, plus a zero-g look (orbiting reverse-portal motes, Slow Falling on the held target) | 5/s |
| Shift+V | Weapon Wheel (`e2mk8_weapon_wheel`) | sends `IronManWeaponWheelPayload("space:mark_vii")`; `IronManWeaponWheelScreen.space()` (7 wedges, the hold-V / release-to-pick rule); the C2S pick goes to `EraTwoMk8Moves.selectWeapon` (synced `mark_vii/e2mk8_weapon_pick`) | free |
| C | Zero-G Field (`e2mk8_zero_g_field`, HOLD, kit cd 0, skips the energy gate) | tap: the comic ZERO_G area (8 blocks round you, 6 s: mobs inside levitate helplessly) plus an immediate lift; own cd 20 s | 25 |
| hold C | Reactor Overload (`e2mk8_reactor_overload`) | held 1 s: the shared Era I overload (next hit x2); own cd 20 s | 50 |
| Shift+C | fold into the Mk VIII Thruster Pack | unchanged (Era II) | -- |

**The weapon wheel (Z), in wedge order** (`EraTwoMk8Moves.WEAPONS`; ids `e2mk8_w_*`):
1. Vacuum Micro-missiles: 6 x 12 (exact blast, no splash, no terrain, through the hurt cooldown), each locked to one of the targets nearest the aim, else homing; cd 6 s, 20.
2. Orbital Strike: marks the ground under the aim (64 blocks); 2 s later a column from the sky (beam kind 33) lands 40 within 4. Refused, free, without open sky over the spot (`openSky`: nothing that blocks movement between it and the top of the world -- barriers ignored); cd 15 s, 35.
3. Particle Cannon (HOLD): 1.5 s charge (a violet orb at the palms, synced `e2mk8_cannon_at`), then it fires itself: 35 to everything on a 48-block line (pierces, beam kind 34). Let go early = cancelled, free; cd 8 s, 30.
4. Coolant Spray (HOLD): an 8-block 20-degree jet, 2 every 0.5 s (4/s) + Slowness II; after 2 s of spray a target is frozen solid 3 s (Slowness X, no movement, frost); 5/s, no cooldown.
5. Mag-Mines: 3 virtual mines thrown in a fan; they stick to a block or a mob (riding it) and go off 2 s later (6 s max), 14 each within 2.5; cd 8 s, 20.
6. Satellite Drone: 15 s; a small satellite (drawn client-side at `dronePos`, the same spot the server shoots from) fires a 4-damage bolt (beam kind 35) every 0.75 s at whatever you hit in the last 5 s within 20; cd 25 s, 25.
7. Flares: 4 flares drift down behind you for 4 s; every homing projectile (shulker bullets, `IronManMissileEntity`, Behemoth fireballs, Parademon bolts, Omega beams, crescent darts) within 16 that isn't yours or a squadmate's is pulled onto the nearest flare and pops there; mobs within 8 are blinded 4 s and drop you; cd 12 s, 15.

**Passives:**
* **Sealed Life Support**: `lifeSupportBlocks` (called first in `IronManDamage.onAllowDamage`) cancels drowning, in-wall (suffocation), cramming, freezing and wither damage; `mixin.SpaceLifeSupportMixin` (`LivingEntity.canBeAffected`) refuses poison and wither; the tick also clears them and any frost. Full-speed flight underwater: the shared directional flight already skips vanilla's water travel for the Mk VIII (only the Mk IV has its own underwater tune) -- unchanged.
* **Solar Cells**: `IronManEnergy.rechargeStep` x `solarMultiplier` -- x2 in sunlight (sky visible from the head, daytime, not raining), x0.5 at night (a dimension with a day cycle), else x1. HUD: a gold "☀ SOLAR" pill top left while x2.
* **Flight**: `IronManSuits` 25 / 45 b/s (was 24 / 44). Escape Velocity = `IronManSprintBoost.register("mark_vii", 75)` (double-tap Left Ctrl while sprint-flying; the HUD tag reads ESCAPE VELOCITY; the sonic-boom ring of the old boost kept in `IronManFlightFxClient`, the FOV kick is the shared one); drains 10/s (`flightDrainPerSecond`). Above y 200 every flight speed is x1.2 (`altitudeMultiplier`, multiplied in `DirectionalFlight`, so 30 / 54 / 90).
* **Radiation Shielding** (`radiation` / `incomingFactor`, after the comic factors in `IronManDamage`): x0.5 on Ghost Rider hellfire (`GhostRiderCombat.isAbilityHit`, his projectiles, any hit from a transformed Ghost Rider), anything from the Galactus event's entities (`com.projecthero.mod.galactus` attacker or projectile), Kryptonian heat vision (a fire-tagged hit from a player with heat vision on) and boss beams (a boss -- `EraOneMk5Moves.boss` -- that reported a beam to BeamClash within 2 ticks, or the mod's `omega_beam` / `sentry_light` / `sentry_void` types from a boss). The Space suit's old fire / freezing immunity steps aside for these (`shieldsRadiation`), so heat vision and hellfire now deal 50% to it instead of 0 (my call: the user's 50% spec).
* Melee 7 (unchanged `.strength(7)`), immune to fire / lava / freezing otherwise, no altitude ceiling, repairs 15/s out of combat.

**Poses** `IronManAbilityFx.MK8S_*` 310-330 (`isMkEightSpacePose`; 290-303 are the Mk VII's): client `IronManSpacePose` (straight-arm palm
snaps, the braced lance grip, chest-out Unibeam, the flare burst, streamlined dash, the dive and three-point landing, launcher kick, arm to
the sky, cannon charge / thrust, coolant arm, underarm toss, flares shrug, the curled Supernova charge / spread-wide ready / burst, zero-g
palms up, the overload charge drawn like the Mk I's). The tether uses the Mk IV's `MK4_TRACTOR` pose and first-person hands. FX:
`client.ironman.IronManSpaceClient` (Supernova aura, the satellite, the cannon orb); beams 31-35 in `IronManAbilityVisuals` /
`IronManBeamClient` (31 / 32 hide while a clash draws them).

**HUD / pages:** Z box = the equipped weapon's icon, its name tag (MISSILES / ORBITAL / CANNON / COOLANT / MINES / DRONE / FLARES) and its
own cooldown, lit while the coolant / cannon run; R / G lit while the lance / Unibeam are held; V shows the tether distance like the Mk IV
beam; C fills over the 1 s hold with the overload's cooldown on its lower bar; Alt row "Zero-G Field / hold: Reactor Overload". Column
Meters: Supernova charge, then its 90 s cooldown; Cannon charge; Drone time left. I page / Guidebook (`IronManSuitPage`, from the kit): the
seven "[Z wheel]" weapon lines with their numbers, the beam / Supernova / dive extras, the hold-C overload, an Escape Velocity passive;
lore / passive / hud / tips rewritten. JEI: an info page on the four Mk VIII pieces (`projecthero.jei.ironman_mark_vii*`).

**Tests:** `IronManSpaceGameTests` (kit table + numbers, Repulsor 16 + its energy, solar x1.5 lance / Unibeam / Supernova, Unibeam
energy + BeamClash + release cooldown, Solar Cells x2 / x0.5, all 7 wheel weapons bound to Z via the C2S pick + the 7-sector hit test,
wheel text wraps at 320x240 / 426x240 / 960x540, Orbital Strike roof refusal + 2 s delay + radius, Particle Cannon cancel / charge / pierce,
Coolant slow then freeze, Mag-Mine fuse, drone bolts at what you hit, flares eating a homing missile, Supernova fizzle / 50 / 75 / 90 s +
the hover + sync, Solar Flare, Meteor Dive refusal + scaling, Zero-G Field, hold-C overload, the tether, life-support immunities,
Radiation Shielding on boss beams only, 25 / 45 / 75 and x1.2 above y 200). Updated: `IronManBoostLandingPackGameTests` (Escape Velocity
instead of the toggle), `IronManEraTwoEnergyGameTests`, `IronManComicV0161GameTests`, `IronManMk9KitGameTests`,
`IronManMk9InfernoGameTests`, `IronManV01511GameTests`, `SpeedsV01515GameTests`, `EraOneMk3GameTests`.

## v0.17.7 -- Mark 6 / Mark 7 round (user)

User's lists for the "Mark 6" (Mk VI, `mark_2`, `ability/era1/EraTwoMk6Moves`) and the "Mark 7" (Mk VII Silver Centurion, `mark_6`,
`EraOneMk7Moves`). Every number is a named constant there and reaches the kit, HUD, I page, Guidebook, JEI and `en_us.json`.

**Mark 6 (`mark_2`):**
* Repulsor Blast: a real 0.3 s cooldown (`REPULSOR_COOLDOWN_TICKS` 6, in the kit; the move-code floor is the same 6).
* Charged Repulsor Blast: 28 as two hits, 14 + 14 (`CHARGED_HITS` 2): the right palm's bolt on release (no knockback), the left
  palm's `CHARGED_SECOND_DELAY_TICKS` (4) later onto the same targets wherever they are, hurt cooldown cleared, with the knockback
  (the Mk II pattern, `chargedSecond`). Still pierces 2.
* Wrist Lasers 4 -> **8 energy / s**; Laser Slice **20**; Repulsor Overcharge **60**; Turbo Ram **20**.
* Unibeam 10 -> **25 energy / s**, max hold `UNIBEAM_MAX_HOLD_TICKS` 6 s, then it OVERHEATS (`overheat`): forced stop, chest vent
  (cloud / large smoke / lava drips / sparks, fire + lava extinguish hiss, power-fail), the overload-charge pose, and a 5 s lockout on
  its own cooldown key `mark_2/e2mk6_unibeam_overheat` (a press during it is refused with "Unibeam still venting"). HUD: while it fires
  a **Meter** row "Unibeam Heat" (0-100%, yellow -> orange -> red) from the synced start tick `mark_2/e2mk6_unibeam_heat`; during the
  lockout an "Unibeam Vent" Meter counting down and the Z box tinted red with a VENT tag.
* X = **Jet Dash**: a plain dash (ground: the 10-block ballistic burst; air / flying: a 1.6 b/t kick along the look). The flying x1.5
  flight-speed kick (`JET_KICK_KEY`, `jetKicking`) is removed -- the flight boost is the double-tap sprint only. Id kept
  (`e2mk6_jet_boost`).
* Shift+X = **Repulsor Vault** (my design, id `e2mk6_repulsor_vault`, replaces Barrel Roll): both palms fire down and to the side --
  ground sidestep 1.1 b/t + 0.25 hop / air sideways 1.4 b/t (forward motion x0.6 kept), sides alternate unless a strafe key is held,
  0.25 s i-frames (`ALLOW_DAMAGE`), and the charge left where you stood bursts 0.4 s later: 12 to everything within 3 blocks, knocked
  away 1.0, never the wearer (`vaultBurst`). cd 4 s, 12 energy. Pose / FX reuse the old roll ids (`MK6_BARREL_ROLL*`).
* Flight 25 / 40 / boost 64 -> **15 / 35 / boost 55** (`BOOST_MULTIPLIER` = 55 / 35).
* Shift + hold C = a **two-option picker** (v0.18.11: this moved to **H** -- see "The H key" at the end) (the Mk V's, generalised per suit: `client/ironman/IronManMk5CPicker.optionsFor`): left
  Suitcase, right Sentry Mode; payloads `IronManActionPayload.MK6_SUITCASE / MK6_SENTRY` -> `EraTwoMk6Moves.choose` (re-checked).
  * Suitcase = the Mk III / Mk V attache fold: `mark_2` is in `EraOneAttache.ATTACHE_FOLD`; `EraOneEject.packSuit` now also packs an
    attache-fold suit that is not Era I.
  * The old briefcase fold is gone for the worn suit (`PortableDeploy.NO_SHIFT_C_FOLD` / `foldsOnShiftC`; the server ignores a Mk VI
    Shift+C, `IronManAbilityManager`). The `MK6_BRIEFCASE` form stays registered (pose kinds are append-only) so an existing briefcase
    still deploys / racks.
  * Sentry Mode = the Mk VII's sentry, generalised by suit: `EraOneMk7Moves.MODE_SENTRY_SUITS` (`mark_6`, `mark_2`) and
    `IronManSentryEntity.modeSentry()` replace the Centurion-only checks (mode names, right-click walk-in, no auto-defend, the
    Stay / Defense / Follow tick, the unsuited C / Sneak+C controls). Only the guns differ (`engageCenturion`): the Mk VI sentry fires
    `EraTwoMk6Moves.sentryRepulsor` (14, every 1.5 s) and a Mini Rocket volley (`sentryRockets`, 4 x 8 locked on, every 4 s at a
    target past 6 blocks).
* Skin since v0.18.11 (the user's pick): "Iron Man Model 16 - Renaissance/Heroes Return Armor" (`im_skins/mark6_renaissance_original.png`);
  icons, battle damage and pet armour were rebuilt from it. Before that, in v0.17.7:
* Skin: PlanetMinecraft "Iron Man Model 25 - Pentagon Armor" (https://www.planetminecraft.com/skin/iron-man-model-25-pentagon-armor/,
  file 19463778). The page sits behind Cloudflare, so the PNG was fetched in a browser tab; original kept untouched as
  `scratchpad/v0177/im_skins/mark_2_pentagon_original.png` (Steve, 64x64). `make_im_suits.js` now builds `mark_2` from it
  (only `mark_2.png` / `_glowmask.png` changed; the rig is unchanged), then `make_im_battle_damage.js` re-ran (only the `mark_2`
  atlases changed). Previews refreshed in `docs/screenshots/v0177/ironman_suits/` and `ironman_damage/`.

**Mark 7 (`mark_6`):**
* The backpack transformation is gone (`PortableDeploy.NO_SHIFT_C_FOLD`; HUD / fold bar / I page no longer offer it). The
  `MK7_BACKPACK` form stays registered for existing packs.
* Sentry Mode moved to **Shift + hold C** (v0.18.11: this moved to **H** -- see "The H key" at the end) (`SENTRY_HOLD_TICKS` = the picker's 10 ticks, `shiftCKey` / `tickShiftC`; the HUD C cell
  shows an armour-stand icon with a SENTRY tag and fills over the hold). Hold C stays Reactor Overload; a tap of C does nothing (the C
  kit move keeps its id `e2mk7_sentry`, renamed "Reactor Overload (hold)", icon redstone block). The unsuited C / Sneak+C sentry
  controls are unchanged.
* Repulsor Blast cooldown 0.5 -> **0.3 s**.
* Pulse Bolt: range 42 -> **50**, damage 10 -> 28 now over **50** blocks. Homing "to a point": at launch it locks the target lock, else
  the harmable target nearest the crosshair within 15 degrees and 50 blocks (in sight); each tick it turns toward it by at most
  `PULSE_TURN_DEG` 3 degrees (slerp, speed kept), and stops homing within 2.5 blocks or after 40 ticks. The sentry's bolts home on the
  sentry's target; the barrage's bolts fly straight.
* Pulse Bolt VFX: every step is sent as `network.PulseBoltPayload` (id, position, power = damage now / 28, phase FLYING / IMPACT /
  FIZZLE) to players within 96 blocks; `client/ironman/IronManPulseBoltClient` draws it in `IronManAbilityVisuals`'s two passes: a
  violet halo that flickers like a light source, a lilac shell and a white-hot core pulsing ~3 times a second, a turning light cross,
  a tapering violet ribbon with a white thread and three afterimage orbs, and on impact a white flash, an expanding violet shock ring +
  a crossed ring and eight spokes, all sized by the damage (a wall is a small pop), plus a few client sparks. The old server dust trail
  is down to a faint glitter every 3 ticks; an amethyst resonate on impact, a beacon hum in flight.

**Tests:** `IronManMk6SuitcaseGameTests` (kit table + every new number, 0.3 s repulsor cooldown, charged 14 then 14 on the same
targets, Jet Dash never boosts flight, Repulsor Vault i-frames + burst, Unibeam overheat at 6 s + lockout + re-fire, 15 / 35 / 55,
picker Suitcase -> attache case, picker Sentry -> powered mode sentry with Mk VI guns + unsuited C), `IronManCenturionGameTests`
(0.3 s, range 50, pulse scaling over 50, `pulseBoltHomesGentlyTowardItsTarget`, `mk7HasNoBackpackFold`, tap C nothing / Shift + hold C
sentry). Updated: `IronManBackpackFormGameTests`, `IronManPortableFormGameTests`, `IronManMk5V01429GameTests` (Shift+C no longer folds;
the fold itself still runs through `PortableDeploy.fold`), `IronManV01511GameTests`, `SpeedsV01515GameTests`.
* **Films:** `docs/screenshots/v0177/ironman_mk6_mk7_round/` (MP4 + frame sheet each: mk6_skin_turn, mk6_picker_suitcase, mk6_attache_fold,
  mk6_picker_sentry, mk6_sentry, mk6_repulsor_vault, mk6_unibeam_overheat_hud, mk6_unibeam_overheat, mk7_pulse_bolt, mk7_pulse_bolt_close,
  mk7_shift_hold_c_sentry; stills mk6_skin_front.png / mk6_skin_back.png); harness `scratchpad/v0177/im_mk67_harness.js` + `im_mk67_plan.java.txt`,
  encoder `im_mk67_films.js`.

## v0.17.7 -- Veronica build, plate by plate (user)

User: "for the veronica suitup midair with the hulkbuster, make it look better, make each face of the armour come and build itself onto
the armour 1 by one similar to how it looks in the avengers age of ultron movie"; then "I dont want the black underarmour thing so be
there for the transformation, make it look good with the player please". Visual only: the pod's server timing (`BUILD_ARRIVE` 30,
`BUILD_DONE` 112 = 5.6 s), refusal rules, inner suit and damage are unchanged.

**Reference beats** (the user's clip; times in the clip): 0:43 HUD call, a hologram of the suit; 0:46-0:51 Veronica releases the pod,
its clamps unfold, it fires and falls; 1:06.5 the pod comes down on contrails; 1:07.6 it splits, the segments spread out round a long
torso/spine "cradle"; 1:09.3-1:10.0 the cradle opens like a clamshell, Iron Man flies into it, limb shells and the gauntlet orbit in;
1:10.0-1:10.3 the shells close round him (fast, overlapping, jets lighting); 1:10.3-1:12.8 the closed suit streaks off, the last bits
snapping; 2:16.2 the body stands without its helmet; 2:16.6-2:17.0 the helmet pieces come down from above and close over the head;
2:17.3 the reactor brightens, 2:17.5 the eyes light.

**What it does now** (`ironman/HulkbusterPlateSchedule` = the shared timetable, `client/ironman/HulkbusterBuildClient` = drawing + fx):
* No inner frame / under-suit any more (the v0.16.7 gunmetal frame, its steam and the pilot tuck are gone). The pilot is drawn as they
  are, at normal size, and the pod lifts them up into the suit (`PILOT_LIFT` 0.85 blocks over ticks 8..26, render only,
  `PlayerRendererHulkbusterMixin` / `pilotLift`): head inside the Hulkbuster helmet, body in its chest, legs in its hips. **Size
  difference:** the Hulkbuster is 3 blocks, a player 1.8; standing in its boots the player only reached its chest and looked tiny in
  an empty shell. Lifted, the player sits where Tony sits in the film -- the suit's legs and arms extend below and round a normal-sized
  pilot, and every plate that locks hides part of them until the faceplate closes over their face. Nothing of the player sticks out of
  the finished volume (head 0.5 in a 0.82 helmet, torso 0.25 deep in a 0.45 chest).
* Every face of every bone of `hulkbuster_body.geo.json` is its own plate (base cube + raised plate cube together): 33 groups, 100+
  faces, no geo change. `IronManHulkbusterRenderer#renderCubesOfBone` draws each quad by its group's state: hidden before launch;
  in flight from the pod's hatch (where the pod was at launch, a little apart per group) on a quadratic arc whose control point is lifted
  and pushed out along the plate's face normal, so each plate comes in from outside and presses on; a tumble dying into line;
  CLAMSHELL halves (limb fronts / backs, the chest front) swing shut on their outer side edge over the last 45%, the VISOR (faceplate)
  swings down on its top edge; then a 5-tick clamp (push in 0.06 and rebound, a small shake). Each quad's world transform is
  `origin * M * origin^-1 * bonePose`, with `M` built in world axes from the feet, so the plates follow the animated bones and every
  viewer gets the same frames from the pod's age.
* Order: chest back + bottom (30), sides (33/34), the front clamshell (37, 12 ticks), back unit (44); legs thigh -> shin -> boot,
  left / right alternating, front/back pair then the sides (40..58); arms shoulder shell -> forearm -> gauntlet (57..76); a pause with
  the body standing; helmet back (82), sides (85), crown (88), faceplate (91 -> locked 103). Lights dark until `POWER_ON` 104, a flicker,
  steady at 109 (the glow layer is gated by `lightsOn`); the real suit goes on at 112 as before. Plate cascade 30 -> 103 = 3.65 s, the
  whole build still 5.6 s.
* FX per group as it locks (client tick, `HulkbusterBuildClient.tick`): electric sparks + a crit + a wisp of steam at the plate, the
  `ironman_clamp` clank (pitch varies per plate), a heavier netherite clank for the chest clamshell, a servo whirr at the hatch every
  third launch, `faceplate_seal` on the faceplate, `power_up` + an end-rod burst at the reactor on power-on. The server's six old
  whole-piece clangs were removed (the client voices each plate).
* First person: the view rises with the pilot (`HulkbusterBuildCameraMixin`, the same lift), so you watch from about where the
  suit's head goes; the head / torso plates and the legs' top caps are seen flying in and vanish at 70% of their flight (they would fill
  the view / lie across it like a floor); your arms, gauntlets and legs build on round you.
* GeckoLib rule kept: the build no longer touches any bone (no root-bone offsets at all), so nothing can leave an unkeyed bone (the
  shoulders) off its rest pose; the old per-part `BuildPose` offsets and the shoulder reset after the build are gone.
* Tests: `IronManHulkbusterVeronicaGameTests.thePlateCascadeFitsTheServerBuild` (server length unchanged, 30+ groups, nothing before
  the pod arrives, torso first, faceplate last, helmet after the body, lights after the last plate and before the let-go, the lifted
  pilot's head inside the helmet) and `everyFaceOfTheBodyIsAPlate` (reads the geo: every face of every cube in exactly one group).
* Films: `docs/screenshots/v0177/hulkbuster_veronica/` (MP4 + frame sheet each): `front`, `side`, `threequarter`, `fp` over a bare
  player, `mk3_threequarter` over a Mk III. Harness `scratchpad/HulkbusterVeronicaHarness.v0177.java.txt`, installer
  `scratchpad/v0177/hb_veronica_harness.js`, encoder `scratchpad/v0177/hb_veronica_films.js`. The side-by-side with the film frames is
  kept in the scratch folder only (film frames never go in the repo).


## v0.17.7 -- old portable forms removed, Mk VIII / Mk IX Sentry Mode (user; the Stow Suit tab came and went)

**Old portable forms removed** (user: "remove every instance of it"). The Mk VI briefcase (`mark_v_suitcase`), Mk VII backpack
(`centurion_backpack`), Mk VIII thruster pack (`space_thruster_pack`, with `ThrusterPackFlight` and its pack flight) and Mk IX heat case
(`mark_9_heat_case`) are gone: their `PortableForms` entries, `PortableDeploy` deploy / fold / pack / backpack code, the
`IronManSuitUpManager` case suit-up / fold (`beginSuitUpFromCase` / `beginSuitDownToCase` / `packIntoCase`, `transitionToCase /
FromCase / Portable`), `SummonType.SUITCASE_ITEM`, `SuitUpType.SUITCASE_MOVIE`, Shift+right-click packing of loose pieces (only the
Hulkbuster's send-to-orbit is left), the platform's pack / unpack (`packSuitcase` / `storeSuitcase`, `PackStart` / `UnpackStart`,
the side pack tab, menu button 3), the props (`BackpackProp`, `Mk6BriefcaseProp`, `Mk9HeatCaseProp`, `MarkVSuitcase*` GeckoLib item),
`IRON_MAN_BACK_PACK` / `IRON_MAN_PACK_TANKS`, the recipes, the HUD / I page / Guidebook text and lang keys, and their tests
(`IronManPortableFormGameTests`, `IronManBackpackFormGameTests`, `IronManMk9HeatCaseGameTests`, `IronManPlatformPackGameTests`).
The Mk VI is a normal Era II suit now (`MECHANICAL_REMOTE` / `FLYING_SET`: called, worn like armour, Gantry). Kept: the Mk III / Mk V /
Mk VI attache fold, the Hulkbuster's drop crate (the only real `PortableForm` left). `PortableForms` keeps the retired pose-kind slots
(`retire(n)`) so the crate and the attache forms keep their synced pose kinds (crate 106, attache unfold 110 / fold 113).
* **Migration:** the four ids stay registered as `item.RetiredSuitFormItem` (the Black Panther legacy pattern: no recipe, not in the
  creative tab, hidden from JEI, "Old Mk VI Briefcase" etc.). In a player's inventory (armour / offhand too) it turns into the suit's
  four armour pieces -- the stacks it held, stamped with the pack's integrity / energy, or a fresh suit for a never-used one; the first
  piece takes its slot, the rest go to the inventory or the feet (`convertAll`; stacks in chests convert when picked up). A platform
  saved mid pack / unpack ignores the old keys: the pieces were on the rack, so the suit just stands there.
* Quick call (`IronManSuitCall.callBest`): with the Mk VI callable, a suit on a platform bound to you beats one on an unclaimed
  platform, and a registry record whose chunk is loaded but holds no such suit is dropped.

**Mk VIII / Mk IX Sentry Mode** (`ability/era1/SentryShiftC`) (v0.18.11: this moved to **H** -- see "The H key" at the end): Shift + hold C (`HOLD_TICKS` = the Mk VII's 10) steps out into the
shared three-mode sentry; `EraOneMk7Moves.MODE_SENTRY_SUITS` = Mk VII, Mk VI, `mark_vii`, `mark_9`; `ownsShiftC` / `shiftCKey` /
`holdingShiftC` route the two suits to `SentryShiftC` (HUD SENTRY cell, I page `sentryLines`, unsuited C / Sneak+C, right-click walk-in
all follow). Guns (`IronManSentryEntity.engageSpaceOrInferno`): Mk VIII Repulsor Blast 16 every 1.5 s and a Solar Lance shot
(`EraTwoMk8Moves.sentryLance`, 2 x the lance tick = 20, 30 in sunlight at the sentry, piercing, beam kind 31, a one-tick bolt so no
BeamClash) every 3 s past 6 blocks; Mk IX Fire Blast (`IronManMark9.sentryFireBlast`, 21 + fire, splash 8 within 2, no heat) every
1.2 s. Hold C / plain C keep their moves. Tests: `IronManSentryMk89GameTests`, `IronManRetiredFormsGameTests`.

**Stow Suit -- REMOVED again (user, 2026-12-01: "remove the stow suit button on the suit platform please").** It was a platform
screen tab (button 9) that held you in front of the pad while two arms folded each worn piece off onto the rack. Gone: the tab,
`fabricator.PlatformStow`, `client.ironman.PlatformStowClient`, the block entity's stow state / tick / sounds, the
`PortableDeploy.running` / `IronManHandEquip` locks, the lang keys and `IronManPlatformStowGameTests`. A platform saved mid-stow
ignores its old `StowAge` / `StowFor` / `StowSuit` / `StowMask` / `StowTaken` keys: a piece was worn until its take tick and racked
after it, so racked stays racked and worn stays worn (nothing lost or copied); the transient freeze is lifted by `releaseStrayFreeze`.
The attache intake keeps its `NO_START` sentinel for `intakeStart` (a young world's game time made `Math.max(1, ...)` clamp the age).

## v0.17.7 -- one armour system for every suit

User-approved: every suit moves to the Mk I-III "mirror" model with the user's own table; remove the absorb % from every suit
except the Hulkbuster's shield.

| Suit (id) | Armour h/c/l/b | Toughness | Resistance (full suit) | Integrity (was) |
|---|---|---|---|---|
| Mk I (`mark_1`) | 3/8/6/3 | 2 | I | 600 (700; 4000 in 0.17.7 testing) |
| Mk II (`mark_1_v2`) | 3/8/6/3 | 2 | I | 700 (850; 4500 in testing) |
| Mk III (`mark_iii`) | 3/8/6/3 | 2 | I | 900 (1400; 5000 in testing) |
| Mk IV Hydro (`mark_4`) | 4/9/7/3 | 3 | I | 1000 (1600, absorbed 40%) |
| Mk V Stealth (`mark_v`) | 3/8/6/3 | 2.5 (was 3) | I | 800 (500, absorbed 15%) |
| Mk VI (`mark_2`) | 4/9/7/4 (was 3/8/6/3) | 3 (was 2.5) | I (new) | 1100 (1000, absorbed 30%) |
| Mk VII Centurion (`mark_6`) | 4/9/7/4 | 3.5 | I (was chestplate-only) | 1300 (2200, absorbed 45%) |
| Mk VIII Space (`mark_vii`) | 4/9/7/4 | 4 | I (new) | 1400 (2600, absorbed 50%) |
| Mk IX Inferno (`mark_9`) | 4/9/7/4 | 4.5 | II (new) | 1500 (3200, absorbed 55%) |
| Hulkbuster (`mark_8`) | 5/10/8/5 | 5 | none | 2500 (4500) |

* **Damage.** `IronManSuit.mirrorsDamage()` is now `!hulkbuster` (the builder's `.absorb(share)` / `.mirrorsDamage()`, the
  `absorbShare` field and `IronManDamage.absorb` are gone). `IronManDamage.onAllowDamage` takes nothing off integrity: after
  the move-based reductions (`IronManComicState` shields / Hydraulic Brace, the Centurion's Energy Absorption x0.5 and
  frontal shield, the Mk VIII Radiation Shielding) the hit lands on the wearer, vanilla armour / toughness / Resistance /
  Protection apply, and `LivingEntityIronManHullMixin` -> `IronManDamage.wearHull` takes exactly the final damage off
  integrity. `wearHull` no longer checks `mirrorsDamage`: a working full Hulkbuster never gets there (its `HulkbusterShield`
  cancels the hit in ALLOW_DAMAGE and soaks it, pilot untouched, unchanged), and a partial / 0-integrity Hulkbuster is worn
  like any suit. `hullShare` = 1 for every suit (JARVIS scan prediction, Ultron's +10% drain).
* **Resistance** (`IronManPassives`): every suit's `.resistance(level)` (I; II for the Mk IX; none for the Hulkbuster) as an
  infinite ambient effect with the WHOLE suit on (the Centurion's used to need only the chestplate). Our hidden ambient
  instance is replaced when the level changes (Mk IX -> Mk I) and removed the tick a piece comes off; a potion at least as
  strong is never touched. The special passives stack on top: Mk IV water, Mk V stealth, Centurion Energy Absorption,
  Mk VIII Radiation Shielding / life support, Mk IX fire immunity.
* **Repairs.** `IronManSuitPlatformBlockEntity.REGEN_INTEGRITY_PER_SECOND` = **10** and `IronManEnergy.platformIntegrityPerSecond`
  returns it for every suit (was 25/s for the Mk I-III, 5/s for the rest; `MIRROR_SUIT_REPAIR_PER_SECOND` removed). Standing
  suit `INGOT_REPAIR` **100**, `BLOCK_REPAIR` = 9 x = **900** (iron block). The Suit Crate's ingot stays 4% of max. The
  out-of-combat self-repair of the Mk VII / VIII / IX (8 / 15 / 12 per s) was not part of the request and is unchanged.
* **Saved integrity -- rescaled proportionally, not just clamped** (a suit at 50% stays at ~50%; a Mk I at 4000 / 4000 reads
  600 / 600). One helper, `IronManEnergy.rescale(suitId, value, writtenMax)`: `writtenMax` null = the 0.17.6 pool
  (`LEGACY_MAX_INTEGRITY`, all ten suits); the result is clamped to [0, max].
  * Stacks: `stackIntegrity` reads `SUIT_INTEGRITY` against its stamped `SUIT_INTEGRITY_MAX` (absent = 0.17.6 pool);
    `IronManHandEquip.stampWorn` restamps worn pieces whose stamped max is stale.
  * Worn pool: `TonyStarkState.hullMax` (misc group, `hull_max`, server-only) records the max each `suitIntegrity` entry was
    written against (`setIntegrity` records it). `migrateHull` (every tick from `IronManSuitTicker`, a few map reads once
    current) rescales any entry whose recorded max differs; no record = the 0.17.6 pool, or the 0.17.7 testing pool
    (`TESTING_MAX_INTEGRITY` 4000 / 4500 / 5000) for ids still in the old `hullScaled` set (only read now, cleared after).
    `integrity()` also never returns more than today's max, even for the tick before the migration.
  * Entities: `IronManSentryEntity`, `IronManDroneEntity`, `HulkbusterCrateEntity` and the `HulkbusterOrbit` slots now save
    `IntegrityMax` beside `Integrity` and rescale on load (no key = the 0.17.6 pool).
  Any later change to a suit's max migrates the same way, with no new code.
* **Armour materials** (`IronManArmorMaterials`): `mark_2` 3/8/6/3 t2.5 -> 4/9/7/4 t3, `mark_v` toughness 3 -> 2.5; the rest
  already matched. The Repulsor item still has no durability (`new Item.Properties()`, its own no-layer material) -- checked.
* **UI.** Stat rows (`IronManComicText.stats`: I page, Guidebook, Workbench): "Absorbs of each hit" = "None -- the suit loses
  the damage you take" (Hulkbuster: "All -- the suit takes every hit, you take none") + a new "Resistance (full suit)" row
  (I / II / None); the separate Resistance row and bullet in `IronManSuitPage` are folded into it, and the first passive
  bullet is `passive.mirror` (armour / toughness / Resistance / max) or the new `passive.shield` for the Hulkbuster.
  Compare panel: the Absorb stat is replaced by **Armour** (`screen.projecthero.suit_call.cmp.armour`, the full suit's
  points). The suit-call cards, platform screen and Gantry list drop their dead absorb-share bar branch (every suit has a
  reactor, so that row is always the reactor). HUD: the integrity bar and "Hull x/y" read the new maxima (no absorb share
  there since earlier in 0.17.7). JEI: every suit's four pieces get an info page with its armour, toughness, Resistance and
  integrity (`projecthero.jei.ironman_armour` / `_shield`). Guidebook / lang: the integrity / armour-rules / platform /
  screens pages, every suit body that quoted an absorb % or an old pool, the repair-rate strings (5 -> 10) and the
  standing-suit iron numbers.
* **Tests:** `IronManEraOneArmourGameTests` rewritten for all ten suits (the table, Resistance on / off / swap / potion kept,
  wearHull exact for every suit, a real `hurt` = health lost == integrity lost for the nine mirror suits, the Hulkbuster
  pilot takes none, stacks / worn pool / entity rescale, repair rates); old absorb / pool / repair-rate asserts updated in
  `IronManComicV0161`, `IronManEraOneCore`, `IronManV01427Mark12`, `IronManV0153`, `IronManMk67V0154`, `IronManMark8V0159`,
  `IronManMk9Inferno`, `IronManHulkbusterFixes`, `IronManUiV01421`, `IronManV01427Platform`, `IronManV01430`,
  `IronManEquipMeleeV0177`, `HeroPack`, `RepulsorTrialV0159`, `EraOneMk12`, `EraOneMk4`, `EraOneMk3AttacheAnim`.

## v0.17.7 -- Subdermal Micro-Repeaters (user)

User: "Player equips these to their gear slot in the shift+N menu. this item lets the player call a suit from mark 6 and up to their
location ... the suit first steps out of the suit platform and then breaks up into 12 parts ... These armour pieces fly towards the player
and attach themselves randomly but it always ends with the faceplate last ... similar to how its done with the mk42 in iron man 3."

* **Item** `micro_repeaters` (`gear/MicroRepeatersItem`, epic, stacks to 1, no durability): Stark Gear slot only (`StarkGear.isGear` /
  `hasRepeaters`; right-click wears it and swaps out what was there). Recipe: Stark Circuit, 2 Ender Pearls, 2 Redstone, 4 Iron Nuggets.
  Never used up, no Phoenix. Lang `item.projecthero.micro_repeaters(.tooltip*)`, JEI info `projecthero.jei.micro_repeaters`, Guidebook
  section `micro_repeaters` in the Iron Man chapter. Icon: `scratchpad/micro_repeaters_icon_v0177.js`.
* **Which suits:** `MicroRepeaterCall.SUITS` = Mk VI (`mark_2`), Mk VII Centurion (`mark_6`), Mk VIII Space (`mark_vii`), Mk IX Inferno
  (`mark_9`) -- `StarkGear.canCall(player, id)` with the repeaters worn. **The Hulkbuster (`mark_8`) is left out on purpose**: it keeps its
  own Veronica orbital drop, and its 3-block body does not split into twelve player-sized parts. Refusal `message.projecthero.micro_repeaters.mk6_only`
  (via `StarkGear.refuseCall`), and `...none` when nothing Mk VI+ is in reach; the call picker greys other suits with
  `screen.projecthero.suit_call.repeaters_mk6_only(_hint)`.
* **Keys:** plain C with no suit on = `IronManSuitCall.repeaterCall` (v0.18.11: this moved to **H** -- see "The H key" at the end) (after carried-suit auto-equip) -> `callBest` (bound platform first);
  Sneak+C opens the picker with the repeaters on. Every existing call rule still applies (Era I Gantry-only, transition checks, cost).
* **Server** (`suit/MicroRepeaterCall`): hooked at the top of `IronManSuitCall.deliver` -- so the near call, the far/unloaded call (after
  its travel wait, platform loaded by ticket) and the quick call all use it -- when the repeaters are worn, the suit is on the list and
  the platform holds all four pieces (a partial rack / pack pieces fly in the old way). The four real stacks leave the rack at once
  (home-tagged, stamped) into `ModAttachments.MICRO_REPEATER_STACKS` (persistent, on the player -- never a static map); the timetable
  goes into `MICRO_REPEATER_CALL` (persistent, synced to all): suit, start tick, order seed, flight ticks, step-off flag, pad, origin, the
  pad's facing, an equipped mask. Energy / integrity from the rack become the worn pool (`chargeCall` as usual). The ordinary suit-up
  transition runs alongside (abilities, flight and armour slots locked, `POSE_RECEIVE` arms out, `finish` seals the faceplate). Each real
  item goes on whole (`receivePart(..., false)`) the tick its last part has finished building (`Timing.equipAt`), so the helmet is
  always last. Latch clank + sparks, launch whoosh, servo per part are server sounds.
* **Timetable** (`suit/MicroRepeaterSchedule`, shared): parts HELMET, FACEPLATE, CHEST, BACK, R/L SHOULDER, R/L GAUNTLET, R/L HIP,
  R/L BOOT (helmet item = helmet + faceplate; chestplate = chest, back, shoulders, gauntlets; leggings = hips; boots = boots). Order =
  the other eleven shuffled by the seed, faceplate appended. Step-off 24 ticks (walk 0-14, burst 14-24) when the pad is loaded,
  entity-ticking and within 64 blocks; else the parts start 28 blocks out along the pad's bearing, 10 up. Flight 10 + 0.5/block
  (14-30 ticks); arrivals 5 ticks apart; build 18 (3 latch + 15 unfold); the faceplate never latches before the helmet shell is done + 2.
  Near call ~ 6 s.
* **Safety:** logout / dimension change / a join with a saved call -> `finishNow` (everything still on its way goes on, transition ends
  next tick); death -> `onDeath` (what was on its way drops where they died like the worn pieces, or into the kept inventory with
  keepInventory); a second call while one runs is refused (`applies`). Nothing static on the server.
* **Client** (`client/ironman/MicroRepeaterClient`): the walking suit is an armour stand wearing fresh copies of the four pieces
  (legs swinging), drawn at the pad when the client has that chunk; at 14 it vanishes and twelve blocks pop out of its body and compact
  (2.2x -> 1x of a 0.17-block cube in the part's own texture with a cyan seam cross), hover until their launch, then fly a quadratic arc
  (lifted, swayed per part) to the part's latch point, tumbling (900 deg dying out) and turning to the body yaw; smoke + spark trail.
  On the body (`MicroRepeaterClient.Layer`, in the bone's posed frame): the block jolts onto the latch point, then shrinks into the
  first plates while the part unfolds -- every face of its region of the skin box split into 2 px tiles, base layer (0.05 px) and outer
  layer (0.25 px; 0.5 on the head), vanilla box UVs, each tile growing out of its edge nearest the latch, timed by a sweep score:
  gauntlet = latch on the outer side of the hand, wrap the hand, then roll up the forearm; shoulder = top cap then down the upper arm;
  chest / back = out from the reactor / spine; hips = outer side of the hip, down the thigh; boots = from the heel up; helmet = back to
  front; faceplate = swings down on its top edge (-112 deg -> shut, a small bounce) and the glowmask eyes light. First person: the arm's
  shoulder / gauntlet on your own hand (`PlayerRendererHandMixin`). The skin's outer layer is hidden under latched parts
  (`PlayerModelMixin` -> `hideOverlays`). A slot's parts stop drawing once its item is worn AND showing (`IronManSuitReveal.progress`).
* **Tests:** `IronManMicroRepeaterGameTests` -- gear slot only, Mk VI+ only + Hulkbuster refused + text widths, 200 seeds random with
  the faceplate last and the timing rules, the whole call (helmet last, 600 integrity + energy kept, never a piece lost / duplicated),
  far origin on the bearing, logout / dimension finish + no second call, death drops, partial rack.
* **Films:** `docs/screenshots/v0177/micro_repeaters/` (MP4 + frame sheet each). Harness `scratchpad/MicroRepeaterHarness.v0177.java.txt`,
  installer `scratchpad/v0177/micro_repeater_harness.js`, encoder `scratchpad/v0177/micro_repeater_films.js`. Reference beats and the
  side-by-side with the film frames stay in the scratch folder only.

## v0.17.7 -- Mk IX Inferno moveset (user-approved)

The Mk IX Inferno (`mark_9`, an Era II suit) is off the shared comic kit and has its own move class like the Mk VII / Mk VIII:
`ability/era1/EraTwoMk9Moves` (handlers registered through `IronManEraOne`, ids `e2mk9_*`, every number a named constant there; running
state is the class's own UUID map / position lists, cleared by `ServerStateReset` and on logout). The kit row is `IronManComicKit`
`kit6("mark_9", ...)` (reads those constants; the overload id is registered outside the kit for its name / energy / cooldown). Removed:
`ability/IronManMark9` (the heat sink, Hot Plating, saturation lock, Lava Geyser, Eruption, Firestorm, the nova Heat Dump) and every `mk9_*`
kit id, router branch and lang key (`hud.projecthero.ironman.comic.mk9_*`, `projecthero.guide.iron_man.comic.mk9_*`,
`hud.projecthero.ironman.heat_sink*`, `message.projecthero.ironman.mk9.*`, `hud.projecthero.vanilla.ironman.heat_sink`). Old cooldown keys
expire, a stale binding resolves by slot. The user chose the Heat bar and the Hellfire Nova and left the damage numbers for later: they are
placeholders at or above the Mk VIII's.

| Key | Move (id) | Numbers (placeholders) | Energy | Heat |
|---|---|---|---|---|
| R | Fire Blast (`e2mk9_fire_blast`) | 18 + 4 s fire to the first thing on the aim (40 blocks), shoved; random hand (`RepulsorArm`); beam kind 36 (orange-pink bolt); cd 0.75 s (user: every Repulsor Blast from the Mk VI up) | 10 | +4 |
| Shift+R | Inferno Stream (`e2mk9_inferno_stream`, HOLD) | a 10-block flamethrower beam from the palm: 12 + fire to everything in an 18-degree cone every 0.5 s; no cooldown; `BeamClash.report` every live tick (nothing hit while `locked`); beam kind 37, hidden by `BeamClashClient.hidesFrom` | 5 + 8/s | +15/s |
| G | Magma Fist (`e2mk9_magma_fist`) | 3 ticks after the press: 22 + fire to the target 4 blocks out (shoved), 8 + fire to everything else within 2.5 of the fist; cd 1.5 s | 12 | +6 |
| Shift+G | Molten Lash (`e2mk9_molten_lash`) | 4 ticks after: the nearest enemy in a 10-block, 30-degree cone takes 18 + fire and is yanked to you at 1.1 b/t (bosses x0.2); cd 5 s | 15 | +6 |
| Z | Magma Bomb (`e2mk9_magma_bomb`) | a lobbed virtual bomb (1.1 b/t + gravity) bursts on a block / mob / at 3 s: 24 within 3.5, then a burning patch r 2.5 for 5 s (4 every 0.5 s; x1.5 if thrown White-Hot); cd 6 s | 20 | +8 |
| Shift+Z | Hellfire Nova (`e2mk9_hellfire_nova`, ULTIMATE) | needs >= 50 Heat (refused, free, no cooldown otherwise). Dumps ALL Heat (White-Hot counts as a full bar and ends with no overheat) into a 1.5 s fire tornado round you (4 + fire and a pull every 0.5 s within 10), then explodes within 10: `novaDamage` = 20 + 0.5 x Heat spent (45 at half, 70 full), x1.5 White-Hot (105); shove 2.2 / lift 0.9; cd 60 s | 40 | dumps all |
| X | Afterburner (`e2mk9_afterburner`) | 1.8 b/t along the look for 8 ticks (grounded: never down); every tick drops a trail patch r 1.2 for 3 s (4 every 0.5 s, x1.5 White-Hot); cd 3 s | 12 | +5 |
| Shift+X | Eruption Leap (`e2mk9_eruption_leap`) | launch 1.4 up (in lava: driven up 1.0 a tick until the feet clear, max 24 ticks, then the kick -- the old Lava Geyser drive); 12 ticks later (or at the top) a 2.5 b/t slam; landing: 20 + fire within 5, then 6 geysers on a 4-block ring (geyser 0 straight ahead): 10 + fire within 1.6 of each and launched 1.2 up (bosses x0.2); no fall damage for 5 s; cd 10 s | 25 | +10 |
| V | Thermal Siphon (`e2mk9_thermal_siphon`) | up to 12 sources within 8: burning mobs (put out, 6 damage), fire blocks (removed -- never placed), lava / magma / lava cauldrons / lit campfires (stay), the suit's own burning patches (go out); each gives 10 reactor energy and 6 Heat (max 40 Heat a use); refused, free, when nothing is hot; cd 8 s | free | +6 / source |
| Shift+V | Heat Dump (`e2mk9_heat_dump`) | an 8-block, 35-degree steam cone: 10 + 0.2 x Heat vented and Blindness 3 s; non-boss mobs on you drop you; vents ALL Heat and ends White-Hot with NO overheat; cd 8 s | 10 | vents all |
| hold C | Reactor Overload (`e2mk9_c` key, `e2mk9_reactor_overload` cooldown) | held 1 s: the shared Era I overload (next hit x2); a tap does nothing (like the Mk VII); own cd 20 s; in `skipsEnergyGate` | 60 | -- |
| Shift + hold C | Sentry Mode | unchanged (`SentryShiftC`); the sentry's Fire Blast is now `EraTwoMk9Moves.sentryFireBlast` (18 + fire, splash 8, beam kind 36) | free | -- |

**Heat** (`EraTwoMk9Moves.heat` server, synced into the existing `ModAttachments.IRON_MAN_HEAT_SINK` float for the HUD; White-Hot / overheat
ends synced as `abilityReadyAt` keys `mark_9/e2mk9_white_hot_until` / `e2mk9_overheat_until`, the stream as `e2mk9_stream_on`):
* 0-100. Fire moves add the Heat in the table; standing in lava +15/s, in fire / on magma / a lit campfire +8/s; otherwise it cools 2/s (8/s
  in water or rain; no cooling while the stream burns). A blaze / ghast fire hit the plating shrugs off adds 1.5 per point
  (`onFireShrugged`, from `IronManDamage`).
* **White-Hot** at 100: 10 s (`WHITE_HOT_TICKS`), `fireMultiplier` x1.5 on every fire move, and each fire move's impact leaves a burning
  patch (r 1.5, 3 s, 3 every 0.5 s). The bar then reads the time left and ignores new Heat. White-Hot embers round the chest.
* **Overheat**: White-Hot running out locks every Mk IX move for 3 s (`OVERHEAT_TICKS`; the `guarded` handler wrapper refuses with no
  cooldown / energy, the stream is choked) and empties the bar; no Heat builds meanwhile; smoke off the suit. Heat Dump or the Nova
  before it runs out = no overheat (my call: the Nova counts as a vent too, since it dumps the whole bar).
* **Burning ground and geysers are visual fire + damage only** -- no fire or lava block is ever placed (the user didn't pick that option,
  so it is the default). Patches are `Patch(owner, dim, centre, radius, born, until, damage)` records; never the owner / squad / pets
  (`EraOneMk34Access.around` / `burn` -> `HeroTargets`).

**Passives:**
* **Inferno Plating**: the existing full-suit fire / lava immunity (`IronManDamage.fireProof`), kept.
* **Lava Diving** (`client.ironman.IronManMk9Client`): the swim through lava is now the suit's own flight speed (`lavaSwimSpeed` = 15 b/s,
  35 sprinting; was 8 b/s); suit flight already flies through lava at full speed (the directional flight replaces vanilla's travel, so the
  swim steps aside while flying). Clear vision: `FogRendererMixin` pushes the lava fog to the render distance (start 0.75 x far, end far;
  was 24 blocks) while `clearLavaVision` (the whole suit).
* **Heat Shield** (`heatShield`, every tick): any `Fireball` (ghast `LargeFireball`, blaze / dispenser `SmallFireball`) within 3 blocks
  heading at the full suit, not the wearer's or a squadmate's, flies back at its shooter x1.25 (or back the way it came) and becomes the
  wearer's.
* Flight 15 / 35 / 55 (`IronManSprintBoost.register("mark_9", 55)` moved here from `IronManEraOne`), melee 7, Resistance II, repairs 12/s
  out of combat -- unchanged.

**Poses** `IronManAbilityFx.MK9I_*` 340-350 (`isMkNineInfernoPose`; 310-330 are the Mk VIII's): client `IronManInfernoPose` (palm thrust
with recoil either hand, the flamethrower brace, the palms-up tornado stance, the burst, streamlined dash, ground-blasting launch, overhead
slam dive, two-palm steam push, the overload charge). The Magma Fist / Molten Lash / bomb lob / siphon / slam landing reuse `MK9_*`
120-126. Drawn FX: beams 36 / 37 in `IronManAbilityVisuals` / `IronManBeamClient`; the Afterburner reuses the hot dash rings, the Nova burst
the eruption rings, the overload the Mk I charge; everything else is server particles in the skin's pink-red / orange.

**HUD / pages:** a **Heat** Meter row under Reactor (always shown in the Mk IX): amber, orange from 50%, red from 85%; White-Hot = a white /
pink flashing bar draining over 10 s with the seconds left and a **WHITE-HOT** pill; overheated = a blinking red bar counting the lockout
and an OVERHEATED pill, every key box washed red. The R box glows orange while the stream burns; the Shift+Z box lights with a **NOVA** tag
once the bar is half full; the C box fills over the 1 s hold with the overload's cooldown on its lower bar; move list row "hold: Reactor
Overload". The old HEAT SINK meter is gone. I page / Guidebook (`IronManSuitPage`, from the kit): the hold-C overload line, the stream /
Nova / Heat Dump extras (`projecthero.ironman_page.move.e2mk9_stream` / `_nova` / `_dump`); lore / passive / wear / hud / tips / guide body /
spec-sheet special rewritten. JEI: an info page on the four Mk IX pieces (`projecthero.jei.ironman_mark_9`, `.heat`, `.passives`).

**Tests:** `IronManMk9MovesetGameTests` (kit table, old ids gone, numbers >= the Mk VIII's, melee 7, 15 / 35 / 55; Heat from a blast /
the stream / lava as step sizes, cooling, blaze hits, suit off; White-Hot x1.5 on the Magma Fist + burning ground + no fire block; overheat
lockout vs Heat Dump; the Heat Dump cone + Blindness + scaling; the Nova's half-bar refusal (no cooldown / energy), 60 -> 50, White-Hot 105
and no overheat, the blast's number; Thermal Siphon; fireball deflection; Lava Diving speeds + clear vision; Fire Blast, lash yank, bomb
patch, trail, geyser launch, state reset; the stream's BeamClash report + damage ticks; hold-C overload; UI text widths; Fire Blast cooldown 0.75 s).

**Films** (`docs/screenshots/v0177/ironman_mk9/`, MP4 + frame sheet each, plus stills): every move, the Heat Shield, the HUD (Heat / NOVA ready, White-Hot, overheated), and the Nether clips `lava_dive_fp` (first person: clear vision through lava), `lava_dive`, `lava_fly`, `lava_leap`. Harness `scratchpad/InfernoFilmHarness.v0177.java.txt`, encoder `scratchpad/v0177/inferno_films.js`. In the third-person-back stream clip the beam is mostly hidden behind the suit; the burning husks and the Heat climbing show it working. Updated:
`IronManEraTwoEnergyGameTests` (C = `e2mk9_c`, Shift+V = Heat Dump, the lash on Shift+G), `IronManFixesV0167GameTests` (the lava drive is
the Eruption Leap's; the Heat Dump squad test as a forward cone), `IronManSentryMk89GameTests` (Fire Blast 18). Deleted:
`IronManMk9KitGameTests`.

## v0.17.7 suit item icons, alternating repulsor hands, the dive lean

User: "update the iron man armour textures to make the new suit models please", "instead of making a 50% chance for which hand
shoots a repulsor just make it alternating hands please", "players stand up straight when flying straight down instead of leaning
down, please fix that".

* **Suit item icons cut from the armour textures** (`node scratchpad/v0177/im_suit_icons.js`; `make_im_suits.js` runs it at
  its end, so re-skinning a suit refreshes its icons). Every suit texture is a 64x64 player-skin layout, so each 16 px icon is a
  small front view of the worn pieces (base layer + outer layer composited) in the old icon style -- vanilla armour silhouettes,
  top-left light on the inner edge, a 1 px outline tinted from the neighbouring colour: helmet = head front widened 8 -> 12 (edge
  and centre columns doubled, so the eyes stay one texel; forehead / chin rows doubled), rounded top corners and a tapered chin;
  chestplate = the torso front 1:1 (the reactor exactly as worn) + the three inner columns of each upper arm as shoulders, a
  neck notch; leggings = the torso's two belt rows widened to 10 + both legs' fronts (rows 0-9) with the crotch gap; boots = the
  shins' lower fronts (rows 4-11) + a two-texel outward toe. The Mk IV helmet is drawn 10 px inside its glass dome (rim, glints,
  gold collar). Item prefix -> texture: mark_1 / mark_1_v2 / mark_3 = `mark_iii` / mark_4 / mark_5 = `mark_v` / mark_2 (Mk VI) /
  mark_6 (Mk VII) / mark_7 = `mark_vii` (Mk VIII) / mark_9 / mark_8 = **`hulkbuster_body.png`** (the Hulkbuster as worn). The Hulkbuster gets BULKY shapes (user: "make the hulkbuster
  icons look bulkier"): a 14-wide helmet with a heavy collar, a 10-wide chest with long two-column arms and raised shoulder
  pads, 5-wide legs under a 12-wide belt, tall boots with broad toes and a dark sole (`*Bulky` in the script).
  `icons_v0167.js` now writes only the two creative-tab icons (pass `--old-suit-icons` to put the stale palettes back -- don't).
  JEI, the Guidebook, the Call Armour / suit screens and the creative tab draw the item textures directly, so they follow with
  no other file; no prebuilt preview image used the icons. Sheet: `docs/screenshots/v0177/im_icons_hands_dive/icons_old_vs_new.png`
  (`im_suit_icons.js --sheet <oldDir> <out.png>`).
* **Alternating repulsor hands**: see "Alternating repulsor arm" above (`RepulsorArm.pick` alternates per player; the hand
  rides the existing left / right pose ids, so the shooter's own client and every viewer draw the same arm and palm glow).
* **The dive lean** (`Mk3FlightLook.pathWeight` / `alongPath`, `IronManMk3Flight`): a straight-down dive has no horizontal
  speed, so the forward-speed lean and the sprint pose (both need forward speed) gave nothing and the hover weight was full --
  the body stood upright. Now a steep, fast path lays the body along it whatever the forward speed: `pathWeight` = smooth in
  total speed (0.15 -> 0.45 b/t) x smooth in path pitch (15 -> 65 degrees), `alongPath(dive)` = 90 + dive (0 straight up, 90
  level, capped 170 head-first straight down), blended into `targetLean` after the sprint lean and before the brake / landing
  flare (both still win), and it takes the hover weight off (no hover bob or palms-down hover limbs in a dive). Eased (0.2 in /
  0.14 out) with the lean easing at the fast 0.24 rate while it holds. The Hulkbuster's shallow lean scale (x0.5) gives way to
  the path too (`lerp(path, tuning.lean, 1)`), so it dives head-first like the rest; the Mk I's rocket hops and the Mk II's glide
  (air moves) keep their own sprint-on-a-dive rule. Straight up already stood upright (= along the path) and still does; a slow
  sink / descent onto the ground (under 0.15 b/t) stays upright. Arms stay down at the sides (limb poses unchanged).
  Gametest `EraOneMk3GameTests.steepDiveLeansDownAlongThePath` (straight down > 150 degrees, the lean never drops and never
  jumps more than 25 degrees per 5 degrees of pitch from level to vertical, straight up upright, slow sink / hover / level no
  path, flare still wins, the 5-argument lean unchanged). Films (harness `scratchpad/IronManDiveHandsHarness.v0177.java.txt`,
  `im_dive_hands_harness.js install [--before]`, `im_dive_hands_films.js`) in `docs/screenshots/v0177/im_icons_hands_dive/`.

## v0.17.7 -- Micro-Repeaters round 2: slower build, picker, sentry calls, distance cost / ETA (user)

User: "make the micro thruster suitup slower, it should also open a menu to choose a suit to call, should also be able to call suits
that are in sentry mode, it should drain energy based on how far the suit was called from and also take longer to reach you based on
how far you are from the suit ..."

* **Slower** (`MicroRepeaterSchedule`): step-off 24 -> 36 ticks (walk 14 -> 22), arrival gap 5 -> 9, latch 3 -> 5, unfold 15 -> 28, visible
  flight 16 + 0.6 / block in 24..56 (was 10 + 0.5 in 14..30). A suit next to you takes ~10 s.
* **Source kinds** (`State.kind`): `KIND_PLATFORM` (walks off its pad), `KIND_SENTRY` (a standing sentry powers up -- small lift and
  shiver -- and comes apart where it stands; since v0.18.11 piece by piece, see "Real flight of called armour"), `KIND_FAR` (more than 64 blocks, or not entity-ticking: the parts travel unseen for
  `travelTicks` = 0.45 / block beyond the 28-block far origin, at most 600 = 30 s, then come in from the source's bearing). The State
  codec gained `kind` / `travel` (optional, so an old saved call still loads); `stepOff()` is now `kind != FAR`.
* **Unloaded platforms** with the repeaters on skip the old courier travel wait: `callFromPlatform` loads the pad through
  `IronManChunkTickets.loadPlatform` and starts the call at once -- the travel time lives in the timetable (one ETA, shown up front).
* **Energy by distance** (`MicroRepeaterSchedule.costFraction`, `MicroRepeaterCall.costFraction / refuseLowPower`): 3 % + 1 % per 40
  blocks of the called suit's capacity, at most 30 %, taken when the call starts (replaces the Mk VIII's flat 10 % for these calls). A
  suit that cannot pay stays where it is: `message.projecthero.micro_repeaters.low_power`. The start line is now
  `...incoming_eta` (distance, seconds, cost).
* **Sentry calls** (`MicroRepeaterCall.sentries / sentryCallable / callSentry`): your own whole, idle, un-crated, un-wrecked Mk VI+
  sentries in loaded chunks of your dimension, youngest first. `packIntoCrate()` hands over the four stamped stacks (reactor charge +
  integrity) and removes the sentry, so there is never a copy left behind.
* **Picker** (`IronManSuitCall.repeaterOptions / openRepeaterMenu`, `IronManSuitListPayload.SOURCE_SENTRY` = 3): racked (loaded or
  registry), sentry and carried suits. Cards: location line `screen.projecthero.suit_call.repeater_where` ("Rack 42m 9s" / "Sentry
  ..."; gold for a sentry), the trip's cost in orange beside the energy % (`-5%`), and a card that cannot pay is greyed with
  `repeater_low_power` ("Needs 12% power"). ETA = `MicroRepeaterSchedule.etaTicks` (same timetable as the server).
* **Keys** (`IronManSuitCall.repeaterKey`, run first from (v0.18.11: this moved to **H** -- see "The H key" at the end) `unsuitedC` and from `IronManAbilityManager` before the Centurion sentry keys),
  unsuited with the repeaters worn:
  * **Shift+C** = the picker, always (a suit out on sentry duty or not).
  * **C** = the Hulkbuster Uplink (unchanged) -> else the sentry you last stepped out of comes back as twelve parts -> else a carried suit
    goes on (unchanged) -> else (everything racked) the picker.
  * Mid-call, C / Shift+C do nothing. Without the repeaters every C behaves as before.
  * **Coexistence:** suited keys are untouched (hold C Reactor Overload, Shift + hold C Sentry Mode, the kits). With the repeaters on, the
    unsuited sentry keys move off C: a sentry's mode is cycled with Sneak + right-click on it, and its plain right-click still lets you
    walk back in. A platform mid stow / intake / fold is skipped (`applies`), an active call or suit-up blocks a second one, the Hulkbuster
    keeps Veronica.
* **Tests** (`IronManMicroRepeaterGameTests`, 11): + `distanceSetsTheCostTheTravelAndTheEta` (3 % / 13 % / cap, travel steps, ETA grows
  with distance and is over 7 s next to you, 2 % power refused, text widths), `cCallsTheSentryYouSteppedOutOfBackInTwelveParts` (picker
  lists sentry + rack, Shift+C calls nothing, C calls the sentry, sentry gone, 4 pieces, integrity kept, the racked suit untouched),
  `cWithEverySuitRackedOpensThePicker`.
* **Folded panels, not cubes** (user: "I dont want the suit pieces to fold into cubes, it should basically segment itself into the
  different parts and then fold into the flat suit model faces, give it slight width just for realism and then those pieces fly to the
  correct part of where it would show up on the players body ... and then the armour should fold out and build itself onto the
  player"). `MicroRepeaterClient`: every part has a main face (`mainFace`: helmet back, faceplate front, chest front, back, shoulder
  top, gauntlet / hip outer side, boot heel). `drawFolded(f)` draws the part at fold `f`: 0 = all its plates in place, 1 = only the
  main face's plates plus a 1.1 px backing (back + four edges, the face's own texels, shaded) -- the flat panel. At the burst
  (`STEP_WALK`) each part appears whole where it was on the standing suit and folds flat over `FOLD_TICKS` (10) while drifting out;
  it hovers until its turn, then flies to its main face's spot on the posed body (`recordModelPoints` now stores the face centre and
  the bone's rotation), its rotation slerping from the suit's to the body part's (`frameRot` = entity turn * model flip * bone) with a
  tumble that dies out, so it lands exactly in place; then the other plates fold out of it in the sweep order (`pl.main` plates stay
  put). The faceplate lands flat over the face with a small settle (no 112-degree visor swing any more) and the eyes light. The old
  cube (`drawCube`) is no longer drawn.
* **Films:** `docs/screenshots/v0177/micro_repeaters/` -- `picker_*`, `still_picker.png`, `mark_vii_sentry_recall`, `mark_6_far200` and
  the slower `mark_6_side / front / threequarter / gauntlet / fp`.

## v0.17.7 -- Hulkbuster moveset, six-part damage and Veronica pods (user-approved)

The Hulkbuster (`mark_8`) is off the shared comic kit and has its own move class like the Mk VII / VIII / IX:
`ability/era1/EraTwoHulkbusterMoves` (handlers registered through `IronManEraOne`, ids `hbm_*`, every number a named constant there;
running state is the class's own UUID map, cleared by `ServerStateReset` and on logout). Kit row `IronManComicKit` `kit6("mark_8", ...)`.
Removed: every `mk8_*` kit id, its handlers / constants in `IronManComicMoves` (punch combo, Rocket Fist, Pile Driver, Earthquake Stomp,
grab & pound / throw, the channelled mega beam, the old Palm Cannon, the C brace-or-sentry, the worn suit's whole-suit Replacement Pod call),
the `HB_*` pose ids 100-111 (the landings 112 / 113 stay), `HulkbusterFistEntity` / `HulkbusterFistRenderer` (the entity id
`hulkbuster_fist` is now `hulkbuster_debris`; both are never saved), the old clips (`punch_combo`, `rocket_fist`, `pile_driver`,
`earthquake_stomp`, `grab`, `chest_beam`, `palm_cannon`, `replacement_pod`) and the lang keys `hud.projecthero.ironman.comic.mk8_*`,
`projecthero.guide.iron_man.comic.mk8_*`, `message.projecthero.ironman.hb_part.offline_arm / _leg / _head`. Old cooldown keys expire, a
stale binding resolves by slot. The damage numbers are placeholders for the user. Melee 15 (unchanged).

| Key | Move (id) | Numbers (placeholders) | Energy |
|---|---|---|---|
| R | Palm Repulsor (`hbm_palm_repulsor`) | 24 to the first thing on the aim (40 blocks, 0.9 wide), shoved; alternating palms (`RepulsorArm`), fires 3 ticks after the press (the clip's shot frame); a missing arm's turn goes to the other palm; cd 0.75 s | 12 |
| Shift+R | Palm Cannon (`hbm_palm_cannon`, HOLD) | both palms charge 1 s (`CANNON_CHARGE_TICKS`); the release fires one piercing blast: 60 to everything on the line (48 blocks, 1.6 wide), 14 within 3 of the end, recoil 0.45; released early = fizzles free; held 5 s = fires by itself; one arm x0.6; cd 8 s (on the release) | 40 |
| G | Hammer Combo (`hbm_hammer_combo`, HOLD key) | one blow per press: right jab, left jab (18 each, a 4.5-block 35-degree cone, hit on tick 6), then an overhead hammer-fist (hit on tick 12): 32 to everything within 3 of the impact, knocked down (slammed, Slowness IV + stun 1.5 s); next press within 1.5 s or it starts over; min gap 8 / 22 ticks; a missing arm's jab comes from the other fist, the hammer x0.6 with one arm | 8 a blow |
| Shift+G | Grab (`hbm_grab`, HOLD) | seize the mob in front (5 blocks, not bosses) in the free hand (right first); held beside the shoulder; while held: **G tap** = pound into the ground (16, hit on tick 9, 0.7 s apart), **G held 8 ticks** = the throw wind-up, **release** = throw where you look (2.6 b/t, 20, +14 when it smacks into a wall / the ground); drops after 8 s; cd 8 s | 20 |
| X | Thruster Charge (`hbm_thruster_charge`) | 1.6 b/t along the ground for 12 ticks; 20 to everything within 2 of the front, thrown ahead / aside; cd 4 s | 15 |
| Shift+X | Thruster Slam (`hbm_thruster_slam`) | launch 1.6 up for 10 ticks, then dive 2.4 b/t at the aimed spot (max 40 ticks); impact 34 within 8, launched 1.0; crater radius 2 only with mobGriefing + the terrain config (`AbilityHelpers.canGrief`); no fall damage 5 s; cd 12 s | 35 |
| Z | Ground Pound (`hbm_ground_pound`) | both fists down (hit on tick 12): 26 within 6, knocked up 0.9 and out 0.6; one arm x0.6, none = offline; cd 8 s | 30 |
| Shift+Z | Missile Swarm (`hbm_missile_swarm`) | from tick 16, one every 2 ticks: 10 mini-missiles climb out of the shoulder pods (harmless, 8 ticks), then a warhead falls from 14 up onto its spot (golden-angle spiral over a 4.5-block area round the aim): 12 + 6 within 2.5, no terrain; no helmet = the area x1.8 and the aim wanders; cd 15 s | 40 |
| V | Veronica Uplink (`hbm_veronica_uplink`) | the most damaged part (> 5%, gone parts first) blows off and a part pod is called (a pod charge, no energy). The part goes with what was left of it (its remaining integrity leaves the pool); the new one brings its whole share back. The chest swap is the exception: it never shuts the suit down (the chest stays working until the new one docks). Refused, free: nothing damaged / a pod already coming / no charge; cd 5 s | free |
| Shift+V | Hydraulic Brace (`hbm_hydraulic_brace`) | 5 s: 70% less damage (`IronManComicState` brace, `BRACE_FACTOR` 0.3) and knockback resistance 1 (`hulkbuster_brace` modifier); the crossed-arms clip; cd 20 s | 15 |
| C tap | Chest Mega-Beam (`hbm_c` key, `hbm_mega_beam` cooldown) | the plates open 16 ticks, then 60 ticks of beam (48 blocks, 2.4 wide, pierces): 14 every 4 ticks, sweeping +35 degrees right -> -35 left -> 0 (`sweep(t)`, the `mega_beam` clip's waist turn); `BeamClash.report` every live tick, the timer waits while `locked`; cd 45 s | 80 |
| hold C | Reactor Overload (`hbm_reactor_overload`) | held 1 s: the shared Era I overload (next hit x2); own cd 20 s | 60 |
| Shift + hold C | Sentry Mode | `SentryShiftC` (0.5 s) -- the Hulkbuster was added to its suits (it was plain hold-C). **The Shift + hold C fold into the drop crate is gone** (the two shared the key); to send the suit to orbit, step out into Sentry Mode and use the Uplink on it (the existing recall) | free |

The C kit move is `Move(hbm_c, HOLD, 0, 0, BEACON, cooldownKey = hbm_mega_beam)`, so the HUD's C cell shows the beam's cooldown; the hold fills
the cell for the overload (`IronManHud`), the Shift cell is SENTRY. `hbm_c` and `hbm_veronica_uplink` are in `skipsEnergyGate`.

### Six parts, each with its own integrity (`HulkbusterParts`)

(Superseded: v0.17.7 made it one pool with a part per 15%, and v0.18.11 "one integrity, random parts, a sealed pilot" at the end of this file is what counts.)

* **Pools** (placeholders): helmet `HEAD_INTEGRITY` 300, chest `CHEST_INTEGRITY` 800, each arm `ARM_INTEGRITY` 350, each leg `LEG_INTEGRITY`
  350 = the suit's 2500. `SHARE` = pool / sum, so a retuned max scales them. The damage is still the six floats on the chestplate
  (`HULKBUSTER_PARTS`, 0 whole .. 1 gone, saved + synced); `BREAK_SHARE` is now 1 (a part is gone once it lost its whole pool), so
  `weighted(raw)` = the integrity fraction lost and `effective` (scaled back after an integrity-only repair) is unchanged.
* **Routing** (`route` / `routeFrom`): falls and positionless fire = the legs; overhead (top fifth of the body) or straight down from above =
  the helmet; the chest band from the front = chest or the arm on that side (25% +- 25% each); from behind (dot < -0.35) = the chest; low
  (bottom 42%: stomps, small mobs) = the leg on that side; no position = weighted by the pools.
* **A hit** (`HulkbusterShield.take` -> `onHit` -> `hit`): the suit's integrity and the struck part lose the same amount; a part already gone
  passes the hit to the chest; more than a part has left runs on into the chest. `hit` returns true when the chest is gone -> the shield
  wrecks the suit (`IronManSentryEntity.wreck`: shut down, the pilot thrown out, the wrecked Sentry) -- the user's recommended default.
* **Eject** (`eject`): a debris entity (`entity/HulkbusterDebrisEntity`, never an item, never saved: blasts off 0.45 out + 0.5 up, tumbles,
  lands with a clank, smokes / sparks, gone after 30 s, shrinking away over the last 2), explosion + sparks + smoke, anvil / golem / boom
  sounds, the `part_eject` clip, "%s EJECTED", then `autoReplace`.
  * Arm gone: that side's blows go to the other side (`EraTwoHulkbusterMoves.side`), two-fisted moves x`ONE_ARM_FACTOR` 0.6, both gone =
    `blockedBy` "arms" (R, Shift+R, G, Shift+G, Z offline); the pilot's own skin arm (+ sleeve) hangs from the shoulder socket
    (`IronManHulkbusterRenderer.renderPilot`, posed by the `arm_*` bone, drawn after the body with its own render type); first person
    draws no gauntlet for that side.
  * Leg gone: -25% walking speed per leg (`LEG_SLOW_ID`), flight x`LEG_FLIGHT_FACTOR` 0.7 per leg (`flightFactor`), the limp clips.
  * Helmet gone: no lock-on (`IronManTargeting` off, the scanner HUD dark -- as before), the beam / missiles / throws / slam aim wander
    (`beamWobble`), the missile area x1.8; the pilot's head shows (not in first person).
  * Chest gone: shut down (above). The old cracked-torso reactor leak and the head-gone missile block are gone.
* **Damage tiers on each part:** the per-part battle-damage textures (unchanged), plus (`HulkbusterVeronicaClient`) sparks from half gone,
  smoke from three quarters, heavy smoke and sparks at an ejected part's stump.

### Veronica pods (`HulkbusterPodEntity.MODE_PART`)

* **Charges:** `POD_CHARGES_MAX` 3, one back every `POD_REGEN_TICKS` 2 min (the user's pick wasn't made; my default). Stored on the chestplate
  as `HULKBUSTER_PODS` = `[charges, since]` (new data component, saved + synced; absent = full), regenerated lazily from the game time
  (`podCharges(stack, now)`, `nextChargeIn`, `spendPodCharge` keeps the regen progress, from full it starts now). So they travel with the
  suit (orbit, crate, Sentry) and need no ticking. With none left you fight on without the part until one returns or a Suit Platform repairs
  the suit (an integrity repair scales the parts back, so the part reappears).
* **Call** (`callPart(owner, part)`): spends a charge, the pod falls from 46 up over `PART_ARRIVE` 2 s and hovers `PART_HOVER_UP` 6 above the
  suit (it follows the call spot, the plates follow the suit). `autoReplace` (on a break, every second from `HulkbusterParts.tick`, and when
  a pod docks) calls the first gone part (helmet, arms, legs, chest) when a charge is ready and no part pod is busy.
* **Build:** the Veronica plate build for just that part -- `HulkbusterPlateSchedule.partOffset(part)` shifts that part's groups so its first
  plate leaves the pod at `PART_LAUNCH` 44; `partDone` = its last lock + 6 (arm ~ 2.4 s after arrival). Client: `HulkbusterBuildClient.beginPart`
  builds a `Frame` with `part` / `offset`; `renderBone` draws every other group normally and that part's plates from the pod (fly, hinge,
  clamp); the renderer shows the rebuilding part (tier 0) even while it is still "gone"; lights stay on. Clank + sparks per locked plate,
  a power-up whine on dock (`partFx`). The server plays `part_dock` 4 ticks before the first plate.
* **Dock:** `HulkbusterParts.restore` -- the part to 0 and its pooled integrity back (capped at max). The pod leaves; the suit going away
  mid-build sends it off (the charge is spent).
* The worn suit's whole-suit Replacement Pod (MODE_REPAIR) is no longer on a key; it stays for a wrecked Sentry (sneak + right-click).

### HUD / pages / JEI

* `IronManVisorHud`: the PARTS row now has a Hairline integrity bar under each part's letters (empty + struck through when ejected) and a
  PODS row (three charge squares + the next charge's m:ss).
* I page / Guidebook (`IronManSuitPage`, from the kit): `hbm_c`, `hbm_hammer_combo`, `hbm_grab` are tap-like holds; extra stats
  `move.hbm_beam` / `_hammer` / `_grab` / `_uplink`; the hold-C overload line and the Shift + hold C Sentry line (`move.hbm_sentry.desc`).
  Rewritten: `projecthero.ironman_page.mark_8.lore / passive / wear / hud / tips`, `projecthero.guide.iron_man.mark_8.body`,
  `screen.projecthero.ironman_comic.repair_pod`. JEI: `projecthero.jei.ironman_mark_8` (+ `.parts`, `.pods`) on the four pieces.

### Animations (`hulkbuster_body.animation.json`, generator `scratchpad/v0177/hb_moveset_anims.js`, re-runnable)

Pose ids `IronManAbilityFx.HBM_*` 360-382 -> clips (`hulkbusterClip`): `palm_blast_r/l` (12, fire 3), `palm_cannon_charge` (hold),
`palm_cannon_fire` (16), `combo_jab_r/l` (14, hit 6), `combo_hammer` (24, hit 12, the whole body), `grab_seize` (hold, the hand closes at 6),
`grab_hold` (loop), `grab_pound` (16, hit 9, a shoulder pound), `throw_windup` (hold), `grab_throw` (14, release 4), `ground_pound` (30, hit
12, crouch and rise), `missile_swarm` (40, fixed: it started / ended off the rest pose), `thruster_charge` / `thruster_rise` / `thruster_dive`
(holds), `slam_land` (28, impact 2, crouch and rise), `part_eject` (16), `part_dock` (30), `hydraulic_brace` (crossed arms, hold),
`mega_beam` (90: open 0-16, waist +35 -> -35 -> 0 over 16-76), `overload_charge` (hold); `idle` (servo shifts, weight shift, an arm twitch)
and `walk` (body drops at the heel strikes on ticks 0 / 16, hip roll, arm swing) reworked. Flight / landing / sentry / wreck / limp / run
clips untouched. Walking also stomps (`tickStomp`): every 1.45 blocks, block dust off the block underfoot and a heavy thud. The arms are
short for this body, so the fists reach the ground by dropping the shoulders 2.5 px and pitching the torso ~75 degrees. In GeckoLib a
positive Y key turns the model to its own right (the beam's `sweep` matches). Frame sheets from the offline renderer
(`scratchpad/v0177/hb_anim_render.js`, `hb_moveset_sheets.js`): `docs/screenshots/v0177/hulkbuster_moveset/anim_sheets/`.

### Tests

`IronManHulkbusterMovesetGameTests`: the kit table / old ids gone / melee 15 / shapes, the text, routing by height / direction + a real
hit splitting suit and part 1:1, an arm eject (debris, never an item, the other side fires, x0.6, none = offline), a leg (slow, x0.7, the
overflow into the chest), the chest (shut down, the pilot out), the helmet (the aim wanders), pod charges and regen (step sizes), a break
calling a pod that restores the part and its integrity, the Veronica Uplink swap (and its refusals), the Brace (x0.3, knockback 1, cooldown),
the numbers of the palm / cannon (pierces) / jab / hammer (knocks down) / ground pound (6-block ring, launch) / slam (8) / charge / grab
pound and throw / the beam sweep, tap and hold C. Updated: `IronManEraTwoEnergyGameTests` (C = `hbm_c`, V = the Uplink; the palm-cannon /
brace-or-sentry test removed), `IronManSentryV0159GameTests` (Sentry by Shift + hold C), `IronManMk9MovesetGameTests` (width reference),
`IronManHulkbusterVeronicaGameTests` (the broken-parts and worn whole-suit pod tests moved here / removed).

### Round 8 -- twelve armour pieces replace the six part pools (user)

Supersedes the per-part integrity above. The suit has ONE integrity pool (1000); `HulkbusterParts` keeps a 12-piece mask on the chestplate
(`ModDataComponents.HULKBUSTER_PIECES`: bits 0-11 destroyed, bits 12-23 ejected; the old `HULKBUSTER_PARTS` is dropped on write). The pieces are the
12 Micro-Repeaters call pieces in `HulkbusterCallSchedule.PARTS` order: chest, back, R/L shoulder, R/L gauntlet, R/L hip, R/L boot, helmet, faceplate.

- **Every 5% lost breaks one more piece** (`piecesDueAt` = floor(lost / 5%), so all 12 are gone by 40%). `HulkbusterShield` calls `onHit(p, src, before, after)`;
  `breakDue` picks a working piece of the part the hit was routed to, else any working piece. A piece takes its limb down with the old penalties
  (arm: its blows, Palm Cannon / Ground Pound, x0.75 damage; leg: walk -35%, flight x0.6, no Thruster Slam; head: no HUD, no targeting/missiles, beam wobble;
  chest/back: no Mega-Beam, reactor bleeds 2.5/s).
- **Look:** the whole body uses the overall-integrity damage tier like the other suits; a bone with a destroyed piece renders at the wrecked tier and an
  ejected piece is hidden (`HulkbusterPartRender.wrecked/missing`, bone map `piecesOfBone`).
- **HUD:** `IronManVisorHud.hulkbusterDiagram` -- a limb diagram, blue = working, red = destroyed, blinking dark red = ejected; the per-part bars are gone.
  A destroyed helmet or faceplate hides the entire Iron Man HUD (`IronManHud.render` returns early).
- **V (Veronica Uplink):** replaces one random destroyed piece (prefers not-yet-ejected). t=0 call, t=2.5 s (`CallSchedule.EJECT_AT` 50) the old piece is
  blown off by a player-scheduler task -- always, even if the pod dies -- t=5 s (`PART_LAUNCH` 100) the new piece launches. 20 damage destroys the waiting pod.
  Docking heals +10% integrity, capped at 55% (`healAfterPod`; never lowers integrity above the cap).
- **0 integrity:** the pilot is thrown out and the suit stands unpowered. Sneak + right-click it with all 3 pod charges (`IronManSentryEntity.fieldRepair`)
  = integrity max(current, 15%), three random destroyed pieces repaired, wreck cleared; fewer charges = refused with a message.
- A full-integrity tick (the Suit Platform) clears every piece.
- Tests: `IronManHulkbusterMovesetGameTests` (piece every 5%, piece takes its part down, eject at 2.5 s with the pod destroyed, the 55% cap, field repair).

### Round 9 -- six pieces, a visible eject, a flickering HUD, the Uplink HUD line (user)

- **Six pieces = the six parts** (`HulkbusterParts.PIECES = COUNT`, `partOf(k) = k`): head, torso, left/right arm, left/right leg. Every 5% lost breaks one;
  all six are gone at 70% and the rest is integrity down to 0. `HULKBUSTER_PIECES` now carries a marker bit (`SIX` = 1 << 30; bits 0-5 destroyed, 12-17 ejected);
  a value without it is an old 12-piece mask and is mapped onto the parts on read.
- **Eject always shows:** the bone map (`HulkbusterPartRender.piecesOfBone`) now hides the whole limb (an old shoulder-only or helmet-only eject left most
  of the limb on, so it looked like nothing came off), and the debris wears the wrecked texture (`HulkbusterDebrisRenderer.getTextureLocation`).
- **Head destroyed = the HUD flickers** (`HudGlitch`: ~38% cut slots of 90 ms, a longer drop-out every few seconds, sideways tear, scanlines, static bars).
  The "stuck HUD" came from `randomDestroyed` preferring pieces still on the suit: a head blown off when its pod was shot down waited behind every other
  destroyed piece. Ejected pieces now come first. The HUD reads the worn chestplate each frame, so it returns as soon as a head docks (relog/respawn too).
- **Replacement pods bring the whole limb**: `HulkbusterCallSchedule.partLaunch(k, part)` launches every call piece of that part `GAP` apart from `PART_LAUNCH`
  (the faceplate after the helmet builds); `partDone(part)` waits for the last.
- **Uplink HUD line** (`client/gui/HulkbusterUplinkHud`): in any Iron Man suit (not the Hulkbuster) with a live Uplink in the pack, top right under the
  status-effect icons: "Hulkbuster: ready to deploy" / "deployed"; once `HulkbusterOrbit.Slot.called` (set by `takeDown`, saved, a racked suit gets a new slot)
  a second line with integrity % and pod squares. Data is stamped on the Uplink by `HulkbusterOrbit.hudView` (inventoryTick, once a second, only on change):
  from orbit, the worn suit, or its Sentry within 128 blocks; else the last known.
- **Ground call = the landing pod** (`HulkbusterCallSchedule.POD_CALL_ALWAYS = false`, `GROUND_POD_DELIVERY = true`): the Uplink on the ground sends
  `HulkbusterPodEntity.MODE_DELIVER` (where you look, else 3.5 blocks in front); it opens on the standing unpowered suit and you right-click to climb in.
  Only the air call builds the suit onto you. No player growth anywhere.
- **Shift+C = Palm Shockwave** (`EraTwoHulkbusterMoves.CLAP_*`: cone 7 blocks / 35 deg half-angle, 22, shove 1.8, Slowness II 2 s, 12 s, 30 energy, both arms).
  **Shift + hold C (0.9 s, `SentryShiftC.HB_CLIMB_HOLD_TICKS` 18) = climb out** (v0.18.11: this moved to **H** -- see "The H key" at the end), HUD fill from `IronManFoldHoldBar` ("CLIMB OUT OF THE HULKBUSTER").
  The climb used to be skipped because the player still held Shift: vanilla drops a sneaking passenger next tick. `PlayerMixin#wantsToStopRiding` now
  refuses while `IronManSentryEntity.holdsClimber` (climb out / in / wrap), so the whole animation plays.
- Final layout: C tap Mega-Beam, hold C Reactor Overload, Shift+C Palm Shockwave, Shift + hold C climb out.
- Tests: `IronManHulkbusterMovesetGameTests.sixPiecesOldTwelvePieceSavesAndEjectedFirst`, the piece tests at 6, Veronica uplink test checks the HUD stamps.

## v0.17.7 Stark Gantry third arm (user: "add a third arm to the gantry suitup so thats its a bit faster please")

**Superseded in v0.18.11** (see "Stark Gantry": the film version); kept for history.

* **Length**: a full suit **250 -> 176 ticks (12.5 s -> 8.8 s, 30 % shorter)**; the Mk IV Hydro (domed plan) 270 -> 190. Taking a
  suit off and Swap are the same timetable backwards (`GantryTimeline.frame`), so they are 30 % shorter too. Lead-in / outro (40 each),
  `CARRY` 30, `BUILD` 16 and every carry fraction are unchanged; only the beat and who carries what changed.
* **The rear arm** (`GantryTimeline.ARM_BACK`; `ARM_RIGHT` 0 / `ARM_LEFT` 1 / `ARM_BACK` 2, `Plan.arm(i)`, `Plan.rear(i)`; `rightArm(i)`
  is now `arm == ARM_RIGHT`): a taller third mast at the back of the tile behind the wearer (renderer `BACK_MAST_Z` 1.28, shoulder up
  at `SHOULDER_UP_BACK` 2.1 = neck height on the raised lift, side masts 1.2), with its own small **rear lift** between it and the
  wearer (`REAR_LIFT_Z` 0.78, pad half-width `REAR_PAD` 4.5 px; the front pad is 5.5 px). The gantry now opens **four** hatches
  (`StarkGantryFloorBlockEntity.hatches()` adds the tile behind; the panels slide sideways like the front tile's). The rear arm carries
  `backArmCarries`: TORSO_TOP, THIGH_TOP, HELMET, DOME -- gripped on their **back** surface (`GantryTimeline.gripPoint(s, true)`:
  between the shoulder blades, the small of the back, the back of the head; the dome at its crown), so it never reaches past the
  wearer. It works alone (no brace; `Carry.assist` null). Its elbow bends **up and out to the wearer's right** (`BACK_POLE`): an elbow
  pointing back like the side arms' would swing through its own mast reaching down to the rear lift. Server spark on lift-off comes
  from the rear lift for its parts (`rearLiftTop()`).
* **The beat** (`Plan` constructor, `FIT_ORDER`): chest, gauntlets, leggings, boots, helmet, faceplate, dome. Each carried part fits
  `PIECE_GAP` (now 10) after the one before, a pair's second gauntlet / boot `PAIR_GAP` (8) after the first -- the pair rides up the
  front elevator side by side again (`ridesWithPartner` = less than `LIFT_CYCLE` apart, `padX` +-0.2) -- but never before its lift's
  next cycle (`LIFT_CYCLE` 20 since that lift's last part set off) or before its arm's last part is on (begin > that arm's last fit;
  the v0.15.8 cut-short hand-off still applies per arm). Full suit fits: chest 63 (B), R gauntlet 73 (R), L gauntlet 81 (L), leggings
  91 (B), R boot 101 (R), L boot 109 (L), helmet 119 (B), faceplate 129 (R), dome 143 (B, Hydro only). **The leggings now go on
  before the boots** (piece order chest, legs, feet, head); the pant layer still builds down over both. The faceplate stays with a
  side arm (whichever finished longer ago). `PIECE`/`STAGES` order, the build rules and `appear` are unchanged, so the texel build
  (`IronManGantryBuild`) and the portable forms need nothing.
* **Sync / multiplayer / unload**: still one pure function of (frame, mask, dome) shared by the server (stack moves at `fitTick`),
  every client's renderer and the gametests; nothing new is saved (a reloaded centre flushes its buffer as before).
* Gametests (`IronManGantryV0154GameTests`): new beat table, 160-190 total and <= 75 % of 250, rear arm = chest / leggings / helmet,
  faceplate on a side arm, per-lift `LIFT_CYCLE`, per-arm no-overlap via `arm(i)`, pair rides together; the logout / sneak
  interruption tests follow the new piece order (logout after the boots: 3 worn + helmet racked; sneak after the boots come off:
  chest + legs worn); the Hydro: helmet -> faceplate a beat, faceplate -> dome a beat or two, dome adds under 1 s.
* Films: harness `scratchpad/GantryArmHarness.v0177.java.txt` (`scratchpad/v0177/gantry_arm_harness.js install`, flag
  `run/gantryarm.flag`, `scratchpad/v0177/gantry_arm_films.js gantry_third_arm <_before|_after>`) -> `docs/screenshots/v0177/gantry_third_arm/`.

### Round 10 -- 1500 integrity, a piece per 15% (user)

* User: "make it so that an armour piece breaks only every 15% of the armour integrity thats lost please / increase armour integrity to 1.5k please".
* `IronManSuits.MARK_8.maxIntegrity(1500f)` (was 1000). Saves written at 1000 rescale by share through `IronManEnergy.rescale` (stacks carry `SUIT_INTEGRITY_MAX`, the worn pool `hullMax`; orbit / crate / sentry loads rescale): 800 / 1000 -> 1200 / 1500.
* `HulkbusterParts.STEP = 0.15f`: a piece at 85 / 70 / 55 / 40 / 25 / 10% left. Pod heal (+10%, cap 55%) and the 3-charge field repair (15%, three pieces) unchanged.
* `onHit` now breaks one piece per threshold the hit CROSSES (`breakCrossed`), not "until as many are broken as the integrity calls for": a pod heal leaves fewer pieces broken than the integrity says (44% = 3 pieces; a pod -> 54%, 2 pieces) and the old rule re-broke one on the next scratch. Now the next piece goes at the next threshold (40%). `breakDue` (absolute) stays for the tests.
* Tests: `aPieceBreaksForEveryFifteenPercentLost`, `aPodHealIsNotUndoneByTheNextScratch`; pool tables (HeroPack, ComicV0161, EraOneArmour) at 1500.

### Follow-ups (user, same day)

* **No jet out of the hips:** the old `jet_back` locator sat at the bottom of the back plate (hip height). Now two back thrusters on the shoulder blades (`HulkbusterLocators.captureBack` off the `chest` bone: 4.6 px out, 4 px up, 4.4 px behind the chest pivot, pushing down and back), slots `BACK` / `BACK_L`; `IronManFlightFxClient` draws boots + palms + the two back jets (6 nozzles). Film `17_flight_back_thrusters`.
* **Shift+C = exit the suit** (a press, no hold; `SentryShiftC.key`): the pilot steps out and the Hulkbuster is left standing (the Sentry entity, Regular mode = idle). Right-click it to climb back in.
* **The Uplink used again** with the suit standing empty (or wrecked): a Veronica pod (`HulkbusterPodEntity.MODE_RECALL`, `callRecall`) drops over it in 2.5 s (`RECALL_ARRIVE`), hovers 6 up, draws it up into its hatch over 1.5 s and takes it back to orbit (`HulkbusterCrate.toOrbit`, unhealed as before). Replaces the recall crate dropped round it.
* **The call is 12 parts** (`HulkbusterCallSchedule`, the Micro-Repeaters style): the Uplink always calls the pod now, on the ground too (`POD_CALL_ALWAYS`; the drop crate is no longer the call). Same server timing (arrive 30, on at 112). The suit leaves the pod as 12 compacted parts (x0.35) that arc to the body, tumbling into line, then unfold to full size with their side plates swinging shut: chest 30, back 36, shoulders 42 / 45, gauntlets 50 / 53, hips 58 / 61, boots 66 / 69, helmet 77, faceplate 88 (swinging down on its top edge, locked at 104 as the lights come on). Every face of every cube is in exactly one part. Client `HulkbusterBuildClient.renderCallBone` (clank + sparks + servo as each lands, the faceplate seal); a single replacement part still builds plate by plate.
* Tests: `IronManHulkbusterMovesetGameTests` (the call timetable + coverage, Shift+C exit, the recall pod), `IronManHulkbusterVeronicaGameTests.theUplinkRecallsAWreckToOrbitAsAWreck` (a pod now).

* **Hit routing fixed** (user: "the head seems to be the only thing that really takes damage"): `routeFrom` measured the hit against the pilot-sized box and sent "straight down" for anything within 0.6 of the centre -- which every projectile at impact is -- to the helmet. Now it uses the suit's own 2.9-block height (`SUIT_HEIGHT`, x scale / 1.45): over the top = helmet; the helmet band (above 68%, `HEAD_BAND`) = helmet half the time (`HEAD_IN_BAND`), else the shoulders / chest top; 40-68% from the front = chest or the arm on that side, from behind = chest; below 40% = the legs (the side it came from), with a little hip / fist. A melee blow lands 0.35 under the attacker's eyes. Gametest `typicalHitsSpreadOverThePartsAndTheHelmetIsTheMinority` (900 hits from zombie / arrow / spider / creeper / tall-mob / fall sources on the full-size suit: every part takes a share and every limb and the helmet can be shot off, the helmet under a fifth).
* **S-tier damage** (user: "on par with S tier abilities": melee 21-28, abilities 22-30, ultimate 45-60): melee 24 (`IronManSuits` strength, was 15); Hammer Combo jabs 22 / 22, hammer 28; Palm Repulsor 24; Palm Cannon 30 (+22 splash); Grab pound 22, throw 26 (+22 on impact); Ground Pound 26; Missile Swarm 10 x 2.8 (28 to a target caught by all ten); Thruster Charge 24; Thruster Slam 30; Chest Mega-Beam 3.6 a pulse x 15 pulses = 54 to a target it stays on. The x1.5 against bosses and the Hulk is unchanged. Updated: the guide / I page (beam and missile totals), JEI, `IronManEquipMeleeV0177GameTests`.

* **No automatic replacement** (user): a lost part stays lost until you press V (`HulkbusterParts.autoReplace` is no longer called on a break, every second or after a dock). The eject message says so.
* **The part pod lands and waits 5 s** (user): MODE_PART sets down 3.5 blocks to the pilot's side (on the ground when they stand, `landingSpot`), waits `PART_WAIT_TICKS` 100 (`PART_LAUNCH` = 144: arrival 40 + 100 + 4) with a rising ring of light, a charging hum and the seconds on the pilot's bar (`hb_pod.countdown`), and only then launches the part. While it waits it is pickable and attackable: hits from anything but its own pilot add up, and `PART_POD_HEALTH` 20 destroys it (explosion, `hb_pod.destroyed`, no replacement, the charge spent). Mobs don't pick it as a target (it is not a living entity), but their blows, arrows and blasts land on it.
* **Harsher missing-part penalties** (user): each missing arm: that side's blows gone, no Palm Cannon or Ground Pound (both need two fists), everything the suit deals x0.75 (`ARM_DAMAGE_FACTOR`); each missing leg: walk -35% (`LEG_SLOW`), flight x0.6 (`LEG_FLIGHT_FACTOR`), damage x0.9, no Thruster Slam, and with both gone no Thruster Charge; no helmet: no targeting / HUD lock-on, no Missile Swarm, the beam and aim wander, damage x0.85, and the HUD drops out in short flickers (`IronManHud.hudFlickerOff`); a damaged chest bleeds the reactor regen in proportion (`CHEST_REGEN_PER_SECOND` 2.5 x chest damage) and past half (`CHEST_BEAM_LIMIT`) the Mega-Beam is offline. The damage factor is applied centrally in `IronManDamage.outgoingMultiplier` (`HulkbusterParts.damageFactor`). Example: one arm + one leg + the helmet = x0.57 damage, flight x0.6, no Cannon / Ground Pound / Slam / Missiles. The HUD greys the lost moves (`blockedBy`); the I page's live status lists Parts (each part's integrity), Veronica pods, Damage dealt and the Offline moves (struck through).
* **Unpowered standing suit** (user: "similar to the mark 1"): the Hulkbuster sentry no longer runs Stay / Follow / Defense, auto-defend, the light or shots (`IronManSentryEntity.tickIdle` returns early for it, mode forced Regular); its eyes / reactor are dark except while the back is open. A right-click (sneaking or not) opens the back and starts the existing climb-in (`HulkbusterClimb`, `STEP_CLIMB_IN`); Shift+C plays the climb-out. The Uplink-again pod recall works on it. Removed tests of the powered Hulkbuster sentry: `IronManSentryV0159` (5), `IronManSentryV01515` (2); `stepInGoesRound...` now climbs in on a plain right-click.

* **Right-click the Uplink only** (user): C no longer calls / recalls the Hulkbuster (`PortableDeploy.deployFromC` returns false -- the crate was the last portable form). Right-click: suit in orbit -> the call; suit standing empty -> the recall pod.
* **Grounded call = a delivery pod** (`HulkbusterPodEntity.MODE_DELIVER`, `HulkbusterCrate.deliverTo`, `GROUND_POD_DELIVERY`): a pod drops onto the spot you look at (2.5 s), opens (0.6 s) and the Hulkbuster stands there unpowered, facing you (`IronManSentryEntity.standInCrate`, not crated); right-click it to climb in. The pod lifts away.
* **Air call = the 12-part build while you move**: nobody rides the build pod any more; it keeps its anchor 2.6 behind and 2.8 above the pilot every tick and the parts home on the moving body (the body draws at the pilot's own yaw). Without flight of your own you get Slow Falling while it builds. A call made flying keeps you flying at the end; on the ground you stay standing.
* **Destroyed parts stay on** (user): a part at 0 is not ejected -- it stays drawn at damage tier 9, sparks / smokes, its penalties apply (`HulkbusterParts.destroyed`); no pilot limb in a gap any more. V no longer removes anything up front: the old part blows off (debris) only as the new one launches from the pod (`oldOff`); a pod shot down leaves the old part as it was.
* **Integrity on replacement** (user): none, unless the suit is under 15% (`LOW_INTEGRITY_HEAL`); then the new part adds its whole pool (helmet 300, chest 800, arm / leg 350), capped at the max.
* **No passive integrity regen on any suit** (user): `IronManSuit.selfRepairPerSecond()` returns 0 (the Mk VII / VIII / IX had 8 / 15 / 12 a second out of combat). Integrity only comes back on a Suit Platform / Gantry, iron on a standing suit, or the Hulkbuster rule above. Texts and tests updated.
* **C layout**: tap C = the Chest Mega-Beam (the damage move, 54), hold C = Reactor Overload, Shift+C = climb out (the user's "give shift+C a damage move" read as tap C, which already is one).

* **The suit-up is the Micro-Repeaters build** (user: "the same to how the micro repeater suitup works please but just make the parts fly out from the hulkbuster pod"): both calls (ground and air -- `POD_CALL_ALWAYS` true, the ground delivery pod off) and replacement parts. `HulkbusterCallSchedule`: 12 pieces chest outwards, one every 5 ticks from pod age 34 (`GAP`, `FIRST_LAUNCH`), each a compact block (x0.35) that flies 14 (`FLIGHT`) out of the pod's hatch on an arc, slams onto its place with a 3-tick latch jolt (`LATCH`), then over 15 (`UNFOLD`) shrinks away while its faces grow out tile by tile (~2 px tiles, UVs interpolated) -- from the middle for the chest / back / helmet, from the top for the shoulders / hips / faceplate, from the bottom for the gauntlets / boots (`HulkbusterBuildClient.unfoldTiles`); the faceplate lands 2 ticks after the helmet shell is done and swings shut as it unfolds. Pod lets go at 148 (`BUILD_DONE`, 7.4 s); lights on at 138. A replacement builds that part's pieces the same way from `PART_LAUNCH` (`partLaunch` / `partDone`).
* **Pilot proportions** (user: "the players entire body isnt inside the hulkbuster torso"): inside the suit the pilot is drawn x1.3 (`PILOT_SCALE`) and lifted 0.35 (`PILOT_LIFT`, also the climb's `INSIDE_Y`): feet 0.35, hips ~1.3, shoulders ~2.2, head 2.3-2.95 in the helmet (2.2-3.0); the first-person camera rises with the bigger eyes. While climbing in / out the size blends by distance from the suit. No damage, cooldown, integrity or energy numbers changed (a balance proposal is with the user).

* **Approved balance** (user, "on par with a 50%-rage Hulk"): integrity 1000 (was 2500; parts kept in proportion: helmet 120, chest 320, arms / legs 140 each), armour 3/8/6/3 toughness 2 (was 5/10/8/5 t5), reactor 1200 (was 2500, regen 2.5/s unchanged); jab 18, hammer 22, Palm Repulsor 18, Palm Cannon 24 (+16 splash), pound 18, throw 20 (+16 impact), Ground Pound 20, Thruster Charge 18, Thruster Slam 24, Missile Swarm 10 x 2 (splash 2); melee 24 and the Mega-Beam (54) unchanged; every cooldown unchanged. Old saves rescale proportionally (`IronManEnergy.rescale`: a full 2500 suit loads as 1000 / 1000). Tests updated for the new pools / armour (`IronManEraOneArmour`, `Mark8V0159`, `ComicV0161`, `HeroPack`, `EraTwoEnergy`, the Hulkbuster classes).

* **Speed restored** (user: "put it back to its original speed please, its kinda too slow now"): the build-on timings are back to the
  first version -- step-off 24 (walk 14), arrival gap 5, latch 3, unfold 15, visible flight 10 + 0.5 / block in 14..30 -- and the
  fold-flat at the burst is 7 ticks. Everything else from round 2 stays (picker, sentry calls, distance cost, the unseen far travel
  0.45 ticks / block and its ETA). A suit next to you is about 5-6 s again.

### v0.18.11 -- a replacement limb docks like Veronica's (approved from the film sheet, 6:56-7:12)

**Replaced in v0.18.12: the repair drone fits a new limb on piece by piece (see "the classic Hulkbuster I").**

Arms and legs only; the head and torso keep the unfolding build. The clock is `HulkbusterCallSchedule` (`LIMB_*`, `FIST_*`, `STAMP*`),
counted from `PART_LAUNCH`; **the old one still goes at `EJECT_AT`, `partDone`, pod charges and integrity are unchanged.**
* What is left of the old limb lets go and drops beside him (`HulkbusterDebrisEntity.spawn`: little speed, sparks, no explosion).
* The new one flies in whole and full-size (0-16), stops 0.85 block off its socket, turns 130 degrees (a leg 60) while it closes in (16-24), rams
  home with a clank and sparks (28), then the forearm comes up, the fist clenches (33) and opens (37), down by 43. A leg lifts and
  stamps (38, dust on the ground).
* Client only: `HulkbusterBuildClient.renderLimbBone` moves the bones' own plates in world axes about the socket noted from the arm /
  thigh bone that frame, so it follows whatever clip plays. `part_dock` starts at launch + 4 for a limb: its clamp is tick 24.
* First person (`IronManHulkbusterFirstPerson.swap`): the old arm drops out of view, the new one follows the same clock.
* Test `aNewLimbTwistsHomeAndIsStillWhenThePodIsDone`.

## v0.17.7 -- the unified Iron Man kit (Mk 2, 3, 6, 7, 8, 9) (user)

User: "i want them all to do similar things like have the same repulsor capabilities, shoot missiles or some kind of projectile and
then have the same unibeam functionality. Iron Man missiles should destroy blocks" -- with a per-suit spec for the Mk 2 / 3 / 6 / 7
and "do this kind of thing for the mark 8 and 9 ... mark 8 should have the same weapons as mark 6 and mark 9 should have the same
weapons as mark 7 except for the blades". Tiers: Mk 2 < Mk 3 < Mk 8 < Mk 6 < Mk 9 < Mk 7.

**Code.** One shared kit, not copies: `ability/era1/ArmourySpec` (every number, one `Spec` row per suit, move ids
`<prefix>_repulsor / _charged / _barrage / _arm_rocket / _unibeam / _weapon / _wheel`, prefixes im2 im3 im6 im7 im8 im9, wheel weapons
`imw_*`), `IronManArmoury` (runtime: one UUID map, `ServerStateReset`, logout), `ArmouryMelee` (the new G / Shift+G moves). Kit rows:
`IronManComicKit.armouryR / armouryZ / armouryV` + `armouryWeapons()`. R, Shift+Z, V and Shift+V check and pay their own cooldown /
energy (`IronManArmoury.selfManaged`: the router skips its checks and the handler reports false). Client: `IronManArmouryClient` (the
shield bubble), `IronManWeaponWheelScreen.armoury(suit)` (payload `armoury:<suit>`), `IronManHud` (rows + cell tags).

### Shared keys

| Key | Move | Rule |
|---|---|---|
| R (tap) | Repulsor Blast | a press under 0.3 s (`CHARGE_THRESHOLD_TICKS` 6) fires one blast from the next palm (alternating, `RepulsorArm`); its own cooldown |
| hold R | Charged Repulsor Blast | past 0.3 s (with the charge ready and the energy) both palms charge; full in 1 s (`CHARGE_FULL_TICKS`; early = 50-100%), auto-fires after 3 s; the release fires BOTH palms at once, per-arm damage each, each bolt pierces 2, knockback 2.4 + lift 0.45 ("great knockback") |
| Shift+R | Repulsor Blast Barrage | 10 shots on its own (not held), one every 3 ticks, alternating palms, 2.5 deg spread. Mk 2: Repulsor Flash (mine: 6 in an 8-block cone, Blindness + Slowness 2.5 s, mobs lose you, cd 6 s) |
| Z | Arm Rocket | the Mk I rocket's exact blast: damage to the struck mob, half within 3 blocks; **breaks blocks** (power 2.2) only with mobGriefing + the mod's terrain switch, never in spawn protection; cd 6 s |
| Shift+Z | Unibeam | always a 1 s charge first. Mk 2 CONE (14 blocks, 28 deg); Mk 3 TIMED (8 s, follows the aim); Mk 6 / 7 / 8 / 9 VENTED (held) |
| V | Use Weapon | the wheel pick (HOLD: held weapons get the release) |
| Shift + hold V | Weapon Wheel | held 6 ticks opens the wheel (`armoury:<suit>`); a quicker Shift + V tap = the weapon's second use (Magnetism pull, Pressure Burst barrage, Blade Whirl; others: a hint) |

**Heat vent** (VENTED Unibeam + Wrist Lasers): 0-100, the Unibeam fills 10 / s (10 s straight to full), lasers 6 / s; vents 4 / s
while neither fires; at 100 both stop and everything on the bar is locked until it is back to 0 (25 s from full); letting go of the
Unibeam = 3 s cooldown. Damage tick = 0.5 s for every sustained Unibeam (Mk 3's "12 a second" = 6 a tick). `BeamClash.report` every
live tick (Unibeam, lasers); the beams are the existing kinds, hidden in a clash by their renderers.

### Per-suit numbers (bold = the user's)

| | Mk 2 | Mk 3 | Mk 8 | Mk 6 | Mk 9 | Mk 7 |
|---|---|---|---|---|---|---|
| Repulsor (cd) | 12 (1 s) | 12 (1 s) | 13 (0.75) | 14 (0.75) | 15 (0.75) | 17 (0.75) |
| Barrage per shot | -- | **7** | 8 | **9** | 10.5 | **12** |
| Charged per arm | **14** | **14** | 15 | **16** | 17.5 | **19** |
| Charged cd | 6 s | 5 s | 4 s | 3 s | 3 s | 3 s |
| Arm Rocket (cd **6 s**) | **16** | **16** | 17 | **18** | 19 | **20** |
| Unibeam | **50 cone, cd 16 s** | **12 / s for 8 s**, cd 20 s | 13 / tick | **14 / tick** | 15.5 / tick | **17 / tick** |
| Shield durability | -- | 60 | 80 | 90 | 110 | 120 |
| Wrist Lasers / pulse | -- | -- | 5 | 6 | 7 | 8 |
| Shoulder Rocket each | -- | -- | 7 | 8 | 9 | 10 |
| Pressure Burst | -- | -- | -- | -- | 14 | 15 |

Wheels: Mk 2 **Magnetism, Chest Searchlight, Image Reproducer**; Mk 3 **Oil Slick, Tractor Beam, Power Tap, Chest Searchlight, Energy
Shield**; Mk 6 = Mk 8 **+ Wrist Lasers, Shoulder Rockets**; Mk 7 **+ Pressure Burst, Blades**; Mk 9 = the Mk 7's minus the blades.

### Wheel weapons (my designs where the user left it open)

* **Magnetism** (Mk 2): V = the Mk II's Reverse Magnetism (10 within its radius, everything thrown back, projectiles turned for a
  moment; cd 10 s, 20 energy); Shift + V tap = Magnetic Pull (cd 6 s, 8 energy).
* **Chest Searchlight**: the Mk II lamp (`EraOneMk2State`, now any armoury suit), toggle, 1 energy / s; what it holds on glows, loses
  you and now also gets Blindness + Slowness 2 s.
* **Image Reproducer** (Mk 2): 3 clones (`IronManHoloDecoyEntity.STYLE_MK2`, drawn in the Mk 2 suit skin, nearly solid) ahead and to
  either side; hostiles go for them; they fizzle after 10 s (hits pass through them with a spark); cd 15 s.
* **Oil Slick**: the Mk III spray on the shared oil reserve (other suits tick it from `IronManArmoury`); the Oil Meter shows on every
  suit that has it.
* **Tractor Beam**: the shared Mk IV beam (`EraOneMk4Moves.tractorKey`, 4 energy / s, struggle-out, scroll distance), cd 10 s.
* **Power Tap**: channel 3 s standing still: redstone power within 4 = +40% reactor; else the mob you aim at within 8 is drained (4
  every 0.5 s, slowed, +5% reactor a pulse); else +10% from the air. Works browned out; cd 20 s from the end.
* **Energy Shield**: a Nova-style `ForceBubble` (`IronManArmoury.SHIELD_STYLE`, arc-reactor cyan) toggled with V: 10 energy to raise,
  3 / s up. It stops every projectile and blow struck in person off its own durability (table); after 3 s without a hit it refills 8%
  of max a second (up or down). Broken = down for 12 s, then back full. The bubble cracks / reddens with its durability (the shared
  renderer's integrity). HUD: SHIELD row (or "Shield down" + seconds).
* **Wrist Lasers**: held twin lasers (the Mk VI's), a pulse every 5 ticks, 8 energy / s, on the heat vent.
* **Shoulder Rockets**: 4 homing rockets from the shoulders (the Mk VI's volley) that now **break blocks** (exact blast, radius 1.8);
  cd 6 s, 15 energy.
* **Pressure Burst** (Mk 7 / Mk 9): the Centurion's pressor cone (7 blocks, 40 deg, knock 2.6), cd 5 s; Shift + V tap = the Pulse
  Barrage (cd 10 s, 30 energy).
* **Blades** (Mk 7): V deploys / retracts the Centurion blades (15 energy, 1.5 / s); Shift + V tap or right-click = the Blade Whirl.

### Per-suit keys after the change

| Suit | G / Shift+G | X / Shift+X | C (tap / hold / Shift + hold) |
|---|---|---|---|
| Mk 2 | Golden Uppercut / Skate Charge (kept) | Boot Jets / Magnetic Swing + hold Jet Skates (kept) | Ground Pound / Overload / eject (kept) |
| Mk 3 | Servo Punch / Dive Strike (kept) | Jet Boost / Hover Strike (kept) | Turbo Ram / Overload / attache (kept) |
| Mk 6 | **Repulsor Haymaker** (lunge + punch 18, cd 2 s) / Laser Slice 20 | Jet Dash / Repulsor Vault (kept) | Turbo Ram / Overload / picker (kept) |
| Mk 7 | **Pulse Fist** (lunge, 24 + 8 splash r 3, cd 2 s) / **Centurion Shockwave** (26 within 6, cd 7 s) | Afterburner Dash / Chameleon (kept) | **Energy Redirect** (the combat ability) / Overload / Sentry |
| Mk 8 | **Graviton Punch** (16, Levitation 1.5 s + slow fall, bosses just hit) / Solar Flare (now 18, cd 8 s) | Thruster Dash / Meteor Dive (kept) | Zero-G Field / Overload / Sentry (kept) |
| Mk 9 | Magma Fist (now 21) / Hellfire Nova (now always usable: 1 s tornado, 23 + 0.3 x Heat within 6, x1.5 White-Hot, cd 8 s) | Afterburner / Eruption Leap (kept) | **Heat Dump** (tap; cd 8 s) / Overload / Sentry |

Mk 9 identity: the repulsors burn (4 s fire) and add 4 Heat, the Charged Repulsor 8; White-Hot multiplies the repulsor damage too; fire
immunity, Lava Diving, Heat Shield unchanged. Mk 8 identity: Solar Cells, life support, Radiation Shielding, Escape Velocity unchanged.

**Removed** (unregistered, out of every kit, name / description keys deleted): Mk 2 old Repulsor / Charged Repulsor, Searchlight,
Image Reproducer, Magnetic Pull, Reverse Magnetism as keys (now wheel weapons); Mk 3 Repulsor, held Barrage, Oil Slick / Unibeam /
Tractor / Power Tap as keys; Mk 6 Repulsor, Charged, Wrist Lasers (key), Unibeam (6 s overheat), Overcharge, Mini Rockets (key),
Targeting; Mk 7 Repulsor, Pulse Bolt, Tri-Beam, Energy Redirect (as Shift+G), Pressor / Pulse Barrage keys, module V / cycle, shield
block / bash, tractor module; Mk 8 Repulsor, Solar Lance, Unibeam, Z weapon + Supernova, Gravity Tether, the seven-weapon Space wheel;
Mk 9 Fire Blast, Inferno Stream, Molten Lash, Magma Bomb, Thermal Siphon, Heat Dump (as Shift+V). Their private code is still in the old
classes where the sentries share it; it is unreachable from keys.

**HUD:** rows VENT / Venting, SHIELD / Shield down, CHARGE, UNIBEAM (`hud.projecthero.vanilla.ironman.armoury.*`); the V cell shows the
wheel weapon's icon, name and a short tag (`hud.projecthero.ironman.armoury.tag.*`), lit while it runs; R lit while charging, Shift+Z
while the Unibeam charges / fires, Z washed red + VENT while locked. **I page / Guidebook:** hold-R line under R, the wheel weapons
under V, the C taps; Guidebook paragraph `projecthero.guide.iron_man.comic.armoury`. **JEI:** the Mk VI / VII / VIII / IX info pages.

**Tests:** `IronManUnifiedKitGameTests`.

### Follow-ups (user): repulsors light oil, Mk 7 Shoulder Miniguns

* **Oil catches from energy shots** (user: "firing a repulsor blast at the oil slick should ignite the oil"): `EraOneMk3Moves.igniteOil(level,
  shooter, from, to, hit)` (public; the old Mk III repulsor's ignite-along + ignite-under, now taking the level so sentries work). Hooked
  into the shared beam helper `IronManComicFx.beam` (every Repulsor Blast / Barrage shot / Unibeam damage tick of every suit, the
  Hulkbuster's beams, the Repulsor Flash path not included as it is a cone), the Charged Repulsor (both palms), the Wrist Lasers (each
  pulse) and the sentries' shots (`IronManSentryEntity`). Any unlit puddle the shot crosses, or that the mob it hits stands in, catches:
  one explosion where it first meets the oil (credited to the shooter), then the existing spread to touching puddles (`OIL_SPREAD_TICKS`
  later each), burning (owner included) and burn-out. Other players' suits use the same helpers. Fire still lights it too.
* **Shoulder Miniguns** (`imw_shoulder_miniguns`, Mk 7 only -- the Mk 9 keeps "the Mk 7's weapons minus the blades" as first asked; one
  list entry to add it): hold V -- 8 ticks of spin-up, then a round every 2 ticks from alternating shoulders (10 a second), hitscan
  with 2.5 deg spread, range 36, **3 damage a round (30 a second sustained**; the Mk 7 Wrist Lasers are 32, its Unibeam 34), heat vent
  +5 a second (20 s straight to full; locked at 100 like the rest), 6 energy a second, no cooldown. Projectiles, not a beam: no
  BeamClash; bullets don't light oil. Yellow dust tracers, a muzzle flame, the existing `ironman_minigun_spin / fire / stop` sounds,
  the held "shoulders squared" pose. Drawn on the shoulders while picked (`client/ironman/ShoulderMinigunLayer`, every viewer): a silver
  housing with a red stripe and a six-barrel cluster that spins up off the synced `ua_minigun` tick, the muzzles flashing while firing.
  HUD: V lit + GUNS tag while firing.
* **Tests** (`IronManUnifiedKitGameTests`): `repulsorsAndLasersIgniteOil` (Mk 2 / Mk 6 / Mk 9 repulsor + Mk 6 lasers),
  `mk7ShoulderMinigunsSpinUpFireAndHeatTheVent` (spin-up, vent step, ~10 x 3 a second, release). Films in
  `docs/screenshots/v0177/im_unified/` (`oil_*`, `mk7_shoulder_miniguns_*`); harness `scratchpad/OilMinigunFilmHarness.v0177.java.txt`.
## v0.17.7 -- Micro-Repeaters: the suit-up follows the situation (user)

User: "If player calls the armour using the micro repeaters then the suit has to suitup differently based on the situation aswell
please, if player is in combat then maybe the chestplate for more protection or the gauntlets first to shoot repuslor blasts, if player
is falling then the gauntlets and boosts first so that the player can start flying".

* **Situation** (`MicroRepeaterCall.situation`, priority FALLING > UNDERWATER > COMBAT > CALM): falling = airborne (not riding / gliding /
  swimming / flying) with 1.5+ blocks of fall, dropping faster than 0.35 b/t, or no ground in the 3 blocks below; underwater = head
  under water; combat = hit by a mob in the last 10 s (`COMBAT_MEMORY_TICKS` 200), or a hostile within 16 blocks targeting you.
* **Orders** (`MicroRepeaterSchedule.situationalOrder`, the seed only picks which side leads; faceplate always last): calm = boots, hips,
  chest, back, shoulders, gauntlets, helmet; combat = chest, back, gauntlets, shoulders (the whole chestplate in the first six), helmet,
  hips, boots; falling = boots, gauntlets, chest, back, hips, shoulders, helmet; underwater = helmet, chest, back, gauntlets, shoulders,
  hips, boots. Replaces the random order. `State` gained `order` (packed, 4 bits a part), `situation` and `rush` (optional codec
  fields; an older saved call still uses its seed's shuffle).
* **Re-plan mid-call** (`resituate`, every tick): the call only escalates. When the situation becomes more urgent, the parts already
  launched keep their places and the rest follow the new order (`reorder`), so nothing in the air changes course. Jump off something
  mid-call and the boots and gauntlets come next.
* **Rush** (called while falling): the suit bursts at once (`RUSH_STEP_OFF` 8, no walk), the parts fly at most `RUSH_MAX_FLIGHT` 12
  ticks, arrive `RUSH_GAP` 3 apart and latch / unfold in 2 + 8 -- both boots are on (hovering) about 1.7 s after the call, so a fall
  from ~25 blocks up is caught. (Filmed first at the normal build speed: from 45 blocks the player landed just before the boots.)
* **Early abilities** (`earlyAbilities`, both sides read `built(part, age)`):
  * both gauntlets built -> **R fires the suit's own Repulsor Blast** before the rest is on (`repulsorKey`, ArmourySpec damage and cooldown;
    first in `IronManAbilityManager.handle`);
  * both boots built -> the real boots are on and the **boot thrusters hold you up**: client-side hover (`MicroRepeaterClient.hover`: the
    fall eases to a 0.05 b/t sink, Jump climbs, sparks under the feet); the server keeps fall distance at 0. Still airborne when the
    call ends -> Iron Man flight switches on (`IronManFlight.setFlying`);
  * chest + back built (chestplate not yet worn) -> **Resistance I** (30-tick, non-ambient so `IronManPassives` leaves it alone);
  * helmet shell built (helmet not yet worn) -> **Water Breathing**.
* **HUD hint** (`MicroRepeaterClient.renderHud`): left middle, the situation line in gold ("Falling: boots first" ...) and a cyan line per
  system online ("Repulsors online [R]", "Boot thrusters: hover", "Chest plating: protection", "Helmet seal: air"), wrapped at 150 px.
* **Tests:** + `eachSituationHasItsOwnOrderFaceplateLast` (orders, pack / unpack, re-plan keeps the launched prefix, rush timing, HUD
  widths), `theSituationIsReadFromWhatYouAreDoing`, `fallingBringsTheBootsFirstAndTheyHoldYouUp` (rush, boots worn early, fall distance
  held at 0), `combatBringsThePlatingThenRepulsorsFirst` (Resistance with chest + back, no repulsor before the gauntlets, a real
  Repulsor Blast mid-call), `underwaterTheHelmetComesFirstForAir`, `startFallingMidCallAndTheRestRePlan`. Gametests can force a
  situation with `MicroRepeaterCall.forceSituation` (cleared by `ServerStateReset`).

## v0.17.7 -- Stark Gear: the Micro-Repeaters only; the Stark Glasses and Colantotte Bracelets removed; a new Stark Gear screen (user)

User: "for now only have the micro repeater implant please but make the stark gear screen better" -- then picked "Remove them".

* **Removed:** the Stark Glasses (night vision, Mk 8+ calls, Phoenix) and the Colantotte Bracelets (Mk VIII-only fast pod call, used up,
  issued by the platform): `StarkGlassesItem`, `ColantotteBraceletsItem`, `ColantotteBracelets`, `StarkGlassesLayer`,
  `ColantotteBraceletsLayer` (+ its first-person hook), the glasses recipe, creative-tab entries, the HUD's "call Mk VIII" chip, the
  picker's glasses / bracelets lines, `IronManSuitCall.braceletCall`, the fast pod (`fastCall` is always false, nothing is consumed),
  `IronManSuitUpManager.braceletSuitUp` (always false, so the wrap-on is never chosen; its animation code is left in place), the
  glasses' Night Vision (`IronManSuitTicker` keeps its own `isOptic`), the Guidebook "glasses" / "bracelets" sections, and their lang
  keys one by one (34). `ModAttachments.COLANTOTTE_SERIAL` stays registered so old saves load cleanly.
* **Migration** (`gear.RetiredGearItem`, the RetiredSuitFormItem pattern): the `stark_glasses` / `colantotte_bracelets` ids stay
  registered as retired items (no recipe, no tab, hidden from JEI via `IronManItems.retiredFormItems`). Each one becomes a pair of
  **Micro-Repeaters**, one for one -- in a player's inventory (main, armour, offhand), worn in the gear slot (`StarkGear.tick`), or the
  moment it is picked up out of a container -- with "Old Stark gear swapped for Subdermal Micro-Repeaters". Chosen over a material
  refund so nobody who could call a suit loses that.
* **The Micro-Repeaters call every suit** (`StarkGear.canCall` = repeaters worn; `phoenixArmed` = repeaters worn): Mk VI and later as
  the twelve-part flight (situational order), the Mk I to Mk V by the ordinary whole-suit delivery (couriers / pending travel), the
  Hulkbuster by its orbital drop (its Uplink unchanged). This also lifts the Era I "Gantry only" rule for calls made with the repeaters
  (`EraOneGantry.refuses`, `IronManSuitCall.gather`) -- the user asked for Mark 1 to 9. Without the repeaters nothing is called
  (silently, as since v0.15.7); carried-suit C, platform / Gantry suit-ups and standing suits need no gear. Shift+C without them does
  nothing. Gametests can tag a pair `StarkGear.TEST_PLAIN_CALL` to exercise the older deliveries (couriers, pod, travel wait) for a
  Mk VI+ suit -- the shared helper `StarkGearV0177GameTests.wearRepeaters` does; `wearRealRepeaters` is the untagged pair.
* **The new Stark Gear screen** (`StarkGearScreen`, layout `StarkGearLayout`, 312 x 230 -- fits a 320 x 240 GUI): a holographic console
  in three panels over the inventory -- INFO (the hovered gear item, else the worn one: name, what it does, what it calls, Phoenix; the
  empty-slot text says what is missing), BODY (a slowly turning model of you on a blue grid with moving scanlines and a hologram tint;
  each gear slot sits on the body with a leader line to where it is worn -- `StarkGearLayout.BODY_SLOTS`, today only the IMPLANT at the
  right forearm; more slots are more rows, the menu adds one slot per row), STATUS (live: Suit calling ON / OFF, Protocol Phoenix
  ARMED / mm:ss / OFFLINE, Bound platforms, Suits ready to call, Hulkbuster Uplink CARRIED / NONE). The counts come from the server
  (`StarkGear.StatusPayload` on opening and on every slot change; `StarkPlatformRegistry.countOwnedBy`). The side panels slide in over
  0.3 s; the gold slot rim pulses; every line is wrapped or fitted.
* **Text:** the I page / Guidebook lines that named the glasses now name the Micro-Repeaters (controls, screens, Phoenix, Sentry, remote
  pilot, Mk VII / Mk VIII / Mk IX pages); the Micro-Repeaters guide, JEI page and tooltip say they call every suit and arm Phoenix.
* **Tests:** new `StarkGearV0177GameTests` (only the implant fits the slot, old glasses / bracelets refunded in the pack, offhand and
  slot, no recipe, kept out of JEI; nothing called and Phoenix offline without the implant; every suit callable with it; a Mk IV called
  whole and worn; the Mk I called with it; the new screen's layout and text fit; the status rows follow the state). Removed
  `StarkGlassesV0151GameTests`, `ColantotteBraceletsV0154GameTests`, `ColantotteBraceletsV0156GameTests`; the older call tests switched
  to the shared helper; Mark 8 / Sentry / Mk VII-call / picker tests updated to the implant.
* **Screenshots:** `docs/screenshots/v0177/stark_gear/` (GUI scale 2): `gear_opening` (panels sliding in), `gear_worn`, `gear_worn_turned`,
  `gear_empty`.
* **Mk IX pink-red energy** (user: "Make the mark 9s repulsor and energy stuff the same pink red as his repulsors"): `IronManArmoury.MK9_PINK` 0xFF5A6A (its Repulsor Blast bolt, beam kind 36). Mk IX-only beam kinds 38 (Charged Repulsor bolt), 39 (held Unibeam), 40 (held Wrist Lasers), drawn pink-red with a pale-pink core in `IronManAbilityVisuals`; the held two hide in a beam clash and report the pink to BeamClash. `SHIELD_STYLE_MK9` pink bubble (`IronManArmoury.shieldStyle(suit)`, both sides); pink charge sparks, Unibeam charge rings and laser hit dust; the shared Mk VI palm / chest / wrist rings follow the wearer (`IronManMk6Visuals`); HUD Shield / Charge / Unibeam rows and the lit V cell in the pink. Repulsors, the barrage and the sentry shots were already kind 36. Fire stays fire: Heat, White-Hot, the Nova, the heat-vent steam. Test `mk9EnergyIsItsRepulsorPinkRed`; stills `mk9_pink_*` in `docs/screenshots/v0177/im_unified/`.

## v0.17.7 -- Protocol Phoenix removed; the Micro-Repeaters back to the Mk VI-IX; calls from anywhere in the dimension (user)

User: "Remove the phoenix protocol please / the micro repeater should only be able to call mark 6, 7, 8 and 9 please / make it so that
you can call suits from anywhere in the same dimension, even if its in unloaded chunks please, this has to work".

* **Protocol Phoenix removed:** `ProtocolPhoenix` deleted with every trigger (the ALLOW_DEATH takeover, the incapacitated input /
  damage / interaction vetoes -- `ProjectHeroMod.titanFrozen` keeps only the Titan case --, its tick, the join / respawn clears),
  `TonyStark.phoenix*`, the transient emergency fields, the JARVIS line, the HUD chips, the Stark Gear status line and info line, the
  Guidebook section and its lang keys (15). `TonyStarkState.phoenixReadyAt` is still read / written so old saves load; nothing uses it.
  Tests that covered it were removed (HeroPack, Mark 8, suit-up, unloaded-platform Phoenix).
* **Scope:** `StarkGear.canCall` = the repeaters worn AND `MicroRepeaterCall.callable` (Mk VI `mark_2`, Mk VII `mark_6`, Mk VIII
  `mark_vii`, Mk IX `mark_9`). Mk I-V and the Hulkbuster are refused with "The Micro-Repeaters only call the Mk VI, VII, VIII and IX"
  and are not listed in the picker (a carried suit still goes on); the Era I Gantry-only rule is back as it was. Glasses / bracelets
  stay removed. (Gametests keep a `TEST_PLAIN_CALL` pair that calls any mark by the older deliveries.)
* **Anywhere in the dimension -- how it works:**
  * *Platforms* (`StarkPlatformRegistry`, unchanged): a far or unloaded platform's chunk is loaded synchronously under the 100-tick
    `projecthero_suit_call` ticket (`IronManChunkTickets.loadPlatform`), the block entity hands over its four real stacks at once
    (home-tagged, stamped with the rack's integrity / energy) and updates the registry; the ticket lapses by itself and the chunk is
    saved with the empty rack. Nothing walks through unloaded terrain: past 64 blocks (or not entity-ticking) the call is `KIND_FAR`
    -- the parts travel unseen for 0.45 ticks / block beyond 28 blocks (at most 30 s, shown as the ETA) and then fly in from 28 blocks
    out along the platform's bearing. Distance cost 3 % + 1 % / 40 blocks (cap 30 %), checked before anything moves.
  * *Sentries* (new `data.StarkSentryRegistry`, SavedData): every sentry records its UUID, owner, suit, dimension, block and first-seen
    time when it steps out, every second while it ticks and when it is unloaded with its chunk; it is dropped only when the sentry is
    really gone (killed / discarded -- crated, stepped into, called back). The picker lists unloaded sentries (charge / condition "--").
    A recall (`MicroRepeaterCall.recallFarSentry`) puts a 200-tick `projecthero_sentry_call` ticket at level 31 (entity-ticking) on its
    chunk and waits up to 6 s (`LOCATE_TICKS`) for the entity to load (`tickLocating`, found by UUID; the ticket is refreshed while
    waiting), then `callSentry` takes its stacks (`packIntoCrate`, the sentry is removed) and the parts come in from its bearing. A
    record whose chunk loaded without the sentry is stale and is dropped; "%s could not be reached".
  * *Edge cases:* a second press / a second player finds the rack empty or the sentry gone (nothing duplicated); a cross-dimension
    suit is never listed and the empty picker says "Your suits are in another dimension" (`suitsOnlyInOtherDimensions`); dying mid-call
    cancels it and the pieces still on their way go back to the platform they came off (`IronManPlatformReturn.depositNow`, loading
    it if needed; no home -> keepInventory / dropped); a sentry being located is simply dropped (nothing was taken yet); logging out or
    changing dimension mid-call puts the suit on at once; a server restart mid-call puts it on at the next join (the stacks are saved
    on the player).
* **Tests:** new `IronManMicroRepeaterFarGameTests` -- a Mk VII on a platform ~1,560 blocks away in a verified-unloaded chunk (listed,
  called in twelve parts at once, far kind with the capped travel, from the platform's bearing, registry + platform empty, energy less
  the cost and integrity kept, no duplicate from a second press, worn after), a Mk VIII sentry stepped out ~1,560 blocks away, its chunk
  unloaded, recalled with C (located, found, the record gone, integrity kept, worn, no sentry left when the chunk reloads), and a Nether
  sentry refused with the other-dimension message. Updated: the Micro-Repeaters / Stark Gear suites (Mk VI-IX only, no Phoenix, death
  returns the suit), the Hulkbuster call tests use the test pair.
* **Numbers (user):** Mk 2 Repulsor Flash 12 (was 6), Golden Uppercut 15 (was 14, still the Mk 2 G); Mk 6 / 7 / 8 / 9 Repulsor Blast tap cooldown 0.5 s (10 ticks, was 0.75 s). The Mk VI / VII / VIII / IX Guidebook bodies were rewritten for the shared kit (they still described the old moves).

## v0.17.7 -- carried suits: C puts them on at once, middle-click folds an attache suit (user)

* **C with a suit in your pack** (`IronManSuitCall.autoEquipInventorySuit` -> `IronManSuitUpManager.quickEquip`): the carried pieces (main inventory / offhand only) go straight on whole (`receivePart(..., false)`), with a clamp + servo sound, a chest flash, sparks and the faceplate seal; energy / integrity load from the chestplate (else any piece). Same gates as before: Era I suits still Gantry-only, the developed-or-carried-whole rule. Untouched: the Hulkbuster (falls back to its own build-on), the airborne Mk VIII orbital pod, a packed Mk V suitcase, the Gantry, the Suit Platform and the Micro-Repeaters. The 25 s by-hand suit-up (`beginSuitUp(..., true)`, `IronManManualSuitUp`) is no longer reached from C.
* **Middle-click fold** (`client.mixin.AttacheMiddleClickMixin` -> `network.AttacheFoldPayload` -> `EraOneAttache.foldFromInventory`): in any inventory screen, middle-click a piece of an `ATTACHE_FOLD` suit (Mk III, Mk V, Mk VI) while all four pieces are carried (main inventory / offhand) and they fold into its Stark attache case, which takes the clicked slot (the pieces keep their stamps inside the case). Creative: plain middle-click stays vanilla copy-stack, the fold is Shift + middle-click. Same fold sounds / sparks / message as the worn fold; the server re-checks everything.
* Tests: `IronManUnifiedKitGameTests.cWithACarriedSuitPutsItOnAtOnce` / `middleClickFoldsACarriedAttacheSuit`; `IronManHandSuitUpV01511`, `V01422` and `IronManV01515` updated (the by-hand build is driven directly).

## v0.17.7 -- Remote Pilot removed from the Micro-Repeaters picker (user)

User: "For the micro repeaters remove the ability to pilot the suits please, it doesnt make a lot of sense". The PILOT button on the
Call Armour cards (`IronManDroneCardButton`) and its `IronManDroneDeployPayload` are deleted, with the Guidebook "Remote Pilot" section
and its four lang keys. That button was the only way to start a remote link, so players can no longer pilot a suit at all. The drone
engine (`IronManDrones`, `IronManDroneEntity`, the input / link payloads, HUD and messages) stays so a drone out in an old save still
links, flies home and docks; `IronManDrones.deploy` is only called by `IronManDroneV01429GameTests`.

## v0.17.7 -- Micro-Repeaters: real flight mid-call, hits land, the flight parts rescue a fall (user)

User: "When calling the armour and repulsor flight comes online then make it actual cruising repulsor flight ... make it so that player
can take damage while suiting up ... if player is far from the suit and falling ... have the flight parts come a lot faster".

* **Real flight mid-call:** `MicroRepeaterCall.flightOnline` = the real boots are worn and both gauntlets have built on. From then an
  airborne wearer is put into the suit's normal flight (`IronManFlight.setFlying`: directional flight, flight pose, thrusters, energy
  drain); the double-tap take-off is allowed too (`IronManFlight.toggle` skips `blockedWhileAssembling` for it). `IronManSuitUpPose`
  steps aside while flying mid-call, so the arms-out call pose never fights the flight pose. The other parts keep flying to the
  (moving) body and building on in the air.
* **Damage:** `IronManDamage.suitUpImmune` (the v0.15.3 rule: nothing hurts a Tony Stark player while any suit assembles) now excludes a
  Micro-Repeaters call. Every other suit-up (Stark Gantry, by hand / Mk 1 build, couriers, pod, sentry step-in via
  `IronManSentryEntity.steppingIn`) keeps it -- deliberate there, not changed.
* **Fall rescue:** `State.rescue` (synced, saved, default -1) is the call tick a fall started: 0 for a call made while falling, or the
  tick `resituate` sees a fall begin mid-call. In `MicroRepeaterSchedule.Timing`, from that tick the boots then gauntlets that have not
  left yet skip what is left of a far source's unseen travel (`RESCUE_TRAVEL` 4 ticks at most), fly in `RESCUE_FLIGHT` 8 ticks,
  `RESCUE_GAP` 2 apart, and latch / unfold in 1 + 5 (per-part `flight(p)` / `latch(p)` / `unfold(p)`). Timing from the fall: boots
  worn at 20 ticks (1 s) and the gauntlets (flight) at 24, whether the suit is 30 or 1,500 blocks away -- so any drop of more than ~15 blocks from where the fall
  is noticed (a vanilla free fall covers 14.6 blocks in 20 ticks) is caught; shorter drops land first and hurt a little, as before. The other
  parts keep their normal arrival times and the call still ends when it would have.
* **Tests:** `IronManMicroRepeaterGameTests.hitsLandDuringTheCall`, `IronManMicroRepeaterFarGameTests.fallingFarFromTheSuitTheBootsAndGauntletsRushInFirst`
  (1,560-block platform, boots before a 40-block fall lands, real flight starts by itself, the rest still on the 30 s trip) and
  `aFallMidCallRushesTheFlightPartsPastTheTrip` (timetable maths).

* **Boost effects follow the flight pose (user):** the Mk VI Flight Boost flames and its ribbon trail, and the Mk IV Hydro boost bubble wake, now come off the POSED boot soles and palms via `IronManFlightFxClient.posedNozzles` (the same limbs, lean, bank and bob as the drawn body and the shared jets); before they were placed from the look vector as if standing. Checked: the Mk III / Mk IX / shared sprint boost draw only the posed jets, the Mk VIII back thrusters already use the leaned body centre. Films `mk6_boost_*`.

## v0.18.7 -- Micro-Repeaters: the body reacts, MK42 fold / unfold, Bent or Straight limbs (user)

User: "watch these videos, these videos were the inspiration for the subdermal micro repeaters suit calling system ... add animations
for the players body reacting to the suit attaching itself to the player, animations for which piece is flying to the player next,
animations for if the player is calling the suit while falling or calling the suit while running or jumping or standing still ...
multiple different variations ... work seamlessly with one another, make a version of the animations with bent limbs and one without
... right now the player is kinda just frozen in one pose ... look at how the mk42 armour pieces folding into each other and unfold
around or on the player". User's answers: both limb styles ship, picked by a client setting (default Bent); the player keeps control
(the body layers reactions on what they are doing); only Micro-Repeater calls (Mk VI-IX) -- Gantry and the other suit-ups unchanged.

**What the clips show** (the user's three Iron Man 3 clips; reference only, nothing from them is shipped or kept in the repo):
* *Mark 42 test (workshop):* Tony summons with a raised fist; the gauntlet slams into his raised hand and throws the arm back, he
  turns his head and looks at it and flexes the fingers; a shoulder piece twists his torso; he stands with his arms flung out wide
  (a "W", palms up) as pieces hit both arms; leg pieces kick a leg up and spin him; the chest / back pieces knock him off balance
  into a crouch, down onto a knee, and he gets back up. He always turns his head toward the piece about to hit.
* *Malibu attack:* the suit wraps a flailing body piece by piece (arms out, body twisting); Tony staggers through dust hunched over,
  a forearm up over his face, each piece shoving him; the gauntlet close-up shows the MK42 segments -- bands stacked at the hand
  slide up the forearm one over the next; the faceplate closes last.
* *Escape scene:* arm raised (still cuffed) for the gauntlet, which yanks him off his feet; later he walks toward the camera down a
  corridor, arms held a little out, the back and leg pieces latching from behind with a jolt each step, never stopping.
* *The MK42 fold:* every piece flies in compact -- its plates folded / telescoped into a small chunk -- and opens round the limb as
  it lands: the sides swing round, then the segments slide out over each other.

**Body animation** (client `client/ironman/MicroRepeaterPose`, hooked first in `IronManSuitUpPose.apply`, which keeps only the faceplate
beat during these calls; the old arms-out receive pose is gone for them). Everything comes from the synced timetable (no new packets:
`MicroRepeaterSchedule.Timing` already tells every client which part lands next and when) plus the player's own movement, layered over
vanilla's animation so running / jumping / falling all keep working:
* **Movement states** eased per player (exponential, 0.28 / tick, so no snaps): stand, run (from `walkAnimation.speed`), jump
  (airborne, not falling), fall (dropping > 0.28 b/t or fall distance > 2), hover (airborne with the boots online), fly
  (`IRON_MAN_FLYING`). Eased in over 6 ticks at the call start and out over 9 after the call ends (the last timetable is kept).
* **Variations** (picked by the call's seed; combat never gets the chest-out stand): standing -- *catch* (arms out, forearms forward,
  the MK42 test), *brace* (a guarded half crouch, fists up, the Malibu attack), *defiant* (chest out, arms a little back, the escape
  walk); running -- *sprint* (bent pumping arms, leaning in), *shield* (hunched, left forearm up over the face), *reach* (arms held out
  from the sides, a short swing); jumping -- *tuck* / *spread*; falling -- tumbling and flailing (windmilling arms, cycling legs) that
  spreads into a starfish to catch the parts once they are in the air; hovering -- legs together, arms down and out; flying -- the
  flight pose untouched, with reactions on top at ~half strength. Idle breathing keeps a held stance alive.
* **Anticipation** (`Timing.next`): from 12 ticks (6 for a rescued part) before a part lands, the head turns to where it is drawn
  (`MicroRepeaterClient.flyingPos`, over the shoulder at most, the torso takes the rest) and its limb gets ready: the arm points at an
  incoming gauntlet with the hand open, the arm lifts out for a shoulder, the foot lifts into its boot (arms out for balance, the
  other knee softens), the leg opens for a hip, the arms swing back and the chest pushes out for the chest plate, the body leans into
  the back plate, the head looks then bows into the helmet and comes up for the faceplate. Later parts already in the window ready
  their limbs at a third of the weight. Running keeps the run's legs (leg readying at a quarter).
* **Impacts** (`MicroRepeaterSchedule.impactWeight`: chest 1.0, back 0.9, helmet / gauntlets 0.6, shoulders / hips 0.5, boots 0.45,
  faceplate 0.3; x0.75 running, x1.15 airborne, x0.55 flying): a 1.2-tick rise then a damped swing back (overshoots slightly) over
  18 ticks (faster for rushed / rescued parts). Chest: knocked back, hips dip, a step back, arms flung forward; back: shoved forward,
  head snaps back; shoulder: that side pushed down, torso twists; gauntlet: the arm thrown back and the torso turns with it, then
  (standing) the hand comes up in front and he looks at it; hip: the leg kicked out; boot: a stamp, the knee gives; helmet: the head
  knocked forward. A servo tremor shakes the limb while it locks (latch + 40% of the unfold). Your own camera kicks a little on the
  chest, back, helmet and gauntlets (`QuirkCameraFx.shake`, scaled by the vanilla Distortion Effects slider). When the faceplate is
  done the body squares up (chest out, arms a touch out) and fades back to vanilla.
* **Output:** torso pitch / yaw / roll about the hips (body, head and shoulders move with it, like vanilla's attack twist), a hip dip
  (legs take it), head, arms with elbow flex, legs with knee flex.

**Bent / Straight** (client setting `RepeaterPoseSettings`, `config/projecthero_ironman.json`, default Bent; the **Limbs** button at
the top right of the Stark Gear screen, wrapped tooltip `screen.projecthero.stark_gear.limbs.tip`; it changes only your own view):
every pose is written once with elbow / knee flex. Bent hands the flex to `JointedLimbs` (the shared mitred elbow / knee renderer --
skin, sleeves and armour all bend). Straight folds it into the shoulder / hip angle (55% of an elbow, 50% of a knee) so the hand / foot
lands about where the bent limb puts it, lifts the boot leg straight, and takes a dip with a straight-legged splay instead of bent
knees (that splay is gone since v0.18.11, see below).

**MK42 fold / unfold** (`MicroRepeaterClient.foldPlan` / `folded`, replaces the plates growing out of an edge): each plate gets hinges
and a segment slide. *Folded* (flying, and at the burst off the standing suit): every side face of the part is swung 90 degrees flat
under the main panel on their shared edge (0.45 px inset per layer), the face opposite the panel folds twice (onto a side face, which
folds under the panel), and the segments along the limb are telescoped onto the first one (88% of the way, each a little proud of
the last so they stack): gauntlet onto the hand, boot onto the heel / sole, shoulder onto the cap, hip onto the belt, helmet onto the
back of the head (the helmet has no hinges: its swinging side plates read as big grey slabs on film, so it only telescopes shut from the back); the chest / back plates bunch toward the reactor / spine. The part flies as a compact stack of real suit plates.
*On the body*: the side faces swing round the limb first (nearest the latch first, 0.02 + 0.09 per face, each over 34% of the unfold;
the opposite face from 30%), then the segments slide out one over the next (from 26% + 50% x how far along the limb, each over 24%;
the chest / back from the centre out). Plates are shaded darker until they settle. The faceplate keeps its own settle and eye light.
In Bent mode the plates below the elbow / knee bend with it (1 px blend across the joint), and a part flying to a bent forearm or
shin aims for the bent spot (`recordModelPoints` applies the joint).

**Hand-off fix:** a piece equipped by the call has no lock-on clock, so for 3 ticks `IronManSuitReveal.progress` reads 0 and the
real armour drew it as a grey exploded shell round our unfolded parts (seen on the helmet right as the faceplate shut).
`MicroRepeaterClient.stillDrawing` now makes `IronManAssemblyClient.apply` skip every bone of a piece the call still draws.

**Tests:** `IronManMicroRepeaterGameTests.theNextPartStepsThroughTheLandingsAndTheChestHitsHardest` (every situation, rushed and
rescued: the next part changes only on a landing tick, every part comes next once, the faceplate last, nothing after it; the chest
hits hardest, then the back; the faceplate less than the helmet). The pose itself is client-only (filmed).

**Films:** `docs/screenshots/v0.18.7/repeater_suitup/` (MP4 + frame sheet each, Bent and Straight): the three standing variations,
the three running ones, both jumps, a fall, close-ups of the gauntlet / boot / chest fold-out, and first person. Harness
`scratchpad/MicroRepeaterPoseHarness.v0187.java.txt` (installer `scratchpad/v0187/repeater_pose_harness.js`, flag
`run/mrpose.flag` = "screenshots bent|straight"; `MicroRepeaterPose.forceVariant` picks the variation), encoder
`scratchpad/v0187/repeater_pose_films.js`.

### v0.18.7 round 2 -- calmer body, a head that watches (user)

User: "the animations are good but it looks like the character is dancing and shaking, the players head should watch every piece and the
body reactions shouldnt be that strong ... the players head shouldnt snap from piece to piece". `MicroRepeaterPose`:
* **Watching head** (`watch()`): every frame the head chases the drawn in-flight position of the next part still in the air (a part
  within 2.5 ticks of landing hands over to the one after it early), through a critically damped spring (0.28 rad/tick natural rate,
  turn rate capped at 0.14 rad/tick). With nothing in the air it eases back to where the player looks. Neck limits 1.1 yaw / 0.8 pitch;
  past the yaw limit the torso turns a little. The helmet nod (0.22 rad, was 0.35) takes the head over for its last 6 ticks.
* **Impacts** x0.35 (`IMPACT_SCALE`), a 2-tick rise then an eased settle (round 1 swung through rest = the shaking); the servo tremor
  is gone; the gauntlet glance is half-height and slower (24 ticks) and no longer cut off mid-move by the impact window.
* **Limb readying** x0.5 on a squared time ramp (16-tick lead, was 12; release over 8 ticks, was 4). Round 1 switched weights the
  instant a part became "next" -- a visible flick; now purely time-based.
* **Falling** flail at half the swing and ~60 % of the speed. **Camera shake** chest / back only, 0.18 x weight^2 (was 0.55 on four parts).
* The call age is kept monotonic per player: a server time sync can set the client clock back a tick, which replayed beats as a flick.
* Measured on the standing catch call (model angles logged every tick): biggest head-yaw step per tick 1.23 -> 0.07 rad, head-pitch
  1.11 -> 0.14, total head-yaw travel 19.5 -> 1.7 rad, torso pitch range 0.86 -> 0.18, torso yaw range 0.94 -> 0.07, right-arm travel
  8.3 -> 3.9 rad, left-leg direction reversals 21 -> 5.
* Films replaced: `bent_stand`, `bent_run`, `bent_fall`, `straight_stand` (+ `bent_stand_before_after.mp4`). The close-up, jump,
  first-person and other Straight films are still round 1.

### v0.18.7 round 3 -- Straight is the default (user)

User: "This is much better but I like the straight limbs much better. Add those to the game please". `RepeaterPoseSettings` now
defaults to Straight (`repeaterBentLimbs = false`), and a new `repeaterLimbsVersion` (2) moves every saved setting from before this
change to Straight once (a file without the key reads 0: it cannot tell "never touched" from "picked Bent", and Bent was the default
then). Bent stays one click away on the Stark Gear screen's Limbs button; its tooltip and the Guidebook say Straight is the default.
Films refilmed in Straight with the calmer body: `straight_run`, `straight_jump`, `straight_fall`, `straight_close`, `straight_fp`.

### v0.18.11 -- Sentry Mode opens at the front (user, from the film)

User: "change how the player enters and exits the suit in sentry mode please and how the suit opens and closes around the player
aswell according to whats in the video". Every Sentry Mode suit (Mk VI, VII, VIII, IX, XI-XV); the Hulkbuster keeps its climb.
* **How it moves now:** "The approved step-in and step-out films" at the end of this file. The older numbers here (14 plates, the lit frame) are history.
* **Plates** (`SentryPlates`, 14 of them, one clock): faceplate, helmet, chest, belly, upper arms, forearms, thighs, shins, boots.
  Open in 14 ticks (faceplate lifts first), shut in 25 (arms, legs, chest, belly, helmet up from behind with the face showing, a
  pause, faceplate last). Drawn by `SentryFrontPlates`: the suit's own boxes cut into a standing back shell and hinged front plates,
  a dark lining and a thin lit frame inside. Nothing is added to the models.
* **Out:** walks FORWARD 1.3 blocks, one foot then the other, the arms last; the suit seals itself behind them, eyes on, a palm up.
* **In:** right in front of the suit they turn their back to it (6 ticks, the view eases round) and step BACKWARDS in (16 ticks).
* **In from the back** (user: "enter from the back and the front"): `sideFor(owner)` picks the side when they right-click (or Shift+C):
  the nearer of front and back, the other if that one has a wall or a drop, and only then `turnToRoom`. Synced as `back()`. The back opens
  on the same clock as the front (`SentryFrontPlates.back` mirrors the cut: the front stands, the backs swing out, the helmet's back is two
  doors, and the nape folds down first and seals last on the faceplate's window); the owner walks FORWARD in. The faceplate never moves.
  Out is the front (the back with an enemy in front of them), and a rescue, a mid-air catch and a lent suit always open at the front.
* **Called with H, sent to a friend, or Defense's rescue** (user: "the suit should fly to the player and open up in front or behind and then
  fly onto them tracking their movements and then close on them, it shouldnt slow the player down"): nobody is walked, held, turned or slowed.
  `entity/SentryFlyOn` is the one sum for all three, run by the server and by every client from the wearer's own place: within 5.5 blocks with
  the way clear it takes 14 ticks to draw level (1.25 blocks off, less where there is no room), opening; 10 to glide on; then the usual close
  (`STEP_FLY_ON`, `STEP_ROUND`, `PHASE_FLY_ON`; a friend: `LEND_FLY`/`LEND_CLOSE`). Hits stop from the glide on. A wall in between or a
  teleport before the glide sends it back to the ordinary flight. Falling fast enough: the mid-air catch.
  Which side opens (`entity/SentryCallSide`; user: "if the suit is in front of you it opens up in the bsck and equips that way but if its
  behind you it opens up in front"): in front of them the back, behind them the front, chosen from where it really is as it comes in and kept.
  A wall on that side: the other one. Drawn by `SentryFlyOnClient`: from the glide on in a player layer, each plate on the wearer's own
  limb; in first person from the walk cycle. A suit sent straight off its owner slips off them the same way (`STEP_SLIP_OFF`).
  Right-clicking a standing suit still walks its owner in. The Hulkbusters keep their own ways in.
  A cloaked Mk XII uncloaks as it opens (`setOpen`), so its owner never shows through its plates.
* **Defensive rescue:** lands 1.3 blocks behind the owner, facing the same way, already opening. A mid-air rescue wraps at once.
* **Room:** no room in front (wall, ledge, water) -> the suit turns to a side that has it; boxed in all round -> it opens on the spot.
* **Hand-over:** `IronManSuitUpManager.wearClosed` -- the pieces are simply worn from then on (no sparks, clamps or second faceplate).
* **First person:** the suit is drawn unculled round the lens (`FirstPersonBody.companion` says no to it), dark inside until its HUD is on.
  `IronManStepInputMixin` stands the owner up while they step (sneak + C would leave them crouched in it).

**Tests:** `IronManFrontEntryGameTests` (calls too), `IronManBackEntryGameTests`. Call films: `docs/screenshots/v0.18.11/call_side/`, harness `scratchpad/v01811/callside/`. **Films:** `docs/screenshots/v0.18.11/iron_man_sentry_age/front_entry/` (harness mode `steps`).

### v0.18.11 -- the parts come in from everywhere (approved from the film sheet, 3:36-3:57)

`suit.MicroRepeaterPaths`: pure, picked by the call's seed so every viewer sees the same. Each part draws one of the ways that suit
where it lands: OVER (the old arc), LOW (skims the ground, up at the last), BEHIND (round to his back; the back plate always),
ABOVE (up, then down on him), ROUND (a wide curve to the far side); the faceplate always OVER. One part a call, in half the calls two,
shoots 1.5 blocks past him and swings back (arms, shoulders, hips only). Rushed (fall rescue) and rescued parts keep the plain arc.
**Only the way changes:** launch, arrival, order and rescue stay `MicroRepeaterSchedule`'s, and `MicroRepeaterPose` is untouched
(IMPACT_SCALE, head spring, leg caps). His head and arms follow the **plain** arc (`flyingPos`), not the part's real way: chasing parts
round his back took the head's travel from 1.7 to 4.9 rad a call. Test `thePartsComeInDifferentWaysAndAllLand`.
Measured on three filmed calls (round 2 in brackets): head yaw step 0.05-0.10 (0.07), pitch step 0.12-0.15 (0.14), yaw travel 1.4-2.1
(1.7), torso pitch range 0.17-0.23 (0.18), torso yaw 0.07-0.10 (0.07), arm travel 4.0-4.2 (3.9), leg out 0.079 (cap 0.08).

### v0.18.11 -- the legs stay under him during a call (user)

User: "iron man players do this weird suitup pose sometimes when calling the armours, please fix this i dont want the legs to be spread
out like this its really weird". Straight limbs paid for every hip dip with a splay of acos(1 - dip / 12): steep near zero, so half a
pixel opened each leg 17 degrees. The brace (one standing call in three, two in three in combat) dips more than a pixel, and every hit
added some. `MicroRepeaterPose` now:
* **Straight:** the hips never dip and the outward leg angle eases into a cap: 0.08 rad (4.6 degrees) standing / running
  (`LEG_OUT_GROUND`), 0.12 rad (6.9) in the air (`LEG_OUT_AIR`). Standing, the knee flex is no longer folded into the hips, so the
  legs stand straight down. The brace reads through the lean, the fists and a small front / back foot offset.
* **Both limb styles:** the brace opens the legs 0.08 (was 0.18), the jump spread 0.12 (0.30), the falling starfish 0.12 (0.35), the
  tumble 0.12 (0.15). Bent keeps its bent-knee dip.
* **Head:** the tipped-over head came from watching a part, not from the torso roll: a head turned far to the side and pitched too leans
  onto the shoulder seen from the front. `levelPitch` shrinks the pitch as the head turns, keeping that lean under 0.26 rad (15 degrees,
  `HEAD_LEAN`). The spring is unchanged.
* **Widest outward leg angle per call, before -> after (degrees):** catch 26.2 -> 4.5, brace 46.2 -> 4.5, defiant 24.4 -> 4.5,
  combat 45.8 -> 4.5, sprint 11.7 -> 2.3, shield 36.1 -> 3.7, reach 11.5 -> 3.1, tuck 13.4 -> 4.5, spread 30.8 -> 5.2, fall 20.1 -> 5.2,
  Bent brace 16.8 -> 11.1 (a hip part readying its leg). Head lean with the suit off to the side: 13.8 (19.2 without the limit)
* **Films:** `docs/screenshots/v0.18.11/call_legs/` (before | after). Harness `scratchpad/MicroRepeaterPoseHarness.v01811.java.txt`
  (installer `scratchpad/v01811/call_legs_harness.js`, encoder `call_legs_films.js`); it prints a `STAT` line per call.

### v0.18.11 -- the mid-air catch (user, from the film)

Falling, C on a parked Era III suit (no gear) sends the whole suit diving after you; it closes round you as you tumble, turns you upright
and fires its boots just above the ground. The Defense stance does the same by itself, for **every** suit with Sentry Mode, when the fall
would kill its owner (it used to have no way to: the old rescue was never reached by these suits).
* `entity.SentryCatch`: is there time (the fall played forward against dive + close + reserve), the shared pitch / ease sums, the boots.
  A normal catch is 10-26 ticks of dive + 16 of closing (plates at double speed), 6 to spare; with less time the **rushed** one is 5-16 + 12,
  3 to spare. About 35 blocks of drop is the least from a suit close by. No time: "can't reach you before you land", and the ordinary call.
* `IronManSentryEntity.PHASE_CATCH`, steps `STEP_DIVE` / `STEP_CATCH`: the suit is placed relative to its owner each tick; the stacks stay in
  it until the faceplate is down. A ledge, water, wings or another suit ends it as an ordinary call; ground too soon closes it at once.
  Unhurtable from the closing on. Logout, death, another dimension: the suit keeps everything and carries on as a sentry.
* Boots: 6 ticks above the ground, or after 16 ticks with none near -> normal flight. Holding sneak: it drops and lands (the fall landing).
  No charge: lands on its feet, no fall damage as ever in a suit.
* Client: drawn from the owner's own drawn place (`catchOffset`), both turned over by `IronManCatchTumbleMixin`; no roll in first person.
* The faceplate has its own clock in a catch (`SentryPlates.at(.., catching)`): it starts to drop as the helmet closes and is home two ticks before
  the suit is worn. On the ordinary clock it had barely started, and the worn helmet jumped shut in one tick. The catch is no longer for it.
* `SentryCatch.divePlace`: the suit rides along with its owner's fall but never sinks below where it set out from. Before, a drop of about 150
  blocks pushed a standing suit into the ground on the first tick; it gave up, tried again and so on until the player died.
* First person: the suit's sleeve is on your own arm from the moment its forearm has shut (`IronManSentryClient.sleeve`), not only once it is worn.
  The skin's raised outer layer is pressed flat while the suit draws in (`flattenSkin`, as when stepping in), so no shirt sleeves come through the plates.
* C order when falling: a parked Era III suit that can make it, then the Micro-Repeaters (unchanged, Mk VI-IX still need them).

**Tests:** `IronManMidAirCatchGameTests`. **Films:** `docs/screenshots/v0.18.11/iron_man_sentry_age/mid_air_catch/` (harness mode `catch`).

### Sentry trips go round blocks (v0.18.11)

User: "it cant return to the player through blocks it must find an open path similar to the micro repeaters". `entity/SentryTrip` is one trip of a
whole suit, to somebody or to a place (a `Marker` that is in no world), on the called suits' own `SuitFlight.whole`; `IronManSentryEntity.travel(who, spot)`
ticks it and drops it as soon as something else moves the suit. It is used for: over to a friend or a dog, back home, Follow and Legion Command when
the owner is more than 48 blocks off or something is in the way (no teleport any more), Defense's rescue, the way back to its post, the way to and from
an Airstrike's line, and home to a Suit Platform.
- **No open way:** as a called suit it opens a door or breaks a few soft blocks, with its owner's rights (`SuitFlight.by`), whoever it goes to.
- **No way in:** it waits as near as it can get. Synced `waitingOutside()`: the panel says "Waits: no way in" and the little suit at the screen's left
  edge is amber. To a friend or dog it waits until there is a way or it is called off (H onto you, Shift + H home). To a place it gives up after 10 s
  and stands guard where it is, with a line in the action bar.
- **The mid-air catch** only dives along a line its body fits through (`clearTo`); a wall in between turns it back into an ordinary flight.
- **An Airstrike's run** keeps its set line, lifted up to 8 blocks over what stands in it; with no room there either it holds until the line is clear.
- **A platform** more than 192 blocks off, or not loadable: it flies up into the open and is handed over there, as before.
- Still through a body, never through the world: closing round a friend, the last step beside a dog, riding on the dog.
- **Not covered:** the Hulkbuster (too big for the flight's body; its follow still teleports past 48 blocks) and the drop of the Hulkbuster V2.
- The flight reckons a suit 7 cm shorter than it is, so its feet can be in the floor: `outOfTheFloor` lifts it, or gravity would take it through.

### Squad mates get in by themselves, and Send to... (v0.18.12)

User: "i want squad mates to be able to get into armours that are in sentry mode without needing the player to do it for them and also the player should
be able to call armours and send them straight to players from the suit menu". Both end in the lent suit of the next part; there is no second system.

**Getting in** (`SentryGuests`): a squad mate right-clicks a standing suit with an empty main hand. `cant` names what is in the way (`lend.in_*`), `letIn` runs the
owner's own step-in (`PHASE_STEP_IN`, `PHASE_WRAP`) for the `guest`, and `guestIn` makes it `PHASE_LEND` / `LEND_WORN` instead of handing over the pieces.
- Which suits: `SentrySend.kind`, as for sent ones (Mk VI to IX, XI to XIV and XVI). Not the Hulkbusters, not nanotech, not the Mk I to V (their standing suit says so).
- `guestDuty != null` (`ownWill`, saved as `LendGuest`) marks a suit nobody sent. Its owner may be anywhere, another dimension too, but has to be online: if they log
  out it sets its wearer down and opens. Let go or called back it returns to where it stood (a saved place keeps its guard), by a `SentryDuty`, so through land nobody loads too.
- The 100 blocks of a sent suit are only checked when it is sent, so they never threw anybody out. What did was "owner not in this dimension"; that is what `ownWill` lifts.
- "Squad may use" in the menu: `SuitOrders.noSquad`, on from the start.

**Send to...** (`SuitSendTo`; `SuitOrderPayload.MATES / SEND_TO / CALL_BACK`, `SuitMatesPayload`): `mayGet` is the one rule about who (squad mates only, no asking first: user 2027-01-02).
`cantSend` = why a suit can't go, `mates` = who could have it and why not. Same dimension, no limit on the distance, the charge of a call over that way, and off a platform the
Micro-Repeaters or Extremis as for a call. `SuitErrands` (with `to`) gets it off its platform or wakes its land, `StorageCall` takes it out of a chest, `SentrySend.sendPicked`
sends it. `picked`: shut in, it stays and says so; no other suit goes instead. The card's `who` names whoever has it.

**Home straight off them** (user 2027-01-02): `SuitSendTo.sendHome` -> `IronManSentryEntity.homeOffThem` (`homeAfter`): comes off as when called back (in the air it sets them down first), then
`homeNow` to a platform in its dimension, or one of its owner's in another. `sendAllHome` leaves lent suits where they are. The Endo-Sym: see `IRONMAN_ERA4_PLAN.md`.

**Gear is never named in the menu** (user 2027-01-02): `SuitSummon.unsaid` (extremis, repeaters, blocked): the card is only darker.

**Tests:** `IronManSquadSuitGameTests`. **Pictures and films:** `docs/screenshots/v0.18.12/squad_suits/`.

### Sending a suit to a friend or to your pet (v0.18.11)

`SentrySend` (who and which suit) + `SentryLend` + `IronManSentryEntity.PHASE_LEND`. **Shift + hold H** (0.8 s, `IronManHKey.SEND_TICKS`), or sneak +
right-click them with an empty main hand (user: "you can send them a suit as long as they are within 100 blocks of you and it calls the closest suit
in sentry mode to you, you shift and hold H"):
- **Who:** a squad mate or your own pet within 100 blocks of you. Nearest the crosshair (7 degrees on top of their own size, through walls); out of a
  suit and pointing at nobody, the animal you ride, else the closest one. The server picks every tick of the hold and syncs it to the sender alone
  (`IRON_MAN_SEND_TO`); `SendSuitMarker` draws brackets, a filling ring, the name and the distance on them, at the screen's edge when out of view.
  Letting go early calls it off.
- **Which suit, wearing none:** the one in Sentry Mode closest to you (idle, whole, charged; not a Hulkbuster), however far off in the same
  dimension. One in land that isn't loaded is loaded first (`Pending`, 8 s), and the next closest goes if it turns out unfit. Sending costs no energy.
- **Wearing one** (user: "yes, make it fly straight to them please"): that one, only to somebody at the crosshair; else the hold takes the suit off as
  always. Whole: its back opens, it slides off you forwards, shuts and flies (`LEND_SHED`); with Micro-Repeaters it leaves you part by part. Only a
  suit that can stand in Sentry Mode, on the ground or in water; otherwise a line says why and it stays on. It never stood anywhere, so
  `fromWorn` puts it next to you when it is sent home.
- **Only sender to friend/pet counts** (user: "it shouldnt matter the distance from the suit to the pet or friend"): 100 blocks, looked at when it is
  sent. Nothing measures how far the suit is or how long it flies, there or back. Walled in where it stands (`tripShutIn`, or in parts for
  `REACH_TICKS`): `SentrySend.cantGo` puts it back and the next closest goes; `STUCK` leaves it out for a minute.
There is no time limit and no cooldown. The way back, for any Mark, off a friend or a dog (user: "pressing H when the friend has the armour calls the suit onto
you, pressing shift+H returns it to sentry mode off the friend"):
- **Tap H, no suit on** (`SentryLend.takeBack`): the one sent last comes off them and onto its owner, before any parked suit (only a suit that can
  catch a fall goes first). `recall` -> `standReady` -> `EraThreeCall.bring`, or `partsToOwner` with Micro-Repeaters. Too little charge or shut in
  (`EraThreeCall.refuses`): a line says so and it stays on them. The Armour menu (N) lists it with the others.
- **Tap Shift + H**, in another suit or not (`SentryLend.sendHome`), or the same click again: off them and back to where it stood, its mode as it was.
  If that place never loads or has been built over, it stands guard where it came off. The synced `IRON_MAN_LENT_OUT` tells the client; while it is
  true, a second quick tap of Shift + H opens the power selector out of a suit, and a stacked Symbiote waits for the key.
- The suit panel shows H and, under it, Shift+H SENTRY MODE while a suit is out.
- H stands in the panel only while a tap of H would bring a suit in (`IronManSuitCall.wouldCall`, worked out on the server every 10 ticks, synced as
  `IRON_MAN_H_CALLS`), with or without Micro-Repeaters: not for a carried suit, one too low on charge or one already on its way.
- The squad locator bar keeps out of the suit HUD: under the heading strip and boss bars, right of the suit block, shorter or moved aside on a
  narrow screen (`SquadLocatorBarHud.place`, which reads `IronManHud.topEdge`). The sentry panel starts under the effect icons and that bar.

What Micro-Repeaters change is
under **In pieces** below. A real right-click reaches `UseEntityCallback` twice; only the second counts.

- **The four stacks never leave the sentry entity**, whoever has it. Nothing is ever put in or taken out of the wearer's slots, so there is
  nothing to give back twice. While worn the entity sits on the wearer, undrawn, unpickable and unhittable.
- Saved: where it stood (`LendHome*`) and, on a dog, whose (`LendPet`). A reload finds it on the same dog, or flying home from a friend.
- Hits on a friend: `IronManDamage.onAllowDamage` -> `takeFor`: 1:1 off the suit's integrity; the hit that breaks it lets the rest through and ends it.
  Falls do nothing. Drowning, suffocation, starvation, the world border and cramming still reach them. A pet: `PetGuard`, below.
- `keepUp` (end of every server tick) takes the suit after a wearer who teleported, once their chunk ticks, and holds its own chunk until then.
- Every trip, there and back, goes round blocks: see "Sentry trips go round blocks" below.

**A friend** (`LentFlight`): fly over, open beside them, glide on and close as they move (`SentryFlyOn`), worn (`STEP_LENT`), open, walk out, fly home. Double-tap
jump takes off and lands with the ordinary suit flight (`IRON_MAN_FLYING`), at `IronManSuit.flightCruiseFor(false)` and never more: the synced
`LENT_SUIT` attachment tells the client's flight tune, pose and jets which suit it is, and `holdToCruise` puts back whoever goes faster
(x1.15 for lag). No sprint, boost, slam or moves but one: **R is the suit's Repulsor Blast** (`LentRepulsor`, asked in `AbilityRouter` before any
power): `IronManArmoury.lentBlast`, the Mark's own `ArmourySpec` damage, cooldown and energy, without a Tony Stark's combo, heat or lock. Cooldown in the
synced `LENT_BLAST`, shown over the integrity line. A held gun doesn't reload with that R. And no Tony Stark power needed or left behind. 2 energy a second in the air (Mk VII 3),
the suit's own recharge on the ground. Called back, broken, out of the squad or owner gone while in the air: `land` first (Slow Falling, no fall
damage), then it opens. Dry: the same way down, still in the suit. `LENT_SUIT` is saved on the player, so after a crash, a log-out or a portal
`SentryLend.watch` finds them without the suit, clears the flight and floats them down.

**A dog** (`SentryPet`): it comes down from above, see the next part. With no room overhead (plates and clock in
`PetPlates`) it lands beside the dog, 22 parts go over one at a time (boots first, helmet and face last, 84 ticks). Never the wolf's shake (event 8): that is the wet one, drops and all. Vanilla wolf armour stays on underneath. Client: `WolfArmorLayer` (boxes in
`WolfArmorPlates` + 128 px textures, both written by `scratchpad/v01811/make_wolf_armor.js`), `SentryFrontPlates.drawLeaving` for what is left of the
standing suit, `WolfArmorClient` for the emitters and their bolts. Every other pet: next part.
- **On from above** (user: "the armour flies above the pet and then descend and opens up and closes and folds around the pet"): `STEP_PET_ABOVE`, clock in
  `PetAbove` (8 ticks of hovering, then 88; shut at 86). Every pet, sitting, lying and ridden too. The suit's entity hangs at the animal's feet + `SentryPet.over`
  all the while (`hangOver`, no collision, no gravity); what comes down is only drawn. `SentryPet.room` looks for that height: over the back, the head or the rider's
  head (`PetBody.top`) with a gap of 0.55, 0.3 or 0.1, and open air for the suit, for its head and boots as it leans, and round the animal. Nothing fits: from
  beside it, as before. A mount holds still meanwhile (`PetClimbs.holds`) and the animal looks up at it.
  Called back half way it all runs backwards, 2.2 times as fast (`STEP_PET_ABOVE_OFF`), and flies home from the air. The animal dead or gone half way: the
  same, with the suit as its own stepper. A reload half way finds it on the pet, as ever.
  `PetAboveRig` is the sums and knows no Minecraft: every panel of the suit (`Tile`) carries a group of the animal's plates on its back, sorted out by itself
  from the plate table and the fur boxes in `PetFur`, so a new animal needs only those. Panels get bigger or smaller by sliding strips over each other, never by
  stretching. With a rider the suit parts down the middle and passes them on both sides. `PetAboveClient` draws it after the entities from the suit's real
  model, cut up, and the bones the animal's layer hands over. Without a client: `PET=horse SIT=1 RIDE=1 bash scratchpad/v01811/petabove/above.sh <build dir> sheet
  out.png side,front 6 0 88 12`; `last` compares the end with the worn armour, `check` lists plates that hang loose or dip into the fur.
  Film: `scratchpad/v01811/petarmor`, plan `above`.
- Off again it **climbs off by itself** (user: "build arm off of the dog and then pick itself off of the dog ... the suit pieces come off the dog and
  build back into the suit seamlessly"): `STEP_PET_RISE`, clock in `PetClimb` (47 ticks; tap H without Micro-Repeaters `STEP_PET_RISE_QUICK`, 24).
  An arm builds out of the side plates, its hand slams down (14.5), it pushes the chest up off the dog's back, the other plates run into it (back
  and chest, second arm, helmet, legs), it stands 0.85 beside the dog, eyes last. `SentryPet.climbSpot` picks the side: room for the suit and
  for the hand, level ground first, then the dog's right. No room on either side, or a broken suit: plate by plate, as before.
  Every other pet the same way (sizes from `PetBody`): off a small one it gets up beside it on the ground, on an arm that grows out of the animal's
  side no bigger than the animal is (`Points.root`, `arm`) and gets to its full size as it lifts the body; off a mount it pushes itself up from the
  back and lets itself down, its faceplate riding on the helmet like a visor until it shuts (`Outfit.visor`). The reactor leaves with the chest plate.
  With somebody in the saddle (`Points.ridden`) nothing goes over the back: arm and body are built at the flank under their leg. The mount stands
  still for it whatever the rider presses (`PetClimbs.holds`: `travelRidden`, no jump, nobody gets on). The points are taken once, as it starts;
  only the height of a camel's back is followed (`PetBody.low`, vanilla's own keyframes), lying down or getting up.
  No room, or no ground beside it (a parrot in the air): plate by plate as before.
- **One frame without armour at the start of any step** came from `stepAge`: the new `STEP_KIND` arrives between two ticks, the count was still the
  old step's. `stepAge(partial)` is 0 until the first tick that counts the new one.
- How it is drawn:
  `DogClimbRig` is the sums (50 pieces; each is a few dog plates on one face and a block of the suit on the other, turning over on the way, so
  nothing shows twice), `DogClimbClient` the drawing. Look at it without a client: `scratchpad/v01811/dogclimb/preview.sh`.
  Where it happens comes from the animal: `PetClimbs.of(pet)` gives its `PetClimb.Points` (from `PetBody`; the poses are the dog's, moved by the
  difference), `DogClimbRig.Outfit` its plates by part and index. Every animal: `JAVA_TOOL_OPTIONS="-Dpet=cat"` (`-Dride=1` with
  riders, `-Dcheck=1` lists blocks that hang loose or go through the rider).
  In a new worktree the Minecraft jars' paths are too long for javac: copy them somewhere short (`JARS=`).
- The emitters lie folded flat on the back, lens in to the spine. A target makes them rise and swing round (`PetPlates.UNFOLD` 8 ticks, the first
  shot waits for it); 2 s without one and they fold away again.
- Shoulder emitters: half the Mark's Repulsor Blast (`PetBoost.shot`, 6.5 to 10), every 30 ticks, range 16, `EraThree.SHOT_COST` of the reactor a shot; quiet for 5 s it recharges. Targets in order:
  who hit the owner, who hit the dog, what the owner is fighting, the nearest `HeroTargets.isHostile`; in sight; never villagers or anybody's tamed
  animal. The hit is the owner's (credit and boss threat).
- Dog dead, in another dimension or not found for 10 s: the suit has everything and flies home. Owner away: the dog keeps it, but it doesn't shoot.

**Every other pet** (user: "make it so that the iron man armour can be put on all pets not just dogs, that includes horses, cats, parrots and all other
pets"). `PetBody` says which animals, whose they are (`mine`) and how big they are where it matters (emitters, where the parts fly to, how far off the
suit stands). Everything the dog does, they do, through the same `SentryPet`.
- In: wolf, cat, parrot, horse, donkey, mule, llama, trader llama (tamed); fox (trusts you); ocelot (trusts, and you fed it last); allay (carries for
  you); camel, skeleton and zombie horse (you rode it last); axolotl (you fed it last). The last two rules are the `PET_KEEPER` attachment, which stays
  as it is while the animal is in a suit. Young ones too since v0.18.12 (below). Out: wild animals and fish, pigs and striders (nobody's), golems, villagers, and everything of the
  mod's own (only the exact vanilla types count): summons, illusions, quest animals, Zords, vehicles.
- Plates: `node scratchpad/v01811/make_pet_armor.js` writes `PetArmorPlates` and `textures/entity/ironman_pets/<body>/<suit>.png` from the table per
  body in `petarmor/tables.js`; `petarmor/preview.js` draws them on the vanilla model without the game. Same 22 parts and clock as the dog's.
  `PetArmorRig` finds the animal's own bones, `PetArmorLayer` draws on them, so any pose carries the plates. The rows for saddles, a llama's carpet and
  the camel's hump leave them in sight.
- A mount with a rider (or a camel lying down) is never turned to what it shoots: only the emitters swing round (`PetBody.steered`). A parrot in a suit
  doesn't get on a shoulder. In a bucket, dead or in another dimension: the suit has everything and flies home.

**Which suits, and how each looks** (v0.18.12, user: "the newer iron man armours dont seem to have models for the pets when the armour gets put on them"):

| Suit | On a pet |
|---|---|
| Mk I to V | no: no Sentry Mode |
| Mk VI, VII, VIII, IX, XI, XII, XIII, XIV | yes, painted in v0.18.11 |
| Mk XVI Extremis | yes; **had no textures at all until v0.18.12** (it was made sendable after the pets were painted) |
| Hulkbuster V1 and V2 (Mk XV) | no: too big |
| Mk XVII to XX | no: nanotech, no Sentry Mode |

- `SentrySend.kind` is the rule. A suit that may not go stays where it is and `SentrySend.refuse` says why (`lend.pet_big`, `lend.pet_no_sentry`), also on
  sneak + right-click and when a Hulkbuster is the only suit standing there. The pet still sits down or gets up on that click.
- **A new suit:** add it to `IDS` and `CLEAN` in `scratchpad/v01811/petarmor/skin.js`, then run `make_pet_armor.js` and `make_wolf_armor.js`.
  `IronManPetLookGameTests.everySuitHasALookOnEveryPet` fails with a list of what is missing. Until then `PetLooks` (client) makes clean plates out of the
  suit's own skin (`PetPlainPaint`: its two main colours, its eye and reactor light, no battle damage) laid out by `plan.png`, which the scripts write for each body.
- **Young ones:** the vanilla models shrink a baby's body and head by different amounts; `PetArmorRig.young` does the same to the plates and `PetBody.young`
  to the sums (emitters, where parts fly to). A foal has longer legs of its own. They grow up in the suit.

**Nothing hurts it** (`PetGuard`, user: "they shouldnt take damage at all all damaage gets done to the armour integrity"). Every source, falls, drowning,
poison and the world border included, comes off integrity 1:1 and the pet gets 0, also of the hit that breaks the suit. After a broken suit
comes off: fire out, and 60 ticks (`GRACE_TICKS`) in which nothing hurts it. `/kill` and falling out of the world still work. A mount's fall is
`AbstractHorse`'s own sum, off the suit; the rider has nothing. Who hit it is still remembered (`setLastHurtByMob`), so it bites back. Attacks that
set health directly ask `PetGuard.inSuit` (`TuskFinale`, `RogueMoves.bareSkin`); a new one has to as well.

**Faster and stronger** (`PetBoost`, one table; transient modifiers, never saved, put on and taken off at the end of the server tick):

| | |
|---|---|
| Horse, donkey, mule, llama, camel, skeleton and zombie horse | run x2.3 of their own |
| Dog, cat, fox, ocelot, parrot, allay, axolotl | run x1.6 |
| Parrot, allay | fly x1.8 |
| Bite | + half the Mark's Repulsor Blast (6.5 to 10) |
| Shoulder emitters | half the Mark's Repulsor Blast |
| Mount's flight (`PetFlight`) | 38 blocks/s, 50 with sprint |

**A mount that flies** (`PetFlight`, user: "Yes, let it fly", to "Should a horse wearing the armour be able to fly while you ride it?"). Horse body and
camel, saddled, the suit all on, the suit's owner in the saddle.
- Keys: the riding keys only. Double-tap jump (`IronManActionPayload.TOGGLE_FLIGHT`, asked before any flight of the rider's own) takes off and lands; W
  goes where they look (12 degrees up or down still count as level), jump climbs. `canJump` is false in the air, so there is no jump bar.
- 1.9 blocks a tick (`CRUISE`), 2.5 with the sprint key (`SPRINT`), climbing 0.7. `mind` looks 18 ticks ahead on the rider's client: over a hill in the
  open it rises in time (1.2 a tick at most) and slows down only as much as that takes; indoors it only slows down; it never flies into land the
  client hasn't got. Looking down by more than 30 degrees is a dive: no pulling up. 2 energy a second, a word at 15%.
- State: the synced `PET_FLIGHT` attachment on the mount, FLYING or SINKING with the tick it began. The server sets it (`toggle`, `tick`); the rider's
  client moves the mount (`ridden`, in place of `LivingEntity.travelRidden`). `isNoGravity` is true meanwhile, which also keeps the server's check on
  floating vehicles quiet.
- Whatever ends it (dry, called back, broken, the rider gone, Shift) makes it SINK: 0.32 a tick, 0.13 over the last five blocks. The suit comes off
  after it lands (`SentryPet.end` -> `PetFlight.land`). Unridden, the server lets it down itself.
- Shift follows `SaddleShift` in this saddle, on the ground too, because of Shift + H; in the air it only ever sets the mount down.
- Client: `PetFlightClient` (tilt round the saddle, rider included; legs; jets at the hooves and shoulders, placed by `PetArmorLayer.nozzles`; engine loop).

**In pieces** (`LentParts`, user: "for micro repeaters sending suits should fly in pieces"): the sender wears Micro-Repeaters (looked at when the
suit is sent, and again when it is called back). The same twelve parts, the same flight (`SuitFlight`, whose target may be any entity) and the same
order (`MicroRepeaterCall.nextPart`) as a called suit. Every suit that can be sent can go this way.
- Only a show: the four stacks stay in the suit's entity, which waits unseen at its place (`STEP_PARTS` / `STEP_PARTS_BACK`). If the friend or dog
  dies, leaves or changes dimension, or the owner leaves or calls it back, it pulls itself together where most of it is and flies home whole.
- Synced: `LENT_PARTS` (a `MicroRepeaterCall.State`) on whoever the parts fly to; `LENT_LEAVING` (whom they fly to) on whoever they come off. Client
  code reads `MicroRepeaterCall.shown(entity)`, so the pose, first-person arms, little suit on the HUD and hidden skin layer are the caller's own.
  Their own armour disappears slot by slot as parts land (`LentPartsClient.covers`). `LENT_PARTS` stays 6 ticks longer than needed, so there is no
  gap before the whole suit is drawn.
- Called back: in the air they are set down first. An Era III suit called with H goes straight onto its owner (`callSentry(owner, suit, wearer)`, an
  ordinary call that pays the ordinary energy); everything else rebuilds itself where it stood. Let go with sneak, or broken, it opens as without them.
- A dog or any other pet (`LentPartsClient`): `PetPlates.from` says which plates fold out of which part. Back to Sentry Mode it climbs off by itself instead; only tap H takes parts.

**Tests:** `IronManLendGameTests`, `IronManLentPartsGameTests`, `IronManLentFlightGameTests`, `IronManDogArmourGameTests`, `IronManPetArmourGameTests`, `IronManPetLookGameTests`, `IronManAugmentGameTests`. **Pictures and films:**
`docs/screenshots/v0.18.11/iron_man_sentry_age/dog/`, `.../pets/` and `.../lend/`.

### Emergency exit (v0.18.11)

`suit/EmergencyExit`. A worn suit whose integrity runs out no longer stays on as dead weight (Slowness IV + Weakness II are gone, except on a
part-worn Hulkbuster, which keeps its own wreck rules). `IronManDamage.onIntegrityFailed` marks it, the next suit tick throws the wearer out
(`EraOneEject.launch`: backwards and up, fall-safe until they land). The hit that broke it lands as usual, so it saves nobody; a dead wearer keeps
the suit on and drops it like any armour.

- Sentry Mode suits (`MODE_SENTRY_SUITS`): `IronManSentryEntity.wreck` leaves the four stacks in a sentry at 0 integrity, `WRECKED`, front blown
  open in plate order at triple speed (`STEP_BLOWN`), on its knees, sparking. Iron on it (owner or squad mate) gives 100 / 900 integrity and stands
  it up; that works only at 0, the rest is a Suit Platform's job. Sneak + right-click packs the pieces.
- Older suits: `EraOneEject.ejectSuit` (attache case, Suit Crate or standing suit).
- No room, lava below, or nothing solid within 48 blocks below, or only part of a suit on: into the pack.
- A suit at 0 is refused everywhere it could go on (sentry, standing suit, attache case, C from the pack). If one gets on another way it comes off
  into the pack after 30 ticks; a Gantry floor repairs it before that.
- Protocol Phoenix has been retired since v0.17.7, and a Totem simply works first: the wearer lives and is then thrown out.

### Real flight of called armour (v0.18.11, user)

Package `ironman/suit/flight`. A called suit is no longer on a clock: it is really somewhere, every tick, on the server.

- **`SuitFlight`**: one call. Micro-Repeaters = twelve `FlightBody` parts (0.52 wide); a called Sentry Mode suit (`SuitFlight.whole`) = one
  upright body as big as the sentry (`FlightSize.SUIT`). About 44 blocks a second in the open. Every move is swept against the true block shapes
  (`FlightAir`), so nothing ever enters a solid block; a knock sparks, spins and slows, light parts more than the chest.
- **Coming apart, one piece at a time**: `MicroRepeaterSchedule.leaving` works the order out from the call's seed and which side the player is on (outside in, a
  covered part never first; quickening, about 1.5 s in all; in a fall boots and gauntlets at once). `SuitFlight.comeApart` flies what is left of the
  suit on along the way meanwhile, swept as a whole suit, and lets go of each part (`FlightBody.HELD` -> `BURST`). A held part's place in the payload
  is the suit's feet, so there is no extra traffic. The screen (`MicroRepeaterClient.drawLeft`) draws the rest of the suit with its lean, its recoil
  and the dark frame inside; a part leaves from exactly where it was drawn (`SuitFlightClient.drawnOn`).
- **`FlightPlanner`**: a cruise over the land (heights only), then a weighted A* in the air round the player. The search runs off-thread on
  *copies* of the chunks (`WorldSnapshot`, at most 1.2 ms of copying a tick) and never touches the live world. Closed doors, walls
  and lava are never a way.
- **Soft blocks, only if they have to** (user): an open way always wins, however long. Only when the search has ended without one (`FlightPlanner.noWay`, Kind `DIG`; again every 5 s while they
  wait) is the same land copied once more with `WorldSnapshot.dig`, where a block of the tag `projecthero:suit_can_break` is a cell to break (4 x `PathSearch.DIG_COST`) and a door, trapdoor or gate a
  hand can open one to open (1 x). `DIG_MOST` = six blocks and a door or two. `SoftBlocks` holds the rules: no block entity, not unbreakable, no water or lava touching it, no more than 6 falling
  blocks over it (those go first, from the top), never the ground under the player. `SoftBlocks.clear(level, player, pos, through)` is the one place that breaks: mobGriefing, the ability terrain setting,
  `GeoTerrain.canEdit` and `PlayerBlockBreakEvents.BEFORE` (dungeons, cities) all have to allow it, else they wait outside; drops as with Silk Touch. `FlightDoors` shuts what was opened once every part is
  through, and parts beside one back off before it swings (`clearOfTheSwing`). The chest or a boot goes first (`SuitFlight.waitForRam`). `sealed` (the refusal at the press) counts a soft way out as a way.
  Two looks in land that is loaded anyway (2, then 5 chunks each way); then, for a cave whose way out is far off, the same look is carried on round
  after round, loading only the chunks the cave really runs into, up to 20 chunks each way (`PathSearch.kept`: a round carries on from where the last one ended, about a sixth of the work of starting over).
  Log-out: Fabric fires `ServerPlayConnectionEvents.DISCONNECT` on the NETWORK thread, so a hand-over there can race the server tick or the save (it made a fifth piece); `MicroRepeaterCall.loggedOut` runs on the
  server thread only, else `JOIN` puts the saved pieces on. `MicroRepeaterSchedule.takenOver`: the parts are drawn until the worn item has arrived on the client and shows whole.
  With Bent limbs the worn suit bends at the elbows and knees like the parts did (`SuperheroArmorRenderer.renderJointedBone`, child bones included); it used to stay straight and the skin came out through it.
  The faceplate's little bounce as it seals goes outward (`drawFaceplate`): inward it sank behind the face for a tick and a half.
  Under a roof the way is found leg by leg, and a leg is only flown when it ends at least 24 blocks nearer the player (`GAIN`); else the same look goes on from there
  (`keepLimit`, up to 6 M cells) until it knows a way round -- flying to the nearest dead end each time sent a suit back and forth for ever. Within 150 blocks the player's side is asked first.
  Under a roof (the Nether) the parts' own surroundings are looked at first: a suit in a closed hole is refused within seconds. After finding nothing that rests 30 s unless the player
  moves 12 blocks. With clear sky between, a rescue in a fall skips the search and dives straight at the player.
- **No way in**: the parts wait at the best opening found (the fewest walls: a shut door before a roof. When the way behind a door runs on past the land looked at, `breach` looks further before it settles for the roof, or they waited over the player's head and flew all the way back once it opened) and go in as soon as one opens or the player moves. A suit shut in where it stands is refused.
- **Long closed tunnels, doors that open and shut**: a search from the suit's end never ends at unknown land beside the way it came (`FlightPlanner.been`; that
  sent suits back and forth for ever), so they stop at whatever is shut and take a short fresh look every half second (`fruitless`), moving up one door at a
  time. Between two shut doors they wait (`neverGotOut` = really shut in where the suit stood). A part left behind a door waits up to 60 s for it (`cutOff`).
  Checked on the closed 2,000-block course: `server.js run 81:1:1:course,0,1200` (parts) and `82:1:1:course,1,1200` (whole suit).
- **Chunks**: radius-0 tickets just ahead, gone 2 s after they pass. A sentry needs ticking land, held by `EraThreeCall.escort`. Parts that hang about 2 s for land nobody has made yet climb over the build limit, where there can't be a block, and come down where the land is known.
  Only `getChunkNow` is used, so the server never waits for land: the suit does.
- **Landings drive the suit-up**: `MicroRepeaterCall.State.landed` is stamped when a part touches its place on the body (`dock`). Each palm's jet, glow
  and light belongs to its own gauntlet; boots alone hover, slower and wobblier.
- **Nothing can be lost**: the stacks are on the player (parts) or in the sentry (whole suits) the entire time; the bodies only carry positions.
- **Screen**: `SuitFlightHud`, a little suit whose parts light as they lock on and an arrow at the edge of the view (amber = waiting outside). No text;
  only refusals say something.
- **Safeguard**: a part that is lost for 300 ticks, gets no further for 500, or is buried turns up beside another flying part; the only hop there is, never used by a whole suit. It is logged
  (`suit flight:`) and counted in `SuitFlight.report()`.
- **Tests**: `scratchpad/v01811/suit_flight`: `pure/` (path search alone, against a plain flood fill; `grow` = land that turns up bit by bit), `trials.java.txt` + `server.js` (calls in natural terrain on headless servers), `sum.js`.

### Sentry Age wheel weapons (v0.18.11)

Ten weapons on each Era III wheel (lists in `ArmourySpec`). The twelve new ones are V taps in `era1/EraThreeArsenal` (id, energy, cooldown,
damage, what it does); `IronManArmoury.use` checks and pays. A use that finds nothing to do (no target for the cage) is free.

- Barriers: `era1/EraThreeBarriers` + `entity/BarrierEntity` (WALL, DISC, CAGE, LINK, SHARDS), drawn by `client/ironman/BarrierRenderer`. They
  take hits in `AegisDomeEntity`'s damage phase, before any suit rule. Broken ones, the dome too, leave a SHARDS entity.
- The Sentinel's Energy Shield has its own costs (`ArmourySpec.shieldRaiseEnergy / shieldEnergyPerSecond`, half of what it stops).
- The rest: `entity/ArsenalEntity` + `ArsenalRenderer`. None are saved, none break blocks, all end when their owner is gone.
- Airstrike: `IronManSentryEntity.strafe` flies the same path the renderer uses (`EraThreeArsenal.strikePath`), with no collision, and returns to the
  exact spot; it waits at the edge of the ticking chunks instead of freezing past them, and a save mid-run puts it back where it stood.
- Blades: `IronManCenturionBlades.SUITS` (Mk VII, XII, XIV). The Mk VII keeps its module; the others use `IronManArmoury.bladesOut`.

## v0.18.11 -- film sounds in every suit-up (user)

Suit-ups play sounds cut from the films through `IronManSuitUpSounds`, not the layered vanilla ones in `IronManSounds` (which abilities
still use). Where each comes from and where it plays: `docs/IRONMAN_SUITUP_SOUNDS.md`.

## v0.18.11 -- Hulkbuster I: the pod is the workshop (user: "make it slightly better, but not better than the hb 2")

Replaces the 12 folded panels of v0.17.7 (and the older plate-by-plate cascade, now deleted). Those older sections above are history for the
whole suit-up; `HulkbusterCallSchedule` / `HulkbusterBuildClient` still build a single **replacement part**.

(v0.18.12: the body, the clip and its times are new; see "the classic Hulkbuster I" at the end.)

**What happens in v0.18.11** (149 ticks = 7.5 s, then the pod leaves until 159): the pod slams down behind you (22), its doors open, two arms take you by the
shoulders (35) and seat you inside (47); legs, chest and forearms of the inner layer close (51-80), about twelve thick outer plates go on, the
helmet closes (110-113), faceplate (118), reactor (120), eyes (123); it lets go (127) and you step out.

**Where it lives**
* `assets/projecthero/hulkbuster_1/workshop.bin`: every shape, piece track, light, sound cue and landing, baked by `scratchpad/v01811/hb1/export.js`
  from the approved preview (`up.js`, `bare.js`, `parts.js`). Four clips: `ground`, `air`, `hover`, `bare` (62 ticks, no pod). Change the animation
  there and run the exporter; never edit numbers in Java.
* `ironman/hulkbuster1/`: `WorkshopClip` (reads and plays the file), `WorkshopTime` (the one clock), `WorkshopRoom` (which side, which clip).
* `HulkbusterPodEntity` `MODE_BUILD` and `MODE_TAKEOFF` (5): the server half. It holds the pilot and moves the four pieces once.
* `client/ironman/hulkbuster1/`: `WorkshopView` (clock, pose, cameras, sounds), `WorkshopRenderer`, `WorkshopFx`, `WorkshopSounds`; mixins
  `HulkbusterWorkshopCameraMixin`, `HulkbusterWorkshopInputMixin`, and hooks in the older Hulkbuster player / hand mixins.

**Rules**
* Everything is worked out from the synced start, hurry time and plan (`PLAN`: clip, hovering, damage tier). Nothing is sent while it runs.
* The pieces are worn from `eyes` (6.2 s) going on, and go to orbit as the faceplate opens (`visor`) coming off. Taking off is the same clip
  backwards at 2x (about 3.3 s until you are let go).
* The pilot is held from the first tick (they used to be free to move) and cannot be hurt or use abilities until let go
  (`IronManSuitUpManager.inTransition / assembling`). Falling stops at once.
* In danger (hit in the last 5 s, or a mob after you within 24 blocks) it runs 2.5x as fast from that moment.
* Room: the pilot's own way round first, then the nearest free side in 15 degree steps. Level ground: `ground`; uneven ground or water: `hover`;
  flying or falling: `air`; no side free: `bare`. A roof does not stop it: the pod comes through with some rubble (no block is changed).
* Log-out, another dimension or being carried off: it finishes at once. Death: what is still aboard goes back to orbit.
* A plain Uplink call on the ground now builds onto you too; Sneak + right-click keeps the landing pod (`MODE_DELIVER`). The Uplink used in the suit
  takes it off; hold H still climbs out and leaves it standing.

## v0.18.11 -- The H key (user)

"I think i wanna change the sentry mode and suit unequip to H instead of C"; "Tapping H stays the helmet toggle but holding H makes you step
out and stuff yeah". This is the current key layout; older sections that say Shift + hold C, or C with no suit on, describe what came before.

| Situation | Tap H | Hold H | Sneak + hold H |
|---|---|---|---|
| Mk VII, VIII, IX, all of Era III, Hulkbuster V2 | helmet | 0.5 s: step out into Sentry Mode | sending, below |
| Hulkbuster I (`mark_8`) | helmet | 0.9 s: climb out (its own animation) | a line: it can't be sent |
| Mk VI (`mark_2`) | helmet | 0.5 s: Suitcase / Sentry Mode choice | sending, below |
| Mk V | helmet | 0.5 s: Suitcase / Cloak choice (decloak while cloaked) | same as hold |
| Mk XII | helmet | 0.5 s: Sentry Mode / Cloak choice (Uncloak while cloaked) | sending, below |
| Mk III | helmet | 1.5 s: folds into its case | same as hold |
| Mk I, II | helmet | 3 s: emergency eject | same as hold |
| Mk IV (sealed helmet) | power selector | 3 s: emergency eject | same as hold |
| No suit on, something to call or put on | with the Extremis inner suit out the Mk XVI; else the suit parked last comes, or a carried one goes on | 0.5 s: power selector | 0.8 s: send the closest suit (Sneak + tap H = power selector) |
| No suit on, nothing to call | power selector | power selector | power selector |
| In a suit, pointing at a squad mate or your pet within 100 blocks | | | 0.8 s: this suit flies straight to them (Mk VI, VII, VIII, IX, Era III but the Hulkbusters). Nobody there: a line, it stays on |
| On a Stark Gantry floor (no Shift) | the Gantry menu | | |

**N is all the other suits** (v0.18.11, user 2026-12-31: "H is the suit on your body, N is all your other suits"):

| Situation | Tap N | Hold N | Shift + N |
|---|---|---|---|
| No suit on, with Extremis | inner suit out / in | Armour menu | Stark Gear |
| No suit on, without | Armour menu (on the press) | the same | Stark Gear |
| In a suit | Armour menu (on the press) | the same | Stark Gear |

* The Armour menu (`SuitMenuOrders.open` -> `SuitStatus.rows` -> `IronManSuitCallScreen`) lists every suit of theirs and works from the rows alone. `SuitSummon` is the one
  place that says whether a suit can come or go home, why not (`screen.projecthero.suit_call.why.*`), and does it. A new way for a suit to travel goes in there.
* **Send all home** (Extremis only): every suit that is out, not the worn one nor carried ones; names the ones without a free Suit Platform in the chat.
* Armour Split: tap H calls the armour back early. A cut link: H is the usual order again, N still opens the menu when held.
* A selected mutation keeps N and Shift + N. Tests: `IronManHNKeysGameTests`.

**From any distance** (user: "make the mark 6 to 9 come from any distance too please"): every suit from the Mk VI on comes by the one call,
`EraThreeCall`: the suit parked last by `StarkSentryRegistry`, its land loaded, the whole way by `SuitFlight`, then `SentryFlyOn`. The Armour
menu (N) lists them all with distances. In another dimension it says so. A Mk VI-IX pays the same charge for the trip but is only refused when it is dark or
at 0 integrity, because it does not refill while parked. Micro-Repeaters still bring what they can in pieces.

**Who gets H when several things want it** (first match wins):

1. Power Armour, the Symbiote suit worn over a Primary, Falcon gear, the Ant-Man suit, while they own the keys; the Omnitrix wheel and Hulk's mind.
2. Alt + H: always the selected mutation's Utility 1.
3. The Stark Gantry floor (plain H).
4. The worn Iron Man suit.
5. A suit to call or put on (plain H). Not while wielding Thor's hammer, so Thor's armour stays reachable.
6. Everything else as before (other heroes, the mutation's Utility 1, the power selector).

With a dormant Symbiote stacked on Tony Stark the Symbiote is on **Sneak + tap H** whenever plain H is Iron Man's: in a suit Sneak + hold H still
sends it, with no suit on Sneak + hold H sends one and a second quick Sneak + tap opens the power selector.

* **Server** `ability/IronManHKey` (every rule): the client sends edges only (`IronManActionPayload.H_DOWN / H_DOWN_SNEAK / H_UP / H_CANCEL`).
  A release before `HOLD_TICKS` is the tap; a release between that and a longer hold does nothing. Log-out and death end a hold. It drives
  the existing timers: `SentryShiftC` / `EraOneMk7Moves.shiftCKey` (step out, climb out), `EraOneEject.key` (eject, Mk III fold).
  Falling with a suit that can catch you, H acts on the press.
* **Client** `client/ironman/IronManHClient`: called from `ProjectHeroModClient.handlePowerSelect`; draws every hold on `IronManFoldHoldBar`
  (after 3 ticks, so a tap never flashes it). `ModAttachments.IRON_MAN_H_READY` (owner only) says whether there is something to call.
  The Mk V / VI choice is still `IronManMk5CPicker`.
* **Never into the inventory** (user: "make it so tha shift+Hold H doesnt put the suit in your inventory"): no key does that any more. What is left:
  the pieces by hand in the inventory screen, a Suit Platform's slots (a Gantry's Remove racks the suit there), Sneak + right-click on a suit in
  Sentry Mode at 0 integrity.
* **Calling** `IronManSuitCall.tapH`: a fall catch, the Micro-Repeaters, the suit parked last (Mk VI to IX close by, or Era III), then a carried suit.
  `openHList` / `hOptions` = the hold's list.
* **C**: with no suit on it only says which key to press. In a suit Sneak + C is the suit's `IronManSneakC` move or nothing. Tap C and hold C
  (Reactor Overload) are unchanged. A sentry's mode is changed with Sneak + right-click on it; the Mk VII family's C cycling is gone.
* **Tests** `IronManHKeyGameTests` (one per row and edge), `IronManSuitKeyGameTests` (calling), `IronManSentryMk89GameTests`.

## v0.18.11 -- Sneak+C attacks, Mk I to Mk V (user)

"You must put more moves on the c key". One attack per suit on Sneak + tap C, through `IronManSneakC` (cooldown, energy and the disabled-suit
check are done there; the move calls `wentOff` when it goes off). Code: `ability/era1/sneakc/`, one class per move, wired by
`EraOneSneakC.registerAll`. Tap C and hold C (Reactor Overload) are unchanged.

| Suit | Move | Damage | Cooldown | Energy | Notes |
|---|---|---|---|---|---|
| Mk I | Iron Charge | 18 | 9 s | 20 | 8 blocks after a 0.3 s wind-up, 1.2 blocks either side, once each, stops at walls |
| Mk II | Golden Spin | 4 x 5 = 20 | 9 s | 20 | 3.5 blocks round, the last turn throws back; the jet skates show for the spin even when Skates are off |
| Mk III | Shock Burst | 22 / 17 / 12 | 12 s | 25 | 3 arcs within 8 blocks, 2 jumps of up to 5, enemies only, needs a clear line, Slowness III 1 s |
| Mk IV | Depth Charge | 28 land, 40 water | 12 s | 25 | 4 / 6 blocks, full within 2, half at the edge; 2.5 s fuse or first enemy to touch it after 0.6 s |
| Mk V | Shock Trap | 20 | 8 s | 15 | 2.5 blocks, stun 2.5 s (bosses: Slowness II 1.5 s), 3 out, 60 s each, never doubled by Ambush |

- What runs over several ticks is an `EraOneSneakC.Run`, one per player; suit off, suit broken, death or log-out ends it.
- `DepthChargeEntity` breaks blocks on the same rule as the torpedo (`HydroTorpedoEntity.breaksBlocks`) and puts the water back.
- `ShockTrapEntity.broadcastToPlayer`: the server only sends the trap to its owner and allies, so other clients never know it is there.
- Neither entity is saved; both go when their owner logs out, dies or changes dimension.
- Pose ids 600-604 and beam kinds 60-62 live in `EraOneSneakC`. Client: `SneakCEraOnePose / FirstPerson / Visuals`,
  `SneakCEraOneBodyMixin` (whole-body turn, kneel), `DepthChargeRenderer`, `ShockTrapRenderer`.

**Tests:** `IronManSneakCEraOneGameTests`. **Films:** `docs/screenshots/v0.18.11/iron_man_sneak_c/`.

## v0.18.11 -- Hulkbuster I: replacing parts without showing the pilot (user)

"for hb calling new armour pieces shouldnt show your limbs underneath ... for replacing the head or chest find a different way to do it, maybe a
repair pod comes in". Rule: no part of the player is ever drawn during a swap. V, the 3 pod charges, the 20 HP pod and the +10% (up to 55%)
are unchanged.

* **Arms and legs** (`HulkbusterSocket`): the wrecked limb drops, thrown a little to the side, topples and lies flat (`HulkbusterDebrisEntity`). What
  stays is a closed metal socket. With a leg gone the suit leans on the other one, held by a jet from the socket. (v0.18.12: the drone fits the new one on.)
* **Chest and helmet** never come off: `HulkbusterParts.missingPieces` is masked to the limbs (an old save with the helmet off loads it back on,
  wrecked), `ejectPiece` ignores them. The pod (`HulkbusterPodEntity.repairsInPlace`) comes down beside the suit in 40 ticks, then hangs on it
  (`RepairTime.podPos`) and works through a 112-tick clip: hooked on 19, plates off 24-56, new ones on 60-87, welds to 93, lights 95 (the piece
  works again, 6.75 s after the call), gone at 112. Shot down (age 38-100): the piece stays on, wrecked.
* **Spares and flying**: a pod charge is spent when the new part is on or the pod is shot down, never on a death, log-out or suit-off (a saved part pod
  is dropped on load). The pod stays within `HulkbusterPodEntity.LEASH` (8 blocks) of its spot beside a suit that flies off. Two-client check:
  `scratchpad/v01811/hb1/pair.sh`.
* **Clip** `assets/projecthero/hulkbuster_1/repair.bin` + `hulkbuster_1_repair(.png, _glowmask.png)`: animated in `scratchpad/v01811/hb1/repair.js`,
  baked by `export_repair.js`, read by `WorkshopClip.repair`. Track 0 chest, 1 helmet, in the chest bone's space.
* **Client** `client/ironman/hulkbuster1/RepairRig` (drawn after the body; by the pod's renderer in first person), `RepairFx` (burners, sparks, weld).
  While a piece is open the body leaves out the `head` bone / the chest's front, and the clip has a closed box of machinery there. Torn-off plates fall
  in world coordinates. First person: chest = the pod's arms low in the view, helmet = a short visor flicker only.

**Tests:** `IronManHulkbusterMovesetGameTests` (`theChestIsRepairedWhereItIs`, `theRepairClipsAreWhole`). **Films:** `docs/screenshots/v0.18.11/hulkbuster_1/swaps/`.

## The folding helmet, Mk X to XV (v0.18.11, user: "the entire helmet folds back to the behind of the players head")

Tapping H on a Mk X to XV (`IronManFoldingHelmet.SUITS`) folds the whole helmet into a housing on the back of the collar. The state is still
`IRON_MAN_FACEPLATE_OPEN` (air, damage, auto-close, HUD: unchanged); only the picture is different.

* **Timetable** `ironman/IronManFoldingHelmet`: fold f 0 (shut) .. 1 (packed), 18 ticks, every beat a pure function of f, so shutting is the
  exact reverse and H half way turns it round. Eyes out, unseal, housing up, faceplate, jaw round the sides, crown over the top, tuck, lid.
* **Shape** `ironman/IronManHelmetFoldMesh` (plain maths, no Minecraft): 4 crown strips, 3 jaw slices a side and the faceplate, cut out of the
  suit skin's own 8 px head box and slid along its outline; the housing uses the back's own texels. Slices blend from the head's frame to the
  body's as they tuck; `keepOut` holds them off a turned head. `coverageFaults` / `deepestInHead` are the test hooks.
* **Drawing** `client/ironman/IronManFoldingHelmetClient`: `bone(..)` for the armour suits (hook in `SuperheroArmorRenderer`), the Hulkbuster I's dome is
  `hulkbuster1/DomeFold` (v0.18.12), sounds, the first-person view. f <= 0 draws nothing of its own.
  While `IronManPlates` moves the helmet (a suit-up) it stands aside. A Hulkbuster V2 pilot's head is drawn at 1 / the suit's scale.
* Offline viewer: `bash scratchpad/v01811/fold/view.sh mark_11 out.png 0.2,0.5,1 q,bq`; film harness: `scratchpad/v01811/fold/harness.js`.

## Suits from raw materials (v0.18.11, user: "you just need to put in the cost materials")

The Stark Workbench takes plain materials, makes every in-between part itself, one after the other, and then builds the armour. No part has to
be crafted by hand; every part recipe still works by hand.

* **`fabricator/PartBook`**: every part recipe, read from the running level each time (never cached). The world's own crafting-table recipe wins
  over the in-code one, so a datapack or a cost change can't make the list wrong. Also knows redstone block, iron block, glowstone, the plain
  iron armour inside the Mk I and the Mk I pieces. Whatever no part recipe makes is **raw** (earlier-Mark pieces, Nether Stars, netherite, pistons...).
* **`fabricator/FabricationPlan`**: pure. Targets + what is in stock -> steps in order (whole runs, shared leftovers), `raw()`, `used()`, `missing()`.
  A recipe loop is cut by treating the closing part as raw. The screen, JEI, Fill and the machine all use it.
* **Slots** (`StarkFabricatorBlockEntity`, 47): 0-8 tray, 9 output, 10 blueprint (as in old saves), 11-22 more tray (21 in all), 23-25 more
  outputs (4), 26-46 the shelf of made parts. Hoppers fill the tray and take from the outputs only.
* **A job**: a step takes its materials when it **starts**; after every step the rest is planned again from what is really there. Short of a
  material it waits, names it, and looks again every 5 ticks; a full output or shelf waits too. Cancel, breaking the desk or taking the blueprint out
  gives back the step in progress and keeps the made parts. The job is saved with the block. A job from an older save is dropped: it had
  taken nothing.
* **Pace** (user's times, `fabricator/SuitBuildTimes`, the only place they are written): a whole suit, parts and armour together, takes 2 min
  (Mk I-V), 3 (VI-IX), 10 (X), 5 (XI-XIV), 15 (XV), 6 (XVI-XIX), 20 (XX). One piece takes 20 / 35 / 25 / 20 % of that (helmet, chestplate,
  leggings, boots). Parts in stock don't shorten it: every step gets its share of what is left of the piece's time by its usual length
  (`next`), and the armour, always last, gets the remainder, so it adds up to the tick. `FabricationRecipe.timeTicks` of an armour piece is only
  its weight now. A part on its own, a gadget and the Extremis serum keep their times (a part in a job used to take 1 to 1.7 s, `partTicks`). A
  new suit needs a line in the table. A job saved with the old times ends its running step as it was; the rest of the piece gets the new time.
* **Whole suit** = piece 5: helmet, chestplate, leggings, boots, always all four. It may start with the first piece's materials.
* **Fill** (`StarkWorkbench.fill`): raw to the tray, finished parts to the shelf, never more than is missing, never a named or enchanted item.
* **The screen** (user: "use the assembly line layout please"; geometry in `IronManUiLayout` `FAB_*` / `fab*()`, 320 x 236): title, View more and
  the suit picker on top (arrows and wheel step through every suit; its name opens the list with the era tabs, stat bars and what unlocks a suit);
  the assembly line (`FabricationPlan.line`: the parts in the order the machine makes them, the pieces between them for a whole suit, the last piece
  as the goal; follows the running part, scrolls by wheel or the arrows at its ends); piece buttons (no job: a check = built before; during a job of this suit: a turning ring on the piece in work, orange and still while it waits, a check only on pieces this job finished, nothing on the rest); the whole suit in 3D (the
  chosen piece lit, unbuilt ones as blueprints, the one in work filling in: its parts are the first half, putting it together the second); the
  materials in two columns, missing first; Fill and the main button, which names what is missing; tray / Left over tabs, blueprint, four outputs,
  inventory. While a job runs the line always shows the job, whatever is being browsed. Short material names are `stark_workbench.short.<item>`, where
  to get one `stark_workbench.get.<item>` (a new raw material needs a `get` line, a test checks it).
* **JEI** (`StarkWorkbenchJei`): "+" on a raw-material page shows that piece and presses Fill; the armour at the end of the line opens those pages;
  R / U work on every icon of the line and the list.
* **Client**: `StarkWorkbenchScreen`, `StarkWorkbenchRenderer` (each part grows over the lens, circles the desk, goes into the
  piece), JEI category `StarkRawCategory`.

**Raw materials for a whole suit** (from the plan; all four pieces, leftovers shared):

| Suit | Iron | Gold | Redstone | Copper | Quartz | Diamond | Glowstone dust | Amethyst | Blaze powder | Eye of ender | Also |
|---|---|---|---|---|---|---|---|---|---|---|---|
| Mk I Cave-Forged | 37 | - | 3 | 1 | 1 | - | - | - | - | - | - |
| Mk II Golden Avenger | 4 | 7 | 3 | 1 | - | - | - | - | 1 | - | the whole Mk I |
| Mk III Classic | 26 | 20 | 26 | 2 | 3 | 5 | 4 | 3 | 2 | 1 | - |
| Mk IV Hydro | 32 | 21 | 23 | 2 | 2 | 5 | 4 | 3 | 2 | 1 | 12 Prismarine Shard, 3 Nautilus Shell |
| Mk V Stealth | 32 | 21 | 23 | 2 | 2 | 5 | 4 | 6 | 2 | 1 | 6 Black Dye, 3 Echo Shard, 3 Phantom Membrane |
| Mk VI Suitcase | 35 | 24 | 24 | 2 | 2 | 5 | 4 | 3 | 4 | 1 | - |
| Mk VII Centurion | 38 | 27 | 25 | 2 | 2 | 5 | 4 | 5 | 3 | 1 | - |
| Mk VIII Space | 41 | 30 | 23 | 2 | 2 | 5 | 4 | 3 | 2 | 1 | 6 Magma Cream, 3 Blue Ice |
| Mk IX Inferno | 38 | 27 | 23 | 2 | 2 | 5 | 4 | 3 | 2 | 1 | 5 Magma Cream, 1 Netherite Scrap, 1 Blaze Rod |
| Hulkbuster I | 93 | 33 | 30 | 3 | 2 | 5 | 4 | 3 | 2 | 1 | 10 Piston |
| Mk XI Sentinel | 93 | 34 | 32 | 3 | 3 | 5 | 4 | 5 | 2 | 2 | 1 Netherite Ingot, 10 Piston, 1 Echo Shard |
| Mk XII Wraith | 53 | 37 | 25 | 2 | 3 | 5 | 4 | 8 | 2 | 2 | 1 Netherite Ingot, 6 Black Dye, 4 Echo Shard, 3 Phantom Membrane |
| Mk XIII Starbound | 56 | 40 | 25 | 2 | 3 | 5 | 4 | 5 | 2 | 2 | 1 Netherite Ingot, 6 Magma Cream, 3 Blue Ice, 1 Echo Shard |
| Mk XIV Legion Command | 56 | 42 | 29 | 2 | 5 | 5 | 4 | 14 | 2 | 5 | 1 Nether Star, 1 Netherite Ingot, 4 Echo Shard |
| Mk XV Hulkbuster V2 | 62 | 48 | 29 | 2 | 5 | 5 | 4 | 14 | 2 | 5 | 1 Nether Star, 1 Netherite Ingot, 4 Echo Shard |

**Tests:** `StarkWorkbenchRawGameTests` (every Mark and piece from raw against an independent by-hand count, and every awkward moment).

### Nothing gives a cloaked suit away (v0.18.11, user)

`ironman/SuitCloak.hides(player)` (either side) answers "is this worn suit hidden right now": the armour-only Cloak (Mk V, Mk XII), the
Mk V's Active Camo and the Mk XII's Full Cloak, the last two not while an attack has broken them. Ask it in anything new that a worn suit shows or
sounds. While it is true, other players get:

* the account name everywhere (`HeroNames`), "No powers" on the squad screen and scanners (`HeroIdentity.shown`; `describe` is still the truth);
* no armour value (client `CloakedSuitArmourValueMixin`: Jade, Cyborg; the target scanner and Shazam's Wisdom ask directly; `IronManScan.assess`);
* none of the suit's own noises (`SuitCloak.INNER`, auto-feed, the arm blades, folding helmets, the flight whoosh): only the wearer hears them;
* no hero landing pose, dust, ring or boom (the slam still hits), no Flight Boost gust, no ripple when hit, no faceplate nod.

Kept on purpose: the shimmer when a cloak goes on or off, a move's own beam or blast, water dripping off a Full Cloak, his own arc reactor.

### Send a parked suit home (v0.18.11, user)

Call Armour menu, right-click on a suit in Sentry Mode (`SOURCE_SEND_HOME` -> `entity/SentrySendHome.send`). Shift + right-click pins such a card
to compare; every other card keeps its plain right-click. The hint line changes with the card under the mouse.

* It takes off and really flies (`SuitFlight`, `PHASE_HOME`) to a Suit Platform of yours in the same dimension: its own old one
  (`IronManPlatformReturn.homeOf`) if it has room, else the nearest that fits, bound ones before unclaimed. No charge is taken.
  Platforms another suit is flying to, or that the return queue has promised, are skipped (`SentrySendHome.takes`).
* Charge, integrity and the very same pieces arrive. Land nobody loads: the usual tickets, on both ends.
* `StarkSentryRegistry.Entry.dock` = where it is going. `wakeHomebound` picks up suits that were in the air when the server stopped.
* Platform full or gone on the way: another one, else it stands guard beside it (`send_home.taken`) and stays listed.
* A call while it flies home turns it round. Refusals: `message.projecthero.ironman.send_home.*`.
* The Micro-Repeaters' own picker leaves out suits too empty to be called, so those are sent home without the Repeaters on.

**Tests:** `IronManSendHomeGameTests`.

The flight itself (`SuitFlight.follow`): in open sky a suit aims as far ahead as it can see, never at a point behind the hill its way goes over
(`FlightAir.blocked`). It used to press itself against such a hillside for several seconds.

### Mk XIV: suits off their Suit Platforms (v0.18.11, user)

C (the order) fills an incomplete squad (three at most): parked suits near you first, then whole racked ones (Mk VI to IX, XI to XIII, never a
second Legion) with the most charge and integrity, from any distance in the dimension (`ability/era1/LegionCalls`).

* C looking up: call in and gather. C on an enemy or the ground: those with you go at once, the late ones join in as they arrive. C looking up with
  all of them gathered: dismissed. While looking up the HUD says which of the three the next tap does (`EraThreeLegion.Next`).
* Same cost as any call (3% to 30%); a racked suit needs that plus 6% charge, and 25% integrity.
* The pieces stay on the rack until its land has loaded and the suit lifts off, in one tick. It knows its platform (`fromDock`).
* C and the Commander's Blow never send the squad at a villager, trader, village golem or pet (unless it is after you): the enemy nearest your aim
  is taken instead, else they move to the spot.
* Dismissed, Legion off, dead, logged out, another dimension, below 6% charge or 10% integrity: a suit off a platform flies home and racks itself
  (`goBackToRack`, through `SentrySendHome`), also after a server stop. One you had parked goes back to its post.
* Fighting (`entity/SentryFight`): your target, then who hit you, then who hit it, then the nearest enemy. It flies from firing place to firing
  place round the target, each with room, a clear line, out of your line of fire and off its squad mates; it holds fire with a friend, pet or
  villager in the way. Bosses take its hits through the shared threat table like yours.
* HUD: a line per suit under the wearer's own bars: on its way / with you / fighting / holding, its charge as the bar, red when it is nearly broken.

**Tests:** `IronManLegionCallGameTests`, `IronManLegionGameTests`.

### Mk XIII Starbound: called through dimensions (v0.18.11, user)

Press N with no suit on and pick it: its card says "other dimension", the hint line names the dimension, the way and the price
(`SOURCE_ABROAD` -> `suit/StarboundCall`). Parked or whole on a Suit Platform. With only this one to call, a tap on H opens the list, so the price
is always seen first. One in this dimension goes before it. Every other Mark still can't cross.

* **Price:** 35% for each dimension it passes into + the usual call cost, 85% at most, taken when it sets off. Overworld to Nether is one, Nether to
  space is two (through the Overworld).
* **Ways** (`suit/StarboundRoute`): in and out of the Nether by a portal that stands there and already leads to another one. All else (space, Moon,
  Mars, Icy Moon, the End, Viltrum) by the sky: it climbs out of sight and comes down out of the other sky, off its owner. Event places are closed,
  locked dimensions answer with their own line.
* **Finding portals** (`suit/PortalScan`): the points of interest within 1024 blocks, nearest ring first. Loaded land is asked, saved land is read
  from disk off the main thread. No chunk is loaded, no portal made, no block broken.
* **The flight** (`entity/SentryCross`, `PHASE_CROSS`): normal path finding to the portal, waits in it until the land on the other side ticks, then
  `changeDimension`; from there an ordinary call (`comeDown`). A portal gone or shut in: the next best, three tries.
* **Broken off** (owner gone, dead, suited or in yet another dimension, no way, server stopped): it flies down to the nearest place to stand
  (`Settling`, saved), else hangs in the air; it stays listed and can be called again. In space it stays where it is.
* A crash between two saves could leave it in two places: the copy the record doesn't name goes (`staleCopy`).
* Lines: `message.projecthero.ironman.starbound_call.*`.

**Tests:** `IronManStarboundCallGameTests`.

### The Armour menu: status, changing suits, the rescue (v0.18.11, user: "Build all of it please")

`IronManSuitCallScreen` lists every suit of yours, wherever it is, with what it is doing (`suit/SuitStatus`, sent every 8 ticks while the menu is
open: `SuitOrderPayload.WATCH` -> `SuitStatusPayload`). The three lines on a card open its orders in the panel. What a player picks is
`data/SuitOrders` (attachment `SUIT_ORDERS`, saved, kept through death); every click is checked again in `suit/SuitMenuOrders`. With a suit on it
opens from the I screen. Hulkbusters and the Mk I to V take no orders, and the panel says so.

* **Changing suits** (`entity/SuitSwap`, `SOURCE_SWAP`): with a suit on, click a parked Mk VI or later. It flies up beside you as in any call; the
  tick it opens, the worn one slips off the other way (`PHASE_SLIP`) and flies home. You hang where you are (a gravity modifier that is never
  saved) and nothing hurts you until the new one is shut. No free platform: the old one waits next to you.
* **The rescue** (`entity/SuitEmergency`): under 6 health with no Iron Man suit on, every 3 minutes at most. A parked suit first, else one off a
  platform. Within 300 blocks the latest Mark, farther away the nearest one. It hovers between you and whoever hit you last before it closes. On for
  every suit, off per suit in the menu.
* **Warnings** (`suit/SuitWarnings`): attacked, or under 15% charge; once a minute per suit at most, low only once until it has charged.
* **A squad mate in a sent suit** takes hits as its owner would (`entity/LentArmour`): armour, toughness, Resistance, Protection and what the Mark
  shrugs off; what lands costs their health and the suit's integrity. Their own armour counts only where it is better. Pets still take nothing.

**Tests:** `IronManSuitOrdersGameTests`, `IronManLendGameTests` (the same hits on both).

### Suits out of chests (v0.18.11, user: "able to fly to you from storage boxes like chests and things")

Package `ironman/storage`. Kept apart from who calls, so that later things (Extremis) can use it: `StorageCall.here(p)` finds, `start(p, note, job)` flies.

* **Knowing where** (`BoxWatch` -> `StoredSuits`, one saved file): nothing is ever searched. A container's Iron Man pieces are counted when a player
  opens it and again when they close it. What came in is theirs; what is gone is nobody's. Pieces nobody is known to have put there are noted for the first
  player with the power who opens it. Notes are not items: the container is asked again before anything leaves it. A hopper or another player
  emptying it is noticed then.
* **Which containers** (`SuitBox`): everything Fabric's item storage knows, both halves of a double chest as one. Not the Suit Platform or the Stark Workbench,
  not ender chests, not loot chests nobody has opened. Locks (`LockCode`) and protected land (`mayInteract`) are respected; claim mods are not asked.
* **The launch** (`StorageCall`): land loaded (12 s at most), room in front / beside / on top, a way out, charge, then the lid. A piece every 7 ticks
  (`IronManSuitPartEntity.MODE_BOX`), about 2.5 s for a whole suit. Then it becomes an ordinary sentry (`IronManSentryEntity.outOfBox`) and its `Job` sends it off: in twelve
  parts with the Micro-Repeaters, whole without (also a suit with pieces missing), Veronica for the Hulkbuster V2, a duty, the Legion's squad, the rescue, or through dimensions (Mk XIII).
* **Never lost, never twice:** a piece is in the container, in a part or on the suit. A part whose call is over (log-out, death, another suit on, a server
  stop, a crash) puts itself back (`giveBack`): container, else owner, else the ground beside it.
* **Order:** parked, racked, pack, chest. Needs the chestplate. Cost as for any call from there. No charging or repairing in a chest. Squad suits go to a platform afterwards, not back.

**Tests:** `IronManStorageCallGameTests`.

### Jobs for parked suits, cargo, the House Party (v0.18.11, user: "Build all of it please")

A parked suit does ONE thing by itself: `entity/SentryDuty` (saved with the suit, nested `Before` for what it goes back to). A new order replaces
it; being called, put on, lent or sent home ends it. Orders come from the Armour menu (`SuitMenuOrders` -> `suit/SuitErrands`), which finds the
suit: standing, in unloaded land (loaded for it), or on a platform. Suits that take orders: `SentrySend.kind` (not the Hulkbusters, not Mk I to V).

* **Favourites:** everyday, Nether, underwater, space. Tap H with nothing parked and it comes off its platform, without any gear.
* **Fly home to charge** (off by default, per suit): under 15% it flies home, at 90% it goes back to its post and mode (`SuitOrders.Post`). Its
  platform's land stays loaded meanwhile. A suit you call or put on forgets its post.
* **PLACE:** 8 named places. Flies there, stands guard. Your own dimension only; the Mk XIII may come from another one.
* **PATROL:** 4 routes of 2 to 8 points, 3 blocks apart at least. Flies to the nearest point from anywhere in the dimension. Rests 2 s per point, fights enemies within 22 blocks of where it left the round,
  skips a point it can't reach. Costs what following costs. After that, where nobody loads the land it waits (no tickets). No fighting without its owner online.
* **FETCH** (`entity/SentryFetch`, user): the nearest Stark Sorting Station within 50 blocks of its platform (`sorter/SorterStations`, a saved list per
  dimension; no platform: of where it stands), then the next, at last the chests beside the platform. The suit waits there while the Sorter Bot does an
  ordinary queued fetch (`SortingStationBlockEntity.askForSuit`), takes only that much out (`takeForSuit`) and flies to its owner. Things lying in the
  station count as available, but not slots marked as fetched for somebody in the running job. Each of the up to 3 kinds gets its share of the 9 slots.
  45 seconds without any progress: "the sorter is too busy". Called away or restarted: what was fetched stays in the station; after a restart it asks again.
* **Cargo** (`suit/SuitHold`): 9 slots in the `minecraft:container` component of the suit's own chestplate, so cargo is always exactly
  where the suit is. A racked suit unloads into containers beside its platform (only ones its owner may open, only while they are online). The list
  holds 3 kinds. Nothing that holds items itself goes in. A destroyed suit drops it.
* **PARTY** (`suit/HouseParty`, gear `house_party_protocol` in the one Stark Gear slot): up to 10 suits with 30% charge, 25% each. No time limit (user):
  the button ends it, or the last suit down, or gear off, owner dead, gone or in another dimension. 15 minutes until the next, from its END
  (`SuitOrders.partyAt`, overworld time). Then racked ones fly home and parked ones do what they did before. Which parties are on is only known
  while the server runs: after a stop there is none, and everybody who was at one goes home. The Mk XIV's Shift+G is now called **Focus Fire** (ids still say `house_party`).
* **What it costs:** `SentryDuty.FIGHT_DRAIN` 0.13%/s with an enemy, `IDLE_DRAIN` 0.02%/s without, 0.3% a shot (shots: about 0.2%/s in steady
  fighting, measured). So a suit that was full when it was called fights for about 5 minutes. Each suit that came gets the
  `PartyWear` mark (10 minutes for a full repair).
* **Down** (`entity/SentryFall`, `PHASE_DOWN`): empty or destroyed at the party (or while carrying) a suit falls, tumbles, lies in one of five
  poses, fitted to the ground. Not attackable, blocks nobody. Iron mends it, right-click stands it up, sneak + right-click packs it. Lava and
  water: it sinks and is fetched from there. Under the world: straight to its platform. Other parked suits don't fall (left as they were).
* **Home again:** at the end each suit with 12% charge takes the nearest fallen one within 96 blocks (`Job.CARRY`, it rides in the carrier's arms and is
  saved with it). The rest are fetched by recovery drones: drawn only (`client/ironman/RecoveryDrones`), the suit itself flies slowly. Its own
  platform first, then a free one, else beside its owner. No way out: straight to its platform.
* Client: `FallenSuits` works out where a fallen suit is and which way round (also in the arms, from the carrier's own pose).
* At the House Party each suit takes another enemy within 22 blocks of you (`SentryFight.party`) and lands beside another one.
* **Coming down hard** (`entity/SentryArrival`): sent to a place, a party or the Legion's squad with an enemy near: it dives beside them, 6 damage and
  knockback within 4.5 blocks, enemies only, no block touched, then kneels 14 ticks.
* **Three catches** (`SentryCatch.MOVES`): the somersault, a spiral round you, and from below. Picked at random, the hurried catch is always the first.
* `equipOnto` counts the armour at once (vanilla waits for the wearer's next tick, and a hit in between killed a rescued player).

**Tests:** `IronManSuitJobsGameTests`, `IronManHousePartyGameTests`, `IronManPartyFallGameTests`.

## v0.18.11 -- Both Hulkbusters: one integrity, random parts, a sealed pilot (user)

User: "make it so that the player inside the hulkbuster doesnt take damage and make the hulkbuster armour take all the damage please".

**The six health bars came and went (2026-12-27).** The user first asked for "each part of the armour have a health bar". After playing it: "it
still seems like the head and kinda the chest get mainly targetted so i have an idea, either we go back to the old system or we do the new system
and make it a random limb". Asked which one: "Old system". So: one pool again, a part per 15%. The one difference from v0.18.10 answers the
complaint: **which part breaks is random** among those that still work. `HulkbusterHealth.RANDOM_PART = false` puts it back to where the hit
landed (`HulkbusterAim`).

| Class | What it does |
|---|---|
| `HulkbusterHealth` | The rule for both suits: 1500 / 2600 in one pool, `STEP` 15%, `struck` (breaks parts), `fitted` (a new part: +10%, up to 55%), `follow` (whole = no broken parts), `fromPartHealth` (suits from the bars) |
| `HulkbusterAim` | Where a hit lands: the sparks, and the part if `RANDOM_PART` is off |
| `HulkbusterShield` | The sealed pilot: every kind of damage goes to the suit |
| `HulkbusterPilotMixin`, `ServerPlayerHulkbusterDeathMixin` | The doors: `hurt`, `setHealth`, `addEffect`, `die` |
| `client/gui/BodyFigure` | The little body at player proportions (16 x 32, one GUI pixel a cell), shared with the suit on its way (`SuitFlightHud`) |
| `client/gui/HulkbusterHealthHud` | That body for a Hulkbuster (HUD, Sentry panel, Suit Platform): blue works, dark red with a cross is broken, white flash when it breaks, light blue filling up for a new part |

- **A part per 15%** (85, 70, 55, 40, 25, 10% left), by the threshold a hit crosses, so +10% from a new part is not undone by the next scratch.
  The hit that empties the suit breaks no more. The V2 follows the same rule (before the bars it had a pool per part). Parked suits too.
- **Broken parts** are bits on the chestplate (`HULKBUSTER_PIECES`, both suits). They work again with Veronica's part or when the suit is
  repaired in full (platform, wreck pod). What they cost is unchanged. The Hulkbuster I's V brings a lost limb first, then a random broken part;
  the V2's Shift+V the chest first, then arms, legs, head.
- **0 integrity** throws the pilot out; there is no countdown. The Hulkbuster I's field repair: 3 pods, 15% and up to three random parts.
- **Suits from the bars** (`HULKBUSTER_PARTS`, `HULKBUSTER_CORE`: retired, but they must stay registered or those chestplates don't load) keep
  their integrity. Broken parts stay broken as far as the 15% allow, limbs before the chest and the head. Reading gives the same answer
  before and after it is written over, so a crated or framed suit is right without being touched.
- **The pilot** takes nothing but the void and /kill. Both suits take hits whole (armour points and Resistance
  don't count, a brace or shield does): with the V2's armour counted it could not be beaten. The first 5 points of a fall are free; landing from
  flight and the suits' own moves cost nothing. Direct `setHealth` costs the
  suit the hearts it would have taken, an outright kill empties it. Poison, wither, hunger and frost don't stick; slowness and stuns do.
  Thrown out unhurt, nothing of that hit spills over, 2 s of safety.
- A sealed hit still counts as landed: `AFTER_DAMAGE`, thorns, aggro. Moves that measure what they took use `HulkbusterShield.vitality`.
  **New moves that drain or measure health must use it too.**

**How long they last**, standing still and doing nothing (seconds, mean of three fights, normal difficulty; "V" = Veronica called whenever she can):

| | Doomsday | Darkseid | Pillager raid |
|---|---|---|---|
| Hulkbuster I: v0.18.10 / part health / now | 280 / 235 / **282** | 87 / 57 / **84** | 150 / 112 / **141** |
| Hulkbuster I with V | 462 / 381 / **406** | 99 / 71 / **102** | 194 / 192 / **172** |
| V2 (v0.18.10: the pilot died in it) | 28 / 224 / **288** | 14 / 80 / **150** | 11 / 153 / **189** |
| V2 with V | 28 / 372 / **447** | 14 / 127 / **179** | 11 / 177 / **236** |

The raid scatters by up to 40 seconds. Doomsday against the Hulkbuster I with V is one pod short of the old time: the parts, pods and healing are the same, but the suit
runs out about four seconds before the next charge is back.

**A dimension with nobody in it.** The game stops every entity in a dimension 300 ticks after its last player left, tickets or not. Every ticket a suit asks for (`EraThreeCall.ticket`, `LegionCalls.ticket`, `SentryLend.ticket`) therefore also calls `resetEmptyTime()`; without it a Mk XIII parked in the Overworld never left once its owner had been in the Nether for 15 seconds.

**Saved in flight.** A suit that is loaded weightless with nothing to do (`readAdditionalSaveData`) was saved on its way to its owner or closing round them: it settles down on the nearest place to stand. Leaving the world at any point of a crossing leaves exactly one suit (tried at 18, 45, 60 and 85 ticks: `scratchpad/suit_calls/pair.sh`, `MODE=stop`).

## v0.18.11 -- Flight in a Micro-Repeaters call, the ground, four-minute repairs (user)

"When calling the suit with micro repeaters you start flying accidentally sometimes and then you cadnt stop flying ... if the user touches the ground at all the iron man flight should stop."

**What was wrong** (`scratchpad/suit_calls/SuitFlyHarness.java.txt`, two clients, real key presses): (1) the call switched flight on every tick its owner was off
the ground, so a jump did, and switching it off lasted one tick; (2) the server hardly ever knew they were standing: `ServerPlayer` moves itself along
between packets and, while it "flies", clears `onGround()` again, and a client that stands still says so once a second. One jump left the flag on for all of
270 ticks of walking about. That was every Iron Man flight, not only a call; (3) with both boots on, holding Jump climbed even without flying.

- **`IronManGround`**: a flight is down at any contact, rising or not, as reported by the client's own packets (`IronManGroundMixin` hears each one, so a
  touch between two packets of a tick counts). Nothing counts until the flier has been off the ground once, or 10 ticks have gone by without. Every Mark
  and lent suits (`LentFlight`). Unchanged: mounts (`PetFlight`: any contact after its 14-tick climb), Repulsor Boots worn without a suit, the other heroes.
- **In a call** flight starts by itself only out of a real fall: `CAUGHT_AFTER` 3 blocks fallen and 3 more to go, once (`Run.flew`: any flight in the call uses
  it up). A double-tap within 8 ticks of being caught is taken as the take-off it was meant to be. Nothing starts as the call ends.
- **Switched off high up**: the boots soften the fall, 10 blocks a second, 6 for the last few, no damage; a jump or a step is left alone, Jump lifts nobody. The
  wobble of the boots alone never pushes down on to the ground.
- `situation()` no longer calls the end of an ordinary jump "falling" (it re-planned the order of the parts).
- **Repairs**: max integrity / `IronManEnergy.repairSeconds` a second, in `platformIntegrityPerSecond`: racks and the Gantry floor. `REPAIR_SECONDS` 240 (600 since 2026-12-31, for every suit);
  `LONG_REPAIR_SECONDS` 600 for the two Hulkbusters and for a suit that was at a House Party (`PartyWear`, a mark on its chestplate that a full repair takes
  off; iron and charging are unchanged). A Hulkbuster's broken parts work again once it is whole. Land that isn't loaded repairs nothing, as before.
  The platform's screen shows "Repaired in 2:10".

## v0.18.11: one armour table for every suit (`ironman/suit/SuitDefence`)

User: "they all have diamond level armour. Mark 1-8 should have resistance 1 (20% damage shrug), mark 9 should have res 2 (40%). Mark 11 and 12 should have res 2 (40%). mark 13, 14, 16, 17, 18 and 19 should have res 3 (60%). Mark 20 should have res 4 (80%)" (the shown numbers).

* `SuitDefence` holds armour, toughness, knockback resistance, Resistance level per suit id. Materials, `IronManSuit.resistanceAmplifier`, `IronManPassives`, `LentArmour`, the pages, JEI and the scan read it. Older numbers further up in this file are out of date.
* Every suit but the Hulkbusters (`mark_8`, `hulkbuster_2`, unchanged): 3/8/6/3, toughness 2, no knockback resistance. The Resistance is the vanilla effect, so with a potion or beacon the higher one counts.
* Gone: the 80% floor of the Mk XVI to XX, the Mk XI Guard Plating, the halving in the Mk VII Energy Absorption (half of an energy hit still fills the Absorb bar), all knockback resistance outside the Hulkbusters (also the Mk I's 60%).
* Kept: fire / fall / bullet / cold immunities, the Mk VIII radiation shielding, shields, braces, the Mk XI Challenge, Vibranium Plating and enchantments.
* ~~`wear`: integrity lost per damage taken~~ (gone 2026-12-31: the full hit, see below).
* `SuitDefence.change(...)`: raises or lowers one player's own level.
* Tests: `IronManEraOneArmourGameTests.aHitOfFortyLandsAsTheTableSays` (every suit, both kinds of hit, integrity, potion).

## v0.18.11 -- Mitigation and integrity apart, one charge time, repairs, gear on death, enemies through blocks (user, 2026-12-31)

User: "make the player take the reduced damage ... and then have the armour take the full amount of damage ... there needs to be some risk to the armour".

* **Mitigation** (`SuitDefence`: armour, toughness, Resistance) is the wearer's. **Integrity** loses the hit as it was before all of it: `LivingEntityIronManHullMixin` keeps the amount that goes into `getDamageAfterArmorAbsorb` and hands it to `IronManDamage.wearHull`, `Nanites.pay` or a sent suit's `wornHit`, once per hit, after invulnerability frames, blocking and everything that cancels a hit. What an Energy Shield, a brace or the radiation shielding stops outright is no part of it. Falls, drowning, hunger, the void and `/kill` cost no integrity.
* `SuitDefence.Row.wear` is gone and `IronManDamage.hullShare` is 1 for every suit. Nanotech pays full hit / `stoppedPerNanite`. The Hulkbusters are unchanged (they always took the whole hit).
* **Times** (`IronManEnergy`), the same for every Mark: Suit Platform / Gantry 4 min (`PLATFORM_CHARGE_SECONDS`), powered down 1% every 3 s (`POWERED_DOWN_CHARGE_SECONDS`), a full repair 10 min (`REPAIR_SECONDS`), nanotech regrowth too. A standing suit asks `standingEnergyPerSecond(suitId, poweredDown)`. **Worn, and standing in Stay / Defense, each suit has its own flat rate** (user, later the same day: "lower the worn energy recharge to the old numbers again"; for a few hours it was 6 minutes for all): Mk I 1 a second, II 1.5, III and IV 2, V 2.5, VI 6, VII to X 2.5, XI to XIII and XV 3, XIV 3.5, XVI 3.5, XVII 3.8, XVIII 4, XIX 4.4, XX 4.8 (`energyRegen`, `EraThree` / `EraFour` `Def.regen`). Worn, the Mk VIII is x2 in sunlight and x0.5 at night, the Starbound x2 in sunlight and x0.5 under a roof. A worn suit on the Gantry floor still gets the platform's 4 minutes. An Era I rack without a Gantry near it charges at the worn rate and repairs nothing. A Hulkbuster with a broken chest does not recharge.
* **No suit repairs in a Hulkbuster** (`HulkbusterHealth.refusesRepairs`, any piece worn): Suit Repair Kit, iron on standing and crated suits. Veronica's parts still work.
* **Death without keepInventory** (`gear/KeptOnDeath`, attachment `kept_on_death`): Stark Gear, a suit folded into a chest unit (`NanoUnit`, `EraFourUnit`) and the suit under a Hulkbuster go back into the inventory on respawn, or to the player's feet if it is full (those never despawn). Before, they dropped where the player died. With keepInventory they stay where they are. Worn armour drops as ever.
* **Enemies through blocks** (`IronManAbilities.keepHighlightOn`, every tick of a running suit with its helmet on): the automatic highlight was limited to a saved mark number of 3 and up, which left out the shown Mk I, II and VI; and a blackout switched it off for good on every Mark. Still private to the wearer (`IronManHighlight`).
* `TransformArmourLock`: the `STOWED_FROM` marker is only taken off stacks that have it; removing it from an empty slot crashed.
* **Integrity** (was): Mk I 900 (600), II 1000 (700), III 1100 (900), IV 1200 (1000), V 1000 (800), VI 1250 (1100), VII 1350 (1300), VIII 1450 (1400), XII 1500 (1300). The rest as before; the Hulkbusters (1500 / 2600) stay the top of their era. Old saves keep their percentage (`rescale`, `migrateHull`).
* **How long a suit lasts** standing still without fighting back, Normal difficulty, the bosses in their first phase, no shields (measured over 58 s, twice, with a Mk IX):

| Suit | takes | 8 zombies (4.6/s) | pillager raid (20.6/s) | Carnage (13.9/s) | Darkseid (18.1/s) | Doom (10.4/s) | Thragg (46.3/s) |
|---|---|---|---|---|---|---|---|
| Mk I | 900 | 3.3 min | 44 s | 65 s | 50 s | 87 s | 19 s |
| Mk III | 1100 | 4.0 min | 53 s | 79 s | 61 s | 1.8 min | 24 s |
| Mk VI | 1250 | 4.5 min | 61 s | 90 s | 69 s | 2.0 min | 27 s |
| Mk IX | 1500 | 5.4 min | 73 s | 1.8 min | 83 s | 2.4 min | 32 s |
| Mk XI | 2000 | 7.2 min | 97 s | 2.4 min | 1.8 min | 3.2 min | 43 s |
| Mk XVI | 2200 | 8.0 min | 1.8 min | 2.6 min | 2.0 min | 3.5 min | 48 s |
| Mk XVII (nanites) | 3120 | 11.3 min | 2.5 min | 3.7 min | 2.9 min | 5.0 min | 67 s |
| Mk XX (nanites) | 6400 | 23.2 min | 5.2 min | 7.7 min | 5.9 min | 10.3 min | 2.3 min |

  Whoever moves, blocks and fights back is hit less often, so a real fight lasts longer than this. The Mk XVI also mends itself with the virus (8 a second in a fight).
* **A broken suitcase** (`item/AttacheRepair`; user: "i want to be able to put iron into a broken suitcase in order to repair it enough to be worn again"): 5% an ingot up to 25%, by clicking the case with ingots in the inventory (left: all it can use, right: one) or by right-clicking with a broken case while carrying some. Mk III, V and VI. All four pieces get the same stamp, the charge is left alone (a worn suit charges itself). An Era I suit on a Suit Platform is only repaired with a Stark Gantry in range, which is why racking it can look like nothing happens; the messages now say so.
* Tests: `IronManCoreRulesGameTests`, `IronManEraOneArmourGameTests`. Measuring: `scratchpad/IntegrityMeasure.v01811.java.txt`.

### The suit somebody dies in stays there (`suit/SuitAfterDeath`, v0.18.11, user)

* Hook: `ServerPlayerSuitLeftMixin`, in `ServerPlayer.die` right before `dropAllDeathLoot`. The death is certain there (totems, knockdowns and
  second lives are past) and nothing has dropped, so keepInventory makes no difference to the suit.
* Price: 25% of the maximum off what it had **before** the killing hit (`hit()`, from `LivingEntityIronManHullMixin`), never below 10%.
* Form: Sentry Mode suits stand in Stay (`IronManSentryEntity.standAgain`), Mk I / II / IV as `StandingSuitEntity`, Mk III / V as their case and
  suits without either (nanotech from the Mk XVII, the Mk XII by its Sentry Mode) as `LeftSuitEntity`; so do odd pieces.
* `LeftSuitEntity` is not an item entity: no lifetime, no damage, no hopper or magnet, owner only (walk over it or right-click).
* Place (`spot`): straight down, else the nearest safe ground within 12 blocks; from the void, round the last firm ground (`WaypointMod.grave`).
  None, or a dimension that does not last (`lasting`: arenas, the orbit, dream places) = `KeptOnDeath`, back after the respawn.
* `LEFT_SUIT_NOTE` holds the chat line told after the respawn. A Hulkbuster's pilot only dies to /kill and the like; the suit then stands there.

## Mk XVI Extremis, the serum, the inner suit and Mind Link (v0.18.11)
Everything as built, with the numbers: `docs/EXTREMIS_PLAN.md`. Code: `ability/era1/{EraFourExtremis,ExtremisArsenal,MachineHack}`, `ironman/extremis/*`, `client/ironman/{UndersheathLayer,ExtremisSceneFx}`.
N belongs to a Tony Stark with the virus: tap = inner suit, hold = the Mk XVI to him or back. Shift+N stays Stark Gear.
The look of the inner suit and of the plates flying on is a stand-in until the user has approved one (`UndersheathLayer.Look`).

## Standing suits: hits, Stay, Defense, powered down (v0.18.11, user)

All of it in `ironman/entity`: `IronManSentryEntity`, `SentryBody`, `SentryGuard`, `SentryPower`; client `SentryHoldClient`.

* **Hits.** Mobs, bosses and most attacks only know living things, and the suit is a plain entity. `SentryBody` is an invisible `LivingEntity` that stands where the suit
  stands, belongs to its owner (`OwnableEntity`, so everything spares it like a pet) and passes every hit on to `IronManSentryEntity.hurt`. Server only, never saved, never sent,
  there while the suit is idle, whole and not cloaked. Anything with an attacker counts in full, arrows and bullets too, with vanilla's half second between hits (a blast that
  meets both the suit and its body counts once). The owner's own hits and their pets' never count; other players only with PvP on and never squad mates.
  At 0 integrity it shuts down where it stands. Pets in suits and lent suits are as they were.
* **Stay**: arms and head down, only its light; a target within its range that it can see (or whatever hits it) wakes it. The Starbound stands too and only rises for a target.
* **Defense**: what hurts the owner, then what the owner fights, then hostiles near the owner. It stands between them, 45% of the way to the threat (1.6 to 6 blocks), on foot or
  with a short flight. `SentryGuard` turns mobs that are after the owner on the suit for 8 s, and the same one again 5 s later. Bosses only through `BossThreat` (`draw`): the
  suit counts 1.35 times its owner's threat for 8 of every 13 seconds.
* **Follow is gone.** Old saves with it (mode 2, on the entity and on the chestplate) load as Defense.
* **Powered down** (`off()`, saved): Shift + right-click held for 20 ticks. The server times it; the client's `SentryHoldPayload` says when it was let go, so a short press does
  what it always did. It keeps its mode. Calling it, putting it on or giving it an order wakes it; rescues, catches and the Legion Command leave it alone.
* **After a job: right there** (user, 2026-12-31: "just have it go back to being in sentry mode near wherever it was just then"). `SentryRest.near` finds the nearest safe open ground in sight
  (no fluid, fire, doorway, one-wide gap or edge; down to 24 blocks below when in the air). Used off a friend or pet (`restNear`), after a Legion order or an Airstrike (`restHere`) and, as
  `SentryDuty.here(mode)`, after a House Party, a fetch or a carry. In Defense it simply goes on with its owner. A saved place or a patrol is still gone back to, a suit off a rack for the
  Legion or a party still racks itself, and "Fly home to charge" still brings a suit back to its spot. This replaces "goes back to its post / where it stood" anywhere above.
* **Doors and never shut in.** A whole suit opens every shut door in its way, wood or iron, trapdoors and gates too (`SoftBlocks.opens`, `mayOpen`: where its owner may build), on foot
  and in the air, and `FlightDoors` shuts them behind it. The planner counts such a door as 6 blocks of detour (`FlightGrid.HINGE`), so a real opening nearby still wins. Glass panes,
  leaves, webs and plants as for the Micro-Repeater parts. When it has really looked and found no way (5 to 10 s), it hops: gone in a puff of its thrusters, back on the nearest free
  spot by its owner (`openNear`, `hop`), once a call; the same home, back to its post and after a lend. Whole suits are never refused as shut in; loose parts still are.
* **Getting people up** (`SentryRevive`, job `SentryDuty.Job.REVIVE`): `SquadKnockdown.wouldKnock` also says yes if a suit can help: the owner's own in Stay or Defense within
  32 blocks, or any suit at a running House Party within 64 for its owner and their squadmates. Needs: 25% charge, powered, not broken, closed, no Hulkbuster, 5 minutes since its last time
  (a time on its chestplate, so racking it changes nothing), and an owner whose powers are not off. Nearest first, one for each who is down. It drops what it does (not a carry or a
  fetch), flies to a spot beside them (doors as ever; no way = it hops; no room = just outside the gap, up to 6 blocks), kneels, and counts as one reviver: 600 units at 6 a tick.
  It pays the 25% when they are up, and goes back to the party, its post, or rests there. If it breaks, another one goes. Tests: `IronManSuitReviveGameTests`.
* **Charge**: every suit with modes stands on its real reactor (the Mk VI to IX were always full before). Empty to full in 360 s in Stay and Defense, 300 s powered down, nothing
  in the air. A shot costs 0.3%, a second of flight 0.1%. No mode costs anything by itself.

### The approved step-in and step-out films (v0.18.11, user: "Use all the new iron man preview suitup animations in game")

For every suit made of plates with Sentry Mode. Nanotech suits and both Hulkbusters keep their own. No glint, no flash.
* `SentryPlates`: 15 plates, both sides of the body on one clock. `at(plate, from, opening, clock, back, lead, catching)` is the whole motion: a soft start, a small bounce at each
  end, from wherever the plate was. Opening 14 ticks, shutting 25 (boots, arms and legs, chest, belly, then the faceplate; opened at the back, the doors behind the ears last); `lastShut` = when the eyes come on.
* `SentryMoves`: the six films as tables of key poses, suit and wearer apart: `BEHIND`, `WALK_IN`, `AIR`, `OUT_FRONT`, `OUT_BACK`, `STRIDE`; and from game ticks to the film's seconds.
* `SentryFrontPlates` draws them: arms in three leaves under a lifting shoulder cap, the chest a folding door of two leaves a side, the belly three strips a side, two leaves a leg, the
  boot's front folding down, the shoulder cap tipping outwards. The helmet opens only on the side they come through (front: the faceplate, up on the brow; back: two doors behind the ears), never at the top (user). `SentryCuts` has every cut and hinge: a hinge lies on the edge the plate shares with the shell, and `join` closes the sliver between the suit's two skins (user: no gaps); a gametest checks it. A plate off its seat has an edge and a dark inner side. `drag` pushes open plates round with the suit's speed.
* **In.** Called: from behind it comes in already opening and takes you in your stride (`BEHIND`; also always when you are in the air and there is room). It comes down in front, back
  open, only if you have stood still for 12 ticks: then you walk in (`letWalkIn`), and in third person you turn round once it has shut. Step away and it comes after you instead.
  Falling: the catch (`AIR`), with its three moves as before.
* **Out** (`deploy`): moving faster than 0.08 blocks a tick, `stride`: you are never held, it takes one more step and stands guard there (`SentryFlyOn.stride`). Standing: out of the front,
  mask first, the suit shutting from the feet up. With an enemy within 12 blocks in front of you, in sight, and room behind: out of the back, and the suit raises its palm.
* Your own arms are left alone while you hit or use something, and nothing turns or slows you in first person.

**Films:** `docs/screenshots/v0.18.11/suit_steps/`. **Tests:** `IronManFrontEntryGameTests`, `IronManMidAirCatchGameTests`.

## v0.18.12 -- the classic Hulkbuster I (user: "use the new hulkbuster model please I really like it")

The body of `mark_8` is the first comic Hulkbuster (Iron Man #304): huge round shoulder pods, a closed dome with a gold face, a gold diamond on
the breast. Only the looks changed: same suit id, items, saves, powers, numbers and keys. Hulkbuster V2 is untouched.

**Sources:** `scratchpad/v01812/hb_classic/` (Node, no packages). `shape.js` / `model.js` are the body; the rest exports it.

| Script | Writes |
|---|---|
| `export_body.js` | geo, skin, glowmask (512x512, 537 boxes, 2302 faces; faces nobody can see are left out) |
| `make_damage.js` | the three damage atlases (nine tiers each) |
| `export_clips.js` | all clips, fitted to the new limbs |
| `export_workshop.js` | `hulkbuster_1/workshop.bin` + `hulkbuster_1_build` sheets (suit-up, take-off) |
| `export_repair.js` | `hulkbuster_1/repair.bin` + `hulkbuster_1_repair` sheets |
| `icons.js` | the four armour pieces' item icons |

Checks that draw what was exported: `play_check.js`, `repair_check.js`, `fold.js`, `turn_check.js` (head against the pods), `clips_check.js`.

* **Bones:** the old names, plus `pod_r/l` (shoulder pods, on the shoulders, so they follow the arms half way), `chest_front` and `waist_front`
  (what the repair pod takes off; never keyed by a clip).
* **Suit-up:** 163 ticks (8.15 s) until you are let go, the pod gone at 180. Plates to tick 104, the dome's shell 107, the face last 125, eyes 128.
  Without a pod 62 ticks. Taking off is the same clip backwards at 2x. The pilot stands 1.02 blocks up, neck in the collar at 38.8 px.
* **Parts** (user: "using the drone that brings in spare parts and repairs and attaches things piece by piece"): one repair drone for all six
  (`RepairTime`, `RepairRig`). Chest and helmet as in 0.18.11. A wrecked arm or leg still drops at 2.5 s (`EJECT_AT`); the drone hooks onto the waist
  with the new one in pieces on its racks and fits them one by one: upper arm, forearm, hand, shoulder pod / thigh, shin, foot; each is bolted, the last
  seam welded. The limb works at 143 ticks and the chest or helmet at 135, as before; cost, shoot-down time and healing are unchanged. The suit stands still
  while a limb is fitted (`RepairRig.still`), because the clip only knows the limb hanging straight. `HulkbusterBuildClient` is gone.
* **The dome on H:** `hulkbuster1/DomeFold`. The face slides up over the crown, the sides go round to the back, the shell tips over the nape and
  shrinks to a hood. The lowest ring stays as a collar. The same timetable as the other folding helmets (`IronManFoldingHelmet`).
* **Drawing:** `hulkbuster1/HulkbusterMesh` keeps every bone's faces worked out in the bone's own space, so a bone costs one matrix and not one per
  box; the lights' pass only draws the faces with a lit texel. Worn, standing, first person, debris and replacement limbs all go through it. It is
  cleared when the renderers are made anew (resource reload).
* **Positions in Java** that follow the body: `HulkbusterLocators` (jets, palms, parts), `HulkbusterSocket`, `HulkbusterDebrisRenderer.CENTRE`,
  `HulkbusterDisplay`, `IronManHulkbusterFirstPerson`, `HulkbusterClimb` (the back hatch is higher), `HulkbusterPlateSchedule.SUIT_CHEST_TOP`.
