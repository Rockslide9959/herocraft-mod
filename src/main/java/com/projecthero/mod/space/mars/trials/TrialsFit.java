package com.projecthero.mod.space.mars.trials;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.adamwarlock.AdamWarlock;
import com.projecthero.mod.arthur.Arthur;
import com.projecthero.mod.beastboy.BeastBoy;
import com.projecthero.mod.doctorfate.DoctorFate;
import com.projecthero.mod.raven.Raven;
import com.projecthero.mod.saiyan.kit.SaiyanKit;
import com.projecthero.mod.sentry.Sentry;
import com.projecthero.mod.shazam.Shazam;
import com.projecthero.mod.spin.Spin;
import com.projecthero.mod.starfire.Starfire;
import com.projecthero.mod.vision.Vision;

import net.fabricmc.fabric.api.attachment.v1.AttachmentType;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** v0.18.2 Trials of Ares: a fighter before a match: healed, fed, powers ready, the bought upgrades on. {@link #strip} takes those off again. */
final class TrialsFit {
	private static final ResourceLocation ID = ProjectHeroMod.id("trials_upgrade");

	private static final List<Consumer<ServerPlayer>> COOLDOWNS = List.of(AdamWarlock::clearCooldowns, Arthur::clearCooldowns, com.projecthero.mod.shangchi.ShangChi::clearCooldowns, com.projecthero.mod.viltrumitepower.ViltrumitePower::clearCooldowns, com.projecthero.mod.asta.Asta::clearCooldowns, BeastBoy::clearCooldowns,
			DoctorFate::clearCooldowns, com.projecthero.mod.doomarmour.DoomArmour::clearCooldowns, com.projecthero.mod.gambit.Gambit::clearCooldowns, Raven::clearCooldowns, com.projecthero.mod.rogue.Rogue::clearCooldowns, Sentry::clearCooldowns, Shazam::clearCooldowns, Spin::clearCooldowns, Starfire::clearCooldowns,
			Vision::clearCooldowns, SaiyanKit::resetCooldowns);

	private TrialsFit() {
	}

	static void ready(ServerPlayer p, TrialTeam.Member m) {
		for (MobEffectInstance e : List.copyOf(p.getActiveEffects())) {
			if (e.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) {
				p.removeEffect(e.getEffect());
			}
		}
		upgrade(p.getAttribute(Attributes.ATTACK_DAMAGE), m.strength * 0.1, Operation.ADD_MULTIPLIED_TOTAL);
		upgrade(p.getAttribute(Attributes.MAX_HEALTH), m.vitality * 4, Operation.ADD_VALUE);
		Abduction.restoreBody(p);
		p.getFoodData().eat(20, 1);
		for (Consumer<ServerPlayer> c : COOLDOWNS) {
			try {
				c.accept(p);
			} catch (RuntimeException e) {
				ProjectHeroMod.LOGGER.warn("[trials] cooldowns", e);
			}
		}
		readyPowers(p);
	}

	private static void upgrade(AttributeInstance a, double by, Operation op) {
		if (a != null) {
			a.removeModifier(ID);
			if (by > 0) {
				a.addTransientModifier(new AttributeModifier(ID, by, op));
			}
		}
	}

	static void strip(ServerPlayer p) {
		upgrade(p.getAttribute(Attributes.ATTACK_DAMAGE), 0, Operation.ADD_VALUE);
		upgrade(p.getAttribute(Attributes.MAX_HEALTH), 0, Operation.ADD_VALUE);
		if (p.getHealth() > p.getMaxHealth()) {
			p.setHealth(p.getMaxHealth());
		}
	}

	/**
	 * The other powers each keep their cooldowns in their own state object, attached to the player. Rather than a method in 60 classes,
	 * this looks through those objects for what is named a cooldown and sets it to "ready". Anything it can't change it leaves alone.
	 */
	@SuppressWarnings({"unchecked", "rawtypes"})
	private static void readyPowers(ServerPlayer p) {
		for (AttachmentType type : attached(p)) {
			Object state = type.identifier().getNamespace().equals(ProjectHeroMod.MOD_ID) ? p.getAttached(type) : null;
			if (state == null || !state.getClass().getName().startsWith("com.projecthero.") || state.getClass().isRecord()) {
				continue;
			}
			try {
				if (clear(state)) {
					p.setAttached(type, state); // tells the HUD
				}
			} catch (ReflectiveOperationException | RuntimeException e) {
				ProjectHeroMod.LOGGER.debug("[trials] cooldowns of {}", type.identifier(), e);
			}
		}
	}

	/** Every attachment on the player. Fabric has no call for that, so it reads the map Fabric keeps in the entity. */
	private static List<AttachmentType<?>> attached(ServerPlayer p) {
		List<AttachmentType<?>> out = new ArrayList<>();
		for (Field f : Entity.class.getDeclaredFields()) {
			if (!Map.class.isAssignableFrom(f.getType()) || !f.getName().toLowerCase(Locale.ROOT).contains("attachments")) {
				continue;
			}
			try {
				f.setAccessible(true);
				if (f.get(p) instanceof Map<?, ?> map) {
					for (Object k : map.keySet()) {
						if (k instanceof AttachmentType<?> t && !out.contains(t)) {
							out.add(t);
						}
					}
				}
			} catch (ReflectiveOperationException | RuntimeException e) {
				ProjectHeroMod.LOGGER.debug("[trials] attachments", e);
			}
		}
		return out;
	}

	private static boolean clear(Object state) throws ReflectiveOperationException {
		boolean any = false;
		for (Field f : state.getClass().getDeclaredFields()) {
			String n = f.getName().toLowerCase(Locale.ROOT);
			if (Modifier.isStatic(f.getModifiers()) || !n.contains("cooldown") && !n.contains("readyat") && !n.equals("ready")) {
				continue;
			}
			f.setAccessible(true);
			boolean fixed = Modifier.isFinal(f.getModifiers());
			if (f.getType() == long.class && !fixed) {
				any |= f.getLong(state) != 0;
				f.setLong(state, 0);
			} else if (f.getType() == int.class && !fixed) {
				any |= f.getInt(state) != 0;
				f.setInt(state, 0);
			} else if (f.get(state) instanceof Map<?, ?> m && !m.isEmpty()) {
				m.clear();
				any = true;
			} else if (f.get(state) instanceof long[] a) {
				Arrays.fill(a, 0);
				any = true;
			} else if (f.get(state) instanceof int[] a) {
				Arrays.fill(a, 0);
				any = true;
			}
		}
		return any;
	}
}
