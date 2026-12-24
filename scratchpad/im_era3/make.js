// node scratchpad/im_era3/make.js <what> [suit]   (all | sheet | lineup | sentry | alt | marks)
'use strict';
const path = require('path');
const L = require('../lib_concept_models.js');
const rt = require('./rt.js');
const SC = path.join(__dirname, 'scenes.js');
const { build } = require(SC);
const args = process.argv.slice(2);
const oi = args.indexOf('--out'); const OUT = oi >= 0 ? args.splice(oi, 2)[1] : path.join(__dirname, '../../docs/screenshots/v0.18.11/iron_man_sentry_age');
const di = args.indexOf('--draft'); const Q = di >= 0 ? (args.splice(di, 1), 0.5) : 1;
const INFO = {
	sentinel: ['11', 'MK XI SENTINEL', 'THE SHIELD KNIGHT', 'GUARDS THE BASE UNDER A SHIELD DOME'],
	wraith: ['12', 'MK XII WRAITH', 'THE GHOST', 'SCOUTS UNSEEN AND MARKS ENEMIES THROUGH WALLS'],
	leviathan: ['13', 'MK XIII LEVIATHAN', 'THE DEEP-SEA HUNTER', 'PATROLS THE WATER AND DRAGS MOBS UNDER'],
	starbound: ['14', 'MK XIV STARBOUND', 'THE SATELLITE', 'WATCHES FROM HIGH UP AND LASERS WHAT YOU MARK'],
	legion: ['15', 'MK XV LEGION COMMAND', 'THE GENERAL', 'LEADS UP TO THREE PARKED SUITS'],
};
const DET = { sentinel: 'FOREARM SHIELD', wraith: 'COAT TAILS AND BLADES', leviathan: 'FINS AND TORPEDO TUBES', starbound: 'SOLAR WINGS', legion: 'HALF CAPE AND COMMAND MASTS' };
async function pic(name, arg, W, H) { const w = Math.round(W * Q), h = Math.round(H * Q); const sc = build(name, arg); if (Q < 1) sc.spp = 2; return rt.render(SC, name, arg, w, h, sc); }
const put = (cv, im, x, y) => { const b = Buffer.alloc(im.W * im.H * 4, 255); for (let i = 0; i < im.W * im.H; i++) { b[i * 4] = im.px[i * 3]; b[i * 4 + 1] = im.px[i * 3 + 1]; b[i * 4 + 2] = im.px[i * 3 + 2]; } cv.blit(b, im.W, im.H, Math.round(x * Q), Math.round(y * Q)); };
const canvas = (W, H) => new L.Canvas(Math.round(W * Q), Math.round(H * Q), [24, 26, 32]);
const text = (cv, s, x, y, k, c, o) => cv.text(s, x * Q, y * Q, Math.max(1, Math.round(k * Q)), c, o);
const save = (cv, f) => { cv.save(path.join(OUT, f)); console.log(path.join(OUT, f)); };
async function sheet(k) {
	const [n, title, sub] = INFO[k]; const P = 520, H = 960, cv = canvas(P * 3 + 640, H + 96);
	const v = [['FRONT', 0], ['SIDE', k === 'sentinel' ? 90 : -90], ['BACK', 180]];
	for (let i = 0; i < 3; i++) { put(cv, await pic('view', { k, yaw: v[i][1] }, P - 4, H), i * P, 96); text(cv, v[i][0], i * P + P / 2, 116, 3, [226, 232, 242], { align: 'center' }); }
	put(cv, await pic('helmet', { k }, 640, 640), P * 3, 96); text(cv, 'HELMET', P * 3 + 320, 116, 3, [226, 232, 242], { align: 'center' });
	put(cv, await pic('detail', { k }, 640, 316), P * 3, 740); text(cv, DET[k], P * 3 + 320, 1026, 2, [226, 232, 242], { align: 'center' });
	text(cv, title, 24, 26, 6, [244, 247, 252]); text(cv, sub, 24 + title.length * 36 + 30, 40, 4, [150, 184, 222]);
	save(cv, `${n}_${k}_suit.png`);
}
async function lineup(ks, file, title, names, player) {
	const W = 2200, H = names.length > 7 ? 550 : 1000, cv = canvas(W, H + 90); put(cv, await pic('lineup', { ks, player }, W, H), 0, 90); text(cv, title, 24, 24, 6, [244, 247, 252]); 
	const n = names.length; const sc = build('lineup', { ks, player }), w = (n - 1) * 1.75, d = (w / 2 + 1) / 0.42, f = (n > 7 ? 4 : 2.2) / 0.42;
	names.forEach((s, i) => text(cv, s, W / 2 + (i * 1.75 - w / 2) / d * f * H / 2, H + 46, n > 7 ? 2 : 3, [226, 232, 242], { align: 'center' })); save(cv, file);
}
async function sentry(k) { const [n, title, , job] = INFO[k]; const W = 1600, H = 1000, cv = canvas(W, H + 90); put(cv, await pic('sentry_' + k, {}, W, H), 0, 90); text(cv, title, 24, 14, 5, [244, 247, 252]); text(cv, 'SENTRY MODE - ' + job, 24, 58, 3, [150, 184, 222]); save(cv, `${n}_${k}_sentry.png`); }
(async () => {
	const what = args[0] || 'all', ks = args[1] ? args[1].split(',') : Object.keys(INFO);
	if (what === 'sheet' || what === 'all') for (const k of ks) await sheet(k);
	if (what === 'sentry' || what === 'all') for (const k of ks) await sentry(k);
	if (what === 'lineup' || what === 'all') await lineup(Object.keys(INFO), '10_lineup.png', 'ERA III - THE SENTRY AGE', ['PLAYER', 'SENTINEL', 'WRAITH', 'LEVIATHAN', 'STARBOUND', 'LEGION COMMAND'], true);
	if (what === 'marks' || what === 'all') await lineup(['mark_1', 'mark_1_v2', 'mark_iii', 'mark_4', 'mark_v', 'mark_2', 'mark_6', 'mark_vii', 'mark_9', ...Object.keys(INFO)], '16_next_to_mk1_to_mk9.png', 'MK I TO IX (IN GAME NOW) AND THE FIVE NEW SUITS', ['I', 'II', 'III', 'IV', 'V', 'VI', 'VII', 'VIII', 'IX', 'XI', 'XII', 'XIII', 'XIV', 'XV'], false);
})();
