// node compare.js <outDir> : front / side / three-quarter / roar renders of both apes (then compare.sh puts them under the references)
'use strict';
const path = require('path'); const L = require('./lib.js'); const { brown, gold, it, hb, hg, BG } = require('./preview.js');
const out = process.argv[2];
const ROAR = { jaw: [34, 0, 0], head: [-22, 0, 0], neck: [-8, 0, 0], chest: [-10, 0, 0], right_arm: [-60, 0, 70], left_arm: [-60, 0, -70], right_forearm: [0, 0, 70], left_forearm: [0, 0, -70], right_fingers: [70, 0, 0], left_fingers: [70, 0, 0] };
for (const [n, title, M, h] of [['great_ape', 'GREAT APE (new)', brown, hb], ['golden_great_ape', 'GOLDEN GREAT APE (new)', gold, hg]])
	L.sheet(path.join(out, n + '_renders.png'), title, '', [
		{ label: 'front', cam: { yaw: 0, pitch: 5 }, items: [it(M, h)] }, { label: 'side', cam: { yaw: 90, pitch: 4 }, items: [it(M, h)] },
		{ label: 'three-quarter', cam: { yaw: 35, pitch: 8 }, items: [it(M, h)] }, { label: 'roar', cam: { yaw: 15, pitch: 2 }, items: [it(M, h, ROAR)] }],
		{ panelH: 800, minW: 2400, maxW: 2400, bg: BG, ss: 2, bloom: 0.3 });
