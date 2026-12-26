// v0.18.11 Vision moves, client side: one-off edits, CRLF-safe; every anchor must match exactly once.
const fs = require('fs');
const C = 'src/client/java/com/projecthero/mod/client/';
const out = [];
function edit(file, pairs) {
  let s = fs.readFileSync(file, 'utf8'); const crlf = s.includes('\r\n'); s = s.replace(/\r\n/g, '\n');
  for (const [a, b] of pairs) { const n = s.split(a).length - 1; if (n !== 1) throw new Error(file + ': ' + n + ' matches for: ' + a.slice(0, 90)); s = s.replace(a, () => b); }
  out.push([file, crlf ? s.replace(/\n/g, '\r\n') : s]);
}
edit(C + 'vision/VisionClient.java', [
  ['H stays the power selector and N does\n * nothing for him.', 'H is the Human Hologram\n * (Shift+H the power selector) and N does nothing for him.'],
  ['	/** Double-tap Space in the air as Vision', `	/** v0.18.11 (user): plain H is his hologram while Vision is the power the keys drive; Shift+H stays the power selector. */
	public static boolean ownsH(LocalPlayer player) {
		if (player == null || !Vision.hasPower(player)) {
			return false;
		}
		var exp = player.getAttachedOrElse(com.projecthero.mod.attachment.ModAttachments.EXPERIMENTAL_STATE, null);
		return exp == null || exp.activePower.isEmpty();
	}

	public static void pressH() {
		ClientPlayNetworking.send(new VisionActionPayload(VisionActionPayload.HOLOGRAM));
	}

	/** Double-tap Space in the air as Vision`],
]);
edit(C + 'ProjectHeroModClient.java', [
  ['				|| com.projecthero.mod.client.sentry.SentryClient.ownsH(p)\n', '				|| com.projecthero.mod.client.sentry.SentryClient.ownsH(p)\n				|| com.projecthero.mod.client.vision.VisionClient.ownsH(p) // v0.18.11\n'],
  ['				com.projecthero.mod.client.sentry.SentryClient.pressH();\n', `				com.projecthero.mod.client.sentry.SentryClient.pressH();
			} else if (client.player != null && !Screen.hasShiftDown() && com.projecthero.mod.client.vision.VisionClient.ownsH(client.player)) {
				// v0.18.11: H as Vision -- the Human Hologram on / off (Shift+H still opens the power wheel).
				com.projecthero.mod.client.vision.VisionClient.pressH();
`],
  ['							|| com.projecthero.mod.sentry.Sentry.hasPower(client.player))) {', '							|| com.projecthero.mod.vision.Vision.hasPower(client.player)\n							|| com.projecthero.mod.sentry.Sentry.hasPower(client.player))) {'],
]);
edit(C + 'mixin/HumanoidModelMixin.java', [
  ['			com.projecthero.mod.client.sentry.SentryPose.apply(player, (HumanoidModel<?>) (Object) this, ageInTicks);\n', '			com.projecthero.mod.client.sentry.SentryPose.apply(player, (HumanoidModel<?>) (Object) this, ageInTicks);\n			com.projecthero.mod.client.vision.VisionPose.apply(player, (HumanoidModel<?>) (Object) this); // v0.18.11\n'],
]);
edit(C + 'vision/VisionHud.java', [
  ['					|| (VisionAbilityManager.HOLOGRAM.equals(shown) && Vision.hologram(p))\n', '					|| (VisionAbilityManager.VEIL.equals(shown) && com.projecthero.mod.vision.VisionVeil.veiled(p))\n					|| (VisionAbilityManager.LANCE.equals(shown) && Vision.chargingLance(p))\n'],
  ['			MoveListOverlay.draw(', '			rows.add(MoveListOverlay.Row.of(MoveListOverlay.key(6), Component.translatable("projecthero.vision.ability." + VisionAbilityManager.HOLOGRAM), null));\n			MoveListOverlay.draw('],
  ['		if (Vision.dense(p)) {\n', '		if (com.projecthero.mod.vision.VisionVeil.veiled(p)) {\n			tags.add(new Tag(Component.translatable("hud.projecthero.vision.veiled").getString(), PHASE_TEXT));\n		}\n		if (Vision.dense(p)) {\n'],
]);
const mj = 'src/client/resources/projecthero.client.mixins.json';
edit(mj, [['"VisionFirstPersonArmMixin"', '"VisionFirstPersonArmMixin",\n    "VisionHandsMixin"']]);
for (const [f, s] of out) fs.writeFileSync(f, s);
JSON.parse(fs.readFileSync(mj, 'utf8'));
console.log('edited', out.length);
