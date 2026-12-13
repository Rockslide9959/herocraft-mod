// v0.18.7 Viltrumite skins: a tiny PNG reader/writer (Node zlib only). Reads 8-bit palette, RGB, RGBA, grey(+alpha).
const fs = require("fs"), zlib = require("zlib");

function read(file) {
	const buf = fs.readFileSync(file);
	const w = buf.readUInt32BE(16), h = buf.readUInt32BE(20), depth = buf[24], type = buf[25];
	if (depth !== 8) throw new Error(file + ": bit depth " + depth);
	let o = 8, idat = [], plte = null, trns = null;
	while (o < buf.length) {
		const l = buf.readUInt32BE(o), t = buf.slice(o + 4, o + 8).toString(), d = buf.slice(o + 8, o + 8 + l);
		if (t === "IDAT") idat.push(d); if (t === "PLTE") plte = d; if (t === "tRNS") trns = d;
		o += 12 + l;
	}
	const bpp = { 0: 1, 2: 3, 3: 1, 4: 2, 6: 4 }[type];
	const raw = zlib.inflateSync(Buffer.concat(idat));
	const stride = w * bpp;
	const out = new Canvas(w, h);
	let prev = Buffer.alloc(stride);
	for (let y = 0; y < h; y++) {
		const f = raw[y * (stride + 1)], line = Buffer.from(raw.slice(y * (stride + 1) + 1, (y + 1) * (stride + 1)));
		for (let i = 0; i < stride; i++) {
			const a = i >= bpp ? line[i - bpp] : 0, b = prev[i], c = i >= bpp ? prev[i - bpp] : 0;
			let v = line[i];
			if (f === 1) v += a; else if (f === 2) v += b; else if (f === 3) v += (a + b) >> 1;
			else if (f === 4) { const p = a + b - c, pa = Math.abs(p - a), pb = Math.abs(p - b), pc = Math.abs(p - c); v += pa <= pb && pa <= pc ? a : pb <= pc ? b : c; }
			line[i] = v & 255;
		}
		prev = line;
		for (let x = 0; x < w; x++) {
			let c;
			if (type === 3) { const k = line[x]; c = [plte[k * 3], plte[k * 3 + 1], plte[k * 3 + 2], trns && k < trns.length ? trns[k] : 255]; }
			else if (type === 6) c = [line[x * 4], line[x * 4 + 1], line[x * 4 + 2], line[x * 4 + 3]];
			else if (type === 2) c = [line[x * 3], line[x * 3 + 1], line[x * 3 + 2], 255];
			else if (type === 0) c = [line[x], line[x], line[x], 255];
			else c = [line[x * 2], line[x * 2], line[x * 2], line[x * 2 + 1]];
			out.set(x, y, c);
		}
	}
	return out;
}

const crcT = new Int32Array(256).map((_, n) => { let c = n; for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1; return c; });
const crc = b => { let c = -1; for (const v of b) c = crcT[(c ^ v) & 255] ^ (c >>> 8); return (c ^ -1) >>> 0; };
const chunk = (t, d) => { const l = Buffer.alloc(4); l.writeUInt32BE(d.length); const td = Buffer.concat([Buffer.from(t), d]); const c = Buffer.alloc(4); c.writeUInt32BE(crc(td)); return Buffer.concat([l, td, c]); };

class Canvas {
	constructor(w, h) { this.w = w; this.h = h; this.px = Buffer.alloc(w * h * 4); }
	set(x, y, c) { if (x < 0 || y < 0 || x >= this.w || y >= this.h) return; const i = (y * this.w + x) * 4; for (let k = 0; k < 4; k++) this.px[i + k] = Math.max(0, Math.min(255, Math.round(k < 3 ? c[k] : c.length > 3 ? c[3] : 255))); }
	get(x, y) { if (x < 0 || y < 0 || x >= this.w || y >= this.h) return [0, 0, 0, 0]; const i = (y * this.w + x) * 4; return [this.px[i], this.px[i + 1], this.px[i + 2], this.px[i + 3]]; }
	clone() { const c = new Canvas(this.w, this.h); this.px.copy(c.px); return c; }
	blit(src, sx, sy, w, h, dx, dy, scale = 1) { for (let y = 0; y < h * scale; y++) for (let x = 0; x < w * scale; x++) { const c = src.get(sx + Math.floor(x / scale), sy + Math.floor(y / scale)); if (c[3] > 0) this.set(dx + x, dy + y, c); } }
	fill(x0, y0, w, h, c) { for (let y = y0; y < y0 + h; y++) for (let x = x0; x < x0 + w; x++) this.set(x, y, c); }
	png() {
		const raw = Buffer.alloc((this.w * 4 + 1) * this.h);
		for (let y = 0; y < this.h; y++) this.px.copy(raw, y * (this.w * 4 + 1) + 1, y * this.w * 4, (y + 1) * this.w * 4);
		const ihdr = Buffer.alloc(13); ihdr.writeUInt32BE(this.w, 0); ihdr.writeUInt32BE(this.h, 4); ihdr[8] = 8; ihdr[9] = 6;
		return Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), chunk("IHDR", ihdr), chunk("IDAT", zlib.deflateSync(raw)), chunk("IEND", Buffer.alloc(0))]);
	}
	write(file) { fs.writeFileSync(file, this.png()); }
}

module.exports = { read, Canvas };
