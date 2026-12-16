// Adds the Kree Warship's en_us.json keys one by one (only keys that aren't there yet), just before the closing brace.
// Usage (repo root): node scratchpad/v0187/kree_lang.js
const fs = require('fs');
const path = require('path');
const P = path.resolve(__dirname, '../../src/main/resources/assets/projecthero/lang/en_us.json');
const K = {
	'structure.projecthero.kree_warship': 'Kree Warship',
	'block.projecthero.kree_hull': 'Kree Hull Plating',
	'block.projecthero.kree_panel': 'Kree Light Panel',
	'block.projecthero.kree_deck': 'Kree Deck Grating',
	'block.projecthero.kree_loose_panel': 'Loose Kree Panel',
	'block.projecthero.kree_loose_panel.hint': 'A hull panel knocked loose in the crash, its seam out of line. Easy to break. Something might be behind it.',
	'block.projecthero.kree_energy_shield': 'Kree Energy Shield',
	'block.projecthero.kree_energy_shield.hint': 'A wall of hard light across a Kree Warship door. It can\'t be broken: knock out the shield generators feeding it, or power its console.',
	'block.projecthero.kree_energy_shield.armoury': 'The armoury shield. Two shield generators feed it, one on each side of the hangar.',
	'block.projecthero.kree_energy_shield.engine': 'The engine room shield. Its console is dead: it needs a Kree Power Cell.',
	'block.projecthero.kree_energy_shield.bridge': 'The bridge shield. Three shield generators in the engine room feed it.',
	'block.projecthero.kree_energy_shield.vault': 'The strongroom shield. Only the Commander\'s death drops it.',
	'block.projecthero.kree_shield_generator': 'Kree Shield Generator',
	'block.projecthero.kree_shield_generator.hint': 'Feeds an energy shield door. Mine it, or hit it three times with arrows, bolts or other shots. When the last generator of a door goes, the door drops.',
	'block.projecthero.kree_power_console': 'Kree Power Console',
	'block.projecthero.kree_power_console.hint': 'A dead door console. Use a Kree Power Cell on it to bring it online and drop the doors it controls.',
	'block.projecthero.kree_power_console.online': 'Console online. The shield drops.',
	'block.projecthero.kree_power_console.dead': 'The console is dead. It needs a Kree Power Cell.',
	'block.projecthero.kree_plasma_turret': 'Kree Plasma Turret',
	'block.projecthero.kree_plasma_turret.hint': 'Locks on to a player in its sight within 14 blocks, charges for a moment and fires a plasma bolt. Break line of sight when it hums, or mine it.',
	'block.projecthero.kree_reactor_vent': 'Kree Reactor Vent',
	'block.projecthero.kree_reactor_vent.hint': 'Vents burning plasma in a cycle: it glows orange as a warning, then a jet of fire shoots up for a second and a half. Neighbouring vents take turns.',
	'block.projecthero.kree_gravity_emitter': 'Kree Gravity Emitter',
	'block.projecthero.kree_gravity_emitter.hint': 'Broken gravity: anyone standing in the column above it floats slowly upward. Step out of the column to drop gently back down.',
	'block.projecthero.kree_vault_seal': 'Kree Strongroom Seal',
	'block.projecthero.kree_vault_seal.hint': 'Opens into a Tier 4 Dungeon Vault when the ship\'s Commander falls.',
	'block.projecthero.kree_vault_seal.locked': 'Sealed. The Commander still lives.',
	'item.projecthero.kree_power_cell': 'Kree Power Cell',
	'item.projecthero.kree_power_cell.hint': 'A charged Kree energy cell. Use it on a dead Kree Power Console to bring it online.',
	'item.projecthero.kree_rifle': 'Kree Energy Rifle',
	'item.projecthero.kree_rifle.hint': 'A Kree soldier\'s rifle. Without the soldier\'s training it\'s just a trophy.',
	'item.projecthero.starforce_hammer': 'Starforce Warhammer',
	'item.projecthero.starforce_hammer.hint': 'Commander Kal-Vorr\'s energy hammer. A heavy netherite-grade weapon.',
	'item.projecthero.starforce_hammer.slam': 'Right-click: Starforce Slam, %s damage to everything around you and knocks them back (%ss cooldown).',
	'entity.projecthero.kree_soldier': 'Kree Soldier',
	'entity.projecthero.kree_commander': 'Commander Kal-Vorr',
	'projecthero.kree.generators_left': 'Shield generator down. %s left for this door.',
	'projecthero.kree.shield_down.armoury': 'The armoury shield fails!',
	'projecthero.kree.shield_down.engine': 'The engine room shield fails!',
	'projecthero.kree.shield_down.bridge': 'The bridge shield fails!',
	'projecthero.kree.shield_down.vault': 'The strongroom shield fails!',
	'projecthero.kree.commander.awake': 'Commander Kal-Vorr: "Intruders on my bridge. Starforce, to me!"',
	'projecthero.kree.commander.surge': 'Commander Kal-Vorr: "Enough! Feel the might of the Kree!"',
	'projecthero.kree.commander.surge_bar': 'Commander Kal-Vorr: Starforce Surge',
	'projecthero.kree.cleared.title': 'Warship Taken',
	'projecthero.kree.cleared.sub': 'Commander Kal-Vorr has fallen',
	'projecthero.kree.cleared.chat': 'The Kree Warship is yours. The strongroom behind the bridge is open.',
	'projecthero.kree.cleared.vaults': '%s Dungeon Vaults unsealed.',
	'projecthero.kree.book.log.p1': 'FLIGHT LOG, KREE WARSHIP\n\nWe came through the rift chasing the Skrull fleet. Something here pulled us down. The engines cannot hold against it.',
	'projecthero.kree.book.log.p2': 'We struck the islands at full burn. The hull is torn open and the gravity plating fails in the aft decks.\n\nThe Commander has sealed the bridge.',
	'projecthero.kree.book.log.p3': 'The engine room shield answers only to its console, and the console is dead. The last charged cells were stowed above the gravity shaft.',
	'projecthero.kree.book.log.p4': 'Commander Kal-Vorr will not abandon ship. He says the Empire will come for us.\n\nNo one has come.',
	'projecthero.kree.book.engineer.p1': 'ENGINEER\'S NOTES\n\nBridge shield: three generators in the engine room. Do not let anyone near them.\n\nReactor vents cycle. Wait for the glow to fade.',
	'projecthero.kree.book.engineer.p2': 'Gravity is broken in the shaft. Ride the field up to the cell locker, step onto the ledge, take a cell, drop back down.\n\nA cell brings the engine console online.',
	'projecthero.kree.book.prisoner.p1': 'They locked me in the brig before the crash. The panel in the back wall of my cell is loose.\n\nI hid what I took from the quartermaster behind it.',
	'projecthero.kree.book.prisoner.p2': 'If you read this, look for the panel whose seam doesn\'t line up.\n\nTake it all. They owe me that.',
	'projecthero.jei.kree_warship': 'From the Kree Warship (Tier 4 dungeon, crashed on the End\'s outer islands).',
	'projecthero.guide.structures.kree_warship': 'Kree Warship (Tier 4)',
	'projecthero.guide.structures.kree_warship.body': 'A huge Kree warship crashed nose-first into the End\'s outer islands, half buried in end stone with its hull torn open. A Dungeon Locator can point at it. See Villain Hideouts.',
	'projecthero.guide.loot.dungeon.kree_warship': 'Kree Warship: a crashed Tier 4 dungeon on the End\'s outer islands. Energy-shield doors, plasma turrets, Kree soldiers and Commander Kal-Vorr on the bridge. He always drops the Starforce Warhammer, and his strongroom holds three Dungeon Vaults.',
	'projecthero.guide.hideouts.kree': 'The Kree Warship (Tier 4)',
	'projecthero.guide.hideouts.kree.body': 'A crashed alien warship on the End\'s outer islands, half buried in end stone. Climb in through the torn hull. A Dungeon Locator can point to it. Allow 10-15 minutes.',
	'projecthero.guide.hideouts.kree.decks': 'The decks',
	'projecthero.guide.hideouts.kree.decks.body': 'The Hangar (the hull breach), the Armoury (the gravity shaft in its east corner), a corridor to the Engine Core, the brig below the engine core, the Bridge, and the Strongroom behind the bridge. Lecterns along the way explain each door.',
	'projecthero.guide.hideouts.kree.shields': 'Energy-shield doors',
	'projecthero.guide.hideouts.kree.shields.body': 'The doors are walls of hard light and can\'t be broken. Armoury: two shield generators in the hangar. Engine Core: a dead console by the far door of the armoury; ride the gravity shaft in the armoury up to the cell locker for a Kree Power Cell. Bridge: three generators among the engine vents. Mine a generator or shoot it three times.',
	'projecthero.guide.hideouts.kree.traps': 'Traps',
	'projecthero.guide.hideouts.kree.traps.body': 'Plasma Turrets lock on, hum and fire: break their line of sight or mine them. Reactor Vents glow orange, then blast fire upward; neighbours take turns. Gravity Emitters float you upward; step out of the column to come down.',
	'projecthero.guide.hideouts.kree.crew': 'The crew',
	'projecthero.guide.hideouts.kree.crew.body': 'Kree Riflemen keep their distance and fire two-shot bursts. Shield Troopers block every shot from the front and most of a melee hit: flank them. Their own turrets and bolts never hit them.',
	'projecthero.guide.hideouts.kree.commander': 'Commander Kal-Vorr',
	'projecthero.guide.hideouts.kree.commander.body': 'He switches targets as threat shifts. Hammer Smash (step back when he raises it), Nega-Beam (a sweeping beam: get behind cover or out-turn it; it can clash), Orbital Strike (green markers: leave them), and Call the Guard (more soldiers). At half health he unleashes a Starforce Surge and hits harder and faster.',
	'projecthero.guide.hideouts.kree.secret': 'The brig',
	'projecthero.guide.hideouts.kree.secret.body': 'Stairs on the engine core\'s west side lead down to the brig. A prisoner\'s note in the last cell hints at a loose panel in its back wall. Break it to find a hidden stash.',
	'projecthero.guide.hideouts.kree.clearing': 'Clearing it',
	'projecthero.guide.hideouts.kree.clearing.body': 'Kal-Vorr\'s death clears the ship and drops the strongroom shield: three Tier 4 Dungeon Vaults (everyone gets their own roll). He always drops the Starforce Warhammer, a heavy hammer whose right-click slam hits everything around you.',
};
let raw = fs.readFileSync(P, 'utf8');
const have = JSON.parse(raw);
const eol = raw.includes('\r\n') ? '\r\n' : '\n';
const add = Object.entries(K).filter(([k]) => !(k in have));
if (add.length) {
	const end = raw.lastIndexOf('}');
	let head = raw.slice(0, end).replace(/\s*$/, '');
	head += ',' + eol + add.map(([k, v]) => '  ' + JSON.stringify(k) + ': ' + JSON.stringify(v)).join(',' + eol) + eol;
	raw = head + '}' + eol;
	JSON.parse(raw);
	fs.writeFileSync(P, raw);
}
console.log(`added ${add.length} of ${Object.keys(K).length} keys`);
