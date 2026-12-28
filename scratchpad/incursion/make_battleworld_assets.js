// v0.18.11 Battleworld: textures, models and blockstates of the camp, the vaults and the castle's door; Doom Tokens and runes. node scratchpad/incursion/make_battleworld_assets.js
const fs = require('fs'), path = require('path'), P = require('./pnglib.js');
const A = path.join(__dirname, '../../src/main/resources/assets/projecthero/');
const h = (x, y, s) => { let v = (Math.imul(x, 374761393) + Math.imul(y, 668265263) + Math.imul(s, 1440662683)) | 0; v = Math.imul(v ^ (v >>> 13), 1274126177); return ((v ^ (v >>> 16)) >>> 0) / 4294967296; };
const mix = (a, b, t) => a.map((v, i) => Math.round(v + (b[i] - v) * Math.max(0, Math.min(1, t))));
const tex = (file, W, f) => { const px = Buffer.alloc(W * W * 4); for (let y = 0; y < W; y++) for (let x = 0; x < W; x++) { const c = f(x, y); px.set([...c.slice(0, 3).map(v => Math.max(0, Math.min(255, Math.round(v)))), c.length > 3 ? c[3] : 255], (y * W + x) * 4); } const p = A + 'textures/' + file; fs.mkdirSync(path.dirname(p), { recursive: true }); P.write(p, W, W, px); };
const J = (p, o) => { fs.mkdirSync(path.dirname(p), { recursive: true }); fs.writeFileSync(p, JSON.stringify(o, null, 2) + '\n'); };
const plate = (lo, hi, s) => (x, y) => { let k = .42 + .2 * h(x >> 1, y, s) + .1 * h(x, y >> 2, s + 1); if (x === 0 || y === 0) k += .28; if (x === 15 || y === 15) k -= .3; return mix(lo, hi, k); };
const wood = (lo, hi, s) => (x, y) => { let k = .45 + .3 * h(x >> 2, y, s) + .12 * h(x, y, s + 1); if (y % 5 === 4) k -= .4; if (y % 5 === 0) k += .12; return mix(lo, hi, k); };
const G = [212, 164, 60], g1 = [94, 62, 16], g2 = [255, 226, 128];
// ---- the war table's top: a map of the four lands, the castle's green light in the middle
tex('block/war_table_top.png', 32, (x, y) => { if (x < 2 || y < 2 || x > 29 || y > 29) return mix([52, 32, 18], [120, 80, 46], .3 + .5 * h(x >> 2, y >> 2, 3)); const dx = x - 15.5, dy = y - 15.5, d = Math.hypot(dx, dy), n = h(x, y, 5) * 26 - 13, e = h(x >> 1, y >> 1, 6);
	if (d < 2.2) return [90, 255, 130]; if (d < 4) return mix([24, 60, 36], [50, 110, 70], h(x, y, 8)); if (Math.abs(Math.abs(dx) - Math.abs(dy)) < 1.1) return [44, 40, 38];
	const c = Math.abs(dx) > Math.abs(dy) ? dx < 0 ? [176, 206, 226] : [172, 70, 58] : dy < 0 ? [126, 134, 146] : [88, 68, 120]; return c.map(v => v + n + (e > .8 ? -26 : 0)); });
tex('block/war_table_side.png', 16, wood([44, 26, 14], [122, 80, 46], 11));
tex('block/war_pin.png', 16, plate(g1, g2, 21));
tex('block/camp_canvas.png', 16, (x, y) => mix([30, 92, 54], [62, 156, 92], .4 + .3 * h(x, y, 31) + (x % 8 < 4 ? .25 : -.1)));
tex('block/pedestal_stone.png', 16, plate([26, 26, 32], [96, 96, 108], 41));
tex('block/bell_gold.png', 16, plate([110, 72, 18], [255, 214, 104], 51));
tex('block/lock_iron.png', 16, plate([30, 32, 36], [132, 136, 146], 61));
['teal', 'blue', 'fire', 'violet'].forEach((n, i) => { const c = [[120, 240, 255], [120, 160, 255], [255, 120, 70], [200, 120, 255]][i]; tex('block/source_' + n + '.png', 16, (x, y) => mix(c, [255, 255, 255], .25 + .6 * h(x >> 1, y >> 1, 70 + i))); });
// ---- the door: plain plate, golden band, ribbed plate, ring round a socket, socket
const green = plate([8, 34, 22], [40, 100, 66], 81), gold = plate(g1, g2, 83);
tex('block/doom_door_0.png', 16, green);
tex('block/doom_door_1.png', 16, (x, y) => gold(x, y));
tex('block/doom_door_2.png', 16, (x, y) => y > 5 && y < 10 ? mix([30, 34, 38], [120, 128, 136], .3 + .4 * h(x, y, 85) + (y === 6 ? .3 : y === 9 ? -.3 : 0)) : (x + 4) % 8 < 2 && (y < 3 || y > 12) ? gold(x, y) : green(x, y));
tex('block/doom_door_3.png', 16, (x, y) => { const c = gold(x, y); return (x + y) % 8 < 2 ? c.map(v => v * .6) : c; });
tex('block/doom_door_4.png', 16, (x, y) => { const d = Math.hypot(x - 7.5, y - 7.5); return d > 6.5 ? [22, 26, 30] : mix([4, 8, 10], [30, 80, 60], h(x, y, 87) * .5 + (d < 3 ? .5 : 0)); });
// ---- items
const pic = (name, rows, C) => { tex('item/' + name + '.png', 16, (x, y) => C[rows[y][x]] || [0, 0, 0, 0]); J(A + 'models/item/' + name + '.json', { parent: 'minecraft:item/generated', textures: { layer0: 'projecthero:item/' + name } }); };
const CG = { o: [46, 28, 6], d: g1, m: G, l: g2, g: [20, 74, 44], G: [40, 140, 80], b: [10, 24, 18] };
pic('doom_mark', ['................', '.....oooooo.....', '...oollllllloo..', '..olmmmmmmmmdo..', '..olmggggggmdo..', '.olmgGGGGGGgmdo.', '.olmgbbGGbbgmdo.', '.olmgbbGGbbgmdo.', '.olmgGGbbGGgmdo.', '.olmgGGGGGGgmdo.', '.olmgbGbbGbgmdo.', '..olmgbbbbgmdo..', '..olmmggggmmdo..', '...oodmmmmdoo...', '.....oooooo.....', '................'], CG);
const rune = (name, sign, c) => { const st = ['................', '....oooooooo....', '...osssssssso...', '..osssssssssdo..', '..osssssssssdo..', '..osssssssssdo..', '..osssssssssdo..', '..osssssssssdo..', '..osssssssssdo..', '..osssssssssdo..', '..osssssssssdo..', '..osssssssssdo..', '..osssssssssdo..', '...osssssssdo...', '....oooooooo....', '................'];
	const rows = st.map((r, y) => r.split('').map((k, x) => y >= 4 && y < 12 && x >= 4 && x < 12 && sign[y - 4][x - 4] === '#' ? 'r' : k).join('')); pic(name, rows, { o: [22, 22, 28], s: [84, 84, 96], d: [52, 52, 62], r: c }); };
rune('rune_of_dash', ['#...#...', '##..##..', '.##..##.', '..##..##', '..##..##', '.##..##.', '##..##..', '#...#...'], [120, 240, 255]);
rune('rune_of_fire', ['...#....', '..##....', '..###.#.', '.######.', '.##.###.', '##...##.', '.#...#..', '..###...'], [255, 140, 60]);
rune('rune_of_shield', ['########', '#......#', '#.####.#', '#.####.#', '#..##..#', '.#.##.#.', '..#..#..', '...##...'], [140, 255, 160]);
// ---- the blocks
const r = v => Math.round(v * 1000) / 1000, all = t => ({ up: t, down: t, north: t, south: t, east: t, west: t });
const el = (x, y, z, w, hh, d, m, extra = {}) => { const f = {}; const M = typeof m === 'string' ? all(m) : { ...all(m.side), ...m }; delete M.side; for (const k in M) { const [a, b] = k === 'up' || k === 'down' ? [w, d] : k === 'north' || k === 'south' ? [w, hh] : [d, hh]; f[k] = { uv: M[k] === 'map' ? [0, 0, 16, 16] : [0, 0, r(Math.min(16, a)), r(Math.min(16, b))], texture: '#' + M[k] }; } return { from: [x, y, z].map(r), to: [x + w, y + hh, z + d].map(r), faces: f, ...extra }; };
const B = n => 'projecthero:block/' + n, gui = { gui: { rotation: [28, 225, 0], translation: [0, 0, 0], scale: [.6, .6, .6] }, fixed: { scale: [.5, .5, .5] }, ground: { translation: [0, 3, 0], scale: [.3, .3, .3] }, firstperson_righthand: { rotation: [0, 45, 0], scale: [.4, .4, .4] }, thirdperson_righthand: { rotation: [75, 45, 0], translation: [0, 2.5, 0], scale: [.375, .375, .375] } };
const model = (n, textures, elements, item = n) => { J(A + 'models/block/' + n + '.json', { textures, elements, display: gui }); if (item) { J(A + 'models/item/' + item + '.json', { parent: B(n) }); } };
const state = n => J(A + 'blockstates/' + n + '.json', { variants: { '': { model: B(n) } } });
const W = { particle: B('war_table_side'), wood: B('war_table_side'), map: B('war_table_top'), pin: B('war_pin'), cloth: B('camp_canvas') };
const legs = (hh, i = 1) => [[i, i], [13 - i, i], [i, 13 - i], [13 - i, 13 - i]].map(([x, z]) => el(x, 0, z, 3, hh, 3, 'wood'));
model('war_table', W, [...legs(12), el(0, 12, 0, 16, 2, 16, { side: 'wood', up: 'map' }), el(3, 14, 6, .8, 3, .8, 'pin'), el(3.8, 15.6, 6.2, 1.6, 1.2, .3, 'cloth'), el(11, 14, 3, .8, 2.4, .8, 'pin'), el(10, 14, 11, .8, 3, .8, 'pin'), el(10.8, 15.6, 11.2, 1.6, 1.2, .3, 'cloth'), el(12, 14, 12, 2.6, .4, 1.6, 'pin')]); state('war_table');
const K = { particle: 'minecraft:block/barrel_side', a: 'minecraft:block/barrel_side', t: 'minecraft:block/barrel_top_open', s: 'minecraft:block/hay_block_side', st: 'minecraft:block/hay_block_top', cloth: B('camp_canvas'), pin: B('war_pin') };
model('camp_supplies', K, [el(1, 0, 1, 9, 9, 9, { side: 'a', up: 't' }), el(10.4, 0, 2, 4.6, 5, 8, { side: 's', up: 'st' }), el(2, 0, 10.5, 12, 6, 4.5, { side: 's', up: 'st' }), el(10.8, 5, 3, 3.6, 4, 5, 'cloth'), el(3, 6, 11, 5, 4, 3.6, 'a'), el(1.5, 9, 2.6, 8, .5, 1, 'pin')]); state('camp_supplies');
model('battleworld_market', { ...W, chest: 'minecraft:block/barrel_side' }, [el(0, 0, 1, 16, 7, 14, 'wood'), el(0, 7, 0, 16, 1, 16, 'pin'), el(1, 8, 9, 5, 4, 5, 'chest'), el(7, 8, 11, 3, 3, 3, 'pin'), el(11.5, 8, 10, 3, 5, 3, 'cloth'), el(2, 8, 3, 3, .6, 3, 'pin'), el(6, 8, 3, 3, 1.2, 3, 'pin'), el(10, 8, 3, 4, .4, 4, 'cloth'), el(0, 8, 15, 1, 8, 1, 'wood'), el(15, 8, 15, 1, 8, 1, 'wood'), el(0, 14, 13, 16, 2, 3, 'cloth')]); state('battleworld_market');
const Q = { particle: B('pedestal_stone'), st: B('pedestal_stone'), au: B('bell_gold') }, ped = [el(2, 0, 2, 12, 2, 12, 'st'), el(4, 2, 4, 8, 6, 8, 'st'), el(3, 8, 3, 10, 1, 10, 'au'), el(2.5, 9, 2.5, 11, 2, 11, 'st')], pv = {};
model('source_pedestal', Q, ped); ['teal', 'blue', 'fire', 'violet'].forEach((n, i) => { const m = 'source_pedestal_' + (i + 1), lit = { shade: false, rotation: { origin: [8, 16, 8], axis: 'y', angle: 45 } }; J(A + 'models/block/' + m + '.json', { textures: { ...Q, src: B('source_' + n) }, elements: [...ped, el(5, 13, 5, 6, 6, 6, 'src', lit), el(6.5, 11.6, 6.5, 3, 8.8, 3, 'src', { shade: false })] }); pv['source=' + (i + 1)] = { model: B(m) }; });
J(A + 'blockstates/source_pedestal.json', { variants: { 'source=0': { model: B('source_pedestal') }, ...pv } });
model('pit_bell', { particle: B('bell_gold'), au: B('bell_gold'), wood: B('war_table_side') }, [el(2, 0, 6.5, 2, 16, 3, 'wood'), el(12, 0, 6.5, 2, 16, 3, 'wood'), el(2, 14, 6, 12, 2, 4, 'wood'), el(5, 5, 5, 6, 7, 6, 'au'), el(4, 4, 4, 8, 1.6, 8, 'au'), el(7, 12, 7, 2, 2, 2, 'au'), el(7.2, 2.6, 7.2, 1.6, 1.6, 1.6, 'au')]); state('pit_bell');
model('cage_lock', { particle: B('lock_iron'), fe: B('lock_iron'), au: B('bell_gold') }, [el(0, 0, 7, 2, 16, 2, 'fe'), el(14, 0, 7, 2, 16, 2, 'fe'), el(4.6, 0, 7.4, 1.2, 16, 1.2, 'fe'), el(10.2, 0, 7.4, 1.2, 16, 1.2, 'fe'), el(0, 1, 7.2, 16, 1.6, 1.6, 'fe'), el(0, 13.4, 7.2, 16, 1.6, 1.6, 'fe'), el(5, 5, 5.4, 6, 5.5, 5.2, 'au'), el(6, 10.5, 7.2, 1, 2.6, 1.6, 'fe'), el(9, 10.5, 7.2, 1, 2.6, 1.6, 'fe'), el(6, 12.4, 7.2, 4, 1, 1.6, 'fe'), el(7.4, 6.6, 5.2, 1.2, 2.4, 5.6, 'fe')]); state('cage_lock');
model('war_catapult', { particle: B('war_table_side'), wood: B('war_table_side'), fe: B('lock_iron'), rock: 'minecraft:block/cobblestone' }, [el(1, 2, 0, 2, 2.4, 16, 'wood'), el(13, 2, 0, 2, 2.4, 16, 'wood'), el(3, 2, 2, 10, 2, 2, 'wood'), el(3, 2, 12, 10, 2, 2, 'wood'), ...[[0, 1], [14.6, 1], [0, 11], [14.6, 11]].map(([x, z]) => el(x, 0, z, 1.4, 5, 4, 'fe')), el(1.4, 4, 5, 1.4, 9, 2, 'wood'), el(13.2, 4, 5, 1.4, 9, 2, 'wood'), el(1.4, 11, 5, 13.2, 1.6, 2, 'fe'), el(7, 5, 1, 2, 1.8, 14, 'wood', { rotation: { origin: [8, 6, 8], axis: 'x', angle: -22.5 } }), el(5.4, 9, 12.4, 5.2, 4, 4, 'rock', { rotation: { origin: [8, 6, 8], axis: 'x', angle: -22.5 } })]); state('war_catapult');
const dv = {}; for (let i = 0; i < 5; i++) { J(A + 'models/block/doom_door_' + i + '.json', { parent: 'minecraft:block/cube_all', textures: { all: B('doom_door_' + i) } }); dv['look=' + i] = { model: B('doom_door_' + i) }; } J(A + 'blockstates/doom_door.json', { variants: dv }); J(A + 'models/item/doom_door.json', { parent: B('doom_door_1') });
console.log('done');
