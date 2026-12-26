// v0.18.11: the terrain trials on a headless server (no window). From the checkout root:
//   node scratchpad/v01811/suit_flight/server.js install | remove       (never commit the installed files)
//   node scratchpad/v01811/suit_flight/server.js run SEED:COUNT:LANES[:only[:tickMs]] ...   several servers at once, each in build/sf/<seed>
// "run" needs build/sf/cmd.json, written once by "capture" while ./gradlew runGameTest is running.
const fs = require('fs'), path = require('path'), cp = require('child_process');
const D = 'src/gametest/java/com/projecthero/mod/gametest/', J = D + 'SuitFlightTrials.java', M = D + 'mixin/SuitFlightTrialsMixin.java', X = 'src/gametest/resources/projecthero-gametest.mixins.json';
const G = 'src/gametest/java/com/projecthero/mod/ironman/suit/flight/FlightGap.java';
const edit = (f, fn) => { let t = fs.readFileSync(f, 'utf8'); const nl = t.includes('\r\n') ? '\r\n' : '\n'; fs.writeFileSync(f, fn(t.replace(/\r\n/g, '\n')).replace(/\n/g, nl)); };
const C = D + 'LongCourse.java';
const remove = () => { for (const f of [J, M, G, C]) if (fs.existsSync(f)) fs.unlinkSync(f); edit(X, t => t.replace('\n\t\t"SuitFlightTrialsMixin",', '')); };
const rep = (s, a, b) => { if (!s.includes(a)) throw new Error('missing: ' + a.slice(0, 80)); return s.replace(a, () => b); };
const cmd = process.argv[2];
if (cmd === 'remove') { remove(); console.log('removed'); }
if (cmd === 'install') {
	remove();
	let s = fs.readFileSync('scratchpad/v01811/suit_flight/trials.java.txt', 'utf8').replace(/\r\n/g, '\n');
	s = rep(s, 'package com.projecthero.mod.client;', 'package com.projecthero.mod.gametest;').replace(/SuitFlightHarness/g, 'SuitFlightTrials');
	for (const i of ['import net.fabricmc.api.ClientModInitializer;\n', 'import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;\n', 'import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;\n', 'import net.minecraft.client.*;\n', 'import net.minecraft.client.gui.screens.TitleScreen;\n']) s = rep(s, i, '');
	s = rep(s, ' implements ClientModInitializer', '');
	const a = s.indexOf('	@Override public void onInitializeClient()'), b = s.indexOf('	/** Who is holding the server up?');
	s = s.slice(0, a) + `	static boolean up;
	public static void tick(MinecraftServer s) {
		try {
			if (!up) { up = true; String[] a = System.getProperty("sf.trials").split(":"); seed = Integer.parseInt(a[0]); count = Integer.parseInt(a[1]); lanes = Integer.parseInt(a[2]); if (a.length > 3) only = a[3];
				for (ServerLevel l : s.getAllLevels()) l.setChunkForced(0, 0, true); }
			server(s);
		} catch (Throwable e) { e.printStackTrace(); stop(5); }
	}
` + s.slice(b);
	const c = s.indexOf('	static void client(Minecraft mc)'), d = s.indexOf('	static void plan(MinecraftServer s)');
	s = s.slice(0, c) + s.slice(d);
	s = rep(s, '		if (s.getPlayerList().getPlayers().isEmpty()) return;\n', '');
	s = rep(s, 's.halt(false); new Thread(() -> { try { Thread.sleep(8000); } catch (Exception e) { } stop(0); }).start();', 'stop(0);');
	fs.writeFileSync(J, s); fs.writeFileSync(C, fs.readFileSync('scratchpad/v01811/suit_flight/long_course.java.txt', 'utf8').replace('package com.projecthero.mod.client;', 'package com.projecthero.mod.gametest;')); fs.mkdirSync(path.dirname(G), { recursive: true }); fs.copyFileSync('scratchpad/v01811/suit_flight/gap.java.txt', G);
	fs.writeFileSync(M, `package com.projecthero.mod.gametest.mixin;

import java.util.function.BooleanSupplier;
import com.projecthero.mod.gametest.SuitFlightTrials;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** TEMP-HARNESS (not shipped). */
@Mixin(GameTestServer.class)
public abstract class SuitFlightTrialsMixin {
	private static final String SF = System.getProperty("sf.trials");
	private long sf$next;
	@Redirect(method = "method_40377", at = @At(value = "FIELD", target = "Lnet/minecraft/world/level/levelgen/presets/WorldPresets;FLAT:Lnet/minecraft/resources/ResourceKey;"))
	private static ResourceKey<WorldPreset> sf$preset() { return SF == null ? WorldPresets.FLAT : WorldPresets.NORMAL; }
	@Redirect(method = "method_40377", at = @At(value = "FIELD", target = "Lnet/minecraft/gametest/framework/GameTestServer;WORLD_OPTIONS:Lnet/minecraft/world/level/levelgen/WorldOptions;"))
	private static WorldOptions sf$seed() { return new WorldOptions(SF == null ? 0L : Long.parseLong(SF.split(":")[0]), SF != null, false); }
	@Inject(method = "tickServer", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/MinecraftServer;tickServer(Ljava/util/function/BooleanSupplier;)V", shift = At.Shift.AFTER), cancellable = true)
	private void sf$tick(BooleanSupplier b, CallbackInfo ci) { if (SF != null) { SuitFlightTrials.tick((MinecraftServer) (Object) this); ci.cancel(); } }
	@Inject(method = "waitUntilNextTick", at = @At("HEAD"))
	private void sf$pace(CallbackInfo ci) { if (SF != null) { long end = Math.max(System.nanoTime(), sf$next); sf$next = Math.max(System.nanoTime(), sf$next) + Long.getLong("sf.ms", 20L) * 1_000_000L; ((MinecraftServer) (Object) this).managedBlock(() -> System.nanoTime() >= end); } }
}
`);
	edit(X, t => rep(t, '\n\t\t"UnthrottledTicksMixin",', '\n\t\t"SuitFlightTrialsMixin",\n\t\t"UnthrottledTicksMixin",'));
	console.log('installed');
}
if (cmd === 'capture') {
	const q = `Get-CimInstance Win32_Process -Filter "Name='java.exe'" | Where-Object { $_.CommandLine -match '${path.basename(process.cwd())}' -and $_.CommandLine -match 'gametest' -and $_.CommandLine -match 'devlaunchinjector' } | Select-Object -First 1 ProcessId, CommandLine | ConvertTo-Json`;
	const o = cp.execFileSync('powershell', ['-NoProfile', '-Command', q]).toString().trim();
	if (!o) { console.log('none'); process.exit(2); }
	fs.mkdirSync('build/sf', { recursive: true }); fs.writeFileSync('build/sf/cmd.json', o); console.log(o.slice(0, 1500));
}
if (cmd === 'run') {
	const line = JSON.parse(fs.readFileSync('build/sf/cmd.json', 'utf8')).CommandLine;
	const args = (line.match(/"[^"]*"|\S+/g)).map(a => a.replace(/^"|"$/g, '')); const exe = args.shift();
	// run from a copy of the classes, so the sources can be compiled again meanwhile
	const cls = path.resolve('build/sf/cls' + Date.now()); const alive = d => { try { return fs.readFileSync('build/sf/' + d + '/pids', 'utf8').trim().split('\n').some(p => { try { process.kill(+p, 0); return true; } catch (e) { return false; } }); } catch (e) { return false; } };
	fs.readdirSync('build/sf').filter(d => /^cls/.test(d) && !alive(d)).forEach(d => { try { fs.rmSync('build/sf/' + d, { recursive: true }); } catch (e) { } });
	for (const d of ['classes', 'resources']) fs.cpSync('build/' + d, cls + '/' + d, { recursive: true });
	const swap = t => t.replace(/(\\+)build\1(classes|resources)(?=\\)/g, (m, b, d) => b + 'build' + b + 'sf' + b + path.basename(cls) + b + d);
	const af = args.findIndex(a => a.startsWith('@')); fs.writeFileSync(cls + '/args', swap(fs.readFileSync(args[af].slice(1), 'utf8'))); args[af] = '@' + cls + '\\args';
	const cf = args.findIndex(a => a.startsWith('-Dfabric.dli.config=')); fs.writeFileSync(cls + '/launch.cfg', swap(fs.readFileSync('.gradle/loom-cache/launch.cfg', 'utf8'))); args[cf] = '-Dfabric.dli.config=' + (cls + '\\launch.cfg').replace(/ /g, '@@0020');
	if (!fs.readFileSync(cls + '/args', 'utf8').includes('cls')) throw new Error('classpath not swapped');
	for (const spec of process.argv.slice(3)) {
		const [seed, , , only, ms, land] = spec.split(':'), dir = path.resolve('build/sf/' + seed + (/\+|course/.test(only || '') ? '_' + only.replace(/\W/g, '_') : '') + (land ? '_land' + land : '')); fs.rmSync(dir, { recursive: true, force: true }); fs.mkdirSync(dir, { recursive: true });
		const av = args.filter(a => !/^-Xmx/.test(a) && !/gametest\.filter/.test(a)); av.unshift('-Xmx4g', '-Dsf.trials=' + spec.split(':').slice(0, 4).join(':').replace(/:$/, ''), '-Dsf.ms=' + (ms || 20), '-Dsf.land=' + (land || 2));
		const out = fs.openSync(dir + '/log.txt', 'w'); const p = cp.spawn(exe, av, { cwd: dir, stdio: ['ignore', out, out] });
		fs.appendFileSync(cls + '/pids', p.pid + '\n'); require('os').setPriority(p.pid, 0); console.log(spec, 'pid', p.pid); const k = setTimeout(() => { console.log(spec, 'TOO LONG, stopped'); p.kill(); }, 5400000); p.on('exit', () => clearTimeout(k)); p.on('exit', c => console.log(spec, 'exit', c));
	}
}
