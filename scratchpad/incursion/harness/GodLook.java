package com.projecthero.mod.client.incursion;

import static com.projecthero.mod.client.IncursionFilm.*;
import static com.projecthero.mod.client.incursion.ScenePose.v;

import com.projecthero.mod.ProjectHeroMod;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.CameraType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** TEMP-HARNESS "godlook": God Emperor Doom as he was, and in the skin the user picked, with a cape and without: front, side, back. */
public final class GodLook {
	private static final ResourceLocation OLD = ProjectHeroMod.id("textures/entity/doctor_doom/doctor_doom_god.png"), OLD_CAPE = ProjectHeroMod.id("textures/entity/doctor_doom/cape_god.png"), NONE = ProjectHeroMod.id("textures/entity/incursion/no_cape.png");
	private static final SceneFigure[] ALL = new SceneFigure[9];
	private static Vec3 o;

	public static void plan() {
		at(20, () -> {
			cmd("gamerule doMobSpawning false");
			cmd("time set 4000");
			o = mc.player.position().add(0, 0, -6);
		});
		at(20, () -> WorldRenderEvents.AFTER_ENTITIES.register(ctx -> {
			var buffers = mc.renderBuffers().bufferSource();
			for (int i = 0; i < 9; i++) {
				Vec3 at = o.add(-6 + i * 1.5, 0, 0);
				if (ALL[i] == null) {
					ALL[i] = new SceneFigure(mc.level, i / 3 == 0 ? OLD : BattleworldFx.GOD_SKIN, i / 3 == 0 ? OLD_CAPE : i / 3 == 1 ? BattleworldFx.GOD_CAPE : null, false, 1.2f, at);
				}
				float yaw = i % 3 == 0 ? 0 : i % 3 == 1 ? 90 : 180;
				ALL[i].tick(at, yaw);
				ALL[i].render(ctx.matrixStack(), buffers, ctx.camera().getPosition(), at, yaw, ScenePose.REST.arms(v(.3, -1, .15), v(-.3, -1, .15)), 0, .05f, 15, 1);
			}
			buffers.endBatch();
		}));
		for (int k = 0; k < 4; k++) {
			int n = k;
			at(20, () -> {
				mc.options.hideGui = true;
				mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
				double x = n == 3 ? 0 : -4.5 + n * 4.5;
				camPos = o.add(x, 1.5, n == 3 ? 9 : 3.6);
				camLook = o.add(x, 1.1, 0);
			});
			at(30, () -> shot(new String[] { "look_old", "look_new_cape", "look_new", "look_all" }[n]));
		}
		at(20, () -> mc.stop());
	}
}
