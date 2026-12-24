// The five Sentry Age designs. Front / back rows are the half from the outer edge to the centre line (mirrored).
// Limb rows: front = outer -> inner, outer side = back -> front. Rows run top to bottom, two per model pixel.
'use strict';
const { suit, R } = require('./suits.js');
const L = (a, b, c) => ({ 0: a, 1: b || a, 2: c || a });

// ================================================================ Mk XI SENTINEL -- the shield knight
const sentinel = () => suit('mk11', {
	mats: { P: R.cobalt, S: R.silver, T: R.brass, under: R.gun, D: R.gun, lights: L([150, 232, 255]) },
	head: {
		front: ['PPPPPPPT', 'PPPPPPPT', 'PPPPPPPT', 'PPSSSPPT', 'PPSSSSPT', 'PPSSSSST', 'PPSSSSSS', 'PPddddSS', 'PPS000dS', 'PPSS000S', 'PPSSSSSS', 'PPPSSSSS', 'pPPSSSSS', 'pPPPSddd', 'ppPPSSSS', 'dppPPSSS'],
		side: ['3:PPPPPPPPPPPPPPPP', 'PPPPPPPPPPPPPPSS', 'PPPPppppppPPPPSS', 'PPPpTTTTTTpPPPPS', 'PPPpTSSSSTpPPPPS', 'PPPpTSddSTpPPPPP', 'PPPpTSddSTpPPPSS', 'PPPpTSSSSTpPPPPS', 'PPPpTTTTTTpPPPPS', 'PPPPppppppPPPPPS', 'pPPPPPPPPPPPPPPP', 'ppPPPPPPPPPPPPPP', 'dppppPPPPPPPPPPP', 'ddddpppppPPPPPPP'],
		back: ['4:PPPPPPPT', '4:PPPPPPpT', '2:pPPPPppT', '2:ppPPpddT', '2:dppppddd', '2:dddddddd'],
		top: ['16:PPPPPPPT'],
	},
	body: {
		front: ['PPPSSddd', 'PPPPSSSd', 'PPPPPPSS', 'PPPPPPPT', 'PPPPPPTT', 'PPPPPTT0', 'PPPPPT00', 'PPPPPT00', 'PPPPPTT0', 'PPPPPPTT', 'pPPPPPPT', 'ppPPPPPP', '..pppPPP', '.SS..ppp', '.SSSS...', '.SSSSSSS', '..SSSSSS', '........', '.SSSSSSS', '.dSSSSSS', '........', 'TTTTTTTT', 'PPPPTTTT', 'PPPPPPPT'],
		back: ['PPPPPPPP', 'PPPPPPPP', 'PPSSSPPT', 'PSSSSSPT', 'PSdddSPT', 'PSd00SPT', 'PSd00SPT', 'PSdddSPT', 'PSSSSSPT', 'PPSSSPPT', 'pPPPPPPT', 'ppPPPPPT', '..ppPPPT', '.SS.pppT', '.SSSS..d', '3:.SSSSSSd', '........', '2:.SSSSSSd', 'TTTTTTTT', 'PPPPPPTT', 'PPPPPPPT'],
		side: ['4:PPPPPPPP', '6:pPPPPPPp', '2:pppppppp', '5:.SSSSSS.', '........', '3:..SSSS..', 'TTTTTTTT', '2:PPPPPPPP'],
	},
	arm: {
		front: ['9:PPPPPPPp', '........', '3:.SSSSSS.', '........', 'TTTTTTTT', '6:PPPPPPPp', '3:dSSSSSSd'],
		back: ['9:PPPPPPPp', '........', '3:.SSSSSS.', '........', 'TTTTTTTT', '6:PPPPPPPp', '3:dddddddd'],
		outer: ['9:PPPPPPPP', '........', '3:.SSSSSS.', '........', 'TTTTTTTT', 'PPPPPPPP', '4:PPSSSSPP', 'PPPPPPPP', '3:dSSSSSSd'],
		end: ['dddddddd', 'dSSSSSSd', 'dSddddSd', '2:dSd00dSd', 'dSddddSd', 'dSSSSSSd', 'dddddddd'],
	},
	leg: {
		front: ['PPPPPPPP', '5:.SSSSSS.', '.SSSSSS.', '........', 'PPPTTPPP', '3:PPPTTPPP', 'pPPPPPPp', '........', '6:PPPPPPPP', 'TTTTTTTT', '3:SSSSSSSS'],
		back: ['7:.SSSSSS.', '2:........', '3:..SSSS..', '........', '7:PPPPPPPP', 'TTTTTTTT', '3:SSSSSSSS'],
		outer: ['PPPPPPPP', '6:.SSSSSSS', '........', '4:pPPPPPPp', '2:........', '6:PPPPPPPP', 'TTTTTTTT', '3:SSSSSSSS'],
		end: ['dddddddd', '6:dd0000dd', 'dddddddd'].flatMap(r => r.startsWith('6:') ? ['2:dddddddd', '2:ddd00ddd', '2:dddddddd'] : [r]),
	},
	raise: [
		['head', 'north', 2, 3, 14, 15, 0.35], ['head', 'side', 3, 4, 11, 12, 0.35],
		['body', 'north', 1, 1, 15, 12, 0.5], ['body', 'north', 4, 3, 12, 11, 0.75], ['body', 'north', 2, 15, 14, 17, 0.3], ['body', 'north', 2, 18, 14, 20, 0.3], ['body', 'north', 0, 21, 16, 22, 0.4], ['body', 'north', 4, 22, 12, 24, 0.35],
		['body', 'south', 1, 2, 7, 10, 0.7], ['body', 'south', 9, 2, 15, 10, 0.7], ['body', 'south', 6, 2, 10, 14, 0.35], ['body', 'side', 0, 21, 8, 22, 0.35],
		['arm', 'front'.replace('front', 'north'), 0, 15, 8, 20, 0.35], ['arm', 'outer', 0, 15, 8, 20, 0.35], ['arm', 'south', 0, 15, 8, 20, 0.35],
		['leg', 'north', 1, 8, 7, 13, 0.6], ['leg', 'north', 0, 14, 8, 20, 0.35], ['leg', 'outer', 0, 14, 8, 20, 0.35], ['leg', 'south', 0, 14, 8, 20, 0.35], ['leg', 'north', 0, 21, 8, 24, 0.55], ['leg', 'outer', 1, 1, 8, 6, 0.25],
	],
	fins(fin, pair) {
		// knight's crest along the helmet
		fin('head', [-0.5, 31.9, -4.6, 0.5, 33.1, 3.9], 'T'); fin('head', [-0.5, 27, 3.9, 0.5, 32.6, 4.7], 'T');
		// square tower pauldrons: three lames
		pair('arm_r', [-8.75, 21.6, -2.7, -3.7, 24.9, 2.7], 'P', { rot: [0, 0, 6] });
		pair('arm_r', [-9.0, 24.4, -2.95, -3.9, 25.1, 2.95], 'T', { rot: [0, 0, 6] });
		pair('arm_r', [-8.6, 20.2, -2.5, -4.6, 21.8, 2.5], 'S', { rot: [0, 0, 3] });
		// the kite shield on the left forearm (its emitter line is the only light)
		const o = { art: { w: 14, h: 24, faces: ['east'], half: true, rows: ['TTTTTTT', 'TSSSSSS', '2:TSPPPPP', '2:TSPPPPT', '2:TSPPPTT', '2:TSPPTT0', '4:TSPPT00', '2:TSPPTT0', '2:TSPPPTT', '2:TSPPPPT', '2:TSPPPPP', 'TSSSSSS', 'TTTTTTT'] } };
		fin('arm_l', [8.45, 10.8, -3.4, 9.05, 21.4, 3.4], 'S', o); fin('arm_l', [8.5, 9.4, -2.3, 9.0, 10.9, 2.3], 'T'); fin('arm_l', [8.5, 8.4, -1.1, 9.0, 9.5, 1.1], 'T'); fin('arm_l', [8.0, 14, -1, 8.5, 18, 1], 'd');
	},
});

// ================================================================ Mk XII WRAITH -- the hooded ghost
const wraith = () => suit('mk12', {
	mats: { P: R.black, S: R.ash, T: R.gun, under: R.black, D: R.black, lights: L([196, 120, 255]) },
	head: {
		front: ['PPPPPPPP', 'PPPPPPPP', 'PPPPPPPp', 'PPPPPPpp', 'PPPPPpdd', 'PPPPpdSS', 'PPPpdSSS', 'PPpdSSSS', 'PPp00dSS', 'PPpS000S', 'PPpSSSSS', 'PPPpSSSS', 'PPPpSSSS', 'pPPPpSSS', 'ppPPPpSS', 'dppPPPpS'],
		side: ['2:PPPPPPPPPPPPPPPP', 'PPPPPPPPPPPPPPPp', 'PPPPPPPPPPPPPPpp', 'PPPPPPPPPPPPPppp', 'PTTTTTPPPPPPPPpp', 'PPPTTTTTTPPPPPPp', 'PPPPPTTTTTTPPPPp', 'PPPPPPPTTTTTPPPp', 'pPPPPPPPPPPPPPPP', 'pPPTTTTTPPPPPPPP', 'ppPPPTTTTTTPPPPP', 'ppPPPPPPPPPPPPPP', 'dppPPPPPPPPPPPPP', 'ddpppPPPPPPPPPPP', 'ddddppppppPPPPPP'],
		back: ['3:PPPPPPPP', '3:PPPPPPPp', '3:pPPPPPpT', '3:pPPPPpTT', '2:ppPPpTTT', '2:dppppppd'],
		top: ['16:PPPPPPPP'],
	},
	body: {
		front: ['PPPPpddd', 'PPPPPppd', 'SPPPPPpp', 'SSPPPPPp', 'PSSPPPPP', 'PPSSPPP0', 'PPPSSP00', 'PPPPSSP0', 'pPPPPSSP', 'ppPPPPSS', 'PppPPPPS', 'PPpppPPP', '.PPp.ppP', '.TPPp...', '..TPPPpp', '.T..TPPP', '.TTT..TT', '...TTTT.', '.TT..TTT', '.TTTT...', '...TTTTT', 'PPPPPPPP', 'pPPPPSSP', '.pPPPPSS'],
		back: ['PPPPPPPP', 'PPPPPPPP', 'PPPPPPpT', 'PSPPPPpT', 'PSSPPPpT', 'PPSSPPpT', 'PPPSSPpT', 'PPPPSSpT', 'pPPPPSpT', 'ppPPPPpT', '.ppPPPpT', '..ppPPpT', '3:.T.ppPpT', '3:.TT.pppT', '3:.TTT.ppT', 'PPPPPPPP', '2:pPPPPPPP'],
		side: ['9:pPPPPPPp', '3:.pPPPPp.', '2:.TTTTTT.', '........', '2:.TTTTTT.', '........', '3:..TTTT..', 'PPPPPPPP', '2:pPPPPPPp'],
	},
	arm: {
		front: ['2:PPPPPPPp', '4:pPPPPPp.', '........', '2:.TTTTTT.', '........', '2:.TTTTTT.', '........', 'SPPPPPPp', 'SSPPPPPp', 'PSSPPPPp', '4:PPSPPPPp', '4:.TTTTTT.'],
		back: ['2:PPPPPPPp', '4:pPPPPPp.', '........', '2:.TTTTTT.', '........', '2:.TTTTTT.', '........', '7:PPPPPPPp', '4:........'],
		outer: ['2:PPPPPPPP', 'PPPPPPPP', 'PPPPPPSS', 'PPPPSSSP', 'pPPSSPPp', '........', '2:.TTTTTT.', '........', '2:.TTTTTT.', '........', 'PPPPPPPS', 'PPPPPPSS', 'PPPPPSSP', 'PPPPSSPP', '3:PPPPPPPP', '4:.TTTTTT.'],
		end: ['3:pppppppp', '2:ppp00ppp', '3:pppppppp'],
	},
	leg: {
		front: ['PPPPPPPP', 'pPPPPPPp', '.PPPPPp.', '.TPPPp..', '..TPp.T.', '.T...TT.', '.TTTTTT.', '........', 'pPPSSPPp', 'pPSSSSPp', '.pPSSPp.', '..pSSp..', '........', '3:PPPSSPPP', '4:PPPPPPPP', '.TTTTTT.', '3:PPPPPPPP'],
		back: ['3:PPPPPPPP', '6:.TTTTTT.', '2:........', '9:pPPPPPPp', '.TTTTTT.', '3:PPPPPPPP'],
		outer: ['PPPPPPPP', 'PPPPPPPP', 'pPPPPPSS', '.pPPPSSp', '..pSSSp.', '.T..SS..', '.TTT....', '........', '4:pPPPPPPp', '........', 'PPPPPPPS', 'PPPPPPSS', 'PPPPPSSP', 'PPPPPSPP', '3:PPPPPPPP', '4:PPPPPPPP'],
		end: ['3:pppppppp', '2:ppp00ppp', '3:pppppppp'],
	},
	raise: [
		['head', 'side', 0, 0, 14, 13, 0.3], ['head', 'up', 0, 0, 16, 16, 0.45], ['head', 'north', 0, 0, 16, 3, 0.55], ['head', 'north', 0, 3, 3, 14, 0.4], ['head', 'north', 13, 3, 16, 14, 0.4], ['head', 'north', 7, 6, 9, 16, 0.3],
		['body', 'north', 0, 2, 7, 11, 0.4], ['body', 'north', 9, 2, 16, 11, 0.4], ['body', 'south', 6, 1, 10, 21, 0.45], ['body', 'south', 1, 2, 6, 10, 0.25], ['body', 'south', 10, 2, 15, 10, 0.25], ['body', 'north', 0, 21, 16, 24, 0.3],
		['arm', 'outer', 0, 13, 8, 20, 0.3], ['arm', 'north', 0, 13, 8, 20, 0.25], ['leg', 'north', 1, 8, 7, 12, 0.4], ['leg', 'north', 1, 13, 7, 20, 0.3], ['leg', 'outer', 0, 13, 8, 20, 0.3],
	],
	fins(fin, pair) {
		// cowl: a peak over the brow, two swept blades
		fin('head', [-2.6, 31.3, -5.3, 2.6, 32.2, -3.6], 'P', { rot: [-14, 0, 0] });
		fin('head', [-1.1, 30.9, -6.0, 1.1, 31.7, -4.4], 'p', { rot: [-14, 0, 0] });
		pair('head', [-4.9, 28.2, 0.2, -4.3, 30.6, 6.6], 'P', { rot: [-16, 0, 0] }); pair('head', [-4.95, 28.0, 3.2, -4.5, 29.0, 8.2], 'S', { rot: [-16, 0, 0] });
		// flat knife shoulders
		pair('arm_r', [-9.6, 23.4, -2.3, -4.0, 24.4, 2.3], 'P', { rot: [0, 0, -14] }); pair('arm_r', [-10.4, 22.7, -0.2, -5.4, 23.4, 2.9], 'S', { rot: [0, 12, -14] });
		// forearm blades
		pair('arm_r', [-8.9, 13.6, 0.6, -8.25, 18.8, 3.4], 'P', { rot: [-18, 0, 0] });
		// split coat tails
		pair('body', [-4.2, 2.2, 2.25, -0.45, 13.2, 2.7], 'P', { rot: [9, 0, -3], pivot: [-2.2, 13, 2.3], art: { w: 8, h: 22, faces: ['south', 'north'], rows: ['3:PPPPPPPP', '6:PPPPPPPp', 'SPPPPPPp', 'SSPPPPPp', 'PSSPPPPp', 'pPSSPPPp', 'pPPSSPPp', 'ppPPSSPp', 'ppPPPSSp', '.pPPPPSS', '.ppPPPPS', '..pPPPPp', '..ppPPPp', '...ppPPp', '....pppp'] } });
	},
});

// ================================================================ Mk XIII LEVIATHAN -- the deep-sea predator
const leviathan = () => suit('mk13', {
	mats: { P: R.teal, S: R.copper, T: R.abyss, under: R.abyss, D: R.abyss, lights: L([140, 255, 214]) },
	head: {
		front: ['PPPPPPSS', 'PPPPPPSS', 'PPPPPPPS', 'PPPSSSPS', 'PPSSSSSS', 'PPSttttS', 'PPSt000t', 'PPSt000t', 'PPSttttS', 'PPSSSSSS', 'PPPSSSSS', 'PtPPSttt', 'PPtPPSSS', 'PtPPSttt', 'pPtPPSSS', 'ppPtPPSS'],
		side: ['3:PPPPPPPPPPPPPPPP', 'PPPPPPPPPPPPPPPS', 'PPPpppppPPPPPPSS', 'PPpSSSSSpPPPPPSS', 'PPpSttttSpPPPPSS', 'PPpSttttSpPPPPSS', 'PPpSSSSSpPPPPPSS', 'PPPpppppPPPPPPPS', 'PPPPPPPPPPPtPPPP', 'PPPPPPPPtPPPtPPP', 'pPPPPPPPPtPPPtPP', 'pPPPPPPPtPPPtPPP', 'ppPPPPPPPtPPPtPP', 'tpppppPPPPPPPPPP'],
		back: ['4:PPPPPPPS', '3:PPPPPPpS', 'pppppppS', '3:PPPPPPpS', 'pppppppS', '2:pPPPPPpS', '2:tpppppps'],
		top: ['16:PPPPPPPS'],
	},
	body: {
		front: ['PPPPSttt', 'PPPPPSSt', 'PPPPPPSS', 'ppPPPPPS', 'PPppPPPP', 'PPPPppSS', 'PPPPPPSt', 'ppPPPPS0', 'PPppPPS0', 'PPPPppSt', 'pPPPPPSS', 'ppPPPPPP', '..ppPPPP', '.S..pppp', '.SSSS...', '..SSSSSS', '....SSSS', '.SSS....', '..SSSSSS', '....SSSS', '........', 'SSSSSSSS', 'PPPPPPSS', 'PPPPPPPP'],
		back: ['PPPPPPPS', 'PPPPPPPS', 'pppppppS', 'PPPPPPPS', 'PPPPPPPS', 'pppppppS', 'PPPPPPPS', 'PPPPPPPS', 'pppppppS', 'PPPPPPPS', 'pPPPPPPS', 'ppPPPPPS', '...ppppS', '2:.SSSSS.S', '.......S', '2:.SSSSS.S', '.......S', '2:.SSSSS.S', 'SSSSSSSS', '2:PPPPPPPS'],
		side: ['2:PPPPPPPP', 'pppppppp', '2:PPPPPPPP', 'pppppppp', '2:PPPPPPPP', 'pppppppp', '3:pPPPPPPp', '2:.SSSSSS.', '........', '2:.SSSSSS.', '........', '3:.SSSSSS.', 'SSSSSSSS', '2:PPPPPPPP'],
	},
	arm: {
		front: ['3:PPPPPPPP', 'pppppppp', '3:PPPPPPPP', 'pppppppp', '........', '4:.TTTTTT.', 'SSSSSSSS', '2:PPPPPPPP', 'pppppppp', '2:PPPPPPPP', 'pppppppp', 'SSSSSSSS', '3:tTTTTTTt'],
		back: ['3:PPPPPPPP', 'pppppppp', '3:PPPPPPPP', 'pppppppp', '........', '4:.TTTTTT.', 'SSSSSSSS', '2:PPPPPPPP', 'pppppppp', '2:PPPPPPPP', 'pppppppp', 'SSSSSSSS', '3:tttttttt'],
		outer: ['3:PPPPPPPP', 'pppppppp', '3:PPPPPPPP', 'pppppppp', '........', '4:.TTTTTT.', 'SSSSSSSS', '2:PPPPPPPP', 'pppppppp', '2:PPPPPPPP', 'pppppppp', 'SSSSSSSS', '3:tTTTTTTt'],
		end: ['tttttttt', 'tSSSSSSt', 'tSttttSt', '2:tSt00tSt', 'tSttttSt', 'tSSSSSSt', 'tttttttt'],
	},
	leg: {
		front: ['2:PPPPPPPP', 'pppppppp', '2:pPPPPPPp', '.pppppp.', '2:.TTTTTT.', '..SSSS..', '3:.SSSSSS.', '..SSSS..', '........', '2:PPPPPPPP', 'pppppppp', '2:PPPPPPPP', 'pppppppp', 'PPPPPPPP', 'SSSSSSSS', '2:PPPPPPPP'],
		back: ['2:PPPPPPPP', 'pppppppp', '2:pPPPPPPp', '.pppppp.', '7:.TTTTTT.', '2:PPPPPPPP', 'pppppppp', '2:PPPPPPPP', 'pppppppp', '2:PPPPPPPP', 'SSSSSSSS', '2:PPPPPPPP'],
		outer: ['2:PPPPPPPP', 'pppppppp', '2:pPPPPPPp', '.pppppp.', '7:.TTTTTT.', '2:PPPPPPPP', 'pppppppp', '2:PPPPPPPP', 'pppppppp', '2:PPPPPPPP', 'SSSSSSSS', '2:PPPPPPPP'],
		end: ['3:tttttttt', '2:tt0000tt', '3:tttttttt'],
	},
	raise: [
		['head', 'north', 2, 4, 14, 10, 0.45], ['head', 'side', 2, 4, 10, 10, 0.45], ['head', 'north', 5, 10, 11, 15, 0.3],
		['body', 'north', 0, 0, 16, 5, 0.5], ['body', 'north', 1, 5, 15, 9, 0.35], ['body', 'north', 6, 5, 10, 11, 0.7], ['body', 'north', 2, 15, 14, 17, 0.25], ['body', 'north', 2, 18, 14, 20, 0.25], ['body', 'north', 0, 21, 16, 22, 0.35],
		['body', 'south', 0, 0, 16, 3, 0.55], ['body', 'south', 0, 3, 16, 6, 0.4], ['body', 'south', 0, 6, 16, 9, 0.25],
		['arm', 'north', 0, 13, 8, 14, 0.4], ['arm', 'outer', 0, 13, 8, 14, 0.4], ['arm', 'south', 0, 13, 8, 14, 0.4], ['arm', 'north', 0, 14, 8, 17, 0.25], ['arm', 'outer', 0, 14, 8, 17, 0.25], ['arm', 'south', 0, 14, 8, 17, 0.25],
		['leg', 'north', 1, 8, 7, 13, 0.45], ['leg', 'north', 0, 14, 8, 17, 0.3], ['leg', 'outer', 0, 14, 8, 17, 0.3], ['leg', 'south', 0, 14, 8, 17, 0.3], ['leg', 'north', 0, 21, 8, 24, 0.45],
	],
	fins(fin, pair) {
		// head fin, brow to nape, stepped like a shark's dorsal
		fin('head', [-0.4, 31.8, -3.4, 0.4, 32.8, 3.8], 'S'); fin('head', [-0.35, 32.6, -1.2, 0.35, 34.0, 4.6], 'P', { rot: [-8, 0, 0] }); fin('head', [-0.3, 33.6, 1.4, 0.3, 35.0, 5.8], 'p', { rot: [-10, 0, 0] });
		// big dorsal fin on the back
		fin('body', [-0.4, 14.5, 2, 0.4, 22.5, 3.6], 'S'); fin('body', [-0.35, 15.8, 3.2, 0.35, 21.5, 5.2], 'P', { rot: [-14, 0, 0] }); fin('body', [-0.3, 15.4, 4.8, 0.3, 19.4, 6.8], 'p', { rot: [-18, 0, 0] });
		// round overlapping shoulder scales
		pair('arm_r', [-8.55, 21.9, -2.55, -3.9, 24.7, 2.55], 'P'); pair('arm_r', [-8.75, 20.4, -2.35, -5, 22.2, 2.35], 'P'); pair('arm_r', [-8.6, 19.2, -2.15, -5.6, 20.7, 2.15], 'S');
		// forearm + calf fins
		pair('arm_r', [-8.6, 13.5, 1.8, -8.0, 18.6, 3.6], 'S', { rot: [-10, 0, 0] }); pair('arm_r', [-8.55, 14.6, 3.2, -8.05, 18.9, 5.0], 'P', { rot: [-22, 0, 0] });
		pair('leg_r', [-4.35, 2.2, 1.6, -3.8, 6.8, 3.6], 'P', { rot: [-14, 0, 0] });
		// two torpedo tubes lying on the back
		const tube = { art: { w: 4, h: 14, faces: ['south', 'north', 'east', 'west'], rows: ['SSSS', 'tttt', '4:TTTT', 'SSSS', '5:TTTT', 'SSSS', 'tttt'] } };
		pair('body', [-3.9, 15.8, 2.4, -1.9, 23.4, 4.3], 'T', Object.assign({ rot: [0, 0, 7] }, tube)); pair('body', [-3.5, 23.3, 2.8, -2.3, 24.3, 3.9], 'S', { rot: [0, 0, 7] });
	},
});

// ================================================================ Mk XIV STARBOUND -- the satellite
const starbound = () => suit('mk14', {
	mats: { P: R.white, S: R.gold, T: R.orange, C: R.cell, under: R.black, D: R.black, lights: L([120, 214, 255]) },
	head: {
		front: ['PPPPPPPP', 'PPPPPPTT', 'PPddddTT', 'PdSSSSdd', 'PdSSSSSS', 'PdSSSSSS', 'PdSSSSSS', 'PdSddddS', 'PdS0000S', 'PdSS000S', 'PdSSSSSS', 'PdSSSSSS', 'PddSSSSS', 'PPddSSSS', 'PPPddddd', 'dPPPPPPP'],
		side: ['PPPPPPPPPPPPPPPP', 'PPPPPPPPPPPPPPPP', 'PPPPPPPPPPPPPPdd', '2:PPPPPPPPPPPPPdSS', 'PPPddddddPPPPdSS', 'PPdTTTTTTdPPPdSS', 'PPdTddddTdPPPdSS', 'PPdTddddTdPPPdSS', 'PPdTTTTTTdPPPdSS', 'PPPddddddPPPPdSS', '2:pPPPPPPPPPPPPdSS', 'ppPPPPPPPPPPPPdd', 'dppPPPPPPPPPPPPP', 'dddddddppppppPPP'],
		back: ['2:PPPPPPPP', '2:PPPPPPTT', '4:PPddddPP', '4:PPdPPPPP', '2:pPPPPPPP', '2:dddddddd'],
		top: ['16:PPPPPPTT'],
	},
	body: {
		front: ['PPPPPddd', 'PPPPPPPP', 'PPPPPPPP', 'PPPPdddd', 'PTPPd000', 'PTPPdd00', 'PTPPPdd0', 'PPPPPPdd', 'PPPPPPPd', 'pPPPPPPP', 'dppPPPPP', '..dppppp', '...ddddd', '.TT.PPPP', '.TT.PPPP', '........', '.PPPPPPP', '.PPPPPPP', '........', '.TT.PPPP', '.TT.PPPP', 'SSSSSSSS', 'PPPPPPdd', 'PPPPPPPd'],
		back: ['2:PPPPPPPP', '8:PPdddddd', '2:pPPPPPPP', '........', '2:.TT.PPPP', '........', '2:.PPPPPPP', '........', '2:.TT.PPPP', 'SSSSSSSS', '2:PPPPPPPP'],
		side: ['10:PPPPPPPP', '2:pppppppp', '3:..PPPP..', '........', '3:..PPPP..', '2:........', 'SSSSSSSS', '2:PPPPPPPP'],
	},
	arm: {
		front: ['8:PPPPPPPp', '........', '3:..TTTT..', '........', '........', 'SSSSSSSS', '6:PPPPPPPp', '3:dddddddd'],
		back: ['8:PPPPPPPp', '........', '3:..TTTT..', '........', '........', 'SSSSSSSS', '6:PPPPPPPp', '3:dddddddd'],
		outer: ['8:PPPPPPPP', '........', '3:..TTTT..', '........', '........', 'SSSSSSSS', 'PPPPPPPP', '4:PPPddPPP', 'PPPPPPPP', '3:dddddddd'],
		end: ['dddddddd', 'dSSSSSSd', 'dSddddSd', '2:dSd00dSd', 'dSddddSd', 'dSSSSSSd', 'dddddddd'],
	},
	leg: {
		front: ['6:PPPPPPPP', 'pPPPPPPp', '........', '3:.TTTTTT.', '2:........', '6:PPPPPPPP', 'SSSSSSSS', '4:PPPPPPPP'],
		back: ['6:PPPPPPPP', 'pPPPPPPp', '6:........', '6:PPPPPPPP', 'SSSSSSSS', '4:PPPPPPPP'],
		outer: ['PPPPPPPP', '5:PPPTTPPP', 'pPPPPPPp', '6:........', '6:PPPPPPPP', 'SSSSSSSS', '4:PPPPPPPP'],
		end: ['2:dddddddd', '4:dd0000dd', '2:dddddddd'],
	},
	raise: [
		['head', 'side', 2, 5, 10, 11, 0.5], ['head', 'north', 0, 0, 16, 2, 0.35], ['head', 'north', 0, 14, 16, 16, 0.45], ['head', 'side', 0, 13, 16, 16, 0.35],
		['body', 'north', 0, 1, 16, 10, 0.5], ['body', 'north', 8 - 4, 13, 12, 15, 0.3], ['body', 'north', 1, 16, 15, 18, 0.3], ['body', 'north', 4, 19, 12, 21, 0.3], ['body', 'north', 0, 21, 16, 22, 0.4], ['body', 'side', 0, 21, 8, 22, 0.35],
		['arm', 'north', 0, 14, 8, 21, 0.35], ['arm', 'outer', 0, 14, 8, 21, 0.35], ['arm', 'south', 0, 14, 8, 21, 0.35],
		['leg', 'north', 1, 8, 7, 11, 0.5], ['leg', 'north', 0, 13, 8, 19, 0.35], ['leg', 'outer', 0, 13, 8, 19, 0.35], ['leg', 'south', 0, 13, 8, 19, 0.35], ['leg', 'north', 0, 20, 8, 24, 0.45], ['leg', 'outer', 0, 20, 8, 24, 0.35],
	],
	fins(fin, pair) {
		// sealed neck ring
		fin('body', [-4.4, 23.7, -4.3, 4.4, 24.7, -3.6], 'S'); fin('body', [-4.4, 23.7, 3.6, 4.4, 24.7, 4.3], 'S'); pair('body', [-4.6, 23.7, -4.3, -3.9, 24.7, 4.3], 'S');
		// smooth round shoulders
		pair('arm_r', [-8.6, 21, -2.5, -4, 24.7, 2.5], 'P'); pair('arm_r', [-8.2, 24.5, -2, -4.6, 25.1, 2], 'P'); pair('arm_r', [-8.7, 20.4, -2.6, -4, 21.1, 2.6], 'T');
		// life-support pack + four solar wings
		fin('body', [-2.6, 15, 2, 2.6, 23.6, 4.2], 'P', { art: { w: 10, h: 17, faces: ['south'], half: true, rows: ['2:PPPPP', '2:PPddd', '2:PPd00', '2:PPddd', '3:PPPPP', '2:TTTTT', '4:PPPPd'] } });
		const wing = up => ({ art: { w: 18, h: 8, faces: ['south', 'north'], rows: ['SSSSSSSSSSSSSSSSSS', 'SCCCdCCCdCCCdCCCCS', 'SCCCdCCCdCCCdCCCCS', 'SddddddddddddddddS', 'SCCCdCCCdCCCdCCCCS', 'SCCCdCCCdCCCdCCCCS', 'SCCCdCCCdCCCdCCCCS', 'SSSSSSSSSSSSSSSSSS'] }, rot: [0, 16, up], pivot: [-2.2, 20, 3.4] });
		pair('body', [-12.4, 20.2, 3.2, -2.6, 24.0, 3.6], 'S', wing(-30)); pair('body', [-10.8, 15.6, 3.2, -2.6, 19.0, 3.6], 'S', wing(24));
		// the aiming antenna
		fin('head', [3.95, 28.6, 0.4, 4.7, 34.4, 0.9], 'd'); fin('head', [4.0, 34.3, 0.35, 4.65, 34.9, 0.95], '0');
	},
});

// ================================================================ Mk XV LEGION COMMAND -- the general
const legion = () => suit('mk15', {
	mats: { P: R.wine, S: R.gold, T: R.gun, under: R.black, D: R.black, lights: L([176, 232, 255]) },
	head: {
		front: ['PPPPPPSS', 'PPPPPSSS', 'PPSPPSSS', 'PPSSPPSS', 'PPSSSPPS', 'PPSSSSPS', 'PPSSSSSS', 'PPddddSS', 'PPd000dS', 'PPSd000d', 'PPSSdddS', 'PPPSSSSS', 'pPPsSSSS', 'pPPPsSSS', 'ppPPPsdd', 'dppPPPsS'],
		side: ['2:PPPPPPPPPPPPPPPP', 'SSSSSSSPPPPPPPSS', 'PPPPPPSSSPPPPPSS', 'PPPPPPPPSSPPPPSS', 'PPPddddPPSSPPPSS', 'PPdSSSSdPPSPPPSS', 'PPdSddSdPPPPPPSS', 'PPdSddSdPPPPPPSS', 'PPdSSSSdPPPPPPPS', 'PPPddddPPPPPPPPS', '2:pPPPPPPPPPPPPPPS', 'ppPPPPPPPPPPPPPP', 'dppppPPPPPPPPPPP', 'ddddppppPPPPPPPP'],
		back: ['2:PPPPPPPS', 'SSSSPPPS', 'PPSSSSPS', '4:PPPPSSSS', '4:PPPPPPPS', '2:pPPPPPpS', '2:dpppppdd'],
		top: ['16:PPPPPPSS'],
	},
	body: {
		front: ['PPPSSddd', 'PPPPSSSd', 'SPPPPSSS', 'SSPPPPPS', 'PSSPPPSS', 'PPSSPSS0', 'PPPSSS00', 'PPPPSS00', 'PPPPPSS0', 'SPPPPPSS', 'SSPPPPPS', 'dSSPPPPS', '.dSSSPPS', '...dSSSS', '.PPP.dSS', '.PPPPP.S', '..PPPPPS', '.......S', '.PPPPPPS', '.PPPPPPS', '........', 'SSSSSSSS', 'PPPPSS00', 'PPPPPSSS'],
		back: ['PPPPPPPS', 'PPPPPPPS', 'SSPPPPPS', 'PSSPPPPS', 'PPSSPPPS', 'PPPSSPPS', 'PPPPSSPS', 'PPPPPSSS', 'PPPPPPSS', 'pPPPPPPS', 'ppPPPPPS', '.pppppPS', '2:.PPPPP.S', '.......S', '2:.PPPPP.S', '.......S', '3:.PPPPP.S', 'SSSSSSSS', '2:PPPPPPPS'],
		side: ['10:PPPPPPPP', '2:pppppppp', '3:.PPPPPP.', '........', '3:.PPPPPP.', '2:........', 'SSSSSSSS', '2:PPPPPPPP'],
	},
	arm: {
		front: ['8:PPPPPPPp', '........', '3:.TTTTTT.', '........', 'SSSSSSSS', '6:PPSPPPPp', 'SSSSSSSS', '3:dTTTTTTd'],
		back: ['8:PPPPPPPp', '........', '3:.TTTTTT.', '........', 'SSSSSSSS', '6:PPPPPPPp', 'SSSSSSSS', '3:dddddddd'],
		outer: ['8:PPPPPPPP', '........', '3:.TTTTTT.', '........', 'SSSSSSSS', 'PPPSSPPP', 'PPSSSSPP', 'PSSddSSP', 'PSSddSSP', 'PPSSSSPP', 'PPPSSPPP', 'SSSSSSSS', '3:dTTTTTTd'],
		end: ['dddddddd', 'dSSSSSSd', 'dSddddSd', '2:dSd00dSd', 'dSddddSd', 'dSSSSSSd', 'dddddddd'],
	},
	leg: {
		front: ['PPPPPPPP', '6:.PPPPPP.', '........', '.SSSSSS.', '3:SSPPPPSS', '.SSSSSS.', '........', 'PPPSSPPP', 'PPSSSSPP', '4:PPPSSPPP', 'SSSSSSSS', '3:PPPPPPPP'],
		back: ['7:.PPPPPP.', '2:........', '3:..TTTT..', '........', '7:PPPPPPPP', 'SSSSSSSS', '3:PPPPPPPP'],
		outer: ['PPPPPPPP', '6:.PPPSSPP', '........', '4:pPPPPPPp', '2:........', '6:PPPPPPPP', 'SSSSSSSS', '3:PPPPPPPP'],
		end: ['2:dddddddd', '4:ddd00ddd', '2:dddddddd'],
	},
	raise: [
		['head', 'north', 2, 5, 14, 15, 0.35], ['head', 'north', 5, 0, 11, 5, 0.55], ['head', 'side', 2, 5, 8, 11, 0.4],
		['body', 'north', 0, 1, 16, 12, 0.45], ['body', 'north', 5, 4, 11, 10, 0.75], ['body', 'north', 1, 18, 15, 20, 0.3], ['body', 'north', 1, 14, 15, 17, 0.25], ['body', 'north', 0, 21, 16, 22, 0.45], ['body', 'side', 0, 21, 8, 22, 0.4], ['body', 'south', 0, 1, 16, 11, 0.35],
		['arm', 'north', 0, 13, 8, 21, 0.35], ['arm', 'outer', 0, 13, 8, 21, 0.4], ['arm', 'south', 0, 13, 8, 21, 0.35],
		['leg', 'north', 0, 8, 8, 13, 0.55], ['leg', 'north', 0, 14, 8, 20, 0.35], ['leg', 'outer', 0, 14, 8, 20, 0.35], ['leg', 'south', 0, 14, 8, 20, 0.35], ['leg', 'north', 0, 20, 8, 24, 0.5], ['leg', 'outer', 0, 20, 8, 21, 0.45],
	],
	fins(fin, pair) {
		// a small, low crest lying on the helmet
		fin('head', [-0.75, 31.9, -4.75, 0.75, 32.7, 1.2], 'S'); fin('head', [-0.75, 30.4, -4.95, 0.75, 32.7, -4.4], 'S'); fin('head', [-0.4, 32.6, -3.6, 0.4, 33.1, 0.4], 'S');
		pair('head', [-2.3, 31.9, -4.6, -1.5, 32.4, -1.4], 'S');
		// high general's collar behind the head
		fin('body', [-4.9, 23.2, 3.9, 4.9, 28.2, 4.6], 'P', { rot: [-10, 0, 0], pivot: [0, 23.4, 4.2], art: { w: 20, h: 10, faces: ['south', 'north'], half: true, rows: ['SPPPPPPPPS', 'SPPPPPPPSS', 'SPPPPPPSSP', 'SPPPPPSSPP', 'SPPPPSSPPS', 'SPPPSSPPSS', 'SPPSSPPSSP', 'SPPPPPSSPP', 'SpppppSppp', 'SSSSSSSSSS'] } }); fin('body', [-5.0, 28.0, 3.8, 5.0, 28.7, 4.7], 'S', { rot: [-10, 0, 0], pivot: [0, 23.4, 4.2] });
		pair('body', [-5.0, 23.4, 0.6, -4.4, 26.6, 4.4], 'P', { rot: [0, 0, -8], pivot: [-4.6, 23.4, 2] });
		// swept-up layered pauldrons
		pair('arm_r', [-9.4, 22.6, -2.7, -3.9, 24.7, 2.7], 'P', { rot: [0, 0, -12], pivot: [-4, 23, 0] }); pair('arm_r', [-9.9, 24.4, -2.9, -3.9, 25.1, 2.9], 'S', { rot: [0, 0, -12], pivot: [-4, 23, 0] }); pair('arm_r', [-8.8, 20.6, -2.45, -4.6, 22.8, 2.45], 'P'); pair('arm_r', [-8.9, 20.0, -2.55, -4.6, 20.7, 2.55], 'S');
		// half cape off the left shoulder: five overlapping plates
		for (let i = 0; i < 5; i++) fin('body', [2.2 - i * 0.25, 19.2 - i * 3.6, 3.0 + i * 0.62, 8.6 - i * 0.35, 23.2 - i * 3.6, 3.45 + i * 0.62], 'P', { rot: [8, 0, 0], art: { w: 13, h: 8, faces: ['south', 'north'], rows: ['2:SPPPPPPPPPPPS', '4:SPPPPPPPPPPpS', 'SppppppppppPS', 'SSSSSSSSSSSSS'] } });
		// two command masts
		pair('body', [-3.4, 18, 2.4, -2.8, 31.5, 2.95], 'd', { rot: [-9, 0, 9], pivot: [-3, 18, 2.6] }); pair('body', [-3.55, 31.3, 2.25, -2.65, 32.3, 3.1], '0', { rot: [-9, 0, 9], pivot: [-3, 18, 2.6] });
		// tabard
		fin('body', [-1.5, 8.6, -2.75, 1.5, 12.6, -2.35], 'P', { art: { w: 6, h: 8, faces: ['north'], half: true, rows: ['SPP', '3:SPP', '2:SPS', 'SSS', '.SS'] } });
	},
});
module.exports = { sentinel, wraith, leviathan, starbound, legion };
