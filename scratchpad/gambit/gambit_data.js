// v0.18.2 Gambit: writes his lang keys into en_us.json (key by key, after Adam Warlock's) and his suit's models, recipes and recipe unlocks.
const fs = require('fs'), path = require('path');
const RES = path.join(__dirname, '../../src/main/resources');
const LANG = {
	'projecthero.hero_tier.gambit': 'Gambit',
	'projecthero.squad.identity.gambit': 'Gambit',
	'item.projecthero.gambit_suit_helmet': 'Gambit\'s Head Piece',
	'item.projecthero.gambit_suit_chestplate': 'Gambit\'s Trench Coat',
	'item.projecthero.gambit_suit_leggings': 'Gambit\'s Trousers',
	'item.projecthero.gambit_suit_boots': 'Gambit\'s Boots',
	'item.projecthero.gambit_suit.tooltip': 'Costume. Anyone can wear it.',
	'entity.projecthero.gambit_card': 'Charged Card',
	'entity.projecthero.gambit_charged_item': 'Charged Item',
	'entity.projecthero.gambit_charged_block': 'Charged Block',
	'message.projecthero.gambit.title': 'Gambit',
	'message.projecthero.gambit.subtitle': 'Everything you touch can go off.',
	'message.projecthero.gambit.acquired': 'You are Gambit. The cards hum in your hand.',
	'message.projecthero.gambit.hint': 'Keep moving: it fills your Kinetic Charge and makes you hard to hit. Help beat Master Mold to unlock Royal Flush. Hold Left-Alt for your moves.',
	'message.projecthero.gambit.hint_open': 'Keep moving: it fills your Kinetic Charge and makes you hard to hit. Hold Left-Alt for your moves.',
	'message.projecthero.gambit.no_charge': 'Not enough Kinetic Charge. Keep moving!',
	'message.projecthero.gambit.nothing_to_charge': 'Nothing here to charge',
	'message.projecthero.gambit.no_hold': 'The charge won\'t take hold of that block',
	'message.projecthero.gambit.royal_locked': 'Royal Flush is locked. Help beat Master Mold in a Sentinel Purge.',
	'message.projecthero.gambit.royal_unlocked': 'Royal Flush unlocked',
	'message.projecthero.gambit.royal_unlocked.sub': 'Master Mold is down. Press C to play your best hand.',
	'hud.projecthero.gambit.title': 'Gambit',
	'hud.projecthero.gambit.charge': 'Kinetic',
	'hud.projecthero.gambit.ace_in': 'Ace in %s',
	'hud.projecthero.gambit.ace_next': 'Ace next!',
	'hud.projecthero.gambit.duo': 'Rogue +10%%',
	'hud.projecthero.gambit.locked': '%s (locked)',
	'projecthero.gambit.ability.charged_cards': 'Charged Cards',
	'projecthero.gambit.ability.charged_cards.desc': 'Tap: throw a charged card for 7 damage, free. Hold for half a second and let go: a fan of five, 6 damage each, up to three on one target. The fan costs 12 charge.',
	'projecthero.gambit.ability.bo_staff': 'Bo Staff',
	'projecthero.gambit.ability.bo_staff.desc': 'A three-hit combo: 7, 7 and 12. The third hit slams the ground with a kinetic blast that throws everyone near back (6 to those the staff missed). Free.',
	'projecthero.gambit.ability.pickup': '52 Pickup',
	'projecthero.gambit.ability.pickup.desc': 'Throws the whole deck. The cards home in on what you\'re looking at and the threats ahead of you, 2 damage each, up to 36 on one target. 45 charge, 14 s cooldown.',
	'projecthero.gambit.ability.cajun_vault': 'Cajun Vault',
	'projecthero.gambit.ability.cajun_vault.desc': 'Vault over your staff the way you\'re moving. Nothing hits you in the air and the landing doesn\'t hurt. Four cards stay behind and explode for 6 each. 10 charge, 5 s cooldown.',
	'projecthero.gambit.ability.charge_object': 'Charge Object',
	'projecthero.gambit.ability.charge_object.desc': 'Holding something that stacks: charge one and throw it, 14 damage in 3 blocks. It\'s used up. 10 charge, 3 s cooldown. Otherwise (or with Shift): charge the block you\'re looking at, up to 16 blocks away. It explodes after 1.5 s for 18 damage in 3.5 blocks. 15 charge, 5 s cooldown. Never works on chests and other blocks with something in them, very hard blocks, or where you can\'t build.',
	'projecthero.gambit.ability.royal_flush': 'Royal Flush',
	'projecthero.gambit.ability.royal_flush.desc': 'Draw the Ten, Jack, Queen, King and Ace of Hearts and throw them one after another: 6, 7, 8, 9 and 10, 40 in all, with half as much to anyone close to the hit. 60 charge, 45 s cooldown. Locked until you\'ve helped beat Master Mold.',
	'projecthero.guide.gambit': 'Gambit',
	'projecthero.guide.gambit.tier': 'Mutant, Hero-Tier Primary power',
	'projecthero.guide.gambit.body': 'Remy LeBeau, the Ragin\' Cajun. He fills things with kinetic energy until they explode: playing cards, mostly. He hits hard and is very hard to hit, but he can\'t take much. Stay at card-throwing distance and never stand still.',
	'projecthero.guide.gambit.getting_head': 'Getting it',
	'projecthero.guide.gambit.getting_text': 'Use an X-Gene. It wakes one of the Mutant powers: Gambit, Rogue or Wolverine.',
	'projecthero.guide.gambit.body_head': 'Hard to hit',
	'projecthero.guide.gambit.body_text': 'You run 20% faster and jump higher, your punches do 4 more and falls hurt 75% less. While you\'re moving, 45% of attacks miss you. From an attacker within 4 blocks only 20% miss, so don\'t let them get on top of you. You take just 10% less damage from what does hit.',
	'projecthero.guide.gambit.charge_head': 'Kinetic Charge',
	'projecthero.guide.gambit.charge_text': 'The pink bar fills as you move, and every dodge adds 12. Standing still gives nothing. The bigger moves spend it.',
	'projecthero.guide.gambit.lucky_head': 'Lucky Draw',
	'projecthero.guide.gambit.lucky_text': 'Every tenth card you throw is an Ace and does double damage. The HUD counts down to it. Royal Flush cards don\'t count.',
	'projecthero.guide.gambit.royal_head': 'Unlocking Royal Flush',
	'projecthero.guide.gambit.royal_text': 'Take part in a Sentinel Purge that ends with Master Mold beaten. Everyone who fought counts, and you keep it for good, even if you lose Gambit and get him back later.',
	'projecthero.guide.gambit.rogue_head': 'With Rogue',
	'projecthero.guide.gambit.rogue_text': 'In the same squad and within 16 blocks of each other, Rogue and Gambit both do 10% more damage. Her bare touch still hurts him.',
	'projecthero.guide.gambit.suit_head': 'The suit',
	'projecthero.guide.gambit.suit_text': 'The brown trench coat, the pink and black chest, the head piece and the steel boots, made from leather and dye. It\'s a costume: anyone can wear it, and Gambit doesn\'t need it.',
	'projecthero.guide.gambit.controls': 'Controls',
	'projecthero.guide.gambit.commands': 'Commands',
	'projecthero.guide.gambit.commands.body': 'Cheats: /projecthero power tune gambit charge <0-100>, cooldowns, or royal_flush <true|false>.',
};
const f = path.join(RES, 'assets/projecthero/lang/en_us.json');
let s = fs.readFileSync(f, 'utf8');
const nl = s.includes('\r\n') ? '\r\n' : '\n';
let lines = s.split(nl).filter(l => { const m = l.match(/^\s*"([^"]+)"\s*:/); return !(m && m[1] in LANG); });
const at = lines.findIndex(l => l.includes('"projecthero.hero_tier.adam_warlock"'));
lines.splice(at, 0, ...Object.entries(LANG).map(([k, v]) => `  ${JSON.stringify(k)}: ${JSON.stringify(v)},`));
s = lines.join(nl);
JSON.parse(s);
fs.writeFileSync(f, s);

const D = path.join(RES, 'data/projecthero');
const item = i => ({ item: 'minecraft:' + i });
const PIECES = {
	helmet: [['LPL', 'B B'], { L: item('leather'), P: item('pink_dye'), B: item('black_dye') }],
	chestplate: [['L L', 'PBP', 'LLL'], { L: item('leather'), P: item('pink_dye'), B: item('black_dye') }],
	leggings: [['LLL', 'P B', 'L L'], { L: item('leather'), P: item('pink_dye'), B: item('black_dye') }],
	boots: [['L L', 'I I'], { L: item('leather'), I: item('iron_ingot') }],
};
for (const [p, [pattern, key]] of Object.entries(PIECES)) {
	const id = 'gambit_suit_' + p, w = (file, o) => fs.writeFileSync(file, JSON.stringify(o, null, 2) + '\n');
	w(path.join(D, 'recipe', id + '.json'), { type: 'minecraft:crafting_shaped', category: 'equipment', pattern, key, result: { id: 'projecthero:' + id, count: 1 } });
	const adv = JSON.parse(fs.readFileSync(path.join(D, 'advancement/recipes/gyro_suit_coat.json'), 'utf8').replace(/gyro_suit_coat/g, id));
	w(path.join(D, 'advancement/recipes', id + '.json'), adv);
	w(path.join(RES, 'assets/projecthero/models/item', id + '.json'), { parent: 'minecraft:item/generated', textures: { layer0: 'projecthero:item/' + id } });
}
