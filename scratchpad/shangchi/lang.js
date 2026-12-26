// Adds / rewrites Shang-Chi's texts in en_us.json key by key (after the anchor line); never touches another key.
const fs = require('fs'), F = 'src/main/resources/assets/projecthero/lang/en_us.json';
const A = 'projecthero.shang_chi.ability.', K = 'projecthero.shang_chi.construct.', M = 'message.projecthero.shang_chi.', G = 'projecthero.guide.shang_chi';
const T = {
	'projecthero.hero_name.shang_chi': 'Shang-Chi', 'projecthero.hero_tier.shang_chi': 'Shang-Chi', 'projecthero.squad.identity.shang_chi': 'Shang-Chi',
	'projecthero.rogue.stolen.hero.shang_chi': 'Ring Throw',
	[M + 'title']: 'Shang-Chi', [M + 'subtitle']: 'The Ten Rings answer to you.',
	[M + 'acquired']: 'You are Shang-Chi. Five rings sit on each forearm. Hold Left-Alt for your moves, hold V for the Ring Wheel.',
	[M + 'no_rings']: 'Not enough rings on your arms', [M + 'no_target']: 'No target in reach', [M + 'too_strong']: 'Too strong to hold',
	[M + 'no_hook']: 'Nothing there to hook', [M + 'style.wind']: 'Wind style: faster, better dodges', [M + 'style.fist']: 'Iron Fist style: harder hits',
	'projecthero.shang_chi.style.wind': 'Wind', 'projecthero.shang_chi.style.fist': 'Iron Fist',
	[A + 'combo']: 'Kung Fu / hold: Ring Shots',
	[A + 'combo.desc']: 'Tap for a four-hit combo that ends in a blast of rings (13, 15, 18 and 21 damage, then 14 from the blast). Hold to shoot the rings one after another, 7 damage each. The more rings are on your arms, the harder you punch.',
	[A + 'whip']: 'Ring Whip', [A + 'whip.desc']: 'The rings of your right arm fly out as a chain and sweep everything in front of you, 7 blocks. 17 damage.',
	[A + 'throw']: 'Ring Throw', [A + 'throw.desc']: 'Every ring on your arms flies out, goes through enemies and comes back through them. 13 damage on the way out, 8 on the way back, 18 blocks.',
	[A + 'grab']: 'Ring Grab', [A + 'grab.desc']: 'A chain of rings catches the enemy you look at (20 blocks), pulls it in, and you kick it away. 24 damage. Bosses take the hit but stay where they are.',
	[A + 'palm']: 'Dragon Palm', [A + 'palm.desc']: 'Hold to gather the rings round your hands, let go for a shockwave 12 blocks long. 14 to 44 damage, full after 2 seconds.',
	[A + 'dragon']: 'The Great Protector', [A + 'dragon.desc']: 'All ten rings call a dragon of wind and water. It flies 30 blocks ahead through everyone in its way. 60 damage.',
	[A + 'dash']: 'Ring Dash / hold: Swing', [A + 'dash.desc']: 'Tap to burst the way you look. Hold to throw a chain of rings at a block and swing on it: Space shortens it, Sneak lets it out, let go of X to launch. Aimed at something high or far it pulls you there instead.',
	[A + 'steps']: 'Ring Steps', [A + 'steps.desc']: 'Run through the air on your rings for 3 seconds, up or down where you look. It ends in a flying kick: 24 damage.',
	[A + 'counter']: 'Counter', [A + 'counter.desc']: 'Cross your arms for a moment. A melee hit in that time does nothing, and the attacker is thrown over your shoulder. 26 damage.',
	[A + 'shield']: 'Ring Shield', [A + 'shield.desc']: 'Hold: the rings spin in front of you. Projectiles fly back to whoever shot them, and hits from the front do 70% less.',
	[A + 'style']: 'Switch style / hold: Ring Wheel', [A + 'style.desc']: 'Tap to switch style. Iron Fist hits harder. Wind runs and strikes faster and dodges further. Hold for the Ring Wheel. While a ring construct is out, a tap puts it away.',
	[A + 'wheel']: 'Ring Wheel', [A + 'stomp']: 'Stomp', [A + 'stomp.desc']: 'On the stilts: one stack comes down hard. 18 damage around it.',
	'screen.projecthero.shang_chi.wheel': 'Ring Wheel', 'screen.projecthero.shang_chi.wheel.hint': 'Let go to choose',
	[K + 'stilts']: 'Stilts', [K + 'stilts.desc']: 'Rings stack up under your feet and carry you over walls, water and enemies. Space makes them longer, Sneak shorter. R stomps.',
	[K + 'hook']: 'Grapple', [K + 'hook.desc']: 'The chain goes where you look: it pulls you to a block, or pulls an enemy or a dropped item to you.',
	[K + 'platform']: 'Platform', [K + 'platform.desc']: 'Stand on the rings and glide slowly, 40 seconds. Space goes up, Sneak goes down.',
	[K + 'cage']: 'Cage', [K + 'cage.desc']: 'The rings close round one enemy and hold it for 6 seconds, then crush it. 12 damage. Not for bosses.',
	[K + 'giant']: 'Giant Ring', [K + 'giant.desc']: 'The rings join into one huge ring that rolls ahead over every enemy. 22 damage.',
	[K + 'saw']: 'Ring Saw', [K + 'saw.desc']: 'A spinning wheel of rings cuts where you look for 5 seconds. 5 damage a hit.',
	[K + 'gauntlets']: 'Gauntlets', [K + 'gauntlets.desc']: 'All ten rings wrap round your fists: your punches do 40% more for 12 seconds.',
	[K + 'bridge']: 'Bridge', [K + 'bridge.desc']: 'A bridge of rings ahead of you, for everyone, 30 seconds. Look at a wall and it becomes a ladder.',
	[K + 'ladder']: 'Ladder', [K + 'launcher']: 'Launcher', [K + 'launcher.desc']: 'A tunnel of rings. Whoever jumps in is shot out the way it points. Stays 15 seconds.',
	[G]: 'Shang-Chi', [G + '.tier']: 'Hero-Tier Power',
	[G + '.body']: 'A master of kung fu who carries the Ten Rings, five on each forearm. There are always exactly ten. Every move uses real rings: they leave your arms, do their work and fly back. Rings that are out cannot be used for something else until they are home, and with fewer rings on your arms your punches are weaker.',
	[G + '.passive_head']: 'Always on', [G + '.passive_text']: '+10 hearts, 20 armour, no fall damage while the rings carry you. The red jacket is part of the power. Your forearms stay bare for the rings.',
	[G + '.style_head']: 'Two styles', [G + '.style_text']: 'Iron Fist: straight, heavy strikes, 15% more damage. Wind: circling strikes, 25% more speed, quicker combos, a Ring Dash that is ready sooner.',
	'item.projecthero.ten_rings': 'The Ten Rings', 'item.projecthero.ten_rings.hint': 'Right-click to put them on and become Shang-Chi.', 'item.projecthero.ten_rings.hint2': 'Replaces your Primary power.',
	'message.projecthero.shang_chi.already': 'The rings are already on your arms.',
	[G + '.getting_head']: 'Getting the power', [G + '.getting_text']: 'For now an operator gives it: /projecthero power grant shang_chi [player]',
	[G + '.controls']: 'Moves', [G + '.wheel_head']: 'The Ring Wheel (hold V)', [G + '.wheel_text']: 'Point at a construct and let go. V puts it away again.',
};
let s = fs.readFileSync(F, 'utf8'); const nl = s.includes('\r\n') ? '\r\n' : '\n'; let lines = s.split(nl), added = 0;
let at = lines.findIndex(l => l.includes('"projecthero.squad.identity.adam_warlock"'));
for (const [k, v] of Object.entries(T)) {
	const row = '  ' + JSON.stringify(k) + ': ' + JSON.stringify(v), i = lines.findIndex(l => l.trimStart().startsWith(JSON.stringify(k) + ':'));
	if (i >= 0) lines[i] = row + (lines[i].trimEnd().endsWith(',') ? ',' : ''); else { lines.splice(++at, 0, row + ','); added++; }
}
fs.writeFileSync(F, lines.join(nl)); JSON.parse(fs.readFileSync(F, 'utf8')); console.log('ok, new', added);
