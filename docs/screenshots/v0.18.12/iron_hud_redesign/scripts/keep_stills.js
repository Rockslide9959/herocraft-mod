// node keep_stills.js figures|layouts|sizes|others <out dir>
const K = require('./keep.js'), { G, L, hud, state, RED, ORANGE, AMBER, CYAN, GOLD, TEXT_DIM } = K, [, , what, OUT] = process.argv;
const bg = n => G.png(G.SHOTS + 'latveria/' + n + '.png'), AIR = '1_doomstadt_from_the_air', BRIDGE = '4_bridge', CASTLE = '2_castle_doom', SNOW = '9_snowfall';
function picture(w, h, gs, back, S, o) { G.setup(w, h, gs); G.light = S.retro ? AMBER : CYAN; G.tick = 20; G.background(bg(back)); const r = hud(S, o); L.vanilla({ ...S, newHud: false }); return r; }
function label(words, sub, size = 4) { const pad = 14 * size, w = G.W, h = G.H, b = Buffer.alloc(w * (h + pad) * 3, 14); G.bytes().copy(b, w * pad * 3); G.setup(w, pad, size); G.fb.fill(14); G.text(words, 6, 3, 0xFFFFFFFF); G.text(sub, G.sw - 6 - G.width(sub), 3, 0xFF8FA0B8); G.bytes().copy(b, 0); return { b, w, h: h + pad }; }
const join = (list, cols) => { const w = list[0].w, h = list[0].h, rows = Math.ceil(list.length / cols), b = Buffer.alloc(w * cols * h * rows * 3, 14); list.forEach((q, i) => { for (let y = 0; y < h; y++) q.b.copy(b, ((y + Math.floor(i / cols) * h) * w * cols + i % cols * w) * 3, y * w * 3, (y + 1) * w * 3); }); return { b, w: w * cols, h: h * rows }; };
const put = (n, q) => G.save(`${OUT}/${n}.png`, q.b, q.w, q.h), N = 'Drawing, not the game';
const hurt = { parts: [1, .5, .2, .8, 1, .3], armour: .6, power: .64, warn: [['LEFT ARM 30% WEAKER', RED]] };
if (what === 'figures') {
	const list = []; // three designs, three states
	for (const which of ['Hologram', 'Plates', 'Blueprint']) for (const [name, o] of [['whole', {}], ['damaged', { parts: [1, .5, .2, .8, 1, .3], armour: .6, power: .64 }], ['nearly gone', { parts: [.3, .25, .1, .5, .2, .3], armour: .27, power: .15 }]]) {
		G.setup(900, 372, 6); G.light = CYAN; G.tick = 20; G.background(bg(AIR)); K.block(state(o), false, which); list.push(label(which, name));
	}
	put('figures', join(list, 3));
}
if (what === 'layouts') {
	const S = state(hurt), list = []; for (const [n, name, o] of [['today', 'Today', { old: true }], ['one', '1  Corners', { extras: 1 }], ['two', '2  Heading', { extras: 2 }]]) { const r = picture(1920, 1080, 4, AIR, S, o); const q = label(name, N); put(n, q); list.push(q); }
	const w = list[0].w, h = list[0].h, b = Buffer.alloc(w * h * 9); list.forEach((q, i) => q.b.copy(b, i * w * h * 3)); put('three', { b, w, h: h * 3 });
}
const board = n => ({ title: 'City Jobs', rows: ['Robberies', 'Fires', 'Rescues', 'Races', 'Repairs', 'Arrests', 'Deliveries', 'Patrols', 'Bosses', 'Coins', 'Level', 'Wins', 'Losses', 'Time', 'Rank'].slice(0, n).map((s, i) => [s, (i * 7 + 3) % 40]) });
const busy = n => ({ board: n ? board(n) : null, effects: [['speed'], ['strength'], ['night_vision'], ['poison', 1], ['weakness', 1]], bosses: [['Oathbreaker', .6, 'red'], ['Wither', .8, 'purple']], chat: ['Steve joined the game', '<Steve> where are you', '<Alex> at the castle', 'Alex has made the advancement', '<Steve> on my way, bring the big suit and some food', '<Alex> ok'], air: true });
if (what === 'sizes') for (const extras of [1, 2]) for (const [w, h, gs, n, back] of [[1920, 1080, 2, 15, BRIDGE], [1920, 1080, 3, 15, CASTLE], [1920, 1080, 4, 15, AIR], [1280, 720, 3, 10, BRIDGE], [854, 480, 2, 10, AIR], [640, 480, 2, 0, AIR]]) {
	const S = state({ ...hurt, warn: [...hurt.warn, ['LOW POWER', GOLD]], power: .17, biome: w === 854 ? 'Windswept Gravelly Hills' : 'Snowy Slopes', ...busy(n) }), r = picture(w, h, gs, back, S, { extras }), q = label(w > 1000 ? `${extras}   GUI scale ${gs}   ${w} x ${h}` : `${extras}  GUI ${gs}  ${w}x${h}`, w > 1000 ? N : 'Drawing'); put(`busy${extras}_${w}x${h}_gui${gs}`, q);
	G.setup(w, h, gs); const c = Math.floor(G.sw / 2), rows = [3, 2], b = L.boardBox(S);
	const game = [[c - 92, G.sh - 23, c + 92, G.sh, 'hotbar'], [c - 120, G.sh - 23, c - 91, G.sh, 'second hand slot'], [c + 97, G.sh - 20, c + 115, G.sh - 2, 'attack sign'], [c - 91, G.sh - 49, c + 91, G.sh - 22, 'hearts, food, air'], [G.sw - 75, 0, G.sw, 25, 'effects'], [G.sw - 50, 27, G.sw, 51, 'bad effects'], [c - 91, 3, c + 91, 36, 'boss bars'], [0, G.sh - 130, 332, G.sh - 40, 'chat (10 lines)']]; if (b) game.push([b.x, b.y, b.r, b.b, 'scoreboard']);
	const hit = (o, g) => o[0] < g[2] && g[0] < o[2] && o[1] < g[3] && g[1] < o[3], bad = [], own = [...r.news, r.keys]; for (const o of r.news) for (const g of game) if (hit(o, g)) bad.push(o[4] + ' x ' + g[4]); own.forEach((o, i) => own.slice(i + 1).forEach(g => hit(o, g) && bad.push(o[4] + ' x ' + g[4])));
	console.log(`${extras}: ${w}x${h} gui ${gs} (${G.sw}x${G.sh}): ${bad.length ? 'OVERLAP ' + [...new Set(bad)].join(', ') : 'nothing touches'}; keys as today: ${game.filter(g => hit(r.keys, g)).map(g => g[4]).join(', ') || 'clear'}`);
}
if (what === 'others') { // what else can stand in the top left
	const C = CYAN, list = []; for (const [name, o] of [['Mark I', { suit: 'mark_1', retro: true, near: null, extra: [['Heat', .4, 0xFFFFA23C]], pills: [['MITIGATION 20%', CYAN], ['HIGHLIGHT OFF', TEXT_DIM]], parts: [1, .7, 1, .5, .5, 1], armour: .76, power: .55 }], ['Mark VIII', { suit: 'mark_8', pills: [['MITIGATION 40%', C], ['* SOLAR', GOLD], ['HIGHLIGHT ON', 0xFF6BE38A]], parts: [1, .7, 1, 1, .5, 1], armour: .83, power: .9 }], ['Mark XVI, nanites', { suit: 'mark_16', nano: true, pills: [['MITIGATION 40%', C]], parts: [1, 1, .5, 1, 1, .8], armour: .89, power: .7 }], ['Hulkbuster', { suit: 'mark_iii', pods: 2, broken: [2], parts: [1, 1, 1, 1, 1, 1], armour: .78, power: .8, hulk: true }]]) { G.setup(960, 480, 4); G.light = o.retro ? AMBER : C; G.tick = 20; G.background(bg(SNOW)); K.block(state(o), false, o.hulk ? 'Plates' : process.argv[4] || 'Hologram'); list.push(label(name, 'Drawing')); } put('others', join(list, 2));
}
