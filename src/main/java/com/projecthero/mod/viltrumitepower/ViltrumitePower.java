package com.projecthero.mod.viltrumitepower;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

import com.projecthero.mod.hero.HeroTiers;
import com.projecthero.mod.hero.power.PowerToggles;
import com.projecthero.mod.viltrumitepower.data.VpAttachments;
import com.projecthero.mod.viltrumitepower.data.VpState;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 the power Viltrumite Blood gives (docs/VILTRUMITE_POWER_REFERENCE.md): the server-side API. The moves are {@link VpMoves}, the flight
 * and its Momentum {@link VpFlight}, the numbers {@link VpTable}. It never touches the player's skin or armour.
 */
public final class ViltrumitePower {
	public static final String KEY = "viltrumite";
	/** The awakening, tick by tick: the pain, thrown off the ground, caught in the air, done. */
	public static final int LIFT = 70, CATCH = 110, AWAKE = 160;

	private static final ResourceLocation HEALTH_ID = PowerToggles.id("viltrumite_health"), FIST_ID = PowerToggles.id("viltrumite_fist"),
			SPEED_ID = PowerToggles.id("viltrumite_speed"), KNOCKBACK_ID = PowerToggles.id("viltrumite_knockback");
	private static final Map<UUID, Long> LAST_MESSAGE = new ConcurrentHashMap<>();

	private ViltrumitePower() {
	}

	public static void clearSessionState() {
		LAST_MESSAGE.clear();
		VpFlight.clearSessionState();
		VpMoves.clearSessionState();
	}

	static void forget(UUID id) {
		LAST_MESSAGE.remove(id);
		VpFlight.forget(id);
		VpMoves.forget(id);
	}

	// ---------------------------------------------------------------- state

	public static VpState peek(Player p) {
		return p.getAttachedOrElse(VpAttachments.STATE, null);
	}

	public static VpState state(ServerPlayer p) {
		return p.getAttachedOrCreate(VpAttachments.STATE);
	}

	static void edit(ServerPlayer p, Consumer<VpState> change) {
		VpState n = state(p).copy();
		change.accept(n);
		p.setAttached(VpAttachments.STATE, n);
	}

	public static boolean hasPower(Player p) {
		VpState s = peek(p);
		return s != null && s.hasPower;
	}

	/** Client-safe. */
	public static boolean isFlying(Player p) {
		VpState s = peek(p);
		return s != null && s.hasPower && s.flying;
	}

	/** Client-safe. */
	public static boolean awakening(Player p) {
		VpState s = peek(p);
		return s != null && s.hasPower && s.awakenAt > 0L && now(p) - s.awakenAt < AWAKE;
	}

	/** Client-safe. */
	public static boolean relentless(Player p) {
		VpState s = peek(p);
		return s != null && s.hasPower && s.relentless;
	}

	/** Client-safe. */
	public static boolean lastStand(Player p) {
		VpState s = peek(p);
		return s != null && s.hasPower && s.lastStandUntil > now(p);
	}

	/** Client-safe, 0..100. */
	public static float momentum(Player p) {
		VpState s = peek(p);
		return s == null || !s.hasPower ? 0 : s.momentum;
	}

	static long now(Player p) {
		return p.level().getGameTime();
	}

	public static int cooldown(Player p, String id) {
		VpState s = peek(p);
		Long at = s == null ? null : s.readyAt.get(id);
		return at == null ? 0 : (int) Math.max(0L, at - now(p));
	}

	static void cool(ServerPlayer p, String id, int ticks) {
		edit(p, s -> s.readyAt.put(id, now(p) + ticks));
	}

	public static void clearCooldowns(ServerPlayer p) {
		if (hasPower(p)) {
			edit(p, s -> s.readyAt.clear());
		}
	}

	static void anim(ServerPlayer p, int id) {
		edit(p, s -> {
			s.anim = id;
			s.animAt = now(p);
		});
	}

	static void stopAnim(ServerPlayer p, int id) {
		if (state(p).anim == id) {
			edit(p, s -> s.anim = VpAnim.NONE);
		}
	}

	/** He hit someone or was hit: no quick healing for a while. */
	static void fought(ServerPlayer p) {
		if (state(p).foughtAt != now(p)) {
			edit(p, s -> s.foughtAt = now(p));
		}
	}

	static void say(ServerPlayer p, String key, Object... args) {
		long now = now(p);
		Long last = LAST_MESSAGE.get(p.getUUID());
		if (last == null || now - last >= 10 || now < last) {
			LAST_MESSAGE.put(p.getUUID(), now);
			p.displayClientMessage(Component.translatable("message.projecthero.viltrumite." + key, args).withStyle(ChatFormatting.GRAY), true);
		}
	}

	static void sound(ServerPlayer p, SoundEvent s, float volume, float pitch) {
		p.level().playSound(null, p.getX(), p.getY(), p.getZ(), s, SoundSource.PLAYERS, volume, pitch);
	}

	// ---------------------------------------------------------------- strength

	/** What every blow of his is multiplied with (without Momentum, which only the next one gets). */
	public static float damageFactor(Player p) {
		return (relentless(p) ? VpTable.RELENTLESS_DAMAGE : 1f) * (lastStand(p) ? VpTable.LAST_STAND_DAMAGE : 1f);
	}

	/** The share of a hit he takes (1 = not his power). */
	public static double takenFactor(Player p) {
		return !hasPower(p) ? 1.0 : VpTable.TAKEN * (relentless(p) ? VpTable.RELENTLESS_TAKEN : 1f) * (lastStand(p) ? VpTable.LAST_STAND_TAKEN : 1f);
	}

	/** Takes the bar for the blow that lands now: its factor. */
	static float spendMomentum(ServerPlayer p) {
		float m = momentum(p);
		if (m <= 0) {
			return 1f;
		}
		edit(p, s -> s.momentum = 0);
		return VpTable.momentumFactor(m);
	}

	// ---------------------------------------------------------------- the power

	/** The Blood or the command. False when he has it already, or someone else does (unique powers). */
	public static boolean grant(ServerPlayer p) {
		if (hasPower(p) || com.projecthero.mod.hero.ReleaseGate.hidesHero(KEY) || com.projecthero.mod.hero.UniquePowers.refuse(p, KEY)) {
			return false;
		}
		HeroTiers.claimPrimary(p, KEY);
		VpState s = new VpState();
		s.hasPower = true;
		p.setAttached(VpAttachments.STATE, s);
		reconcile(p);
		p.setHealth(p.getMaxHealth());
		p.displayClientMessage(Component.translatable("message.projecthero.viltrumite.acquired").withStyle(ChatFormatting.RED), false);
		return true;
	}

	/** After {@link #grant}, for the Blood: the painful way in. */
	public static void awaken(ServerPlayer p) {
		var advancement = p.getServer().getAdvancements().get(com.projecthero.mod.ProjectHeroMod.id("viltrumite_power"));
		if (advancement != null) {
			p.getAdvancements().award(advancement, "code_trigger");
		}
		edit(p, s -> {
			s.awakenAt = now(p);
			s.anim = VpAnim.AWAKEN;
			s.animAt = now(p);
		});
	}

	public static void revoke(ServerPlayer p) {
		clearTransient(p);
		p.setAttached(VpAttachments.STATE, new VpState());
		reconcile(p);
		forget(p.getUUID());
	}

	/** Death, a new world, leaving: every move ends and he lets go of whoever he carries. */
	public static void clearTransient(ServerPlayer p) {
		VpMoves.stopAll(p);
		VpFlight.stop(p);
		if (hasPower(p)) {
			edit(p, s -> {
				s.anim = VpAnim.NONE;
				s.awakenAt = 0L;
				s.momentum = 0;
				s.heldId = -1;
				s.braceAt = 0L;
				s.lastStandUntil = 0L;
			});
		}
	}

	public static void onPlayerJoin(ServerPlayer p) {
		if (hasPower(p)) {
			clearTransient(p);
			reconcile(p);
		}
	}

	public static void reconcile(ServerPlayer p) {
		if (hasPower(p)) {
			PowerToggles.modifier(p, Attributes.MAX_HEALTH, HEALTH_ID, VpTable.HEALTH, AttributeModifier.Operation.ADD_VALUE);
			PowerToggles.modifier(p, Attributes.ATTACK_DAMAGE, FIST_ID, VpTable.FIST, AttributeModifier.Operation.ADD_VALUE);
			PowerToggles.modifier(p, Attributes.MOVEMENT_SPEED, SPEED_ID, VpTable.SPEED, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
			PowerToggles.modifier(p, Attributes.KNOCKBACK_RESISTANCE, KNOCKBACK_ID, VpTable.KNOCKBACK, AttributeModifier.Operation.ADD_VALUE);
		} else {
			PowerToggles.clearModifier(p, Attributes.MAX_HEALTH, HEALTH_ID);
			PowerToggles.clearModifier(p, Attributes.ATTACK_DAMAGE, FIST_ID);
			PowerToggles.clearModifier(p, Attributes.MOVEMENT_SPEED, SPEED_ID);
			PowerToggles.clearModifier(p, Attributes.KNOCKBACK_RESISTANCE, KNOCKBACK_ID);
		}
		if (p.getHealth() > p.getMaxHealth()) {
			p.setHealth(p.getMaxHealth());
		}
	}

	/** V: Relentless on or off. */
	static void switchRelentless(ServerPlayer p) {
		edit(p, s -> s.relentless = !s.relentless);
		anim(p, VpAnim.SWITCH);
		sound(p, relentless(p) ? SoundEvents.WARDEN_HEARTBEAT : SoundEvents.PLAYER_BREATH, 1f, 0.8f);
		p.displayClientMessage(Component.translatable("message.projecthero.viltrumite.relentless." + (relentless(p) ? "on" : "off"))
				.withStyle(relentless(p) ? ChatFormatting.RED : ChatFormatting.GRAY), true);
	}

	/** Every server tick for every player ({@code AbilityRouter.serverTick}). */
	public static void tick(ServerPlayer p) {
		if (!hasPower(p)) {
			return;
		}
		if (!p.isAlive() || p.isSpectator()) {
			if (state(p).flying || state(p).heldId >= 0 || state(p).awakenAt > 0L) {
				clearTransient(p);
			}
			return;
		}
		if (state(p).awakenAt > 0L) {
			tickAwakening(p);
			return;
		}
		VpFlight.tick(p);
		VpMoves.tick(p);
		tickBody(p);
	}

	private static void tickBody(ServerPlayer p) {
		VpState s = state(p);
		long now = now(p);
		if (p.getHealth() <= p.getMaxHealth() * VpTable.LAST_STAND_AT && s.lastStandUntil <= now && cooldown(p, VpKeys.LAST_STAND) == 0) {
			edit(p, n -> {
				n.lastStandUntil = now + VpTable.LAST_STAND;
				n.readyAt.put(VpKeys.LAST_STAND, now + VpTable.LAST_STAND_CD);
			});
			sound(p, SoundEvents.WARDEN_HEARTBEAT, 2f, 0.6f);
			p.displayClientMessage(Component.translatable("message.projecthero.viltrumite.last_stand").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD), true);
		}
		if (s.relentless || p.getHealth() >= p.getMaxHealth()) {
			return;
		}
		boolean calm = now - s.foughtAt >= VpTable.CALM;
		if (now % (calm ? VpTable.HEAL_EVERY : VpTable.HEAL_FIGHTING) == 0) {
			p.heal(1f);
		}
	}

	/** The Blood takes hold: it burns, the heart takes over, he is thrown off his feet and catches himself in the air. No damage. */
	private static void tickAwakening(ServerPlayer p) {
		int t = (int) (now(p) - state(p).awakenAt);
		var level = p.serverLevel();
		Vec3 mid = p.position().add(0, 1, 0);
		if (t < LIFT) {
			p.setDeltaMovement(0, Math.min(0, p.getDeltaMovement().y), 0);
			p.hurtMarked = true;
			int gap = Math.max(6, 20 - t / 5);
			if (t % gap == 0) {
				sound(p, SoundEvents.WARDEN_HEARTBEAT, 1.6f, 0.7f + t * 0.006f);
				level.sendParticles(ParticleTypes.DAMAGE_INDICATOR, mid.x, mid.y, mid.z, 3, 0.25, 0.4, 0.25, 0.02);
			}
		} else if (t == LIFT) {
			VpFlight.start(p);
			com.projecthero.mod.kryptonian.KryptonianCombat.ring(level, ParticleTypes.CLOUD, p.position().add(0, 0.1, 0), 1.6, 24);
			com.projecthero.mod.kryptonian.KryptonianCombat.shake(level, p.position(), 0.5f, 12, 20);
			sound(p, SoundEvents.WIND_CHARGE_BURST.value(), 1.4f, 0.6f);
			com.projecthero.mod.hero.power.AbilityHelpers.launchSelf(p, new Vec3(0, 1.1, 0));
		} else if (t < CATCH) {
			double up = 0.9 * (1 - (t - LIFT) / (double) (CATCH - LIFT));
			com.projecthero.mod.hero.power.AbilityHelpers.launchSelf(p, new Vec3(0, up, 0));
			level.sendParticles(ParticleTypes.CLOUD, p.getX(), p.getY(), p.getZ(), 1, 0.1, 0.1, 0.1, 0.01);
		} else if (t == CATCH) {
			sound(p, SoundEvents.WARDEN_HEARTBEAT, 2f, 0.5f);
			com.projecthero.mod.hero.power.AbilityHelpers.launchSelf(p, Vec3.ZERO);
		} else if (t >= AWAKE) { // the words come once he sees through his own eyes again
			p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket(
					Component.translatable("message.projecthero.viltrumite.title").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD)));
			p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket(
					Component.translatable("message.projecthero.viltrumite.subtitle").withStyle(ChatFormatting.WHITE)));
			edit(p, s -> {
				s.awakenAt = 0L;
				s.anim = VpAnim.NONE;
			});
		}
		p.resetFallDistance();
	}
}
