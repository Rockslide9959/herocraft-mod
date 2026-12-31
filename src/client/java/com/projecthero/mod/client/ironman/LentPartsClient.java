package com.projecthero.mod.client.ironman;

import java.util.HashMap;
import java.util.Map;

import org.joml.Quaternionf;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.entity.LentParts;
import com.projecthero.mod.ironman.entity.PetBody;
import com.projecthero.mod.ironman.suit.IronManSuit;
import com.projecthero.mod.ironman.suit.IronManSuits;
import com.projecthero.mod.ironman.suit.MicroRepeaterCall;
import com.projecthero.mod.ironman.suit.MicroRepeaterSchedule;
import com.projecthero.mod.ironman.suit.MicroRepeaterSchedule.Part;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: a suit sent with Micro-Repeaters on ({@link LentParts}) is drawn by {@link MicroRepeaterClient} like any called one; this is what is
 * different about it -- the parts still on whoever gives it back, the place it is put together again on, and a dog's side of both.
 */
final class LentPartsClient {
	/** A part leaving a dog grows from its plates' size to a suit's, and back when it comes to one. */
	private static final float ON_DOG = 0.45f;
	/** Ticks a dog's plates take to fold away into the part that leaves. */
	private static final float FOLD_UP = 5f;
	/** Entity the parts fly to -> whom they come off; rebuilt every frame drawn. */
	private static final Map<Integer, Entity> GIVERS = new HashMap<>();

	private LentPartsClient() {
	}

	private static float folded(PetBody b) {
		return b == PetBody.WOLF ? ON_DOG : Mth.clamp(ON_DOG * 1.25f / PetArmorPlates.of(b).onSuit(), 0.2f, 1f);
	}

	static void clear() {
		GIVERS.clear();
	}

	/** Before a frame's parts are drawn: who is giving one back, and where the parts still on them are. */
	static void prepare(ClientLevel level, float partial) {
		GIVERS.clear();
		for (Entity e : level.entitiesForRendering()) {
			LentParts.Leaving lv = e.getAttached(ModAttachments.LENT_LEAVING);
			if (lv == null) {
				continue;
			}
			GIVERS.put(lv.target(), e);
			SuitFlightClient.Flight f = SuitFlightClient.of(lv.target());
			if (f != null && f.newest().time() >= lv.start() && e instanceof Player) {
				for (Part p : MicroRepeaterSchedule.PARTS) {
					if (f.held(p.ordinal(), partial)) {
						MicroRepeaterClient.Frame at = MicroRepeaterClient.bodyFrame(e, p, partial);
						f.drawnOn(p.ordinal(), at.pos(), at.rot(), partial);
					}
				}
			}
		}
	}

	/** Do the parts that fly to entity {@code target} come off somebody (so there is no standing suit to draw)? */
	static boolean given(int target) {
		return GIVERS.containsKey(target);
	}

	static Entity giver(int target) {
		return GIVERS.get(target);
	}

	static boolean heldAny(Entity e) {
		for (Part p : MicroRepeaterSchedule.PARTS) {
			if (held(e, p, 0f)) {
				return true;
			}
		}
		return false;
	}

	/** Goes this suit plate by plate (the Mk XVI, from and to anybody but an animal)? */
	static boolean plates(String suitId, Entity to, int target) {
		return PlateFlight.is(suitId) && PetBody.of(GIVERS.get(target)) == null && (to == null || PetBody.of(to) == null);
	}

	/** A part that has just left a dog: small and folded, not an arm's plates in the air. */
	static MicroRepeaterClient.Frame fromGiver(int target, float since, MicroRepeaterClient.Frame fr) {
		PetBody b = PetBody.of(GIVERS.get(target));
		return b != null
				? new MicroRepeaterClient.Frame(fr.pos(), fr.rot(), fr.scale() * Mth.lerp(Mth.clamp(since / 8f, 0f, 1f), folded(b), 1f), 1f) : fr;
	}

	/** Is part {@code p} still on {@code e}, who is giving the suit back? */
	static boolean held(Entity e, Part p, float partial) {
		LentParts.Leaving lv = e.getAttached(ModAttachments.LENT_LEAVING);
		if (lv == null) {
			return false;
		}
		SuitFlightClient.Flight f = SuitFlightClient.of(lv.target());
		return f == null || f.newest().time() < lv.start() ? e.level().getGameTime() - lv.start() < 20 : f.held(p.ordinal(), partial);
	}

	/** Is part {@code p} still on {@code e}, or has it left less than {@code ticks} ago? */
	static boolean on(Entity e, Part p, float ticks, float partial) {
		LentParts.Leaving lv = e.getAttached(ModAttachments.LENT_LEAVING);
		if (lv == null) {
			return false;
		}
		SuitFlightClient.Flight f = SuitFlightClient.of(lv.target());
		return held(e, p, partial) || f != null && f.since(p.ordinal(), partial) < ticks;
	}

	/** How much of part {@code p} is on a dog (0 = nothing, 1 = all its plates in place), for {@link WolfArmorLayer}; and which suit. */
	static float onDog(LivingEntity dog, Part p, float partial) {
		LentParts.Leaving lv = dog.getAttached(ModAttachments.LENT_LEAVING);
		if (lv != null) {
			SuitFlightClient.Flight f = SuitFlightClient.of(lv.target());
			return held(dog, p, partial) ? 1f : f == null ? 0f : 1f - Mth.clamp(f.since(p.ordinal(), partial) / FOLD_UP, 0f, 1f);
		}
		MicroRepeaterCall.State st = dog.getAttached(ModAttachments.LENT_PARTS);
		return st == null || !st.on(p) ? 0f : st.timing().unfold(p, dog.level().getGameTime() - st.start() + partial);
	}

	/** Are the parts on {@code dog} drawn as parts by now? */
	static boolean showing(LivingEntity dog) {
		if (suitOn(dog) == null) {
			return false;
		}
		for (Part p : MicroRepeaterSchedule.PARTS) {
			if (onDog(dog, p, 1f) > 0f) {
				return true;
			}
		}
		return false;
	}

	static String suitOn(LivingEntity dog) {
		LentParts.Leaving lv = dog.getAttached(ModAttachments.LENT_LEAVING);
		MicroRepeaterCall.State st = dog.getAttached(ModAttachments.LENT_PARTS);
		return lv != null ? lv.suitId() : st == null ? null : st.suitId();
	}

	/** Does the suit hide what {@code e} wears themself in {@code slot} (a part of it has landed there, or not left yet)? */
	static boolean covers(Entity e, EquipmentSlot slot) {
		if (!(e instanceof Player)) {
			return false;
		}
		MicroRepeaterCall.State st = e.getAttached(ModAttachments.LENT_PARTS);
		boolean leaving = e.hasAttached(ModAttachments.LENT_LEAVING);
		if (st == null && !leaving) {
			return false;
		}
		for (Part p : MicroRepeaterSchedule.PARTS) {
			if (p.slot == slot && (st != null && st.on(p) || leaving && held(e, p, 0f))) {
				return true;
			}
		}
		return false;
	}

	static boolean coversAny(Entity e) {
		return e instanceof Player && (e.hasAttached(ModAttachments.LENT_PARTS) || e.hasAttached(ModAttachments.LENT_LEAVING));
	}

	/** What the parts still on {@code e} are drawn with, or null when they aren't giving one back (or are drawn in the whole suit still). */
	static MicroRepeaterClient.Live leaving(Player e) {
		LentParts.Leaving lv = e.getAttached(ModAttachments.LENT_LEAVING);
		IronManSuit suit = lv == null || IronManSentryClient.lent(e) != null ? null : IronManSuits.byId(lv.suitId());
		return suit == null ? null : MicroRepeaterClient.plain(suit);
	}

	/** Part {@code p}'s place on a dog, or on the spot where the suit is put together again. */
	static MicroRepeaterClient.Frame place(Entity e, Part p, float partial) {
		Vec3 feet = e.getPosition(partial);
		PetBody b = PetBody.of(e);
		if (b != null && e instanceof LivingEntity dog) {
			float yaw = Mth.rotLerp(partial, dog.yBodyRotO, dog.yBodyRot);
			return new MicroRepeaterClient.Frame(feet.add(b.spot(p, yaw, PetBody.size(dog))), MicroRepeaterClient.frameRot(yaw, new Quaternionf()), folded(b), 1f);
		}
		return MicroRepeaterClient.onSuit(feet, e.getYRot(), new Quaternionf(), Vec3.ZERO, MicroRepeaterClient.restPoint(p, false));
	}

	/** What has landed: on a dog the part shrinks as its plates come out of it; at home it stands there. */
	static void landed(PoseStack pose, MultiBufferSource buffers, ClientLevel level, Vec3 cam, MicroRepeaterClient.Live l, Entity e, float partial) {
		boolean home = e instanceof IronManSentryEntity s && s.stepKind() == IronManSentryEntity.STEP_PARTS_BACK;
		if (!home && PetBody.of(e) == null) {
			return;
		}
		for (Part p : MicroRepeaterSchedule.PARTS) {
			if (!l.state().on(p)) {
				continue;
			}
			if (home) {
				MicroRepeaterClient.drawStanding(pose, buffers, level, cam, l, p, e.getPosition(partial), e.getYRot());
			} else {
				float u = l.timing().unfold(p, l.age());
				if (u < 0.45f) {
					MicroRepeaterClient.Frame at = place(e, p, partial);
					MicroRepeaterClient.drawFlying(pose, buffers, level, cam, l, p, false,
							new MicroRepeaterClient.Frame(at.pos(), at.rot(), at.scale() * (1f - u / 0.45f), 1f));
				}
			}
		}
	}
}
