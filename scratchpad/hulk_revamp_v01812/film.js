// harness output -> one MP4 + a 16-picture sheet per clip, one at a time: node film.js <harness out dir> <dest dir> [regex of clips]
const fs=require('fs'),path=require('path'),{execFileSync:X}=require('child_process');const FF=path.join(process.env.LOCALAPPDATA,'CapCut/Apps/9.5.0.4050/ffmpeg.exe');const [,,src,out,re]=process.argv;fs.mkdirSync(out,{recursive:true});
for(const d of fs.readdirSync(src)){const s=path.join(src,d,'screenshots');if((re&&!d.match(re))||!fs.existsSync(path.join(s,'f0003.png')))continue;const n=fs.readdirSync(s).filter(f=>/^f\d{4}\.png$/.test(f)).length,q=path.join(s,'f%04d.png');
 const pick=[...new Set(Array.from({length:16},(_,i)=>Math.round(i*(n-1)/15)))].map(i=>`eq(n\\,${i})`).join('+');
 X(FF,['-y','-v','error','-threads','2','-framerate','20','-i',q,'-c:v','h264_mf','-b:v','4M','-pix_fmt','yuv420p','-threads','2',path.join(out,d+'.mp4')]);
 X(FF,['-y','-v','error','-threads','2','-i',q,'-vf',`select='${pick}',scale=480:-2,tile=4x4:padding=4`,'-frames:v','1','-fps_mode','vfr',path.join(out,d+'_sheet.png')]);console.log(d,n)}
