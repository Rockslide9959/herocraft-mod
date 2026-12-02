package com.projecthero.mod.cyborg;

import java.util.UUID;

import org.joml.Vector3f;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.cyborg.data.CyborgOriginState;
import com.projecthero.mod.cyborg.data.CyborgState;
import com.projecthero.mod.cyborg.entity.CrudeMotherBoxEntity;
import com.projecthero.mod.cyborg.entity.CyborgEntities;
import com.projecthero.mod.hero.power.PowerToggles;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 Cyborg revamp (user): the <b>crude Mother Box</b> origin. Anyone can craft the crude, unstable copy; using it (at any
 * health) blows it up in their hands:
 * <ol>
 *   <li><b>The blast</b> -- a big explosion that breaks no block and harms no one (creatures round him are only thrown).</li>
 *   <li><b>Maimed</b> ({@link CyborgOriginState#MAIMED}) -- in a blocky, stylised way: no legs, the arms half length, just the
 *       chest, dripping blood; he crawls, slowly, can't fight, use items or powers, and his sight pulses dark and blurred with his
 *       heartbeat (client {@code CyborgOriginClient}). The sequence itself never hurts him; anything else still can.</li>
 *   <li><b>The box</b> -- thrown clear by the blast, it lies on the ground as an entity ({@link CrudeMotherBoxEntity}), whirring,
 *       sparking and arcing, faster and faster.</li>
 *   <li><b>The pull</b> ({@link CyborgOriginState#PULL}, {@link CyborgConfig#CRUDE_PULL_DELAY} after the blast) -- it shoots
 *       energy tendrils to wherever he crawled, latches on and drags itself across the ground to him.</li>
 *   <li><b>The build</b> ({@link CyborgOriginState#BUILD}, {@link CyborgConfig#CRUDE_BUILD_TICKS}) -- he has the power from here
 *       (his kit waits, {@link Cyborg#changing}); the box builds the Cyborg body onto him a texel at a time: the legs re-form, the
 *       arms complete, the chest plates close, the head plate and the eye light come on last. His sight clears; the box merges
 *       into his chest.</li>
 * </ol>
 * <b>Never stuck</b>: logging out, a dimension change or a missing box puts a new box beside him and the sequence carries on; dying
 * rebuilds him on respawn; and {@link CyborgConfig#CRUDE_MAX_TICKS} after the blast he is granted the power however it went. The
 * one-Primary rule is the same as every origin (checked before the blast, claimed at the build).
 */
public final class CyborgOrigin {
	private static final ResourceLocation SLOW_ID = PowerToggles.id("cyborg_maimed_slow");
	private static final ResourceLocation JUMP_ID = PowerToggles.id("cyborg_maimed_jump");
	public static final DustParticleOptions BLOOD = new DustParticleOptions(new Vector3f(0.55f, 0.02f, 0.03f), 1.1f);

	private CyborgOrigin() {
	}

	static void clearSessionState() {
		// no static state: the sequence lives in the player's attachment and the box entity
	}

	public static CyborgOriginState state(Player p) {
		CyborgOriginState s = p.getAttachedOrElse(ModAttachments.CYBORG_ORIGIN, null);
		return s == null ? CyborgOriginState.EMPTY : s;
	}

	private static void save(ServerPlayer p, CyborgOriginState s) {
		p.setAttached(ModAttachments.CYBORG_ORIGIN, s);
	}

	/** In the sequence at all (client-safe). */
	public static boolean active(Player p) {
		return state(p).active();
	}

	/** Blown apart and crawling: no fighting, no items, no powers (client-safe). The legs come back early in the build. */
	public static boolean maimed(Player p) {
		CyborgOriginState s = state(p);
		if (s.maimed()) {
			return true;
		}
		return s.phase() == CyborgOriginState.BUILD && buildProgress(p, 0f) < CyborgConfig.BUILD_LEGS_END;
	}

	/** Can't act: the whole sequence, the build included (client-safe). */
	public static boolean helpless(Player p) {
		return active(p);
	}

	/** How far the build is, 0..1 (0 before it). Client-safe. */
	public static float buildProgress(Player p, float partial) {
		CyborgOriginState s = state(p);
		if (s.phase() != CyborgOriginState.BUILD || p.level() == null) {
			return 0f;
		}
		return Mth.clamp((p.level().getGameTime() - s.phaseStart() + partial) / CyborgConfig.CRUDE_BUILD_TICKS, 0f, 1f);
	}

	/** 0..1 through the 10 s wait for the tendrils (the box's whir and his heartbeat quicken). Client-safe. */
	public static float urgency(Player p, float partial) {
		CyborgOriginState s = state(p);
		if (!s.active() || p.level() == null) {
			return 0f;
		}
		return Mth.clamp((p.level().getGameTime() - s.blastAt() + partial) / CyborgConfig.CRUDE_PULL_DELAY, 0f, 1f);
	}

	// ---------------------------------------------------------------- starting it (the crude Mother Box item)

	/** Using a crude Mother Box. True if it went off (the item is used up). */
	public static boolean begin(ServerPlayer p) {
		if (Cyborg.hasPower(p)) {
			p.displayClientMessage(Component.translatable("message.projecthero.crude_mother_box.already").withStyle(ChatFormatting.GRAY), true);
			return false;
		}
		if (active(p) || !p.isAlive() || p.isSpectator()) {
			return false;
		}
		if (com.projecthero.mod.hero.UniquePowers.refuse(p, Cyborg.KEY)) {
			return false;
		}
		ServerLevel level = (ServerLevel) p.level();
		long now = level.getGameTime();
		blast(p);
		save(p, new CyborgOriginState(CyborgOriginState.MAIMED, now, now, ""));
		applyMaimed(p);
		p.stopUsingItem();
		p.setSprinting(false);
		// thrown clear: the box lands a couple of blocks away
		double a = level.random.nextDouble() * Math.PI * 2;
		Vec3 throwVel = new Vec3(Math.cos(a) * 0.45, 0.45, Math.sin(a) * 0.45);
		spawnBox(p, p.position().add(0, 0.9, 0), throwVel);
		p.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("message.projecthero.crude_mother_box.title")
				.withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD)));
		p.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("message.projecthero.crude_mother_box.subtitle")
				.withStyle(ChatFormatting.GRAY)));
		return true;
	}

	/** The crude box going off: a big blast that breaks nothing and harms no one -- creatures round him are only thrown. */
	private static void blast(ServerPlayer p) {
		ServerLevel level = (ServerLevel) p.level();
		Vec3 c = p.position().add(0, 1.0, 0);
		level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, c.x, c.y, c.z, 2, 0.3, 0.2, 0.3, 0);
		level.sendParticles(ParticleTypes.EXPLOSION, c.x, c.y, c.z, 16, 1.8, 0.9, 1.8, 0.1);
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 90, 1.4, 1.1, 1.4, 0.8);
		level.sendParticles(Cyborg.BLUE_BIG, c.x, c.y, c.z, 40, 1.2, 1.0, 1.2, 0.0);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, c.x, c.y, c.z, 40, 1.6, 0.9, 1.6, 0.05);
		level.sendParticles(BLOOD, c.x, c.y - 0.4, c.z, 30, 0.6, 0.3, 0.6, 0.0);
		level.playSound(null, c.x, c.y, c.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 4.0f, 0.6f);
		level.playSound(null, c.x, c.y, c.z, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 1.2f, 1.4f);
		level.playSound(null, c.x, c.y, c.z, SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 1.6f, 0.5f);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(CyborgConfig.CRUDE_BLAST_RADIUS),
				e -> e != p && e.isAlive() && !e.isSpectator())) {
			Vec3 away = e.position().subtract(p.position());
			double d = away.length();
			if (d > CyborgConfig.CRUDE_BLAST_RADIUS) {
				continue;
			}
			double scale = 1.0 - d / (CyborgConfig.CRUDE_BLAST_RADIUS + 1.0);
			Vec3 push = (d < 1.0e-3 ? new Vec3(0, 0, 1) : away.normalize()).scale(CyborgConfig.CRUDE_BLAST_PUSH * scale).add(0, 0.55 * scale, 0);
			e.push(push.x, push.y, push.z);
			e.hurtMarked = true;
		}
	}

	private static void applyMaimed(ServerPlayer p) {
		PowerToggles.modifier(p, Attributes.MOVEMENT_SPEED, SLOW_ID, CyborgConfig.MAIMED_SLOW, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
		PowerToggles.modifier(p, Attributes.JUMP_STRENGTH, JUMP_ID, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
	}

	private static void clearMaimed(ServerPlayer p) {
		PowerToggles.clearModifier(p, Attributes.MOVEMENT_SPEED, SLOW_ID);
		PowerToggles.clearModifier(p, Attributes.JUMP_STRENGTH, JUMP_ID);
	}

	// ---------------------------------------------------------------- the box

	private static CrudeMotherBoxEntity spawnBox(ServerPlayer p, Vec3 at, Vec3 vel) {
		ServerLevel level = (ServerLevel) p.level();
		CrudeMotherBoxEntity box = new CrudeMotherBoxEntity(CyborgEntities.CRUDE_MOTHER_BOX, level);
		box.setOwner(p);
		box.moveTo(at.x, at.y, at.z, level.random.nextFloat() * 360f, 0f);
		box.setDeltaMovement(vel);
		level.addFreshEntity(box);
		save(p, state(p).withBox(box.getUUID().toString()));
		return box;
	}

	/** The box that belongs to {@code p} in his level, if it is there. */
	public static CrudeMotherBoxEntity box(ServerPlayer p) {
		String id = state(p).box();
		if (id.isEmpty()) {
			return null;
		}
		try {
			Entity e = ((ServerLevel) p.level()).getEntity(UUID.fromString(id));
			return e instanceof CrudeMotherBoxEntity b && b.isAlive() ? b : null;
		} catch (IllegalArgumentException ex) {
			return null;
		}
	}

	/** Whether {@code box} is still the one {@code owner}'s sequence wants (else it should go). */
	public static boolean wants(ServerPlayer owner, CrudeMotherBoxEntity box) {
		CyborgOriginState s = state(owner);
		return s.active() && box.getUUID().toString().equals(s.box()) && owner.level() == box.level() && owner.isAlive();
	}

	/** The box reached him: the tendrils pull it in and it starts building. */
	public static void reached(ServerPlayer p) {
		if (state(p).phase() == CyborgOriginState.PULL) {
			startBuild(p);
		}
	}

	// ---------------------------------------------------------------- tick (from Cyborg.tick, before its power check)

	public static void tick(ServerPlayer p) {
		CyborgOriginState s = p.getAttachedOrElse(ModAttachments.CYBORG_ORIGIN, null);
		if (s == null || !s.active()) {
			return;
		}
		if (!p.isAlive()) {
			return; // dying: the respawn rebuilds him (onRespawn)
		}
		ServerLevel level = (ServerLevel) p.level();
		long now = level.getGameTime();
		if (now - s.blastAt() > CyborgConfig.CRUDE_MAX_TICKS || now < s.blastAt()) {
			finish(p); // the safety net: never stuck
			return;
		}
		if (s.phase() == CyborgOriginState.BUILD) {
			tickBuild(p, s, now);
			return;
		}
		// maimed (lying there / being reached for)
		if (p.tickCount % 20 == 0) {
			applyMaimed(p);
		}
		if (p.isSprinting()) {
			p.setSprinting(false);
		}
		if (p.isUsingItem()) {
			p.stopUsingItem();
		}
		CrudeMotherBoxEntity box = box(p);
		if (box == null) {
			// relogged, changed dimension, or the box went missing: a new one turns up beside him
			double a = level.random.nextDouble() * Math.PI * 2;
			box = spawnBox(p, p.position().add(Math.cos(a) * 2.5, 0.6, Math.sin(a) * 2.5), Vec3.ZERO);
		}
		float urgency = urgency(p, 0f);
		// his heartbeat, quickening; blood dripping from the stumps
		int beat = Math.max(8, Math.round(Mth.lerp(urgency, 24f, 10f)));
		if ((now - s.blastAt()) % beat == 0) {
			level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 0.9f, 0.9f + 0.3f * urgency);
		}
		if (now % 3 == 0) {
			level.sendParticles(BLOOD, p.getX(), p.getY() + 0.25, p.getZ(), 2, 0.25, 0.08, 0.25, 0.0);
		}
		if (s.phase() == CyborgOriginState.MAIMED && now - s.blastAt() >= CyborgConfig.CRUDE_PULL_DELAY) {
			save(p, s.withPhase(CyborgOriginState.PULL, now));
			box.reachOut();
		}
	}

	private static void startBuild(ServerPlayer p) {
		ServerLevel level = (ServerLevel) p.level();
		long now = level.getGameTime();
		if (!Cyborg.hasPower(p) && !Cyborg.grantRebuilt(p)) {
			abort(p);
			return;
		}
		save(p, state(p).withPhase(CyborgOriginState.BUILD, now));
		level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.4f, 0.6f);
		level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ANVIL_USE, SoundSource.PLAYERS, 0.8f, 0.6f);
	}

	private static void tickBuild(ServerPlayer p, CyborgOriginState s, long now) {
		ServerLevel level = (ServerLevel) p.level();
		if (!Cyborg.hasPower(p)) {
			// relogged mid-build before the grant stuck, or revoked: grant now
			if (!Cyborg.grantRebuilt(p)) {
				abort(p);
				return;
			}
		}
		float t = Mth.clamp((now - s.phaseStart()) / (float) CyborgConfig.CRUDE_BUILD_TICKS, 0f, 1f);
		if (t >= CyborgConfig.BUILD_LEGS_END) {
			clearMaimed(p); // he can stand again; the rest of the build still holds him (his kit waits)
		} else if (p.tickCount % 20 == 0) {
			applyMaimed(p);
		}
		CrudeMotherBoxEntity box = box(p);
		if (box == null) {
			box = spawnBox(p, p.position().add(0, 0.6, 0), Vec3.ZERO);
		}
		box.attach();
		// assembly: sparks where the stage is building, metal sounds, the blue hum rising
		double y = t < CyborgConfig.BUILD_LEGS_END ? 0.4 : t < CyborgConfig.BUILD_ARMS_END ? 1.1 : t < CyborgConfig.BUILD_CHEST_END ? 1.2 : 1.6;
		if (now % 2 == 0) {
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.getX(), p.getY() + y, p.getZ(), 4, 0.3, 0.25, 0.3, 0.12);
			level.sendParticles(Cyborg.BLUE, p.getX(), p.getY() + y, p.getZ(), 2, 0.3, 0.25, 0.3, 0.0);
		}
		long age = now - s.phaseStart();
		if (age % 9 == 0) {
			level.playSound(null, p.getX(), p.getY(), p.getZ(), age % 18 == 0 ? SoundEvents.ANVIL_PLACE : SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS,
					0.35f, 1.4f + 0.5f * t);
		}
		if (age % 20 == 0) {
			level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BEACON_AMBIENT, SoundSource.PLAYERS, 1.0f, 0.8f + 0.8f * t);
		}
		for (float edge : new float[] { CyborgConfig.BUILD_LEGS_END, CyborgConfig.BUILD_ARMS_END, CyborgConfig.BUILD_CHEST_END }) {
			if (age == Math.round(edge * CyborgConfig.CRUDE_BUILD_TICKS)) {
				level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ARMOR_EQUIP_NETHERITE.value(), SoundSource.PLAYERS, 1.0f, 0.8f);
				level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.PISTON_EXTEND, SoundSource.PLAYERS, 0.8f, 0.7f);
			}
		}
		if (t >= 1f) {
			finish(p);
		}
	}

	/** The end (or the safety net): he is Cyborg, the box is gone into his chest, his sight is clear. */
	public static void finish(ServerPlayer p) {
		CyborgOriginState s = state(p);
		if (!s.active()) {
			return;
		}
		CrudeMotherBoxEntity box = box(p);
		if (box != null) {
			box.discard();
		}
		clearMaimed(p);
		save(p, CyborgOriginState.EMPTY);
		if (!Cyborg.hasPower(p) && !Cyborg.grantRebuilt(p)) {
			return; // refused (another Unique holder took it meanwhile): he is simply whole again
		}
		// the build is done: the eye lights, systems online
		CyborgState cs = Cyborg.state(p);
		if (cs.animId == CyborgState.ANIM_REBUILD) {
			CyborgState n = cs.copy();
			n.animId = CyborgState.ANIM_NONE;
			n.formChangeAt = 0L;
			p.setAttached(ModAttachments.CYBORG_STATE, n);
		}
		ServerLevel level = (ServerLevel) p.level();
		level.sendParticles(Cyborg.BLUE_BIG, p.getX(), p.getY() + 1.2, p.getZ(), 30, 0.3, 0.2, 0.3, 0.0);
		level.sendParticles(ParticleTypes.FLASH, p.getX(), p.getY() + 1.2, p.getZ(), 1, 0, 0, 0, 0);
		level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1.4f, 1.2f);
		level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.PLAYERS, 1.0f, 1.4f);
		p.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("message.projecthero.cyborg.title")
				.withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD)));
		p.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("message.projecthero.crude_mother_box.rebuilt")
				.withStyle(ChatFormatting.GRAY)));
		p.displayClientMessage(Component.translatable("message.projecthero.cyborg.acquired").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD), false);
		p.displayClientMessage(Component.translatable("message.projecthero.cyborg.acquired_hint").withStyle(ChatFormatting.GRAY), false);
	}

	/** Refused at the build (one-Primary / Unique rules): he is put back together as he was. */
	private static void abort(ServerPlayer p) {
		CrudeMotherBoxEntity box = box(p);
		if (box != null) {
			box.discard();
		}
		clearMaimed(p);
		save(p, CyborgOriginState.EMPTY);
	}

	// ---------------------------------------------------------------- lifecycle

	/** Death mid-sequence: the box goes; the respawn rebuilds him. */
	public static void onDeath(ServerPlayer p) {
		if (!active(p)) {
			return;
		}
		CrudeMotherBoxEntity box = box(p);
		if (box != null) {
			box.discard();
		}
	}

	/** Respawned mid-sequence: the box finds him at once and builds him. */
	public static void onRespawn(ServerPlayer p) {
		CyborgOriginState s = state(p);
		if (!s.active()) {
			return;
		}
		save(p, new CyborgOriginState(CyborgOriginState.PULL, p.level().getGameTime(), p.level().getGameTime() - CyborgConfig.CRUDE_PULL_DELAY, ""));
		startBuild(p);
	}

	/** Back from a logout mid-sequence: the build (if it had started) is done; otherwise a new box turns up (tick). */
	public static void onJoin(ServerPlayer p) {
		CyborgOriginState s = state(p);
		if (!s.active()) {
			return;
		}
		if (s.phase() == CyborgOriginState.BUILD) {
			finish(p);
			return;
		}
		save(p, s.withBox(""));
		applyMaimed(p);
	}

	/** Logging out / changing dimension: the box in the old place goes (a new one turns up next tick). */
	public static void dropBox(ServerPlayer p) {
		if (!active(p)) {
			return;
		}
		CrudeMotherBoxEntity box = box(p);
		if (box != null) {
			box.discard();
		}
		save(p, state(p).withBox(""));
	}

	/** Nothing in the sequence itself hurts him (the box's own arcs and the blast). */
	public static boolean blocksDamage(ServerPlayer p, DamageSource source) {
		return active(p) && source.getDirectEntity() instanceof CrudeMotherBoxEntity;
	}
}
