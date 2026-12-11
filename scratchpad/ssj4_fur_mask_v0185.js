// v0.18.5 SSJ4 fur: keep ONLY the red fur of the PlanetMinecraft SSJ4 Goku torso/arm texture, so the fur is drawn as an
// overlay on the player's own skin (his chest, abs, wristbands, sash and outlines are cleared to transparent).
// node ssj4_fur_mask_v0185.js            -> writes ssj4_fur.png + ssj4_fur_slim.png into the mod textures, and previews here
// Sources (unmasked, as first baked): scratchpad/ssj4_fur_src/ssj4_fur_full.png, ssj4_fur_slim_full.png
// Rule: a texel stays when its hue is red/crimson (>= 335 or <= 8 degrees) and it is saturated (>= 0.6). In this palette that
// is exactly the five fur shades (hue 353, sat 0.91); skin tones (hue 13-35, sat <= 0.48), the blue bands/sash (hue 217-220),
// the yellow belt (hue 58-59) and the greys/black outlines (sat 0) all go.
'use strict';
const fs = require('fs');
const path = require('path');
const { encodePng, decodePng } = require('./lib_png');
const OUT = path.join(__dirname, '..', 'src/main/resources/assets/projecthero/textures/entity/saiyan');
function hs(r, g, b) {
	const mx = Math.max(r, g, b), mn = Math.min(r, g, b), d = mx - mn;
	let h = 0;
	if (d) { h = mx === r ? ((g - b) / d) % 6 : mx === g ? (b - r) / d + 2 : (r - g) / d + 4; h *= 60; if (h < 0) h += 360; }
	return [h, mx ? d / mx : 0];
}
const fur = (r, g, b) => { const [h, s] = hs(r, g, b); return (h >= 335 || h <= 8) && s >= 0.6; };
function preview(px, file) {
	const S = 8, P = Buffer.alloc(64 * S * 64 * S * 4);
	for (let y = 0; y < 64 * S; y++) for (let x = 0; x < 64 * S; x++) {
		const o = (y * 64 * S + x) * 4, i = ((y / S | 0) * 64 + (x / S | 0)) * 4, al = px[i + 3] / 255;
		const chk = ((x >> 3) + (y >> 3)) & 1 ? 200 : 160;
		for (let k = 0; k < 3; k++) P[o + k] = Math.round(px[i + k] * al + chk * (1 - al));
		P[o + 3] = 255;
	}
	fs.writeFileSync(file, encodePng(64 * S, 64 * S, P));
}
for (const [src, out] of [['ssj4_fur_full.png', 'ssj4_fur.png'], ['ssj4_fur_slim_full.png', 'ssj4_fur_slim.png']]) {
	const img = decodePng(fs.readFileSync(path.join(__dirname, 'ssj4_fur_src', src)));
	const px = Buffer.from(img.px);
	let kept = 0, cleared = 0;
	for (let i = 0; i < 64 * 64; i++) {
		if (!px[i * 4 + 3]) continue;
		if (fur(px[i * 4], px[i * 4 + 1], px[i * 4 + 2])) { kept++; continue; }
		px[i * 4] = px[i * 4 + 1] = px[i * 4 + 2] = px[i * 4 + 3] = 0; cleared++;
	}
	fs.writeFileSync(path.join(OUT, out), encodePng(64, 64, px));
	if (process.argv[2] !== '--quiet') {
		preview(img.px, path.join(__dirname, 'ssj4_fur_src', 'preview_before_' + out));
		preview(px, path.join(__dirname, 'ssj4_fur_src', 'preview_after_' + out));
	}
	console.log(out + ': kept ' + kept + ' fur texels, cleared ' + cleared);
}
