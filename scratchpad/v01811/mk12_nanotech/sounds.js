// The nanotech sounds, cut from the user's film reel the same way as ../suitup_sounds.js (perc drops held notes, so the score goes; hp / lp filters;
// rate below 1 = lower and slower). Preview only: nothing goes into the assets yet.   node sounds.js "<reel wav or video>" <out dir>
const fs = require('fs'), path = require('path'), { execFileSync } = require('child_process'), S = require('../suitup_sounds.js');
const T = {
	nano_tap: { a: 653.40, b: 653.62, hp: 90, perc: .9, out: .06, at: 'Stark taps the chest unit, Endgame' },
	nano_wake: { a: 653.24, b: 653.44, hp: 2500, perc: .5, in: .02, at: 'unit lights under the hand, Endgame' },
	nano_spread_1: { a: 653.58, b: 654.62, hp: 700, perc: .85, in: .03, out: .2, at: 'suit runs out from the chest, Endgame' },
	nano_spread_2: { a: 654.6, b: 655.24, hp: 900, perc: .9, in: .03, out: .15, at: 'suit reaches the arms and legs, Endgame' },
	nano_crawl_1: { a: 546.75, b: 547.62, hp: 1100, perc: .9, in: .02, out: .12, at: 'plates crawl down the arm, Infinity War' },
	nano_crawl_2: { a: 547.6, b: 548.2, hp: 1300, perc: .9, in: .02, out: .1, at: 'plates crawl to the wrist, Infinity War' },
	nano_crawl_3: { a: 548.18, b: 548.95, hp: 1300, perc: .9, in: .02, out: .15, at: 'glove closes on the hand, Infinity War' },
	nano_plate_1: { a: 547.68, b: 547.78, hp: 700, perc: 1, at: 'one plate clicks in, Infinity War' },
	nano_plate_2: { a: 547.265, b: 547.36, hp: 700, perc: 1, at: 'one plate clicks in, Infinity War' },
	nano_plate_3: { a: 654.31, b: 654.41, hp: 700, perc: 1, at: 'one plate clicks in, Endgame' },
	nano_form: { a: 602.08, b: 602.42, hp: 250, perc: .9, in: .02, out: .08, at: 'cannon forms over the hand, Infinity War' },
	nano_helmet: { a: 656.86, b: 657.17, hp: 110, perc: .9, in: .02, out: .08, at: 'helmet closes, Endgame' },
	nano_off_1: { a: 562.34, b: 562.95, hp: 500, perc: .8, in: .02, out: .15, at: 'helmet melts away, Infinity War' },
	nano_off_2: { a: 578.62, b: 579.02, hp: 5200, steep: 1, perc: .9, in: .03, out: .12, at: 'helmet melts away on the ship, Infinity War (highs only: speech below)' },
};
module.exports = { T };
if (require.main === module) {
	let [, , reel, out] = process.argv; fs.mkdirSync(out, { recursive: true });
	if (!/\.wav$/.test(reel)) { execFileSync(S.FF, ['-nostdin', '-v', 'error', '-y', '-i', reel, '-vn', '-ar', '44100', out + '/reel.wav']); reel = out + '/reel.wav'; }
	const x = S.readWav(reel); for (const [k, o] of Object.entries(T)) S.writeWav(path.join(out, k + '.wav'), S.cut(x, o));
}
