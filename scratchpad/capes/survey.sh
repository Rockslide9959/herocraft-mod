#!/bin/bash
# like tests.sh, but instead of stopping at the first leak it counts them per scene: how many frames, how deep, which part
D=build/clothtest; mkdir -p $D/dbg $D/out2
node - <<'JS'
const fs=require('fs');let s=fs.readFileSync('src/gametest/java/com/projecthero/mod/gametest/ClothCapeGameTests.java','utf8').replace(/\r\n/g,'\n');
s=s.replace('		if (d[0] > CLIP || d[1] > CLIP) {\n','		String key = when.replaceAll(" frame.*", "").replaceAll(" seed.*", " him");\n		float[] sum = SUM.computeIfAbsent(key, k -> new float[16]);\n		sum[0]++;\n		if (d[0] > CLIP) { sum[1]++; sum[3 + (int) d[2]]++; }\n		if (d[1] > CLIP) sum[2]++;\n		sum[12] = Math.max(sum[12], d[0]); sum[13] = Math.max(sum[13], d[1]); if (w.sim.hiddenCount > 0) { sum[14]++; sum[15] = Math.max(sum[15], w.sim.hiddenCount); }\n		if (false) {\n');
s=s.replace('	private static void clear(','	public static final java.util.Map<String, float[]> SUM = java.util.Collections.synchronizedMap(new java.util.TreeMap<>());\n	private static void clear(');
fs.writeFileSync('build/clothtest/dbg/ClothCapeGameTests.java',s);
fs.writeFileSync('build/clothtest/dbg/Survey.java',`import com.projecthero.mod.gametest.*;
public class Survey { public static void main(String[] a) throws Exception { var h = new net.minecraft.gametest.framework.GameTestHelper(); var t = new ClothCapeGameTests();
 Thread x = new Thread(() -> t.capeNeverInsideHim(h)), y = new Thread(() -> t.capeNeverInsideBlocks(h)); long s = System.nanoTime(); x.start(); y.start(); x.join(); y.join();
 ClothCapeGameTests.SUM.forEach((k, v) -> { StringBuilder p = new StringBuilder(); for (int i = 0; i < 9; i++) p.append((int) v[3 + i]).append(' ');
 System.out.printf("%-22s frames %d  in him %d (worst %.3f; torso head armR armL legR legL.. %s)  in others %d (worst %.3f)  hidden in %d (most %d)%n", k, (int) v[0], (int) v[1], v[12], p, (int) v[2], v[13], (int) v[14], (int) v[15]); });
 System.out.println((System.nanoTime() - s) / 1000000 + " ms"); } }`);
JS
javac -nowarn -d $D/out2 $(find $D/stub -name '*.java') src/main/java/com/projecthero/mod/cloth/*.java $D/dbg/*.java 2>&1 | grep error -A3
timeout 100 java -cp $D/out2 Survey 2>&1 | head -40
