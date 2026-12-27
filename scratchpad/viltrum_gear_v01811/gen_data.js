// v0.18.11 Viltrumite gear, the data half: recipes + recipe-book unlocks, loot, tags, advancements, lang. Safe to re-run (lang and tags merge).
const fs = require('fs'), path = require('path'), root = path.join(__dirname, '../..'), R = path.join(root, 'src/main/resources');
const put = (rel, o) => { const f = path.join(R, rel); fs.mkdirSync(path.dirname(f), { recursive: true }); fs.writeFileSync(f, JSON.stringify(o, null, 2) + '\n'); };
const D = 'data/projecthero/', PH = 'projecthero:';
// ---------------------------------------------------------------- recipes
const P = { item: PH + 'viltrumite_plating' }, N = { item: 'minecraft:netherite_ingot' }, B = { item: 'minecraft:blaze_rod' };
const REC = {
	viltrumite_helmet: [['PPP', 'PNP']], viltrumite_chestplate: [['PNP', 'PPP', 'PPP']], viltrumite_leggings: [['PPP', 'PNP', 'P P']], viltrumite_boots: [['PNP', 'P P']],
	viltrumite_war_blade: [[' PP', 'PPP', 'NP ']], viltrumite_gauntlet: [['PPP', 'PNP', ' PP']], viltrumite_spear: [[' PP', 'PNP', 'B  '], { B }],
};
for (const [id, [pattern, extra]] of Object.entries(REC)) {
	put(D + 'recipe/' + id + '.json', { type: 'minecraft:crafting_shaped', category: 'equipment', pattern, key: { P, N, ...(extra || {}) }, result: { id: PH + id, count: 1 } });
	put(D + 'advancement/recipes/' + id + '.json', { parent: 'minecraft:recipes/root', criteria: { has_item: { trigger: 'minecraft:inventory_changed', conditions: { items: [{ items: [PH + 'viltrumite_plating'] }] } }, has_the_recipe: { trigger: 'minecraft:recipe_unlocked', conditions: { recipe: PH + id } } }, requirements: [['has_item', 'has_the_recipe']], rewards: { recipes: [PH + id] } });
}
// ---------------------------------------------------------------- loot
const it = (name, min, max = min, chance) => ({ rolls: 1, ...(chance ? { conditions: [{ condition: 'minecraft:random_chance', chance }] } : {}), entries: [{ type: 'minecraft:item', name: name.includes(':') ? name : 'minecraft:' + name, functions: [{ function: 'minecraft:set_count', count: { type: 'minecraft:uniform', min, max } }] }] });
const pl = (a, b) => it(PH + 'viltrumite_plating', a, b), frag = it(PH + 'coordinate_fragment', 1);
const looting = pl(1, 2); looting.entries[0].functions.push({ function: 'minecraft:enchanted_count_increase', enchantment: 'minecraft:looting', count: { type: 'minecraft:uniform', min: 0, max: 1 } });
const BOSS = {
	viltrumite: [looting, it('netherite_scrap', 1, 1, 0.04)],
	viltrumite_scout: [pl(4, 6), it('diamond', 2, 4), it('golden_apple', 1, 2)],
	anissa: [frag, pl(4, 6), it('diamond', 3, 5), it('golden_apple', 2), it('netherite_scrap', 1)],
	lucan: [frag, pl(4, 6), it('diamond', 2, 4), it('netherite_scrap', 1)],
	vidor: [frag, pl(4, 6), it('diamond', 2, 4), it('netherite_scrap', 1)],
	kregg: [frag, pl(6, 9), it('diamond', 4, 6), it('netherite_scrap', 3, 4)],
	thula: [frag, pl(7, 10), it('diamond', 5, 7), it('netherite_scrap', 3, 4), it('enchanted_golden_apple', 1)],
	conquest: [frag, pl(9, 13), it('diamond', 6, 9), it('netherite_ingot', 2), it('enchanted_golden_apple', 1)],
	thragg: [pl(18, 26), it('nether_star', 2), it('netherite_ingot', 3, 4), it('enchanted_golden_apple', 2), it('diamond_block', 2, 3), it(PH + 'celestial_core', 1)],
};
for (const k in BOSS) put(D + 'loot_table/entities/' + k + '.json', { type: 'minecraft:entity', pools: BOSS[k] });
put(D + 'loot_table/chests/viltrumite_cache.json', { type: 'minecraft:chest', pools: [pl(3, 5), it('iron_ingot', 4, 8), it('gold_ingot', 2, 5), it('diamond', 1, 2), it('netherite_scrap', 1, 1, 0.25)] });
put(D + 'loot_table/chests/viltrumite_cache_fortified.json', { type: 'minecraft:chest', pools: [pl(7, 10), it('iron_ingot', 8, 16), it('gold_ingot', 5, 10), it('diamond', 3, 5), it('netherite_scrap', 2, 3), it('golden_apple', 1, 2)] });
const TRO = ['scout', 'anissa', 'lucan', 'vidor', 'kregg', 'thula', 'conquest', 'thragg'];
for (const t of TRO) put(D + 'loot_table/blocks/' + t + '_trophy.json', { type: 'minecraft:block', pools: [{ rolls: 1, entries: [{ type: 'minecraft:item', name: PH + t + '_trophy' }], conditions: [{ condition: 'minecraft:survives_explosion' }] }] });
// ---------------------------------------------------------------- tags (merged)
function tag(rel, vals) { const f = path.join(R, 'data/minecraft/tags/' + rel + '.json'); const o = JSON.parse(fs.readFileSync(f, 'utf8')); for (const v of vals) if (!o.values.includes(PH + v)) o.values.push(PH + v); fs.writeFileSync(f, JSON.stringify(o, null, 2) + '\n'); }
tag('item/head_armor', ['viltrumite_helmet']); tag('item/chest_armor', ['viltrumite_chestplate', 'regent_cuirass']); tag('item/leg_armor', ['viltrumite_leggings']); tag('item/foot_armor', ['viltrumite_boots']);
tag('item/swords', ['viltrumite_war_blade', 'viltrumite_gauntlet', 'viltrumite_spear', 'thulas_braid_blade', 'conquests_gauntlet']);
tag('block/mineable/pickaxe', TRO.map(t => t + '_trophy'));
// ---------------------------------------------------------------- advancements
const adv = (id, parent, icon, frame, criteria, rewards) => put(D + 'advancement/' + id + '.json', { parent, display: { icon: { id: PH + icon }, title: { translate: `advancement.projecthero.${id}.title` }, description: { translate: `advancement.projecthero.${id}.description` }, frame, show_toast: true, announce_to_chat: true, hidden: false }, criteria, requirements: Object.keys(criteria).map(k => [k]), ...(rewards ? { rewards } : {}) });
const code = { code_trigger: { trigger: 'minecraft:impossible' } };
adv('viltrum_scout', 'minecraft:adventure/root', 'scout_trophy', 'task', code);
adv('viltrum_outpost', 'projecthero:viltrum_scout', 'viltrumite_core', 'task', code);
adv('viltrum_armour', 'projecthero:viltrum_outpost', 'viltrumite_chestplate', 'goal', Object.fromEntries(['helmet', 'leggings', 'boots'].map(s => [s, { trigger: 'minecraft:inventory_changed', conditions: { items: [{ items: PH + 'viltrumite_' + s }] } }]).concat([['chestplate', { trigger: 'minecraft:inventory_changed', conditions: { items: [{ items: [PH + 'viltrumite_chestplate', PH + 'regent_cuirass'] }] } }]])));
adv('viltrum_named', 'projecthero:viltrum_outpost', 'anissa_trophy', 'goal', code);
adv('viltrum_thragg', 'projecthero:viltrum_named', 'thragg_trophy', 'challenge', code, { experience: 1000 });
// ---------------------------------------------------------------- lang (key by key, the file keeps its order)
const T = {
	'item.projecthero.viltrumite_helmet': 'Viltrumite Helm', 'item.projecthero.viltrumite_chestplate': 'Viltrumite Cuirass', 'item.projecthero.viltrumite_leggings': 'Viltrumite Greaves', 'item.projecthero.viltrumite_boots': 'Viltrumite Boots',
	'item.projecthero.regent_cuirass': "Regent's Cuirass", 'item.projecthero.regent_cuirass.hint': "Torn from Thragg himself, cape and all. +2 hearts. Counts as the chestplate of the Viltrumite set and doubles its healing.",
	'projecthero.gear.set.viltrumite.hint': 'Battle armour forged from Viltrumite Plating. Repair it with more Plating.',
	'projecthero.gear.set.viltrumite.bonus': 'Full set, Smart Atoms: 5 seconds after you were last hurt, you heal half a heart every second.',
	'item.projecthero.viltrumite_war_blade': 'Viltrumite War Blade', 'item.projecthero.viltrumite_war_blade.hint': 'A broad single-edged blade.', 'item.projecthero.viltrumite_war_blade.special': 'Right-click, Cleave: one wide cut at everything in front of you.',
	'item.projecthero.viltrumite_gauntlet': 'Viltrumite Gauntlet', 'item.projecthero.viltrumite_gauntlet.hint': 'A fast, heavy fist.', 'item.projecthero.viltrumite_gauntlet.special': 'Hold right-click and let go, Haymaker: a punch that sends them flying. The longer you wind up, the harder it lands.',
	'item.projecthero.viltrumite_spear': 'Viltrumite Spear', 'item.projecthero.viltrumite_spear.hint': 'Reaches one block further than a sword.', 'item.projecthero.viltrumite_spear.special': 'Right-click, Run Through: lunge forward and pierce everything in line, up to 7 blocks.',
	'item.projecthero.thulas_braid_blade': "Thula's Braid Blade", 'item.projecthero.thulas_braid_blade.hint': 'Cut from her own hair. Reaches one block further than a sword.', 'item.projecthero.thulas_braid_blade.special': 'Right-click, Braid Lash: whip everything within 6 blocks in front and drag it to you.',
	'item.projecthero.conquests_gauntlet': "Conquest's Gauntlet", 'item.projecthero.conquests_gauntlet.hint': 'He loved a good fight. So will you.', 'item.projecthero.conquests_gauntlet.special': 'Hold right-click and let go, War Haymaker: a harder punch with a shockwave that hits everyone around the target.',
	'block.projecthero.scout_trophy': 'Viltrumite Scout Trophy', 'block.projecthero.anissa_trophy': "Anissa's Trophy", 'block.projecthero.lucan_trophy': "Lucan's Trophy", 'block.projecthero.vidor_trophy': "Vidor's Trophy", 'block.projecthero.kregg_trophy': "Kregg's Trophy", 'block.projecthero.thula_trophy': "Thula's Trophy", 'block.projecthero.conquest_trophy': "Conquest's Trophy", 'block.projecthero.thragg_trophy': "Thragg's Trophy",
	'chat.projecthero.viltrum.share': 'You fought %s: your share of the spoils is yours.', 'chat.projecthero.viltrum.cache': 'You helped bring the outpost down: you take a Viltrumite Cache.', 'chat.projecthero.viltrum.cache_big': 'You helped bring the stronghold down: you take a large Viltrumite Cache.',
	'advancement.projecthero.viltrum_scout.title': 'No Friends For You', 'advancement.projecthero.viltrum_scout.description': 'Help beat the Viltrumite Scout before he can leave',
	'advancement.projecthero.viltrum_outpost.title': 'Not On My Planet', 'advancement.projecthero.viltrum_outpost.description': 'Help bring down a Viltrumite outpost',
	'advancement.projecthero.viltrum_armour.title': 'Dressed For War', 'advancement.projecthero.viltrum_armour.description': 'Get a full set of Viltrumite Battle Armour',
	'advancement.projecthero.viltrum_named.title': 'They Can Bleed', 'advancement.projecthero.viltrum_named.description': 'Help beat a named Viltrumite',
	'advancement.projecthero.viltrum_thragg.title': 'Earth Stands', 'advancement.projecthero.viltrum_thragg.description': 'Help beat Thragg, Grand Regent of the Viltrum Empire',
	'projecthero.jei.viltrum_spoils': 'From the Viltrumite invasion: everyone who really fought a named Viltrumite gets their own (at least 2% of its health in damage). See the Viltrumite Invasion chapter of the Guidebook.',
	'projecthero.guide.viltrum_invasion.rewards.body': "Everyone who really fought gets their own share, straight into the inventory, whoever lands the last hit. If you are dead or logged out it waits for you.\nSoldiers drop 1-2 Viltrumite Plating where they fall. The first 12 soldiers of each outpost carry it; the ones it sends after that have none.\nOutposts: a Viltrumite Cache (Plating, iron, gold, diamonds, sometimes netherite scrap) for everyone who broke a pylon or the core or fought the crew. Fortified and boss outposts give a large one.\nThe Scout and every named Viltrumite: Plating, diamonds, a trophy bust of them for your wall, and more the later they land. The named ones on Earth also carry a Coordinate Fragment. Thula leaves her Braid Blade, Conquest his Gauntlet.\nThragg: Viltrumite Blood, the Regent's Cuirass, his trophy, a pile of Plating, 2 Nether Stars, netherite, a Celestial Core and more. Beating him in his arena on Viltrum counts just the same; fighting him there again gives everything but the trophy and the cuirass.",
	'item.projecthero.viltrumite_weapon.bonus': 'Made to kill Viltrumites: hits soldiers %s%% harder and named ones %s%% harder, and does its full damage even without a power.',
	'projecthero.guide.viltrum_invasion.gear': 'Viltrumite gear',
	'projecthero.guide.viltrum_invasion.gear.body': "Viltrumite Plating and Netherite Ingots make battle armour and weapons at a crafting table. They take enchantments and are repaired with Plating on an anvil. The weapons are for everyone. The armour, the Regent's Cuirass too, is made for people without powers: a player with any power can't put it on, and if you gain a power while wearing it, it comes off into your inventory (or drops at your feet if it is full).\nViltrumite Battle Armour (24 Plating, 4 Netherite Ingots for the set): as much armour as netherite, tougher, and harder to knock back. Full set, Smart Atoms: 5 seconds after you were last hurt, you heal half a heart every second. With a cuirass from this set on, you hit Viltrumites for full damage with any weapon, even without a power.\nThe weapons are made to kill Viltrumites, for anyone, with or without a power: they hit soldiers 50% harder and the named ones 25% harder, swings and right-clicks alike, and they do their full damage even without a power (any other weapon does a quarter then). A player with the Viltrumite power takes three times the usual damage from them.\nWar Blade (6 Plating, 1 Netherite): 9 damage. Right-click cleaves everything in front of you.\nGauntlet (7 Plating, 1 Netherite): 7 damage, very fast. Hold right-click and let go for a haymaker that sends them flying.\nSpear (4 Plating, 1 Netherite, 1 Blaze Rod): 9 damage, one block more reach. Right-click lunges and runs through everything in line.\nThula's Braid Blade (from Thula): 8 damage, one block more reach. Right-click whips everything in front and drags it to you.\nConquest's Gauntlet (from Conquest): 9 damage, fast, and its haymaker has a shockwave behind it.\nRegent's Cuirass (from Thragg): the set's chestplate, stronger, with 2 extra hearts and his cape. The set heals twice as fast with it.",
};
const lf = path.join(R, 'assets/projecthero/lang/en_us.json'); let s = fs.readFileSync(lf, 'utf8'); const eol = s.includes('\r\n') ? '\r\n' : '\n', have = JSON.parse(s), add = [];
const esc = v => v.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
for (const k in T) { if (k in have) s = s.replace(new RegExp('(' + esc(JSON.stringify(k)) + '\\s*:\\s*)"(?:[^"\\\\]|\\\\.)*"'), (m, a) => a + JSON.stringify(T[k])); else add.push('  ' + JSON.stringify(k) + ': ' + JSON.stringify(T[k])); }
const old = 'the outpost collapses and leaves a Viltrumite Cache of Viltrumite Plating, iron, gold, diamonds, sometimes netherite scrap, and a burst of experience. Fortified and boss outposts leave twice as much.';
if (s.includes(old)) s = s.replace(old, 'the outpost collapses, and everyone who helped gets a Viltrumite Cache (see Rewards).');
if (add.length) s = s.replace(/\s*\}\s*$/, ',' + eol + add.join(',' + eol) + eol + '}' + eol);
for (const [a, b] of [['drops a Coordinate Fragment and its cache.', 'gives everyone who fought it a Coordinate Fragment, its trophy and more (see Rewards).'], ['They drop Viltrumite Plating.', 'The first 12 of each outpost drop Viltrumite Plating.']]) s = s.replace(a, b);
JSON.parse(s); fs.writeFileSync(lf, s); console.log('data done, lang +' + add.length);
const vf = path.join(R, 'assets/projecthero_viltrum/lang/en_us.json'); let v = fs.readFileSync(vf, 'utf8');
v = v.replace('Dropped by every Viltrumite. Four of them go into the Viltrum Star Chart.', 'Dropped by Viltrumites and found in outpost caches. Makes and repairs the Viltrumite armour and weapons; four of them go into the Viltrum Star Chart.').replace('Each named Viltrumite commander of the invasion drops one.', 'Everyone who fought a named Viltrumite commander of the invasion gets one.');
JSON.parse(v); fs.writeFileSync(vf, v);
