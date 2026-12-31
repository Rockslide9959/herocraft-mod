// v0.18.11 Mk XVIII Hulkbuster Form: body (geo) + textures, from the rig of the approved film (endosym2_2, mid.js scene "buster").
// Joint bones (C, RP..LG) all have pivot 0 and are placed by EndoSymBuster; every box is its own child bone b<n> so it can swell. node gen_buster.js <repo>
const fs=require('fs'),path=require('path'),zlib=require('zlib');const root=path.join(process.argv[2]||'.','src/main/resources/assets/projecthero');
const cl=x=>Math.max(0,Math.min(1,x)),lp=(a,b,k)=>a+(b-a)*k;
const hash=(a,b,c)=>{const h=Math.sin(a*127.1+b*311.7+c*74.7)*43758.5453;return h-Math.floor(h)};
const vn=(x,y,z)=>{const X=Math.floor(x),Y=Math.floor(y),Z=Math.floor(z),f=v=>v*v*(3-2*v),u=f(x-X),v=f(y-Y),w=f(z-Z);let r=0;for(let i=0;i<8;i++){const a=i&1,b=i>>1&1,c=i>>2;r+=hash(X+a,Y+b,Z+c)*(a?u:1-u)*(b?v:1-v)*(c?w:1-w)}return r};
const chrome=(p,t)=>{const a=vn(p[0]*.55+Math.sin(t*1.7)*.4,p[1]*.42-t*1.5,p[2]*.55+3),b=vn(p[0]*1.3+9,p[1]*1.1-t*2.1,p[2]*1.3);const v=lp(66,238,cl((a*.75+b*.4-.22)*1.35));return[v*.93,v*.97,v*1.03]};
const goo=(p,t)=>{const a=vn(p[0]*.7,p[1]*.5-t*1.4,p[2]*.7);const v=a>.68?70:a>.55?34:17;return[v,v*1.04,v*1.18]};
const md=(a,b)=>((a%b)+b)%b,PAL=[[34,34,38],[103,119,136],[137,155,182],[172,188,208],[190,206,222],[214,224,234]];
const B=[];let id=0;const b=(bone,c,h,kind,t0,o)=>B.push({bone,c,h,kind,t0,id:id++,...o});
 b('C',[0,0,0],[5.2,3,4.4],'dark',1.35);b('C',[0,.2,-4.8],[2.2,2,.8],'disc',1.9);b('C',[0,4,0],[4.6,3,3.8],'ribs',1.5);b('C',[0,8,-.2],[6.6,2.4,4.8],'plate',1.6);b('C',[0,14,-.5],[10.2,5.4,6.2],'plate',1.7,{pop:1});b('C',[0,18.6,.8],[10.6,2.2,5.4],'plate',1.85);b('C',[0,14.6,6.6],[8,5.4,2.8],'plate',1.9);b('C',[0,20.8,2.4],[6.4,1.2,4],'dark',2);b('C',[0,13.4,-8.6],[3.1,3.1,.8],'disc',2.2,{big:1});b('C',[0,8.4,-4.9],[3.4,2,.9],'plate',2);
 for(const s of [-1,1]){const n=s<0?'R':'L';b('C',[s*5.2,14.9,-6.6],[4.7,3.7,1.7],'plate',2);b('C',[s*7.6,9.4,-2.4],[2.4,2.4,3.4],'plate',2.05);b('C',[s*5.4,.8,-1],[2.6,2.8,4.4],'plate',1.7);
  b(n+'P',[s*2.4,1,0],[6.2,5.4,6.5],'plate',2,{pop:1});b(n+'P',[s*3,-2.4,0],[6.9,2,5.4],'plate',2.15);b(n+'P',[s*2.2,1.6,-6.8],[4.3,4.3,.8],'disc',2.35,{big:1});b(n+'U',[0,-5,0],[3.2,4.4,3.5],'dark',2.1);b(n+'F',[0,0,0],[3.4,2.6,3.7],'dark',2.15);b(n+'F',[s*.5,-5.2,-.1],[4.6,4.3,5],'plate',2.25,{pop:1});b(n+'F',[s*.7,-2.2,-.1],[5.3,1.7,5.6],'plate',2.35);b(n+'F',[0,-5.6,-5.4],[1.2,2.8,.5],'strip',2.7);b(n+'F',[0,-11.8,-.4],[3.9,2.9,4.3],'dark',2.3,{fist:1});b(n+'F',[0,-10.2,-2],[4.3,1.5,3.6],'plate',2.45);
  b(n+'T',[0,-6.4,0],[4.1,6.8,4.4],'dark',1.2);b(n+'T',[s*.8,-5.6,-1],[4.6,5.2,4.62],'plate',1.4,{pop:1});b(n+'T',[s*1.6,-1.6,0],[4.6,2.4,4.6],'plate',1.5);b(n+'S',[0,0,0],[3.4,2.8,3.8],'dark',1.15);b(n+'S',[0,.3,-4.4],[2.9,2.9,1.2],'disc',1.6);b(n+'S',[0,-7.2,.1],[5,5.4,5.3],'plate',1.05,{pop:1});b(n+'S',[0,-6.8,-5.1],[3.1,4.4,1.2],'plate',1.3);b(n+'S',[0,-6.8,-6.5],[1.1,3.4,.3],'strip',1.7);b(n+'G',[0,-.6,-1.8],[5.1,2.1,6.8],'plate',.95);b(n+'G',[0,-1.1,-8.2],[4.4,1.5,2.4],'plate',1.1)}
// red lights (in this form they are always red): [colour, is it a light]
const lit=d=>d<.45?[255,150,112,1]:d<.78?[244,62,36,1]:d<.98?[52,56,64,0]:null;
function paint(b,ax,sg,l,k,w){const ua=ax==0?2:0,va=ax==1?2:1,g=v=>Math.floor(v*2)/2+.25,u=g(l[ua]),v=g(l[va]),hu=b.h[ua],hv=b.h[va];
 if(b.kind=='disc'&&ax==2&&sg<0){const c=lit(Math.hypot(u/hu,v/hv));if(!c)return null;return[...c.slice(0,3).map(q=>lp(60,q,k)),c[3]*k]}
 if(b.kind=='strip'&&ax==2&&sg<0)return Math.abs(u/hu)<.6?[lp(60,250,k),lp(64,70,k),lp(74,44,k),k]:[52,56,64,0];
 const cu=hu-Math.abs(u),cv=hv-Math.abs(v),rd=b.pop?3:hu>2.4&&hv>1.6?1.9:0;if(cu+cv<rd)return null;
 const e=Math.min(cu,cv,(cu+cv)*.5-.35),n=vn(w[0]*.45+b.id,w[1]*.45,w[2]*.45),h=hash(Math.floor(u*2),Math.floor(v*2),b.id+ax);let c;
 if(b.kind=='dark'||b.kind=='ribs'){const m=b.kind=='ribs'?md(Math.floor(v+50),3)==0:b.fist&&(ax==2&&sg<0||ax==1)?md(Math.floor(u+50),3)!=0:Math.abs(u)<hu*.25&&n>.45;c=m?PAL[1]:[34+h*9,34+h*9,38+h*10]}
 else{const seam=hv>3.5&&(Math.abs(v-hv*.2-(Math.abs(u)<hu*.4?hv*.16:0))<.3||Math.abs(Math.abs(u)-hu*.62)<.3&&v<hv*.15);c=seam?PAL[1]:e<.6?PAL[2]:e<1.1?PAL[5]:PAL[n>.55?4:3];c=c.map(q=>(q+(h-.5)*8)*(1+.15*v/hv));c=[c[0]*.82,c[1]*.9,c[2]*.97]}
 return[...c,0]}
// ---- faces -> atlas: [name, axis, sign, uAxis, uSign, vAxis, vSign] as GeckoLib lays them out
const F=[['north',2,-1,0,1,1,-1],['south',2,1,0,-1,1,-1],['west',0,1,2,1,1,-1],['east',0,-1,2,-1,1,-1],['up',1,1,0,1,2,-1],['down',1,-1,0,1,2,1]];
const faces=[];for(const q of B)for(const f of F)faces.push({q,f,w:Math.ceil(q.h[f[3]]*4),h:Math.ceil(q.h[f[5]]*4)});
faces.sort((a,b)=>b.h-a.h||b.w-a.w);const W=512;let x=0,y=0,row=0;for(const f of faces){if(x+f.w>W){x=0;y+=row+1;row=0}f.x=x;f.y=y;x+=f.w+1;row=Math.max(row,f.h)}const H=y+row<=256?256:512;if(y+row>512)throw'atlas';
const r2=v=>Math.round(v*1000)/1000;
const joints=['C',...['P','U','F','T','S','G'].flatMap(k=>['R'+k,'L'+k])],bones=joints.map(n=>({name:n,pivot:[0,0,0]}));
for(const q of B){const uv={};for(const f of faces)if(f.q==q)uv[f.f[0]]={uv:[f.x,f.y],uv_size:[r2(q.h[f.f[3]]*4),r2(q.h[f.f[5]]*4)]};
 bones.push({name:'b'+q.id,parent:q.bone,pivot:q.c,cubes:[{origin:q.c.map((c,i)=>r2(c-q.h[i])),size:q.h.map(h=>r2(h*2)),uv}]})}
fs.mkdirSync(path.join(root,'geo/ironman'),{recursive:true});
fs.writeFileSync(path.join(root,'geo/ironman/endo_sym_buster.geo.json'),JSON.stringify({format_version:'1.12.0','minecraft:geometry':[{description:{identifier:'geometry.endo_sym_buster',texture_width:W,texture_height:H,visible_bounds_width:8,visible_bounds_height:8,visible_bounds_offset:[0,2,0]},bones}]},null,1));
function png(file,px){const raw=Buffer.alloc((W*4+1)*H);for(let j=0;j<H;j++)Buffer.from(px.buffer,j*W*4,W*4).copy(raw,j*(W*4+1)+1);const crcT=[];for(let n=0;n<256;n++){let c=n;for(let k=0;k<8;k++)c=c&1?0xedb88320^c>>>1:c>>>1;crcT[n]=c>>>0}
 const ch=(t,d)=>{const o=Buffer.alloc(d.length+12);o.writeUInt32BE(d.length,0);o.write(t,4,'latin1');d.copy(o,8);let c=~0;for(let i=4;i<d.length+8;i++)c=crcT[(c^o[i])&255]^c>>>8;o.writeUInt32BE(~c>>>0,d.length+8);return o};
 const ih=Buffer.alloc(13);ih.writeUInt32BE(W,0);ih.writeUInt32BE(H,4);ih[8]=8;ih[9]=6;fs.writeFileSync(file,Buffer.concat([Buffer.from([137,80,78,71,13,10,26,10]),ch('IHDR',ih),ch('IDAT',zlib.deflateSync(raw,{level:9})),ch('IEND',Buffer.alloc(0))]));return fs.statSync(file).size}
const dir=path.join(root,'textures/entity/ironman/endo_sym_buster');fs.mkdirSync(dir,{recursive:true});
// body (k 1), its lights, two pictures of running metal, and two in between (they show one after the other while a box swells)
for(const [name,k,t] of [['body',1,0],['lights',1,0],['wet_0',0,1],['wet_1',0,1.35],['mix_0',.35,1.6],['mix_1',.7,1.8]]){const px=new Uint8Array(W*H*4);
 for(const {q,f,w,h,x,y} of faces)for(let j=0;j<h;j++)for(let i=0;i<w;i++){const l=[0,0,0],[,ax,sg,ua,us,va,vs]=f;l[ax]=sg*q.h[ax];l[ua]=us*Math.min(q.h[ua]-.01,-q.h[ua]+(i+.5)/2);l[va]=vs*Math.min(q.h[va]-.01,-q.h[va]+(j+.5)/2);
  const p=l.map((v,n)=>v+q.c[n]),c=paint(q,ax,sg,l,k,p);if(!c||name=='lights'&&c[3]<.5)continue;let o=c;if(k<1){const m=hash(q.id,1,1)>.5?chrome(p,t):goo(p,t);o=[0,1,2].map(n=>Math.round(lp(m[n],c[n],k)/6)*6)}
  const a=((y+j)*W+x+i)*4;for(let n=0;n<3;n++)px[a+n]=Math.max(0,Math.min(255,Math.round(o[n])));px[a+3]=255}
 console.log(name,png(path.join(dir,name+'.png'),px))}
console.log('boxes',B.length,'atlas',W,H,'used',y+row);
console.log('T0='+B.map(q=>q.t0+'').join(', '));console.log('POP='+B.filter(q=>q.pop).map(q=>q.id));console.log('FLAT='+B.filter(q=>q.kind=='disc'||q.kind=='strip').map(q=>q.id));
