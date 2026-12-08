const ed = require('./ed.js');
ed('docs/WOLVERINE_REFERENCE.md', [
['# Wolverine — Hero-Tier ascension of Super Regeneration (v0.12.1)\n', '# Wolverine — bone claws, then adamantium (v0.12.1, revamped v0.18.2)\n'],
['the same way Spider-Man ascends Spider Adhesion. It is not a second regeneration system: it\nreuses Super Regeneration\'s base heal tick and debuff-shortening mixin and scales them.\n', `(until v0.18.2). **Where a note below disagrees with the v0.18.2 one, v0.18.2 wins.**

> **v0.18.2 revamp (user's plan; all numbers in \`WolverineConfig\`):**
> - **Getting it:** \`bone_claw_serum\` (bone blocks in the corners, ghast tears, golden apple in the middle) makes anyone Wolverine at the
>   **bone** tier. Super Regeneration no longer leads here. Random serums give bone, admin grants adamantium;
>   \`/wolverine power grant [player] [bone|adamantium]\`, \`/wolverine tier bone|adamantium [player]\`.
> - **State:** \`WolverineState.revamp\` (codec field \`revamp\`, missing = an old save = adamantium): tier, surge chain, wound, Focus, the
>   chamber run, \`metalAt\`.
> - **Tiers:** bone = x0.8 claw damage (left click 9.6), 20% less physical damage, no Execution. Adamantium = 12, 35%, and
>   \`WolverineArmourPierceMixin\` takes 30% off the target's armour for his claw hits. Bone blades: \`WolverineClawsModel\` with
>   \`bone\`, \`wolverine_bone_claws.png\`, no metal sparks.
> - **Moves:** \`WolverineCombos\`: R Claw Rush (8/8/12 on ticks 4/10/17, 2 s), G Impale (14 on tick 4 + 8 on tick 22, lifts anything not a
>   boss and up to 1.6 x 3, 7 s, 2 s on a miss), Z Berserker Barrage (8 x 6 from tick 5 every 3, bleed, 16 s). One action stamp each
>   (21-24); the \`WolverineClawPose\` strike keys sit on the hit ticks, so change both together. \`WolverineAbilities.lock\` keeps other
>   claw moves out while one runs. Claw Slash, Cross Slash and Berserker Plunge are gone.
> - **N** (\`WolverineNKey\`): tap Sniff, hold (6 ticks) \`WolverineFocus\` (3x healing, wounds and skin, double cost; moving 0.2 blocks, a
>   swing, a move or a hit ends it), Shift \`WolverineTrack\` (30 s, 100 blocks; players: 3 s behind, water washes it off, they are told).
> - **Healing Factor (250):** 1 per HP; refill 4/s after 5 s unhurt; under 25% half speed; a hit of 25% of max health opens a wound (double
>   price until 5 s of healing closed it); Death Surge 80 + 40 for each one since the skin was last whole; skin 2/s (waits while the bar is
>   empty); a lethal fall needs the bar to cover its price (damage, max 100), otherwise it is an ordinary lethal hit.
> - **The Adamantium Chamber** (\`wolverine.chamber\`): 2 x 2 x 3 multiblock, \`AdamantiumChamber\` runs it, \`ChamberTrial\` is the
>   minigame as integer arithmetic run by both sides from one seed. The server plays its copy only as far as the client reports (up to 10 s
>   behind), so lag is never a miss. The run is saved on the player and resumes after a logout or crash. Win: one Liquid Adamantium
>   (\`adamantium_serum\`, the old serum's id) used, bar 0, \`SETTING_TICKS\`, burst. Fail: \`adamantium_poisoning\`, in every bypass tag, skips
>   surge / totem / knockdown. Tank gone or another dimension: freed with an empty bar and one heart, nothing used up. Creative: no death.
>   Client: \`client.wolverine.chamber\` (warning, minigame strip, renderer), metal and wounds on the skin in \`WolverineSkinLayer\`.
> - Art: \`scratchpad/wolverine_v0182/gen_assets.js\`. Tests: \`WolverineRevampGameTests\`.
`],
[/1\. Own \*\*Super Regeneration\*\*[\s\S]*?missing\.\n/, `1. Use a **Bone Claw Serum** (bone tier). 2. Survive the **Adamantium Chamber** with a **Liquid Adamantium** (\`DND / BGB / DND\`: D diamond,
   N netherite ingot, B blaze powder, G golden apple). See the v0.18.2 note. The rest of this section's tables describe older versions.
`]]);
