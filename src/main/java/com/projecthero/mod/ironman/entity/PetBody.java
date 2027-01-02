package com.projecthero.mod.ironman.entity;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.ironman.suit.MicroRepeaterSchedule;
import com.projecthero.mod.mixin.FoxAccessor;
import com.projecthero.mod.mixin.OcelotAccessor;

import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.Fox;
import net.minecraft.world.entity.animal.Ocelot;
import net.minecraft.world.entity.animal.allay.Allay;
import net.minecraft.world.entity.animal.camel.Camel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user: "make it so that the iron man armour can be put on all pets not just dogs, that includes horses, cats, parrots and all other
 * pets"): which animals can wear a suit, whose they are, and how big they are where it matters. The plates themselves are the client's
 * ({@code PetArmorPlates}, written by {@code scratchpad/v01811/petarmor}); only the exact vanilla kinds count, never the mod's own summons,
 * illusions and quest animals that are built on them.
 */
public enum PetBody {
	//    onBack, beside, width, leg, front, hind, shoulder, hip, chest, chestZ, back, mid, head, headZ, face, faceZ, emitter up, forward
	WOLF(false, 1.35, 0.24, 0.12, 0.25, -0.42, 0.65, 0.4, 0.5, 0.4, 0.85, -0.1, 0.88, 0.45, 0.7, 0.72, 0.95, 0.1),
	CAT(false, 1.15, 0.14, 0.08, 0.22, -0.35, 0.42, 0.3, 0.32, 0.36, 0.54, -0.05, 0.48, 0.5, 0.45, 0.62, 0.58, 0.19),
	FOX(false, 1.2, 0.2, 0.08, 0.05, -0.45, 0.4, 0.28, 0.35, 0.3, 0.55, -0.1, 0.5, 0.35, 0.42, 0.55, 0.62, 0.18),
	PARROT(false, 1.05, 0.13, 0.08, 0.05, 0.05, 0.38, 0.12, 0.3, 0.25, 0.42, 0.02, 0.55, 0.18, 0.58, 0.32, 0.47, 0.04),
	ALLAY(false, 1.05, 0.12, 0.2, 0.0, 0.0, 0.25, 0.1, 0.2, 0.08, 0.2, -0.08, 0.42, 0.0, 0.4, 0.16, 0.3, -0.1),
	AXOLOTL(false, 1.15, 0.25, 0.08, 0.15, -0.25, 0.22, 0.2, 0.18, 0.35, 0.38, 0.0, 0.3, 0.4, 0.25, 0.6, 0.48, 0.15),
	HORSE(true, 1.75, 0.42, 0.2, 0.75, -0.55, 1.2, 0.8, 1.0, 0.95, 1.5, 0.1, 1.9, 1.1, 1.8, 1.4, 1.6, 0.52),
	LLAMA(true, 1.6, 0.4, 0.2, 0.32, -0.38, 1.0, 0.75, 0.9, 0.45, 1.25, -0.1, 1.75, 0.55, 1.7, 0.95, 1.35, 0.2),
	CAMEL(true, 1.95, 0.5, 0.3, 0.65, -0.6, 1.6, 1.3, 1.4, 0.95, 2.0, 0.05, 2.45, 1.5, 2.4, 1.9, 2.15, 0.6);

	private static final Map<EntityType<?>, PetBody> KINDS = new HashMap<>();
	private static final Map<EntityType<?>, Float> SIZE = new HashMap<>();

	static {
		KINDS.put(EntityType.WOLF, WOLF);
		KINDS.put(EntityType.CAT, CAT);
		KINDS.put(EntityType.OCELOT, CAT);
		KINDS.put(EntityType.FOX, FOX);
		KINDS.put(EntityType.PARROT, PARROT);
		KINDS.put(EntityType.ALLAY, ALLAY);
		KINDS.put(EntityType.AXOLOTL, AXOLOTL);
		KINDS.put(EntityType.HORSE, HORSE);
		KINDS.put(EntityType.DONKEY, HORSE);
		KINDS.put(EntityType.MULE, HORSE);
		KINDS.put(EntityType.SKELETON_HORSE, HORSE);
		KINDS.put(EntityType.ZOMBIE_HORSE, HORSE);
		KINDS.put(EntityType.LLAMA, LLAMA);
		KINDS.put(EntityType.TRADER_LLAMA, LLAMA);
		KINDS.put(EntityType.CAMEL, CAMEL);
		// the same body, drawn at another size than the one the numbers above are for
		SIZE.put(EntityType.OCELOT, 1.25f);
		SIZE.put(EntityType.DONKEY, 0.87f / 1.1f);
		SIZE.put(EntityType.MULE, 0.92f / 1.1f);
		SIZE.put(EntityType.SKELETON_HORSE, 1f / 1.1f);
		SIZE.put(EntityType.ZOMBIE_HORSE, 1f / 1.1f);
	}

	private final boolean onBack;
	private final double beside, width, leg, front, hind, shoulder, hip, chest, chestZ, back, mid, head, headZ, face, faceZ, emitterUp, emitterForward;

	PetBody(boolean onBack, double beside, double width, double leg, double front, double hind, double shoulder, double hip, double chest, double chestZ, double back,
			double mid, double head, double headZ, double face, double faceZ, double emitterUp, double emitterForward) {
		this.onBack = onBack;
		this.beside = beside;
		this.width = width;
		this.leg = leg;
		this.front = front;
		this.hind = hind;
		this.shoulder = shoulder;
		this.hip = hip;
		this.chest = chest;
		this.chestZ = chestZ;
		this.back = back;
		this.mid = mid;
		this.head = head;
		this.headZ = headZ;
		this.face = face;
		this.faceZ = faceZ;
		this.emitterUp = emitterUp;
		this.emitterForward = emitterForward;
	}

	/** Its body, or null when no suit fits this kind of thing. */
	public static PetBody of(Entity e) {
		return e == null ? null : KINDS.get(e.getType());
	}

	public static PetBody of(EntityType<?> type) {
		return KINDS.get(type);
	}

	/** How much bigger than this body's own numbers {@code pet} is. */
	public static float size(LivingEntity pet) {
		return pet.getScale() * SIZE.getOrDefault(pet.getType(), 1f) * young(pet);
	}

	/** v0.18.12: how much smaller than a grown one's a young animal's body is drawn. */
	public static float young(LivingEntity pet) {
		return !pet.isBaby() ? 1f : pet.getType() == EntityType.CAMEL ? 0.45f : 0.5f;
	}

	// ------------------------------------------------------------------ whose it is

	/** Remember who looks after an animal that vanilla gives no owner: whoever last rode it, or fed it. */
	public static void initialize() {
		UseEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
			if (player instanceof ServerPlayer p && !p.isSpectator() && fedKind(entity) && ((Animal) entity).isFood(p.getItemInHand(hand))) {
				keep(p, (LivingEntity) entity);
			}
			// nobody gets on while a suit is climbing off over its back
			return entity instanceof LivingEntity pet && of(pet) != null && of(pet).onBack() && !player.isSpectator() && player.getVehicle() != pet && PetClimbs.holds(pet)
					? InteractionResult.FAIL : InteractionResult.PASS;
		});
	}

	private static boolean fedKind(Entity e) {
		return e.getType() == EntityType.OCELOT || e.getType() == EntityType.AXOLOTL;
	}

	/** Mounts nobody can tame. */
	private static boolean riddenKind(Entity e) {
		return e.getType() == EntityType.CAMEL || e.getType() == EntityType.SKELETON_HORSE || e.getType() == EntityType.ZOMBIE_HORSE;
	}

	/** {@code player} gets on (not behind somebody else): from the mixin. */
	public static void ridden(ServerPlayer player, LivingEntity mount) {
		if (riddenKind(mount) && !mount.isVehicle()) {
			keep(player, mount);
		}
	}

	private static void keep(ServerPlayer player, LivingEntity pet) {
		if (SentryLend.sentTo(pet) == null) { // in a suit it stays whose it is
			pet.setAttached(ModAttachments.PET_KEEPER, player.getUUID());
		}
	}

	/** Whose it is, as far as one player can be named (a fox may trust two); null for a wild one. */
	private static UUID keeper(Entity e) {
		UUID owner = e instanceof OwnableEntity o ? o.getOwnerUUID() : null;
		if (owner != null) {
			return owner;
		}
		if (e instanceof Allay a) {
			return a.getBrain().getMemory(MemoryModuleType.LIKED_PLAYER).orElse(null);
		}
		if (riddenKind(e) || fedKind(e) && (!(e instanceof Ocelot o) || ((OcelotAccessor) o).projecthero$trusts())) {
			return e.getAttached(ModAttachments.PET_KEEPER);
		}
		return null;
	}

	/** Is this animal {@code owner}'s: tamed by them, trusting them, carrying for them, or last ridden / fed by them where there is no taming? */
	public static boolean mine(Player owner, Entity pet) {
		return mine(owner.getUUID(), pet);
	}

	static boolean mine(UUID owner, Entity pet) {
		if (of(pet) == null) {
			return false;
		}
		return pet instanceof Fox fox ? ((FoxAccessor) fox).projecthero$trusts(owner) : owner.equals(keeper(pet));
	}

	/** In a suit of {@code owner}'s: has it become somebody else's? (An allay that had its item taken back is still welcome to it.) */
	static boolean lost(UUID owner, Entity pet) {
		return !mine(owner, pet) && !(pet instanceof Allay && keeper(pet) == null);
	}

	/** It isn't its own to turn: somebody is steering it, or it is lying down as a camel does. */
	static boolean steered(LivingEntity pet) {
		return pet.getControllingPassenger() instanceof Player || pet instanceof Camel c && c.isCamelSitting() || pet.isSleeping();
	}

	// ------------------------------------------------------------------ how big it is (blocks, a grown one of the usual size)

	/** v0.18.11 how high its back, its head or whoever sits on it reaches over its feet: a suit coming from above stays over that. */
	static double top(LivingEntity pet) {
		PetBody b = of(pet);
		double top = b == null ? pet.getBbHeight() : (Math.max(b.back, b.head) + 0.15) * size(pet) - low(pet, 0f);
		if (pet.isBaby()) { // its head is big for it
			top = Math.max(top, pet.getBbHeight() + 0.15);
		}
		for (Entity rider : pet.getIndirectPassengers()) {
			top = Math.max(top, rider.getY() + rider.getBbHeight() - pet.getY());
		}
		return top;
	}

	/** Does a suit get up off its back (a mount), or beside it on the ground? */
	public boolean onBack() {
		return onBack;
	}

	/** How far from its middle a suit stands beside it. */
	public double beside() {
		return beside;
	}

	/** The same for one getting on or off by itself: close up. */
	public double climbSide() {
		return width + (onBack ? 0.65 : 0.75);
	}

	/** The top of its back over its feet, and half the width of its body. */
	public double back() {
		return back;
	}

	public double side() {
		return width;
	}

	/** The shoulder emitters. */
	public double shoulderUp() {
		return emitterUp;
	}

	public double shoulderFwd() {
		return emitterForward;
	}

	/** Where on a mount's back ({@link #onBack}) the hand goes that a suit gets up on. */
	double handSide() {
		return width * 0.55;
	}

	double handFwd() {
		return mid - 0.25;
	}

	/** The shoulder emitters of {@code pet}, in the world. */
	public static Vec3 shoulders(LivingEntity pet) {
		PetBody b = of(pet);
		return pet.position().add(0, (b == null ? WOLF : b).emitterUp * size(pet), 0);
	}

	/** Vanilla's camel lying down and getting up (CamelAnimation): seconds, and by how many pixels its body is lower. */
	private static final float[][] LIES_DOWN = { { 0f, 0f }, { 1.3f, 0f }, { 1.8f, 6f }, { 2f, 19.9f } },
			GETS_UP = { { 0f, 19.9f }, { 0.7f, 19.9f }, { 1.4f, 12.76f }, { 1.8f, 10.1f }, { 2.3f, 2.9f }, { 2.6f, 0f } };

	/** How much lower {@code pet}'s back is right now than standing: a camel's, sitting or on its way (both sides). */
	public static float low(LivingEntity pet, float partial) {
		if (!(pet instanceof Camel c)) {
			return 0f;
		}
		float[][] keys = c.isCamelSitting() ? LIES_DOWN : GETS_UP;
		float s = (c.getPoseTime() + partial) / 20f, px = keys[keys.length - 1][1];
		for (int i = 1; i < keys.length; i++) {
			if (s < keys[i][0]) {
				px = Mth.clampedLerp(keys[i - 1][1], keys[i][1], (s - keys[i - 1][0]) / (keys[i][0] - keys[i - 1][0]));
				break;
			}
		}
		return px / 16f * size(pet);
	}

	/** Where one of a flying suit's twelve parts goes on {@code pet}, from its feet. */
	public static Vec3 spot(MicroRepeaterSchedule.Part p, LivingEntity pet) {
		PetBody b = of(pet);
		return b == null || b == WOLF ? PetPlates.spot(p, pet.yBodyRot, size(pet)) : b.spot(p, pet.yBodyRot, size(pet));
	}

	public Vec3 spot(MicroRepeaterSchedule.Part p, float yaw, float scale) {
		if (this == WOLF) {
			return PetPlates.spot(p, yaw, scale);
		}
		double[] at = switch (p) { // right, up, forward
			case RIGHT_GAUNTLET -> new double[] { width * 0.6, leg, front };
			case LEFT_GAUNTLET -> new double[] { -width * 0.6, leg, front };
			case RIGHT_BOOT -> new double[] { width * 0.6, leg, hind };
			case LEFT_BOOT -> new double[] { -width * 0.6, leg, hind };
			case RIGHT_SHOULDER -> new double[] { width, shoulder, front };
			case LEFT_SHOULDER -> new double[] { -width, shoulder, front };
			case RIGHT_HIP -> new double[] { width, hip, hind };
			case LEFT_HIP -> new double[] { -width, hip, hind };
			case CHEST -> new double[] { 0, chest, chestZ };
			case BACK -> new double[] { 0, back, mid };
			case HELMET -> new double[] { 0, head, headZ };
			case FACEPLATE -> new double[] { 0, face, faceZ };
		};
		Vec3 fwd = Vec3.directionFromRotation(0f, yaw), right = new Vec3(-fwd.z, 0, fwd.x);
		return right.scale(at[0]).add(0, at[1], 0).add(fwd.scale(at[2])).scale(scale);
	}
}
