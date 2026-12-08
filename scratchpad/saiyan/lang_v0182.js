// v0.18.2 Saiyan forms: every changed or new Saiyan line in en_us.json, key by key (safe to run again after a merge).
// Run from the repo root.
const fs = require('fs');
const F = 'src/main/resources/assets/projecthero/lang/en_us.json';
let text = fs.readFileSync(F, 'utf8');
const crlf = text.includes('\r\n');
let lines = text.replace(/\r\n/g, '\n').split('\n');

const A = 'projecthero.saiyan.ability.', M = 'message.projecthero.saiyan.', G = 'projecthero.guide.saiyan.', H = 'hud.projecthero.saiyan.',
	F_ = 'projecthero.saiyan.form.', W = 'screen.projecthero.saiyan.form_wheel';
const gone = [
	...['kaioken', 'kaioken.desc', 'kaioken.row', 'super_saiyan', 'super_saiyan.desc', 'martial', 'martial.desc', 'strong', 'strong.desc', 'dash', 'dash.desc',
		'aoe', 'aoe.desc', 'aoe2', 'aoe2.desc', 'utility', 'utility.desc', 'utility2', 'utility2.desc'].map(k => A + k),
	...['rage', 'kaioken', 'zenkai'].map(k => H + k),
	...['rage_full', 'rage_not_full', 'already_ssj', 'locked_out', 'ssj_over', 'kaioken_on', 'kaioken_off', 'kaioken_spent', 'kaioken_ssj', 'kaioken_cooldown',
		'kaioken_weak', 'strong_foe', 'ui_unlocked', 'ui_unlocked_hint', 'ui_already', 'ui_exhausted', 'ui_no_ki', 'ui_over', 'spirit_bomb.no_ki',
		'spirit_bomb.stalled'].map(k => M + k),
	...['rage', 'rage.body', 'kaioken', 'kaioken.body', 'strong', 'strong.body'].map(k => G + k),
	F_ + 'ultra'];

const set = {};
const put = (prefix, o) => { for (const k in o) set[prefix + k] = o[k]; };
put(F_, {
	'base': 'Base', 'base.short': 'Base',
	'kaioken_1': 'Kaioken', 'kaioken_1.short': 'Kaio I',
	'kaioken_2': 'Kaioken II', 'kaioken_2.short': 'Kaio II',
	'kaioken_3': 'Kaioken III', 'kaioken_3.short': 'Kaio III',
	'ssj': 'Super Saiyan', 'ssj.short': 'SSJ',
	'ssj_full': 'Full Power Super Saiyan', 'ssj_full.short': 'Full SSJ',
	'ssj2': 'Super Saiyan 2', 'ssj2.short': 'SSJ2',
	'ssj3': 'Super Saiyan 3', 'ssj3.short': 'SSJ3',
	'ssj4': 'Super Saiyan 4', 'ssj4.short': 'SSJ4',
	'ssg': 'Super Saiyan God', 'ssg.short': 'God',
	'ssb': 'Super Saiyan Blue', 'ssb.short': 'Blue',
	'ssb_kaioken': 'Super Saiyan Blue Kaioken', 'ssb_kaioken.short': 'Blue Kaio',
	'ui_sign': 'Ultra Instinct -Sign-', 'ui_sign.short': 'Sign',
	'mastered_ui': 'Mastered Ultra Instinct', 'mastered_ui.short': 'Ultra',
	'great_ape': 'Great Ape', 'great_ape.short': 'Ape',
	'golden_great_ape': 'Golden Great Ape', 'golden_great_ape.short': 'Gold Ape'
});
put(A, {
	'combo': 'Punch Combo',
	'combo.desc': 'Four quick punches and kicks (7 to 14 damage each), then a spinning kick (11 to 22) that knocks them back.',
	'rush': 'Saiyan Rush',
	'rush.desc': 'Dash 6 blocks into a four-hit combo: 20 to 40 damage in all, the last hit knocks back. Free. 4 s cooldown. Several forms change it.',
	'meteor': 'Meteor Strike',
	'meteor.desc': 'Kick an enemy 8 blocks up, vanish, reappear above them and slam them back down: 18 to 36 damage in all. 15 Ki, 10 s cooldown.',
	'ki_blast': 'Ki Blast Volley',
	'ki_blast.desc': 'One tap fires 6 homing Ki blasts in 1.5 seconds, 4 to 8 damage each. 3 Ki a blast, 6 s cooldown.',
	'beam': 'Kamehameha',
	'beam.desc': 'Hold up to 3 seconds, release to fire. Its size, range and damage grow with the charge: 30 to 60 when full. It breaks weak blocks (leaves, glass, dirt) and clashes with other beams. 20 to 60 Ki, 18 s cooldown.',
	'blink': 'Instant Transmission',
	'blink.desc': 'Appear behind the creature you are looking at, up to 30 blocks away. Only to a safe spot. 10 Ki, 8 s cooldown.',
	'afterimage': 'Afterimage',
	'afterimage.desc': 'A 5-block dodge the way you are moving (backwards if you stand still). The image you leave behind draws mobs for 3 seconds. 8 Ki, 6 s cooldown.',
	'kiai': 'Kiai Burst',
	'kiai.desc': 'A shout that hits everyone within 5 blocks for 10 to 20, throws them back and destroys projectiles. 10 Ki, 8 s cooldown.',
	'breaker': 'Earth Breaker',
	'breaker.desc': 'Leap up and drive your fist into the ground: 16 to 32 damage to everyone within 7 blocks, and they are launched. 15 Ki, 12 s cooldown.',
	'spirit_bomb': 'Spirit Bomb',
	'spirit_bomb.desc': 'Hold up to 6 seconds, release to throw. You can\'t move while it gathers life from the animals, villagers, allies and crops around you (none of them are harmed). More life, bigger bomb: 100 to 200 damage at full size, half that with no life near. 50 Ki, 60 s cooldown.',
	'flare': 'Solar Flare',
	'flare.desc': 'A flash that blinds and stuns everyone within 10 blocks who can see you, for 3 seconds. Bosses resist it. 12 Ki, 20 s cooldown.',
	'charge': 'Charge Ki',
	'charge.desc': 'Hold to charge: 5 Ki a second, then 10, then 15 the longer you hold. You can\'t move or attack while charging.',
	'flight': 'Flight',
	'flight.desc': 'Take off or drop. Fly where you look, Sprint to go faster. 1 Ki a second. Double-tapping jump in the air works too.',
	'next_form': 'Next form',
	'next_form.desc': 'Tap for the next form in your current line. From Base it starts the line you last picked on the wheel.',
	'form_wheel': 'Hold: form wheel',
	'form_wheel.desc': 'Every form you have unlocked. Point at one and let go. Skipping forms you haven\'t mastered costs 20 Ki more for each.',
	'power_down': 'Back to Base',
	'power_down.desc': 'Let go of your form. Free. (In Base, Shift+H opens the power wheel.)',
	'ape_stomp': 'Stomp', 'ape_pound': 'Ground Pound', 'ape_blast': 'Mouth Blast', 'ape_leap': 'Leap', 'ape_beat': 'Chest Beat'
});
put(H, { 'ki': 'Ki', 'exhausted': 'Exhausted', 'strong_foe': 'Stronger foe', 'ki_rate': '%s Ki/s', 'hp_rate': '%s HP/s', 'no_tail': 'No tail' });
put(M, {
	'acquired_hint': 'Tap H for your next form, hold H for the form wheel, Shift+H for Base. Hold V to charge Ki, Shift+V to fly. Hold Left Alt for every move.',
	'already_form': 'You are already in %s',
	'exhausted': 'Too exhausted to transform (%ss)',
	'need_tail': 'You need your tail for Super Saiyan 4',
	'ui_from_blue': 'Ultra Instinct can only be reached from Super Saiyan Blue',
	'ui_health': 'Ultra Instinct needs you below 30% health',
	'mui_from_sign': 'Mastered Ultra Instinct can only be reached from Ultra Instinct -Sign-',
	'form_ki': '%s needs %s Ki',
	'top_form': 'This line goes no higher. Hold H for your other forms',
	'power_down': 'You power down',
	'out_of_ki': 'Out of Ki! Exhausted for 15 seconds',
	'ape_wild': 'The ape won\'t listen. It has to run its course',
	'moon': 'The full moon calls... Shift+H to resist',
	'moon_resisted': 'You tear your eyes away from the moon',
	'tail_back': 'Your tail has grown back',
	'tail_lost': 'Your tail has been cut off! It grows back in a day',
	'zenkai': 'ZENKAI! You survived, and your maximum Ki rises to %s',
	'kit.no_room': 'There is no safe spot there',
	'unlocked': 'New form: %s',
	'locked.kaioken_1': 'You haven\'t unlocked Kaioken', 'locked.kaioken_2': 'You haven\'t unlocked Kaioken II', 'locked.kaioken_3': 'You haven\'t unlocked Kaioken III',
	'locked.ssj': 'Something has to make you snap: near death against a boss, or losing a friend or pet',
	'locked.ssj_full': 'Full Power needs 30 minutes in Super Saiyan',
	'locked.ssj2': 'Defeat the Wither as a Super Saiyan to reach Super Saiyan 2',
	'locked.ssj3': 'Super Saiyan 3 needs 15 minutes in Super Saiyan 2',
	'locked.ssj4': 'Super Saiyan 4 comes to a Saiyan who outlasts the Golden Great Ape',
	'locked.ssg': 'Super Saiyan God needs the God Ritual or a Divine Ki Core',
	'locked.ssb': 'Super Saiyan Blue needs 5 minutes in Super Saiyan God',
	'locked.ssb_kaioken': 'Use Kaioken III once to carry Kaioken into Blue',
	'locked.ui_sign': 'There is a calm beyond this that you haven\'t found',
	'locked.mastered_ui': 'Dodge 100 attacks in Ultra Instinct -Sign- to master it',
	'locked.great_ape': 'Only a full moon can do that', 'locked.golden_great_ape': 'Only a full moon can do that',
	'unlocked.ssj': 'Your rage broke a limit. H now starts Super Saiyan. Hold H to choose Kaioken instead.',
	'unlocked.ssj_full': 'It feels natural now. It replaces Super Saiyan: it costs almost nothing, and your Ki comes back while you are in it.',
	'unlocked.ssj2': 'Tap H as a Super Saiyan. Your hits throw lightning at nearby enemies and can crit.',
	'unlocked.ssj3': 'Tap H in Super Saiyan 2. Saiyan Rush now ends in the Dragon Fist. You fly 20%% slower.',
	'unlocked.ssj4': 'Hold H and pick it. It needs your tail. A red 10x Kamehameha, claws, +8 armour, and you heal next to enemies.',
	'unlocked.ssg': 'Hold H and pick it. Your Ki attacks ignore 40%% of armour, you heal, and distant mobs can\'t sense you.',
	'unlocked.ssb': 'Tap H in Super Saiyan God. Piercing blasts, the God Kamehameha and cheaper moves.',
	'unlocked.ssb_kaioken': 'Tap H in Super Saiyan Blue. Faster, with much shorter cooldowns, but it burns your health and nothing can heal you.',
	'unlocked.ui_sign': 'Your body moves before you can think. Tap H in Super Saiyan Blue while below 30%% health.',
	'unlocked.mastered_ui': 'The calm is yours. Tap H in Ultra Instinct -Sign-.',
	'core_known': 'You already carry divine Ki', 'core_not_saiyan': 'Only a Saiyan can take in divine Ki'
});
put(W, {
	'': 'Saiyan forms', '.keep': 'Current form', '.base': 'Power down', '.free': 'Free', '.cost': '%s Ki', '.drain': '%s Ki/s', '.drain_hp': '%s Ki/s, %s HP/s',
	'.hint': 'Point and let go of H. Centre: keep your form.',
	'.desc.base': 'Your Ki comes back on its own, 2 a second.',
	'.desc.kaioken_1': '10% faster. Saiyan Rush hits 6 times and comes back 30% sooner.',
	'.desc.kaioken_2': '20% faster. Saiyan Rush hits 6 times and comes back 30% sooner.',
	'.desc.kaioken_3': '30% faster. Saiyan Rush hits 6 times and comes back 30% sooner.',
	'.desc.ssj': '50% knockback resistance. Ki blasts fly 25% faster.',
	'.desc.ssj_full': 'Your Ki comes back while you are in it. 50% knockback resistance, faster Ki blasts, no extra hunger.',
	'.desc.ssj2': 'Melee hits chain lightning to 3 nearby enemies and have a 15% chance to crit.',
	'.desc.ssj3': 'Saiyan Rush ends in the Dragon Fist, piercing everyone along 12 blocks. Flight is 20% slower.',
	'.desc.ssj4': 'Red 10x Kamehameha, clawing Rush, +8 armour, heals you while an enemy is within 4 blocks. Needs your tail.',
	'.desc.ssg': 'Ki attacks ignore 40% of armour, slow healing, and mobs further than 16 blocks can\'t target you.',
	'.desc.ssb': 'Ki blasts pierce, the God Kamehameha, and moves cost 30% less Ki.',
	'.desc.ssb_kaioken': 'Cooldowns 40% shorter, 30% faster. You can\'t heal and take 20% more damage.',
	'.desc.ui_sign': 'You dodge 40% of melee hits and projectiles on your own.',
	'.desc.mastered_ui': 'You dodge 70% and answer each dodge with a punch. Saiyan Rush hits 8 times, Kiai Burst becomes the Silver Dragon Flash.'
});
put(G, {
	'body': 'A warrior race that grows stronger in battle. Your Ki pays for every move and every form, and the forms go a long way up.',
	'traits.body': 'While you have the power: 40 max health, 30% faster movement and attacks, 30% knockback resistance, a 2-block jump, slow natural healing and no fall damage under 20 blocks. Hunger drains 25% faster.',
	'ki.body': 'Your Ki bar holds 200 and refills at 2 a second in Base. It does not refill on its own while you are transformed (Full Power Super Saiyan is the exception), so hold V to charge. Run out while transformed and you drop to Base, Exhausted for 15 seconds: slower, weaker, unable to transform, and Ki returns at half speed.',
	'power': 'Power %',
	'power.body': 'Each form has a Power %, shown on your HUD. Every move has a lowest and a highest damage: Base deals the lowest, Mastered Ultra Instinct the highest, and the other forms sit in between. Knockback grows with it too.',
	'hunger': 'Battle Hunger',
	'hunger.body': 'Landing melee hits gives Ki: 2 a hit, 4 for a finishing blow. While transformed it pays at most once every 2 seconds.',
	'zenkai': 'Zenkai',
	'zenkai.body': 'Fall below 10% health in a fight and live through it, and your maximum Ki rises by 5 for good, up to +100. Once every 10 minutes.',
	'flight.body': 'Shift+V, or double-tap jump in the air. Fly where you look and Sprint to go faster. It costs 1 Ki a second.',
	'changing': 'Changing form',
	'changing.body': 'Tap H for the next form in your line, hold H for the wheel, Shift+H for Base. Entering a form throws nearby enemies back 4 blocks and makes you invulnerable for 1 second (at most once every 10 seconds). Skipping a form on the wheel costs 20 Ki more than climbing, unless you have mastered it. Going back down a line is free.',
	'kaioken': 'Kaioken I, II and III (15, 25, 35%)',
	'kaioken.body': 'Yours from the start. Each step is 10% faster, and Saiyan Rush hits 6 times and comes back 30% sooner. Costs 10, 20 and 30 Ki, then 2, 4 and 6 Ki and 0.5, 1 and 1.5 health a second. The burn stops at 1 heart and never kills you.',
	'ssj': 'Super Saiyan (30%)',
	'ssj.body': 'Awakens when you fall below 25% health fighting a boss, or when a pet or an allied player dies within 16 blocks. 50% knockback resistance and faster Ki blasts. 20 Ki, then 1 a second. After 30 minutes in it, it becomes Full Power Super Saiyan (35%): 10 Ki, a quarter of a Ki a second, and your Ki refills while you use it.',
	'ssj2': 'Super Saiyan 2 (45%)',
	'ssj2.body': 'Defeat the Wither as a Super Saiyan. Melee hits chain lightning to 3 enemies within 4 blocks, and 15% of them crit. 30 Ki, then 1.5 a second.',
	'ssj3': 'Super Saiyan 3 (60%)',
	'ssj3.body': 'Spend 15 minutes in Super Saiyan 2. Saiyan Rush ends in the Dragon Fist: a golden dragon that pierces everyone along 12 blocks. You fly 20% slower. 50 Ki, then 2.25 a second.',
	'ssg': 'Super Saiyan God (70%)',
	'ssg.body': 'Use a Divine Ki Core (a nether star ringed by 8 gold blocks), or hold the God Ritual: you and 2 other Saiyans, one on each side of you within 6 blocks, all charge Ki for 5 seconds. Ki attacks ignore 40% of armour, you heal 1 health every 3 seconds, and mobs more than 16 blocks away can\'t target you. 40 Ki, then 2.5 a second.',
	'ssb': 'Super Saiyan Blue (80%)',
	'ssb.body': 'Spend 5 minutes in Super Saiyan God. Ki blasts pierce, your beam becomes the God Kamehameha, and moves cost 30% less Ki. 15 Ki, then 3 a second.',
	'ssb_kaioken': 'Super Saiyan Blue Kaioken (90%)',
	'ssb_kaioken.body': 'Once you have used Kaioken III, tap H in Blue. Cooldowns are 40% shorter and you are 30% faster, but nothing can heal you and you take 20% more damage. 15 Ki, then 4 Ki and 1.5 health a second.',
	'calm.body': 'Legends say a Saiyan who has touched Blue, pushed to the very edge by a far stronger enemy and still standing, can find a calm beyond anger.',
	'moon': 'The full moon',
	'moon.body': 'Look at a full moon for 3 seconds at night and a Saiyan with a tail becomes a Great Ape (50%) for a minute, once every 5 minutes. Shift+H while looking resists it, and it can\'t be ended early. From Full Power Super Saiyan, with 60 Ki, it is the Golden Great Ape (65%) for 45 seconds instead, once every 10 minutes. A sword or axe hit of 10 or more cuts off an ape\'s tail. It grows back after a day.',
	'ssj4': 'Super Saiyan 4 (65%)',
	'ssj4.body': 'Last the full 45 seconds as a Golden Great Ape. It needs your tail. A wider, longer, red 10x Kamehameha, a clawing Saiyan Rush, +8 armour, and 1 health every 2 seconds while an enemy is within 4 blocks. 50 Ki, then 2.5 a second.',
	'landing.body': 'Come down fast from flight and you land like a hero: one knee and a fist into the ground, a burst of Ki in your form\'s colour and a crater of dust. It never takes fall damage and breaks no blocks.',
	'tail.body': 'Every Saiyan has a furry monkey tail that sways, streams back when you run and swings with every turn. It changes colour with your form. Only seen in third person.',
	'commands.body': 'Operators: /projecthero power tune saiyan unlock_all, reset, form <name>, ki <amount>, zenkai <0-100>, tail on or off, rest (cooldowns and exhaustion off).'
});
put('', {
	'item.projecthero.divine_ki_core': 'Divine Ki Core',
	'item.projecthero.divine_ki_core.desc1': 'Use as a Saiyan to unlock Super Saiyan God.',
	'item.projecthero.divine_ki_core.desc2': 'Warm, and perfectly still.',
	'subtitles.projecthero.saiyan_wave': 'Kiai Burst',
	'subtitles.projecthero.saiyan_rain_shot': 'Ki blast fires'
});

const keyOf = l => (l.match(/^\s*"((?:[^"\\]|\\.)+)"\s*:/) || [])[1];
const seen = new Set();
lines = lines.filter(l => !gone.includes(keyOf(l)) || keyOf(l) in set);
lines = lines.map(l => {
	const k = keyOf(l);
	if (k === undefined || !(k in set)) return l;
	seen.add(k);
	return `  ${JSON.stringify(k)}: ${JSON.stringify(set[k])}${l.trimEnd().endsWith(',') ? ',' : ''}`;
});
const at = lines.findIndex(l => keyOf(l) === 'hud.projecthero.saiyan.ki');
lines.splice(at, 0, ...Object.keys(set).filter(k => !seen.has(k)).map(k => `  ${JSON.stringify(k)}: ${JSON.stringify(set[k])},`));
text = lines.join('\n');
JSON.parse(text);
fs.writeFileSync(F, crlf ? text.replace(/\n/g, '\r\n') : text);
console.log('set', Object.keys(set).length, 'new', Object.keys(set).length - seen.size);
