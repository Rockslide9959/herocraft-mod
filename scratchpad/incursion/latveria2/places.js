// The one table of named places. Written into latveria2.bin, read by LatveriaPlaces.java. Land coordinates; y is where one's feet are.
'use strict';
const A = 620, GATE_V = 500, COURT_Y = 168, HALL_Y = 171;
const P = {
	road: [540.5, 0, 975.5], hill: [A + .5, COURT_Y, 643.5], strike: [A + .5, COURT_Y, 636.2], gate: [A + .5, COURT_Y, 505.5],
	court: [A + .5, COURT_Y, 456.5], emerald: [A - 9.5, COURT_Y, 432.5], amethyst: [A + 10.5, COURT_Y, 432.5], outside: [A + .5, COURT_Y, 440.5],
	hall: [A + .5, HALL_Y, 326.5], floor: [A + .5, HALL_Y, 319.5],
	// what to add to the previews' own numbers: the hall's (floor y 70), the hill's (y 70) and the laboratory's
	hallframe: [A - 120, HALL_Y - 70, 218], hillframe: [A - 124, COURT_Y - 70, 392], labframe: [A - 32, 71, 442],
	balcony: [492.5, 187, 508.5], town: [430.5, 0, 674.5], labdoor: [A + .5, 85, 527.5],
	// boxes: [low corner], [high corner]
	court0: [576, 162, 402], court1: [665, 240, 488], hall0: [588, 167, 302], hall1: [653, 224, 398], near0: [432, 128, 270], near1: [684, 320, 684], sit: [0, 0, 380],
	// how far from him he still fights in his house; between which heights somebody is on the hall's roof; which spots must be loaded for a scene
	reach: [104, 0, 0], roof: [0, 214, 300], load0: [620, 9, 350], load1: [620, 9, 480], load2: [620, 9, 610],
};
module.exports = { A, GATE_V, COURT_Y, HALL_Y, P };
