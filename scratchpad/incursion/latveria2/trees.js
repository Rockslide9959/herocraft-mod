// Firs. A tree is only a place, a height and a kind; which block of it is where is worked out the same way here and in LatveriaPlan.java.
'use strict';
const C = require('./core.js'), { hash } = C;
/** 0 nothing, 1 log, 2 leaves, 3 to 4 snow layers. u, v: from the trunk; y: 1 is the block on the ground. */
function part(tu, tv, H, u, y, v) {
	const leaf = (Y) => { if (Y < (H > 11 ? 4 : 2) || Y > H + 1) return false; const top = H + 1 - Y, r = Math.min(top * (H > 11 ? .3 : .42) * (Y % 2 ? 1 : .66) + .45, H > 11 ? 4.6 : 3.4), l = Math.sqrt(u * u + v * v); return l <= r && !(l > r - .7 && l > 1 && hash(tu + u, Y, tv + v) < .16); };
	if (u === 0 && v === 0 && y < H) return 1; if (leaf(y)) return 2; if (y > 1 && leaf(y - 1) && hash(tu + u, y + 9, tv + v) < .62) return hash(tu + u, y + 5, tv + v) < .6 ? 3 : 4; return 0;
}
const LOG = 'spruce_log', LEAF = 'spruce_leaves[persistent=true,distance=7]', NAMES = [null, LOG, LEAF, 'snow[layers=1]', 'snow[layers=2]'];
const list = []; function plant(u, v, H) { list.push([u, v, H]); }
/** Into the grid, for the pictures and the checks; nothing that is built gives way. */
function stamp() { for (const [tu, tv, H] of list) { const g = C.groundAt(tu, tv); for (let v = -5; v <= 5; v++) for (let u = -5; u <= 5; u++) for (let y = 1; y <= H + 2; y++) { const p = part(tu, tv, H, u, y, v); if (p && !C.solid(tu + u, g + y, tv + v)) C.set(tu + u, g + y, tv + v, NAMES[p]); } } }
module.exports = { part, plant, stamp, list, NAMES };
