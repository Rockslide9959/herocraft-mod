package com.projecthero.mod.dinocharge.zord;

import com.projecthero.mod.beamclash.BeamClash;
import com.projecthero.mod.dinocharge.DinoCharge;
import com.projecthero.mod.dinocharge.Energem;
import com.projecthero.mod.dinocharge.RangerCombat;
import com.projecthero.mod.dinocharge.Rangers;
import com.projecthero.mod.dinocharge.entity.ZordStrikeEntity.Kind;
import com.projecthero.mod.hero.AbilitySlot;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7: the Megazord's moves. Pilot: R arm combo (v0.18.8: left arm, right arm, both -- each with its formation weapon: Tricera
 * drill, Raptor blade, Stego shield bash or the Para blaster's bolt), G T-Rex roar beam (3 s, BeamClash), X stomp shockwave, hold C
 * guard (front hits x0.3, up to 4 s), Shift+Z "Dino Charge Megazord Final Strike" (48, 60 in Super Charge; v0.18.7 A tier, was 85), Shift + hold Z
 * split. Riders: R their Zord's assist. Particles only -- no block is changed.
 */
public final class MegazordActions {
	public static final int GUARD_MAX = 80;
	public static final int BEAM_TICKS = 60;
	public static final int FINAL_TICKS = 80;

	private MegazordActions() {
	}

	static void handle(ServerPlayer player, MegazordEntity mz, AbilitySlot slot, boolean pressed, boolean shift) {
		if (slot == AbilitySlot.SLOT_5 && pressed && shift) {
			Zords.dismount(player);
			return;
		}
		if (!mz.isActive()) {
			return;
		}
		boolean pilot = mz.isPilot(player);
		if (slot == AbilitySlot.SLOT_5) {
			if (pressed) {
				switchArms(player, mz);
			}
			return;
		}
		if (pilot && slot == AbilitySlot.SLOT_6) {
			if (pressed) {
				startGuard(player, mz);
			} else {
				endGuard(mz);
			}
			return;
		}
		if (!pressed) {
			return;
		}
		if (!pilot) {
			if (slot == AbilitySlot.SLOT_1) {
				assist(player, mz);
			}
			return;
		}
		switch (slot) {
			case SLOT_1 -> start(player, mz, ZordMoves.MZ_SWORD);
			case SLOT_2 -> start(player, mz, ZordMoves.MZ_BEAM);
			case SLOT_3 -> start(player, mz, ZordMoves.MZ_STOMP);
			default -> {
			}
		}
	}

	/**
	 * v0.18.8 (user: "the arm Megazord players control which mode the arms are in"): a V tap aboard switches YOUR Zord's arm between
	 * its weapon and a regular hand. The pilot (the T-Rex body) switches any arm whose Ranger is not aboard (demo Zords, or a Ranger
	 * who got off). One second per switch (the arm's fold / unfold clip).
	 */
	static void switchArms(ServerPlayer player, MegazordEntity mz) {
		boolean any = false;
		Component said = null;
		for (boolean left : new boolean[] { true, false }) {
			java.util.UUID owner = mz.armOwner(left);
			boolean mine = owner != null && owner.equals(player.getUUID()) && !mz.isPilot(player);
			boolean ownerAboard = false;
			for (net.minecraft.world.entity.Entity e : mz.getPassengers()) {
				if (owner != null && e.getUUID().equals(owner) && !mz.isPilot(e)) {
					ownerAboard = true;
				}
			}
			boolean pilotsIt = mz.isPilot(player) && !ownerAboard;
			if (!mine && !pilotsIt) {
				continue;
			}
			any = true;
			if (mz.armSwitching(left)) {
				continue;
			}
			boolean hand = !mz.armHand(left);
			mz.setArmHand(left, hand);
			Kind k = left ? mz.formation().left : mz.formation().right;
			Component one = Component.translatable("message.projecthero.dinocharge.mz_arm_switched",
					Component.translatable(left ? "hud.projecthero.dinocharge.mz_arm_left" : "hud.projecthero.dinocharge.mz_arm_right"),
					Component.translatable(armFormKey(k, hand)));
			said = said == null ? one : Component.empty().append(said).append("   ").append(one);
			sound(mz, hand ? SoundEvents.PISTON_CONTRACT : SoundEvents.PISTON_EXTEND, 2.5f, 0.6f);
			sound(mz, SoundEvents.ARMOR_EQUIP_NETHERITE.value(), 2.0f, hand ? 0.7f : 0.5f);
		}
		if (said != null) {
			player.displayClientMessage(said.copy().withStyle(ChatFormatting.GOLD), true);
		}
		if (!any) {
			player.displayClientMessage(Component.translatable("message.projecthero.dinocharge.mz_arm_not_yours").withStyle(ChatFormatting.GRAY), true);
		}
	}

	/** The lang key of an arm's current form: projecthero.dinocharge.arm.<zord>.weapon or the shared .hand. */
	public static String armFormKey(Kind k, boolean hand) {
		return hand ? "projecthero.dinocharge.arm.hand" : "projecthero.dinocharge.arm." + MegazordFormation.armName(k) + ".weapon";
	}

	private static boolean ready(ServerPlayer player, MegazordEntity mz, int move) {
		int left = mz.cooldownLeft(move);
		if (left > 0) {
			player.displayClientMessage(Component.translatable("message.projecthero.dinocharge.zord_cooldown",
					Component.translatable("projecthero.dinocharge.zord_move." + ZordMoves.MZ_IDS[move]), (left + 19) / 20).withStyle(ChatFormatting.GRAY), true);
			return false;
		}
		return true;
	}

	private static int cd(ServerPlayer player, int move) {
		int c = ZordMoves.MZ_COOLDOWN[move];
		return DinoCharge.superCharged(player) ? Math.round(c * DinoCharge.SUPER_COOLDOWN) : c;
	}

	private static void start(ServerPlayer player, MegazordEntity mz, int move) {
		if (mz.runMove >= 0 || !ready(player, mz, move)) {
			return;
		}
		mz.setCooldown(move, cd(player, move));
		mz.runMove = move;
		mz.runAge = 0;
		mz.runHits.clear();
		switch (move) {
			case ZordMoves.MZ_SWORD -> mz.play("sword_combo");
			case ZordMoves.MZ_BEAM -> {
				mz.play("roar_beam");
				mz.setFlag(MegazordEntity.FLAG_BEAM, true);
				sound(mz, SoundEvents.ENDER_DRAGON_GROWL, 3.0f, 0.6f);
			}
			case ZordMoves.MZ_STOMP -> mz.play("stomp");
			case ZordMoves.MZ_FINAL -> {
				mz.play("final_strike");
				mz.setFlag(MegazordEntity.FLAG_FINAL, true);
			}
			default -> {
			}
		}
	}

	/** Shift+Z tap from the pilot. */
	static void finalStrike(ServerPlayer pilot, MegazordEntity mz) {
		if (!mz.isActive()) {
			return;
		}
		if (mz.runMove < 0 && ready(pilot, mz, ZordMoves.MZ_FINAL)) {
			start(pilot, mz, ZordMoves.MZ_FINAL);
			pilot.serverLevel().getServer().getPlayerList().broadcastSystemMessage(
					Component.translatable("message.projecthero.dinocharge.mz_final_call", pilot.getDisplayName()).withStyle(ChatFormatting.GOLD), false);
		}
	}

	private static void startGuard(ServerPlayer player, MegazordEntity mz) {
		if (mz.runMove >= 0 || mz.hasFlag(MegazordEntity.FLAG_GUARD) || !ready(player, mz, ZordMoves.MZ_GUARD)) {
			return;
		}
		mz.setFlag(MegazordEntity.FLAG_GUARD, true);
		mz.guardSince = mz.level().getGameTime();
		sound(mz, SoundEvents.ARMOR_EQUIP_NETHERITE.value(), 2.0f, 0.6f);
	}

	private static void endGuard(MegazordEntity mz) {
		if (mz.hasFlag(MegazordEntity.FLAG_GUARD)) {
			mz.setFlag(MegazordEntity.FLAG_GUARD, false);
			mz.setCooldown(ZordMoves.MZ_GUARD, ZordMoves.MZ_COOLDOWN[ZordMoves.MZ_GUARD]);
		}
	}

	// ---------------------------------------------------------------- running

	static void tickRunning(MegazordEntity mz) {
		if (mz.hasFlag(MegazordEntity.FLAG_GUARD) && mz.level().getGameTime() - mz.guardSince > GUARD_MAX) {
			endGuard(mz);
		}
		if (mz.runMove < 0) {
			return;
		}
		ServerPlayer pilot = mz.getControllingPassenger() instanceof ServerPlayer p ? p : null;
		if (pilot == null) {
			stop(mz);
			return;
		}
		int age = ++mz.runAge;
		ServerLevel sl = pilot.serverLevel();
		Energem red = Energem.RED_ENERGEM;
		switch (mz.runMove) {
			case ZordMoves.MZ_SWORD -> {
				// v0.18.8: on the clip's beats -- left arm (0.35 s), right arm (0.8 s), both (1.3 s, each at 0.6x so the beat is ~1.2x)
				MegazordFormation f = mz.formation();
				if (age == 7) {
					armStrike(pilot, mz, sl, f.left, true, 1f);
				} else if (age == 16) {
					armStrike(pilot, mz, sl, f.right, false, 1f);
				} else if (age == 26) {
					if (mz.armHand(true) && mz.armHand(false)) {
						grab(pilot, mz, sl); // both hands: grab and slam instead
					} else {
						armStrike(pilot, mz, sl, f.left, true, 0.6f);
						armStrike(pilot, mz, sl, f.right, false, 0.6f);
					}
					ZordFx.shake(mz, 0.5f, 8, 30);
				}
				if (age >= 32) {
					stop(mz);
				}
			}
			case ZordMoves.MZ_BEAM -> {
				// jaw open by 0.5 s; the beam runs 0.5 s - 2.6 s
				if (age >= 10 && age <= 52) {
					Vec3 from = mz.beamOrigin();
					Vec3 dir = pilot.getLookAngle();
					mz.setBeamDir(dir);
					double range = 40;
					BeamClash.report(pilot, from, dir, range, 1.6f, red.glow() & 0xFFFFFF);
					Vec3 end = from.add(dir.scale(range));
					ZordFx.line(sl, from, end, red, 2.6f, 1.0);
					sl.sendParticles(ParticleTypes.FLAME, end.x, end.y, end.z, 6, 0.6, 0.6, 0.6, 0.05);
					if (age % 4 == 0) {
						for (LivingEntity e : ZordCombat.line(pilot, mz, from, end, 1.8)) {
							ZordCombat.hit(pilot, e, from, ZordMoves.MZ_DAMAGE[ZordMoves.MZ_BEAM], 0.3, 0.0, ZordCombat.TIER_MOVE, red);
							e.igniteForSeconds(3f);
						}
						ZordFx.shake(mz, 0.2f, 5, 24);
					}
				}
				if (age >= BEAM_TICKS) {
					stop(mz);
				}
			}
			case ZordMoves.MZ_STOMP -> {
				if (age == 14) {
					Vec3 c = mz.position();
					for (LivingEntity e : ZordCombat.around(pilot, mz, c, 12)) {
						ZordCombat.hit(pilot, e, c, ZordMoves.MZ_DAMAGE[ZordMoves.MZ_STOMP], 2.0, 0.8, ZordCombat.TIER_MOVE, red);
					}
					sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, c.x, c.y + 0.5, c.z, 1, 0, 0, 0, 0);
					sound(mz, SoundEvents.GENERIC_EXPLODE.value(), 3.0f, 0.5f);
					ZordFx.shake(mz, 0.9f, 18, 50);
				}
				if (age >= 14 && age <= 26 && (age - 14) % 4 == 0) {
					ZordFx.wave(mz, mz.position(), 14, (age - 14) / 4, 4, red);
				}
				if (age >= 28) {
					stop(mz);
				}
			}
			case ZordMoves.MZ_FINAL -> finalTick(pilot, mz, sl, age);
			default -> stop(mz);
		}
	}

	/**
	 * v0.18.8: one arm's hit in the combo, by the Zord that makes that arm. Tricera: a narrow drill thrust that reaches far;
	 * Raptor: a wide blade sweep; Stego: a shield bash that throws enemies back; Para: a blaster bolt along the pilot's aim.
	 */
	private static void armStrike(ServerPlayer pilot, MegazordEntity mz, ServerLevel sl, Kind kind, boolean left, float mul) {
		float dmg = ZordMoves.MZ_DAMAGE[ZordMoves.MZ_SWORD] * mul;
		double side = left ? 3.6 : -3.6;
		Vec3 hand = mz.local(side, 8, 4);
		Energem en = Zords.energemOf(kind);
		if (mz.armSwitching(left)) {
			return; // mid-fold: no hit from this arm
		}
		if (mz.armHand(left)) {
			// v0.18.8: the regular arm -- a heavy punch straight ahead
			for (LivingEntity e : ZordCombat.cone(pilot, mz, mz.local(side * 0.5, 6, 0), mz.forward(), 10, 30)) {
				ZordCombat.hit(pilot, e, mz.position(), dmg, 2.0, 0.5, ZordCombat.TIER_MOVE, en);
			}
			Vec3 t = mz.local(side * 0.6, 8, 9);
			sl.sendParticles(ParticleTypes.EXPLOSION, t.x, t.y, t.z, 2, 1.0, 1.0, 1.0, 0);
			sl.sendParticles(ZordFx.dust(en, 2.6f), t.x, t.y, t.z, 16, 1.2, 1.2, 1.2, 0);
			sound(mz, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 3.0f, 0.5f);
			sound(mz, SoundEvents.GENERIC_EXPLODE.value(), 1.2f, 1.4f);
			ZordFx.shake(mz, 0.35f, 6, 30);
			return;
		}
		switch (kind) {
			case TRICERA -> {
				for (LivingEntity e : ZordCombat.cone(pilot, mz, mz.local(side * 0.5, 6, 0), mz.forward(), 13, 28)) {
					ZordCombat.hit(pilot, e, mz.position(), dmg * 1.15f, 1.2, 0.2, ZordCombat.TIER_MOVE, en);
				}
				ZordFx.line(sl, hand, mz.local(side * 0.6, 7, 14), en, 2.6f, 1.5);
				Vec3 t = mz.local(side * 0.6, 7, 13);
				sl.sendParticles(ParticleTypes.CRIT, t.x, t.y, t.z, 30, 1.2, 1.2, 1.2, 0.4);
				sound(mz, SoundEvents.GRINDSTONE_USE, 3.0f, 0.6f);
			}
			case RAPTOR -> {
				for (LivingEntity e : ZordCombat.cone(pilot, mz, mz.local(0, 6, 0), mz.forward(), 11, 48)) {
					ZordCombat.hit(pilot, e, mz.position(), dmg, 1.6, 0.4, ZordCombat.TIER_MOVE, en);
				}
				Vec3 c = mz.local(side * 0.3, 8, 6);
				sl.sendParticles(ParticleTypes.SWEEP_ATTACK, c.x, c.y, c.z, 6, 3, 2, 3, 0);
				ZordFx.line(sl, mz.local(side * 1.4, 11, 5), mz.local(-side * 1.2, 4, 9), en, 2.4f, 2.0);
				sound(mz, SoundEvents.PLAYER_ATTACK_SWEEP, 2.5f, 0.6f);
			}
			case STEGO -> {
				for (LivingEntity e : ZordCombat.cone(pilot, mz, mz.local(side * 0.5, 6, 0), mz.forward(), 9, 45)) {
					ZordCombat.hit(pilot, e, mz.position(), dmg * 0.85f, 3.0, 0.6, ZordCombat.TIER_MOVE, en);
				}
				Vec3 c = mz.local(side * 0.6, 7, 7);
				sl.sendParticles(ParticleTypes.EXPLOSION, c.x, c.y, c.z, 3, 1.5, 1.5, 1.5, 0);
				sound(mz, SoundEvents.ANVIL_LAND, 2.5f, 0.5f);
			}
			case PARA -> {
				Vec3 dir = pilot.getLookAngle();
				Vec3 end = hand.add(dir.scale(32));
				for (LivingEntity e : ZordCombat.line(pilot, mz, hand, end, 1.6)) {
					ZordCombat.hit(pilot, e, hand, dmg * 0.9f, 0.8, 0.1, ZordCombat.TIER_MOVE, en);
				}
				ZordFx.line(sl, hand, end, en, 2.2f, 1.0);
				sl.sendParticles(ParticleTypes.FLASH, hand.x, hand.y, hand.z, 1, 0, 0, 0, 0);
				sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, end.x, end.y, end.z, 20, 0.8, 0.8, 0.8, 0.3);
				sound(mz, SoundEvents.FIREWORK_ROCKET_BLAST, 3.0f, 0.6f);
			}
			default -> {
			}
		}
		ZordFx.shake(mz, 0.35f, 6, 30);
	}

	/**
	 * v0.18.8: with both arms in hand form the combo's last beat is a grab -- what is in front is pulled into the Megazord's hands,
	 * held (Slowness, no jumping) and slammed: 22 and a short lift.
	 */
	private static void grab(ServerPlayer pilot, MegazordEntity mz, ServerLevel sl) {
		Vec3 hands = mz.local(0, 7, 5);
		float dmg = ZordMoves.MZ_DAMAGE[ZordMoves.MZ_SWORD];
		for (LivingEntity e : ZordCombat.cone(pilot, mz, mz.local(0, 6, 0), mz.forward(), 11, 40)) {
			if (ZordCombat.hit(pilot, e, mz.position(), dmg, 0.0, 0.0, ZordCombat.TIER_MOVE, Energem.RED_ENERGEM)) {
				Vec3 pull = hands.subtract(e.position()).scale(0.35);
				e.setDeltaMovement(pull.x, Math.max(0.5, pull.y * 0.3), pull.z);
				e.hurtMarked = true;
				e.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 4));
				e.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.JUMP, 60, 250)); // jump boost 250 = no jump
			}
		}
		sl.sendParticles(ParticleTypes.CLOUD, hands.x, hands.y, hands.z, 20, 2, 1, 2, 0.05);
		sound(mz, SoundEvents.IRON_GOLEM_ATTACK, 3.0f, 0.5f);
		sound(mz, SoundEvents.ANVIL_PLACE, 1.6f, 0.6f);
	}

	private static void finalTick(ServerPlayer pilot, MegazordEntity mz, ServerLevel sl, int age) {
		// glow charge 1.2 s - 2.75 s, the slash lands at 3.0 s
		if (age >= 24 && age <= 55) {
			Vec3 tip = mz.swordTip();
			Vec3 hilt = mz.local(-3.6, 9, 1); // v0.18.7 review: the right hand (it glowed at the empty left one)
			for (Kind k : Kind.values()) {
				if (mz.hasKind(k)) {
					double a = age * 0.4 + k.ordinal() * Math.PI * 2 / 5;
					Vec3 p = tip.add(Math.cos(a) * 2, Math.sin(a) * 2 + 2, 0);
					sl.sendParticles(ZordFx.dust(Zords.energemOf(k), 2.8f), p.x, p.y, p.z, 2, 0.2, 0.2, 0.2, 0);
				}
			}
			ZordFx.line(sl, hilt, tip, Energem.RED_ENERGEM, 2.0f, 2.0);
			if (age % 10 == 4) {
				sound(mz, SoundEvents.BEACON_POWER_SELECT, 2.5f, 0.6f + age * 0.01f);
			}
		}
		if (age == 60) {
			Vec3 from = mz.local(0, 1, 3);
			Vec3 to = mz.local(0, 1, 28);
			for (LivingEntity e : ZordCombat.line(pilot, mz, from, to, 3.5)) {
				ZordCombat.hit(pilot, e, from, ZordMoves.MZ_DAMAGE[ZordMoves.MZ_FINAL], 3.0, 1.0, ZordCombat.TIER_FINAL, Energem.RED_ENERGEM);
			}
			for (int i = 0; i <= 25; i += 3) {
				Vec3 p = mz.local(0, 1, 3 + i);
				sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, p.x, p.y, p.z, 1, 0, 0, 0, 0);
				for (Kind k : Kind.values()) {
					if (mz.hasKind(k)) {
						sl.sendParticles(ZordFx.dust(Zords.energemOf(k), 3.0f), p.x, p.y + 1, p.z, 6, 1.2, 1.2, 1.2, 0);
					}
				}
			}
			sl.sendParticles(ParticleTypes.FLASH, mz.getX(), mz.getY() + 8, mz.getZ(), 2, 0, 0, 0, 0);
			sound(mz, SoundEvents.GENERIC_EXPLODE.value(), 4.0f, 0.5f);
			sound(mz, SoundEvents.LIGHTNING_BOLT_THUNDER, 3.0f, 0.8f);
			ZordFx.shake(mz, 1.4f, 30, 70);
		}
		if (age >= FINAL_TICKS) {
			stop(mz);
		}
	}

	private static void stop(MegazordEntity mz) {
		mz.runMove = -1;
		mz.runHits.clear();
		mz.setFlag(MegazordEntity.FLAG_BEAM, false);
		mz.setFlag(MegazordEntity.FLAG_FINAL, false);
	}

	// ---------------------------------------------------------------- riders' assists

	private static void assist(ServerPlayer rider, MegazordEntity mz) {
		Kind k = mz.kindOf(rider);
		if (k == null) {
			return;
		}
		long now = rider.level().getGameTime();
		long at = Rangers.state(rider).val(Zords.V_ASSIST);
		if (at > now) {
			Rangers.say(rider, "message.projecthero.dinocharge.zord_cooldown", ChatFormatting.GRAY,
					Component.translatable("projecthero.dinocharge.zord_move.mz_assist_" + k.name().toLowerCase(java.util.Locale.ROOT)), (at - now + 19) / 20);
			return;
		}
		Rangers.setVal(rider, Zords.V_ASSIST, now + cd(rider, ZordMoves.MZ_ASSIST));
		mz.play("assist");
		ServerLevel sl = rider.serverLevel();
		Energem e = Zords.energemOf(k);
		Vec3 from = rider.getEyePosition();
		Vec3 dir = rider.getLookAngle();
		float dmg = ZordMoves.MZ_DAMAGE[ZordMoves.MZ_ASSIST];
		switch (k) {
			case TREX -> {
				// Fire Bolt: the first thing along the look, set alight
				Vec3 end = from.add(dir.scale(32));
				ZordFx.line(sl, from, end, e, 2.0f, 1.5);
				for (LivingEntity t : ZordCombat.line(rider, mz, from, end, 1.2)) {
					ZordCombat.hit(rider, t, from, dmg, 0.8, 0.2, ZordCombat.TIER_MOVE, e);
					t.igniteForSeconds(5f);
					break;
				}
				sound(mz, SoundEvents.BLAZE_SHOOT, 2.0f, 0.7f);
			}
			case PARA -> {
				// Sonic Slow: a cone that slows and weakens
				for (LivingEntity t : ZordCombat.cone(rider, mz, from, dir, 16, 35)) {
					ZordCombat.hit(rider, t, from, dmg * 0.6f, 0.4, 0.0, ZordCombat.TIER_MOVE, e);
					RangerCombat.effect(t, MobEffects.MOVEMENT_SLOWDOWN, 100, 2);
					RangerCombat.effect(t, MobEffects.WEAKNESS, 100, 0);
				}
				sl.sendParticles(ParticleTypes.SONIC_BOOM, from.x + dir.x * 4, from.y + dir.y * 4, from.z + dir.z * 4, 1, 0, 0, 0, 0);
				sound(mz, SoundEvents.WARDEN_SONIC_BOOM, 1.5f, 1.3f);
			}
			case STEGO -> {
				// Stego Shield: the Megazord takes 25% less for 8 s
				mz.setFlag(MegazordEntity.FLAG_SHIELD, true);
				mz.shieldUntil = now + 160;
				sound(mz, SoundEvents.BEACON_ACTIVATE, 2.0f, 1.2f);
			}
			case RAPTOR -> {
				// Hunter's Mark: the creature you look at glows and takes +20% from every Ranger hit
				Vec3 end = from.add(dir.scale(40));
				for (LivingEntity t : ZordCombat.line(rider, mz, from, end, 1.5)) {
					RangerCombat.effect(t, MobEffects.GLOWING, 200, 0);
					com.projecthero.mod.dinocharge.kit.RangerKit.mark(t, 200);
					ZordFx.burstAt(sl, t.position().add(0, t.getBbHeight(), 0), e, 20, 0.6);
					break;
				}
				sound(mz, SoundEvents.ARROW_HIT_PLAYER, 2.0f, 0.8f);
			}
			case TRICERA -> {
				// Drill Strike: a heavy armour-cracking blow on the first thing along the look
				Vec3 end = from.add(dir.scale(24));
				ZordFx.line(sl, from, end, e, 2.2f, 1.5);
				for (LivingEntity t : ZordCombat.line(rider, mz, from, end, 1.2)) {
					ZordCombat.hit(rider, t, from, dmg * 1.25f, 1.5, 0.3, ZordCombat.TIER_MOVE, e);
					break;
				}
				sound(mz, SoundEvents.GRINDSTONE_USE, 2.0f, 0.5f);
			}
		}
	}

	private static void sound(MegazordEntity mz, SoundEvent s, float vol, float pitch) {
		mz.level().playSound(null, mz.getX(), mz.getY() + 8, mz.getZ(), s, SoundSource.PLAYERS, vol, pitch);
	}
}
