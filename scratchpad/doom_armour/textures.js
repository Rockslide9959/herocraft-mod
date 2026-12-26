// The slim-arm versions of Doom's skins and glows, next to the originals: node scratchpad/doom_armour/textures.js
'use strict';
const P = require('../pnglib.js'), path = require('path'), { slim } = require('./slim.js');
const ENT = path.join(__dirname, '../../src/main/resources/assets/projecthero/textures/entity/doctor_doom');
for (const n of ['doctor_doom', 'doctor_doom_glow', 'doctor_doom_sorcery_glow', 'doom_2099', 'doom_2099_glow', 'doom_sorcerer', 'doom_sorcerer_glow', 'doctor_doom_god', 'doctor_doom_god_glow']) {
	const s = P.read(path.join(ENT, n + '.png'));
	if (s.W !== 64 || s.H !== 64) throw new Error(n + ' is not 64x64');
	const o = slim(s);
	P.write(path.join(ENT, n + '_slim.png'), o.W, o.H, o.px);
}
