// icons (Mk VI icon + mark number), models, crafting recipes for the Era III items. node scratchpad/im_era3/assets.js
const fs=require('fs'), k=require('../pngkit.js');
const A='src/main/resources/assets/projecthero/', T=A+'textures/item/', M=A+'models/item/', D='src/main/resources/data/projecthero/recipe/';
const SUITS={mark_11:'11'};
const G={0:'757',1:'262',2:'717',3:'717',4:'557',5:'747'};
const DIG={'1':['010','110','010','010','111'],'2':['110','001','010','100','111'],'3':['110','001','010','001','110'],'4':['101','101','111','001','001'],'5':['111','100','110','001','110']};
const enc=k.encode; 
function put(px,w,x,y,c){ if(x<0||y<0||x>=w||y>=px.length/4/w) return; const i=(y*w+x)*4; px[i]=c[0];px[i+1]=c[1];px[i+2]=c[2];px[i+3]=255; }
function badge(src,dst,num){ const {w,h,px}=k.decode(T+src+'.png'); const tw=num.length*4-1, x0=w-tw, y0=h-5;
  for(let y=-1;y<=5;y++) for(let x=-1;x<=tw;x++) put(px,w,x0+x,y0+y,[18,20,30]);
  [...num].forEach((ch,n)=>DIG[ch].forEach((r,y)=>[...r].forEach((b,x)=>{ if(b==='1') put(px,w,x0+n*4+x,y0+y,[120,232,255]); })));
  save(dst,w,h,px); }
function save(n,w,h,px){ fs.writeFileSync(T+n+'.png', enc.length>=3?enc(w,h,px):enc({w,h,px})); }
const js=(f,o)=>fs.writeFileSync(f,JSON.stringify(o,null,2)+'\n');
const model=n=>js(M+n+'.json',{parent:'minecraft:item/generated',textures:{layer0:'projecthero:item/'+n}});
for(const s in SUITS){ for(const p of ['helmet','chestplate','leggings','boots']){ badge('iron_man_mark_2_'+p,'iron_man_'+s+'_'+p,SUITS[s]); model('iron_man_'+s+'_'+p); } badge('mark_9_blueprint',s+'_blueprint',SUITS[s]); model(s+'_blueprint'); }
function grid(name,rows,pal){ const px=Buffer.alloc(16*16*4); rows.forEach((r,y)=>[...r].forEach((c,x)=>{ if(pal[c]) put(px,16,x,y,pal[c]); })); save(name,16,16,px); model(name); }
grid('arc_reactor_mk3',[
'................','.....dddddd.....','...ddgGGGGgdd...','..dgGkkkkkkGgd..','..dGkwcccckkGd..','.dgkwcWWWWcwkgd.','.dGkcWbbbbWckGd.','.dGkcWbWWbWckGd.',
'.dGkcWbWWbWckGd.','.dGkccWbbWcckGd.','.dgkwccWWccwkgd.','..dGkwccccwkGd..','..dgGkkkkkkGgd..','...ddgGGGGgdd...','.....dddddd.....','................'],
{d:[58,40,20],g:[176,122,36],G:[240,190,76],k:[34,40,56],w:[70,120,150],c:[74,196,236],W:[214,250,255],b:[128,226,255]});
grid('ai_core',[
'................','....k.k..k.k....','..kkkkkkkkkkkk..','..kssssssssssk..','.kksgggggggggkk.','..ksgppppppgsk..','.kksgpPPPPpgskk.','..ksgpPWWPpgsk..',
'..ksgpPWWPpgsk..','.kksgpPPPPpgskk.','..ksgppppppgsk..','.kksggggggggskk.','..kssssssssssk..','..kkkkkkkkkkkk..','....k.k..k.k....','................'],
{k:[40,44,58],s:[96,106,128],g:[232,184,72],p:[96,44,168],P:[172,96,246],W:[240,220,255]});
const cond={'fabric:load_conditions':[{condition:'projecthero:preview_enabled'}]};
const rec=(n,ing)=>js(D+n+'.json',{...cond,type:'minecraft:crafting_shapeless',category:'misc',ingredients:ing.map(i=>({item:i})),result:{id:'projecthero:'+n,count:1}});
const p='projecthero:',m='minecraft:';
rec('arc_reactor_mk3',[p+'advanced_arc_reactor',m+'netherite_ingot',p+'titanium_gold_plate',p+'titanium_gold_plate',p+'stark_circuit']);
rec('ai_core',[p+'suit_computer',p+'targeting_module',m+'echo_shard',m+'amethyst_shard',m+'amethyst_shard']);
// preview sheet
const names=['iron_man_mark_11_helmet','iron_man_mark_11_chestplate','iron_man_mark_11_leggings','iron_man_mark_11_boots','mark_11_blueprint','arc_reactor_mk3','ai_core'],S=8;
const W=names.length*16*S,out=Buffer.alloc(W*16*S*4,90); names.forEach((n,i)=>{const {px}=k.decode(T+n+'.png'); for(let y=0;y<16*S;y++)for(let x=0;x<16*S;x++){const a=((y/S|0)*16+(x/S|0))*4; const o=(y*W+i*16*S+x)*4; if(px[a+3]>9){px.copy(out,o,a,a+4);} out[o+3]=255;}});
fs.writeFileSync(process.argv[2], enc.length>=3?enc(W,16*S,out):enc({w:W,h:16*S,px:out}));
