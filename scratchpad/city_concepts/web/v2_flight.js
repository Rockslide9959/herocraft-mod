// Video 2: a flight from the farms to downtown and out over the river, day turning into night.
'use strict';
const hourText = h => { h = ((h % 24) + 24) % 24; const m = Math.floor((h % 1) * 6) * 10; return String(Math.floor(h)).padStart(2, '0') + ':' + String(m).padStart(2, '0'); };
/** Small clock, top right under the concept mark. */
function clock(x, W, h, s = '') { const k = 5, tx = hourText(h), w = Math.max(textW(tx, k), s ? textW(s, 3) : 0) + 40; x.fillStyle = 'rgba(0,0,0,.55)'; x.fillRect(W - w - 27, 72, w, s ? 96 : 60); text(x, tx, W - 27 - w / 2, 84, k, h < 19.3 && h > 6 ? '#ffe9a8' : '#a8c4ff', .5); if (s) text(x, s, W - 27 - w / 2, 134, 3, '#d0d6de', .5); }
{ const K = [[0, [-36, 48, 362, 30, 47, 348]], [4, [2, 53, 370, 70, 50, 342]], [8, [66, 66, 371, 165, 58, 335]], [12, [140, 84, 392, 215, 60, 438]], [16.5, [226, 73, 458, 300, 58, 405]], [19.5, [297, 63, 424, 301, 60, 330]], [23, [300, 59, 340, 302, 60, 284]], [25.2, [302, 60, 303, 350, 60, 297]], [28.5, [372, 64, 300, 440, 62, 301]], [32, [446, 77, 304, 505, 66, 322]], [35, [493, 95, 345, 470, 78, 425]], [38, [508, 114, 384, 395, 78, 330]], [41, [518, 122, 392, 330, 82, 305]]];
	const CAP = [[.4, 3.6, 'Farms on the edge of the city'], [6.4, 9.8, 'Old town'], [12, 15.4, 'The market'], [18.6, 22, 'Downtown, as the lights come on'], [27.4, 30.6, 'Across the river, to the docks'], [35.8, 40, '600 by 600 blocks, about 250 people with a home and a job']];
	const hour = t => path([[0, [15.6]], [8, [17.2]], [16, [18.5]], [24, [19.6]], [32, [20.8]], [41, [21.8]]], t)[0];
	SCENES.v2 = { file: '2_flight_over_the_city', length: 41, world: () => buildCity(), setup(c) { const w = c.w; for (let x = 0; x < OFF + 5; x++) for (let z = OFF + 335; z < OFF + 385; z++) for (let y = G; y < G + 16; y++) if (/_log|_leaves/.test(ST.base[w.get(x, y, z)])) w.set(x, y, z, 0); }, frame(c, t) {
		const { x, W, H } = c, k = path(K, t), eye = c2(k[0], k[1], k[2]), cam = c.camera(eye, c2(k[3], k[4], k[5]), 66), f = V.norm(V.sub(cam.at, eye)), h = hour(t);
		crowd(c, t, { n: 420, near: V.add(eye, V.mul(f, 45)), r: 85 }); smoke(c, cam, t);
		c.show(cam, envAt(h, -.35), { c: V.add(eye, [f[0] * 45, -10, f[2] * 45]), r: [60, 330] }, { time: t });
		mark(x, W, H, 'Flight over the city'); clock(x, W, h); for (const [a, b, m] of CAP) caption(x, W, H, m, inOut(t, a, a + .4, b - .4, b)); const d = Math.max(1 - t * 1.5, (t - 40.4) * 1.7); if (d > 0) { x.fillStyle = `rgba(0,0,0,${d})`; x.fillRect(0, 0, W, H); } } };
}
