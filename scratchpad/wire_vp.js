// v0.18.11: one-off, puts the Viltrumite power next to an existing hero in every shared list (anchor line -> line added after it)
const fs = require('fs');
const M = 'src/main/java/com/projecthero/mod/', C = 'src/client/java/com/projecthero/mod/client/', P = 'com.projecthero.mod.viltrumitepower.';
let bad = 0;
function after(file, anchor, add, before) {
  let s = fs.readFileSync(file, 'utf8'); const crlf = s.includes('\r\n'); s = s.replace(/\r\n/g, '\n');
  const lines = s.split('\n'), at = lines.map((l, i) => l.includes(anchor) ? i : -1).filter(i => i >= 0);
  if (at.length !== 1) { console.log('ANCHOR x' + at.length, file, anchor); bad++; return; }
  lines.splice(at[0] + (before ? 0 : 1), 0, ...add.split('\n')); s = lines.join('\n');
  fs.writeFileSync(file, crlf ? s.replace(/\n/g, '\r\n') : s);
}
const V = P + 'ViltrumitePower';
after(M + 'ProjectHeroMod.java', 'shangchi.ShangMod.initialize()', `\t\t${P}VpMod.initialize(); // v0.18.11: the power Viltrumite Blood gives`);
after(M + 'diagnostics/ServerStateReset.java', 'shangchi.ShangChi.clearSessionState()', `\t\t${V}.clearSessionState(); // v0.18.11: running moves, who is carried or thrown, flight clocks`);
after(M + 'hero/AbilityRouter.java', '// v0.18.11: Shang-Chi, on the same terms', `\t\t// v0.18.11: the Viltrumite power, on the same terms\n\t\tif (${P}VpKeys.hasContext(player)) {\n\t\t\t${P}VpKeys.handle(player, slot, pressed);\n\t\t\treturn;\n\t\t}`, true);
after(M + 'hero/AbilityRouter.java', 'shangchi.ShangChi.tick(player)', `\t\t${V}.tick(player); // v0.18.11`);
after(M + 'hero/HeroTiers.java', '|| com.projecthero.mod.shangchi.ShangChi.hasPower(player)', `\t\t\t\t|| ${V}.hasPower(player) // v0.18.11`);
after(M + 'hero/HeroTiers.java', '"shang_chi", // v0.18.11', `\t\t\t"viltrumite", // v0.18.11: Viltrumite Blood`);
after(M + 'hero/HeroTiers.java', 'case "shang_chi" -> com.projecthero', `\t\t\tcase "viltrumite" -> ${V}.hasPower(player); // v0.18.11`);
after(M + 'hero/HeroTiers.java', 'case "shang_chi" -> { // v0.18.11', `\t\t\tcase "viltrumite" -> { // v0.18.11\n\t\t\t\tif (${V}.hasPower(player)) {\n\t\t\t\t\t${V}.revoke(player);\n\t\t\t\t}\n\t\t\t}`, true);
after(M + 'hero/PowerGrants.java', '"shang_chi", // v0.18.11: Shang-Chi', `\t\t\t"viltrumite", // v0.18.11`);
after(M + 'hero/PowerGrants.java', '"shang_chi", // v0.18.11: only the Ten Rings', `\t\t\t"viltrumite", // v0.18.11: only Viltrumite Blood (Thragg)`);
after(M + 'hero/PowerGrants.java', 'case "shang_chi" -> { // v0.18.11', `\t\t\tcase "viltrumite" -> { // v0.18.11\n\t\t\t\tboolean ok = ${V}.grant(target);\n\t\t\t\treturn new Result(ok, Component.literal(ok ? "Gave " + name + " the Viltrumite power" : name + " can't get the Viltrumite power (already has it, or someone else does)"));\n\t\t\t}`, true);
after(M + 'hero/PowerGrants.java', 'case "shang_chi" -> com.projecthero.mod.shangchi.ShangChi.revoke(target)', `\t\t\tcase "viltrumite" -> ${V}.revoke(target); // v0.18.11`);
after(M + 'command/HeroCommand.java', 'case "shang_chi" -> com.projecthero', `\t\t\tcase "viltrumite" -> ${V}.revoke(target); // v0.18.11`);
after(M + 'hero/PowerSuppression.java', 'kryptonian.KryptonianFlight.stop(player, false)', `\t\t\t${V}.clearTransient(player); // v0.18.11: out of the sky, hands empty`);
after(M + 'squad/HeroIdentity.java', 'if (com.projecthero.mod.shangchi.ShangChi.hasPower(player)) {', `\t\tif (${V}.hasPower(player)) {\n\t\t\treturn "projecthero.squad.identity.viltrumite"; // v0.18.11\n\t\t}`, true);
after(M + 'rogue/RogueStolenList.java', 'hero("shang_chi"', `\t\thero("viltrumite", 0xD8D2C8, 6, cone(8, 0.7, 20, 2.0, clap(0xD8D2C8, 0.8f), NOTHING)); // v0.18.11`, true);
after(M + 'flight/FlightSpeeds.java', '\tTHOR(18, 55, 80', `\t/** v0.18.11: with an empty Momentum bar; a full one adds 30%. Superman stays the faster. */\n\tVILTRUMITE(20, 55, 75, 0xE6E0DA),\n`, true);
after(M + 'flight/FlightSpeeds.java', 'if (com.projecthero.mod.doomarmour.DoomArmour.flying(p)) {', `\t\tif (${V}.isFlying(p)) {\n\t\t\treturn VILTRUMITE;\n\t\t}`, true);
after(C + 'flight/DirectionalFlight.java', 'if (com.projecthero.mod.doomarmour.DoomArmour.flying(player)) {', `\t\tif (${V}.isFlying(player)) { // v0.18.11: faster with Momentum\n\t\t\tdouble k = sprint ? 1 + (${P}VpTable.MOMENTUM_SPEED - 1) * ${V}.momentum(player) / 100 : 1;\n\t\t\treturn DirectionalFlightModel.kryptonian(FlightSpeeds.VILTRUMITE.bps(sprint, boost) * k);\n\t\t}`, true);
after(C + 'flight/FlightFeel.java', 'if (com.projecthero.mod.kryptonian.Kryptonian.isFlying(player)) {', `\t\tif (${V}.isFlying(player)) {\n\t\t\treturn KRYPTONIAN; // v0.18.11\n\t\t}`, true);
after(C + 'gui/SquadScreen.java', 'case "shang_chi": return', `\t\t\t\tcase "viltrumite": return 0xFFD8D2C8; // v0.18.11`);
after(C + 'ProjectHeroModClient.java', '// v0.14.8: the Kryptonian -- double-tap jump in the air takes off', `\t\t// v0.18.11: the Viltrumite power, the same (the server checks)\n\t\tif (!player.onGround() && ${V}.hasPower(player)) {\n\t\t\tticksSinceJumpPress = Integer.MAX_VALUE;\n\t\t\tClientPlayNetworking.send(${P}network.VpFlightPayload.INSTANCE);\n\t\t\treturn;\n\t\t}\n`, true);
console.log(bad ? bad + ' anchors to fix' : 'all wired');
