package com.projecthero.mod.client.symbiote.suitup;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.client.fpbody.FirstPersonBody;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.phys.shapes.VoxelShape;

import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;

/**
 * v0.18.12: draws the goo of a Symbiote suit-up ({@link SymbioteSuitUpView}) on a player: the raised squares, the strands, the pool.
 * Squares facing away from the camera are left out, and far-off players get squares twice the size, which keeps several changing at once cheap.
 */
public final class SuitUpLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
	/** Steps lower than this between two squares show no gap. */
	private static final float STEP = .035f, STEP_CLOSE = .004f;
	private static ResourceLocation white;
	/** The goo tone of a step's side, per face and edge. */
	private static final int[][] SIDE = new int[6][4];
	/** Squares drawn in the last body (for measuring). */
	public static int faces;

	public SuitUpLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
		super(parent);
	}

	private static final java.util.Map<ResourceLocation, boolean[]> OVER = new java.util.HashMap<>();

	/** Which texels (64 x 64) of a player skin's outer layer are there at all: the veins lie on those, else on the skin itself. */
	private static boolean[] over(ResourceLocation skin) {
		return OVER.computeIfAbsent(skin, id -> {
			boolean[] there = new boolean[64 * 64];
			Minecraft.getInstance().getTextureManager().getTexture(id).bind();
			int w = GlStateManager._getTexLevelParameter(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_WIDTH);
			int h = GlStateManager._getTexLevelParameter(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_HEIGHT);
			if (w >= 64 && h == w) {
				try (NativeImage img = new NativeImage(w, h, false)) {
					img.downloadTexture(0, false);
					for (int i = 0; i < there.length; i++) {
						there[i] = (img.getPixelRGBA((i & 63) * w / 64, (i >> 6) * h / 64) >>> 24) > 25;
					}
				}
			}
			return there;
		});
	}

	static void clear() {
		OVER.clear();
	}

	private static ResourceLocation white() {
		if (white == null) {
			DynamicTexture t = new DynamicTexture(2, 2, false);
			t.getPixels().fillRect(0, 0, 2, 2, 0xFFFFFFFF);
			t.upload();
			white = ProjectHeroMod.id("dynamic/symbiote_suit_up/white");
			Minecraft.getInstance().getTextureManager().register(white, t);
			GooCells c = GooCells.get();
			for (int f = 0; f < 6; f++) {
				for (int e = 0; e < 4; e++) {
					float[] d = e % 2 == 0 ? c.along[f] : c.down[f], n = GooCells.NORMAL[f];
					float k = e < 2 ? -1 : 1;
					float[] w = Goo.nrm(d[0] * k + n[0] * .35f, d[1] * k + n[1] * .35f, d[2] * k + n[2] * .35f);
					SIDE[f][e] = Goo.tone(w[0], w[1], w[2]);
				}
			}
		}
		return white;
	}

	@Override
	public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p, float limbSwing, float limbSwingAmount,
			float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
		if (p.isInvisible() || p.isSpectator()) {
			return;
		}
		SymbioteSuitUpView view = SymbioteSuitUpView.of(p);
		if (view == null) {
			return;
		}
		boolean world = RenderSystem.getProjectionMatrix().m33() == 0f; // not an inventory picture or a shadow map: those look along parallel lines
		GooRig rig = view.rig;
		rig.take(getParentModel(), p.getSkin().model() == PlayerSkin.Model.SLIM);
		view.posed |= world;
		GooPen pen = new GooPen(pose, buffers.getBuffer(RenderType.armorCutoutNoCull(white())), light, view.skin.tones, world);
		pen.inside = world && FirstPersonBody.renderingSelf(p);
		Vector3f at = pen.world.transformPosition(new Vector3f(0, 16, 0));
		near = world && at.lengthSquared() < 3.5f * 3.5f;
		int step = world && view.coarse ? 2 : 1;
		boolean veins = false;
		over = view.film instanceof InsideFilm ? over(p.getSkin().texture()) : null;
		for (int part = pen.inside ? 1 : 0; part < 6; part++) {
			if (rig.shown[part]) {
				veins |= body(view, pen, part, step, false);
			}
		}
		view.film.extra(pen, rig, view.t, ground(p, partialTick, world));
		if (veins) {
			pen.out = buffers.getBuffer(RenderType.entityTranslucent(white()));
			for (int part = pen.inside ? 1 : 0; part < 6; part++) {
				if (rig.shown[part]) {
					body(view, pen, part, step, true);
				}
			}
		}
		faces = pen.faces;
	}

	private boolean[] over;
	private boolean near;
	private final Matrix4f at = new Matrix4f();
	private final Vector3f tmp = new Vector3f();
	private final float[] q = new float[12], o = new float[12], way = new float[12], low = new float[4];
	/** Steps facing away by more than this (blocks) are left out: a square's width, as it is measured at its first corner. */
	private static final float EDGE = .07f;

	/** One body part's squares ({@code veins}: only the dark ones under bare skin). @return whether there are any of those */
	private boolean body(SymbioteSuitUpView view, GooPen pen, int part, int step, boolean veins) {
		GooCells c = view.c;
		GooRig rig = view.rig;
		float[] m = rig.m[part], t = rig.t[part];
		at.set(pen.world).mul(new Matrix4f(m[0], m[3], m[6], 0, m[1], m[4], m[7], 0, m[2], m[5], m[8], 0, t[0], t[1], t[2], 1));
		float[] h = view.h, s = view.s;
		boolean any = false;
		float least = pen.inside || near ? STEP_CLOSE : STEP;
		float bare = part == 0 ? .54f : .29f;
		for (int k = c.first[part]; k < c.first[part + 1];) {
			int f = c.face[k], w = wide(part, f), high = tall(part, f);
			float[] n = GooCells.NORMAL[f];
			at.transformDirection(tmp.set(n[0], n[1], n[2])).normalize();
			float nx = tmp.x, ny = tmp.y, nz = tmp.z;
			for (int side = 0; side < 4; side++) {
				float[] e = side % 2 == 0 ? c.along[f] : c.down[f];
				float sign = side < 2 ? -1 : 1;
				at.transformDirection(tmp.set(e[0] * sign, e[1] * sign, e[2] * sign)).normalize();
				way[side * 3] = tmp.x;
				way[side * 3 + 1] = tmp.y;
				way[side * 3 + 2] = tmp.z;
			}
			for (int j = 0; j < high; j += step) {
				for (int i = 0; i < w; i += step) {
					int a = k + j * w + i;
					if (view.worn[a]) {
						continue;
					}
					int b = a + step - 1, d = a + (step - 1) * w, e = d + step - 1;
					if (h[a] <= 0) {
						if (view.v[a] > .02f) {
							any = true;
							if (veins) {
								corners(c, a, b, e, d, over != null && over[(c.shell[a] >> 8) * 64 + ((c.shell[a] & 127) >> 1)] ? bare : .05f);
								if (!pen.cull || nx * q[0] + ny * q[1] + nz * q[2] < 0) {
									emit(pen, view.colour[a] & 0xFFFFFF | (int) (Math.min(1, view.v[a]) * 255) << 24, nx, ny, nz);
								}
							}
						}
						continue;
					}
					if (veins) {
						continue;
					}
					float top = thin(pen, h[a]), turn = Goo.sm(s[a]);
					corner(c, a, 0, top);
					float facing = nx * q[0] + ny * q[1] + nz * q[2];
					boolean front = !pen.cull || facing < 0;
					if (!front && pen.inside) {
						continue; // seen from behind: its steps would hang in the air
					}
					int steps = 0;
					for (int side = 0; side < 4; side++) {
						// the squares fan out towards the edges of a box, so their steps lean by as much
						int z = (side < 2 ? a : side == 2 ? b : d) * 12 + GooCells.EDGE_A[side] * 3;
						float[] axis = side % 2 == 0 ? c.along[f] : c.down[f];
						float lean = (c.grow[z] * axis[0] + c.grow[z + 1] * axis[1] + c.grow[z + 2] * axis[2]) * (side < 2 ? -1 : 1);
						if (!pen.cull || way[side * 3] * q[0] + way[side * 3 + 1] * q[1] + way[side * 3 + 2] * q[2] - lean * facing < EDGE) {
							int next = c.nb[(side < 2 ? a : side == 2 ? b : d) * 4 + side];
							low[side] = next < 0 ? 0 : thin(pen, h[next]);
							steps |= top - low[side] > least ? 1 << side : 0;
						}
					}
					if (!front && steps == 0) {
						continue;
					}
					corner(c, b, 1, top);
					corner(c, e, 2, top);
					corner(c, d, 3, top);
					float ux = Goo.lp(pen.up.x, nx, turn), uy = Goo.lp(pen.up.y, ny, turn), uz = Goo.lp(pen.up.z, nz, turn), l = Goo.len(ux, uy, uz);
					if (l > .01f) {
						ux /= l;
						uy /= l;
						uz /= l;
					}
					if (front) {
						emit(pen, view.colour[a], ux, uy, uz);
					}
					if (steps == 0) {
						continue;
					}
					System.arraycopy(q, 0, o, 0, 12);
					for (int side = 0; side < 4; side++) {
						if ((steps & 1 << side) == 0) {
							continue;
						}
						int ca = GooCells.EDGE_A[side], cb = GooCells.EDGE_B[side], x = ca * 3, y = cb * 3;
						corner(c, ca == 0 ? a : ca == 1 ? b : ca == 2 ? e : d, ca, low[side]);
						corner(c, cb == 0 ? a : cb == 1 ? b : cb == 2 ? e : d, cb, low[side]);
						int col = pen.tones[SIDE[f][side]];
						if (s[a] > .5f) {
							col = Goo.mix(col, Goo.dark(view.skin.eye[a] ? view.colour[a] : view.skin.seen[a], .72f), Goo.sm((s[a] - .5f) * 2));
						}
						pen.vertex(o[x], o[x + 1], o[x + 2], col, ux, uy, uz);
						pen.vertex(o[y], o[y + 1], o[y + 2], col, ux, uy, uz);
						pen.vertex(q[y], q[y + 1], q[y + 2], col, ux, uy, uz);
						pen.vertex(q[x], q[x + 1], q[x + 2], col, ux, uy, uz);
						pen.faces++;
					}
				}
			}
			k += w * high;
		}
		return any;
	}

	/** From inside, swollen goo is drawn flatter: at full height it would reach past the eyes. */
	private static float thin(GooPen pen, float h) {
		return pen.inside && h > .6f ? .6f + (h - .6f) * .3f : h;
	}

	private static int wide(int p, int f) {
		float[] b = GooCells.BOX[p];
		return (int) (f == 2 || f == 4 ? b[5] : b[3]) * 2;
	}

	private static int tall(int p, int f) {
		float[] b = GooCells.BOX[p];
		return (int) (f < 2 ? b[5] : b[4]) * 2;
	}

	/** The four corners (of squares a, b, c, d: left top, right top, right bottom, left bottom) at height {@code h}, into {@link #q}. */
	private void corners(GooCells c, int a, int b, int e, int d, float h) {
		corner(c, a, 0, h);
		corner(c, b, 1, h);
		corner(c, e, 2, h);
		corner(c, d, 3, h);
	}

	private void corner(GooCells c, int k, int i, float h) {
		int z = k * 12 + i * 3;
		at.transformPosition(tmp.set(c.corner[z] + c.grow[z] * h, c.corner[z + 1] + c.grow[z + 1] * h, c.corner[z + 2] + c.grow[z + 2] * h));
		q[i * 3] = tmp.x;
		q[i * 3 + 1] = tmp.y;
		q[i * 3 + 2] = tmp.z;
	}

	private void emit(GooPen pen, int colour, float nx, float ny, float nz) {
		for (int i = 0; i < 12; i += 3) {
			pen.vertex(q[i], q[i + 1], q[i + 2], colour, nx, ny, nz);
		}
		pen.faces++;
	}

	// ------------------------------------------------------------------ the ground the pool lies on

	private static SuitUpFilm.Ground ground(AbstractClientPlayer p, float partialTick, boolean world) {
		if (!world || p.isPassenger() || p.getPose() != Pose.STANDING && p.getPose() != Pose.CROUCHING || p.getAbilities().flying) {
			return (x, z) -> Float.NaN;
		}
		float scale = p.getScale() / 16f, yaw = Mth.rotLerp(partialTick, p.yBodyRotO, p.yBodyRot) * Mth.DEG_TO_RAD;
		float sin = Mth.sin(yaw), cos = Mth.cos(yaw), crouch = p.isCrouching() ? 2f : 0f;
		double px = Mth.lerp(partialTick, p.xo, p.getX()), py = Mth.lerp(partialTick, p.yo, p.getY()), pz = Mth.lerp(partialTick, p.zo, p.getZ());
		int bx = Mth.floor(px) - 2, bz = Mth.floor(pz) - 2;
		float[] tops = new float[25];
		java.util.Arrays.fill(tops, Float.POSITIVE_INFINITY);
		return (x, z) -> {
			// the streaks reach further out than five blocks at times: they start at the edge
			int cx = Mth.floor(px + (cos * x + sin * z) * scale) - bx, cz = Mth.floor(pz + (sin * x - cos * z) * scale) - bz;
			if (cx < 0 || cz < 0 || cx > 4 || cz > 4) {
				return Float.NaN;
			}
			int i = cz * 5 + cx;
			if (tops[i] == Float.POSITIVE_INFINITY) {
				tops[i] = Float.NaN;
				BlockPos.MutableBlockPos b = new BlockPos.MutableBlockPos();
				for (int y = Mth.floor(py + .6); y >= Mth.floor(py - 1.2); y--) {
					VoxelShape shape = p.level().getBlockState(b.set(bx + cx, y, bz + cz)).getCollisionShape(p.level(), b);
					if (!shape.isEmpty()) {
						double top = y + shape.max(net.minecraft.core.Direction.Axis.Y);
						if (top <= py + .6) {
							tops[i] = (float) (top - py) / scale + crouch;
						}
						break;
					}
				}
			}
			return tops[i];
		};
	}
}
