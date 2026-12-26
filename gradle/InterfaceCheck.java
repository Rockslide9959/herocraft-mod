import java.io.File;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import jdk.internal.org.objectweb.asm.ClassReader;
import jdk.internal.org.objectweb.asm.ClassVisitor;
import jdk.internal.org.objectweb.asm.MethodVisitor;
import jdk.internal.org.objectweb.asm.Opcodes;

/**
 * v0.18.11: fails the build when one of our classes leaves a method of one of our own interfaces to a Minecraft class. In dev that works, because the
 * names match; in the shipped jar Minecraft's methods are renamed and ours are not, so the game crashes with an AbstractMethodError (the Temple
 * Master, 2026-12-26), or silently runs the interface's default instead. No gametest can see it: they run with dev names.
 *
 * <p>{@code java --add-exports java.base/jdk.internal.org.objectweb.asm=ALL-UNNAMED InterfaceCheck.java <our class folders> <file with the class path>}, both
 * separated like a class path. Give the interface's method a name of its own and implement it in the class.
 */
public class InterfaceCheck {
	record Method(String key, int access) {
	}

	record Type(String name, String parent, List<String> interfaces, int access, Map<String, Integer> methods, boolean ours) {
		boolean isInterface() {
			return (access & Opcodes.ACC_INTERFACE) != 0;
		}
	}

	static final Map<String, Type> TYPES = new HashMap<>();
	static final List<ZipFile> JARS = new ArrayList<>();
	static final Set<String> MISSING = new TreeSet<>();

	static Type read(InputStream in, boolean ours) throws Exception {
		Type[] out = new Type[1];
		new ClassReader(in.readAllBytes()).accept(new ClassVisitor(Opcodes.ASM8) {
			@Override
			public void visit(int version, int access, String name, String signature, String parent, String[] interfaces) {
				out[0] = new Type(name, parent, interfaces == null ? List.of() : List.of(interfaces), access, new LinkedHashMap<>(), ours);
			}

			@Override
			public MethodVisitor visitMethod(int access, String name, String desc, String signature, String[] ex) {
				out[0].methods().put(name + desc, access);
				return null;
			}
		}, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
		return out[0];
	}

	static Type type(String name) throws Exception {
		if (name == null) {
			return null;
		}
		if (TYPES.containsKey(name)) {
			return TYPES.get(name);
		}
		Type t = null;
		for (ZipFile z : JARS) {
			ZipEntry e = z.getEntry(name + ".class");
			if (e != null) {
				try (InputStream in = z.getInputStream(e)) {
					t = read(in, false);
				}
				break;
			}
		}
		if (t == null && (name.startsWith("net/minecraft/") || name.startsWith("com/projecthero/"))) {
			MISSING.add(name);
		}
		TYPES.put(name, t);
		return t;
	}

	static void interfaces(Type t, Set<Type> into) throws Exception {
		for (; t != null; t = type(t.parent())) {
			for (String i : t.interfaces()) {
				Type it = type(i);
				if (it != null && into.add(it)) {
					interfaces(it, into);
				}
			}
		}
	}

	public static void main(String[] a) throws Exception {
		for (String dir : a[0].split(File.pathSeparator)) {
			if (Files.isDirectory(Path.of(dir))) {
				try (Stream<Path> s = Files.walk(Path.of(dir))) {
					for (Path p : (Iterable<Path>) s.filter(q -> q.toString().endsWith(".class"))::iterator) {
						try (InputStream in = Files.newInputStream(p)) {
							Type t = read(in, true);
							TYPES.put(t.name(), t);
						}
					}
				}
			}
		}
		for (String jar : Files.readString(Path.of(a[1])).trim().split(File.pathSeparator)) {
			if (jar.endsWith(".jar") && new File(jar).isFile()) {
				JARS.add(new ZipFile(jar));
			}
		}
		List<Type> ours = TYPES.values().stream().filter(t -> t != null && t.ours()).toList();
		Set<String> bad = new TreeSet<>();
		int checked = 0;
		for (Type c : ours) {
			if (c.isInterface()) {
				continue;
			}
			Set<Type> all = new LinkedHashSet<>();
			interfaces(c, all);
			for (Type i : all) {
				if (!i.ours()) {
					continue;
				}
				for (var m : i.methods().entrySet()) {
					if ((m.getValue() & (Opcodes.ACC_STATIC | Opcodes.ACC_PRIVATE | Opcodes.ACC_SYNTHETIC)) != 0) {
						continue;
					}
					// a Minecraft interface above ours has it too: then ours is renamed with it
					Set<Type> above = new LinkedHashSet<>();
					interfaces(i, above);
					if (above.stream().anyMatch(q -> q.name().startsWith("net/minecraft/") && q.methods().containsKey(m.getKey()))) {
						continue;
					}
					checked++;
					for (Type t = c; t != null; t = type(t.parent())) {
						Integer has = t.methods().get(m.getKey());
						if (has != null && (has & (Opcodes.ACC_STATIC | Opcodes.ACC_PRIVATE)) == 0) {
							if (t.name().startsWith("net/minecraft/")) {
								bad.add(c.name().replace('/', '.') + " leaves " + i.name().substring(i.name().lastIndexOf('/') + 1) + "." + m.getKey() + " to " + t.name().replace('/', '.')
										+ ((m.getValue() & Opcodes.ACC_ABSTRACT) != 0 ? " (crashes in the shipped jar)" : " (the shipped jar runs the interface's default instead)"));
							}
							break;
						}
					}
				}
			}
		}
		if (ours.size() < 100 || !MISSING.isEmpty()) {
			System.err.println("[InterfaceCheck] can't check: " + ours.size() + " classes of ours, not on the class path: " + MISSING.stream().limit(5).toList());
			System.exit(2);
		}
		if (!bad.isEmpty()) {
			System.err.println("[InterfaceCheck] our own interface methods must not be left to a Minecraft class (give them a name of their own):");
			bad.forEach(b -> System.err.println("  " + b));
			System.exit(1);
		}
		System.out.println("[InterfaceCheck] " + ours.size() + " classes, " + checked + " interface methods: fine");
	}
}
