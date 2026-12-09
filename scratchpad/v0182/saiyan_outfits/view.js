// scale up a 64x64 skin for viewing
const PNG=require('../../pnglib.js');const [,,i,o]=process.argv;const s=PNG.read(i);const k=8,W=s.W*k,H=s.H*k,d=Buffer.alloc(W*H*4);
for(let y=0;y<H;y++)for(let x=0;x<W;x++){const j=((y/k|0)*s.W+(x/k|0))*4,q=(y*W+x)*4;const a=s.px[j+3];const chk=((x>>3)+(y>>3))&1?200:160;for(let c=0;c<3;c++)d[q+c]=a?s.px[j+c]:chk;d[q+3]=255;if(x%64==0||y%64==0){d[q]=255;d[q+1]=0;d[q+2]=255}}
PNG.write(o,W,H,d);
