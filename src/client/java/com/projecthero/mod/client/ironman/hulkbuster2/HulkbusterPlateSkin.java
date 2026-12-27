package com.projecthero.mod.client.ironman.hulkbuster2;

import java.io.InputStream;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

import org.jetbrains.annotations.Nullable;

import com.mojang.blaze3d.platform.NativeImage;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.client.ironman.IronManBattleDamage;
import com.projecthero.mod.ironman.IronManDamageTiers;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.hulkbuster2.HulkbusterPlates;
import com.projecthero.mod.ironman.hulkbuster2.HulkbusterSwap;
import com.projecthero.mod.ironman.suit.EraThree;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * v0.18.11 Hulkbuster V2: its skin with every part at its own battle-damage tier. The suit is a player skin, whose parts never share a
 * texel, so one picture put together from the nine tiers does for the worn suit, a parked one and the first person hands alike. A part
 * that is off (being replaced) is left out of the picture.
 */
public final class HulkbusterPlateSkin {
	private static final String SET = EraThree.HULKBUSTER;
	private static final int OFF = 10, SIZE = 128, KEPT = 24;
	/** Whose texel it is, on the 64 px skin: x, y, width, height, part (the first that fits). */
	private static final int[][] AREAS = {
			{ 0, 0, 64, 16, HulkbusterPlates.HEAD },
			{ 0, 16, 16, 32, HulkbusterPlates.RLEG },
			{ 16, 16, 24, 32, HulkbusterPlates.TORSO },
			{ 40, 16, 16, 32, HulkbusterPlates.RARM },
			{ 0, 48, 32, 16, HulkbusterPlates.LLEG },
			{ 32, 48, 32, 16, HulkbusterPlates.LARM },
			{ 0, 0, 64, 64, HulkbusterPlates.HEAD } };

	/** The front of the chest, both layers: left out while the pod works on it (the clip draws it then). */
	private static final int[][] FRONT = { { 20, 20, 8, 9 }, { 20, 36, 8, 9 } };
	private static final int OPEN = 20;

	/** The clean picture and the nine tiers, for: the plates, their lights, what still glows with the lights out. */
	private static final NativeImage[][] SOURCES = new NativeImage[3][];
	private static final Map<Integer, ResourceLocation> MADE = new LinkedHashMap<>(16, 0.75f, true);
	private static int serial;

	private HulkbusterPlateSkin() {
	}

	/** {@code kind}: 0 the plates, 1 the lights, 2 only what is hot. Null = the suit is whole (use its own files). */
	private static @Nullable ResourceLocation get(int kind, int[] tiers) {
		int key = kind;
		boolean clean = true;
		for (int t : tiers) {
			key = key * 31 + t;
			clean &= t == 0;
		}
		if (clean) {
			return null;
		}
		ResourceLocation id = MADE.get(key);
		if (id == null) {
			id = make(kind, tiers);
			if (id == null) {
				return null;
			}
			MADE.put(key, id);
			if (MADE.size() > KEPT) {
				Iterator<ResourceLocation> it = MADE.values().iterator();
				ResourceLocation old = it.next();
				it.remove();
				Minecraft.getInstance().getTextureManager().release(old);
			}
		}
		return id;
	}

	private static @Nullable ResourceLocation make(int kind, int[] tiers) {
		NativeImage[] src = sources(kind);
		if (src == null) {
			return null;
		}
		NativeImage out = new NativeImage(SIZE, SIZE, true);
		for (int y = 0; y < SIZE; y++) {
			for (int x = 0; x < SIZE; x++) {
				int tier = tiers[partAt(x / 2, y / 2)];
				if (tier >= OPEN) {
					tier = front(x / 2, y / 2) ? OFF : tier - OPEN;
				}
				if (tier < OFF && src[tier == 0 ? 0 : 1] != null) {
					out.setPixelRGBA(x, y, tier == 0 ? src[0].getPixelRGBA(x * src[0].getWidth() / SIZE, y * src[0].getHeight() / SIZE)
							: src[1].getPixelRGBA(x, y + (tier - 1) * SIZE));
				}
			}
		}
		ResourceLocation id = ProjectHeroMod.id("dynamic/hulkbuster_2_plates/" + serial++);
		Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(out));
		return id;
	}

	private static boolean front(int x, int y) {
		for (int[] a : FRONT) {
			if (x >= a[0] && x < a[0] + a[2] && y >= a[1] && y < a[1] + a[3]) {
				return true;
			}
		}
		return false;
	}

	private static int partAt(int x, int y) {
		for (int[] a : AREAS) {
			if (x >= a[0] && x < a[0] + a[2] && y >= a[1] && y < a[1] + a[3]) {
				return a[4];
			}
		}
		return HulkbusterPlates.TORSO;
	}

	private static NativeImage @Nullable [] sources(int kind) {
		if (SOURCES[kind] == null) {
			NativeImage tiers = read(IronManBattleDamage.atlas(SET, kind == 0 ? "" : kind == 1 ? "_glow" : "_hot"));
			if (tiers == null || tiers.getWidth() != SIZE || tiers.getHeight() != SIZE * IronManDamageTiers.MAX_TIER) {
				return null;
			}
			SOURCES[kind] = new NativeImage[] { kind == 2 ? null
					: read(ProjectHeroMod.id("textures/armor/" + SET + (kind == 1 ? "_glowmask" : "") + ".png")), tiers };
		}
		return SOURCES[kind];
	}

	private static @Nullable NativeImage read(ResourceLocation id) {
		try (InputStream in = Minecraft.getInstance().getResourceManager().open(id)) {
			return NativeImage.read(in);
		} catch (java.io.IOException e) {
			ProjectHeroMod.LOGGER.warn("[ProjectHero] could not read {}", id, e);
			return null;
		}
	}

	/** From {@link IronManBattleDamage#releaseAll()}. */
	public static void releaseAll() {
		MADE.values().forEach(Minecraft.getInstance().getTextureManager()::release);
		MADE.clear();
		for (int k = 0; k < SOURCES.length; k++) {
			for (int i = 0; SOURCES[k] != null && i < 2; i++) {
				if (SOURCES[k][i] != null) {
					SOURCES[k][i].close();
				}
			}
			SOURCES[k] = null;
		}
	}

	// ------------------------------------------------------------------ whose suit

	private static int[] tiers(com.projecthero.mod.ironman.HulkbusterHealth.State s, int off) {
		int[] t = new int[HulkbusterPlates.COUNT];
		for (int i = 0; i < t.length; i++) {
			t[i] = i == off ? OFF : s.gone(i) ? IronManDamageTiers.MAX_TIER : IronManDamageTiers.tier(s.fraction());
		}
		return t;
	}

	/** The tiers on {@code wearer} (a player, or a stand with a parked suit at {@code fraction} of its integrity). */
	private static int[] tiers(@Nullable Entity wearer, @Nullable ItemStack piece, float fraction) {
		if (wearer instanceof Player p && HulkbusterPlates.wearing(p)) {
			HulkbusterSwap swap = HulkbusterPlates.swap(p);
			int[] t = tiers(HulkbusterPlates.of(p), swap.active() && swap.part() != HulkbusterPlates.TORSO ? swap.part() : -1);
			if (HulkbusterSwapView.mending(p) == HulkbusterPlates.TORSO) {
				t[HulkbusterPlates.TORSO] = OPEN + (HulkbusterSwapView.lit(p) ? mended(p) : IronManDamageTiers.MAX_TIER);
			}
			return t;
		}
		ItemStack chest = wearer instanceof LivingEntity e ? e.getItemBySlot(EquipmentSlot.CHEST) : piece;
		return tiers(HulkbusterPlates.read(chest, fraction * IronManEnergy.maxIntegrity(SET)), -1);
	}

	/** The plates to draw instead of {@code clean}. */
	public static ResourceLocation plates(@Nullable Entity wearer, @Nullable ItemStack piece, float fraction, ResourceLocation clean) {
		ResourceLocation id = get(0, tiers(wearer, piece, fraction));
		return id == null ? clean : id;
	}

	/** Their lights; null = none lit. */
	public static @Nullable ResourceLocation lights(@Nullable Entity wearer, @Nullable ItemStack piece, float fraction, boolean flicker, ResourceLocation clean) {
		ResourceLocation id = get(flicker ? 2 : 1, tiers(wearer, piece, fraction));
		return id != null ? id : flicker ? null : clean;
	}

	/** How worn {@code p}'s suit looks once the new part is on: a spare already looks like that, so nothing jumps when it locks. */
	private static int mended(Player p) {
		var s = HulkbusterPlates.of(p);
		HulkbusterSwap swap = HulkbusterPlates.swap(p);
		boolean coming = swap.active() && s.gone(swap.part()); // (once it is fitted the 10% are in already)
		return IronManDamageTiers.tier(coming ? com.projecthero.mod.ironman.HulkbusterHealth.afterPod(s.integrity(), s.max()) / s.max() : s.fraction());
	}

	static ResourceLocation fresh(Player p) {
		int[] t = new int[HulkbusterPlates.COUNT];
		java.util.Arrays.fill(t, mended(p));
		ResourceLocation id = get(0, t);
		return id == null ? ProjectHeroMod.id("textures/armor/" + SET + ".png") : id;
	}

	/** Every part wrecked: what drops off. */
	static @Nullable ResourceLocation wrecked() {
		int[] t = new int[HulkbusterPlates.COUNT];
		java.util.Arrays.fill(t, IronManDamageTiers.MAX_TIER);
		return get(0, t);
	}
}
