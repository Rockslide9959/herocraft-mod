// v0.17.7 Spin revamp: en_us.json edited key by key (never the whole file). Run: node scratchpad/spin/spin_revamp_lang.js
// Handles \n and \r\n line endings. Idempotent: re-running replaces the same keys.
const fs = require('fs');
const path = 'src/main/resources/assets/projecthero/lang/en_us.json';
let text = fs.readFileSync(path, 'utf8');
const eol = text.includes('\r\n') ? '\r\n' : '\n';
let lines = text.split(eol);

const keyLine = k => lines.findIndex(l => l.startsWith('  ' + JSON.stringify(k) + ':'));
const fmt = (k, v, comma) => '  ' + JSON.stringify(k) + ': ' + JSON.stringify(v) + (comma ? ',' : '');

function set(k, v) {
	const i = keyLine(k);
	if (i < 0) throw new Error('no key ' + k);
	lines[i] = fmt(k, v, lines[i].trimEnd().endsWith(','));
}
function remove(k) {
	const i = keyLine(k);
	if (i < 0) return;
	if (!lines[i].trimEnd().endsWith(',')) throw new Error('refusing to remove the last key ' + k);
	lines.splice(i, 1);
}
function insertAfter(anchor, k, v) {
	if (keyLine(k) >= 0) { set(k, v); return; }
	const i = keyLine(anchor);
	if (i < 0) throw new Error('no anchor ' + anchor);
	if (!lines[i].trimEnd().endsWith(',')) lines[i] = lines[i] + ',';
	lines.splice(i + 1, 0, fmt(k, v, true));
}

const A = 'projecthero.spin.ability.';
// removed with the old layout
for (const k of ['twin_balls', 'scan', 'spin_leap', 'healing_spin']) { remove(A + k); remove(A + k + '.desc'); }
remove('message.projecthero.spin.breaker_failed');
remove('message.projecthero.spin.need_balls');

set(A + 'steel_ball.desc', 'Throw the ball in your main hand up to 30 blocks (with your main hand empty, the ball in your off hand goes instead, and comes back to that hand). On its way out it curves after your aim: look where you want it to go, and flick your crosshair onto a creature to bend it in. It hits for 12 damage and spins its body for 3 seconds: it staggers about and can\'t aim. The ball always flies back into your hand, hitting anything it passes on the way for 12 too (once per creature per throw). With an empty main hand, R first calls back a ball you dropped or left in a chest. 15 Spin.');
insertAfter(A + 'steel_ball.desc', A + 'wrecking_ball', 'Wrecking Ball');
insertAfter(A + 'wrecking_ball', A + 'wrecking_ball.desc', 'Throw the ball in your main hand like Steel Ball. Where it lands (12 damage) its studs pop off and orbit the target, then pelt its left side one after another (6 studs, 3 each). The first stud takes its left side away for 5 seconds: a mob veers to its right, stumbles and can\'t see anything on its left; a player\'s screen blurs and wobbles. 30 Spin, 6 s cooldown.');
set(A + 'spin_touch.desc', 'Press the spinning ball against the creature in front of you (4 blocks) and twist its muscles: 11 damage and Slowness III for 3 seconds. A mob drops what it holds in its hand. A player is only slowed (never made to drop anything). 20 Spin.');
set(A + 'spin_quake.desc', 'Spin the ground in a cone in front of you (8 blocks long, 70 degrees wide): everything in it takes 14 damage, is thrown into the air and spun for 2 seconds (it staggers and can\'t aim). 25 Spin, 3 s cooldown.');
set(A + 'golden_spin.desc', 'Hold to charge. A gold rectangle shrinks onto your crosshair; let go as it lines up with the frame for a Perfect Spin: the ball tears through blocks and creatures in a 40-block line for 24 damage that ignores armour. 50 Spin, 12 s cooldown. Miss the timing and it is an ordinary Steel Ball throw instead (12 damage, 15 Spin, no Golden Spin cooldown). Lines up twice as fast on a horse, and faster with every Perfect in a row.');
set(A + 'ball_breaker.desc', 'ULTIMATE. Only with a FULL Spin bar. Hold to charge the Golden Rectangle and let go: Ball Breaker, a giant lime-green figure covered in magenta studs, bursts out of the ball in a golden glow, corkscrews to the creature you aim at (30 blocks) and brings its open hand down on it: 30 damage through armour, and it is left withered (Weakness II and Slowness III for 10 seconds). Let go on the frame for a Perfect Spin and the strike is doubled (60). Takes the whole bar, 3 min cooldown.');
insertAfter(A + 'ball_breaker.desc', A + 'spin_step', 'Spin Step');
insertAfter(A + 'spin_step', A + 'spin_step.desc', 'Spin your leg muscles and skate: a fast, low dash of about 11 blocks along your look. No fall damage if you skate off a ledge. On a horse, the horse skates. 10 Spin, 1 s cooldown.');
set(A + 'valkyrie.desc', 'Tap to whistle for your horse Valkyrie. If she isn\'t out, she gallops in and you mount. If she is, she runs to you from wherever she is and you mount when she reaches you (stuck or far away, she is brought to you after a moment). There is only ever one Valkyrie. Hold for 1 second while she\'s out to send her away: she gallops off and is gone, and you can\'t call her for 10 seconds. She\'s tamed, saddled, armoured, very fast and has 40 health. If she dies you must wait 60 seconds before a whistle brings her back. In her saddle, plain G is the Ball Breaker hold (Shift would get you off).');
insertAfter(A + 'valkyrie.desc', A + 'spin_scan', 'Spin Scan');
insertAfter(A + 'spin_scan', A + 'spin_scan.desc', 'Set the ball in your main hand spinning on the ground and feel the vibrations: for 6 seconds every mob within 40 blocks glows gold through walls, for you alone. The ball hops back into your hand after 2 seconds. 15 Spin, 8 s cooldown.');
insertAfter(A + 'spin_scan.desc', A + 'spin_heal', 'Spin Heal');
insertAfter(A + 'spin_heal', A + 'spin_heal.desc', 'Spin a wound shut: heal 6 hearts over 3 seconds and clear poison and slowness. Look at another player (16 blocks) to heal them instead. 25 Spin, 15 s cooldown.');
set(A + 'spin_shield.desc', 'Hold: the ball in your main hand spins in front of you inside a whirling disc, knocking arrows, bullets, fireballs and other projectiles coming from the front back the way you face (they become yours). 10 Spin to raise, then 10 a second while held (it drops when the bar runs dry, or after 10 seconds). Let go and the ball drops back into your hand.');

set('message.projecthero.spin.acquired_hint', 'Your two Steel Balls are in your hands: keep one in your main hand for the moves. R throws it. Hold Z and let go as the gold rectangle lines up for a Perfect Spin; with a full Spin bar, hold Shift+Z for the ultimate, Ball Breaker. X skates, Shift+X whistles for your horse, Valkyrie. Open the Guidebook (Other Heroes) for every move.');
insertAfter('message.projecthero.spin.ball_breaker', 'message.projecthero.spin.breaker_full', 'Ball Breaker needs a full Spin bar');
insertAfter('message.projecthero.spin.breaker_full', 'message.projecthero.spin.streak', 'Perfect streak x%s: the rectangle closes faster');
set('hud.projecthero.spin.breaker_hint', 'Let go on the frame: a Perfect Spin doubles the strike');
insertAfter('hud.projecthero.spin.riding', 'hud.projecthero.spin.streak', 'Perfect x%s');

set('projecthero.guide.spin.balls.body', 'Learning the Spin gives you two Steel Balls, and the moves need you to hold one: keep a ball in your main hand for every move except Spin Step and Valkyrie, which need none. Steel Ball also throws the ball in your off hand when your main hand has none. Without a ball a move does nothing and is greyed out on the HUD. A thrown ball leaves your hand and flies back into the same hand (or a free slot if you\'ve filled it). The balls are yours alone: you keep them when you die, nobody else can pick them up, and with an empty main hand R calls back a ball you dropped or left in a chest. A ball destroyed in lava or the void comes back by itself after 30 seconds.\n\nGyro\'s suit: craft his hat, coat, holster trousers and boots from leather and gold nuggets. The suit protects like diamond armour (and lasts as long). Wear the coat and the trousers together and you don\'t need to hold the balls at all: any Steel Ball in your inventory hangs on the holsters at your hips (up to two show) and the moves take it from there by themselves, even with something else in your hands. A ball thrown off the holsters flies back onto them.');
set('projecthero.guide.spin.golden.body', 'Holding Golden Spin (Z) or Ball Breaker (Shift+Z) shrinks a gold rectangle onto your crosshair. Let go while it lines up with the frame (it flashes white) for a Perfect Spin: double damage that ignores armour. If you miss the timing, Golden Spin is just an ordinary Steel Ball throw, and Ball Breaker still strikes, at its normal damage.');
insertAfter('projecthero.guide.spin.golden.body', 'projecthero.guide.spin.streak', 'The Perfect streak');
insertAfter('projecthero.guide.spin.streak', 'projecthero.guide.spin.streak.body', 'Every Perfect Spin in a row refunds 10 Spin and makes the next Golden Spin\'s rectangle close faster (3 ticks sooner per Perfect, up to 5: twice as fast). The HUD shows the streak. Miss the timing once and it resets.');
set('projecthero.guide.spin.valkyrie.body', 'Tap Shift+X to whistle for Valkyrie, your own horse. She comes galloping and you mount. If she\'s already out, she runs to you and you mount when she arrives (if she gets stuck or is too far away, she is brought to you). You only ever have one Valkyrie. Hold Shift+X for 1 second while she\'s out to send her away: she gallops off and disappears, and you can\'t call her again for 10 seconds. If she dies, she can come back after 60 seconds. While you ride her, hold Z for the Golden Spin as usual and hold G (no Shift) for Ball Breaker, since Shift would get you off her; Spin Touch comes back once you dismount.');

// JEI pages for the two Spin items
insertAfter('projecthero.jei.star_forge', 'projecthero.jei.zeppeli_steel_balls', 'The Zeppeli Steel Balls teach the Spin (Hero-Tier Primary power): a rare find in desert pyramid chests and trail ruins. Right-click to learn it; you get two Steel Balls.');
insertAfter('projecthero.jei.zeppeli_steel_balls', 'projecthero.jei.steel_ball', 'A Steel Ball of the Spin, bound to its owner. Keep one in your main hand: R Steel Ball / Shift+R Wrecking Ball, G Spin Touch / Shift+G Spin Quake, hold Z Golden Spin / hold Shift+Z Ball Breaker (full bar), X Spin Step / Shift+X Valkyrie, V Spin Scan / Shift+V Spin Heal, hold C Spin Shield / Shift+C Face Spin. See the Guidebook.');

fs.writeFileSync(path, lines.join(eol));
JSON.parse(fs.readFileSync(path, 'utf8'));
console.log('en_us.json updated and valid');
