# v0.18.3 Ball Breaker rework films: "on" hooks the harness in (then ./gradlew runClient), "off" takes it out, "films" makes the MP4s and sheets
# (real time is 20 frames a second; the films run at 10, half speed). From the checkout root.
set -e
H=src/client/java/com/projecthero/mod/client
case "$1" in
on)
	cp scratchpad/spin/BallBreakerFilmHarness.${BB_HARNESS:-v0183}.java.txt $H/BallBreakerFilmHarness.java
	cp scratchpad/spin/BallBreakerFilmMixin.v0182.java.txt $H/mixin/BallBreakerFilmMixin.java
	node -e 'const fs=require("fs");const e=(f,a,b)=>{const t=fs.readFileSync(f,"utf8");if(!t.includes("BallBreakerFilm"))fs.writeFileSync(f,t.replace(a,m=>m+b))};
e("src/main/resources/fabric.mod.json","\"com.projecthero.mod.client.ProjectHeroModClient\"",", \"com.projecthero.mod.client.BallBreakerFilmHarness\"");
e("src/client/resources/projecthero.client.mixins.json",/"client"\s*:\s*\[/,"\"BallBreakerFilmMixin\"")'
	mkdir -p run; rm -rf run/bbfilm_out; echo 1 > run/bbfilm.flag
	node scratchpad/low_graphics_options.js run/options.txt ;;
off)
	rm -f $H/BallBreakerFilmHarness.java $H/mixin/BallBreakerFilmMixin.java run/bbfilm.flag
	sed -i 's/, "com.projecthero.mod.client.BallBreakerFilmHarness"//' src/main/resources/fabric.mod.json
	sed -i 's/"BallBreakerFilmMixin"//' src/client/resources/projecthero.client.mixins.json ;;
films)
	node -e 'const fs=require("fs"),p=require("path"),{execFileSync:x}=require("child_process");
const FF="C:/Users/ethan/AppData/Local/CapCut/Apps/9.5.0.4050/ffmpeg.exe",b="run/bbfilm_out",o="docs/screenshots/v0.18.3/ball_breaker";
fs.mkdirSync(o,{recursive:true});
for(const f of fs.readdirSync(b+"/screenshots"))fs.copyFileSync(b+"/screenshots/"+f,o+"/"+f);
for(const d of fs.readdirSync(b).filter(d=>d.startsWith("film_"))){const s=b+"/"+d+"/screenshots",n=d.slice(5),fr=fs.readdirSync(s).filter(f=>f.endsWith(".png")).sort();
x("node",["scratchpad/contact_sheet.js",o+"/"+n+"_sheet.png","4","0.5",...fr.filter((_,i)=>i%Math.max(1,Math.ceil(fr.length/20))==0).slice(0,20).map(f=>s+"/"+f)]);
x(FF,["-y","-loglevel","error","-framerate","10","-i",s+"/f%04d.png","-vf","scale=960:-2","-c:v","h264_mf","-b:v","5M","-pix_fmt","yuv420p",o+"/"+n+".mp4"]);console.log(n,fr.length)}' ;;
esac
