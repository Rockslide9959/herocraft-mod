// v0.17.7 Cyborg revamp: en_us.json keys, merged key by key (existing keys are rewritten in place, new keys inserted after
// an anchor). Safe to re-run. node scratchpad/v0177/cyborg_revamp_lang.js
'use strict';
const fs = require('fs');
const path = require('path');
const file = path.resolve(__dirname, '../../src/main/resources/assets/projecthero/lang/en_us.json');
// work on LF text (the checkout may be CRLF), write it back the way it was
const raw = fs.readFileSync(file, 'utf8');
const crlf = raw.includes('\r\n');
let text = raw.replace(/\r\n/g, '\n');
const nl = '\n';

const set = {
	// ---- the moves
	'projecthero.cyborg.ability.sonic_cannon.desc': 'Tap R for a quick blast from the arm blaster (8 damage, 3 Power Core). Hold to charge (up to 1.5s) and let go for the charged beam: up to 20 damage, wider, more knockback, 40 blocks, 5 Power Core. It can lock into a beam clash.',
	'projecthero.cyborg.ability.piston_slam': 'Piston Slam',
	'projecthero.cyborg.ability.piston_slam.desc': 'Both fists come down on pistons: a shockwave ring spreads over the ground 5 blocks round you, 18 damage and a throw to everything it passes. 10 Power Core, 8s cooldown.',
	'projecthero.cyborg.ability.arm_laser': 'Arm Laser',
	'projecthero.cyborg.ability.arm_laser.desc': 'Hold Z: a red cutting laser from your forearm, 24 blocks. It burns whatever it touches (2 damage every 0.2s and sets it alight). 6 Power Core a second, up to 5s, 3s cooldown. It can lock into a beam clash.',
	'projecthero.cyborg.ability.missile_barrage.desc': 'Shift+Z: a launcher pops up on your shoulder and fires 8 homing micro-missiles at the creatures in front of you, 5 damage each in a small blast (no block damage). 10 Power Core, 8s cooldown.',
	'projecthero.cyborg.ability.full_arsenal': 'Full Arsenal',
	'projecthero.cyborg.ability.full_arsenal.desc': 'The ultimate: needs a full Power Core, and drains it. For 8s every weapon deploys (both arm cannons, both shoulder launchers), you deal 50% more damage and missiles fire on their own at hostile mobs near you. Then it all ends in a huge sonic nova round you (up to 30 damage, 10 blocks). 60s cooldown.',
	'projecthero.cyborg.ability.tool_wheel': 'Tool Wheel',
	'projecthero.cyborg.ability.tool_wheel.desc': 'V uses the arm tool you have equipped. Hold Shift and hold V to open the Tool Wheel and pick one (a quick Shift+V steps to the next). Your forearm re-forms into it.',
	'projecthero.cyborg.ability.arm_drill': 'Arm Drill',
	'projecthero.cyborg.ability.arm_drill.desc': 'V puts it out (V again puts it away): your hand closes into a spinning drill, and you dig like a netherite pickaxe and shovel, with their drops.',
	'projecthero.cyborg.ability.arm_saw': 'Arm Saw',
	'projecthero.cyborg.ability.arm_saw.desc': 'V puts it out (V again puts it away): a buzzsaw on your forearm. You chop like a netherite axe (and cut leaves), deal +10 melee damage, and every hit knocks a raised shield aside.',
	'projecthero.cyborg.ability.welding_torch': 'Welding Torch',
	'projecthero.cyborg.ability.welding_torch.desc': 'V puts it out (V again puts it away). It mends the item in your hand (then your most worn armour) by 8 durability a second, cooks the food in your other hand, and lights fires when you use it on a block with an empty hand. 2 Power Core a second while it is working.',
	'projecthero.cyborg.ability.medical_arm': 'Medical Arm',
	'projecthero.cyborg.ability.medical_arm.desc': 'V puts it out (V again puts it away). It heals the hurt player you look at within 8 blocks, or yourself, 2 health a second. 5 Power Core a second while it is healing.',
	'projecthero.cyborg.ability.scan.desc': 'A tool: V runs the Scan. For 10s, creatures within 32 blocks glow cyan and ores show through walls (only you see them), and the creature you aim at shows its health and armour. 15s cooldown.',
	'projecthero.cyborg.ability.circuit_link.desc': 'A tool: reach into the redstone you aim at with V, up to 32 blocks away. Levers flip, buttons press, doors, trapdoors and gates (iron too) open or shut, bells ring. Anything else gets full redstone power: pistons push, dispensers fire, lamps light, TNT primes, rails and dust carry it on. Tap for a 1.5s pulse, hold V to keep it powered (1 Power Core a second). 2 Power Core.',
	'projecthero.cyborg.ability.boom_tube.desc': 'A tool: V opens the Boom Tube menu, like the Bifrost: type coordinates in this world, or save up to 3 waypoints and travel to them from any dimension. A real Boom Tube then tears open in front of you with a BOOM and stays open for 10 seconds: walk through it (your squad, or anything else, can follow you in; only players cross between worlds). Its far end opens where you come out. 10 Power Core, 60s cooldown.',
	'projecthero.cyborg.ability.self_repair.desc': 'Passive: out of combat for 5s you repair yourself, half a heart a second, or 1.5 health a second with the Power Core at 75 or more.',
	// ---- messages and the HUD
	'message.projecthero.cyborg.tool_equipped': '%s ready',
	'message.projecthero.cyborg.arsenal_needs_full': 'Full Arsenal needs a full Power Core (%s/100)',
	'message.projecthero.cyborg.arsenal_on': 'FULL ARSENAL',
	'hud.projecthero.cyborg.tool': 'Tool: %s',
	'hud.projecthero.cyborg.tool_out': 'Tool: %s (out)',
	'hud.projecthero.cyborg.arsenal': 'Arsenal',
	'screen.projecthero.cyborg.tool_wheel': 'Tool Wheel',
	'screen.projecthero.cyborg.tool_wheel.keep': 'keep',
	'screen.projecthero.cyborg.tool_wheel.current': 'equipped',
	'screen.projecthero.cyborg.tool_wheel.pick': 'equip',
	'screen.projecthero.cyborg.tool_wheel.cooling': 'Still cooling down',
	'screen.projecthero.cyborg.tool_wheel.hint': 'Point and let go of V (or click) - centre keeps it - Esc cancels',
	// ---- the crude Mother Box
	'item.projecthero.crude_mother_box': 'Crude Mother Box',
	'item.projecthero.crude_mother_box.hint': 'A crude, unstable copy of a Mother Box. Use it to become Cyborg.',
	'item.projecthero.crude_mother_box.warning': 'It will blow up in your hands.',
	'entity.projecthero.crude_mother_box': 'Crude Mother Box',
	'message.projecthero.crude_mother_box.already': 'You are already Cyborg.',
	'message.projecthero.crude_mother_box.title': 'IT BLEW UP',
	'message.projecthero.crude_mother_box.subtitle': 'The Mother Box is still alive...',
	'message.projecthero.crude_mother_box.rebuilt': 'The Mother Box has rebuilt you',
	'projecthero.jei.crude_mother_box': 'A crude, unstable Mother Box anyone can build. Use it at any health: it blows up in your hands and leaves you broken on the ground. About 10 seconds later it shoots energy tendrils out to you, drags itself over and builds a cybernetic body onto you, piece by piece. Then you are Cyborg (it replaces any other Primary power).',
	// ---- the Guidebook
	'projecthero.guide.cyborg.origin.body': 'Craft a Crude Mother Box (4 iron blocks, 4 redstone blocks and a diamond block) and use it, at any health. It blows up in your hands: a big blast that breaks nothing and hurts no one, but leaves you broken on the ground -- no legs, half your arms -- crawling, unable to fight or use anything, your sight dark and pulsing with your heartbeat. The box lands nearby, whirring and sparking faster and faster. About 10 seconds later it shoots energy tendrils out to wherever you crawled, drags itself to you and builds a Cyborg body onto you: legs, then arms, then the chest plates, the head plate and the eye last. Then you are Cyborg. Logging out, changing dimension or dying never leaves you stuck: the box finds you again. The rare Mother Box (the Apokolips Invasion reward, or crafted from an Omega Core and Omega Shards) still works too, used on 4 hearts or less. Either replaces any other Primary power.',
	'projecthero.guide.cyborg.core.body': 'The Power Core (0-100) sits where your food bar was: blue cells that charge 2 a second, 6 next to a block of redstone, and not at all in water. A lightning strike fills it (and does no harm). When it is full the rim pulses gold: Full Arsenal is ready.',
	'projecthero.guide.cyborg.passives.body': 'You never eat: no hunger drain at all, and no healing from food. Instead you repair yourself out of combat (faster with a high Power Core). Diamond-level armour with nothing worn (20 armour, 8 toughness) and +9 melee damage. No fall damage, no drowning. Jet Flight: double-tap jump in the air to build a jetpack and fly; land or double-tap again to stop.',
	'projecthero.guide.cyborg.tools': 'The Tool Wheel (V)',
	'projecthero.guide.cyborg.tools.body': 'V uses the arm tool you have equipped; Shift + hold V opens the Tool Wheel to pick another (a quick Shift+V steps to the next). Your forearm re-forms into each one. The Arm Drill, Arm Saw, Welding Torch and Medical Arm are put out and away with V; the Scanner, Circuit Link and Boom Tube are used on the press.',
	'projecthero.guide.cyborg.ultimate': 'Full Arsenal (Shift+C)',
	'projecthero.guide.cyborg.ultimate.body': 'With a full Power Core, Shift+C deploys everything at once for 8 seconds: both arm cannons, both shoulder launchers, +50% damage and missiles that fire on their own at hostile mobs nearby, then a huge sonic nova. It drains the core.',
	// ---- v0.17.7 follow-ups (user): two-way Boom Tubes, flight speeds and the Flight Boost
	'hud.projecthero.cyborg.boost': 'BOOST',
	'projecthero.cyborg.ability.hover.desc': 'Double-tap jump in the air: the jetpack builds on your back and you fly on energy jets from it, your boots and your palms. 10 blocks a second, 30 sprinting. Double-tap Left Ctrl while sprint-flying for the Flight Boost: 50 blocks a second until you stop sprint-flying. Land or double-tap jump again to stop. 4 Power Core a second.',
	'projecthero.cyborg.ability.boom_tube.desc': 'A tool: V opens the Boom Tube menu, like the Bifrost: type coordinates in this world, or save up to 3 waypoints and travel to them from any dimension. A real Boom Tube then tears open in front of you with a BOOM. It works both ways: walk into either end to come out of the other (only players cross between worlds; your squad, mobs and items can follow you within a world). Both ends stay open 10 seconds, and every crossing keeps them open 30 more, so you can come back. 10 Power Core, 60s cooldown.',
	'projecthero.guide.cyborg.passives.body': 'You never eat: no hunger drain at all, and no healing from food. Instead you repair yourself out of combat (faster with a high Power Core). Diamond-level armour with nothing worn (20 armour, 8 toughness) and +9 melee damage. No fall damage, no drowning. Jet Flight: double-tap jump in the air to build a jetpack and fly, 10 blocks a second, 30 sprinting; double-tap Left Ctrl while sprint-flying for the Flight Boost (50). Land or double-tap jump again to stop.',
	// ---- v0.17.7 follow-ups 2 (user): the Mk II visor HUD, the Arm Laser at the Mk VI wrist lasers' damage
	'hud.projecthero.cyborg.core_row': 'Power Core',
	'hud.projecthero.cyborg.health_row': 'Health',
	'hud.projecthero.cyborg.arsenal_ready': 'FULL ARSENAL READY',
	'hud.projecthero.cyborg.scan_pill': 'SCAN',
	'projecthero.cyborg.ability.arm_laser.desc': 'Hold Z: a red cutting laser from your forearm, 24 blocks. It burns whatever it touches: 6 damage every 0.25s, the same as the Iron Man Mark VI\x27s Wrist Lasers, and sets it alight. 6 Power Core a second, up to 5s, 3s cooldown. It can lock into a beam clash.',
	'projecthero.cyborg.ability.sonic_cannon.desc': 'Tap R for a quick blast from the arm blaster (8 damage, 3 Power Core). Hold to charge (up to 1.5s, with a rising hum) and let go for the charged beam: up to 20 damage, wider, more knockback, 40 blocks, 5 Power Core. It can lock into a beam clash.',
	// ---- v0.17.7 follow-ups 3 (user): no Power Core by the food bar (it is in the visor HUD); the food bar is hidden
	'projecthero.guide.cyborg.core.body': 'The Power Core (0-100) is the top bar of your visor HUD, top left: it charges 2 a second, 6 next to a block of redstone, and not at all in water. A lightning strike fills it (and does no harm). When it is full it turns gold and FULL ARSENAL READY shows. You never eat, so you have no food bar.',
};
// where new keys go: after the last existing key of their group
const anchors = [
	[/^projecthero\.cyborg\.ability\./, 'projecthero.cyborg.ability.self_repair.desc'],
	[/^(message|hud)\.projecthero\.cyborg\./, 'hud.projecthero.cyborg.title'],
	[/^screen\.projecthero\.cyborg\./, 'hud.projecthero.cyborg.title'],
	[/crude_mother_box/, 'item.projecthero.mother_box.anchor'],
	[/^projecthero\.guide\.cyborg\./, 'projecthero.guide.cyborg.passives.body'],
];
const esc = v => JSON.stringify(v);
const lineRe = k => new RegExp('^(\\s*)' + k.replace(/[.*+?^${}()|[\]\\]/g, '\\$&') + '": .*?(,?)\\r?$', 'm');
let changed = 0, added = 0;
const lastAdded = {};
for (const [k, v] of Object.entries(set)) {
	const re = new RegExp('^(\\s*)"' + k.replace(/[.*+?^${}()|[\]\\]/g, '\\$&') + '": (".*?")(,?)(\\r?)$', 'm');
	const m = text.match(re);
	if (m) {
		const rep = m[1] + '"' + k + '": ' + esc(v) + m[3] + m[4];
		if (rep !== m[0]) { text = text.replace(m[0], rep); changed++; }
		continue;
	}
	const anchor = (anchors.find(([r]) => r.test(k)) || [null, 'hud.projecthero.cyborg.title'])[1];
	const after = lastAdded[anchor] || anchor;
	const am = text.match(new RegExp('^(\\s*)"' + after.replace(/[.*+?^${}()|[\]\\]/g, '\\$&') + '": (".*?"),(\\r?)$', 'm'));
	if (!am) throw new Error('anchor not found: ' + after);
	text = text.replace(am[0], am[0] + nl + am[1] + '"' + k + '": ' + esc(v) + ',');
	lastAdded[anchor] = k;
	added++;
}
JSON.parse(text);
fs.writeFileSync(file, crlf ? text.replace(/\n/g, '\r\n') : text);
console.log('en_us.json: ' + changed + ' changed, ' + added + ' added');
