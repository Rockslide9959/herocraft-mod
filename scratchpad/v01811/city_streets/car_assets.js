// node scratchpad/v01811/city_streets/car_assets.js : the cars' texture (256 x 256, 16 px a block; body panels are pale and tinted in the game)
const Img=require('./png.js'),fs=require('fs'),path=require('path');
const A='src/main/resources/assets/projecthero/',D='src/main/resources/data/projecthero/';
const m=new Img(256,256);
// 0,0 body panel 80x16 (tinted): soft light from above, a crease and seams
m.rect(0,0,80,16,[236,238,240],3);for(let y=0;y<16;y++)m.shade(0,y,80,1,1.03-y*.012);m.shade(0,5,80,1,.9).shade(0,6,80,1,1.08);
// 0,18 body top 80x40 (tinted)
m.rect(0,18,80,40,[244,246,247],3);
// 0,60 door panel 32x16 (tinted) with a handle and seams
m.rect(0,60,32,16,[236,238,240],3);for(let y=0;y<16;y++)m.shade(0,60+y,32,1,1.03-y*.012);m.shade(0,60,1,16,.6).shade(31,60,1,16,.6).shade(0,65,32,1,.9).shade(0,66,32,1,1.08);
// 34,60 cargo side 48x24 (tinted), ribbed
m.rect(34,60,48,24,[236,238,240],3);for(let x=34;x<82;x+=8)m.shade(x,60,1,24,.86);
// 84,0 dark plastic 40x16 ; 84,18 chrome 40x6 ; 84,26 floor 40x32
m.rect(84,0,40,16,[42,44,49],4).rect(84,18,40,6,[196,202,210],5).shade(84,22,40,2,.75).rect(84,26,40,32,[56,57,62],6);
// 84,60 seat 16x16 ; 102,60 dash 24x8 ; 102,70 steering wheel 8x8
m.rect(84,60,16,16,[74,60,50],5).shade(84,64,16,1,.8).shade(84,70,16,1,.8).rect(102,60,24,8,[48,49,54],4).rect(104,62,5,3,[90,200,220]).rect(114,62,8,2,[250,160,60]);
m.rect(102,70,8,8,[30,31,34],3);
// 128,0 grille 24x8 ; 128,10 plate 12x4 ; 142,10 yellow checker 24x4
m.rect(128,0,24,8,[24,25,28]);for(let y=1;y<8;y+=2)m.rect(129,y,22,1,[126,131,140]);
m.rect(128,10,12,4,[240,241,236]).rect(130,11,2,2,[40,60,120]).rect(133,11,2,2,[40,60,120]).rect(136,11,2,2,[40,60,120]);
for(let x=0;x<48;x++)for(let y=0;y<4;y++)m.px(142+x,10+y,((x>>1)+(y>>1))&1?[20,20,22]:[246,246,240]);
// lights: 128,18 head 8x6 ; 138,18 tail 8x6 ; 148,18 indicator 4x6 ; 154,18 blue 8x6 ; 164,18 red 8x6 ; 174,18 taxi sign 16x6
m.rect(128,18,8,6,[255,251,228]).rect(129,19,6,4,[255,255,255]).rect(138,18,8,6,[214,32,28]).rect(139,19,3,2,[255,120,110]).rect(148,18,4,6,[246,150,36]);
m.rect(154,18,8,6,[60,120,255]).rect(155,19,6,3,[150,200,255]).rect(164,18,8,6,[255,54,46]).rect(165,19,6,3,[255,170,160]);
m.rect(174,18,20,6,[250,214,60]);
// 128,28 wheel 16x16 face ; 146,28 tyre 16x16
for(let y=0;y<16;y++)for(let x=0;x<16;x++){const r=Math.hypot(x-7.5,y-7.5),a=Math.atan2(y-7.5,x-7.5);if(r<8)m.px(128+x,28+y,r>5.6?[30,30,33]:r>4.8?[90,94,100]:r<1.6?[210,214,220]:Math.cos(a*5)>.1?[182,187,194]:[70,73,79])}
m.rect(146,28,16,16,[33,33,36],5);for(let y=0;y<16;y+=3)m.shade(146,28+y,16,1,.7);
// 164,28 wood bed 32x16 ; 128,48 racing stripe/white 16x16 ; 146,48 black 16x16 ; 164,48 police door 32x16
m.rect(164,28,32,16,[124,92,58],7);for(let y=28;y<44;y+=4)m.shade(164,y,32,1,.7);
m.rect(128,48,16,16,[244,245,246],2).rect(146,48,16,16,[34,36,42],3);
m.rect(164,48,32,16,[242,244,246],2).shade(164,48,1,16,.6).shade(195,48,1,16,.6).rect(164,57,32,2,[40,84,190]);
for(const [x,y] of [[179,50],[178,51],[179,51],[180,51],[177,52],[178,52],[179,52],[180,52],[181,52],[178,53],[179,53],[180,53],[178,54],[180,54]])m.px(x,y,[216,172,48]);
// glass 0,88 48x20 ; cracked glass 50,88 48x20
for(const ox of[0,50]){m.rect(ox,88,48,20,[44,62,78,120]);for(let i=0;i<14;i++)m.rect(ox+6+i,88+16-i,5,1,[190,220,236,130]).rect(ox+30+i,88+16-i,2,1,[190,220,236,120])}
for(let k=0;k<9;k++){let x=74,y=97,a=k*.7;for(let i=0;i<22;i++){x+=Math.cos(a);y+=Math.sin(a)*.8;a+=(m.rnd()-.5)*.5;if(x>50&&x<98&&y>88&&y<108)m.px(x,y,[236,244,250,220])}}
// 100,88 rust and soot 48x20, laid over a wreck
for(let y=0;y<20;y++)for(let x=0;x<48;x++){const n=m.rnd();if(n<.55)m.px(100+x,88+y,n<.2?[26,24,24,235]:n<.4?[70,48,34,210]:[40,38,38,160])}
m.save(A+'textures/entity/city/city_car.png');
const f=D+'damage_type/city_car.json';fs.writeFileSync(f,JSON.stringify({message_id:'projecthero.city_car',scaling:'never',exhaustion:0.1},null,2)+'\n');
