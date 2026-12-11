// v0.18.5: builds scratchpad/NexusBatchFilmHarness.v0185.java.txt from the v0.18.4 Nexus minions harness, with a plan that
// films a Nexus dropping a batch of 6 Grunts (and a second batch after the first is killed).
const fs = require('fs');
let s = fs.readFileSync('scratchpad/NexusMinionsFilmHarness.v0184.java.txt', 'utf8').replace(/\r\n/g, '\n');
s = s.replace('m.gruntIntervalTicks = 12;\n\t\tm.enforcerIntervalTicks = 70;', 'm.gruntIntervalTicks = 40;\n\t\tm.enforcerIntervalTicks = 1_000_000;');
const a = s.indexOf('\tprivate static void plan() {');
const b = s.indexOf('\tprivate static void tick(Minecraft mc) {');
const plan = `\tprivate static void killGrunts(ServerPlayer p) {
\t\tfor (NexusMinionEntity e : minions(p.serverLevel())) {
\t\t\tif (e instanceof UltronGruntEntity) {
\t\t\t\te.kill();
\t\t\t}
\t\t}
\t}

\tprivate static void count(ServerPlayer p, String when) {
\t\tSystem.out.println("[HARNESS] " + when + " grunts=" + nexus.countMinions(p.serverLevel(), UltronGruntEntity.class));
\t}

\tprivate static void plan() {
\t\tMinecraft mc = Minecraft.getInstance();
\t\tat(0, () -> server(mc, NexusMinionsFilmHarness::plantNexus));
\t\tat(4, () -> cam(nx(11, 7.5, 14), nx(0, 1.5, 2)));
\t\tat(20, () -> shot(mc, "before_batch"));
\t\tfor (int i = 0; i < 60; i++) {
\t\t\tfinal int n = i;
\t\t\tat(28 + i, () -> frame(mc, n));
\t\t}
\t\tat(36, () -> server(mc, p -> count(p, "s36")));
\t\tat(50, () -> server(mc, p -> count(p, "s50")));
\t\tat(52, () -> shot(mc, "batch_of_six_landed"));
\t\tat(80, () -> shot(mc, "batch_of_six_closing_in"));
\t\tat(84, () -> server(mc, p -> count(p, "s84")));
\t\tat(110, () -> server(mc, NexusMinionsFilmHarness::killGrunts));
\t\tat(120, () -> shot(mc, "batch_wiped_out"));
\t\tat(125, () -> server(mc, p -> count(p, "s125")));
\t\tat(190, () -> server(mc, p -> count(p, "s190")));
\t\tat(192, () -> shot(mc, "second_batch_of_six"));
\t\tat(200, () -> {
\t\t\tSystem.out.println("[HARNESS] done");
\t\t\tRuntime.getRuntime().halt(0);
\t\t});
\t}

`;
s = s.slice(0, a) + plan + s.slice(b);
s = s.replace('// TEMP-HARNESS copy (v0.18.4', '// TEMP-HARNESS copy (v0.18.5: a Nexus dropping 6 Grunts at once; built by make_nexus_batch_harness_v0185.js from the v0.18.4');
fs.writeFileSync('scratchpad/NexusBatchFilmHarness.v0185.java.txt', s);
let inst = fs.readFileSync('scratchpad/nexus_minions_harness_v0184.js', 'utf8').replace(/NexusMinionsFilmHarness.v0184.java.txt/g, 'NexusBatchFilmHarness.v0185.java.txt');
fs.writeFileSync('scratchpad/nexus_batch_harness_v0185.js', inst);
console.log('ok');
