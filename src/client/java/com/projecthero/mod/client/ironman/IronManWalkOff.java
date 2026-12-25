package com.projecthero.mod.client.ironman;

import com.mojang.blaze3d.vertex.PoseStack;

import com.projecthero.mod.client.ironman.IronManPlates.Hinge;
import com.projecthero.mod.client.ironman.IronManPlates.Plate;
import com.projecthero.mod.ironman.gantry.GantryTimeline;
import com.projecthero.mod.ironman.gantry.StarkGantryFloorBlockEntity;
import com.projecthero.mod.ironman.gantry.WalkOff;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: the walk-off ({@link WalkOff}) on the wearer: each part's own plates lifted off him by the arms of the tile he has just
 * left ({@code StarkGantryRenderer} draws those), the inner frame under them, how he carries his arms meanwhile.
 */
public final class IronManWalkOff {
	private IronManWalkOff() {
	}

	/** The gantry walking {@code player} out of his suit, or null. */
	public static StarkGantryFloorBlockEntity of(Player player) {
		return player.level() == null ? null : StarkGantryFloorBlockEntity.clientWalkOf(player.level(), player.getId());
	}

	static IronManFilmVisor.Helmet helmet(Player player, float partial) {
		StarkGantryFloorBlockEntity be = of(player);
		if (be == null || !be.walk().has(WalkOff.HELM)) {
			return null;
		}
		float a = be.walk().age(WalkOff.HELM, be.walkTime(partial));
		return a < 0f ? null : new IronManFilmVisor.Helmet(1f - GantryTimeline.smooth((a - WalkOff.GRIP) / 5f), 1f - GantryTimeline.smooth(a / 5f), -1f);
	}

	static IronManPlates.Choreo plates(Player player, float partial) {
		StarkGantryFloorBlockEntity be = of(player);
		if (be == null) {
			float c = closing(player, partial);
			return c < 0f ? null : (part, face, row, rows, col, cols, pl) -> close(c, CUT.get(player.getId()).front, part, face, row, pl);
		}
		WalkOff.State w = be.walk();
		float t = be.walkTime(partial);
		Vec3 at = player.getPosition(partial);
		double p = be.along(at), lat = be.beside(at);
		float boots = w.has(WalkOff.BOOTS) ? w.age(WalkOff.BOOTS, t) : -1f;
		float sunk = WalkOff.sunk(w.sinceOut(t));
		float dy = (float) (be.standAt().y - at.y);
		return (part, face, row, rows, col, cols, pl) -> plate(w, t, p, lat, boots, sunk, dy, part, face, row, col, pl);
	}

	private static void plate(WalkOff.State w, float t, double p, double lat, float boots, float sunk, float dy, int part, int face, int row, int col, Plate pl) {
		switch (part) {
			case IronManPlates.R_BOOT, IronManPlates.L_BOOT -> {
				if (boots < 0f) {
					return;
				}
				boolean right = part == IronManPlates.R_BOOT;
				if (sunk >= 1f) {
					pl.hide();
					return;
				}
				if (face != IronManPlates.BOTTOM) {
					pl.ajar(GantryTimeline.smooth((boots - (right ? 2f : 3.5f)) / 4f), Hinge.BOTTOM_EDGE, 78f);
				}
				if (boots >= WalkOff.BOOTS_LOOSE) {
					pl.carry((float) -lat, dy - 0.75f * sunk, (float) (p - WalkOff.LAST));
					pl.detach();
				}
			}
			case IronManPlates.R_LEG, IronManPlates.L_LEG -> {
				float a = w.age(WalkOff.LEGS, t);
				if (a >= 0f && carried(pl, WalkOff.LEGS, a, p, lat, part == IronManPlates.R_LEG ? 1 : -1)) {
					if (face == IronManPlates.INNER || face == IronManPlates.TOP) {
						pl.shut(1f - (a - 2f - row) / 4f, Hinge.BACK_EDGE, 85f);
					} else if (face != IronManPlates.OUTER) {
						pl.ajar(GantryTimeline.smooth((a - 3f) / 4f), Hinge.OUTER_EDGE, 72f);
					}
				}
			}
			case IronManPlates.R_ARM, IronManPlates.L_ARM -> {
				float a = w.age(WalkOff.ARMS, t);
				if (a >= 0f && carried(pl, WalkOff.ARMS, a, p, lat, part == IronManPlates.R_ARM ? 1 : -1)) {
					if (face == IronManPlates.INNER || face == IronManPlates.BOTTOM) {
						pl.shut(1f - (a - 2f - 0.5f * row) / 4f, Hinge.BACK_EDGE, 80f);
					} else if (face == IronManPlates.FRONT || face == IronManPlates.BACK) {
						pl.ajar(GantryTimeline.smooth((a - 3f) / 4f), Hinge.OUTER_EDGE, 60f);
					}
				}
			}
			case IronManPlates.BODY -> body(w, t, p, lat, face, row, col, pl);
			case IronManPlates.HEAD -> {
				float a = w.age(WalkOff.HELM, t);
				if (a < 0f) {
					return;
				}
				if (face == IronManPlates.BOTTOM) {
					if (a > WalkOff.GRIP) {
						pl.hide();
					}
				} else if (face == IronManPlates.FRONT) {
					// the faceplate swings up first and goes with the right half
					if (carried(pl, WalkOff.HELM, a, p, lat, 1)) {
						pl.ajar(GantryTimeline.smooth(a / 5f), Hinge.TOP_EDGE, 96f);
					}
				} else {
					boolean side = face == IronManPlates.OUTER || face == IronManPlates.INNER;
					int s = face == IronManPlates.OUTER || !side && col == 0 ? 1 : -1;
					if (carried(pl, WalkOff.HELM, a, p, lat, s) && !side) {
						pl.ajar(GantryTimeline.smooth((a - WalkOff.GRIP + 1) / 4f), s > 0 ? Hinge.OUTER_EDGE : Hinge.INNER_EDGE,
								face == IronManPlates.TOP ? 48f : 60f);
					}
				}
			}
			case IronManPlates.DOME -> {
				float a = w.age(WalkOff.HELM, t);
				if (a >= 0f) {
					float[] c = WalkOff.carry(WalkOff.HELM, a, p, lat, 1);
					if (c == null) {
						pl.hide();
					} else {
						float k = GantryTimeline.smooth((a - 1f) / 5f);
						pl.carry(0f, c[1] + 0.35f * k * (1f - GantryTimeline.smooth((a - WalkOff.FREE - 2) / 5f)), c[2]); // up and over him, whole
					}
				}
			}
			default -> {
			}
		}
	}

	private static boolean carried(Plate pl, int stage, float a, double p, double lat, int side) {
		float[] c = WalkOff.carry(stage, a, p, lat, side);
		if (c == null) {
			pl.hide();
			return false;
		}
		pl.carry(c[0] * side, c[1], c[2]);
		return true;
	}

	private static void body(WalkOff.State w, float t, double p, double lat, int face, int row, int col, Plate pl) {
		float f = w.age(WalkOff.FRONT, t), b = w.age(WalkOff.BACK, t);
		if (face == IronManPlates.FRONT) {
			if (f < 0f) {
				return;
			}
			if (row > 0) {
				pl.shut(1f - (f - 1f - 1.5f * (2 - row)) / 4f, Hinge.TOP_EDGE, 16f); // the waist slides up into the chest plate
			} else if (carried(pl, WalkOff.FRONT, f, p, lat, col == 0 ? 1 : -1)) {
				pl.ajar(GantryTimeline.smooth((f - WalkOff.GRIP) / 5f), col == 0 ? Hinge.OUTER_EDGE : Hinge.INNER_EDGE, 70f);
			}
			return;
		}
		if (face == IronManPlates.BOTTOM) {
			if (f >= 4f) {
				pl.hide();
			}
			return;
		}
		if (b >= 0f && !carried(pl, WalkOff.BACK, b, p, lat, 1)) {
			return;
		}
		if (face == IronManPlates.TOP) {
			pl.ajar(GantryTimeline.smooth((b - WalkOff.FREE - 1f) / 6f), Hinge.BACK_EDGE, 50f); // clear of his head first
		} else if (face != IronManPlates.BACK) {
			pl.ajar(GantryTimeline.smooth((b - WalkOff.FREE - 1f) / 6f), Hinge.BACK_EDGE, 60f); // (they lie inside his arms until then)
		}
	}

	// ---------------- cut short: what is still his closes up again ----------------

	/** The walk last seen of an entity: did its arm / chest plates go; since when it is over (-1 = still walking). */
	private static final class Cut {
		boolean arms, front;
		long since = -1;
	}

	private static final int CLOSE = 12;
	private static final java.util.Map<Integer, Cut> CUT = new java.util.HashMap<>();

	/** Ticks since {@code player}'s walk was cut short with the chestplate kept, or -1. */
	private static float closing(Player player, float partial) {
		Cut c = CUT.get(player.getId());
		return c == null || c.since < 0 || !c.arms
				|| !(player.getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof com.projecthero.mod.ironman.item.IronManArmorItem) ? -1f
				: Mth.clamp(player.level().getGameTime() - c.since + partial, 0f, CLOSE);
	}

	/** How far row {@code row}'s plates are shut again. */
	private static float back(float c, int row) {
		return Mth.clamp((c - 1f - 1.5f * row) / 5f, 0f, 1f);
	}

	private static void close(float c, boolean front, int part, int face, int row, Plate pl) {
		if (part == IronManPlates.R_ARM || part == IronManPlates.L_ARM) {
			pl.shut(back(c, row), face == IronManPlates.OUTER ? Hinge.TOP_EDGE : Hinge.OUTER_EDGE, 40f);
		} else if (part == IronManPlates.BODY && front && face == IronManPlates.FRONT) {
			pl.shut(back(c, row), Hinge.TOP_EDGE, 30f);
		}
	}

	private static void track(Minecraft mc) {
		if (mc.level == null) {
			CUT.clear();
			return;
		}
		long now = mc.level.getGameTime();
		java.util.Set<Integer> walking = new java.util.HashSet<>();
		StarkGantryFloorBlockEntity.clientWalks((id, be) -> {
			if (be.getLevel() == mc.level && !be.isRemoved()) {
				walking.add(id);
				Cut c = CUT.computeIfAbsent(id, k -> new Cut());
				c.arms = be.walk().age(WalkOff.ARMS, be.walkTime(0f)) >= WalkOff.GRIP;
				c.front = be.walk().age(WalkOff.FRONT, be.walkTime(0f)) >= WalkOff.GRIP;
				c.since = -1;
			}
		});
		CUT.entrySet().removeIf(e -> {
			Cut c = e.getValue();
			if (!walking.contains(e.getKey()) && c.since < 0) {
				c.since = now;
			}
			return c.since >= 0 && (now - c.since > CLOSE || now < c.since);
		});
	}

	/** Are the lights of the piece in {@code slot} out (its plates are coming off)? */
	static boolean dark(StarkGantryFloorBlockEntity be, EquipmentSlot slot, float partial) {
		WalkOff.State w = be.walk();
		float t = be.walkTime(partial);
		return switch (slot) {
			case HEAD -> w.age(WalkOff.HELM, t) >= 0f;
			case CHEST -> w.age(WalkOff.ARMS, t) >= 1f;
			case LEGS -> w.age(WalkOff.LEGS, t) >= 0f;
			case FEET -> w.age(WalkOff.BOOTS, t) >= 2f;
			default -> false;
		};
	}

	/** Does the skin's outer layer show on {@code region} again? */
	static boolean bare(StarkGantryFloorBlockEntity be, int region) {
		WalkOff.State w = be.walk();
		float t = be.walkTime(Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false));
		return switch (region) {
			case IronManSkinOverlay.HAT -> w.age(WalkOff.HELM, t) >= WalkOff.GRIP + 2;
			case IronManSkinOverlay.JACKET -> w.age(WalkOff.BACK, t) >= WalkOff.GRIP + 3;
			case IronManSkinOverlay.SLEEVES -> w.age(WalkOff.BACK, t) >= WalkOff.GRIP;
			default -> w.age(WalkOff.LEGS, t) >= WalkOff.GRIP + 1;
		};
	}

	/** The silver inner frame under the plates: bare from the moment they go until the back plate takes it along. */
	static void renderFrame(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player,
			PlayerModel<AbstractClientPlayer> model, float partial) {
		StarkGantryFloorBlockEntity be = of(player);
		if (be == null) {
			float c = closing(player, partial);
			if (c >= 0f && c < CLOSE) {
				boolean chest = CUT.get(player.getId()).front;
				IronManInnerFrame.draw(pose, buffers, light, player, model, new IronManInnerFrame.State() {
					@Override
					public float out(int part, int row) {
						return part == IronManPlates.R_LEG || part == IronManPlates.L_LEG ? 0f : 1f;
					}

					@Override
					public float covered(int part, int row) {
						return part != IronManPlates.R_ARM && part != IronManPlates.L_ARM && !chest ? 1f : back(c, row);
					}

					@Override
					public float backCovered(int part, int row) {
						return part == IronManPlates.R_ARM || part == IronManPlates.L_ARM ? back(c, row) : 1f;
					}

					@Override
					public float reactor() {
						return chest ? 1f - back(c, 0) : 0f;
					}
				});
			}
			return;
		}
		WalkOff.State w = be.walk();
		float t = be.walkTime(partial), arms = w.age(WalkOff.ARMS, t), front = w.age(WalkOff.FRONT, t), back = w.age(WalkOff.BACK, t);
		if (arms < 0f || back > WalkOff.FREE + 2) {
			return;
		}
		IronManInnerFrame.draw(pose, buffers, light, player, model, new IronManInnerFrame.State() {
			private boolean arm(int part) {
				return part == IronManPlates.R_ARM || part == IronManPlates.L_ARM;
			}

			@Override
			public float out(int part, int row) {
				if (part == IronManPlates.R_LEG || part == IronManPlates.L_LEG) {
					return 0f;
				}
				// up the arms and in to the spine
				return back < 0f ? 1f : 1f - GantryTimeline.smooth((back - (arm(part) ? (3 - row) * 1.2f : 4f + (2 - row) * 1.2f)) / 3f);
			}

			@Override
			public float covered(int part, int row) {
				return 1f - Mth.clamp(((arm(part) ? arms : front) - 3f) / 4f, 0f, 1f);
			}

			@Override
			public float backCovered(int part, int row) {
				return arm(part) ? covered(part, row) : 1f;
			}

			@Override
			public float reactor() {
				return back < 0f ? 1f : 1f - Mth.clamp((back - 2f) / 4f, 0f, 1f);
			}
		});
	}

	/** Walking: arms a little out from his sides and nearly still, more so while they are being worked on; feet together in the clamp. */
	static boolean pose(Player player, HumanoidModel<?> model, float partial) {
		StarkGantryFloorBlockEntity be = of(player);
		if (be == null) {
			return false;
		}
		WalkOff.State w = be.walk();
		float t = be.walkTime(partial), arms = w.age(WalkOff.ARMS, t), back = w.age(WalkOff.BACK, t), boots = w.age(WalkOff.BOOTS, t);
		float in = GantryTimeline.smooth(t / 8f) * (back < 0f ? 1f : 1f - GantryTimeline.smooth((back - WalkOff.FREE) / 8f));
		float work = bump(arms, 0f, WalkOff.FREE + 4) + 0.5f * bump(w.age(WalkOff.FRONT, t), 0f, WalkOff.FREE + 6);
		boolean own = com.projecthero.mod.client.fpbody.FirstPersonBody.renderingSelf(player);
		if (in > 0.001f) {
			// his own eyes: hands up where he can see the sleeves go
			float x = own ? -0.25f - 0.95f * work : -0.05f - 0.3f * work, z = own ? 0.12f : 0.2f + 0.3f * work;
			model.rightArm.xRot = Mth.lerp(in, model.rightArm.xRot, model.rightArm.xRot * 0.25f + x);
			model.leftArm.xRot = Mth.lerp(in, model.leftArm.xRot, model.leftArm.xRot * 0.25f + x);
			model.rightArm.zRot = Mth.lerp(in, model.rightArm.zRot, z);
			model.leftArm.zRot = Mth.lerp(in, model.leftArm.zRot, -z);
		}
		float still = boots < 0f || w.out() >= 0 ? 0f : GantryTimeline.smooth(boots / 2f);
		if (still > 0f) {
			for (var leg : new net.minecraft.client.model.geom.ModelPart[] { model.rightLeg, model.leftLeg }) {
				leg.xRot *= 1f - still;
			}
		}
		return true;
	}

	private static float bump(float a, float from, float to) {
		return a < from || a > to + 6f ? 0f : GantryTimeline.smooth((a - from) / 4f) * (1f - GantryTimeline.smooth((a - to) / 6f));
	}

	/** Every walker's body faces along his strip, wherever he looks (the arms work to it). */
	static void faceAlong(Minecraft mc) {
		track(mc);
		StarkGantryFloorBlockEntity.clientWalks((id, be) -> {
			if (mc.level != null && be.getLevel() == mc.level && mc.level.getEntity(id) instanceof LivingEntity e) {
				float y = e.yBodyRot + Mth.wrapDegrees(be.yaw() - e.yBodyRot);
				e.yBodyRot = y;
				e.yBodyRotO = y;
			}
		});
	}
}
