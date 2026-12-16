// v0.18.7: adds the Abyssal Research Rig's en_us keys (key by key: existing keys are replaced in place, new ones go after
// "projecthero.jei.temple"). Usage (repo root): node scratchpad/v0187/lang_abyssal_rig.js
const fs = require('fs');
const path = require('path');
const FILE = path.join(__dirname, '..', '..', 'src/main/resources/assets/projecthero/lang/en_us.json');

const K = {
	'structure.projecthero.abyssal_rig': 'Abyssal Research Rig',
	'entity.projecthero.rig_diver': 'Rig Mercenary Diver',
	'entity.projecthero.rig_mutant': 'Rig Specimen',
	'entity.projecthero.doctor_benthos': 'Doctor Benthos',
	'entity.projecthero.rig_torpedo': 'Benthos Torpedo',
	'item.projecthero.rig_torpedo': 'Benthos Torpedo',
	'item.projecthero.abyssal_harpoon': 'Abyssal Harpoon',
	'item.projecthero.abyssal_harpoon.tooltip': 'Right-click: fire a cable harpoon (28 blocks). A mob it hits takes 7 and is reeled to you (not bosses). A block it hits hauls you to it. Recharges in 3 s, twice as fast in water.',
	'item.projecthero.abyssal_harpoon.hint': 'Doctor Benthos\'s wrist launcher, cut free of his mech. Always dropped by him in the Abyssal Research Rig. Right-click to fire: mobs are hit for 7 and reeled in (bosses are too heavy), blocks pull you across to them, with slow falling for the landing. 3 s recharge, halved underwater.',
	'block.projecthero.rig_ballast_valve': 'Ballast Valve',
	'block.projecthero.rig_ballast_valve.hint': 'A pressure line\'s valve in the Abyssal Research Rig. Right-click to turn it a notch (0 to 3). When every valve on a line matches the pressure its gauge asks for, that line\'s pressure door opens.',
	'block.projecthero.rig_ballast_valve.turned': 'Valve set to %s. %s of %s valves on this line match the gauge.',
	'block.projecthero.rig_pressure_gauge': 'Pressure Gauge',
	'block.projecthero.rig_pressure_gauge.hint': 'Beside each pressure door of the Abyssal Research Rig. Its needle shows the pressure the line needs: set every Ballast Valve on the line to that number. Right-click it to see how many match.',
	'block.projecthero.rig_pressure_gauge.read': 'The line needs pressure %s. %s of %s valves match.',
	'block.projecthero.rig_pressure_door': 'Pressure Door',
	'block.projecthero.rig_pressure_door.hint': 'A sealed door in the Abyssal Research Rig. Unbreakable. It opens when its line is equalised: every Ballast Valve on the line set to the number on the door\'s gauge.',
	'block.projecthero.rig_pressure_door.locked': 'Sealed. %s of %s valves on this line are still wrong. Read the gauge.',
	'block.projecthero.rig_shock_emitter': 'Shock Emitter',
	'block.projecthero.rig_shock_emitter.hint': 'A torn-loose power coupling in the rig\'s flooded labs. It crackles for a second and a half, then electrifies the water within 5 blocks for a second and a half (4 damage a jolt, plus Slowness). Time it, get out of the water, or break it with a pickaxe.',
	'block.projecthero.rig_shock_emitter.use': 'Live coupling. Wait for the sparks to stop, or smash it.',
	'block.projecthero.rig_strain_sensor': 'Hull Strain Sensor',
	'block.projecthero.rig_strain_sensor.hint': 'Set in the floor of the rig\'s glass tube. Step into the tube and the glass starts to groan: about 2 seconds later the bulkheads slam shut and the tube floods (7 damage, Slowness, Mining Fatigue to anyone still inside). The pumps drain it after 6 seconds.',
	'block.projecthero.rig_strain_sensor.use': 'The glass is under strain. Cross fast and get past a bulkhead before it gives.',
	'block.projecthero.rig_bulkhead': 'Rig Bulkhead',
	'block.projecthero.rig_bulkhead.hint': 'The emergency bulkheads of the rig\'s glass tube. They slam shut when the tube implodes and open again when it is drained.',
	'block.projecthero.rig_secret_hatch': 'Loose Hull Panel',
	'block.projecthero.rig_secret_hatch.hint': 'A plate in the rig\'s specimen hall that is not quite flush. Right-click it to slide the panel aside.',
	'block.projecthero.rig_secret_hatch.found': 'The panel slides aside. There is a room behind it.',
	'block.projecthero.rig_vault_seal': 'Specimen Vault Seal',
	'block.projecthero.rig_vault_seal.hint': 'Seals the Specimen Vaults behind Doctor Benthos\'s reactor. They open when he dies (or with no Benthos left nearby, at a touch). Each opens into a Tier 4 Hero Vault.',
	'block.projecthero.rig_vault_seal.locked': 'Sealed from the reactor. Doctor Benthos still lives.',
	'projecthero.abyssal_rig.door_open.0': 'Line A equalised. The pressure door hisses open.',
	'projecthero.abyssal_rig.door_open.1': 'Line B equalised. The reactor door hisses open.',
	'projecthero.abyssal_rig.implosion.warn': 'HULL STRESS! Get to a bulkhead!',
	'projecthero.abyssal_rig.benthos.bar2': 'Doctor Benthos (overpressure)',
	'projecthero.abyssal_rig.benthos.summon': 'Doctor Benthos: "Wake up, my children. Feeding time."',
	'projecthero.abyssal_rig.benthos.overpressure': 'Doctor Benthos: "You think the deep is cold? Let me show you PRESSURE!"',
	'projecthero.abyssal_rig.benthos.hooked': 'Harpooned! You are being reeled in.',
	'projecthero.abyssal_rig.cleared.title': 'Abyssal Rig Cleared',
	'projecthero.abyssal_rig.cleared.sub': 'Doctor Benthos has gone under',
	'projecthero.abyssal_rig.cleared.vaults': 'The Specimen Vaults unseal: %s Tier 4 Hero Vaults. Each player gets their own loot.',
	'projecthero.abyssal_rig.book.safety.p1': 'RIG SAFETY NOTICE\n\nThis deck is held at surface pressure. The labs beyond are not. Never open a pressure door by force.',
	'projecthero.abyssal_rig.book.safety.p2': 'To pass a door, equalise its line: read the gauge beside the door, then set every ballast valve on that line to the same number.',
	'projecthero.abyssal_rig.book.safety.p3': 'Line A has two valves, both on this deck. Line B (reactor) has three: the specimen hall, the labs and the flooded lower lab.\n\n-- Rig Operations',
	'projecthero.abyssal_rig.book.lineb.p1': 'MEMO: LINE B\n\nThe reactor door will not cycle until all three line B valves agree with its gauge. Yes, even the one in the flooded lab.',
	'projecthero.abyssal_rig.book.lineb.p2': 'The glass tube to the labs is groaning again. If the strain sensor trips, RUN for a bulkhead. Do not stop to look at the fish.',
	'projecthero.abyssal_rig.book.lineb.p3': 'The couplings down in the flooded lab are still live. Count the sparks before you swim.\n\n-- Chief Okoro',
	'projecthero.abyssal_rig.book.specimens.p1': 'SPECIMEN LOG\n\nNine subjects in stasis. Feeding by tube only. They sleep while the tanks hold.',
	'projecthero.abyssal_rig.book.specimens.p2': 'Anglers: slow, blinding lure, crushing jaws. Eels: fast, and they bite with a charge.',
	'projecthero.abyssal_rig.book.specimens.p3': 'Three tanks cracked in the last tremor. Their specimens are LOOSE. The Doctor says he can call them back. He only calls them to fight.',
	'projecthero.abyssal_rig.book.journal.p1': 'I was a marine biologist once. They laughed at me in the institute. The deep does not laugh.',
	'projecthero.abyssal_rig.book.journal.p2': 'Specimen Zero took to the serum. So, in time, did I. My skin is cold now. My eyes see in the dark.',
	'projecthero.abyssal_rig.book.journal.p3': 'The suit keeps me whole. Harpoon, sonar, torpedoes, the claw. When the hull pressure drops I feel it in my blood.',
	'projecthero.abyssal_rig.book.journal.p4': 'Nobody knows of this room. Nobody looks for a loose panel in the specimen hall. The reactor vaults keep the rest of my work, sealed for as long as I live.',
	'projecthero.abyssal_rig.book.labs.p1': 'LAB MEMO\n\nThe hatch down to the lower lab is open. The lab flooded months ago. Valve B3 is still down there.',
	'projecthero.abyssal_rig.book.labs.p2': 'Insulated suits only. Something down there bites.',
	'projecthero.jei.abyssal_rig': 'From the Abyssal Research Rig (Tier 4 dungeon on the deep-ocean floor).',
	'projecthero.guide.structures.abyssal_rig': 'Abyssal Research Rig (Tier 4)',
	'projecthero.guide.structures.abyssal_rig.body': 'A sunken villain sea-lab on the floor of deep oceans. A fallen oil-rig leg runs down from just under the surface to the airlock. Underwater dungeon: its vaults roll the deep-sea bonus. A Dungeon Locator can point at it. See Villain Hideouts.',
	'projecthero.guide.loot.abyssal_rig': 'Abyssal Research Rig',
	'projecthero.guide.loot.abyssal_rig.body': 'A Tier 4 underwater dungeon in deep oceans: pressure-door puzzles, electrified water, an imploding glass tube and Doctor Benthos in his dive mech. Two Tier 4 Hero Vaults with the deep-sea bonus, a Tier 3 vault in a secret lab, and Benthos always drops his Abyssal Harpoon.',
	'projecthero.guide.hideouts.abyssal_rig': 'The Abyssal Research Rig (Tier 4)',
	'projecthero.guide.hideouts.abyssal_rig.body': 'A collapsed villain sea-lab on the deep-ocean floor. Swim down the fallen rig leg and up through the moon pool into the dry airlock. Bring water breathing or a lot of air. A Dungeon Locator can point to it. Allow 10-15 minutes.',
	'projecthero.guide.hideouts.abyssal_rig.layout': 'The way in',
	'projecthero.guide.hideouts.abyssal_rig.layout.body': 'The airlock deck (pressure door A), a corridor to the junction (pressure door B to the reactor), the specimen hall with nine stasis tanks, a glass tube to the labs, the flooded lower lab through a hatch, and the reactor room at the back.',
	'projecthero.guide.hideouts.abyssal_rig.doors': 'Pressure doors',
	'projecthero.guide.hideouts.abyssal_rig.doors.body': 'Each door has a gauge beside it showing a number from 1 to 3. Set every Ballast Valve on that line to the same number (right-click turns a valve a notch). Line A: two valves in the airlock. Line B: one in the specimen hall, one in the labs, one in the flooded lab.',
	'projecthero.guide.hideouts.abyssal_rig.traps': 'Traps',
	'projecthero.guide.hideouts.abyssal_rig.traps.body': 'The glass tube implodes about 2 seconds after you step in: the bulkheads slam and the tube floods (7 damage and Slowness to anyone inside). Sprint through. In the flooded lab, Shock Emitters electrify the water within 5 blocks for 1.5 seconds out of every 6 (4 a jolt). Time them or smash them.',
	'projecthero.guide.hideouts.abyssal_rig.foes': 'The crew',
	'projecthero.guide.hideouts.abyssal_rig.foes.body': 'Mercenary divers with knives and harpoon guns, led by a tougher dive chief. Mutated specimens sleep in the intact tanks and wake when you hit them; three broken tanks mean three are already loose. Anglers slow you, eels bite with a shock.',
	'projecthero.guide.hideouts.abyssal_rig.benthos': 'Doctor Benthos',
	'projecthero.guide.hideouts.abyssal_rig.benthos.body': '1100 health in a heavy dive mech. Harpoon: hooks you from 24 blocks and reels you into his claw (break line of sight while he aims). Sonar Pulse: a ring that hits everyone within 14 for 7, with Darkness; the reactor pillars block it. Torpedo Volley: homing torpedoes, faster in water. Summon: breaks the specimen pods and wakes up to six mutants. At half health he goes into Overpressure: faster, a double sonar ring, six torpedoes. He switches targets to whoever hurts him most.',
	'projecthero.guide.hideouts.abyssal_rig.clearing': 'Clearing it',
	'projecthero.guide.hideouts.abyssal_rig.clearing.body': 'When Benthos dies the two Specimen Vaults in the reactor\'s back wall unseal into Tier 4 Hero Vaults, each with the deep-sea bonus. A loose panel in the specimen hall hides his secret lab: his journal, Specimen Zero and a Tier 3 vault.',
	'projecthero.guide.hideouts.abyssal_rig.artifact': 'The Abyssal Harpoon (Legendary, always from Benthos): fire it to reel a mob to you or haul yourself to a wall. Recharges in 3 s, twice as fast in water.',
};

let raw = fs.readFileSync(FILE, 'utf8');
const nl = raw.includes('\r\n') ? '\r\n' : '\n';
let lines = raw.split(nl);
const esc = s => JSON.stringify(s);
const fresh = [];
let replaced = 0;
for (const [k, v] of Object.entries(K)) {
	const prefix = '  ' + esc(k) + ':';
	const i = lines.findIndex(l => l.startsWith(prefix));
	if (i >= 0) {
		const comma = lines[i].trimEnd().endsWith(',');
		lines[i] = prefix + ' ' + esc(v) + (comma ? ',' : '');
		replaced++;
	} else fresh.push('  ' + esc(k) + ': ' + esc(v) + ',');
}
const anchor = lines.findIndex(l => l.startsWith('  "projecthero.jei.temple":'));
if (anchor < 0) throw new Error('anchor key missing');
if (!lines[anchor].trimEnd().endsWith(',')) lines[anchor] += ',';
lines.splice(anchor + 1, 0, ...fresh);
const out = lines.join(nl);
JSON.parse(out);
fs.writeFileSync(FILE, out);
console.log(`en_us: ${fresh.length} added, ${replaced} replaced`);
