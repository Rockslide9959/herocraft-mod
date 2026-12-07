// ACT 3, the crested walker, blocky: THE ONE IN THE GAME (act3.js is the smooth spare). Same bones and pivots, plus digL/R and thumbL/R (the claws of each hand).
const { V, both, inT } = require('./lib.js'), { turn, hang, make, finish, STAR } = require('./blocky.js');

module.exports = function () {
	const { m, P, box } = make(3, 512), Y = v => turn([0, v, 0]);
	m.bone('body', null, [0, 26, 0]);
	// --- the shell: a stack of blocks, hot pink with gold rivets
	const O = Y(28.4);
	box(O, [0, 2, 0], [14, 4, 11], { front: ['h', 'h', 'f'], side: ['h', 'h', 'f'], back: ['h', 'h', 'f'], bottom: ['f'] });
	box(O, [0, 7.5, -0.5], [16, 7, 13], { front: ['pppppppppppppppp', 'pYppppppppppppYp', 'pppppppppppppppp', 'hhhhhhhhhhhhhhhh', 'hhhYhhhhhhhhYhhh', 'hhhhhhhhhhhhhhhh', 'ffffffffffffffff'], side: ['p', 'p', 'p', 'h', 'h', 'h', 'f'], back: ['p', 'p', 'p', 'h', 'h', 'h', 'f'], top: ['p'], bottom: ['f'] });
	box(O, [0, 13, -0.75], [14, 4, 11], { front: ['l', 'p'], side: ['p'], back: ['p', 'p', 'p', 'h'], top: ['l'] });
	box(O, [0, 16, -1], [10, 2, 8], { all: ['p'], top: ['l'] });
	box(O, [0, 17.5, -1], [6, 1, 6], { all: ['l'] });
	// the crest: a navy fin in steps, from the brow over the back
	[[8, 5, 13], [6, 9, 17], [4, 10, 20], [2, 14, 22], [0, 14, 24], [-2, 14, 22], [-4, 13, 20], [-6, 10, 17], [-8, 9, 14]].forEach(([z, lo, hi]) => {
		const h = Math.round(hi - lo), n = ['N', ...Array(h - 1).fill('n')]; box(O, [0, hi - h / 2, z], [2, h, 2], { all: n, top: ['N'], bottom: ['b'] });
	});
	both((s, S) => {
		// the face: a tall pale panel either side of the crest, rivets over breathing holes
		m.on('body'); const M = ['lll', 'lll', 'lYl', 'lll', 'lYl', 'lll', 'lkl', 'lll', 'lkl', 'lll', 'pmp', 'ddd'];
		box(O, [s * 2.6, 8.2, 6.5], [3, 12, 2], { front: M, side: ['pd'], top: ['l'], bottom: ['f'], all: ['p'] });
		for (const x of [4.5, 6.6]) box(O, [s * x, 0.6, 5 - (x - 4.5)], [2, 2, 2], { all: ['s', 'S'], top: ['s'] });
		// feelers with ball tips
		m.bone('ant' + S, 'body', [s * 5, 44.5, 0]);
		const a = [s * 4.8, 44.2, 1], b = [s * 8.6, 47.6, 2], c = [s * 12.2, 45.2, 3.1];
		box(hang(a, b), [0, -2.4, 0], [1, 5, 1], 'Y'); box(hang(b, c), [0, -2, 0], [1, 5, 1], 'G'); box(turn(c), [0, -0.2, 0], [2, 2, 2], { all: ['n'], top: ['N'] });
	});
	// --- a navy belly in a frame of rods, the pink hips behind it
	m.on('body'); const U = Y(0);
	box(U, [0, 23.5, 0.5], [8, 8, 8], { front: ['bnnnnnnb', 'bnNNNNnb', 'bnNNNNnb', 'bnnnnnnb', 'bbbbbbbb', 'bnnnnnnb', 'bnnnnnnb', 'bbbbbbbb'], side: ['n', 'n', 'n', 'n', 'b', 'n', 'n', 'b'], all: ['n'], bottom: ['b'] });
	box(U, [0, 18, 0.5], [6, 3, 6], { all: ['n', 'n', 'b'], bottom: ['b'] }); box(U, [0, 16, 0.5], [4, 1, 4], 'b');
	box(U, [0, 17, -2.2], [10, 4, 5], { all: ['p', 'h', 'h', 'f'], top: ['p'] });
	both((s, S) => {
		const J = [[s * 6.0, 29.4, 3.2], [s * 7.0, 25.0, 2.4], [s * 5.2, 19.8, 1.6]];
		m.on('body'); box(hang(J[0], J[1]), [0, -2, 0], [1, 3, 1], 'S'); box(hang(J[1], J[2]), [0, -2.5, 0], [1, 4, 1], 'h'); J.slice(1).forEach(p => box(turn(p), [0, 0, 0], [2, 2, 2], { all: ['s', 'S'], top: ['s'] }));

		// --- navy shoulders, a star on each; long arms, navy hands, silver claws
		m.bone('arm' + S, 'body', [s * 12.2, 37, 0]);
		const B = turn([s * 13.0, 37.2, 0], 0, s * 14); box(B, [0, 0, 0], [9, 7, 7], { all: ['n'], top: ['N'], bottom: ['b'], [s > 0 ? 'left' : 'right']: STAR }); box(B, [0, 0, 0], [7, 9, 7], { all: ['N', 'n'], top: ['N'], bottom: ['b'] });
		box(B, [0, 0, 0], [7, 7, 9], { front: STAR, back: STAR, all: ['n'], top: ['N'], bottom: ['b'] });
		const E = [s * 15.8, 24.6, -0.9], hA = hang([s * 13.8, 33.4, 0.2], E);
		box(hA, [0, -3.6, 0], [4, 6, 4], { all: ['p', 'p', 'p', 'p', 'h'], top: ['p'], bottom: ['f'] });
		m.bone('fore' + S, 'arm' + S, [s * 15.7, 24.6, -0.9]);
		box(turn(E), [0, 0, 0], [3, 3, 3], { all: ['s', 's', 'S'], top: ['s'] }); box(turn(E), [s * 2, 0, 0], [1, 2, 2], 'n');
		const W = [s * 14.8, 13.6, 4.2], hB = hang([s * 15.8, 23.6, -0.6], W); box(hB, [0, -4, 0], [4, 6, 4], { all: ['l', 'p', 'p', 'p', 'p', 'h'], bottom: ['f'] }); box(hB, [0, -8.1, 0], [2, 3, 2], 'h');
		m.bone('hand' + S, 'fore' + S, [s * 14.6, 13.6, 4.3]); const D = turn([s * 14.5, 13.0, 4.6]); box(D, [0, 0, 0], [5, 2, 5], { all: ['N', 'n'], top: ['N'], bottom: ['b'] });
		const claw = (x, z, n) => box(D, [x, -1 - n / 2, z], [1, n, 1], { all: ['S', 's'] });
		m.bone('dig' + S, 'hand' + S, inT(D, 0, -P, 1.5 * P)); claw(-2, 1.5, 5); claw(0, 2, 6); claw(2, 1.5, 5);
		m.bone('thumb' + S, 'hand' + S, inT(D, 0, -P, -2 * P)); claw(0, -2, 4);

		// --- legs on spiked feet
		m.bone('leg' + S, 'body', [s * 4.2, 18, -0.6]); const K = [s * 7.3, 11.0, 2.9], F = [s * 7.2, 4.2, -0.7];
		const t = hang([s * 4.6, 17.8, -0.5], K); box(t, [0, 0, 0], [3, 2, 3], 'S'); box(t, [0, -3.4, 0], [4, 5, 4], { all: ['p', 'h', 'h', 'h', 'f'], top: ['p'], bottom: ['f'] });
		m.bone('shin' + S, 'leg' + S, K); box(turn(K), [0, 0, 0], [3, 3, 3], { all: ['s', 's', 'S'], top: ['s'] });
		box(hang(K, F), [0, -4, 0], [3, 5, 3], { all: ['l', 'p', 'p', 'p', 'h'], bottom: ['f'] }); const Q = turn([F[0], 3.2, F[2]]); box(Q, [0, 0.2, 0], [2, 2, 2], 'S');
		for (const a of [0, 120, -120]) { const T = turn(Q.o, 0, a + s * 14); box(T, [0, -0.3, 1.9], [2, 1, 3], { all: ['h'], top: ['p'] }); box(T, [0, -2.2, 3], [1, 3, 1], { all: ['s', 's', 'S'] }); }
	});
	return finish(m);
};
