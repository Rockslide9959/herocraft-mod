package com.projecthero.mod.gametest;

import java.io.IOException;
import java.lang.reflect.Array;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.RecordComponent;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.Stream;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.diagnostics.StartupRegistrations;

import io.netty.buffer.Unpooled;

import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.fabricmc.fabric.impl.attachment.AttachmentRegistryImpl;
import net.fabricmc.fabric.impl.attachment.AttachmentTypeImpl;
import net.fabricmc.fabric.impl.networking.PayloadTypeRegistryImpl;
import net.fabricmc.loader.api.FabricLoader;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: singleplayer never encodes a packet, so a codec that writes more or less than it reads only shows when a friend joins ("Packet ...
 * was larger than I expected, found 1 bytes extra"). Every payload and synced attachment of this mod is written and read back here, empty,
 * ordinary, negative and very full, and must use up exactly its own bytes. New ones are found by themselves.
 */
public class PacketRoundTripGameTests implements FabricGameTest {
	/** Payloads whose arrays always have one length (one place for each part of the suit). */
	private static final Map<String, Integer> FIXED_ARRAYS = Map.of("suit_flight", 3 * com.projecthero.mod.ironman.suit.MicroRepeaterSchedule.COUNT);
	private static int fixedArrays;
	/** How long a very full list is. Synced attachments travel as NBT, which the game itself reads up to 2 MB: 5000 big entries never fit. */
	private static int most = Fill.FULL.size;

	/** How a value is filled in. */
	private enum Fill {
		EMPTY(0), SMALL(2), NEGATIVE(1), FULL(5000);

		final int size;

		Fill(int size) {
			this.size = size;
		}
	}

	/** No value of this kind can be built, or its constructor refuses it. */
	private static final class NoValue extends Exception {
		NoValue(String why) {
			super(why);
		}
	}

	// ---------------------------------------------------------------- finding them

	private static List<Class<?>> classesUsing(String... needles) throws IOException {
		List<Class<?>> out = new ArrayList<>();
		for (Path root : FabricLoader.getInstance().getModContainer(ProjectHeroMod.MOD_ID).orElseThrow().getRootPaths()) {
			Path base = root.resolve("com/projecthero/mod");
			if (!Files.isDirectory(base)) {
				continue;
			}
			try (Stream<Path> files = Files.walk(base)) {
				for (Path p : (Iterable<Path>) files.filter(f -> f.toString().endsWith(".class"))::iterator) {
					String name = root.relativize(p).toString().replace('\\', '/').replace('/', '.').replaceAll("\\.class$", "");
					if (name.contains(".mixin.") || name.contains(".client.") || name.contains(".compat.")) {
						continue;
					}
					String bytes = new String(Files.readAllBytes(p), StandardCharsets.ISO_8859_1);
					if (Stream.of(needles).anyMatch(bytes::contains)) {
						try {
							out.add(Class.forName(name));
						} catch (ClassNotFoundException | LinkageError e) {
							throw new IllegalStateException("could not load " + name, e);
						}
					}
				}
			}
		}
		return out;
	}

	@SuppressWarnings("unchecked")
	private static Map<ResourceLocation, StreamCodec<RegistryFriendlyByteBuf, Object>> payloads() throws ReflectiveOperationException {
		Map<ResourceLocation, StreamCodec<RegistryFriendlyByteBuf, Object>> out = new LinkedHashMap<>();
		Field types = PayloadTypeRegistryImpl.class.getDeclaredField("packetTypes");
		types.setAccessible(true);
		for (PayloadTypeRegistryImpl<?> registry : List.of(PayloadTypeRegistryImpl.PLAY_S2C, PayloadTypeRegistryImpl.PLAY_C2S,
				PayloadTypeRegistryImpl.CONFIGURATION_S2C, PayloadTypeRegistryImpl.CONFIGURATION_C2S)) {
			for (var e : ((Map<ResourceLocation, CustomPacketPayload.TypeAndCodec<?, ?>>) types.get(registry)).entrySet()) {
				if (e.getKey().getNamespace().equals(ProjectHeroMod.MOD_ID)) {
					out.put(e.getKey(), (StreamCodec<RegistryFriendlyByteBuf, Object>) (StreamCodec<?, ?>) e.getValue().codec());
				}
			}
		}
		return out;
	}

	// ---------------------------------------------------------------- filling them in

	private static Class<?> raw(Type t) {
		return t instanceof Class<?> c ? c : t instanceof ParameterizedType p ? (Class<?>) p.getRawType() : Object.class;
	}

	private static Type arg(Type t, int i) {
		return t instanceof ParameterizedType p ? p.getActualTypeArguments()[i] : Object.class;
	}

	private static Object value(Type type, Fill fill, int depth) throws NoValue {
		Class<?> c = raw(type);
		boolean empty = fill == Fill.EMPTY, negative = fill == Fill.NEGATIVE, full = fill == Fill.FULL;
		// a full list holds small things
		int size = depth > 2 ? Math.min(2, fill.size) : Math.min(most, fill.size);
		Fill inner = full ? Fill.SMALL : fill;
		if (c == int.class || c == Integer.class) {
			return empty ? 0 : negative ? -1 : full ? Integer.MAX_VALUE : 3;
		} else if (c == long.class || c == Long.class) {
			return empty ? 0L : negative ? -1L : full ? Long.MAX_VALUE : 1234567L;
		} else if (c == boolean.class || c == Boolean.class) {
			return !empty;
		} else if (c == float.class || c == Float.class) {
			return empty ? 0f : negative ? -1.5f : 0.75f;
		} else if (c == double.class || c == Double.class) {
			return empty ? 0.0 : negative ? -1.5 : 123.25;
		} else if (c == byte.class || c == Byte.class) {
			return (byte) (empty ? 0 : negative ? -1 : full ? 127 : 1);
		} else if (c == short.class || c == Short.class) {
			return (short) (empty ? 0 : negative ? -1 : 3);
		} else if (c == String.class) {
			return empty ? "" : full ? "a longer name with \u00e9" : "name";
		} else if (c == UUID.class) {
			return empty ? new UUID(0L, 0L) : new UUID(12L, 34L);
		} else if (c == ResourceLocation.class) {
			return ProjectHeroMod.id("round_trip");
		} else if (c == ResourceKey.class) {
			return Level.OVERWORLD;
		} else if (c == BlockPos.class) {
			return empty ? BlockPos.ZERO : new BlockPos(-20, 64, 30);
		} else if (c == GlobalPos.class) {
			return GlobalPos.of(Level.OVERWORLD, new BlockPos(1, 2, 3));
		} else if (c == Vec3.class) {
			return empty ? Vec3.ZERO : new Vec3(-1.5, 64.0, 3.25);
		} else if (c == ItemStack.class) {
			return empty ? ItemStack.EMPTY : new ItemStack(Items.IRON_INGOT, 5);
		} else if (c == ItemContainerContents.class) {
			return empty ? ItemContainerContents.EMPTY : ItemContainerContents.fromItems(List.of(new ItemStack(Items.APPLE)));
		} else if (c == Component.class) {
			return empty ? Component.empty() : Component.literal("text");
		} else if (c == CompoundTag.class) {
			CompoundTag tag = new CompoundTag();
			if (!empty) {
				tag.putInt("a", 1);
			}
			return tag;
		} else if (c == ParticleOptions.class) {
			return ParticleTypes.FLAME;
		} else if (c == Optional.class) {
			return empty ? Optional.empty() : Optional.of(value(arg(type, 0), inner, depth + 1));
		} else if (c.isEnum()) {
			Object[] all = c.getEnumConstants();
			return all[empty ? 0 : all.length - 1];
		} else if (c.isArray()) {
			int length = fixedArrays > 0 ? fixedArrays : size;
			Object a = Array.newInstance(c.getComponentType(), length);
			for (int i = 0; i < length; i++) {
				Array.set(a, i, value(c.getComponentType(), inner, depth + 1));
			}
			return a;
		} else if (c == List.class || c == Collection.class || c == Set.class || c == Iterable.class) {
			Collection<Object> l = c == Set.class ? new HashSet<>() : new ArrayList<>();
			for (int i = 0; i < size; i++) {
				l.add(value(arg(type, 0), inner, depth + 1));
			}
			return l;
		} else if (c == Map.class) {
			Map<Object, Object> m = new HashMap<>();
			if (!empty) {
				m.put(value(arg(type, 0), inner, depth + 1), value(arg(type, 1), inner, depth + 1));
			}
			return m;
		} else if (c.isRecord()) {
			return record(c, fill, depth);
		} else if (c.getName().startsWith("com.projecthero") && !c.isInterface() && !Modifier.isAbstract(c.getModifiers())) {
			return state(c, fill, depth);
		}
		throw new NoValue("no way to fill in a " + type.getTypeName());
	}

	private static Object record(Class<?> c, Fill fill, int depth) throws NoValue {
		RecordComponent[] parts = c.getRecordComponents();
		Class<?>[] types = new Class<?>[parts.length];
		Object[] args = new Object[parts.length];
		for (int i = 0; i < parts.length; i++) {
			types[i] = parts[i].getType();
			args[i] = value(parts[i].getGenericType(), fill, depth + 1);
		}
		try {
			Constructor<?> make = c.getDeclaredConstructor(types);
			make.setAccessible(true);
			return make.newInstance(args);
		} catch (InvocationTargetException e) {
			throw new NoValue(c.getName() + " refuses a " + fill + " value: " + e.getCause());
		} catch (ReflectiveOperationException e) {
			throw new NoValue(c.getName() + ": " + e);
		}
	}

	/** A plain class: a new one, with every field that can be filled in filled in. */
	private static Object state(Class<?> c, Fill fill, int depth) throws NoValue {
		Object made;
		try {
			Constructor<?> make = c.getDeclaredConstructor();
			make.setAccessible(true);
			made = make.newInstance();
		} catch (ReflectiveOperationException e) {
			throw new NoValue(c.getName() + " has no plain constructor");
		}
		if (depth < 4) {
			fillIn(made, fill, depth);
		}
		return made;
	}

	@SuppressWarnings({"unchecked", "rawtypes"})
	private static void fillIn(Object made, Fill fill, int depth) {
		for (Field f : made.getClass().getDeclaredFields()) {
			if (Modifier.isStatic(f.getModifiers()) || f.isSynthetic()) {
				continue;
			}
			try {
				f.setAccessible(true);
				Object now = f.get(made);
				if (now instanceof EnumMap map) {
					if (fill != Fill.EMPTY) {
						map.put(value(arg(f.getGenericType(), 0), Fill.SMALL, depth + 1), value(arg(f.getGenericType(), 1), Fill.SMALL, depth + 1));
					}
				} else if (now instanceof Map map) {
					map.putAll((Map) value(new Of(Map.class, arg(f.getGenericType(), 0), arg(f.getGenericType(), 1)), fill, depth + 1));
				} else if (now instanceof Collection list) {
					list.addAll((Collection) value(new Of(List.class, arg(f.getGenericType(), 0)), fill == Fill.FULL ? Fill.SMALL : fill, depth + 1));
				} else if (now != null && now.getClass().isArray()) {
					for (int i = 0; i < Array.getLength(now); i++) {
						Array.set(now, i, value(now.getClass().getComponentType(), fill, depth + 1));
					}
				} else if (!Modifier.isFinal(f.getModifiers())) {
					f.set(made, value(f.getGenericType(), fill, depth + 1));
				}
			} catch (NoValue | ReflectiveOperationException | RuntimeException e) {
				// this field keeps what a new one has
			}
		}
	}

	private record Of(Class<?> raw, Type... args) implements ParameterizedType {
		@Override
		public Type[] getActualTypeArguments() {
			return args;
		}

		@Override
		public Type getRawType() {
			return raw;
		}

		@Override
		public Type getOwnerType() {
			return null;
		}
	}

	// ---------------------------------------------------------------- the check

	/** What is wrong with this one, or null. A codec may refuse a very full or odd value, but may never read back other bytes than it wrote. */
	private static String check(StreamCodec<RegistryFriendlyByteBuf, Object> codec, Object value, Fill fill, RegistryAccess access) {
		RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), access);
		try {
			try {
				codec.encode(buf, value);
			} catch (RuntimeException e) {
				// (vanilla's own item codec has no empty stack; what uses it never sends one)
				return fill == Fill.SMALL || fill == Fill.EMPTY && !String.valueOf(e.getMessage()).contains("Empty ItemStack not allowed") ? fill + ": cannot be written: " + e : null;
			}
			int written = buf.readableBytes();
			try {
				codec.decode(buf);
			} catch (RuntimeException e) {
				return fill + ": " + written + " bytes written, cannot be read back: " + e;
			}
			return buf.isReadable() ? fill + ": " + buf.readableBytes() + " of " + written + " bytes left over" : null;
		} finally {
			buf.release();
		}
	}

	private static void report(GameTestHelper helper, String what, List<String> wrong, int checked, int atLeast) {
		ProjectHeroMod.LOGGER.info("[round trip] {} {} checked, {} wrong", checked, what, wrong.size());
		wrong.forEach(w -> ProjectHeroMod.LOGGER.error("[round trip] {}", w));
		helper.assertTrue(wrong.isEmpty(), wrong.size() + " wrong " + what + ": " + String.join(" | ", wrong));
		helper.assertTrue(checked >= atLeast, "only " + checked + " " + what + " found: the search is broken");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void everyPayloadReadsBackExactlyWhatItWrote(GameTestHelper helper) throws Exception {
		Map<ResourceLocation, Class<?>> byId = new HashMap<>();
		for (Class<?> c : classesUsing("CustomPacketPayload")) {
			if (!CustomPacketPayload.class.isAssignableFrom(c) || c.isInterface()) {
				continue;
			}
			for (Field f : c.getDeclaredFields()) {
				if (Modifier.isStatic(f.getModifiers()) && f.getType() == CustomPacketPayload.Type.class) {
					f.setAccessible(true);
					byId.put(((CustomPacketPayload.Type<?>) f.get(null)).id(), c);
				}
			}
		}
		List<String> wrong = new ArrayList<>();
		var all = payloads();
		for (var e : all.entrySet()) {
			Class<?> c = byId.get(e.getKey());
			if (c == null) {
				wrong.add(e.getKey() + ": no class with this TYPE found");
				continue;
			}
			int built = 0;
			String why = "";
			fixedArrays = FIXED_ARRAYS.getOrDefault(e.getKey().getPath(), 0);
			for (Fill fill : Fill.values()) {
				try {
					Object v = c.isRecord() ? record(c, fill, 0) : state(c, fill, 0);
					built++;
					String bad = check(e.getValue(), v, fill, helper.getLevel().registryAccess());
					if (bad != null) {
						wrong.add(e.getKey() + " " + bad);
					}
				} catch (NoValue no) {
					why = no.getMessage();
				}
			}
			if (built == 0) {
				wrong.add(e.getKey() + ": never tested, " + why);
			}
		}
		fixedArrays = 0;
		report(helper, "payloads", wrong, all.size(), 250);
	}

	@SuppressWarnings("unchecked")
	@GameTest(template = EMPTY_STRUCTURE)
	public void everySyncedAttachmentReadsBackExactlyWhatItWrote(GameTestHelper helper) throws Exception {
		Map<ResourceLocation, Type> valueType = new HashMap<>();
		for (Class<?> c : classesUsing("AttachmentType")) {
			for (Field f : c.getDeclaredFields()) {
				if (Modifier.isStatic(f.getModifiers()) && f.getType() == AttachmentType.class) {
					f.setAccessible(true);
					if (f.get(null) instanceof AttachmentType<?> t) {
						valueType.put(t.identifier(), arg(f.getGenericType(), 0));
					}
				}
			}
		}
		most = 1000;
		List<String> wrong = new ArrayList<>();
		int checked = 0;
		for (ResourceLocation id : new TreeSet<>(AttachmentRegistryImpl.getSyncableAttachments())) {
			if (!id.getNamespace().equals(ProjectHeroMod.MOD_ID)) {
				continue;
			}
			checked++;
			AttachmentType<?> type = AttachmentRegistryImpl.get(id);
			var codec = (StreamCodec<RegistryFriendlyByteBuf, Object>) (StreamCodec<?, ?>) ((AttachmentTypeImpl<?>) type).packetCodec();
			int built = 0;
			String why = "no field holds it";
			if (type.initializer() != null) {
				built++;
				String bad = check(codec, type.initializer().get(), Fill.EMPTY, helper.getLevel().registryAccess());
				if (bad != null) {
					wrong.add(id + " new, " + bad);
				}
			}
			for (Fill fill : valueType.containsKey(id) ? Fill.values() : new Fill[0]) {
				try {
					Object v = value(valueType.get(id), fill, 0);
					built++;
					String bad = check(codec, v, fill, helper.getLevel().registryAccess());
					if (bad != null) {
						wrong.add(id + " " + bad);
					}
				} catch (NoValue no) {
					why = no.getMessage();
				}
			}
			if (built == 0) {
				wrong.add(id + ": never tested, " + why);
			}
		}
		most = Fill.FULL.size;
		report(helper, "synced attachments", wrong, checked, 150);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void everySyncedAttachmentExistsWhenTheModHasLoaded(GameTestHelper helper) throws Exception {
		classesUsing("AttachmentRegistry"); // loads whatever nothing has touched yet
		Set<String> late = new TreeSet<>();
		for (ResourceLocation id : AttachmentRegistryImpl.getSyncableAttachments()) {
			if (id.getNamespace().equals(ProjectHeroMod.MOD_ID) && !StartupRegistrations.syncedAttachments().contains(id)) {
				late.add(id.toString());
			}
		}
		helper.assertTrue(late.isEmpty(), "registered too late (a joining friend may not know them): " + late);
		helper.succeed();
	}
}
