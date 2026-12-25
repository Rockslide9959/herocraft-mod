package com.projecthero.mod.client.ironman;

import com.mojang.blaze3d.vertex.PoseStack;

import com.projecthero.mod.client.ironman.IronManPlates.Hinge;
import com.projecthero.mod.client.ironman.IronManPlates.Plate;
import com.projecthero.mod.ironman.gantry.GantryArms;
import com.projecthero.mod.ironman.gantry.GantryTimeline;
import com.projecthero.mod.ironman.gantry.GantryTimeline.Plan;
import com.projecthero.mod.ironman.gantry.StarkGantryFloorBlockEntity;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user: "remake the gantry animations to match more what happens in the video"): the Stark Gantry's suit-up and removal
 * in plates ({@link IronManPlates}). The parts the arms carry are the worn piece's own plates, moved off the body by
 * {@link GantryTimeline#carry}; the renderer's arms ({@code GantryArms}) hold them at the same points. A piece whose real stack is still (or
 * again) in the floor stands on its trays in the pit: the same choreography on an armour stand ({@link #standing}).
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
		float t = be.frameAt(partialTick), a = t - plan.head();
		if (plan.up()) {
			return new IronManFilmVisor.Helmet(GantryTimeline.smooth((a - GantryTimeline.HELM_FIT + 5) / 6f), GantryTimeline.visor(t, plan),
					a - GantryTimeline.FACE_SHUT);
		}
		return a < 0f ? null : new IronManFilmVisor.Helmet(1f - GantryTimeline.smooth((a - GantryTimeline.OFF_HELM_GRIP - 1) / 5f),
				GantryTimeline.visor(t, plan), -1f);
	}

	static IronManPlates.Choreo of(Player player, float partialTick) {
		StarkGantryFloorBlockEntity be = IronManGantryBuild.sequence(player);
		if (be == null) {
			return null;
		}
		Plan plan = be.plan();
		float t = be.frameAt(partialTick);
		boolean swap = be.swapping();
		float[][] carry = carries(plan, t);
		float[][] sleeves = sleeves(plan, t, armsRound(player));
		// the empty boots stay on the pad while he steps forward out of them
		float[] boots = { 0f, 0f, 0f };
		boolean left = !plan.up() && !swap && t > plan.out() + GantryTimeline.OUT_STEP;
		float sunk = plan.up() ? 0f : 0.55f * GantryTimeline.bootsSunk(t, plan, swap);
		boots[1] = -sunk;
		if (left) {
			Vec3 d = be.standAt().add(0, GantryTimeline.lift(t, plan), 0).subtract(player.getPosition(partialTick));
			Vec3 f = Vec3.atLowerCornerOf(be.facing().getNormal());
			boots[1] += (float) d.y;
			boots[2] = (float) -(d.x * f.x + d.z * f.z);
		}
		return (part, face, row, rows, col, cols, p) -> plate(plan, t, carry, sleeves, boots, left, part, face, row, col, cols, p);
	}

	/** The pieces in the pit, at the same places (worn by an armour stand at the wearer's place up on the lift). */
	public static IronManPlates.Choreo standing(StarkGantryFloorBlockEntity be, float partialTick) {
		Plan plan = be.plan();
		float t = be.frameAt(partialTick);
		float[][] carry = carries(plan, t), sleeves = sleeves(plan, t, GantryTimeline.OUT_Y);
		float[] boots = { 0f, 0f, 0f };
		return (part, face, row, rows, col, cols, p) -> plate(plan, t, carry, sleeves, boots, false, part, face, row, col, cols, p);
	}

	private static float[][] carries(Plan plan, float t) {
		float[][] carry = new float[GantryTimeline.CARRIES][];
		for (int c = 0; c < carry.length; c++) {
			carry[c] = GantryTimeline.carry(c, t, plan);
		}
		return carry;
	}

	/** How far each sleeve (right, left) is off his arm's place while it stands in the pit round its ring or goes up inside it; null otherwise. */
	private static float[][] sleeves(Plan plan, float t, double round) {
		if (!plan.has(GantryTimeline.CHEST) || GantryTimeline.nested(t, plan) < 0f) {
			return null;
		}
		float[][] out = new float[2][];
		GantryArms.Work w = new GantryArms.Work(plan, t, round);
		float b = GantryTimeline.BODY;
		for (int i = 0; i < 2; i++) {
			int s = i == 0 ? 1 : -1;
			Vec3 v = w.ring(s).subtract(s * GantryTimeline.RING_X, GantryTimeline.RING_Y, GantryTimeline.RING_Z);
			out[i] = new float[] { (float) (s * (GantryTimeline.RING_X / b - 6.0 / 16) + v.x / b),
					(float) ((GantryTimeline.TRAY + 0.01 - GantryTimeline.LIFT) / b - 12.0 / 16 + v.y / b), (float) (GantryTimeline.RING_Z / b + v.z / b) };
		}
		return out;
	}

	private static void plate(Plan plan, float t, float[][] carry, float[][] sleeves, float[] boots, boolean left, int part, int face, int row, int col, int cols, Plate p) {
		boolean up = plan.up();
		switch (part) {
			case IronManPlates.R_BOOT, IronManPlates.L_BOOT -> {
				if (!plan.has(GantryTimeline.FEET)) {
					return;
				}
				float a = t - plan.low();
				boolean right = part == IronManPlates.R_BOOT;
				if (up) {
					// it comes up open on its sole and closes round his foot
					carried(p, carry[GantryTimeline.C_BOOT], right ? 1f : -1f);
					if (face != IronManPlates.BOTTOM) {
						int shut = right ? GantryTimeline.BOOT_R : GantryTimeline.BOOT_L;
						p.ajar(1f - GantryTimeline.smooth((a - shut + 6) / 6f), Hinge.BOTTOM_EDGE, 62f);
					}
					return;
				}
				if (face != IronManPlates.BOTTOM) {
					p.ajar(GantryTimeline.smooth((a - GantryTimeline.OFF_BOOTS - (right ? 0 : 2)) / 6f), Hinge.BOTTOM_EDGE, 82f);
				}
				if (GantryTimeline.bootsSunk(t, plan, false) >= 1f) {
					p.hide();
				} else {
					p.carry(boots[0], boots[1], boots[2]);
					if (left) {
						p.detach();
					}
				}
			}
			case IronManPlates.R_LEG, IronManPlates.L_LEG -> {
				if (plan.has(GantryTimeline.LEGS)) {
					leg(plan, t - plan.low(), carry[GantryTimeline.C_LEG], part == IronManPlates.R_LEG ? 1f : -1f, face, row, p);
				}
			}
			case IronManPlates.BODY -> {
				if (plan.has(GantryTimeline.CHEST)) {
					body(plan, t - plan.chest(), carry, face, row, col, p);
				}
			}
			case IronManPlates.R_ARM, IronManPlates.L_ARM -> {
				if (plan.has(GantryTimeline.CHEST)) {
					float n = GantryTimeline.nested(t, plan);
					if (n >= 0f && n < 1f && sleeves != null) {
						sleeve(n, sleeves[part == IronManPlates.R_ARM ? 0 : 1], face, row, p);
						return;
					}
					float d = face == IronManPlates.TOP ? -1f : face == IronManPlates.BOTTOM ? 10f : -0.5f + 3f * row;
					float a = t - plan.chest() - GantryTimeline.ringAt(d, plan);
					// the ring runs over a plate and leaves it shut; coming off it takes the plate with it
					p.shut(up ? (a + 1f) / 4f : 1f - (a + 1f) / 3f, face == IronManPlates.TOP ? Hinge.INNER_EDGE : face == IronManPlates.BOTTOM
							? Hinge.BACK_EDGE : Hinge.BOTTOM_EDGE, face == IronManPlates.INNER ? 40f : 75f);
				}
			}
			case IronManPlates.HEAD -> {
				if (plan.has(GantryTimeline.HEAD)) {
					head(plan, t - plan.head(), t, carry, face, row, col, p);
				}
			}
			case IronManPlates.DOME -> {
				if (plan.dome()) {
					carried(p, carry[GantryTimeline.C_DOME], 1f);
				}
			}
			default -> {
			}
		}
	}

	/** On its way between the pit and the body; off him it no longer turns with the limb. */
	private static boolean carried(Plate p, float[] c, float side) {
		if (c == null) {
			p.hide();
			return false;
		}
		p.carry(c[0] * side, c[1], c[2]);
		if (Math.abs(c[0]) + Math.abs(c[1]) + Math.abs(c[2]) > 0.001f) {
			p.detach();
		}
		return true;
	}

	/** The ring's height on a sleeve standing in the pit (pixels down from its top). */
	private static final float RING_DOWN = 2.6f;

	/** A sleeve standing in the pit in its ring ({@code n} 0), each band sliding along into the ring and stowed there (1). */
	private static void sleeve(float n, float[] at, int face, int row, Plate p) {
		p.carry(at[0], at[1], at[2]);
		p.detach();
		if (face >= IronManPlates.TOP) {
			if (n > 0f) {
				p.hide();
			}
			return;
		}
		float gap = 1.5f + 3f * row - RING_DOWN, run = n * 9f;
		if (n > 0f && run >= Math.abs(gap)) {
			p.hide();
		} else {
			p.move(0f, Math.signum(gap) * run, 0f);
		}
	}

	/** A leg shell: the outer plate with the front and back standing open on it; they close round the leg, the inner one last. */
	private static void leg(Plan plan, float a, float[] c, float side, int face, int row, Plate p) {
		boolean up = plan.up();
		if (!carried(p, c, side)) {
			return;
		}
		if (face == IronManPlates.INNER || face == IronManPlates.TOP) {
			p.shut(up ? (a - GantryTimeline.LEG_FIT - 1 - row) / 4f : 1f - (a - 2 - row) / 4f, Hinge.BACK_EDGE, 85f);
			return;
		}
		if (face == IronManPlates.OUTER) {
			// the lower plate slides home in the upper one's track
			float slid = up ? 1f - GantryTimeline.smooth((a - GantryTimeline.LEG_FIT) / 4f) : GantryTimeline.smooth((a - 3) / 5f);
			if (row > 0) {
				p.move(0.7f * slid, 2.6f * slid, 0f);
			}
			return;
		}
		float open = up ? 1f - GantryTimeline.smooth((a - GantryTimeline.LEG_FIT + 3 - 2f * row) / 5f) : GantryTimeline.smooth((a - 3 + row) / 5f);
		p.ajar(open, Hinge.OUTER_EDGE, 72f);
	}

	private static void body(Plan plan, float a, float[][] carry, int face, int row, int col, Plate p) {
		boolean up = plan.up();
		switch (face) {
			case IronManPlates.BACK, IronManPlates.TOP, IronManPlates.OUTER, IronManPlates.INNER -> {
				if (!carried(p, carry[GantryTimeline.C_BACK], 1f)) {
					return;
				}
				if (face == IronManPlates.TOP) {
					// the shoulder yoke stays up until the chest plate is in
					p.ajar(up ? 1f - GantryTimeline.smooth((a - GantryTimeline.FRONT_FIT) / 4f) : GantryTimeline.smooth((a - GantryTimeline.OFF_BOLT) / 4f),
							Hinge.BACK_EDGE, 62f);
				} else if (face != IronManPlates.BACK) {
					// the flanks stand open behind him, then wrap forward one after another
					p.ajar(up ? 1f - GantryTimeline.smooth((a - GantryTimeline.BACK_FIT - 1.5f * row) / 6f)
							: GantryTimeline.smooth((a - GantryTimeline.OFF_FRONT_OUT - 3 - 1.5f * (2 - row)) / 6f), Hinge.BACK_EDGE, 78f);
				}
			}
			case IronManPlates.FRONT -> {
				if (row > 0) {
					// the waist: two rows sliding down out of the chest plate
					float k = up ? (a - GantryTimeline.WAIST - 2f * (row - 1)) / 5f : 1f - (a - GantryTimeline.OFF_BOLT + 5 - 1.5f * (2 - row)) / 4f;
					p.shut(k, Hinge.TOP_EDGE, 16f);
					return;
				}
				if (!carried(p, carry[GantryTimeline.C_FRONT], 1f)) {
					return;
				}
				float open = up ? 1f - GantryTimeline.smooth((a - GantryTimeline.FRONT_FIT + 4) / 5f)
						: GantryTimeline.smooth((a - GantryTimeline.OFF_FRONT) / 5f);
				p.ajar(open, col == 0 ? Hinge.INNER_EDGE : Hinge.OUTER_EDGE, 24f);
			}
			default -> {
				if (up ? a < GantryTimeline.WAIST + 4 : a > GantryTimeline.OFF_BOLT - 3) {
					p.hide();
				}
			}
		}
	}

	private static void head(Plan plan, float a, float t, float[][] carry, int face, int row, int col, Plate p) {
		boolean up = plan.up();
		if (face == IronManPlates.FRONT) {
			if (carried(p, carry[GantryTimeline.C_FACE], 1f)) {
				p.ajar(1f - GantryTimeline.face(t, plan), Hinge.TOP_EDGE, 96f);
			}
			return;
		}
		if (face == IronManPlates.BOTTOM) {
			if (up ? a < GantryTimeline.HELM_FIT : a > GantryTimeline.OFF_HELM_GRIP + 1) {
				p.hide();
			}
			return;
		}
		// two half shells; the crown and the back of each stand open on its side plate until they meet
		boolean side = face == IronManPlates.OUTER || face == IronManPlates.INNER;
		float s = face == IronManPlates.OUTER || !side && col == 0 ? 1f : -1f;
		if (!carried(p, carry[GantryTimeline.C_HELM], s) || side) {
			return;
		}
		float open = up ? 1f - GantryTimeline.smooth((a - GantryTimeline.HELM_FIT + 3) / 5f) : GantryTimeline.smooth((a - GantryTimeline.OFF_HELM_GRIP) / 4f);
		p.ajar(open, s > 0f ? Hinge.OUTER_EDGE : Hinge.INNER_EDGE, face == IronManPlates.TOP ? 48f : 60f);
	}

	// ---------------- the lights, the skin, the inner frame ----------------

	/** Is the piece in {@code slot} still open (its lights stay dark until it is locked)? */
	static boolean open(StarkGantryFloorBlockEntity be, EquipmentSlot slot, float partialTick) {
		Plan plan = be.plan();
		float t = be.frameAt(partialTick);
		int idx = switch (slot) {
			case HEAD -> GantryTimeline.HEAD;
			case CHEST -> GantryTimeline.CHEST;
			case LEGS -> GantryTimeline.LEGS;
			case FEET -> GantryTimeline.FEET;
			default -> -1;
		};
		if (idx < 0 || !plan.has(idx)) {
			return false;
		}
		if (plan.up()) {
			return t < switch (idx) {
				case GantryTimeline.HEAD -> plan.faceTick();
				case GantryTimeline.CHEST -> plan.chest() + GantryTimeline.CHEST_BOLT;
				case GantryTimeline.LEGS -> plan.low() + GantryTimeline.LEG_BOLT;
				default -> plan.low() + GantryTimeline.BOOT_L;
			};
		}
		return t >= switch (idx) {
			case GantryTimeline.HEAD -> plan.dome() ? plan.domeAt() : plan.head();
			case GantryTimeline.CHEST -> plan.chest();
			case GantryTimeline.LEGS -> plan.low();
			default -> plan.low() + GantryTimeline.OFF_BOOTS;
		};
	}

	/** Does the skin's outer layer still show on {@code region} (the suit or its frame is not over it yet)? */
	static boolean bare(StarkGantryFloorBlockEntity be, int region, float partialTick) {
		Plan plan = be.plan();
		float t = be.frameAt(partialTick);
		boolean up = plan.up();
		return switch (region) {
			case IronManSkinOverlay.HAT -> plan.has(GantryTimeline.HEAD) && (up ? t < plan.head() + GantryTimeline.HELM_FIT - 2
					: t > plan.head() + GantryTimeline.OFF_HELM_GRIP + 2);
			case IronManSkinOverlay.JACKET -> plan.has(GantryTimeline.CHEST) && (up ? t < plan.chest() + GantryTimeline.FRAME
					: t > plan.chest() + GantryTimeline.OFF_FRAME + 9);
			case IronManSkinOverlay.SLEEVES -> plan.has(GantryTimeline.CHEST) && (up ? t < plan.chest() + GantryTimeline.FRAME + 5
					: t > plan.chest() + GantryTimeline.OFF_FRAME + 4);
			default -> plan.has(GantryTimeline.LEGS) && (up ? t < plan.low() + GantryTimeline.LEG_FIT - 1
					: t > plan.low() + GantryTimeline.OFF_LEG);
		};
	}

	/** The silver inner frame spreading from the spine over his chest and arms, with the reactor in it. */
	static void renderFrame(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player,
			PlayerModel<AbstractClientPlayer> model, float partialTick) {
		StarkGantryFloorBlockEntity be = IronManGantryBuild.sequence(player);
		if (be == null || !be.plan().has(GantryTimeline.CHEST)) {
			return;
		}
		Plan plan = be.plan();
		float t = be.frameAt(partialTick), a = t - plan.chest();
		if (plan.up() ? a < GantryTimeline.FRAME || a > GantryTimeline.CHEST_BOLT + 4 : a < 0f || a > GantryTimeline.OFF_CHEST) {
			return;
		}
		IronManInnerFrame.draw(pose, buffers, light, player, model, new IronManInnerFrame.State() {
			private boolean arm(int part) {
				return part == IronManPlates.R_ARM || part == IronManPlates.L_ARM;
			}

			@Override
			public float out(int part, int row) {
				return part == IronManPlates.R_LEG || part == IronManPlates.L_LEG ? 0f : GantryTimeline.frameOut(arm(part), row, t, plan);
			}

			@Override
			public float covered(int part, int row) {
				if (arm(part)) {
					float k = a - GantryTimeline.ringAt(-0.5f + 3f * row, plan);
					return plan.up() ? Mth.clamp((k + 1f) / 4f, 0f, 1f) : 1f - Mth.clamp((k + 1f) / 3f, 0f, 1f);
				}
				if (plan.up()) {
					return Mth.clamp((a - (row == 0 ? GantryTimeline.FRONT_FIT - 5 : GantryTimeline.WAIST + 2f * (row - 1))) / 5f, 0f, 1f);
				}
				return 1f - Mth.clamp((a - (row == 0 ? GantryTimeline.OFF_FRONT - 2 : GantryTimeline.OFF_BOLT - 5)) / 4f, 0f, 1f);
			}

			@Override
			public float backCovered(int part, int row) {
				// the spine is on it from the first: it lies flat under the back plates
				return arm(part) ? covered(part, row) : 1f;
			}

			@Override
			public float reactor() {
				return GantryTimeline.reactor(t, plan);
			}
		});
	}

	/** First person: he holds his arms out nearer straight ahead, so the rings run up them in his own view. */
	public static float armsRound(Player player) {
		Minecraft mc = Minecraft.getInstance();
		return player == mc.player && mc.getCameraEntity() == player && mc.options.getCameraType().isFirstPerson() ? 0.34f : GantryTimeline.OUT_Y;
	}
}
