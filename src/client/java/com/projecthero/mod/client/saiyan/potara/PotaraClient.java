package com.projecthero.mod.client.saiyan.potara;

import java.util.HashMap;
import java.util.Map;

import org.lwjgl.opengl.GL11;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.NativeImage;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.saiyan.potara.Potara;
import com.projecthero.mod.saiyan.potara.PotaraSyncPayload;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.2 Potara fusion, the client: the fusions the server announced ({@link Potara#CLIENT}, read by the fused name and the Power
 * bonus on this side), the fused body's skin, and the clock for the HUD. The skin is the controller's with the partner's mixed in
 * pixel by pixel: the face stays the controller's, the hat layer (hair) and the whole body are an even blend of the two. Both skins
 * are read back from the GPU once (the partner's through the tab list, so it works while they are a hidden spectator); a skin not
 * loaded yet means the controller's own until it is. Render thread only; the blended textures are released on leaving.
 */
public final class PotaraClient {
	private PotaraClient() {
	}

	private record Pair(ResourceLocation a, ResourceLocation b) {
	}

	private static final Map<Pair, ResourceLocation> BLENDS = new HashMap<>();
	private static int serial;

	public static void initialize() {
		ClientPlayNetworking.registerGlobalReceiver(PotaraSyncPayload.TYPE, (payload, context) -> context.client().execute(() -> {
			Potara.CLIENT.clear();
			for (PotaraSyncPayload.Entry e : payload.fusions()) {
				Potara.CLIENT.put(e.controller(), e);
			}
		}));
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(PotaraClient::clear));
	}

	public static void clear() {
		Potara.CLIENT.clear();
		for (ResourceLocation r : BLENDS.values()) {
			if (r != null) {
				Minecraft.getInstance().getTextureManager().release(r);
			}
		}
		BLENDS.clear();
	}

	/** The fusion this player controls, as the client knows it, or null. */
	public static PotaraSyncPayload.Entry fusion(Player p) {
		return Potara.CLIENT.get(p.getUUID());
	}

	/** The local player's fusion, as controller or partner, or null. */
	public static PotaraSyncPayload.Entry mine() {
		Player me = Minecraft.getInstance().player;
		if (me == null) {
			return null;
		}
		for (PotaraSyncPayload.Entry e : Potara.CLIENT.values()) {
			if (e.controller().equals(me.getUUID()) || e.partner().equals(me.getUUID())) {
				return e;
			}
		}
		return null;
	}

	/** The fused body's skin for this controller, or null to draw their own. */
	public static ResourceLocation skin(AbstractClientPlayer p) {
		PotaraSyncPayload.Entry e = fusion(p);
		if (e == null || Minecraft.getInstance().getConnection() == null) {
			return null;
		}
		PlayerInfo partner = Minecraft.getInstance().getConnection().getPlayerInfo(e.partner());
		if (partner == null) {
			return null;
		}
		Pair key = new Pair(p.getSkin().texture(), partner.getSkin().texture());
		if (BLENDS.containsKey(key)) {
			return BLENDS.get(key);
		}
		int[] a = read(key.a), b = read(key.b);
		if (a == null || b == null) {
			return null; // not loaded yet: try again next frame
		}
		NativeImage img = new NativeImage(64, 64, true);
		for (int i = 0; i < 64 * 64; i++) {
			int x = i & 63, y = i >> 6;
			boolean face = y < 16 && x < 32; // the head's base layer: the controller's own face
			img.setPixelRGBA(x, y, face ? a[i] : blend(a[i], b[i]));
		}
		ResourceLocation id = ProjectHeroMod.id("potara_skin/" + serial++);
		Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(img));
		BLENDS.put(key, id);
		return id;
	}

	/** Half and half where both have a pixel; just the one that does elsewhere (overlay layers). ABGR. */
	static int blend(int a, int b) {
		int aa = a >>> 24, ba = b >>> 24;
		if (aa == 0) {
			return b;
		}
		if (ba == 0) {
			return a;
		}
		int r = ((a & 0xFF) + (b & 0xFF)) / 2, g = (((a >> 8) & 0xFF) + ((b >> 8) & 0xFF)) / 2, bl = (((a >> 16) & 0xFF) + ((b >> 16) & 0xFF)) / 2;
		return (Math.max(aa, ba) << 24) | (bl << 16) | (g << 8) | r;
	}

	/** A skin read back from the GPU at 64x64 (ABGR), or null if it isn't there yet. */
	public static int[] read(ResourceLocation skin) { // v0.18.5: also the Saiyan Blue shell's painted skin (SceneShell)
		var tex = Minecraft.getInstance().getTextureManager().getTexture(skin);
		GlStateManager._bindTexture(tex.getId());
		int w = GlStateManager._getTexLevelParameter(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_WIDTH);
		int h = GlStateManager._getTexLevelParameter(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_HEIGHT);
		if (w < 64 || w > 2048 || h != w && h * 2 != w) {
			return null;
		}
		int[] px = new int[64 * 64];
		boolean any = false;
		try (NativeImage img = new NativeImage(NativeImage.Format.RGBA, w, h, false)) {
			img.downloadTexture(0, false);
			int s = w / 64;
			for (int i = 0; i < px.length; i++) {
				int x = (i & 63) * s + s / 2, y = (i >> 6) * s + s / 2;
				px[i] = y < h ? img.getPixelRGBA(x, y) : 0;
				any |= px[i] != 0;
			}
		} catch (Exception ex) {
			ProjectHeroMod.LOGGER.warn("[potara] could not read a skin", ex);
			return null;
		}
		return any ? px : null;
	}

	/** Seconds left in the local player's fusion, or -1. */
	public static float secondsLeft(float partial) {
		PotaraSyncPayload.Entry e = mine();
		Minecraft mc = Minecraft.getInstance();
		if (e == null || mc.level == null) {
			return -1f;
		}
		return Math.max(0f, (e.end() - mc.level.getGameTime() - partial) / 20f);
	}

}
