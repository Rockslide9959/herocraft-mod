# v0.18.11 Thor head layer stills. "on" hooks the harness in (then ./gradlew runClient, stills in run/thorhead_out), "off" takes it out.
set -e
H=src/client/java/com/projecthero/mod/client
D=scratchpad/v01811/thor_head_layer
case "$1" in
on)
	cp $D/ThorHeadHarness.java.txt $H/ThorHeadHarness.java
	cp $D/ThorHeadCameraMixin.java.txt $H/mixin/ThorHeadCameraMixin.java
	cp $D/ThorHeadSkinMixin.java.txt $H/mixin/ThorHeadSkinMixin.java
	node -e 'const fs=require("fs");const e=(f,a,b)=>{const t=fs.readFileSync(f,"utf8");if(!t.includes("ThorHead"))fs.writeFileSync(f,t.replace(a,m=>m+b))};
e("src/main/resources/fabric.mod.json","\"com.projecthero.mod.client.ProjectHeroModClient\"",", \"com.projecthero.mod.client.ThorHeadHarness\"");
e("src/client/resources/projecthero.client.mixins.json",/"mixins"\s*:\s*\[/,"\"ThorHeadCameraMixin\",\"ThorHeadSkinMixin\",")'
	mkdir -p run; rm -rf run/thorhead_out; echo all > run/thorhead.flag
	node scratchpad/low_graphics_options.js run/options.txt ;;
off)
	rm -f $H/ThorHeadHarness.java $H/mixin/ThorHeadCameraMixin.java $H/mixin/ThorHeadSkinMixin.java run/thorhead.flag
	sed -i 's/, "com.projecthero.mod.client.ThorHeadHarness"//' src/main/resources/fabric.mod.json
	sed -i 's/"ThorHeadCameraMixin","ThorHeadSkinMixin",//' src/client/resources/projecthero.client.mixins.json ;;
esac
