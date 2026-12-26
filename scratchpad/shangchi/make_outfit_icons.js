// v0.18.11 Shang-Chi's outfits: the six 16x16 item icons, in the colours of the two skins (make_suit.js has the worn textures).
//   node scratchpad/shangchi/make_outfit_icons.js
const PNG = require('../pnglib.js'), path = require('path');
const A = 'src/main/resources/assets/projecthero/textures/item/';
const P = { k: '0b0b0e', K: '1a1a1a', q: '262626', Q: '404040', W: '565656', n: '0f1a25', N: '1d3042', d: '4c0a0a', r: '730b0b', R: '941010', M: 'b81c18', Y: 'd21f1a',
	o: 'a8701e', g: 'd1962c', G: 'f1b240', H: 'ffd27a' };
const icons = {
	shang_chi_headband: ['................', '................', '....kkkkkkk.....', '..kkRMMMMMRkk...', '.kRMrrrrrrrMRk..', '.kMrkkkkkkkrMk..', '.kRrk.....krRkk.', '.kRMRkkkkkRMRrRk', '.kdRMMMMMMMRdkMk', '..kkrRRRRRrkkrRk', '....kkkkkkk.kRMk', '...........kMRkk', '..........kRRkMk', '..........kMkkRk', '...........k.krk', '..............k.'],
	shang_chi_jacket: ['................', '...kkk.rr.kkk...', '..kNnGkRRkGnNk..', '.kNnnnGggGnnnNk.', '.knRrNnnnnNrRnk.', 'kNRMkrNnnNrkMRNk', 'kGgokRrNNrRkogGk', 'kHGgkRMRRMRkgGHk', 'krrrkGRMMRGkrrrk', '.kkkkgGRRGgkkkk.', '....kRgKKgRk....', '....kRGKKGRk....', '...kRrGqqGrRk...', '...kRrGqqGrRk...', '...kggokkoggk...', '....kkkkkkkk....'],
	shang_chi_trousers: ['................', '...kkkkkkkkkk...', '...kNKGKKGKNk...', '...kRKGqqGKRk...', '...kRKGqqGKRk...', '...kRGKqqKGRk...', '...kRGqkkqGRk...', '...kRGqkkqGRk...', '...krGKkkKGrk...', '...kGKqkkqKGk...', '...kGKqkkqKGk...', '...kggokkoggk...', '...kKKKkkKKKk...', '...kGGgkkgGGk...', '...kkkkkkkkkk...', '................'],
	shang_chi_shoes: ['................', '................', '................', '..kkkkk.kkkkk...', '..krRMk.krRMk...', '..kdKqk.kdKqk...', '..krRMk.krRMk...', '..kGgok.kGgok...', '..kKqqkkkKqqkk..', '..kKKqGGkKKqGGk.', '..kKnKgGHKnKgGHk', '..kggogggkoggggk', '..kkkkkkkkkkkkkk', '................', '................', '................'],
	shang_chi_film_top: ['................', '...kkk....kkk...', '..kqqKkkkkKqqk..', '.kYMKKdrrdKKMYk.', 'kYMRKqdqqdqKRMYk', 'kMYkMKqrrqKMkYMk', 'kRMkRMKqqKMRkMRk', 'kQqkMYRKKRYMkqQk', '.kkkRMYMMYMRkkk.', '...krRMYYMRrk...', '...kRMRMMRMRk...', '...krRMYYMRrk...', '...kKrRMMRrKk...', '...kqKKrrKKqk...', '...kkkkkkkkkk...', '................'],
	shang_chi_film_trousers: ['................', '...kkkkkkkkkk...', '...kKKKqqKKKk...', '...kQqKKKKqQk...', '...kWQqKKqQWk...', '...kWQqKKqQWk...', '...kWQqkkqQWk...', '...kWQqkkqQWk...', '...kWQqkkqQWk...', '...kQQqkkqQQk...', '...kQqKkkKqQk...', '...kqqKkkKqqk...', '...kKKKkkKKKk...', '...kqKqkkqKqk...', '...kkkkkkkkkk...', '................'],
};
for (const [n, rows] of Object.entries(icons)) {
	const d = Buffer.alloc(16 * 16 * 4);
	if (rows.length !== 16) throw n;
	rows.forEach((s, y) => { if (s.length !== 16) throw n + ' row ' + y + ' ' + s.length; [...s].forEach((c, x) => { if (P[c]) d.set([...Buffer.from(P[c], 'hex'), 255], (y * 16 + x) * 4); else if (c !== '.') throw n + c; }); });
	PNG.write(path.join(A, n + '.png'), 16, 16, d);
}
console.log('ok');
