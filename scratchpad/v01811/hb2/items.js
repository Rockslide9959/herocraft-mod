// item models + the blueprint icon (badge 15) of the Hulkbuster V2; the armour icons come from im_suit_icons.js --only hulkbuster_2
const k=require('../../pngkit.js'),fs=require('fs');const R='src/main/resources/assets/projecthero/',T=R+'textures/item/';
const D={'1':['010','110','010','010','111'],'5':['111','100','110','001','110']};
const model=n=>fs.writeFileSync(R+'models/item/'+n+'.json',JSON.stringify({parent:'minecraft:item/generated',textures:{layer0:'projecthero:item/'+n}},null,2)+'\n');
const {w,h,px}=k.decode(T+'mark_9_blueprint.png');const num='15',tw=num.length*4-1,x0=w-tw,y0=h-5;
const set=(x,y,c)=>{if(x<0||y<0||x>=w||y>=h)return;const i=(y*w+x)*4;px[i]=c[0];px[i+1]=c[1];px[i+2]=c[2];px[i+3]=255;};
for(let y=y0-1;y<h;y++)for(let x=x0-1;x<w;x++)set(x,y,[20,24,34]);
[...num].forEach((c,n)=>D[c].forEach((row,y)=>[...row].forEach((b,x)=>{if(b==='1')set(x0+n*4+x,y0+y,[159,232,255]);})));
fs.writeFileSync(T+'hulkbuster_2_blueprint.png',k.encode(w,h,px));model('hulkbuster_2_blueprint');
for(const p of ['helmet','chestplate','leggings','boots'])model('iron_man_hulkbuster_2_'+p);
