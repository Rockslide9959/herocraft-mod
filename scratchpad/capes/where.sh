#!/bin/bash
# which squares of the drawn sheet get hidden in the open-air test, and what the wearer was doing
D=build/clothtest; rm -rf $D/wh; mkdir -p $D/wh/src $D/wh/out
node -e '
const fs=require("fs");let s=fs.readFileSync("src/gametest/java/com/projecthero/mod/gametest/ClothCapeGameTests.java","utf8");
s=s.replace("private static void clear(Wearer w, String when, float[] worst) {","static java.util.Map<String,Integer> H=new java.util.TreeMap<>(); static int A,B,shown; private static void clear(Wearer w, String when, float[] worst) { A++; if (w.sim.hiddenCount>0) { B++; int fc=w.sim.fineCols; StringBuilder sb=new StringBuilder(); for (int k=0;k<w.sim.hidden.length;k++) if (w.sim.hidden[k]) { H.merge(String.format(\"r%02d\",k/fc),1,Integer::sum); H.merge(String.format(\"c%02d\",k%fc),1,Integer::sum); sb.append(k/fc+\",\"+k%fc+\" \"); } if (B%25==1&&shown++<14) System.out.println(when+EXTRA+\" stretch \"+w.sim.stretch()+\" \"+sb.substring(0,Math.min(60,sb.length()))); } if (true) return;");
s=s.replace("w.frame(yaw, lean, 1f / 60);","EXTRA=String.format(\" speed %.0f side %.0f up %.0f turn %.1f lean %.1f head %.1f punch %.1f\",speed,side,up,turn,lean,head,punch); w.frame(yaw, lean, 1f / 60);").replace("	private static final class Wearer","	static String EXTRA=\"\"; public static void main(String[] a) { new ClothCapeGameTests().capeNeverInsideHim(new GameTestHelper()); System.out.println(B+\" of \"+A+\" \"+H); }\n	private static final class Wearer").replace("g < 2","g < 1");
fs.writeFileSync("build/clothtest/wh/src/ClothCapeGameTests.java",s);'
javac -nowarn -d $D/wh/out $(find $D/stub -name '*.java') src/main/java/com/projecthero/mod/cloth/*.java $D/wh/src/*.java 2>&1 | grep error -A2; java -cp $D/wh/out com.projecthero.mod.gametest.ClothCapeGameTests
