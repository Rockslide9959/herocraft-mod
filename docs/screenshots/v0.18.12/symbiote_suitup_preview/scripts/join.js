// node join.js [film|sheet] : the three films in a row (full speed, with the suit-down), and one sheet to compare them
// FILMS = the folder with the films (default: the folder above this one)
const cp=require('child_process'),path=require('path'),fs=require('fs'),P=require('./pix.js'),T=process.env.TMP_OUT||require('os').tmpdir(),O=process.env.FILMS||path.resolve(__dirname,'..');
const F=[['1_crawl',4.3,2,[.55,1.1,1.6,2.45,3.4,4.0]],['2_swallow',4.45,2.1,[.7,1.5,2.45,2.95,3.55,4.15]],['3_from_inside',4.5,1.8,[.9,1.6,2.3,2.7,3.6,4.2]]],mp=f=>path.join(O,'symbiote_'+f[0]+'.mp4');
const run=a=>cp.execFileSync(P.FF,['-v','error','-y',...a],{stdio:'inherit'});
const only=process.argv[2];
if(only!='sheet')run([...F.flatMap(f=>['-t',String(f[1]+.9+f[2]+.5),'-i',mp(f)]),'-filter_complex','[0:v][1:v][2:v]concat=n=3:v=1,format=yuv420p[v]','-map','[v]','-r','60','-c:v','libx264','-preset','medium','-crf','20','-movflags','+faststart',path.join(O,'symbiote_all_three.mp4')]);
if(only!='film'){const n=[];F.forEach((f,i)=>f[3].forEach((t,k)=>{const o=path.join(T,`cmp_${i}_${k}.png`);run(['-ss',String(t),'-i',mp(f),'-frames:v','1','-vf','crop=620:900:0:0,scale=310:-1',o]);n.push(o)}));
 run([...n.flatMap(o=>['-i',o]),'-filter_complex',n.map((o,i)=>`[${i}:v]`).join('')+`xstack=inputs=${n.length}:layout=${n.map((o,i)=>`${i%6*314}_${(i/6|0)*454}`).join('|')}:fill=white`,'-frames:v','1','-q:v','2',path.join(O,'symbiote_all_three_sheet.jpg')]);n.forEach(o=>fs.unlinkSync(o))}
