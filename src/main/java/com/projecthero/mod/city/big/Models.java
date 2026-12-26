package com.projecthero.mod.city.big;

import java.util.LinkedHashMap;
import java.util.Map;

/** Makes the {@link Model} of a lot, and keeps the ones used last. Safe to call from any thread. */
public final class Models {
	private static final int KEEP = 220;
	private static final Map<Object, Model> CACHE = new LinkedHashMap<>(256, 0.75f, true) {
		@Override
		protected boolean removeEldestEntry(Map.Entry<Object, Model> eldest) {
			return size() > KEEP;
		}
	};

	private record Key(String type, int w, int d, int floors, long seed, int open) {
	}

	private Models() {
	}

	public static Model of(Lot l) {
		Object key = l.type().startsWith("old/") ? l.type() : new Key(l.type(), l.w(), l.d(), l.floors(), l.seed(), l.open());
		synchronized (CACHE) {
			Model m = CACHE.get(key);
			if (m != null) {
				return m;
			}
		}
		Model m = l.type().startsWith("old/") ? Templates.load(l.type().substring(4)) : Architect.build(l);
		synchronized (CACHE) {
			CACHE.put(key, m);
		}
		return m;
	}

	public static void clear() {
		synchronized (CACHE) {
			CACHE.clear();
		}
	}
}
