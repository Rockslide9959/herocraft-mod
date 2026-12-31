// v0.18.11 the helmet HUD's fly-in and the small suit panel, filmed with the Era IV harness plus the parts below.
//   node scratchpad/v01811/iron_hud/harness.js install <out dir> [hudpanel,hudfly,hudno]   |   remove      (from the worktree root)
const fs = require('fs'), path = require('path'), { execFileSync } = require('child_process');
const base = path.join(__dirname, '../nanotech_era/harness.js'), [, , mode, out, parts] = process.argv;
if (mode !== 'install') { execFileSync('node', [base, 'remove'], { stdio: 'inherit' }); process.exit(0); }
execFileSync('node', [base, 'install', out, 'mark_9', parts || 'hudpanel,hudfly,hudno'], { stdio: 'inherit' });
const H = 'src/client/java/com/projecthero/mod/client/EraFourFilmHarness.java';
let s = fs.readFileSync(H, 'utf8').replace(/\r\n/g, '\n');
s = s.replace('					case "looks" ->', '					case "hudpanel" -> hudPanel(mc, k);\n					case "hudfly" -> hudFly(mc, k);\n					case "hudno" -> hudNo(mc, k);\n					case "hudlow" -> hudLow(mc, k);\n					case "looks" ->');
s = s.replace('		if (t < 120) {\n', '		watchFly();\n		if (t < 120) {\n');
s = s.slice(0, s.lastIndexOf('}')) + `
	private static final net.minecraft.client.KeyMapping KH = com.projecthero.mod.client.ModKeyBindings.POWER_SELECT;
	private static boolean flew, faces;

	static {
		net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback.EVENT.register((g, d) -> {
			if (faces) {
				int i = 0;
				for (var suit : com.projecthero.mod.ironman.suit.IronManSuits.all()) {
					int x = 8 + 50 * (i % 6), y = 60 + 16 * (i / 6);
					g.fill(x - 1, y - 1, x + 11, y + 11, 0x99050C14);
					com.projecthero.mod.client.ironman.SuitFace.draw(g, suit.id(), x, y);
					g.drawString(Minecraft.getInstance().font, net.minecraft.network.chat.Component.translatable("projecthero.ironman.suit." + suit.id() + ".short"), x + 13, y + 1, 0xFFFFFFFF);
					i++;
				}
			}
		});
	}

	/** Says so in the log whenever the HUD's start-up begins. */
	private static void watchFly() {
		boolean now = com.projecthero.mod.client.gui.HudFlyIn.time() < 100f;
		if (now != flew) {
			System.out.println("[HARNESS] fly-in " + (now ? "STARTS" : "ends") + " at " + inWorldTicks);
		}
		flew = now;
	}

	private static void scale(Minecraft mc, int gui, int w, int h) {
		mc.options.guiScale().set(gui);
		GLFW.glfwSetWindowSize(mc.getWindow().getWindow(), w, h);
		mc.resizeDisplay();
	}

	private static com.projecthero.mod.ironman.entity.IronManSentryEntity mine() {
		return com.projecthero.mod.client.ironman.IronManSentryClient.mine();
	}

	/** What the server would have told this client. */
	@SuppressWarnings({ "unchecked", "rawtypes" })
	private static void told(String field, Object v) {
		try {
			var f = com.projecthero.mod.ironman.entity.IronManSentryEntity.class.getDeclaredField(field);
			f.setAccessible(true);
			mine().getEntityData().set((net.minecraft.network.syncher.EntityDataAccessor) f.get(null), v);
		} catch (Exception e) {
			System.out.println("[HARNESS] told " + field + " " + e);
		}
	}

	private static void clearSuits(Minecraft mc) {
		server(mc, p -> {
			p.serverLevel().getEntitiesOfClass(com.projecthero.mod.ironman.entity.IronManSentryEntity.class, p.getBoundingBox().inflate(90)).forEach(e -> e.discard());
			p.getInventory().clearContent();
			dress(p, null);
			home(p);
		});
	}

	private static int hudPanel(Minecraft mc, int t) {
		at(t, () -> {
			label = "";
			camPos = null;
			mc.options.setCameraType(CameraType.FIRST_PERSON);
			mobs(mc, false);
			clearSuits(mc);
		});
		String[] suits = { "mark_9", "mark_11", "mark_12", "mark_8", "hulkbuster_2" };
		for (String id : suits) {
			t = stand(mc, t + 5, id, 3, -6);
			at(t, () -> server(mc, p -> {
				dress(p, null);
				home(p);
			}));
			t += 25;
			for (boolean night : new boolean[] { false, true }) {
				at(t, () -> cmd(mc, "time set " + (night ? 18000 : 6000)));
				at(t + 8, () -> shot(mc, "panel_" + id + (night ? "_night" : "_day")));
				t += 10;
			}
			at(t, () -> cmd(mc, "time set 6000"));
			if (id.equals("mark_11")) { // the states, on this one
				Object[][] st = { { "low", null, null }, { "auto", "AUTO", true }, { "waiting", "WAITING", true }, { "destroyed", "DOWN", 2 }, { "empty", "DOWN", 1 }, { "off", "OFF", true } };
				for (Object[] q : st) {
					at(t + 2, () -> server(mc, p -> p.serverLevel().getEntitiesOfClass(com.projecthero.mod.ironman.entity.IronManSentryEntity.class, p.getBoundingBox().inflate(40)).forEach(e -> {
						e.setIntegrity(IronManEnergy.maxIntegrity("mark_11") * 0.24f);
						e.setEnergy(IronManEnergy.capacity("mark_11") * 0.48f);
					})));
					at(t + 9, () -> {
						if (q[1] != null) {
							told((String) q[1], q[2]);
						}
					});
					at(t + 10, () -> shot(mc, "panel_state_" + q[0]));
					at(t + 11, () -> {
						if (q[1] != null) {
							told((String) q[1], q[2] instanceof Boolean ? (Object) false : (Object) 0);
						}
					});
					t += 12;
				}
				at(t, () -> server(mc, p -> { // on a wolf with a long name
					var w = EntityType.WOLF.create(p.serverLevel());
					Vec3 at = b(1, 0, -3);
					w.moveTo(at.x, at.y, at.z, 0f, 0f);
					w.tame(p);
					w.setCustomName(net.minecraft.network.chat.Component.literal("Sir Barksalot the Third"));
					p.serverLevel().addFreshEntity(w);
				}));
				at(t + 10, () -> server(mc, p -> System.out.println("[HARNESS] pet " + com.projecthero.mod.ironman.entity.SentryLend.useOnPet(p,
						p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.animal.Wolf.class, p.getBoundingBox().inflate(20)).get(0)))));
				at(t + 260, () -> shot(mc, "panel_state_on_a_pet"));
				at(t + 262, () -> server(mc, p -> p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.animal.Wolf.class, p.getBoundingBox().inflate(40)).forEach(e -> e.discard())));
				t += 264;
			}
			if (id.equals("mark_8")) {
				int[][] sizes = { { 3, 960, 720 }, { 1, 854, 480 }, { 3, 1280, 720 } };
				for (int[] z : sizes) {
					at(t, () -> scale(mc, z[0], z[1], z[2]));
					at(t + 6, () -> cmd(mc, "effect give @a minecraft:speed 5"));
					at(t + 12, () -> shot(mc, "panel_size_" + z[1] + "x" + z[2] + "_scale_" + z[0]));
					at(t + 14, () -> cmd(mc, "effect clear @a"));
					t += 16;
				}
				at(t, () -> scale(mc, 2, 854, 480));
				t += 4;
			}
			at(t, () -> clearSuits(mc));
			t += 8;
		}
		// every Mark's face, side by side
		at(t, () -> faces = true);
		at(t + 8, () -> shot(mc, "faces"));
		at(t + 9, () -> scale(mc, 4, 1280, 960));
		at(t + 16, () -> shot(mc, "faces_big"));
		at(t + 17, () -> {
			faces = false;
			scale(mc, 2, 854, 480);
		});
		// nothing standing, H would bring one
		for (int i = 20; i < 50; i += 2) { // the server's own check puts them back every 10 ticks
		at(t + i, () -> server(mc, p -> {
			p.setAttached(com.projecthero.mod.attachment.ModAttachments.IRON_MAN_H_CALLS, true);
			p.setAttached(com.projecthero.mod.attachment.ModAttachments.IRON_MAN_H_READY, true);
			p.setAttached(com.projecthero.mod.attachment.ModAttachments.IRON_MAN_H_SUIT, "mark_2");
		}));
		}
		for (int i = 40; i < 50; i += 3) {
			String n = "panel_only_call_" + i;
			at(t + i, () -> shot(mc, n));
		}
		return t + 60;
	}

	private static void slowFilm(Minecraft mc, int t, String name, int ticks) {
		at(t, () -> {
			cmd(mc, "tick rate 6");
			inside = true;
			slow = new File(out, name);
			slow.mkdirs();
			slowN = 0;
			slowStep = 0;
		});
		at(t + ticks, () -> {
			slow = null;
			cmd(mc, "tick rate 20");
		});
	}

	private static int hudFly(Minecraft mc, int t) {
		at(t, () -> {
			label = "";
			camPos = null;
			mc.options.setCameraType(CameraType.FIRST_PERSON);
			clearSuits(mc);
			mobs(mc, false, 0.8, -9);
		});
		// the Mark III out of its case
		at(t + 6, () -> server(mc, p -> {
			dress(p, "mark_iii");
		}));
		at(t + 90, () -> server(mc, p -> System.out.println("[HARNESS] folded " + com.projecthero.mod.ironman.ability.era1.EraOneAttache.fold(p))));
		at(t + 110, () -> server(mc, p -> {
			home(p);
			for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
				if (com.projecthero.mod.ironman.ability.era1.EraOneAttache.suitId(p.getInventory().getItem(i)) != null) {
					ItemStack c = p.getInventory().getItem(i).copy();
					p.getInventory().setItem(i, ItemStack.EMPTY);
					p.getInventory().selected = 0;
					p.getInventory().setItem(0, c);
					p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket(0));
				}
			}
			for (var e : p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, p.getBoundingBox().inflate(12))) {
				if (com.projecthero.mod.ironman.ability.era1.EraOneAttache.suitId(e.getItem()) != null) {
					p.getInventory().setItem(p.getInventory().selected, e.getItem().copy());
					e.discard();
				}
			}
		}));
		at(t + 125, () -> server(mc, p -> System.out.println("[HARNESS] unfold " + com.projecthero.mod.ironman.ability.era1.EraOneAttache.beginUnfold(p, net.minecraft.world.InteractionHand.MAIN_HAND))));
		slowFilm(mc, t + 125, "fly_mark_iii", com.projecthero.mod.ironman.ability.era1.EraOneAttache.UNFOLD_TICKS + 80);
		t += 125 + com.projecthero.mod.ironman.ability.era1.EraOneAttache.UNFOLD_TICKS + 84;
		at(t, () -> shot(mc, "suit_mark_iii_day"));
		at(t + 1, () -> cmd(mc, "time set 18000"));
		at(t + 10, () -> shot(mc, "suit_mark_iii_night"));
		at(t + 11, () -> scale(mc, 1, 854, 480));
		at(t + 16, () -> shot(mc, "suit_mark_iii_scale_1"));
		at(t + 17, () -> scale(mc, 3, 960, 720));
		at(t + 22, () -> shot(mc, "suit_mark_iii_scale_3"));
		at(t + 23, () -> {
			scale(mc, 2, 854, 480);
			cmd(mc, "time set 6000");
			clearSuits(mc);
		});
		t += 30;
		// climbing into a Hulkbuster
		t = stand(mc, t, "mark_8", 0, -4);
		at(t, () -> server(mc, p -> {
			dress(p, null);
			var su = p.serverLevel().getEntitiesOfClass(com.projecthero.mod.ironman.entity.IronManSentryEntity.class, p.getBoundingBox().inflate(30)).get(0);
			Vec3 back = su.position().add(Vec3.directionFromRotation(0f, su.getYRot()).scale(-1.8));
			p.connection.teleport(back.x, back.y, back.z, su.getYRot(), 0f);
		}));
		at(t + 12, () -> server(mc, p -> System.out.println("[HARNESS] climb in " + p.serverLevel().getEntitiesOfClass(com.projecthero.mod.ironman.entity.IronManSentryEntity.class, p.getBoundingBox().inflate(30)).get(0).use(p, false))));
		slowFilm(mc, t + 12, "fly_hulkbuster", 220);
		at(t + 236, () -> shot(mc, "suit_hulkbuster"));
		at(t + 238, () -> clearSuits(mc));
		t += 260;
		// the Mark I, put straight on
		at(t, () -> server(mc, p -> dress(p, "mark_1")));
		slowFilm(mc, t, "fly_mark_i", 86);
		at(t + 90, () -> shot(mc, "suit_mark_i"));
		at(t + 92, () -> clearSuits(mc));
		return t + 110;
	}

	/** A suit at 20% put on: its warning must be there before the rest has flown in. */
	private static int hudLow(Minecraft mc, int t) {
		at(t, () -> {
			label = "";
			camPos = null;
			mc.options.setCameraType(CameraType.FIRST_PERSON);
			clearSuits(mc);
		});
		at(t + 10, () -> server(mc, p -> {
			dress(p, "mark_9");
			IronManEnergy.setIntegrity(p, "mark_9", IronManEnergy.maxIntegrity("mark_9") * 0.2f);
		}));
		for (int i : new int[] { 16, 22, 28, 40, 90 }) {
			at(t + i, () -> shot(mc, "low_" + (inWorldTicks)));
		}
		at(t + 95, () -> clearSuits(mc));
		return t + 100;
	}

	/** Where it must not play: H, another dimension, a respawn. The log's "fly-in" lines say whether it did. */
	private static int hudNo(Minecraft mc, int t) {
		at(t, () -> {
			label = "";
			camPos = null;
			mc.options.setCameraType(CameraType.FIRST_PERSON);
			server(mc, p -> dress(p, "mark_9"));
			System.out.println("[HARNESS] no: put on at " + inWorldTicks + " (plays)");
		});
		at(t + 100, () -> System.out.println("[HARNESS] no: H twice"));
		tapKey(mc, t + 101, KH, 3);
		at(t + 125, () -> shot(mc, "no_faceplate_open"));
		tapKey(mc, t + 130, KH, 3);
		at(t + 160, () -> shot(mc, "no_faceplate_shut"));
		at(t + 190, () -> {
			System.out.println("[HARNESS] no: the Nether and back");
			cmd(mc, "execute in minecraft:the_nether run tp @p 0 150 0");
		});
		at(t + 260, () -> cmd(mc, "execute in minecraft:overworld run tp @p " + base.getX() + " " + base.getY() + " " + base.getZ()));
		at(t + 330, () -> {
			shot(mc, "no_after_dimension");
			System.out.println("[HARNESS] no: end");
		});
		at(t + 335, () -> clearSuits(mc));
		return t + 345;
	}
}
`;
fs.writeFileSync(H, s);
console.log('hud parts installed');
