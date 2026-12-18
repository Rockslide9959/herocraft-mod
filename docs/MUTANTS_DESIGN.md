# Mutants: the X-Gene, Rogue and Gambit (v0.18.2)

## The user's words
- "I wanna add the mutant heroes from marvel rogue and gambit to the minecraft mod"
- "i like your gambit and rogue ideas but lets change it a little bit, since this is gonna be the 2nd and 3rd mutation power in the game maybe lets add an X-Gene item for unlocking the mutant mutantions, make it similar to how the super soldier serum is crafted and it has equal chance to grant you gambit, rogue or bone claws"
- After the plan below: "okay yeah lets do it like that this is good, build the ideas, remove bone claw serum and call the powers mutants"

Everything below is the approved plan. Lines marked *filled in* are the coordinator's details: change them if they don't work, and report it. Damage is in health points (2 = one heart). Put all numbers in one config class per power.

## 1. The X-Gene (session x-gene-rogue)
- **Dormant X-Gene:** special shapeless recipe like `SuperSoldierSerum` (`data/projecthero/recipe/unrefined_super_soldier_serum.json` and its recipe class): Potion of Regeneration, Potion of Strength (long/strong versions work), Fermented Spider Eye, plain Golden Apple, Glass Bottle. JEI shows it.
- **Awakened X-Gene:** smelt the Dormant one for 10 minutes (12000 ticks), like the refined serum.
- **Awakened, used:** equal chance of each Mutant power: Gambit, Rogue, Wolverine (bone claws). Never the Mutant you already are, so a Mutant gets one of the other two. Any Wolverine, bone or adamantium, counts as Wolverine. It replaces your Primary power under the normal rules; the tooltip says so (*filled in*).
- **Dormant, drunk early:** 50% it works the same way, 50% you're very sick for a minute and don't get a power. It never kills (*filled in*: sickness can't take the last heart). The item is used up either way.
- **Awakening scene:** eyes glow, you double over, the mutation bursts out: cards flare for Gambit, bone claws slide out for Wolverine, the life drains out of the grass around Rogue (visual; don't grief blocks).
- **The Mutant pool is a small registry**, so later Mutants just register.
- **Bone Claw Serum is removed:** recipe, JEI, creative tab, loot, Guidebook. The item id stays registered so already-crafted serums still work (approved). Update Wolverine's Guidebook, tooltips, advancements and docs: the X-Gene is the way to bone claws. The Adamantium Chamber is unchanged.
- **Name:** Rogue, Gambit and Wolverine are **"Mutants"** in the Guidebook, menus and tooltips, with their own Guidebook section explaining the X-Gene. The 27 older powers stay "Mutations".
- Sentinels already hunt mutants first (`SentinelTargets`): make Rogue, Gambit and Wolverine count as mutants there.

## 2. Rogue (session x-gene-rogue)
Tough and strong up close, hardly any range of her own. Starts around Wolverine's strength and climbs close to Thor with a good stolen power.

**Two steps, like bone claws to adamantium:**
1. *Draining touch:* what the X-Gene gives. No flight or super strength. Z doesn't work yet or stays on the ground at lower damage (*filled in*).
2. *Awakened:* drain 10 different kinds of mob, then a boss at low health (*filled in*: 25% or less). Unlocks super strength, toughness and flight for good. Save it on the player so losing and regaining Rogue keeps it. Show progress clearly.

| Key | Move | What it does |
|---|---|---|
| R | Southern Haymaker | 3-punch combo: 8, 8, 14 with big knockback |
| G | Draining Grab | Hold a target for 2 s: 10 damage, heals her, steals from them. Bosses aren't held but can be drained |
| Z | Meteor Slam | Grab, fly up, slam down: 24 |
| X | Power Dive | Dash that punches through everyone in the way: 12 |
| V | Gloves on/off | Off: every punch drains a little, and touching friends hurts them too |
| C | Stolen Power | Uses what she stole |

**Stealing:** holds one at a time.
- *Players:* their signature move for 60 s (Thor's lightning, a Kamehameha, a repulsor blast...). They keep all their powers and hit 20% weaker for 10 s. Build a registry with one signature move for every Hero-Tier power, reusing each power's own effect and renderer where that is safe without owning the power; powers without a good match get a fitting general one. The 27 Mutations and the Quirks need at least a fitting move per family. List what each gives.
- *Mobs:* a trait, e.g. Enderman teleport, Blaze fireballs, Creeper one explosion. Cover the vanilla mobs that make sense, with a small strength or healing boost for the rest, and the mod's own mobs where easy.
- *Bosses:* a strength boost and one big attack.
- The HUD shows what's held and the time left.
- Respect friendly fire, squads, spawn protection, creative/spectator, the Mars Trials collar and PvP-off.

**Flight (*filled in*):** 17 cruise / 45 sprint / 65 boost through the shared flight system that flight-speeds (`local_f3c248a9-5e33-4fc4-b3cc-309b148654d6`) is building (double-press sprint key). Use it, don't build another.

## 3. Gambit (session gambit)
About Wolverine's strength: high damage, very hard to hit, fragile. Best at mid-range, weaker when someone is on top of him.

**Kinetic Charge bar:** fills as he moves and dodges; bigger moves spend it. Minecraft-style bar via `client/gui/VanillaHud` (`docs/HUD_BARS.md`).

| Key | Move | What it does |
|---|---|---|
| R | Charged Cards | Tap: one card for 7. Hold: a fan of five |
| G | Bo Staff | 3-hit combo: 7, 7, 12 with a kinetic blast |
| Z | 52 Pickup | Throws the whole deck, cards home in: up to 36 on one target |
| X | Cajun Vault | Staff vault that leaves exploding cards behind |
| V | Charge Object | Charges the held item (thrown, explodes) or the block he looks at (explodes). Uses up one of the item |
| C | Royal Flush | Draws five glowing cards and throws them one after another: 40 in all. ~~Locked until he has helped beat Master Mold~~ (v0.18.7: open from the start, see GAMBIT_REFERENCE.md) |

- **Lucky Draw (passive):** every tenth card is an Ace and does double damage.
- The charged block respects `mobGriefing`/claims rules the way the mod's other block-breaking moves do, and never destroys containers, bedrock-like blocks or protected areas (*filled in*). No item duplication or loss beyond the one charged.
- The bo staff is part of the power (drawn in hand), not an item to lose (*filled in*).
- Pink-magenta energy, real playing-card faces on the cards.

## 4. Together
Rogue and Gambit in the same squad and near each other (*filled in*: 16 blocks) both deal 10% more damage. Rogue's bare touch still hurts him. gambit owns this rule.

## 5. Suits
Classic 90s looks: Rogue's green and yellow with the brown jacket, the white hair streak; Gambit's brown trench coat, pink-and-black chest, head piece, red-on-black eyes. Craftable costumes the way Wolverine's suit works. Coat and jacket should have real shape (3D parts). Paint the skins yourselves at high detail (compare `docs/screenshots/v0.18.2/moon/mob_redesign/`); no downloads.

## 6. Who owns what
| Session | Package |
|---|---|
| x-gene-rogue | `mutant` (X-Gene, pool registry, awakening scene framework, Guidebook Mutants section), `rogue`, the Wolverine wording and Bone Claw Serum removal |
| gambit | `gambit`, his awakening burst, the squad rule |

x-gene-rogue pushes the compiling pool registry API to master first; gambit starts on his kit and plugs in. The X-Gene must never roll a power that isn't finished: each power joins the pool when it's playable.

## 7. Rules for both
- `version=` stays 0.18.2. Never tag a release. Read `CLAUDE.md`.
- Primary Hero-Tier powers: follow an existing recent one (Wolverine revamp, Adam Warlock) for registration, power selector, commands, random serums, HUD, Guidebook, JEI, advancements, creative tab and respawn/relog handling.
- **Keys:** H is only the power selector. No N abilities. No H/N boxes on the HUD.
- **Sounds:** vanilla Minecraft sounds, pitched and layered. No synth scripts, no downloads.
- Guidebook Rebalance: Rogue and Gambit start in `Rebalance.IN_PROGRESS`.
- Good third-person and first-person animation for every move, hits landing on the strike frame. Other players must see it all.
- Any static collection holding worlds, entities or block states is cleared in `ServerStateReset`. New beams call `BeamClash.report(...)`.
- Text wraps. `en_us.json` merged key by key; many files are CRLF. Pull master before every push and jar.
- Worktree: start from `origin/master`; `git sparse-checkout set --no-cone '/*' '!/docs/screenshots/*' '/docs/screenshots/v0.18.2/'`. Delete film frames once the MP4 and sheet exist.
- Compile, push, let CI run the tests; gametests for the rules that matter (no mock-time totals). Don't run the full suite locally.
- Check for the user's Minecraft (`javaw.exe`) before every client and jar copy; if it's open, stay code-only and copy later. Never `-PforceModpackCopy`. `node scratchpad/low_graphics_options.js run/options.txt` before each client. Self-driving, time-limited, self-closing clients, one at a time across all sessions.
- Early picture of the suit as soon as it exists so the user can steer; don't wait for an answer.
- Films: MP4 plus frame sheet, never a GIF, in `docs/screenshots/v0.18.2/mutants/`.
- Done: merged, pushed, CI green for your tests, tested in a client and filmed, in the modpack and Drive (`./gradlew copyToModpack`), reference doc in `docs/`. Report commits, choices, changed numbers, what wasn't tested, film paths. Keep going without asking "continue?".
