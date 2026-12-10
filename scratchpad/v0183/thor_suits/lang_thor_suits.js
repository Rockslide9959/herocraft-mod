// v0.18.3 Thor suit choice: en_us.json keys, merged key by key (sets existing keys in place, inserts new ones after an anchor key).
//   node scratchpad/v0183/thor_suits/lang_thor_suits.js
const fs = require('fs');
const path = require('path');
const FILE = path.resolve(__dirname, '../../../src/main/resources/assets/projecthero/lang/en_us.json');
const raw = fs.readFileSync(FILE, 'utf8');
const crlf = raw.includes('\r\n'); // the checkout may be CRLF (autocrlf): work on LF, write back the same way
let text = raw.replace(/\r\n/g, '\n');
const nl = '\n';
const SET = {
	'screen.projecthero.thor_weapons.title': "Thor's Weapons & Suit",
	'projecthero.thor.ability.weapon_select': 'Weapons & Suit',
	'projecthero.guide.thor.ability.weapon_select': "Opens Thor's screen, with two tabs. Weapons: Mjolnir and Stormbreaker, each with an Active / Inactive switch. Only Active weapons answer R: switch one off and R never calls it, even when it is the closer or the only one bound to you -- the other is then called on its own. Switch both off and R calls nothing (it tells you so). Both start Active. Suit: pick the look of Thor's Armour -- Classic, Infinity War (black armour, a maroon cape and glowing lightning eyes) or Thor (2012) (the navy tunic with silver discs and a red cape). Every suit has the same protection and powers; the cape is a real cloth cape that swings and streams in flight. Your choices are kept through relogging and death, and everyone sees the suit you picked.",
};
const ADD_AFTER = [
	['screen.projecthero.thor_weapons.footer', {
		'screen.projecthero.thor_weapons.tab_weapons': 'Weapons',
		'screen.projecthero.thor_weapons.tab_suit': 'Suit',
		'screen.projecthero.thor_weapons.suit_intro': "Choose the look of Thor's Armour (H). It only changes how you look: every suit has the same protection and powers. Everyone sees the suit you pick.",
		'screen.projecthero.thor_weapons.suit_worn': 'Wearing',
		'screen.projecthero.thor_weapons.suit.classic': 'Classic',
		'screen.projecthero.thor_weapons.suit.classic.desc': 'The winged helmet, the dark tunic with its blue discs, and a crimson cape.',
		'screen.projecthero.thor_weapons.suit.infinity_war': 'Infinity War',
		'screen.projecthero.thor_weapons.suit.infinity_war.desc': 'Black battle armour and a deep maroon cape. Your eyes glow with lightning, even in the dark.',
		'screen.projecthero.thor_weapons.suit.thor_2012': 'Thor (2012)',
		'screen.projecthero.thor_weapons.suit.thor_2012.desc': 'The navy tunic with silver discs, bare arms with bracers, and a red cape.',
	}],
	['message.projecthero.thor.weapon_select.inactive', {
		'message.projecthero.thor.suit_select': "Thor's Armour: %s.",
	}],
];
const esc = v => JSON.stringify(v);
const lineRe = k => new RegExp('^([ \\t]*)' + esc(k).replace(/[.*+?^${}()|[\]\\]/g, '\\$&') + ':\\s*(".*?(?<!\\\\)")(,?)[ \\t]*$', 'm');
for (const [k, v] of Object.entries(SET)) {
	const re = lineRe(k);
	if (!re.test(text)) throw new Error('missing key ' + k);
	text = text.replace(re, (m, ind, old, comma) => ind + esc(k) + ': ' + esc(v) + comma);
}
for (const [anchor, keys] of ADD_AFTER) {
	const re = lineRe(anchor);
	const m = text.match(re);
	if (!m) throw new Error('missing anchor ' + anchor);
	let block = '';
	for (const [k, v] of Object.entries(keys)) {
		if (lineRe(k).test(text)) { text = text.replace(lineRe(k), (mm, ind, old, comma) => ind + esc(k) + ': ' + esc(v) + comma); continue; }
		block += nl + m[1] + esc(k) + ': ' + esc(v) + ',';
	}
	if (!block) continue;
	const idx = m.index + m[0].length;
	// the anchor keeps its comma (it is never the last key here); the new lines follow it
	if (m[3] !== ',') throw new Error('anchor is the last key: ' + anchor);
	text = text.slice(0, idx) + block + text.slice(idx);
}
JSON.parse(text);
fs.writeFileSync(FILE, crlf ? text.replace(/\n/g, '\r\n') : text);
console.log('ok');
