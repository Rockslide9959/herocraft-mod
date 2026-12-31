// v0.18.11 the H and N keys and the Armour menu, filmed with the Era IV harness plus the parts below.
//   node scratchpad/v01811/iron_keys/harness.js install <out dir>   (parts: menu, keys)   |   remove      (from the worktree root)
const fs = require('fs'), path = require('path'), { execFileSync } = require('child_process');
const base = path.join(__dirname, '../nanotech_era/harness.js'), [, , mode, out] = process.argv;
if (mode !== 'install') { execFileSync('node', [base, 'remove'], { stdio: 'inherit' }); process.exit(0); }
execFileSync('node', [base, 'install', out, 'mark_16', 'keymenu,keyfilm'], { stdio: 'inherit' });
const H = 'src/client/java/com/projecthero/mod/client/EraFourFilmHarness.java';
let s = fs.readFileSync(H, 'utf8').replace(/\r\n/g, '\n');
s = s.replace('					case "looks" ->', '					case "keymenu" -> keyMenu(mc, k);\n					case "keyfilm" -> keyFilm(mc, k);\n					case "looks" ->');
s = s.slice(0, s.lastIndexOf('}')) + `
	private static final net.minecraft.client.KeyMapping KN = com.projecthero.mod.client.ModKeyBindings.MAX_STEEL_TRANSFORM, KH = com.projecthero.mod.client.ModKeyBindings.POWER_SELECT;

	private static void scale(Minecraft mc, int gui, int w, int h) {
		mc.options.guiScale().set(gui);
		GLFW.glfwSetWindowSize(mc.getWindow().getWindow(), w, h);
		mc.resizeDisplay();
	}

	/** The mouse on the n-th card, by the screen's own sums (the real cursor is not moved). */
	private static void hover(Minecraft mc, int n, boolean home) {
		if (mc.screen == null) {
			System.out.println("[HARNESS] hover: no screen");
			return;
		}
		var c = com.projecthero.mod.ironman.ui.IronManSuitCompare.card(n, mc.screen.width, 0);
		var r = home ? com.projecthero.mod.ironman.ui.IronManUiLayout.cardHome(c) : c;
		double k = mc.getWindow().getGuiScale();
		double x = (r.x() + r.w() / 2.0) * k, y = (r.y() + r.h() / 2.0) * k;
		try { // only what the game thinks: the user's own cursor stays where it is
			for (String q : new String[] { "xpos", "ypos" }) {
				var fld = net.minecraft.client.MouseHandler.class.getDeclaredField(q);
				fld.setAccessible(true);
				fld.setDouble(mc.mouseHandler, q.equals("xpos") ? x : y);
			}
		} catch (ReflectiveOperationException e) {
			System.out.println("[HARNESS] hover " + e);
		}
	}

	private static int menuShots(Minecraft mc, int t, String name) {
		int[][] sizes = { { 2, 854, 480 }, { 3, 960, 720 }, { 1, 854, 480 } };
		String[] at = { "normal", "smallest_320x240", "tiny_scale_1" };
		for (int i = 0; i < sizes.length; i++) {
			int[] z = sizes[i];
			String file = name + "_" + at[i];
			at(t, () -> scale(mc, z[0], z[1], z[2]));
			tapKey(mc, t + 6, KN, 14); // (with the virus and no suit on it has to be held)
			at(t + 40, () -> {
				System.out.println("[HARNESS] screen " + (mc.screen == null ? "none" : mc.screen.getClass().getSimpleName() + " " + mc.screen.width + "x" + mc.screen.height));
				shot(mc, file);
			});
			at(t + 42, () -> hover(mc, 1, false));
			at(t + 50, () -> shot(mc, file + "_card"));
			at(t + 52, () -> hover(mc, 1, true));
			at(t + 60, () -> shot(mc, file + "_home"));
			at(t + 62, () -> {
				if (mc.screen != null) {
					mc.screen.onClose();
				}
			});
			t += 68;
		}
		at(t, () -> scale(mc, 2, 854, 480));
		return t + 6;
	}

	/** Several suits here and there, and the menu without the virus, with it, and in a suit. */
	private static int keyMenu(Minecraft mc, int t) {
		at(t, () -> {
			label = "";
			camPos = null;
			mobs(mc, false);
			server(mc, p -> {
				p.getInventory().clearContent();
				com.projecthero.mod.ironman.TonyStark.state(p).builtSuits.addAll(List.of("mark_1", "mark_v"));
				BlockPos rack = base.offset(-9, 0, -9);
				p.serverLevel().setBlockAndUpdate(rack, com.projecthero.mod.ironman.IronManBlocks.IRON_MAN_SUIT_PLATFORM.defaultBlockState());
				var be = (com.projecthero.mod.ironman.fabricator.IronManSuitPlatformBlockEntity) p.serverLevel().getBlockEntity(rack);
				be.bindTo(p.getUUID());
				for (ArmorItem.Type y : TYPES) {
					ItemStack st = new ItemStack(IronManItems.armor("mark_vii", y));
					IronManEnergy.stampStack(st, IronManEnergy.capacity("mark_vii"), IronManEnergy.maxIntegrity("mark_vii"));
					be.store(st);
				}
			});
		});
		t = stand(mc, t + 5, "mark_6", 5, -7);
		t = stand(mc, t, "mark_16", 7, -13);
		at(t, () -> server(mc, p -> {
			dress(p, null);
			home(p);
			for (ArmorItem.Type y : TYPES) {
				ItemStack st = new ItemStack(IronManItems.armor("mark_1_v2", y));
				p.getInventory().add(st);
			}
		}));
		t = menuShots(mc, t + 15, "menu_no_suit_no_virus");
		at(t, () -> server(mc, p -> com.projecthero.mod.ironman.extremis.Extremis.give(p)));
		t = menuShots(mc, t + 10, "menu_no_suit_extremis");
		at(t, () -> server(mc, p -> dress(p, "mark_11")));
		t = menuShots(mc, t + 15, "menu_in_a_suit_extremis");
		at(t, () -> { // Send all home, on the open menu: one platform short
			scale(mc, 2, 854, 480);
			server(mc, p -> com.projecthero.mod.ironman.suit.SuitMenuOrders.open(p));
		});
		at(t + 12, () -> {
			var b = com.projecthero.mod.ironman.ui.IronManUiLayout.allHome(mc.screen.width);
			System.out.println("[HARNESS] all home " + mc.screen.mouseClicked(b.x() + 5, b.y() + 5, 0));
		});
		at(t + 22, () -> shot(mc, "menu_sent_all_home"));
		at(t + 24, () -> mc.screen.onClose());
		at(t + 30, () -> server(mc, p -> {
			p.serverLevel().getEntitiesOfClass(com.projecthero.mod.ironman.entity.IronManSentryEntity.class, p.getBoundingBox().inflate(80)).forEach(e -> e.discard());
			p.getInventory().clearContent();
			dress(p, null);
			home(p);
		}));
		return t + 40;
	}

	/** Tap N, tap H: the Mk XVI. Then N in the suit: the menu, and Send home on its card. */
	private static int keyFilm(Minecraft mc, int t) {
		at(t, () -> {
			label = "";
			mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
			server(mc, p -> com.projecthero.mod.ironman.extremis.Extremis.give(p));
		});
		t = stand(mc, t + 2, "mark_16", 5, -9);
		at(t, () -> server(mc, EraFourFilmHarness::home));
		label(t + 8, "", b(1.3, 1.7, -3.4), b(0, 1.0, 0));
		at(t + 12, () -> record("n_then_h", 1));
		label(t + 14, "Tap N: the inner suit comes out", b(1.3, 1.7, -3.4), b(0, 1.0, 0));
		tapKey(mc, t + 20, KN, 3);
		label(t + 62, "Tap H: the Mk XVI flies to you", b(6, 3.6, 5), b(1.5, 1.2, -4));
		tapKey(mc, t + 70, KH, 3);
		at(t + 76, () -> log(mc, "called"));
		label(t + 105, "Tap H: the Mk XVI flies to you", b(1.8, 1.9, -4.2), b(0, 1.0, 0));
		at(t + 210, () -> server(mc, p -> System.out.println("[HARNESS] worn " + com.projecthero.mod.ironman.IronManArmor.wornSuitId(p))));
		label(t + 215, "In the suit, tap N: the Armour menu", b(1.8, 1.9, -4.2), b(0, 1.0, 0));
		tapKey(mc, t + 225, KN, 3);
		at(t + 245, () -> hover(mc, 0, true));
		at(t + 265, () -> {
			if (mc.screen != null) {
				var r = com.projecthero.mod.ironman.ui.IronManUiLayout.cardHome(com.projecthero.mod.ironman.ui.IronManSuitCompare.card(0, mc.screen.width, 0));
				System.out.println("[HARNESS] send home " + mc.screen.mouseClicked(r.x() + 5, r.y() + 5, 0));
			} else {
				System.out.println("[HARNESS] send home: no screen");
			}
		});
		label(t + 268, "Send home: back where it stood", b(6, 3.6, 5), b(1.5, 1.2, -4));
		at(t + 390, () -> {
			rec = null;
			server(mc, p -> System.out.println("[HARNESS] worn " + com.projecthero.mod.ironman.IronManArmor.wornSuitId(p) + " inner " + com.projecthero.mod.ironman.extremis.Undersheath.out(p)));
		});
		tapKey(mc, t + 395, KN, 3); // in again; then held H: no mutation, so nothing may come
		tapKey(mc, t + 430, KH, 16);
		at(t + 470, () -> server(mc, p -> System.out.println("[HARNESS] after a held H: worn " + com.projecthero.mod.ironman.IronManArmor.wornSuitId(p) + " coming " + com.projecthero.mod.ironman.suit.EraThreeCall.coming(p))));
		return t + 480;
	}
}
`;
fs.writeFileSync(H, s);
console.log('keys installed');
