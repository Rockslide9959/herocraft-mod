// Roads outside the town: in from the south, round the hill up to the bridge, through the gorge to the laboratory.
'use strict';
const C = require('./core.js'), L = require('./land.js'), { T, col, hgt, top, inn, set, hash } = C, { A } = require('./places.js');
exports.build = G => {
	G.st = L.dress();
	G.main = L.road([[545, 1090], [542, 1010], [540, 975], [552, 930], [548, 880], [512, 842], [470, 822], [432, 812], [414, 791]], 2.6);
	// up the hill: as far out as the hill is high there
	const P = [], low = 86, a0 = 2.5, turns = 1.36; for (let i = 0; i <= 160; i++) { const t = i / 160, h = C.lerp(low, L.HT, Math.min(1, t * 1.02)), r = L.spurR(h, 84) + 2.2 * (1 - t), a = a0 - turns * 6.283 * t; P.push([L.SPUR[0] + Math.cos(a) * r, L.SPUR[1] + Math.sin(a) * r, h]); } G.up = L.road(P, 2.6, T.ROAD, { shoulder: 4 });
	for (let v = 606; v < 676; v++) for (let u = A - 34; u < A + 36; u++) if (L.spur(u, v) < 26.4) { hgt[col(u, v)] = L.HT * 8; top[col(u, v)] = T.YARD; }
	// along the foot of the rock to the laboratory's door
	G.gorge = L.road([[506, 527, 84], [540, 528, 84], [590, 529, 84], [A + .5, 528.5, 84], [660, 530, 84], [694, 531, 86]], 2.7, T.ROAD, { shoulder: 3 });
	for (let v = 524; v < 533; v++) for (let u = A - 7; u <= A + 8; u++) { hgt[col(u, v)] = 84 * 8; top[col(u, v)] = T.YARD; }
};
