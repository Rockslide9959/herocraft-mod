// v0.18.2 Mars Rover + Sandworm: item icons, the Thumper block, models, recipes, loot and advancements. node scratchpad/mars_v0182/items.js [sheet.png]
'use strict';
const fs = require('fs'), path = require('path'), PNG = require('../pnglib.js');
const RES = path.join(__dirname, '../../src/main/resources'), A = RES + '/assets/projecthero/', D = RES + '/data/projecthero/';
const json = (f, o) => { fs.mkdirSync(path.dirname(f), { recursive: true }); fs.writeFileSync(f, JSON.stringify(o, null, 2) + '\n'); };
const hash = (x, y, s) => { let h = (x * 374761393 + y * 668265263 + s * 1442695041) | 0; h = Math.imul(h ^ (h >>> 13), 1274126177); return ((h ^ (h >>> 16)) >>> 0) / 4294967296; };
const R = {
  iron: ['#1b1718', '#352d2d', '#524846', '#746662', '#988882', '#bfb0a6', '#e6dacd'], rust: ['#2a0f0a', '#4f1c10', '#7a2e18', '#a84522', '#cf6430', '#ea8c4c', '#ffc088'],
  gum: ['#0e0d10', '#19181c', '#26252a', '#36353b', '#4a4950', '#65646b', '#83828a'], cu: ['#33160c', '#5c2a15', '#8c4521', '#b96433', '#d98549', '#f0aa6d', '#ffd9a6'],
  cry: ['#3a0410', '#73091c', '#b3182b', '#e33a3c', '#ff6f5c', '#ffab8e', '#ffe9da'], glass: ['#12303c', '#1f5262', '#34788a', '#57a1b0', '#86c8d0', '#b8e6e8', '#effdfc'],
  bone: ['#3b2618', '#6b4a30', '#9b7650', '#c6a577', '#e2ca9e', '#f3e5c4', '#fffaea'], lea: ['#1d0f0a', '#38201a', '#553126', '#744636', '#8f5c48', '#ad7a62', '#cfa088'], amb: ['#4a2300', '#8a4700', '#c87408', '#f0a020', '#ffc850', '#ffe494', '#fff8dc'] };
const rgb = h => [1, 3, 5].map(i => parseInt(h.slice(i, i + 2), 16)), sheet = [];
const img = n => ({ n, px: Buffer.alloc(n * n * 4), set(x, y, r, v) { x = Math.round(x); y = Math.round(y); if (x < 0 || y < 0 || x >= n || y >= n) return; const c = rgb(R[r][Math.max(0, Math.min(6, Math.round(v)))]); this.px.set([...c, 255], (y * n + x) * 4); }, on(x, y) { return x >= 0 && y >= 0 && x < n && y < n && this.px[(y * n + x) * 4 + 3] > 0; } });
/** f(x, y) gives [ramp, shade] or nothing. Then a dark outline, inside the picture. */
function paint(name, n, f, line = 'iron', handheld) {
  const t = img(n), out = [];
  for (let y = 0; y < n; y++) for (let x = 0; x < n; x++) { const c = f(x, y); if (c) t.set(x, y, c[0], c[1]); }
  if (line) { for (let y = 0; y < n; y++) for (let x = 0; x < n; x++) if (!t.on(x, y) && (t.on(x + 1, y) || t.on(x - 1, y) || t.on(x, y + 1) || t.on(x, y - 1))) out.push([x, y]); out.forEach(([x, y]) => t.set(x, y, line, 0)); }
  fs.mkdirSync(A + 'textures/' + path.dirname(name), { recursive: true }); PNG.write(A + 'textures/' + name + '.png', n, n, t.px); sheet.push(t);
  if (name.startsWith('item/')) json(A + 'models/' + name + '.json', { parent: 'minecraft:item/' + (handheld ? 'handheld' : 'generated'), textures: { layer0: 'projecthero:' + name } });
}
const lit = (x, y) => -(x + y) * 0.16; // light from the top left
paint('item/rover_wheel', 16, (x, y) => { const u = x - 7.5, w = y - 7.5, d = Math.hypot(u, w), a = Math.atan2(w, u); if (d > 6.9) return; if (d > 4.7) return ['gum', 3.4 + lit(u, w) + (Math.floor((a + 7) * 3.2) % 2 ? 1.2 : -0.8) * (d > 5.6 ? 1 : 0)]; if (d > 3.7) return ['iron', 4 + lit(u, w) * 1.6]; if (d < 1.6) return ['rust', 4.2 + lit(u, w) * 2]; return Math.abs(Math.sin(a * 3)) < 0.5 ? ['iron', 4.4 + lit(u, w)] : ['iron', 0.7]; });
paint('item/rover_motor', 16, (x, y) => { if (y >= 4 && y <= 11 && x >= 3 && x <= 11) { const k = y - 4; if (x === 3 || x === 11) return ['iron', 5 - k * 0.5]; return ['cu', (x % 2 ? 5.4 : 3) - Math.abs(k - 2) * 0.55]; } if (y >= 6 && y <= 9 && x > 11 && x <= 14) return ['iron', 6 - (y - 6) * 1.2]; if (y >= 6 && y <= 9 && x === 2) return ['rust', 4 - (y - 6) * 0.6]; if (y >= 12 && y <= 13 && x > 3 && x < 11) return ['iron', y === 12 ? 3 : 2]; if (y >= 2 && y < 4 && x >= 5 && x <= 9) return ['rust', y === 2 ? 5 : 3.5]; });
paint('item/rover_battery', 16, (x, y) => { if (y >= 4 && y <= 13 && x >= 2 && x <= 13) { const e = Math.min(x - 2, 13 - x, y - 4, 13 - y); if (e === 0) return ['iron', x === 2 || y === 4 ? 5 : 2.2]; const u = Math.abs(x - 7.5), w = Math.abs(y - 8.5); if (u + w * 0.6 < 3.2) return ['cry', 6.2 - u - w * 0.5]; return u < 3.6 ? ['gum', 1] : ['rust', 4.6 - (y - 5) * 0.28 + (y % 3 === 0 ? -1 : 0)]; } if (y >= 2 && y < 4 && (x >= 3 && x <= 5 || x >= 10 && x <= 12)) return ['cu', y === 2 ? 5.5 : 4]; });
paint('item/rover_canopy', 16, (x, y) => { const u = (x - 7.5) / 6.9, t = (12.5 - y) / 10.5; if (y === 13 || y === 12) return Math.abs(u) < 1 ? ['rust', y === 12 ? 4.6 : 2.8] : null; if (t < 0 || Math.abs(u) > 1 - t * t * 0.55 || t > 1) return; const edge = Math.abs(u) > 0.86 - t * t * 0.55 || t > 0.9, mid = x === 7 || x === 8; return edge ? ['iron', u < 0 ? 5 : 3] : mid ? ['iron', x === 7 ? 4.4 : 2.6] : ['glass', 3 + t * 1.4 + ((x + y) % 9 < 2 ? 1.8 : 0)]; });
paint('item/rover_beacon', 16, (x, y) => { if (y >= 6 && y <= 14 && x >= 4 && x <= 11) { const e = Math.min(x - 4, 11 - x, y - 6, 14 - y); if (e === 0) return ['rust', x === 4 || y === 6 ? 5.4 : 2.6]; if (y <= 10) return (x - 7) ** 2 + (y - 9) ** 2 < 1.3 ? ['amb', 6] : ['glass', 1.2 + (y % 2)]; return y === 12 && x % 2 === 0 ? ['amb', 4] : ['rust', 3.6]; } if (x === 10 && y >= 2 && y < 6) return ['iron', 5]; if (Math.hypot(x - 10, y - 1.5) < 1.3) return ['cry', 4.6]; });
// a curved fang from (x0, y0) at its root to its tip, for the tooth and the blade
const fang = (x, y, root, ctl, tip, w) => { let best = null; for (let i = 0; i <= 60; i++) { const t = i / 60, q = 1 - t, px = q * q * root[0] + 2 * q * t * ctl[0] + t * t * tip[0], py = q * q * root[1] + 2 * q * t * ctl[1] + t * t * tip[1], d = Math.hypot(x - px, y - py), r = w * Math.pow(1 - t, 0.62) + 0.25; if (d <= r && (!best || d / r < best.d)) best = { d: d / r, t, s: ((x - px) + (y - py)) / r }; } return best; };
paint('item/worm_tooth', 16, (x, y) => { const f = fang(x, y, [4, 12], [4, 4], [13.5, 2], 3.2); if (f) return f.t < 0.16 ? ['rust', 3.4 - f.s * 1.4] : ['bone', 4.6 - f.s * 1.3 - (0.3 - f.t > 0 ? (0.3 - f.t) * 8 : 0)]; });
paint('item/worm_tooth_blade', 32, (x, y) => {
  const g = (x - 3) + (28 - y), across = (x - 3) - (28 - y); // the grip runs up the diagonal from the bottom left
  if (Math.hypot(x - 3, y - 28) < 2.1) return ['cry', 4 - ((x - 3) + (y - 28)) * 0.7];
  if (g >= 3 && g < 15 && Math.abs(across) <= 2) return ['lea', 3.4 - across * 0.5 + (Math.floor(g / 2) % 2 ? 1 : -0.6)];
  if (g >= 15 && g < 19 && Math.abs(across) <= 7) return Math.abs(across) < 1.5 ? ['cry', 5] : ['rust', 4 - (g - 15) * 0.6 + (across < 0 ? 0.8 : 0)];
  const f = fang(x, y, [12, 19], [13, 5], [29.5, 2], 4.5);
  if (f) { const saw = f.s > 0.75 && Math.floor(f.t * 26) % 2; return saw ? ['bone', 1.6] : f.t < 0.1 ? ['rust', 3] : ['bone', 4.9 - f.s * 1.35 - Math.max(0, 0.34 - f.t) * 7 + (Math.abs(f.s + 0.1) < 0.12 ? -1 : 0)]; }
}, 'rust', true);

// ---------------------------------------------------------------- the Thumper: a tripod with a weight that drops (state "down")
paint('block/thumper', 32, (x, y) => { // four 16 x 16 cloths: plated rust, iron, striped weight, lamp
  const u = x & 15, w = y & 15, e = Math.min(u, w, 15 - u, 15 - w), n = hash(x >> 1, y >> 1, 5) - 0.5, q = (x >> 4) + (y >> 4) * 2;
  if (q === 0) return ['rust', (e === 0 ? (u === 0 || w === 0 ? 5 : 1.8) : 3.4) + n * 1.2 + (e === 2 && (u === 2 || u === 13) && (w === 2 || w === 13) ? 2 : 0)];
  if (q === 1) return ['iron', 3.3 + n + (w % 4 === 0 ? -1.2 : 0) + (u % 4 === 1 ? 1.4 : 0)];
  if (q === 2) return w >= 6 && w < 10 ? [((u + w) >> 2) % 2 ? 'amb' : 'gum', ((u + w) >> 2) % 2 ? 4 : 1.5] : ['iron', (e === 0 ? 1.6 : 2.8) + n + (w === 1 || w === 10 ? 1.6 : 0)];
  return ['cry', 5.6 - Math.hypot(u - 7.5, w - 7.5) * 0.4];
}, null);
const cube = (from, to, q, rot) => { const [qx, qy] = [(q & 1) * 8, (q >> 1) * 8], s = [to[0] - from[0], to[1] - from[1], to[2] - from[2]], f = (a, b) => ({ uv: [qx, qy, qx + Math.min(8, Math.max(0.5, a / 2)), qy + Math.min(8, Math.max(0.5, b / 2))], texture: '#t' }); return { from, to, ...(rot ? { rotation: rot } : {}), ...(q === 3 ? { shade: false } : {}), faces: { north: f(s[0], s[1]), south: f(s[0], s[1]), west: f(s[2], s[1]), east: f(s[2], s[1]), up: f(s[0], s[2]), down: f(s[0], s[2]) } }; };
for (const down of [false, true]) {
  const h = down ? 3 : 14;
  json(A + `models/block/thumper${down ? '_down' : ''}.json`, { parent: 'minecraft:block/block', textures: { t: 'projecthero:block/thumper', particle: 'projecthero:block/thumper' }, elements: [
    cube([2, 0, 2], [14, 2, 14], 0), cube([5, 2, 5], [11, 3, 11], 1), cube([7, 2, 7], [9, 27, 9], 1), cube([5, 26, 5], [11, 29, 11], 0), cube([6.5, 29, 6.5], [9.5, 31, 9.5], 3),
    cube([4, h, 4], [12, h + 8, 12], 2), cube([1, 0, 7], [3, 19, 9], 1, { origin: [2, 0, 8], axis: 'z', angle: -22.5 }), cube([13, 0, 7], [15, 19, 9], 1, { origin: [14, 0, 8], axis: 'z', angle: 22.5 }),
    cube([7, 0, 1], [9, 19, 3], 1, { origin: [8, 0, 2], axis: 'x', angle: 22.5 }), cube([7, 0, 13], [9, 19, 15], 1, { origin: [8, 0, 14], axis: 'x', angle: -22.5 })] });
}
json(A + 'blockstates/thumper.json', { variants: { 'down=false': { model: 'projecthero:block/thumper' }, 'down=true': { model: 'projecthero:block/thumper_down' } } });
json(A + 'models/item/thumper.json', { parent: 'projecthero:block/thumper', display: { gui: { rotation: [30, 225, 0], translation: [0, -3.4, 0], scale: [0.48, 0.48, 0.48] }, ground: { translation: [0, 1, 0], scale: [0.25, 0.25, 0.25] }, fixed: { translation: [0, -4, 0], scale: [0.5, 0.5, 0.5] } } });
json(D + 'loot_table/blocks/thumper.json', { type: 'minecraft:block', pools: [{ rolls: 1, entries: [{ type: 'minecraft:item', name: 'projecthero:thumper' }], conditions: [{ condition: 'minecraft:survives_explosion' }] }], random_sequence: 'projecthero:blocks/thumper' });

// ---------------------------------------------------------------- recipes and advancements
const it = s => s[0] === '#' ? { tag: s.slice(1) } : { item: s.includes(':') ? s : 'minecraft:' + s };
const shaped = (id, pattern, key) => json(`${D}recipe/${id}.json`, { type: 'minecraft:crafting_shaped', category: id === 'worm_tooth_blade' ? 'equipment' : 'misc', pattern, key: Object.fromEntries(Object.entries(key).map(([k, v]) => [k, it(v)])), result: { id: 'projecthero:' + id, count: 1 } });
const M = 'projecthero:martian_iron_ingot';
shaped('rover_wheel', [' L ', 'LML', ' L '], { L: 'leather', M });
shaped('rover_motor', ['MCM', 'CRC', 'MCM'], { M, C: 'copper_ingot', R: 'redstone_block' });
shaped('rover_battery', ['C C', 'MAM', 'MRM'], { M, C: 'copper_ingot', R: 'redstone', A: 'projecthero:ares_crystal' });
shaped('rover_canopy', ['GGG', 'GMG', 'M M'], { M, G: 'glass' });
shaped('thumper', [' R ', 'MPM', 'M M'], { M, P: 'piston', R: 'redstone_block' });
shaped('worm_tooth_blade', [' T', 'TC', 'S '], { T: 'projecthero:worm_tooth', C: 'projecthero:crimsonite_ingot', S: 'stick' });
const adv = (id, icon, frame, parent) => json(`${D}advancement/${id}.json`, { parent, display: { icon: { id: 'projecthero:' + icon }, title: { translate: `advancement.projecthero.${id}.title` }, description: { translate: `advancement.projecthero.${id}.description` }, frame, show_toast: true, announce_to_chat: true, hidden: false }, criteria: { code_trigger: { trigger: 'minecraft:impossible' } }, requirements: [['code_trigger']] });
adv('mars_rover', 'rover_beacon', 'goal', 'minecraft:adventure/root'); adv('sandworm', 'worm_tooth', 'challenge', 'projecthero:mars_rover');
{ const f = RES + '/data/minecraft/tags/block/mineable/pickaxe.json', s = fs.readFileSync(f, 'utf8'); if (!s.includes('projecthero:thumper"')) fs.writeFileSync(f, s.replace('"projecthero:rocket_pad",', m => m + (s.includes('\r\n') ? '\r\n' : '\n') + '    "projecthero:thumper",')); }
if (process.argv[2]) { const W = 1180, H = 300, px = Buffer.alloc(W * H * 4); for (let i = 0; i < W * H; i++) px.set([120, 110, 105, 255], i * 4); sheet.forEach((t, i) => { const k = 128 / t.n; for (let y = 0; y < 128; y++) for (let x = 0; x < 128; x++) { const s = (Math.floor(y / k) * t.n + Math.floor(x / k)) * 4; if (t.px[s + 3]) t.px.copy(px, ((10 + y) * W + 10 + i * 145 + x) * 4, s, s + 4); } }); PNG.write(process.argv[2], W, H, px); }
// the Sandworm's share for each fighter, and its egg
{ const roll = (name, min, max) => ({ rolls: 1, entries: [{ type: 'minecraft:item', name: 'projecthero:' + name, functions: [{ function: 'minecraft:set_count', count: { type: 'minecraft:uniform', min, max } }] }] });
  json(D + 'loot_table/gameplay/sandworm.json', { type: 'minecraft:gift', pools: [roll('worm_tooth', 2, 2), roll('ares_crystal', 3, 6), roll('martian_iron_ingot', 8, 14), roll('crimsonite_ingot', 2, 4)] });
  json(A + 'models/item/sandworm_spawn_egg.json', { parent: 'minecraft:item/template_spawn_egg' }); }
