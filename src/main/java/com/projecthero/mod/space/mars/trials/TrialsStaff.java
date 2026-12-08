package com.projecthero.mod.space.mars.trials;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import com.projecthero.mod.space.mars.api.TrialCast;
import com.projecthero.mod.space.mars.trials.place.TrialsDetail;
import com.projecthero.mod.space.mars.trials.place.TrialsPlan;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/** v0.18.2 Trials of Ares: the people of the prison. They stand where they stand, can't be hurt, and come back if something removes them. */
public final class TrialsStaff {
	private static final String STAFF = "projecthero_trials_staff";

	enum Job {
		WARDEN(TrialCast.Role.GUARD, 0, 7.5, 113.5, 180),
		GUARD_WEST(TrialCast.Role.GUARD, 1, -7.5, 80.5, -90),
		GUARD_EAST(TrialCast.Role.GUARD, 2, 8.5, 80.5, 90),
		QUARTERMASTER(TrialCast.Role.GUARD, 3, -32.5, 102.5, -90),
		PRISONER_1(TrialCast.Role.PRISONER, 0, 30.5, 98.5, 60),
		PRISONER_2(TrialCast.Role.PRISONER, 1, 36.5, 104.5, 120),
		PRISONER_3(TrialCast.Role.PRISONER, 2, 28.5, 107.5, 140),
		PRISONER_4(TrialCast.Role.PRISONER, 3, 39.5, 96.5, 45),
		RULER(TrialCast.Role.RULER, 0, 0, 0, 0);

		final TrialCast.Role role;
		final int variant;
		private final double x, z;
		final float yaw;

		Job(TrialCast.Role role, int variant, double x, double z, float yaw) {
			this.role = role;
			this.variant = variant;
			this.x = x;
			this.z = z;
			this.yaw = yaw;
		}

		Vec3 spot(int slot) {
			Vec3 l = this == RULER ? TrialsDetail.rulerSpot() : new Vec3(x, TrialsPlan.PRISON, z);
			return TrialsPlan.world(slot, l.x, l.y, l.z);
		}

		Component title() {
			String key = role == TrialCast.Role.PRISONER ? "prisoner_" + variant : this == GUARD_WEST || this == GUARD_EAST ? "guard" : name().toLowerCase(Locale.ROOT);
			return Component.translatable("projecthero.trials.staff." + key);
		}
	}

	private static final Map<Integer, Map<Job, Mob>> PEOPLE = new HashMap<>();

	private TrialsStaff() {
	}

	/** Slot-local spots, for the tests. */
	public static java.util.List<Vec3> spots() {
		return java.util.Arrays.stream(Job.values()).map(j -> j.spot(0)).toList();
	}

	static void clearSessionState() {
		PEOPLE.clear();
	}

	/** Every 2 s while somebody of the team is online. */
	static void check(ServerLevel level, TrialTeam t) {
		Map<Job, Mob> people = PEOPLE.computeIfAbsent(t.slot, k -> new HashMap<>());
		for (Job j : Job.values()) {
			Vec3 at = j.spot(t.slot);
			Mob m = people.get(j);
			if (m == null || m.isRemoved() || !m.isAlive()) {
				m = hire(level, j, at);
				if (m == null) {
					continue;
				}
				people.put(j, m);
			} else if (m.distanceToSqr(at) > 1) {
				m.teleportTo(at.x, at.y, at.z);
			}
			// they look at whoever comes near
			Entity near = level.getNearestPlayer(m, 8);
			turn(m, near == null ? j.yaw : (float) Math.toDegrees(Math.atan2(-(near.getX() - m.getX()), near.getZ() - m.getZ())));
		}
	}

	private static void turn(Mob m, float yaw) {
		m.setYRot(yaw);
		m.setYHeadRot(yaw);
		m.yBodyRot = yaw;
	}

	private static Mob hire(ServerLevel level, Job j, Vec3 at) {
		Mob m = level.isLoaded(BlockPos.containing(at)) ? Trials.cast(j.role, level, j.variant) : null;
		if (m == null) {
			return null;
		}
		m.moveTo(at.x, at.y, at.z, j.yaw, 0);
		turn(m, j.yaw);
		m.setNoAi(true);
		m.setInvulnerable(true);
		m.setSilent(true);
		m.setPersistenceRequired();
		m.addTag(TrialsGuard.OURS);
		m.addTag(STAFF);
		m.setCustomName(j.title());
		m.setCustomNameVisible(j == Job.WARDEN || j == Job.QUARTERMASTER);
		TrialsGuard.adopt(m);
		level.addFreshEntity(m);
		return m;
	}

	static void dismiss(int slot) {
		Map<Job, Mob> people = PEOPLE.remove(slot);
		if (people != null) {
			people.values().forEach(Entity::discard);
		}
	}

	private static Job jobOf(int slot, Entity e) {
		for (Map.Entry<Job, Mob> x : PEOPLE.getOrDefault(slot, Map.of()).entrySet()) {
			if (x.getValue() == e) {
				return x.getKey();
			}
		}
		return null;
	}

	static void initialize() {
		AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> entity.getTags().contains(STAFF) ? InteractionResult.FAIL : InteractionResult.PASS);
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> !entity.getTags().contains(STAFF) || source.is(DamageTypes.GENERIC_KILL));
		UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
			if (!(player instanceof ServerPlayer p) || !entity.getTags().contains(STAFF)) {
				return InteractionResult.PASS;
			}
			TrialTeam t = Trials.teamOf(p);
			Job j = t == null ? null : jobOf(t.slot, entity);
			if (hand == InteractionHand.MAIN_HAND && j != null) {
				talk(p, t, j);
			}
			return InteractionResult.SUCCESS;
		});
	}

	private static void talk(ServerPlayer p, TrialTeam t, Job j) {
		switch (j) {
			case WARDEN -> TrialsShop.open(p, t, false);
			case QUARTERMASTER -> TrialsShop.open(p, t, true);
			case GUARD_WEST, GUARD_EAST -> p.displayClientMessage(Component.translatable("projecthero.trials.guard").withStyle(ChatFormatting.RED), true);
			case RULER -> {
			}
			default -> {
				// two of them know the next match, the others how the place works
				String key = j.variant < 2 ? "tip.match_" + t.match + (j.variant == 0 ? "a" : "b") : "tip.any_" + (p.getRandom().nextInt(4) + 1);
				p.sendSystemMessage(Component.literal("<").append(j.title()).append("> ").withStyle(ChatFormatting.GOLD)
						.append(Component.translatable("projecthero.trials." + key).withStyle(ChatFormatting.WHITE)));
				p.playNotifySound(SoundEvents.PIGLIN_AMBIENT, SoundSource.NEUTRAL, 0.7f, 0.7f + j.variant * 0.15f);
			}
		}
	}
}
