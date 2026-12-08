// node crop.js <film> <first> <every> <x y w h as shares> [cols rows]: a close-up sheet -> build/crop.png
const {execFileSync:x}=require('child_process');const [f,a,e,X,Y,W,H,c='4',r='3']=process.argv.slice(2);
x('C:/Users/ethan/AppData/Local/CapCut/Apps/9.5.0.4050/ffmpeg.exe',['-y','-loglevel','error','-start_number',a,'-i',`run/saiyanfilm_out/film_${f}/screenshots/f%04d.png`,'-vf',`select='not(mod(n\,${e}))',crop=iw*${W}:ih*${H}:iw*${X}:ih*${Y},scale=480:-2,tile=${c}x${r}:padding=3`,'-frames:v','1',`build/crop_${f}.png`]);
