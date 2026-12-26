// The Mk XII's pixel skins, drawn by hand as rows of palette digits. Strips run R F L B round a part. art.js <out dir>
const P=require('../../../pnglib.js');
const PAL={0:'0d0e15',1:'171922',2:'21242e',3:'2d313b',4:'3c414c',5:'4f5560',6:'656b76',7:'7e858e',8:'9aa0a7',r:'6b1a22',R:'a8262d'};
const SK={a:'b2b8be',b:'6b727d',c:'3d424d'};
const rows=s=>s.trim().split('\n').map(l=>l.replace(/[ |]/g,''));
const UNDER={
head:{strip:rows(`
45555555|55577555|55555554|45555554
45666666|56788765|66666654|45666654
34566666|67766776|66666543|34566543
34533456|64233246|65433543|34555543
23417436|5..44..5|63471432|33411433
22314r35|53255235|53r41322|22366322
12331133|44711744|33113321|12211221
11222334|13722731|43322211|11366311`),
top:rows(`45566554
45677654
45677654
56677665
56677665
56677665
56677665
55577555`),bottom:rows(`11111111
11222211
12222221
12222221
12222221
12222221
11222211
11111111`)},
body:{strip:rows(`
2332|24211242|2332|23266232
3443|68711786|3443|57711775
3443|77611677|3443|66522566
2332|76511567|2332|65266256
1221|55411455|1221|54211245
3553|13322331|3553|22155122
1221|42677624|1221|15411451
3553|51255215|3553|14266241
1221|42566524|1221|13111131
3553|51244215|3553|142rr241
4664|56355365|4664|56433465
2332|24122142|2332|23211232`),
top:rows(`24211242
56422465
57422475
46411464`),bottom:rows(`11111111
12211221
12211221
11111111`)},
arm:{strip:rows(`
6776|7765|3223|5677
6776|7654|3443|4567
5665|6543|2332|3456
3443|4332|1221|2334
1221|1221|1111|1221
3553|3543|3443|3453
1221|1221|1111|1221
6776|7754|2332|4577
5665|6653|2442|3566
5665|654r|2332|2456
1221|2211|1111|1122
4554|5554|3443|4555`),
top:rows(`5665
6776
6776
5665`),bottom:rows(`2332
3rr3
3rr3
2332`)},
leg:{strip:rows(`
5665|6752|1221|2566
5665|6763|2332|3566
5665|6653|2332|3556
4554|5542|1221|2445
2332|2321|1111|1232
1221|3773|1111|1221
2332|2662|1221|1551
1221|1331|1111|1221
4664|6763|2332|3664
4554|5652|1221|2554
1221|2321|1111|1221
4555|5665|3443|4554`),
top:rows(`3333
3333
3333
3333`),bottom:rows(`1221
1111
1221
1111`)}};
const BONES={
head:{strip:rows(`
........|...bb...|........|...bb...
........|...bb...|........|...ab...
........|........|........|...bb...
.....bbb|b......b|bbb.....|...bb...
....b...|a......a|...b....|..bbbb..
...b....|b......b|....b...|.b.ab.b.
.bbabbab|b......b|babbabb.|b..bb..b
........|.babbab.|........|...bb...`),
top:rows(`...bb...
...ab...
...bb...
...bb...
...ab...
...bb...
...bb...
...ab...`),bottom:rows(`...bb...
...bb...
...bb...
...bb...
...bb...
...bb...
...bb...
...bb...`)},
body:{strip:rows(`
....|.b....b.|....|...bb...
....|bab..bab|....|.bbaabb.
....|........|....|b..bb..b
....|bb....bb|....|..baab..
bbbb|........|bbbb|bb.bb.bb
....|.bbaabb.|....|..baab..
bbbb|b..bb..b|bbbb|bb.bb.bb
....|.bb..bb.|....|..baab..
bbbb|b......b|bbbb|bb.bb.bb
....|...ab...|....|...aa...
.bb.|.bbbbbb.|.bb.|.bbbbbb.
b..b|ba....ab|b..b|b.a..a.b`),
top:rows(`...bb...
bb.bb.bb
.bbbbbb.
.b....b.`),bottom:rows(`........
........
........
........`)},
arm:{strip:rows(`
.b..|.b..|....|..b.
.b..|.b..|....|..b.
.b..|.b..|....|..b.
.b..|.b..|....|..b.
.a..|.b..|....|..b.
bbbb|babb|bbbb|bbab
b.b.|b.b.|....|.b.b
b.b.|b.b.|....|.b.b
b.b.|b.b.|....|.b.b
bbab|bbab|bbbb|babb
.b.b|.b.b|.b.b|.b.b
.a.a|.a.a|.a.a|.a.a`),
top:rows(`..b.
bbbb
..b.
.b..`),bottom:rows(`....
....
....
....`)},
leg:{strip:rows(`
....|.b..|....|..b.
....|.b..|....|..b.
....|.b..|....|..b.
....|.b..|....|..b.
....|.b..|....|..b.
bbbb|baab|bbbb|bbbb
....|.bb.|....|..b.
....|.b..|....|..b.
....|.b..|....|..b.
....|.a..|....|..b.
bbbb|bbbb|bbbb|bbab
....|a.a.|....|....`),
top:rows(`....
....
....
....`),bottom:rows(`....
....
....
....`)}};
const hex=h=>[0,2,4].map(i=>parseInt(h.substr(i,2),16));
const PART={head:[[0,0,8,8,8,0]],body:[[16,16,8,12,4,0]],arm:[[40,16,4,12,4,0],[32,48,4,12,4,1]],leg:[[0,16,4,12,4,0],[16,48,4,12,4,1]]};
function build(art,pal){const px=Buffer.alloc(64*64*4),put=(x,y,c)=>{if(c==='.')return;if(!pal[c])throw Error('colour '+c);px.set([...hex(pal[c]),255],(y*64+x)*4);};
 for(const n in PART)for(const[u,v,w,h,d,mir]of PART[n]){const a=art[n],W=2*(w+d);if(a.strip.length!==h)throw Error(n+' rows '+a.strip.length);a.strip.forEach((r,y)=>{if(r.length!==W)throw Error(n+' row '+y+' is '+r.length);
   for(let x=0;x<W;x++){const sx=mir?((2*d+w-1-x)%W+W)%W:x;put(u+x,v+d+y,r[sx]);}});
  for(const[k,o]of[['top',0],['bottom',w]])a[k].forEach((r,y)=>{if(r.length!==w)throw Error(n+' '+k+' '+y);for(let x=0;x<w;x++)put(u+d+o+x,v+y,r[mir?w-1-x:x]);});}
 return{W:64,H:64,px};}
const over=(...t)=>{const px=Buffer.alloc(16384);for(const a of t)for(let i=0;i<4096;i++)if(a.px[i*4+3])a.px.copy(px,i*4,i*4,i*4+4);return{W:64,H:64,px};};
// arms three pixels wide: the front and the back lose one column
const thin=(art,cut)=>({...art,arm:cut||{strip:art.arm.strip.map(r=>r.slice(0,6)+r[7]+r.slice(8,12)+r[12]+r.slice(14)),top:art.arm.top.map(r=>r.slice(0,2)+r[3]),bottom:art.arm.bottom.map(r=>r.slice(0,1)+r.slice(2))}});
const slimArms=()=>{PART.arm=[[40,16,3,12,4,0],[32,48,3,12,4,1]];},wideArms=()=>{PART.arm=[[40,16,4,12,4,0],[32,48,4,12,4,1]];};
const SLIM_BONES={strip:rows(`
.b..|.b.|....|.b.
.b..|.b.|....|.b.
.b..|.b.|....|.b.
.b..|.b.|....|.b.
.a..|.b.|....|.b.
bbbb|bab|bbbb|bab
b.b.|b.b|....|b.b
b.b.|b.b|....|b.b
b.b.|b.b|....|b.b
bbab|bab|bbbb|bab
.b.b|b.b|.b.b|b.b
.a.a|a.a|.a.a|a.a`),top:rows(`.b.
bbb
.b.
.b.`),bottom:rows(`...
...
...
...`)};
const slim=f=>{slimArms();try{return f();}finally{wideArms();}};
module.exports={slimUnder:()=>slim(()=>build(thin(UNDER),PAL)),slimBones:()=>slim(()=>build(thin(BONES,SLIM_BONES),SK)),UNDER,BONES,PAL,SK,build,over,under:()=>build(UNDER,PAL),bones:()=>build(BONES,SK)};

if(require.main===module){const o=process.argv[2];for(const n of['under','bones'])for(const m of['wide','slim']){const i=module.exports[m==='slim'?'slim'+n[0].toUpperCase()+n.slice(1):n]();P.write(o+'/nano_'+n+(m==='slim'?'_slim':'')+'.png',64,64,i.px);}}
