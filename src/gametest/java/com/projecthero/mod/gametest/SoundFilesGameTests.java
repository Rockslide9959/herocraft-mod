package com.projecthero.mod.gametest;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.fabricmc.loader.api.FabricLoader;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;

/**
 * v0.18.2: every file our sounds.json files name exists -- ours in the jar, vanilla's in {@code vanilla_sound_files.txt} (there are no
 * client assets on the test server; {@code node scratchpad/sounds_v0182/apply.js --files} rewrites the list for a new Minecraft) --
 * every layer in sound_layers.json is defined, and no .ogg ships that nothing plays.
 */
public class SoundFilesGameTests implements FabricGameTest {
	private static final List<String> NAMESPACES = List.of("projecthero", "projecthero_eclipse_toad", "projecthero_rocket");
	/** The user's own clip, kept though the Super Saiyan aura plays the charge loop now. */
	private static final Set<String> KEPT = Set.of("projecthero:saiyan/dbz/cut_aura_loop");

	private static JsonObject read(String path) {
		try (InputStream in = SoundFilesGameTests.class.getResourceAsStream(path)) {
			return in == null ? new JsonObject() : JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
		} catch (IOException e) {
			throw new IllegalStateException(path, e);
		}
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void everySoundNamedExistsAndEveryFileIsUsed(GameTestHelper h) throws IOException {
		Set<String> vanilla;
		try (InputStream in = SoundFilesGameTests.class.getResourceAsStream("/vanilla_sound_files.txt")) {
			vanilla = new HashSet<>(new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().map(String::strip).toList());
		}
		Map<String, JsonObject> all = new HashMap<>();
		NAMESPACES.forEach(ns -> all.put(ns, read("/assets/" + ns + "/sounds.json")));
		List<String> bad = new ArrayList<>();
		Set<String> used = new HashSet<>();
		all.forEach((ns, json) -> check(ns, json, all, vanilla, used, bad));
		check("dbz", read("/resourcepacks/saiyan_dbz/assets/projecthero/sounds.json"), all, vanilla, used, bad);
		for (String ns : NAMESPACES) {
			JsonObject layers = read("/assets/" + ns + "/sound_layers.json");
			h.assertTrue(layers.size() > 0, ns + " has layers");
			for (String event : layers.keySet()) {
				if (!BuiltInRegistries.SOUND_EVENT.containsKey(ResourceLocation.fromNamespaceAndPath(ns, event)) || !all.get(ns).has(event)) {
					bad.add("layers of an unknown event " + ns + ":" + event);
				}
				layers.getAsJsonObject(event).keySet().stream().filter(l -> !all.get(ns).has(l)).forEach(l -> bad.add(event + " -> layer " + l));
			}
			Path root = FabricLoader.getInstance().getModContainer("projecthero").orElseThrow().findPath("assets/" + ns + "/sounds").orElse(null);
			if (root == null) {
				continue; // all vanilla: no files of its own
			}
			try (var files = Files.walk(root)) {
				files.map(f -> root.relativize(f).toString().replace('\\', '/')).filter(f -> f.endsWith(".ogg")).map(f -> ns + ":" + f.substring(0, f.length() - 4))
						// (raw Dragon Ball clips are git-ignored and only in the user's own checkout)
						.filter(f -> !f.startsWith("projecthero:saiyan/dbz/") || f.startsWith("projecthero:saiyan/dbz/cut_"))
						.filter(f -> !used.contains(f) && !KEPT.contains(f)).forEach(f -> bad.add("nothing plays " + f));
			}
		}
		h.assertTrue(bad.isEmpty(), "sounds: " + bad);
		h.succeed();
	}

	private static void check(String at, JsonObject json, Map<String, JsonObject> all, Set<String> vanilla, Set<String> used, List<String> bad) {
		for (String event : json.keySet()) {
			for (JsonElement e : json.getAsJsonObject(event).getAsJsonArray("sounds")) {
				ResourceLocation name = ResourceLocation.parse(e.isJsonPrimitive() ? e.getAsString() : e.getAsJsonObject().get("name").getAsString());
				boolean ref = e.isJsonObject() && e.getAsJsonObject().has("type") && "event".equals(e.getAsJsonObject().get("type").getAsString());
				boolean mine = !"minecraft".equals(name.getNamespace());
				boolean ok;
				if (ref) {
					ok = mine ? all.containsKey(name.getNamespace()) && all.get(name.getNamespace()).has(name.getPath()) : BuiltInRegistries.SOUND_EVENT.containsKey(name);
				} else if (mine) {
					used.add(name.toString());
					ok = SoundFilesGameTests.class.getResource("/assets/" + name.getNamespace() + "/sounds/" + name.getPath() + ".ogg") != null;
				} else {
					ok = vanilla.contains(name.getPath());
				}
				if (!ok) {
					bad.add(at + ":" + event + " -> " + name);
				}
			}
		}
	}
}
