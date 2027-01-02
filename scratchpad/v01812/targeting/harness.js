// v0.18.12 the targeting filter and "no helmet, no display", filmed with the v0.18.11 HUD harness plus the parts below.
//   node scratchpad/v01812/targeting/harness.js install <out dir> [tgflick,tghelmet,tgpages,hudfly]   |   remove      (from the worktree root)
// tgflick: presets flicked on the weapon wheel and with Left Alt, nine kinds of mob around (film + the log says who is outlined).
// tghelmet: helmet opened, shut, taken off, put on, folded (film). tgpages: wheel, suit page and Targeting page at GUI scales 1 to 4.
const fs = require('fs'), path = require('path'), { execFileSync } = require('child_process');
const base = path.join(__dirname, '../../v01811/iron_hud/harness.js'), [, , mode, out, parts] = process.argv;
if (mode !== 'install') { execFileSync('node', [base, 'remove'], { stdio: 'inherit' }); process.exit(0); }
execFileSync('node', [base, 'install', out, parts || 'tgpages,tgflick,tghelmet'], { stdio: 'inherit' });
const H = 'src/client/java/com/projecthero/mod/client/EraFourFilmHarness.java';
let s = fs.readFileSync(H, 'utf8');
s = s.replace('					case "hudfly" ->', '					case "tgflick" -> tgFlick(mc, k);\n					case "tghelmet" -> tgHelmet(mc, k);\n					case "tgpages" -> tgPages(mc, k);\n					case "hudfly" ->');
s = s.slice(0, s.lastIndexOf('}')) + `
	private static final String[] ZOO = { "zombie", "skeleton", "creeper", "enderman", "wolf", "cow", "pig", "villager", "iron_golem" };

	private static void zoo(Minecraft mc) {
		server(mc, p -> {
			MOBS.forEach(m -> m.discard());
			MOBS.clear();
			for (int i = 0; i < ZOO.length; i++) {
				Mob m = (Mob) net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.get(net.minecraft.resources.ResourceLocation.withDefaultNamespace(ZOO[i])).create(p.serverLevel());
				Vec3 at = b(-6.4 + 1.6 * i, 0, i % 2 == 0 ? -9.5 : -7.5);
				m.moveTo(at.x, at.y, at.z, 0f, 0f);
				m.setBaby(false);
				m.setNoAi(true);
				m.setPersistenceRequired();
				m.setItemSlot(EquipmentSlot.HEAD, i < 2 ? new ItemStack(net.minecraft.world.item.Items.LEATHER_HELMET) : ItemStack.EMPTY);
				p.serverLevel().addFreshEntity(m);
				MOBS.add(m);
			}
		});
	}

	private static void who(Minecraft mc, String when) {
		StringBuilder sb = new StringBuilder("[HARNESS] outlined " + when + ":");
		for (var e : mc.level.entitiesForRendering()) {
			if (e instanceof Mob && mc.shouldEntityAppearGlowing(e)) {
				sb.append(' ').append(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getPath()).append('#').append(Integer.toHexString(e.getTeamColor()));
			}
		}
		System.out.println(sb + " | " + com.projecthero.mod.client.ironman.IronManTargetingClient.line().getString() + " | display " + com.projecthero.mod.client.gui.HudFlyIn.up(mc.player));
	}

	private static void scrollMouse(Minecraft mc, double dy) { // what the mouse itself calls
		try {
			var m = net.minecraft.client.MouseHandler.class.getDeclaredMethod("onScroll", long.class, double.class, double.class);
			m.setAccessible(true);
			System.out.println("[HARNESS] scroll " + dy + " screen " + (mc.screen == null ? "-" : mc.screen.getClass().getSimpleName()) + " held " + com.projecthero.mod.client.gui.MoveListOverlay.held()
					+ " up " + com.projecthero.mod.client.gui.HudFlyIn.up(mc.player) + " other " + com.projecthero.mod.client.gui.VanillaHud.secondaryOwnsHud() + " before " + com.projecthero.mod.client.ironman.IronManTargetingClient.line().getString());
			m.invoke(mc.mouseHandler, mc.getWindow().getWindow(), 0.0, dy);
			System.out.println("[HARNESS] scroll after " + com.projecthero.mod.client.ironman.IronManTargetingClient.line().getString());
		} catch (Exception e) {
			System.out.println("[HARNESS] error: " + e);
		}
	}

	private static int tgFlick(Minecraft mc, int t) {
		at(t, () -> {
			label = "";
			camPos = null;
			mc.options.setCameraType(CameraType.FIRST_PERSON);
			scale(mc, 2, 854, 480);
			clearSuits(mc);
			zoo(mc);
			server(mc, p -> com.projecthero.mod.ironman.IronManTargetFilter.set(p, 0));
		});
		at(t + 10, () -> server(mc, p -> dress(p, "mark_9")));
		t += 100;
		slowFilm(mc, t, "flick", 330);
		at(t + 5, () -> label = "Hostile: how it starts");
		at(t + 6, () -> who(mc, "hostile"));
		at(t + 36, () -> press(mc, mc.options.keyShift, true));
		at(t + 40, () -> {
			label = "Shift + hold V: the weapon wheel. Scroll";
			com.projecthero.mod.client.gui.IronManWeaponWheelScreen.forceHeld = true;
			key(mc, V, true, true);
		});
		at(t + 62, () -> scrollMouse(mc, -1));
		at(t + 64, () -> System.out.println("[HARNESS] screen " + mc.screen));
		at(t + 84, () -> scrollMouse(mc, -1));
		at(t + 104, () -> {
			com.projecthero.mod.client.gui.IronManWeaponWheelScreen.forceHeld = false;
			key(mc, V, false, false);
			label = "";
		});
		at(t + 120, () -> who(mc, "everything"));
		at(t + 160, () -> {
			label = "Or hold Left Alt and scroll";
			com.projecthero.mod.client.gui.MoveListOverlay.forceHeld = true; // (the real key is read from the keyboard)
		});
		at(t + 176, () -> scrollMouse(mc, -1));
		at(t + 192, () -> {
			com.projecthero.mod.client.gui.MoveListOverlay.forceHeld = false;
			label = "Off: no outlines, no lock-on";
		});
		at(t + 210, () -> who(mc, "off"));
		at(t + 240, () -> {
			label = "Custom: animals and villagers";
			com.projecthero.mod.client.ironman.IronManTargetingClient.set(com.projecthero.mod.ironman.IronManTargetFilter.pack(com.projecthero.mod.ironman.IronManTargetFilter.Preset.CUSTOM,
					com.projecthero.mod.ironman.IronManTargetFilter.Group.ANIMALS.bit | com.projecthero.mod.ironman.IronManTargetFilter.Group.VILLAGERS.bit));
			com.projecthero.mod.client.ironman.IronManTargetingClient.say();
		});
		at(t + 260, () -> who(mc, "custom"));
		at(t + 290, () -> {
			label = "Back to Hostile";
			com.projecthero.mod.client.ironman.IronManTargetingClient.set(0);
			com.projecthero.mod.client.ironman.IronManTargetingClient.say();
		});
		at(t + 335, () -> label = "");
		return t + 345;
	}

	private static int tgHelmet(Minecraft mc, int t) {
		at(t, () -> {
			label = "";
			camPos = null;
			mc.options.setCameraType(CameraType.FIRST_PERSON);
			scale(mc, 2, 854, 480);
			clearSuits(mc);
			zoo(mc);
			server(mc, p -> com.projecthero.mod.ironman.IronManTargetFilter.set(p, 0));
		});
		at(t + 10, () -> server(mc, p -> dress(p, "mark_7".equals("") ? "" : "mark_9")));
		t += 100;
		slowFilm(mc, t, "helmet", 420);
		at(t + 2, () -> label = "Helmet shut");
		at(t + 20, () -> who(mc, "shut"));
		at(t + 35, () -> label = "Faceplate open (tap H)");
		tapKey(mc, t + 35, KH, 3);
		at(t + 70, () -> who(mc, "open"));
		at(t + 90, () -> label = "Shut again");
		tapKey(mc, t + 90, KH, 3);
		at(t + 145, () -> who(mc, "shut again"));
		at(t + 165, () -> {
			label = "Helmet taken off";
			server(mc, p -> p.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY));
		});
		at(t + 200, () -> who(mc, "off"));
		at(t + 205, () -> label = "The moves still work");
		at(t + 206, () -> key(mc, R, false, true));
		at(t + 209, () -> key(mc, R, false, false));
		at(t + 245, () -> {
			label = "Helmet on again";
			server(mc, p -> {
				ItemStack i = new ItemStack(IronManItems.armor("mark_9", TYPES[0]));
				IronManEnergy.stampStack(i, IronManEnergy.capacity("mark_9"), IronManEnergy.maxIntegrity("mark_9"));
				p.setItemSlot(EquipmentSlot.HEAD, i);
			});
		});
		at(t + 300, () -> who(mc, "on again"));
		at(t + 424, () -> label = "");
		// a helmet that folds behind the neck, and a Hulkbuster without its head: pictures
		at(t + 430, () -> server(mc, p -> dress(p, "mark_11")));
		at(t + 520, () -> who(mc, "mark 11 shut"));
		at(t + 521, () -> shot(mc, "fold_1_shut"));
		tapKey(mc, t + 522, KH, 3);
		at(t + 575, () -> who(mc, "mark 11 folded"));
		at(t + 576, () -> shot(mc, "fold_2_folded"));
		tapKey(mc, t + 580, KH, 3);
		at(t + 650, () -> who(mc, "mark 11 back"));
		at(t + 651, () -> shot(mc, "fold_3_back"));
		at(t + 655, () -> server(mc, p -> dress(p, "mark_8")));
		at(t + 750, () -> who(mc, "hulkbuster"));
		at(t + 751, () -> shot(mc, "hb_1_head"));
		at(t + 752, () -> server(mc, p -> {
			IronManEnergy.setIntegrity(p, "mark_8", IronManEnergy.maxIntegrity("mark_8") * (1f - com.projecthero.mod.ironman.HulkbusterHealth.STEP));
			com.projecthero.mod.ironman.HulkbusterParts.setPieces(p.getItemBySlot(EquipmentSlot.CHEST), 1 << com.projecthero.mod.ironman.HulkbusterParts.HEAD, 0);
		}));
		at(t + 775, () -> who(mc, "hulkbuster without its head"));
		at(t + 776, () -> shot(mc, "hb_2_no_head"));
		at(t + 780, () -> server(mc, p -> {
			com.projecthero.mod.ironman.HulkbusterParts.setPieces(p.getItemBySlot(EquipmentSlot.CHEST), 0, 0);
			IronManEnergy.setIntegrity(p, "mark_8", IronManEnergy.maxIntegrity("mark_8"));
		}));
		at(t + 830, () -> who(mc, "hulkbuster, new head"));
		at(t + 840, () -> server(mc, p -> dress(p, "mark_9")));
		at(t + 929, () -> System.out.println("[HARNESS] quick flick: no fly-in may start from here"));
		tapKey(mc, t + 930, KH, 3);
		at(t + 936, () -> who(mc, "flick, open"));
		tapKey(mc, t + 942, KH, 3);
		for (int i : new int[] { 955, 965, 975 }) {
			at(t + i, () -> who(mc, "flick, shut " + i));
		}
		at(t + 976, () -> shot(mc, "flick_back"));
		at(t + 977, () -> System.out.println("[HARNESS] quick flick: end"));
		at(t + 831, () -> shot(mc, "hb_3_new_head"));
		return t + 980;
	}

	private static int tgPages(Minecraft mc, int t) {
		at(t, () -> {
			label = "";
			camPos = null;
			mc.options.setCameraType(CameraType.FIRST_PERSON);
			clearSuits(mc);
			zoo(mc);
		});
		at(t + 10, () -> server(mc, p -> dress(p, "mark_9")));
		t += 90;
		int[][] sizes = { { 1, 854, 480 }, { 2, 854, 480 }, { 3, 960, 720 }, { 4, 1280, 960 } };
		for (int[] z : sizes) {
			at(t, () -> scale(mc, z[0], z[1], z[2]));
			at(t + 2, () -> press(mc, mc.options.keyShift, true));
			at(t + 6, () -> {
				com.projecthero.mod.client.gui.IronManWeaponWheelScreen.forceHeld = true;
				key(mc, V, true, true);
			});
			at(t + 26, () -> shot(mc, "wheel_scale_" + z[0]));
			at(t + 27, () -> {
				com.projecthero.mod.client.gui.IronManWeaponWheelScreen.forceHeld = false;
				key(mc, V, false, false);
			});
			at(t + 34, () -> mc.setScreen(new com.projecthero.mod.client.gui.IronManSuitInfoScreen()));
			at(t + 40, () -> shot(mc, "suitpage_scale_" + z[0]));
			at(t + 41, () -> mc.setScreen(new com.projecthero.mod.client.gui.IronManTargetingScreen(null)));
			at(t + 47, () -> shot(mc, "page_scale_" + z[0]));
			at(t + 48, () -> mc.setScreen(null));
			t += 50;
		}
		at(t, () -> scale(mc, 2, 854, 480));
		return t + 8;
	}
}
`;
s = s.replace('"mark_7".equals("") ? "" : "mark_9"', '"mark_9"');
// the label belongs in the slow films too: drawn before the picture is taken
s = s.replace(/(\t\t\tif \(inside\) \{\n\t\t\t\tg\.flush\(\);\n\t\t\t\tfine\(\);\n\t\t\t\}\n)(\t\t\tif \(!label\.isEmpty\(\)\) \{[\s\S]*?\n\t\t\t\}\n)/, '$2$1');
// an open menu is in the slow films as well: with one up, the picture is taken after the menu is drawn
const wait = '\t\t\tif (inside) {\n\t\t\t\tg.flush();';
if (!s.includes(wait)) { throw new Error('slow film hook not found'); }
s = s.replace(wait, '\t\t\tif (inside && Minecraft.getInstance().screen == null) {\n\t\t\t\tg.flush();');
s = s.replace('\t\tThread wd = new Thread(', `\t\tnet.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AFTER_INIT.register((mc, sc, w, h) -> net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.afterRender(sc).register((x, g, mx, my, dt) -> {
			if (inside) {
				if (!label.isEmpty()) {
					int y = g.guiHeight() - 58;
					g.fill(6, y, 16 + mc.font.width(label), y + 14, 0xFF000000);
					g.drawString(mc.font, label, 11, y + 3, 0xFFFFFF);
				}
				g.flush();
				fine();
			}
		}));
		Thread wd = new Thread(`);
fs.writeFileSync(H, s);
console.log('v0.18.12 targeting parts installed');
