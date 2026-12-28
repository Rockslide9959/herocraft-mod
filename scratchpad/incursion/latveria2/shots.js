'use strict';
const night = { night: 1, region: [430, 80, 250, 700, 319, 700], moon: [-.1, .55, -.8] }, townlight = { region: [290, 70, 520, 620, 170, 820] };
module.exports = {
	a1_aerial: { eye: [860, 330, 960], look: [530, 150, 500], fov: 60 },
	b1_from_town: { eye: [448, 92, 700], look: [546, 205, 440], fov: 75 },
	c1_balcony: { eye: [492.5, 190.6, 499], look: [470, 135, 600], fov: 82 },
	d1_hill: { eye: [622, 172, 652], look: [596, 212, 440], fov: 80 },
	d2_court: { eye: [632, 170, 478], look: [600, 196, 400], fov: 90 },
	d3_castle: { eye: [470, 215, 610], look: [556, 205, 400], fov: 75 },
	d4_back: { eye: [420, 260, 250], look: [560, 210, 390], fov: 75 },
	n1_night: { eye: [548, 150, 625], look: [556, 212, 420], fov: 80, ...night },
	t1_town_air: { eye: [330, 190, 830], look: [440, 90, 660], fov: 65 },
	t2_street: { eye: [452, 91, 760], look: [440, 100, 700], fov: 80 },
	t3_market: { eye: [438, 95, 690], look: [470, 125, 560], fov: 85 },
	t4_town_night: { eye: [330, 180, 800], look: [450, 95, 650], fov: 65, night: 1, ...townlight },
	x1_street_night: { eye: [452, 91, 760], look: [440, 100, 700], fov: 80, night: 1, ...townlight },
};
