package com.projecthero.mod.client.ironman;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.projecthero.mod.armor.ArmorVisualDefinition;
import com.projecthero.mod.armor.SuperheroArmorVisuals;
import com.projecthero.mod.client.render.StarkGantryRenderer;
import com.projecthero.mod.ironman.fabricator.IronManSuitPlatformBlockEntity;
import com.projecthero.mod.ironman.fabricator.PlatformStow;
import com.projecthero.mod.ironman.item.IronManArmorItem;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 (user): the <b>client</b> half of the Suit Platform stow ({@link PlatformStow}) -- everything drawn off the block entity's
 * synced stow age, so every viewer sees the same frame:
 * <ul>
 *   <li>two big arms rise out of the pad's front corners, each reaching to the centre of a worn piece and gripping it there;</li>
 *   <li>the piece folds on the body toward the grip: its plates (the armour model) squash in on the jaws while four plates of the
 *       piece's own texture swing shut round them into a compact folded block of that piece (the worn piece itself is hidden from
 *       the grip on -- {@link #hidesWorn} -- so the skin shows where it left);</li>
 *   <li>the arm lifts the block off (the real stack moves at that tick) and swings it over onto the rack, where the plates open
 *       again and the piece unfolds into its normal racked look.</li>
 * </ul>
 * Drawn in the platform's FACING frame (origin = the pad centre at the suit's feet, +Z = the open front), like the attache intake.
 * {@link #LIVE} holds the platforms seen stowing this frame (client only, cleared on disconnect and when they go stale).
 */
public final class PlatformStowClient {
	private static final EquipmentSlot[] SLOTS = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
	/** The stow arms are bigger than the welders (the gantry arm is ~1.9 blocks long): they have to reach the player. */
	private static final float ARM_SCALE = 0.85f;
	/** The compact folded block's edge (blocks). */
	public static final float BLOCK = 0.26f;
	private static final float RACK_SCALE = 0.62f;
	/** Pad top above the block origin (the renderer's DISPLAY_Y_OFFSET): the player's feet sit this far below the frame origin. */
	private static final double FEET = -0.2;
	/** How far in front of the body's centre line each piece's grip point sits (its front surface). */
	private static final double[] DEPTH = { 0.30, 0.17, 0.15, 0.17 };

	private static final Map<UUID, IronManSuitPlatformBlockEntity> LIVE = new HashMap<>();
	private static final Map<UUID, Long> SEEN = new HashMap<>();
	private static final Map<IronManSuitPlatformBlockEntity, ArmorStand> STANDS = new WeakHashMap<>();
	private static ResourceLocation hiddenTexture;

	private PlatformStowClient() {
	}

	public static void initialize() {
		net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register((h, c) -> clear());
	}

	public static void clear() {
		LIVE.clear();
		SEEN.clear();
		STANDS.clear();
	}

	// ---------------- who is being stowed (for the worn-armour hooks) ----------------

	/** The renderer saw {@code be} stowing this frame. */
	public static void note(IronManSuitPlatformBlockEntity be) {
		UUID who = be.stowPlayer();
		if (who != null && be.getLevel() != null) {
			LIVE.put(who, be);
			SEEN.put(who, be.getLevel().getGameTime());
		}
	}

	/** The platform stowing {@code player} right now (seen in the last few ticks), or null. */
	private static IronManSuitPlatformBlockEntity platformOf(Player player) {
		IronManSuitPlatformBlockEntity be = LIVE.get(player.getUUID());
		Long seen = SEEN.get(player.getUUID());
		if (be == null || seen == null || player.level() == null || be.isRemoved() || be.getLevel() != player.level()
				|| player.level().getGameTime() - seen > 5 || !player.getUUID().equals(be.stowPlayer())) {
			if (be != null) {
				LIVE.remove(player.getUUID());
				SEEN.remove(player.getUUID());
			}
			return null;
		}
		return be;
	}

	/** Is {@code player}'s worn {@code slot} piece being folded by the arms (so the worn copy is not drawn -- the arms' one is)? */
	public static boolean hidesWorn(Player player, EquipmentSlot slot) {
		if (LIVE.isEmpty() || slot == null) {
			return false;
		}
		int rack = rackSlot(slot);
		IronManSuitPlatformBlockEntity be = rack < 0 ? null : platformOf(player);
		if (be == null || (be.stowMask() & (1 << rack)) == 0) {
			return false;
		}
		return be.stowAge(0f) >= PlatformStow.gripAt(rack);
	}

	/** Skin-overlay region (IronManSkinOverlay HAT / JACKET / SLEEVES / trousers) whose piece the arms have taken over. */
	public static boolean bare(Player player, int region) {
		if (LIVE.isEmpty()) {
			return false;
		}
		EquipmentSlot slot = switch (region) {
			case IronManSkinOverlay.HAT -> EquipmentSlot.HEAD;
			case IronManSkinOverlay.JACKET, IronManSkinOverlay.SLEEVES -> EquipmentSlot.CHEST;
			default -> EquipmentSlot.LEGS;
		};
		return hidesWorn(player, slot);
	}

	/** A fully transparent texture, swapped in for a worn piece the arms are folding. */
	public static ResourceLocation hiddenTexture() {
		if (hiddenTexture == null) {
			NativeImage img = new NativeImage(64, 64, true);
			img.fillRect(0, 0, 64, 64, 0);
			hiddenTexture = com.projecthero.mod.ProjectHeroMod.id("dynamic/platform_stow_hidden");
			Minecraft.getInstance().getTextureManager().register(hiddenTexture, new DynamicTexture(img));
		}
		return hiddenTexture;
	}

	private static int rackSlot(EquipmentSlot slot) {
		return switch (slot) {
			case HEAD -> 0;
			case CHEST -> 1;
			case LEGS -> 2;
			case FEET -> 3;
			default -> -1;
		};
	}

	// ---------------- drawing (the platform renderer calls this in the FACING frame) ----------------

	/** Arms rise over {@link PlatformStow#ARMS_UP} and sink back over the last 10 ticks. */
	private static float armsUp(float age) {
		if (age < PlatformStow.TOTAL - 10) {
			return smooth(age / PlatformStow.ARMS_UP);
		}
		return 1f - smooth((age - (PlatformStow.TOTAL - 10)) / 9f);
	}

	private static Vec3 shoulder(int a, float age) {
		return new Vec3(a * 0.40, -0.12 + 0.42 * armsUp(age), 0.36);
	}

	private static Vec3 ready(int a, float age) {
		return new Vec3(a * 0.34, 0.78 + 0.02 * Math.sin(age * 0.25 + a), 0.62);
	}

	/** Where the arm grips piece {@code slot} on the player held in front of the pad (the front of the piece, at its centre). */
	public static Vec3 bodyGrip(int slot) {
		return new Vec3(0, FEET + IronManSuitPlatformBlockEntity.STOW_BODY_HEIGHT[slot], PlatformStow.PLAYER_DISTANCE - DEPTH[slot]);
	}

	/** Where the jaws hold piece {@code slot} when it is set on the rack (the front of the racked piece, at its height). */
	public static Vec3 rackGrip(int slot) {
		return new Vec3(0, IronManSuitPlatformBlockEntity.SLOT_HEIGHT[slot], 0.17);
	}

	/** Piece {@code slot}'s path from the body to the rack at carry progress {@code c}: an arc up and over. */
	private static Vec3 carryPath(int slot, float c) {
		float e = smooth(c);
		Vec3 from = bodyGrip(slot), to = rackGrip(slot);
		return from.lerp(to, e).add(0, 0.28 * Math.sin(Math.PI * e), 0.12 * Math.sin(Math.PI * e));
	}

	/** Arm {@code a}'s jaw tip at {@code age}. */
	public static Vec3 tipOf(IronManSuitPlatformBlockEntity be, int a, float age) {
		Vec3 sh = shoulder(a, age);
		Vec3 tucked = sh.add(-a * 0.05, 0.15, -0.05);
		Vec3 rest = tucked.lerp(ready(a, age), armsUp(age));
		Vec3 at = rest;
		for (int slot : a > 0 ? new int[] { 1, 2 } : new int[] { 0, 3 }) {
			if ((be.stowMask() & (1 << slot)) == 0 || age < PlatformStow.start(slot) || age >= PlatformStow.doneAt(slot)) {
				continue;
			}
			if (age < PlatformStow.gripAt(slot)) {
				return rest.lerp(bodyGrip(slot), smooth(PlatformStow.phase(age, PlatformStow.start(slot), PlatformStow.REACH)));
			}
			if (age < PlatformStow.takeAt(slot)) {
				float f = PlatformStow.fold(slot, age);
				return bodyGrip(slot).add(0, 0.006 * Math.sin(age * 2.3), -0.03 * Math.sin(Math.PI * f)); // braced, a small tug
			}
			if (age < PlatformStow.placeAt(slot)) {
				return carryPath(slot, PlatformStow.carry(slot, age));
			}
			float u = PlatformStow.phase(age, PlatformStow.placeAt(slot) + 3, PlatformStow.UNFOLD - 3);
			return rackGrip(slot).lerp(rest, smooth(u));
		}
		return at;
	}

	/** Draw the stow at {@code age} (pose = the FACING frame). {@code rack} is the platform's display stand. */
	public static void render(IronManSuitPlatformBlockEntity be, ArmorStand rack, float age, float partialTick, PoseStack pose,
			MultiBufferSource buffers, int light) {
		note(be);
		Level level = be.getLevel();
		if (level == null) {
			return;
		}
		var dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
		dispatcher.setRenderShadow(false);
		try {
			// the rack: only the pieces that have finished unfolding on it
			for (int i = 0; i < 4; i++) {
				ItemStack want = age >= PlatformStow.doneAt(i) ? be.getItem(i) : ItemStack.EMPTY;
				if (!ItemStack.matches(rack.getItemBySlot(SLOTS[i]), want)) {
					rack.setItemSlot(SLOTS[i], want);
				}
			}
			pose.pushPose();
			pose.scale(RACK_SCALE, RACK_SCALE, RACK_SCALE);
			dispatcher.render(rack, 0.0, 0.0, 0.0, 0.0f, partialTick, pose, buffers, light);
			pose.popPose();
			Player wearer = be.stowPlayer() == null ? null : level.getPlayerByUUID(be.stowPlayer());
			for (int slot = 0; slot < 4; slot++) {
				if ((be.stowMask() & (1 << slot)) != 0) {
					drawPiece(be, wearer, slot, age, partialTick, pose, buffers, light);
				}
			}
			float up = armsUp(age);
			if (up > 0.001f || age < PlatformStow.ARMS_UP) {
				float s = ARM_SCALE * (0.25f + 0.75f * up); // they unfold out of the pad hatch as they rise
				for (int a = -1; a <= 1; a += 2) {
					Vec3 sh = shoulder(a, age), tip = tipOf(be, a, age);
					pose.pushPose();
					pose.scale(s, s, s);
					StarkGantryRenderer.drawWeldingArm(pose, buffers, light, sh.scale(1.0 / s), tip.scale(1.0 / s), new Vec3(a * 0.9, 0.7, 0.4));
					pose.popPose();
				}
			}
		} finally {
			dispatcher.setRenderShadow(true);
		}
	}

	/** One piece in its current phase: folding on the body, carried as a block, or unfolding on the rack. */
	private static void drawPiece(IronManSuitPlatformBlockEntity be, Player wearer, int slot, float age, float partialTick,
			PoseStack pose, MultiBufferSource buffers, int light) {
		if (age < PlatformStow.gripAt(slot) || age >= PlatformStow.doneAt(slot)) {
			return; // still worn as it is / standing on the rack
		}
		boolean taken = age >= PlatformStow.takeAt(slot);
		ItemStack piece = taken ? be.getItem(slot) : wearer == null ? ItemStack.EMPTY : wearer.getItemBySlot(SLOTS[slot]);
		if (!(piece.getItem() instanceof IronManArmorItem item)) {
			return;
		}
		ResourceLocation tex = textureOf(item);
		ArmorStand stand = standFor(be, slot, piece);
		var dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
		if (!taken) {
			// on the body: the plates squash in toward the jaws; the box's plates swing shut round them
			float f = PlatformStow.fold(slot, age);
			float e = smooth(f);
			Vec3 grip = bodyGrip(slot);
			float s = 1f - (1f - BLOCK * 0.9f) * e;
			pose.pushPose();
			pose.translate(grip.x, grip.y, grip.z);
			pose.mulPose(Axis.ZP.rotationDegrees(6f * (float) Math.sin(Math.PI * f) * (slot % 2 == 0 ? 1 : -1)));
			pose.scale(s, s * (1f - 0.15f * e), s);
			pose.translate(-grip.x, -grip.y, -grip.z);
			pose.translate(0, FEET, PlatformStow.PLAYER_DISTANCE);
			pose.mulPose(Axis.YP.rotationDegrees(180f)); // the player faces the pad
			dispatcher.render(stand, 0.0, 0.0, 0.0, 0.0f, partialTick, pose, buffers, light);
			pose.popPose();
			float q = smooth((f - 0.3f) / 0.7f);
			if (q > 0.001f && tex != null) {
				drawFoldBlock(pose, buffers, light, tex, slot, grip.add(0, 0, BLOCK * 0.5), q, 0f, true);
			}
			return;
		}
		if (age < PlatformStow.placeAt(slot)) {
			// carried: the compact block in the jaws, turning a little as it swings over
			float c = PlatformStow.carry(slot, age);
			Vec3 at = carryPath(slot, c);
			Vec3 centre = at.add(0, 0, BLOCK * 0.5 * (1f - 2f * smooth(c)));
			if (tex != null) {
				drawFoldBlock(pose, buffers, light, tex, slot, centre, 1f, 180f * smooth(c), smooth(c) > 0.5f);
			}
			return;
		}
		// on the rack: the plates open and the piece unfolds into its racked look
		float u = PlatformStow.unfold(slot, age);
		float e = smooth(u);
		Vec3 grip = rackGrip(slot);
		float g = BLOCK / RACK_SCALE + (1f - BLOCK / RACK_SCALE) * e;
		pose.pushPose();
		pose.translate(grip.x, grip.y, grip.z);
		pose.scale(g, g, g);
		pose.translate(-grip.x, -grip.y, -grip.z);
		pose.scale(RACK_SCALE, RACK_SCALE, RACK_SCALE);
		dispatcher.render(stand, 0.0, 0.0, 0.0, 0.0f, partialTick, pose, buffers, light);
		pose.popPose();
		float q = 1f - smooth(u / 0.7f);
		if (q > 0.001f && tex != null) {
			drawFoldBlock(pose, buffers, light, tex, slot, grip.add(0, 0, -BLOCK * 0.5), q, 0f, false);
		}
	}

	private static ArmorStand standFor(IronManSuitPlatformBlockEntity be, int slot, ItemStack piece) {
		ArmorStand stand = STANDS.computeIfAbsent(be, k -> {
			ArmorStand s = new ArmorStand(be.getLevel(), 0, 0, 0);
			s.setInvisible(true);
			s.setNoBasePlate(true);
			s.setShowArms(true);
			s.setNoGravity(true);
			s.setYRot(0f);
			s.yBodyRot = 0f;
			s.yHeadRot = 0f;
			// a standing player's pose, arms at the sides (the rack stand's default arms are angled)
			s.setLeftArmPose(new net.minecraft.core.Rotations(0f, 0f, -3f));
			s.setRightArmPose(new net.minecraft.core.Rotations(0f, 0f, 3f));
			return s;
		});
		for (int i = 0; i < 4; i++) {
			ItemStack want = i == slot ? piece : ItemStack.EMPTY;
			if (!ItemStack.matches(stand.getItemBySlot(SLOTS[i]), want)) {
				stand.setItemSlot(SLOTS[i], want);
			}
		}
		return stand;
	}

	private static ResourceLocation textureOf(IronManArmorItem item) {
		ArmorVisualDefinition def = SuperheroArmorVisuals.get(item.armorSetId());
		return def == null ? null : def.texture();
	}

	/** The UV rectangle (u0, v0, u1, v1 of 64) each piece's plates take from its texture: face, chest, legs, boots. */
	private static final float[][] UV = { { 8, 8, 16, 16 }, { 20, 20, 28, 32 }, { 4, 20, 12, 32 }, { 4, 28, 12, 32 } };

	/**
	 * The compact folded block of piece {@code slot}: a box of edge {@link #BLOCK} centred on {@code centre}, its four side plates
	 * hinged on the front square's edges -- {@code q} 0 lying open flat round the front, 1 shut -- plus the front and (once shut) the
	 * back plate. {@code front} true = the front faces -Z (on the body), false = +Z (on the rack). Every plate wears the piece's own
	 * texture.
	 */
	private static void drawFoldBlock(PoseStack pose, MultiBufferSource buffers, int light, ResourceLocation tex, int slot, Vec3 centre,
			float q, float spinDeg, boolean front) {
		VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(tex));
		float h = BLOCK * 0.5f * (0.55f + 0.45f * q);
		float[] uv = UV[slot];
		float u0 = uv[0] / 64f, v0 = uv[1] / 64f, u1 = uv[2] / 64f, v1 = uv[3] / 64f;
		pose.pushPose();
		pose.translate(centre.x, centre.y, centre.z);
		pose.mulPose(Axis.YP.rotationDegrees(spinDeg + (front ? 0f : 180f)));
		PoseStack.Pose p = pose.last();
		// local frame: the front square at z = -h; a side plate is hinged on its edge and swings from flat (open) to the box side
		float open = (1f - q) * 90f;
		// front
		quad(vc, p, light, new float[] { -h, -h, -h, h, -h, -h, h, h, -h, -h, h, -h }, u0, v0, u1, v1, 0, 0, -1);
		for (int side = 0; side < 4; side++) {
			pose.pushPose();
			pose.mulPose(Axis.ZP.rotationDegrees(90f * side));
			// the +X side: hinge along (x = h, z = -h), the plate reaching back to z = +h when shut
			pose.translate(h, 0, -h);
			pose.mulPose(Axis.YP.rotationDegrees(-open));
			PoseStack.Pose ps = pose.last();
			quad(vc, ps, light, new float[] { 0, -h, 0, 0, -h, 2 * h, 0, h, 2 * h, 0, h, 0 }, u0, v0, u1, v1, 1, 0, 0);
			pose.popPose();
		}
		if (q > 0.85f) {
			quad(vc, p, light, new float[] { h, -h, h, -h, -h, h, -h, h, h, h, h, h }, u0, v0, u1, v1, 0, 0, 1);
		}
		// a thin glowing seam on the front while it folds (the plates locking)
		if (q < 0.98f) {
			VertexConsumer glow = buffers.getBuffer(RenderType.lightning());
			float w = 0.006f, a = 0.6f * (1f - q);
			float[][] seams = { { -h, -w, h, w }, { -w, -h, w, h } };
			for (float[] sm : seams) {
				glow.addVertex(p, sm[0], sm[1], -h - 0.002f).setColor(0.6f, 0.85f, 1f, a);
				glow.addVertex(p, sm[2], sm[1], -h - 0.002f).setColor(0.6f, 0.85f, 1f, a);
				glow.addVertex(p, sm[2], sm[3], -h - 0.002f).setColor(0.6f, 0.85f, 1f, a);
				glow.addVertex(p, sm[0], sm[3], -h - 0.002f).setColor(0.6f, 0.85f, 1f, a);
			}
		}
		pose.popPose();
	}

	private static void quad(VertexConsumer vc, PoseStack.Pose p, int light, float[] c, float u0, float v0, float u1, float v1,
			float nx, float ny, float nz) {
		float[][] uvs = { { u0, v1 }, { u1, v1 }, { u1, v0 }, { u0, v0 } };
		for (int i = 0; i < 4; i++) {
			vc.addVertex(p, c[i * 3], c[i * 3 + 1], c[i * 3 + 2]).setColor(255, 255, 255, 255).setUv(uvs[i][0], uvs[i][1])
					.setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, nx, ny, nz);
		}
	}

	private static float smooth(float x) {
		x = Math.max(0f, Math.min(1f, x));
		return x * x * (3f - 2f * x);
	}
}
