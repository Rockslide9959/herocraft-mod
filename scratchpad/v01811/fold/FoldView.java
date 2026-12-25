// Offline viewer for the folding helmet (no game): javac + java, a few seconds. args: <suit png> <out png> <f,f,...> <view,view,...> [yaw pitch]
import com.projecthero.mod.ironman.*;
import java.awt.image.BufferedImage; import java.io.File; import javax.imageio.ImageIO;
public class FoldView {
	static final int S = 300; static float[] zb; static BufferedImage img, tex, skin; static int ox, oy; static double[] V;
	static double[] mul(double[] a, double[] b) { double[] o = new double[9]; for (int i = 0; i < 3; i++) for (int j = 0; j < 3; j++) for (int k = 0; k < 3; k++) o[i*3+j] += a[i*3+k]*b[k*3+j]; return o; }
	static double[] ry(double d) { double c = Math.cos(Math.toRadians(d)), s = Math.sin(Math.toRadians(d)); return new double[]{c,0,s,0,1,0,-s,0,c}; }
	static double[] rx(double d) { double c = Math.cos(Math.toRadians(d)), s = Math.sin(Math.toRadians(d)); return new double[]{1,0,0,0,c,-s,0,s,c}; }
	static float zoom = 16, focus = 3, fz = 0;
	static void quad(BufferedImage t, float[] p, float[] uv, float nx, float ny, float nz, float sh) {
		double[][] q = new double[4][3];
		for (int i = 0; i < 4; i++) { double x = p[i*3], y = p[i*3+1]+focus, z = p[i*3+2]-fz; for (int r = 0; r < 3; r++) q[i][r] = V[r*3]*x+V[r*3+1]*y+V[r*3+2]*z; }
		// vanilla-ish light: two lamps, from above
		double l = Math.min(1, 0.45 + 0.6*Math.max(0, (nx*0.2 - ny*1.0 - nz*0.7)/1.24) + 0.6*Math.max(0, (-nx*0.2 - ny*1.0 + nz*0.7)/1.24)) * sh;
		tri(t, q, uv, 0, 1, 2, l); tri(t, q, uv, 0, 2, 3, l);
	}
	static void tri(BufferedImage t, double[][] q, float[] uv, int a, int b, int c, double l) {
		double ax = S/2+q[a][0]*zoom, ay = S/2+q[a][1]*zoom, bx = S/2+q[b][0]*zoom, by = S/2+q[b][1]*zoom, cx = S/2+q[c][0]*zoom, cy = S/2+q[c][1]*zoom;
		double d = (bx-ax)*(cy-ay)-(cx-ax)*(by-ay); if (Math.abs(d) < 1e-9) return;
		int x0 = (int)Math.max(0, Math.min(ax, Math.min(bx, cx))), x1 = (int)Math.min(S-1, Math.ceil(Math.max(ax, Math.max(bx, cx)))), y0 = (int)Math.max(0, Math.min(ay, Math.min(by, cy))), y1 = (int)Math.min(S-1, Math.ceil(Math.max(ay, Math.max(by, cy))));
		for (int y = y0; y <= y1; y++) for (int x = x0; x <= x1; x++) {
			double px = x+.5, py = y+.5, w1 = ((px-ax)*(cy-ay)-(cx-ax)*(py-ay))/d, w2 = ((bx-ax)*(py-ay)-(px-ax)*(by-ay))/d, w0 = 1-w1-w2;
			if (w0 < -1e-9 || w1 < -1e-9 || w2 < -1e-9) continue;
			float z = (float)(w0*q[a][2]+w1*q[b][2]+w2*q[c][2]); if (z >= zb[y*S+x]) continue;
			int tx = (int)Math.floor(w0*uv[a*2]+w1*uv[b*2]+w2*uv[c*2]), ty = (int)Math.floor(w0*uv[a*2+1]+w1*uv[b*2+1]+w2*uv[c*2+1]);
			int argb = t.getRGB(Math.max(0, Math.min(63, tx)), Math.max(0, Math.min(63, ty))); if ((argb>>>24) < 26) continue;
			zb[y*S+x] = z; int r = (int)(((argb>>16)&255)*l), g = (int)(((argb>>8)&255)*l), bl = (int)((argb&255)*l);
			img.setRGB(ox+x, oy+y, r<<16|g<<8|bl);
		}
	}
	static void box(BufferedImage t, float x0, float y0, float z0, float x1, float y1, float z1, int u, int v, float inf, float[] R) {
		float w = x1-x0, h = y1-y0, d = z1-z0; x0-=inf; y0-=inf; z0-=inf; x1+=inf; y1+=inf; z1+=inf;
		f(t,R,new float[]{x0,y0,z0,x1,y0,z0,x1,y1,z0,x0,y1,z0},u+d,v+d,w,h,0,0,-1); f(t,R,new float[]{x1,y0,z1,x0,y0,z1,x0,y1,z1,x1,y1,z1},u+2*d+w,v+d,w,h,0,0,1);
		f(t,R,new float[]{x0,y0,z1,x0,y0,z0,x0,y1,z0,x0,y1,z1},u,v+d,d,h,-1,0,0); f(t,R,new float[]{x1,y0,z0,x1,y0,z1,x1,y1,z1,x1,y1,z0},u+d+w,v+d,d,h,1,0,0);
		f(t,R,new float[]{x0,y0,z1,x1,y0,z1,x1,y0,z0,x0,y0,z0},u+d,v,w,d,0,-1,0);
	}
	static void f(BufferedImage t, float[] R, float[] p, float u, float v, float w, float h, float nx, float ny, float nz) {
		float[] o = new float[12]; for (int i = 0; i < 4; i++) for (int r = 0; r < 3; r++) o[i*3+r] = R[r*3]*p[i*3]+R[r*3+1]*p[i*3+1]+R[r*3+2]*p[i*3+2];
		quad(t, o, new float[]{u,v,u+w,v,u+w,v+h,u,v+h}, R[0]*nx+R[1]*ny+R[2]*nz, R[3]*nx+R[4]*ny+R[5]*nz, R[6]*nx+R[7]*ny+R[8]*nz, 1);
	}
	public static void main(String[] a) throws Exception {
		tex = ImageIO.read(new File(a[0])); skin = new BufferedImage(64, 64, 2);
		for (int y = 0; y < 16; y++) for (int x = 0; x < 64; x++) { boolean hat = x >= 32; int c = y < 8 ? 0x5A3A22 : (x%32 >= 8 && x%32 < 16) ? (y == 12 && (x%8 == 2 || x%8 == 5) ? 0x3050C0 : y < 10 ? 0x5A3A22 : 0xD9A47C) : (y < 13 ? 0x5A3A22 : 0xD9A47C);
			if (((x+y)&1) == 0) c = c - 0x060606; if (hat && !(y < 13 && !(x >= 40 && x < 48 && y > 9))) skin.setRGB(x, y, 0); else skin.setRGB(x, y, 0xFF000000|c); }
		String[] fs = a[2].split(","), vs = a[3].split(","); float yaw = a.length > 4 ? Float.parseFloat(a[4]) : 0, pitch = a.length > 5 ? Float.parseFloat(a[5]) : 0;
		if (a.length > 6) { zoom = Float.parseFloat(a[6]); if (zoom > 20) { focus = -2; fz = 3; } }
		System.out.println("coverage faults " + IronManHelmetFoldMesh.coverageFaults());
		img = new BufferedImage(S*fs.length, S*vs.length, 1); double[] R = mul(ry(yaw), rx(pitch)); float[] H = new float[9]; for (int i = 0; i < 9; i++) H[i] = (float)R[i];
		int[] n = {0};
		for (int j = 0; j < vs.length; j++) for (int i = 0; i < fs.length; i++) {
			ox = i*S; oy = j*S; zb = new float[S*S]; java.util.Arrays.fill(zb, 1e9f); for (int y = 0; y < S; y++) for (int x = 0; x < S; x++) img.setRGB(ox+x, oy+y, x == 0 || y == 0 ? 0 : 0x8FB0D8);
			V = switch (vs[j]) { case "front" -> ry(0); case "left" -> ry(90); case "right" -> ry(-90); case "back" -> ry(180); case "top" -> mul(rx(75), ry(180)); case "backhigh" -> mul(rx(35), ry(215)); case "q" -> mul(rx(20), ry(40)); default -> mul(rx(20), ry(130)); };
			float f = Float.parseFloat(fs[i]);
			box(tex, -4, 0, -2, 4, 12, 2, 16, 16, .05f, IronManHelmetFoldMesh.ID); box(tex, -4, 0, -2, 4, 12, 2, 16, 32, .25f, IronManHelmetFoldMesh.ID);
			box(tex, -8, 0, -2, -4, 12, 2, 40, 16, .05f, IronManHelmetFoldMesh.ID); box(tex, 4, 0, -2, 8, 12, 2, 32, 48, .05f, IronManHelmetFoldMesh.ID);
			box(skin, -4, -8, -4, 4, 0, 4, 0, 0, 0, H); if (IronManFoldingHelmet.hairFree(f)) box(skin, -4, -8, -4, 4, 0, 4, 32, 0, .5f, H);
			if (f <= IronManFoldingHelmet.STILL) { box(tex, -4, -8, -4, 4, 0, 4, 0, 0, .05f, H); box(tex, -4, -8, -4, 4, 0, 4, 32, 0, .5f, H); }
			else { n[0] = 0; IronManHelmetFoldMesh.draw(f, IronManHelmetFoldMesh.SKIN, H, new float[3], (p, uv, nx, ny, nz, sh) -> { n[0]++; quad(tex, p, uv, nx, ny, nz, sh); }); if (j == 0) System.out.println("f " + f + " quads " + n[0]); }
		}
		ImageIO.write(img, "png", new File(a[1]));
	}
}
