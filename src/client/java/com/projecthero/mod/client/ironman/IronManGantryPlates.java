package com.projecthero.mod.client.ironman;

import org.joml.Vector3f;

import com.projecthero.mod.ironman.gantry.GantryFilm;
import com.projecthero.mod.ironman.gantry.GantryTimeline;
import com.projecthero.mod.ironman.gantry.GantryTimeline.Plan;
import com.projecthero.mod.ironman.gantry.StarkGantryFloorBlockEntity;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.11 (user: "Use all the new iron man preview suitup animations in game please"): the wearer's side of the Stark Gantry's film
 * ({@link GantryFilm}). The parts the arms carry are the worn piece's own ({@link SuitFilmPlates}); a piece whose real stack is still
 * (or again) in the floor lies on its trays in the pit, the same film on an armour stand ({@link #standing}).
 */
public final class IronManGantryPlates {
	private IronManGantryPlates() {
	}

	/** The helmet round the wearer's eyes, or null when no gantry is at work on it. */
	static IronManFilmVisor.Helmet helmet(LocalPlayer player, float partialTick) {
		StarkGantryFloorBlockEntity be = IronManGantryBuild.sequence(player);
		if (be == null || !be.plan().has(GantryTimeline.HEAD)) {
			return null;
		}
		Plan plan = be.plan();
		float t = be.frameAt(partialTick), s = plan.film(t);
		if (!plan.up() && s >= GantryTimeline.FACE_SHUT) {
			return null;
		}
		return new IronManFilmVisor.Helmet(GantryFilm.sides(s, plan.up()), GantryFilm.visor(s, plan.up()), plan.up() ? t - plan.faceTick() : -1f);
	}

	static IronManPlates.Choreo of(Player player, float partialTick) {
		StarkGantryFloorBlockEntity be = IronManGantryBuild.sequence(player);
		return be == null ? null : standing(moment(be, partialTick, armsRound(player)));
	}

	/** The pieces in the pit (worn by an armour stand at the wearer's place on the lift). */
	public static IronManPlates.Choreo standing(GantryFilm.Moment moment) {
		if (!moment.plan.has(GantryTimeline.HEAD)) {
			return new SuitFilmPlates.Solid(moment, null);
		}
		Vector3f right = moment.carry("helmR"), left = moment.carry("helmL"), plate = moment.carry("face"), dome = moment.plan.dome() ? moment.carry("dome") : null;
		return new SuitFilmPlates.Solid(moment, (part, face, row, rows, col, cols, p) -> {
			if (part == IronManPlates.DOME) {
				if (dome != null) {
					carried(p, dome);
				}
			} else if (part == IronManPlates.HEAD) {
				head(moment, right, left, plate, face, col, p);
			}
		});
	}

	/** Off his head it no longer turns with it. */
	private static void carried(IronManPlates.Plate p, Vector3f by) {
		p.carry(by.x, by.y, by.z);
		if (by.lengthSquared() > 1.0e-6f) {
			p.detach();
		}
	}

	/** The helmet the way it went on before the film (user: "please use the old way"): two half shells from the sides, then the faceplate over the top. */
	private static void head(GantryFilm.Moment m, Vector3f right, Vector3f left, Vector3f plate, int face, int col, IronManPlates.Plate p) {
		boolean up = m.plan.up();
		if (face == IronManPlates.FRONT) {
			carried(p, plate);
			p.ajar(1f - GantryFilm.face(m.t, up), IronManPlates.Hinge.TOP_EDGE, 96f);
			return;
		}
		if (face == IronManPlates.BOTTOM) {
			if (!GantryFilm.met(m.t, up)) {
				p.hide();
			}
			return;
		}
		// the crown and the back of each half stand open on its side plate until they meet
		boolean side = face == IronManPlates.OUTER || face == IronManPlates.INNER, his = face == IronManPlates.OUTER || !side && col == 0;
		carried(p, his ? right : left);
		if (!side) {
			p.ajar(GantryFilm.shells(m.t, up), his ? IronManPlates.Hinge.OUTER_EDGE : IronManPlates.Hinge.INNER_EDGE, face == IronManPlates.TOP ? 48f : 60f);
		}
	}

	/** This gantry's film right now. */
	public static GantryFilm.Moment moment(StarkGantryFloorBlockEntity be, float partialTick, double round) {
		Plan plan = be.plan();
		return new GantryFilm.Moment(plan, plan.film(be.frameAt(partialTick)), be.held(), round);
	}

	private static float film(StarkGantryFloorBlockEntity be, float partialTick) {
		return be.plan().film(be.frameAt(partialTick));
	}

	// ---------------- the lights, the skin ----------------

	/** Is the piece in {@code slot} still open (its lights stay dark until it is locked)? */
	static boolean open(StarkGantryFloorBlockEntity be, EquipmentSlot slot, float partialTick) {
		Plan plan = be.plan();
		float s = film(be, partialTick);
		return switch (slot) {
			case HEAD -> plan.has(GantryTimeline.HEAD) && (plan.up() ? s < GantryTimeline.FACE_SHUT : s < (plan.dome() ? GantryFilm.DOME_HOME : GantryTimeline.FACE_SHUT));
			case CHEST -> plan.has(GantryTimeline.CHEST) && s < GantryFilm.REACTOR;
			case LEGS -> plan.has(GantryTimeline.LEGS) && s < GantryFilm.LEGS_ON;
			case FEET -> plan.has(GantryTimeline.FEET) && s < GantryFilm.BOOTS_ON;
			default -> false;
		};
	}

	/** Does the skin's outer layer still show on {@code region}? Up to when the inner frame over it sinks under the first plate. */
	static boolean bare(StarkGantryFloorBlockEntity be, int region, float partialTick) {
		Plan plan = be.plan();
		float s = film(be, partialTick);
		return switch (region) {
			case IronManSkinOverlay.HAT -> plan.has(GantryTimeline.HEAD) && s < GantryFilm.HEAD_FROM + 1.5f;
			case IronManSkinOverlay.JACKET -> plan.has(GantryTimeline.CHEST) && s < GantryFilm.JACKET_OFF;
			case IronManSkinOverlay.SLEEVES -> plan.has(GantryTimeline.CHEST) && s < GantryFilm.SLEEVES_OFF;
			default -> plan.has(GantryTimeline.LEGS) && s < GantryFilm.PANTS_OFF;
		};
	}

	/** First person: he holds his arms out in front of him, where he can see the plates go on; to everyone else, straight out to his sides. */
	public static double armsRound(Player player) {
		Minecraft mc = Minecraft.getInstance();
		return player == mc.player && mc.getCameraEntity() == player && mc.options.getCameraType().isFirstPerson() ? 0.34 : GantryTimeline.SIDEWAYS;
	}
}
