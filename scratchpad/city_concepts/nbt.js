// Reads the City's structure templates (gzipped NBT) into plain objects.
'use strict';
const fs = require('fs'), zlib = require('zlib');
function read(file) {
	const b = zlib.gunzipSync(fs.readFileSync(file)); let p = 0;
	const str = () => { const n = b.readUInt16BE(p); p += 2; const s = b.toString('utf8', p, p + n); p += n; return s; };
	const tag = t => {
		switch (t) {
			case 1: return b.readInt8(p++);
			case 2: p += 2; return b.readInt16BE(p - 2);
			case 3: p += 4; return b.readInt32BE(p - 4);
			case 4: p += 8; return Number(b.readBigInt64BE(p - 8));
			case 5: p += 4; return b.readFloatBE(p - 4);
			case 6: p += 8; return b.readDoubleBE(p - 8);
			case 7: { const n = b.readInt32BE(p); p += 4 + n; return n; }
			case 8: return str();
			case 9: { const e = b[p++], n = b.readInt32BE(p); p += 4; const r = []; for (let i = 0; i < n; i++) r.push(tag(e)); return r; }
			case 10: { const o = {}; for (;;) { const e = b[p++]; if (!e) return o; const k = str(); o[k] = tag(e); } }
			case 11: { const n = b.readInt32BE(p); p += 4; const r = []; for (let i = 0; i < n; i++) { r.push(b.readInt32BE(p)); p += 4; } return r; }
			case 12: { const n = b.readInt32BE(p); p += 4 + 8 * n; return n; }
		}
		throw new Error('tag ' + t);
	};
	p = 1; str(); return tag(10);
}
/** {size, palette: ["id[prop=v,...]"], blocks: flat [x,y,z,paletteIndex,...]}; jigsaws are already their final state. */
function template(file) {
	const n = read(file), palette = [], idx = new Map(), blocks = [], jig = [];
	const id = s => { if (!idx.has(s)) { idx.set(s, palette.length); palette.push(s); } return idx.get(s); };
	const names = n.palette.map(s => { const pr = s.Properties ? Object.keys(s.Properties).sort().map(k => k + '=' + s.Properties[k]).join(',') : ''; return s.Name.replace('minecraft:', '') + (pr ? '[' + pr + ']' : ''); });
	for (const e of n.blocks) {
		let s = names[e.state];
		if (s.startsWith('jigsaw')) { jig.push({ pos: e.pos, state: s, name: e.nbt && e.nbt.name, pool: e.nbt && e.nbt.pool }); s = ((e.nbt && e.nbt.final_state) || 'air').replace('minecraft:', ''); }
		if (s.startsWith('structure_void')) continue;
		blocks.push(e.pos[0], e.pos[1], e.pos[2], id(s));
	}
	return { size: n.size, palette, blocks, jig };
}
module.exports = { read, template };
