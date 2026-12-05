// node scratchpad/adam_warlock/wire_shared.js -- adds Adam Warlock's lines to the shared files, each right after a Vision anchor.
// Idempotent (skips a file that already has the inserted text). CRLF-safe. The guidebook and lang are edited separately.
'use strict';
const fs = require('fs');
const M = 'src/main/java/com/projecthero/mod/';
const C = 'src/client/java/com/projecthero/mod/client/';
let fails = 0;

function edit(file, anchor, insert, opts = {}) {
	const raw = fs.readFileSync(file, 'utf8');
	const crlf = raw.includes('\r\n');
	let s = raw.replace(/\r\n/g, '\n');
	const marker = opts.marker || insert.trim().split('\n')[0].trim();
	if (s.includes(marker)) { console.log('skip (already there)', file, marker.slice(0, 60)); return; }
	const at = s.indexOf(anchor);
	if (at < 0 || s.indexOf(anchor, at + 1) >= 0) { console.log('ANCHOR', at < 0 ? 'MISSING' : 'NOT UNIQUE', file, anchor.slice(0, 80)); fails++; return; }
	let end = s.indexOf('\n', at + anchor.length) + 1;
	for (let i = 0; i < (opts.skipLines || 0); i++) end = s.indexOf('\n', end) + 1;
	s = s.slice(0, end) + insert + s.slice(end);
	fs.writeFileSync(file, crlf ? s.replace(/\n/g, '\r\n') : s);
	console.log('ok', file);
}
function replace(file, from, to) {
	const raw = fs.readFileSync(file, 'utf8');
	const crlf = raw.includes('\r\n');
	let s = raw.replace(/\r\n/g, '\n');
	if (s.includes(to)) { console.log('skip', file); return; }
	if (s.split(from).length !== 2) { console.log('REPLACE ANCHOR BAD', file); fails++; return; }
	s = s.replace(from, to);
	fs.writeFileSync(file, crlf ? s.replace(/\n/g, '\r\n') : s);
	console.log('ok', file);
}
const AW = 'com.projecthero.mod.adamwarlock.AdamWarlock';

// ---- server
edit(M + 'ProjectHeroMod.java', 'com.projecthero.mod.vision.VisionMod.initialize();',
	'\t\tcom.projecthero.mod.adamwarlock.AdamWarlockMod.initialize(); // v0.18.2: Adam Warlock -- the Birthing Pod, damage + cocoon death save, flight payload\n');
edit(M + 'hero/AbilityRouter.java', 'com.projecthero.mod.vision.VisionAbilityManager.handle(player, slot, pressed);',
	'\t\t// v0.18.2: Adam Warlock, on the same terms\n\t\tif (com.projecthero.mod.adamwarlock.AdamWarlockAbilityManager.hasContext(player)) {\n'
	+ '\t\t\tcom.projecthero.mod.adamwarlock.AdamWarlockAbilityManager.handle(player, slot, pressed);\n\t\t\treturn;\n\t\t}\n', { skipLines: 2 });
edit(M + 'hero/AbilityRouter.java', 'com.projecthero.mod.vision.Vision.tick(player);',
	'\t\t' + AW + '.tick(player); // v0.18.2: Adam Warlock -- both bars, the body, the cocoon, flight, the moves\n');
edit(M + 'hero/HeroTiers.java', '|| com.projecthero.mod.vision.Vision.hasPower(player) // v0.17.3: Vision',
	'\t\t\t\t|| ' + AW + '.hasPower(player) // v0.18.2: Adam Warlock\n');
edit(M + 'hero/HeroTiers.java', '\t\t\t"vision", // v0.17.3: Vision',
	'\t\t\t"adam_warlock", // v0.18.2: Adam Warlock\n');
edit(M + 'hero/HeroTiers.java', 'case "vision" -> com.projecthero.mod.vision.Vision.hasPower(player); // v0.17.3',
	'\t\t\tcase "adam_warlock" -> ' + AW + '.hasPower(player); // v0.18.2\n');
edit(M + 'hero/HeroTiers.java', 'case "vision" -> { // v0.17.3\n\t\t\t\tif (com.projecthero.mod.vision.Vision.hasPower(player)) {',
	'\t\t\tcase "adam_warlock" -> { // v0.18.2\n\t\t\t\tif (' + AW + '.hasPower(player)) {\n'
	+ '\t\t\t\t\t' + AW + '.revoke(player);\n\t\t\t\t}\n\t\t\t}\n', { skipLines: 3, marker: 'case "adam_warlock" -> { // v0.18.2' });
edit(M + 'hero/HeroTiers.java', 'if (!excludeHeroKeys.contains("vision") && com.projecthero.mod.vision.Vision.hasPower(player)) {',
	'\t\tif (!excludeHeroKeys.contains("adam_warlock") && ' + AW + '.hasPower(player)) {\n\t\t\treturn true; // v0.18.2\n\t\t}\n',
	{ skipLines: 2 });
edit(M + 'hero/PowerGrants.java', '\t\t\t"vision", // v0.17.3: Vision',
	'\t\t\t"adam_warlock", // v0.18.2: Adam Warlock\n');
edit(M + 'hero/PowerGrants.java', '"vision", // v0.17.3: only the Mind Stone in the Synthezoid Cradle',
	'\t\t\t"adam_warlock", // v0.18.2: only the Sovereign Birthing Pod\n');
edit(M + 'hero/PowerGrants.java', 'case "vision" -> { // v0.17.3',
	'\t\t\tcase "adam_warlock" -> { // v0.18.2\n\t\t\t\tboolean ok = ' + AW + '.grant(target);\n'
	+ '\t\t\t\treturn new Result(ok, Component.literal(ok ? "Made " + name + " Adam Warlock" : name + " is already Adam Warlock"));\n\t\t\t}\n',
	{ skipLines: 3, marker: 'case "adam_warlock" -> { // v0.18.2' });
edit(M + 'hero/PowerGrants.java', 'case "vision" -> com.projecthero.mod.vision.Vision.revoke(target); // v0.17.3',
	'\t\t\tcase "adam_warlock" -> ' + AW + '.revoke(target); // v0.18.2\n');
edit(M + 'command/HeroCommand.java', 'case "vision" -> com.projecthero.mod.vision.Vision.revoke(target); // v0.17.3',
	'\t\t\tcase "adam_warlock" -> ' + AW + '.revoke(target); // v0.18.2\n');
edit(M + 'command/ProjectHeroCommand.java', '.then(com.projecthero.mod.vision.VisionMod.command()) // v0.17.3',
	'\t\t\t\t.then(com.projecthero.mod.adamwarlock.AdamWarlockMod.command()) // v0.18.2\n');
edit(M + 'diagnostics/ServerStateReset.java', 'com.projecthero.mod.vision.VisionMod.clearSessionState();',
	'\t\tcom.projecthero.mod.adamwarlock.AdamWarlockMod.clearSessionState(); // v0.18.2: Adam Warlock -- confused mobs, portal timers, flight\n');
edit(M + 'item/ModCreativeTab.java', 'com.projecthero.mod.vision.VisionCradle.addToCreativeTab(output);',
	'\t\t\t\tcom.projecthero.mod.adamwarlock.AdamWarlockPod.addToCreativeTab(output); // v0.18.2: Adam Warlock -- the Sovereign Birthing Pod\n');
edit(M + 'squad/HeroIdentity.java', 'return "projecthero.squad.identity.vision"; // v0.17.3',
	'\t\tif (' + AW + '.hasPower(player)) {\n\t\t\treturn "projecthero.squad.identity.adam_warlock"; // v0.18.2\n\t\t}\n',
	{ skipLines: 1 });
edit(M + 'flight/FlightTouchdown.java', 'register("vision", com.projecthero.mod.vision.Vision::isFlying, com.projecthero.mod.vision.VisionFlight::stop);',
	'\t\tregister("adam_warlock", ' + AW + '::isFlying, com.projecthero.mod.adamwarlock.AdamWarlockFlight::stop); // v0.18.2\n');

// ---- client
edit(C + 'ProjectHeroModClient.java', 'com.projecthero.mod.client.vision.VisionClient.initialize();',
	'\t\tcom.projecthero.mod.client.adamwarlock.AdamWarlockClient.initialize(); // v0.18.2: Adam Warlock -- suit, cape, cocoon, HUD, beam\n');
edit(C + 'ProjectHeroModClient.java', 'com.projecthero.mod.client.vision.VisionClient.toggleFlight();',
	'\t\t// v0.18.2: Adam Warlock -- double-tap Space in the air takes off / lands (server re-validates)\n'
	+ '\t\tif (com.projecthero.mod.client.adamwarlock.AdamWarlockClient.wantsFlightToggle(player)) {\n\t\t\tticksSinceJumpPress = Integer.MAX_VALUE;\n'
	+ '\t\t\tcom.projecthero.mod.client.adamwarlock.AdamWarlockClient.toggleFlight();\n\t\t\treturn;\n\t\t}\n', { skipLines: 2 });
edit(C + 'flight/DirectionalFlight.java', ': com.projecthero.mod.vision.VisionConfig.FLIGHT_CRUISE_BPS) / 20.0);',
	'\t\t// v0.18.2: Adam Warlock\'s double-tap-Space flight -- Kryptonian handling, 22 b/s cruise, 40 sprinting\n'
	+ '\t\tif (' + AW + '.isFlying(player)) {\n'
	+ '\t\t\treturn DirectionalFlightModel.fixedCruise(DirectionalFlightModel.kryptonian(sprint, false), (sprint ? com.projecthero.mod.adamwarlock.AdamWarlockConfig.FLIGHT_SPRINT_BPS\n'
	+ '\t\t\t\t\t: com.projecthero.mod.adamwarlock.AdamWarlockConfig.FLIGHT_CRUISE_BPS) / 20.0);\n\t\t}\n', { skipLines: 1 });
edit(C + 'flight/FlightFeel.java', 'return KRYPTONIAN; // v0.17.3: Vision flies like the Kryptonian, cape streaming',
	'\t\tif (' + AW + '.isFlying(player)) {\n\t\t\treturn KRYPTONIAN; // v0.18.2: Adam Warlock flies like the Kryptonian, cape streaming\n\t\t}\n',
	{ skipLines: 1 });
replace(C + 'FlightPoseHelper.java', '\t\t\t\t|| com.projecthero.mod.vision.Vision.isFlying(player)\n',
	'\t\t\t\t|| com.projecthero.mod.vision.Vision.isFlying(player)\n\t\t\t\t// v0.18.2: Adam Warlock\'s double-tap-Space flight\n\t\t\t\t|| ' + AW + '.isFlying(player)\n');
edit(C + 'gui/PowerInfoScreen.java', 'return com.projecthero.mod.hero.guide.HeroPackGuide.visionChapter(); // v0.17.3',
	'\t\tif (' + AW + '.hasPower(mc.player)) {\n\t\t\treturn com.projecthero.mod.hero.guide.HeroPackGuide.adamWarlockChapter(); // v0.18.2\n\t\t}\n',
	{ skipLines: 1 });
edit(C + 'gui/SquadScreen.java', 'case "vision": return 0xFFFFD23C; // v0.17.3: Mind Stone gold',
	'\t\t\t\tcase "adam_warlock": return 0xFFFFC93A; // v0.18.2: cosmic gold\n');
replace(C + 'mixin/PlayerModelMixin.java',
	'|| com.projecthero.mod.client.vision.VisionSuitLayer.hidesSkinOverlay(player)) { // v0.17.3 Vision (not under the whole Human Hologram)',
	'|| com.projecthero.mod.client.vision.VisionSuitLayer.hidesSkinOverlay(player) // v0.17.3 Vision (not under the whole Human Hologram)\n'
	+ '\t\t\t\t|| com.projecthero.mod.client.adamwarlock.AdamWarlockSuitLayer.hidesSkinOverlay(player)) { // v0.18.2 Adam Warlock');
edit(C + 'mixin/EntityGlowMixin.java', 'if (com.projecthero.mod.client.hideout.HideoutClient.cortexReveals(self)) {',
	'\t\t// v0.18.2: Adam Warlock\'s Cosmic Awareness -- everything living within 48 for 10 s, the viewer\'s own view only\n'
	+ '\t\tif (com.projecthero.mod.client.adamwarlock.AdamWarlockClient.awarenessOutlines(viewer, self)) {\n\t\t\tcir.setReturnValue(true);\n\t\t\treturn;\n\t\t}\n',
	{ skipLines: 3 });
edit('src/client/resources/projecthero.client.mixins.json', '"VisionFirstPersonArmMixin",',
	'\t\t"AdamWarlockFirstPersonArmMixin",\n');

// ---- gametests
edit('src/gametest/resources/fabric.mod.json', '"com.projecthero.mod.gametest.VisionGameTests",',
	'      "com.projecthero.mod.gametest.AdamWarlockGameTests",\n');

if (fails) { console.log(fails + ' FAILED'); process.exit(1); }
