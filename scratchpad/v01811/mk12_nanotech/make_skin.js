// node make_skin.js <steve.png> <out.png> : the wearer of the preview: Steve in a grey hoodie worn open, hair and sleeves on the outer layer
const P=require('../../pnglib.js');const[,,i,o]=process.argv;const s=P.read(i),W=64,px=Buffer.alloc(64*64*4);const src=s.px||s.data||s.rgba;
src.copy?src.copy(px):Buffer.from(src).copy(px);
const set=(x,y,c)=>{const k=(y*W+x)*4;px[k]=c[0];px[k+1]=c[1];px[k+2]=c[2];px[k+3]=255;},get=(x,y)=>{const k=(y*W+x)*4;return[px[k],px[k+1],px[k+2]];};
const n=(x,y)=>((x*7+y*13+x*y*3)%5-2)*3,G=(x,y,b=0)=>{const v=150+n(x,y)+b;return[v,v+3,v+9];};
for(let y=20;y<32;y++)for(let x=16;x<40;x++){const c=get(x,y);if(c[1]>100&&c[2]>100)set(x,y,[214+n(x,y),212+n(x,y),206+n(x,y)]);} // white tee
for(let y=36;y<48;y++)for(let x=16;x<40;x++){const f=x-20;if(f>=2&&f<=5&&y<48)continue;if(y>=47)set(x,y,G(x,y,-34));else set(x,y,G(x,y,(f===1||f===6)?-26:0));}
for(let y=32;y<36;y++)for(let x=20;x<28;x++)set(x,y,G(x,y,10));
for(const[u,v]of[[40,32],[48,48]]){for(let y=v+4;y<v+13;y++)for(let x=u;x<u+16;x++)set(x,y,G(x,y,y>=v+12?-34:0));for(let y=v;y<v+4;y++)for(let x=u+4;x<u+8;x++)set(x,y,G(x,y,8));}
for(let y=0;y<8;y++)for(let x=8;x<16;x++)set(x+32,y,get(x,y)); // hair stands off the head
for(let x=0;x<32;x++)for(let y=8;y<16;y++){const c=get(x,y);if(c[0]<62&&c[1]<48&&!(x>=8&&x<16&&y>10))set(x+32,y,c);}
P.write(o,64,64,px);
