package com.projecthero.mod.rogue;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.combat.MeleeBonus;
import com.projecthero.mod.hero.HeroTiers;
import com.projecthero.mod.hero.UniquePowers;
import com.projecthero.mod.hero.power.AbilityHelpers;
import com.projecthero.mod.hero.power.PowerToggles;
import com.projecthero.mod.mutant.MutantAwakening;
import com.projecthero.mod.titanshifter.TitanCombat;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2 Rogue (docs/MUTANTS_REFERENCE.md): the one server-side API of the power; nothing else changes {@link RogueState}. Numbers in
 * {@link RogueConfig}, moves in {@link RogueMoves}, what she can steal in {@link RogueSteal}.
 *
 * <p>Two steps. <b>Draining Touch</b> is what the X-Gene gives. <b>Awakened</b> (super strength, toughness, flight) comes after draining
 * {@link RogueConfig#KINDS_NEEDED} kinds of mob and then a nearly beaten boss, and stays with the player for good.
 */
public final class Rogue {
	public static final String KEY = "rogue";
	public static final int GREEN = 0x3FA34D, YELLOW = 0xF2C230, DRAIN = 0xB8F08C;

	private static final ResourceLocation HEALTH_ID = PowerToggles.id("rogue_health"), ATTACK_ID = MeleeBonus.register(PowerToggles.id("rogue_attack")),
			SPEED_ID = PowerToggles.id("rogue_speed"), KNOCKBACK_ID = PowerToggles.id("rogue_knockback"), JUMP_ID = PowerToggles.id("rogue_jump");

	/** Who hits weaker, how much, until when (a player she drained). */
	private record Weak(float factor, long until) {
	}

	private static final Map<UUID, Weak> WEAKENED = new ConcurrentHashMap<>();
	/** The ultimate plays her stolen moves weaker: every hit of hers is multiplied by this meanwhile (server thread only). */
	static float hitScale = 1f;

	private Rogue() {
	}

	static void clearSessionState() {
		WEAKENED.clear();
		RogueMoves.clearSessionState();
		RogueFlight.clearSessionState();
		RogueAbsorb.clearSessionState();
		RogueMemories.clearSessionState();
	}

	// ---------------------------------------------------------------- reading (both sides)

	public static RogueState peek(Player p) {
		return p == null ? null : p.getAttachedOrElse(RogueState.STATE, null);
	}

	public static boolean hasPower(Player p) {
		RogueState s = peek(p);
		return s != null && s.hasPower;
	}

	public static boolean awakened(Player p) {
		RogueState s = peek(p);
		return s != null && s.hasPower && s.awakened;
	}

	/** Index into the {@code {Draining Touch, Awakened}} numbers. */
	static int step(Player p) {
		return awakened(p) ? 1 : 0;
	}

	public static boolean isFlying(Player p) {
		RogueState s = peek(p);
		return s != null && s.hasPower && s.flying;
	}

	public static boolean bare(Player p) {
		RogueState s = peek(p);
		return s != null && s.hasPower && s.bare;
	}

	/** The stolen move on C right now (the selected borrowed move or psyche, else the newest borrowed one), or "". */
	public static String held(Player p) {
		RogueState s = peek(p);
		if (s == null || !s.hasPower) {
			return "";
		}
		if (!s.selected.isEmpty() && has(p, s.selected)) {
			return s.selected;
		}
		for (int i = s.borrowed.size() - 1; i >= 0; i--) {
			if (s.borrowed.get(i).until() > now(p)) {
				return s.borrowed.get(i).id();
			}
		}
		return s.psyches.isEmpty() ? "" : s.psyches.get(0).id();
	}

	/** She holds {@code id}: borrowed and not run out, or a psyche. */
	public static boolean has(Player p, String id) {
		RogueState s = peek(p);
		return s != null && s.hasPower && (borrowed(p, id) != null || s.psyches.stream().anyMatch(x -> x.id().equals(id)));
	}

	/** Her borrowed {@code id} while it lasts, else null. */
	public static RogueState.Borrowed borrowed(Player p, String id) {
		RogueState s = peek(p);
		if (s == null) {
			return null;
		}
		for (RogueState.Borrowed b : s.borrowed) {
			if (b.id().equals(id) && b.until() > now(p)) {
				return b;
			}
		}
		return null;
	}

	public static int psycheCount(Player p) {
		RogueState s = peek(p);
		return s == null ? 0 : s.psyches.size();
	}

	static long now(Player p) {
		return p.level().getGameTime();
	}

	public static int cooldown(Player p, String id) {
		RogueState s = peek(p);
		Long at = s == null ? null : s.readyAt.get(id);
		return at == null ? 0 : (int) Math.max(0L, at - now(p));
	}

	public static boolean isBoss(LivingEntity e) {
		return !(e instanceof Player) && !(e instanceof com.projecthero.mod.targetdummy.TargetDummyEntity)
				&& (e.getMaxHealth() >= RogueConfig.BOSS_MIN_HEALTH || TitanCombat.isBoss(e));
	}

	// ---------------------------------------------------------------- changing

	static void edit(ServerPlayer p, Consumer<RogueState> change) {
		RogueState s = peek(p);
		RogueState n = s == null ? new RogueState() : s.copy();
		change.accept(n);
		p.setAttached(RogueState.STATE, n);
	}

	static void startCooldown(ServerPlayer p, String id, int ticks) {
		edit(p, s -> s.readyAt.put(id, now(p) + ticks));
	}

	public static void clearCooldowns(ServerPlayer p) {
		if (hasPower(p)) {
			edit(p, s -> s.readyAt.clear());
		}
	}

	/** False if they already are Rogue, or unique powers give her to someone else. */
	public static boolean grant(ServerPlayer p) {
		if (hasPower(p) || com.projecthero.mod.hero.ReleaseGate.hidesHero(KEY) || UniquePowers.refuse(p, KEY)) { // v0.18.2: ReleaseGate
			return false;
		}
		HeroTiers.claimPrimary(p, KEY);
		edit(p, s -> {
			s.hasPower = true;
			s.bare = false;
			s.readyAt.clear();
		});
		reconcile(p);
		p.setHealth(p.getMaxHealth());
		p.displayClientMessage(Component.translatable("message.projecthero.rogue.acquired").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD), false);
		p.displayClientMessage(Component.translatable(awakened(p) ? "message.projecthero.rogue.hint_awakened" : "message.projecthero.rogue.hint",
				RogueConfig.KINDS_NEEDED).withStyle(ChatFormatting.GRAY), false);
		com.projecthero.mod.grave.GraveboundCurse.award(p, "rogue/rogue");
		return true;
	}

	/** Keeps the awakening and its progress. */
	public static void revoke(ServerPlayer p) {
		if (!hasPower(p)) {
			return;
		}
		stopAll(p);
		edit(p, s -> {
			s.hasPower = false;
			s.borrowed.clear();
			s.offer.clear();
			s.readyAt.clear();
		});
		reconcile(p);
	}

	/** A death, a new world, leaving: the move and the flight end. What she stole stays (a death drops it). */
	static void stopAll(ServerPlayer p) {
		if (hasPower(p)) {
			RogueMoves.end(p);
			RogueFlight.stop(p);
		}
	}

	/** A death: every borrowed move goes (the psyches stay). */
	static void dropStolen(ServerPlayer p) {
		if (hasPower(p) && !peek(p).borrowed.isEmpty()) {
			edit(p, s -> s.borrowed.clear());
		}
	}

	static void dropBorrowed(ServerPlayer p, String id) {
		edit(p, s -> {
			s.borrowed.removeIf(b -> b.id().equals(id));
			if (s.selected.equals(id)) {
				s.selected = "";
			}
		});
	}

	// ---------------------------------------------------------------- the second awakening

	/** She finished draining {@code victim}; {@code healthShare} is what it had left when she grabbed it. Public for the tests. */
	public static void drained(ServerPlayer p, LivingEntity victim, float healthShare) {
		if (awakened(p) || victim instanceof Player || victim instanceof com.projecthero.mod.targetdummy.TargetDummyEntity) {
			return;
		}
		if (isBoss(victim)) {
			int have = peek(p).kinds.size();
			if (have < RogueConfig.KINDS_NEEDED) {
				say(p, "message.projecthero.rogue.boss_early", ChatFormatting.GRAY, have, RogueConfig.KINDS_NEEDED);
			} else if (healthShare > RogueConfig.BOSS_HEALTH_SHARE) {
				say(p, "message.projecthero.rogue.boss_healthy", ChatFormatting.GRAY, Math.round(RogueConfig.BOSS_HEALTH_SHARE * 100));
			} else {
				say(p, "message.projecthero.rogue.boss_total", ChatFormatting.GOLD);
			}
			return;
		}
		String kind = BuiltInRegistries.ENTITY_TYPE.getKey(victim.getType()).toString();
		if (peek(p).kinds.size() >= RogueConfig.KINDS_NEEDED || peek(p).kinds.contains(kind)) {
			return;
		}
		edit(p, s -> s.kinds.add(kind));
		int have = peek(p).kinds.size();
		p.displayClientMessage(Component.translatable("message.projecthero.rogue.kind", victim.getType().getDescription(), have, RogueConfig.KINDS_NEEDED)
				.withStyle(ChatFormatting.GREEN), false);
		if (have == RogueConfig.KINDS_NEEDED) {
			p.displayClientMessage(Component.translatable("message.projecthero.rogue.need_boss", Math.round(RogueConfig.BOSS_HEALTH_SHARE * 100))
					.withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), false);
		}
	}

	/** v0.18.5: she Totally Drained a boss. After 10 kinds that is the Ms. Marvel moment. Public for the tests. */
	public static void totalDrainedBoss(ServerPlayer p, LivingEntity boss) {
		if (awakened(p) || !isBoss(boss)) {
			return;
		}
		int have = peek(p).kinds.size();
		if (have < RogueConfig.KINDS_NEEDED) {
			say(p, "message.projecthero.rogue.boss_early", ChatFormatting.GRAY, have, RogueConfig.KINDS_NEEDED);
		} else {
			awaken(p);
		}
	}

	public static void awaken(ServerPlayer p) {
		if (!hasPower(p) || awakened(p)) {
			return;
		}
		edit(p, s -> s.awakened = true);
		reconcile(p);
		p.setHealth(p.getMaxHealth());
		ServerLevel level = p.serverLevel();
		Vec3 c = p.position().add(0, 1, 0);
		level.sendParticles(MutantAwakening.dust(YELLOW, 2f), c.x, c.y, c.z, 90, 1.2, 1.0, 1.2, 0);
		level.sendParticles(MutantAwakening.dust(GREEN, 2f), c.x, c.y, c.z, 60, 0.8, 1.2, 0.8, 0);
		level.sendParticles(ParticleTypes.GUST_EMITTER_LARGE, c.x, c.y, c.z, 1, 0, 0, 0, 0);
		sound(p, SoundEvents.TOTEM_USE, 0.8f, 0.8f);
		sound(p, SoundEvents.WARDEN_SONIC_BOOM, 0.6f, 1.4f);
		for (LivingEntity e : AbilityHelpers.enemiesAround(p, c, 6)) {
			AbilityHelpers.knockbackFrom(e, p.position(), 1.2);
		}
		p.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("message.projecthero.rogue.awakened").withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD)));
		p.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("message.projecthero.rogue.awakened_sub").withStyle(ChatFormatting.GREEN)));
		p.displayClientMessage(Component.translatable("message.projecthero.rogue.hint_awakened").withStyle(ChatFormatting.GRAY), false);
		com.projecthero.mod.grave.GraveboundCurse.award(p, "rogue/awakened");
	}

	// ---------------------------------------------------------------- hits

	/** A hit of her own; true if it landed. */
	public static boolean hit(ServerPlayer p, LivingEntity target, float amount) {
		return hit(p, target, amount, p.damageSources().playerAttack(p)) > 0f;
	}

	/** Returns the health (and absorption) it took; a landed hit another power swallowed counts as a little. */
	public static float hit(ServerPlayer p, LivingEntity target, float amount, DamageSource source) {
		if (target == null || !HeroTargets.canHarm(p, target)) {
			return 0f;
		}
		float before = com.projecthero.mod.ironman.HulkbusterShield.vitality(target) + target.getAbsorptionAmount();
		amount = amount * hitScale + RogueMoves.counter(p);
		boolean landed = AbilityHelpers.hurtBurst(p, target, source, Math.min(RogueConfig.MAX_HIT, amount * boost(p)));
		float took = before - com.projecthero.mod.ironman.HulkbusterShield.vitality(target) - target.getAbsorptionAmount();
		return took > 0f ? took : landed ? 0.01f : 0f;
	}

	/** The strongest strength she borrowed, on her own hits. */
	static float boost(Player p) {
		RogueState s = peek(p);
		float best = 1f;
		if (s != null) {
			for (RogueState.Borrowed b : s.borrowed) {
				RogueSteal.Stolen st = RogueSteal.byId(b.id());
				if (st != null && b.until() > now(p)) {
					best = Math.max(best, st.boost());
				}
			}
		}
		return best;
	}

	/** {@code fill} 0, 1, 2: the 1st, 2nd or 3rd time she filled a meter on them; each robbed player hits weaker. */
	static void weaken(LivingEntity victim, int fill) {
		float f = RogueConfig.WEAKENED_FACTORS[Math.min(fill, RogueConfig.WEAKENED_FACTORS.length - 1)];
		WEAKENED.put(victim.getUUID(), new Weak(f, victim.level().getGameTime() + RogueConfig.WEAKENED_TICKS));
	}

	/** What the hits of {@code dealer} are multiplied by ({@code RogueWeakenedMixin}). */
	public static float outgoing(LivingEntity dealer) {
		Weak w = WEAKENED.isEmpty() ? null : WEAKENED.get(dealer.getUUID());
		return w != null && w.until > dealer.level().getGameTime() ? w.factor : 1f;
	}

	// ---------------------------------------------------------------- the body

	static void reconcile(ServerPlayer p) {
		boolean on = hasPower(p);
		int i = step(p);
		mod(p, on, Attributes.MAX_HEALTH, HEALTH_ID, RogueConfig.HEALTH_BONUS[i], Operation.ADD_VALUE);
		mod(p, on, Attributes.ATTACK_DAMAGE, ATTACK_ID, RogueConfig.MELEE_BONUS[i], Operation.ADD_VALUE);
		mod(p, on, Attributes.MOVEMENT_SPEED, SPEED_ID, RogueConfig.SPEED_BONUS[i], Operation.ADD_MULTIPLIED_BASE);
		mod(p, on, Attributes.KNOCKBACK_RESISTANCE, KNOCKBACK_ID, RogueConfig.KNOCKBACK_RESIST[i], Operation.ADD_VALUE);
		mod(p, on, Attributes.JUMP_STRENGTH, JUMP_ID, RogueConfig.JUMP_BONUS[i], Operation.ADD_MULTIPLIED_BASE);
		if (p.getHealth() > p.getMaxHealth()) {
			p.setHealth(p.getMaxHealth());
		}
	}

	private static void mod(ServerPlayer p, boolean on, Holder<Attribute> attribute, ResourceLocation id, double amount, Operation op) {
		if (on && amount != 0) {
			PowerToggles.modifier(p, attribute, id, amount, op);
		} else {
			PowerToggles.clearModifier(p, attribute, id);
		}
	}

	public static void tick(ServerPlayer p) {
		RogueState s = peek(p);
		if (s == null || !s.hasPower) {
			return;
		}
		if (p.tickCount % 20 == 0) {
			reconcile(p);
			RogueMoves.bareSkin(p);
		}
		for (RogueState.Borrowed b : s.borrowed) {
			if (b.until() <= now(p)) {
				say(p, "message.projecthero.rogue.faded", ChatFormatting.GRAY, RogueSteal.name(b.id()));
				dropBorrowed(p, b.id());
				break;
			}
		}
		if (!s.offer.isEmpty() && s.offerUntil <= now(p)) {
			edit(p, n -> n.offer.clear());
		}
		RogueAbsorb.tick(p);
		RogueFlight.tick(p);
		RogueMoves.tick(p);
	}

	static void say(ServerPlayer p, String key, ChatFormatting colour, Object... args) {
		p.displayClientMessage(Component.translatable(key, args).withStyle(colour), true);
	}

	static void sound(ServerPlayer p, SoundEvent sound, float volume, float pitch) {
		p.level().playSound(null, p.getX(), p.getY(), p.getZ(), sound, SoundSource.PLAYERS, volume, pitch);
	}
}
