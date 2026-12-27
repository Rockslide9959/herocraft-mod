// node cmp.js a.txt b.txt : how many 16-high chunk sections differ between two dumps
const fs=require('fs');const rd=f=>new Map(fs.readFileSync(f,'utf8').trim().split('\n').map(l=>l.split(' ')));
const a=rd(process.argv[2]),b=rd(process.argv[3]);let d=0,by={},ch=new Set();for(const[k,v]of a)if(b.get(k)!==v){d++;const[x,z,s]=k.split(',');by[s]=(by[s]||0)+1;ch.add(x+','+z);}
console.log('sections',a.size,b.size,'differ',d,'chunks',ch.size,'by height',JSON.stringify(by),[...ch].slice(0,12).join(' '));
