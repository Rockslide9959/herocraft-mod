#!/bin/bash
# pair.sh <finished jar> <NEW out dir>   from the worktree root (compiled once, so build/classes is there): two production clients (official game
# jar, intermediary names; ) with the finished jar, Fabric API and GeckoLib. Needs P = a scratch folder. No Gradle.
# Test games always start through quiet_game.sh: one at a time, low priority, 6 threads (QUIET_THREADS=0 for speed measurements).
[ -n "$GAME_SLOT_HELD" ] || exec bash "C:/Users/ethan/AppData/Local/Claude-Data/claude_pzs8sxrjxfjjc/side-session-notes/local_75161d48-6694-404b-8196-b8911ecb7997/quiet_game.sh" city-generator bash "$0" "$@"
J="/c/Program Files/Eclipse Adoptium/jdk-21.0.12.8-hotspot/bin"; W="$(pwd -W)"; O="$2"
G=C:/Users/ethan/.gradle/caches; I=C:/Users/ethan/curseforge/minecraft/Install; MODS="C:/Users/ethan/curseforge/minecraft/Instances/herocraft test/mods"
mkdir -p "$O" $P/h/m $P/pilot/mods $P/watcher/mods; rm -rf $P/h/m/* $P/pilot/saves $P/pilot/mods/* $P/watcher/mods/*
DEV="$(sed -n 2p build/loom-cache/argFiles/runClient | sed 's/" "/ /g; s/"//g')"
sed 1d scratchpad/v01811/bigcity/CityPairHarness.java.txt | sed '1,/^package/{/^\/\//d}' > $P/h/CityPairHarness.java
printf -- '-cp\n"%s"\n' "$(echo "$DEV" | tr '\\' '/')" > $P/args.txt
"$J/javac" -proc:none -nowarn -encoding UTF-8 -d $P/h/m "@$P/args.txt" $P/h/CityPairHarness.java 2>&1 | grep "error" -A3
find $P/h/m -name '*.class' | grep -v CityPairHarness | xargs -r rm
echo '{"schemaVersion":1,"id":"suitpair","version":"1","environment":"client","entrypoints":{"client":["com.projecthero.mod.city.big.CityPairHarness"]}}' > $P/h/m/fabric.mod.json
(cd $P/h/m && "$J/jar" cf ../dev.jar .)
F=$G/modules-2/files-2.1; asm=$(ls $F/org.ow2.asm/*/9.10.1/*/*-9.10.1.jar $F/net.fabricmc/tiny-remapper/0.14.0/*/tiny-remapper-0.14.0.jar $F/net.fabricmc/mapping-io/0.8.0/*/mapping-io-0.8.0.jar | grep -v sources | tr '\n' ';')
mapfile -t cp < <(echo "$DEV" | tr '\\' '/' | tr ';' '\n' | grep -i "minecraft-\(common\|clientOnly\)\|build/classes/java/main\|fabric-\(lifecycle\|entity\|loader\|message\|networking\)")
"$J/java" -cp "$asm" net.fabricmc.tinyremapper.Main $P/h/dev.jar $P/h/suitpair.jar "$(ls $G/fabric-loom/1.21.1/loom.mappings*/mappings.tiny | head -1)" named intermediary "${cp[@]}" 2>&1 | tail -4
[ -s $P/h/suitpair.jar ] || { echo "no harness jar"; exit 1; }
node -e '
const fs=require("fs"),I=process.argv[1],seen=new Set(),out=[];
for(const v of ["fabric-loader-0.19.3-1.21.1","1.21.1"]) for(const l of JSON.parse(fs.readFileSync(`${I}/versions/${v}/${v}.json`)).libraries){
 if(l.rules&&!l.rules.some(r=>r.action==="allow"&&(!r.os||r.os.name==="windows")))continue; if(/natives-windows-(arm64|x86)$/.test(l.name))continue;
 const [g,a,ver,c]=l.name.split(":"),k=g+a+(c||"");if(seen.has(k))continue;seen.add(k);
 const p=`${I}/libraries/${g.replace(/\./g,"/")}/${a}/${ver}/${a}-${ver}${c?"-"+c:""}.jar`;if(fs.existsSync(p))out.push(p);else console.error("missing",p);}
out.push(`${I}/versions/1.21.1/1.21.1.jar`);fs.writeFileSync(process.argv[2],"-cp\n\""+out.join(";")+"\"\n");' $I $P/cp.txt
go(){ r=$1; id=$2; name=$3; shift 3; R=$P/$r
 cp "$JAR" $R/mods/projecthero.jar; cp $P/h/suitpair.jar "$MODS"/fabric-api-*.jar "$MODS"/geckolib-*.jar $R/mods/
 [ -f $R/options.txt ] || cp run/options.txt $R/options.txt; node scratchpad/low_graphics_options.js $R/options.txt
 (cd $R && "$J/java" -Xmx3g -Dsuitpair=$r "-Dsuitpair.out=$O" "-Dsuitpair.mode=${MODE:-fight}" "-Dsuitpair.stop=${STOP:-25}" "@$P/cp.txt" net.fabricmc.loader.impl.launch.knot.KnotClient --username $name --version 1.21.1 --gameDir . --assetsDir $I/assets --assetIndex 17 --accessToken 0 --uuid 0000000000000000000000000000002$id --width 854 --height 480 "$@") > "$O/$r.log" 2>&1; }
JAR="$1"
go pilot 1 Pilot & A=$!
until grep -q "open=" "$O/pilot.log" 2>/dev/null || ! kill -0 $A 2>/dev/null; do sleep 1; done
[ "$MODE" = stop ] || go watcher 2 Watcher --quickPlayMultiplayer 127.0.0.1:25641 &
wait; grep -ah "HARNESS\|Exception\|AbstractMethod\|NoSuch" "$O/pilot.log" "$O/watcher.log" | sed 's/.*HARNESS\]//' | cut -c1-330 | head -150; rm -rf $P/pilot/saves
