const ed = require('./ed.js'), fs = require('fs');
const M = 'src/main/java/com/projecthero/mod/wolverine/', C = 'src/client/java/com/projecthero/mod/client/';
ed(M + 'chamber/AdamantiumChamber.java', [[/player\.isCreative\(\)/g, 'player.getAbilities().instabuild']]);
ed(M + 'chamber/AdamantiumChamberBlockEntity.java', [['if (be.inside.add(p.getUUID()) && !be.glassBroken()) {', 'if (!be.glassBroken() && be.inside.add(p.getUUID())) { // still in there when the glass is back: asked then']]);
ed(M + 'WolverineCombos.java', [
	['	// ---------------- R: Claw Rush ----------------', `	/** The lunge into a stab: closes the gap to whoever stands nearest ahead, so the claws really reach them. Nobody in range, no lunge. */
	private static void closeIn(ServerPlayer player, double range) {
		List<LivingEntity> ahead = WolverineAbilities.inCone(player, range, 0.6);
		if (ahead.isEmpty()) {
			return;
		}
		LivingEntity t = ahead.get(0);
		Vec3 to = t.position().subtract(player.position()).multiply(1.0, 0.0, 1.0);
		double gap = to.length() - t.getBbWidth() * 0.5 - 0.85;
		if (gap > 0.1) {
			Vec3 push = to.normalize().scale(Math.min(1.3, gap * 0.52)); // ground friction carries it about twice this far in four ticks
			AbilityHelpers.launchSelf(player, new Vec3(push.x, player.getDeltaMovement().y, push.z));
		}
	}

	// ---------------- R: Claw Rush ----------------`],
	['		AbilityHelpers.sound(player, SoundEvents.WOLF_GROWL, 0.6f, 0.9f);\n', '		AbilityHelpers.sound(player, SoundEvents.WOLF_GROWL, 0.6f, 0.9f);\n		closeIn(player, WolverineConfig.IMPALE_RANGE);\n'],
	['		AbilityHelpers.sound(player, SoundEvents.WOLF_GROWL, 0.9f, 0.6f);\n', '		AbilityHelpers.sound(player, SoundEvents.WOLF_GROWL, 0.9f, 0.6f);\n		closeIn(player, WolverineConfig.BARRAGE_RANGE);\n'],
]);
ed(C + 'wolverine/WolverineClawPose.java', [
	['v(-0.3f, 0.35f, 0.88f), v(0, 0, -1), v(0.25f, 0.2f, -0.92f)', 'v(-0.36f, 0.78f, 0.5f), v(0, 0, -1), v(0.25f, 0.2f, -0.92f)'],
	['Vector3f in = v(-0.32f, 0.3f, 0.9f);', 'Vector3f in = v(-0.36f, 0.78f, 0.5f);'],
	['		float[] w = snap(m.kind());\n', `		if (m.kind() == Kind.BARRAGE) { // only the stabs, never the pulling back
			for (int i = 0; i < BARRAGE_HITS.length; i++) {
				float to = BARRAGE_HITS[i] - m.clipTime();
				if (to <= 1.5f && to >= -0.3f) {
					return i == BARRAGE_HITS.length - 1 || (arm == HumanoidArm.RIGHT) == (i % 2 == 0);
				}
			}
			return false;
		}
		float[] w = snap(m.kind());
`],
	['			case BARRAGE -> new float[] {2.4f, 27.5f};\n', ''],
]);
ed(C + 'wolverine/WolverineClawFx.java', [['			if (prev != null) {\n				float f0', '			if (prev != null && s.time() - prev.time() < 2.0f) { // a longer gap is the next cut\n				float f0']]);
ed(C + 'wolverine/chamber/ChamberScreen.java', [['Math.min(t.index(), t.beatMs.length - 1)] - 600)', 'Math.min(t.index(), t.beatMs.length - 1)] - AHEAD_MS * 3 / 4)'], ['if (now < 0 || t.hits()', 'if (t.hits()']]);
ed(C + 'wolverine/chamber/ChamberClient.java', [
	['	private static int after;\n', '	private static int after;\n	/** How far the camera has sunk (0..1), so the body stands above the minigame. */\n	private static float sink, sinkO;\n'],
	['	private static void tick(Minecraft mc) {\n', `	/** How many blocks below its usual spot the camera sits. */
	public static float cameraDrop(float partial) {
		return 1.1f * (sinkO + (sink - sinkO) * partial);
	}

	private static void tick(Minecraft mc) {
		sinkO = sink;
		sink = savedCamera == null ? 0.0f : Math.clamp(sink + (active() ? 0.12f : -0.12f), 0.0f, 1.0f);
		sinkO = savedCamera == null ? 0.0f : sinkO;
`]]);
fs.writeFileSync(C + 'mixin/AdamantiumChamberCameraMixin.java', `package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.projecthero.mod.client.wolverine.chamber.ChamberClient;

import net.minecraft.client.Camera;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;

/** v0.18.2: in the Adamantium Chamber the camera sinks, so the whole body stands above the minigame's strip and the metal is seen running over it. */
@Mixin(Camera.class)
public abstract class AdamantiumChamberCameraMixin {
	@Shadow
	protected abstract void setPosition(double x, double y, double z);

	@Shadow
	public abstract Vec3 getPosition();

	@Inject(method = "setup", at = @At("TAIL"))
	private void projecthero$chamberView(BlockGetter level, Entity entity, boolean detached, boolean mirrored, float partial, CallbackInfo ci) {
		float drop = detached ? ChamberClient.cameraDrop(partial) : 0.0f;
		if (drop > 0.0f) {
			Vec3 at = getPosition().add(0.0, -drop, 0.0);
			BlockPos block = BlockPos.containing(at.add(0.0, -0.1, 0.0));
			if (level.getBlockState(block).getCollisionShape(level, block).isEmpty()) { // never into the floor
				setPosition(at.x, at.y, at.z);
			}
		}
	}
}
`);
ed('src/client/resources/projecthero.client.mixins.json', [['"AlienXHallCameraMixin",', '"AlienXHallCameraMixin",\n\t\t"AdamantiumChamberCameraMixin",']]);
// harness script
const S = 'scratchpad/wolverine_v0182/script.java.txt';
ed(S, [
	["			mc.options.setCameraType(first ?", "			mc.options.hideGui = !first; // F1 hides the hand too\n			mc.options.setCameraType(first ?"],
	['BlockPos.containing(origin.add(0, 0, 5))', 'BlockPos.containing(origin.add(win ? 0 : 12, 0, 5))'],
	['hurt(mc, t + 20, 22f);', 'hurt(mc, t + 20, 13f);'],
	['shot(t + 12, "claws_" + n);', 'shot(t + 40, "claws_" + n);'],
	['view(mc, t + 14, true);', 'view(mc, t + 42, true);'],
	['shot(t + 22, "claws_" + n + "_first_person");\n				t += 28;', 'shot(t + 54, "claws_" + n + "_first_person");\n				t += 58;'],
	['				mc.options.hideGui = true;\n', '				mc.options.hideGui = false;\n'],
]);
