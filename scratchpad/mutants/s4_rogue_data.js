// node scratchpad/mutants/s4_rogue_data.js -- Rogue's text, recipes and advancements. Safe to rerun.
require('./edit.js');
const fs = require('fs'), D = 'src/main/resources/data/projecthero/';
const L = {
	'projecthero.hero_tier.rogue': 'Rogue', 'projecthero.squad.identity.rogue': 'Rogue', 'projecthero.guide.rogue': 'Rogue',
	'item.projecthero.rogue_suit_helmet': "Rogue's Headband", 'item.projecthero.rogue_suit_chestplate': "Rogue's Jacket",
	'item.projecthero.rogue_suit_leggings': "Rogue's Leggings", 'item.projecthero.rogue_suit_boots': "Rogue's Boots",
	'hud.projecthero.rogue.title': 'ROGUE', 'hud.projecthero.rogue.kinds': 'Mobs', 'hud.projecthero.rogue.boss': 'Drain a boss at %s%% health',
	'hud.projecthero.rogue.stolen': 'Stolen', 'hud.projecthero.rogue.bare': 'Gloves off', 'hud.projecthero.rogue.flying': 'Flying', 'hud.projecthero.rogue.duo': 'Gambit +10%%',
	'message.projecthero.rogue.acquired': 'You are Rogue. Your touch drains the life out of people.',
	'message.projecthero.rogue.hint': 'Grab a target (G) to drain it and steal from it. Drain %s kinds of mob, then a nearly beaten boss, to awaken for good.',
	'message.projecthero.rogue.hint_awakened': 'Double-tap Space to fly. Super strength and toughness are always on.',
	'message.projecthero.rogue.kind': 'New kind drained: %s (%s/%s)',
	'message.projecthero.rogue.need_boss': 'Ten kinds drained. Now drain a boss that is down to %s%% health or less.',
	'message.projecthero.rogue.boss_early': 'Drain more kinds of mob first (%s/%s)',
	'message.projecthero.rogue.boss_healthy': 'Too healthy. Wear it down to %s%% first',
	'message.projecthero.rogue.awakened': 'AWAKENED', 'message.projecthero.rogue.awakened_sub': 'Strength, toughness and flight, for good',
	'message.projecthero.rogue.stole': 'Stole %s from %s', 'message.projecthero.rogue.robbed': '%s drained you: you hit weaker for 10 seconds',
	'message.projecthero.rogue.touched': "%s's bare skin is draining you", 'message.projecthero.rogue.faded': '%s fades away',
	'message.projecthero.rogue.nothing': 'You hold no stolen power. Drain someone with G', 'message.projecthero.rogue.gloves_off': 'Gloves off',
	'message.projecthero.rogue.gloves_on': 'Gloves on',
	'projecthero.rogue.ability.haymaker': 'Southern Haymaker', 'projecthero.rogue.ability.haymaker.desc': 'Press up to three times: 8, 8, then 14 with big knockback.',
	'projecthero.rogue.ability.draining_grab': 'Draining Grab', 'projecthero.rogue.ability.draining_grab.desc': 'Hold a target for 2 seconds: 10 damage, heals you, and steals from them. Bosses can be drained but not held.',
	'projecthero.rogue.ability.meteor_slam': 'Meteor Slam', 'projecthero.rogue.ability.meteor_slam.desc': 'Grab, fly up and slam down: 24, and 10 to everyone near. Before you awaken you slam them into the ground instead: 12. A boss is too heavy to lift, so you dive at it.',
	'projecthero.rogue.ability.power_dive': 'Power Dive', 'projecthero.rogue.ability.power_dive.desc': 'Dash fist first through everyone in the way: 12.',
	'projecthero.rogue.ability.gloves': 'Gloves', 'projecthero.rogue.ability.gloves.desc': 'On or off. Off: every punch also drains a little, and friends, pets and villagers who touch you get hurt too.',
	'projecthero.rogue.ability.stolen_power': 'Stolen Power', 'projecthero.rogue.ability.stolen_power.desc': 'Use what you stole.',
	'projecthero.rogue.ability.flight': 'Flight', 'projecthero.rogue.ability.flight.desc': 'Once awakened. Sprint to go faster; double-press sprint to boost.',
	'projecthero.guide.rogue.tier': 'Hero-Tier power, Mutant',
	'projecthero.guide.rogue.body': "One touch drains someone's life and, for a while, their powers. Strong up close, with no range of her own except what she steals.",
	'projecthero.guide.rogue.getting_head': 'Becoming Rogue', 'projecthero.guide.rogue.getting_text': 'Drink an X-Gene. Rogue is one of the Mutants it can wake up.',
	'projecthero.guide.rogue.awaken_head': 'Awakening', 'projecthero.guide.rogue.awaken_text': 'You start with the draining touch: 5 extra hearts, stronger punches and 20% less damage. Drain 10 different kinds of mob with G, then drain a boss at 25% health or less. That awakens super strength, 10 extra hearts, 60% less damage, no fall damage and flight. It stays yours, even if you lose Rogue and get her back.',
	'projecthero.guide.rogue.stealing_head': 'Stealing', 'projecthero.guide.rogue.stealing_text': 'Finish a Draining Grab and you hold what you stole for 60 seconds. Use it with C. You hold one thing at a time.',
	'projecthero.guide.rogue.players_head': 'From players', 'projecthero.guide.rogue.players_text': "Their signature move: Thor's lightning, Iron Man's beam, a Saiyan's Kamehameha. Every Hero-Tier power and Mutation gives one. They keep their powers, but hit 20% weaker for 10 seconds.",
	'projecthero.guide.rogue.mobs_head': 'From mobs', 'projecthero.guide.rogue.mobs_text': 'A trait: teleport from an Enderman, fireballs from a Blaze, one explosion from a Creeper, arrows from a Skeleton. Other hostile mobs give strength, peaceful ones give healing.',
	'projecthero.guide.rogue.bosses_head': 'From bosses', 'projecthero.guide.rogue.bosses_text': 'Your own moves hit 25% harder for the minute, and you get one big attack.',
	'projecthero.guide.rogue.gloves_head': 'Bare skin', 'projecthero.guide.rogue.gloves_text': 'With the gloves off, punches drain. Friends standing against you lose half a heart a second. It never kills them. Next to Gambit in one squad, you both do 10% more damage.',
	'projecthero.guide.rogue.suit_head': 'Suit', 'projecthero.guide.rogue.suit_text': 'Leather with green and yellow dye; brown dye for the headband and jacket. Anyone can wear it.',
	'projecthero.guide.rogue.controls': 'Controls',
	'advancement.projecthero.rogue.rogue.title': "Don't Touch Me, Sugah", 'advancement.projecthero.rogue.rogue.description': 'Awaken as Rogue',
	'advancement.projecthero.rogue.awakened.title': 'Untouchable', 'advancement.projecthero.rogue.awakened.description': 'Drain ten kinds of mob, then a boss, and awaken for good',
};
const N = {
	hero: { thor: 'Chain Lightning', iron_man: 'Repulsor Blast', spider_man: 'Web Yank', punisher: 'Burst Fire', wolverine: 'Claw Flurry', rogue: 'Southern Haymaker', gambit: 'Kinetic Card', hulk: 'Thunderclap',
		moon_knight: 'Crescent Darts', super_soldier: 'Shield Charge', nova: 'Nova Blast', ghost_rider: 'Hellfire', silver_surfer: 'Cosmic Blast', black_panther: 'Vibranium Knife', vision: 'Mind Stone Beam',
		adam_warlock: 'Quantum Blast', sentry: 'Solar Flare', symbiote: 'Symbiote Tendril', green_lantern: 'Hard-Light Blast', kryptonian: 'Heat Vision', speed_force_speedster: 'Lightning Throw', cyborg: 'Sonic Cannon',
		blue_beetle: 'Plasma Cannon', starfire: 'Starbolts', raven: 'Dark Bolt', beast_boy: 'Beast Pounce', shazam: 'Living Lightning', doctor_fate: 'Bolt of Fate', max_steel: 'Turbo Cannon', titan_shifter: 'Titan Stomp',
		all_might: 'Detroit Smash', undead: 'Blood Bullet', saiyan: 'Kamehameha', spin: 'Golden Spin', arthur: 'Excalibur Beam', omnitrix: 'Pyro Blast', stand_star_platinum: 'Stand Barrage', stand_the_world: 'Time Crawl',
		stand_tusk: 'Nail Shot', stand_mandom: 'Rewind', ladybug: 'Yo-yo Strike', cat_noir: 'Cataclysm', rena_rouge: 'Flute Throw', hawk_moth: 'Butterfly Swarm', carapace: 'Shield Throw', pegasus: 'Horseshoes', viperion: 'Lyre Blast',
		multimouse: 'Mouse Flurry', queen_bee: 'Venom Sting', ryuko: 'Lightning Dragon', red_ranger: 'T-Rex Zord', black_ranger: 'Para Zord', blue_ranger: 'Stego Zord', green_ranger: 'Raptor Zord', pink_ranger: 'Tricera Zord',
		quirk_hellflame: 'Hellflame', quirk_overhaul: 'Overhaul', quirk_engine: 'Recipro Burst', quirk_dark_shadow: 'Dark Shadow', quirk_erasure: 'Erasure', quirk_explosion: 'Explosion', quirk_zero_gravity: 'Zero Gravity' },
	power: { power_01_super_strength: 'Ground Pound', power_02_laser_vision: 'Laser Vision', power_03_flight: 'Sky Rush', power_04_super_speed: 'Speed Flurry', power_05_geokinesis: 'Earth Spikes', power_06_crystalkinesis: 'Crystal Spikes',
		power_07_electrokinesis: 'Chain Shock', power_08_pyrokinesis: 'Fire Bolt', power_09_cryokinesis: 'Frost Breath', power_10_telekinesis: 'Telekinetic Lift', power_11_teleportation: 'Blink', power_12_super_regeneration: 'Regeneration',
		power_14_sonic_scream: 'Sonic Scream', power_15_invisibility_light_manipulation: 'Invisibility', power_16_spider_climbing_adhesion: 'Web Yank', power_17_elasticity: 'Stretch Punch', power_18_density_manipulation: 'Iron Skin',
		power_19_shadow_manipulation: 'Shadow Strike', power_20_energy_absorption: 'Energy Burst', power_21_shockwave_manipulation: 'Shockwave', power_22_plant_manipulation_chlorokinesis: 'Thorns', power_23_gravity_manipulation: 'Gravity Crush',
		power_24_wind_manipulation: 'Wind Blade', power_25_water_manipulation: 'Tidal Wave', power_26_magnetic_manipulation: 'Magnetic Pull', power_27_size_manipulation: 'Giant Stomp' },
	mob: { strength: 'Strength', vigour: 'Vigour', teleport: 'Teleport', fireballs: 'Fireballs', ghast: 'Ghast Fireball', explosion: 'Explosion', arrows: 'Arrow Volley', bullets: 'Gunshot', laser: 'Laser', venom: 'Venom Spit', ink: 'Ink Cloud',
		bounce: 'Slime Bounce', fling: 'Fling', charge: 'Charge', levitate: 'Levitation', fangs: 'Evoker Fangs', potion: "Witch's Brew", wind: 'Wind Blast', frost: 'Frost Breath', trident: 'Trident', decay: 'Wither Touch', swiftness: 'Swiftness',
		shell: 'Hard Shell', swim: 'Swimming', feather: 'Feather Fall', heatproof: 'Heatproof', echo: 'Echolocation', regrowth: 'Regrowth' },
	boss: { quake: 'Earthquake', beam: 'Annihilation Beam', frost: 'Deep Freeze', wither: 'Wither Blast', dragon: "Dragon's Breath", warden: 'Sonic Boom' },
};
for (const [k, all] of Object.entries(N)) for (const [n, t] of Object.entries(all)) L[`projecthero.rogue.stolen.${k}.${n}`] = t;
// every entry named, and no name without one
const src = fs.readFileSync('src/main/java/com/projecthero/mod/rogue/RogueStolenList.java', 'utf8');
for (const k of Object.keys(N)) {
	const ids = [...src.matchAll(new RegExp(`^\\t\\t${k}\\("(\\w+)"`, 'gm'))].map(m => m[1]);
	console.log(k, ids.length, 'unnamed:', ids.filter(i => !N[k][i]).join(' '), 'unused:', Object.keys(N[k]).filter(i => !ids.includes(i)).join(' '));
}
lang(L, [], 'projecthero.guide.x_gene');

const R = (n, pattern, key) => fs.writeFileSync(D + `recipe/rogue_suit_${n}.json`, JSON.stringify({ type: 'minecraft:crafting_shaped', category: 'equipment', pattern,
	key: Object.fromEntries([...key].map(c => [c, { item: 'minecraft:' + { L: 'leather', G: 'green_dye', Y: 'yellow_dye', B: 'brown_dye' }[c] }])), result: { id: `projecthero:rogue_suit_${n}`, count: 1 } }, null, 2) + '\n');
R('helmet', ['BGB', 'L L'], 'BGL'); R('chestplate', ['L L', 'BGB', 'LYL'], 'LBGY'); R('leggings', ['LGL', 'Y Y', 'L L'], 'LGY'); R('boots', ['Y Y', 'L L'], 'YL');
fs.mkdirSync(D + 'advancement/rogue', { recursive: true });
const adv = (n, parent, icon, frame) => fs.writeFileSync(D + `advancement/rogue/${n}.json`, JSON.stringify({ ...(parent ? { parent } : {}), display: { icon: { id: 'projecthero:' + icon },
	title: { translate: `advancement.projecthero.rogue.${n}.title` }, description: { translate: `advancement.projecthero.rogue.${n}.description` }, frame, show_toast: true, announce_to_chat: true, hidden: false,
	...(parent ? {} : { background: 'minecraft:textures/block/green_terracotta.png' }) }, criteria: { code_trigger: { trigger: 'minecraft:impossible' } }, requirements: [['code_trigger']] }, null, 2) + '\n');
adv('rogue', null, 'rogue_suit_helmet', 'task'); adv('awakened', 'projecthero:rogue/rogue', 'rogue_suit_chestplate', 'challenge');
// the steal lists in docs/MUTANTS_REFERENCE.md
const doc = 'docs/MUTANTS_REFERENCE.md';
let md = fs.readFileSync(doc, 'utf8').replace(/\r\n/g, '\n');
const all = JSON.parse(fs.readFileSync('src/main/resources/assets/projecthero/lang/en_us.json', 'utf8'));
for (const k of Object.keys(N)) {
	const from = n => k === 'hero' ? all['projecthero.hero_tier.' + n] || all['projecthero.guide.' + n] || n.replace(/_/g, ' ') : k === 'power' ? n.slice(9).replace(/_/g, ' ')
		: [...(src.match(new RegExp(String.raw`\tmob\("${n}"[\s\S]*?;\n(?=\t\tmob|\t\})`)) || [''])[0].replace(/^\tmob\("\w+"/, '').matchAll(/"([a-z_]+)"/g)].map(m => m[1].replace(/_/g, ' ')).join(', ');
	const head = { hero: '| Power | Stolen move |', power: '| Mutation | Stolen move |', mob: '| Trait | From |', boss: '| Attack | |' }[k];
	md = md.replace(new RegExp(String.raw`<!-- ${k} -->(\n\|.*)*`), () => `<!-- ${k} -->\n${head}\n|---|---|\n` + Object.entries(N[k]).map(([n, t]) => k === 'mob' || k === 'boss' ? `| ${t} | ${k === 'mob' ? from(n) : ''} |` : `| ${from(n)} | ${t} |`).join('\n'));
}
fs.writeFileSync(doc, md);
