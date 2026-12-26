const fs = require('fs');
const F = 'docs/VISION_DESIGN.md';
let s = fs.readFileSync(F, 'utf8'); const crlf = s.includes('\r\n'); s = s.replace(/\r\n/g, '\n');
const i = s.indexOf('## Keys\n'), j = s.indexOf('## Decided details\n');
if (i < 0 || j < 0) throw new Error('sections');
s = s.slice(0, i) + `## Keys (v0.18.11 layout)

| Key | Move | Energy | Cooldown | What it does |
|---|---|---|---|---|
| R tap | **Quick shot** | 4 | 0.4 s | 9 damage, 32 blocks. R becomes the beam after 5 ticks held. |
| R hold | **Mind Stone Beam** | 6 + 12/s | 1.5 s | 7 every 5 ticks (28/s), 32 blocks, up to 8 s. BeamClash-aware. |
| Shift+R hold | **Solar Lance** | 30 | 6 s | Piercing 48-block line: 20 after 0.6 s, evenly up to 40 after 2 s (fires by itself then). |
| G | **Density Combo** | 4 / 6 / 10 | 0.4 s, 1.5 s after the slam | Light 10; phased 11, ignores armour; slam 18 + 8 in 3 blocks + launch, 6 more into a wall. 1.5 s to throw the next hit. |
| Shift+G | **Phase Strike** | 15 | 4 s | 14 that ignores armour, 2 s stun. Up to 120 health (no boss, no player) it is lifted for 3 s: G throws (10 on impact), R blasts (22, 10 energy). |
| Z | **Mind Control** | 35 | 45 s | 24 blocks, one mob for 20 s. No bosses (150+ health or tagged), players or pets. |
| Shift+Z | **Mind Stone Unleashed** | 80 | 2 min | 3 s, 7 every 4 ticks; ends in a blast where it points: 30 falling to 15 at the edge of 5 blocks, no block damage. |
| X | **Phase Dash** | 8 | 1 s | 10 blocks in 5 ticks, intangible. |
| Shift+X | **Density Dive** | 25 | 5 s | Through a target 22; meteor 14 + 0.6 a block (up to +16); or a short rush 22. |
| C | **Entomb** | 20 | 10 s | 16 blocks: 10 damage, halfway into the ground for 5 s. A player is only rooted, 1.5 s. No bosses. |
| Shift+C | **Diamond Density** | 3/s | 1 s | 50% more off (90% in all), +6 melee, 35% slower, no flight. Landing from 2.5+ blocks: 6 + 0.5 a block (up to 16) in 4.5 blocks. |
| V | **Phase Veil** | 40 | 60 s | He, squad mates and their pets within 8 blocks can't be hurt for 3 s and can attack. |
| Shift+V | **Intangibility** | 8/s (10 to start) | 1 s | As before, flying freely through blocks (\`flight.PhaseFlight\`); whoever strikes him by hand is dazed 1 s (not bosses). |
| H | **Human Hologram** | free | 1.5 s | As before, on H (the user assigned it). Shift+H is the power selector; with a mutation selected H belongs to that. No HUD box; it is in the move list. |

### How the new ones stay safe
- **Mind Control** (\`VisionMind\`): an attachment on the mob that is never saved, so unloading or a restart frees it; time, death, log-out and a world change free it through \`VisionMoves.endAll\` / \`tickMind\`. \`HeroTargets.ownerOf\` names him as its owner meanwhile (squad rules), it only hunts what \`HeroTargets.isHostile\` allows, and \`VisionDamage\` drops any hit of it on him, his squad or their pets.
- **Entomb** (\`VisionEntomb\`): only the creature moves. Its standing height is a saved attachment; on load it is put back on top. In-wall damage is cancelled meanwhile.
- **Phase Veil** (\`VisionVeil\`): an end time on each covered creature, synced, never saved.
- The clips are \`VisionPose\` (body and first-person hand), played from the synced \`VisionState.marks\`.

` + s.slice(j);
s = s.replace('nothing turns it off but V', 'nothing turns it off but H');
fs.writeFileSync(F, crlf ? s.replace(/\n/g, '\r\n') : s);
