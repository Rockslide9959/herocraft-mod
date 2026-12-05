package com.projecthero.mod.dinocharge.kit;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.dinocharge.RangerCombat;
import com.projecthero.mod.dinocharge.entity.ZordStrikeEntity;
import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.miraculous.Kwami;
import com.projecthero.mod.miraculous.Miraculous;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** v0.18.2: Green Ranger (Riley, Raptor Energem): the fencer. Speed, precision and counters. */
public final class GreenRangerKit extends RangerKit {
	public static final String CLAW_FLURRY = "green_claw_flurry";
	public static final String CLAW_LUNGE = "green_claw_lunge";
	public static final String RAPTOR_SPRINT = "green_raptor_sprint";
	public static final String RAPTOR_POUNCE = "green_raptor_pounce";
	public static final String AFTERIMAGE = "green_afterimage_slash";
	public static final String ZORD = "green_zord_pack";
	public static final String HUNTERS_MARK = "green_hunters_mark";
	public static final String PARRY = "green_fencers_parry";
	public static final String SIDESTEP = "green_sidestep";

	private static final String V_SPRINT = "dc_sprint";
	private static final String V_PARRY = "dc_parry_until";
	private static final String V_DODGE = "dc_dodge_until";
	private static final ResourceLocation STEP_ID = ProjectHeroMod.id("raptor_sprint_step");

	public GreenRangerKit() {
		super(Kwami.GREEN_ENERGEM, ZORD, 20 * 60);
		moves(AbilitySlot.SLOT_2, CLAW_FLURRY, 70, CLAW_LUNGE, 120);
		moves(AbilitySlot.SLOT_3, RAPTOR_SPRINT, 10, RAPTOR_POUNCE, 120);
		moves(AbilitySlot.SLOT_4, AFTERIMAGE, 160);
		moves(AbilitySlot.SLOT_5, HUNTERS_MARK, 400);
		moves(AbilitySlot.SLOT_6, PARRY, 60, SIDESTEP, 100);
	}

	@Override
	protected ZordStrikeEntity.Kind zordKind() {
		return ZordStrikeEntity.Kind.RAPTOR;
	}

	@Override
	protected void own(ServerPlayer p, AbilitySlot slot, boolean shift) {
		switch (slot) {
			case SLOT_2 -> {
				if (shift) {
					lunge(p);
				} else {
					flurry(p);
				}
			}
			case SLOT_3 -> {
				if (shift) {
					pounce(p);
				} else {
					sprintToggle(p);
				}
			}
			case SLOT_4 -> afterimage(p);
			case SLOT_5 -> mark(p);
			case SLOT_6 -> {
				if (shift) {
					sidestep(p);
				} else {
					parry(p);
				}
			}
			default -> {
			}
		}
	}

	private void flurry(ServerPlayer p) {
		if (!ready(p, CLAW_FLURRY)) {
			return;
		}
		cd(p, CLAW_FLURRY);
		weapon(p, WEAPON_OWN, 24);
		for (int i = 0; i < 4; i++) {
			int n = i;
			later(p, i * 4, q -> {
				anim(q, n % 2 == 0 ? ANIM_SLASH : ANIM_SLASH2);
				sound(q, SoundEvents.PLAYER_ATTACK_SWEEP, 0.7f, 1.4f + n * 0.1f);
				for (LivingEntity e : RangerCombat.cone(q, 3.5, 50.0)) {
					RangerCombat.hit(q, e, q.position(), 11f, 0.2, 0.0);
				}
			});
		}
	}

	private void lunge(ServerPlayer p) {
		if (!ready(p, CLAW_LUNGE)) {
			return;
		}
		cd(p, CLAW_LUNGE);
		anim(p, ANIM_THRUST);
		weapon(p, WEAPON_OWN, 20);
		sound(p, SoundEvents.TRIDENT_RIPTIDE_1.value(), 0.8f, 1.5f);
		Vec3 d = p.getLookAngle();
		boolean[] hit = { false };
		dash(p, new Vec3(d.x, 0, d.z).normalize(), 1.6, 10, e -> {
			if (!hit[0]) {
				hit[0] = RangerCombat.hit(p, e, p.position(), 13f, 0.8, 0.1);
			}
		});
	}

	private void sprintToggle(ServerPlayer p) {
		if (!ready(p, RAPTOR_SPRINT)) {
			return;
		}
		cd(p, RAPTOR_SPRINT);
		boolean on = val(p, V_SPRINT) == 0L;
		Miraculous.setVal(p, V_SPRINT, on ? 1L : 0L);
		step(p, on);
		sound(p, SoundEvents.HORSE_GALLOP, 0.6f, 1.6f);
		if (!on) {
			p.removeEffect(MobEffects.MOVEMENT_SPEED);
		}
	}

	private static void step(ServerPlayer p, boolean on) {
		AttributeInstance a = p.getAttribute(Attributes.STEP_HEIGHT);
		if (a == null) {
			return;
		}
		a.removeModifier(STEP_ID);
		if (on) {
			a.addTransientModifier(new AttributeModifier(STEP_ID, 0.5, AttributeModifier.Operation.ADD_VALUE));
		}
	}

	private void pounce(ServerPlayer p) {
		if (!ready(p, RAPTOR_POUNCE)) {
			return;
		}
		cd(p, RAPTOR_POUNCE);
		anim(p, ANIM_LEAP);
		sound(p, SoundEvents.RAVAGER_ROAR, 0.5f, 1.9f);
		Vec3 v = com.projecthero.mod.hero.power.AbilityHelpers.ballisticLaunch(p.getLookAngle(), 14.0, p.onGround());
		com.projecthero.mod.hero.power.AbilityHelpers.launchSelf(p, v);
		Miraculous.safeLanding(p);
		boolean[] landed = { false };
		for (int t = 4; t < 50; t++) {
			later(p, t, q -> {
				if (!landed[0] && q.onGround()) {
					landed[0] = true;
					anim(q, ANIM_SLAM);
					burst(q, q.position(), 2.5, 12f, 0.6, 0.3);
				}
			});
		}
	}

	private void afterimage(ServerPlayer p) {
		if (!ready(p, AFTERIMAGE)) {
			return;
		}
		cd(p, AFTERIMAGE);
		anim(p, ANIM_DASH);
		weapon(p, WEAPON_OWN, 14);
		sound(p, SoundEvents.ILLUSIONER_MIRROR_MOVE, 1f, 1.5f);
		Vec3 start = p.position();
		Vec3 end = dashEnd(p, flatLook(p), 10.0);
		for (LivingEntity e : RangerCombat.line(p, start.add(0, 1, 0), end.add(0, 1, 0), 1.2)) {
			RangerCombat.hit(p, e, start, 12f, 0.4, 0.1);
		}
		for (int i = 0; i <= 10; i++) {
			Vec3 at = start.lerp(end, i / 10.0);
			RangerCombat.glow(p, at.add(0, 1, 0), 6, 0.25);
			level(p).sendParticles(ParticleTypes.SWEEP_ATTACK, at.x, at.y + 1, at.z, 1, 0, 0, 0, 0);
		}
		p.teleportTo(end.x, end.y, end.z);
		Miraculous.safeLanding(p);
	}

	private void mark(ServerPlayer p) {
		if (!ready(p, HUNTERS_MARK)) {
			return;
		}
		LivingEntity t = RangerCombat.aimed(p, 24.0);
		if (t == null) {
			Miraculous.say(p, "message.projecthero.dinocharge.no_target", net.minecraft.ChatFormatting.GRAY);
			return;
		}
		cd(p, HUNTERS_MARK);
		sound(p, SoundEvents.ARROW_HIT_PLAYER, 1f, 0.8f);
		MARKED.put(t.getUUID(), now(p) + 600);
		t.addEffect(new MobEffectInstance(MobEffects.GLOWING, 600, 0, false, false));
		RangerCombat.trail(p, p.getEyePosition(), t.position().add(0, t.getBbHeight() / 2, 0));
	}

	private void parry(ServerPlayer p) {
		if (!ready(p, PARRY)) {
			return;
		}
		cd(p, PARRY);
		anim(p, ANIM_GUARD);
		weapon(p, WEAPON_OWN, 10);
		sound(p, SoundEvents.ARMOR_EQUIP_IRON.value(), 0.8f, 1.6f);
		Miraculous.setVal(p, V_PARRY, now(p) + 10);
	}

	private void sidestep(ServerPlayer p) {
		if (!ready(p, SIDESTEP)) {
			return;
		}
		cd(p, SIDESTEP);
		Vec3 d = flatLook(p);
		// left unless walking right (A/D read through the movement the client last sent)
		Vec3 side = p.xxa < 0 ? new Vec3(d.z, 0, -d.x) : new Vec3(-d.z, 0, d.x);
		Vec3 end = dashEnd(p, side, 5.0);
		RangerCombat.glow(p, p.position().add(0, 1, 0), 10, 0.3);
		p.teleportTo(end.x, end.y, end.z);
		sound(p, SoundEvents.ENDERMAN_TELEPORT, 0.5f, 1.8f);
		Miraculous.setVal(p, V_DODGE, now(p) + 20);
	}

	@Override
	public float modifyIncomingDamage(ServerPlayer p, DamageSource source, float amount) {
		if (until(p, V_DODGE)) {
			return 0f;
		}
		if (until(p, V_PARRY) && source.getEntity() instanceof LivingEntity attacker && attacker != p) {
			Miraculous.setVal(p, V_PARRY, 0L);
			anim(p, ANIM_THRUST);
			sound(p, SoundEvents.ANVIL_PLACE, 0.5f, 2f);
			level(p).sendParticles(ParticleTypes.CRIT, p.getX(), p.getY() + 1.2, p.getZ(), 15, 0.4, 0.4, 0.4, 0.3);
			if (attacker.distanceToSqr(p) <= 36) {
				RangerCombat.hit(p, attacker, p.position(), 15f, 1.0, 0.2);
			}
			return 0f;
		}
		return amount;
	}

	@Override
	protected void kitTick(ServerPlayer p) {
		if (val(p, V_SPRINT) != 0L && p.tickCount % 10 == 0) {
			p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 30, 1, false, false, true));
		}
	}

	@Override
	protected void kitDetransform(ServerPlayer p) {
		step(p, false);
		if (val(p, V_SPRINT) != 0L) {
			p.removeEffect(MobEffects.MOVEMENT_SPEED);
		}
	}

	@Override
	public boolean active(Player player, AbilitySlot slot) {
		return slot == AbilitySlot.SLOT_3 && val(player, V_SPRINT) != 0L;
	}
}
