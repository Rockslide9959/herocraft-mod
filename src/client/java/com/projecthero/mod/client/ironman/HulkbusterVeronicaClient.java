package com.projecthero.mod.client.ironman;

import com.projecthero.mod.ironman.HulkbusterParts;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.entity.HulkbusterPodEntity;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.16.7 (user) Hulkbuster "Veronica" overhaul, client side:
 * <ul>
 *   <li>broken parts smoke and spark at the part (worn bodies and Sentries, everyone sees it);</li>
 *   <li>the Replacement Pod's welding sparks where each plate is being welded on;</li>
 * </ul>
 */
public final class HulkbusterVeronicaClient {
	private HulkbusterVeronicaClient() {
	}

	public static void initialize() {
		ClientTickEvents.END_CLIENT_TICK.register(HulkbusterVeronicaClient::tick);
	}

	// ======================================================================== where a part is

	/** World position of {@code part} on {@code target} (the body's captured bones when fresh, else an estimate). */
	public static Vec3 partWorld(Entity target, int part, float partial) {
		Vec3 base = target.getPosition(partial);
		Vec3 off = HulkbusterLocators.part(target, part);
		if (off != null) {
			return base.add(off);
		}
		return HulkbusterPodEntity.partPos(target, part).subtract(target.position()).add(base);
	}

	/** The way out of {@code part}'s surface (horizontal): the chest / head face forward, limbs face out to their side. */
	public static Vec3 outward(Entity target, int part, float partial) {
		float yaw = target instanceof net.minecraft.world.entity.LivingEntity le ? Mth.rotLerp(partial, le.yBodyRotO, le.yBodyRot)
				: target.getViewYRot(partial);
		Vec3 facing = Vec3.directionFromRotation(0f, yaw);
		if (part == HulkbusterParts.HEAD || part == HulkbusterParts.TORSO) {
			return facing;
		}
		Vec3 dest = partWorld(target, part, partial);
		Vec3 out = dest.subtract(target.getPosition(partial)).multiply(1, 0, 1);
		return out.lengthSqr() < 0.04 ? facing : out.normalize();
	}

	/** Where a replacement plate lies while it is welded on: on the OUTSIDE of the part's plating. */
	public static Vec3 plateSpot(Entity target, int part, float partial) {
		double push = part == HulkbusterParts.TORSO ? 0.62 : part == HulkbusterParts.HEAD ? 0.5 : 0.48;
		return partWorld(target, part, partial).add(outward(target, part, partial).scale(push));
	}

	/** The effective part damage of a body being drawn: a worn suit or a Sentry. */
	public static float[] damageOf(Entity e) {
		if (e instanceof Player p) {
			return HulkbusterParts.of(p);
		}
		if (e instanceof IronManSentryEntity s && s.hulkbuster()) {
			float max = IronManEnergy.maxIntegrity(HulkbusterParts.SUIT_ID);
			return HulkbusterParts.of(s.stack(1), s.integrity() / Math.max(1f, max));
		}
		return null;
	}

	private static net.minecraft.world.item.ItemStack chestOf(Entity e) {
		return e instanceof Player p ? p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST) : e instanceof IronManSentryEntity s ? s.stack(1)
				: net.minecraft.world.item.ItemStack.EMPTY;
	}

	/** v0.17.7 (user-approved moveset): the part pod bringing {@code p} a new part, while it builds on (null otherwise). */
	public static HulkbusterPodEntity partPod(Player p) {
		if (p == null || !(p.level() instanceof ClientLevel level)) {
			return null;
		}
		for (Entity e : level.entitiesForRendering()) {
			if (e instanceof HulkbusterPodEntity pod && pod.mode() == HulkbusterPodEntity.MODE_PART && pod.targetId() == p.getId()
					&& pod.age(0f) < com.projecthero.mod.ironman.HulkbusterPlateSchedule.partDone(pod.part()) + 8) {
				return pod;
			}
		}
		return null;
	}

	// ======================================================================== per tick

	private static void tick(Minecraft mc) {
		ClientLevel level = mc.level;
		if (level == null || mc.isPaused()) {
			return;
		}
		RandomSource r = level.random;
		for (Entity e : level.entitiesForRendering()) {
			if (e instanceof HulkbusterPodEntity pod) {
				if (!pod.workshop() && !pod.repairsInPlace()) { // v0.18.11: the suit-up's own fire and dust are drawn with it
					podFx(level, pod, r);
				}
				continue;
			}
			float[] eff = (e instanceof Player p && HulkbusterParts.wearing(p)) || e instanceof IronManSentryEntity ? damageOf(e) : null;
			if (eff == null || com.projecthero.mod.client.ironman.hulkbuster1.WorkshopView.active(e) || e.distanceToSqr(mc.gameRenderer.getMainCamera().getPosition()) > 64 * 64) {
				continue;
			}
			// v0.17.7 (user-approved moveset): each part shows its own damage -- sparks from half gone, smoke from three quarters,
			// and an ejected part's stump smokes and sparks hard
			com.projecthero.mod.client.ironman.hulkbuster1.RepairRig.Job repair = com.projecthero.mod.client.ironman.hulkbuster1.RepairRig.on(e, 0f);
			for (int i = 0; i < HulkbusterParts.COUNT; i++) {
				float d = eff[i];
				if (repair != null && repair.t() > -2f && repair.pod().part() == i) {
					continue; // v0.18.11: the repair pod makes its own sparks there
				}
				if (d < 0.5f) {
					continue;
				}
				// in first person, not from your own head (it would fill the view)
				if (e == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson()) {
					continue;
				}
				boolean gone = HulkbusterParts.broken(d);
				Vec3 at = partWorld(e, i, 1f);
				if ((HulkbusterParts.missingPieces(chestOf(e)) & 1 << i) != 0) { // v0.18.11: a bare socket only spits a spark now and then
					if (r.nextInt(9) == 0) {
						for (int n = 0; n < 3; n++) {
							level.addParticle(ParticleTypes.ELECTRIC_SPARK, at.x, at.y + 0.3, at.z, r.nextGaussian() * 0.08, 0.02 + r.nextFloat() * 0.06, r.nextGaussian() * 0.08);
						}
					}
					continue;
				}
				if (d >= 0.75f && (e.tickCount + i * 3) % (gone ? 4 : 7) == 0) {
					level.addParticle(ParticleTypes.SMOKE, at.x + r.nextGaussian() * 0.1, at.y, at.z + r.nextGaussian() * 0.1, 0, 0.03, 0);
				}
				if (gone && (e.tickCount + i) % 9 == 0) {
					level.addParticle(ParticleTypes.LARGE_SMOKE, at.x, at.y + 0.1, at.z, 0, 0.02, 0);
				}
				if (r.nextInt(gone ? 6 : d >= 0.75f ? 10 : 20) == 0) {
					for (int n = 0; n < (gone ? 3 : 2); n++) {
						level.addParticle(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, r.nextGaussian() * 0.12, 0.05 + r.nextFloat() * 0.1,
								r.nextGaussian() * 0.12);
					}
				}
			}
		}
	}

	private static void podFx(ClientLevel level, HulkbusterPodEntity pod, RandomSource r) {
		float age = pod.age(0f);
		Vec3 at = pod.podAt(age);
		// thrusters under it while it flies in / hovers / leaves
		if (age < pod.departAt() + HulkbusterPodEntity.DEPART_TICKS) {
			// a short thruster flicker under it (not a column: it hovers)
			boolean moving = age < pod.arriveTicks() || age > pod.departAt();
			if (moving || pod.tickCount % 2 == 0) {
				level.addParticle(ParticleTypes.FLAME, at.x + r.nextGaussian() * 0.12, at.y + 0.05, at.z + r.nextGaussian() * 0.12, 0,
						moving ? -0.08 : -0.03, 0);
			}
			if (age < pod.arriveTicks() || age > pod.departAt()) {
				level.addParticle(ParticleTypes.LARGE_SMOKE, at.x, at.y + 0.2, at.z, 0, -0.02, 0);
			}
		}
		if (pod.mode() != HulkbusterPodEntity.MODE_REPAIR || pod.done()) {
			return;
		}
		Entity target = level.getEntity(pod.targetId());
		if (target == null) {
			return;
		}
		for (int j = 0; j < pod.plates(); j++) {
			float w = pod.weld(j, age);
			if (w <= 0f || w >= 1f) {
				continue;
			}
			Vec3 p = plateSpot(target, pod.plateTarget(j), 1f);
			for (int n = 0; n < 3; n++) {
				level.addParticle(ParticleTypes.ELECTRIC_SPARK, p.x + r.nextGaussian() * 0.12, p.y + r.nextGaussian() * 0.12,
						p.z + r.nextGaussian() * 0.12, r.nextGaussian() * 0.15, 0.08 + r.nextFloat() * 0.12, r.nextGaussian() * 0.15);
			}
			if (r.nextInt(3) == 0) {
				level.addParticle(ParticleTypes.END_ROD, p.x, p.y, p.z, r.nextGaussian() * 0.03, 0.02, r.nextGaussian() * 0.03);
			}
			if (r.nextInt(2) == 0) {
				level.addParticle(ParticleTypes.SMOKE, p.x, p.y + 0.1, p.z, 0, 0.03, 0);
			}
		}
	}
}
