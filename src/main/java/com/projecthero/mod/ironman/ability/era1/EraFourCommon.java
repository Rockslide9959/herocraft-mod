package com.projecthero.mod.ironman.ability.era1;

import com.projecthero.mod.ironman.ability.EraOneMk34Access;
import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.nanite.NaniteForm;
import com.projecthero.mod.ironman.nanite.Nanites;
import com.projecthero.mod.ironman.suit.EraFour;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Era IV: what the nanotech suits' moves share -- the thing that is formed at the moment and the nanites in it, and the hooks the
 * suit's core asks (how much a hit is shrugged off, how hard the wearer hits, what still works on an empty suit).
 */
public final class EraFourCommon {
	/** The {@link Nanites} part of whatever a key press formed; one at a time, the next one takes the last one's nanites back. */
	static final String FORM = "form";

	private EraFourCommon() {
	}

	static void initialize() {
		ServerTickEvents.END_SERVER_TICK.register(EraFourCommon::serverTick);
		EraFourExtremis.initialize();
		ExtremisArsenal.initialize();
		ExtremisPlateArsenal.initialize();
		net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.ALLOW_DAMAGE.register((e, source, amount) -> !(e instanceof ServerPlayer p
				&& EraFourGodkiller.drinksLightning(p, source)));
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			ServerPlayer p = handler.getPlayer();
			Nanites.forget(p.getUUID());
			EraFourHold.forget(p);
			EraFourExtremis.forget(p);
			ExtremisArsenal.forget(p);
			ExtremisPlateArsenal.forget(p);
			EraFourBleedingEdge.forget(p);
			EraFourEndoSym.forget(p);
			EndoSymArsenal.forget(p);
			EndoSymMoves.forget(p);
			EraFourModelPrime.forget(p);
			EraFourGodkiller.forget(p);
			GodkillerArsenal.forget(p);
		});
	}

	public static void clearSessionState() {
		Nanites.clearSessionState();
		EraFourHold.clear();
		EraFourExtremis.clear();
		ExtremisArsenal.clear();
		ExtremisPlateArsenal.clear();
		EraFourBleedingEdge.clear();
		EraFourEndoSym.clear();
		EndoSymArsenal.clear();
		EndoSymMoves.clear();
		EraFourModelPrime.clear();
		EraFourGodkiller.clear();
		GodkillerArsenal.clear();
	}

	private static void serverTick(MinecraftServer server) {
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			tick(p);
		}
	}

	/** One tick for this player. Public for the gametests. */
	public static void tick(ServerPlayer p) {
		NaniteForm f = NaniteForm.of(p);
		if (f.kind() != NaniteForm.NONE && (f.over(p.level().getGameTime()) || !EraFour.is(IronManArmor.wornSuitId(p)) || !p.isAlive())) {
			unform(p);
		}
		EraFourHold.tick(p);
		EraFourExtremis.tick(p);
		ExtremisArsenal.tick(p);
		EraFourBleedingEdge.tick(p);
		EraFourEndoSym.tick(p);
		EndoSymArsenal.tick(p);
		EndoSymMoves.tick(p);
		EraFourModelPrime.tick(p);
		EraFourGodkiller.tick(p);
		GodkillerArsenal.tick(p);
	}

	/** Forms {@code kind} out of {@code nanites} for {@code ticks} (0 = until {@link #unform}). Check {@link Nanites#can} first. */
	static void form(ServerPlayer p, int kind, float nanites, int ticks, Vec3 at) {
		Nanites.giveBack(p, FORM);
		Nanites.borrow(p, FORM, nanites);
		p.setAttached(ModAttachments.NANITE_FORM, new NaniteForm(kind, p.level().getGameTime(), ticks, at));
	}

	static void unform(ServerPlayer p) {
		Nanites.giveBack(p, FORM);
		if (NaniteForm.of(p).kind() != NaniteForm.NONE) {
			p.setAttached(ModAttachments.NANITE_FORM, NaniteForm.IDLE);
		}
	}

	/** The body has no nanites left for what is formed: everything falls apart at once. */
	public static void collapse(ServerPlayer p) {
		unform(p);
		EraFourHold.release(p);
		EraFourBleedingEdge.release(p);
		EraFourEndoSym.release(p);
		EndoSymArsenal.release(p);
		EndoSymMoves.release(p);
		EraFourModelPrime.release(p);
		EraFourGodkiller.release(p);
		GodkillerArsenal.release(p);
		IronManArmoury.collapseShield(p);
	}

	/** Bare arms and legs: it protects one Resistance level less ({@code SuitDefence}). */
	public static boolean weakened(ServerPlayer p, String suit) {
		return EraFour.nano(suit) && Nanites.stage(p, suit) == Nanites.STRIPPED;
	}

	/** An empty suit has one repulsor hand left: only its plain blast works. */
	public static boolean worksWhenEmpty(String moveId) {
		String id = moveId == null ? "" : moveId;
		return id.endsWith("_repulsor");
	}

	static boolean wearing(ServerPlayer p, String suit) {
		return EraFour.is(suit) && EraThreeCommon.wearing(p, suit);
	}

	/** Bosses, and whatever else a grab or a pull must not move. */
	static boolean immovable(LivingEntity e) {
		return EraOneMk5Moves.boss(e);
	}

	/** One tick of being pinned: it can't move (a mob can't act either). A boss is only slowed. */
	static void hold(LivingEntity e) {
		if (immovable(e)) {
			e.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, 15, 2, true, false, false));
			return;
		}
		if (e instanceof net.minecraft.world.entity.Mob m && e.tickCount % 5 == 0) {
			EraOneMk34Access.stun(m, 8);
		}
		e.setDeltaMovement(0, Math.min(0, e.getDeltaMovement().y), 0);
		e.hurtMarked = true;
	}

	/** Spikes break out of the ground round {@code at}. */
	static void spikesHit(ServerPlayer p, Vec3 at, double radius, float damage) {
		net.minecraft.server.level.ServerLevel level = p.serverLevel();
		for (LivingEntity e : EraOneMk34Access.around(p, at.add(0, 0.8, 0), radius)) {
			if (EraOneMk34Access.hit(p, e, damage)) {
				EraOneMk34Access.shove(e, at, 0.4, 0.7);
				Vec3 c = EraOneMk34Access.centre(e);
				level.sendParticles(net.minecraft.core.particles.ParticleTypes.CRIT, c.x, c.y, c.z, 12, 0.3, 0.4, 0.3, 0.3);
			}
		}
		EraOneMk34Access.groundRing(level, at, radius, 36);
		EraOneMk34Access.sound(p, net.minecraft.sounds.SoundEvents.TRIDENT_HIT_GROUND, 1.0f, 0.6f);
		EraOneMk34Access.sound(p, com.projecthero.mod.ironman.IronManSounds.CLAP_CLANG, 0.8f, 1.3f);
	}
}
