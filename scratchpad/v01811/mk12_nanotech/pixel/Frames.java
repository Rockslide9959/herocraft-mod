import com.projecthero.mod.client.ironman.nano.NanoPixels;
import java.awt.image.BufferedImage;import java.io.File;import javax.imageio.ImageIO;
public class Frames{static int[] rd(String f)throws Exception{BufferedImage i=ImageIO.read(new File(f));int[] o=new int[4096];for(int k=0;k<4096;k++)o[k]=i.getRGB(k%64,k/64);return o;}
static void wr(String f,int[] p)throws Exception{BufferedImage i=new BufferedImage(64,64,2);i.setRGB(0,0,64,64,p,0,64);ImageIO.write(i,"png",new File(f));}
// res dir, skin, slim, out dir, up|down, times...
public static void main(String[] a)throws Exception{boolean slim=a[2].equals("slim"),up=a[4].equals("up");String t=a[0]+"/textures/";NanoPixels n=new NanoPixels(rd(t+"entity/ironman_nano/nano_bones"+(slim?"_slim":"")+".png"),rd(t+"entity/ironman_nano/nano_under"+(slim?"_slim":"")+".png"),slim),w=slim?new NanoPixels(rd(t+"entity/ironman_nano/nano_bones.png"),rd(t+"entity/ironman_nano/nano_under.png"),false):n;
int[] s=rd(a[1]),m=rd(t+"armor/mark_12.png"),g=rd(t+"armor/mark_12_glowmask.png"),o=new int[4096],l=new int[4096];boolean[] sh={true,true,true,true,true,true};
for(int k=5;k<a.length;k++){double q=Double.parseDouble(a[k]);n.skin(q,up,s,sh,o);wr(a[3]+"/"+a[4]+"_"+a[k]+"_skin.png",o);w.suit(q,up,m,g,o,l);wr(a[3]+"/"+a[4]+"_"+a[k]+"_suit.png",o);wr(a[3]+"/"+a[4]+"_"+a[k]+"_glow.png",l);}}}
