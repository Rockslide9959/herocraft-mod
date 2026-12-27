// v0.18.11 Battleworld: the skins of the four armies, recoloured from skins the mod already has.  node scratchpad/incursion/make_war_skins.js
const L=require('./pnglib.js'),fs=require('fs');
const T='src/main/resources/assets/projecthero/textures/entity/',O=T+'incursion/war/';fs.mkdirSync(O,{recursive:true});
const mix=(a,b,t)=>a.map((v,i)=>v+(b[i]-v)*t);
// dark, middle, light colour for a brightness
const ramp=(c,q)=>q<.5?mix(c[0],c[1],q*2):mix(c[1],c[2],q*2-1);
function make(from,to,f){const p=L.read(T+from);for(let i=0;i<p.W*p.H;i++){const a=p.px[i*4+3];if(!a)continue;const rgb=[p.px[i*4],p.px[i*4+1],p.px[i*4+2]],l=(rgb[0]*.3+rgb[1]*.59+rgb[2]*.11)/255,s=(Math.max(...rgb)-Math.min(...rgb))/255;
 const x=i%p.W,y=i/p.W|0,o=f(rgb,l,s,x,y);p.px[i*4]=Math.max(0,Math.min(255,o[0]));p.px[i*4+1]=Math.max(0,Math.min(255,o[1]));p.px[i*4+2]=Math.max(0,Math.min(255,o[2]));}
 // eyes that glow: on the face (8..15, 8..15)
 L.write(O+to+'.png',p.W,p.H,p.px);return p}
const steel=[[26,32,44],[96,112,136],[206,220,236]],black=[[14,16,22],[54,60,74],[132,142,160]],gold=[[52,34,12],[176,126,40],[255,226,130]];
const ice=[[14,34,66],[70,128,176],[210,240,255]],skin=[[30,62,96],[104,160,200],[196,232,250]],fur=[[34,28,30],[92,84,84],[190,190,196]];
const bone=[[46,40,40],[150,142,124],[236,230,206]],soul=[[18,14,32],[70,58,100],[160,150,190]];
const bright=l=>Math.min(1,l*1.35);
make('ultron/drone.png','city_0',(c,l,s)=>s>.35?[70,200,255]:ramp(steel,bright(l)));
make('ultron/drone.png','city_1',(c,l,s)=>s>.35?[255,150,60]:ramp(black,bright(l)));
make('ultron/drone.png','city_2',(c,l,s,x,y)=>s>.35?[120,230,255]:ramp(l>.62||y>=20&&y<22?gold:black,bright(l)));
make('hideout/soldier/squire.png','frost_0',(c,l,s,x,y)=>ramp(y<16&&x<32&&s>.12?skin:ice,bright(l)));
make('hideout/soldier/brute.png','frost_1',(c,l,s,x,y)=>ramp(s>.25||y<16&&x<32?skin:fur,y<16&&x<32?.35+l*.5:bright(l)));
make('hideout/soldier/knight.png','frost_2',(c,l,s,x,y)=>ramp(s>.3?gold:ice,bright(l)));
make('raid_skin/sword_skeleton.png','dead_0',(c,l)=>ramp(bone,l));
make('raid_skin/cursed_zombie.png','dead_1',(c,l)=>ramp(soul,bright(l)));
make('hideout/soldier/stalker.png','dead_2',(c,l,s,x,y)=>y>=8&&y<16&&x>=8&&x<16&&s>.4&&y>10&&y<13?[190,120,255]:ramp(s>.4?[[24,10,44],[66,32,110],[124,76,186]]:soul,bright(l)));
