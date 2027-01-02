// node stills.js layouts|sizes|amber <out dir>     (env MC_TEX = the game's textures folder, PH_ROOT = a checkout)
const L = require('./layouts.js'), { G, state, mark1, RED } = L, [, , what, OUT] = process.argv;
const bg = n => G.png(G.SHOTS + 'latveria/' + n + '.png'), AIR = '1_doomstadt_from_the_air', BRIDGE = '4_bridge', CASTLE = '2_castle_doom', SNOW = '9_snowfall';
function picture(w, h, gs, back, S, layout) {
	G.setup(w, h, gs); G.light = S.light; G.background(bg(back));
	if (layout === 'today') G.today(); else { L.soft(); L.aim(S); layout(S); }
	L.vanilla({ ...S, newHud: layout !== 'today' });
}
function label(words, sub) { // above the picture, outside the game's screen
	const pad = 56, w = G.W, h = G.H, b = Buffer.alloc(w * (h + pad) * 3, 14), img = G.bytes(); img.copy(b, w * pad * 3);
	G.setup(w, pad, 4); G.fb.fill(14); G.text(words, 6, 3, 0xFFFFFFFF); G.text(sub, G.sw - 6 - G.width(sub), 3, 0xFF8FA0B8); G.bytes().copy(b, 0); return { b, w, h: h + pad };
}
const hurt = { parts: [1, .5, .2, .8, 1, .3], armour: .6, charge: .64, warn: ['Left arm:\n30% weaker', RED, 'Arm'], weakKeys: [0, 1, 4], height: 142, speed: 24 };
const board = n => ({ title: 'City Jobs', rows: ['Robberies', 'Fires', 'Rescues', 'Races', 'Repairs', 'Arrests', 'Deliveries', 'Patrols', 'Bosses', 'Coins', 'Level', 'Wins', 'Losses', 'Time', 'Rank'].slice(0, n).map((s, i) => [s, (i * 7 + 3) % 40]) });
const busy = n => ({ board: board(n), effects: [['speed'], ['strength'], ['night_vision'], ['poison', 1], ['weakness', 1]], bosses: [['Oathbreaker', .6, 'red'], ['Wither', .8, 'purple']], chat: ['Steve joined the game', '<Steve> where are you', '<Alex> at the castle', 'Alex has made the advancement', '<Steve> on my way, bring the big suit and some food', '<Alex> ok'], air: true });
if (what === 'layouts') {
	const four = [];
	for (const [f, name] of [['today', 'Today'], [L.A, 'A  Corner'], [L.B, 'B  Column'], [L.C, 'C  Ring']]) { picture(1920, 1080, 4, AIR, state(hurt), f); const q = label(name, 'Drawing, not the game'); G.save(OUT + '/' + name.replace(/ +/g, '_').toLowerCase() + '.png', q.b, q.w, q.h); four.push(q); }
	const w = four[0].w, h = four[0].h, all = Buffer.alloc(w * h * 12); four.forEach((q, i) => { for (let y = 0; y < h; y++) q.b.copy(all, ((y + (i >> 1) * h) * w * 2 + (i & 1) * w) * 3, y * w * 3, (y + 1) * w * 3); }); G.save(OUT + '/all_four.png', all, w * 2, h * 2);
}
if (what === 'sizes') for (const [w, h, gs, n, back] of [[1920, 1080, 2, 15, BRIDGE], [1920, 1080, 3, 15, CASTLE], [1920, 1080, 4, 15, AIR], [1280, 720, 3, 10, BRIDGE], [854, 480, 2, 15, AIR], [640, 480, 2, 10, BRIDGE], [640, 480, 2, 0, AIR]]) {
	const S = state({ ...hurt, ...busy(n), ...(n ? {} : { board: null }) }); picture(w, h, gs, back, S, L.A); const q = label(w >= 1280 ? `A  Corner   GUI scale ${gs}   ${w} x ${h}` : `GUI ${gs}  ${w}x${h}`, w >= 1280 ? 'Drawing, not the game' : 'Drawing'); G.save(`${OUT}/busy_${w}x${h}_gui${gs}_rows${n}.png`, q.b, q.w, q.h);
	G.setup(w, h, gs); // the proof: no box of ours touches a box of the game's
	const p = L.planA(S), nb = L.navBox(S), c = Math.floor(G.sw / 2), ours = [[nb.x, nb.y, nb.x + nb.w, nb.y + nb.h, 'left box'], [p.x, p.py, p.x + p.pw, p.py + p.ph, 'suit box'], [p.kx, p.ky - p.name, p.kx + p.kw, p.ky + p.kh, 'keys']];
	const b = L.boardBox(S), rows = [0, 0]; S.effects.forEach(e => rows[e[1] ? 1 : 0]++);
	const game = [[c - 92, G.sh - 23, c + 92, G.sh, 'hotbar'], [c - 91, G.sh - 49, c + 91, G.sh - 22, 'hearts, food, air'], [G.sw - 25 * rows[0], 0, G.sw, 25, 'effects'], [G.sw - 25 * rows[1], 27, G.sw, 51, 'bad effects'], [c - 91, 3, c + 91, 17 + 19, 'boss bars'], [0, G.sh - 40 - 90, p.chatW + 12, G.sh - 40, 'chat (10 lines)']]; if (b) game.push([b.x, b.y, b.r, b.b, 'scoreboard']);
	const bad = []; for (const o of ours) for (const g of game) if (o[0] < g[2] && g[0] < o[2] && o[1] < g[3] && g[1] < o[3]) bad.push(o[4] + ' x ' + g[4]);
	console.log(`${w}x${h} gui ${gs} (${G.sw}x${G.sh}) rows ${n}: ${p.tall ? 'figure' : 'numbers only'}, chat ${p.chatW}, ${bad.length ? 'OVERLAP ' + bad.join(', ') : 'nothing touches'}`);
}
if (what === 'amber') for (const [back, name, o] of [[BRIDGE, 'amber_1', { parts: [1, .7, 1, .5, .5, 1], armour: .76, charge: .55, weakKeys: [0, 1, 2], height: 88 }], [SNOW, 'amber_2', { parts: [.6, .5, .7, .2, .3, .8], armour: .51, charge: .15, warn: ['Low charge', RED, 'Low'], weakKeys: [0, 1, 2], height: 88 }]]) { picture(1920, 1080, 4, back, mark1(o), L.A); const q = label('A  Corner   Mark I, amber', 'Drawing, not the game'); G.save(`${OUT}/${name}.png`, q.b, q.w, q.h); }
