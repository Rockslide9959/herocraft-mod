// v0.18.2 Gambit (v0.18.7 rework: Super Soldier's body, Shift moves, diamond suit, Royal Flush open): writes his lang keys into en_us.json (key by key, after Adam Warlock's) and his suit's models, recipes and recipe unlocks.
const fs = require('fs'), path = require('path');
const RES = path.join(__dirname, '../../src/main/resources');
const LANG = {
	'projecthero.hero_tier.gambit': 'Gambit',
	'projecthero.squad.identity.gambit': 'Gambit',
	'item.projecthero.gambit_suit_helmet': 'Gambit\'s Head Piece',
	'item.projecthero.gambit_suit_chestplate': 'Gambit\'s Trench Coat',
	'item.projecthero.gambit_suit_leggings': 'Gambit\'s Trousers',
	'item.projecthero.gambit_suit_boots': 'Gambit\'s Boots',
	'item.projecthero.gambit_suit.tooltip': 'Diamond-strong armour. Anyone can wear it.',
	'item.projecthero.gambit_suit.tooltip.set': 'Full set on Gambit: Kinetic Charge fills 30% faster.',
	'entity.projecthero.gambit_card': 'Charged Card',
	'entity.projecthero.gambit_charged_item': 'Charged Item',
	'entity.projecthero.gambit_charged_block': 'Charged Block',
	'message.projecthero.gambit.title': 'Gambit',
	'message.projecthero.gambit.subtitle': 'Everything you touch can go off.',
	'message.projecthero.gambit.acquired': 'You are Gambit. The cards hum in your hand.',
	'message.projecthero.gambit.hint': 'Keep moving: it fills your Kinetic Charge and makes you hard to hit. Every key has a Shift move too. Hold Left-Alt for your moves.',
	'message.projecthero.gambit.no_charge': 'Not enough Kinetic Charge. Keep moving!',
	'message.projecthero.gambit.nothing_to_charge': 'Nothing here to charge',
	'message.projecthero.gambit.no_hold': 'The charge won\'t take hold of that block',
	'hud.projecthero.gambit.title': 'Gambit',
	'hud.projecthero.gambit.charge': 'Kinetic',
	'hud.projecthero.gambit.ace_in': 'Ace in %s',
	'hud.projecthero.gambit.ace_next': 'Ace next!',
	'hud.projecthero.gambit.duo': 'Rogue +10%%',
	'hud.projecthero.gambit.suit': 'Suit +30%%',
	'hud.projecthero.gambit.volley_hold': 'Shift+hold: Card Volley',
	'projecthero.gambit.ability.charged_cards': 'Charged Cards',
	'projecthero.gambit.ability.charged_cards.desc': 'Tap: throw a charged card for 8 damage, free. Hold for half a second and let go: a fan of five, 7 damage each, up to three on one target. The fan costs 12 charge.',
	'projecthero.gambit.ability.bo_staff': 'Bo Staff',
	'projecthero.gambit.ability.bo_staff.desc': 'A three-hit combo: 8, 8 and 14. The third hit slams the ground with a kinetic blast that throws everyone near back (7 to those the staff missed). Free.',
	'projecthero.gambit.ability.pickup': '52 Pickup',
	'projecthero.gambit.ability.pickup.desc': 'Throws the whole deck. The cards home in on what you\'re looking at and the threats ahead of you, 2 damage each, up to 36 on one target. 45 charge, 14 s cooldown.',
	'projecthero.gambit.ability.cajun_vault': 'Cajun Vault',
	'projecthero.gambit.ability.cajun_vault.desc': 'Vault over your staff the way you\'re moving. Nothing hits you in the air and the landing doesn\'t hurt. Four cards stay behind and explode for 7 each. 10 charge, 5 s cooldown.',
	'projecthero.gambit.ability.charge_object': 'Charge Object',
	'projecthero.gambit.ability.charge_object.desc': 'Holding something that stacks: charge one and throw it, 16 damage in 3 blocks. It\'s used up. 10 charge, 3 s cooldown. Otherwise (or with Shift): charge the block you\'re looking at, up to 16 blocks away. It explodes after 1.5 s for 20 damage in 3.5 blocks. 15 charge, 5 s cooldown. Never works on chests and other blocks with something in them, very hard blocks, or where you can\'t build.',
	'projecthero.gambit.ability.royal_flush': 'Royal Flush',
	'projecthero.gambit.ability.royal_flush.desc': 'Draw the Ten, Jack, Queen, King and Ace of Hearts and throw them one after another: 6, 7, 8, 9 and 10, 40 in all, with half as much to anyone close to the hit. 60 charge, 45 s cooldown.',
	'projecthero.gambit.ability.piercing_card': 'Piercing Card',
	'projecthero.gambit.ability.piercing_card.desc': 'Shift+R tap: a slower, heavier card that goes through up to three creatures in a line, 11.5 damage each. Free, 1.5 s cooldown.',
	'projecthero.gambit.ability.card_volley': 'Card Volley',
	'projecthero.gambit.ability.card_volley.desc': 'Shift+R held for half a second, then let go: three cards one after another that home in on what you\'re looking at, 8 damage each. 12 charge, 1.5 s cooldown (shared with the Piercing Card).',
	'projecthero.gambit.ability.staff_sweep': 'Staff Sweep',
	'projecthero.gambit.ability.staff_sweep.desc': 'Shift+G: spin all the way round with the staff out. Everything within 4 blocks takes 12.5 and is knocked back. Free, 5 s cooldown.',
	'projecthero.gambit.ability.house_of_cards': 'House of Cards',
	'projecthero.gambit.ability.house_of_cards.desc': 'Shift+Z: a ring of 24 cards bursts out all round you, 4 damage each, up to 12 on one target. For when they have you surrounded. 30 charge, 10 s cooldown.',
	'projecthero.gambit.ability.back_vault': 'Back Vault',
	'projecthero.gambit.ability.back_vault.desc': 'Shift+X: the Cajun Vault straight backwards, away from where you\'re looking. The four cards stay in front of you. 10 charge, shares the vault\'s 5 s cooldown.',
	'projecthero.gambit.ability.charge_block': 'Charge Block',
	'projecthero.gambit.ability.charge_block.desc': 'Shift+V: always the block you\'re looking at, even with something in your hand. 15 charge, 5 s cooldown.',
	'projecthero.gambit.ability.ace_of_spades': 'Ace of Spades',
	'projecthero.gambit.ability.ace_of_spades.desc': 'Shift+C: hold one big card up while it charges, then throw it at what you\'re looking at: 30 damage, and half as much to everyone close to the hit. 35 charge, 20 s cooldown.',
	'projecthero.guide.gambit': 'Gambit',
	'projecthero.guide.gambit.tier': 'Mutant, Hero-Tier Primary power',
	'projecthero.guide.gambit.body': 'Remy LeBeau, the Ragin\' Cajun. He fills things with kinetic energy until they explode: playing cards, mostly. He fights like a Super Soldier, hits a little harder and is very hard to hit. Stay at card-throwing distance and never stand still.',
	'projecthero.guide.gambit.getting_head': 'Getting it',
	'projecthero.guide.gambit.getting_text': 'Use an X-Gene. It wakes one of the Mutant powers: Gambit, Rogue or Wolverine.',
	'projecthero.guide.gambit.body_head': 'A Super Soldier\'s body, and hard to hit',
	'projecthero.guide.gambit.body_text': 'The same body as the Super Soldier: 50% faster, 5 more hearts, jumps over a two-block wall, Resistance I, Regeneration I and Speed I, 30% less damage from everything, heals out of combat, and Poison and Nausea never take hold. Your punches do 5.75. While you\'re moving, 45% of attacks miss you. From an attacker within 4 blocks only 20% miss, so don\'t let them get on top of you.',
	'projecthero.guide.gambit.charge_head': 'Kinetic Charge',
	'projecthero.guide.gambit.charge_text': 'The pink bar fills as you move, and every dodge adds 12. Standing still gives nothing. The bigger moves spend it. The full Gambit suit makes it fill 30% faster.',
	'projecthero.guide.gambit.lucky_head': 'Lucky Draw',
	'projecthero.guide.gambit.lucky_text': 'Every tenth card you throw is an Ace and does double damage. The HUD counts down to it. Royal Flush cards don\'t count.',
	'projecthero.guide.gambit.royal_head': 'Shift moves',
	'projecthero.guide.gambit.royal_text': 'Every key has a second move with Shift held, listed under Controls. All of them, Royal Flush included, are yours from the start.',
	'projecthero.guide.gambit.rogue_head': 'With Rogue',
	'projecthero.guide.gambit.rogue_text': 'In the same squad and within 16 blocks of each other, Rogue and Gambit both do 10% more damage. Her bare touch still hurts him.',
	'projecthero.guide.gambit.suit_head': 'The suit',
	'projecthero.guide.gambit.suit_text': 'A long brown leather trench coat that sways as you move, open over a purple shirt, with grey trousers, gloves and the navy cowl. Your own face and hair show through it. Craft them from leather, dye and diamonds. They protect like diamond armour and anyone can wear them; on Gambit the full set makes his Kinetic Charge fill 30% faster. You never have to wear it.',
	'projecthero.guide.gambit.controls': 'Controls',
	'projecthero.guide.gambit.commands': 'Commands',
	'projecthero.guide.gambit.commands.body': 'Cheats: /projecthero power tune gambit charge <0-100>, or cooldowns.',
};
const f = path.join(RES, 'assets/projecthero/lang/en_us.json');
let s = fs.readFileSync(f, 'utf8');
const nl = s.includes('\r\n') ? '\r\n' : '\n';
// v0.18.7: keys no longer used (the Master Mold lock)
const GONE = ['message.projecthero.gambit.hint_open', 'message.projecthero.gambit.royal_locked', 'message.projecthero.gambit.royal_unlocked',
	'message.projecthero.gambit.royal_unlocked.sub', 'hud.projecthero.gambit.locked'];
let lines = s.split(nl).filter(l => { const m = l.match(/^\s*"([^"]+)"\s*:/); return !(m && (m[1] in LANG || GONE.includes(m[1]))); });
const at = lines.findIndex(l => l.includes('"projecthero.hero_tier.adam_warlock"'));
lines.splice(at, 0, ...Object.entries(LANG).map(([k, v]) => `  ${JSON.stringify(k)}: ${JSON.stringify(v)},`));
s = lines.join(nl);
JSON.parse(s);
fs.writeFileSync(f, s);

const D = path.join(RES, 'data/projecthero');
const item = i => ({ item: 'minecraft:' + i });
const PIECES = {
	// v0.18.7: diamond-level, so diamonds (12 in all, half of a diamond set's) with the leather and dye
	helmet: [['LPL', 'D D'], { L: item('leather'), P: item('pink_dye'), D: item('diamond') }],
	chestplate: [['D D', 'PBP', 'DLD'], { L: item('leather'), P: item('pink_dye'), B: item('black_dye'), D: item('diamond') }],
	leggings: [['DLD', 'P B', 'D D'], { L: item('leather'), P: item('pink_dye'), B: item('black_dye'), D: item('diamond') }],
	boots: [['L L', 'D D'], { L: item('leather'), D: item('diamond') }],
};
for (const [p, [pattern, key]] of Object.entries(PIECES)) {
	const id = 'gambit_suit_' + p, w = (file, o) => fs.writeFileSync(file, JSON.stringify(o, null, 2) + '\n');
	w(path.join(D, 'recipe', id + '.json'), { type: 'minecraft:crafting_shaped', category: 'equipment', pattern, key, result: { id: 'projecthero:' + id, count: 1 } });
	const adv = JSON.parse(fs.readFileSync(path.join(D, 'advancement/recipes/gyro_suit_coat.json'), 'utf8').replace(/gyro_suit_coat/g, id));
	// v0.18.7: unlocked by a diamond as well as by leather
	adv.criteria.has_diamond = { trigger: 'minecraft:inventory_changed', conditions: { items: [{ items: ['minecraft:diamond'] }] } };
	adv.requirements = [['has_leather', 'has_diamond', 'has_the_recipe']];
	w(path.join(D, 'advancement/recipes', id + '.json'), adv);
	w(path.join(RES, 'assets/projecthero/models/item', id + '.json'), { parent: 'minecraft:item/generated', textures: { layer0: 'projecthero:item/' + id } });
}
