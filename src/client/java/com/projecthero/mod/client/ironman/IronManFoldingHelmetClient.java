package com.projecthero.mod.client.ironman;

import java.util.HashSet;
import java.util.Set;

import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.ironman.IronManFoldingHelmet;
import com.projecthero.mod.ironman.IronManHelmetFoldMesh;
import com.projecthero.mod.ironman.IronManSuitUpSounds;
import com.projecthero.mod.ironman.endosym.EndoSymSuit;
import com.projecthero.mod.ironman.item.IronManArmorItem;

import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;

import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.util.RenderUtil;

/**
 * v0.18.11 (user: "the entire helmet folds back to the behind of the players head"): draws the helmet of a Mk X to XV while it is not
 * shut ({@link IronManFoldingHelmet} the timetable, {@link IronManHelmetFoldMesh} the shape). The fold is the wearer's faceplate lift
 * ({@link IronManAssemblyClient#lift}), only slower; shut, nothing here draws and the helmet is the model's own. It wears whatever
 * texture the piece does that frame (battle damage, a suit-up's reveal), and the glow pass leaves it dark.
 */
public final class IronManFoldingHelmetClient {
	private IronManFoldingHelmetClient() {
	}

	/** Who wore a folding helmet last tick: one that arrives already open (mid suit-up, or a player walking into view) is packed at once. */
	private static final Set<Integer> WORN = new HashSet<>();

	public static void initialize() {
		HudRenderCallback.EVENT.register(IronManFoldingHelmetClient::view);
	}

	static void clear() {
		WORN.clear();
	}

	public static boolean wears(Player p) {
		return p.getItemBySlot(EquipmentSlot.HEAD).getItem() instanceof IronManArmorItem helm && IronManFoldingHelmet.folds(helm.armorSetId());
	}

	/** The wearer's fold: 0 shut (or no such helmet) .. 1 packed. */
	public static float fold(Player p, float partial) {
		return wears(p) ? IronManAssemblyClient.lift(p, partial) : 0f;
	}

	private static float partial() {
		return Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
	}

	/** Is this helmet the kind that bares the whole head, and is it far enough off for the hair to show? */
	public static boolean hairFree(Player p) {
		return living(p) ? fold(p, partial()) > 0f : IronManFoldingHelmet.hairFree(fold(p, partial()));
	}

	/** v0.18.11 the Mk XVIII: nothing folds, its metal draws back into an open hood ({@code nano.EndoHood}). */
	private static boolean living(Player p) {
		return p.getItemBySlot(EquipmentSlot.HEAD).getItem() instanceof IronManArmorItem helm && EndoSymSuit.SUIT.equals(helm.armorSetId());
	}

	/** The helmet's display is up: from the moment it has sealed until H lets it go. */
	public static boolean sealed(Player p) {
		return !wears(p) || IronManAssemblyClient.lift(p, 1f) <= 0f;
	}

	/** Every client tick, once a player: one step of {@code f}, with the sounds of the beats it passes. */
	static float step(Player p, float f, boolean open) {
		if (!wears(p)) {
			return open ? 1f : 0f;
		}
		if (open && f <= 0f && !WORN.contains(p.getId())) {
			return 1f;
		}
		float to = IronManFoldingHelmet.step(f, open);
		if (to != f && (p == Minecraft.getInstance().player || !com.projecthero.mod.ironman.SuitCloak.hides(p))) { // a cloaked one folds unheard
			sounds(p, f, to);
		}
		return to;
	}

	/** After the step: remembers who has one on. */
	static void seen(Player p) {
		if (wears(p)) {
			WORN.add(p.getId());
		} else {
			WORN.remove(p.getId());
		}
	}

	private static void sounds(Player p, float f, float to) {
		if (living(p)) {
			if (to > f) {
				at(p, f, to, 0f, IronManSuitUpSounds.NANO_CRAWL_B, 0.6f, false);
				at(p, f, to, 0.55f, IronManSuitUpSounds.NANO_SPREAD_REV, 0.35f, false);
			} else {
				at(p, to, f, 0.99f, IronManSuitUpSounds.NANO_CRAWL_B, 0.6f, false);
				at(p, to, f, 0.25f, IronManSuitUpSounds.LOCK, 0.3f, false);
			}
			return;
		}
		boolean big = p.getScale() > 1.5f || "mark_8".equals(((IronManArmorItem) p.getItemBySlot(EquipmentSlot.HEAD).getItem()).armorSetId());
		if (to > f) {
			at(p, f, to, 0f, IronManSuitUpSounds.UNLOCK, 0.55f, big);
			at(p, f, to, 0.08f, IronManSuitUpSounds.FACEPLATE_OPEN, 0.6f, big);
			at(p, f, to, 0.26f, IronManSuitUpSounds.SLIDE, 0.55f, big);
			at(p, f, to, 0.44f, IronManSuitUpSounds.SLIDE, 0.6f, big);
			at(p, f, to, 0.70f, IronManSuitUpSounds.RATCHET, 0.35f, big);
			at(p, f, to, 0.93f, IronManSuitUpSounds.LOCK, 0.6f, big);
		} else {
			at(p, to, f, 0.99f, IronManSuitUpSounds.UNLOCK, 0.55f, big);
			at(p, to, f, 0.80f, IronManSuitUpSounds.SLIDE, 0.55f, big);
			at(p, to, f, 0.55f, IronManSuitUpSounds.SLIDE, 0.6f, big);
			at(p, to, f, 0.30f, IronManSuitUpSounds.LOCK, 0.45f, big);
			at(p, to, f, 0.10f, IronManSuitUpSounds.FACEPLATE_SHUT, 0.7f, big);
		}
	}

	private static void at(Player p, float lo, float hi, float beat, SoundEvent sound, float volume, boolean big) {
		if (beat >= lo && beat < hi || beat > lo && beat == hi) {
			p.level().playLocalSound(p.getX(), p.getEyeY(), p.getZ(), sound, SoundSource.PLAYERS, volume * (big ? 1.25f : 1f), big ? 0.85f : 1f, false);
		}
	}

	// ---------------------------------------------------------------- drawing

	private static final Matrix4f HEAD = new Matrix4f(), BODY = new Matrix4f(), REL = new Matrix4f();
	private static final Vector3f P = new Vector3f(), N = new Vector3f();

	/**
	 * In the armour's head pass, for the {@code helmet} and {@code faceplate} bones. {@code pose}: the armour's head bone's own frame.
	 * True: nothing more to draw for this bone. The eyes' fading comes back through {@link #glowTint}.
	 */
	public static boolean bone(PoseStack pose, GeoBone bone, GeoBone body, Player p, String setId, float partial, VertexConsumer buffer, int light,
			int overlay, int colour) {
		if (!IronManFoldingHelmet.folds(setId)) {
			return false;
		}
		if (EndoSymSuit.SUIT.equals(setId) && com.projecthero.mod.client.ironman.nano.EndoSymBuster.on(p)) {
			return true; // the Hulkbuster Form draws its head itself, from the first moment to the last
		}
		float f = IronManAssemblyClient.lift(p, partial);
		if (f <= 0f || IronManPlates.of(p, partial) != null || com.projecthero.mod.client.ironman.hulkbuster2.HulkbusterBuildView.active(p)) {
			return false; // shut, or a suit-up is moving the helmet itself
		}
		if (EndoSymSuit.SUIT.equals(setId)) {
			return true;
		}
		if (f <= IronManFoldingHelmet.STILL) {
			return "faceplate".equals(bone.getName());
		}
		if (!"helmet".equals(bone.getName())) {
			return true;
		}
		if (IronManAssemblyClient.glowPass) {
			return true;
		}
		// both frames, from the geometry's blocks (y up, x mirrored) to the player model's pixels
		pixels(HEAD.set(pose.last().pose()));
		PoseStack b = new PoseStack();
		IronManPlates.base(b);
		RenderUtil.prepMatrixForBone(b, body);
		pixels(BODY.set(b.last().pose()));
		float bag = com.projecthero.mod.client.backpack.BackpackLayer.backClearance(p, 3.1f); // a worn backpack: the housing sits against it, over its pocket
		if (bag > 0f) {
			BODY.translate(0f, 0f, bag);
		}
		draw(HEAD, BODY, f, IronManHelmetFoldMesh.SKIN, buffer, light, overlay, colour);
		return true;
	}

	private static void pixels(Matrix4f m) {
		m.translate(0f, 1.5f, 0f).scale(-1f / 16f, -1f / 16f, 1f / 16f);
	}

	/** {@code head} and {@code body}: from the 8 px head box's pixels, and from the body's, to where they are drawn. */
	static void draw(Matrix4f head, Matrix4f body, float f, IronManHelmetFoldMesh.Fit fit, VertexConsumer buffer, int light, int overlay, int colour) {
		body.invert(REL).mul(head);
		float[] turn = { REL.m00(), REL.m10(), REL.m20(), REL.m01(), REL.m11(), REL.m21(), REL.m02(), REL.m12(), REL.m22() };
		float[] at = { REL.m30(), REL.m31(), REL.m32() };
		int a = colour >>> 24, r = colour >> 16 & 0xFF, g = colour >> 8 & 0xFF, bl = colour & 0xFF;
		IronManHelmetFoldMesh.draw(f, fit, turn, at, (p, uv, nx, ny, nz, shade) -> {
			body.transformDirection(nx, ny, nz, N).normalize();
			int c = a << 24 | (int) (r * shade) << 16 | (int) (g * shade) << 8 | (int) (bl * shade);
			for (int i = 0; i < 4; i++) {
				body.transformPosition(p[i * 3], p[i * 3 + 1], p[i * 3 + 2], P);
				buffer.addVertex(P.x, P.y, P.z, c, uv[i * 2] / 64f, uv[i * 2 + 1] / 64f, overlay, light, N.x, N.y, N.z);
			}
		});
	}

	/** The Hulkbuster I body's lights are being drawn, not its plating ({@link IronManHulkbusterRenderer#renderRecursively}). */
	static boolean bigGlow;
	/** The Hulkbuster I: a player's own skin layout, half as big again (its head box 12.24 and 13.1 px over a 12 px head). */
	private static final float BIG = 1.5f;
	private static final IronManHelmetFoldMesh.Fit BIG_FIT = new IronManHelmetFoldMesh.Fit(0.08f, 0.367f);
	private static final Matrix4f BIG_BODY = new Matrix4f();

	/** Is the pilot of a Hulkbuster I to be drawn in its open neck? */
	static boolean bares(Player p, float partial) {
		return fold(p, partial) > IronManFoldingHelmet.STILL && !com.projecthero.mod.client.ironman.hulkbuster1.WorkshopView.active(p); // its suit-up draws the pilot itself
	}

	/** The Hulkbuster I's own body ({@link IronManHulkbusterRenderer}), once a bone and pass. True: this bone is drawn (or gone). */
	static boolean big(PoseStack pose, GeoBone bone, Player p, float partial, VertexConsumer buffer, int light, int overlay, int colour) {
		boolean head = "head".equals(bone.getName());
		if (!head && !"chest".equals(bone.getName()) || !wears(p) || com.projecthero.mod.client.ironman.hulkbuster1.WorkshopView.active(p)) {
			return false;
		}
		float f = fold(p, partial);
		if (!head) { // drawn before the head that hangs off it: its frame is where the pack goes
			bigPixels(BIG_BODY.set(pose.last().pose()));
			return false;
		}
		if (f <= IronManFoldingHelmet.STILL) {
			return bigGlow && f > 0f; // the eyes are out
		}
		if (!bigGlow) {
			bigPixels(HEAD.set(pose.last().pose()));
			draw(HEAD, BIG_BODY, f, BIG_FIT, buffer, light, overlay, colour);
		}
		return true;
	}

	private static void bigPixels(Matrix4f m) {
		m.translate(0f, 36f / 16f, 0f).scale(-BIG / 16f, -BIG / 16f, BIG / 16f);
	}

	/** How big the wearer's own head is drawn: a Hulkbuster V2's pilot is not twice the size the suit is. */
	public static float headScale(Player p) {
		return p.getItemBySlot(EquipmentSlot.HEAD).getItem() instanceof IronManArmorItem helm && "hulkbuster_2".equals(helm.armorSetId())
				&& p.getScale() > 1.2f ? 1f / p.getScale() : 1f;
	}

	/** The glow pass's colour while the eyes go out (before anything moves) and come back. */
	public static int glowTint(Player p, String setId, float partial, int colour) {
		if (!IronManAssemblyClient.glowPass || !IronManFoldingHelmet.folds(setId)) {
			return colour;
		}
		float k = IronManFoldingHelmet.eyes(IronManAssemblyClient.lift(p, partial));
		return k >= 1f ? colour : colour & 0xFF000000 | (int) ((colour >> 16 & 0xFF) * k) << 16 | (int) ((colour >> 8 & 0xFF) * k) << 8 | (int) ((colour & 0xFF) * k);
	}

	// ---------------------------------------------------------------- from inside

	/** First person: the faceplate's edge goes up past the eyes, the jaw's plates out to the sides, the brow's edge up and away. */
	private static void view(GuiGraphics g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.options.hideGui || !mc.options.getCameraType().isFirstPerson() || mc.getCameraEntity() != mc.player) {
			return;
		}
		float f = fold(mc.player, delta.getGameTimeDeltaPartialTick(false));
		if (living(mc.player)) {
			melt(g, f);
			return;
		}
		if (f <= 0f || f > 0.62f) {
			return;
		}
		int w = g.guiWidth(), h = g.guiHeight();
		// the faceplate: everything above its lower edge is still behind it
		float up = Mth.clamp((IronManFoldingHelmet.faceplate(f) - 0.02f) / 0.6f, 0f, 1f);
		if (up < 1f) {
			int y = Math.round((h + 10) * (1f - up)), shade = (int) (120 * Mth.clamp(f / 0.06f, 0f, 1f));
			g.fill(0, 0, w, y - 7, shade << 24 | 0x07080B);
			edge(g, 0, y - 7, w, y);
		}
		float round = IronManFoldingHelmet.jaw(f);
		if (round < 0.5f && f > IronManFoldingHelmet.STILL) {
			int in = Math.round(w * 0.09f * IronManFoldingHelmet.unseal(f) * (1f - round * 2f)), y = Math.round(h * 0.62f);
			if (in > 1) {
				g.fill(0, y, in, h, 0xE00B0D11);
				g.fill(w - in, y, w, h, 0xE00B0D11);
				g.fill(in - 1, y, in, h, 0xFF5A606C);
				g.fill(w - in, y, w - in + 1, h, 0xFF5A606C);
				g.fill(0, y, in, y + 1, 0xFF5A606C);
				g.fill(w - in, y, w, y + 1, 0xFF5A606C);
			}
		}
		float roll = IronManFoldingHelmet.roll(f);
		if (roll < 0.35f && up >= 0.6f) {
			int y = Math.round(h * 0.07f * Mth.clamp((up - 0.6f) / 0.4f, 0f, 1f) * (1f - roll / 0.35f));
			if (y > 1) {
				g.fill(0, 0, w, y, 0xE00B0D11);
				edge(g, 0, y - 1, w, y + 2);
			}
		}
	}

	/** The living metal draws back from the middle of the view to its edges. */
	private static void melt(GuiGraphics g, float f) {
		if (f <= 0f || f >= 0.6f) {
			return;
		}
		int w = g.guiWidth(), h = g.guiHeight(), s = Math.max(6, h / 26);
		float open = f / 0.6f;
		g.drawManaged(() -> {
			for (int y = 0; y < h; y += s) {
				for (int x = 0; x < w; x += s) {
					float dx = (x + s / 2f) / w * 2 - 1, dy = (y + s / 2f) / h * 2 - 1;
					float edge = Math.max(Math.abs(dx), Math.abs(dy)) + 0.07f * Mth.sin(x * 0.11f + y * 0.07f + f * 9f) - open * 1.25f;
					if (edge > 0f) {
						int c = edge < 0.05f ? 0xF0A9B4C0 : edge < 0.12f ? 0xF05A636E : 0xF0181A20;
						g.fill(x, y, x + s, y + s, c);
					}
				}
			}
		});
	}

	private static void edge(GuiGraphics g, int x0, int y0, int x1, int y1) {
		int mid = y0 + (y1 - y0) / 2;
		g.fill(x0, y0, x1, mid, 0xFF1B1E25);
		g.fill(x0, mid, x1, y1 - 1, 0xFF3A3F4A);
		g.fill(x0, y1 - 1, x1, y1, 0xFF7A818F);
	}
}
