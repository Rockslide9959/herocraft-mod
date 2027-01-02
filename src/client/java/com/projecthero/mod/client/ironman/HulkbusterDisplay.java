package com.projecthero.mod.client.ironman;

import org.joml.Quaternionf;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.projecthero.mod.ironman.crate.HulkbusterCrate;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.item.IronManArmorItem;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * v0.16.7 (user) Hulkbuster fixes: "the suit still looks like the mark 8 armour when its in the suit platform ... make it
 * so that it looks like the actual hulkbuster model". The Hulkbuster is never drawn as player armour any more; wherever a
 * racked / listed Hulkbuster is shown -- the Suit Platform rack ({@code IronManSuitPlatformRenderer}) and the screens'
 * turning previews ({@code IronManGui#suitPreview}) -- its real 3-block body is drawn, through one client-only stand-in
 * {@link IronManSentryEntity} (never added to the world) and the Sentry's own Hulkbuster renderer.
 */
public final class HulkbusterDisplay {
	/** The racked Hulkbuster's scale on a Suit Platform: 3 blocks -> ~1.6, a head taller than the other racked suits. */
	public static final float RACK_SCALE = 0.54f;
	/** The body's height at scale 1 (blocks). */
	public static final float HEIGHT = 3.1f;
	/** Its width over the shoulders, arms down (blocks). */
	private static final float WIDTH = 2.6f;
	/** The middle of its head above the ground, and the head's width (blocks), from hulkbuster_body.geo.json. */
	private static final float HEAD_UP = 43.3f / 16f, HEAD_WIDE = 12.8f / 16f;

	private static IronManSentryEntity stand;
	/**
	 * v0.17.7 (user: "Hukbuster paper doll is missing the glowing eyes and chest reactor"): the stand-in being drawn right now as the
	 * worn suit on the HUD's paper doll -- powered, so its eyes and reactor glow (the parked suit on a platform or a picker stays dark).
	 * Render thread only; null outside {@link #previewWorn}.
	 */
	private static IronManSentryEntity poweredDoll;

	private HulkbusterDisplay() {
	}

	/** Are these the Hulkbuster's pieces? */
	public static boolean isHulkbuster(ItemStack[] pieces) {
		for (ItemStack p : pieces) {
			if (p != null && p.getItem() instanceof IronManArmorItem a) {
				return HulkbusterCrate.SUIT_ID.equals(a.suitId());
			}
		}
		return false;
	}

	/** The stand-in for {@code level} (rebuilt when the level changes). */
	public static IronManSentryEntity stand(Level level) {
		if (level == null) {
			return null;
		}
		if (stand == null || stand.level() != level) {
			stand = IronManSentryEntity.displayModel(level, HulkbusterCrate.SUIT_ID);
		}
		return stand;
	}

	/** Draw the Hulkbuster body at the pose's origin (its feet), turned to {@code yawDeg} (an entity yaw). */
	public static void render(Level level, PoseStack pose, MultiBufferSource buffers, int light, float partialTick, float yawDeg) {
		IronManSentryEntity s = stand(level);
		if (s == null) {
			return;
		}
		s.setYRot(yawDeg);
		s.yRotO = yawDeg;
		var dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
		dispatcher.setRenderShadow(false);
		try {
			dispatcher.render(s, 0.0, 0.0, 0.0, 0.0f, partialTick, pose, buffers, light);
		} catch (RuntimeException ignored) {
			// a display must never take the frame down
		} finally {
			dispatcher.setRenderShadow(true);
		}
	}

	/** Is {@code e} the HUD doll's powered stand-in this frame (its lights on)? */
	public static boolean poweredDoll(net.minecraft.world.entity.Entity e) {
		return e != null && e == poweredDoll;
	}

	/**
	 * The HUD paper doll of the worn Hulkbuster: the body with {@code wearer}'s pieces (broken ones drawn wrecked, ejected ones gone) and
	 * damage, its eyes and arc reactor lit while it has integrity -- a destroyed head makes the eyes flicker, a destroyed torso leaves the
	 * reactor sputtering dim ({@link #glowParts}).
	 */
	public static void previewWorn(GuiGraphics g, int x0, int y0, int x1, int y1, float yawDeg, net.minecraft.world.entity.player.Player wearer) {
		Minecraft mc = Minecraft.getInstance();
		IronManSentryEntity s = stand(mc.level);
		if (s == null || wearer == null) {
			preview(g, x0, y0, x1, y1, yawDeg);
			return;
		}
		float max = com.projecthero.mod.ironman.IronManEnergy.maxIntegrity(HulkbusterCrate.SUIT_ID);
		float integrity = com.projecthero.mod.ironman.HulkbusterParts.integrityFraction(wearer) * max; // the synced suit state (client)
		dressed(s, wearer.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST), integrity, integrity > 0f, () -> preview(g, x0, y0, x1, y1, yawDeg));
	}

	/** Runs {@code draw} with the shared stand-in wearing {@code chest}'s parts and damage; afterwards it is a clean parked suit again. */
	private static void dressed(IronManSentryEntity s, ItemStack chest, float integrity, boolean powered, Runnable draw) {
		s.setDisplayChest(chest);
		s.setIntegrity(integrity);
		poweredDoll = powered ? s : null;
		try {
			draw.run();
		} finally {
			poweredDoll = null;
			HulkbusterPartRender.glowMask = HulkbusterPartRender.ALL; // never leaks into the world draw
			s.setDisplayChest(ItemStack.EMPTY);
			s.setIntegrity(com.projecthero.mod.ironman.IronManEnergy.maxIntegrity(HulkbusterCrate.SUIT_ID));
		}
	}

	/** v0.18.11: {@code draw} (a {@link #preview} or {@link #render}) of a parked Hulkbuster as its {@code chest} says it is: worn, broken parts broken. */
	public static void parked(ItemStack chest, Runnable draw) {
		IronManSentryEntity s = stand(Minecraft.getInstance().level);
		if (s == null || !(chest.getItem() instanceof IronManArmorItem a) || !HulkbusterCrate.SUIT_ID.equals(a.suitId())) {
			draw.run();
			return;
		}
		dressed(s, chest, com.projecthero.mod.ironman.IronManEnergy.stackIntegrity(chest, HulkbusterCrate.SUIT_ID), false, draw);
	}

	/**
	 * Which parts' glowmask is lit this frame on a powered body with these destroyed / ejected {@code pieces}: all of them, except a
	 * destroyed head's eyes flicker (off a few frames, irregularly) and a destroyed torso's reactor sputters (mostly dark, a weak beat).
	 */
	public static int glowParts(int pieces, long gameTime, float partialTick) {
		int mask = HulkbusterPartRender.ALL;
		long t = gameTime;
		if ((pieces & (1 << com.projecthero.mod.ironman.HulkbusterParts.HEAD)) != 0) {
			long h = (t / 2) * 0x9E3779B97F4A7C15L;
			if (((h >>> 40) & 7) < 3) {
				mask &= ~(1 << com.projecthero.mod.ironman.HulkbusterParts.HEAD);
			}
		}
		if ((pieces & (1 << com.projecthero.mod.ironman.HulkbusterParts.TORSO)) != 0) {
			long phase = t % 30;
			boolean beat = phase < 3 || (phase >= 6 && phase < 8);
			if (!beat) {
				mask &= ~(1 << com.projecthero.mod.ironman.HulkbusterParts.TORSO);
			}
		}
		return mask;
	}

	/** A turning GUI preview of the Hulkbuster body fitted into {@code x0..x1, y0..y1} ({@code IronManGui#suitPreview}). */
	public static void preview(GuiGraphics g, int x0, int y0, int x1, int y1, float yawDeg) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) {
			return;
		}
		float scale = Math.min((y1 - y0) * 0.9f / HEIGHT, (x1 - x0) * 0.96f / WIDTH);
		float cx = (x0 + x1) / 2f;
		float cy = (y0 + y1) / 2f;
		com.projecthero.mod.client.gui.HudDoll.draw(g, x0, y0, x1, y1, own -> body(mc, own, cx, cy, scale, yawDeg));
	}

	/** v0.18.11: its head from the front, eyes lit, filling a {@code size} square ({@link SuitFace}). */
	static void face(GuiGraphics g, int size) {
		Minecraft mc = Minecraft.getInstance();
		IronManSentryEntity s = stand(mc.level);
		if (s == null) {
			return;
		}
		dressed(s, ItemStack.EMPTY, com.projecthero.mod.ironman.IronManEnergy.maxIntegrity(HulkbusterCrate.SUIT_ID), true, () -> {
			float scale = size / HEAD_WIDE;
			PoseStack pose = g.pose();
			pose.pushPose();
			try {
				pose.translate(size / 2f, size / 2f, 50f);
				pose.scale(scale, scale, -scale);
				pose.translate(0f, HEAD_UP, 0f);
				pose.mulPose(new Quaternionf().rotateZ((float) Math.PI));
				Lighting.setupForEntityInInventory();
				MultiBufferSource.BufferSource buffers = g.bufferSource();
				render(mc.level, pose, buffers, LightTexture.FULL_BRIGHT, 1.0f, 180f);
				buffers.endBatch();
			} finally {
				pose.popPose();
				Lighting.setupFor3DItems();
			}
		});
	}

	private static void body(Minecraft mc, GuiGraphics g, float cx, float cy, float scale, float yawDeg) {
		PoseStack pose = g.pose();
		pose.pushPose();
		try {
			// the same frame as InventoryScreen#renderEntityInInventory (which only takes living entities)
			pose.translate(cx, cy, 50f);
			pose.scale(scale, scale, -scale);
			pose.translate(0f, HEIGHT / 2f, 0f);
			pose.mulPose(new Quaternionf().rotateZ((float) Math.PI).mul(new Quaternionf().rotateX((float) Math.toRadians(-8))));
			Lighting.setupForEntityInInventory();
			MultiBufferSource.BufferSource buffers = g.bufferSource();
			render(mc.level, pose, buffers, LightTexture.FULL_BRIGHT, 1.0f, yawDeg);
			buffers.endBatch();
		} finally {
			pose.popPose();
			Lighting.setupFor3DItems();
		}
	}
}
