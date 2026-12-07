// ACT 2, the little machine, blocky: THE ONE IN THE GAME (act2.js is the smooth spare). Same bones and pivots, plus lidL/R (a blink, as in Act 1).
const { V, both, inT } = require('./lib.js'), { turn, hang, make, finish, BURST } = require('./blocky.js');

module.exports = function () {
	const { m, P, box } = make(2, 512);
	m.bone('body', null, [0, 14, -1]); m.bone('base', 'body', [0, 11, -2]); m.bone('head', 'body', [0, 24, -0.4]);

	// --- the drum: a round of two boxes lying on its side, navy studs, a sunburst on each end
	const B = turn([0, 5.6, -2]), drum = ['p', 'h', 'h', 'h', 'h', 'h', 'h', 'h', 'f'], studs = ['h', 'hnhhnhhnh', 'h', 'h', 'h', 'hnhhnhhnh', 'h'];
	m.on('base');
	box(B, [0, 0, 0], [9, 9, 7], { front: drum, back: drum, side: drum, top: ['ppppppppp', 'ppnnnnnpp', 'ppnnNnnpp', 'ppnNNNnpp', 'ppnnNnnpp', 'ppnnnnnpp', 'ppppppppp'], bottom: ['f'] });
	box(B, [0, 0, 0], [9, 7, 9], { front: studs, back: studs, side: ['h'], top: ['p'], bottom: ['f'] });
	both(s => {
		box(B, [s * 5, 0, 0], [1, 7, 7], { [s > 0 ? 'left' : 'right']: BURST, all: ['n'], top: ['N'] });
		box(B, [s * 2, 4.5, 0], [1, 3, 5], { all: ['p', 'h'], top: ['l'] }); // the two handles the spine sits between
	});
	[[4.2, 1.4], [-4.2, 1.4], [4.0, -5.2], [-4.0, -5.2]].forEach(([x, z], i) => {
		m.bone('leg' + i, 'base', [x, 1.8, z]); const s = Math.sign(x), f = z > -2 ? 1 : -1, K = [x + s * 2.5, 1.5, z + f * 1.4];
		box(hang([x, 2.2, z], K), [0, -1, 0], [1, 2, 1], 'f');
		const T = hang(K, [x + s * 1.9, -5.4, z + f * 1.8]); box(T, [0, 0, 0], [2, 2, 2], { all: ['n'], top: ['N'] }); box(T, [0, -3.2, 0], [1, 5, 1], { all: ['s', 's', 's', 'S', 'S'] });
	});

	// --- the spine, curving back; the girdle, the grille on its chest, a winged collar
	m.on('body');
	[-2.1, -2.9, -3.2, -2.8, -1.9, -0.9].forEach((z, i) => {
		const T = turn([0, 10.6 + i * 2 * P, z * P]); box(T, [0, 0.5, 0], [2, 1, 2], 'm'); box(T, [0, 1.5, 0], [4, 1, 3], { all: ['f'], top: ['d'], bottom: ['m'] });
	});
	const G = turn([0, 21.3, 0.6]);
	box(G, [0, -1.5, 0.6], [5, 5, 2], { front: ['fffff', 'hmhmh', 'hmhmh', 'hmhmh', 'fffff'], top: ['d'], all: ['f'] });
	both(s => {
		box(turn([s * 1.6, 21.2, 0], 0, 0, s * 18), [s * 2, 0, 0], [5, 2, 1], { all: ['d', 'f'], top: ['p'] });
		box(turn([s * 6.2, 23.0, 0.2]), [0, 0, 0], [3, 3, 3], { front: ['ddd', 'dnd', 'ddd'], back: ['ddd', 'dnd', 'ddd'], all: ['d'], top: ['p'], bottom: ['f'] });
		const T = turn([s * 3.4, 25.0, -2], -14, 0, s * 14); box(T, [s * 2.5, 0, 0], [6, 1, 4], { mirror: s < 0, top: ['hhhhhh', 'pppppp', 'pppppp', 'hhhhhh'], all: ['h'], bottom: ['f'] }); box(T, [s * 6.5, 0, -0.5], [2, 1, 3], { all: ['h'], top: ['p'] }); box(T, [s * 8.5, 0, -1], [2, 1, 2], 'l');
	});

	// --- the helmet: a pale visor, two dot eyes, the drip-shaped mouth guard, three stars
	const H = turn([0, 29.6, -0.2]), FZ = -0.2 + 4 * P;
	m.on('head');
	box(H, [0, 0, 0], [9, 11, 8], {
		front: ['dpppYpppd', 'ppYYYYYpp', 'pppYYYppp', 'pYpYpYpYp', 'plllllllp', 'plklllklp', 'plklllklp', 'plllllllp', 'hmlmlmlmh', 'hmhmhmhmh', 'fhhhhhhhf'],
		side: ['dppppppd', 'p'], back: ['dpppppppd', 'ppppppppp', 'ppppppppp', 'hhhhhhhhh', 'ppppppppp', 'ppppppppp', 'ppppppppp', 'hhhhhhhhh', 'ppppppppp', 'dpppppppd', 'ddddddddd'], top: ['p'], bottom: ['f'] });
	box(H, [0, 6, 0], [7, 1, 6], { all: ['p'], top: ['p'] });
	const A = turn([0, 37.2, -0.6]); // the headset's band
	box(A, [0, 0, 0], [7, 2, 2], { front: ['nnpppnn', 'bnhhhnb'], back: ['nnpppnn', 'bnhhhnb'], top: ['NNlllNN'], all: ['n'] });
	both((s, S) => {
		m.on('head'); box(H, [s * 5, 0, -0.5], [1, 9, 7], { [s > 0 ? 'left' : 'right']: ['n', ...BURST, 'n'].map(r => r.length > 1 ? r : 'nnnnnnn'), all: ['n'], top: ['N'] });
		const r = 1.45, LP = [s * 2 * P, 29.6, FZ + 0.06 - r]; m.bone('lid' + S, 'head', LP); // over the eye when it turns 1.45
		box(turn(LP, -1.45 * 180 / Math.PI), [0, 0, r / P - 0.5], [1.05, 2.1, 1], { front: ['l', 'd'] }, { skip: ['back', 'left', 'right', 'top', 'bottom'] });
		// the headset's arms and their navy eyes
		m.bone('pod' + S, 'head', [s * 3.8, 36.4, -0.6]);
		const a = [s * 3.9, 37.1, -0.6], b = [s * 8.6, 35.8, -0.2], pc = [s * 13.6, 31.4, 0.6];
		box(hang(a, b), [0, -2, 0], [2, 5, 2], { all: ['h', 'p', 'h', 'p', 'h'] }); box(hang(b, pc), [0, -1.5, 0], [1, 5, 1], { all: ['p', 'h', 'p', 'h', 'p'] });
		const T = turn(pc, 0, s * 8); box(T, [0, 0, 0], [6, 4, 4], { all: ['n'], top: ['N'], bottom: ['b'] }); box(T, [0, 0, 0], [4, 6, 4], { all: ['N', 'n'], top: ['N'], bottom: ['b'] });
		box(T, [0, 0, 0], [4, 4, 6], { front: ['rrrr', 'rkkr', 'rkkr', 'RRRR'], all: ['b'] });

		// --- arms: a rod, a slotted gauntlet, a pincer
		m.bone('arm' + S, 'body', [s * 6.2, 23.2, 0.3]);
		const E = [s * 10.9, 20.6, 0.2]; box(hang([s * 6.4, 23.0, 0.3], E), [0, -2.5, 0], [1, 4, 1], 'f'); box(turn(E), [0, 0, 0], [2, 2, 2], { all: ['n'], top: ['N'] });
		m.bone('fore' + S, 'arm' + S, E);
		const F = hang([s * 11.2, 20.9, -0.6], [s * 10.0, 16.4, 8.2]), dn = V.mul(F.y, -1), tip = inT(F, 0, -8.6 * P, 0); // its 'front' is the upper side
		box(F, [0, -4, 0], [4, 8, 4], { front: ['hhhh', 'hmmh', 'hpph', 'hmmh', 'hpph', 'hmmh', 'hpph', 'hhhh'], side: ['phhf'], back: ['f'], top: ['f'], bottom: ['m'] });
		box(F, [0, -7, 0], [6, 1, 6], { all: ['p'], front: ['l'], back: ['d'], bottom: ['d'] });
		for (const [nm, k] of [['clawU', 1], ['clawD', -1]]) {
			m.bone(nm + S, 'fore' + S, V.add(tip, V.mul(F.z, k * 1.2)));
			const q = { all: [k > 0 ? 'p' : 'h'], [k > 0 ? 'back' : 'front']: ['m'] };
			box(F, [0, -9.5, k * 1.75], [3, 3, 1], q); box(F, [0, -12, k * 1.25], [2, 2, 1], q); box(F, [0, -13.5, k * 0.6], [1, 1, 1], 'l');
		}
	});
	return finish(m);
};
