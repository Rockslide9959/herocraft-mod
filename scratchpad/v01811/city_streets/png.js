// tiny PNG canvas for the asset scripts
const zlib=require('zlib'),fs=require('fs'),path=require('path');
const T=[];for(let n=0;n<256;n++){let c=n;for(let k=0;k<8;k++)c=c&1?0xedb88320^(c>>>1):c>>>1;T[n]=c>>>0}
const crc=b=>{let c=~0>>>0;for(const x of b)c=T[(c^x)&255]^(c>>>8);return(~c)>>>0};
class Img{constructor(w,h){this.w=w;this.h=h;this.d=Buffer.alloc(w*h*4);this.seed=7}
rnd(){this.seed=(this.seed*1103515245+12345)&0x7fffffff;return this.seed/0x7fffffff}
px(x,y,c){x|=0;y|=0;if(x<0||y<0||x>=this.w||y>=this.h)return;const i=(y*this.w+x)*4;this.d[i]=c[0];this.d[i+1]=c[1];this.d[i+2]=c[2];this.d[i+3]=c.length>3?c[3]:255}
rect(x,y,w,h,c,noise=0){for(let j=0;j<h;j++)for(let i=0;i<w;i++){const n=noise?(this.rnd()-.5)*2*noise:0;this.px(x+i,y+j,[...c.slice(0,3).map(v=>Math.max(0,Math.min(255,v+n))),c.length>3?c[3]:255])}return this}
shade(x,y,w,h,k){for(let j=0;j<h;j++)for(let i=0;i<w;i++){const q=((y+j)*this.w+x+i)*4;for(let e=0;e<3;e++)this.d[q+e]=Math.max(0,Math.min(255,this.d[q+e]*k))}return this}
save(f){const raw=Buffer.alloc((this.w*4+1)*this.h);for(let y=0;y<this.h;y++)this.d.copy(raw,y*(this.w*4+1)+1,y*this.w*4,(y+1)*this.w*4);
const ch=(t,b)=>{const o=Buffer.alloc(12+b.length);o.writeUInt32BE(b.length,0);o.write(t,4);b.copy(o,8);o.writeUInt32BE(crc(o.subarray(4,8+b.length)),8+b.length);return o};
const h=Buffer.alloc(13);h.writeUInt32BE(this.w,0);h.writeUInt32BE(this.h,4);h[8]=8;h[9]=6;fs.mkdirSync(path.dirname(f),{recursive:true});
fs.writeFileSync(f,Buffer.concat([Buffer.from([137,80,78,71,13,10,26,10]),ch('IHDR',h),ch('IDAT',zlib.deflateSync(raw,{level:9})),ch('IEND',Buffer.alloc(0))]))}}
module.exports=Img;
