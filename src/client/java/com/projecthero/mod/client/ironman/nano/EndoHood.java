package com.projecthero.mod.client.ironman.nano;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.client.fpbody.CullingBufferSource;
import com.projecthero.mod.client.ironman.IronManAssemblyClient;
import com.projecthero.mod.client.ironman.endosym.EndoTint;
import com.projecthero.mod.ironman.SuitCloak;
import com.projecthero.mod.ironman.endosym.EndoSymSuit;
import com.projecthero.mod.ironman.item.IronManArmorItem;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;

/**
 * v0.18.11 Mk XVIII: the helmet with H. The living metal draws back from the face into an open hood ({@link EndoFlow#hood}) and flows shut again. One box
 * round the head with a picture for each step of the fold, painted once and shared by every wearer; the worn helmet is left out meanwhile
 * ({@code IronManFoldingHelmetClient.bone}).
 */
final class EndoHood extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
	private static final int STEPS = com.projecthero.mod.ironman.IronManFoldingHelmet.FOLD_TICKS;
	/** Just over the wearer's own hair and hat (they stand off by half a pixel). */
	private static final double OUT = .56;
	private static final ResourceLocation WHITE = ProjectHeroMod.id("textures/entity/mutation/white.png");
	private static final DynamicTexture[] SEEN = new DynamicTexture[STEPS + 1], LIT = new DynamicTexture[STEPS + 1];
	/** Small tendrils at the edges while it moves. */
	private static final EndoFlow.Whip[] WHIPS = new EndoFlow.Whip[12];

	static {
		for (int i = 0; i < WHIPS.length; i++) {
			int s = i % 2 == 0 ? 1 : -1;
			WHIPS[i] = new EndoFlow.Whip(NanoRig.HEAD, s * 4.2, 25 + i * .55, -3 + i % 4 * 1.7, new double[] { s, .3, -.6 }, new double[] { -s * .5, .8, -.9 }, 0, 0,
					2.4 + NanoRig.hash(i, 3, 1, 1) * 3, 3.6, .16, i, i % 5 == 0);
		}
	}

	private final double[][] line = new double[9][3];

	EndoHood(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
		super(parent);
	}

	static void forget() {
		for (int i = 0; i <= STEPS; i++) {
			if (SEEN[i] != null) {
				Minecraft.getInstance().getTextureManager().release(id("seen", i));
				Minecraft.getInstance().getTextureManager().release(id("lit", i));
				SEEN[i] = LIT[i] = null;
			}
		}
	}

	private static ResourceLocation id(String kind, int i) {
		return ProjectHeroMod.id("endo_sym/hood_" + kind + "_" + i);
	}

	@Override
	public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p, float limbSwing, float limbSwingAmount, float partial, float age, float headYaw,
			float headPitch) {
		if (buffers instanceof CullingBufferSource || p.isInvisible() || p.isSpectator() || SuitCloak.hides(p)
				|| !(p.getItemBySlot(EquipmentSlot.HEAD).getItem() instanceof IronManArmorItem helm) || !EndoSymSuit.SUIT.equals(helm.armorSetId())
				|| NanoView.hidesArmour(p) || EndoTint.big(p)) {
			return;
		}
		float f = IronManAssemblyClient.lift(p, partial);
		if (f <= 0f) {
			return;
		}
		int n = Math.max(0, Math.min(STEPS, Math.round(f * STEPS)));
		if (SEEN[n] == null && !paint(n)) {
			return;
		}
		pose.pushPose();
		getParentModel().head.translateAndRotate(pose);
		int over = LivingEntityRenderer.getOverlayCoords(p, 0f);
		box(buffers.getBuffer(RenderType.entityCutoutNoCull(id("seen", n))), pose.last(), light, over, -1);
		int lamps = EndoTint.lights(p, partial);
		box(buffers.getBuffer(RenderType.entityCutoutNoCull(id("lit", n))), pose.last(), 0xF000F0, over, lamps);
		box(buffers.getBuffer(com.projecthero.mod.client.symbiote.SymbioteFxTypes.glowBothSides(id("lit", n))), pose.last(), 0xF000F0, over, EndoTint.mix(0xFF000000, lamps, .34f));
		double g = Math.sin(Math.PI * f);
		if (f < 1f && g > .1) {
			VertexConsumer to = buffers.getBuffer(RenderType.entityCutoutNoCull(WHITE));
			for (EndoFlow.Whip w : WHIPS) {
				tendril(to, pose.last(), w, g, (p.tickCount + partial) / 20.0, light, over);
			}
		}
		pose.popPose();
	}

	/** The head's box, cut out of the picture (laid out as a skin's head is, two to a pixel). */
	private static void box(VertexConsumer to, PoseStack.Pose pose, int light, int over, int colour) {
		NanoRig.Part p = NanoRig.PARTS[NanoRig.HEAD];
		for (int f = 0; f < 6; f++) {
			float nx = f == NanoRig.R ? -1 : f == NanoRig.L ? 1 : 0, ny = f == NanoRig.T ? -1 : f == NanoRig.D ? 1 : 0, nz = f == NanoRig.F ? -1 : f == NanoRig.B ? 1 : 0;
			for (int i = 0; i < 4; i++) {
				int u = i == 1 || i == 2 ? 8 : 0, v = i >= 2 ? 8 : 0;
				double[] at = NanoRig.pos(p, f, u, v, OUT);
				to.addVertex(pose, (float) -at[0] / 16f, (float) (24 - at[1]) / 16f, (float) at[2] / 16f).setColor(colour).setUv((p.texU(f, false) + u) / 32f, (p.texV(f, false) + v) / 16f)
						.setOverlay(over).setLight(light).setNormal(pose, nx, ny, nz);
			}
		}
	}

	private void tendril(VertexConsumer to, PoseStack.Pose pose, EndoFlow.Whip w, double g, double s, int light, int over) {
		int steps = line.length - 1;
		double[] a = EndoFlow.bend(w, g, s, steps, line);
		for (int i = 0; i < steps; i++) {
			int grey = w.dark() ? 0xFF22252C : 0xFFBAC6D6 + 0x0A0A09 * (i % 3);
			for (int n = 0; n < 4; n++) {
				corner(to, pose, a, w, i, n, steps, grey, light, over);
				corner(to, pose, a, w, i, n + 1, steps, grey, light, over);
				corner(to, pose, a, w, i + 1, n + 1, steps, grey, light, over);
				corner(to, pose, a, w, i + 1, n, steps, grey, light, over);
			}
		}
	}

	private void corner(VertexConsumer to, PoseStack.Pose pose, double[] a, EndoFlow.Whip w, int i, int n, int steps, int colour, int light, int over) {
		double r = w.wide() * (1 - .8 * i / steps), u = n % 4 == 0 ? r : n % 4 == 2 ? -r : 0, v = n % 4 == 1 ? r : n % 4 == 3 ? -r : 0;
		to.addVertex(pose, (float) -(line[i][0] + a[0] * u + a[3] * v) / 16f, (float) (24 - (line[i][1] + a[1] * u + a[4] * v)) / 16f, (float) (line[i][2] + a[2] * u + a[5] * v) / 16f)
				.setColor(colour).setUv(.5f, .5f).setOverlay(over).setLight(light).setNormal(pose, 0f, -1f, 0f);
	}

	/** Step {@code n} of the fold: 0 shut, the last one an open hood. */
	private static boolean paint(int n) {
		NanoLook look = NanoLook.of(EndoSymSuit.SUIT);
		NanoView.Picture suit = NanoView.pixels(look.texture), glow = NanoView.pixels(look.glow);
		if (suit == null || glow == null) {
			return false;
		}
		EndoFlow.net();
		DynamicTexture seen = new DynamicTexture(64, 32, true), lit = new DynamicTexture(64, 32, true);
		NativeImage a = seen.getPixels(), b = lit.getPixels();
		double shut = 1 - n / (double) STEPS, whole = NanoRig.sm((shut - .6) / .35), s = 2 + n * .045;
		for (NanoRig.Cell c : NanoRig.CELLS) {
			if (c.part != NanoRig.HEAD) {
				continue;
			}
			NanoRig.Part p = NanoRig.PARTS[c.part];
			int x = p.texU(c.f, false) * 2 + c.iu, y = p.texV(c.f, false) * 2 + c.iv, i = c.iu >> 1, j = c.iv >> 1;
			int over = suit.small[(p.texV(c.f, true) + j) * 64 + p.texU(c.f, true) + i];
			boolean outer = over >>> 24 > 128;
			int own = 0xFF000000 | NanoBody.abgr(outer ? over : suit.small[(p.texV(c.f, false) + j) * 64 + p.texU(c.f, false) + i]);
			int light = glow.small[(p.texV(c.f, outer) + j) * 64 + p.texU(c.f, outer) + i], glowing = light >>> 24 >= 100 ? 0xFF000000 | NanoBody.abgr(light) : 0;
			if (EndoFlow.hood[c.id]) {
				int h = EndoFlow.hoodPaint(c.f, c.u, c.v);
				a.setPixelRGBA(x, y, 0xFF000000 | EndoFlow.mix(h & 255, own >> 16 & 255, whole) << 16 | EndoFlow.mix(h >> 8 & 255, own >> 8 & 255, whole) << 8 | EndoFlow.mix(h >> 16 & 255, own & 255, whole));
				if (h >>> 24 != 0 && whole < .9) {
					int k = (int) (255 * (1 - whole));
					b.setPixelRGBA(x, y, 0xFF000000 | k << 16 | k << 8 | k);
				} else if (glowing != 0 && whole > .5) {
					b.setPixelRGBA(x, y, glowing);
				}
				continue;
			}
			double age = (shut * 2.1 - EndoFlow.helm[c.id]) * .65;
			if (age > 0) {
				a.setPixelRGBA(x, y, EndoFlow.wet(c.id, age + .24, own, s));
				if (glowing != 0 && age > .5) {
					b.setPixelRGBA(x, y, glowing);
				}
			}
		}
		seen.upload();
		lit.upload();
		Minecraft.getInstance().getTextureManager().register(id("seen", n), seen);
		Minecraft.getInstance().getTextureManager().register(id("lit", n), lit);
		SEEN[n] = seen;
		LIT[n] = lit;
		return true;
	}
}
