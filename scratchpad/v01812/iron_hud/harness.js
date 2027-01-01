// v0.18.12 the remade HUD start-up, filmed with the v0.18.11 HUD harness plus the parts below.
//   node scratchpad/v01812/iron_hud/harness.js install <out dir> [hudfly,hudclean,hudall,hudquick,hudnot]   |   remove      (from the worktree root)
// hudfly: out of the Mk III's case, into a Hulkbuster, the Mk I (sixty pictures a second of the clip). hudclean: suits put straight on, no words on screen.
// hudall: every suit, at every GUI scale and some small windows, one picture half-way and one after it. hudquick: the same suit off and on.
// hudnot: H, F1, another dimension, a respawn: the log's "fly-in" lines say whether it played.
const fs = require('fs'), path = require('path'), { execFileSync } = require('child_process');
const base = path.join(__dirname, '../../v01811/iron_hud/harness.js'), [, , mode, out, parts] = process.argv;
if (mode !== 'install') { execFileSync('node', [base, 'remove'], { stdio: 'inherit' }); process.exit(0); }
execFileSync('node', [base, 'install', out, parts || 'hudclean,hudfly,hudall,hudquick,hudnot'], { stdio: 'inherit' });
const H = 'src/client/java/com/projecthero/mod/client/EraFourFilmHarness.java';
let s = fs.readFileSync(H, 'utf8');
s = s.replace('					case "hudfly" ->', '					case "hudclean" -> hudClean(mc, k);\n					case "hudall" -> hudAll(mc, k);\n					case "hudquick" -> hudQuick(mc, k);\n					case "hudnot" -> hudNot(mc, k);\n					case "hudfly" ->');
s = s.slice(0, s.lastIndexOf('}')) + `
	private static int fresh(Minecraft mc, int t) {
		at(t, () -> {
			label = "";
			camPos = null;
			mc.options.setCameraType(CameraType.FIRST_PERSON);
			clearSuits(mc);
		});
		return t + 12;
	}

	private static int hudClean(Minecraft mc, int t) {
		for (String id : new String[] { "mark_9", "mark_17" }) {
			boolean night = id.equals("mark_17");
			t = fresh(mc, t);
			at(t, () -> {
				cmd(mc, "time set " + (night ? 18000 : 6000));
				mobs(mc, false, 0.8, -9);
			});
			at(t + 30, () -> server(mc, p -> dress(p, id)));
			slowFilm(mc, t + 28, "clean_" + id, 84);
			t += 120;
		}
		at(t, () -> cmd(mc, "time set 6000"));
		return t + 4;
	}

	private static int hudAll(Minecraft mc, int t) {
		int[][] sizes = { { 2, 854, 480 }, { 1, 854, 480 }, { 3, 960, 720 }, { 4, 1280, 960 }, { 2, 640, 480 }, { 1, 400, 300 }, { 3, 1280, 720 } };
		int n = 0;
		for (var suit : com.projecthero.mod.ironman.suit.IronManSuits.all()) {
			String id = suit.id();
			int[] z = sizes[n++ % sizes.length];
			t = fresh(mc, t);
			at(t, () -> scale(mc, z[0], z[1], z[2]));
			at(t + 10, () -> server(mc, p -> dress(p, id)));
			at(t + 10 + 36, () -> shot(mc, "all_" + id + "_s" + z[0] + "_a"));
			at(t + 10 + 50, () -> shot(mc, "all_" + id + "_s" + z[0] + "_b"));
			at(t + 10 + 84, () -> shot(mc, "all_" + id + "_s" + z[0] + "_c"));
			t += 98;
		}
		at(t, () -> scale(mc, 2, 854, 480));
		return t + 6;
	}

	private static int hudQuick(Minecraft mc, int t) {
		t = fresh(mc, t);
		at(t, () -> server(mc, p -> dress(p, "mark_11")));
		at(t + 90, () -> server(mc, p -> dress(p, null)));
		at(t + 110, () -> server(mc, p -> dress(p, "mark_11")));
		slowFilm(mc, t + 108, "quick", 44);
		at(t + 160, () -> System.out.println("[HARNESS] quick: another suit now (full)"));
		at(t + 161, () -> server(mc, p -> dress(p, "mark_2")));
		return t + 260;
	}

	private static int hudNot(Minecraft mc, int t) {
		t = fresh(mc, t);
		at(t, () -> server(mc, p -> dress(p, "mark_9")));
		at(t + 20, () -> mc.options.hideGui = true);
		at(t + 30, () -> shot(mc, "not_f1"));
		at(t + 90, () -> {
			mc.options.hideGui = false;
			System.out.println("[HARNESS] not: from here on it must not play");
		});
		at(t + 96, () -> shot(mc, "not_after_f1"));
		tapKey(mc, t + 100, KH, 3);
		tapKey(mc, t + 130, KH, 3);
		at(t + 170, () -> cmd(mc, "execute in minecraft:the_nether run tp @p 0 150 0"));
		at(t + 230, () -> cmd(mc, "execute in minecraft:overworld run tp @p " + base.getX() + " " + base.getY() + " " + base.getZ()));
		at(t + 290, () -> {
			System.out.println("[HARNESS] not: respawn");
			server(mc, p -> {
				var n = p.server.getPlayerList().respawn(p, true, net.minecraft.world.entity.Entity.RemovalReason.CHANGED_DIMENSION);
				p.connection.player = n;
			});
		});
		at(t + 360, () -> {
			shot(mc, "not_after_respawn");
			System.out.println("[HARNESS] not: end");
		});
		return t + 366;
	}
}
`;
fs.writeFileSync(H, s);
console.log('v0.18.12 hud parts installed');
