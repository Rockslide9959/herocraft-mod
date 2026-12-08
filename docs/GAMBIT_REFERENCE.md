# Gambit (v0.18.2)

The third Mutant (`docs/MUTANTS_DESIGN.md` sections 3 to 5 are the approved plan). Package `com.projecthero.mod.gambit`, client in `client/gambit`. All numbers are in `GambitConfig`. Damage is in health points (2 = one heart).

## The power
- Hero-Tier Primary, key `gambit`. Comes from the X-Gene only (never from random serums) or `/projecthero power grant`.
- 20% faster, jumps higher, +4 punch damage, falls hurt 75% less, only 10% less damage from everything else.
- **Dodging** (`GambitDamage`): while moving, 45% of attacks miss him; only 20% when the attacker is within 4 blocks. Standing still: none. Explosions, fire, magic and the void can't be dodged. Nothing hits him during the vault. The Mars Trials collar turns dodging off.
- **Kinetic Charge** 0 to 100: 1.3 per block moved on his own feet (teleports and riding give nothing), 12 per dodge. Starts at 50 on a grant, at least 50 after a respawn. No trickle while standing still.
- **Lucky Draw:** every tenth card (R, Z and the vault's cards) is an Ace: double damage, gold glow. Royal Flush cards aren't counted.

| Key | Move | Numbers | Charge | Cooldown |
|---|---|---|---|---|
| R tap | Charged Card | 7 | 0 | 0.45 s |
| R hold 0.4 s | Fan of five | 6 each, at most 18 on one target | 12 | 1.5 s |
| G | Bo Staff | 7, 7, 12; the third blasts 3 blocks (6 to those it missed) | 0 | 0.45 s, 1.2 s after the third |
| Z | 52 Pickup | 2 a card, at most 36 on one target, Aces included | 45 | 14 s |
| X | Cajun Vault | the way he's moving; 4 cards left behind, 6 each | 10 | 5 s |
| V | Charge Object, item | 14 in 3 blocks, half at the edge | 10 | 3 s |
| V | Charge Object, block | 18 in 3.5 blocks after 1.5 s | 15 | 5 s |
| C | Royal Flush | 6, 7, 8, 9, 10 = 40; half splash | 60 | 45 s |

- **V picks** the held item if it stacks and isn't a treasure (rarity Rare or better, Nether Star); otherwise, or with Shift, the block he's looking at (16 blocks). One item leaves the stack when the throw leaves his hand, never before.
- **The charged block** is checked when charged and again when it goes off (`ExplosionTerrain.canBreak`: build rights, spawn protection, containers, unbreakable and very hard blocks). With mobGriefing or the mod's grief setting off it still blasts, but the block stays. Only that one block breaks, and it drops. If the block changed in between, the charge fizzles.
- Players have a hurt window that would swallow a volley, so card damage on a player waits for it to end and lands in one sum (`GambitMoves.Owed`).

## Royal Flush
`SentinelPurgeEvent.victory` calls `GambitRoyalFlush.masterMoldBeaten` with every fighter, Gambit or not, alive or down, online or not. Saved on the player for good (attachment `ROYAL_FLUSH`, copied on death).

## With Rogue
`GambitDuo`: same squad, within 16 blocks, both deal 10% more. `GambitDuo.rogue` is the test for "is Rogue"; Rogue's power sets it.

## The look
- Poses: `GambitPose`, key-framed in ticks; the hit ticks are the ones in `GambitConfig`. Own mixins: `GambitPoseMixin`, `GambitArmMixin`, `GambitHandsMixin`, `GambitHeldItemMixin`.
- The staff, held cards and the hovering Royal Flush: `GambitPropsLayer`; cards in the air, charged item, charged block: `GambitRenderers`.
- Suit: four leather-and-dye pieces anyone can wear, protection like Wolverine's suit. Flat parts are a 128 px costume skin through `QuirkCostume`; the coat, collar, hair, cowl and plates are 3D parts in `GambitSuitLayer`.
- Every texture is painted by `scratchpad/gambit/make_gambit_textures.js`; lang, recipes and models come from `scratchpad/gambit/gambit_data.js`.
- Sounds are vanilla ones, pitched and layered.

## Commands
`/projecthero power tune gambit charge <0-100> | cooldowns | royal_flush <true|false>`

## Filming
`node scratchpad/gambit/gambit_harness.js install`, `scratchpad/gambit/run_client.ps1 -Segments "staff,vault"` (empty = all), `node scratchpad/gambit/gambit_film.js`, then `gambit_harness.js remove`.
