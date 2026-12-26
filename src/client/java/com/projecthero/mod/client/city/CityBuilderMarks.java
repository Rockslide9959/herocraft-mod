package com.projecthero.mod.client.city;

import com.mojang.blaze3d.vertex.PoseStack;

import com.projecthero.mod.city.CityBuilderMarkPayload;

import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectIterator;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** v0.18.11 City v2: "STUCK" and "I take over" over a builder's head. */
public final class CityBuilderMarks {
	private record Mark(int kind, long until) {
	}

	private static final Int2ObjectMap<Mark> MARKS = new Int2ObjectOpenHashMap<>();
	private static final double SEEN_FROM = 48;

	private CityBuilderMarks() {
	}

	static void initialize() {
		ClientPlayNetworking.registerGlobalReceiver(CityBuilderMarkPayload.TYPE, (p, context) -> {
			if (p.kind() == CityBuilderMarkPayload.NONE || context.client().level == null) {
				MARKS.remove(p.entity());
			} else {
				MARKS.put(p.entity(), new Mark(p.kind(), context.client().level.getGameTime() + p.ticks()));
			}
		});
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(MARKS::clear));
		WorldRenderEvents.AFTER_ENTITIES.register(CityBuilderMarks::render);
	}

	/** True while this builder is stuck (it waves for help). */
	public static boolean stuck(int entity) {
		Mark m = MARKS.get(entity);
		return m != null && m.kind == CityBuilderMarkPayload.STUCK;
	}

	private static void render(WorldRenderContext ctx) {
		Minecraft mc = Minecraft.getInstance();
		if (MARKS.isEmpty() || mc.level == null || ctx.consumers() == null || ctx.matrixStack() == null) {
			return;
		}
		long now = mc.level.getGameTime();
		float partial = ctx.tickCounter().getGameTimeDeltaPartialTick(true);
		Vec3 cam = ctx.camera().getPosition();
		PoseStack pose = ctx.matrixStack();
		for (ObjectIterator<Int2ObjectMap.Entry<Mark>> it = MARKS.int2ObjectEntrySet().iterator(); it.hasNext();) {
			Int2ObjectMap.Entry<Mark> e = it.next();
			Entity who = mc.level.getEntity(e.getIntKey());
			if (now >= e.getValue().until || !(who instanceof LivingEntity) || !who.isAlive()) {
				it.remove();
				continue;
			}
			Vec3 at = who.getPosition(partial);
			if (at.distanceToSqr(cam) > SEEN_FROM * SEEN_FROM) {
				continue;
			}
			boolean stuck = e.getValue().kind == CityBuilderMarkPayload.STUCK;
			Component text = Component.translatable(stuck ? "city.projecthero.builder.stuck" : "city.projecthero.builder.takes_over");
			double y = at.y + who.getBbHeight() + (who.hasCustomName() ? 0.95 : 0.65) + (stuck ? Mth.sin((now + partial) * 0.3f) * 0.05 : 0);
			pose.pushPose();
			pose.translate(at.x - cam.x, y - cam.y, at.z - cam.z);
			pose.mulPose(ctx.camera().rotation());
			pose.scale(0.03f, -0.03f, 0.03f);
			int colour = stuck ? 0xFFFF7A6A : 0xFFA8F09A;
			float x = -mc.font.width(text) / 2f;
			// the plate first, then the words on top of it (as vanilla name tags do)
			mc.font.drawInBatch(text, x, 0, 0x20FFFFFF, false, pose.last().pose(), ctx.consumers(), Font.DisplayMode.SEE_THROUGH, 0xA0000000, LightTexture.FULL_BRIGHT);
			mc.font.drawInBatch(text, x, 0, colour, false, pose.last().pose(), ctx.consumers(), Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
			pose.popPose();
		}
	}
}
