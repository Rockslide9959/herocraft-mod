// Writes the GeckoLib fighters (Kharak, Gorehorn, Dust Hound, Crystal Crawler, war chariot): geo, texture, glowmask, animations.   node scratchpad/mars_fighters/assets.js [id]
'use strict';
const fs = require('fs'), path = require('path'), { encodePng } = require('./mats.js'), { bake } = require('./rig.js');
const A = path.join(__dirname, '../../src/main/resources/assets/projecthero');
const put = (f, d) => { fs.mkdirSync(path.dirname(f), { recursive: true }); fs.writeFileSync(f, d); };
for (const id of ['kharak', 'gorehorn', 'dust_hound', 'crystal_crawler', 'war_chariot']) {
	if (process.argv[2] && process.argv[2] !== id || !fs.existsSync(path.join(__dirname, id + '.js'))) continue;
	const M = require('./' + id + '.js'), clips = path.join(__dirname, id + '_clips.js');
	put(`${A}/geo/${id}.geo.json`, JSON.stringify(M.geoJson('geometry.' + id))); put(`${A}/textures/entity/${id}.png`, encodePng(M.TW, M.TH, M.tex)); put(`${A}/textures/entity/${id}_glowmask.png`, encodePng(M.TW, M.TH, M.glow));
	if (fs.existsSync(clips)) put(`${A}/animations/${id}.animation.json`, JSON.stringify(bake(M, require(clips), id)));
	console.log(id, M.TW + 'x' + M.TH);
}
