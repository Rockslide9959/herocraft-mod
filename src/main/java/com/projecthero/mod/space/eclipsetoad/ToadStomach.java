package com.projecthero.mod.space.eclipsetoad;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Vec3i;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2: the inside of the Eclipse Toad: a sealed room of flesh in the rock far under it, built when it swallows someone and filled
 * in again afterwards ({@link ToadData} keeps the blocks). Its heart hangs in the middle over a pool of bile; bursting it, or
 * {@code swallow.maxTicks}, gets everyone thrown up.
 *
 * <p>No way to be stuck: everyone inside carries {@link EclipseToads#SWALLOWED}, the spot they go back to, so a logout or a crash puts them
 * there on their next join; dying, teleporting out or changing dimension just ends it; and the toad dying or leaving lets them out.
 */
public final class ToadStomach {
	private static final int R = 10, RY = 8;

	private final EclipseToadEntity toad;
	private final Map<UUID, Integer> inside = new LinkedHashMap<>();
	private BlockPos centre;
	private ToadHeartEntity heart;
	private boolean burst;

	ToadStomach(EclipseToadEntity toad) {
		this.toad = toad;
	}

	public ToadHeartEntity heart() {
		return heart;
	}

	public boolean occupied() {
		return !inside.isEmpty();
	}

	public boolean holds(Entity e) {
		return inside.containsKey(e.getUUID());
	}

	public List<UUID> players() {
		return List.copyOf(inside.keySet());
	}

	boolean burst() {
		return burst;
	}

	void clearBurst() {
		burst = false;
	}

	void heartGone() {
		heart = null;
		burst = true;
	}

	/** Where its middle goes: 30 blocks under the fight, or high over it where the world has no room below. */
	private BlockPos spot(ServerLevel level) {
		BlockPos h = toad.home();
		return h.getY() - 30 - RY > level.getMinBuildHeight() ? h.below(30) : h.above(90);
	}

	/** Pure: how far out a spot is, from 0 in the middle to 1 at the wall; flat-bottomed. */
	private static double depth(double x, double y, double z) {
		return (x * x + z * z) / 64 + Math.pow(Math.abs(y) / 6, 4);
	}

	private void build(ServerLevel level) {
		centre = spot(level);
		BlockPos corner = centre.offset(-R, -RY, -R);
		StructureTemplate was = new StructureTemplate();
		was.fillFromWorld(level, corner, new Vec3i(R * 2 + 1, RY * 2 + 1, R * 2 + 1), false, null);
		ToadData.get(level.getServer()).keep(toad.getUUID(), level, corner, was);
		BlockState flesh = EclipseToads.FLESH.defaultBlockState(), fold = EclipseToads.FLESH_FOLD.defaultBlockState(), bile = EclipseToads.BILE.defaultBlockState();
		for (int x = -R; x <= R; x++) {
			for (int y = -RY; y <= RY; y++) {
				for (int z = -R; z <= R; z++) {
					double d = depth(x, y, z), r = Math.sqrt(x * x + z * z);
					if (d > 2.2) {
						continue;
					}
					// ribs run up the walls and over the roof
					boolean rib = r > 3 && Math.floorMod(Math.round(Math.atan2(z, x) * 14 / Math.PI), 4) == 0;
					BlockState s = d > 1 ? (rib ? fold : flesh) : y <= -5 ? (r < 4.2 ? bile : flesh) : rib && y > -3 && d > 0.8 ? fold : Blocks.AIR.defaultBlockState();
					level.setBlock(centre.offset(x, y, z), s, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
				}
			}
		}
		heart = ToadHeartEntity.of(toad);
		heart.moveTo(centre.getX() + 0.5, centre.getY() - 2, centre.getZ() + 0.5, 0, 0);
		level.addFreshEntity(heart);
	}

	/** Down it goes. */
	public void swallow(ServerLevel level, ServerPlayer p) {
		if (holds(p)) {
			return;
		}
		if (centre == null) {
			build(level);
		}
		inside.put(p.getUUID(), 0);
		toad.fighters().add(p.getUUID());
		EclipseToadConfig.Swallow c = EclipseToadConfig.swallow();
		var max = heart == null ? null : heart.getAttribute(Attributes.MAX_HEALTH);
		if (max != null) {
			max.setBaseValue(c.heartHealth * (1 + c.heartHealthPerPlayer * (inside.size() - 1)));
			heart.setHealth(heart.getMaxHealth());
		}
		p.setAttached(EclipseToads.SWALLOWED, GlobalPos.of(level.dimension(), toad.home().above()));
		p.stopRiding();
		p.stopFallFlying();
		double a = level.random.nextDouble() * Math.PI * 2;
		Vec3 at = Vec3.atBottomCenterOf(centre).add(Math.cos(a) * 5.8, -4, Math.sin(a) * 5.8);
		p.teleportTo(level, at.x, at.y, at.z, (float) Math.toDegrees(a) + 90, -12);
		p.setDeltaMovement(Vec3.ZERO);
		p.hurtMarked = true;
		p.fallDistance = 0;
		p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 30, 0, false, false, false));
		p.displayClientMessage(Component.translatable("entity.projecthero.eclipse_toad.swallowed").withStyle(ChatFormatting.GOLD), true);
	}

	void tick(ServerLevel level) {
		if (centre == null) {
			return;
		}
		EclipseToadConfig.Swallow c = EclipseToadConfig.swallow();
		AABB room = new AABB(centre).inflate(R, RY, R);
		int longest = 0;
		for (UUID id : players()) {
			ServerPlayer p = level.getServer().getPlayerList().getPlayer(id);
			if (p == null || !p.isAlive()) {
				inside.remove(id); // logged out (they come back outside) or dead
				continue;
			}
			if (p.level() != level || !room.contains(p.position()) || p.isSpectator()) {
				inside.remove(id); // their own way out
				p.removeAttached(EclipseToads.SWALLOWED);
				continue;
			}
			int t = inside.merge(id, 1, Integer::sum);
			longest = Math.max(longest, t);
			p.fallDistance = 0;
			if (t % 20 == 0) {
				boolean bile = level.getBlockState(BlockPos.containing(p.getX(), p.getY() - 0.3, p.getZ())).is(EclipseToads.BILE);
				p.hurt(level.damageSources().magic(), bile ? c.bile : c.acid);
				if (c.maxTicks - t <= 100 && c.maxTicks > t) {
					p.displayClientMessage(Component.translatable("entity.projecthero.eclipse_toad.retch", (c.maxTicks - t) / 20).withStyle(ChatFormatting.GOLD), true);
				}
			}
		}
		if (level.getGameTime() % 4 == 0 && occupied()) {
			level.sendParticles(ParticleTypes.ITEM_SLIME, centre.getX() + 0.5, centre.getY() - 3.8, centre.getZ() + 0.5, 3, 2.5, 0.1, 2.5, 0.02);
		}
		if (!occupied()) {
			fill(level);
		} else if (longest >= c.maxTicks + 120) {
			empty(level); // it never got round to it
		} else if (longest >= c.maxTicks || heart == null) {
			toad.spitOut();
		}
	}

	/** Everyone out in front of its mouth, and the room gone. */
	void empty(ServerLevel level) {
		for (UUID id : players()) {
			inside.remove(id);
			ServerPlayer p = level.getServer().getPlayerList().getPlayer(id);
			if (p == null || p.level() != level) {
				continue;
			}
			Vec3 f = toad.facing(), want = toad.local(Mth.nextDouble(level.random, -3, 3), 0, 12), mid = toad.home().getBottomCenter();
			Vec3 at = new Vec3(want.x, toad.ground(want.x, want.z) + 1.2, want.z);
			if (!level.noCollision(p, p.getDimensions(p.getPose()).makeBoundingBox(at)) || at.subtract(mid).horizontalDistance() > 44) {
				at = mid.add(0, toad.ground(mid.x, mid.z) - mid.y + 0.1, 0);
			}
			p.removeAttached(EclipseToads.SWALLOWED);
			p.teleportTo(level, at.x, at.y, at.z, toad.getYRot() + 180, -10);
			p.setDeltaMovement(f.x * 1.2, 0.5, f.z * 1.2);
			p.hurtMarked = true;
			p.fallDistance = 0;
		}
		fill(level);
	}

	/** The fight is over: out, whatever state things are in. */
	void close(ServerLevel level) {
		if (centre != null) {
			empty(level);
		}
		burst = false;
	}

	private void fill(ServerLevel level) {
		centre = null;
		if (heart != null) {
			heart.discard();
			heart = null;
		}
		ToadData.get(level.getServer()).restore(level.getServer(), toad.getUUID());
	}
}
