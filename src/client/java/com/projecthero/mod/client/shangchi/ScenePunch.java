package com.projecthero.mod.client.shangchi;

import static com.projecthero.mod.client.shangchi.Stage.lerp;
import static com.projecthero.mod.client.shangchi.Stage.seg;
import static com.projecthero.mod.client.shangchi.Stage.smooth;
import static com.projecthero.mod.client.shangchi.Stage.v;

import com.projecthero.mod.shangchi.rings.EnergyRing;
import com.projecthero.mod.shangchi.temple.MasterArena;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Shang-Chi, cutscene 3: the punch, in the player's own eyes from the first picture to the last: five blows, one that throws them out through
 * the roof of the gate, a flight, a cliff, down onto hands and feet, and up again. While only the sky is to be seen they change worlds.
 */
final class ScenePunch implements MasterScene {
	private static final double[] H = { 1.35, 2.0, 2.55, 3.05, 3.65 };
	private static final double BIG = 6, GATE = 6.22, OVER = 8.9, SLAM = 10.55, HANDS = 12, REL = 13.7, LAND = 14.5, END = 17.4;
	private static final Mime STANCE = Mime.REST.twist(0.35).bend(0.12).ra(0.25, -0.25, 0.8).la(-0.35, 0.05, 1).rl(0.42, -1, -0.45).ll(-0.3, -1, 0.5).head(0, -0.3, 0),
			WIND = Mime.REST.twist(1.15).bend(0.1).ra(0.5, 0.1, -1).la(-0.45, 0.15, 1).rl(0.45, -1, -0.75).ll(-0.35, -1, 0.65).head(0, -1.05, 0),
			BLOW = Mime.REST.twist(-0.75).bend(0.1).ra(-0.08, 0.42, 1).la(-0.5, -0.45, -0.9).rl(0.4, -1, -0.95).ll(-0.3, -1, 0.8).head(0.12, 0.6, 0),
			GATHER = Mime.REST.twist(-0.1).bend(0.05).ra(0.62, 0.12, 0.8).la(0.3, 0.3, 1).rl(0.42, -1, -0.45).ll(-0.3, -1, 0.5).head(0, -0.35, 0),
			UPLOAD = Mime.REST.twist(0.5).bend(0.5).ra(0.3, -1, -0.35).la(-0.4, -0.2, 0.8).rl(0.5, -1, -0.5).ll(-0.4, -1, 0.5),
			UPPER = Mime.REST.twist(-0.5).bend(-0.12).ra(-0.1, 1, 0.55).la(-0.5, -0.8, -0.2).rl(0.3, -1, 0.1).ll(-0.3, -1, -0.2).head(0.25, 0, 0);
	private static final Mime.Keys HIM = new Mime.Keys().at(0, STANCE).at(0.75, STANCE).at(1, load(1)).at(H[0] - 0.09, load(1)).at(H[0], hook(1), Mime.IN).at(H[0] + 0.2, hook(1))
			.at(H[1] - 0.1, load(-1)).at(H[1], hook(-1), Mime.IN).at(H[1] + 0.16, hook(-1)).at(H[2] - 0.1, load(1)).at(H[2], hook(1), Mime.IN).at(H[2] + 0.12, hook(1)).at(H[3] - 0.1, load(-1))
			.at(H[3], hook(-1), Mime.IN).at(H[3] + 0.12, hook(-1)).at(H[4] - 0.16, UPLOAD).at(H[4], UPPER, Mime.IN).at(H[4] + 0.4, UPPER).at(4.45, GATHER).at(5.12, GATHER).at(5.45, WIND)
			.at(BIG - 0.2, Mime.mix(WIND, BLOW, 0.62)).at(BIG, BLOW, Mime.IN).at(7.4, BLOW).at(8.4, STANCE);
	/** How far from the middle he is, and how far the player's eyes. */
	private static final Mime.Line HIS = new Mime.Line().at(0, 2.9).at(0.85, 2.9).at(1.12, Mime.OUT, -1.15).at(H[1] - 0.1, -1.3).at(H[1], -1.55).at(H[2], -1.9).at(H[3], -2.25).at(H[4], -2.55)
			.at(4.35, -2.5).at(5, -0.4).at(BIG - 0.85, -0.5).at(BIG - 0.2, -2.1).at(BIG, Mime.IN, -3.2);
	private static final Mime.Line EYES = new Mime.Line().at(0, -2.6).at(H[0], -2.6).at(H[0] + 0.2, Mime.OUT, -2.75).at(H[1], -2.75).at(H[1] + 0.2, Mime.OUT, -3.15).at(H[2], -3.15)
			.at(H[2] + 0.2, Mime.OUT, -3.5).at(H[3], -3.5).at(H[3] + 0.2, Mime.OUT, -3.8).at(H[4], -3.8).at(H[4] + 0.5, Mime.OUT, -4.45).at(BIG, -4.5);
	/** Where the player looks: yaw, pitch, roll. */
	private static final Mime.Line LOOK = new Mime.Line().at(0, 0, -.02, 0).at(H[0], 0, -.02, 0).at(H[0] + .12, Mime.OUT, .95, .10, .34).at(H[0] + .3, .92, .06, .3).at(H[1] - .06, .06, -.02, .02)
			.at(H[1], .04, -.02, 0).at(H[1] + .12, Mime.OUT, -.98, .06, -.36).at(H[1] + .26, -.92, .02, -.3).at(H[2] - .05, -.05, -.02, 0).at(H[2], 0, -.02, 0).at(H[2] + .1, Mime.OUT, .8, -.22, .3)
			.at(H[2] + .2, .74, -.2, .26).at(H[3] - .05, .05, -.02, 0).at(H[3], 0, -.02, 0).at(H[3] + .1, Mime.OUT, -.85, .14, -.38).at(H[3] + .24, -.78, .1, -.32).at(H[4] - .08, 0, -.10, 0)
			.at(H[4], 0, -.08, 0).at(H[4] + .16, Mime.OUT, .12, 1.15, .1).at(H[4] + .5, .1, 1.05, .12).at(4.95, .02, 0, -.05).at(BIG, 0, -.1, 0).at(BIG + .06, 0, -.1, 0)
			.at(BIG + .17, Mime.OUT, 0, -.98, .05).at(BIG + .42, .02, -.80, -.04).at(7.0, .03, -.30, -.09).at(7.7, -.04, -.20, .09).at(8.3, .03, .12, -.07).at(8.75, 0, .95, .05).at(9.3, -.02, .98, -.04)
			.at(9.85, .02, .20, .06).at(10.3, 0, -.10, -.03).at(SLAM, 0, -.08, 0).at(SLAM + .09, Mime.OUT, 0, .30, .09).at(SLAM + .42, 0, -.46, -.10).at(11.2, .02, -.38, .05).at(11.45, 0, -.42, .03)
			.at(HANDS, Mime.IN, .02, -1.34, .02).at(HANDS + .13, Mime.OUT, .02, -1.52, -.04).at(HANDS + .45, .02, -1.42, -.01).at(12.95, -.02, -1.46, .02).at(13.35, .03, -1.38, .09)
			.at(REL, .02, -1.12, .10).at(14.05, -.02, -.22, -.07).at(14.35, 0, .16, 0).at(LAND, 0, .06, 0).at(LAND + .3, 0, -.03, 0).at(END, 0, -.01, 0);
	private static final Mime.Line WIDE = new Mime.Line().at(0, 72).at(4.4, 72).at(5.8, 58).at(BIG + .07, 60).at(BIG + .2, Mime.OUT, 112).at(7.2, 100).at(9.6, 96).at(SLAM - .02, 108)
			.at(SLAM + .08, Mime.OUT, 74).at(11.5, 74).at(HANDS, 84).at(13.3, 82).at(14.2, 72).at(END, 47);
	private static final Mime.Line TILT = new Mime.Line().at(BIG, .55).at(BIG + .12, Mime.OUT, 1.16).at(BIG + .5, 1.22).at(7.2, 1.30).at(8.3, 1.32).at(8.9, 1.12).at(9.4, 1.12).at(10.2, 1.34).at(SLAM, 1.34)
			.at(SLAM + .1, Mime.OUT, 1.36).at(SLAM + .4, 1.3).at(11.45, 1.22), LEAN = new Mime.Line().at(11.45, -.80).at(HANDS - .08, Mime.IN, 1.12).at(HANDS + .1, Mime.OUT, 1.34).at(13, 1.30)
					.at(REL, .92).at(14.25, .02), HANDZ = new Mime.Line().at(HANDS, -.02).at(HANDS + .13, Mime.OUT, -.16).at(HANDS + .45, .02).at(12.75, -.03).at(13.05, -.10).at(REL, .16);
	private static final Mime GUARD = Mime.REST.ra(.02, .12, 1).la(-.08, .2, 1).legs(.2, -1, 0);
	/** All ten on his right arm for the last blow: when the first of the other five leaves his left one, and how long each is on its way. */
	private static final double GATHERS = 4.4, OVER_IN = 0.72;
	/** The roof of the gate and the cliff, from the middle of the court and of the clearing. */
	private static final double ROOF = 7.4, CY = 5;
	private final StageWorld world = new StageWorld();
	private Mime.Line out = new Mime.Line().at(0, 0, 0, 0), in = out;
	private boolean there, roof, crater;
	/** Where the cliff is. */
	private double cz = -26;

	private static Mime load(int s) {
		return Mime.REST.twist(.95 * s).bend(.1).ra(s > 0 ? 1 : .3, s > 0 ? .05 : -.4, s > 0 ? -.55 : .7).la(s > 0 ? -.3 : -1, s > 0 ? -.4 : .05, s > 0 ? .7 : -.55).rl(.4, -1, -.4 * s).ll(-.4, -1, .4 * s)
				.head(0, -.8 * s, 0);
	}

	private static Mime hook(int s) {
		return Mime.REST.twist(-.95 * s).bend(.16).ra(s > 0 ? -.12 : .6, s > 0 ? .22 : -.6, s > 0 ? 1 : -.3).la(s > 0 ? -.6 : .12, s > 0 ? -.6 : .22, s > 0 ? -.3 : 1).rl(.35, -1, .45 * s)
				.ll(-.35, -1, -.45 * s).head(0, .8 * s, 0);
	}

	@Override
	public void begin(Stage.Cast c) {
		if (c.extra() == 0) {
			world.restore();
			there = roof = crater = false;
			out = new Mime.Line().at(BIG + .075, 0, 1.62, -4.5).at(GATE, 0, ROOF + .2, -16.5).at(6.7, .5, over(c, .5, -40, 15), -40).at(7.4, -1, over(c, -1, -76, 17), -76)
					.at(8.1, 1, over(c, 1, -112, 20), -112).at(OVER, 0, over(c, 0, -150, 34), -150).at(9.6, 0, over(c, 0, -180, 42), -180);
		} else {
			there = true;
		}
		cz = MasterArena.cliff();
		in = new Mime.Line().at(8.6, 0, land(0, 66, 52), 66).at(9.3, 0, land(0, 52, 46), 52).at(9.8, -.5, land(0, 34, 34), 34).at(10.25, 0, land(0, 8, 13), 8).at(SLAM, 0, CY, cz);
	}

	private static double land(int x, int z, double y) {
		double h = y;
		for (int d = -8; d <= 8; d += 4) {
			h = Math.max(h, MasterArena.height(x, z + d) + 9);
		}
		return h;
	}

	/** Over whatever stands there in their own world. */
	private static double over(Stage.Cast c, double x, double z, double y) {
		net.minecraft.client.multiplayer.ClientLevel l = Minecraft.getInstance().level;
		double h = y;
		for (int d = -12; l != null && d <= 12; d += 4) {
			BlockPos p = BlockPos.containing(Stage.world(c.middle(), c.turn(), v(x, 0, z + d)));
			if (l.hasChunkAt(p)) {
				h = Math.max(h, l.getHeight(Heightmap.Types.WORLD_SURFACE, p.getX(), p.getZ()) - c.middle().y + 7);
			}
		}
		return Math.min(h, 110);
	}

	@Override
	public void end() {
		world.restore();
	}

	@Override
	public boolean waits(Stage.Cast c, double t) {
		Minecraft mc = Minecraft.getInstance();
		return t > 9.05 && t < 9.4 && (!there || mc.level == null || !mc.level.hasChunkAt(BlockPos.containing(c.middle())) || !mc.level.hasChunkAt(BlockPos.containing(c.middle().add(0, 0, cz))));
	}

	@Override
	public double length() {
		return END;
	}

	// ---------------------------------------------------------------- his eyes

	private static Stage.Shot look(double t, Vec3 eye, Vec3 shake) {
		double[] q = LOOK.all(t);
		double k = ShangComfort.calm() && t < SLAM + 0.6 ? 0.5 : 1;
		return Stage.Shot.look(eye, q[0] * k, t > 8.3 && t < 9.9 || t > 11.4 ? q[1] : q[1] * k, q[2] * k, WIDE.get(t), shake.scale(k));
	}

	private static double tilt(double t) {
		return t < 11.45 ? TILT.get(t) : -(LEAN.get(t) + LOOK.all(t)[1]);
	}

	/** On all fours: the straight arms stand on fixed places in the grass, so the height of the shoulders follows from how far the hands are ahead. */
	private record Planted(Vec3 eye, Vec3 right, Vec3 left) {
	}

	private Planted planted(double t) {
		double hz = cz + 2.35, z = hz + HANDZ.get(t), arm = 10 * Mime.PX;
		double[] q = LOOK.all(t);
		Stage.Shot s = Stage.Shot.look(v(0, 0, z), q[0], q[1], q[2], 72, Vec3.ZERO);
		Mime.Rig m = s.lying(Mime.REST.ra(.1, .4, .9).la(-.1, .4, .9), tilt(t), 0, 0);
		// (his right is to the west: he looks south)
		Vec3 r = m.rightShoulder(), l = m.leftShoulder(), tr = v(-.40, .03, hz + .02), tl = v(.40, .03, hz - .05);
		double y = .03 + (reach(arm, r, tr) - r.y + reach(arm, l, tl) - l.y) / 2;
		return new Planted(v(0, y, z), m.inBody(tr.subtract(r.add(0, y, 0))), m.inBody(tl.subtract(l.add(0, y, 0))));
	}

	private static double reach(double arm, Vec3 from, Vec3 to) {
		double h = Math.hypot(to.x - from.x, to.z - from.z);
		return Math.sqrt(Math.max(.05, arm * arm - h * h));
	}

	private Vec3 eye(double t) {
		if (t < BIG + .075) {
			return v(0, 1.62 + (t < BIG ? Math.sin(t * 2.4) * .015 : 0), EYES.get(t));
		}
		if (t < SLAM) {
			return there && t > 8.6 ? in.curve(t) : out.curve(t);
		}
		if (t >= HANDS && t < REL) {
			return planted(t).eye;
		}
		if (t < HANDS) {
			Vec3 a = planted(HANDS).eye;
			return v(0, new Mime.Line().at(SLAM, CY).at(SLAM + .55, CY - .08).at(11.25, CY - .2).at(HANDS, Mime.IN, a.y).get(t), new Mime.Line().at(SLAM, cz).at(11.2, cz + .15).at(HANDS, a.z).get(t));
		}
		Vec3 a = planted(REL - 1.0e-4).eye;
		return v(0, new Mime.Line().at(REL, a.y).at(14.25, 1.62).get(t), new Mime.Line().at(REL, a.z).at(14.25, cz + 2.6).get(t));
	}

	@Override
	public Stage.Shot camera(Stage.Cast c, double t) {
		Vec3 shake = Stage.shake(t, H[0], 1, .4, H[1], 1, .4, H[2], 1, .4, H[3], 1, .4, H[4], 1.5, .4, BIG + .08, 3, .55, GATE, 1.6, .5, SLAM, 4, 1.5, HANDS, 1.3, .45, LAND, 1.1, .7);
		if (t > BIG && t < SLAM) {
			shake = shake.add(Stage.noise(t * 9, 4) * .3, Stage.noise(t * 11, 5) * .3, Stage.noise(t * 5, 6) * .7);
		}
		return look(t, eye(t), shake);
	}

	// ---------------------------------------------------------------- what there is to see

	@Override
	public void draw(Stage s, Stage.Cast c) {
		double t = s.t;
		breaks(s);
		if (t < 9 && !there) {
			him(s, c, v(0, 0, HIS.get(t)), HIM.get(t), false);
		} else if (t > REL && there) {
			arrives(s, c);
		}
		if (!c.fighters().isEmpty()) {
			Mime.Rig me = myself(t, camera(c, t));
			s.figure(c.fighters().getFirst(), me);
		}
		for (int i = 0; i < H.length; i++) {
			double u = t - H[i];
			if (u >= .06 && u < .5) {
				int side = i == 4 ? 0 : i % 2 == 0 ? -1 : 1;
				Vec3 p = v(side * -.32, i == 4 ? 1.4 : 1.6, EYES.get(H[i]) + .7);
				s.sparks(p, u, 34, 8, .5, .02, 0, i + 2);
				s.shock(p, .15 + u * 5, .07, .8 * (1 - u / .35), v(side, .1, .3));
			}
		}
		double u = t - BIG - .09;
		if (u >= 0 && u < 1.6 && !there) {
			Vec3 p = v(0, 1.5, -4.3);
			for (double[] k : new double[][] { { 1, 26 }, { .6, 17 }, { .35, 9 } }) {
				s.shock(p.add(0, 0, -u * 6 * k[0]), .4 + k[1] * (1 - Math.exp(-3.2 * u)), .3 + 1.1 * u, 1 - u / 1.3, v(0, .3, -1));
			}
			s.sparks(p, u, 90, 26, 1.2, .07, 0, 3);
			s.dust(v(0, 0, -4.5), u, 11, 1, 3, 60, 1.6, .55, 0x99948C, 4);
			s.glow(p, 3.4 * (1 - u / 1.6), .7, 1 - u * 1.4);
		}
		if (t >= GATE && !there) {
			double g = t - GATE;
			s.chunks(v(0, ROOF, -17.5), g, new Stage.Burst(80, .85, 7, 9, 2.2, 24, -1.0e9, 1.8, v(0, 1, -26)), 4, Blocks.DEEPSLATE_TILES, Blocks.STRIPPED_MANGROVE_LOG, Blocks.DARK_OAK_PLANKS,
					Blocks.RED_TERRACOTTA);
			s.dust(v(0, 6, -18.5), g, 6, .9, 5, 50, 1.8, .55, 0x736B66, 5);
		}
		if (t > BIG + .1 && t < SLAM) {
			rushes(s, t);
		}
		if (t >= SLAM) {
			mountain(s, t);
		}
	}

	/** What passes in the flight: wind, leaves, petals, snow. */
	private void rushes(Stage s, double t) {
		Vec3 way = eye(t).subtract(eye(t - .03)).normalize();
		Vec3[] plane = EnergyRing.plane(way);
		double run = (t - BIG) * 1.7, on = smooth(BIG + .07, BIG + .2, t);
		int leaf = t < 7 ? 0x4D8A2B : t < 8 ? 0xF29EBB : t < 9.4 ? 0x38663D : 0xF5F8FF;
		for (int i = 0; i < 90; i++) {
			double ph = Stage.hash(i, 21), a = Stage.hash(i, 22) * Mth.TWO_PI, r = 1.7 + Stage.hash(i, 23) * 9, k = Mth.frac(run * (1 + Stage.hash(i, 24) * .5) + ph);
			Vec3 q = s.eye.add(way.scale(lerp(46, -46, k))).add(plane[0].scale(Math.cos(a) * r)).add(plane[1].scale(Math.sin(a) * r));
			if (i % 2 == 0) {
				s.streak(q, q.add(way.scale(5 + 5 * ph)), .025, 0xBFD9FF, .5 * on);
			} else {
				s.fleck(q, .09 + .07 * ph, leaf, .95, s.lit(s.eye));
			}
		}
	}

	private void mountain(Stage s, double t) {
		double u = t - SLAM;
		Block[] rock = { Blocks.COBBLESTONE, Blocks.STONE, Blocks.ANDESITE, Blocks.STONE, Blocks.SNOW_BLOCK };
		if (t < 11.5) {
			for (int i = 0; i < 16; i++) { // the rim round him
				double a = i / 16.0 * Mth.TWO_PI + Stage.hash(i, 8) * .2, r = 1.55 + Stage.hash(i, 9) * .7;
				s.block(rock[i % 3].defaultBlockState(), v(Math.cos(a) * r * 1.35, CY - .1 + Math.sin(a) * r, cz + 1 + Stage.hash(i, 10) * .5), .62 + Stage.hash(i, 11) * .4, Stage.hash(i, 12) * 6,
						Stage.hash(i, 13) * 6, Stage.hash(i, 14) * 6, s.lit(v(0, CY, cz + 3)));
			}
		}
		s.dust(v(0, CY - .5, cz + 1.2), u, 13, 1.5, 7, 130, 3.6, .7, 0x9E9994, 6);
		if (t < HANDS) {
			s.chunks(v(0, CY + 3, cz + 1.2), u, new Stage.Burst(95, .95, 10, 11, 3, 24, 0, 2.4, v(0, 0, 9)), 7, rock);
			s.chunks(v(0, CY + 10, cz + 4), u - .6, new Stage.Burst(26, .6, 3, 0, 2.6, 24, 0, 4, Vec3.ZERO), 14, Blocks.COBBLESTONE, Blocks.STONE, Blocks.ANDESITE);
		} else {
			for (int i = -1; i <= 1; i += 2) {
				Vec3 q = v(i * .4, .02, cz + 2.35);
				s.dust(q, t - HANDS, 1.5, .22, .5, 16, 1.1, .5, 0xA79F92, 60 + i);
				s.chunks(q, t - HANDS, Stage.Burst.of(9, .1, 1.8, 3.2, .9).floor(0), 70 + i, Blocks.GRASS_BLOCK, Blocks.DIRT, Blocks.STONE);
			}
		}
	}

	/** On this client only: the gate's roof has a hole, the cliff a crater. */
	private void breaks(Stage s) {
		if (s.t >= GATE - .06 && !roof && !there) {
			roof = true;
			for (int a = -4; a <= 4; a++) {
				for (int b = -3; b <= 3; b++) {
					for (int y = 4; y <= 10; y++) {
						if (Math.hypot(a * .9, (y - ROOF) * .85) < 2.7 + Stage.hash(a * 31 + y, b) * .8) {
							world.set(s.level, BlockPos.containing(s.world(v(a, y + .5, -17.5 + b))), Blocks.AIR.defaultBlockState());
						}
					}
				}
			}
		}
		if (s.t >= SLAM - .1 && !crater && there) {
			crater = true;
			for (int a = -7; a <= 7; a++) {
				for (int b = -7; b <= 7; b++) {
					for (int e = -4; e <= 12; e++) {
						double y = CY + b, r = Math.hypot(a, b * 1.05), dep = 1.6 - r * .42 + Stage.hash(a * 31 + b, 3) * .9;
						if (y < 0) {
							continue;
						}
						BlockPos p = BlockPos.containing(s.world(v(a, y + .5, cz + e - .5)));
						if (e > -dep && r < 6.2) {
							world.set(s.level, p, Blocks.AIR.defaultBlockState());
						} else if (r < 6.5 && (e > -dep - 2.5 && e <= 0 || !s.level.getBlockState(p).isAir())) { // (the mountains are hollow)
							double n = Stage.hash(a * 31 + b * 7 + e, 4);
							world.set(s.level, p, (n < .55 ? Blocks.COBBLESTONE : n < .78 ? Blocks.TUFF : Blocks.ANDESITE).defaultBlockState());
						}
					}
				}
			}
		}
	}

	// ---------------------------------------------------------------- the two

	private void him(Stage s, Stage.Cast c, Vec3 at, Mime pose, boolean air) {
		double t = s.t, slow = smooth(4.2, 4.8, t) * (1 - smooth(BIG - .12, BIG, t));
		Mime.Rig m = new Mime.Rig(pose, at, 0, air);
		s.figure(c.master(), m);
		s.shadow(at, .5);
		double heat = .45 + .5 * smooth(.2, .7, t);
		if (t < GATHERS) {
			s.armRings(m, i -> true, heat, .5 + .5 * slow);
		} else {
			tenOnOne(s, m, heat);
		}
		double pw = smooth(4.9, BIG, t), g = smooth(5.1, 5.5, t) * (1 - smooth(BIG + .6, BIG + 1.2, t));
		if (g > 0) {
			Vec3 hand = m.rightHand(), way = hand.subtract(m.rightShoulder()).normalize();
			double[] spin = { 4.6, 12, 5.3, 20, BIG - .3, 26 };
			for (int b = 0; b < 2; b++) { // what they throw off: two energy rings round his fist
				s.lightBand(hand.add(way.scale(b == 0 ? -.13 : .13)), way, lerp(b == 0 ? 1.08 : .92, b == 0 ? .54 : .46, smooth(5.2, BIG - .1, t)), 5, Stage.turned(t, spin) + b, b == 0 ? 1 : -1,
						smooth(5.1, 5.6, t), lerp(.05, .1, smooth(5, BIG, t)), g);
			}
			s.glow(hand, .5 + .7 * pw, .6, .7 * pw);
			for (int k = 0; k < 7; k++) {
				int beat = Mth.floor(t * 12);
				Vec3 d = v(Stage.hash(k, beat) - .5, Stage.hash(k, beat + 40) - .5, Stage.hash(k, beat + 80) - .5).normalize();
				s.bolt(hand, hand.add(d.scale(.6 + 1.2 * pw)), .012 + .012 * pw, .14, pw, k, 6);
			}
		}
		for (int h = 0; h < H.length; h++) { // a smear behind every fist
			if (t > H[h] - .1 && t < H[h] + .14) {
				Vec3[] tail = new Vec3[7];
				for (int k = 0; k < 7; k++) {
					Mime.Rig q = new Mime.Rig(HIM.get(t - k * .018), v(0, 0, HIS.get(t - k * .018)), 0, false);
					tail[k] = h == 1 || h == 3 ? q.leftHand() : q.rightHand();
				}
				s.ribbon(tail, q -> .2 * (1 - q), .55, q -> .8 * (1 - q), true);
			}
		}
		if (t > .82 && t < 1.25) { // and behind himself, he is there at once
			for (int k = 0; k < 6; k++) {
				double x = Stage.noise(k + 60, 4) * .35, y = .3 + k * .28;
				s.ribbon(new Vec3[] { v(x, y, HIS.get(t) + .3), v(x, y, 3.1) }, q -> .05, .6, q -> .7 * (1 - seg(t, 1.05, 1.25)), true);
			}
		}
	}

	/** The Dragon Palm: his right arm's five close up, the other five go off over his left hand, over the right one and down that forearm. Never through a hand. */
	private static void tenOnOne(Stage s, Mime.Rig m, double heat) {
		double t = s.t;
		for (int i = 0; i < 10; i++) {
			int n = i, k = i % 5;
			double to = 10.1 - 1.56 * k - (i < 5 ? 0 : .78);
			if (i < 5) {
				s.armRing(m, true, lerp(RingFlight.SLOT[k], to, smooth(GATHERS, GATHERS + .3, t)), i, heat);
				continue;
			}
			double from = GATHERS + .07 * k, u = seg(t, from, from + OVER_IN);
			if (u < .2) {
				double q = u / .2;
				s.armRing(m, false, lerp(RingFlight.SLOT[k], RingFlight.OFF_HAND, q * q), i, heat);
			} else if (u < .72) {
				Vec3 a = m.along(false, RingFlight.OFF_HAND), b = m.along(true, RingFlight.OFF_HAND), outA = a.subtract(m.leftHand()).normalize().scale(1.1), outB = b.subtract(m.rightHand()).normalize().scale(1.1);
				s.flyer(q -> over(a, a.add(outA), b.add(outB), b, seg(q, from + OVER_IN * .2, from + OVER_IN * .72)), 2.75 * Mime.PX, n, from + OVER_IN * .2, .14);
			} else {
				double q = 1 - (u - .72) / .28;
				s.armRing(m, true, lerp(to, RingFlight.OFF_HAND, q * q), i, 1);
				double lit = t - from - OVER_IN;
				if (lit >= 0 && lit < .35) { // it clicks into its place
					s.glow(m.along(true, to), .34 * (1 - lit / .35), .85, .8 * (1 - lit / .35));
				}
			}
		}
	}

	/** A round way from {@code a} to {@code d}: it leaves towards {@code b} and comes in from {@code c}. */
	private static Vec3 over(Vec3 a, Vec3 b, Vec3 c, Vec3 d, double u) {
		double w = 1 - u;
		return a.scale(w * w * w).add(b.scale(3 * w * w * u)).add(c.scale(3 * w * u * u)).add(d.scale(u * u * u));
	}

	/** Out of the sky, in front of them. */
	private void arrives(Stage s, Stage.Cast c) {
		double t = s.t;
		Vec3 to = v(.3, 0, cz + 13), from = v(34, 59, cz + 70);
		boolean air = t < LAND;
		Mime low = Mime.REST.bend(.85).ra(.2, -.66, .75).la(-.7, -.2, -.6).rl(.6, -1, -.8).ll(-.5, -1, .9).head(.5, 0, 0);
		Vec3 at = air ? comes(from, to, seg(t, REL, LAND)) : to;
		Mime.Rig m = new Mime.Rig(air ? Mime.REST.ra(1, .5, .1).la(-1, .5, .1).rl(.3, -1, .4).ll(-.3, -1, -.3).bend(.25)
				: new Mime.Keys().at(LAND, low).at(LAND + .7, low).at(LAND + 1.5, Mime.REST.ra(.4, -1, .1).la(-.4, -1, .1).legs(.2, -1, 0)).at(LAND + 2.2, STANCE).get(t), at, 0, air);
		s.figure(c.master(), m);
		s.armRings(m, i -> true, .95, .6);
		if (air) {
			Vec3[] tail = new Vec3[14];
			for (int q = 0; q < 14; q++) {
				tail[q] = comes(from, to, Math.max(0, seg(t, REL, LAND) - q * .035)).add(0, 1, 0);
			}
			s.strands(tail, .8, .9, 3, 4);
			s.glow(at.add(0, 1, 0), 3, .6, .7);
			return;
		}
		s.shadow(at, .5);
		double u = t - LAND;
		s.shock(to.add(0, .15, 0), .5 + 14 * (1 - Math.exp(-3 * u)), .5, 1 - u);
		s.dust(to, u, 8, .5, 1.2, 50, 1.4, .5, 0xA79F92, 8);
		s.chunks(to, u, Stage.Burst.of(40, .45, 6, 9, 1.9).floor(0), 9, Blocks.COBBLESTONE, Blocks.DIRT, Blocks.STONE);
		s.sparks(to.add(0, .4, 0), u, 60, 16, .9, .04, .4, 5);
	}

	private static Vec3 comes(Vec3 from, Vec3 to, double u) {
		return from.lerp(to, u).add(0, Math.sin(u * Math.PI) * 6, 0);
	}

	private Mime.Rig myself(double t, Stage.Shot cam) {
		if (t < BIG) {
			Mime.Keys k = new Mime.Keys().at(0, GUARD);
			for (int i = 0; i < H.length; i++) {
				double s = i % 2 == 0 ? 1 : -1;
				Mime hit = Mime.REST.ra(.8, -.1 + .3 * s, .6).la(-.8, -.1 - .3 * s, .6).rl(.2, -1, .1).ll(-.2, -1, 0);
				k.at(H[i], GUARD).at(H[i] + .12, hit, Mime.OUT).at(H[i] + .42, Mime.mix(GUARD, hit, .4));
			}
			k.at(4.9, Mime.REST.ra(.12, 0, .9).la(-.16, -.05, .9)).at(BIG, Mime.REST.ra(.12, .05, .9).la(-.16, 0, .9));
			return cam.own(k.get(t), -.02, -.26);
		}
		if (t < SLAM) { // the chest is driven back first; arms and legs are left behind, then each trails with its own flutter
			double a = t - BIG, k = Math.max(.8, 1.15 - a * .15), fold = Math.exp(-Math.pow(Math.max(0, a - .16) * 2.6, 1.4)) * smooth(0, .1, a);
			Mime trail = Mime.REST.ra(.46 + .26 * f(t, 1, 3.1, k), -.42 + .34 * f(t, 13, 2.6, k), .85 + .2 * f(t, 2, 3.7, k)).la(-.46 + .26 * f(t, 3, 3.4, k), -.34 + .34 * f(t, 14, 2.9, k), .85 + .2 * f(t, 4, 3.3, k))
					.rl(.17 + .15 * f(t, 5, 2.8, k), -1, .42 + .3 * f(t, 6, 3.4, k)).ll(-.17 + .15 * f(t, 7, 2.9, k), -1, .28 + .3 * f(t, 8, 3, k)).twist(.12 * f(t, 9, 1.7, k)).bend(.1);
			Mime folded = Mime.REST.ra(.24, .06, 1).la(-.28, -.04, 1).rl(.16, -.55, 1).ll(-.16, -.68, 1).bend(.62);
			Mime p = Mime.mix(Mime.mix(trail, folded, fold), brace(), smooth(10.2, SLAM - .05, t));
			return cam.lying(p, tilt(t) + .06 * f(t, 11, 1.9, k), .55, .08 * f(t, 12, 1.5, k));
		}
		Mime p = new Mime.Keys().at(SLAM, brace()).at(SLAM + .09, Mime.REST.ra(1, -.15, -.05).la(-1, 0, -.05).rl(.6, -1, .5).ll(-.55, -1, .65).bend(-.05), Mime.OUT)
				.at(SLAM + .34, Mime.REST.ra(.6, -.7, .6).la(-.75, -.6, .55).rl(.34, -1, .85).ll(-.3, -1, .62).bend(.28))
				.at(11.1, Mime.REST.ra(.62, -.75, .4).la(-.7, -.7, .4).rl(.28, -1, .45).ll(-.26, -1, .3).bend(.12)).at(11.45, Mime.REST.ra(.7, -.55, .6).la(-.75, -.5, .6).rl(.24, -1, .1).ll(-.24, -1, .25).bend(.05))
				.at(HANDS - .1, Mime.REST.ra(.14, .5, .9).la(-.14, .5, .9).rl(.2, -1, .3).ll(-.2, -1, .1)).get(t);
		if (t >= HANDS - .1) {
			Planted q = planted(Mth.clamp(t, HANDS, REL - 1.0e-4));
			double up = smooth(13.3, REL, t);
			Mime on = Mime.REST.ra(q.right.x, q.right.y, q.right.z).la(q.left.x, q.left.y, q.left.z).rl(.2, -1 + .7 * up, .5 + .5 * up).ll(-.2, -1, .15), high = Mime.REST.ra(.2, -.15, .8).la(-.25, -.2, .8);
			p = t < HANDS ? Mime.mix(p, on, seg(t, HANDS - .1, HANDS))
					: t < REL ? on : new Mime.Keys().at(REL, on).at(14.15, Mime.REST.ra(.16, -1, .25).la(-.16, -1, .2)).at(14.6, high).at(15.4, high).at(16.1, GUARD).get(t);
		}
		if (t >= 14.3) {
			return cam.own(p, -.02, -.27);
		}
		if (t >= 11.45) { // from here his body stands in the world and does not shake with the camera
			double[] q = LOOK.all(t);
			cam = Stage.Shot.look(eye(t), q[0], q[1], q[2], WIDE.get(t), Vec3.ZERO);
		}
		return cam.lying(p, tilt(t), .55 * (1 - smooth(11.3, 11.9, t)), 0);
	}

	private static Mime brace() {
		return Mime.REST.ra(.5, -.75, .5).la(-.5, -.75, .46).rl(.14, -1, .3).ll(-.14, -1, .22).bend(.2);
	}

	private static double f(double t, int i, double w, double k) {
		return Stage.noise(t * w + 30, i * 7 + 2) * k;
	}

	// ---------------------------------------------------------------- the screen

	@Override
	public double[][] impacts() {
		return new double[][] { { H[0], WHITE }, { H[1], WHITE }, { H[2], WHITE }, { H[3], WHITE }, { H[4], BLACK, WHITE }, { BIG, BLACK, WHITE, BLACK }, { SLAM, WHITE, BLACK, BLACK } };
	}

	@Override
	public double fade(double t) {
		return t < .3 ? t / .3 : t > END - .35 ? (END - t) / .35 : t > SLAM + .1 && t < SLAM + 1 ? .35 + .65 * smooth(SLAM + .1, SLAM + 1, t) : 1;
	}

	@Override
	public double red(double t) {
		double k = 0;
		for (double h : H) {
			k = Math.max(k, t >= h ? 1 - (t - h) / .45 : 0);
		}
		return k;
	}

	@Override
	public Line line() {
		return new Line("hud.projecthero.shang_chi.scene.3", 15.4, 15.7, 16.9, 17.2);
	}

	@Override
	public Cue[] cues() {
		java.util.List<Cue> all = new java.util.ArrayList<>();
		for (int i = 0; i < H.length; i++) {
			all.add(new Cue(H[i], SoundEvents.PLAYER_ATTACK_STRONG, 1.4f, .8f));
			all.add(new Cue(H[i], SoundEvents.MACE_SMASH_AIR, i == 4 ? 1.4f : .9f, 1f - .05f * i));
		}
		for (double h : new double[] { 4.4, 5, 5.5 }) {
			all.add(new Cue(h, SoundEvents.WARDEN_HEARTBEAT, 1.5f, .8f));
		}
		all.add(new Cue(4.8, SoundEvents.BEACON_POWER_SELECT, 1f, .6f));
		all.add(new Cue(BIG, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.8f, .6f));
		all.add(new Cue(BIG + .1, SoundEvents.WARDEN_SONIC_BOOM, 1.2f, .8f));
		all.add(new Cue(GATE, SoundEvents.GENERIC_EXPLODE.value(), 1f, .8f));
		all.add(new Cue(6.6, SoundEvents.ELYTRA_FLYING, .8f, 1.2f));
		all.add(new Cue(9.45, SoundEvents.ELYTRA_FLYING, .8f, 1.3f));
		all.add(new Cue(SLAM, SoundEvents.MACE_SMASH_GROUND_HEAVY, 2f, .5f));
		all.add(new Cue(SLAM, SoundEvents.GENERIC_EXPLODE.value(), 1.4f, .5f));
		all.add(new Cue(SLAM + .5, SoundEvents.DEEPSLATE_BREAK, 1.2f, .5f));
		all.add(new Cue(SLAM + .9, SoundEvents.WARDEN_HEARTBEAT, 1.3f, .7f));
		all.add(new Cue(HANDS, SoundEvents.PLAYER_BIG_FALL, 1f, .8f));
		all.add(new Cue(12.8, SoundEvents.WARDEN_HEARTBEAT, 1.1f, .7f));
		all.add(new Cue(LAND, SoundEvents.MACE_SMASH_GROUND, 1.3f, .7f));
		return all.toArray(new Cue[0]);
	}
}
