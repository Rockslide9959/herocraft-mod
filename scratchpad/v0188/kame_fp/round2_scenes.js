// v0.18.8 round 2 (old pose restored): rewrites KameFpHarness.java.txt's scene list. A layered test skin (layered_skin.png, a jacket on
// the second layer) registered at runtime, the "hidden base arm" case (an earlier render leaving the arm part invisible: the user's
// "only the second layer of my skin"), the leftover-bend case, and every form.
const fs = require("fs");
const f = "scratchpad/v0188/kame_fp/KameFpHarness.java.txt";
let t = fs.readFileSync(f, "utf8").replace(/\r\n/g, "\n");
const i = t.indexOf("\t\tString tag = ");
const j = t.lastIndexOf("\t}\n}");
const JL = "com.projecthero.mod.client.render.JointedLimbs";
const scenes = `\t\tString tag = only.contains("after") ? "after_" : "before_";
\t\tPlayerSkin L = layered();
\t\tBody hidden = () -> { hideArms = true; kameHold.run(); hideArms = false; };
\t\tBody stuck = () -> {
\t\t\tMinecraft.getInstance().submit(() -> {
\t\t\t\t${JL}.begin();
\t\t\t\t${JL}.setJoint(0, new org.joml.Quaternionf().rotationXYZ(-1.4f, 0.3f, 0.5f));
\t\t\t\t${JL}.setJoint(1, new org.joml.Quaternionf().rotationXYZ(-1.2f, -0.4f, -0.6f));
\t\t\t}).join();
\t\t\tkameHold.run();
\t\t\tMinecraft.getInstance().submit(() -> ${JL}.end()).join();
\t\t};
\t\tfilm(tag + "fp_hidden_ssj3", SaiyanForm.SSJ3, L, null, null, null, 2, hidden);
\t\tfilm(tag + "fp_stuck_ssj3", SaiyanForm.SSJ3, L, null, null, null, 2, stuck);
\t\tif (tag.equals("after_")) {
\t\t\tfilm(tag + "fp_base", b, L, null, null, null, 2, kameHold);
\t\t\tfor (SaiyanForm fm : new SaiyanForm[] { SaiyanForm.KAIOKEN_1, SaiyanForm.SSJ, SaiyanForm.SSJ2, SaiyanForm.SSJ3, SaiyanForm.SSJ4, SaiyanForm.SSG,
\t\t\t\t\tSaiyanForm.SSB, SaiyanForm.SSB_EVOLVED, SaiyanForm.UI_SIGN, SaiyanForm.MASTERED_UI, SaiyanForm.ULTRA_EGO }) {
\t\t\t\tfilm(tag + "fp_" + fm.name().toLowerCase(), fm, L, null, null, null, 2, kameHold);
\t\t\t}
\t\t\tfilm(tag + "fp_ssj3_slim_outfit", SaiyanForm.SSJ3, SLIM, "goku", null, null, 2, kameHold);
\t\t\tfilm(tag + "fp_galick", SaiyanForm.SSJ, L, null, null, null, 2, galick);
\t\t\tfilm(tag + "fp_flash", b, L, null, null, null, 2, flash);
\t\t\tfilm(tag + "tp_ssj3", SaiyanForm.SSJ3, L, null, new Vec3(0.75, 1.15, 1.85), new Vec3(0, 0.85, 0), 0, kameHold);
\t\t}
`;
t = t.slice(0, i) + scenes + t.slice(j);
// the layered skin + the hide-arms hook
t = t.replace("\tprivate static final float RATE = 10f;", `\tprivate static final float RATE = 10f;
\t/** Hides the player model's base arm parts every frame (what a third-person layer that covers the arm leaves behind). */
\tpublic static volatile boolean hideArms;

\tprivate static PlayerSkin layered() throws Exception {
\t\tResourceLocation id = ResourceLocation.fromNamespaceAndPath("projecthero", "kamefp_layered");
\t\tMinecraft.getInstance().submit(() -> {
\t\t\ttry (var in = java.nio.file.Files.newInputStream(Path.of("kamefp_layered.png"))) {
\t\t\t\tMinecraft.getInstance().getTextureManager().register(id, new net.minecraft.client.renderer.texture.DynamicTexture(
\t\t\t\t\t\tcom.mojang.blaze3d.platform.NativeImage.read(in)));
\t\t\t} catch (java.io.IOException e) {
\t\t\t\tthrow new RuntimeException(e);
\t\t\t}
\t\t}).join();
\t\treturn new PlayerSkin(id, null, null, null, PlayerSkin.Model.WIDE, true);
\t}`);
// hide hook: each render frame, before the hands
t = t.replace("\t\tClientTickEvents.END_CLIENT_TICK.register(mc -> {", `\t\tnet.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.END.register(ctx -> {
\t\t\tif (hideArms && Minecraft.getInstance().player != null
\t\t\t\t\t&& Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(Minecraft.getInstance().player) instanceof net.minecraft.client.renderer.entity.player.PlayerRenderer pr) {
\t\t\t\tpr.getModel().rightArm.visible = false;
\t\t\t\tpr.getModel().leftArm.visible = false;
\t\t\t}
\t\t});
\t\tClientTickEvents.END_CLIENT_TICK.register(mc -> {`);
if (!t.includes("hideArms = true") || !t.includes("WorldRenderEvents")) throw new Error("patch");
fs.writeFileSync(f, t.replace(/\n/g, "\r\n"));
