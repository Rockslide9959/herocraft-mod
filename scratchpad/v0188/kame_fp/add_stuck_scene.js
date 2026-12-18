// v0.18.8: adds the "stuck bend" scene to KameFpHarness.java.txt (a bend left set, as when a transformed player's render is cancelled).
const fs = require("fs");
const f = "scratchpad/v0188/kame_fp/KameFpHarness.java.txt";
let t = fs.readFileSync(f, "utf8");
if (!t.includes("fp_stuck")) {
	const JL = "com.projecthero.mod.client.render.JointedLimbs";
	const scene = [
		"\t\t// a bend left set, as when a transformed player near you has his render cancelled (JointedLimbs never ends): the user's report",
		"\t\tfilm(tag + \"fp_stuck\", SaiyanForm.SSJ3, WIDE, null, null, null, 2, () -> {",
		"\t\t\tMinecraft.getInstance().submit(() -> {",
		`\t\t\t\t${JL}.begin();`,
		`\t\t\t\t${JL}.setJoint(0, new org.joml.Quaternionf().rotationXYZ(-1.4f, 0.3f, 0.5f));`,
		`\t\t\t\t${JL}.setJoint(1, new org.joml.Quaternionf().rotationXYZ(-1.2f, -0.4f, -0.6f));`,
		"\t\t\t}).join();",
		"\t\t\tkameHold.run();",
		`\t\t\tMinecraft.getInstance().submit(() -> ${JL}.end()).join();`,
		"\t\t});",
		"",
	].join("\n");
	t = t.replace("\t\tfilm(tag + \"tp_ssj3\"", scene + "\t\tfilm(tag + \"tp_ssj3\"");
	fs.writeFileSync(f, t);
}
