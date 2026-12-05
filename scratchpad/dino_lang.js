// v0.18.2 Dino Charge: merges the Dino Charge lang keys into en_us.json key by key (existing keys are replaced in place,
// new ones appended before the closing brace; line endings kept).
'use strict';
const fs = require('fs');
const path = require('path');
const FILE = path.join(__dirname, '..', 'src', 'main', 'resources', 'assets', 'projecthero', 'lang', 'en_us.json');

const R = {
	red: { id: 'red_energem', hero: 'Red Ranger', name: 'Tyler', dino: 'T-Rex' },
	black: { id: 'black_energem', hero: 'Black Ranger', name: 'Chase', dino: 'Para' },
	blue: { id: 'blue_energem', hero: 'Blue Ranger', name: 'Koda', dino: 'Stego' },
	green: { id: 'green_energem', hero: 'Green Ranger', name: 'Riley', dino: 'Raptor' },
	pink: { id: 'pink_energem', hero: 'Pink Ranger', name: 'Shelby', dino: 'Tricera' },
};
const K = {};
for (const [c, r] of Object.entries(R)) {
	const C = c[0].toUpperCase() + c.slice(1);
	K[`item.projecthero.${c}_energem`] = `${C} Energem`;
	K[`projecthero.hero_tier.${c}_ranger`] = r.hero;
	K[`entity.projecthero.kwami.${r.id}`] = 'Dino Com';
	K[`projecthero.calling.kwami.${r.id}`] = `${C} Energem`;
	K[`message.projecthero.miraculous.tired.${r.id}`] = 'Dino Charger spent. It recharges in 90 seconds.';
	K[`hud.projecthero.miraculous.hungry.${r.id}`] = 'Dino Charger recharging';
	K[`message.projecthero.miraculous.intro.${r.id}.1`] = `The ${C} Energem has bonded with you. You are the ${r.hero}!`;
	K[`message.projecthero.miraculous.intro.${r.id}.2`] = `Say "Dino Charger, ready! Energize!" in chat to morph (just "Energize!" works too).`;
	K[`message.projecthero.miraculous.intro.${r.id}.3`] = `"Power down!" changes you back. After every power-down your Dino Charger needs 90 seconds to recharge.`;
	const chat = {
		countdown: ['Morph energy running low. Finish it!', 'The Energem is nearly drained. Make it count!'],
		danger: ['Dino Com picking up hostiles nearby.', 'Heads up, Ranger. Trouble incoming.'],
		hurt: ['Suit integrity dropping! Watch yourself.', 'You took a hit. Regroup!'],
		victory: ['Threat cleared. Nice work, Ranger.', 'Another win for the team!'],
		idle: ['Dino Com online. All quiet.', `The ${C} Energem hums softly.`, 'Keep your Charger ready. Sledge never rests.'],
	};
	for (const [ev, lines] of Object.entries(chat)) lines.forEach((l, i) => { K[`message.projecthero.kwami_chat.${r.id}.${ev}.${i + 1}`] = l; });
	K[`projecthero.guide.dino_charge.controls.${c}_ranger`] = `${r.hero} controls (${r.dino} Energem)`;
}

// ---- moves: [id, name, description]
const MOVES = [
	['dino_saber_combo', 'Dino Saber Combo', 'Three Dino Saber slashes in front of you: 12, 12, then 14 with a shove.'],
	['dino_morpher_blast', 'Morpher Blast', 'Three quick energy shots from the Dino Morpher, 11 each, up to 40 blocks.'],
	['dino_super_charge', 'Dino Super Charge', 'Once a morph: 45 seconds of +25% damage, cooldowns x0.7 and a gold glow. Starts the 3-minute countdown.'],
	['red_smasher_punch', 'T-Smasher Punch', 'Dash 3 blocks and punch with the T-Smasher for 14, knocking hard.'],
	['red_smasher_chomp', 'Smasher Chomp', 'The jaws bite the creature in front of you three times (11 each), then throw it. Bosses are not thrown.'],
	['red_trex_charge', 'T-Rex Charge', 'Charge 10 blocks, hitting everything in the way for 12.'],
	['red_roar_leap', 'Roar Leap', 'Leap about 8 blocks up. Landing hits everything within 3 for 12.'],
	['red_trex_roar', 'T-Rex Roar', 'A roar in an 8-block cone: 11 damage, Weakness and Slowness for 4 seconds.'],
	['red_zord_stampede', 'Zord Strike: T-Rex Stampede', 'A glowing T-Rex Zord charges 24 blocks through everything for 28. Once a morph; starts the countdown.'],
	['red_leaders_call', "Leader's Call", 'You and squadmates within 24 blocks get Strength I and Speed I for 10 seconds.'],
	['red_spike_throw', 'Dino Spike Throw', 'Throw the Dino Spike 16 blocks and back. It pierces up to 3 creatures for 14.'],
	['red_flame_fist', 'Flame Fist', 'For 6 seconds your hits set targets on fire and do 3 more damage.'],
	['black_chopper_cleave', 'Para Chopper Cleave', 'A wide axe swing in front of you for 14.'],
	['black_chopper_boomerang', 'Chopper Boomerang', 'Throw the Para Chopper out and back: 12 going out and 12 coming back.'],
	['black_skate_dash', 'Skate Dash', 'Skate 8 blocks fast, bumping creatures for 8. Two charges.'],
	['black_board_glide', 'Board Glide', 'Ride the board through the air for 4 seconds without falling.'],
	['black_sonic_call', 'Sonic Call', 'A sonic blast in a 12-block cone: 11 damage and strong knockback.'],
	['black_zord_echo', 'Zord Strike: Para Echo', 'The Para Zord sends a sonic wave 28 blocks: 28 damage, Slowness and Nausea. Once a morph; starts the countdown.'],
	['black_stealth_charger', 'Stealth Charger', 'Turn invisible for 6 seconds. Mobs lose track of you and your first hit does +50%.'],
	['black_echo_hit', 'Echo Hit', 'Strike for 11; the echo hits the same target for 5 a second later.'],
	['black_decoy_horn', 'Decoy Horn', 'Mobs within 12 blocks of the spot you look at are drawn to it for 6 seconds. Not bosses.'],
	['blue_shield_bash', 'Stego Shield Bash', 'Bash the front for 13 and stun for 1 second.'],
	['blue_shield_throw', 'Shield Throw', 'Throw the Stego Shield at the creature you look at. It bounces to 3 targets, 11 each.'],
	['blue_stego_roll', 'Stego Roll', 'Roll 10 blocks, hitting everything for 11.'],
	['blue_cave_climb', 'Cave Climb', 'Toggle: walk into any wall to climb it. Sneak to cling.'],
	['blue_stego_guard', 'Stego Guard', 'Hold for up to 6 seconds: melee from the front does 25% and projectiles from the front are blocked.'],
	['blue_zord_spikes', 'Zord Strike: Spike Storm', 'The Stego Zord rears up and rains spikes on everything within 8 blocks for 28. Once a morph; starts the countdown.'],
	['blue_plate_wall', 'Plate Wall', 'A 5-wide energy wall for 10 seconds. It pushes mobs back and stops projectiles.'],
	['blue_primal_stomp', 'Primal Stomp', 'Stomp the ground: 12 to everything within 4.'],
	['blue_boulder_hurl', 'Boulder Hurl', 'Throw a boulder where you look: 14 to the creature it hits, 6 to others within 3.'],
	['green_claw_flurry', 'Raptor Claw Flurry', 'Four fast claw slashes in front of you, 11 each.'],
	['green_claw_lunge', 'Claw Lunge', 'Lunge 16 blocks and stab the first creature in the way for 13.'],
	['green_raptor_sprint', 'Raptor Sprint', 'Toggle: Speed II and a higher step, so you run up blocks.'],
	['green_raptor_pounce', 'Raptor Pounce', 'Pounce up to 14 blocks where you look. Landing hits within 2.5 for 12.'],
	['green_afterimage_slash', 'Afterimage Slash', 'Dash 10 blocks in a flash, slashing everything you pass for 12.'],
	['green_zord_pack', 'Zord Strike: Pack Hunt', 'Three Raptor Zords (five in Super Charge) hunt for 8 seconds, up to 28 to each target. Once a morph; starts the countdown.'],
	['green_hunters_mark', "Hunter's Mark", 'Mark the creature you look at for 30 seconds: it glows and every Ranger does +20% to it.'],
	['green_fencers_parry', "Fencer's Parry", 'A half-second parry. Parry a hit and you take nothing and riposte for 15.'],
	['green_sidestep', 'Sidestep', 'Blink 5 blocks to the side and take no damage for 1 second.'],
	['pink_drill_thrust', 'Tricera Drill Thrust', 'Drill the creature in front of you for 14, ignoring half its armour.'],
	['pink_drill_uppercut', 'Drill Uppercut', 'An uppercut for 12 that launches creatures into the air.'],
	['pink_horn_charge', 'Horn Charge', 'Charge 10 blocks, hitting everything for 12 with big knockback.'],
	['pink_drill_dive', 'Drill Dive', 'Burrow for 2 seconds (unseen, untouchable, fast), then burst out hitting everything within 3 for 12.'],
	['pink_drill_whirl', 'Drill Whirl', 'Spin for 3 seconds: 5 damage to everything within 3 every half second.'],
	['pink_zord_rampage', 'Zord Strike: Tricera Rampage', 'The Tricera Zord charges 24 blocks through everything for 28 with huge knockback. Once a morph; starts the countdown.'],
	['pink_tunnel_bore', 'Tunnel Bore', 'Drill a 1x2 tunnel 8 blocks forward. The blocks drop.'],
	['pink_frill_guard', 'Frill Guard', 'The frill soaks up to 20 damage over the next 6 seconds.'],
	['pink_tremor', 'Tremor', 'Shake the ground: 11 damage and Slowness II to everything standing within 6.'],
];
for (const [id, name, desc] of MOVES) {
	K[`projecthero.miraculous.ability.${id}`] = name;
	K[`projecthero.miraculous.ability.${id}.desc`] = desc;
}

Object.assign(K, {
	'item.projecthero.energem.tooltip': 'Bonds you with the %s.',
	'item.projecthero.energem.tooltip_unbonded': 'Unbonded. Pass the Energem Trial at a Dino Charge Temple to bond one.',
	'item.projecthero.energem.tooltip_bonded': 'Bonded. It only answers its owner.',
	'block.projecthero.energem_altar': 'Energem Altar',
	'entity.projecthero.zord_strike': 'Zord Strike',
	'entity.projecthero.vivix': 'Vivix',
	'entity.projecthero.messenger': "Keeper's Messenger",
	'message.projecthero.dinocharge.recharging': 'Your Dino Charger is still recharging (%s s).',
	'message.projecthero.dinocharge.recharged': 'Dino Charger recharged. Ready to morph!',
	'message.projecthero.dinocharge.already': 'You already hold this Energem.',
	'message.projecthero.dinocharge.unbonded': 'This Energem has not chosen anyone. Pass its Trial at a Dino Charge Temple.',
	'message.projecthero.dinocharge.not_yours': 'This Energem is bonded to someone else.',
	'message.projecthero.dinocharge.cooldown': '%s: ready in %s s',
	'message.projecthero.dinocharge.super_used': 'Super Charge is spent for this morph.',
	'message.projecthero.dinocharge.zord_used': 'Your Zord Strike is spent for this morph.',
	'message.projecthero.dinocharge.super_on': 'Dino Super Charge!',
	'message.projecthero.dinocharge.leaders_call': "Leader's Call: %s Rangers powered up.",
	'message.projecthero.dinocharge.climb_on': 'Cave Climb on: walk into a wall to climb.',
	'message.projecthero.dinocharge.climb_off': 'Cave Climb off.',
	'message.projecthero.dinocharge.no_target': 'No target in sight.',
	'message.projecthero.dinocharge.trial.empty': 'The altar is empty. Its Energem has already chosen a Ranger.',
	'message.projecthero.dinocharge.trial.dark': "The Energem doesn't answer yet (%s s).",
	'message.projecthero.dinocharge.trial.already': 'You already carry an Energem.',
	'message.projecthero.dinocharge.trial.retry': 'The Energem needs time before you try again (%s s).',
	'message.projecthero.dinocharge.trial.busy': 'Someone else is taking this Trial.',
	'message.projecthero.dinocharge.trial.all_taken': 'Every Energem already has a Ranger.',
	'message.projecthero.dinocharge.trial.went_dark': 'The Energem goes dark. Come back in 5 minutes.',
	'message.projecthero.dinocharge.trial.quest_start': "The Energem answers! The Keeper's Messenger waits outside the temple. Protect them for 3 minutes.",
	'message.projecthero.dinocharge.trial.wave': 'Vivix wave %s: %s climbing out of the sand!',
	'message.projecthero.dinocharge.trial.wave_brute': 'Final wave %s: %s Vivix and a Vivix Brute!',
	'message.projecthero.dinocharge.trial.failed': 'The Energem Trial failed: %s You can try again in 2 minutes.',
	'message.projecthero.dinocharge.trial.messenger_died': 'the Messenger fell.',
	'message.projecthero.dinocharge.trial.you_fell': 'you fell.',
	'message.projecthero.dinocharge.trial.too_far': 'you left the Messenger behind.',
	'message.projecthero.dinocharge.trial.won': 'The Messenger hands you the Energem. You are the %s!',
	'event.projecthero.energem_trial.bar': 'Protect the Messenger: %s left (%s/%s health)',
	'screen.projecthero.resonance.title': 'Energem Resonance',
	'screen.projecthero.resonance.how': 'Press Space while the needle is in the light. 8 hits in a row win. Each hit narrows the light and speeds the needle up. From the 5th hit it can turn back.',
	'screen.projecthero.resonance.missed': 'Missed! The run starts over.',
	'screen.projecthero.resonance.status': 'Hits %s/%s   Tries left %s',
	'hud.projecthero.dinocharge.recharging': 'Dino Charger recharging: %s s',
	'hud.projecthero.dinocharge.super': 'Super Charge: %s s',
	'hud.projecthero.dinocharge.bond': 'Team Bond: %s Rangers (+%s%%)',
	'projecthero.guide.dino_charge': 'Dino Charge',
	'projecthero.guide.dino_charge.tier': 'Hero-Tier: the five Dino Charge Rangers',
	'projecthero.guide.dino_charge.body': 'Five Energems, five Rangers: Red (T-Rex), Black (Para), Blue (Stego), Green (Raptor) and Pink (Tricera). Each Energem bonds with one player, who morphs by saying the call in chat.',
	'projecthero.guide.dino_charge.team': 'The team',
	'projecthero.guide.dino_charge.team.body': 'Red is the leader (raw power, a team buff). Black skates and uses sound. Blue is the tank (shields, walls, climbing). Green is the fast fencer (counters, marks). Pink drills (armour-piercing, digging).',
	'projecthero.guide.dino_charge.temple': 'Finding a temple',
	'projecthero.guide.dino_charge.temple.body': 'Dino Charge Temples are half-buried in deserts and badlands. Look for a stepped sandstone roof and a bone doorway. The Energem Chamber is two floors down, past the Fossil Gallery and its trap corridor. Try /locate structure projecthero:dino_temple.',
	'projecthero.guide.dino_charge.trial_resonance': 'The Trial, part 1: Resonance',
	'projecthero.guide.dino_charge.trial_resonance.body': 'Right-click the Energem Altar. Press Space while the needle is inside the coloured light, 8 times in a row. A miss starts the run over. After 3 lost runs the Energem goes dark for 5 minutes.',
	'projecthero.guide.dino_charge.trial_quest': 'The Trial, part 2: the Messenger',
	'projecthero.guide.dino_charge.trial_quest.body': "The Keeper's Messenger appears outside the temple. Keep them alive for 3 minutes against three Vivix waves (4, 6, then 8 with a Brute). If they die, you die or you go more than 48 blocks away, you can try again in 2 minutes. Squadmates can help.",
	'projecthero.guide.dino_charge.morph': 'Morphing',
	'projecthero.guide.dino_charge.morph.body': 'Say "Dino Charger, ready! Energize!" (or just "Energize!") in chat to morph, and "Power down!" to change back.',
	'projecthero.guide.dino_charge.countdown': 'The countdown',
	'projecthero.guide.dino_charge.countdown.body': 'A Zord Strike or a Super Charge starts the 3-minute countdown, shown by the five dots above your keys. At the end you power down.',
	'projecthero.guide.dino_charge.recharge': 'The Charger recharge',
	'projecthero.guide.dino_charge.recharge.body': 'After every power-down your Dino Charger recharges for 90 seconds before you can morph again. No food needed.',
	'projecthero.guide.dino_charge.super_charge': 'Dino Super Charge (Shift+V)',
	'projecthero.guide.dino_charge.super_charge.body': 'Once a morph: 45 seconds of +25% damage, cooldowns x0.7 and a gold glow on the suit.',
	'projecthero.guide.dino_charge.zord_strike': 'Zord Strike (Shift+Z)',
	'projecthero.guide.dino_charge.zord_strike.body': 'Once a morph your Zord appears as glowing energy and hits for 28. Bosses take at most 15% of their health from it.',
	'projecthero.guide.dino_charge.team_bond': 'Team Bond',
	'projecthero.guide.dino_charge.team_bond.body': 'Every other morphed Ranger in your squad within 24 blocks adds +5% damage, up to +20%.',
	'projecthero.guide.dino_charge.passives': 'Passives',
	'projecthero.guide.dino_charge.passives.body': 'Morphed Rangers get the City-tier Miraculous passives (toughness, speed, jump). One hit is capped at 30 (36 in Super Charge), and a boss takes at most 8% of its health from one hit.',
	'projecthero.guide.dino_charge.commands': 'Commands',
	'projecthero.guide.dino_charge.commands.body': 'Operators can grant a Ranger with /projecthero power grant <player> red_ranger (or black_ranger, blue_ranger, green_ranger, pink_ranger). This skips the Trial.',
	'structure.projecthero.dino_temple': 'Dino Charge Temple',
});

// ---- merge
let text = fs.readFileSync(FILE, 'utf8');
const nl = text.includes('\r\n') ? '\r\n' : '\n';
const esc = s => JSON.stringify(s);
let added = 0, replaced = 0;
for (const [k, v] of Object.entries(K)) {
	const re = new RegExp('^(\\s*)' + esc(k).replace(/[.*+?^${}()|[\]\\]/g, '\\$&') + '\\s*:\\s*"(?:[^"\\\\]|\\\\.)*"', 'm');
	if (re.test(text)) {
		text = text.replace(re, (m, ind) => ind + esc(k) + ': ' + esc(v));
		replaced++;
	} else {
		const end = text.lastIndexOf('}');
		let body = text.slice(0, end).replace(/\s+$/, '');
		text = body + ',' + nl + '  ' + esc(k) + ': ' + esc(v) + nl + text.slice(end);
		added++;
	}
}
fs.writeFileSync(FILE, text);
JSON.parse(text);
console.log('lang: added ' + added + ', replaced ' + replaced);
