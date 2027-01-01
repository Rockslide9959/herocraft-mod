// Paints every plate. Result: faces with sheets, grouped by piece, in the standing rest pose
const fs=require('fs'),path=require('path'),K=require('./kit.js'),{dot,sub,addv,mulv,cross,nrm,len,hash,S,inside}=K,{BONES,HZ,LINES,STYLE}=require('./shape.js');
const hx=s=>[1,3,5].map(i=>parseInt(s.substr(i,2),16)),PAL={red:['#1f0408','#36070d','#510a13','#6e0e19','#8a131f','#a31924','#b8242e','#cd3c44','#e06a70'],gold:['#33240f','#57401e','#7c6131','#a08043','#bd9b56','#d1b16b','#e0c686','#eedaa6','#f8eccb'],dark:['#09090c','#121318','#1b1d23','#262930','#33363f','#434750','#565b65','#6e737e','#8b909b'],steel:['#1c1e24','#33363e','#4c5059','#666b75','#81868f','#999ea7','#b0b5bd','#c8ccd2','#e0e3e7'],lamp:['#2b6f86','#4fb6d4','#7fdcf0','#a9ecfb','#dcf9ff']};for(const k in PAL)PAL[k]=PAL[k].map(hx);
const D=2,near=S.map(c=>S.filter(q=>q!==c&&len(sub(q.mid,c.mid))<q.rad+c.rad+2.5));
const seg=(x,y,a,b)=>{const dx=b[0]-a[0],dy=b[1]-a[1],t=Math.max(0,Math.min(1,((x-a[0])*dx+(y-a[1])*dy)/(dx*dx+dy*dy)));return Math.hypot(x-a[0]-t*dx,y-a[1]-t*dy)},line=(x,y,p)=>{let d=99;for(let i=1;i<p.length;i++)d=Math.min(d,seg(x,y,p[i-1],p[i]));return d};
const pick=(P,q)=>P[Math.max(0,Math.min(P.length-1,Math.round(q)))];
const grow=(c,n)=>{const v=.5-.5*Math.cos(0);return v};
// thin joint lines cut into the plates: [piece, side it is seen from, points]. x mirrored
const CUT=[[/^chest/,'f',[[6.9,49.2],[7.6,45.4],[6.2,42.6]]],[/^chest/,'f',[[3.2,46.8],[7.4,48.2]]],[/^paulO/,'f',[[15,51],[16.4,48.9],[20.5,48.6]]],[/^paulO/,'s',[[-5,48.6],[5,48.6]]],[/^paulT/,'s',[[0,54],[0,51]]],[/^foreF/,'f',[[13,33.4],[17.2,33.1]]],[/^foreO/,'s',[[-5,31.3],[-1.4,31.3]]],[/^foreO/,'s',[[.4,31.3],[5,31.3]]],[/^foreI/,'s',[[-5,34],[5,34]]],[/^thighF/,'f',[[4.9,27.5],[5.5,23],[8.6,21]]],[/^thighB/,'f',[[2,22.4],[10,22.4]]],[/^shinO/,'s',[[-4,9.4],[5,8.8]]],[/^shinF/,'f',[[2.5,9],[5.2,8.1]]],[/^shinF/,'f',[[8,8.1],[11,9]]],[/^shinB/,'f',[[2,10],[11,10]]],[/^back/,'f',[[1.5,47],[9,47]]],[/^pack/,'f',[[1.6,45],[6,46.5]]],[/^tower/,'s',[[-6,52.6],[6,52.6]]],[/^crown/,'f',[[2.2,59.5],[2.6,57.3]]],[/^helmB/,'f',[[0,50],[0,57]]],[/^helmS/,'s',[[3.2,57],[3.2,50]]],[/^thighO/,'s',[[-3,20.4],[3,20.4]]]];
const NEWB=1;for(let i=CUT.length-1;i>=0;i--)if(!/crown|helm/.test(CUT[i][0].source))CUT.splice(i,1);const isHead=c=>c.bone=='head';
const TRIX=(x,y)=>{/* reactor: triangle, flat side down */const r=1.75;return Math.max(-(y+.95),(y-1.55)*.5+Math.abs(x)*.866)-.35};
function facePix(x,y,lit){ // the gold face, drawn from straight ahead. x = distance from the middle
 const P=PAL;y-=50;const g=e=>pick(P.gold,lit+e);if(y>8.1)return null;
 const top=x<1.9?6.35-x*.08:x<2.5?6.3+(x-1.9)*2.6:x<3.6?7.85-(x-2.5)*.5:x<4.4?7.3-(x-3.6)*3.4:4.6-(x-4.4)*1.2;
 if(y>top)return null;if(y>top-.25)return pick(P.gold,lit+1.6);if(x<1.9&&y>top-.6)return g(-1.1);
 const ey=4.75+(x-1)*.36,h=.17+Math.min(.17,(x-.9)*.2);if(x>.9&&x<3){const e=y-ey;if(Math.abs(e)<h)return[...PAL.lamp[x<1.3||x>2.6?3:4],1];if(e>0&&e<h+.45)return pick(P.dark,1.5);if(e<0&&-e<h+.22)return pick(P.dark,2)}
 if(x>.9&&x<3.2&&y>ey&&y<ey+1.15)return g(1.1);// brow
 if(x>2.3&&x<3.95){const v=(y-2.45)-(x-2.4)*.62;if(Math.abs(v)<.5)return pick(P.dark,Math.abs(v)<.2?.6:2.6);if(v>=.5&&v<.78)return g(1.2);if(v<=-.5&&v>-.75)return g(-1.3)}
 if(y<1)return pick(P.red,2.4);if(y<1.5)return g(-1.8);if(x<2.2&&Math.abs(y-3.45+x*.18)<.13)return g(-1.5);if(Math.abs(x-1.75-(y-2)*.1)<.13&&y<3.1)return g(-1.3);if(x<.13&&y<3.2)return g(-.8);if(y>3.6&&y<4.3&&x>.35&&x<.62)return g(-1.1);
 return g(x<.5?.7:0)}
function paint(c,f,p,ed,ix,iy){const s=c.sd,X=c.piece.match(/_[rl]$/)?p[0]*s:Math.abs(p[0]),y=p[1]-(c.dy||0),z=p[2],n=f.n,N=n,h=hash(Math.round(X*2),Math.round(y*2),Math.round(z*2)+7),m=c.mat;
 if(f.in||(f.cap&&c.shell)){ // the inside of a plate: dark ribs, a few bolts
  const a=Math.floor((y+100)*1),b=Math.floor((Math.abs(n[0])>.7?z:X)+100);let q=a%3==0||b%4==0?1.2:2.9+h*.7;if(a%3==1&&b%4==1)q=5.5;if(ed<.5)q=5;return pick(PAL.dark,q)}
 if(f.rim&&c.shell)return isHead(c)?pick(PAL.steel,2.6+n[1]*.8+h*.5):pick(PAL.dark,2.4+n[1]*.9+h*.6);
 let ao=0;const q0=near[c.id];if(!f.in){const t=Math.abs(n[1])>.9?[1,0,0]:nrm(cross([0,1,0],n)),b=cross(n,t);for(const [d,k] of [[.45,1],[1.2,.7]])for(let i=0;i<6;i++){const a=i*Math.PI/3,e=d*1.15,w=[0,1,2].map(j=>p[j]+n[j]*.5*d+(t[j]*Math.cos(a)+b[j]*Math.sin(a))*e);for(const g of q0)if(inside(g,w)){ao+=k;break}}ao/=10.2}
 const big=c.shell||c.rad>3.2,lit=4.1+N[1]*1.5+Math.max(0,-N[2])*.35-Math.max(0,-N[1])*.5-ao*3.1+(h-.5)*.3;
 if(m=='lamp'||m=='flame'){if(f.rim||f.cap===undefined&&false)return pick(PAL.dark,2);return[...pick(PAL.lamp,m=='flame'?(ed<.6?1:3):ed<.3?2:4),1]}
 if(m=='reactor'){if(!f.cap)return pick(PAL.dark,2);const e=TRIX(X,y-44.6);return e<-1?[...PAL.lamp[4],1]:e<-.3?[...PAL.lamp[2],1]:e<.1?[...PAL.lamp[1],1]:pick(PAL.dark,2.2)}
 if(m=='vent'){if(!f.out&&!f.cap&&!f.rim)return pick(PAL.dark,2);if(n[2]<-.5)return ed<.45?pick(PAL.steel,3.4):pick(PAL.dark,Math.floor(y*1.6)%2?1:2.2);return pick(PAL.steel,3.6)}
 if(m=='socket'){if(f.cap){const d=Math.hypot(y-48.1,z+.2);return d<.8?pick(PAL.steel,6):d<1.5?pick(PAL.dark,1):Math.floor((Math.atan2(y-48.1,z+.2)+3.2)*2)%2?pick(PAL.steel,4):pick(PAL.dark,3)}return pick(PAL.steel,3.4)}
 if(m=='steel'){let q=4.2+N[1]*1.2-ao*2.2+(h-.5)*.4;if(ed<.4)q-=1;if(Math.floor(y*1.0+50)%4==0&&len(sub(f.v[0],f.v[2]))>3)q-=1.1;return pick(PAL.steel,q)}
 if(m=='dark'){let q=3+N[1]*1.1-ao*1.6+(h-.5)*.6;if(ed<.5&&big)q+=.9;if(big&&Math.floor(y+60)%3==0&&Math.abs(n[1])<.5)q-=1.2;return pick(PAL.dark,q)}
 if(m=='gold'){let q=4.5+N[1]*1.2-ao*1.8+(h-.5)*.4;if(f.rim)q-=1.6;else if(ed<.3)q+=N[1]>-.2?.6:-.6;return pick(PAL.gold,q)}
 // ---- red
 if(STYLE=='B'&&!isHead(c)&&c.shell&&!f.in&&!f.rim)for(const [re,v,pts,w] of LINES)if(re.test(c.piece.replace(/_l$/,'_r'))||re.test(c.piece)){const ok=v=='f'||v=='front'?n[2]<-.5:v=='back'?n[2]>.5:Math.abs(n[0])>.5;if(ok&&!c.plate&&line(v=='side'?z:Math.abs(p[0]),y,pts)<w/2)return pick(PAL.gold,4.9+N[1]+(h-.5)*.8)}
 if(!isHead(c)){const g=c.mat=='red2'?-.9:0;if(STYLE=='B'){let q=4.3+g+N[1]*1.2+Math.max(0,-N[2])*.3-ao*2+(h-.5)*.75;if(f.side)q-=N[1]>.5?-.9:1.1;else if(ed<1)q+=c.plate?.75:-.8;return pick(PAL.red,q)}let q=4.35+g+N[1]*1.9+Math.max(0,-N[2])*.3-ao*2.2+(h-.5)*.22;if(f.bev)return pick(PAL.red,q+(N[1]>-.1?1.7:-.9));if(f.side)return pick(PAL.red,q-1.5);if(ed<.5)q-=c.plate?.35:1.1;return pick(PAL.red,q)}
 let q=lit+(m=='red2'?-.75:0);
 if(c.piece=='face'||/^helmS/.test(c.piece)){const g=c.piece=='face'?(n[2]<-.15?facePix(Math.abs(p[0]),y,4.4+N[1]*1.1-ao*2.2+(h-.5)*.35-(Math.abs(n[0])>.5?.7:0)):null):(c.shell&&z<HZ-1&&y>52.7&&y<55-(z-HZ+5)*.12?pick(PAL.gold,ed<.5?2.6:3.8+(h-.5)*.4):null);if(g)return g}
 if(ed<.5)q-=f.v.length&&c.shell?1.5:.9;else if(ed<1&&N[1]>-.3)q+=.75;
 for(const [re,v,pts] of CUT)if(re.test(c.piece)&&c.mat=='red'&&(c.shell||/pack|tower/.test(c.piece))&&(v=='f'?Math.abs(n[0])<.9:Math.abs(n[0])>.3)){const d=line(v=='f'?X:z,y,pts);if(d<.27)q-=1.7;else if(d<.75)q+=.3}
 return pick(PAL.red,q)}
function build(){const out=[];for(const c of S)for(const f of c.faces){const n=f.n,D=!f.in&&(c.piece=='face'||c.mat=='reactor'||c.mat=='lamp')?4:STYLE=='B'&&!isHead(c)?1:2;let V=Math.abs(n[1])>.97?[0,0,1]:nrm(sub([0,1,0],mulv(n,n[1]))),U=nrm(cross(V,n));const us=f.v.map(p=>dot(p,U)),vs=f.v.map(p=>dot(p,V));let u0=Math.min(...us),u1=Math.max(...us),v0=Math.min(...vs),v1=Math.max(...vs);const w=Math.max(1,Math.ceil((u1-u0)*D-.05)),h=Math.max(1,Math.ceil((v1-v0)*D-.05)),o=addv(addv(mulv(n,dot(n,f.v[0])),mulv(U,u0)),mulv(V,v0)),px=new Uint8Array(w*h*4);let glow=null;const su=w/(u1-u0),sv=h/(v1-v0),E=f.v.map((a,i)=>{const b=f.v[(i+1)%f.v.length],d=nrm(sub(b,a));return f.seam&&f.seam[i]===false?null:[a,d,len(sub(b,a))]}).filter(Boolean);
 for(let j=0;j<h;j++)for(let i=0;i<w;i++){const p=addv(addv(o,mulv(U,(i+.5)/su)),mulv(V,(j+.5)/sv));let ed=9;for(const [a,d,l] of E){const r=sub(p,a),t=Math.max(0,Math.min(l,dot(r,d)));ed=Math.min(ed,len(sub(r,mulv(d,t))))}const q=paint(c,f,p,ed,i,j),e=(j*w+i)*4;px[e]=q[0];px[e+1]=q[1];px[e+2]=q[2];px[e+3]=255;if(q[3]){glow=glow||new Uint8Array(w*h*4);glow[e+3]=255}}
 out.push({v:f.v,n,o,U,V,su,sv,x:0,y:0,w,h,tex:{px,W:w,H:h,glow},piece:c.piece,bone:c.bone,c})}return out}
const FACES=build(),PIECE={},BONE={};for(const f of FACES){(PIECE[f.piece]=PIECE[f.piece]||[]).push(f);BONE[f.piece]=f.bone}
module.exports={K,FACES,PIECE,BONE,BONES,S,PAL,pick,HZ};
if(require.main===module){console.log('solids',S.length,'faces',FACES.length,'pieces',Object.keys(PIECE).length,Object.keys(PIECE).join(' '));let t=0;for(const f of FACES)t+=f.w*f.h;console.log('texels',t);let lo=[99,99,99],hi=[-99,-99,-99];for(const f of FACES)for(const v of f.v)for(let i=0;i<3;i++){lo[i]=Math.min(lo[i],v[i]);hi[i]=Math.max(hi[i],v[i])}console.log('size in blocks',hi.map((v,i)=>((v-lo[i])/16).toFixed(2)).join(' x '))}
