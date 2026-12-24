package com.projecthero.mod.client.ghostrider;

import org.jetbrains.annotations.Nullable;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.ghostrider.GhostRiderConfig;
import com.projecthero.mod.ghostrider.GhostRiderJudgement;
import com.projecthero.mod.ghostrider.data.GhostRiderState;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: how a creature looks while Ghost Rider judges it: hanging from his fist, legs kicking, hands at the arm that holds it
 * (Penance Stare), or bound upright in chains and dragged down through the floor (Judgement Day). All of it is drawing only, worked
 * out each frame from the Rider's synced state, so it ends with the move whatever ended it.
 */
public final class GhostRiderVictims {
	private GhostRiderVictims() {
	}

	/** The Rider whose fist is round this creature's throat, or null. */
	private static @Nullable Player holder(LivingEntity e) {
		for (Player p : e.level().players()) {
			GhostRiderState s = p.getAttachedOrElse(ModAttachments.GHOST_RIDER_STATE, null);
			if (s != null && s.stareLift && s.stareTarget == e.getId()) {
				return p;
			}
		}
		return null;
	}

	/** Ticks since the chains that hold {@code e} were called, or -1. */
	private static float judgedFor(LivingEntity e, float partial) {
		for (Player p : e.level().players()) {
			GhostRiderState s = p.getAttachedOrElse(ModAttachments.GHOST_RIDER_STATE, null);
			if (s != null && s.judgeAt != 0L && s.judgeTargets.contains(e.getId())) {
				return e.level().getGameTime() - s.judgeAt + partial;
			}
		}
		return -1f;
	}

	/** Bosses and players are bound where they stand, never pulled under. */
	private static boolean sinks(LivingEntity e) {
		return !(e instanceof Player) && e.getMaxHealth() < GhostRiderConfig.BOSS_HEALTH_THRESHOLD;
	}

	/** How far into the ground {@code e} is drawn right now, in blocks. */
	public static float sunk(LivingEntity e, float partial) {
		if (!sinks(e)) {
			return 0f;
		}
		float age = judgedFor(e, partial);
		if (age < GhostRiderConfig.JUDGE_DRAG_TICK) {
			return 0f;
		}
		float h = e.getBbHeight(), hit = GhostRiderConfig.JUDGE_STRIKE_TICK;
		float down = GhostRiderMotion.smooth((age - GhostRiderConfig.JUDGE_DRAG_TICK) / (hit - GhostRiderConfig.JUDGE_DRAG_TICK)) * 0.72f;
		if (age > hit) {
			// the dead go all the way under; what lived through it claws back out
			float k = GhostRiderMotion.smooth((age - hit) / 12f);
			down = e.isDeadOrDying() ? Mth.lerp(k, 0.72f, 1.35f) : Mth.lerp(k, 0.72f, 0f);
		}
		// hauled down in jerks
		float jerk = age < hit ? 0.03f * Mth.sin(age * 1.7f) * (down / 0.72f) : 0f;
		return (down + jerk) * h;
	}

	/** Moves the drawn body from where the server last put it onto the end of the holder's arm, so the grip never lags. */
	public static @Nullable Vec3 gripOffset(LivingEntity e, float partial) {
		if (e instanceof Player) {
			return null; // (their own client moves them)
		}
		Player p = holder(e);
		if (p == null) {
			return null;
		}
		GhostRiderState s = GhostRiderMotion.state(p);
		float in = GhostRiderMotion.smooth((e.level().getGameTime() - s.stareAt + partial - 2f) / 4f);
		Vec3 want = GhostRiderJudgement.gripSpot(p, e).subtract(p.position()).add(p.getPosition(partial));
		Vec3 d = want.subtract(e.getPosition(partial));
		return d.lengthSqr() > 4.0 ? null : d.scale(in);
	}

	/** After the creature's own animation: only two-legged bodies are re-posed. */
	public static void pose(LivingEntity e, EntityModel<?> model, float partial) {
		if (!(model instanceof HumanoidModel<?> m)) {
			return;
		}
		float t = e.tickCount + partial + e.getId() * 3.1f;
		if (holder(e) != null) {
			float kick = 0.55f * Mth.sin(t * 0.75f);
			// both hands up at the fist on its throat
			set(m.rightArm, -2.05f + 0.08f * Mth.sin(t * 1.3f), -0.55f, 0f);
			set(m.leftArm, -2.05f - 0.08f * Mth.sin(t * 1.3f), 0.55f, 0f);
			set(m.rightLeg, -0.15f + kick, 0f, 0.06f);
			set(m.leftLeg, -0.15f - kick, 0f, -0.06f);
			m.body.xRot = 0f;
			m.head.xRot = -0.18f + 0.05f * Mth.sin(t * 2.3f);
			m.head.yRot = 0.06f * Mth.sin(t * 1.9f);
			m.head.zRot = 0f;
			m.hat.copyFrom(m.head);
			return;
		}
		float age = judgedFor(e, partial);
		if (age >= GhostRiderConfig.JUDGE_CHAINS_TICK && age < GhostRiderConfig.JUDGE_STRIKE_TICK + 12 && sinks(e)) {
			// arms pinned by the chains, straining against them; thrown up as it goes under
			float under = GhostRiderMotion.smooth((age - GhostRiderConfig.JUDGE_DRAG_TICK - 6f) / 10f);
			float strain = 0.09f * Mth.sin(t * 1.5f);
			set(m.rightArm, Mth.lerp(under, 0.12f + strain, -2.7f + strain), 0f, Mth.lerp(under, -0.05f, 0.3f));
			set(m.leftArm, Mth.lerp(under, 0.12f - strain, -2.7f - strain), 0f, Mth.lerp(under, 0.05f, -0.3f));
			set(m.rightLeg, strain, 0f, 0f);
			set(m.leftLeg, -strain, 0f, 0f);
			m.head.xRot = -0.35f + strain;
			m.head.zRot = 0.12f * Mth.sin(t * 1.1f);
			m.hat.copyFrom(m.head);
		}
	}

	private static void set(ModelPart part, float x, float y, float z) {
		part.xRot = x;
		part.yRot = y;
		part.zRot = z;
	}

	/** Is this entity held or bound by any Rider? (Cheap early out for the render hook.) */
	public static boolean any() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) {
			return false;
		}
		for (Player p : mc.level.players()) {
			GhostRiderState s = p.getAttachedOrElse(ModAttachments.GHOST_RIDER_STATE, null);
			if (s != null && (s.stareTarget != -1 || s.judgeAt != 0L)) {
				return true;
			}
		}
		return false;
	}

	/** The creature {@code p} is staring down, or null. */
	static @Nullable LivingEntity stared(Player p) {
		GhostRiderState s = GhostRiderMotion.state(p);
		Entity e = s == null || s.stareTarget == -1 ? null : p.level().getEntity(s.stareTarget);
		return e instanceof LivingEntity le ? le : null;
	}
}
