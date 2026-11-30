// v0.17.7 space travel, phase 2: a tiny structure-template builder and NBT writer for space_structures_v0177.js.
//   const t = new Tpl(sx, sy, sz); t.set(x, y, z, 'oak_stairs[facing=north,half=top]'); t.write(path)
// Block specs: 'stone' (minecraft:), 'ph:moon_rock' (projecthero:), 'air' carves, null/undefined skips (the terrain stays).
// Only listed positions are placed, so anything never set leaves the world as it was.
'use strict';
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

const DATA_VERSION = 3955; // 1.21.1

// ------------------------------------------------------------------ NBT
const TAG = { END: 0, BYTE: 1, SHORT: 2, INT: 3, LONG: 4, FLOAT: 5, DOUBLE: 6, BYTEARR: 7, STRING: 8, LIST: 9, COMPOUND: 10, INTARR: 11 };
const nbt = {
  int: v => ({ t: TAG.INT, v }), str: v => ({ t: TAG.STRING, v }), byte: v => ({ t: TAG.BYTE, v }),
  list: (et, v) => ({ t: TAG.LIST, et, v }), comp: v => ({ t: TAG.COMPOUND, v }),
};
function enc(tag, out) {
  switch (tag.t) {
    case TAG.BYTE: out.push(Buffer.from([tag.v & 255])); break;
    case TAG.INT: { const b = Buffer.alloc(4); b.writeInt32BE(tag.v); out.push(b); break; }
    case TAG.STRING: { const s = Buffer.from(tag.v, 'utf8'); const b = Buffer.alloc(2); b.writeUInt16BE(s.length); out.push(b, s); break; }
    case TAG.LIST: { const b = Buffer.alloc(5); b.writeUInt8(tag.v.length ? tag.et : 0, 0); b.writeInt32BE(tag.v.length, 1); out.push(b); for (const e of tag.v) enc(e, out); break; }
    case TAG.COMPOUND: {
      for (const [k, e] of Object.entries(tag.v)) { const n = Buffer.from(k, 'utf8'); const h = Buffer.alloc(3); h.writeUInt8(e.t, 0); h.writeUInt16BE(n.length, 1); out.push(h, n); enc(e, out); }
      out.push(Buffer.from([0])); break;
    }
    default: throw new Error('tag ' + tag.t);
  }
}
function writeNbt(root) { const out = [Buffer.from([TAG.COMPOUND, 0, 0])]; enc(root, out); return zlib.gzipSync(Buffer.concat(out)); }
// plain JS object -> compound (strings, ints, nested objects)
function toTag(o) {
  if (typeof o === 'string') return nbt.str(o);
  if (typeof o === 'number') return nbt.int(o);
  if (typeof o === 'boolean') return nbt.byte(o ? 1 : 0);
  return nbt.comp(Object.fromEntries(Object.entries(o).map(([k, v]) => [k, toTag(v)])));
}

// ------------------------------------------------------------------ block specs
function parse(spec) {
  const m = /^([a-z0-9_:]+)(?:\[(.*)\])?$/.exec(spec);
  if (!m) throw new Error('bad block spec ' + spec);
  let name = m[1];
  if (name.startsWith('ph:')) name = 'projecthero:' + name.slice(3);
  else if (!name.includes(':')) name = 'minecraft:' + name;
  const props = {};
  if (m[2]) for (const kv of m[2].split(',')) { const [k, v] = kv.split('='); props[k.trim()] = v.trim(); }
  return { name, props };
}
const key = (name, props) => name + JSON.stringify(Object.keys(props).sort().map(k => [k, props[k]]));

// a stable 0..1 hash (decoration choices are reproducible)
function hash(...a) { let h = 0x811c9dc5; for (const v of a) { h ^= (v | 0) + 0x9e3779b9 + (h << 6) + (h >>> 2); h = Math.imul(h, 16777619); } h ^= h >>> 15; h = Math.imul(h, 2246822507); h ^= h >>> 13; return (h >>> 0) / 4294967296; }

class Tpl {
  constructor(sx, sy, sz) { this.sx = sx; this.sy = sy; this.sz = sz; this.blocks = new Map(); }
  in(x, y, z) { return x >= 0 && y >= 0 && z >= 0 && x < this.sx && y < this.sy && z < this.sz; }
  set(x, y, z, spec, beNbt) {
    x = Math.round(x); y = Math.round(y); z = Math.round(z);
    if (!this.in(x, y, z)) return;
    if (spec == null) { this.blocks.delete(x + ',' + y + ',' + z); return; }
    this.blocks.set(x + ',' + y + ',' + z, { spec, nbt: beNbt });
  }
  get(x, y, z) { const b = this.blocks.get(x + ',' + y + ',' + z); return b ? b.spec : null; }
  isSet(x, y, z) { return this.blocks.has(x + ',' + y + ',' + z); }
  fill(x0, y0, z0, x1, y1, z1, spec) {
    for (let x = Math.min(x0, x1); x <= Math.max(x0, x1); x++) for (let y = Math.min(y0, y1); y <= Math.max(y0, y1); y++)
      for (let z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) this.set(x, y, z, typeof spec === 'function' ? spec(x, y, z) : spec);
  }
  // only where nothing (or air) is set yet
  soft(x, y, z, spec) { const c = this.get(x, y, z); if (c == null || c === 'air') this.set(x, y, z, spec); }
  chest(x, y, z, facing, table, kind = 'chest') { this.set(x, y, z, `${kind}[facing=${facing}]`, { id: 'minecraft:' + kind, LootTable: table }); }
  count() { return this.blocks.size; }
  write(file) {
    const palette = [], index = new Map(), blocks = [];
    for (const [p, b] of this.blocks) {
      const { name, props } = parse(b.spec);
      const k = key(name, props);
      if (!index.has(k)) { index.set(k, palette.length); palette.push({ name, props }); }
      const [x, y, z] = p.split(',').map(Number);
      const e = { pos: nbt.list(TAG.INT, [nbt.int(x), nbt.int(y), nbt.int(z)]), state: nbt.int(index.get(k)) };
      if (b.nbt) e.nbt = toTag(b.nbt);
      blocks.push(nbt.comp(e));
    }
    const root = nbt.comp({
      DataVersion: nbt.int(DATA_VERSION),
      size: nbt.list(TAG.INT, [nbt.int(this.sx), nbt.int(this.sy), nbt.int(this.sz)]),
      palette: nbt.list(TAG.COMPOUND, palette.map(p => nbt.comp(Object.assign({ Name: nbt.str(p.name) },
        Object.keys(p.props).length ? { Properties: toTag(p.props) } : {})))),
      blocks: nbt.list(TAG.COMPOUND, blocks),
      entities: nbt.list(TAG.COMPOUND, []),
    });
    fs.mkdirSync(path.dirname(file), { recursive: true });
    fs.writeFileSync(file, writeNbt(root));
    return { palette: palette.length, blocks: blocks.length };
  }
}

const OPP = { north: 'south', south: 'north', east: 'west', west: 'east' };
const DIRS = { north: [0, -1], south: [0, 1], east: [1, 0], west: [-1, 0] };

module.exports = { Tpl, hash, OPP, DIRS, parse };
