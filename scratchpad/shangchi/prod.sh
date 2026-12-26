#!/bin/bash
# prod.sh <finished jar> "<clip regex>" <frames dir>   from the worktree root: a real production client (official game jar, intermediary names)
# with the finished jar, Fabric API and GeckoLib, playing the film harness beside it. First-person clips only (no camera mixin).
S=C:/Users/ethan/AppData/Local/Temp/claude/s/023255828452/scratchpad; P=$S/prod; J="/c/Program Files/Eclipse Adoptium/jdk-21.0.12.8-hotspot/bin"
G=C:/Users/ethan/.gradle/caches; I=C:/Users/ethan/curseforge/minecraft/Install; MODS="C:/Users/ethan/curseforge/minecraft/Instances/herocraft test/mods"
R=$P/run; mkdir -p $P/h $P/h/m $R/mods $R/config; rm -rf $P/h/* $R/mods/* $R/saves; mkdir -p $P/h/m "$3"
# the harness: compiled against the dev names, then renamed as Loom does
printf -- '-cp\n"%s;%s"\n' "$(cat $S/cp.txt)" "$S/play/main" > $P/args.txt
"$J/javac" -proc:none -nowarn -encoding UTF-8 -d $P/h/m "@$P/args.txt" scratchpad/shangchi/harness/ShangFilmHarness.java 2>&1 | grep "error" -A2
find $P/h/m -name '*.class' | grep -v ShangFilmHarness | xargs -r rm
echo '{"schemaVersion":1,"id":"shfilm","version":"1","environment":"client","entrypoints":{"client":["com.projecthero.mod.client.ShangFilmHarness"]}}' > $P/h/m/fabric.mod.json
(cd $P/h/m && "$J/jar" cf ../dev.jar .)
F=$G/modules-2/files-2.1; asm=$(ls $F/org.ow2.asm/*/9.10.1/*/*-9.10.1.jar $F/net.fabricmc/tiny-remapper/0.14.0/*/tiny-remapper-0.14.0.jar $F/net.fabricmc/mapping-io/0.8.0/*/mapping-io-0.8.0.jar | grep -v sources | tr '\n' ';')
mapfile -t mc < <(tr ';' '\n' < $S/cp.txt | tr -d '"\r' | grep -i "minecraft-\(common\|clientOnly\)")
"$J/java" -cp "$asm" net.fabricmc.tinyremapper.Main $P/h/dev.jar $R/mods/shfilm.jar "$(ls $G/fabric-loom/1.21.1/loom.mappings*/mappings.tiny | head -1)" named intermediary "${mc[@]}" $S/play/main 2>&1 | tail -4
[ -s $R/mods/shfilm.jar ] || { echo "no harness jar"; exit 1; }
cp "$1" $R/mods/projecthero.jar; cp "$MODS"/fabric-api-*.jar "$MODS"/geckolib-*.jar $R/mods/
node scratchpad/low_graphics_options.js $R/options.txt
node -e '
const fs=require("fs"),I=process.argv[1],seen=new Set(),out=[];
for(const v of ["fabric-loader-0.19.3-1.21.1","1.21.1"]) for(const l of JSON.parse(fs.readFileSync(`${I}/versions/${v}/${v}.json`)).libraries){
 if(l.rules&&!l.rules.some(r=>r.action==="allow"&&(!r.os||r.os.name==="windows")))continue; if(/natives-windows-(arm64|x86)$/.test(l.name))continue;
 const [g,a,ver,c]=l.name.split(":"),k=g+a+(c||"");if(seen.has(k))continue;seen.add(k);
 const p=`${I}/libraries/${g.replace(/\./g,"/")}/${a}/${ver}/${a}-${ver}${c?"-"+c:""}.jar`;if(fs.existsSync(p))out.push(p);else console.error("missing",p);}
out.push(`${I}/versions/1.21.1/1.21.1.jar`);fs.writeFileSync(process.argv[2],"-cp\n\""+out.join(";")+"\"\n");' $I $P/cp.txt
printf '%s\n%s\n' "$(cygpath -m "$(cd "$3" && pwd)")" "$2" > $R/shfilm.flag
cd $R && "$J/java" -Xmx3g -Dshfilm.shipped=true "@$P/cp.txt" net.fabricmc.loader.impl.launch.knot.KnotClient --username ShangChi11 --version 1.21.1 --gameDir . --assetsDir $I/assets --assetIndex 17 --accessToken 0 --uuid 00000000000000000000000000000011 --width 854 --height 480 > $P/log.txt 2>&1
echo "exit $?"; grep -n "HARNESS\|Exception\|AbstractMethod\|NoSuch\|mixin.*rror" $P/log.txt | cut -c1-200 | head -60
