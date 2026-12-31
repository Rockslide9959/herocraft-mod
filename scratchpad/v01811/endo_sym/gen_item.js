// 16x16 icon of the living Endo-Sym as an item: a lump of liquid metal with a red eye of light.
const fs=require('fs'),z=require('zlib');
const rows=['................','.......1........','......131.......','...1..1321......','..131.12321..1..','..1211223221131.','...12233322221..','...1233RR32221..','..12233RR322221.','.122223332222121','.12122222221121.','.1112212222111..','..11.112211121..','.....1.11..1....','.......1........','................'];
const pal={'.':[0,0,0,0],'1':[16,18,24,255],'2':[58,66,82,255],'3':[176,190,208,255],R:[255,52,40,255]};
const raw=Buffer.concat(rows.map(r=>Buffer.from([0,...[...r].flatMap(c=>pal[c])])));
const crc=b=>{let c=~0;for(const x of b){c^=x;for(let k=0;k<8;k++)c=c&1?(c>>>1)^0xEDB88320:c>>>1}return ~c>>>0};
const ch=(t,d)=>{const b=Buffer.concat([Buffer.from(t),d]),l=Buffer.alloc(4),c=Buffer.alloc(4);l.writeUInt32BE(d.length);c.writeUInt32BE(crc(b));return Buffer.concat([l,b,c])};
const h=Buffer.alloc(13);h.writeUInt32BE(16,0);h.writeUInt32BE(16,4);h[8]=8;h[9]=6;
const A='src/main/resources/assets/projecthero/';
fs.writeFileSync(A+'textures/item/endo_sym_suit.png',Buffer.concat([Buffer.from([137,80,78,71,13,10,26,10]),ch('IHDR',h),ch('IDAT',z.deflateSync(raw)),ch('IEND',Buffer.alloc(0))]));
fs.writeFileSync(A+'models/item/endo_sym_suit.json',JSON.stringify({parent:'minecraft:item/generated',textures:{layer0:'projecthero:item/endo_sym_suit'}},null,2)+'\n');
