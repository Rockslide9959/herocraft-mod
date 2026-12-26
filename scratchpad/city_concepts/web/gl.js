// The renderer: two shadow cascades, HDR with supersampling, sky and far land, bloom, tone mapping.
'use strict';
const COMMON = `#version 300 es
precision highp float; precision highp int; precision highp sampler2DArray; precision highp sampler2DArrayShadow;
uniform mat4 uVP; uniform mat4 uSM[2]; uniform vec3 uCam, uSun, uSunCol, uSkyTop, uSkyHor, uAmbUp, uAmbDn, uBlockCol, uFogCol; uniform float uFog, uNight, uTime, uWin, uExpo, uFlash; uniform vec4 uCut; uniform float uSiren, uMin;
float h21(vec2 p){ p=fract(p*vec2(123.34,456.21)); p+=dot(p,p+45.32); return fract(p.x*p.y);} float h31(vec3 p){ return h21(vec2(h21(p.xy),p.z*.731+.17)); }
float vn(vec2 p){ vec2 i=floor(p),f=fract(p); f=f*f*(3.-2.*f); return mix(mix(h21(i),h21(i+vec2(1,0)),f.x),mix(h21(i+vec2(0,1)),h21(i+vec2(1,1)),f.x),f.y);} `;
const VS_BLOCK = COMMON + `
layout(location=0) in vec4 a0; layout(location=1) in vec4 a1; layout(location=2) in vec4 a2;
out vec3 vP; out vec3 vN; out vec3 vUV; out vec4 vL; flat out int vTint; flat out int vKind; out vec4 vCol; flat out float vWin;
const vec3 NS[6]=vec3[6](vec3(0,-1,0),vec3(0,1,0),vec3(0,0,-1),vec3(0,0,1),vec3(-1,0,0),vec3(1,0,0));
void main(){ vP=a0.xyz/32.; int f=int(a1.z+.5); vN=NS[f&7]; if((f&8)!=0) vN=vec3(0,1,0); vWin=float((f&16)!=0); vUV=vec3(a1.xy/128.,a0.w); vL=a2; vTint=int(a1.w+.5); vKind=1; vCol=vec4(1); gl_Position=uVP*vec4(vP,1.); }`;
const VS_ENT = COMMON + `
layout(location=0) in vec4 a0; layout(location=1) in vec4 a1; layout(location=2) in vec3 a2; layout(location=3) in vec4 a3; layout(location=4) in vec4 a4;
out vec3 vP; out vec3 vN; out vec3 vUV; out vec4 vL; flat out int vTint; flat out int vKind; out vec4 vCol; flat out float vWin;
void main(){ vP=a0.xyz; vN=a2; vWin=0.; vUV=vec3(a1.xy,a0.w); vL=vec4(a3.xyz,a1.w); vTint=int(a3.w+.5); vKind=int(a1.z+.5); vCol=a4; gl_Position=uVP*vec4(vP,1.); }`;
const FS_HEAD = COMMON + `
in vec3 vP; in vec3 vN; in vec3 vUV; in vec4 vL; flat in int vTint; flat in int vKind; in vec4 vCol; flat in float vWin;
uniform sampler2DArray tBlock, tEnt;
const vec3 TINT[8]=vec3[8](vec3(1),vec3(.545,.76,.33),vec3(.42,.68,.17),vec3(.50,.655,.333),vec3(.38,.60,.38),vec3(.20,.42,.82),vec3(.8,.05,.03),vec3(.13,.5,.19));
vec4 tex(){ vec4 c; if(vKind==1) c=texture(tBlock,vUV); else if(vKind==0) c=texture(tEnt,vUV); else if(vKind==2) c=vec4(1); else { vec2 q=floor(vUV.xy*8.)/8.+.0625; float r=length(q-.5); c=vec4(1,1,1,step(r,.36+.14*h21(q*7.+vUV.z))); } vec3 t=TINT[vTint]; c.rgb*=t*t; c*=vCol; return c; }`;
const FS_DEPTH = FS_HEAD + `out vec4 o; void main(){ if(uCut.w>.5&&vP.y>uCut.y) discard; if(tex().a<.4) discard; o=vec4(1); }`;
const FS_MAIN = FS_HEAD + `
uniform sampler2DArrayShadow tSh; uniform float uClear; out vec4 o;
float shadow(vec3 p,vec3 n){ for(int c=0;c<2;c++){ vec4 q=uSM[c]*vec4(p+n*(c==0?.06:.22),1.); vec3 s=q.xyz*.5+.5; if(all(greaterThan(s.xy,vec2(.004)))&&all(lessThan(s.xy,vec2(.996)))&&s.z<1.){ float r=0.; float w=c==0?1.4:.9; for(int i=-1;i<=1;i++)for(int j=-1;j<=1;j++) r+=texture(tSh,vec4(s.xy+vec2(i,j)*w/4096.,float(c),s.z-(c==0?.0005:.0009))); return r/9.; } } return 1.; }
void main(){
 vec4 c=tex(); if(uClear<.5){ if(c.a<.4) discard; c.a=1.; } else if(c.a<.02) discard;
 vec3 n=normalize(vN); if(!gl_FrontFacing && vKind!=1) n=n; vec3 alb=c.rgb;
 if(vTint==1||vTint==2||vTint==3){ alb*=.86+.28*vn(vP.xz*.07); }
 float sky=vL.x, blk=vL.y, ao=vL.z, lit=vL.w;
 float ndl=max(dot(n,uSun),0.); float sh=ndl>0.? shadow(vP,n):0.; sh*=smoothstep(.0,.35,sky);
 vec3 amb=mix(uAmbDn,uAmbUp,n.y*.5+.5)*(.86+.14*abs(n.z)); float s2=sky*sky*(.35+.65*sky)+.012;
 float b2=blk*blk*(.25+.75*blk);
 vec3 L=amb*s2*ao + uSunCol*ndl*sh*mix(1.,ao,.35) + uBlockCol*b2*mix(1.,ao,.6) + (vec3(.012,.012,.015)+uMin)*ao;
 L+=uSiren*vec3(.55,.03,.02)*(.25+.75*max(n.y,0.))*sky;
 L+=uFlash*vec3(3.2,1.9,.8)*sky;
 vec3 col=alb*L + alb*lit*lit*vec3(3.4,2.9,2.1);
 vec3 v=normalize(vP-uCam);
 if(vWin>.5){ vec3 cell=floor((vP-n*.2)/vec3(3.,4.,3.)); float r=h31(cell+.37); float on=smoothstep(r-.02,r+.02,uWin*.62)*step(.001,uWin); vec3 w=mix(vec3(1.,.62,.26),vec3(1.,.86,.62),h31(cell+4.1)); col+=on*w*(.55+.75*h31(cell+9.7))*(.75+.25*vUV.y);
   float fr=pow(1.-abs(dot(v,n)),3.); vec3 rf=reflect(v,n); col=mix(col,mix(uSkyHor,uSkyTop,clamp(rf.y*1.6,0.,1.))*(sky*.9),(.10+.5*fr)*step(.3,sky)); if(uClear<.5&&c.a>.4) c.a=1.; }
 if(vTint==5&&vKind==1){ vec2 q=vP.xz; vec3 wn=normalize(vec3(vn(q*.9+uTime*.7)-.5+.5*(vn(q*2.3-uTime)-.5),5.5,vn(q*.9+17.-uTime*.6)-.5+.5*(vn(q*2.1+9.+uTime)-.5))); float fr=.06+.94*pow(1.-max(dot(-v,wn),0.),4.); vec3 rf=reflect(v,wn); col=mix(vec3(.02,.09,.13)*(L*.8+.02)+alb*L*.35,mix(uSkyHor,uSkyTop,clamp(rf.y*1.7,0.,1.)),fr*.8*n.y); float sp=pow(max(dot(rf,uSun),0.),260.); col+=uSunCol*sp*2.5*sh; c.a=.86+.12*fr; }
 float d=length(vP-uCam); float f=1.-exp(-pow(d*uFog,1.5)); float g=pow(max(dot(v,uSun),0.),6.); col=mix(col,uFogCol+uSunCol*g*.07,f);
 o=vec4(col,c.a);
}`;
const VS_FULL = `#version 300 es
out vec2 q; void main(){ q=vec2(float((gl_VertexID&1)<<2)-1.,float((gl_VertexID&2)<<1)-1.); gl_Position=vec4(q,1.,1.); }`;
const FS_SKY = COMMON + `in vec2 q; out vec4 o; uniform mat4 uIVP; uniform float uGround, uClouds;
void main(){ vec4 a=uIVP*vec4(q,-1.,1.),b=uIVP*vec4(q,1.,1.); vec3 d=normalize(b.xyz/b.w-a.xyz/a.w); float t=clamp(d.y,0.,1.); vec3 c=mix(uSkyHor,uSkyTop,pow(t,.55)); float s=dot(d,uSun); c+=uSunCol*(pow(max(s,0.),8.)*.05+pow(max(s,0.),90.)*.12);
 vec3 r=normalize(cross(uSun,vec3(.2,1.,.1))),u=cross(r,uSun); vec2 sq=vec2(dot(d,r),dot(d,u)); if(s>0.&&max(abs(sq.x),abs(sq.y))<mix(.045,.036,uNight)) c+=uNight>.5?vec3(1.3,1.4,1.6)*(.75+.25*step(.4,h21(floor(sq*110.)))):uSunCol*3.;
 if(uNight>.02&&d.y>0.){ vec2 e=d.xz/(1.+d.y)*150.; vec2 id=floor(e),fr=abs(fract(e)-.5); float hs=h21(id+3.3); float st=step(.988,hs)*step(max(fr.x,fr.y),.12+.16*h21(id+8.1)); c+=st*uNight*vec3(.8,.85,1.)*smoothstep(.02,.3,d.y)*(.25+1.1*h21(id+5.8)); }
 if(uClouds>.5&&d.y>.015){ float k=(215.-uCam.y)/d.y; if(k>0.){ vec2 p=uCam.xz+d.xz*k+vec2(uTime*1.6,0.); vec2 ce=floor(p/13.); float m=smoothstep(.60,.61,vn(ce*.21)*.7+vn(ce*.53)*.3); c=mix(c,mix(uSkyHor,vec3(1.)*dot(uSunCol+uAmbUp,vec3(mix(.22,.10,uNight))),.72),m*.8*exp(-k*.0011)); } }
 if(d.y<0.){ float k=(uGround-uCam.y)/d.y; vec2 p=uCam.xz+d.xz*k; float a1=vn(p*.02),a2=vn(p*.006+7.); vec3 g=mix(vec3(.105,.19,.045),vec3(.055,.125,.035),smoothstep(.45,.62,a1*.5+a2*.5)); g*=.8+.4*vn(p*.35)*exp(-k*.004)+.1; vec2 fl=floor(p/vec2(38.,30.)); if(h21(fl)>.8&&a2<.5) g=mix(g,vec3(.30,.25,.07),.45); g*=(uAmbUp+uSunCol*max(uSun.y,0.)); float f=1.-exp(-pow(k*uFog,1.5)); c=mix(g,uFogCol+uSunCol*pow(max(s,0.),6.)*.07,f); }
 o=vec4(c+uFlash*vec3(.3,.17,.06),1.); }`;
const FS_DOWN = `#version 300 es
precision highp float; in vec2 q; out vec4 o; uniform sampler2D t; uniform float uFirst; uniform vec2 uPx;
void main(){ vec2 u=q*.5+.5; vec3 c=vec3(0); for(int i=0;i<4;i++){ vec2 d=vec2(float(i&1)*2.-1.,float(i>>1)*2.-1.)*uPx; vec3 s=texture(t,u+d).rgb; if(uFirst>.5){ s=min(s,vec3(12.)); float l=max(s.r,max(s.g,s.b)); s*=smoothstep(.95,2.2,l); } c+=s*.25; } o=vec4(c,1); }`;
const FS_UP = `#version 300 es
precision highp float; in vec2 q; out vec4 o; uniform sampler2D t; uniform vec2 uPx; void main(){ vec2 u=q*.5+.5; vec3 c=texture(t,u).rgb*.25; for(int i=0;i<4;i++){ float a=float(i)*1.5708; c+=texture(t,u+vec2(cos(a),sin(a))*uPx*1.4).rgb*.125; c+=texture(t,u+vec2(cos(a+.785),sin(a+.785))*uPx*1.4).rgb*.0625; } o=vec4(c,1); }`;
const FS_OUT = `#version 300 es
precision highp float; in vec2 q; out vec4 o; uniform sampler2D t, tB, tD; uniform vec2 uPx; uniform float uExpo, uBloom, uVig, uAO, uNear, uFar, uTanY, uAsp, uFade, uSat;
float lin(vec2 u){ float z=texture(tD,u).r*2.-1.; return 2.*uNear*uFar/(uFar+uNear-z*(uFar-uNear)); }
vec3 aces(vec3 x){ return clamp((x*(2.51*x+.03))/(x*(2.43*x+.59)+.14),0.,1.); }
void main(){ vec2 u=q*.5+.5; vec3 c=vec3(0); for(int i=0;i<4;i++) c+=texture(t,u+vec2(float(i&1)-.5,float(i>>1)-.5)*uPx).rgb; c*=.25;
 if(uAO>0.){ float d=lin(u); if(d<uFar*.6){ float oc=0.; float rot=fract(52.98*fract(dot(floor(gl_FragCoord.xy),vec2(.0671,.00584))))*6.283; float R=1.6; for(int i=0;i<14;i++){ float fi=float(i)+.5; float a=rot+fi*2.4; float r=R*sqrt(fi/14.); vec2 off=vec2(cos(a),sin(a))*r/(d*uTanY)*.5; off.x/=uAsp; float s=lin(u+off), e=lin(u-off); float df=d-2./(1./s+1./e); oc+=clamp(df/r*1.3-.03,0.,1.)*smoothstep(R*2.5,R*.5,abs(d-s)); } c*=1.-uAO*min(oc/14.*2.2,.75)*smoothstep(260.,60.,d); } }
 c+=texture(tB,u).rgb*uBloom; c*=uExpo; c=aces(c*.82); float g=dot(c,vec3(.3,.59,.11)); c=mix(vec3(g),c,uSat); c=pow(c,vec3(1./2.2)); c*=1.-uVig*pow(length(q)*.72,3.); o=vec4(c*uFade,1.); }`;
class Renderer {
	constructor(w, h, ss) {
		this.w = w; this.h = h; this.ss = ss; const cv = this.cv = document.createElement('canvas'); cv.width = w; cv.height = h;
		const g = this.g = cv.getContext('webgl2', { antialias: false, preserveDrawingBuffer: true, powerPreference: 'high-performance' }); if (!g) throw new Error('no WebGL2'); if (!g.getExtension('EXT_color_buffer_float')) throw new Error('no float target'); g.getExtension('OES_texture_float_linear'); this.an = g.getExtension('EXT_texture_filter_anisotropic');
		const di = g.getExtension('WEBGL_debug_renderer_info'); LOG('GPU ' + (di ? g.getParameter(di.UNMASKED_RENDERER_WEBGL) : '?'));
		const pr = (v, f) => { const p = g.createProgram(); for (const [t, s] of [[g.VERTEX_SHADER, v], [g.FRAGMENT_SHADER, f]]) { const o = g.createShader(t); g.shaderSource(o, s); g.compileShader(o); if (!g.getShaderParameter(o, g.COMPILE_STATUS)) throw new Error(g.getShaderInfoLog(o)); g.attachShader(p, o); } g.linkProgram(p); if (!g.getProgramParameter(p, g.LINK_STATUS)) throw new Error(g.getProgramInfoLog(p)); const u = {}; for (let i = 0; i < g.getProgramParameter(p, g.ACTIVE_UNIFORMS); i++) { const n = g.getActiveUniform(p, i).name; u[n.replace('[0]', '')] = g.getUniformLocation(p, n); } return { p, u }; };
		this.pB = pr(VS_BLOCK, FS_MAIN); this.pE = pr(VS_ENT, FS_MAIN); this.dB = pr(VS_BLOCK, FS_DEPTH); this.dE = pr(VS_ENT, FS_DEPTH); this.pS = pr(VS_FULL, FS_SKY); this.pD = pr(VS_FULL, FS_DOWN); this.pU = pr(VS_FULL, FS_UP); this.pO = pr(VS_FULL, FS_OUT);
		const tex = (W, H, inf, fmt, ty, fil) => { const t = g.createTexture(); g.bindTexture(g.TEXTURE_2D, t); g.texImage2D(g.TEXTURE_2D, 0, inf, W, H, 0, fmt, ty, null); for (const [k, v] of [[g.TEXTURE_MIN_FILTER, fil], [g.TEXTURE_MAG_FILTER, fil], [g.TEXTURE_WRAP_S, g.CLAMP_TO_EDGE], [g.TEXTURE_WRAP_T, g.CLAMP_TO_EDGE]]) g.texParameteri(g.TEXTURE_2D, k, v); return t; };
		const fb = (t, d) => { const f = g.createFramebuffer(); g.bindFramebuffer(g.FRAMEBUFFER, f); if (t) g.framebufferTexture2D(g.FRAMEBUFFER, g.COLOR_ATTACHMENT0, g.TEXTURE_2D, t, 0); if (d) g.framebufferTexture2D(g.FRAMEBUFFER, g.DEPTH_ATTACHMENT, g.TEXTURE_2D, d, 0); return f; };
		const W = this.W = w * ss, H = this.H = h * ss; this.tC = tex(W, H, g.RGBA16F, g.RGBA, g.HALF_FLOAT, g.LINEAR); this.tZ = tex(W, H, g.DEPTH_COMPONENT24, g.DEPTH_COMPONENT, g.UNSIGNED_INT, g.NEAREST); this.fC = fb(this.tC, this.tZ);
		this.bl = []; let bw = w >> 1, bh = h >> 1; for (let i = 0; i < 6; i++) { const t = tex(bw, bh, g.RGBA16F, g.RGBA, g.HALF_FLOAT, g.LINEAR); this.bl.push({ t, f: fb(t), w: bw, h: bh }); bw = Math.max(1, bw >> 1); bh = Math.max(1, bh >> 1); }
		const sh = this.tSh = g.createTexture(); g.bindTexture(g.TEXTURE_2D_ARRAY, sh); g.texStorage3D(g.TEXTURE_2D_ARRAY, 1, g.DEPTH_COMPONENT24, 4096, 4096, 2); for (const [k, v] of [[g.TEXTURE_MIN_FILTER, g.LINEAR], [g.TEXTURE_MAG_FILTER, g.LINEAR], [g.TEXTURE_COMPARE_MODE, g.COMPARE_REF_TO_TEXTURE], [g.TEXTURE_COMPARE_FUNC, g.LEQUAL], [g.TEXTURE_WRAP_S, g.CLAMP_TO_EDGE], [g.TEXTURE_WRAP_T, g.CLAMP_TO_EDGE]]) g.texParameteri(g.TEXTURE_2D_ARRAY, k, v);
		this.fS = [0, 1].map(i => { const f = g.createFramebuffer(); g.bindFramebuffer(g.FRAMEBUFFER, f); g.framebufferTextureLayer(g.FRAMEBUFFER, g.DEPTH_ATTACHMENT, sh, 0, i); return f; });
		this.chunks = new Map(); this.vao0 = g.createVertexArray(); this.ent = [0, 1].map(() => this.entBuf()); this.idx = g.createBuffer(); this.idxN = 0; this.index(65536);
	}
	index(q) { if (q <= this.idxN) return; const g = this.g, a = new Uint32Array(q * 6); for (let i = 0; i < q; i++) a.set([i * 4, i * 4 + 1, i * 4 + 2, i * 4, i * 4 + 2, i * 4 + 3], i * 6); g.bindVertexArray(null); g.bindBuffer(g.ELEMENT_ARRAY_BUFFER, this.idx); g.bufferData(g.ELEMENT_ARRAY_BUFFER, a, g.STATIC_DRAW); this.idxN = q; }
	entBuf() { const g = this.g, vao = g.createVertexArray(), vbo = g.createBuffer(); g.bindVertexArray(vao); g.bindBuffer(g.ARRAY_BUFFER, vbo);[[0, 4, 0], [1, 4, 16], [2, 3, 32], [3, 4, 44], [4, 4, 60]].forEach(([l, n, o]) => { g.enableVertexAttribArray(l); g.vertexAttribPointer(l, n, g.FLOAT, false, 76, o); }); g.bindVertexArray(null); return { vao, vbo, n: 0 }; }
	async textures(images, entImages) {     // block layers at 32px, entity layers at 128px
		const g = this.g; const up = (list, S) => { const t = g.createTexture(), lv = Math.log2(S) + 1; g.bindTexture(g.TEXTURE_2D_ARRAY, t); g.texStorage3D(g.TEXTURE_2D_ARRAY, lv, g.SRGB8_ALPHA8, S, S, Math.max(1, list.length)); const c = document.createElement('canvas'); c.width = c.height = S; const x = c.getContext('2d', { willReadFrequently: true }); x.imageSmoothingEnabled = false; list.forEach((im, i) => { x.clearRect(0, 0, S, S); if (S === 32) x.drawImage(im, 0, 0, im.width, Math.min(im.height, im.width), 0, 0, S, S); else x.drawImage(im, 0, 0, S, S); const d = x.getImageData(0, 0, S, S); if (S === 32) { let r = 0, gg = 0, b = 0, n = 0; for (let k = 0; k < d.data.length; k += 4) if (d.data[k + 3] > 40) { r += d.data[k]; gg += d.data[k + 1]; b += d.data[k + 2]; n++; } if (n) for (let k = 0; k < d.data.length; k += 4) if (d.data[k + 3] <= 40) { d.data[k] = r / n; d.data[k + 1] = gg / n; d.data[k + 2] = b / n; } } g.pixelStorei(g.UNPACK_PREMULTIPLY_ALPHA_WEBGL, false); g.texSubImage3D(g.TEXTURE_2D_ARRAY, 0, 0, 0, i, S, S, 1, g.RGBA, g.UNSIGNED_BYTE, new Uint8Array(d.data.buffer)); }); g.generateMipmap(g.TEXTURE_2D_ARRAY); g.texParameteri(g.TEXTURE_2D_ARRAY, g.TEXTURE_MAG_FILTER, g.NEAREST); g.texParameteri(g.TEXTURE_2D_ARRAY, g.TEXTURE_MIN_FILTER, S === 32 ? g.LINEAR_MIPMAP_LINEAR : g.NEAREST); if (S === 32) { g.texParameteri(g.TEXTURE_2D_ARRAY, g.TEXTURE_MAX_LEVEL, 5); if (this.an) g.texParameterf(g.TEXTURE_2D_ARRAY, this.an.TEXTURE_MAX_ANISOTROPY_EXT, 8); } g.texParameteri(g.TEXTURE_2D_ARRAY, g.TEXTURE_WRAP_S, g.CLAMP_TO_EDGE); g.texParameteri(g.TEXTURE_2D_ARRAY, g.TEXTURE_WRAP_T, g.CLAMP_TO_EDGE); return t; };
		if (images) this.tB = up(images, 32); if (entImages) this.tE = up(entImages, 128);
	}
	chunk(key, x, z, yMax, bufs) {
		const g = this.g; let c = this.chunks.get(key); if (!c) { c = { x, z, p: [null, null] }; this.chunks.set(key, c); } c.y = yMax;
		bufs.forEach((b, i) => { const n = b.n / 64; if (!n) { if (c.p[i]) c.p[i].n = 0; return; } this.index(n); let p = c.p[i]; if (!p) { p = c.p[i] = { vao: g.createVertexArray(), vbo: g.createBuffer() }; g.bindVertexArray(p.vao); g.bindBuffer(g.ARRAY_BUFFER, p.vbo); g.enableVertexAttribArray(0); g.vertexAttribPointer(0, 4, g.SHORT, false, 16, 0); g.enableVertexAttribArray(1); g.vertexAttribPointer(1, 4, g.UNSIGNED_BYTE, false, 16, 8); g.enableVertexAttribArray(2); g.vertexAttribPointer(2, 4, g.UNSIGNED_BYTE, true, 16, 12); g.bindVertexArray(null); } g.bindBuffer(g.ARRAY_BUFFER, p.vbo); g.bufferData(g.ARRAY_BUFFER, b.bytes(), g.STATIC_DRAW); p.n = n; });
	}
	upload(i, f32, quads) { const g = this.g, e = this.ent[i]; e.n = quads; if (!quads) return; this.index(quads); g.bindBuffer(g.ARRAY_BUFFER, e.vbo); g.bufferData(g.ARRAY_BUFFER, f32.subarray(0, quads * 76), g.DYNAMIC_DRAW); }
	planes(m) { const r = []; for (let a = 0; a < 3; a++) for (const s of [1, -1]) r.push([m[3] + s * m[a], m[7] + s * m[4 + a], m[11] + s * m[8 + a], m[15] + s * m[12 + a]]); return r; }
	draw(layer, pl) { const g = this.g; for (const c of this.chunks.values()) { const p = c.p[layer]; if (!p || !p.n) continue; let out = false; for (const q of pl) { const X = q[0] > 0 ? c.x + 16 : c.x, Y = q[1] > 0 ? c.y + 1 : 0, Z = q[2] > 0 ? c.z + 16 : c.z; if (q[0] * X + q[1] * Y + q[2] * Z + q[3] < 0) { out = true; break; } } if (out) continue; g.bindVertexArray(p.vao); g.bindBuffer(g.ELEMENT_ARRAY_BUFFER, this.idx); g.drawElements(g.TRIANGLES, p.n * 6, g.UNSIGNED_INT, 0); } }
	drawEnt(i) { const g = this.g, e = this.ent[i]; if (!e.n) return; g.bindVertexArray(e.vao); g.bindBuffer(g.ELEMENT_ARRAY_BUFFER, this.idx); g.drawElements(g.TRIANGLES, e.n * 6, g.UNSIGNED_INT, 0); }
	/** cam {eye, at, fov, up?}, env (see envAt), focus {c:[x,y,z], r:[near, far]} for the shadows. */
	frame(cam, env, focus, o = {}) {
		const g = this.g, near = o.near || .1, far = o.far || 1600, P = o.ortho ? M4.ortho(-o.ortho * this.w / this.h, o.ortho * this.w / this.h, -o.ortho, o.ortho, near, far) : M4.persp(cam.fov, this.w / this.h, near, far), Vw = M4.look(cam.eye, cam.at, cam.up || [0, 1, 0]), VP = M4.mul(P, Vw);
		const sm = focus.r.map(r => { const s = env.sun, up = Math.abs(s[1]) > .98 ? [0, 0, 1] : [0, 1, 0], Lv = M4.look(V.add(focus.c, V.mul(s, 500)), focus.c, up), px = 2 * r / 4096; Lv[12] = Math.round(Lv[12] / px) * px; Lv[13] = Math.round(Lv[13] / px) * px; return M4.mul(M4.ortho(-r, r, -r, r, 1, 1100), Lv); });
		const common = (p, vp) => { g.useProgram(p.p); const u = p.u, s3 = (n, v) => u[n] && g.uniform3fv(u[n], v), s1 = (n, v) => u[n] !== undefined && g.uniform1f(u[n], v); g.uniformMatrix4fv(u.uVP, false, vp); if (u.uSM) { const a = new Float32Array(32); a.set(sm[0]); a.set(sm[1], 16); g.uniformMatrix4fv(u.uSM, false, a); } s3('uCam', cam.eye); s3('uSun', env.sun); s3('uSunCol', env.sunCol); s3('uSkyTop', env.skyTop); s3('uSkyHor', env.skyHor); s3('uAmbUp', env.ambUp); s3('uAmbDn', env.ambDn); s3('uBlockCol', env.block); s3('uFogCol', env.fogCol || env.skyHor); s1('uFog', o.fog !== undefined ? o.fog : env.fog); s1('uNight', env.night); s1('uWin', env.win); s1('uTime', o.time || 0); s1('uFlash', o.flash || 0); s1('uSiren', o.siren || 0); s1('uMin', o.min || 0); s1('uGround', o.ground || 29); s1('uClouds', o.clouds === false ? 0 : 1); if (u.uCut) g.uniform4f(u.uCut, 0, o.cutY || 0, 0, 0); if (u.tBlock) { g.activeTexture(g.TEXTURE0); g.bindTexture(g.TEXTURE_2D_ARRAY, this.tB); g.uniform1i(u.tBlock, 0); } if (u.tEnt) { g.activeTexture(g.TEXTURE1); g.bindTexture(g.TEXTURE_2D_ARRAY, this.tE); g.uniform1i(u.tEnt, 1); } if (u.tSh) { g.activeTexture(g.TEXTURE2); g.bindTexture(g.TEXTURE_2D_ARRAY, this.tSh); g.uniform1i(u.tSh, 2); } };
		g.activeTexture(g.TEXTURE2); g.bindTexture(g.TEXTURE_2D_ARRAY, null);
		g.enable(g.DEPTH_TEST); g.depthFunc(g.LEQUAL); g.disable(g.CULL_FACE); g.disable(g.BLEND); g.depthMask(true); g.colorMask(true, true, true, true);
		g.enable(g.POLYGON_OFFSET_FILL); g.polygonOffset(1.5, 3); g.viewport(0, 0, 4096, 4096);
		const shadowKey = o.shadowKey;
		for (let c = 0; c < 2; c++) { if (c === 1 && shadowKey !== undefined && shadowKey === this.lastKey) continue; g.bindFramebuffer(g.FRAMEBUFFER, this.fS[c]); g.clear(g.DEPTH_BUFFER_BIT); common(this.dB, sm[c]); this.draw(0, this.planes(sm[c])); common(this.dE, sm[c]); this.drawEnt(0); } this.lastKey = shadowKey;
		g.disable(g.POLYGON_OFFSET_FILL); g.bindFramebuffer(g.FRAMEBUFFER, this.fC); g.viewport(0, 0, this.W, this.H); g.clearColor(0, 0, 0, 1); g.clear(g.COLOR_BUFFER_BIT | g.DEPTH_BUFFER_BIT);
		g.disable(g.DEPTH_TEST); common(this.pS, VP); g.uniformMatrix4fv(this.pS.u.uIVP, false, M4.inv(VP)); g.bindVertexArray(this.vao0); if (!o.noSky) g.drawArrays(g.TRIANGLES, 0, 3); g.enable(g.DEPTH_TEST);
		const pl = this.planes(VP); common(this.pB, VP); g.uniform1f(this.pB.u.uClear, 0); this.draw(0, pl); common(this.pE, VP); g.uniform1f(this.pE.u.uClear, 0); this.drawEnt(0);
		g.enable(g.BLEND); g.blendFunc(g.SRC_ALPHA, g.ONE_MINUS_SRC_ALPHA); common(this.pB, VP); g.uniform1f(this.pB.u.uClear, 1); this.draw(1, pl); g.depthMask(false); common(this.pE, VP); g.uniform1f(this.pE.u.uClear, 1); this.drawEnt(1); g.depthMask(true); g.disable(g.BLEND); g.disable(g.DEPTH_TEST);
		g.bindVertexArray(this.vao0); const bind = (p, t, u = 't', n = 0) => { g.activeTexture(g.TEXTURE0 + n); g.bindTexture(g.TEXTURE_2D, t); g.uniform1i(p.u[u], n); };
		g.useProgram(this.pD.p); let src = this.tC, sw = this.W, shh = this.H; for (let i = 0; i < this.bl.length; i++) { const b = this.bl[i]; g.bindFramebuffer(g.FRAMEBUFFER, b.f); g.viewport(0, 0, b.w, b.h); bind(this.pD, src); g.uniform1f(this.pD.u.uFirst, i ? 0 : 1); g.uniform2f(this.pD.u.uPx, 1 / sw, 1 / shh); g.drawArrays(g.TRIANGLES, 0, 3); src = b.t; sw = b.w; shh = b.h; }
		g.useProgram(this.pU.p); g.enable(g.BLEND); g.blendFunc(g.ONE, g.ONE); for (let i = this.bl.length - 1; i > 0; i--) { const b = this.bl[i - 1], s = this.bl[i]; g.bindFramebuffer(g.FRAMEBUFFER, b.f); g.viewport(0, 0, b.w, b.h); bind(this.pU, s.t); g.uniform2f(this.pU.u.uPx, 1 / s.w, 1 / s.h); g.drawArrays(g.TRIANGLES, 0, 3); } g.disable(g.BLEND);
		g.bindFramebuffer(g.FRAMEBUFFER, null); g.viewport(0, 0, this.w, this.h); const p = this.pO; g.useProgram(p.p); bind(p, this.tC); bind(p, this.bl[0].t, 'tB', 1); bind(p, this.tZ, 'tD', 3); const f = (n, v) => g.uniform1f(p.u[n], v); g.uniform2f(p.u.uPx, 1 / this.W, 1 / this.H); f('uExpo', env.expo || 1); f('uBloom', env.bloom || .35); f('uVig', o.vig === undefined ? .22 : o.vig); f('uAO', o.ortho ? 0 : o.ao === undefined ? .8 : o.ao); f('uNear', near); f('uFar', far); f('uTanY', o.ortho ? 1 : Math.tan(cam.fov * Math.PI / 360)); f('uAsp', this.w / this.h); f('uFade', o.fade === undefined ? 1 : o.fade); f('uSat', env.sat || 1.12); g.drawArrays(g.TRIANGLES, 0, 3);
		this.VP = VP; g.finish();
	}
	project(p) { const m = this.VP, w = m[3] * p[0] + m[7] * p[1] + m[11] * p[2] + m[15]; return [(m[0] * p[0] + m[4] * p[1] + m[8] * p[2] + m[12]) / w * .5 * this.w + this.w / 2, this.h / 2 - (m[1] * p[0] + m[5] * p[1] + m[9] * p[2] + m[13]) / w * .5 * this.h, w]; }
}
/** Light and sky for an hour of the day (0-24). */
function envAt(h, az = .55) {
	const K = [ // hour, sun colour*strength, sky top, horizon, ambient up, ambient down, block light, night, windows, fog, expo
		[0, [.20, .27, .46], [.006, .010, .03], [.025, .035, .075], [.055, .075, .15], [.03, .035, .06], [3.2, 1.75, .72], 1, 1, 0.00083, 1.25],
		[5.2, [.20, .27, .46], [.008, .013, .038], [.05, .05, .09], [.06, .08, .16], [.03, .035, .06], [3.2, 1.75, .72], 1, .8, 0.00083, 1.25],
		[6.2, [2.2, 1.05, .42], [.10, .17, .38], [.85, .48, .30], [.26, .28, .42], [.14, .12, .12], [2.4, 1.4, .65], .1, .35, 0.00094, 1.1],
		[8, [2.9, 2.2, 1.45], [.14, .30, .68], [.62, .68, .74], [.46, .55, .74], [.24, .22, .19], [1.7, 1.05, .55], 0, .06, 0.00068, 1],
		[12, [2.9, 2.6, 2.15], [.12, .30, .76], [.55, .72, .90], [.52, .63, .84], [.28, .27, .24], [1.5, .95, .5], 0, 0, 0.00057, .95],
		[16, [3.0, 2.4, 1.65], [.13, .29, .70], [.62, .70, .80], [.48, .56, .76], [.26, .24, .20], [1.6, 1., .5], 0, .05, 0.00062, 1],
		[18, [2.7, 1.35, .55], [.13, .20, .46], [.98, .56, .30], [.32, .33, .48], [.18, .15, .14], [2.3, 1.35, .62], 0, .3, 0.00083, 1.05],
		[19, [1.2, .42, .20], [.05, .075, .22], [.55, .25, .22], [.15, .17, .30], [.08, .07, .09], [2.9, 1.6, .7], .25, .7, 0.00083, 1.2],
		[19.8, [.16, .22, .38], [.012, .02, .06], [.09, .08, .14], [.08, .10, .20], [.04, .045, .07], [3.2, 1.75, .72], .85, .95, 0.00083, 1.28],
		[21, [.20, .27, .46], [.006, .010, .03], [.028, .038, .08], [.06, .08, .16], [.03, .035, .06], [3.2, 1.75, .72], 1, 1, 0.00083, 1.25], [24, [.20, .27, .46], [.006, .010, .03], [.025, .035, .075], [.055, .075, .15], [.03, .035, .06], [3.2, 1.75, .72], 1, 1, 0.00083, 1.25]];
	h = ((h % 24) + 24) % 24; let i = 0; while (i < K.length - 2 && h > K[i + 1][0]) i++; const a = K[i], b = K[i + 1], t = clamp((h - a[0]) / (b[0] - a[0])), m = j => Array.isArray(a[j]) ? V.mix(a[j], b[j], t) : lerp(a[j], b[j], t);
	const day = h > 5.7 && h < 19.35, u = day ? (h - 5.6) / 13.9 : ((h + (h < 12 ? 24 : 0)) - 19.3) / 10.4, el = day ? Math.sin(u * Math.PI) * 1.0 + .04 : .35 + Math.sin(clamp(u) * Math.PI) * .6, an = az + (day ? (u - .5) * -2.4 : .5);
	const sun = V.norm([Math.sin(an) * Math.cos(el * .95), Math.sin(Math.max(.06, el * .95)), Math.cos(an) * Math.cos(el * .95)]);
	return { sun, sunCol: m(1), skyTop: m(2), skyHor: m(3), ambUp: m(4), ambDn: m(5), block: m(6), night: m(7), win: m(8), fog: m(9), expo: m(10), bloom: .12 + .4 * m(7), sat: 1.12 };
}
