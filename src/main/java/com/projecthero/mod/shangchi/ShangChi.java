package com.projecthero.mod.shangchi;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.hero.HeroTiers;
import com.projecthero.mod.hero.power.AbilityHelpers;
import com.projecthero.mod.hero.power.PowerToggles;
import com.projecthero.mod.shangchi.data.ShangAttachments;
import com.projecthero.mod.shangchi.data.ShangState;
import com.projecthero.mod.shangchi.rings.Rings;
import com.projecthero.mod.supersoldier.SuperSoldier;
import com.projecthero.mod.supersoldier.SuperSoldierConfig;

import net.fabricmc.fabric.api.tag.convention.v2.ConventionalEntityTypeTags;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Shang-Chi and the Ten Rings: the server-side API of the power (docs/SHANG_CHI_DESIGN.md). The rings themselves are
 * {@link Rings}, the moves {@link ShangMoves}, what the Ring Wheel makes {@link RingConstructs}, the numbers {@link ShangTable}.
 */
public final class ShangChi {
	public static final String KEY = "shang_chi";

	private static final ResourceLocation HEALTH_ID = PowerToggles.id("shang_chi_health"), SPEED_ID = PowerToggles.id("shang_chi_speed"),
			JUMP_ID = PowerToggles.id("shang_chi_jump"), SAFE_FALL_ID = PowerToggles.id("shang_chi_safe_fall"), KNOCKBACK_ID = PowerToggles.id("shang_chi_knockback"),
			ATTACK_SPEED_ID = PowerToggles.id("shang_chi_attack_speed"), FIST_ID = com.projecthero.mod.combat.MeleeBonus.register(PowerToggles.id("shang_chi_fist"));
	/** The test version's natural armour, which he no longer has: taken off again. */
	private static final ResourceLocation OLD_ARMOUR_ID = PowerToggles.id("shang_chi_armour"), OLD_TOUGHNESS_ID = PowerToggles.id("shang_chi_toughness");
	private static final Map<UUID, Long> LAST_MESSAGE = new ConcurrentHashMap<>();

	private ShangChi() {
	}

	public static void clearSessionState() {
		com.projecthero.mod.shangchi.dojo.DojoStructure.reset();
		LAST_MESSAGE.clear();
		Rings.clearSessionState();
		ShangMoves.clearSessionState();
		RingConstructs.clearSessionState();
		com.projecthero.mod.shangchi.temple.MasterTrial.clearSessionState();
		com.projecthero.mod.shangchi.temple.TempleMaster.clearSessionState();
		com.projecthero.mod.shangchi.temple.MasterArena.clearSessionState();
	}

	static void forget(UUID id) {
		LAST_MESSAGE.remove(id);
		Rings.forget(id);
		ShangMoves.forget(id);
		RingConstructs.forget(id);
	}

	// ---------------------------------------------------------------- state

	public static ShangState peek(Player p) {
		return p.getAttachedOrElse(ShangAttachments.STATE, null);
	}

	public static ShangState state(ServerPlayer p) {
		return p.getAttachedOrCreate(ShangAttachments.STATE);
	}

	static void edit(ServerPlayer p, java.util.function.Consumer<ShangState> change) {
		ShangState n = state(p).copy();
		change.accept(n);
		p.setAttached(ShangAttachments.STATE, n);
	}

	public static void sawScene(ServerPlayer p, int scene) {
		edit(p, s -> s.scenes |= 1 << scene);
	}

	/** The colour the rings take when he gets them. */
	public static void firstColour(ServerPlayer p, int rgb) {
		edit(p, s -> s.ringColour = rgb);
	}

	public static boolean hasPower(Player p) {
		ShangState s = peek(p);
		return s != null && s.hasPower;
	}

	/** The Ten Rings are his (on his arms, or out). Client-safe. */
	public static boolean hasRings(Player p) {
		ShangState s = peek(p);
		return s != null && s.hasPower && s.rings;
	}

	/** He can use them now: his, on (H), and not held still by the temple master. Else his keys are the martial artist's. Client-safe. */
	public static boolean ringed(Player p) {
		return hasRings(p) && !peek(p).sealed && peek(p).on;
	}

	/** The temple master's court: his rings hold still in there ({@code false}: they answer him again). */
	public static void seal(ServerPlayer p, boolean sealed) {
		if (hasPower(p) && state(p).sealed != sealed) {
			clearTransient(p);
			edit(p, s -> s.sealed = sealed);
		}
	}

	static long now(Player p) {
		return p.level().getGameTime();
	}

	/** Shift+X: running through the air. Client-safe. */
	public static boolean stepping(Player p) {
		ShangState s = peek(p);
		return s != null && s.hasPower && s.stepsUntil > now(p);
	}

	/** Z held. Client-safe. */
	public static boolean charging(Player p) {
		ShangState s = peek(p);
		return s != null && s.hasPower && s.palmStart > 0L;
	}

	public static int cooldown(Player p, String id) {
		ShangState s = peek(p);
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

	/** Plays clip {@code id} on him. */
	static void anim(ServerPlayer p, int id) {
		edit(p, s -> {
			s.anim = id;
			s.animAt = now(p);
			if (!ShangAnim.calm(id)) {
				s.foughtAt = now(p);
			}
		});
	}

	static void stopAnim(ServerPlayer p, int id) {
		if (state(p).anim == id) {
			edit(p, s -> {
				s.anim = ShangAnim.NONE;
				s.foughtAt = now(p);
			});
		}
	}

	static void say(ServerPlayer p, String key, Object... args) {
		long now = now(p);
		Long last = LAST_MESSAGE.get(p.getUUID());
		if (last == null || now - last >= 10 || now < last) {
			LAST_MESSAGE.put(p.getUUID(), now);
			p.displayClientMessage(Component.translatable("message.projecthero.shang_chi." + key, args).withStyle(ChatFormatting.GRAY), true);
		}
	}

	static void sound(ServerPlayer p, SoundEvent s, float volume, float pitch) {
		sound(p.serverLevel(), p.position(), s, volume, pitch);
	}

	static void sound(ServerLevel level, Vec3 at, SoundEvent s, float volume, float pitch) {
		level.playSound(null, at.x, at.y, at.z, s, SoundSource.PLAYERS, volume, pitch);
	}

	// ---------------------------------------------------------------- hits

	/** Too big to grab, cage or throw: a boss, or 150+ health. */
	public static boolean isBoss(LivingEntity e) {
		return e.getType().is(ConventionalEntityTypeTags.BOSSES) || e.getMaxHealth() >= 150f;
	}

	/** May be held, pulled or thrown (never a boss; players only while the server lets powers hold them). */
	public static boolean canHold(ServerPlayer p, LivingEntity e) {
		return HeroTargets.canHarm(p, e) && !isBoss(e) && AbilityHelpers.isValidGrabTarget(e, p);
	}

	/**
	 * The share of a hit he takes, moves aside (user: "remove all damage resistances besides given him level 1 resistance and upon getting the
	 * rings he gets 30% damage shrug instead of resistance level 1"): all of it before the rings are his ({@link #resistance} is what he has
	 * then), {@link ShangTable#RINGS_TAKEN} from then on, wherever the rings are. His outfits change nothing here.
	 */
	public static float damageTaken(Player p) {
		return hasRings(p) ? ShangTable.RINGS_TAKEN : 1f;
	}

	/** Resistance I until the rings are his, then never ours again: one or the other, never both. Every tick, and the moment that changes. */
	private static void resistance(ServerPlayer p) {
		if (hasPower(p) && !hasRings(p)) {
			SuperSoldier.passiveResistance(p);
			return;
		}
		MobEffectInstance cur = p.getEffect(MobEffects.DAMAGE_RESISTANCE);
		if (cur != null && cur.isAmbient() && !cur.isVisible() && cur.showIcon() && cur.getAmplifier() == SuperSoldierConfig.PASSIVE_RESISTANCE_AMPLIFIER
				&& !cur.isInfiniteDuration() && cur.getDuration() <= SuperSoldierConfig.PASSIVE_RESISTANCE_TICKS) { // (a beacon's shows its swirl, a potion's isn't ambient)
			p.removeEffect(MobEffects.DAMAGE_RESISTANCE);
		}
	}

	/** A punch's share: all ten rings on his arms hit in full, bare arms {@link ShangTable#EMPTY_ARMS}. Public for the tests. */
	public static float armWeight(int onArms) {
		return ShangTable.EMPTY_ARMS + (1f - ShangTable.EMPTY_ARMS) * onArms / 10f;
	}

	/** The flash where his rings strike something, in his colour, for everyone near. */
	public static void flash(ServerPlayer p, Vec3 at, float power) {
		flash(p, RingColour.of(p), at, power);
	}

	/** The same for anyone's rings ({@code who} tells who is near enough to see it). */
	public static void flash(net.minecraft.world.entity.Entity who, int colour, Vec3 at, float power) {
		var msg = new com.projecthero.mod.shangchi.network.ShangFlashPayload(colour, (float) at.x, (float) at.y, (float) at.z, power);
		java.util.Set<ServerPlayer> to = new java.util.HashSet<>(net.fabricmc.fabric.api.networking.v1.PlayerLookup.tracking(who));
		if (who instanceof ServerPlayer self) {
			to.add(self);
		}
		for (ServerPlayer o : to) {
			if (net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.canSend(o, com.projecthero.mod.shangchi.network.ShangFlashPayload.TYPE)) {
				net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(o, msg);
			}
		}
	}

	/** One of his blows or rings lands ({@code amount} in full). */
	public static boolean hit(ServerPlayer p, LivingEntity e, float amount) {
		if (e == null || !HeroTargets.canHarm(p, e)) {
			return false;
		}
		float dmg = Math.min(60f, amount) * (ringed(p) ? com.projecthero.mod.shangchi.item.ShangOutfitItem.ringDamage(p) : 1f); // (his four-piece set)
		if (!AbilityHelpers.hurtBurst(p, e, p.damageSources().playerAttack(p), dmg)) {
			return false;
		}
		Vec3 mid = e.position().add(0, e.getBbHeight() * 0.6, 0), to = p.getEyePosition().subtract(mid);
		if (ringed(p)) {
			flash(p, mid.add(to.lengthSqr() < 1.0e-4 ? Vec3.ZERO : to.normalize().scale(e.getBbWidth() * 0.45)), Math.min(1.2f, 0.15f + dmg / 40f));
		}
		return true;
	}

	// ---------------------------------------------------------------- the power

	/** The martial artist's three lessons learned, or the command: the kung fu, no rings yet. False if he already is Shang-Chi (or someone else is). */
	public static boolean grant(ServerPlayer p) {
		if (hasPower(p) || com.projecthero.mod.hero.ReleaseGate.hidesHero(KEY) || com.projecthero.mod.hero.UniquePowers.refuse(p, KEY)) {
			return false;
		}
		HeroTiers.claimPrimary(p, KEY);
		ShangState s = new ShangState();
		s.ringColour = RingColour.of(p);
		s.hasPower = true;
		p.setAttached(ShangAttachments.STATE, s);
		Rings.reset(p);
		reconcile(p);
		p.setHealth(p.getMaxHealth());
		anim(p, ShangAnim.BOW);
		sound(p, SoundEvents.BELL_BLOCK, 0.8f, 0.9f);
		title(p, "title", "subtitle");
		p.displayClientMessage(Component.translatable("message.projecthero.shang_chi.acquired").withStyle(ChatFormatting.GOLD), false);
		return true;
	}

	/** The Ten Rings go onto his arms. False if he isn't Shang-Chi, or has them. */
	public static boolean giveRings(ServerPlayer p) {
		if (!hasPower(p) || hasRings(p)) {
			return false;
		}
		clearTransient(p);
		int first = RingColour.of(p) == RingColour.ORANGE ? RingColour.COLOURS[p.getRandom().nextInt(RingColour.COLOURS.length)] : RingColour.of(p); // (one he picked before stays)
		edit(p, s -> {
			s.ringColour = first;
			s.rings = true;
			s.on = true;
			s.pileIn = "";
			s.readyAt.clear();
		});
		resistance(p);
		anim(p, ShangAnim.CALL);
		sound(p, SoundEvents.BEACON_ACTIVATE, 0.5f, 0.7f);
		sound(p, SoundEvents.CHAIN_PLACE, 1f, 0.8f);
		title(p, "rings_title", "rings_subtitle");
		p.displayClientMessage(Component.translatable("message.projecthero.shang_chi.rings_acquired").withStyle(ChatFormatting.GOLD), false);
		return true;
	}

	private static void title(ServerPlayer p, String big, String small) {
		p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket(
				Component.translatable("message.projecthero.shang_chi." + big).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)));
		p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket(
				Component.translatable("message.projecthero.shang_chi." + small).withStyle(ChatFormatting.RED)));
	}

	public static void revoke(ServerPlayer p) {
		clearTransient(p);
		ShangState none = new ShangState();
		none.ringColour = RingColour.of(p);
		p.setAttached(ShangAttachments.STATE, none);
		Rings.reset(p);
		com.projecthero.mod.shangchi.rings.RingHeaps.remove(p);
		reconcile(p);
		forget(p.getUUID());
	}

	/** Death, a new world, leaving: every move ends and all ten rings are back where he keeps them (his arms, away, or their heap). */
	public static void clearTransient(ServerPlayer p) {
		ShangMoves.forget(p.getUUID());
		RingConstructs.forget(p.getUUID());
		Rings.reset(p);
		if (hasPower(p)) {
			edit(p, s -> {
				s.anim = ShangAnim.NONE;
				s.sealed = false; // (the master seals them again if he still is in the court)
				s.palmStart = 0L;
				s.counterUntil = 0L;
				s.stepsUntil = 0L;
				s.comboStep = 0;
			});
		}
	}

	public static void onPlayerJoin(ServerPlayer p) {
		if (hasPower(p)) {
			com.projecthero.mod.shangchi.rings.RingHeaps.put(p);
			clearTransient(p);
			reconcile(p);
		}
	}

	public static void reconcile(ServerPlayer p) {
		PowerToggles.clearModifier(p, Attributes.ARMOR, OLD_ARMOUR_ID);
		PowerToggles.clearModifier(p, Attributes.ARMOR_TOUGHNESS, OLD_TOUGHNESS_ID);
		if (hasPower(p)) {
			PowerToggles.modifier(p, Attributes.MAX_HEALTH, HEALTH_ID, ShangTable.HEALTH, AttributeModifier.Operation.ADD_VALUE);
			PowerToggles.modifier(p, Attributes.MOVEMENT_SPEED, SPEED_ID, SuperSoldierConfig.SPEED_BONUS, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
			PowerToggles.modifier(p, Attributes.JUMP_STRENGTH, JUMP_ID, SuperSoldier.jumpModifier(SuperSoldierConfig.JUMP_BLOCKS), AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
			PowerToggles.modifier(p, Attributes.SAFE_FALL_DISTANCE, SAFE_FALL_ID, SuperSoldierConfig.SAFE_FALL_BONUS, AttributeModifier.Operation.ADD_VALUE);
			PowerToggles.modifier(p, Attributes.KNOCKBACK_RESISTANCE, KNOCKBACK_ID, SuperSoldierConfig.KNOCKBACK_RESISTANCE, AttributeModifier.Operation.ADD_VALUE);
			PowerToggles.modifier(p, Attributes.ATTACK_SPEED, ATTACK_SPEED_ID, SuperSoldierConfig.ATTACK_SPEED_BONUS, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
			com.projecthero.mod.combat.MeleeBonus.fist(p, FIST_ID, SuperSoldierConfig.MELEE);
		} else {
			PowerToggles.clearModifier(p, Attributes.MAX_HEALTH, HEALTH_ID);
			PowerToggles.clearModifier(p, Attributes.MOVEMENT_SPEED, SPEED_ID);
			PowerToggles.clearModifier(p, Attributes.JUMP_STRENGTH, JUMP_ID);
			PowerToggles.clearModifier(p, Attributes.SAFE_FALL_DISTANCE, SAFE_FALL_ID);
			PowerToggles.clearModifier(p, Attributes.KNOCKBACK_RESISTANCE, KNOCKBACK_ID);
			PowerToggles.clearModifier(p, Attributes.ATTACK_SPEED, ATTACK_SPEED_ID);
			com.projecthero.mod.combat.MeleeBonus.clear(p, FIST_ID);
			resistance(p);
			SuperSoldier.clearPassive(p, MobEffects.REGENERATION, SuperSoldierConfig.PASSIVE_REGEN_AMPLIFIER);
			SuperSoldier.clearPassive(p, MobEffects.MOVEMENT_SPEED, SuperSoldierConfig.PASSIVE_SPEED_AMPLIFIER);
		}
		if (p.getHealth() > p.getMaxHealth()) {
			p.setHealth(p.getMaxHealth());
		}
	}

	// ---------------------------------------------------------------- H

	/** H: the rings off, on again, or back from their heap. False when he can't now. */
	public static boolean toggle(ServerPlayer p) {
		if (!hasRings(p) || state(p).sealed || !p.isAlive() || p.isSpectator()) {
			return false;
		}
		ShangState s = state(p);
		ShangMoves.breakOff(p);
		if (s.on) {
			RingConstructs.forget(p.getUUID());
			Rings.away(p);
			edit(p, n -> n.on = false);
			anim(p, ShangAnim.RINGS_OFF);
			sound(p, SoundEvents.CHAIN_BREAK, 0.8f, 1.3f);
			sound(p, SoundEvents.AMETHYST_BLOCK_RESONATE, 0.8f, 0.8f);
			return true;
		}
		if (s.pileIn.isEmpty()) {
			Rings.on(p);
			anim(p, ShangAnim.RINGS_ON);
			sound(p, SoundEvents.AMETHYST_BLOCK_RESONATE, 0.8f, 1.2f);
		} else {
			Vec3 at = new Vec3(s.pileX, s.pileY, s.pileZ);
			if (s.pileIn.equals(p.level().dimension().location().toString())) {
				Rings.pickUp(p, at);
				sound(p.serverLevel(), at, SoundEvents.CHAIN_BREAK, 1f, 1.1f);
			} else {
				Rings.callFrom(p, at, 1);
			}
			com.projecthero.mod.shangchi.rings.RingHeaps.remove(p);
			anim(p, ShangAnim.CALL);
			sound(p, SoundEvents.TRIDENT_RETURN, 0.8f, 0.8f);
		}
		edit(p, n -> {
			n.on = true;
			n.pileIn = "";
		});
		return true;
	}

	/** Shift + H held: all ten fly to where he looks and fall in a heap; they lie there till he calls them. */
	public static boolean drop(ServerPlayer p) {
		if (!ringed(p) || !p.isAlive() || p.isSpectator()) {
			return false;
		}
		if (Rings.onArms(p) < com.projecthero.mod.shangchi.rings.RingsState.COUNT) {
			ShangMoves.breakOff(p);
			Rings.recall(p, 0);
			say(p, "no_rings", 10);
			return false;
		}
		Vec3 eye = p.getEyePosition(), to = Rings.stop(p, eye, eye.add(p.getLookAngle().scale(24)));
		Vec3 spot = RingConstructs.groundUnder(p, to.add(0, 0.1, 0), 40);
		if (spot == null) {
			say(p, "no_ground");
			return false;
		}
		ShangMoves.breakOff(p);
		int fly = Rings.drop(p, spot);
		edit(p, n -> {
			n.on = false;
			n.pileIn = p.level().dimension().location().toString();
			n.pileX = spot.x;
			n.pileY = spot.y;
			n.pileZ = spot.z;
		});
		com.projecthero.mod.shangchi.rings.RingHeaps.put(p);
		anim(p, ShangAnim.THROW);
		sound(p, SoundEvents.CHAIN_BREAK, 1f, 1.1f);
		ServerLevel level = p.serverLevel();
		for (int k = 0; k < 10; k++) {
			float pitch = 1.1f + p.getRandom().nextFloat() * 0.7f;
			ShangMoves.later(p, fly - 10 + k, () -> sound(level, spot, SoundEvents.CHAIN_FALL, 0.8f, pitch));
		}
		return true;
	}

	/** Every server tick for every player ({@code AbilityRouter.serverTick}). */
	public static void tick(ServerPlayer p) {
		if (!hasPower(p)) {
			return;
		}
		if (!p.isAlive() || p.isSpectator()) {
			if (!Rings.still(p)) {
				clearTransient(p);
			}
			return;
		}
		resistance(p);
		// the rest of the Super Soldier's passives, to the letter
		SuperSoldier.passiveEffect(p, MobEffects.REGENERATION, SuperSoldierConfig.PASSIVE_REGEN_AMPLIFIER);
		SuperSoldier.passiveEffect(p, MobEffects.MOVEMENT_SPEED, SuperSoldierConfig.PASSIVE_SPEED_AMPLIFIER);
		ShangMoves.tick(p);
		if (hasRings(p)) {
			RingConstructs.tick(p);
			Rings.tick(p);
		}
	}
}
