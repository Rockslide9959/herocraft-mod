// the chest unit: a 4x4x1 box (16x16 texture) and its light. unit.js <out dir>
const P=require('../../../pnglib.js'),A=require('./art.js');const C={...A.PAL,q:'e8453c',Q:'ff8a7a'};
const draw=(rows,o)=>{const p=Buffer.alloc(1024);rows.forEach((r,y)=>[...r].forEach((c,x)=>{if(c!=='.')p.set([0,2,4].map(i=>parseInt(C[c].substr(i,2),16)).concat(255),(y*16+x)*4);}));P.write(o,16,16,p);};
draw(['.77773333','567765333','45Qq54333','34qq43333','234432222'].map(r=>r),process.argv[2]+'/nano_unit.png');
draw(['.........','.........','..Qq.....','..qq.....','.........'],process.argv[2]+'/nano_unit_light.png');
