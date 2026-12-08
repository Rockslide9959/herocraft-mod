package com.projecthero.mod.client.saiyan.ape;

import java.util.Map;
import java.util.WeakHashMap;

import com.projecthero.mod.saiyan.ape.ApeState;
import com.projecthero.mod.saiyan.ape.SaiyanApe;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;

import software.bernie.geckolib.animatable.GeoReplacedEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.util.GeckoLibUtil;

/** v0.18.2: what the Great Ape is doing, read from the player's synced {@link ApeState}. One for every ape (GeckoLib keys by entity id). */
public final class ApeAnimatable implements GeoReplacedEntity {
	public static final ApeAnimatable INSTANCE = new ApeAnimatable();
	private static final RawAnimation IDLE = loop("idle");
	private static final RawAnimation WALK = loop("walk");
	private static final RawAnimation RUN = loop("run");
	private static final RawAnimation FIRE = loop("blast_fire");
	private static final RawAnimation JUMP = once("jump");
	private static final RawAnimation LAND = once("land");
	private static final RawAnimation HURT = once("hurt");
	private static final RawAnimation STOMP_RIGHT = once("stomp_right");
	private static final RawAnimation STOMP_LEFT = once("stomp_left");
	private static final RawAnimation STOMP_BOTH = once("stomp_both");
	private static final RawAnimation POUND = once("ground_pound");
	private static final RawAnimation CHARGE = once("blast_charge");
	private static final RawAnimation CHEST = once("chest_beat");
	private static final RawAnimation TRANSFORM = once("transform");
	private static final RawAnimation REVERT = once("revert");

	/** Per player, when the clip now playing began: the same move twice in a row starts over. */
	private static final Map<Player, Long> STARTED = new WeakHashMap<>();

	private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

	private ApeAnimatable() {
	}

	private static RawAnimation loop(String name) {
		return RawAnimation.begin().thenLoop("animation.great_ape." + name);
	}

	private static RawAnimation once(String name) {
		return RawAnimation.begin().thenPlayAndHold("animation.great_ape." + name);
	}

	@Override
	public EntityType<?> getReplacingEntityType() {
		return EntityType.PLAYER;
	}

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		controllers.add(new AnimationController<>(this, "main", 3, this::main));
	}

	private PlayState main(AnimationState<ApeAnimatable> state) {
		if (!(state.getData(DataTickets.ENTITY) instanceof Player player)) {
			return PlayState.STOP;
		}
		ApeState s = SaiyanApe.state(player);
		AnimationController<ApeAnimatable> c = state.getController();
		c.setAnimationSpeed(1.0);
		c.transitionLength(3);
		if (s == null) {
			return state.setAndContinue(IDLE);
		}
		if (s.exiting()) {
			return play(state, player, REVERT, s.exitAt());
		}
		if (SaiyanApe.growing(player)) {
			c.transitionLength(0); // nobody sees the start of it: no blend, so the surges are on time
			return play(state, player, TRANSFORM, s.since());
		}
		RawAnimation move = switch (s.move()) {
			case SaiyanApe.MOVE_STOMP_RIGHT -> STOMP_RIGHT;
			case SaiyanApe.MOVE_STOMP_LEFT -> STOMP_LEFT;
			case SaiyanApe.MOVE_STOMP_BOTH -> STOMP_BOTH;
			case SaiyanApe.MOVE_POUND -> POUND;
			case SaiyanApe.MOVE_CHARGE -> CHARGE;
			case SaiyanApe.MOVE_CHEST -> CHEST;
			case SaiyanApe.MOVE_LEAP -> JUMP;
			default -> null;
		};
		if (move != null) {
			c.transitionLength(1); // a blow lands when the server says so
			return play(state, player, move, s.moveAt());
		}
		if (s.move() == SaiyanApe.MOVE_FIRE) {
			return state.setAndContinue(FIRE);
		}
		double speed = player.getDeltaMovement().horizontalDistance();
		if (player != net.minecraft.client.Minecraft.getInstance().player) {
			speed = Math.hypot(player.getX() - player.xo, player.getZ() - player.zo);
		}
		boolean moving = state.getLimbSwingAmount() > 0.12f && speed > 0.02;
		if (s.move() == SaiyanApe.MOVE_LAND && !moving) {
			return play(state, player, LAND, s.moveAt());
		}
		if (ApeClient.airTicks(player) > 3) {
			return play(state, player, JUMP, -1L);
		}
		if (moving) {
			STARTED.remove(player);
			boolean run = player.isSprinting();
			c.setAnimationSpeed(run ? Math.max(0.8, Math.min(1.4, speed / 0.3)) : Math.max(0.6, Math.min(1.6, speed / 0.16)));
			return state.setAndContinue(run ? RUN : WALK);
		}
		if (player.hurtTime > 0) {
			return play(state, player, HURT, player.level().getGameTime() - (player.hurtDuration - player.hurtTime));
		}
		STARTED.remove(player);
		return state.setAndContinue(IDLE);
	}

	private static PlayState play(AnimationState<ApeAnimatable> state, Player player, RawAnimation clip, long at) {
		Long last = STARTED.put(player, at);
		if (last != null && Math.abs(last - at) > 1L && state.isCurrentAnimation(clip)) {
			state.getController().forceAnimationReset();
		}
		return state.setAndContinue(clip);
	}

	@Override
	public AnimatableInstanceCache getAnimatableInstanceCache() {
		return cache;
	}
}
