package com.projecthero.mod.client.ironman;

import com.mojang.blaze3d.vertex.PoseStack;

import com.projecthero.mod.ironman.gantry.GantryFilm;
import com.projecthero.mod.ironman.gantry.GantryTimeline;
import com.projecthero.mod.ironman.gantry.GantryTimeline.Plan;
import com.projecthero.mod.ironman.gantry.StarkGantryFloorBlockEntity;
import com.projecthero.mod.ironman.gantry.SuitFilm;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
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
		return new IronManFilmVisor.Helmet(SuitFilm.ss(11.75f, 12.4f, s), SuitFilm.ss(13.28f, GantryTimeline.FACE_SHUT, s), plan.up() ? t - plan.faceTick() : -1f);
	}

	static IronManPlates.Choreo of(Player player, float partialTick) {
		StarkGantryFloorBlockEntity be = IronManGantryBuild.sequence(player);
		return be == null ? null : new SuitFilmPlates.Solid(moment(be, partialTick, armsRound(player)));
	}

	/** The pieces in the pit (worn by an armour stand at the wearer's place on the lift). */
	public static IronManPlates.Choreo standing(GantryFilm.Moment moment) {
		return new SuitFilmPlates.Solid(moment);
	}

	/** This gantry's film right now. */
	public static GantryFilm.Moment moment(StarkGantryFloorBlockEntity be, float partialTick, double round) {
		Plan plan = be.plan();
		return new GantryFilm.Moment(plan, plan.film(be.frameAt(partialTick)), be.held(), round);
	}

	private static float film(StarkGantryFloorBlockEntity be, float partialTick) {
		return be.plan().film(be.frameAt(partialTick));
	}

	// ---------------- the lights, the skin, the inner frame ----------------

	/** Is the piece in {@code slot} still open (its lights stay dark until it is locked)? */
	static boolean open(StarkGantryFloorBlockEntity be, EquipmentSlot slot, float partialTick) {
		Plan plan = be.plan();
		float s = film(be, partialTick);
		return switch (slot) {
			case HEAD -> plan.has(GantryTimeline.HEAD) && s < 13.85f;
			case CHEST -> plan.has(GantryTimeline.CHEST) && s < 10.1f;
			case LEGS -> plan.has(GantryTimeline.LEGS) && s < 4.72f;
			case FEET -> plan.has(GantryTimeline.FEET) && s < 2.47f;
			default -> false;
		};
	}

	/** Does the skin's outer layer still show on {@code region} (the suit or its frame is not over it yet)? */
	static boolean bare(StarkGantryFloorBlockEntity be, int region, float partialTick) {
		Plan plan = be.plan();
		float s = film(be, partialTick);
		return switch (region) {
			case IronManSkinOverlay.HAT -> plan.has(GantryTimeline.HEAD) && s < 11.75f;
			case IronManSkinOverlay.JACKET -> plan.has(GantryTimeline.CHEST) && s < 7.75f;
			case IronManSkinOverlay.SLEEVES -> plan.has(GantryTimeline.CHEST) && s < 6.2f;
			default -> plan.has(GantryTimeline.LEGS) && s < 3.3f;
		};
	}

	/** When the last plate over each band (0 = top) of the frame is home: the chest, its back, an arm, a leg. */
	private static final float[] CHEST = { 9.43f, 9.02f, 8.75f }, BACK = { 8.05f, 8.4f, 8.1f }, ARM = { 9.85f, 6.8f, 6.34f, 5.98f }, LEG = { 4.6f, 3.5f, 2.35f };

	/** The silver inner frame running up his legs, up his arms from the hands, and up his chest, each just ahead of its plates. */
	static void renderFrame(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player,
			PlayerModel<AbstractClientPlayer> model, float partialTick) {
		StarkGantryFloorBlockEntity be = IronManGantryBuild.sequence(player);
		if (be == null) {
			return;
		}
		Plan plan = be.plan();
		float s = film(be, partialTick);
		if (s < 2.3f || s > 10.1f) {
			return;
		}
		IronManInnerFrame.draw(pose, buffers, light, player, model, new IronManInnerFrame.State() {
			private float late(int part) {
				return part == IronManPlates.L_ARM || part == IronManPlates.L_LEG ? 0.12f : 0f;
			}

			@Override
			public float out(int part, int row) {
				boolean leg = part == IronManPlates.R_LEG || part == IronManPlates.L_LEG, arm = part == IronManPlates.R_ARM || part == IronManPlates.L_ARM;
				if (!plan.has(leg ? row == 2 && !plan.has(GantryTimeline.LEGS) ? GantryTimeline.FEET : GantryTimeline.LEGS : GantryTimeline.CHEST)) {
					return 0f;
				}
				int n = arm ? 4 : 3;
				float from = leg ? 2.3f : arm ? 5.2f : 6.9f, to = leg ? 3.6f : arm ? 6.4f : 8f, step = (to - from) / n, a = from + step * (n - 1 - row);
				return SuitFilm.ss(a, a + step * 1.2f, s);
			}

			private float over(float[] home, int part, int row) {
				return SuitFilm.clamp((s - home[row] - late(part) + 0.3f) / 0.3f);
			}

			@Override
			public float covered(int part, int row) {
				return over(part == IronManPlates.BODY ? CHEST : part == IronManPlates.R_LEG || part == IronManPlates.L_LEG ? LEG : ARM, part, row);
			}

			@Override
			public float backCovered(int part, int row) {
				return part == IronManPlates.BODY ? over(BACK, part, row) : covered(part, row);
			}

			@Override
			public float reactor() {
				return 0f; // it lights in the chest plate
			}
		});
	}

	/** First person: he holds his arms out in front of him, where he can see the plates go on; to everyone else, straight out to his sides. */
	public static double armsRound(Player player) {
		Minecraft mc = Minecraft.getInstance();
		return player == mc.player && mc.getCameraEntity() == player && mc.options.getCameraType().isFirstPerson() ? 0.34 : GantryTimeline.SIDEWAYS;
	}
}
