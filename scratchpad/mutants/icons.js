// The X-Gene icons: a sealed ampoule with a DNA helix inside. node scratchpad/mutants/icons.js
const P=require('../pnglib.js');const T='src/main/resources/assets/projecthero/textures/item/';
function vial(name,liq,a,b,rung,cork){const px=Buffer.alloc(16*16*4);const s=(x,y,c)=>{if(x<0||y<0||x>15||y>15)return;const i=(y*16+x)*4;px[i]=c[0];px[i+1]=c[1];px[i+2]=c[2];px[i+3]=c[3]??255;};
 const O=[38,44,58],GL=[206,228,236],GD=[128,158,174];
 // cap
 for(let x=6;x<=9;x++){s(x,0,O);s(x,1,x===6?cork[0]:cork[1]);s(x,2,cork[2]);}s(5,1,O);s(10,1,O);s(5,2,O);s(10,2,O);
 // neck
 for(let x=6;x<=9;x++)s(x,3,x===6?GL:GD);s(5,3,O);s(10,3,O);
 for(let y=4;y<=14;y++){const l=y===4?4:y===14?5:3,r=15-l;s(l,y,O);s(r,y,O);for(let x=l+1;x<r;x++){const e=x===l+1?1.25:x===r-1?0.7:1;s(x,y,liq.map(v=>Math.min(255,v*e*(1-(y-9)*0.02))));}}
 for(let x=5;x<=10;x++)s(x,15,O);
 for(let y=4;y<=14;y++){const t=(y-4)*0.82,p=Math.round(7.5+2.6*Math.sin(t)),q=Math.round(7.5-2.6*Math.sin(t)),f=Math.cos(t)>0;
  if(y%2===1&&Math.abs(p-q)>2)for(let x=Math.min(p,q)+1;x<Math.max(p,q);x++)s(x,y,rung);
  s(f?q:p,y,f?b.map(v=>v*0.75):a.map(v=>v*0.75));s(f?p:q,y,f?a:b);}
 s(4,6,[255,255,255]);s(4,7,GL);s(4,8,GL);
 P.write(T+name+'.png',16,16,px);}
vial('dormant_x_gene',[62,84,70],[134,158,120],[110,120,128],[86,104,90],[[150,120,84],[124,96,64],[92,70,46]]);
vial('awakened_x_gene',[104,44,20],[255,214,82],[255,128,64],[255,240,190],[[255,226,120],[226,168,52],[160,108,26]]);
