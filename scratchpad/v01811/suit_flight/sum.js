// node sum.js [files...]: the trial results in one table, and every trial that went wrong
const fs=require('fs');const fl=process.argv.slice(2);const rows=[];for(const f of fl)for(const l of fs.readFileSync(f,'utf8').split(/\r?\n/))if(l.trim())rows.push(JSON.parse(l));
const by=(k)=>{const m={};for(const r of rows){const g=k(r);(m[g]=m[g]||{}); m[g][r.result]=(m[g][r.result]||0)+1;}return m;};
const c={};for(const r of rows)c[r.result]=(c[r.result]||0)+1;console.log(rows.length,'trials',JSON.stringify(c));
console.log('overlap',rows.reduce((a,r)=>a+r.overlap,0),'through',rows.reduce((a,r)=>a+r.through,0),'lava',rows.reduce((a,r)=>a+r.lava,0),'items!=4',rows.filter(r=>r.items!=4&&!/skip|no_land/.test(r.result)).length);
const rep=(r,k)=>+((r.report.match(new RegExp(k+' (\\d+)'))||[0,0])[1]);for(const k of ['safeguards','squeezed','starved','smashed','replans','bumps','overlaps'])console.log(' ',k,rows.reduce((a,r)=>a+rep(r,k),0),'in',rows.filter(r=>rep(r,k)).length);
console.log('  tick_us mean',(rows.reduce((a,r)=>a+rep(r,'tick_us'),0)/rows.length).toFixed(0),'worst_us max',Math.max(...rows.map(r=>rep(r,'worst_us'))),'search longest_ms',Math.max(...rows.map(r=>rep(r,'longest_ms'))));
console.log('broke something',rows.filter(r=>r.broke).length,'needless',rows.reduce((a,r)=>a+(r.needless||0),0),'unsure',rows.reduce((a,r)=>a+(r.unsure||0),0),JSON.stringify(rows.filter(r=>r.broke).map(r=>r.p+'<-'+r.s+': '+r.what)));
console.table(by(r=>r.dim+' '+r.p));
const ok=rows.filter(r=>/^arrived/.test(r.result)&&r.opened<0);for(const [a,b] of [[0,40],[40,100],[100,300],[300,800],[800,1500],[1500,3500],[3500,9000]]){const g=ok.filter(r=>r.dist>=a&&r.dist<b).map(r=>r.ticks/20).sort((x,y)=>x-y);if(g.length)console.log(`${a}-${b}: ${g.length} arrived, median ${g[g.length>>1].toFixed(1)} s, slowest ${g[g.length-1].toFixed(1)} s`);}
for(const r of rows)if(/[A-Z]{3}/.test(r.result)||r.overlap||r.through||r.lava||r.needless||r.unsure||(r.items!=4&&!/skip|no_land/.test(r.result))||rep(r,'safeguards'))console.log(JSON.stringify(r));
