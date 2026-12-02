// v0.17.7 Cyborg revamp: the Crude Mother Box item icon (16x16) and the origin palette (16x2, 8 colours like cyborg_tech.png).
// Original design: a dented, riveted iron cube held shut with redstone seams, a cracked cyan core showing through, a loose wire.
// node scratchpad/v0177/gen_crude_mother_box.js
'use strict';
const fs = require('fs');
const path = require('path');
const { encodePng } = require('../lib_png.js');
const root = path.resolve(__dirname, '../..');
const T = p => path.join(root, 'src/main/resources/assets/projecthero/textures', p);
const hex = h => [parseInt(h.slice(1, 3), 16), parseInt(h.slice(3, 5), 16), parseInt(h.slice(5, 7), 16), 255];
const C = {
	'.': [0, 0, 0, 0], k: hex('#1c1d22'), d: hex('#4a4c55'), m: hex('#7b7e88'), l: hex('#a9acb5'), w: hex('#d4d6dc'),
	r: hex('#b3170f'), R: hex('#ff3b2a'), c: hex('#2fb8e0'), C: hex('#9ff4ff'), y: hex('#e8c030'), b: hex('#3a2a20'),
};
const icon = [
	'................',
	'...........yy...',
	'..kkkkkkkkkk.y..',
	'.kwlllllllldk.y.',
	'.klmmRmmmmmldk.y',
	'.klmmrmmmlmmdk..',
	'.kRrrrRmCCmmdk..',
	'.klmmmmCccCmdk..',
	'.klmlmmCcCCrRk..',
	'.klmmmmmCCmrdk..',
	'.kldmmmmmmmRdk..',
	'.klmmrRmmlmmdk..',
	'.kldddrdddddkk..',
	'..kkkkRkkkkkk...',
	'................',
	'................',
];
const px = Buffer.alloc(16 * 16 * 4);
icon.forEach((row, y) => [...row].forEach((ch, x) => { const c = C[ch] || C['.']; px.set(c, (y * 16 + x) * 4); }));
fs.writeFileSync(T('item/crude_mother_box.png'), encodePng(16, 16, px));
// the palette: IRON_DARK, IRON, IRON_LIGHT, REDSTONE, CORE, BLACK, BLOOD, BLOOD_DARK (each 2 px wide)
const pal = ['#45474f', '#7d808a', '#b4b7bf', '#e0261a', '#7fe6ff', '#141418', '#8e1010', '#4e0607'].map(hex);
const pp = Buffer.alloc(16 * 2 * 4);
for (let y = 0; y < 2; y++) for (let x = 0; x < 16; x++) pp.set(pal[x >> 1], (y * 16 + x) * 4);
fs.mkdirSync(T('entity/cyborg'), { recursive: true });
fs.writeFileSync(T('entity/cyborg/crude_mother_box.png'), encodePng(16, 2, pp));
console.log('wrote item/crude_mother_box.png and entity/cyborg/crude_mother_box.png');
