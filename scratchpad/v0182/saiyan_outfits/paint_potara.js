// v0.18.2 Potara Earring: the icon (16x16) and the worn layer (64x32: two earrings hanging below the ears, nothing else).
//   node scratchpad/v0182/saiyan_outfits/paint_potara.js
const path=require('path'),fs=require('fs');const PNG=require('../../pnglib.js');
const T=path.resolve(__dirname,'..','..','..','src/main/resources/assets/projecthero/textures');
const hex=h=>[parseInt(h.slice(1,3),16),parseInt(h.slice(3,5),16),parseInt(h.slice(5,7),16),255];
const C={K:hex('#4A3208'),Y:hex('#F7D23E'),y:hex('#C9971C'),L:hex('#FFF2A0'),G:hex('#3FCF6A'),g:hex('#1E8A44'),W:hex('#D8FFE4')};
const icon=[
'................',
'.....KKKK.......',
'....KyLLyK......',
'...KyK..KyK.....',
'...KYK..KYK.....',
'...KyK..KYK.....',
'....KyYYyK......',
'.....KYYK.......',
'......KYK.......',
'.....KgGGK......',
'....KgWGGgK.....',
'....KgGGGgK.....',
'....KggGggK.....',
'.....KgggK......',
'......KKK.......',
'................'];
const write=(f,w,h,set)=>{const d=Buffer.alloc(w*h*4);set((x,y,c)=>{const i=(y*w+x)*4;d[i]=c[0];d[i+1]=c[1];d[i+2]=c[2];d[i+3]=255;});fs.mkdirSync(path.dirname(f),{recursive:true});PNG.write(f,w,h,d);console.log('wrote',f);};
write(path.join(T,'item/potara_earring.png'),16,16,set=>icon.forEach((row,y)=>{if(row.length!==16)throw new Error('row '+y);[...row].forEach((ch,x)=>{if(ch!=='.')set(x,y,C[ch]);});}));
// head right side face = (0,8) 8x8, left side face = (16,8): a gold ring with a green bead, low and middle (by the ear)
write(path.join(T,'models/armor/potara_layer_1.png'),64,32,set=>{for(const fx of [0,16]){set(fx+4,8+5,C.Y);set(fx+4,8+6,C.G);set(fx+4,8+7,C.g);}});
write(path.join(T,'models/armor/potara_layer_2.png'),64,32,()=>{});
