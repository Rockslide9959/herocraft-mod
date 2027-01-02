// v0.18.12: harness frames -> MP4 (phone sized) + 16-frame sheet + poster.  node scratchpad/v01812/sentry_mind_films.js <out> <dest> [clip...]
const fs=require('fs'),path=require('path'),{promisify}=require('util'),run=promisify(require('child_process').execFile),FF='C:/Users/ethan/AppData/Local/Medal/recorder-2643.3040.1/ffmpeg7.exe';
const [,,src,out,...only]=process.argv;fs.mkdirSync(out,{recursive:true});
const clips=fs.readdirSync(src).filter(d=>fs.existsSync(path.join(src,d,'screenshots','f0003.png'))&&(!only.length||only.includes(d)));
async function one(d){const dir=path.join(src,d,'screenshots'),seq=path.join(dir,'f%04d.png'),n=fs.readdirSync(dir).length,o=path.join(out,d);
 const pick=[...new Set(Array.from({length:16},(_,i)=>Math.min(n-1,Math.round((i+.5)*n/16))))].map(i=>`eq(n\\,${i})`).join('+');
 await Promise.all([run(FF,['-y','-v','error','-framerate','20','-i',seq,'-c:v','h264_mf','-b:v','1600k','-pix_fmt','yuv420p','-movflags','+faststart',o+'.mp4']),
 run(FF,['-y','-v','error','-i',seq,'-vf',`select='${pick}',scale=480:-2,tile=4x4:padding=4`,'-frames:v','1','-fps_mode','vfr',o+'_sheet.jpg']),
 run(FF,['-y','-v','error','-i',path.join(dir,'f'+String(Math.floor(n*.55)).padStart(4,'0')+'.png'),'-frames:v','1',o+'.jpg'])]);console.log(d,n,fs.statSync(o+'.mp4').size>>10,'KB');}
Promise.all([0,1,2].map(async()=>{while(clips.length)await one(clips.shift());}));
