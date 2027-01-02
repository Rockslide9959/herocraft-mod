// node scratchpad/v01812/cut.js <frames folder> <out name without ending> [fps 60] [sheet step] : MP4 + frame sheet from f0000.png...
const cp=require('child_process'),fs=require('fs'),path=require('path'),P=require(path.resolve('docs/screenshots/v0.18.12/symbiote_suitup_preview/scripts/pix.js'));
let [dir,out,fps='60',st]=process.argv.slice(2);if(fs.existsSync(path.join(dir,'screenshots')))dir=path.join(dir,'screenshots');const run=a=>cp.execFileSync(P.FF,['-v','error','-y','-threads','2',...a],{stdio:'inherit'});
const n=fs.readdirSync(dir).filter(f=>/^f\d+\.png$/.test(f)).length,step=+st||Math.max(1,Math.floor(n/24));
if(fps!='0')run(['-framerate',fps,'-i',path.join(dir,'f%04d.png'),'-vf','pad=ceil(iw/2)*2:ceil(ih/2)*2,format=yuv420p','-c:v','libx264','-crf','19','-movflags','+faststart',out+'.mp4']);
run(['-i',path.join(dir,'f%04d.png'),'-vf',`select=not(mod(n\\,${step})),crop=iw*${process.env.CROP||.5}:ih,scale=300:-1,tile=6x${Math.ceil(Math.ceil(n/step)/6)}`,'-frames:v','1','-q:v','3',out+'_sheet.jpg']);
console.log(n,'frames');
