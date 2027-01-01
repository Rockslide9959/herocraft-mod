package com.projecthero.mod.client.ironman;

import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Random;

import org.jetbrains.annotations.Nullable;

import com.mojang.blaze3d.platform.NativeImage;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.armor.SuperheroArmorVisuals;
import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.ironman.IronManDamageTiers;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.data.TonyStarkState;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.item.IronManArmorItem;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;

import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * v0.15.15: progressive battle damage on every Iron Man suit, driven by the synced suit integrity through the nine
 * {@link IronManDamageTiers} (45 / 40 / 35 / 30 / 25 / 20 / 15 / 10 / 5 %).
 *
 * <p><b>Textures</b> (v0.17.7 redesign, user: "the scratches and broken parts need to look better, they look low quality right
 * now"). No longer generated here: {@code scratchpad/v0177/make_im_battle_damage.js} derives the nine tiers of every suit from
 * its current texture (re-run it after a re-skin) into {@code textures/armor/damage/<set>.png} (the suit at 2x, tiers 1-9
 * stacked), {@code <set>_glow.png} (its glowmask per tier, lights on) and {@code <set>_hot.png} (what still glows with the lights
 * flickered off). The damage sits on the skin's real box faces, concentrated where hits land (chest, arms, shoulders, helmet),
 * coloured from the texel underneath and lit from the top left; every tier keeps the one before and adds to it: chips + scuffs
 * and worn plate edges, then scratch strokes, dents, seam-following cracks + lens cracks + scorch, broken-off plates (outer layer
 * torn away over the dark under-suit, a bright torn lip), hot glowing edges, exposed wiring and the reactor leaking through.
 * The lifted faceplate's own texture corner is rebuilt from the damaged face, so plate and closed head match. This class slices
 * the atlases into one {@link DynamicTexture} per tier, lazily on the render thread, released on resource reload and on
 * disconnect.
 *
 * <p><b>Where it applies.</b> Hooked only on the shared armour texture path ({@code SuperheroArmorRenderer},
 * {@link IronManSuitGlowLayer}, the first-person gauntlets, the Hulkbuster body): a worn suit, a Sentry Mode suit (its own
 * synced integrity) and anything else rendering a stamped stack ({@code SUIT_INTEGRITY}). Mid-build reveal textures are left
 * alone (only the plain {@code textures/armor/<mark>.png} is swapped).
 *
 * <p><b>Particles.</b> Sparks from 25%, light smoke from 15%, and at 5% heavy smoke, frequent sparks and the odd small
 * electrical arc jumping across the suit. The closed visor HUD cracks too ({@link #renderVisorCracks}).
 */
public final class IronManBattleDamage {

	private static final Map<String, Entry> CACHE = new HashMap<>();

	private static final String HULKBUSTER_2 = com.projecthero.mod.ironman.suit.EraThree.HULKBUSTER;

	private IronManBattleDamage() {
	}

	public static void initialize() {
		ClientTickEvents.END_CLIENT_TICK.register(IronManBattleDamage::clientTick);
		ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> mc.execute(IronManBattleDamage::releaseAll));
		ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(new SimpleSynchronousResourceReloadListener() {
			@Override
			public ResourceLocation getFabricId() {
				return ProjectHeroMod.id("ironman_battle_damage");
			}

			@Override
			public void onResourceManagerReload(ResourceManager manager) {
				releaseAll();
			}
		});
	}

	/** Free every generated texture (they rebuild lazily from the current resources next time a damaged suit renders). */
	public static void releaseAll() {
		Minecraft mc = Minecraft.getInstance();
		for (Entry e : CACHE.values()) {
			for (ResourceLocation[] arr : new ResourceLocation[][] { e.base, e.glowOn, e.glowOff }) {
				for (ResourceLocation id : arr) {
					if (id != null) {
						mc.getTextureManager().release(id);
					}
				}
			}
		}
		CACHE.clear();
		com.projecthero.mod.client.ironman.hulkbuster2.HulkbusterPlateSkin.releaseAll();
	}

	// ---------------- integrity ----------------

	/** The integrity fraction (0..1) of the suit a piece belongs to, as worn by {@code player}; 1 if unknown. */
	public static float integrity(Player player, String suitId) {
		TonyStarkState s = player.getAttachedOrElse(ModAttachments.TONY_STARK_STATE, null);
		if (s == null || suitId == null) {
			return 1f;
		}
		float max = IronManEnergy.maxIntegrity(suitId);
		Float v = s.suitIntegrity.get(suitId);
		return v == null || max <= 0f ? 1f : com.projecthero.mod.client.ironman.nanite.NaniteView.damageShare(suitId, Mth.clamp(v / max, 0f, 1f));
	}

	/**
	 * The integrity fraction of a suit piece as rendered on {@code wearer}: the player's suit pool, a Sentry Mode suit's
	 * own synced integrity, else the charge stamped on the stack. 1 (clean) when there is nothing to go on.
	 */
	public static float integrity(@Nullable Entity wearer, @Nullable ItemStack stack, String suitId) {
		if (wearer instanceof Player p) {
			return integrity(p, suitId);
		}
		if (!Float.isNaN(renderingIntegrity) && wearer != null) {
			return renderingIntegrity; // a Sentry Mode suit's stand, mid-render
		}
		if (wearer != null && stack != null && !stack.isEmpty()
				&& stack.get(com.projecthero.mod.item.ModDataComponents.SUIT_INTEGRITY) != null) {
			float max = IronManEnergy.maxIntegrity(suitId);
			return max <= 0f ? 1f : com.projecthero.mod.client.ironman.nanite.NaniteView.damageShare(suitId, Mth.clamp(IronManEnergy.stackIntegrity(stack, suitId) / max, 0f, 1f));
		}
		return 1f;
	}

	/**
	 * Set by {@code IronManSentryRenderer} around the draw of a Sentry Mode suit's stand: that suit's live integrity
	 * fraction (the stamped stacks only hold the value it deployed with). NaN when not drawing a sentry.
	 */
	public static float renderingIntegrity = Float.NaN;

	/** A Sentry Mode suit's live integrity fraction. */
	public static float sentryIntegrity(IronManSentryEntity s) {
		float max = IronManEnergy.maxIntegrity(s.suitId());
		return max <= 0f ? 1f : Mth.clamp(s.integrity() / max, 0f, 1f);
	}

	/** The suit id of the worn chestplate (or helmet), else null. */
	public static String wornSuit(LivingEntity wearer) {
		if (wearer.getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof IronManArmorItem c) {
			return c.suitId();
		}
		if (wearer.getItemBySlot(EquipmentSlot.HEAD).getItem() instanceof IronManArmorItem h) {
			return h.suitId();
		}
		return null;
	}

	/** The damage tier (0 clean .. 9 wrecked) of the suit {@code wearer} has on, 0 if none. */
	public static int tierOf(LivingEntity wearer) {
		String suit = wornSuit(wearer);
		if (suit == null) {
			return 0;
		}
		ItemStack chest = wearer.getItemBySlot(EquipmentSlot.CHEST);
		return IronManDamageTiers.tier(integrity(wearer, chest, suit));
	}

	// ---------------- texture hooks ----------------

	/** Old (v0.14.29) entry point -- a worn piece on a player. */
	public static ResourceLocation texture(Player player, IronManArmorItem piece, ResourceLocation texture) {
		return texture(player, null, piece, texture);
	}

	/**
	 * Hooked from {@code SuperheroArmorRenderer#getRenderType}: the damaged copy of {@code texture} for a piece at the
	 * suit's current tier, or {@code texture} unchanged (clean suit, or a mid-build reveal texture).
	 */
	public static ResourceLocation texture(@Nullable Entity wearer, @Nullable ItemStack stack, IronManArmorItem piece,
			ResourceLocation texture) {
		if (wearer == null) {
			return texture;
		}
		if (HULKBUSTER_2.equals(piece.suitId())) { // v0.18.11: every part its own damage
			return texture.equals(SuperheroArmorVisuals.get(piece.armorSetId()).texture()) ? com.projecthero.mod.client.ironman.hulkbuster2.HulkbusterPlateSkin.plates(wearer, stack, integrity(wearer, stack, HULKBUSTER_2), texture) : texture;
		}
		int tier = IronManDamageTiers.tier(integrity(wearer, stack, piece.suitId()));
		return damagedTexture(piece.armorSetId(), tier, texture);
	}

	/**
	 * v0.16.7 (user) Hulkbuster Veronica overhaul: the Hulkbuster BODY texture ({@code textures/armor/hulkbuster_body.png},
	 * the classic body's own 512x512 sheet) damaged to {@code tier} -- {@code glow} for its damaged glowmask. Null for tier 0 or when
	 * it can't be built. {@code HulkbusterPartRender} draws each part of the body with its own tier.
	 */
	public static @Nullable ResourceLocation hulkbusterBody(int tier, boolean glow) {
		if (tier <= 0) {
			return null;
		}
		tier = Math.min(IronManDamageTiers.MAX_TIER, tier);
		Entry e = CACHE.computeIfAbsent("hulkbuster_body", k -> new Entry(k, IronManHulkbusterModel.TEXTURE));
		ensureTier(e, tier);
		return glow ? e.glowOn[tier] : e.base[tier];
	}

	/** First-person gauntlets: the worn suit's damaged texture for {@code setId}. */
	public static ResourceLocation firstPersonTexture(Player player, String setId, ResourceLocation texture) {
		String suit = wornSuit(player);
		if (suit == null) {
			return texture;
		}
		if (HULKBUSTER_2.equals(suit) && HULKBUSTER_2.equals(setId)) {
			return com.projecthero.mod.client.ironman.hulkbuster2.HulkbusterPlateSkin.plates(player, null, 1f, texture);
		}
		return damagedTexture(setId, IronManDamageTiers.tier(integrity(player, suit)), texture);
	}

	private static ResourceLocation damagedTexture(String setId, int tier, ResourceLocation texture) {
		if (tier <= 0 || !SuperheroArmorVisuals.has(setId)) {
			return texture;
		}
		Entry e = entry(setId);
		if (e == null || !texture.equals(e.source)) {
			return texture; // a reveal / gantry / suitcase frame -- leave it
		}
		ensureTier(e, tier);
		return e.base[tier] != null ? e.base[tier] : texture;
	}

	/**
	 * Hooked from {@link IronManSuitGlowLayer}: the glowmask to draw for a piece this frame -- {@code mask} for a clean
	 * suit, else the damaged copy (lens dead pixels / cracks / dimming + the glowing torn plate edges). While the
	 * lights flicker off it is the copy with only the hot edges, or null when there is nothing left to glow.
	 */
	public static @Nullable ResourceLocation glowmask(@Nullable Entity wearer, @Nullable ItemStack stack,
			IronManArmorItem piece, ResourceLocation mask) {
		if (wearer == null) {
			return mask;
		}
		int tier = IronManDamageTiers.tier(integrity(wearer, stack, piece.suitId()));
		boolean off = flickerOff(wearer, tier);
		if (HULKBUSTER_2.equals(piece.suitId())) {
			return com.projecthero.mod.client.ironman.hulkbuster2.HulkbusterPlateSkin.lights(wearer, stack, integrity(wearer, stack, HULKBUSTER_2), off, mask);
		}
		if (tier <= 0) {
			return mask;
		}
		Entry e = entry(piece.armorSetId());
		if (e == null) {
			return off ? null : mask;
		}
		ensureTier(e, tier);
		if (off) {
			return e.glowOff[tier]; // hot torn edges / cracks / sparking wires (null when nothing is hot yet)
		}
		return e.glowOn[tier] != null ? e.glowOn[tier] : mask;
	}

	// ---------------- the generated tiers ----------------

	private static final class Entry {
		final String setId;
		final ResourceLocation source;
		final ResourceLocation[] base = new ResourceLocation[IronManDamageTiers.MAX_TIER + 1];
		final ResourceLocation[] glowOn = new ResourceLocation[IronManDamageTiers.MAX_TIER + 1];
		final ResourceLocation[] glowOff = new ResourceLocation[IronManDamageTiers.MAX_TIER + 1];
		boolean tried;

		Entry(String setId, ResourceLocation source) {
			this.setId = setId;
			this.source = source;
		}
	}

	private static @Nullable Entry entry(String setId) {
		Entry e = CACHE.get(setId);
		if (e == null) {
			ResourceLocation src = SuperheroArmorVisuals.get(setId).texture();
			if (src == null) {
				return null;
			}
			e = new Entry(setId, src);
			CACHE.put(setId, e);
		}
		return e;
	}

	/** {@code textures/armor/damage/<set><suffix>.png}: the nine tiers of one suit stacked top to bottom (tier 1 first). */
	public static ResourceLocation atlas(String setId, String suffix) {
		return ProjectHeroMod.id("textures/armor/damage/" + setId + suffix + ".png");
	}

	/** Slice a suit's three atlases into one texture per tier (all nine at once: they are small). */
	private static void ensureTier(Entry e, int tier) {
		if (e.tried) {
			return;
		}
		e.tried = true;
		NativeImage base = read(atlas(e.setId, ""));
		NativeImage glow = read(atlas(e.setId, "_glow"));
		NativeImage hot = read(atlas(e.setId, "_hot"));
		try {
			if (base == null) {
				ProjectHeroMod.LOGGER.warn("[ProjectHero] no battle-damage textures for {} (run scratchpad/v0177/make_im_battle_damage.js)",
						e.setId);
				return;
			}
			int w = base.getWidth();
			int h = base.getHeight() / IronManDamageTiers.MAX_TIER;
			String tag = "dynamic/ironman_battle_damage/" + e.setId.replaceAll("[^a-z0-9_]", "_") + "_t";
			for (int t = 1; t <= IronManDamageTiers.MAX_TIER; t++) {
				e.base[t] = register(tag + t, slice(base, t, w, h));
				if (glow != null && glow.getHeight() == base.getHeight()) {
					e.glowOn[t] = register(tag + t + "_glow", slice(glow, t, w, h));
				}
				if (hot != null && hot.getHeight() == base.getHeight() && anyLit(hot, t, w, h)) {
					e.glowOff[t] = register(tag + t + "_glow_off", slice(hot, t, w, h));
				}
			}
		} catch (RuntimeException ex) {
			ProjectHeroMod.LOGGER.warn("[ProjectHero] battle-damage textures for {} failed", e.setId, ex);
		} finally {
			for (NativeImage img : new NativeImage[] { base, glow, hot }) {
				if (img != null) {
					img.close();
				}
			}
		}
	}

	private static NativeImage slice(NativeImage atlas, int tier, int w, int h) {
		NativeImage img = new NativeImage(w, h, true);
		int y0 = (tier - 1) * h;
		for (int y = 0; y < h; y++) {
			for (int x = 0; x < w; x++) {
				img.setPixelRGBA(x, y, atlas.getPixelRGBA(x, y0 + y));
			}
		}
		return img;
	}

	private static boolean anyLit(NativeImage atlas, int tier, int w, int h) {
		int y0 = (tier - 1) * h;
		for (int y = 0; y < h; y++) {
			for (int x = 0; x < w; x++) {
				if ((atlas.getPixelRGBA(x, y0 + y) >>> 24) != 0) {
					return true;
				}
			}
		}
		return false;
	}

	private static ResourceLocation register(String path, NativeImage img) {
		ResourceLocation id = ProjectHeroMod.id(path);
		Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(img));
		return id;
	}

	private static NativeImage read(ResourceLocation id) {
		Optional<Resource> res = Minecraft.getInstance().getResourceManager().getResource(id);
		if (res.isEmpty()) {
			return null;
		}
		try (InputStream in = res.get().open()) {
			return NativeImage.read(in);
		} catch (Exception e) {
			return null;
		}
	}

	// ---------------- glow flicker ----------------

	/** Old entry point: true on the frames a damaged worn suit's eye / reactor glow should drop out. */
	public static boolean glowFlickerOff(Player player) {
		return flickerOff(player, tierOf(player));
	}

	/** Out of 256: how often the lights are out, per tier (none above 30%; sputtering most of the time at 5%). */
	private static final int[] FLICKER = { 0, 0, 0, 0, 14, 24, 36, 50, 70, 104 };

	private static boolean flickerOff(Entity wearer, int tier) {
		if (tier < IronManDamageTiers.LIGHTS_TIER || wearer.level() == null) {
			return false;
		}
		long slot = wearer.level().getGameTime() / 2;
		int hsh = (int) ((slot * 0x9E3779B97F4A7C15L + wearer.getId() * 0xC2B2AE3D27D4EB4FL) >>> 40) & 0xFF;
		// at the bottom tiers the lights also go out in short runs, not single blinks
		if (tier >= 8) {
			long run = wearer.level().getGameTime() / 7;
			int h2 = (int) ((run * 0xD6E8FEB86659FD93L + wearer.getId() * 0x9E3779B97F4A7C15L) >>> 40) & 0xFF;
			if (h2 < (tier >= 9 ? 70 : 40)) {
				return true;
			}
		}
		return hsh < FLICKER[Math.min(tier, FLICKER.length - 1)];
	}

	// ---------------- sparks + smoke + arcs ----------------

	private static void clientTick(Minecraft mc) {
		ClientLevel level = mc.level;
		if (level == null || mc.player == null || mc.isPaused()) {
			return;
		}
		RandomSource rnd = level.getRandom();
		for (Player p : level.players()) {
			if (p.isInvisible() || com.projecthero.mod.ironman.ability.era1.EraOneMk5Cloak.cloaked(p) // v0.17.7 (user): Mk V Cloak
					|| p.distanceToSqr(mc.player) > 48 * 48) {
				continue;
			}
			int tier = tierOf(p);
			if (tier < IronManDamageTiers.SPARK_TIER) {
				continue;
			}
			boolean firstPersonSelf = p == mc.player && mc.options.getCameraType() == CameraType.FIRST_PERSON;
			emit(level, rnd, p, tier, firstPersonSelf);
		}
		for (IronManSentryEntity s : level.getEntitiesOfClass(IronManSentryEntity.class, mc.player.getBoundingBox().inflate(48))) {
			int tier = s.pieceCount() > 0 ? IronManDamageTiers.tier(sentryIntegrity(s)) : 0;
			if (tier >= IronManDamageTiers.SPARK_TIER && !s.isInvisible()) {
				emit(level, rnd, s, tier, false);
			}
		}
	}

	private static void emit(ClientLevel level, RandomSource rnd, Entity p, int tier, boolean firstPersonSelf) {
		float rate = firstPersonSelf ? 0.4f : 1f;
		boolean wrecked = tier >= IronManDamageTiers.MAX_TIER;
		// sparks: occasional at 25%, frequent at 5%
		float sparkChance = (wrecked ? 0.38f : 0.05f + 0.035f * (tier - IronManDamageTiers.SPARK_TIER)) * rate;
		if (rnd.nextFloat() < sparkChance) {
			Vec3 at = bodyPoint(p, rnd, firstPersonSelf);
			int n = (wrecked ? 4 : 2) + rnd.nextInt(wrecked ? 5 : 3);
			for (int i = 0; i < n; i++) {
				level.addParticle(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z,
						(rnd.nextDouble() - 0.5) * 0.3, rnd.nextDouble() * 0.18, (rnd.nextDouble() - 0.5) * 0.3);
			}
		}
		// smoke: light from 15%, heavy at 5%
		if (tier >= IronManDamageTiers.SMOKE_TIER) {
			float smokeChance = (wrecked ? 0.55f : 0.10f + 0.08f * (tier - IronManDamageTiers.SMOKE_TIER)) * rate;
			if (rnd.nextFloat() < smokeChance) {
				Vec3 at = bodyPoint(p, rnd, firstPersonSelf);
				// (first person: never the big puffs -- they rise straight through the camera)
				level.addParticle(wrecked && !firstPersonSelf && rnd.nextBoolean() ? ParticleTypes.LARGE_SMOKE : ParticleTypes.SMOKE,
						at.x, at.y, at.z, (rnd.nextDouble() - 0.5) * 0.02, 0.04 + rnd.nextDouble() * 0.03, (rnd.nextDouble() - 0.5) * 0.02);
			}
			if (wrecked && !firstPersonSelf && rnd.nextFloat() < 0.04f) {
				Vec3 at = bodyPoint(p, rnd, false);
				level.addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, at.x, at.y, at.z, 0, 0.03, 0); // a rising column
			}
		}
		// small electrical arcs jumping across the suit at 5%
		if (wrecked && rnd.nextFloat() < 0.07f * rate) {
			Vec3 from = bodyPoint(p, rnd, firstPersonSelf);
			Vec3 to = from.add((rnd.nextDouble() - 0.5) * 0.5, (rnd.nextDouble() - 0.5) * 0.4, (rnd.nextDouble() - 0.5) * 0.5);
			int steps = 7 + rnd.nextInt(4);
			for (int i = 0; i <= steps; i++) {
				double t = i / (double) steps;
				double jitter = (i == 0 || i == steps) ? 0 : 0.06;
				Vec3 at = from.lerp(to, t).add((rnd.nextDouble() - 0.5) * jitter, (rnd.nextDouble() - 0.5) * jitter,
						(rnd.nextDouble() - 0.5) * jitter);
				level.addParticle(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 0, 0, 0);
			}
		}
	}

	/** A random point on the suit's shoulders, chest, arms or legs, in world space (behind the camera for first person). */
	private static Vec3 bodyPoint(Entity p, RandomSource rnd, boolean firstPersonSelf) {
		double side;
		double up;
		double fwd;
		if (firstPersonSelf) {
			// out of the camera's way: low on the back or down the legs
			boolean back = rnd.nextBoolean();
			side = (rnd.nextDouble() - 0.5) * 0.4;
			up = back ? 0.8 + rnd.nextDouble() * 0.3 : 0.25 + rnd.nextDouble() * 0.35;
			fwd = back ? -0.35 : 0.0;
		} else switch (rnd.nextInt(5)) {
			case 0 -> { side = rnd.nextBoolean() ? 0.36 : -0.36; up = 1.38; fwd = -0.05; }  // shoulders
			case 1 -> { side = (rnd.nextDouble() - 0.5) * 0.4; up = 1.0 + rnd.nextDouble() * 0.3; fwd = -0.18; } // back
			case 2 -> { side = rnd.nextBoolean() ? 0.14 : -0.14; up = 0.3 + rnd.nextDouble() * 0.4; fwd = 0.0; } // legs
			case 3 -> { side = rnd.nextBoolean() ? 0.42 : -0.42; up = 0.85 + rnd.nextDouble() * 0.4; fwd = 0.0; } // arms
			default -> { side = (rnd.nextDouble() - 0.5) * 0.3; up = 1.05 + rnd.nextDouble() * 0.25; fwd = 0.17; } // chest
		}
		if (p instanceof IronManSentryEntity down && FallenSuits.showing(down)) {
			return FallenSuits.point(down, side, up, fwd); // v0.18.11: it lies there
		}
		if (p.isCrouching()) {
			up *= 0.85;
		}
		if (p instanceof LivingEntity) {
			up *= p.getBbHeight() / 1.8;
		}
		float yaw = (p instanceof LivingEntity le ? le.yBodyRot : p.getYRot()) * Mth.DEG_TO_RAD;
		double sin = Mth.sin(yaw);
		double cos = Mth.cos(yaw);
		double wx = side * cos - fwd * sin;
		double wz = side * sin + fwd * cos;
		return new Vec3(p.getX() + wx, p.getY() + up, p.getZ() + wz);
	}

	// ---------------- visor cracks ----------------

	/** Fixed crack paths in screen fractions: {startX, startY, angle, length}. */
	private static final double[][] CRACKS = {
			{0.0, 0.08, 0.35, 0.30},
			{1.0, 0.85, Math.PI + 0.25, 0.26},
			{0.82, 0.0, Math.PI * 0.62, 0.22},
			{0.06, 1.0, -0.9, 0.24},
			{1.0, 0.30, Math.PI - 0.45, 0.20},
			{0.38, 0.0, Math.PI * 0.45, 0.16},
			{0.0, 0.55, 0.15, 0.22},
			{0.62, 1.0, -Math.PI * 0.55, 0.20},
	};
	/** How many of {@link #CRACKS} show per tier. */
	private static final int[] VISOR_CRACKS = { 0, 0, 1, 1, 2, 3, 4, 5, 6, 8 };

	/** Cracks across the closed visor, more with every damage tier from 40% down. */
	public static void renderVisorCracks(GuiGraphics g, float integrity, boolean retro) {
		int tier = IronManDamageTiers.tier(integrity);
		int count = VISOR_CRACKS[Math.min(tier, VISOR_CRACKS.length - 1)];
		if (count == 0) {
			return;
		}
		int sw = g.guiWidth();
		int sh = g.guiHeight();
		int glass = retro ? 0x8CFFE0B0 : 0x8CD8F4FF;
		int shadow = 0x50000000;
		for (int i = 0; i < count; i++) {
			double[] c = CRACKS[i];
			Random rng = new Random(9173L * (i + 1));
			crack(g, rng, c[0] * sw, c[1] * sh, c[2], c[3] * Math.min(sw, sh * 1.6), glass, shadow, 2);
		}
	}

	private static void crack(GuiGraphics g, Random rng, double x, double y, double angle, double length,
			int glass, int shadow, int depth) {
		double travelled = 0;
		while (travelled < length) {
			double seg = 6 + rng.nextDouble() * 10;
			double a = angle + (rng.nextDouble() - 0.5) * 0.9;
			double nx = x + Math.cos(a) * seg;
			double ny = y + Math.sin(a) * seg;
			line(g, (int) x + 1, (int) y + 1, (int) nx + 1, (int) ny + 1, shadow);
			line(g, (int) x, (int) y, (int) nx, (int) ny, glass);
			if (depth > 0 && rng.nextInt(4) == 0) {
				crack(g, rng, nx, ny, a + (rng.nextBoolean() ? 0.8 : -0.8), (length - travelled) * 0.45,
						glass & 0x80FFFFFF, shadow, depth - 1);
			}
			x = nx;
			y = ny;
			travelled += seg;
		}
	}

	private static void line(GuiGraphics g, int x0, int y0, int x1, int y1, int color) {
		int dx = Math.abs(x1 - x0);
		int dy = -Math.abs(y1 - y0);
		int sx = x0 < x1 ? 1 : -1;
		int sy = y0 < y1 ? 1 : -1;
		int err = dx + dy;
		int guard = 0;
		while (guard++ < 400) {
			g.fill(x0, y0, x0 + 1, y0 + 1, color);
			if (x0 == x1 && y0 == y1) {
				break;
			}
			int e2 = 2 * err;
			if (e2 >= dy) {
				err += dy;
				x0 += sx;
			}
			if (e2 <= dx) {
				err += dx;
				y0 += sy;
			}
		}
	}
}
